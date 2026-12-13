package com.example.core.tts

import android.content.Context
import com.example.core.tts.download.PiperModelDownloadWorker
import com.example.core.tts.download.PiperModelStorageManager
import com.example.core.tts.engines.OfflineException
import com.example.core.tts.engines.OnlineTtsEngine
import com.example.core.tts.engines.PiperOfflineEngine
import com.example.core.tts.engines.SystemTtsEngine
import com.example.core.tts.engines.TtsEngine
import com.example.core.tts.engines.TtsEngineException
import com.example.core.tts.playback.AudioPlaybackAdapter
import com.example.core.tts.playback.AndroidAudioPlaybackAdapter
import com.example.core.tts.playback.UnifiedAudioPlayer
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import com.example.data.llm.LlmSettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Fachada pública única do pacote `com.example.core.tts` (ADR 0033).
 *
 * Orquestra:
 * 1) Sanitização (`SpeechFormatter`) + Buffer incremental de frases (`SentenceStreamBuffer`)
 * 2) Cache LRU em disco (`TtsDiskCache`, 50 MB)
 * 3) Camada 1 (`OnlineTtsEngine`, 4,5s, 0ms skip quando offline)
 * 4) Camada 2 (`PiperOfflineEngine`, Sherpa-ONNX com Lazy Load + TTL 60s + `onTrimMemory`)
 * 5) Camada 3 (`SystemTtsEngine`, fallback Android `TextToSpeech`)
 * 6) Player Unificado (`UnifiedAudioPlayer`, fila prefetch `Channel(2)`, AudioFocus e barge-in `< 100ms`).
 */
