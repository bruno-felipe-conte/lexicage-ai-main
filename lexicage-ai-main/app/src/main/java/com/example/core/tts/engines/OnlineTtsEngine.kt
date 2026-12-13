package com.example.core.tts.engines

import com.example.core.tts.NetworkConnectivityChecker
import com.example.core.tts.OnlineTtsProvider
import com.example.core.tts.SpeechFormatter
import com.example.core.tts.SpokenWordTiming
import com.example.core.tts.TtsAudioOutput
import com.example.core.tts.TtsDiskCache
import com.example.core.tts.TtsLayer
import com.example.core.tts.TtsRequest
import com.example.core.tts.TtsSettings
import com.example.core.tts.TtsSettingsRepository
import com.example.core.tts.VoiceCatalog
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import com.example.data.llm.LlmSettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Camada 1 — Síntese Online Multi-Provedor (`POST /api/tts` ou BYOK Gemini direto).
 * Timeout estrito de 4,5s com salto 0ms para offline quando `hasValidatedInternet() == false`.
 */
class OnlineTtsEngine(
    private val context: android.content.Context,
    private val diskCache: TtsDiskCache,
    private val networkChecker: NetworkConnectivityChecker,
    private val settingsProvider: () -> TtsSettings,
    private val httpClient: OkHttpClient = defaultOkHttpClient(),
    private val geminiDirectBaseUrl: String = DEFAULT_GEMINI_BASE_URL
) : TtsEngine {

    override val layer: TtsLayer = TtsLayer.ONLINE
    private val inFlightCalls = ConcurrentHashMap.newKeySet<Call>()
    private val inFlightWebSockets = ConcurrentHashMap.newKeySet<WebSocket>()
    private val wordTimingsByCacheKey = ConcurrentHashMap<String, List<SpokenWordTiming>>()
    private val edgeFreeClient by lazy { EdgeNeuralTtsClient(httpClient, inFlightWebSockets) }

    internal fun cachedWordTimingsFor(cacheKey: String): List<SpokenWordTiming> =
        wordTimingsByCacheKey[cacheKey].orEmpty()

    companion object {
        const val HTTP_TIMEOUT_MS = 4_500L
        const val CONNECT_TIMEOUT_MS = 3_000L
        const val MAX_SENTENCE_CHARS = 1000
        private const val DEFAULT_GEMINI_BASE_URL = "https://generativelanguage.googleapis.com"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(HTTP_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .writeTimeout(HTTP_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .build()

        internal fun wrapPcm16AsWav(pcmBytes: ByteArray, sampleRate: Int = 24000, channels: Int = 1): ByteArray {
            val bitsPerSample = 16
            val byteRate = sampleRate * channels * (bitsPerSample / 8)
            val blockAlign = channels * (bitsPerSample / 8)
            val totalDataLen = pcmBytes.size
            val chunkSize = 36 + totalDataLen

            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(chunkSize)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16)
                putShort(1.toShort())
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign.toShort())
                putShort(bitsPerSample.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(totalDataLen)
            }.array()

            return ByteArrayOutputStream(44 + totalDataLen).apply {
                write(header)
                write(pcmBytes)
            }.toByteArray()
        }
    }

    override suspend fun synthesize(request: TtsRequest): TtsAudioOutput {
        if (!networkChecker.hasValidatedInternet()) {
            throw OfflineException("Sem conectividade validada (NET_CAPABILITY_VALIDATED).")
        }

        val cleanText = SpeechFormatter.sanitizeForSpeech(request.text).take(MAX_SENTENCE_CHARS)
        if (cleanText.isBlank()) {
            throw TtsEngineException(TtsLayer.ONLINE, "Texto vazio para síntese online.")
        }

        val settings = settingsProvider()
        val voiceId = request.voiceId.takeIf {
            VoiceCatalog.isVoiceCompatibleWithLocale(request.onlineProvider, it, request.locale)
        } ?: VoiceCatalog.resolveVoiceId(request.onlineProvider, settings.voiceId, request.locale)
        val effectiveSpeed = request.speed.coerceIn(0.8f, 1.5f)
        val effectiveStylePrompt = request.stylePrompt.ifBlank { settings.geminiStylePrompt }
        val isChirp3 = request.onlineProvider == OnlineTtsProvider.GOOGLE_CLOUD && VoiceCatalog.isChirp3HdVoice(voiceId)
        val applyPlayerSpeed = isChirp3 || request.onlineProvider == OnlineTtsProvider.GEMINI
        val cacheKey = TtsDiskCache.computeKey(
            provider = request.onlineProvider.wireId,
            voiceId = voiceId,
            speed = effectiveSpeed,
            cleanSentence = cleanText,
            locale = request.locale,
            stylePrompt = effectiveStylePrompt
        )

        diskCache.get(cacheKey)?.let { hit ->
            return TtsAudioOutput.EncodedFile(
                file = hit,
                mimeType = mimeFromExtension(hit.extension),
                applyPlayerSpeed = applyPlayerSpeed,
                providerTag = request.onlineProvider.wireId,
                fromCache = true,
                wordTimings = wordTimingsByCacheKey[cacheKey].orEmpty()
            )
        }

        val proxyUrl = TtsSettingsRepository.normalizeProxyEndpoint(settings.proxyBaseUrl)
        if (proxyUrl.isBlank() && request.onlineProvider == OnlineTtsProvider.EDGE_FREE) {
            return withContext(Dispatchers.IO) {
                val res = edgeFreeClient.synthesize(
                    text = cleanText,
                    voiceId = voiceId,
                    locale = request.locale,
                    speed = effectiveSpeed
                )
                val cachedFile = diskCache.putAtomic(cacheKey, "mp3", res.audioBytes)
                if (res.wordTimings.isNotEmpty()) {
                    wordTimingsByCacheKey[cacheKey] = res.wordTimings
                }
                TtsAudioOutput.EncodedFile(
                    file = cachedFile,
                    mimeType = res.mimeType,
                    applyPlayerSpeed = false,
                    providerTag = OnlineTtsProvider.EDGE_FREE.wireId,
                    fromCache = false,
                    wordTimings = res.wordTimings
                )
            }
        }
        return withTimeout(HTTP_TIMEOUT_MS) {
            withContext(Dispatchers.IO) {
                if (proxyUrl.isNotBlank()) {
                    callUnifiedProxy(
                        endpointUrl = proxyUrl,
                        authToken = settings.proxyAuthToken,
                        provider = request.onlineProvider,
                        text = cleanText,
                        voiceId = voiceId,
                        speed = effectiveSpeed,
                        stylePrompt = request.stylePrompt.ifBlank { settings.geminiStylePrompt },
                        locale = request.locale,
                        cacheKey = cacheKey,
                        applyPlayerSpeed = applyPlayerSpeed
                    )
                } else if (request.onlineProvider == OnlineTtsProvider.GEMINI) {
                    callDirectGeminiTts(
                        text = cleanText,
                        voiceId = voiceId,
                        stylePrompt = request.stylePrompt.ifBlank { settings.geminiStylePrompt },
                        locale = request.locale,
                        cacheKey = cacheKey,
                        applyPlayerSpeed = applyPlayerSpeed
                    )
                } else {
                    val err = TtsEngineException(
                        TtsLayer.ONLINE,
                        "Backend Proxy (/api/tts) não configurado para ${request.onlineProvider.displayName}."
                    )
                    AppErrorReporter.report(
                        domain = ErrorDomain.SPEECH_AUDIO,
                        code = "ERR-TTS-PROXY-UNCONFIGURED",
                        operation = "OnlineTtsEngine.synthesize",
                        throwable = err,
                        userMessage = err.message ?: "Proxy TTS não configurado.",
                        severity = ErrorSeverity.WARN,
                        metadata = mapOf("provider" to request.onlineProvider.wireId)
                    )
                    throw err
                }
            }
        }
    }

    private suspend fun executeHttpCall(request: Request): Response {
        val call = httpClient.newCall(request)
        inFlightCalls.add(call)
        val completionHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause != null) {
                runCatching { call.cancel() }
            }
        }
        return try {
            call.execute()
        } catch (ioe: IOException) {
            if (call.isCanceled()) {
                throw CancellationException("OnlineTtsEngine cancelado via stop().", ioe)
            }
            throw ioe
        } finally {
            completionHandle?.dispose()
            inFlightCalls.remove(call)
        }
    }

    private suspend fun callUnifiedProxy(
        endpointUrl: String,
        authToken: String,
        provider: OnlineTtsProvider,
        text: String,
        voiceId: String,
        speed: Float,
        stylePrompt: String,
        locale: String,
        cacheKey: String,
        applyPlayerSpeed: Boolean
    ): TtsAudioOutput.EncodedFile {
        if (!TtsSettingsRepository.isValidProxyUrl(endpointUrl)) {
            val err = TtsEngineException(TtsLayer.ONLINE, "URL do proxy inválida (use https://).")
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-PROXY-URL",
                operation = "OnlineTtsEngine.callUnifiedProxy",
                throwable = err,
                userMessage = err.message ?: "URL do proxy inválida.",
                severity = ErrorSeverity.WARN
            )
            throw err
        }
        val json = JSONObject().apply {
            put("provider", provider.wireId)
            put("text", text)
            put("voiceId", voiceId)
            put("speed", speed.toDouble())
            if (stylePrompt.isNotBlank() && provider == OnlineTtsProvider.GEMINI) {
                put("stylePrompt", stylePrompt)
            }
            put("locale", locale)
        }

        val reqBuilder = Request.Builder()
            .url(endpointUrl)
            .post(json.toString().toRequestBody(JSON_MEDIA_TYPE))
        if (authToken.isNotBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer ${authToken.trim()}")
        }

        try {
            executeHttpCall(reqBuilder.build()).use { response ->
                if (!response.isSuccessful) {
                    val err = TtsEngineException(
                        TtsLayer.ONLINE,
                        "Proxy TTS retornou HTTP ${response.code}"
                    )
                    AppErrorReporter.report(
                        domain = ErrorDomain.SPEECH_AUDIO,
                        code = "ERR-TTS-PROXY-HTTP",
                        operation = "OnlineTtsEngine.callUnifiedProxy",
                        throwable = err,
                        userMessage = "Backend Proxy TTS retornou HTTP ${response.code}.",
                        severity = ErrorSeverity.WARN,
                        metadata = mapOf("httpCode" to response.code.toString(), "provider" to provider.wireId)
                    )
                    throw err
                }
                val bytes = response.body?.bytes()
                    ?.takeIf { it.isNotEmpty() }
                    ?: run {
                        val err = TtsEngineException(TtsLayer.ONLINE, "Proxy TTS retornou áudio vazio.")
                        AppErrorReporter.report(
                            domain = ErrorDomain.SPEECH_AUDIO,
                            code = "ERR-TTS-PROXY-HTTP",
                            operation = "OnlineTtsEngine.callUnifiedProxy",
                            throwable = err,
                            userMessage = err.message ?: "Áudio vazio no Proxy TTS.",
                            severity = ErrorSeverity.WARN
                        )
                        throw err
                    }
                val contentType = response.header("Content-Type") ?: "audio/ogg"
                val providerHeader = response.header("X-TTS-Provider") ?: provider.wireId
                val ext = TtsDiskCache.extensionForMime(contentType)
                val cachedFile = diskCache.putAtomic(cacheKey, ext, bytes)
                return TtsAudioOutput.EncodedFile(
                    file = cachedFile,
                    mimeType = contentType.substringBefore(';').trim(),
                    applyPlayerSpeed = applyPlayerSpeed,
                    providerTag = providerHeader,
                    fromCache = false
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: TtsEngineException) {
            throw t
        } catch (t: Exception) {
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-PROXY-NET",
                operation = "OnlineTtsEngine.callUnifiedProxy",
                throwable = t,
                userMessage = "Falha de rede ao consultar Backend Proxy TTS.",
                severity = ErrorSeverity.WARN,
                metadata = mapOf("provider" to provider.wireId)
            )
            throw TtsEngineException(TtsLayer.ONLINE, "Falha de rede no proxy TTS: ${t.message}", t)
        }
    }

    private suspend fun callDirectGeminiTts(
        text: String,
        voiceId: String,
        stylePrompt: String,
        locale: String,
        cacheKey: String,
        applyPlayerSpeed: Boolean
    ): TtsAudioOutput.EncodedFile {
        val geminiKey = LlmSettingsRepository.load(context)?.geminiApiKey?.trim().orEmpty()
        if (geminiKey.isBlank()) {
            val err = TtsEngineException(
                TtsLayer.ONLINE,
                "Configure sua chave Gemini ou a URL do Backend Proxy para TTS online."
            )
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-GEMINI-KEY",
                operation = "OnlineTtsEngine.callDirectGeminiTts",
                throwable = err,
                userMessage = err.message ?: "Chave Gemini ou Proxy não configurada.",
                severity = ErrorSeverity.WARN
            )
            throw err
        }

        val prompt = if (stylePrompt.isNotBlank()) {
            "$stylePrompt: $text"
        } else {
            "Read naturally in $locale: $text"
        }

        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseModalities", JSONArray().put("AUDIO"))
                    put(
                        "speechConfig",
                        JSONObject().put(
                            "voiceConfig",
                            JSONObject().put(
                                "prebuiltVoiceConfig",
                                JSONObject().put("voiceName", voiceId.ifBlank { "Kore" })
                            )
                        )
                    )
                }
            )
        }

        val url = "${geminiDirectBaseUrl.trimEnd('/')}/v1beta/models/gemini-2.5-flash-preview-tts:generateContent"
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", geminiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        try {
            executeHttpCall(request).use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val err = TtsEngineException(
                        TtsLayer.ONLINE,
                        "Gemini Native TTS retornou HTTP ${response.code}"
                    )
                    AppErrorReporter.report(
                        domain = ErrorDomain.SPEECH_AUDIO,
                        code = "ERR-TTS-GEMINI-HTTP",
                        operation = "OnlineTtsEngine.callDirectGeminiTts",
                        throwable = err,
                        userMessage = "Gemini Native TTS retornou HTTP ${response.code}.",
                        severity = ErrorSeverity.WARN,
                        metadata = mapOf("httpCode" to response.code.toString())
                    )
                    throw err
                }
                val root = JSONObject(rawBody)
                val inlineData = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optJSONObject("inlineData")
                    ?: run {
                        val err = TtsEngineException(TtsLayer.ONLINE, "Resposta Gemini TTS sem inlineData.")
                        AppErrorReporter.report(
                            domain = ErrorDomain.SPEECH_AUDIO,
                            code = "ERR-TTS-GEMINI-PARSE",
                            operation = "OnlineTtsEngine.callDirectGeminiTts",
                            throwable = err,
                            userMessage = err.message ?: "Resposta Gemini TTS sem áudio.",
                            severity = ErrorSeverity.WARN
                        )
                        throw err
                    }

                val b64 = inlineData.optString("data")
                if (b64.isBlank()) {
                    val err = TtsEngineException(TtsLayer.ONLINE, "Áudio base64 vazio no Gemini TTS.")
                    AppErrorReporter.report(
                        domain = ErrorDomain.SPEECH_AUDIO,
                        code = "ERR-TTS-GEMINI-PARSE",
                        operation = "OnlineTtsEngine.callDirectGeminiTts",
                        throwable = err,
                        userMessage = err.message ?: "Áudio Gemini TTS vazio.",
                        severity = ErrorSeverity.WARN
                    )
                    throw err
                }
                val mimeType = inlineData.optString("mimeType", "audio/L16;rate=24000")
                val decoded = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)

                val (finalBytes, normalizedMime) = if (mimeType.contains("L16", ignoreCase = true) ||
                    mimeType.contains("pcm", ignoreCase = true)
                ) {
                    val sampleRate = Regex("rate=(\\d+)").find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: 24000
                    wrapPcm16AsWav(decoded, sampleRate = sampleRate) to "audio/wav"
                } else {
                    decoded to mimeType.substringBefore(';').trim()
                }

                val ext = TtsDiskCache.extensionForMime(normalizedMime)
                val cachedFile = diskCache.putAtomic(cacheKey, ext, finalBytes)
                return TtsAudioOutput.EncodedFile(
                    file = cachedFile,
                    mimeType = normalizedMime,
                    applyPlayerSpeed = applyPlayerSpeed,
                    providerTag = OnlineTtsProvider.GEMINI.wireId,
                    fromCache = false
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: TtsEngineException) {
            throw t
        } catch (t: Exception) {
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-GEMINI-PARSE",
                operation = "OnlineTtsEngine.callDirectGeminiTts",
                throwable = t,
                userMessage = "Falha ao processar Gemini Native TTS.",
                severity = ErrorSeverity.WARN
            )
            throw TtsEngineException(TtsLayer.ONLINE, "Falha ao processar Gemini Native TTS: ${t.message}", t)
        }
    }

    private fun mimeFromExtension(ext: String): String = when (ext.lowercase()) {
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        else -> "audio/ogg"
    }

    override fun stop() {
        val active = inFlightCalls.toList()
        inFlightCalls.clear()
        active.forEach { call -> runCatching { call.cancel() } }
        val activeWs = inFlightWebSockets.toList()
        inFlightWebSockets.clear()
        activeWs.forEach { ws -> runCatching { ws.cancel() } }
    }

    override fun release() {
        stop()
    }
}
