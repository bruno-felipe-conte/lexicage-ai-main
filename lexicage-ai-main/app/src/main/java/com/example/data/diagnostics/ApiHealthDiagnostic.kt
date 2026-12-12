package com.example.data.diagnostics

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.OpenAiCompatLlmBackend
import com.example.data.llm.OpenAiCompatLlmBackend.Companion.applyOpenAiCompatProviderHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit

@Immutable
enum class DiagnosisVerdict(
    val badge: String,
    val titlePt: String,
    val responsibilityLabel: String
) {
    API_HEALTHY(
        badge = "🟢 TUDO OK",
        titlePt = "API e aplicativo funcionando normalmente",
        responsibilityLabel = "Operação normal"
    ),
    API_NO_CREDIT_OR_QUOTA(
        badge = "💳 SEM CRÉDITO / COTA",
        titlePt = "Problema na conta ou créditos da API",
        responsibilityLabel = "Fora do app (conta/cota do provedor)"
    ),
    API_RATE_LIMITED(
        badge = "⏳ LIMITE DE REQUISIÇÕES",
        titlePt = "Muitas requisições em pouco tempo (HTTP 429 transitório)",
        responsibilityLabel = "Fora do app (limite de taxa do provedor)"
    ),
    API_INVALID_KEY(
        badge = "🔑 CHAVE INVÁLIDA",
        titlePt = "API Key inválida, expirada ou sem permissão",
        responsibilityLabel = "Fora do app (chave de API)"
    ),
    API_PROVIDER_DOWN(
        badge = "🌐 PROVEDOR INSTÁVEL",
        titlePt = "Servidor da API sobrecarregado ou modelo indisponível",
        responsibilityLabel = "Fora do app (servidor da API)"
    ),
    NETWORK_OR_DEVICE(
        badge = "📡 REDE / APARELHO",
        titlePt = "Falha de conexão de internet ou DNS no aparelho",
        responsibilityLabel = "Rede local / dispositivo"
    ),
    APP_PAYLOAD_OR_BUG(
        badge = "🐞 POSSÍVEL BUG NO APP",
        titlePt = "Erro interno ou requisição malformada pelo LexiCage AI",
        responsibilityLabel = "Código do app (copie o relatório para correção)"
    )
}

@Immutable
data class ApiHealthReport(
    val verdict: DiagnosisVerdict,
    val providerLabel: String,
    val modelLabel: String,
    val httpStatus: Int? = null,
    val latencyMs: Long = 0L,
    val humanSummary: String,
    val technicalDetail: String
)

/**
 * Sonda de diagnóstico em 1 clique que separa de forma objetiva:
 * - API sem crédito / cota esgotada / chave inválida / provedor fora do ar
 * - Rede do aparelho
 * - Possível bug no código do LexiCage AI (E32 / v2.1.2)
 */
object ApiHealthDiagnostic {

