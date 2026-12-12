package com.example.data.llm

import androidx.compose.runtime.Immutable
import com.example.data.diagnostics.SensitiveDataRedactor
import com.example.data.llm.OpenAiCompatLlmBackend.Companion.applyOpenAiCompatProviderHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

@Immutable
data class AutoDetectUiState(
    val isDetecting: Boolean = false,
    val detectedProviderLabel: String? = null,
    val detectedProvider: LLMProvider? = null,
    val detectedBaseUrl: String? = null,
    val selectedModel: String? = null,
    val availableModels: List<String> = emptyList(),
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val isConnected: Boolean = false,
    val requiresExplicitServerUrl: Boolean = false
)

enum class CandidateKind {
    GEMINI,
    OPENAI_COMPAT,
    ANTHROPIC,
    OLLAMA
}

data class ProbeCandidate(
    val kind: CandidateKind,
    val provider: LLMProvider,
    val label: String,
    val baseUrl: String
)

sealed interface InputClassification {
    data class ServerUrl(
        val normalizedUrl: String,
        val isAllowed: Boolean,
        val looksLikeOllama: Boolean
    ) : InputClassification

    data class ApiKey(
        val key: String,
        val primaryLabel: String?,
        val candidates: List<ProbeCandidate>,
        val isAmbiguousPrefix: Boolean
    ) : InputClassification

    data object Empty : InputClassification
}

data class ProbeHttpResponse(
    val statusCode: Int,
    val body: String
)

fun interface ProbeHttpExecutor {
    suspend fun get(url: String, headers: Map<String, String>): ProbeHttpResponse
}

/**
 * Detector automático de provedor/servidor para chaves BYOK ou URLs de servidor próprio (RF-196).
 * Nunca rejeita chaves por regex restritiva (inclui prefixos Gemini `AIza` e `AQ.`);
 * ranqueia candidatos por prefixo e valida de fato via `GET /models` (ou `/api/tags`).
 */
object ApiKeyAutoDetector {

    private const val GEMINI_MODELS_URL =
        "https://generativelanguage.googleapis.com/v1beta/models?pageSize=1000"
    private const val OPENAI_BASE_URL = "https://api.openai.com/v1"
    private const val ANTHROPIC_BASE_URL = "https://api.anthropic.com/v1"
    private const val GROQ_BASE_URL = "https://api.groq.com/openai/v1"
    private const val XAI_BASE_URL = "https://api.x.ai/v1"
    private const val PERPLEXITY_BASE_URL = "https://api.perplexity.ai"

    private val defaultHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    internal val okHttpExecutor = ProbeHttpExecutor { url, headers ->
        withContext(Dispatchers.IO) {
            val builder = Request.Builder()
                .url(url)
                .get()
                .applyOpenAiCompatProviderHeaders(url)
            headers.forEach { (k, v) -> builder.addHeader(k, v) }
            defaultHttpClient.newCall(builder.build()).execute().use { resp ->
                ProbeHttpResponse(
                    statusCode = resp.code,
                    body = resp.body?.string().orEmpty()
                )
            }
        }
    }

    fun isServerUrlInput(rawInput: String): Boolean {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return false
        val lower = trimmed.lowercase()
        return lower.startsWith("https://") ||
            lower.startsWith("http://") ||
            lower.startsWith("localhost:") ||
            lower.startsWith("127.0.0.1:") ||
            lower.startsWith("10.0.2.2:") ||
            lower == "localhost"
    }

    fun normalizeServerUrlInput(rawInput: String): String {
        val trimmed = rawInput.trim().trimEnd('/')
        val lower = trimmed.lowercase()
        return when {
            lower.startsWith("https://") || lower.startsWith("http://") -> trimmed
            lower.startsWith("localhost") ||
                lower.startsWith("127.0.0.1") ||
                lower.startsWith("10.0.2.2") -> "http://$trimmed"
            else -> "https://$trimmed"
        }
    }

