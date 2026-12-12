package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.diagnostics.ApiHealthDiagnostic
import com.example.data.diagnostics.DiagnosisVerdict
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.llm.OpenAiCompatLlmBackend
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ApiHealthDiagnosticE32Test {

    @Test
    fun classifyHttpFailure_distinguishesNoCreditInvalidKeyProviderDownAndAppBug() {
        val noCredit402 = ApiHealthDiagnostic.classifyHttpFailure(
            httpCode = 402,
            rawBody = """{"error":{"message":"Insufficient credits on OpenRouter account"}}""",
            providerLabel = "OpenRouter",
            modelLabel = "openrouter/auto",
            latencyMs = 220L
        )
        assertEquals(DiagnosisVerdict.API_NO_CREDIT_OR_QUOTA, noCredit402.verdict)

        val quota429 = ApiHealthDiagnostic.classifyHttpFailure(
            httpCode = 429,
            rawBody = """{"error":{"message":"RESOURCE_EXHAUSTED: You exceeded your current quota"}}""",
            providerLabel = "Google Gemini",
            modelLabel = "gemini-2.5-flash",
            latencyMs = 180L
        )
        assertEquals(DiagnosisVerdict.API_NO_CREDIT_OR_QUOTA, quota429.verdict)

        val badKey401 = ApiHealthDiagnostic.classifyHttpFailure(
            httpCode = 401,
            rawBody = """{"error":{"message":"Invalid API key provided"}}""",
            providerLabel = "OpenCode",
            modelLabel = "gpt-4o-mini",
            latencyMs = 150L
        )
        assertEquals(DiagnosisVerdict.API_INVALID_KEY, badKey401.verdict)

        val server503 = ApiHealthDiagnostic.classifyHttpFailure(
            httpCode = 503,
            rawBody = """{"error":{"message":"This model is currently experiencing high demand"}}""",
            providerLabel = "Google Gemini",
            modelLabel = "gemini-4-argon",
            latencyMs = 900L
        )
        assertEquals(DiagnosisVerdict.API_PROVIDER_DOWN, server503.verdict)

        val appPayloadBug400 = ApiHealthDiagnostic.classifyHttpFailure(
            httpCode = 400,
            rawBody = """{"error":{"message":"Invalid JSON schema in generationConfig"}}""",
            providerLabel = "Google Gemini",
            modelLabel = "gemini-2.5-flash",
            latencyMs = 110L
        )
        assertEquals(DiagnosisVerdict.APP_PAYLOAD_OR_BUG, appPayloadBug400.verdict)
    }

    @Test
    fun classifyException_separatesNetworkFailureFromInternalAppBug() {
        val netReport = ApiHealthDiagnostic.classifyException(
            error = UnknownHostException("Unable to resolve host"),
            providerLabel = "OpenRouter",
            modelLabel = "openrouter/auto",
            latencyMs = 50L
        )
        assertEquals(DiagnosisVerdict.NETWORK_OR_DEVICE, netReport.verdict)

        val bugReport = ApiHealthDiagnostic.classifyException(
            error = IllegalStateException("Unexpected parser state"),
            providerLabel = "OpenRouter",
            modelLabel = "openrouter/auto",
            latencyMs = 50L
        )
        assertEquals(DiagnosisVerdict.APP_PAYLOAD_OR_BUG, bugReport.verdict)
    }

    @Test
    fun runDiagnostic_verifiesHealthyOpenRouterEndToEnd() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"choices":[{"message":{"content":"OK"}}]}""".toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val cfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = OpenAiCompatLlmBackend.OPENROUTER_BASE_URL,
            customApiKey = "sk-or-test-123",
            customPrimaryModel = "openrouter/auto"
        )

        val report = ApiHealthDiagnostic.runDiagnostic(context, cfg, client)
        assertEquals(DiagnosisVerdict.API_HEALTHY, report.verdict)
        assertEquals("OpenRouter", report.providerLabel)
        assertEquals(200, report.httpStatus)
        assertTrue(report.humanSummary.contains("OpenRouter"))
    }

    @Test
    fun runDiagnostic_rejectsJsonNullContentInsteadOfReportingOkNull() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        """{"choices":[{"message":{"content":null,"reasoning":"thinking..."},"finish_reason":"length"}]}"""
                            .toResponseBody("application/json".toMediaType())
                    )
                    .build()
            })
            .build()

        val cfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = OpenAiCompatLlmBackend.OPENROUTER_BASE_URL,
            customApiKey = "sk-or-test-123",
            customPrimaryModel = "openrouter/auto"
        )

        val report = ApiHealthDiagnostic.runDiagnostic(context, cfg, client)
        assertEquals(DiagnosisVerdict.APP_PAYLOAD_OR_BUG, report.verdict)
        assertTrue(!report.technicalDetail.contains("resposta=\"null\""))
    }

    @Test
    fun classifyHttpFailure_treatsUpstreamModelUnavailable400AsProviderDownAndExplainsTimeout() {
        val unavailable400 = ApiHealthDiagnostic.classifyHttpFailure(
            httpCode = 400,
            rawBody = """{"error":{"message":"Upstream request failed: Model is unavailable."}}""",
            providerLabel = "OpenCode",
            modelLabel = "big-pickle",
            latencyMs = 774L
        )
        assertEquals(DiagnosisVerdict.API_PROVIDER_DOWN, unavailable400.verdict)
        assertTrue(unavailable400.humanSummary.contains("indisponível"))

        val timeoutReport = ApiHealthDiagnostic.classifyException(
            error = java.net.SocketTimeoutException("timeout"),
            providerLabel = "Google Gemini",
            modelLabel = "gemini-3.8-flash",
            latencyMs = 25000L
        )
        assertEquals(DiagnosisVerdict.NETWORK_OR_DEVICE, timeoutReport.verdict)
        assertTrue(timeoutReport.humanSummary.contains("Tempo limite excedido"))
        assertTrue(timeoutReport.humanSummary.contains("gemini-3.8-flash"))
    }

    @Test
    fun runDiagnostic_nativeWithoutActiveModelReturnsDeviceSetupVerdictInsteadOfInvalidApiKey() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val mgr = com.example.data.llm.NativeLlmManager.getInstance(context)
        mgr.setActiveModelId(null)
        val report = ApiHealthDiagnostic.runDiagnostic(
            context = context,
            config = LLMConfig(provider = LLMProvider.NATIVE)
        )
        assertEquals(DiagnosisVerdict.NETWORK_OR_DEVICE, report.verdict)
        assertTrue(report.humanSummary.contains("Nenhum modelo offline"))
    }
}
