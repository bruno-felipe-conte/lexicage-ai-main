package com.example

import com.example.data.diagnostics.ApiHealthDiagnostic
import com.example.data.diagnostics.DiagnosisVerdict
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmError
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.data.llm.OllamaLlmBackend
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Fase 0 do relatório de análise completa (2026-12-12): correções pequenas e seguras.
 * - S4: Ollama sem URL padrão e com a mesma validação de borda da API customizada.
 * - C11: HTTP 429 genérico é limite de taxa, não "sem crédito".
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Fase0AnaliseCompletaTest {

    @Test
    fun ollamaDefaultUrlIsBlankSoBackendIsNotConfiguredUntilUserSetsIt() {
        val cfg = LLMConfig(provider = LLMProvider.OLLAMA, ollamaEnabled = true)
        assertTrue(cfg.ollamaBaseUrl.isBlank())
        val backend = OllamaLlmBackend(OkHttpClient())
        assertTrue(!backend.isConfigured(cfg))
    }

    @Test
    fun ollamaRejectsCleartextLanUrlWithoutOpeningConnection() = runBlocking {
        val cfg = LLMConfig(
            provider = LLMProvider.OLLAMA,
            ollamaEnabled = true,
            ollamaBaseUrl = "http://192.168.1.5:11434"
        )
        val backend = OllamaLlmBackend(OkHttpClient())
        val req = LlmRequest(system = "", turns = listOf("user" to "ciao"))
        val completeRes = backend.complete(req, cfg)
        val streamRes = backend.stream(req, cfg) {}
        assertTrue(completeRes is LlmResult.Fail && completeRes.error is LlmError.Other)
        assertTrue(streamRes is LlmResult.Fail && streamRes.error is LlmError.Other)
    }

    @Test
    fun ollamaStillAcceptsLoopbackAndEmulatorHosts() {
        assertTrue(com.example.data.llm.OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl("http://127.0.0.1:11434"))
        assertTrue(com.example.data.llm.OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl("http://10.0.2.2:11434"))
        assertTrue(com.example.data.llm.OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl("https://ollama.exemplo.com"))
    }

    @Test
    fun http429WithoutQuotaWordsIsRateLimitNotNoCredit() {
        val report = ApiHealthDiagnostic.classifyHttpFailure(
            httpCode = 429,
            rawBody = """{"error":{"message":"Rate limit exceeded. Please try again in 2s.","type":"rate_limit_error"}}""",
            providerLabel = "Groq",
            modelLabel = "llama-3.1-8b-instant",
            latencyMs = 90L
        )
        assertEquals(DiagnosisVerdict.API_RATE_LIMITED, report.verdict)
        assertTrue(report.humanSummary.contains("429"))
    }

    @Test
    fun http429WithQuotaWordsStillMeansNoCreditOrQuota() {
        val report = ApiHealthDiagnostic.classifyHttpFailure(
            httpCode = 429,
            rawBody = """{"error":{"message":"RESOURCE_EXHAUSTED: You exceeded your current quota"}}""",
            providerLabel = "Google Gemini",
            modelLabel = "gemini-2.5-flash",
            latencyMs = 90L
        )
        assertEquals(DiagnosisVerdict.API_NO_CREDIT_OR_QUOTA, report.verdict)
    }
}
