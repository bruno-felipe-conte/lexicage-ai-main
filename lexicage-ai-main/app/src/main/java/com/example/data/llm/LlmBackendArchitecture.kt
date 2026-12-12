package com.example.data.llm

import android.content.Context
import android.util.Log
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Erros tipados da camada unificada de inferência LLM (ADR 0008).
 */
sealed interface LlmError {
    data object Offline : LlmError
    data object Auth : LlmError
    data object Blocked : LlmError
    data object Timeout : LlmError
    data object NotConfigured : LlmError
    data class RateLimit(val retryAfterMs: Long? = null) : LlmError
    data class Http(val code: Int, val detail: String? = null) : LlmError
    data object Parse : LlmError
    data class Other(val message: String) : LlmError
}

/**
 * Resultado tipado de uma chamada a um backend de LLM.
 */
sealed interface LlmResult {
    data class Ok(
        val text: String,
        val label: String,
        val backendId: String = ""
    ) : LlmResult

    data class Fail(
        val error: LlmError,
        val backendId: String = ""
    ) : LlmResult
}

/**
 * Requisição normalizada independente de provedor.
 * [turns] usa papéis canônicos `"user"` e `"model"`.
 */
data class LlmRequest(
    val system: String,
    val turns: List<Pair<String, String>>,
    val temperature: Double = 0.6,
    val maxTokens: Int = 500,
    val json: Boolean = false,
    val schema: JSONObject? = null
)

/**
 * Execução assíncrona de [Call] com cancelamento cooperativo real de coroutines.
 */
suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (cont.isActive) {
                cont.resumeWithException(e)
            }
        }

        override fun onResponse(call: Call, response: Response) {
            if (cont.isActive) {
                cont.resume(response)
            } else {
                response.close()
            }
        }
    })
    cont.invokeOnCancellation {
        runCatching { cancel() }
    }
}

/**
 * Normalizador único de turnos de conversa para todos os backends (Gemini, OpenAI-compat, Ollama, Native).
 * Garante:
 * 1. Início estrito em `"user"` (exigência de Gemini, Gemma e Mistral).
 * 2. Alternância estrita `"user"` / `"model"` (turnos consecutivos do mesmo papel são fundidos).
 * 3. Prevenção de duplicação caso [currentUserMessage] já esteja no último turno do histórico.
 */
object TurnNormalizer {

    fun normalize(
        rawTurns: List<Pair<String, String>>,
        currentUserMessage: String = ""
    ): List<Pair<String, String>> {
        val cleaned = mutableListOf<Pair<String, String>>()
        for ((rawRole, rawText) in rawTurns) {
            val text = rawText.trim()
            if (text.isBlank()) continue
            val role = if (rawRole.equals("USER", ignoreCase = true)) "user" else "model"
            cleaned.add(role to text)
        }

        while (cleaned.isNotEmpty() && cleaned.first().first != "user") {
            cleaned.removeAt(0)
        }

        val normalized = mutableListOf<Pair<String, String>>()
        for (turn in cleaned) {
            if (normalized.isEmpty()) {
                normalized.add(turn)
            } else {
                val last = normalized.last()
                if (last.first == turn.first) {
                    normalized[normalized.lastIndex] = last.first to "${last.second}\n${turn.second}"
                } else {
                    normalized.add(turn)
                }
            }
        }

        val current = currentUserMessage.trim()
        if (current.isNotBlank()) {
            if (normalized.isNotEmpty() && normalized.last().first == "user") {
                val lastText = normalized.last().second
                if (!lastText.equals(current, ignoreCase = false)) {
                    normalized[normalized.lastIndex] = "user" to "$lastText\n$current"
                }
            } else {
                normalized.add("user" to current)
            }
        }

        return normalized
    }
}

/**
 * Filtro incremental de streaming para remover blocos `<think>...</think>` (ex.: Qwen3)
 * antes de exibir texto parcial na interface (ADR 0013).
 */
internal class ThinkTagStreamFilter {
    private val pending = StringBuilder()
    private var insideThink = false

    fun feed(delta: String): String {
        if (delta.isEmpty()) return ""
        pending.append(delta)
        val out = StringBuilder()

        while (pending.isNotEmpty()) {
            val lower = pending.toString().lowercase()
            if (insideThink) {
                val endIdx = lower.indexOf("</think>")
                if (endIdx >= 0) {
                    pending.delete(0, endIdx + "</think>".length)
                    insideThink = false
                } else {
                    val keep = partialTagSuffixLength(lower, "</think>")
                    if (pending.length > keep) {
                        pending.delete(0, pending.length - keep)
                    }
                    break
                }
            } else {
                val startIdx = lower.indexOf("<think>")
                if (startIdx >= 0) {
                    if (startIdx > 0) {
                        out.append(pending.substring(0, startIdx))
                    }
                    pending.delete(0, startIdx + "<think>".length)
                    insideThink = true
                } else {
                    val keep = partialTagSuffixLength(lower, "<think>")
                    val emitLen = pending.length - keep
                    if (emitLen > 0) {
                        out.append(pending.substring(0, emitLen))
                        pending.delete(0, emitLen)
                    }
                    break
                }
            }
        }
        return out.toString()
    }

    fun flush(): String {
        if (insideThink) {
            pending.clear()
            return ""
        }
        val rem = pending.toString()
        pending.clear()
        return rem
    }

    private fun partialTagSuffixLength(text: String, tag: String): Int {
        val maxCheck = minOf(text.length, tag.length - 1)
        for (len in maxCheck downTo 1) {
            if (text.endsWith(tag.substring(0, len))) return len
        }
        return 0
    }
}

/**
 * Contrato único de backend de inferência LLM.
 */
interface LlmBackend {
    val id: String
    val isOnline: Boolean
    fun isConfigured(cfg: LLMConfig): Boolean
    fun requiresInternet(cfg: LLMConfig): Boolean = isOnline
    suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult

    /**
     * Streaming progressivo (ADR 0013). Backends sem streaming nativo herdam
     * degradação automática chamando [complete] e emitindo o texto final em [onDelta].
     */
    suspend fun stream(
        req: LlmRequest,
        cfg: LLMConfig,
        onDelta: (String) -> Unit
    ): LlmResult {
        val result = complete(req, cfg)
        if (result is LlmResult.Ok && result.text.isNotBlank()) {
            val filter = ThinkTagStreamFilter()
            val clean = filter.feed(result.text) + filter.flush()
            if (clean.isNotBlank()) {
                onDelta(clean)
            }
            return result.copy(text = clean.trim())
        }
        return result
    }

    companion object {
        const val ID_GEMINI = "gemini"
        const val ID_CUSTOM = "custom"
        const val ID_OLLAMA = "ollama"
        const val ID_NATIVE = "native"
    }
}

/**
 * Backend oficial da Gemini REST API (`generateContent`), usando header `x-goog-api-key`,
 * cancelamento cooperativo via [Call.await], concatenação de parts não-thinking e
 * tratamento de `promptFeedback.blockReason` / `429 Retry-After`.
 */
