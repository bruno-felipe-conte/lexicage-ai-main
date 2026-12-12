package com.example.core.tts.engines

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.AssetManager
import com.example.core.tts.PiperModelSpec
import com.example.core.tts.SpeechFormatter
import com.example.core.tts.TtsAudioOutput
import com.example.core.tts.TtsLayer
import com.example.core.tts.TtsRequest
import com.example.core.tts.VoiceCatalog
import com.example.core.tts.download.PiperModelStorageManager
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

interface PiperSession {
    fun generate(text: String, sid: Int = 0, speed: Float = 1.0f): PiperGeneratedAudio
    fun release()
}

data class PiperGeneratedAudio(
    val samples: FloatArray,
    val sampleRate: Int
)

interface PiperNativeRuntime {
    fun isAvailable(): Boolean
    fun load(modelDir: File, spec: PiperModelSpec, numThreads: Int = 2): PiperSession?
}

/**
 * Runtime reflexivo para o AAR oficial `com.k2fsa.sherpa.onnx.OfflineTts` em `app/libs/sherpa-onnx*.aar`.
 * Mantém a compilação e R8 saudáveis mesmo quando o AAR opcional de ~60MB é adicionado à parte.
 */
object SherpaOnnxReflectiveRuntime : PiperNativeRuntime {
    private const val OFFLINE_TTS_CLASS = "com.k2fsa.sherpa.onnx.OfflineTts"
    private const val CONFIG_CLASS = "com.k2fsa.sherpa.onnx.OfflineTtsConfig"
    private const val MODEL_CONFIG_CLASS = "com.k2fsa.sherpa.onnx.OfflineTtsModelConfig"
    private const val VITS_CONFIG_CLASS = "com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig"

    override fun isAvailable(): Boolean {
        return runCatching { Class.forName(OFFLINE_TTS_CLASS) }.isSuccess
    }