    internal fun classifyHttpFailure(
        httpCode: Int,
        rawBody: String,
        providerLabel: String,
        modelLabel: String,
        latencyMs: Long
    ): ApiHealthReport {
        val lower = rawBody.lowercase(Locale.ROOT)
        val detail = SensitiveDataRedactor.redact(extractCompactError(rawBody).ifBlank { "HTTP $httpCode" })

        // C11: HTTP 429 só é cota/crédito se o corpo falar em cota/saldo; caso contrário é limite de
        // taxa transitório (RPM/TPM), comum no free tier do Gemini e no Groq.
        val isBillingOrQuota = httpCode == 402 ||
            lower.contains("insufficient_quota") ||
            lower.contains("insufficient balance") ||
            lower.contains("credit") ||
            lower.contains("billing") ||
            lower.contains("resource_exhausted") ||
            lower.contains("quota exceeded") ||
            lower.contains("exceeded your current quota")

        val isInvalidKey = httpCode == 401 ||
            httpCode == 403 ||
            lower.contains("api_key_invalid") ||
            lower.contains("invalid_api_key") ||
            lower.contains("unauthorized") ||
            lower.contains("invalid api key")

        val isProviderUnavailable = httpCode == 404 ||
            httpCode in 500..599 ||
            lower.contains("high demand") ||
            lower.contains("overloaded") ||
            lower.contains("model_not_found") ||
            lower.contains("not a valid model") ||
            lower.contains("model is unavailable") ||
            lower.contains("upstream request failed") ||
            lower.contains("service unavailable") ||
            lower.contains("temporarily unavailable") ||
            lower.contains("no endpoints found") ||
            lower.contains("not found")

        val verdict = when {
            isInvalidKey -> DiagnosisVerdict.API_INVALID_KEY
            isBillingOrQuota -> DiagnosisVerdict.API_NO_CREDIT_OR_QUOTA
            httpCode == 429 -> DiagnosisVerdict.API_RATE_LIMITED
            isProviderUnavailable -> DiagnosisVerdict.API_PROVIDER_DOWN
            httpCode == 400 || httpCode == 422 -> DiagnosisVerdict.APP_PAYLOAD_OR_BUG
            else -> DiagnosisVerdict.APP_PAYLOAD_OR_BUG
        }

        val summary = when (verdict) {
            DiagnosisVerdict.API_NO_CREDIT_OR_QUOTA ->
                "Sua conta em $providerLabel retornou HTTP $httpCode (sem créditos, saldo esgotado ou limite de requisições atingido). Não é bug do app — adicione créditos ou troque para um modelo gratuito/outro provedor."
            DiagnosisVerdict.API_RATE_LIMITED ->
                "$providerLabel está limitando a taxa de requisições (HTTP 429). Não é falta de crédito nem bug do app: aguarde alguns segundos e tente de novo, ou escolha um modelo com limite maior."
            DiagnosisVerdict.API_INVALID_KEY ->
                "$providerLabel recusou a chave informada (HTTP $httpCode). Gere uma nova API Key no painel do provedor e cole em Ajustes."
            DiagnosisVerdict.API_PROVIDER_DOWN ->
                if (httpCode == 404 ||
                    lower.contains("model is unavailable") ||
                    lower.contains("model_not_found") ||
                    lower.contains("no endpoints found")
                ) {
                    "O modelo '$modelLabel' não existe ou está indisponível em $providerLabel (HTTP $httpCode). Liste e escolha outro modelo."
                } else {
                    "O servidor de $providerLabel está sobrecarregado ou fora do ar (HTTP $httpCode). Não é bug do app; tente outro modelo ou aguarde."
                }
            DiagnosisVerdict.APP_PAYLOAD_OR_BUG ->
                "$providerLabel rejeitou o formato da requisição enviada pelo app (HTTP $httpCode). Isso indica possível bug de integração do LexiCage AI — copie o relatório em Ajustes > Dados."
            else -> detail
        }

        return ApiHealthReport(
            verdict = verdict,
            providerLabel = providerLabel,
            modelLabel = modelLabel,
            httpStatus = httpCode,
            latencyMs = latencyMs,
            humanSummary = summary,
            technicalDetail = detail
        )
    }

    internal fun classifyException(
        error: Throwable,
        providerLabel: String,
        modelLabel: String,
        latencyMs: Long
    ): ApiHealthReport {
        val isTimeout = error is SocketTimeoutException
        val isNetwork = error is UnknownHostException ||
            isTimeout ||
            error is IOException
        val verdict = if (isNetwork) DiagnosisVerdict.NETWORK_OR_DEVICE else DiagnosisVerdict.APP_PAYLOAD_OR_BUG
        val summary = when {
            isTimeout ->
                "Tempo limite excedido (${latencyMs}ms) ao aguardar $modelLabel em $providerLabel. O modelo pode estar lento/sobrecarregado ou a rede instável; tente novamente ou escolha outro modelo."
            isNetwork ->
                "Não foi possível alcançar $providerLabel (${error.javaClass.simpleName}). Verifique Wi-Fi/4G, DNS ou VPN no aparelho."
            else ->
                "Exceção interna no aplicativo ao consultar $providerLabel (${error.javaClass.simpleName}). Isso aponta para um bug no código do app — copie o relatório."
        }
        return ApiHealthReport(
            verdict = verdict,
            providerLabel = providerLabel,
            modelLabel = modelLabel,
            latencyMs = latencyMs,
            humanSummary = summary,
            technicalDetail = SensitiveDataRedactor.redact("${error.javaClass.simpleName}: ${error.message.orEmpty()}")
        )
    }