    fun classifyInput(rawInput: String): InputClassification {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return InputClassification.Empty

        if (isServerUrlInput(trimmed)) {
            val normalized = normalizeServerUrlInput(trimmed)
            val isAllowed = OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl(normalized)
            val lower = normalized.lowercase()
            val looksLikeOllama = lower.contains(":11434") ||
                lower.contains("ollama") ||
                lower.startsWith("http://localhost") ||
                lower.startsWith("http://127.0.0.1") ||
                lower.startsWith("http://10.0.2.2")
            return InputClassification.ServerUrl(
                normalizedUrl = normalized,
                isAllowed = isAllowed,
                looksLikeOllama = looksLikeOllama
            )
        }

        val candidates: List<ProbeCandidate>
        val primaryLabel: String?
        val ambiguous: Boolean

        when {
            trimmed.startsWith("AIza") || trimmed.startsWith("AQ.") -> {
                primaryLabel = "Google Gemini"
                candidates = listOf(geminiCandidate())
                ambiguous = false
            }
            trimmed.startsWith("sk-or-") -> {
                primaryLabel = "OpenRouter"
                candidates = listOf(
                    ProbeCandidate(
                        kind = CandidateKind.OPENAI_COMPAT,
                        provider = LLMProvider.CUSTOM_API,
                        label = "OpenRouter",
                        baseUrl = OpenAiCompatLlmBackend.OPENROUTER_BASE_URL
                    )
                )
                ambiguous = false
            }
            trimmed.startsWith("sk-ant-") -> {
                primaryLabel = "Anthropic"
                candidates = listOf(
                    ProbeCandidate(
                        kind = CandidateKind.ANTHROPIC,
                        provider = LLMProvider.CUSTOM_API,
                        label = "Anthropic",
                        baseUrl = ANTHROPIC_BASE_URL
                    )
                )
                ambiguous = false
            }
            trimmed.startsWith("gsk_") -> {
                primaryLabel = "Groq"
                candidates = listOf(
                    ProbeCandidate(
                        kind = CandidateKind.OPENAI_COMPAT,
                        provider = LLMProvider.CUSTOM_API,
                        label = "Groq",
                        baseUrl = GROQ_BASE_URL
                    )
                )
                ambiguous = false
            }
            trimmed.startsWith("xai-") -> {
                primaryLabel = "xAI (Grok)"
                candidates = listOf(
                    ProbeCandidate(
                        kind = CandidateKind.OPENAI_COMPAT,
                        provider = LLMProvider.CUSTOM_API,
                        label = "xAI (Grok)",
                        baseUrl = XAI_BASE_URL
                    )
                )
                ambiguous = false
            }
            trimmed.startsWith("pplx-") -> {
                primaryLabel = "Perplexity"
                candidates = listOf(
                    ProbeCandidate(
                        kind = CandidateKind.OPENAI_COMPAT,
                        provider = LLMProvider.CUSTOM_API,
                        label = "Perplexity",
                        baseUrl = PERPLEXITY_BASE_URL
                    )
                )
                ambiguous = false
            }
            trimmed.startsWith("oc_sk_") -> {
                primaryLabel = "OpenCode"
                candidates = listOf(
                    ProbeCandidate(
                        kind = CandidateKind.OPENAI_COMPAT,
                        provider = LLMProvider.CUSTOM_API,
                        label = "OpenCode",
                        baseUrl = OpenAiCompatLlmBackend.OPENCODE_BASE_URL
                    )
                )
                ambiguous = false
            }
            trimmed.startsWith("hf_") -> {
                primaryLabel = "Hugging Face"
                candidates = listOf(
                    ProbeCandidate(
                        kind = CandidateKind.OPENAI_COMPAT,
                        provider = LLMProvider.CUSTOM_API,
                        label = "Hugging Face",
                        baseUrl = OpenAiCompatLlmBackend.HUGGINGFACE_BASE_URL
                    )
                )
                ambiguous = false
            }
            trimmed.startsWith("sk-") -> {
                primaryLabel = "OpenAI / Compatível"
                candidates = listOf(
                    ProbeCandidate(
                        kind = CandidateKind.OPENAI_COMPAT,
                        provider = LLMProvider.CUSTOM_API,
                        label = "OpenAI",
                        baseUrl = OPENAI_BASE_URL
                    ),
                    ProbeCandidate(
                        kind = CandidateKind.OPENAI_COMPAT,
                        provider = LLMProvider.CUSTOM_API,
                        label = "OpenCode",
                        baseUrl = OpenAiCompatLlmBackend.OPENCODE_BASE_URL
                    ),
                    ProbeCandidate(
                        kind = CandidateKind.OPENAI_COMPAT,
                        provider = LLMProvider.CUSTOM_API,
                        label = "OpenRouter",
                        baseUrl = OpenAiCompatLlmBackend.OPENROUTER_BASE_URL
                    )
                )
                ambiguous = true
            }
            else -> {
                primaryLabel = null
                candidates = listOf(
                    geminiCandidate(),
                    ProbeCandidate(
                        kind = CandidateKind.OPENAI_COMPAT,
                        provider = LLMProvider.CUSTOM_API,
                        label = "OpenAI",
                        baseUrl = OPENAI_BASE_URL
                    ),
                    ProbeCandidate(
                        kind = CandidateKind.OPENAI_COMPAT,
                        provider = LLMProvider.CUSTOM_API,
                        label = "OpenRouter",
                        baseUrl = OpenAiCompatLlmBackend.OPENROUTER_BASE_URL
                    )
                )
                ambiguous = true
            }
        }

        return InputClassification.ApiKey(
            key = trimmed,
            primaryLabel = primaryLabel,
            candidates = candidates,
            isAmbiguousPrefix = ambiguous
        )
    }

