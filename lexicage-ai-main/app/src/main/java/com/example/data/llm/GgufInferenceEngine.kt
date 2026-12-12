package com.example.data.llm

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Callback invocada pelo JNI C++ (`llama_android_jni.cpp`) com trechos UTF-8 completos gerados.
 * Os trechos são agrupados no nativo (>= 8 bytes ou em espaço/pontuação); o primeiro sai imediatamente.
 */
interface GgufTokenCallback {
    fun onToken(chunk: String)
}

/**
 * Parâmetros de amostragem repassados ao llama.cpp via JNI. Os padrões reproduzem exatamente a
 * cadeia historicamente fixa no C++ (top_k 40 → top_p 0.92 → penalties(64, 1.12) → temp 0.65 → dist).
 *
 * - [temperature] `<= 0` usa decodificação gulosa (determinística).
 * - [minP] `0` desativa o filtro min_p (sugestão opcional: `0.05f`).
 * - [repeatLastN] `0` desativa penalidade de repetição; `-1` usa o contexto inteiro.
 * - [seed] `< 0` usa semente dinâmica (tempo ^ tamanho do prompt).
 */
data class GgufSamplingParams(
    val temperature: Float = 0.65f,
    val topP: Float = 0.92f,
    val topK: Int = 40,
    val minP: Float = 0f,
    val repeatPenalty: Float = 1.12f,
    val repeatLastN: Int = 64,
    val seed: Int = -1
) {
    companion object {
        val DEFAULT = GgufSamplingParams()

        /** Temperatura 0: saída determinística (útil para comparar cache/speculative ligados e desligados). */
        val GREEDY = GgufSamplingParams(temperature = 0f)
    }
}

/**
 * Motor de inferência para modelos locais no formato GGUF (.gguf) via llama.cpp JNI.
 * Valida o cabeçalho mágico GGUF, gerencia o ciclo de vida do contexto nativo e
 * fornece fallback seguro caso a biblioteca nativa JNI ainda não esteja carregada no dispositivo.
 *
 * @param nativeLibraryDir diretório das .so do app (`context.applicationInfo.nativeLibraryDir`), usado para
 * localizar as variantes `libggml-cpu-*.so`. Se nulo, usa [defaultNativeLibraryDir] e, por fim, o diretório
 * da própria `libllama_android.so` (detectado no nativo via `dladdr`).
 */
