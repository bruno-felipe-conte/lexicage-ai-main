package com.example.chat

import com.example.data.llm.ContextPackBuilder
import com.example.data.llm.FallbackChain
import com.example.data.llm.GeminiLlmBackend
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmBackend
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.data.llm.OllamaLlmBackend
import com.example.data.llm.OpenAiCompatLlmBackend
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Testes da Etapa 14 (ADR 0013):
 * - Streaming SSE real no Gemini (`:streamGenerateContent?alt=sse`, header `x-goog-api-key`, ignora `thought=true`).
 * - Streaming SSE no OpenAI-compat e NDJSON no Ollama com filtragem incremental de `<think>...</think>`.
 * - Orquestração em 2 fases em `LLMManager.generateTutorTurn` (Fase 1 streaming + Fase 2 JSON).
 * - Degradação graciosa: falha da Fase 2 preserva 100% do `replyText` da Fase 1 com `verdicts = emptyList()`.
 * - Cancelamento cooperativo real durante leitura de stream.
 */
@RunWith(RobolectricTestRunner::class)
class TwoPhaseStreamingE14Test {

    @Test
    fun `GeminiLlmBackend stream consome SSE, usa header x-goog-api-key e ignora parts thought`() = runBlocking {
        val capturedPath = AtomicReference<String>("")
        val capturedKeyHeader = AtomicReference<String>("")
        val sseBody = listOf(
            """data: {"candidates":[{"content":{"parts":[{"text":"raciocínio interno","thought":true}]}}]}""",
            "",
            """data: {"candidates":[{"content":{"parts":[{"text":"Ciao! "}]}}]}""",
            "",
            """data: {"candidates":[{"content":{"parts":[{"text":"Come stai oggi?"}]}}]}""",
            ""
        ).joinToString("\n").toByteArray(Charsets.UTF_8)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            capturedPath.set(exchange.requestURI.toString())
            capturedKeyHeader.set(exchange.requestHeaders.getFirst("x-goog-api-key") ?: "")
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, sseBody.size.toLong())
            exchange.responseBody.use { it.write(sseBody) }
        }
        server.start()
        try {
            val baseUrl = "http://127.0.0.1:${server.address.port}/v1beta"
            val backend = GeminiLlmBackend(
                client = OkHttpClient(),
                keyResolver = { it.geminiApiKey },
                baseUrl = baseUrl
            )
            val deltas = mutableListOf<String>()
            val res = backend.stream(
                req = LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")),
                cfg = LLMConfig(
                    provider = LLMProvider.GEMINI,
                    geminiApiKey = "secret-gemini-key",
                    geminiSelectedModel = "gemini-3.6-flash"
                ),
                onDelta = { deltas.add(it) }
            )

            assertTrue(res is LlmResult.Ok)
            assertEquals("Ciao! Come stai oggi?", (res as LlmResult.Ok).text)
            assertEquals(listOf("Ciao! ", "Come stai oggi?"), deltas)
            assertTrue(capturedPath.get().contains(":streamGenerateContent?alt=sse"))
            assertFalse("Chave não pode vazar na URL", capturedPath.get().contains("key="))
            assertEquals("secret-gemini-key", capturedKeyHeader.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `OpenAiCompatLlmBackend stream filtra bloco think quebrado entre chunks SSE`() = runBlocking {
        val sseBody = listOf(
            """data: {"choices":[{"delta":{"content":"<thi"}}]}""",
            """data: {"choices":[{"delta":{"content":"nk>pensamento secreto</thi"}}]}""",
            """data: {"choices":[{"delta":{"content":"nk>Buongiorno, "}}]}""",
            """data: {"choices":[{"delta":{"content":"amico!"}}]}""",
            """data: [DONE]"""
        ).joinToString("\n").toByteArray(Charsets.UTF_8)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, sseBody.size.toLong())
            exchange.responseBody.use { it.write(sseBody) }
        }
        server.start()
        try {
            val backend = OpenAiCompatLlmBackend(OkHttpClient())
            val chunks = mutableListOf<String>()
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/openai/v1",
                customApiKey = "test-key",
                customPrimaryModel = "qwen3-32b"
            )
            val res = backend.stream(
                req = LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")),
                cfg = cfg,
                onDelta = { chunks.add(it) }
            )

            assertTrue(res is LlmResult.Ok)
            assertEquals("Buongiorno, amico!", (res as LlmResult.Ok).text)
            assertFalse(chunks.joinToString("").contains("pensamento secreto"))
            assertTrue(chunks.size >= 2)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `OllamaLlmBackend stream consome NDJSON progressivamente`() = runBlocking {
        val ndjson = listOf(
            """{"message":{"role":"assistant","content":"Benvenuto "},"done":false}""",
            """{"message":{"role":"assistant","content":"in Italia!"},"done":true}"""
        ).joinToString("\n").toByteArray(Charsets.UTF_8)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.sendResponseHeaders(200, ndjson.size.toLong())
            exchange.responseBody.use { it.write(ndjson) }
        }
        server.start()
        try {
            val backend = OllamaLlmBackend(OkHttpClient())
            val deltas = mutableListOf<String>()
            val cfg = LLMConfig(
                provider = LLMProvider.OLLAMA,
                ollamaEnabled = true,
                ollamaBaseUrl = "http://127.0.0.1:${server.address.port}",
                ollamaModel = "llama3:latest"
            )
            val res = backend.stream(
                req = LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")),
                cfg = cfg,
                onDelta = { deltas.add(it) }
            )

            assertTrue(res is LlmResult.Ok)
            assertEquals("Benvenuto in Italia!", (res as LlmResult.Ok).text)
            assertEquals(listOf("Benvenuto ", "in Italia!"), deltas)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `LLMManager generateTutorTurn executa 2 fases com streaming e mescla analise JSON`() = runBlocking {
        val phase1Sse = listOf(
            """data: {"choices":[{"delta":{"content":"Che bella "}}]}""",
            """data: {"choices":[{"delta":{"content":"giornata a Roma!"}}]}""",
            """data: [DONE]"""
        ).joinToString("\n").toByteArray(Charsets.UTF_8)

        val phase2Json = """
            {
              "choices": [{
                "message": {
                  "content": "{\"reply_translation\":\"Que belo dia em Roma!\",\"needs_correction\":false,\"corrected_text\":\"\",\"new_words\":[{\"word\":\"giornata\",\"translation_pt\":\"dia / jornada\"}],\"verdicts\":[{\"lemma\":\"andare\",\"correct\":true}],\"grammar_tip\":null,\"suggested_vocabulary\":[\"passeggiare\"],\"summary\":\"Conversa sobre o clima em Roma.\"}"
                }
              }]
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val callCount = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val callNum = callCount.incrementAndGet()
            if (callNum == 1) {
                exchange.responseHeaders.add("Content-Type", "text/event-stream")
                exchange.sendResponseHeaders(200, phase1Sse.size.toLong())
                exchange.responseBody.use { it.write(phase1Sse) }
            } else {
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, phase2Json.size.toLong())
                exchange.responseBody.use { it.write(phase2Json) }
            }
        }
        server.start()
        try {
            val manager = LLMManager(context = null)
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "sk-test",
                customPrimaryModel = "llama-3.3-70b-versatile",
                twoPhaseStreamingEnabled = true
            )
            val pack = ContextPackBuilder.build(
                learnedWordsGlobal = listOf("andare", "casa"),
                chatDocumentLemmas = emptyList(),
                candidateLemmasDetected = listOf("andare"),
                frequentErrors = emptyList(),
                rollingSummary = "",
                recentHistory = emptyList()
            )
            val emittedSnapshots = mutableListOf<String>()
            val (result, label) = manager.generateTutorTurn(
                userMessage = "Oggi voglio andare a Roma.",
                contextPack = pack,
                config = cfg,
                onStreamingChunk = { emittedSnapshots.add(it) }
            )

            assertEquals("Che bella giornata a Roma!", result.replyText)
            assertEquals("Que belo dia em Roma!", result.replyTranslation)
            assertEquals(1, result.verdicts.size)
            assertTrue(result.verdicts.first().correct)
            assertEquals("giornata", result.newWords.first().word)
            assertTrue("Deve emitir múltiplos snapshots acumulados", emittedSnapshots.size >= 2)
            assertEquals("Che bella ", emittedSnapshots.first())
            assertEquals("Che bella giornata a Roma!", emittedSnapshots.last())
            assertTrue(label.contains("llama-3.3-70b-versatile"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `LLMManager preserva resposta da Fase 1 com verdicts vazios se Fase 2 falhar`() = runBlocking {
        val phase1Sse = listOf(
            """data: {"choices":[{"delta":{"content":"Perfetto, continuiamo!"}}]}""",
            """data: [DONE]"""
        ).joinToString("\n").toByteArray(Charsets.UTF_8)

        val callCount = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val callNum = callCount.incrementAndGet()
            if (callNum == 1) {
                exchange.responseHeaders.add("Content-Type", "text/event-stream")
                exchange.sendResponseHeaders(200, phase1Sse.size.toLong())
                exchange.responseBody.use { it.write(phase1Sse) }
            } else {
                val err = "internal error".toByteArray(Charsets.UTF_8)
                exchange.sendResponseHeaders(500, err.size.toLong())
                exchange.responseBody.use { it.write(err) }
            }
        }
        server.start()
        try {
            val manager = LLMManager(context = null)
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "sk-test",
                customPrimaryModel = "llama-3.3-70b-versatile",
                customFallbackModels = emptyList(),
                twoPhaseStreamingEnabled = true
            )
            val pack = ContextPackBuilder.build(
                learnedWordsGlobal = listOf("andare"),
                chatDocumentLemmas = emptyList(),
                candidateLemmasDetected = listOf("andare"),
                frequentErrors = emptyList(),
                rollingSummary = "Resumo preservado",
                recentHistory = emptyList()
            )
            val (result, _) = manager.generateTutorTurn(
                userMessage = "Voglio andare via",
                contextPack = pack,
                config = cfg,
                onStreamingChunk = {}
            )

            assertEquals("Perfetto, continuiamo!", result.replyText)
            assertTrue("Falha da Fase 2 não pode inflar veredictos", result.verdicts.isEmpty())
            assertEquals("Resumo preservado", result.rollingSummary)
            assertFalse(result.parseFailed)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `FallbackChain runStream respeita cancelamento cooperativo de coroutine`() = runBlocking {
        val requestArrived = CountDownLatch(1)
        val releaseHandler = CountDownLatch(1)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            requestArrived.countDown()
            runCatching { releaseHandler.await(5L, TimeUnit.SECONDS) }
            val body = """data: {"choices":[{"delta":{"content":"tarde demais"}}]}""".toByteArray(Charsets.UTF_8)
            runCatching {
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }
        server.start()
        try {
            val httpClient = OkHttpClient()
            val chain = FallbackChain(
                backends = mapOf(LlmBackend.ID_CUSTOM to OpenAiCompatLlmBackend(httpClient))
            )
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "sk-test",
                customPrimaryModel = "llama-3.3-70b-versatile"
            )
            val job = launch(kotlinx.coroutines.Dispatchers.IO) {
                chain.runStream(
                    req = LlmRequest(system = "s", turns = listOf("user" to "oi")),
                    cfg = cfg,
                    order = listOf(LlmBackend.ID_CUSTOM),
                    timeoutMs = 10_000L,
                    onAccumulatedText = {}
                )
            }
            assertTrue("Requisição SSE não chegou ao servidor local a tempo", requestArrived.await(5L, TimeUnit.SECONDS))
            val cancelStart = System.currentTimeMillis()
            job.cancel()
            job.join()
            val cancelElapsed = System.currentTimeMillis() - cancelStart
            assertTrue("Cancelamento deve encerrar bem antes dos 5s (foi ${cancelElapsed}ms)", cancelElapsed < 2_000L)
            assertNotNull(job)
        } finally {
            releaseHandler.countDown()
            server.stop(0)
        }
    }
}