    suspend fun detectAndValidate(
        rawInput: String,
        executor: ProbeHttpExecutor = okHttpExecutor
    ): AutoDetectUiState {
        return when (val classification = classifyInput(rawInput)) {
            InputClassification.Empty -> AutoDetectUiState(
                isDetecting = false,
                statusMessage = "Cole uma chave de API ou URL de servidor próprio.",
                isError = true
            )
            is InputClassification.ServerUrl -> probeServerUrl(classification, executor)
            is InputClassification.ApiKey -> probeApiKeyCandidates(classification, executor)
        }
    }

    private suspend fun probeServerUrl(
        server: InputClassification.ServerUrl,
        executor: ProbeHttpExecutor
    ): AutoDetectUiState {
        if (!server.isAllowed) {
            return AutoDetectUiState(
                isDetecting = false,
                detectedBaseUrl = server.normalizedUrl,
                statusMessage = "Use https:// para servidores externos (HTTP simples permitido apenas em localhost).",
                isError = true
            )
        }

        if (server.looksLikeOllama) {
            val ollamaProbe = probeCandidate(
                candidate = ProbeCandidate(
                    kind = CandidateKind.OLLAMA,
                    provider = LLMProvider.OLLAMA,
                    label = "Ollama",
                    baseUrl = server.normalizedUrl
                ),
                apiKey = "",
                executor = executor
            )
            if (ollamaProbe.isSuccess) return ollamaProbe.getOrThrow()
        }

        val customLabel = OpenAiCompatLlmBackend.resolveProviderDisplayName(server.normalizedUrl)
        val customProbe = probeCandidate(
            candidate = ProbeCandidate(
                kind = CandidateKind.OPENAI_COMPAT,
                provider = LLMProvider.CUSTOM_API,
                label = customLabel,
                baseUrl = server.normalizedUrl
            ),
            apiKey = "",
            executor = executor
        )
        return customProbe.getOrElse { err ->
            val safeError = SensitiveDataRedactor.redact(err.message ?: "Não foi possível validar o servidor.")
            AutoDetectUiState(
                isDetecting = false,
                detectedProviderLabel = if (server.looksLikeOllama) "Ollama" else customLabel,
                detectedProvider = if (server.looksLikeOllama) LLMProvider.OLLAMA else LLMProvider.CUSTOM_API,
                detectedBaseUrl = server.normalizedUrl,
                statusMessage = safeError,
                isError = true,
                isConnected = false
            )
        }
    }

