package com.example.core.tts.engines

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.core.tts.SpeechFormatter
import com.example.core.tts.SpokenWordHighlight
import com.example.core.tts.TtsAudioOutput
import com.example.core.tts.TtsLayer
import com.example.core.tts.TtsRequest
import com.example.core.tts.VoiceCatalog
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

interface SystemTtsAdapter {
    suspend fun speakAndAwait(text: String, locale: Locale, speed: Float): Boolean
    fun setPreferredLocale(locale: Locale): Boolean
    fun stop()
    fun shutdown()
}

/**
 * Camada 3 — Fallback de emergência usando `android.speech.tts.TextToSpeech` do sistema.
 * Inicializado sob demanda, filtrando vozes pelo idioma ativo e ordenando por qualidade + modo offline.
 */
class SystemTtsEngine(
    private val adapter: SystemTtsAdapter
) : TtsEngine {

    constructor(
        context: Context,
        onWordHighlight: (SpokenWordHighlight?) -> Unit = {}
    ) : this(AndroidSystemTtsAdapter(context, onWordHighlight))

    override val layer: TtsLayer = TtsLayer.SYSTEM_TTS

    companion object {
        fun pickBestVoice(voices: Collection<Voice>, targetLocale: Locale, preferOffline: Boolean = true): Voice? {
            if (voices.isEmpty()) return null
            val installedVoices = voices.filterNot { voice ->
                runCatching {
                    voice.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true
                }.getOrDefault(false)
            }
            if (installedVoices.isEmpty()) return null

            val targetLang = targetLocale.language.lowercase(Locale.ROOT)
            val targetCountry = targetLocale.country.lowercase(Locale.ROOT)

            val exactMatches = installedVoices.filter {
                it.locale?.language?.lowercase(Locale.ROOT) == targetLang &&
                    it.locale?.country?.lowercase(Locale.ROOT) == targetCountry
            }
            val langMatches = exactMatches.ifEmpty {
                installedVoices.filter { it.locale?.language?.lowercase(Locale.ROOT) == targetLang }
            }
            if (langMatches.isEmpty()) return null

            return langMatches.sortedWith(
                compareByDescending<Voice> { if (preferOffline) !it.isNetworkConnectionRequired else false }
                    .thenByDescending { it.quality }
                    .thenBy { it.latency }
            ).firstOrNull()
        }
    }

    fun prepareUtterance(request: TtsRequest): TtsAudioOutput.HandledBySystemTts {
        val cleanText = SpeechFormatter.sanitizeForSpeech(request.text)
        if (cleanText.isBlank()) {
            throw TtsEngineException(TtsLayer.SYSTEM_TTS, "Texto vazio para TextToSpeech do sistema.")
        }
        val localeTag = VoiceCatalog.normalizeLocaleTag(request.locale)
        val locale = Locale.forLanguageTag(localeTag)
        val speed = request.speed.coerceIn(0.8f, 1.5f)
        return TtsAudioOutput.HandledBySystemTts(
            deferredPlay = {
                val ok = adapter.speakAndAwait(cleanText, locale, speed)
                if (!ok) {
                    throw TtsEngineException(TtsLayer.SYSTEM_TTS, "TextToSpeech nativo falhou ao sintetizar.")
                }
            }
        )
    }

    override suspend fun synthesize(request: TtsRequest): TtsAudioOutput {
        val prepared = prepareUtterance(request)
        prepared.deferredPlay?.invoke()
        return TtsAudioOutput.HandledBySystemTts(providerTag = prepared.providerTag)
    }

    fun setPreferredLocale(locale: Locale): Boolean = adapter.setPreferredLocale(locale)

    override fun stop() {
        adapter.stop()
    }

    override fun release() {
        adapter.shutdown()
    }
}