    override fun load(modelDir: File, spec: PiperModelSpec, numThreads: Int): PiperSession? {
        return AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.SPEECH_AUDIO,
            code = "ERR-TTS-PIPER-LOAD",
            operation = "SherpaOnnxReflectiveRuntime.load(${spec.id})",
            userMessage = "Falha ao carregar runtime Sherpa-ONNX para ${spec.displayName}.",
            severity = ErrorSeverity.WARN
        ) {
            val vitsCls = Class.forName(VITS_CONFIG_CLASS)
            val modelCfgCls = Class.forName(MODEL_CONFIG_CLASS)
            val ttsCfgCls = Class.forName(CONFIG_CLASS)
            val offlineTtsCls = Class.forName(OFFLINE_TTS_CLASS)

            val modelFile = File(modelDir, spec.modelFileName).absolutePath
            val tokensFile = File(modelDir, spec.tokensFileName).absolutePath
            val dataDir = File(modelDir, spec.dataDirName).let { if (it.exists()) it.absolutePath else "" }

            val vitsConfig = vitsCls.getDeclaredConstructor().newInstance().apply {
                setFieldOrProp(this, "model", modelFile)
                setFieldOrProp(this, "tokens", tokensFile)
                setFieldOrProp(this, "dataDir", dataDir)
                setFieldOrProp(this, "lexicon", "")
            }

            val modelConfig = modelCfgCls.getDeclaredConstructor().newInstance().apply {
                setFieldOrProp(this, "vits", vitsConfig)
                setFieldOrProp(this, "numThreads", numThreads)
                setFieldOrProp(this, "debug", false)
                setFieldOrProp(this, "provider", "cpu")
            }

            val ttsConfig = ttsCfgCls.getDeclaredConstructor().newInstance().apply {
                setFieldOrProp(this, "model", modelConfig)
            }

            val instance = offlineTtsCls.getConstructor(AssetManager::class.java, ttsCfgCls)
                .newInstance(null, ttsConfig)

            object : PiperSession {
                override fun generate(text: String, sid: Int, speed: Float): PiperGeneratedAudio {
                    val generateMethod = offlineTtsCls.getMethod(
                        "generate",
                        String::class.java,
                        Int::class.javaPrimitiveType,
                        Float::class.javaPrimitiveType
                    )
                    val audioObj = generateMethod.invoke(instance, text, sid, speed)
                        ?: throw IllegalStateException("Sherpa-ONNX retornou áudio nulo.")
                    val samples = readProp<FloatArray>(audioObj, "samples", "getSamples")
                    val sampleRate = readProp<Int>(audioObj, "sampleRate", "getSampleRate")
                    return PiperGeneratedAudio(samples = samples, sampleRate = sampleRate)
                }

                override fun release() {
                    runCatching { offlineTtsCls.getMethod("release").invoke(instance) }
                }
            }
        }.getOrNull()
    }

    private fun setFieldOrProp(target: Any, name: String, value: Any) {
        val setterName = "set" + name.replaceFirstChar { it.uppercaseChar() }
        val setter = target.javaClass.methods.firstOrNull { it.name == setterName && it.parameterCount == 1 }
        if (setter != null) {
            setter.invoke(target, value)
            return
        }
        runCatching {
            val field = target.javaClass.getDeclaredField(name)
            field.isAccessible = true
            field.set(target, value)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> readProp(target: Any, fieldName: String, getterName: String): T {
        val getter = target.javaClass.methods.firstOrNull { it.name == getterName && it.parameterCount == 0 }
        if (getter != null) return getter.invoke(target) as T
        val field = target.javaClass.getDeclaredField(fieldName)
        field.isAccessible = true
        return field.get(target) as T
    }
}

/**
 * Camada 2 — Motor Neural Offline Piper (Sherpa-ONNX) com Lazy Load, `numThreads = 2`,
 * auto-descarregamento após 60s de inatividade e resposta imediata a `onTrimMemory`.
 */
class PiperOfflineEngine(
    context: Context,
    private val storageManager: PiperModelStorageManager = PiperModelStorageManager(context),
    private val runtime: PiperNativeRuntime = SherpaOnnxReflectiveRuntime,
    private val numThreads: Int = DEFAULT_NUM_THREADS,
    private val idleTimeoutMs: Long = DEFAULT_IDLE_TIMEOUT_MS,
    private val onRamStateChanged: (Boolean) -> Unit = {}
) : TtsEngine {

    override val layer: TtsLayer = TtsLayer.PIPER_OFFLINE

    private val appContext = context.applicationContext
    private val sessionMutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var activeSession: PiperSession? = null

    @Volatile
    private var activeModelId: String? = null

    private var releaseTimerJob: Job? = null

    companion object {
        const val DEFAULT_NUM_THREADS = 2
        const val DEFAULT_IDLE_TIMEOUT_MS = 60_000L
    }

    fun isModelInstalledFor(locale: String): Boolean {
        val spec = VoiceCatalog.piperModelForLocaleOrNull(locale) ?: return false
        return storageManager.isInstalled(spec)
    }

    fun isLoadedInRam(): Boolean = activeSession != null

    override suspend fun synthesize(request: TtsRequest): TtsAudioOutput {
        val cleanText = SpeechFormatter.sanitizeForSpeech(request.text)
        if (cleanText.isBlank()) {
            throw TtsEngineException(TtsLayer.PIPER_OFFLINE, "Texto vazio para Piper Offline.")
        }

        val spec = VoiceCatalog.piperModelForLocaleOrNull(request.locale)
            ?: throw TtsEngineException(TtsLayer.PIPER_OFFLINE, "Nenhum modelo Piper disponível para ${request.locale}.")
        if (!storageManager.isInstalled(spec)) {
            throw TtsEngineException(TtsLayer.PIPER_OFFLINE, "Modelo Piper ${spec.displayName} não baixado.")
        }
        if (!runtime.isAvailable()) {
            throw TtsEngineException(TtsLayer.PIPER_OFFLINE, "Biblioteca nativa Sherpa-ONNX ausente neste APK.")
        }

        val modelDir = storageManager.modelDir(spec.id)
        val audio = try {
            withContext(Dispatchers.IO) {
                sessionMutex.withLock {
                    releaseTimerJob?.cancel()
                    val session = ensureSessionLocked(spec, modelDir)
                        ?: throw TtsEngineException(TtsLayer.PIPER_OFFLINE, "Falha ao carregar modelo Piper ${spec.id}.")
                    session.generate(cleanText, sid = 0, speed = request.speed.coerceIn(0.8f, 1.5f))
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: TtsEngineException) {
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-PIPER-LOAD",
                operation = "PiperOfflineEngine.synthesize",
                throwable = t,
                userMessage = t.message ?: "Falha ao inicializar modelo Piper ${spec.id}.",
                severity = ErrorSeverity.WARN
            )
            throw t
        } catch (t: Throwable) {
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-PIPER-SYNTH",
                operation = "PiperOfflineEngine.synthesize",
                throwable = t,
                userMessage = "Falha ao gerar áudio offline com Piper ${spec.displayName}.",
                severity = ErrorSeverity.WARN
            )
            throw TtsEngineException(TtsLayer.PIPER_OFFLINE, "Erro no motor Piper: ${t.message}", t)
        }
        scheduleIdleRelease()
        return TtsAudioOutput.RawPcm(
            samples = audio.samples,
            sampleRate = audio.sampleRate,
            providerTag = "piper_${spec.id}"
        )
    }

    private fun ensureSessionLocked(spec: PiperModelSpec, modelDir: File): PiperSession? {
        val current = activeSession
        if (current != null && activeModelId == spec.id) {
            return current
        }
        current?.release()
        activeSession = null
        activeModelId = null

        val loaded = runtime.load(modelDir, spec, numThreads = numThreads)
        if (loaded != null) {
            activeSession = loaded
            activeModelId = spec.id
            onRamStateChanged(true)
        } else {
            onRamStateChanged(false)
        }
        return loaded
    }

    private fun scheduleIdleRelease() {
        releaseTimerJob?.cancel()
        releaseTimerJob = scope.launch {
            delay(idleTimeoutMs)
            release()
        }
    }

    @Suppress("DEPRECATION")
    fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            release()
        }
    }

    override fun stop() = Unit

    override fun release() {
        releaseTimerJob?.cancel()
        releaseTimerJob = null
        scope.launch {
            sessionMutex.withLock {
                releaseLocked()
            }
        }
    }

    fun releaseNowBlockingForTest() {
        releaseTimerJob?.cancel()
        releaseTimerJob = null
        releaseLocked()
    }

    private fun releaseLocked() {
        activeSession?.let { runCatching { it.release() } }
        activeSession = null
        activeModelId = null
        onRamStateChanged(false)
    }
}