class GeminiLlmBackend(
    private val client: OkHttpClient,
    private val keyResolver: (LLMConfig) -> String,
    private val baseUrl: String = "https://generativelanguage.googleapis.com/v1beta",
    private val discoveredModelsProvider: () -> List<String> = { emptyList() },
    private val refreshModelsOn404: suspend (String) -> List<String> = { emptyList() },
    private val onModelAutoSwitched: (String) -> Unit = {},
    private val maxNon404Attempts: Int = 2,
    private val perAttemptTimeoutMs: Long = 25_000L,
    private val clockMs: () -> Long = System::currentTimeMillis,
    private val delayFn: suspend (Long) -> Unit = { kotlinx.coroutines.delay(it) }
) : LlmBackend {

    override val id: String = LlmBackend.ID_GEMINI
    override val isOnline: Boolean = true

    @Volatile
    private var lastHealthyModel: String? = null

    private val modelCooldownUntilMs = java.util.concurrent.ConcurrentHashMap<String, Long>()

    override fun isConfigured(cfg: LLMConfig): Boolean = keyResolver(cfg).isNotBlank()

    internal fun isModelInCooldown(model: String): Boolean {
        val until = modelCooldownUntilMs[model] ?: return false
        return until > clockMs()
    }

    internal fun currentHealthyModel(): String? = lastHealthyModel

    private fun recordModelHealthy(model: String) {
        lastHealthyModel = model
        modelCooldownUntilMs.remove(model)
    }

    private fun recordModelCooldown(model: String, httpCode: Int, retryAfterHeader: String?): Long {
        val retryAfterSec = retryAfterHeader?.trim()?.toLongOrNull()
        val jitterMs = (clockMs() % 1_000L)
        val cooldownMs = when {
            retryAfterSec != null && retryAfterSec > 0L ->
                (retryAfterSec * 1_000L).coerceIn(2_000L, 60_000L)
            httpCode == 429 -> 20_000L + jitterMs
            httpCode == 503 -> 10_000L + jitterMs
            else -> 5_000L + jitterMs
        }
        modelCooldownUntilMs[model] = clockMs() + cooldownMs
        return retryAfterSec?.let { (it * 1_000L).coerceIn(100L, 2_000L) } ?: (250L + (jitterMs % 250L))
    }

    private fun initialCandidateModels(cfg: LLMConfig): List<String> {
        val primary = cfg.geminiSelectedModel.trim().ifBlank { LLMManager.DEFAULT_GEMINI_FALLBACK_MODEL }
        val discovered = runCatching { discoveredModelsProvider() }.getOrDefault(emptyList())
        val healthy = lastHealthyModel?.takeIf { it.isNotBlank() && !isModelInCooldown(it) }
        val stableFallbacks = listOf(
            LLMManager.DEFAULT_GEMINI_FALLBACK_MODEL,
            "gemini-3.5-flash-lite",
            "gemini-3.1-flash-lite",
            "gemini-3.8-flash",
            "gemini-4-hydrogen",
            "gemini-2.5-flash-lite",
            "gemini-flash-latest"
        )
        val raw = (listOfNotNull(healthy) + listOf(primary) + discovered + stableFallbacks)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(12)
        val ready = raw.filterNot { isModelInCooldown(it) }
        val cooling = raw.filter { isModelInCooldown(it) }
        return (ready + cooling)
    }

    override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult {
        val apiKey = keyResolver(cfg).trim()
        if (apiKey.isBlank()) return LlmResult.Fail(LlmError.NotConfigured, id)

        val primary = cfg.geminiSelectedModel.trim().ifBlank { LLMManager.DEFAULT_GEMINI_FALLBACK_MODEL }
        val candidates = initialCandidateModels(cfg).toMutableList()
        val tried = mutableSetOf<String>()
        var refreshedOn404 = false

        var lastError: LlmError = LlmError.Other("Sem resposta do Gemini")
        var non404Attempts = 0
        var idx = 0
        while (idx < candidates.size) {
            val model = candidates[idx++]
            if (!tried.add(model)) continue
            val url = "${baseUrl.trimEnd('/')}/models/$model:generateContent"
            try {
                var attemptWithSchema = req.schema != null
                var attemptWithJsonMime = req.json
                var backoffWaitMs = 0L
                var stopAfterFailure = false
                var retrySameModel: Boolean

                do {
                    retrySameModel = false
                    val bodyStr = buildGeminiRequestBody(
                        req = req,
                        includeJsonMimeType = attemptWithJsonMime,
                        includeSchema = attemptWithSchema
                    ) ?: return LlmResult.Fail(LlmError.Parse, id)

                    val request = Request.Builder()
                        .url(url)
                        .addHeader("x-goog-api-key", apiKey)
                        .post(bodyStr.toRequestBody("application/json".toMediaType()))
                        .build()

                    val response = withTimeoutOrNull(perAttemptTimeoutMs) {
                        client.newCall(request).await()
                    }
                    if (response == null) {
                        Log.w(TAG, "Gemini ($model) timeout após ${perAttemptTimeoutMs}ms; avançando fallback.")
                        lastError = LlmError.Timeout
                        non404Attempts++
                        recordModelCooldown(model, 503, null)
                        if (non404Attempts >= maxNon404Attempts) stopAfterFailure = true
                        break
                    }
                    var earlyReturn: LlmResult? = null
                    response.use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            val detail = extractApiErrorDetail(raw)
                            val retryHeader = resp.header("Retry-After")
                            val mapped = mapHttpError(resp.code, retryHeader, detail)
                            lastError = mapped
                            Log.w(TAG, "Gemini ($model) HTTP ${resp.code}: ${detail.orEmpty()}")
                            if (mapped is LlmError.Auth) {
                                earlyReturn = LlmResult.Fail(mapped, id)
                                return@use
                            }
                            if (resp.code == 400) {
                                if (attemptWithSchema) {
                                    attemptWithSchema = false
                                    retrySameModel = true
                                    return@use
                                }
                                if (attemptWithJsonMime) {
                                    attemptWithJsonMime = false
                                    retrySameModel = true
                                    return@use
                                }
                                earlyReturn = LlmResult.Fail(mapped, id)
                                return@use
                            }
                            if (resp.code == 404) {
                                if (!refreshedOn404) {
                                    refreshedOn404 = true
                                    val liveModels = runCatching { refreshModelsOn404(apiKey) }.getOrDefault(emptyList())
                                    liveModels.filter { it !in tried }.take(5).forEach { candidates.add(it) }
                                }
                            } else {
                                non404Attempts++
                                backoffWaitMs = recordModelCooldown(model, resp.code, retryHeader)
                                if (non404Attempts >= maxNon404Attempts) {
                                    stopAfterFailure = true
                                }
                            }
                            return@use
                        }

                        val parsed = extractGeminiText(raw)
                        if (parsed is LlmResult.Ok) {
                            recordModelHealthy(model)
                            if (!model.equals(primary, ignoreCase = true)) {
                                runCatching { onModelAutoSwitched(model) }
                            }
                            earlyReturn = parsed.copy(label = "Gemini ($model)", backendId = id)
                            return@use
                        } else if (parsed is LlmResult.Fail) {
                            lastError = parsed.error
                            if (parsed.error is LlmError.Blocked) {
                                earlyReturn = parsed
                                return@use
                            }
                        }
                    }
                    earlyReturn?.let { return it }
                } while (retrySameModel)

                if (stopAfterFailure) break
                if (backoffWaitMs > 0L && idx < candidates.size) {
                    delayFn(backoffWaitMs)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Gemini ($model) exception: ${e.message}")
                lastError = LlmError.Other(e.message ?: "Erro de rede Gemini")
                non404Attempts++
                if (non404Attempts >= maxNon404Attempts) break
            }
        }
        return LlmResult.Fail(lastError, id)
    }

    override suspend fun stream(
        req: LlmRequest,
        cfg: LLMConfig,
        onDelta: (String) -> Unit
    ): LlmResult {
        val apiKey = keyResolver(cfg).trim()
        if (apiKey.isBlank()) return LlmResult.Fail(LlmError.NotConfigured, id)

        val primary = cfg.geminiSelectedModel.trim().ifBlank { LLMManager.DEFAULT_GEMINI_FALLBACK_MODEL }
        val candidates = initialCandidateModels(cfg).toMutableList()
        val tried = mutableSetOf<String>()
        var refreshedOn404 = false
        val bodyStr = buildGeminiRequestBody(req) ?: return LlmResult.Fail(LlmError.Parse, id)

        var lastError: LlmError = LlmError.Other("Sem resposta do Gemini (stream)")
        var non404Attempts = 0
        var idx = 0
        while (idx < candidates.size) {
            val model = candidates[idx++]
            if (!tried.add(model)) continue
            val url = "${baseUrl.trimEnd('/')}/models/$model:streamGenerateContent?alt=sse"
            try {
                val request = Request.Builder()
                    .url(url)
                    .addHeader("x-goog-api-key", apiKey)
                    .addHeader("Accept", "text/event-stream")
                    .addHeader("Accept-Encoding", "identity")
                    .post(bodyStr.toRequestBody("application/json".toMediaType()))
                    .build()

                var backoffWaitMs = 0L
                var stopAfterFailure = false
                val response = withTimeoutOrNull(perAttemptTimeoutMs) {
                    client.newCall(request).await()
                }
                if (response == null) {
                    Log.w(TAG, "Gemini ($model) timeout após ${perAttemptTimeoutMs}ms; avançando fallback.")
                    lastError = LlmError.Timeout
                    non404Attempts++
                    recordModelCooldown(model, 503, null)
                    if (non404Attempts >= maxNon404Attempts) break
                    continue
                }
                response.use { response ->
                    if (!response.isSuccessful) {
                        val rawErr = runCatching { response.body?.string() }.getOrNull()
                        val detail = extractApiErrorDetail(rawErr)
                        val retryHeader = response.header("Retry-After")
                        val mapped = mapHttpError(response.code, retryHeader, detail)
                        lastError = mapped
                        Log.w(TAG, "Gemini stream ($model) HTTP ${response.code}: ${detail.orEmpty()}")
                        if (mapped is LlmError.Auth || response.code == 400) {
                            return LlmResult.Fail(mapped, id)
                        }
                        if (response.code == 404) {
                            if (!refreshedOn404) {
                                refreshedOn404 = true
                                val liveModels = runCatching { refreshModelsOn404(apiKey) }.getOrDefault(emptyList())
                                liveModels.filter { it !in tried }.take(5).forEach { candidates.add(it) }
                            }
                        } else {
                            non404Attempts++
                            backoffWaitMs = recordModelCooldown(model, response.code, retryHeader)
                            if (non404Attempts >= maxNon404Attempts) {
                                stopAfterFailure = true
                            }
                        }
                        return@use
                    }

                    val source = response.body?.source() ?: run {
                        lastError = LlmError.Parse
                        return@use
                    }
                    val filter = ThinkTagStreamFilter()
                    val fullText = StringBuilder()

                    while (!source.exhausted()) {
                        currentCoroutineContext().ensureActive()
                        val line = source.readUtf8Line() ?: break
                        val trimmed = line.trim()
                        if (!trimmed.startsWith("data:")) continue
                        val dataPayload = trimmed.removePrefix("data:").trim()
                        if (dataPayload.isBlank() || dataPayload == "[DONE]") continue

                        when (val parsedChunk = extractGeminiChunk(dataPayload)) {
                            is LlmResult.Fail -> {
                                if (parsedChunk.error is LlmError.Blocked) {
                                    return parsedChunk
                                }
                            }
                            is LlmResult.Ok -> {
                                val cleanDelta = filter.feed(parsedChunk.text)
                                if (cleanDelta.isNotEmpty()) {
                                    fullText.append(cleanDelta)
                                    onDelta(cleanDelta)
                                }
                            }
                        }
                    }

                    val tail = filter.flush()
                    if (tail.isNotEmpty()) {
                        fullText.append(tail)
                        onDelta(tail)
                    }

                    val finalText = fullText.toString().trim()
                    if (finalText.isNotBlank()) {
                        recordModelHealthy(model)
                        if (!model.equals(primary, ignoreCase = true)) {
                            runCatching { onModelAutoSwitched(model) }
                        }
                        return LlmResult.Ok(finalText, label = "Gemini ($model)", backendId = id)
                    }
                    lastError = LlmError.Parse
                }
                if (stopAfterFailure) break
                if (backoffWaitMs > 0L && idx < candidates.size) {
                    delayFn(backoffWaitMs)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Gemini stream ($model) exception: ${e.message}")
                lastError = LlmError.Other(e.message ?: "Erro de rede Gemini stream")
                non404Attempts++
                if (non404Attempts >= maxNon404Attempts) break
            }
        }
        return LlmResult.Fail(lastError, id)
    }

    private fun buildGeminiRequestBody(
        req: LlmRequest,
        includeJsonMimeType: Boolean = req.json,
        includeSchema: Boolean = req.schema != null
    ): String? {
        val contentsArray = JSONArray().apply {
            for ((role, text) in TurnNormalizer.normalize(req.turns)) {
                put(JSONObject().apply {
                    put("role", role)
                    put("parts", JSONArray().put(JSONObject().put("text", text)))
                })
            }
        }
        if (contentsArray.length() == 0) return null

        val genConfig = JSONObject().apply {
            put("temperature", req.temperature)
            put("maxOutputTokens", req.maxTokens)
            if (includeJsonMimeType) {
                put("responseMimeType", "application/json")
            }
            if (includeSchema && req.schema != null) {
                put("responseSchema", req.schema)
            }
        }

        val reqJson = JSONObject().apply {
            if (req.system.isNotBlank()) {
                put("system_instruction", JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", req.system)))
                })
            }
            put("contents", contentsArray)
            put("generationConfig", genConfig)
        }
        return reqJson.toString()
    }

    private fun extractGeminiChunk(raw: String): LlmResult {
        return try {
            val root = JSONObject(raw)
            val promptFeedback = root.optJSONObject("promptFeedback")
            val blockReason = promptFeedback?.optString("blockReason", "").orEmpty()
            if (blockReason.isNotBlank() && !blockReason.equals("BLOCK_REASON_UNSPECIFIED", true)) {
                return LlmResult.Fail(LlmError.Blocked, id)
            }
            val candidates = root.optJSONArray("candidates") ?: return LlmResult.Ok("", "Gemini", id)
            if (candidates.length() == 0) return LlmResult.Ok("", "Gemini", id)
            val candidate = candidates.optJSONObject(0) ?: return LlmResult.Ok("", "Gemini", id)
            val finishReason = candidate.optString("finishReason", "")
            if (finishReason.equals("SAFETY", true) || finishReason.equals("RECITATION", true)) {
                return LlmResult.Fail(LlmError.Blocked, id)
            }
            val parts = candidate.optJSONObject("content")?.optJSONArray("parts")
                ?: return LlmResult.Ok("", "Gemini", id)
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                val text = part.optString("text", "")
                if (text.isNotEmpty()) sb.append(text)
            }
            LlmResult.Ok(sb.toString(), label = "Gemini", backendId = id)
        } catch (_: Exception) {
            LlmResult.Fail(LlmError.Parse, id)
        }
    }

    private fun extractGeminiText(raw: String): LlmResult {
        return try {
            val root = JSONObject(raw)
            val promptFeedback = root.optJSONObject("promptFeedback")
            val blockReason = promptFeedback?.optString("blockReason", "").orEmpty()
            if (blockReason.isNotBlank() && !blockReason.equals("BLOCK_REASON_UNSPECIFIED", true)) {
                return LlmResult.Fail(LlmError.Blocked, id)
            }
            val candidates = root.optJSONArray("candidates")
                ?: return LlmResult.Fail(LlmError.Parse, id)
            if (candidates.length() == 0) return LlmResult.Fail(LlmError.Parse, id)

            val candidate = candidates.optJSONObject(0) ?: return LlmResult.Fail(LlmError.Parse, id)
            val finishReason = candidate.optString("finishReason", "")
            if (finishReason.equals("SAFETY", true) || finishReason.equals("RECITATION", true)) {
                return LlmResult.Fail(LlmError.Blocked, id)
            }

            val parts = candidate.optJSONObject("content")?.optJSONArray("parts")
                ?: return LlmResult.Fail(LlmError.Parse, id)

            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                val text = part.optString("text", "")
                if (text.isNotBlank()) {
                    if (sb.isNotEmpty()) sb.append("\n")
                    sb.append(text)
                }
            }
            val finalText = sb.toString().trim()
            if (finalText.isBlank()) {
                LlmResult.Fail(LlmError.Parse, id)
            } else {
                LlmResult.Ok(finalText, label = "Gemini", backendId = id)
            }
        } catch (_: Exception) {
            LlmResult.Fail(LlmError.Parse, id)
        }
    }

    companion object {
        private const val TAG = "GeminiLlmBackend"
    }
}

