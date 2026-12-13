package com.example.core.tts.engines

import com.example.core.tts.OnlineTtsProvider
import com.example.core.tts.SpokenWordTiming
import com.example.core.tts.TtsLayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Cliente nativo Android para o motor gratuito Microsoft Edge Neural TTS (equivalente ao `msedge-tts`
 * usado no NexoMente), com geração de token `Sec-MS-GEC v2`, síntese MP3 24kHz e extração de
 * eventos `WordBoundary` para iluminação palavra a palavra (Karaoke).
 */
class EdgeNeuralTtsClient(
    private val httpClient: OkHttpClient,
    private val activeSockets: MutableSet<WebSocket> = ConcurrentHashMap.newKeySet()
) {

    data class EdgeSynthResult(
        val audioBytes: ByteArray,
        val mimeType: String = "audio/mpeg",
        val wordTimings: List<SpokenWordTiming> = emptyList()
    )

    suspend fun synthesize(
        text: String,
        voiceId: String,
        locale: String,
        speed: Float
    ): EdgeSynthResult {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            throw TtsEngineException(TtsLayer.ONLINE, "Texto vazio para Voz Neural Gratuita.")
        }
        return withTimeout(SYNTHESIS_TIMEOUT_MS) {
            try {
                synthesizeAttempt(cleanText, voiceId, locale, speed, retryClockOn403 = true)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: TtsEngineException) {
                throw t
            } catch (t: Throwable) {
                throw TtsEngineException(
                    TtsLayer.ONLINE,
                    "Falha na Voz Neural Gratuita: ${t.message ?: "erro de conexão"}",
                    t
                )
            }
        }
    }

    private suspend fun synthesizeAttempt(
        cleanText: String,
        voiceId: String,
        locale: String,
        speed: Float,
        retryClockOn403: Boolean
    ): EdgeSynthResult {
        val connectionId = UUID.randomUUID().toString().replace("-", "")
        val requestId = UUID.randomUUID().toString().replace("-", "")
        val url = buildSynthUrl(connectionId)
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", EDGE_USER_AGENT)
            .header("Origin", EDGE_ORIGIN)
            .build()

        val deferred = CompletableDeferred<EdgeSynthResult>()
        val audioOut = ByteArrayOutputStream()
        val rawTimings = mutableListOf<SpokenWordTiming>()
        var searchCursor = 0

        val effectiveLocale = extractLocaleFromVoice(voiceId)
            ?: locale.trim().ifBlank { "pt-BR" }
        val ssml = buildSsml(
            text = cleanText,
            voiceId = voiceId,
            locale = effectiveLocale,
            rateStr = normalizeRate(speed)
        )

        val ws = httpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val speechConfigMsg =
                    "Content-Type:application/json; charset=utf-8\r\nPath:speech.config\r\n\r\n" +
                        """{"context":{"synthesis":{"audio":{"metadataoptions":{"sentenceBoundaryEnabled":"false","wordBoundaryEnabled":"true"},"outputFormat":"audio-24khz-48kbitrate-mono-mp3"}}}}"""
                val ssmlMsg =
                    "X-RequestId:$requestId\r\nContent-Type:application/ssml+xml\r\nPath:ssml\r\n\r\n$ssml"
                webSocket.send(speechConfigMsg)
                webSocket.send(ssmlMsg)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (text.contains("Path:turn.end")) {
                    val bytes = audioOut.toByteArray()
                    if (bytes.isEmpty()) {
                        deferred.completeExceptionally(
                            TtsEngineException(TtsLayer.ONLINE, "Edge Neural TTS retornou áudio vazio.")
                        )
                    } else {
                        deferred.complete(EdgeSynthResult(audioBytes = bytes, wordTimings = rawTimings.toList()))
                    }
                    runCatching { webSocket.close(1000, "done") }
                } else if (text.contains("Path:audio.metadata")) {
                    val parsed = parseWordBoundaries(text, cleanText, searchCursor)
                    if (parsed.timings.isNotEmpty()) {
                        rawTimings.addAll(parsed.timings)
                        searchCursor = parsed.nextCursor
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val payload = bytes.toByteArray()
                val idx = indexOfBytes(payload, AUDIO_DELIM_BYTES)
                if (idx >= 0) {
                    val start = idx + AUDIO_DELIM_BYTES.size
                    if (start < payload.size) {
                        audioOut.write(payload, start, payload.size - start)
                    }
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                if (!deferred.isCompleted) {
                    val bytes = audioOut.toByteArray()
                    if (bytes.isNotEmpty()) {
                        deferred.complete(EdgeSynthResult(audioBytes = bytes, wordTimings = rawTimings.toList()))
                    } else {
                        deferred.completeExceptionally(
                            TtsEngineException(TtsLayer.ONLINE, "Conexão Edge TTS fechada antes do áudio ($code).")
                        )
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val statusCode = response?.code ?: -1
                if (statusCode == 403 && retryClockOn403) {
                    val serverDateMs = response?.headers?.getDate("Date")?.time
                    if (serverDateMs != null) {
                        clockOffsetMs.set(serverDateMs - System.currentTimeMillis())
                        deferred.completeExceptionally(ClockSkewRetryException())
                        return
                    }
                }
                if (!deferred.isCompleted) {
                    val msg = if (statusCode > 0) "HTTP $statusCode" else (t.message ?: "falha WebSocket")
                    deferred.completeExceptionally(
                        TtsEngineException(TtsLayer.ONLINE, "Edge Neural TTS indisponível ($msg).", t)
                    )
                }
            }
        })

        activeSockets.add(ws)
        return try {
            deferred.await()
        } catch (_: ClockSkewRetryException) {
            runCatching { ws.cancel() }
            synthesizeAttempt(cleanText, voiceId, locale, speed, retryClockOn403 = false)
        } finally {
            activeSockets.remove(ws)
            runCatching { ws.cancel() }
        }
    }

    private class ClockSkewRetryException : Exception()

    internal data class ParsedBoundaries(
        val timings: List<SpokenWordTiming>,
        val nextCursor: Int
    )

    companion object {
        const val SYNTHESIS_TIMEOUT_MS = 6_000L
        const val TRUSTED_CLIENT_TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
        private const val WSS_BASE =
            "wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1"
        private const val GEC_VERSION = "2-143.0.3650.96"
        private const val EDGE_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 Edg/143.0.0.0"
        private const val EDGE_ORIGIN = "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold"
        private const val EDGE_COPYRIGHT = "Copyright (C) Microsoft Corporation. All rights reserved."
        private val AUDIO_DELIM_BYTES = "Path:audio\r\n".toByteArray(Charsets.US_ASCII)
        private val VOICE_LOCALE_REGEX = Regex("""\b[a-z]{2,}-[A-Z]{2}\b""")
        private val clockOffsetMs = AtomicLong(0L)

        private const val SWAP1_W = 0xEF0569FBu
        private const val SWAP1_S = 0x76F50F34u
        private const val SWAP1_P = 0xC3EFEA97u
        private const val SWAP2_W = 0xC31713DBu
        private const val SWAP2_S = 0x1881CE3Cu
        private const val SWAP2_P = 0x35BD1EC9u
        private val MIX_FIRST = intArrayOf(
            0xCF98B111u.toInt(),
            0x87085B9Fu.toInt(),
            0x12CEB96Du.toInt(),
            0x257E1D83u.toInt()
        )
        private val MIX_SECOND = intArrayOf(
            0xA27416F5u.toInt(),
            0xD38396FFu.toInt(),
            0x7C932B89u.toInt(),
            0xBFA49F69u.toInt()
        )

        fun buildSynthUrl(connectionId: String, nowMs: Long = System.currentTimeMillis()): String {
            val adjustedMs = nowMs + clockOffsetMs.get()
            val ticks = (adjustedMs / 1000L) + 11644473600L
            val rounded = ticks - (ticks % 300L)
            val windowsTicks = rounded * 10000000L
            val secMsGec = computeSecMsGecV2("$windowsTicks$TRUSTED_CLIENT_TOKEN")
            return "$WSS_BASE?TrustedClientToken=$TRUSTED_CLIENT_TOKEN" +
                "&Sec-MS-GEC=$secMsGec&Sec-MS-GEC-Version=$GEC_VERSION&ConnectionId=$connectionId"
        }

        internal fun computeSecMsGecV2(ticksAndToken: String): String {
            val message = (EDGE_COPYRIGHT + ticksAndToken).toByteArray(Charsets.UTF_8)
            val digest = MessageDigest.getInstance("SHA-256").digest(message)
            val checksum = cs64(message, digest)
            return "${toUpperHex(checksum)}-${toUpperHex(digest)}"
        }

        private fun cs64(message: ByteArray, digest: ByteArray): ByteArray {
            val digestBuf = ByteBuffer.wrap(digest).order(ByteOrder.LITTLE_ENDIAN)
            val firstKey = digestBuf.getInt(0) or 1
            val secondKey = digestBuf.getInt(4) or 1
            val paddedLen = ((message.size + 7) / 8) * 8
            val padded = message.copyOf(paddedLen)
            val words = ByteBuffer.wrap(padded).order(ByteOrder.LITTLE_ENDIAN)

            var swapSum = 0
            var lastSwap = 0
            var mix = 0
            var mixSum = 0

            var offset = 0
            while (offset < paddedLen) {
                val firstWord = words.getInt(offset)
                val secondWord = words.getInt(offset + 4)
                val firstSwap = swapTerm(firstWord, firstKey, SWAP1_W.toInt(), SWAP1_S.toInt(), SWAP1_P.toInt())
                lastSwap = swapTerm(secondWord, secondKey, SWAP2_W.toInt(), SWAP2_S.toInt(), SWAP2_P.toInt())
                swapSum += firstSwap + lastSwap
                mix = swapAndMultiply((mix + firstWord) * firstKey, MIX_FIRST)
                mixSum += mix
                mix = swapAndMultiply((mix + secondWord) * secondKey, MIX_SECOND)
                mixSum += mix
                offset += 8
            }

            return ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(lastSwap xor mix)
                putInt(swapSum xor mixSum)
            }.array()
        }

        private fun swapTerm(word: Int, key: Int, swappedWord: Int, swappedSum: Int, swappedProduct: Int): Int {
            val sum = (word * key) + (swapHalves(word) * swappedWord)
            val product = swapHalves(sum) * swappedSum
            return (swapHalves(product) * swappedProduct) + product
        }

        private fun swapAndMultiply(initial: Int, multipliers: IntArray): Int {
            var value = initial
            for (m in multipliers) {
                value = swapHalves(value) * m
            }
            return value
        }

        private fun swapHalves(value: Int): Int = (value shl 16) or (value ushr 16)

        private fun toUpperHex(bytes: ByteArray): String =
            bytes.joinToString("") { "%02X".format(Locale.ROOT, it) }

        internal fun normalizeRate(speed: Float): String {
            val clamped = speed.coerceIn(0.5f, 2.0f)
            val pct = kotlin.math.round((clamped - 1.0f) * 100f).toInt()
            return if (pct >= 0) "+$pct%" else "$pct%"
        }

        private fun escapeXml(raw: String): String = raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

        internal fun extractLocaleFromVoice(voiceId: String): String? =
            VOICE_LOCALE_REGEX.find(voiceId)?.value

        internal fun buildSsml(text: String, voiceId: String, locale: String, rateStr: String): String {
            val safeText = escapeXml(text)
            val safeVoice = escapeXml(voiceId)
            val safeLocale = escapeXml(locale)
            return "<speak version=\"1.0\" xmlns=\"http://www.w3.org/2001/10/synthesis\" " +
                "xmlns:mstts=\"https://www.w3.org/2001/mstts\" xml:lang=\"$safeLocale\">" +
                "<voice name=\"$safeVoice\">" +
                "<prosody pitch=\"+0Hz\" rate=\"$rateStr\" volume=\"+0%\">$safeText</prosody>" +
                "</voice></speak>"
        }

        internal fun parseWordBoundaries(
            rawMessage: String,
            cleanText: String,
            startCursor: Int = 0
        ): ParsedBoundaries {
            val delimIdx = rawMessage.indexOf("\r\n\r\n")
            val jsonPart = if (delimIdx >= 0) rawMessage.substring(delimIdx + 4).trim() else rawMessage.trim()
            if (!jsonPart.startsWith("{")) return ParsedBoundaries(emptyList(), startCursor)

            val out = mutableListOf<SpokenWordTiming>()
            var cursor = startCursor.coerceIn(0, cleanText.length)
            runCatching {
                val root = JSONObject(jsonPart)
                val metaArr = root.optJSONArray("Metadata") ?: return@runCatching
                for (i in 0 until metaArr.length()) {
                    val item = metaArr.optJSONObject(i) ?: continue
                    if (!item.optString("Type").equals("WordBoundary", ignoreCase = true)) continue
                    val data = item.optJSONObject("Data") ?: continue
                    val offsetMs = (data.optLong("Offset", 0L) / 10_000L).coerceAtLeast(0L)
                    val durationMs = (data.optLong("Duration", 0L) / 10_000L).coerceAtLeast(60L)
                    val wordText = data.optJSONObject("text")?.optString("Text")?.trim().orEmpty()
                    if (wordText.isBlank()) continue
                    val matchIdx = cleanText.indexOf(wordText, startIndex = cursor, ignoreCase = true)
                        .takeIf { it >= 0 }
                        ?: cleanText.indexOf(wordText, ignoreCase = true)
                    if (matchIdx >= 0) {
                        val endIdx = (matchIdx + wordText.length).coerceAtMost(cleanText.length)
                        out.add(
                            SpokenWordTiming(
                                text = wordText,
                                startChar = matchIdx,
                                endChar = endIdx,
                                offsetMs = offsetMs,
                                durationMs = durationMs
                            )
                        )
                        if (endIdx > cursor) cursor = endIdx
                    }
                }
            }
            return ParsedBoundaries(out, cursor)
        }

        private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
            if (needle.isEmpty() || haystack.size < needle.size) return -1
            outer@ for (i in 0..(haystack.size - needle.size)) {
                for (j in needle.indices) {
                    if (haystack[i + j] != needle[j]) continue@outer
                }
                return i
            }
            return -1
        }
    }
}
