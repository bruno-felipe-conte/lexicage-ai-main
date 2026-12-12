package com.example.chat

import com.example.data.llm.FallbackChain
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmBackend
import com.example.data.llm.LlmError
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.data.llm.TurnNormalizer
import com.example.data.llm.await
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LlmArchitectureE9Test {

    private var server: HttpServer? = null

    @After
    fun tearDown() {
        server?.stop(0)
        server = null
    }

    @Test
    fun `TurnNormalizer starts with user, merges consecutive roles and avoids duplicating current userMessage`() {
        val raw = listOf(
            "AI" to "Ciao! Come posso aiutarti?",
            "USER" to "Oggi vado al mare.",
            "USER" to "Fa molto caldo.",
            "AI" to "Che bello!",
            "USER" to "Sì, mi piace tanto."
        )
        val normalized = TurnNormalizer.normalize(raw, currentUserMessage = "Sì, mi piace tanto.")

        assertEquals(3, normalized.size)
        assertEquals("user", normalized[0].first)
        assertEquals("Oggi vado al mare.\nFa molto caldo.", normalized[0].second)
        assertEquals("model", normalized[1].first)
        assertEquals("Che bello!", normalized[1].second)
        assertEquals("user", normalized[2].first)
        assertEquals("Sì, mi piace tanto.", normalized[2].second)
    }

    @Test
    fun `FallbackChain skips unconfigured and offline backends, propagates typed errors and respects timeout`() = runBlocking {
        val onlineBackend = object : LlmBackend {
            override val id = "online"
            override val isOnline = true
            override fun isConfigured(cfg: LLMConfig) = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult =
                LlmResult.Ok("online-ok", "Online", id)
        }
        val failingAuthBackend = object : LlmBackend {
            override val id = "auth_fail"
            override val isOnline = true
            override fun isConfigured(cfg: LLMConfig) = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult =
                LlmResult.Fail(LlmError.Auth, id)
        }
        val localBackend = object : LlmBackend {
            override val id = "local"
            override val isOnline = false
            override fun isConfigured(cfg: LLMConfig) = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult =
                LlmResult.Ok("local-ok", "Local", id)
        }
        val slowBackend = object : LlmBackend {
            override val id = "slow"
            override val isOnline = false
            override fun isConfigured(cfg: LLMConfig) = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult {
                delay(500)
                return LlmResult.Ok("too-late", "Slow", id)
            }
        }

        val req = LlmRequest(system = "sys", turns = listOf("user" to "hi"))
        val cfg = LLMConfig()

        // 1) Offline pula backend online e usa local
        val offlineChain = FallbackChain(
            backends = mapOf("online" to onlineBackend, "local" to localBackend),
            isOnlineProvider = { false }
        )
        val resOffline = offlineChain.run(req, cfg, listOf("online", "local"))
        assertTrue(resOffline is LlmResult.Ok)
        assertEquals("local-ok", (resOffline as LlmResult.Ok).text)

        // 2) Auth fail avança para próximo backend
        val authChain = FallbackChain(
            backends = mapOf("auth_fail" to failingAuthBackend, "local" to localBackend),
            isOnlineProvider = { true }
        )
        val resAuth = authChain.run(req, cfg, listOf("auth_fail", "local"))
        assertTrue(resAuth is LlmResult.Ok)
        assertEquals("local-ok", (resAuth as LlmResult.Ok).text)

        // 3) Timeout global retorna LlmError.Timeout
        val timeoutChain = FallbackChain(backends = mapOf("slow" to slowBackend))
        val resTimeout = timeoutChain.run(req, cfg, listOf("slow"), timeoutMs = 50L)
        assertTrue(resTimeout is LlmResult.Fail && resTimeout.error is LlmError.Timeout)
    }

    @Test
    fun `Call await cancels underlying OkHttp call when coroutine is cancelled`() = runBlocking {
        val httpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        httpServer.createContext("/slow") { ex ->
            try {
                Thread.sleep(2000)
                val bytes = "ok".toByteArray()
                ex.sendResponseHeaders(200, bytes.size.toLong())
                ex.responseBody.use { it.write(bytes) }
            } catch (_: Exception) {
            }
        }
        httpServer.start()
        server = httpServer

        val client = OkHttpClient()
        val call = client.newCall(
            Request.Builder().url("http://127.0.0.1:${httpServer.address.port}/slow").get().build()
        )
        val job = launch {
            call.await().close()
        }
        delay(80)
        job.cancelAndJoin()
        assertTrue("Call OkHttp deve ser cancelada junto com a coroutine", call.isCanceled())
    }

    @Test
    fun `enrichBilingualStoryWithOutcome processes long text in blocks preserving 100 percent of original sentences`() = runBlocking {
        val callCount = AtomicInteger(0)
        val httpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        httpServer.createContext("/") { ex ->
            val n = callCount.incrementAndGet()
            val blockJson = JSONObject().apply {
                put("titulo", "Racconto Lungo")
                put("titulo_pt", "Conto Longo")
                put("autore", "Autore Test")
                put("epoca", "Contemporânea")
                put("testo_pt", "Tradução do bloco #$n.")
                put(
                    "parole_glossario",
                    JSONArray().put(
                        JSONObject().apply {
                            put("parola", "mattina")
                            put("lemma", "mattina")
                            put("traduzione_pt", "manhã")
                            put("ipa", "/matˈtina/")
                            put("classe_gramatical", "Sostantivo")
                        }
                    )
                )
            }.toString()
            val payload = JSONObject().put(
                "choices",
                JSONArray().put(
                    JSONObject().put("message", JSONObject().put("content", blockJson))
                )
            ).toString().toByteArray()
            ex.sendResponseHeaders(200, payload.size.toLong())
            ex.responseBody.use { it.write(payload) }
        }
        httpServer.start()
        server = httpServer

        val longText = listOf(
            "La mattina era limpida e fresca.",
            "Marco aprì la finestra sul cortile.",
            "Il profumo del caffè riempiva la cucina.",
            "Sulla tavola c'era un vecchio quaderno.",
            "Egli prese la penna con calma.",
            "Voleva scrivere una lettera sincera.",
            "Il vento muoveva le foglie degli alberi.",
            "Alla fine sorrise e uscì di casa."
        ).joinToString(" ")

        val llm = LLMManager()
        val cfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = "http://127.0.0.1:${httpServer.address.port}/v1",
            customApiKey = "key",
            customPrimaryModel = "llama-3.3-70b-versatile"
        )

        val outcome = llm.enrichBilingualStoryWithOutcome(
            rawText = longText,
            targetLevel = "B1",
            config = cfg,
            optionalTitle = "Mattina"
        )

        assertFalse(outcome.usedOfflineFallback)
        assertTrue("Texto de 8 frases deve gerar múltiplos blocos", outcome.story.paragrafos.size >= 2)
        assertEquals(outcome.story.paragrafos.size, callCount.get())

        val reconstructed = outcome.story.paragrafos.joinToString(" ") { it.testoIt.trim() }
        assertEquals("Cobertura 100% do texto italiano original preservada", longText, reconstructed)

        // Garante que NATIVE nunca tenta Gemini duas vezes (e respeita toggle allowCloudFallbackInNative)
        assertEquals(0, llm.fallbackOrderFor(LLMProvider.NATIVE, allowCloudFallbackInNative = false).count { it == LlmBackend.ID_GEMINI })
        assertEquals(1, llm.fallbackOrderFor(LLMProvider.NATIVE, allowCloudFallbackInNative = true).count { it == LlmBackend.ID_GEMINI })
    }

    @Test
    fun `FallbackChain preserves primary provider error over secondary fallback error and LlmError has readable toString`() = runBlocking {
        assertEquals("Auth", LlmError.Auth.toString())
        listOf(
            LlmError.Offline,
            LlmError.Auth,
            LlmError.Blocked,
            LlmError.Timeout,
            LlmError.NotConfigured,
            LlmError.Parse
        ).forEach { err ->
            assertFalse("LlmError.toString não deve expor hash JVM: $err", err.toString().contains("@"))
        }

        val primaryGemini503 = object : LlmBackend {
            override val id = LlmBackend.ID_GEMINI
            override val isOnline = true
            override fun isConfigured(cfg: LLMConfig) = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult =
                LlmResult.Fail(LlmError.Http(503, "high demand"), id)
        }
        val secondaryCustom400 = object : LlmBackend {
            override val id = LlmBackend.ID_CUSTOM
            override val isOnline = true
            override fun isConfigured(cfg: LLMConfig) = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult =
                LlmResult.Fail(LlmError.Http(400, "Model is unavailable."), id)
        }

        val chain = FallbackChain(
            backends = mapOf(
                LlmBackend.ID_GEMINI to primaryGemini503,
                LlmBackend.ID_CUSTOM to secondaryCustom400
            )
        )
        val req = LlmRequest(system = "sys", turns = listOf("user" to "ciao"))
        val cfg = LLMConfig()
        val order = listOf(LlmBackend.ID_GEMINI, LlmBackend.ID_CUSTOM)

        val runRes = chain.run(req, cfg, order) as LlmResult.Fail
        assertEquals(LlmBackend.ID_GEMINI, runRes.backendId)
        assertEquals(503, (runRes.error as LlmError.Http).code)

        val streamRes = chain.runStream(req, cfg, order) {} as LlmResult.Fail
        assertEquals(LlmBackend.ID_GEMINI, streamRes.backendId)
        assertEquals(503, (streamRes.error as LlmError.Http).code)
    }
}