/**
 * Backend OpenAI-compatible (Groq, OpenRouter, Together, vLLM, etc.).
 */
class OpenAiCompatLlmBackend(
    private val client: OkHttpClient
) : LlmBackend {

    override val id: String = LlmBackend.ID_CUSTOM
    override val isOnline: Boolean = true

    override fun requiresInternet(cfg: LLMConfig): Boolean {
        val url = cfg.customBaseUrl.lowercase()
        return !url.contains("127.0.0.1") && !url.contains("localhost") && !url.contains("10.0.2.2")
    }

    override fun isConfigured(cfg: LLMConfig): Boolean =
        cfg.customApiKey.isNotBlank() && cfg.customBaseUrl.isNotBlank()

    override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult {
        val apiKey = cfg.customApiKey.trim()
        val baseUrl = cfg.customBaseUrl.trim().trimEnd('/')
        if (apiKey.isBlank() || baseUrl.isBlank()) {
            return LlmResult.Fail(LlmError.NotConfigured, id)
        }
        if (!isAllowedCustomEndpointUrl(baseUrl)) {
            return LlmResult.Fail(
                LlmError.Other("URL da API customizada deve usar https:// (exceto localhost/127.0.0.1/10.0.2.2)."),
                id
            )
        }
        val endpoint = if (baseUrl.endsWith("/chat/completions")) baseUrl else "$baseUrl/chat/completions"

        val messagesArr = JSONArray().apply {
            if (req.system.isNotBlank()) {
                put(JSONObject().put("role", "system").put("content", req.system))
            }
            for ((role, text) in TurnNormalizer.normalize(req.turns)) {
                val openAiRole = if (role == "user") "user" else "assistant"
                put(JSONObject().put("role", openAiRole).put("content", text))
            }
        }

        val models = resolveCandidateCustomModels(cfg, baseUrl)
        if (models.isEmpty()) return LlmResult.Fail(LlmError.NotConfigured, id)

        var primaryModelError: LlmError? = null
        var lastError: LlmError = LlmError.Other("Sem resposta Custom API")
        for (model in models) {
            try {
                var attemptWithJsonFormat = req.json
                var retryWithoutJsonFormat = false
                do {
                    val payload = JSONObject().apply {
                        put("model", model)
                        put("messages", messagesArr)
                        put("temperature", req.temperature)
                        put("max_tokens", req.maxTokens)
                        if (attemptWithJsonFormat) {
                            put("response_format", JSONObject().put("type", "json_object"))
                        }
                    }
                    val request = Request.Builder()
                        .url(endpoint)
                        .addHeader("Authorization", "Bearer $apiKey")
                        .applyOpenAiCompatProviderHeaders(baseUrl)
                        .post(payload.toString().toRequestBody("application/json".toMediaType()))
                        .build()

                    retryWithoutJsonFormat = false
                    var shouldReturnEarly: LlmResult? = null
                    var shouldTryNextModel = false

                    client.newCall(request).await().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            val detail = extractApiErrorDetail(raw)
                            val mapped = mapHttpError(response.code, response.header("Retry-After"), detail)
                            lastError = mapped
                            if (primaryModelError == null) primaryModelError = mapped
                            Log.w(TAG, "Custom API ($model) HTTP ${response.code}: ${detail.orEmpty()}")
                            if (attemptWithJsonFormat &&
                                mapped !is LlmError.Auth &&
                                response.code in setOf(400, 404, 422) &&
                                (isResponseFormatUnsupportedDetail(detail) ||
                                    response.code == 422 ||
                                    (response.code == 400 && !isUpstreamModelUnavailableDetail(detail)))
                            ) {
                                attemptWithJsonFormat = false
                                retryWithoutJsonFormat = true
                                return@use
                            }
                            if (mapped is LlmError.Auth || (response.code == 400 && !isUpstreamModelUnavailableDetail(detail))) {
                                shouldReturnEarly = LlmResult.Fail(mapped, id)
                                return@use
                            }
                            shouldTryNextModel = true
                            return@use
                        }
                        val messageObj = JSONObject(raw)
                            .optJSONArray("choices")
                            ?.optJSONObject(0)
                            ?.optJSONObject("message")
                        val rawContent = if (messageObj != null && !messageObj.isNull("content")) {
                            messageObj.optString("content", "")
                        } else {
                            ""
                        }
                        val thinkFilter = ThinkTagStreamFilter()
                        val cleanedContent = (thinkFilter.feed(rawContent) + thinkFilter.flush()).trim()
                        if (cleanedContent.isNotBlank()) {
                            val providerLabel = resolveProviderDisplayName(baseUrl)
                            shouldReturnEarly = LlmResult.Ok(cleanedContent, label = "$providerLabel ($model)", backendId = id)
                            return@use
                        }
                        if (attemptWithJsonFormat) {
                            Log.w(TAG, "Custom API ($model) retornou HTTP ${response.code} vazio com response_format; tentando sem response_format.")
                            attemptWithJsonFormat = false
                            retryWithoutJsonFormat = true
                            return@use
                        }
                        Log.w(TAG, "Custom API ($model) retornou HTTP ${response.code} sem conteúdo útil; avançando fallback.")
                        lastError = LlmError.Parse
                        if (primaryModelError == null) primaryModelError = lastError
                        shouldTryNextModel = true
                    }

                    shouldReturnEarly?.let { return it }
                    if (shouldTryNextModel) break
                } while (retryWithoutJsonFormat)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Custom API ($model) exception: ${e.message}")
                lastError = LlmError.Other(e.message ?: "Erro de rede Custom API")
                if (primaryModelError == null) primaryModelError = lastError
            }
        }
        return LlmResult.Fail(primaryModelError ?: lastError, id)
    }

    override suspend fun stream(
        req: LlmRequest,
        cfg: LLMConfig,
        onDelta: (String) -> Unit
    ): LlmResult {
        val apiKey = cfg.customApiKey.trim()
        val baseUrl = cfg.customBaseUrl.trim().trimEnd('/')
        if (apiKey.isBlank() || baseUrl.isBlank()) {
            return LlmResult.Fail(LlmError.NotConfigured, id)
        }
        if (!isAllowedCustomEndpointUrl(baseUrl)) {
            return LlmResult.Fail(
                LlmError.Other("URL da API customizada deve usar https:// (exceto localhost/127.0.0.1/10.0.2.2)."),
                id
            )
        }
        val endpoint = if (baseUrl.endsWith("/chat/completions")) baseUrl else "$baseUrl/chat/completions"
        val messagesArr = JSONArray().apply {
            if (req.system.isNotBlank()) {
                put(JSONObject().put("role", "system").put("content", req.system))
            }
            for ((role, text) in TurnNormalizer.normalize(req.turns)) {
                val openAiRole = if (role == "user") "user" else "assistant"
                put(JSONObject().put("role", openAiRole).put("content", text))
            }
        }
        val models = resolveCandidateCustomModels(cfg, baseUrl)
        if (models.isEmpty()) return LlmResult.Fail(LlmError.NotConfigured, id)

        var primaryModelError: LlmError? = null
        var lastError: LlmError = LlmError.Other("Sem resposta Custom API (stream)")
        for (model in models) {
            try {
                val payload = JSONObject().apply {
                    put("model", model)
                    put("messages", messagesArr)
                    put("temperature", req.temperature)
                    put("max_tokens", req.maxTokens)
                    put("stream", true)
                }
                val request = Request.Builder()
                    .url(endpoint)
                    .addHeader("Authorization", "Bearer $apiKey")
                    .addHeader("Accept", "text/event-stream")
                    .addHeader("Accept-Encoding", "identity")
                    .applyOpenAiCompatProviderHeaders(baseUrl)
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(request).await().use { response ->
                    if (!response.isSuccessful) {
                        val rawErr = response.body?.string().orEmpty()
                        val detail = extractApiErrorDetail(rawErr)
                        val mapped = mapHttpError(response.code, response.header("Retry-After"), detail)
                        lastError = mapped
                        if (primaryModelError == null) primaryModelError = mapped
                        Log.w(TAG, "Custom API stream ($model) HTTP ${response.code}: ${detail.orEmpty()}")
                        if (mapped is LlmError.Auth || (response.code == 400 && !isUpstreamModelUnavailableDetail(detail))) {
                            return LlmResult.Fail(mapped, id)
                        }
                        return@use
                    }
                    val source = response.body?.source() ?: run {
                        lastError = LlmError.Parse
                        return@use
                    }
                    val filter = ThinkTagStreamFilter()
                    val fullText = StringBuilder()

                    while (!source.exhausted()) {
                        currentCoroutineContext().ensureActive()
                        val line = source.readUtf8Line() ?: break
                        val trimmed = line.trim()
                        if (!trimmed.startsWith("data:")) continue
                        val dataPayload = trimmed.removePrefix("data:").trim()
                        if (dataPayload == "[DONE]") break
                        if (dataPayload.isBlank()) continue

                        val delta = runCatching {
                            val choice = JSONObject(dataPayload).optJSONArray("choices")?.optJSONObject(0)
                            val deltaObj = choice?.optJSONObject("delta")
                            if (deltaObj != null && !deltaObj.isNull("content")) {
                                deltaObj.optString("content", "")
                            } else {
                                ""
                            }
                        }.getOrDefault("")
                        if (delta.isNotEmpty()) {
                            val cleanDelta = filter.feed(delta)
                            if (cleanDelta.isNotEmpty()) {
                                fullText.append(cleanDelta)
                                onDelta(cleanDelta)
                            }
                        }
                    }

                    val tail = filter.flush()
                    if (tail.isNotEmpty()) {
                        fullText.append(tail)
                        onDelta(tail)
                    }
                    val finalText = fullText.toString().trim()
                    if (finalText.isNotBlank()) {
                        val providerLabel = resolveProviderDisplayName(baseUrl)
                        return LlmResult.Ok(finalText, label = "$providerLabel ($model)", backendId = id)
                    }
                    Log.w(TAG, "Custom API stream ($model) retornou HTTP 200 vazio após filtro <think>; avançando fallback.")
                    lastError = LlmError.Parse
                    if (primaryModelError == null) primaryModelError = lastError
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Custom API stream ($model) exception: ${e.message}")
                lastError = LlmError.Other(e.message ?: "Erro de rede Custom API stream")
                if (primaryModelError == null) primaryModelError = lastError
            }
        }
        return LlmResult.Fail(primaryModelError ?: lastError, id)
    }

    companion object {
        private const val TAG = "OpenAiCompatBackend"
        const val OPENCODE_BASE_URL = "https://opencode.ai/inference/openai/v1"
        const val OPENCODE_MODELS_URL = "https://opencode.ai/inference/v1/models"
        const val OPENROUTER_BASE_URL = "https://openrouter.ai/api/v1"
        const val HUGGINGFACE_BASE_URL = "https://router.huggingface.co/v1"

        internal fun resolveCandidateCustomModels(cfg: LLMConfig, baseUrl: String): List<String> {
            val isGroq = baseUrl.lowercase().contains("groq.com")
            val primary = cfg.customPrimaryModel.trim()
            val fallbacks = cfg.customFallbackModels
                .map { it.trim() }
                .filter { fb ->
                    if (fb.isBlank()) return@filter false
                    val lowerFb = fb.lowercase()
                    val isGroqExclusive = lowerFb == "llama-3.1-8b-instant" ||
                        lowerFb == "llama-3.3-70b-versatile" ||
                        lowerFb.startsWith("mixtral-") ||
                        lowerFb.startsWith("gemma2-")
                    isGroq || !isGroqExclusive
                }
            return (listOf(primary) + fallbacks)
                .filter { it.isNotBlank() }
                .distinct()
        }

        internal fun Request.Builder.applyOpenAiCompatProviderHeaders(baseUrl: String): Request.Builder {
            val lower = baseUrl.lowercase()
            if (lower.contains("openrouter.ai")) {
                addHeader("HTTP-Referer", "https://lexicage.app")
                addHeader("X-Title", "LexiCage AI")
            }
            return this
        }

        internal fun resolveProviderDisplayName(baseUrl: String): String {
            val lower = baseUrl.lowercase()
            return when {
                lower.contains("opencode.ai") -> "OpenCode"
                lower.contains("openrouter.ai") -> "OpenRouter"
                lower.contains("huggingface.co") -> "Hugging Face"
                lower.contains("groq.com") -> "Groq"
                lower.contains("openai.com") -> "OpenAI"
                else -> "Custom API"
            }
        }

        internal fun resolveModelsEndpoint(baseUrl: String): String {
            val cleaned = baseUrl.trim().trimEnd('/')
            val lower = cleaned.lowercase()
            if (lower.contains("opencode.ai/inference")) {
                return OPENCODE_MODELS_URL
            }
            val root = cleaned.removeSuffix("/chat/completions")
            return "$root/models"
        }

        suspend fun fetchAvailableModels(
            client: OkHttpClient,
            baseUrl: String,
            apiKey: String
        ): Result<List<String>> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val cleanedUrl = baseUrl.trim().trimEnd('/')
            val cleanedKey = apiKey.trim()
            if (cleanedUrl.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Informe a Base URL antes de listar modelos."))
            }
            if (!isAllowedCustomEndpointUrl(cleanedUrl)) {
                return@withContext Result.failure(IllegalArgumentException("A URL da API deve usar https://."))
            }
            val modelsEndpoint = resolveModelsEndpoint(cleanedUrl)
            runCatching {
                val reqBuilder = Request.Builder()
                    .url(modelsEndpoint)
                    .get()
                    .applyOpenAiCompatProviderHeaders(cleanedUrl)
                if (cleanedKey.isNotBlank()) {
                    reqBuilder.addHeader("Authorization", "Bearer $cleanedKey")
                }
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code} ao listar modelos em $modelsEndpoint")
                    }
                    val data = JSONObject(raw).optJSONArray("data")
                        ?: throw IllegalStateException("Resposta sem lista 'data' de modelos.")
                    val ids = mutableListOf<String>()
                    for (i in 0 until data.length()) {
                        val item = data.optJSONObject(i) ?: continue
                        val id = if (!item.isNull("id")) item.optString("id", "").trim() else ""
                        if (id.isBlank() || id.endsWith(":batch", ignoreCase = true)) continue
                        val apiObj = item.optJSONObject("api")
                        if (apiObj != null && !apiObj.has("chat-completions")) continue
                        ids.add(id)
                    }
                    ids.distinct().sorted()
                }
            }
        }

        fun isAllowedCustomEndpointUrl(rawUrl: String): Boolean {
            val parsed = rawUrl.trim().toHttpUrlOrNull() ?: return false
            if (parsed.host.isBlank()) return false
            if (parsed.scheme == "https") return true
            return parsed.scheme == "http" &&
                parsed.host in setOf("localhost", "127.0.0.1", "10.0.2.2")
        }

        internal fun isResponseFormatUnsupportedDetail(detail: String?): Boolean {
            val lower = detail?.lowercase().orEmpty()
            if (lower.isBlank()) return false
            return lower.contains("response_format") ||
                lower.contains("json_object") ||
                lower.contains("json_schema") ||
                lower.contains("structured output") ||
                lower.contains("json mode") ||
                lower.contains("no endpoints found that can handle") ||
                lower.contains("requested parameters") ||
                lower.contains("provider returned error") ||
                lower.contains("does not support") ||
                lower.contains("unsupported") ||
                lower.contains("failed to validate json") ||
                lower.contains("invalid_request_error")
        }
    }
}