class HybridTtsRouter(
    context: Context,
    val diskCache: TtsDiskCache = TtsDiskCache(context),
    private val networkChecker: NetworkConnectivityChecker = AndroidNetworkValidator(context),
    val storageManager: PiperModelStorageManager = PiperModelStorageManager(context),
    onlineEngineOverride: TtsEngine? = null,
    piperEngineOverride: PiperOfflineEngine? = null,
    systemEngineOverride: SystemTtsEngine? = null,
    playbackAdapterOverride: AudioPlaybackAdapter? = null,
    private val onPlaybackFinished: () -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val hasOnlineEngineOverride = onlineEngineOverride != null
    @Volatile
    private var suppressPlaybackFinishedCallback = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sequenceCounter = AtomicLong(0L)
    private val streamBuffer = SentenceStreamBuffer()

    private val _settings = MutableStateFlow(TtsSettingsRepository.load(appContext))
    val settings: StateFlow<TtsSettings> = _settings.asStateFlow()

    private val _state = MutableStateFlow(
        TtsState(
            cacheSizeBytes = diskCache.currentSizeBytes(),
            piperStates = storageManager.snapshotInstallStates()
        )
    )
    val state: StateFlow<TtsState> = _state.asStateFlow()

    internal val onlineEngine: TtsEngine = onlineEngineOverride ?: OnlineTtsEngine(
        context = appContext,
        diskCache = diskCache,
        networkChecker = networkChecker,
        settingsProvider = { _settings.value }
    )

    internal val piperEngine: PiperOfflineEngine = piperEngineOverride ?: PiperOfflineEngine(
        context = appContext,
        storageManager = storageManager,
        onRamStateChanged = { loaded ->
            _state.update { it.copy(isPiperLoadedInRam = loaded) }
        }
    )

    internal val systemEngine: SystemTtsEngine = systemEngineOverride ?: SystemTtsEngine(
        context = appContext,
        onWordHighlight = { highlight ->
            _state.update { it.copy(activeWordHighlight = highlight) }
        }
    )

    private val audioPlayer: UnifiedAudioPlayer = UnifiedAudioPlayer(
        context = appContext,
        adapter = playbackAdapterOverride ?: AndroidAudioPlaybackAdapter(),
        onStopExternalEngines = {
            onlineEngine.stop()
            piperEngine.stop()
            systemEngine.stop()
        },
        onQueueDrained = {
            _state.update {
                it.copy(
                    isSpeaking = false,
                    activeLayer = TtsLayer.IDLE,
                    cacheSizeBytes = diskCache.currentSizeBytes(),
                    activeWordHighlight = null
                )
            }
            if (!suppressPlaybackFinishedCallback) {
                onPlaybackFinished()
            }
        },
        onPlaybackError = { err ->
            _state.update {
                it.copy(
                    isSpeaking = false,
                    activeLayer = TtsLayer.IDLE,
                    lastError = err.message ?: "Falha na síntese ou reprodução de áudio.",
                    activeWordHighlight = null
                )
            }
        },
        onWordHighlight = { highlight ->
            _state.update { it.copy(activeWordHighlight = highlight) }
        }
    )

    fun updateSettings(transform: (TtsSettings) -> TtsSettings) {
        val updated = transform(_settings.value)
        val coerced = updated.copy(speed = updated.speed.coerceIn(0.8f, 1.5f))
        _settings.value = coerced
        TtsSettingsRepository.save(appContext, coerced)
    }

    fun setMode(mode: TtsMode) {
        updateSettings { it.copy(mode = mode) }
    }

    fun setSpeed(speed: Float) {
        updateSettings { it.copy(speed = speed.coerceIn(0.8f, 1.5f)) }
    }

    fun setOnlineProvider(provider: OnlineTtsProvider, locale: String = com.example.core.language.NativeLanguage.BCP47_CODE) {
        updateSettings { current ->
            val currentVoices = VoiceCatalog.voicesFor(provider, locale)
            val keepVoice = currentVoices.any { it.id == current.voiceId }
            val nextVoice = if (keepVoice) current.voiceId else VoiceCatalog.defaultVoiceId(provider, locale)
            current.copy(onlineProvider = provider, voiceId = nextVoice)
        }
    }

    fun setVoiceId(voiceId: String) {
        updateSettings { it.copy(voiceId = voiceId.trim()) }
    }

    fun setGeminiStylePrompt(prompt: String) {
        updateSettings { it.copy(geminiStylePrompt = prompt.trim()) }
    }

    fun setProxyConfig(proxyUrl: String, authToken: String? = null): Boolean {
        if (!TtsSettingsRepository.isValidProxyUrl(proxyUrl)) {
            _state.update { it.copy(lastError = "URL de proxy deve usar https:// (ou loopback local).") }
            return false
        }
        updateSettings {
            it.copy(
                proxyBaseUrl = proxyUrl.trim(),
                proxyAuthToken = authToken ?: it.proxyAuthToken
            )
        }
        _state.update { it.copy(lastError = null) }
        return true
    }

    private fun resolveEffectiveLocale(locale: String): String {
        return com.example.core.language.LanguageCatalog.normalizeToBcp47(locale)
            ?: com.example.core.language.StudyLanguageSettings.getInstance(appContext).getTargetLanguageSync()
            ?: locale.trim().takeIf { it.isNotBlank() }
            ?: com.example.core.language.NativeLanguage.BCP47_CODE
    }

    fun speak(rawText: String, locale: String = "", speedOverride: Float? = null) {
        val clean = SpeechFormatter.sanitizeForSpeech(rawText)
        if (clean.isBlank()) {
            stopAll()
            return
        }
        stopAll()
        enqueueSentence(clean, resolveEffectiveLocale(locale), speedOverride = speedOverride)
    }

    fun appendStreamToken(token: String, locale: String = "") {
        val resolved = resolveEffectiveLocale(locale)
        val sentences = streamBuffer.appendToken(token)
        for (sentence in sentences) {
            enqueueSentence(sentence, resolved)
        }
    }

    fun flushStream(locale: String = "") {
        val remaining = streamBuffer.flush() ?: return
        enqueueSentence(remaining, resolveEffectiveLocale(locale))
    }

    fun testVoice(locale: String = com.example.core.language.NativeLanguage.BCP47_CODE) {
        speak(VoiceCatalog.testPhraseForLocale(locale), locale)
    }

    private fun enqueueSentence(sentence: String, locale: String, speedOverride: Float? = null) {
        val current = _settings.value
        val normalizedLocale = VoiceCatalog.normalizeLocaleTag(locale)
        val effectiveVoice = VoiceCatalog.resolveVoiceId(
            provider = current.onlineProvider,
            preferredVoiceId = current.voiceId,
            locale = normalizedLocale
        )
        val effectiveSpeed = (speedOverride ?: current.speed).coerceIn(0.5f, 2.0f)
        val req = TtsRequest(
            text = sentence,
            locale = normalizedLocale,
            mode = current.mode,
            onlineProvider = current.onlineProvider,
            voiceId = effectiveVoice,
            speed = effectiveSpeed,
            stylePrompt = current.geminiStylePrompt
        )
        _state.update { it.copy(isSpeaking = true, lastError = null) }
        audioPlayer.enqueue(
            UnifiedAudioPlayer.QueuedItem(
                sequenceId = sequenceCounter.incrementAndGet(),
                speed = req.speed,
                synthesizer = { synthesizeWithRouting(req, deferSystemPlayback = true) },
                spokenText = sentence,
                onResolvedLayer = { providerTag ->
                    _state.update { it.copy(activeProviderLabel = providerTag) }
                }
            )
        )
    }

    /**
     * Executa o roteamento estrito Cache LRU → Online (Camada 1) → Piper (Camada 2) → SystemTTS (Camada 3).
     * Exposto como `internal` para verificação direta em testes de queda de rede, modo avião e prefetch.
     */
    internal suspend fun synthesizeWithRouting(
        request: TtsRequest,
        deferSystemPlayback: Boolean = false
    ): TtsAudioOutput {
        val clean = SpeechFormatter.sanitizeForSpeech(request.text)
        val normalizedReq = request.copy(text = clean)
        val voiceId = VoiceCatalog.resolveVoiceId(
            provider = normalizedReq.onlineProvider,
            preferredVoiceId = normalizedReq.voiceId,
            locale = normalizedReq.locale
        )
        val cacheKey = TtsDiskCache.computeKey(
            provider = normalizedReq.onlineProvider.wireId,
            voiceId = voiceId,
            speed = normalizedReq.speed,
            cleanSentence = clean,
            locale = normalizedReq.locale,
            stylePrompt = normalizedReq.stylePrompt
        )

        diskCache.get(cacheKey)?.let { hit ->
            val applySpeed = (normalizedReq.onlineProvider == OnlineTtsProvider.GOOGLE_CLOUD &&
                VoiceCatalog.isChirp3HdVoice(voiceId)) ||
                normalizedReq.onlineProvider == OnlineTtsProvider.GEMINI
            val cachedTimings = (onlineEngine as? OnlineTtsEngine)?.cachedWordTimingsFor(cacheKey).orEmpty()
            _state.update {
                it.copy(
                    activeLayer = TtsLayer.CACHE,
                    activeProviderLabel = "${normalizedReq.onlineProvider.wireId} (cache)",
                    cacheSizeBytes = diskCache.currentSizeBytes()
                )
            }
            return TtsAudioOutput.EncodedFile(
                file = hit,
                mimeType = when (hit.extension.lowercase()) {
                    "mp3" -> "audio/mpeg"
                    "wav" -> "audio/wav"
                    else -> "audio/ogg"
                },
                applyPlayerSpeed = applySpeed,
                providerTag = normalizedReq.onlineProvider.wireId,
                fromCache = true,
                wordTimings = cachedTimings
            )
        }

        // Camada 1: Online (apenas se != OFFLINE_ONLY, rede validada E provedor/proxy configurado; caso contrário 0ms)
        val currentSettings = _settings.value
        val onlineConfigured = isOnlineLayerConfigured(currentSettings, normalizedReq.onlineProvider)
        if (normalizedReq.mode != TtsMode.OFFLINE_ONLY && networkChecker.hasValidatedInternet()) {
            if (onlineConfigured || normalizedReq.mode == TtsMode.ONLINE_ONLY) {
                try {
                    val output = onlineEngine.synthesize(normalizedReq)
                    _state.update {
                        it.copy(
                            activeLayer = TtsLayer.ONLINE,
                            activeProviderLabel = normalizedReq.onlineProvider.displayName,
                            cacheSizeBytes = diskCache.currentSizeBytes(),
                            lastError = null
                        )
                    }
                    return output
                } catch (ce: CancellationException) {
                    throw ce
                } catch (err: Throwable) {
                    if (normalizedReq.mode == TtsMode.ONLINE_ONLY) {
                        AppErrorReporter.report(
                            domain = ErrorDomain.SPEECH_AUDIO,
                            code = "ERR-TTS-ONLINE-ONLY",
                            operation = "HybridTtsRouter.synthesizeWithRouting",
                            throwable = err,
                            userMessage = err.message ?: "Modo Apenas Online falhou."
                        )
                        _state.update { it.copy(lastError = err.message ?: "Falha na síntese online.") }
                        throw err
                    }
                    AppErrorReporter.report(
                        domain = ErrorDomain.SPEECH_AUDIO,
                        code = "ERR-TTS-ONLINE-FALLBACK",
                        operation = "HybridTtsRouter.synthesizeWithRouting",
                        throwable = err,
                        userMessage = "Voz online indisponível; alternando para voz offline.",
                        severity = ErrorSeverity.WARN
                    )
                }
            }
        } else if (normalizedReq.mode == TtsMode.ONLINE_ONLY) {
            val offlineErr = OfflineException("Modo Apenas Online exige conexão ativa.")
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-OFFLINE-GATE",
                operation = "HybridTtsRouter.synthesizeWithRouting",
                throwable = offlineErr,
                userMessage = offlineErr.message ?: "Sem internet para Modo Apenas Online."
            )
            _state.update { it.copy(lastError = offlineErr.message) }
            throw offlineErr
        }

        // Camada 2: Offline Neural Piper (Sherpa-ONNX)
        val piperInstalled = piperEngine.isModelInstalledFor(normalizedReq.locale)
        if (piperInstalled) {
            try {
                val output = piperEngine.synthesize(normalizedReq)
                _state.update {
                    it.copy(
                        activeLayer = TtsLayer.PIPER_OFFLINE,
                        activeProviderLabel = "Piper Offline",
                        isPiperLoadedInRam = piperEngine.isLoadedInRam(),
                        lastError = null
                    )
                }
                return output
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                AppErrorReporter.report(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-TTS-PIPER-FALLBACK",
                    operation = "HybridTtsRouter.synthesizeWithRouting",
                    throwable = err,
                    userMessage = "Piper offline falhou; usando voz nativa do Android.",
                    severity = ErrorSeverity.WARN
                )
            }
        }

        // Camada 3: Fallback de emergência nativo (android.speech.tts.TextToSpeech)
        _state.update {
            it.copy(
                activeLayer = TtsLayer.SYSTEM_TTS,
                activeProviderLabel = "Android TextToSpeech"
            )
        }
        return try {
            val output = if (deferSystemPlayback) {
                systemEngine.prepareUtterance(normalizedReq)
            } else {
                systemEngine.synthesize(normalizedReq)
            }
            output.also {
                _state.update { it.copy(lastError = null) }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            val msg = err.message ?: "Falha no motor TextToSpeech nativo do Android."
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-SYSTEM-FINAL",
                operation = "HybridTtsRouter.synthesizeWithRouting",
                throwable = err,
                userMessage = msg,
                metadata = mapOf("locale" to normalizedReq.locale, "mode" to normalizedReq.mode.name)
            )
            _state.update {
                it.copy(
                    isSpeaking = false,
                    activeLayer = TtsLayer.IDLE,
                    lastError = msg
                )
            }
            throw err
        }
    }

    private fun isOnlineLayerConfigured(settings: TtsSettings, provider: OnlineTtsProvider): Boolean {
        if (hasOnlineEngineOverride) return true
        if (provider == OnlineTtsProvider.EDGE_FREE) return true
        if (TtsSettingsRepository.normalizeProxyEndpoint(settings.proxyBaseUrl).isNotBlank()) return true
        if (provider == OnlineTtsProvider.GEMINI) {
            val storedKey = runCatching {
                LlmSettingsRepository.load(appContext)?.geminiApiKey?.trim().orEmpty()
            }.getOrDefault("")
            if (storedKey.isNotBlank()) return true
        }
        return false
    }

    suspend fun prefetchSentence(rawText: String, locale: String = "") {
        val clean = SpeechFormatter.sanitizeForSpeech(rawText)
        if (clean.isBlank()) return
        val current = _settings.value
        if (current.mode == TtsMode.OFFLINE_ONLY ||
            !networkChecker.hasValidatedInternet() ||
            !isOnlineLayerConfigured(current, current.onlineProvider)
        ) return
        val req = TtsRequest(
            text = clean,
            locale = VoiceCatalog.normalizeLocaleTag(resolveEffectiveLocale(locale)),
            mode = current.mode,
            onlineProvider = current.onlineProvider,
            voiceId = current.voiceId,
            speed = current.speed,
            stylePrompt = current.geminiStylePrompt
        )
        try {
            onlineEngine.synthesize(req)
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-PREFETCH",
                operation = "HybridTtsRouter.prefetchSentence",
                throwable = err,
                userMessage = "Falha no prefetch de áudio online.",
                severity = ErrorSeverity.WARN
            )
        }
        _state.update { it.copy(cacheSizeBytes = diskCache.currentSizeBytes()) }
    }

    fun startPiperDownload(locale: String): Boolean {
        val resolvedLocale = resolveEffectiveLocale(locale)
        val spec = PiperVoiceResolver.recommendedModelFor(resolvedLocale)
            ?: VoiceCatalog.piperModelForLocaleOrNull(resolvedLocale)
            ?: return false
        _state.update { state ->
            state.copy(piperStates = state.piperStates + (spec.id to PiperInstallState.Downloading(0)))
        }
        val enqueued = PiperModelDownloadWorker.enqueue(appContext, spec)
        if (enqueued) {
            scope.launch {
                try {
                    PiperModelDownloadWorker.observeProgressFlow(appContext, spec.id).collect { infos ->
                        val mapped = PiperModelDownloadWorker.mapWorkInfosToState(infos, spec, storageManager)
                        _state.update { st -> st.copy(piperStates = st.piperStates + (spec.id to mapped)) }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (err: Throwable) {
                    AppErrorReporter.report(
                        domain = ErrorDomain.SPEECH_AUDIO,
                        code = "ERR-TTS-PIPER-OBSERVE",
                        operation = "HybridTtsRouter.startPiperDownload",
                        throwable = err,
                        userMessage = "Falha ao acompanhar progresso do download Piper.",
                        severity = ErrorSeverity.WARN
                    )
                }
            }
        }
        return enqueued
    }

    fun removePiperModel(locale: String) {
        val spec = VoiceCatalog.piperModelForLocaleOrNull(locale) ?: return
        PiperModelDownloadWorker.cancel(appContext, spec.id)
        piperEngine.release()
        storageManager.deleteModel(spec.id)
        refreshStorageStates()
    }

    fun refreshStorageStates() {
        _state.update {
            it.copy(
                cacheSizeBytes = diskCache.currentSizeBytes(),
                isPiperLoadedInRam = piperEngine.isLoadedInRam(),
                piperStates = storageManager.snapshotInstallStates()
            )
        }
    }

    fun clearCache() {
        diskCache.clear()
        _state.update { it.copy(cacheSizeBytes = 0L) }
    }

    fun setPreferredLocale(locale: Locale): Boolean = systemEngine.setPreferredLocale(locale)

    fun onTrimMemory(level: Int) {
        piperEngine.onTrimMemory(level)
        _state.update { it.copy(isPiperLoadedInRam = piperEngine.isLoadedInRam()) }
    }

    fun stopAll() {
        streamBuffer.clear()
        suppressPlaybackFinishedCallback = true
        try {
            audioPlayer.stopAll()
        } finally {
            suppressPlaybackFinishedCallback = false
        }
        _state.update { it.copy(isSpeaking = false, activeLayer = TtsLayer.IDLE, activeWordHighlight = null) }
    }

    fun destroy() {
        stopAll()
        audioPlayer.destroy()
        onlineEngine.release()
        piperEngine.release()
        systemEngine.release()
    }
}
