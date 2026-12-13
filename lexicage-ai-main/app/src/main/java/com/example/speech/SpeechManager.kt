package com.example.speech

import android.Manifest
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import com.example.core.tts.HybridTtsRouter
import com.example.core.tts.SpokenWordHighlight
import com.example.core.tts.TtsSettingsRepository
import com.example.core.tts.playback.estimateWordTimings
import com.example.data.audio.TtsAudioCache
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import java.io.File

class SpeechManager(private val context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = AppErrorReporter.runCatchingReported(
        domain = ErrorDomain.SPEECH_AUDIO,
        code = "ERR-SPEECH-TTS-CREATE",
        operation = "SpeechManager.init(TextToSpeech)",
        userMessage = "Falha ao inicializar o motor de síntese de voz (TTS) do Android."
    ) {
        TextToSpeech(context.applicationContext, this)
    }.getOrNull()

    private var speechRecognizer: SpeechRecognizer? = null
    private var mediaPlayer: MediaPlayer? = null
    private val ttsAudioCache by lazy { TtsAudioCache(context) }
    val audioCache: TtsAudioCache get() = ttsAudioCache
    val hybridTtsRouter: HybridTtsRouter by lazy {
        HybridTtsRouter(
            context = context.applicationContext,
            onPlaybackFinished = {
                if (isHandsFreeMode && !isAiProcessing) {
                    scheduleHandsFreeResume(400)
                }
            }
        )
    }
    private val audioIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var cachedPlaybackJob: Job? = null
    private var cachedHighlightJob: Job? = null
    private val recentPrefetches = ConcurrentHashMap<String, Long>()
    private var isTtsReady = false
    private var isHandsFreeMode = false
    private var isAiProcessing = false
    private var onSpeechResultListener: ((String) -> Unit)? = null
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var pendingListeningRunnable: Runnable? = null
    private val pendingSynthesisFiles = java.util.concurrent.ConcurrentHashMap<String, Pair<String, File>>()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _speechRate = MutableStateFlow(TtsSettingsRepository.load(context).speed)
    val speechRate: StateFlow<Float> = _speechRate.asStateFlow()

    private val _activeLocale = MutableStateFlow(
        com.example.core.language.StudyLanguageSettings.getInstance(context).getTargetLanguageSync().orEmpty()
    )
    val activeLocale: StateFlow<String> = _activeLocale.asStateFlow()

    private val _isLocaleFallbackActive = MutableStateFlow(false)
    val isLocaleFallbackActive: StateFlow<Boolean> = _isLocaleFallbackActive.asStateFlow()

    private val _cachedWordHighlight = MutableStateFlow<SpokenWordHighlight?>(null)
    val activeWordHighlight: StateFlow<SpokenWordHighlight?> = combine(
        hybridTtsRouter.state,
        _cachedWordHighlight
    ) { ttsState, cached ->
        cached ?: ttsState.activeWordHighlight
    }.stateIn(audioIoScope, SharingStarted.Eagerly, null)

    init {
        setupRecognizer()
    }

    fun setActiveLocale(bcp47: String): Boolean {
        val trimmed = bcp47.trim()
        val sanitized = com.example.core.language.LanguageCatalog.normalizeToBcp47(trimmed) ?: trimmed
        if (sanitized.isBlank()) {
            _activeLocale.value = ""
            return false
        }
        _activeLocale.value = sanitized
        hybridTtsRouter.setPreferredLocale(Locale.forLanguageTag(sanitized))
        val engine = tts ?: return false
        if (!isTtsReady) return true
        return applyTtsLocale(engine, sanitized)
    }

    private fun applyTtsLocale(engine: TextToSpeech, bcp47: String): Boolean {
        return runCatching {
            val targetLocale = Locale.forLanguageTag(bcp47)
            val lang = targetLocale.language.lowercase(Locale.ROOT)
            val support = if (lang.isBlank() || lang !in VALID_ISO_LANGUAGES) {
                TextToSpeech.LANG_NOT_SUPPORTED
            } else {
                engine.setLanguage(targetLocale)
            }
            handleLanguageAvailability(engine, support)
        }.getOrElse {
            _isLocaleFallbackActive.value = true
            runCatching { engine.setLanguage(Locale.getDefault()) }
            false
        }
    }

    internal fun handleLanguageAvailability(engine: TextToSpeech?, supportCode: Int): Boolean {
        return if (supportCode == TextToSpeech.LANG_MISSING_DATA ||
            supportCode == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            _isLocaleFallbackActive.value = true
            runCatching { engine?.setLanguage(Locale.getDefault()) }
            false
        } else {
            _isLocaleFallbackActive.value = false
            true
        }
    }

    companion object {
        const val ISOLATED_NORMAL_RATE = 1.0f
        const val ISOLATED_SLOW_RATE = 0.65f
        private const val PREFETCH_THROTTLE_MS = 1500L
        private val VALID_ISO_LANGUAGES: Set<String> = Locale.getISOLanguages().toSet()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            tts?.let { engine ->
                applyTtsLocale(engine, _activeLocale.value)
                engine.setSpeechRate(_speechRate.value)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        if (utteranceId == null || !pendingSynthesisFiles.containsKey(utteranceId)) {
                            stopListening()
                        }
                    }
                    override fun onDone(utteranceId: String?) {
                        val pending = utteranceId?.let { pendingSynthesisFiles.remove(it) }
                        if (pending != null) {
                            val (cacheKey, tempFile) = pending
                            commitSynthesizedFileToCache(cacheKey, tempFile)
                            return
                        }
                        if (isHandsFreeMode && !isAiProcessing) {
                            scheduleHandsFreeResume(400)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        AppErrorReporter.report(
                            domain = ErrorDomain.SPEECH_AUDIO,
                            code = "ERR-SPEECH-TTS-UTTERANCE",
                            operation = "SpeechManager.UtteranceProgressListener.onError",
                            throwable = IllegalStateException("TTS utterance falhou (id=$utteranceId)."),
                            userMessage = "Erro durante síntese de voz.",
                            severity = ErrorSeverity.WARN
                        )
                        val pending = utteranceId?.let { pendingSynthesisFiles.remove(it) }
                        if (pending != null) {
                            runCatching { pending.second.delete() }
                            return
                        }
                        if (isHandsFreeMode && !isAiProcessing) {
                            scheduleHandsFreeResume(800)
                        }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        AppErrorReporter.report(
                            domain = ErrorDomain.SPEECH_AUDIO,
                            code = "ERR-SPEECH-TTS-UTTERANCE",
                            operation = "SpeechManager.UtteranceProgressListener.onError($errorCode)",
                            throwable = IllegalStateException("TTS utterance falhou (id=$utteranceId, code=$errorCode)."),
                            userMessage = "Erro durante síntese de voz ($errorCode).",
                            severity = ErrorSeverity.WARN
                        )
                        onError(utteranceId)
                    }
                })
            }
        } else {
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-SPEECH-TTS-INIT",
                operation = "SpeechManager.onInit",
                throwable = IllegalStateException("TextToSpeech OnInitListener retornou status=$status"),
                userMessage = "Motor de voz do Android retornou falha na inicialização.",
                severity = ErrorSeverity.WARN
            )
        }
    }

    private fun setupRecognizer() {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic || !SpeechRecognizer.isRecognitionAvailable(context)) {
            return
        }
        val recognizer = runCatching {
            SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
        }.getOrNull() ?: return

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                _isListening.value = false
            }

            override fun onError(error: Int) {
                _isListening.value = false
                val (errName, errDesc, sev) = mapSpeechRecognizerError(error)
                AppErrorReporter.report(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-SPEECH-STT-$errName",
                    operation = "SpeechManager.RecognitionListener.onError",
                    throwable = IllegalStateException("SpeechRecognizer error=$error ($errName): $errDesc"),
                    userMessage = errDesc,
                    severity = sev,
                    metadata = mapOf("errorCode" to error.toString(), "handsFree" to isHandsFreeMode.toString())
                )
                if (isHandsFreeMode && !isAiProcessing) {
                    val backoff = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 1000L
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1500L
                        else -> 2000L
                    }
                    scheduleHandsFreeResume(backoff)
                }
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (spoken.isNotEmpty()) {
                    onSpeechResultListener?.invoke(spoken)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        speechRecognizer = recognizer
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.5f, 2.0f)
        _speechRate.value = clamped
        hybridTtsRouter.setSpeed(clamped.coerceIn(0.8f, 1.5f))
        runCatching { tts?.setSpeechRate(clamped) }
    }

    fun prefetchAudio(text: String) {
        val cleaned = text.trim()
        if (cleaned.isBlank()) return
        val localeTag = _activeLocale.value
        val dedupKey = "$localeTag|${cleaned.lowercase(Locale.ROOT)}"
        val now = System.currentTimeMillis()
        val lastAt = recentPrefetches[dedupKey]
        if (lastAt != null && (now - lastAt) < PREFETCH_THROTTLE_MS) return
        recentPrefetches[dedupKey] = now
        if (recentPrefetches.size > 64) {
            val cutoff = now - PREFETCH_THROTTLE_MS * 2
            recentPrefetches.entries.removeIf { it.value < cutoff }
        }
        val legacyCacheKey = TtsAudioCache.computeKey(cleaned, _speechRate.value, locale = localeTag)
        audioIoScope.launch {
            try {
                ttsAudioCache.warmMemory(legacyCacheKey)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppErrorReporter.report(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-SPEECH-PREFETCH",
                    operation = "SpeechManager.prefetchAudio(warmMemory)",
                    throwable = t,
                    userMessage = "Falha ao pré-carregar áudio em memória.",
                    severity = ErrorSeverity.WARN
                )
            }
            try {
                hybridTtsRouter.prefetchSentence(cleaned, localeTag)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppErrorReporter.report(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-SPEECH-PREFETCH",
                    operation = "SpeechManager.prefetchAudio(router)",
                    throwable = t,
                    userMessage = "Falha ao pré-carregar áudio no roteador híbrido.",
                    severity = ErrorSeverity.WARN
                )
            }
        }
    }

    fun speak(text: String) {
        speakInternal(text, rateOverride = null)
    }

    /**
     * Reproduz uma palavra isolada em velocidade transitória (ex.: 1.0x normal ou 0.65x devagar)
     * sem mutar a velocidade global configurada para as falas do chat (E60 / RF-207).
     */
    fun speakIsolatedWord(word: String, rate: Float = ISOLATED_NORMAL_RATE) {
        speakInternal(word, rateOverride = rate.coerceIn(0.5f, 2.0f))
    }

    private fun speakInternal(text: String, rateOverride: Float?) {
        val cleaned = text.trim()
        if (cleaned.isBlank()) {
            stopSpeaking()
            return
        }

        val localeTag = _activeLocale.value
        val effectiveRate = (rateOverride ?: _speechRate.value).coerceIn(0.5f, 2.0f)
        val cacheKey = TtsAudioCache.computeKey(cleaned, effectiveRate, locale = localeTag)

        // Fast-path: evita disco e preparo síncrono na Main Thread (E41 / RF-82)
        cachedPlaybackJob?.cancel()
        cachedPlaybackJob = audioIoScope.launch {
            try {
                val cachedBytes = AppErrorReporter.runCatchingReported(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-SPEECH-CACHE-READ",
                    operation = "SpeechManager.speak(cacheRead)",
                    userMessage = "Falha ao ler cache local de áudio.",
                    severity = ErrorSeverity.WARN
                ) { ttsAudioCache.getAudioBytes(cacheKey) }.getOrNull()

                if (cachedBytes != null && cachedBytes.isNotEmpty()) {
                    val cachedFile = ttsAudioCache.getAudio(cacheKey)
                    if (cachedFile != null && cachedFile.exists() && cachedFile.length() > 0L) {
                        val preparedPlayer = AppErrorReporter.runCatchingReported(
                            domain = ErrorDomain.SPEECH_AUDIO,
                            code = "ERR-SPEECH-CACHE-PLAY",
                            operation = "SpeechManager.speak(MediaPlayer.prepare)",
                            userMessage = "Falha ao preparar áudio em cache; usando roteador TTS.",
                            severity = ErrorSeverity.WARN
                        ) {
                            MediaPlayer().apply {
                                setDataSource(cachedFile.absolutePath)
                                prepare()
                            }
                        }.getOrNull()

                        if (preparedPlayer != null) {
                            withContext(Dispatchers.Main) {
                                try {
                                    hybridTtsRouter.stopAll()
                                    tts?.stop()
                                    mediaPlayer?.stop()
                                    mediaPlayer?.release()
                                    cachedHighlightJob?.cancel()
                                    _cachedWordHighlight.value = null
                                    mediaPlayer = preparedPlayer.apply {
                                        setOnCompletionListener { mp ->
                                            cachedHighlightJob?.cancel()
                                            cachedHighlightJob = null
                                            _cachedWordHighlight.value = null
                                            runCatching { mp.release() }
                                            if (mediaPlayer === mp) mediaPlayer = null
                                            if (isHandsFreeMode && !isAiProcessing) {
                                                scheduleHandsFreeResume(400)
                                            }
                                        }
                                        setOnErrorListener { mp, what, extra ->
                                            cachedHighlightJob?.cancel()
                                            cachedHighlightJob = null
                                            _cachedWordHighlight.value = null
                                            AppErrorReporter.report(
                                                domain = ErrorDomain.SPEECH_AUDIO,
                                                code = "ERR-SPEECH-CACHE-PLAY",
                                                operation = "SpeechManager.speak(MediaPlayer.onError)",
                                                throwable = IllegalStateException("MediaPlayer cache error what=$what extra=$extra"),
                                                userMessage = "Erro ao tocar áudio do cache local.",
                                                severity = ErrorSeverity.WARN
                                            )
                                            runCatching { mp.release() }
                                            if (mediaPlayer === mp) mediaPlayer = null
                                            true
                                        }
                                        start()
                                    }
                                    val cachedDurationMs = runCatching { preparedPlayer.duration.toLong() }.getOrDefault(0L)
                                    val timings = estimateWordTimings(cleaned, cachedDurationMs)
                                    if (timings.isNotEmpty()) {
                                        cachedHighlightJob = audioIoScope.launch {
                                            try {
                                                while (isActive) {
                                                    val posMs = runCatching {
                                                        val mp = mediaPlayer
                                                        if (mp === preparedPlayer && mp.isPlaying) mp.currentPosition.toLong() else -1L
                                                    }.getOrDefault(-1L)
                                                    if (posMs < 0L) break
                                                    val active = timings.lastOrNull { posMs >= it.offsetMs } ?: timings.firstOrNull()
                                                    _cachedWordHighlight.value = active?.let { t ->
                                                        SpokenWordHighlight(
                                                            spokenText = cleaned,
                                                            startChar = t.startChar,
                                                            endChar = t.endChar
                                                        )
                                                    }
                                                    delay(40L)
                                                }
                                            } finally {
                                                if (_cachedWordHighlight.value?.spokenText == cleaned) {
                                                    _cachedWordHighlight.value = null
                                                }
                                            }
                                        }
                                    }
                                } catch (ce: CancellationException) {
                                    runCatching { preparedPlayer.release() }
                                    throw ce
                                } catch (t: Throwable) {
                                    runCatching { preparedPlayer.release() }
                                    AppErrorReporter.report(
                                        domain = ErrorDomain.SPEECH_AUDIO,
                                        code = "ERR-SPEECH-CACHE-PLAY",
                                        operation = "SpeechManager.speak(MediaPlayer.start)",
                                        throwable = t,
                                        userMessage = "Falha ao iniciar áudio do cache.",
                                        severity = ErrorSeverity.WARN
                                    )
                                }
                            }
                            return@launch
                        }
                    }
                }
                // Motor Híbrido (Cache LRU 50MB -> Online Google/Azure/Gemini -> Piper Offline -> Android TextToSpeech)
                hybridTtsRouter.speak(cleaned, localeTag, speedOverride = rateOverride?.coerceIn(0.5f, 2.0f))
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppErrorReporter.report(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-SPEECH-SPEAK",
                    operation = "SpeechManager.speak",
                    throwable = t,
                    userMessage = t.message ?: "Falha inesperada ao iniciar síntese de fala."
                )
            }
        }
    }

    fun onTrimMemory(level: Int) {
        hybridTtsRouter.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            ttsAudioCache.trimMemory()
        }
    }

    internal fun commitSynthesizedFileToCache(cacheKey: String, tempFile: File): Boolean {
        if (!tempFile.exists() || tempFile.length() <= 0L) {
            runCatching { tempFile.delete() }
            return false
        }
        return runCatching {
            val bytes = tempFile.readBytes()
            tempFile.delete()
            if (bytes.isEmpty()) return false
            ttsAudioCache.saveAudio(cacheKey, bytes)
            true
        }.getOrElse {
            runCatching { tempFile.delete() }
            false
        }
    }

    /**
     * Mede o tempo em milissegundos para recuperar uma amostra de áudio do cache LRU (meta < 100 ms).
     */
    fun measureCachedAudioLatencyMs(text: String, rate: Float = 1.0f): Long {
        val key = TtsAudioCache.computeKey(text.trim(), rate, locale = _activeLocale.value)
        val start = System.nanoTime()
        val file = ttsAudioCache.getAudio(key)
        val durationNs = System.nanoTime() - start
        return if (file != null) (durationNs / 1_000_000L).coerceAtLeast(0L) else -1L
    }

    private fun cancelPendingHandsFreeResume() {
        pendingListeningRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingListeningRunnable = null
    }

    private fun scheduleHandsFreeResume(delayMs: Long) {
        cancelPendingHandsFreeResume()
        val runnable = Runnable {
            if (isHandsFreeMode && !isAiProcessing) {
                startListening(onSpeechResultListener ?: {})
            }
        }
        pendingListeningRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    fun notifyAiProcessing(isProcessing: Boolean) {
        isAiProcessing = isProcessing
        if (isProcessing) {
            cancelPendingHandsFreeResume()
            stopListening()
        }
    }

    fun stopSpeaking() {
        cachedPlaybackJob?.cancel()
        cachedPlaybackJob = null
        cachedHighlightJob?.cancel()
        cachedHighlightJob = null
        _cachedWordHighlight.value = null
        runCatching {
            hybridTtsRouter.stopAll()
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
            tts?.stop()
        }
    }

    fun startListening(onResult: (String) -> Unit): Boolean {
        onSpeechResultListener = onResult
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            _isListening.value = false
            isHandsFreeMode = false
            return false
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _isListening.value = false
            isHandsFreeMode = false
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-SPEECH-UNAVAILABLE",
                operation = "SpeechManager.startListening",
                throwable = IllegalStateException("SpeechRecognizer indisponível neste dispositivo."),
                userMessage = "Reconhecimento de voz indisponível neste dispositivo.",
                severity = ErrorSeverity.WARN
            )
            return false
        }
        if (speechRecognizer == null) {
            setupRecognizer()
        }
        val recognizer = speechRecognizer
        if (recognizer == null) {
            _isListening.value = false
            isHandsFreeMode = false
            return false
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            if (_activeLocale.value.isNotBlank()) {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, _activeLocale.value)
            }
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        return runCatching {
            _isListening.value = true
            recognizer.startListening(intent)
            true
        }.getOrElse { err ->
            _isListening.value = false
            isHandsFreeMode = false
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-SPEECH-START-LISTENING",
                operation = "SpeechManager.startListening",
                throwable = err,
                userMessage = "Não foi possível iniciar o reconhecimento de voz no microfone.",
                metadata = mapOf("locale" to _activeLocale.value)
            )
            false
        }
    }

    private fun mapSpeechRecognizerError(error: Int): Triple<String, String, ErrorSeverity> = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> Triple(
            "AUDIO",
            "Falha na gravação de áudio do microfone.",
            ErrorSeverity.ERROR
        )
        SpeechRecognizer.ERROR_CLIENT -> Triple(
            "CLIENT",
            "Erro interno no cliente de reconhecimento de voz.",
            ErrorSeverity.WARN
        )
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> Triple(
            "PERMISSION",
            "Permissão de microfone (RECORD_AUDIO) ausente ou negada.",
            ErrorSeverity.ERROR
        )
        SpeechRecognizer.ERROR_NETWORK -> Triple(
            "NETWORK",
            "Erro de rede no serviço de reconhecimento de voz.",
            ErrorSeverity.WARN
        )
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> Triple(
            "NETWORK_TIMEOUT",
            "Tempo esgotado de rede no serviço de reconhecimento de voz.",
            ErrorSeverity.WARN
        )
        SpeechRecognizer.ERROR_NO_MATCH -> Triple(
            "NO_MATCH",
            "Nenhuma fala reconhecida no trecho capturado.",
            ErrorSeverity.WARN
        )
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> Triple(
            "BUSY",
            "Serviço de reconhecimento de voz ocupado.",
            ErrorSeverity.WARN
        )
        SpeechRecognizer.ERROR_SERVER -> Triple(
            "SERVER",
            "Erro no servidor do motor de reconhecimento de voz.",
            ErrorSeverity.WARN
        )
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> Triple(
            "TIMEOUT",
            "Nenhuma entrada de voz detectada dentro do tempo esperado.",
            ErrorSeverity.WARN
        )
        else -> Triple(
            "CODE_$error",
            "Erro desconhecido no SpeechRecognizer (código $error).",
            ErrorSeverity.ERROR
        )
    }

    fun stopListening() {
        cancelPendingHandsFreeResume()
        runCatching { speechRecognizer?.stopListening() }
        _isListening.value = false
    }

    fun setHandsFree(enabled: Boolean, onResult: (String) -> Unit): Boolean {
        cancelPendingHandsFreeResume()
        isHandsFreeMode = enabled
        onSpeechResultListener = onResult
        return if (!enabled) {
            stopListening()
            true
        } else {
            val started = startListening(onResult)
            if (!started) {
                isHandsFreeMode = false
            }
            started
        }
    }

    fun destroy() {
        cancelPendingHandsFreeResume()
        cachedPlaybackJob?.cancel()
        cachedPlaybackJob = null
        audioIoScope.cancel()
        isHandsFreeMode = false
        _isListening.value = false
        runCatching {
            hybridTtsRouter.destroy()
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
            tts?.stop()
            tts?.shutdown()
        }
        runCatching {
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }
}
