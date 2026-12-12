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

/** Callback invocada pelo JNI C++ (`llama_android_jni.cpp`) a cada token UTF-8 completo gerado. */
interface GgufTokenCallback {
    fun onToken(chunk: String)
}

/**
 * Motor de inferência para modelos locais no formato GGUF (.gguf) via llama.cpp JNI.
 * Valida o cabeçalho mágico GGUF, gerencia o ciclo de vida do contexto nativo e
 * fornece fallback seguro caso a biblioteca nativa JNI ainda não esteja carregada no dispositivo.
 */
class GgufInferenceEngine : AutoCloseable {

    private var loadedModelPath: String? = null
    private var isNativeLibAvailable: Boolean = false
    @Volatile
    private var nativeContextPtr: Long = 0L
    private val activeStreamLatch = AtomicReference<CountDownLatch?>(null)

    init {
        isNativeLibAvailable = try {
            System.loadLibrary("llama_android")
            true
        } catch (_: UnsatisfiedLinkError) {
            Log.w(TAG, "Biblioteca nativa libllama_android.so não encontrada; inferência GGUF indisponível.")
            false
        }
    }

    fun loadModel(modelFile: File, contextLength: Int = 2048): Boolean {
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

        val ptr = runCatching {
            nativeLoadModel(
                modelFile.absolutePath,
                contextLength,
                optimalThreadCount(Runtime.getRuntime().availableProcessors())
            )
        }.getOrDefault(0L)

        if (ptr == 0L) {
            return false
        }
        nativeContextPtr = ptr
        loadedModelPath = modelFile.absolutePath
        return true
    }

    fun generate(prompt: String, maxTokens: Int = 512): String {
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
            nativeGenerate(ptr, prompt, maxTokens)
        }
    }

    private val nativeLock = Any()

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

    fun cancelGeneration() {
        if (isNativeLibAvailable && nativeContextPtr != 0L) {
            runCatching { nativeCancelGeneration(nativeContextPtr) }
        }
    }

    /**
     * Streaming token-a-token via callback JNI exposto como [Flow] cancelável (`callbackFlow`).
     */
    fun streamGenerate(prompt: String, maxTokens: Int = 512): Flow<String> = callbackFlow {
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
        val job = launch(Dispatchers.IO) {
            try {
                nativeGenerateStream(ptr, prompt, maxTokens, object : GgufTokenCallback {
                    override fun onToken(chunk: String) {
                        if (chunk.isNotEmpty()) {
                            trySend(chunk)
                        }
                    }
                })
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

        internal fun optimalThreadCount(availableProcessors: Int): Int {
            return when {
                availableProcessors <= 2 -> 2
                availableProcessors <= 4 -> availableProcessors
                else -> 4
            }
        }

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
    private external fun nativeLoadModel(modelPath: String, nCtx: Int, nThreads: Int): Long
    private external fun nativeGenerate(contextPtr: Long, prompt: String, maxTokens: Int): String
    private external fun nativeFormatChatTemplate(contextPtr: Long, systemPrompt: String, userPrompt: String): String
    private external fun nativeCancelGeneration(contextPtr: Long)
    private external fun nativeGenerateStream(
        contextPtr: Long,
        prompt: String,
        maxTokens: Int,
        callback: GgufTokenCallback
    ): String
    private external fun nativeFreeModel(contextPtr: Long)
}