    suspend fun runDiagnostic(
        context: Context,
        config: LLMConfig,
        client: OkHttpClient = defaultProbeClient()
    ): ApiHealthReport = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val report = when (config.provider) {
            LLMProvider.GEMINI -> probeGemini(config, client, startMs)
            LLMProvider.CUSTOM_API -> probeOpenAiCompat(config, client, startMs)
            LLMProvider.OLLAMA -> probeOllama(config, client, startMs)
            LLMProvider.NATIVE -> probeNative(context, startMs)
        }
        AppMetricsTracker.record(
            category = if (config.provider == LLMProvider.NATIVE) MetricCategory.LLM_NATIVE else MetricCategory.LLM_CLOUD,
            operation = "ApiHealthDiagnostic",
            durationMs = report.latencyMs,
            success = report.verdict == DiagnosisVerdict.API_HEALTHY,
            provider = report.providerLabel,
            model = report.modelLabel,
            detail = "${report.verdict.name} http=${report.httpStatus ?: "-"}"
        )
        report
    }

    private fun probeGemini(
        config: LLMConfig,
        client: OkHttpClient,
        startMs: Long
    ): ApiHealthReport {
        val model = config.geminiSelectedModel.trim().ifBlank { LLMManager.DEFAULT_GEMINI_FALLBACK_MODEL }
        val key = config.geminiApiKey.trim()
        if (key.isBlank()) {
            return ApiHealthReport(
                verdict = DiagnosisVerdict.API_INVALID_KEY,
                providerLabel = "Google Gemini",
                modelLabel = model,
                humanSummary = "Nenhuma chave Gemini configurada. Cole sua API Key em Ajustes > Assistente IA.",
                technicalDetail = "geminiApiKey vazia"
            )
        }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        val body = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", "Reply only OK")))
                    }
                )
            )
            put("generationConfig", JSONObject().put("maxOutputTokens", 256).put("temperature", 0.0))
        }.toString()
        return try {
            val req = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", key)
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return classifyHttpFailure(resp.code, raw, "Google Gemini", model, elapsed)
                }
                val parsedText = runCatching {
                    val parts = JSONObject(raw)
                        .optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                    val sb = StringBuilder()
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            val part = parts.optJSONObject(i) ?: continue
                            if (part.optBoolean("thought", false)) continue
                            val text = if (!part.isNull("text")) part.optString("text", "") else ""
                            if (text.isNotBlank()) {
                                if (sb.isNotEmpty()) sb.append(' ')
                                sb.append(text)
                            }
                        }
                    }
                    sb.toString().trim()
                }.getOrDefault("")
                if (parsedText.isBlank()) {
                    return ApiHealthReport(
                        verdict = DiagnosisVerdict.APP_PAYLOAD_OR_BUG,
                        providerLabel = "Google Gemini",
                        modelLabel = model,
                        httpStatus = resp.code,
                        latencyMs = elapsed,
                        humanSummary = "A API respondeu HTTP 200, mas o app não conseguiu extrair texto da resposta (possível mudança de formato ou bug de parser).",
                        technicalDetail = SensitiveDataRedactor.redact(raw.take(200))
                    )
                }
                ApiHealthReport(
                    verdict = DiagnosisVerdict.API_HEALTHY,
                    providerLabel = "Google Gemini",
                    modelLabel = model,
                    httpStatus = resp.code,
                    latencyMs = elapsed,
                    humanSummary = "Conexão e resposta verificadas com sucesso em ${elapsed}ms! Chave, cota e código do app estão saudáveis.",
                    technicalDetail = "HTTP 200 • resposta=\"${parsedText.trim().take(40)}\""
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            classifyException(e, "Google Gemini", model, elapsed)
        }
    }

    private fun probeOpenAiCompat(
        config: LLMConfig,
        client: OkHttpClient,
        startMs: Long
    ): ApiHealthReport {
        val baseUrl = config.customBaseUrl.trim().trimEnd('/')
        val providerName = OpenAiCompatLlmBackend.resolveProviderDisplayName(baseUrl)
        val model = config.customPrimaryModel.trim()
        val key = config.customApiKey.trim()
        if (baseUrl.isBlank() || key.isBlank() || model.isBlank()) {
            return ApiHealthReport(
                verdict = DiagnosisVerdict.API_INVALID_KEY,
                providerLabel = providerName,
                modelLabel = model.ifBlank { "(não definido)" },
                humanSummary = "Preencha Base URL, API Key e Modelo Principal antes de testar.",
                technicalDetail = "config incompleta (url=${baseUrl.isNotBlank()}, key=${key.isNotBlank()}, model=${model.isNotBlank()})"
            )
        }
        if (!OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl(baseUrl)) {
            return ApiHealthReport(
                verdict = DiagnosisVerdict.APP_PAYLOAD_OR_BUG,
                providerLabel = providerName,
                modelLabel = model,
                humanSummary = "Base URL customizada deve usar HTTPS (exceto localhost/127.0.0.1/10.0.2.2).",
                technicalDetail = "url insegura: ${SensitiveDataRedactor.redact(baseUrl)}"
            )
        }
        val endpoint = if (baseUrl.endsWith("/chat/completions")) baseUrl else "$baseUrl/chat/completions"
        val body = JSONObject().apply {
            put("model", model)
            put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "Reply only OK")))
            put("max_tokens", 512)
            put("temperature", 0.0)
        }.toString()
        return try {
            val req = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer $key")
                .applyOpenAiCompatProviderHeaders(baseUrl)
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return classifyHttpFailure(resp.code, raw, providerName, model, elapsed)
                }
                val parsedText = runCatching {
                    val msgObj = JSONObject(raw)
                        .optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("message")
                    if (msgObj != null && !msgObj.isNull("content")) {
                        msgObj.optString("content", "").trim()
                    } else {
                        ""
                    }
                }.getOrDefault("")
                if (parsedText.isBlank()) {
                    return ApiHealthReport(
                        verdict = DiagnosisVerdict.APP_PAYLOAD_OR_BUG,
                        providerLabel = providerName,
                        modelLabel = model,
                        httpStatus = resp.code,
                        latencyMs = elapsed,
                        humanSummary = "$providerName respondeu HTTP 200, mas sem campo choices[0].message.content (possível incompatibilidade de formato).",
                        technicalDetail = SensitiveDataRedactor.redact(raw.take(200))
                    )
                }
                ApiHealthReport(
                    verdict = DiagnosisVerdict.API_HEALTHY,
                    providerLabel = providerName,
                    modelLabel = model,
                    httpStatus = resp.code,
                    latencyMs = elapsed,
                    humanSummary = "$providerName respondeu em ${elapsed}ms! Créditos, chave e integração do app estão 100% operacionais.",
                    technicalDetail = "HTTP 200 • resposta=\"${parsedText.trim().take(40)}\""
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            classifyException(e, providerName, model, elapsed)
        }
    }

    private fun probeOllama(
        config: LLMConfig,
        client: OkHttpClient,
        startMs: Long
    ): ApiHealthReport {
        val baseUrl = config.ollamaBaseUrl.trim().trimEnd('/')
        val model = config.ollamaModel.trim()
        return try {
            val req = Request.Builder().url("$baseUrl/api/tags").get().build()
            client.newCall(req).execute().use { resp ->
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return classifyHttpFailure(resp.code, raw, "Ollama Local", model, elapsed)
                }
                ApiHealthReport(
                    verdict = DiagnosisVerdict.API_HEALTHY,
                    providerLabel = "Ollama Local",
                    modelLabel = model,
                    httpStatus = resp.code,
                    latencyMs = elapsed,
                    humanSummary = "Servidor Ollama acessível em ${elapsed}ms!",
                    technicalDetail = "GET /api/tags HTTP 200"
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            classifyException(e, "Ollama Local", model, elapsed)
        }
    }

    private suspend fun probeNative(context: Context, startMs: Long): ApiHealthReport {
        val mgr = NativeLlmManager.getInstance(context)
        val spec = mgr.getActiveModelSpec()
            ?: return ApiHealthReport(
                verdict = DiagnosisVerdict.NETWORK_OR_DEVICE,
                providerLabel = "LLM Local (Offline)",
                modelLabel = "(nenhum ativo)",
                humanSummary = "Nenhum modelo offline baixado/ativado. Baixe ou importe um .litertlm/.gguf em Modelos Offline.",
                technicalDetail = "activeModelSpec == null"
            )
        val res = mgr.generateNativeResponse(
            systemInstruction = "Reply only OK.",
            prompt = "Say OK.",
            temperature = 0.0
        )
        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        return res.fold(
            onSuccess = { (reply, label) ->
                ApiHealthReport(
                    verdict = DiagnosisVerdict.API_HEALTHY,
                    providerLabel = "LLM Local (Offline)",
                    modelLabel = label,
                    latencyMs = elapsed,
                    humanSummary = "Modelo local respondeu em ${elapsed}ms! Motor nativo funcionando no aparelho.",
                    technicalDetail = "resposta=\"${reply.take(40)}\""
                )
            },
            onFailure = { err ->
                val msg = err.message.orEmpty()
                val isRam = msg.contains("RAM", ignoreCase = true)
                ApiHealthReport(
                    verdict = if (isRam) DiagnosisVerdict.NETWORK_OR_DEVICE else DiagnosisVerdict.APP_PAYLOAD_OR_BUG,
                    providerLabel = "LLM Local (Offline)",
                    modelLabel = spec.displayName,
                    latencyMs = elapsed,
                    humanSummary = msg.ifBlank { "Falha ao executar inferência local." },
                    technicalDetail = SensitiveDataRedactor.redact("${err.javaClass.simpleName}: $msg")
                )
            }
        )
    }

    private fun extractCompactError(rawBody: String): String {
        if (rawBody.isBlank()) return ""
        return runCatching {
            val obj = JSONObject(rawBody)
            val errObj = obj.optJSONObject("error")
            errObj?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: rawBody.take(180)
        }.getOrDefault(rawBody.take(180))
    }

    private fun defaultProbeClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
}