internal class AndroidSystemTtsAdapter(
    context: Context,
    private val onWordHighlight: (SpokenWordHighlight?) -> Unit = {}
) : SystemTtsAdapter {
    private val appContext = context.applicationContext
    private val initMutex = Mutex()

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var isInitialized: Boolean = false

    private val utteranceWaiters = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val utteranceTexts = ConcurrentHashMap<String, String>()

    private val utteranceListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
            val text = utteranceId?.let { utteranceTexts[it] } ?: return
            if (start in 0 until end && end <= text.length) {
                onWordHighlight(SpokenWordHighlight(spokenText = text, startChar = start, endChar = end))
            }
        }

        override fun onDone(utteranceId: String?) {
            utteranceId?.let {
                utteranceTexts.remove(it)
                onWordHighlight(null)
                utteranceWaiters.remove(it)?.complete(true)
            }
        }

        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            utteranceId?.let {
                utteranceTexts.remove(it)
                onWordHighlight(null)
                utteranceWaiters.remove(it)?.complete(interrupted)
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-SYSTEM-UTTERANCE",
                operation = "AndroidSystemTtsAdapter.onError",
                throwable = IllegalStateException("Falha na reprodução do TextToSpeech nativo (utterance=$utteranceId)."),
                userMessage = "O sintetizador nativo do Android falhou ao reproduzir a frase."
            )
            utteranceId?.let {
                utteranceTexts.remove(it)
                onWordHighlight(null)
                utteranceWaiters.remove(it)?.complete(false)
            }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-SYSTEM-UTTERANCE",
                operation = "AndroidSystemTtsAdapter.onError($errorCode)",
                throwable = IllegalStateException("Falha na reprodução do TextToSpeech nativo (errorCode=$errorCode, utterance=$utteranceId)."),
                userMessage = "O sintetizador nativo do Android retornou erro ($errorCode).",
                metadata = mapOf("errorCode" to errorCode.toString())
            )
            utteranceId?.let {
                utteranceTexts.remove(it)
                onWordHighlight(null)
                utteranceWaiters.remove(it)?.complete(false)
            }
        }
    }

    private suspend fun ensureReady(): TextToSpeech? = initMutex.withLock {
        val current = tts
        if (current != null && isInitialized) {
            return@withLock current
        }
        if (current != null && !isInitialized) {
            runCatching { current.shutdown() }
            tts = null
            isInitialized = false
        }

        val deferred = CompletableDeferred<Boolean>()
        val created = try {
            withContext(Dispatchers.Main.immediate) {
                TextToSpeech(appContext) { status ->
                    deferred.complete(status == TextToSpeech.SUCCESS)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-SYSTEM-CREATE",
                operation = "AndroidSystemTtsAdapter.ensureReady",
                throwable = t,
                userMessage = "Não foi possível criar o cliente TextToSpeech do Android."
            )
            deferred.complete(false)
            return@withLock null
        }

        val ok = withTimeoutOrNull(6_000L) { deferred.await() } == true
        if (!ok) {
            runCatching { created.shutdown() }
            tts = null
            isInitialized = false
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-SYSTEM-INIT",
                operation = "AndroidSystemTtsAdapter.ensureReady",
                throwable = IllegalStateException("TextToSpeech OnInitListener não retornou SUCCESS em 6s."),
                userMessage = "Motor de voz nativo do Android não respondeu à inicialização."
            )
            return@withLock null
        }

        runCatching { created.setOnUtteranceProgressListener(utteranceListener) }
            .onFailure { err ->
                AppErrorReporter.report(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-TTS-SYSTEM-LISTENER",
                    operation = "AndroidSystemTtsAdapter.setOnUtteranceProgressListener",
                    throwable = err,
                    userMessage = "Falha ao registrar listener do TextToSpeech nativo.",
                    severity = ErrorSeverity.WARN
                )
            }
        tts = created
        isInitialized = true
        created
    }

    override suspend fun speakAndAwait(text: String, locale: Locale, speed: Float): Boolean {
        val engine = ensureReady() ?: return false
        applyVoiceAndLocale(engine, locale)
        runCatching { engine.setSpeechRate(speed) }
            .onFailure { err ->
                AppErrorReporter.report(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-TTS-SYSTEM-RATE",
                    operation = "AndroidSystemTtsAdapter.setSpeechRate",
                    throwable = err,
                    userMessage = "Falha ao ajustar velocidade do TextToSpeech.",
                    severity = ErrorSeverity.WARN
                )
            }

        val utteranceId = "lexicage_sys_${System.nanoTime()}"
        val done = CompletableDeferred<Boolean>()
        utteranceWaiters[utteranceId] = done
        utteranceTexts[utteranceId] = text

        val status = try {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        } catch (ce: CancellationException) {
            utteranceWaiters.remove(utteranceId)
            throw ce
        } catch (t: Throwable) {
            utteranceWaiters.remove(utteranceId)
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-SYSTEM-SPEAK",
                operation = "AndroidSystemTtsAdapter.speak",
                throwable = t,
                userMessage = "Falha ao enviar texto ao TextToSpeech nativo."
            )
            return false
        }

        if (status != TextToSpeech.SUCCESS) {
            utteranceWaiters.remove(utteranceId)
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-SYSTEM-SPEAK",
                operation = "AndroidSystemTtsAdapter.speak",
                throwable = IllegalStateException("TextToSpeech.speak retornou status=$status"),
                userMessage = "O motor TextToSpeech nativo rejeitou a síntese da frase.",
                metadata = mapOf("status" to status.toString(), "locale" to locale.toLanguageTag())
            )
            return false
        }

        return try {
            withTimeout(30_000L) { done.await() }
        } catch (ce: CancellationException) {
            utteranceWaiters.remove(utteranceId)
            if (ce is TimeoutCancellationException) {
                AppErrorReporter.report(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-TTS-SYSTEM-TIMEOUT",
                    operation = "AndroidSystemTtsAdapter.speakAndAwait",
                    throwable = ce,
                    userMessage = "Tempo esgotado aguardando término da fala no TextToSpeech nativo."
                )
                false
            } else {
                throw ce
            }
        } catch (t: Throwable) {
            utteranceWaiters.remove(utteranceId)
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-SYSTEM-AWAIT",
                operation = "AndroidSystemTtsAdapter.speakAndAwait",
                throwable = t,
                userMessage = "Erro aguardando reprodução no TextToSpeech nativo."
            )
            false
        } finally {
            utteranceTexts.remove(utteranceId)
            onWordHighlight(null)
        }
    }

    override fun setPreferredLocale(locale: Locale): Boolean {
        val engine = tts?.takeIf { isInitialized } ?: return false
        return applyVoiceAndLocale(engine, locale)
    }

    private fun applyVoiceAndLocale(engine: TextToSpeech, locale: Locale): Boolean {
        return try {
            val voices = runCatching { engine.voices }.getOrNull()
            val picked = if (!voices.isNullOrEmpty()) {
                SystemTtsEngine.pickBestVoice(voices, locale, preferOffline = true)
            } else {
                null
            }
            if (picked != null && engine.setVoice(picked) == TextToSpeech.SUCCESS) {
                return true
            }

            fun isLangSupported(code: Int): Boolean =
                code != TextToSpeech.LANG_MISSING_DATA && code != TextToSpeech.LANG_NOT_SUPPORTED

            if (isLangSupported(engine.setLanguage(locale))) {
                return true
            }
            val langOnly = Locale.forLanguageTag(locale.language)
            if (locale.language.isNotBlank() && isLangSupported(engine.setLanguage(langOnly))) {
                AppErrorReporter.report(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-TTS-SYSTEM-LOCALE",
                    operation = "AndroidSystemTtsAdapter.applyVoiceAndLocale",
                    throwable = IllegalStateException("Região ${locale.toLanguageTag()} indisponível; usando idioma base ${langOnly.language}."),
                    userMessage = "Voz regional ${locale.toLanguageTag()} indisponível; usando ${langOnly.language}.",
                    severity = ErrorSeverity.WARN
                )
                return true
            }
            val sysDefault = Locale.getDefault()
            if (isLangSupported(engine.setLanguage(sysDefault))) {
                AppErrorReporter.report(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-TTS-SYSTEM-LOCALE",
                    operation = "AndroidSystemTtsAdapter.applyVoiceAndLocale",
                    throwable = IllegalStateException("Idioma ${locale.toLanguageTag()} indisponível; fallback para ${sysDefault.toLanguageTag()}."),
                    userMessage = "Pacote de voz ${locale.toLanguageTag()} ausente; usando idioma padrão do aparelho.",
                    severity = ErrorSeverity.WARN
                )
                return true
            }
            val usFallback = isLangSupported(engine.setLanguage(Locale.US))
            if (!usFallback) {
                AppErrorReporter.report(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-TTS-SYSTEM-LOCALE",
                    operation = "AndroidSystemTtsAdapter.applyVoiceAndLocale",
                    throwable = IllegalStateException("Nenhum idioma compatível encontrado para ${locale.toLanguageTag()}."),
                    userMessage = "Nenhum pacote de voz compatível instalado no Android TTS.",
                    severity = ErrorSeverity.WARN
                )
            }
            usFallback
        } catch (t: Throwable) {
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-SYSTEM-LOCALE",
                operation = "AndroidSystemTtsAdapter.applyVoiceAndLocale",
                throwable = t,
                userMessage = "Erro ao selecionar idioma/voz do TextToSpeech nativo.",
                severity = ErrorSeverity.WARN
            )
            false
        }
    }

    override fun stop() {
        runCatching { tts?.stop() }
        utteranceWaiters.values.forEach { it.complete(true) }
        utteranceWaiters.clear()
    }

    override fun shutdown() {
        isInitialized = false
        stop()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
