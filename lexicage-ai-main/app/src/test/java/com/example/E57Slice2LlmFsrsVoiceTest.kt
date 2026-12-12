package com.example

import com.example.core.tts.OnlineTtsProvider
import com.example.core.tts.TtsDiskCache
import com.example.core.tts.VoiceCatalog
import com.example.data.diagnostics.ApiHealthDiagnostic
import com.example.data.diagnostics.DiagnosisVerdict
import com.example.data.llm.FallbackChain
import com.example.data.llm.LLMConfig
import com.example.data.llm.LlmBackend
import com.example.data.llm.LlmCircuitBreaker
import com.example.data.llm.LlmError
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.data.llm.OpenAiCompatLlmBackend
import com.example.flashcards.FlashcardAdaptiveEngine
import com.example.speech.ShadowingEvaluator
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class E57Slice2LlmFsrsVoiceTest {

    @Test
    fun resolveCandidateCustomModels_isolatesGroqModelsFromOpenRouter() {
        val cfg = LLMConfig(
            customPrimaryModel = "meta-llama/llama-3.3-70b-instruct:free",
            customFallbackModels = listOf(
                "llama-3.1-8b-instant",
                "llama-3.3-70b-versatile",
                "mixtral-8x7b-32768",
                "gemma2-9b-it",
                "qwen/qwen-2.5-72b-instruct:free"
            )
        )
        val openRouterModels = OpenAiCompatLlmBackend.resolveCandidateCustomModels(
            cfg,
            OpenAiCompatLlmBackend.OPENROUTER_BASE_URL
        )
        assertEquals(
            listOf("meta-llama/llama-3.3-70b-instruct:free", "qwen/qwen-2.5-72b-instruct:free"),
            openRouterModels
        )

        val groqModels = OpenAiCompatLlmBackend.resolveCandidateCustomModels(
            cfg.copy(customPrimaryModel = "llama-3.3-70b-versatile"),
            "https://api.groq.com/openai/v1"
        )
        assertTrue("llama-3.1-8b-instant" in groqModels)
        assertTrue("mixtral-8x7b-32768" in groqModels)
    }

    @Test
    fun fallbackChain_preservesPrimaryFailureAndResetsPartialStream() = runBlocking {
        val primaryFailBackend = object : LlmBackend {
            override val id: String = LlmBackend.ID_GEMINI
            override val isOnline: Boolean = true
            override fun isConfigured(cfg: LLMConfig): Boolean = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult =
                LlmResult.Fail(LlmError.Http(503, "Service Unavailable"), id)

            override suspend fun stream(
                req: LlmRequest,
                cfg: LLMConfig,
                onDelta: (String) -> Unit
            ): LlmResult {
                onDelta("Parcial interrompido ")
                return LlmResult.Fail(LlmError.Http(503, "Service Unavailable"), id)
            }
        }
        val slowSecondaryBackend = object : LlmBackend {
            override val id: String = LlmBackend.ID_CUSTOM
            override val isOnline: Boolean = true
            override fun isConfigured(cfg: LLMConfig): Boolean = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult {
                delay(500)
                return LlmResult.Fail(LlmError.Timeout, id)
            }

            override suspend fun stream(
                req: LlmRequest,
                cfg: LLMConfig,
                onDelta: (String) -> Unit
            ): LlmResult {
                onDelta("FallbackOK")
                return LlmResult.Ok("FallbackOK", label = "Custom", backendId = id)
            }
        }

        val chain = FallbackChain(
            backends = mapOf(
                LlmBackend.ID_GEMINI to primaryFailBackend,
                LlmBackend.ID_CUSTOM to slowSecondaryBackend
            ),
            isOnlineProvider = { true },
            circuitBreaker = LlmCircuitBreaker(cooldownMs = 0L)
        )

        val timeoutFail = chain.run(
            req = LlmRequest(system = "sys", turns = listOf("user" to "hi")),
            cfg = LLMConfig(),
            order = listOf(LlmBackend.ID_GEMINI, LlmBackend.ID_CUSTOM),
            timeoutMs = 150L
        )
        assertTrue(timeoutFail is LlmResult.Fail)
        val failObj = timeoutFail as LlmResult.Fail
        assertEquals(LlmError.Http(503, "Service Unavailable"), failObj.error)
        assertEquals(LlmBackend.ID_GEMINI, failObj.backendId)

        val streamSnapshots = mutableListOf<String>()
        val streamOk = chain.runStream(
            req = LlmRequest(system = "sys", turns = listOf("user" to "hi")),
            cfg = LLMConfig(),
            order = listOf(LlmBackend.ID_GEMINI, LlmBackend.ID_CUSTOM),
            timeoutMs = 1_000L,
            onAccumulatedText = { streamSnapshots.add(it) }
        )
        assertTrue(streamOk is LlmResult.Ok)
        assertTrue("" in streamSnapshots)
        assertEquals("FallbackOK", streamSnapshots.last())
    }

    @Test
    fun apiHealthDiagnostic_classifiesNotAValidModelAsProviderDown() {
        val report = ApiHealthDiagnostic.classifyHttpFailure(
            httpCode = 400,
            rawBody = """{"error":{"message":"meta-llama/bad-model is not a valid model ID"}}""",
            providerLabel = "OpenRouter",
            modelLabel = "meta-llama/bad-model",
            latencyMs = 42L
        )
        assertEquals(DiagnosisVerdict.API_PROVIDER_DOWN, report.verdict)
    }

    @Test
    fun flashcardAdaptiveEngine_epochDayUsesLocalTimezone() {
        val prevTz = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo")) // UTC-3
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(2026, Calendar.MAY, 10, 1, 30, 0) // 22:30 do dia 09 em Sao Paulo
                set(Calendar.MILLISECOND, 0)
            }
            val utcDay = Math.floorDiv(cal.timeInMillis, 86_400_000L)
            val localDay = FlashcardAdaptiveEngine.epochDay(cal.timeInMillis)
            assertEquals(utcDay - 1L, localDay)
        } finally {
            TimeZone.setDefault(prevTz)
        }
    }

    @Test
    fun ttsDiskCacheAndVoiceCatalog_respectLocaleAndStylePrompt() {
        val k1 = TtsDiskCache.computeKey("gemini", "Kore", 1.0f, "Ciao", "it-IT", "Calmo")
        val k2 = TtsDiskCache.computeKey("gemini", "Kore", 1.0f, "Ciao", "es-ES", "Calmo")
        val k3 = TtsDiskCache.computeKey("gemini", "Kore", 1.0f, "Ciao", "it-IT", "Animado")
        assertNotEquals(k1, k2)
        assertNotEquals(k1, k3)

        val resolvedFrench = VoiceCatalog.resolveVoiceId(
            provider = OnlineTtsProvider.GOOGLE_CLOUD,
            preferredVoiceId = "es-ES-Neural2-A",
            locale = "fr-FR"
        )
        assertTrue(resolvedFrench.startsWith("fr-FR", ignoreCase = true))
        assertNull(VoiceCatalog.piperModelForLocaleOrNull("xx-XX"))
    }

    @Test
    fun shadowingEvaluator_evaluatesNoSpaceCjkCharacters() {
        val res = ShadowingEvaluator.evaluate("おはようございます", "おはようごさい")
        assertTrue("Pontuação esperada > 40 para acerto parcial CJK, foi ${res.score}", res.score > 40)
        assertTrue(res.wordTokens.size >= 8)
    }
}