class GgufInferenceEngine(
    private val nativeLibraryDir: String? = null
) : AutoCloseable {

    private var loadedModelPath: String? = null
    private var isNativeLibAvailable: Boolean = false
    @Volatile
    private var nativeContextPtr: Long = 0L
    private val activeStreamLatch = AtomicReference<CountDownLatch?>(null)

    /** Resumo dos backends ggml carregados (variante de CPU, features e GPUs). Vazio até o primeiro uso. */
    @Volatile
    var backendInfo: String = ""
        private set

    init {
        isNativeLibAvailable = nativeLibrariesLoaded
    }

    private fun ensureBackendsLoaded() {
        if (!isNativeLibAvailable || backendInfo.isNotEmpty()) return
        val dir = nativeLibraryDir?.takeIf { it.isNotBlank() }
            ?: defaultNativeLibraryDir?.takeIf { it.isNotBlank() }
            ?: ""
        backendInfo = runCatching { nativeInitBackends(dir) }
            .onFailure { Log.w(TAG, "Falha ao inicializar backends ggml: ${it.message}") }
            .getOrDefault("")
        if (backendInfo.isNotEmpty()) {
            Log.i(TAG, "Backends ggml: $backendInfo")
        }
    }

    /**
     * Carrega o modelo GGUF.
     *
     * @param threads threads de decode (padrão: núcleos de performance, ver [recommendedThreadCount]).
     * @param threadsBatch threads de prefill (padrão: `max(threads, min(threads + 2, 6))`, como no
     * baseline nativo, para não regredir o TTFT quando poucos núcleos de performance são detectados).
     * @param nBatch tamanho lógico do lote (também usado como capacidade de lote na ingestão do prompt).
     * @param nUbatch micro-lote físico (256; considerar 512 em aparelhos com mais de 4 GB).
     * @param nGpuLayers camadas na GPU (0 = somente CPU). Só tem efeito em builds com `-Plexicage.opencl=true`
     * (`BuildConfig.LEXICAGE_OPENCL`); sem GPU disponível o nativo volta para CPU automaticamente.
     * @param useMmap mapeia o arquivo do modelo em memória (carga mais rápida, menos RAM residente).
     * @param useMlock fixa as páginas do modelo na RAM.
     */
    fun loadModel(
        modelFile: File,
        contextLength: Int = 2048,
        threads: Int = recommendedThreadCount(),
        threadsBatch: Int = defaultThreadsBatch(threads),
        nBatch: Int = DEFAULT_N_BATCH,
        nUbatch: Int = DEFAULT_N_UBATCH,
        nGpuLayers: Int = 0,
        useMmap: Boolean = true,
        useMlock: Boolean = false
    ): Boolean {
        if (!modelFile.exists() || !modelFile.isFile) {
            throw IllegalArgumentException("Arquivo GGUF não encontrado: ${modelFile.absolutePath}")
        }
        if (!isValidGgufHeader(modelFile)) {
            throw IllegalArgumentException("Arquivo inválido: cabeçalho mágico GGUF não encontrado em ${modelFile.name}")
        }

        close()
        if (!isNativeLibAvailable) {
            return false
        }
        ensureBackendsLoaded()

        // Mesmo clamp que o llama.cpp aplica (n_batch <= n_ctx em modelos causais, n_ubatch <= n_batch);
        // o nativo ainda relê os valores efetivos do contexto após a criação.
        val batchSizes = clampBatchSizes(contextLength, nBatch, nUbatch)
        val ptr = runCatching {
            nativeLoadModelEx(
                modelFile.absolutePath,
                contextLength,
                threads,
                threadsBatch,
                batchSizes.nBatch,
                batchSizes.nUbatch,
                nGpuLayers,
                useMmap,
                useMlock
            )
        }.getOrDefault(0L)

        if (ptr == 0L) {
            return false
        }
        nativeContextPtr = ptr
        loadedModelPath = modelFile.absolutePath
        return true
    }

    fun generate(
        prompt: String,
        maxTokens: Int = 512,
        sampling: GgufSamplingParams = GgufSamplingParams.DEFAULT,
        speculative: Boolean = false,
        useKvCache: Boolean = true,
        keepHeadTokens: Int = -1
    ): String {
        if (!isNativeLibAvailable || nativeContextPtr == 0L || loadedModelPath == null) {
            throw IllegalStateException(
                "Motor GGUF indisponível: carregue um modelo com libllama_android.so presente antes de gerar."
            )
        }
        return synchronized(nativeLock) {
            val ptr = nativeContextPtr
            if (!isNativeLibAvailable || ptr == 0L || loadedModelPath == null) {
                throw IllegalStateException(
                    "Motor GGUF indisponível: carregue um modelo com libllama_android.so presente antes de gerar."
                )
            }
            invokeNativeGeneration(ptr, prompt, maxTokens, null, sampling, speculative, useKvCache, keepHeadTokens)
        }
    }

    private val nativeLock = Any()

    private fun invokeNativeGeneration(
        ptr: Long,
        prompt: String,
        maxTokens: Int,
        callback: GgufTokenCallback?,
        sampling: GgufSamplingParams,
        speculative: Boolean,
        useKvCache: Boolean,
        keepHeadTokens: Int
    ): String = nativeGenerateStreamEx(
        ptr,
        prompt,
        maxTokens,
        callback,
        sampling.temperature,
        sampling.topP,
        sampling.topK,
        sampling.minP,
        sampling.repeatPenalty,
        sampling.repeatLastN,
        sampling.seed,
        speculative,
        useKvCache,
        keepHeadTokens
    )

    /**
     * Tenta formatar o chat usando `tokenizer.chat_template` embutido nos metadados GGUF via
     * `llama_chat_apply_template`. Retorna null caso o modelo não possua template suportado.
     */
    fun formatChatTemplate(systemInstruction: String, userPrompt: String): String? {
        return synchronized(nativeLock) {
            val ptr = nativeContextPtr
            if (!isNativeLibAvailable || ptr == 0L) return@synchronized null
            runCatching {
                nativeFormatChatTemplate(ptr, systemInstruction, userPrompt)
                    .takeIf { it.isNotBlank() }
            }.getOrNull()
        }
    }

    /**
     * Conta tokens de [text] com o tokenizador do modelo carregado (inclui tokens especiais). -1 se indisponível.
     *
     * Usa o mesmo [nativeLock] de [generate]/[close] e relê o ponteiro sob o lock, para nunca tocar um
     * contexto nativo já liberado. **Bloqueia** enquanto uma geração síncrona estiver em curso: não chame
     * na main thread (use `Dispatchers.IO`/`Dispatchers.Default`).
     */
    fun countTokens(text: String): Int {
        if (!isNativeLibAvailable) return -1
        return synchronized(nativeLock) {
            val ptr = nativeContextPtr
            if (ptr == 0L) return@synchronized -1
            runCatching { nativeCountTokens(ptr, text) }.getOrDefault(-1)
        }
    }

    /**
     * Descarta o KV-cache de prefixo (próxima geração reprocessa o prompt inteiro).
     *
     * Usa o mesmo [nativeLock] de [generate]/[close] e relê o ponteiro sob o lock. **Bloqueia** enquanto uma
     * geração síncrona estiver em curso: não chame na main thread.
     */
    fun clearKvCache() {
        if (!isNativeLibAvailable) return
        synchronized(nativeLock) {
            val ptr = nativeContextPtr
            if (ptr != 0L) {
                runCatching { nativeClearKvCache(ptr) }
            }
        }
    }

    fun cancelGeneration() {
        if (isNativeLibAvailable && nativeContextPtr != 0L) {
            runCatching { nativeCancelGeneration(nativeContextPtr) }
        }
    }

    /**
     * Streaming via callback JNI exposto como [Flow] cancelável (`callbackFlow`).
     *
     * @param speculative ativa o prompt-lookup (n-gram) speculative decoding (experimental; padrão desligado).
     * @param useKvCache reaproveita o prefixo comum do prompt anterior no KV-cache.
     * @param keepHeadTokens tokens iniciais preservados se o prompt exceder o contexto (-1 = automático).
     */
    fun streamGenerate(
        prompt: String,
        maxTokens: Int = 512,
        sampling: GgufSamplingParams = GgufSamplingParams.DEFAULT,
        speculative: Boolean = false,
        useKvCache: Boolean = true,
        keepHeadTokens: Int = -1
    ): Flow<String> = callbackFlow {
        if (!isNativeLibAvailable || nativeContextPtr == 0L || loadedModelPath == null) {
            close(
                IllegalStateException(
                    "Motor GGUF indisponível: carregue um modelo com libllama_android.so presente antes de gerar."
                )
            )
            return@callbackFlow
        }
        val ptr = nativeContextPtr
        val doneLatch = CountDownLatch(1)
        activeStreamLatch.set(doneLatch)
        val job: Job = launch(Dispatchers.IO) {
            try {
                invokeNativeGeneration(
                    ptr,
                    prompt,
                    maxTokens,
                    object : GgufTokenCallback {
                        override fun onToken(chunk: String) {
                            if (chunk.isNotEmpty()) {
                                trySend(chunk)
                            }
                        }
                    },
                    sampling,
                    speculative,
                    useKvCache,
                    keepHeadTokens
                )
                close()
            } catch (e: Exception) {
                close(e)
            } finally {
                doneLatch.countDown()
                activeStreamLatch.compareAndSet(doneLatch, null)
            }
        }
        awaitClose {
            cancelGeneration()
            job.cancel()
        }
    }.buffer(Channel.UNLIMITED)

    fun backendLabel(): String = if (isNativeLibAvailable && nativeContextPtr != 0L) {
        "llama.cpp (GGUF Nativo)"
    } else {
        "GGUF (Indisponível)"
    }

    fun lastNativeError(): String {
        if (!isNativeLibAvailable) return "libllama_android.so não disponível neste dispositivo."
        return runCatching { nativeGetLastError() }.getOrDefault("")
    }

    override fun close() {
        val ptr = nativeContextPtr
        nativeContextPtr = 0L
        if (isNativeLibAvailable && ptr != 0L) {
            runCatching { nativeCancelGeneration(ptr) }
            activeStreamLatch.get()?.let { latch ->
                runCatching { latch.await(2_000L, TimeUnit.MILLISECONDS) }
            }
            synchronized(nativeLock) {
                runCatching { nativeFreeModel(ptr) }
            }
        }
        loadedModelPath = null
    }

    companion object {
        private const val TAG = "GgufInferenceEngine"
        private val GGUF_MAGIC = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte())

        const val DEFAULT_N_BATCH = 512
        const val DEFAULT_N_UBATCH = 256

        /** Contexto padrão do nativo quando `nCtx <= 0` (espelha `llama_android_jni.cpp`). */
        internal const val DEFAULT_N_CTX = 2048

        /** Tamanhos de lote efetivos (lógico e físico) após o clamp. */
        internal data class BatchSizes(val nBatch: Int, val nUbatch: Int)

        /**
         * Espelho puro (testável na JVM) do clamp aplicado pelo llama.cpp e pelo JNI:
         * `n_batch = min(n_ctx, n_batch)` (modelos causais) e `n_ubatch = min(n_batch, n_ubatch)`, ambos >= 1.
         * Valores `<= 0` usam os padrões ([DEFAULT_N_CTX], [DEFAULT_N_BATCH], [DEFAULT_N_UBATCH]).
         * Garante que a capacidade de lote usada na ingestão nunca exceda o n_batch efetivo
         * (senão `llama_decode` aborta com GGML_ASSERT).
         */
        internal fun clampBatchSizes(contextLength: Int, nBatch: Int, nUbatch: Int): BatchSizes {
            val ctx = if (contextLength > 0) contextLength else DEFAULT_N_CTX
            val batch = (if (nBatch > 0) nBatch else DEFAULT_N_BATCH).coerceAtMost(ctx).coerceAtLeast(1)
            val ubatch = (if (nUbatch > 0) nUbatch else DEFAULT_N_UBATCH).coerceAtMost(batch).coerceAtLeast(1)
            return BatchSizes(batch, ubatch)
        }

        private const val MAX_THREADS = 8
        private val CPU_DIR_PATTERN = Regex("cpu\\d+")

        /**
         * Diretório padrão das libs nativas para instâncias criadas sem `nativeLibraryDir`
         * (defina uma vez com `context.applicationInfo.nativeLibraryDir`).
         */
        @Volatile
        var defaultNativeLibraryDir: String? = null

        /**
         * Carrega as bibliotecas na ordem de dependência. Com `GGML_BACKEND_DL` as variantes
         * `libggml-cpu-*.so` NÃO são carregadas aqui: o nativo escolhe a melhor via `dlopen`.
         */
        private val nativeLibrariesLoaded: Boolean by lazy {
            listOf("c++_shared", "ggml-base", "ggml", "llama").forEach { dependency ->
                try {
                    System.loadLibrary(dependency)
                } catch (_: UnsatisfiedLinkError) {
                    // Dependência ausente (ex.: build estático antigo ou JVM de teste); o loadLibrary final decide.
                } catch (_: SecurityException) {
                }
            }
            try {
                System.loadLibrary("llama_android")
                true
            } catch (_: UnsatisfiedLinkError) {
                Log.w(TAG, "Biblioteca nativa libllama_android.so não encontrada; inferência GGUF indisponível.")
                false
            } catch (_: SecurityException) {
                false
            }
        }

        internal fun optimalThreadCount(availableProcessors: Int): Int {
            return when {
                availableProcessors <= 2 -> 2
                availableProcessors <= 4 -> availableProcessors
                else -> 4
            }
        }

        /**
         * Conta os núcleos de performance: frequência máxima >= 80% da maior frequência do SoC.
         * Retorna 0 se não houver dados válidos.
         */
        internal fun countPerformanceCores(maxFrequenciesKhz: List<Long>): Int {
            val valid = maxFrequenciesKhz.filter { it > 0L }
            if (valid.isEmpty()) return 0
            val top = valid.max()
            return valid.count { it * 10L >= top * 8L }
        }

        /**
         * Threads de prefill padrão: `max(threads, min(threads + 2, 6))`, igual ao baseline nativo
         * (`n_threads_batch = min(n_threads + 2, 6)`), sem nunca ficar abaixo de [threads].
         */
        internal fun defaultThreadsBatch(threads: Int): Int = maxOf(threads, minOf(threads + 2, 6))

        /**
         * Threads recomendadas para inferência: núcleos de performance classificados pela
         * capacidade EAS (`/sys/devices/system/cpu/cpuN/cpu_capacity`, que separa A7x de A55
         * independentemente do clock) e, só na falta dela, por `cpufreq/cpuinfo_max_freq`
         * (entre 2 e 8, limitado aos núcleos disponíveis). Sem acesso ao sysfs, ou quando todos os
         * núcleos (> 4) parecem "de performance" (SoCs 2+6 com clocks próximos), cai para
         * [optimalThreadCount] (no máximo 4).
         */
        fun recommendedThreadCount(
            availableProcessors: Int = Runtime.getRuntime().availableProcessors()
        ): Int = recommendedThreadCountFor(
            capacities = readCpuSysfsValues("cpu_capacity"),
            maxFrequenciesKhz = readCpuSysfsValues("cpufreq/cpuinfo_max_freq"),
            availableProcessors = availableProcessors
        )

        /** Versão pura (testável) de [recommendedThreadCount]. */
        internal fun recommendedThreadCountFor(
            capacities: List<Long>,
            maxFrequenciesKhz: List<Long>,
            availableProcessors: Int
        ): Int {
            val source = if (capacities.any { it > 0L }) capacities else maxFrequenciesKhz
            val validCores = source.count { it > 0L }
            val bigCores = countPerformanceCores(source)
            if (bigCores <= 0) return optimalThreadCount(availableProcessors)
            // Guarda: classificação indistinta (todos os núcleos "big" em SoC com mais de 4 núcleos)
            // misturaria núcleos LITTLE no pool de threads; volta ao teto antigo de 4.
            if (bigCores == validCores && validCores > 4) return optimalThreadCount(availableProcessors)
            val upper = maxOf(2, minOf(availableProcessors, MAX_THREADS))
            return bigCores.coerceIn(2, upper)
        }

        private fun readCpuSysfsValues(relativePath: String): List<Long> = runCatching {
            val cpus = File("/sys/devices/system/cpu").listFiles { file ->
                file.isDirectory && CPU_DIR_PATTERN.matches(file.name)
            } ?: return@runCatching emptyList<Long>()
            cpus.mapNotNull { cpu ->
                runCatching {
                    File(cpu, relativePath).takeIf { it.canRead() }
                        ?.readText()
                        ?.trim()
                        ?.toLongOrNull()
                }.getOrNull()
            }
        }.getOrDefault(emptyList())

        fun isValidGgufHeader(file: File): Boolean {
            if (!file.exists() || file.length() < 4L) return false
            return runCatching {
                RandomAccessFile(file, "r").use { raf ->
                    val header = ByteArray(4)
                    val read = raf.read(header)
                    read == 4 && header.contentEquals(GGUF_MAGIC)
                }
            }.getOrDefault(false)
        }
    }

    private external fun nativeGetLastError(): String
    private external fun nativeInitBackends(nativeLibDir: String): String
    private external fun nativeLoadModelEx(
        modelPath: String,
        nCtx: Int,
        nThreads: Int,
        nThreadsBatch: Int,
        nBatch: Int,
        nUbatch: Int,
        nGpuLayers: Int,
        useMmap: Boolean,
        useMlock: Boolean
    ): Long
    private external fun nativeFormatChatTemplate(contextPtr: Long, systemPrompt: String, userPrompt: String): String
    private external fun nativeCancelGeneration(contextPtr: Long)
    private external fun nativeGenerateStreamEx(
        contextPtr: Long,
        prompt: String,
        maxTokens: Int,
        callback: GgufTokenCallback?,
        temperature: Float,
        topP: Float,
        topK: Int,
        minP: Float,
        repeatPenalty: Float,
        repeatLastN: Int,
        seed: Int,
        speculative: Boolean,
        useKvCache: Boolean,
        keepHeadTokens: Int
    ): String
    private external fun nativeCountTokens(contextPtr: Long, text: String): Int
    private external fun nativeClearKvCache(contextPtr: Long)
    private external fun nativeFreeModel(contextPtr: Long)
}