    private suspend fun probeApiKeyCandidates(
        classified: InputClassification.ApiKey,
        executor: ProbeHttpExecutor
    ): AutoDetectUiState = coroutineScope {
        val deferredResults = classified.candidates.map { candidate ->
            async {
                candidate to probeCandidate(candidate, classified.key, executor)
            }
        }
        val outcomes = deferredResults.awaitAll()
        val firstSuccess = outcomes.firstOrNull { (_, res) -> res.isSuccess }?.second?.getOrNull()
        if (firstSuccess != null) {
            return@coroutineScope firstSuccess
        }

        val fallbackCandidate = classified.candidates.firstOrNull()
        val firstFailureMsg = outcomes.firstNotNullOfOrNull { (_, res) -> res.exceptionOrNull()?.message }
            ?.let { SensitiveDataRedactor.redact(it) }
            ?: "Não foi possível validar a chave informada."
        AutoDetectUiState(
            isDetecting = false,
            detectedProviderLabel = classified.primaryLabel ?: fallbackCandidate?.label,
            detectedProvider = fallbackCandidate?.provider,
            detectedBaseUrl = fallbackCandidate?.baseUrl,
            statusMessage = firstFailureMsg,
            isError = true,
            isConnected = false,
            requiresExplicitServerUrl = classified.isAmbiguousPrefix
        )
    }

