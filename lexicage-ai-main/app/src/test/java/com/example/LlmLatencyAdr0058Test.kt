package com.example

import com.example.core.study.ResponseLength
import com.example.data.llm.ContextBudgetProfile
import com.example.data.llm.ContextPackBuilder
import com.example.data.llm.FallbackChain
import com.example.data.llm.GeminiLlmBackend
import com.example.data.llm.GeminiThinkingPolicy
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmBackend
import com.example.data.llm.LlmCircuitBreaker
import com.example.data.llm.LlmModelDefaults
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.data.llm.NativeLlmModelSpec
import com.example.data.llm.OpenAiCompatLlmBackend
import com.example.data.llm.forBackend
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ADR 0058 — latência do tutor: allowlist de `thinkingConfig`, orçamento on-device,
 * piso de tokens em nuvem, fallback enxuto e throttle do streaming.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LlmLatencyAdr0058Test {

    @Test
    fun thinkingAllowlist_isExplicitAndExact() {
        assertTrue(GeminiThinkingPolicy.supportsThinkingBudget("gemini-2.5-flash"))
        assertTrue(GeminiThinkingPolicy.supportsThinkingBudget("gemini-2.5-flash-lite"))
        assertTrue(GeminiThinkingPolicy.supportsThinkingBudget("models/gemini-2.5-flash"))
        assertFalse(GeminiThinkingPolicy.supportsThinkingBudget("gemini-flash-latest"))
        assertFalse(GeminiThinkingPolicy.supportsThinkingBudget("gemini-2.5-flash-preview-05-20"))
        assertFalse(GeminiThinkingPolicy.supportsThinkingBudget("gemini-3.5-flash-lite"))
        assertFalse(GeminiThinkingPolicy.supportsThinkingBudget("gemini-4-hydrogen"))
        assertTrue(GeminiThinkingPolicy.isThinkingConfigRejection("Unknown name \"thinkingConfig\" at 'generation_config'"))
        assertFalse(GeminiThinkingPolicy.isThinkingConfigRejection("Invalid JSON payload"))
    }

    @Test
    fun geminiBackend_sendsThinkingOnlyForAllowlist_andRetriesOnceWithoutFieldOn400() = runBlocking {
        val bodies = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val buffer = Buffer()
                chain.request().body?.writeTo(buffer)
                val body = buffer.readUtf8()
                bodies.add(body)
                val rejectsThinking = body.contains("thinkingConfig")
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(if (rejectsThinking) 400 else 200)
                    .message(if (rejectsThinking) "Bad Request" else "OK")
                    .body(
                        (
                            if (rejectsThinking) {
                                """{"error":{"message":"Invalid JSON payload received. Unknown name \"thinkingConfig\""}}"""
                            } else {
                                """{"candidates":[{"content":{"parts":[{"text":"Ciao!"}]}}]}"""
                            }
                            ).toResponseBody("application/json".toMediaType())
                    )
                    .build()
            })
            .build()
        val backend = GeminiLlmBackend(client = client, keyResolver = { it.geminiApiKey })
        val req = LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao"), thinkingBudget = 0)

        val allowlisted = backend.complete(
            req,
            LLMConfig(provider = LLMProvider.GEMINI, geminiApiKey = "AIzaTestKey123", geminiSelectedModel = "gemini-2.5-flash")
        )
        assertTrue("Esperava Ok após retry sem thinkingConfig: $allowlisted", allowlisted is LlmResult.Ok)
        assertEquals(2, bodies.size)
        assertTrue(bodies[0].contains("\"thinkingBudget\":0"))
        assertFalse(bodies[1].contains("thinkingConfig"))

        bodies.clear()
        val outside = backend.complete(
            req,
            LLMConfig(provider = LLMProvider.GEMINI, geminiApiKey = "AIzaTestKey123", geminiSelectedModel = "gemini-flash-latest")
        )
        assertTrue(outside is LlmResult.Ok)
        assertTrue(bodies.isNotEmpty())
        assertTrue("Modelo fora da allowlist nunca recebe thinkingConfig", bodies.none { it.contains("thinkingConfig") })
    }

    @Test
    fun cloudFloor_keepsCloudMaxTokensAtLeast2048_evenForShortNativeBudget() {
        val nativeReq = LlmRequest(
            system = "s",
            turns = listOf("user" to "oi"),
            maxTokens = 160,
            cloudMaxTokens = LlmModelDefaults.CLOUD_MIN_MAX_TOKENS
        )
        assertEquals(160, nativeReq.forBackend(LlmBackend.ID_NATIVE).maxTokens)
        assertEquals(2048, nativeReq.forBackend(LlmBackend.ID_GEMINI).maxTokens)
        assertEquals(2048, nativeReq.forBackend(LlmBackend.ID_CUSTOM).maxTokens)
        assertEquals(2048, nativeReq.forBackend(LlmBackend.ID_OLLAMA).maxTokens)
        assertTrue(LlmModelDefaults.CLOUD_MIN_MAX_TOKENS >= 2048)
    }

    @Test
    fun nativePhase1Budget_followsResponseLength() {
        assertEquals(160, LLMManager.nativePhase1MaxTokens(ResponseLength.SHORT))
        assertEquals(220, LLMManager.nativePhase1MaxTokens(ResponseLength.MEDIUM))
        assertEquals(400, LLMManager.nativePhase1MaxTokens(ResponseLength.LONG))
    }

    @Test
    fun onDeviceProfile_hasSmallerDocumentBudgets() {
        assertEquals(1_100, ContextBudgetProfile.ON_DEVICE.maxDocumentContextChars)
        assertEquals(250, ContextBudgetProfile.ON_DEVICE.maxDocumentSummaryChars)
        assertEquals(700, ContextBudgetProfile.CLOUD.maxDocumentSummaryChars)
        assertEquals(5_500, ContextBudgetProfile.CLOUD.maxDocumentContextChars)
    }

    @Test
    fun missingFieldsRetryInstruction_listsOnlyMissingKeys() {
        val instruction = ContextPackBuilder.buildMissingFieldsRetryInstruction(listOf("reply_translation"))
        assertTrue(instruction.contains("`reply_translation`"))
        assertFalse(instruction.contains("new_words"))
        assertEquals("", ContextPackBuilder.buildMissingFieldsRetryInstruction(emptyList()))
    }

    @Test
    fun defaults_areCentralizedAndAnalysisModelIsGeminiOnly() {
        assertEquals(LlmModelDefaults.DEFAULT_GEMINI_MODEL, LLMManager.DEFAULT_GEMINI_FALLBACK_MODEL)
        assertEquals(LlmModelDefaults.DEFAULT_GEMINI_MODEL, LLMConfig().geminiSelectedModel)
        assertEquals("gemini-2.5-flash-lite", LLMConfig(provider = LLMProvider.GEMINI).resolvedGeminiAnalysisModel())
        assertEquals(null, LLMConfig(provider = LLMProvider.CUSTOM_API).resolvedGeminiAnalysisModel())
        assertFalse("Fase 2 on-device é opt-in", LLMConfig().onDevicePhase2Enabled)
    }

    @Test
    fun customCandidates_areCappedAtThreeAndKeepPrimaryFirst() {
        val backend = OpenAiCompatLlmBackend(OkHttpClient())
        val cfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = "https://api.groq.com/openai/v1",
            customApiKey = "unit-test-token",
            customPrimaryModel = "llama-3.3-70b-versatile",
            customFallbackModels = listOf("llama-3.1-8b-instant", "mixtral-8x7b-32768", "gemma2-9b-it")
        )
        val candidates = backend.effectiveCandidateModels(cfg, cfg.customBaseUrl)
        assertTrue(candidates.size <= 3)
        assertEquals("llama-3.3-70b-versatile", candidates.first())
    }

    @Test
    fun runStream_throttlesSnapshotsButAlwaysEmitsFinalText() = runBlocking {
        val deltas = (1..200).map { "t$it " }
        val fullText = deltas.joinToString("")
        val burstBackend = object : LlmBackend {
            override val id: String = LlmBackend.ID_CUSTOM
            override val isOnline: Boolean = true
            override fun isConfigured(cfg: LLMConfig): Boolean = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult =
                LlmResult.Ok(fullText.trim(), label = "Custom", backendId = id)

            override suspend fun stream(
                req: LlmRequest,
                cfg: LLMConfig,
                onDelta: (String) -> Unit
            ): LlmResult {
                deltas.forEach(onDelta)
                return LlmResult.Ok(fullText.trim(), label = "Custom", backendId = id)
            }
        }
        val chain = FallbackChain(
            backends = mapOf(LlmBackend.ID_CUSTOM to burstBackend),
            isOnlineProvider = { true },
            circuitBreaker = LlmCircuitBreaker(cooldownMs = 0L)
        )
        val snapshots = mutableListOf<String>()
        val res = chain.runStream(
            req = LlmRequest(system = "sys", turns = listOf("user" to "hi")),
            cfg = LLMConfig(),
            order = listOf(LlmBackend.ID_CUSTOM),
            timeoutMs = 5_000L,
            onAccumulatedText = { snapshots.add(it) }
        )
        assertTrue(res is LlmResult.Ok)
        assertEquals("t1 ", snapshots.first())
        assertEquals(fullText, snapshots.last())
        assertTrue("Snapshots devem ser limitados (${snapshots.size})", snapshots.size < deltas.size)
    }

    @Test
    fun ggufQuantizationRecommendation_prefersQ40() {
        assertEquals("Q4_0", NativeLlmModelSpec.RECOMMENDED_GGUF_QUANTIZATION)
        assertTrue(NativeLlmModelSpec.isRecommendedGgufQuantization("qwen3-1.7b-q4_0.gguf"))
        assertTrue(NativeLlmModelSpec.isRecommendedGgufQuantization("Gemma-3-1B-it-Q4_0.gguf"))
        assertFalse(NativeLlmModelSpec.isRecommendedGgufQuantization("qwen3-1.7b-Q4_K_M.gguf"))
        assertFalse(NativeLlmModelSpec.isRecommendedGgufQuantization(null))
        assertTrue(NativeLlmModelSpec.GGUF_QUANTIZATION_HINT.contains("Q4_K_M"))
    }

    @Test
    fun extractPartialJsonReplyText_decodesProgressivelyWithoutLeakingJsonSyntax() {
        org.junit.Assert.assertNull(LLMManager.extractPartialJsonReplyText("""{"corrected_text":"ok","rep"""))
        assertEquals(
            "Ciao! Come stai?",
            LLMManager.extractPartialJsonReplyText("""{"reply":"Ciao! Come stai?""")
        )
        assertEquals(
            "Prima riga\n\"Seconda\" café",
            LLMManager.extractPartialJsonReplyText("""{"corrected_text":"","reply_text":"Prima riga\n\"Seconda\" caf\u00e9","needs_correction":false}""")
        )
    }

    @Test
    fun singlePhaseTutorTurn_usesZeroThinkingBudget_andStreamsPartialReplyOnGemini() = runBlocking {
        val capturedBodies = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val buffer = Buffer()
                chain.request().body?.writeTo(buffer)
                capturedBodies.add(buffer.readUtf8())
                val sse = buildString {
                    append("""data: {"candidates":[{"content":{"parts":[{"text":"{\"corrected_text\":\"\",\"reply\":\"Ciao "}]}}]}""").append("\n\n")
                    append("""data: {"candidates":[{"content":{"parts":[{"text":"Marco!\",\"needs_correction\":false}"}]}}]}""").append("\n\n")
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", "text/event-stream")
                    .body(sse.toResponseBody("text/event-stream".toMediaType()))
                    .build()
            })
            .build()
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val manager = LLMManager(context = app, httpClientOverride = client, isOnlineOverride = { true })
        val pack = ContextPackBuilder.build(
            learnedWordsGlobal = emptyList(),
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = emptyList(),
            frequentErrors = emptyList(),
            rollingSummary = "",
            recentHistory = emptyList(),
            targetLanguage = "it-IT",
            responseLength = ResponseLength.SHORT
        )
        val emitted = mutableListOf<String>()
        val (turn, _) = manager.generateTutorTurn(
            userMessage = "Ciao!",
            contextPack = pack,
            config = LLMConfig(
                provider = LLMProvider.GEMINI,
                geminiApiKey = "AIzaTestKey123",
                geminiSelectedModel = "gemini-2.5-flash",
                twoPhaseStreamingEnabled = false
            ),
            onStreamingChunk = { emitted.add(it) }
        )

        assertEquals("Ciao Marco!", turn.replyText)
        assertTrue("Gemini 1 fase deve limitar thinkingBudget=0", capturedBodies.first().contains("\"thinkingBudget\":0"))
        assertTrue("Streaming 1 fase deve emitir chunks de replyText (${emitted})", emitted.isNotEmpty())
        assertFalse("Chunks não podem vazar sintaxe JSON", emitted.any { it.contains("correctedText") || it.contains("{") })
    }
}