/**
 * Backend local Ollama (`/api/chat`) com timeout de conexão reduzido (2s) e ativação opt-in.
 */
class OllamaLlmBackend(
    private val ollamaClient: OkHttpClient
) : LlmBackend {

    override val id: String = LlmBackend.ID_OLLAMA
    override val isOnline: Boolean = false

    override fun isConfigured(cfg: LLMConfig): Boolean =
        (cfg.ollamaEnabled || cfg.provider == LLMProvider.OLLAMA) && cfg.ollamaBaseUrl.isNotBlank()

    override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult {
        if (!isConfigured(cfg)) return LlmResult.Fail(LlmError.NotConfigured, id)
        val baseUrl = cfg.ollamaBaseUrl.trim().trimEnd('/')
        val endpoint = "$baseUrl/api/chat"

        val messagesArr = JSONArray().apply {
            if (req.system.isNotBlank()) {
                put(JSONObject().put("role", "system").put("content", req.system))
            }
            for ((role, text) in TurnNormalizer.normalize(req.turns)) {
                val ollamaRole = if (role == "user") "user" else "assistant"
                put(JSONObject().put("role", ollamaRole).put("content", text))
            }
        }

        val payload = JSONObject().apply {
            put("model", cfg.ollamaModel)
            put("messages", messagesArr)
            put("stream", false)
            if (req.schema != null) {
                put("format", req.schema)
            } else if (req.json) {
                put("format", "json")
            }
        }

        return try {
            val request = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            ollamaClient.newCall(request).await().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return LlmResult.Fail(mapHttpError(response.code, null), id)
                }
                val root = JSONObject(raw)
                val content = root.optJSONObject("message")?.optString("content", "")?.trim().orEmpty()
                    .ifBlank { root.optString("response", "").trim() }
                    .ifBlank {
                        root.optJSONArray("choices")
                            ?.optJSONObject(0)
                            ?.optJSONObject("message")
                            ?.optString("content", "")
                            ?.trim()
                            .orEmpty()
                    }
                if (content.isBlank()) {
                    LlmResult.Fail(LlmError.Parse, id)
                } else {
                    LlmResult.Ok(content, label = "Ollama (${cfg.ollamaModel})", backendId = id)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Ollama exception: ${e.message}")
            LlmResult.Fail(LlmError.Other(e.message ?: "Erro de conexão Ollama"), id)
        }
    }

    override suspend fun stream(
        req: LlmRequest,
        cfg: LLMConfig,
        onDelta: (String) -> Unit
    ): LlmResult {
        if (!isConfigured(cfg)) return LlmResult.Fail(LlmError.NotConfigured, id)
        val baseUrl = cfg.ollamaBaseUrl.trim().trimEnd('/')
        val endpoint = "$baseUrl/api/chat"
        val messagesArr = JSONArray().apply {
            if (req.system.isNotBlank()) {
                put(JSONObject().put("role", "system").put("content", req.system))
            }
            for ((role, text) in TurnNormalizer.normalize(req.turns)) {
                val ollamaRole = if (role == "user") "user" else "assistant"
                put(JSONObject().put("role", ollamaRole).put("content", text))
            }
        }
        val payload = JSONObject().apply {
            put("model", cfg.ollamaModel)
            put("messages", messagesArr)
            put("stream", true)
        }
        return try {
            val request = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            ollamaClient.newCall(request).await().use { response ->
                if (!response.isSuccessful) {
                    return LlmResult.Fail(mapHttpError(response.code, null), id)
                }
                val source = response.body?.source() ?: return LlmResult.Fail(LlmError.Parse, id)
                val filter = ThinkTagStreamFilter()
                val fullText = StringBuilder()

                while (!source.exhausted()) {
                    currentCoroutineContext().ensureActive()
                    val line = source.readUtf8Line() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isBlank()) continue
                    val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: continue
                    val delta = root.optJSONObject("message")?.optString("content", "").orEmpty()
                        .ifEmpty { root.optString("response", "") }
                    if (delta.isNotEmpty()) {
                        val cleanDelta = filter.feed(delta)
                        if (cleanDelta.isNotEmpty()) {
                            fullText.append(cleanDelta)
                            onDelta(cleanDelta)
                        }
                    }
                    if (root.optBoolean("done", false)) break
                }
                val tail = filter.flush()
                if (tail.isNotEmpty()) {
                    fullText.append(tail)
                    onDelta(tail)
                }
                val finalText = fullText.toString().trim()
                if (finalText.isBlank()) {
                    LlmResult.Fail(LlmError.Parse, id)
                } else {
                    LlmResult.Ok(finalText, label = "Ollama (${cfg.ollamaModel})", backendId = id)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Ollama stream exception: ${e.message}")
            LlmResult.Fail(LlmError.Other(e.message ?: "Erro de conexão Ollama stream"), id)
        }
    }

    companion object {
        private const val TAG = "OllamaLlmBackend"
    }
}

/**
 * Backend on-device (MediaPipe / LiteRT) via [NativeLlmManager].
 */
class NativeOnDeviceLlmBackend(
    private val contextProvider: () -> Context?
) : LlmBackend {

    override val id: String = LlmBackend.ID_NATIVE
    override val isOnline: Boolean = false

    override fun isConfigured(cfg: LLMConfig): Boolean {
        val ctx = contextProvider() ?: return false
        return runCatching { NativeLlmManager.getInstance(ctx).getActiveModelSpec() != null }
            .getOrDefault(false)
    }

    override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult {
        val ctx = contextProvider() ?: return LlmResult.Fail(LlmError.NotConfigured, id)
        val mgr = runCatching { NativeLlmManager.getInstance(ctx) }.getOrNull()
            ?: return LlmResult.Fail(LlmError.NotConfigured, id)
        if (mgr.getActiveModelSpec() == null) {
            return LlmResult.Fail(LlmError.NotConfigured, id)
        }

        val normalizedTurns = TurnNormalizer.normalize(req.turns).takeLast(NATIVE_MAX_CONTEXT_TURNS)
        val prompt = buildCompactNativeUserPrompt(normalizedTurns)

        val res = mgr.generateNativeResponse(
            systemInstruction = req.system,
            prompt = prompt,
            temperature = req.temperature,
            turns = normalizedTurns,
            maxTokens = req.maxTokens
        )
        return res.fold(
            onSuccess = { (text, backendInfo) ->
                if (text.isBlank()) LlmResult.Fail(LlmError.Parse, id)
                else LlmResult.Ok(text, label = backendInfo, backendId = id)
            },
            onFailure = { err ->
                LlmResult.Fail(LlmError.Other(err.message ?: "Falha na inferência on-device"), id)
            }
        )
    }

    override suspend fun stream(
        req: LlmRequest,
        cfg: LLMConfig,
        onDelta: (String) -> Unit
    ): LlmResult {
        val ctx = contextProvider() ?: return LlmResult.Fail(LlmError.NotConfigured, id)
        val mgr = runCatching { NativeLlmManager.getInstance(ctx) }.getOrNull()
            ?: return LlmResult.Fail(LlmError.NotConfigured, id)
        if (mgr.getActiveModelSpec() == null) {
            return LlmResult.Fail(LlmError.NotConfigured, id)
        }

        val normalizedTurns = TurnNormalizer.normalize(req.turns).takeLast(NATIVE_MAX_CONTEXT_TURNS)
        val prompt = buildCompactNativeUserPrompt(normalizedTurns)

        val res = mgr.streamNativeResponse(
            systemInstruction = req.system,
            prompt = prompt,
            temperature = req.temperature,
            turns = normalizedTurns,
            maxTokens = req.maxTokens,
            onDelta = onDelta
        )
        return res.fold(
            onSuccess = { (text, backendInfo) ->
                if (text.isBlank()) LlmResult.Fail(LlmError.Parse, id)
                else LlmResult.Ok(text, label = backendInfo, backendId = id)
            },
            onFailure = { err ->
                LlmResult.Fail(LlmError.Other(err.message ?: "Falha no streaming on-device"), id)
            }
        )
    }

    companion object {
        internal const val NATIVE_MAX_CONTEXT_TURNS = 7

        internal fun buildCompactNativeUserPrompt(turns: List<Pair<String, String>>): String {
            val recent = TurnNormalizer.normalize(turns).takeLast(NATIVE_MAX_CONTEXT_TURNS)
            if (recent.isEmpty()) return ""
            if (recent.size == 1 && recent.first().first == "user") {
                return recent.first().second
            }
            val latestUserIdx = recent.indexOfLast { it.first == "user" }
            if (latestUserIdx <= 0) {
                return recent.joinToString("\n") { (role, text) ->
                    if (role == "user") "Aluno: $text" else "Tutor: $text"
                }
            }
            val prior = recent.subList(0, latestUserIdx).joinToString("\n") { (role, text) ->
                if (role == "user") "Aluno: $text" else "Tutor: $text"
            }
            val currentMsg = recent[latestUserIdx].second
            return "$prior\n\n$currentMsg"
        }
    }
}

/**
 * Circuit Breaker leve por backend (RF-95 / E43).
 * - Abre após [failureThreshold] falhas consecutivas de infraestrutura (`5xx`, timeout, offline, 429, Other).
 * - NUNCA abre em erros de cliente/autenticação (`400`, `401`, `403`, `404`, `NotConfigured`, `Blocked`).
 * - Após [cooldownMs], transita para `HALF_OPEN` permitindo uma sonda controlada.
 */
class LlmCircuitBreaker(
    private val failureThreshold: Int = 3,
    private val cooldownMs: Long = 30_000L,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    enum class CircuitState { CLOSED, OPEN, HALF_OPEN }

    private data class Entry(
        var consecutiveFailures: Int = 0,
        var state: CircuitState = CircuitState.CLOSED,
        var openedAtMs: Long = 0L,
        var halfOpenProbeInFlight: Boolean = false
    )

    private val entries = java.util.concurrent.ConcurrentHashMap<String, Entry>()

    @Synchronized
    fun canAttempt(backendId: String): Boolean {
        val entry = entries[backendId] ?: return true
        return when (entry.state) {
            CircuitState.CLOSED -> true
            CircuitState.OPEN -> {
                val now = clock()
                if ((now - entry.openedAtMs) >= cooldownMs) {
                    entry.state = CircuitState.HALF_OPEN
                    entry.halfOpenProbeInFlight = true
                    true
                } else {
                    false
                }
            }
            CircuitState.HALF_OPEN -> {
                if (entry.halfOpenProbeInFlight) {
                    false
                } else {
                    entry.halfOpenProbeInFlight = true
                    true
                }
            }
        }
    }

    @Synchronized
    fun recordSuccess(backendId: String) {
        entries.remove(backendId)
    }

    @Synchronized
    fun recordFailure(backendId: String, error: LlmError) {
        val entry = entries[backendId]
        if (!isInfrastructureFailure(error)) {
            if (entry != null && entry.state == CircuitState.HALF_OPEN) {
                entry.halfOpenProbeInFlight = false
            }
            return
        }
        val activeEntry = entry ?: entries.getOrPut(backendId) { Entry() }
        activeEntry.halfOpenProbeInFlight = false
        if (activeEntry.state == CircuitState.HALF_OPEN) {
            activeEntry.state = CircuitState.OPEN
            activeEntry.openedAtMs = clock()
            activeEntry.consecutiveFailures = failureThreshold
            return
        }
        activeEntry.consecutiveFailures += 1
        if (activeEntry.consecutiveFailures >= failureThreshold) {
            activeEntry.state = CircuitState.OPEN
            activeEntry.openedAtMs = clock()
        }
    }

    @Synchronized
    fun stateOf(backendId: String): CircuitState {
        val entry = entries[backendId] ?: return CircuitState.CLOSED
        if (entry.state == CircuitState.OPEN && (clock() - entry.openedAtMs) >= cooldownMs) {
            return CircuitState.HALF_OPEN
        }
        return entry.state
    }

    @Synchronized
    fun reset(backendId: String? = null) {
        if (backendId == null) entries.clear() else entries.remove(backendId)
    }

    companion object {
        fun isInfrastructureFailure(error: LlmError): Boolean = when (error) {
            is LlmError.Timeout,
            is LlmError.Offline,
            is LlmError.RateLimit,
            is LlmError.Other -> true
            is LlmError.Http -> error.code >= 500 || error.code == 429
            is LlmError.Auth,
            is LlmError.NotConfigured,
            is LlmError.Blocked,
            is LlmError.Parse -> false
        }
    }
}

/**
 * Cadeia única de fallback com timeout global, erros tipados e Circuit Breaker por backend.
 */
class FallbackChain(
    private val backends: Map<String, LlmBackend>,
    private val isOnlineProvider: () -> Boolean = { true },
    private val circuitBreaker: LlmCircuitBreaker = LlmCircuitBreaker()
) {
    suspend fun run(
        req: LlmRequest,
        cfg: LLMConfig,
        order: List<String>,
        timeoutMs: Long = 45_000L
    ): LlmResult {
        var primaryFailure: LlmResult.Fail? = null
        var currentAttemptBackendId: String? = null
        val result = withTimeoutOrNull(timeoutMs) {
            var lastFailure: LlmResult.Fail = LlmResult.Fail(LlmError.NotConfigured)
            val online = isOnlineProvider()

            for (backendId in order.distinct()) {
                val backend = backends[backendId] ?: continue
                if (!backend.isConfigured(cfg)) {
                    continue
                }
                if (backend.requiresInternet(cfg) && !online) {
                    val offlineFail = LlmResult.Fail(LlmError.Offline, backendId)
                    if (primaryFailure == null) primaryFailure = offlineFail
                    lastFailure = offlineFail
                    continue
                }
                if (!circuitBreaker.canAttempt(backendId)) {
                    val cbFail = LlmResult.Fail(
                        LlmError.Other("Circuito temporariamente aberto para $backendId; tentando alternativa."),
                        backendId
                    )
                    if (primaryFailure == null) primaryFailure = cbFail
                    lastFailure = cbFail
                    continue
                }
                currentAttemptBackendId = backendId
                val startMs = System.currentTimeMillis()
                val category = if (backendId == LlmBackend.ID_NATIVE) {
                    com.example.data.diagnostics.MetricCategory.LLM_NATIVE
                } else {
                    com.example.data.diagnostics.MetricCategory.LLM_CLOUD
                }
                val outcome = try {
                    when (val rawOutcome = backend.complete(req, cfg)) {
                        is LlmResult.Ok -> {
                            val cleanText = ThinkTagStreamFilter().let { f ->
                                (f.feed(rawOutcome.text) + f.flush()).trim()
                            }
                            if (cleanText.isBlank()) {
                                LlmResult.Fail(LlmError.Parse, backendId)
                            } else if (cleanText == rawOutcome.text) {
                                rawOutcome
                            } else {
                                rawOutcome.copy(text = cleanText)
                            }
                        }
                        is LlmResult.Fail -> rawOutcome
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    LlmResult.Fail(
                        LlmError.Other(t.message ?: "Falha inesperada no backend $backendId"),
                        backendId
                    )
                }
                when (val attempt = outcome) {
                    is LlmResult.Ok -> {
                        circuitBreaker.recordSuccess(backendId)
                        val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                        com.example.data.diagnostics.AppMetricsTracker.record(
                            category = category,
                            operation = "FallbackChain.run",
                            durationMs = elapsedMs,
                            success = true,
                            provider = backendId,
                            model = attempt.label
                        )
                        return@withTimeoutOrNull attempt
                    }
                    is LlmResult.Fail -> {
                        circuitBreaker.recordFailure(backendId, attempt.error)
                        val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                        com.example.data.diagnostics.AppMetricsTracker.record(
                            category = category,
                            operation = "FallbackChain.run",
                            durationMs = elapsedMs,
                            success = false,
                            provider = backendId,
                            detail = attempt.error.toString()
                        )
                        if (primaryFailure == null) primaryFailure = attempt
                        lastFailure = attempt
                        reportLlmFailureToDiagnostics(
                            fail = attempt,
                            operation = "FallbackChain.run($backendId)",
                            severity = ErrorSeverity.WARN
                        )
                    }
                }
            }
            val finalFailure = primaryFailure ?: lastFailure
            if (finalFailure.error !is LlmError.NotConfigured) {
                reportLlmFailureToDiagnostics(
                    fail = finalFailure,
                    operation = "FallbackChain.run(final)",
                    severity = ErrorSeverity.ERROR
                )
            }
            finalFailure
        }
        return result ?: (primaryFailure ?: LlmResult.Fail(LlmError.Timeout, currentAttemptBackendId.orEmpty())).also {
            reportLlmFailureToDiagnostics(
                fail = it,
                operation = "FallbackChain.run(timeout=${timeoutMs}ms)",
                severity = ErrorSeverity.ERROR
            )
        }
    }

    suspend fun runStream(
        req: LlmRequest,
        cfg: LLMConfig,
        order: List<String>,
        timeoutMs: Long = 45_000L,
        onAccumulatedText: (String) -> Unit
    ): LlmResult {
        var primaryFailure: LlmResult.Fail? = null
        var currentAttemptBackendId: String? = null
        val result = withTimeoutOrNull(timeoutMs) {
            var lastFailure: LlmResult.Fail = LlmResult.Fail(LlmError.NotConfigured)
            val online = isOnlineProvider()

            val configuredOrder = order.distinct().filter { backendId ->
                backends[backendId]?.isConfigured(cfg) == true
            }
            for ((index, backendId) in configuredOrder.withIndex()) {
                val backend = backends[backendId] ?: continue
                if (backend.requiresInternet(cfg) && !online) {
                    val offlineFail = LlmResult.Fail(LlmError.Offline, backendId)
                    if (primaryFailure == null) primaryFailure = offlineFail
                    lastFailure = offlineFail
                    continue
                }
                if (!circuitBreaker.canAttempt(backendId)) {
                    val cbFail = LlmResult.Fail(
                        LlmError.Other("Circuito temporariamente aberto para $backendId; tentando alternativa."),
                        backendId
                    )
                    if (primaryFailure == null) primaryFailure = cbFail
                    lastFailure = cbFail
                    continue
                }
                currentAttemptBackendId = backendId
                val accumulated = StringBuilder()
                val startMs = System.currentTimeMillis()
                var firstDeltaMs: Long? = null
                val category = if (backendId == LlmBackend.ID_NATIVE) {
                    com.example.data.diagnostics.MetricCategory.LLM_NATIVE
                } else {
                    com.example.data.diagnostics.MetricCategory.LLM_CLOUD
                }
                val outcome = try {
                    when (val rawOutcome = backend.stream(req, cfg) { delta ->
                        if (firstDeltaMs == null && delta.isNotEmpty()) {
                            firstDeltaMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                        }
                        accumulated.append(delta)
                        onAccumulatedText(accumulated.toString())
                    }) {
                        is LlmResult.Ok -> {
                            val cleanText = ThinkTagStreamFilter().let { f ->
                                (f.feed(rawOutcome.text) + f.flush()).trim()
                            }
                            if (cleanText.isBlank()) {
                                LlmResult.Fail(LlmError.Parse, backendId)
                            } else if (cleanText == rawOutcome.text) {
                                rawOutcome
                            } else {
                                rawOutcome.copy(text = cleanText)
                            }
                        }
                        is LlmResult.Fail -> rawOutcome
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    LlmResult.Fail(
                        LlmError.Other(t.message ?: "Falha inesperada no streaming do backend $backendId"),
                        backendId
                    )
                }
                when (val attempt = outcome) {
                    is LlmResult.Ok -> {
                        circuitBreaker.recordSuccess(backendId)
                        val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                        com.example.data.diagnostics.AppMetricsTracker.record(
                            category = category,
                            operation = "FallbackChain.runStream",
                            durationMs = elapsedMs,
                            success = true,
                            ttftMs = firstDeltaMs,
                            provider = backendId,
                            model = attempt.label
                        )
                        return@withTimeoutOrNull attempt
                    }
                    is LlmResult.Fail -> {
                        circuitBreaker.recordFailure(backendId, attempt.error)
                        val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                        com.example.data.diagnostics.AppMetricsTracker.record(
                            category = category,
                            operation = "FallbackChain.runStream",
                            durationMs = elapsedMs,
                            success = false,
                            ttftMs = firstDeltaMs,
                            provider = backendId,
                            detail = attempt.error.toString()
                        )
                        if (primaryFailure == null) primaryFailure = attempt
                        lastFailure = attempt
                        if (index < configuredOrder.lastIndex) {
                            if (accumulated.isNotEmpty()) {
                                onAccumulatedText("")
                            }
                            reportLlmFailureToDiagnostics(
                                fail = attempt,
                                operation = "FallbackChain.runStream($backendId)",
                                severity = ErrorSeverity.WARN
                            )
                        }
                    }
                }
            }
            val finalFailure = primaryFailure ?: lastFailure
            if (finalFailure.error !is LlmError.NotConfigured) {
                reportLlmFailureToDiagnostics(
                    fail = finalFailure,
                    operation = "FallbackChain.runStream(final)",
                    severity = ErrorSeverity.ERROR
                )
            }
            finalFailure
        }
        return result ?: (primaryFailure ?: LlmResult.Fail(LlmError.Timeout, currentAttemptBackendId.orEmpty())).also {
            reportLlmFailureToDiagnostics(
                fail = it,
                operation = "FallbackChain.runStream(timeout=${timeoutMs}ms)",
                severity = ErrorSeverity.ERROR
            )
        }
    }
}

internal fun reportLlmFailureToDiagnostics(
    fail: LlmResult.Fail,
    operation: String,
    severity: ErrorSeverity
) {
    val backendId = fail.backendId.ifBlank { "UNKNOWN" }
    val domain = if (backendId == LlmBackend.ID_NATIVE) {
        ErrorDomain.LLM_ON_DEVICE
    } else {
        ErrorDomain.LLM_CLOUD
    }
    val (code, userMsg, techDetail) = when (val err = fail.error) {
        is LlmError.Offline -> Triple(
            "ERR-LLM-OFFLINE",
            "Dispositivo sem conexão de rede para consultar $backendId.",
            "Offline check failed for backend=$backendId"
        )
        is LlmError.Auth -> Triple(
            "ERR-LLM-AUTH-401",
            "Chave de API inválida ou sem permissão em $backendId (HTTP 401/403).",
            "Authentication/Authorization rejected by backend=$backendId"
        )
        is LlmError.Blocked -> Triple(
            "ERR-LLM-BLOCKED",
            "Resposta bloqueada pelo filtro de segurança do provedor ($backendId).",
            "Safety filter blocked response on backend=$backendId"
        )
        is LlmError.Timeout -> Triple(
            "ERR-LLM-TIMEOUT",
            "Tempo limite excedido ao aguardar resposta da IA ($backendId).",
            "Request timed out on backend=$backendId"
        )
        is LlmError.NotConfigured -> Triple(
            "ERR-LLM-NOT-CONFIGURED",
            "Provedor $backendId não configurado.",
            "Backend $backendId is not configured"
        )
        is LlmError.RateLimit -> Triple(
            "ERR-LLM-RATE-LIMIT-429",
            "Limite de requisições (HTTP 429) atingido em $backendId.",
            "Rate limit HTTP 429 on backend=$backendId (retryAfterMs=${err.retryAfterMs})"
        )
        is LlmError.Http -> Triple(
            "ERR-LLM-HTTP-${err.code}",
            "Erro HTTP ${err.code} retornado por $backendId.",
            "HTTP ${err.code} on backend=$backendId: ${err.detail.orEmpty()}"
        )
        is LlmError.Parse -> Triple(
            "ERR-LLM-PARSE",
            "Resposta vazia ou em formato inesperado de $backendId.",
            "Failed to parse or empty response payload from backend=$backendId"
        )
        is LlmError.Other -> Triple(
            if (domain == ErrorDomain.LLM_ON_DEVICE) "ERR-NATIVE-INFER" else "ERR-LLM-NETWORK",
            "Falha ao comunicar com $backendId: ${err.message}",
            err.message
        )
    }

    AppErrorReporter.report(
        domain = domain,
        code = code,
        operation = operation,
        throwable = IllegalStateException(techDetail),
        userMessage = userMsg,
        severity = severity,
        metadata = mapOf("backend" to backendId)
    )
}

internal fun extractApiErrorDetail(rawBody: String?): String? {
    val body = rawBody?.trim().orEmpty()
    if (body.isBlank()) return null
    val parsed = runCatching {
        val root = JSONObject(body)
        val err = root.optJSONObject("error")
        err?.optString("message", "")?.trim().orEmpty()
            .ifBlank { root.optString("message", "").trim() }
    }.getOrNull().orEmpty()
    return parsed
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(160)
        .takeIf { it.isNotBlank() }
}

internal fun isUpstreamModelUnavailableDetail(detail: String?): Boolean {
    val lower = detail?.trim()?.lowercase().orEmpty()
    if (lower.isBlank()) return false
    return lower.contains("model is unavailable") ||
        lower.contains("upstream request failed") ||
        lower.contains("no endpoints found") ||
        lower.contains("not a valid model")
}

internal fun mapHttpError(
    code: Int,
    retryAfterHeader: String? = null,
    detail: String? = null
): LlmError = when (code) {
    401, 403 -> LlmError.Auth
    429 -> {
        val seconds = retryAfterHeader?.trim()?.toLongOrNull()
        LlmError.RateLimit(retryAfterMs = seconds?.times(1000L))
    }
    else -> LlmError.Http(code, detail?.takeIf { it.isNotBlank() })
}