    private suspend fun probeCandidate(
        candidate: ProbeCandidate,
        apiKey: String,
        executor: ProbeHttpExecutor
    ): Result<AutoDetectUiState> {
        return try {
            when (candidate.kind) {
                CandidateKind.GEMINI -> {
                    val resp = executor.get(
                        url = GEMINI_MODELS_URL,
                        headers = mapOf("x-goog-api-key" to apiKey)
                    )
                    if (resp.statusCode !in 200..299) {
                        return Result.failure(
                            IllegalStateException(mapHttpFailure(candidate.label, resp.statusCode))
                        )
                    }
                    val parsed = parseGeminiModels(resp.body)
                    val ranked = LLMManager.rankGeminiChatModels(parsed).ifEmpty { parsed }
                    val chosen = ranked.firstOrNull()
                        ?: return Result.failure(IllegalStateException("Nenhum modelo de texto retornado pelo Gemini."))
                    Result.success(
                        AutoDetectUiState(
                            isDetecting = false,
                            detectedProviderLabel = candidate.label,
                            detectedProvider = LLMProvider.GEMINI,
                            detectedBaseUrl = null,
                            selectedModel = chosen,
                            availableModels = ranked,
                            statusMessage = "${candidate.label} conectado • $chosen",
                            isError = false,
                            isConnected = true
                        )
                    )
                }
                CandidateKind.ANTHROPIC -> {
                    val endpoint = "${candidate.baseUrl.trimEnd('/')}/models"
                    val resp = executor.get(
                        url = endpoint,
                        headers = mapOf(
                            "x-api-key" to apiKey,
                            "anthropic-version" to "2023-06-01"
                        )
                    )
                    if (resp.statusCode !in 200..299) {
                        return Result.failure(
                            IllegalStateException(mapHttpFailure(candidate.label, resp.statusCode))
                        )
                    }
                    val models = parseOpenAiCompatModels(resp.body)
                    val chosen = models.firstOrNull() ?: "claude-3-5-sonnet-latest"
                    Result.success(
                        AutoDetectUiState(
                            isDetecting = false,
                            detectedProviderLabel = candidate.label,
                            detectedProvider = LLMProvider.CUSTOM_API,
                            detectedBaseUrl = candidate.baseUrl,
                            selectedModel = chosen,
                            availableModels = models.ifEmpty { listOf(chosen) },
                            statusMessage = "${candidate.label} conectado • $chosen",
                            isError = false,
                            isConnected = true
                        )
                    )
                }
                CandidateKind.OPENAI_COMPAT -> {
                    val endpoint = OpenAiCompatLlmBackend.resolveModelsEndpoint(candidate.baseUrl)
                    val headers = if (apiKey.isNotBlank()) {
                        mapOf("Authorization" to "Bearer $apiKey")
                    } else {
                        emptyMap()
                    }
                    val resp = executor.get(url = endpoint, headers = headers)
                    if (resp.statusCode !in 200..299) {
                        return Result.failure(
                            IllegalStateException(mapHttpFailure(candidate.label, resp.statusCode))
                        )
                    }
                    val models = rankOpenAiCompatModels(
                        baseUrl = candidate.baseUrl,
                        models = parseOpenAiCompatModels(resp.body)
                    )
                    val chosen = models.firstOrNull()
                        ?: return Result.failure(
                            IllegalStateException("Servidor ${candidate.label} não retornou modelos compatíveis.")
                        )
                    Result.success(
                        AutoDetectUiState(
                            isDetecting = false,
                            detectedProviderLabel = candidate.label,
                            detectedProvider = LLMProvider.CUSTOM_API,
                            detectedBaseUrl = candidate.baseUrl,
                            selectedModel = chosen,
                            availableModels = models,
                            statusMessage = "${candidate.label} conectado • $chosen",
                            isError = false,
                            isConnected = true
                        )
                    )
                }
                CandidateKind.OLLAMA -> {
                    val endpoint = "${candidate.baseUrl.trimEnd('/')}/api/tags"
                    val resp = executor.get(url = endpoint, headers = emptyMap())
                    if (resp.statusCode !in 200..299) {
                        return Result.failure(
                            IllegalStateException(mapHttpFailure(candidate.label, resp.statusCode))
                        )
                    }
                    val models = parseOllamaTags(resp.body)
                    val chosen = models.firstOrNull() ?: "llama3:latest"
                    Result.success(
                        AutoDetectUiState(
                            isDetecting = false,
                            detectedProviderLabel = candidate.label,
                            detectedProvider = LLMProvider.OLLAMA,
                            detectedBaseUrl = candidate.baseUrl,
                            selectedModel = chosen,
                            availableModels = models.ifEmpty { listOf(chosen) },
                            statusMessage = "Ollama conectado • $chosen",
                            isError = false,
                            isConnected = true
                        )
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException(
                    SensitiveDataRedactor.redact(t.message ?: "Erro de rede ao consultar ${candidate.label}.")
                )
            )
        }
    }

    fun applyDetectionToConfig(
        current: LLMConfig,
        rawInput: String,
        detected: AutoDetectUiState
    ): LLMConfig {
        val cleaned = rawInput.trim()
        return when (detected.detectedProvider) {
            LLMProvider.GEMINI -> current.copy(
                provider = LLMProvider.GEMINI,
                geminiApiKey = if (isServerUrlInput(cleaned)) current.geminiApiKey else cleaned,
                geminiSelectedModel = detected.selectedModel ?: current.geminiSelectedModel
            )
            LLMProvider.CUSTOM_API -> {
                val base = (detected.detectedBaseUrl ?: current.customBaseUrl).lowercase()
                val chosen = detected.selectedModel ?: current.customPrimaryModel
                val safeFallbacks = when {
                    base.contains("openrouter.ai") -> detected.availableModels
                        .filter { it != chosen && (it.endsWith(":free") || it == "openrouter/free" || it == "openrouter/auto") }
                        .take(3)
                    base.contains("opencode.ai") -> detected.availableModels
                        .filter { it != chosen && (it.contains("-free") || it == "big-pickle") }
                        .take(3)
                    else -> current.customFallbackModels
                }
                current.copy(
                    provider = LLMProvider.CUSTOM_API,
                    customBaseUrl = detected.detectedBaseUrl ?: current.customBaseUrl,
                    customApiKey = if (isServerUrlInput(cleaned)) current.customApiKey else cleaned,
                    customPrimaryModel = chosen,
                    customFallbackModels = safeFallbacks
                )
            }
            LLMProvider.OLLAMA -> current.copy(
                provider = LLMProvider.OLLAMA,
                ollamaEnabled = true,
                ollamaBaseUrl = detected.detectedBaseUrl ?: current.ollamaBaseUrl,
                ollamaModel = detected.selectedModel ?: current.ollamaModel
            )
            else -> current
        }
    }

    fun isProviderConfigured(config: LLMConfig, provider: LLMProvider): Boolean {
        return when (provider) {
            LLMProvider.GEMINI -> config.geminiApiKey.isNotBlank()
            LLMProvider.CUSTOM_API -> config.customApiKey.isNotBlank() && config.customBaseUrl.isNotBlank()
            LLMProvider.OLLAMA -> config.ollamaEnabled && config.ollamaBaseUrl.isNotBlank()
            LLMProvider.NATIVE -> true
        }
    }

    private fun geminiCandidate() = ProbeCandidate(
        kind = CandidateKind.GEMINI,
        provider = LLMProvider.GEMINI,
        label = "Google Gemini",
        baseUrl = "https://generativelanguage.googleapis.com/v1beta"
    )

    private fun mapHttpFailure(providerLabel: String, statusCode: Int): String {
        return when (statusCode) {
            401, 403 -> "$providerLabel recusou a chave (HTTP $statusCode)."
            402, 429 -> "$providerLabel sem saldo ou limite atingido (HTTP $statusCode)."
            else -> "Falha ao validar $providerLabel (HTTP $statusCode)."
        }
    }

    internal fun parseGeminiModels(body: String): List<String> {
        val root = JSONObject(body)
        val modelsArray = root.optJSONArray("models") ?: JSONArray()
        val parsed = linkedSetOf<String>()
        for (i in 0 until modelsArray.length()) {
            val item = modelsArray.optJSONObject(i) ?: continue
            val methods = item.optJSONArray("supportedGenerationMethods")
            var supportsGenerate = false
            if (methods != null) {
                for (k in 0 until methods.length()) {
                    if (methods.optString(k) == "generateContent") {
                        supportsGenerate = true
                        break
                    }
                }
            }
            if (!supportsGenerate) continue
            val id = item.optString("name", "").removePrefix("models/").trim()
            val lower = id.lowercase()
            val excluded = lower.contains("embedding") ||
                lower.contains("imagen") ||
                lower.contains("veo") ||
                lower.contains("tts") ||
                lower.contains("aqa")
            if (id.isNotBlank() && !excluded) {
                parsed.add(id)
            }
        }
        return parsed.toList()
    }

    internal fun rankOpenAiCompatModels(baseUrl: String, models: List<String>): List<String> {
        val clean = models.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (clean.isEmpty()) return emptyList()
        val lowerUrl = baseUrl.lowercase()
        return when {
            lowerUrl.contains("openrouter.ai") -> {
                val hasFreeTier = clean.any { it == "openrouter/free" || it.endsWith(":free") }
                val prioritized = buildList {
                    if ("openrouter/free" in clean || hasFreeTier) add("openrouter/free")
                    clean.filter { it.endsWith(":free") && !it.startsWith("~") }.forEach { add(it) }
                    if ("openrouter/auto" in clean) add("openrouter/auto")
                    clean.forEach { add(it) }
                }
                prioritized.distinct()
            }
            lowerUrl.contains("opencode.ai") -> {
                val prioritized = buildList {
                    clean.filter { it.contains("-free", ignoreCase = true) }.forEach { add(it) }
                    if ("big-pickle" in clean) add("big-pickle")
                    clean.forEach { add(it) }
                }
                prioritized.distinct()
            }
            else -> clean
        }
    }

    internal fun parseOpenAiCompatModels(body: String): List<String> {
        val root = JSONObject(body)
        val data = root.optJSONArray("data") ?: return emptyList()
        val ids = linkedSetOf<String>()
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val id = item.optString("id", "").trim()
            if (id.isBlank() || id.endsWith(":batch", ignoreCase = true)) continue
            val apiObj = item.optJSONObject("api")
            if (apiObj != null && !apiObj.has("chat-completions")) continue
            ids.add(id)
        }
        return ids.toList()
    }

    internal fun parseOllamaTags(body: String): List<String> {
        val root = JSONObject(body)
        val models = root.optJSONArray("models") ?: return emptyList()
        val ids = linkedSetOf<String>()
        for (i in 0 until models.length()) {
            val item = models.optJSONObject(i) ?: continue
            val name = item.optString("name", "").trim()
            if (name.isNotBlank()) ids.add(name)
        }
        return ids.toList()
    }
}
