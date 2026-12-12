package com.example.chat

import com.example.data.llm.ContextPackBuilder
import com.example.data.llm.GeminiLlmBackend
import com.example.data.llm.GrammarRule
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.data.llm.OpenAiCompatLlmBackend
import com.example.data.llm.TutorTurnParser
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase2PedagogicalResilienceTest {

    private var server: HttpServer? = null

    @After
    fun tearDown() {
        server?.stop(0)
        server = null
    }

    @Test
    fun `GeminiLlmBackend retries HTTP 400 without responseSchema and responseMimeType and returns complete JSON`() = runBlocking {
        val capturedBodies = mutableListOf<JSONObject>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                val buf = Buffer()
                req.body?.writeTo(buf)
                val bodyJson = JSONObject(buf.readUtf8())
                capturedBodies.add(bodyJson)
                val genCfg = bodyJson.optJSONObject("generationConfig")
                val hasSchema = genCfg?.has("responseSchema") == true
                val hasJsonMime = genCfg?.has("responseMimeType") == true

                if (hasSchema || hasJsonMime) {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(400)
                        .message("Bad Request")
                        .body(
                            """{"error":{"message":"JSON mode is not enabled for this model"}}"""
                                .toResponseBody("application/json".toMediaType())
                        )
                        .build()
                } else {
                    val replyPayload = """{"reply_translation":"Bom dia!","needs_correction":false,"corrected_text":"","new_words":[{"word":"mattina","translation_pt":"manhã"}],"verdicts":[],"grammar_tip":null,"suggested_vocabulary":["caffè"],"usage_feedback":"Cumprimento natural para a manhã.","summary":"Saudação inicial"}"""
                    val geminiWrapper = JSONObject()
                        .put("candidates", org.json.JSONArray().put(
                            JSONObject().put("content", JSONObject().put("parts", org.json.JSONArray().put(
                                JSONObject().put("text", replyPayload)
                            )))
                        ))
                        .toString()
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(geminiWrapper.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            })
            .build()

        val backend = GeminiLlmBackend(
            client = client,
            keyResolver = { it.geminiApiKey }
        )
        val cfg = LLMConfig(
            provider = LLMProvider.GEMINI,
            geminiApiKey = "AIzaTestResilienceKey123",
            geminiSelectedModel = "gemma-3-27b-it"
        )
        val req = LlmRequest(
            system = "Analise",
            turns = listOf("user" to "Buongiorno!"),
            json = true,
            schema = ContextPackBuilder.buildTutorAnalysisJsonSchema()
        )

        val result = backend.complete(req, cfg)
        assertTrue("Esperava LlmResult.Ok após fallback de schema/mimeType: $result", result is LlmResult.Ok)
        assertEquals(3, capturedBodies.size)
        assertTrue(capturedBodies[0].getJSONObject("generationConfig").has("responseSchema"))
        assertFalse(capturedBodies[1].getJSONObject("generationConfig").has("responseSchema"))
        assertTrue(capturedBodies[1].getJSONObject("generationConfig").has("responseMimeType"))
        assertFalse(capturedBodies[2].getJSONObject("generationConfig").has("responseSchema"))
        assertFalse(capturedBodies[2].getJSONObject("generationConfig").has("responseMimeType"))

        val parsed = TutorTurnParser.parse((result as LlmResult.Ok).text, emptyList())
        assertEquals("Bom dia!", parsed.replyTranslation)
        assertEquals(1, parsed.newWords.size)
        assertEquals("Cumprimento natural para a manhã.", parsed.usageFeedback)
    }

    @Test
    fun `OpenAiCompatLlmBackend retries without response_format on HTTP 404 or empty HTTP 200`() = runBlocking {
        val requestsWithFormat = mutableListOf<Boolean>()
        val mode = AtomicInteger(0) // 0 = HTTP 404 no endpoints, 1 = HTTP 200 empty content
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                val buf = Buffer()
                req.body?.writeTo(buf)
                val bodyJson = JSONObject(buf.readUtf8())
                val hasFormat = bodyJson.has("response_format")
                requestsWithFormat.add(hasFormat)

                if (hasFormat) {
                    if (mode.get() == 0) {
                        Response.Builder()
                            .request(req)
                            .protocol(Protocol.HTTP_1_1)
                            .code(404)
                            .message("Not Found")
                            .body(
                                """{"error":{"message":"No endpoints found that can handle the requested parameters."}}"""
                                    .toResponseBody("application/json".toMediaType())
                            )
                            .build()
                    } else {
                        Response.Builder()
                            .request(req)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body(
                                """{"choices":[{"message":{"content":""}}]}"""
                                    .toResponseBody("application/json".toMediaType())
                            )
                            .build()
                    }
                } else {
                    val content = """{"reply_translation":"Tudo bem?","needs_correction":false,"corrected_text":"","new_words":[{"word":"bene","translation_pt":"bem"}],"verdicts":[],"grammar_tip":null,"suggested_vocabulary":[],"usage_feedback":"Resposta curta e natural.","summary":"Cumprimento"}"""
                    val wrapper = JSONObject()
                        .put("choices", org.json.JSONArray().put(
                            JSONObject().put("message", JSONObject().put("content", content))
                        ))
                        .toString()
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(wrapper.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            })
            .build()

        val backend = OpenAiCompatLlmBackend(client)
        val cfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = OpenAiCompatLlmBackend.OPENROUTER_BASE_URL,
            customApiKey = "sk-or-test",
            customPrimaryModel = "openrouter/free"
        )
        val req = LlmRequest(
            system = "Analise",
            turns = listOf("user" to "Come stai?"),
            json = true
        )

        mode.set(0)
        val res404 = backend.complete(req, cfg)
        assertTrue(res404 is LlmResult.Ok)
        assertEquals(listOf(true, false), requestsWithFormat)

        requestsWithFormat.clear()
        mode.set(1)
        val resEmpty = backend.complete(req, cfg)
        assertTrue(resEmpty is LlmResult.Ok)
        assertEquals(listOf(true, false), requestsWithFormat)
    }

    @Test
    fun `TutorTurnParser accepts glossary, traducao_pt, dica synonyms and grammar_tip without snippet`() {
        val raw = """
            {
              "reply": "Oggi studiamo insieme nuovi verbi utili!",
              "traducao_pt": "Hoje estudamos juntos novos verbos úteis!",
              "glossary": [
                {"termo": "insieme", "traducao": "juntos"},
                {"word": "verbi", "pt": "verbos"}
              ],
              "grammar_tip": {
                "rule": "CONIUGAZIONE",
                "correction": "studiamo",
                "explanation_pt": "Na 1ª pessoa do plural de studiare mantemos apenas um 'i'."
              },
              "dica": "Boa construção frasal."
            }
        """.trimIndent()

        val parsed = TutorTurnParser.parse(raw, emptyList(), userInput = "Noi studiamo")
        assertFalse(parsed.parseFailed)
        assertEquals("Hoje estudamos juntos novos verbos úteis!", parsed.replyTranslation)
        assertEquals(2, parsed.newWords.size)
        assertEquals("insieme", parsed.newWords[0].word)
        assertEquals("juntos", parsed.newWords[0].translationPt)
        assertNotNull(parsed.grammarTip)
        assertEquals(GrammarRule.CONIUGAZIONE, parsed.grammarTip?.rule)
        assertEquals("Noi studiamo", parsed.grammarTip?.snippet)
        assertEquals("Boa construção frasal.", parsed.usageFeedback)
    }

    @Test
    fun `ContextPackBuilder requires usage_feedback and includes concrete JSON example in Phase 2`() {
        val schema = ContextPackBuilder.buildTutorAnalysisJsonSchema()
        val req = schema.getJSONArray("required")
        val reqList = (0 until req.length()).map { req.getString(it) }
        assertTrue("Schema da Fase 2 deve exigir usage_feedback", "usage_feedback" in reqList)

        val pack = ContextPackBuilder.build(
            learnedWordsGlobal = emptyList(),
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = emptyList(),
            frequentErrors = emptyList(),
            rollingSummary = "",
            recentHistory = emptyList(),
            targetLanguage = "it-IT"
        )
        val (sys, _) = ContextPackBuilder.buildAnalysisPrompt(
            userMessage = "Ciao",
            tutorReply = "Ciao! Come va oggi?",
            contextPack = pack
        )
        assertTrue(sys.contains("2-4 palavras"))
        assertTrue(sys.contains("OBRIGATÓRIO (nunca vazio)"))
        assertTrue(sys.contains("Exemplo de JSON válido esperado"))
    }

    @Test
    fun `LLMManager runPedagogicalAnalysisPhase2 retries incomplete JSON without schema and fails when totally empty`() = runBlocking {
        val attemptCount = AtomicInteger(0)
        val returnTotallyEmpty = AtomicInteger(0)
        val seenHasResponseFormat = mutableListOf<Boolean>()

        val httpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        httpServer.createContext("/v1/chat/completions") { exchange ->
            val reqBody = exchange.requestBody.bufferedReader().readText()
            val reqJson = JSONObject(reqBody)
            seenHasResponseFormat.add(reqJson.has("response_format"))
            val idx = attemptCount.incrementAndGet()

            val assistantContent = if (returnTotallyEmpty.get() == 1) {
                """{"reply_translation":"","needs_correction":false,"corrected_text":"","new_words":[],"verdicts":[],"grammar_tip":null,"suggested_vocabulary":[],"usage_feedback":"","summary":"vazio"}"""
            } else if (idx == 1) {
                // 1a tentativa volta incompleta: sem tradução, sem glossário, sem dica
                """{"reply_translation":"","needs_correction":false,"corrected_text":"","new_words":[],"verdicts":[],"grammar_tip":null,"suggested_vocabulary":[],"usage_feedback":"","summary":"parcial"}"""
            } else {
                // Retry sem response_format retorna tradução + glossário + dica completos
                """{"reply_translation":"Hoje está um dia lindo!","needs_correction":false,"corrected_text":"","new_words":[{"word":"bellissima","translation_pt":"lindíssima"}],"verdicts":[],"grammar_tip":null,"suggested_vocabulary":["sole"],"usage_feedback":"Use 'bellissima' para enfatizar algo muito bonito.","summary":"Clima"}"""
            }

            val respJson = JSONObject()
                .put("choices", org.json.JSONArray().put(
                    JSONObject().put("message", JSONObject().put("content", assistantContent))
                ))
                .toString()
            val bytes = respJson.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        httpServer.start()
        server = httpServer

        val mgr = LLMManager()
        val cfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = "http://127.0.0.1:${httpServer.address.port}/v1",
            customApiKey = "sk-local-test",
            customPrimaryModel = "test-model"
        )
        val pack = ContextPackBuilder.build(
            learnedWordsGlobal = emptyList(),
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = emptyList(),
            frequentErrors = emptyList(),
            rollingSummary = "",
            recentHistory = emptyList(),
            targetLanguage = "it-IT"
        )

        val mergedRes = mgr.runPedagogicalAnalysisPhase2(
            userMessage = "Ciao!",
            tutorReply = "Oggi è una giornata bellissima!",
            contextPack = pack,
            config = cfg,
            skipTranslation = false
        )
        assertTrue("Esperava sucesso após retry de completude: $mergedRes", mergedRes.isSuccess)
        val parsed = mergedRes.getOrThrow()
        assertEquals("Hoje está um dia lindo!", parsed.replyTranslation)
        assertEquals(1, parsed.newWords.size)
        assertEquals("bellissima", parsed.newWords.first().word)
        assertEquals("Use 'bellissima' para enfatizar algo muito bonito.", parsed.usageFeedback)
        assertEquals(listOf(true, false), seenHasResponseFormat)

        // Quando ambas tentativas voltam totalmente vazias, deve falhar explicitamente (não marcar DONE vazio)
        returnTotallyEmpty.set(1)
        val emptyRes = mgr.runPedagogicalAnalysisPhase2(
            userMessage = "Ciao!",
            tutorReply = "Oggi è una giornata bellissima!",
            contextPack = pack,
            config = cfg,
            skipTranslation = false
        )
        assertTrue("Análise totalmente vazia deve retornar Result.failure", emptyRes.isFailure)
    }

    @Test
    fun `LLMManager generateReplyHints accepts alternative keys dicas and traducao_pt`() = runBlocking {
        val httpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        httpServer.createContext("/v1/chat/completions") { exchange ->
            exchange.requestBody.readBytes()
            val content = """{"dicas":[{"reply":"Sto molto bene, grazie!","traducao_pt":"Estou muito bem, obrigado!"},{"resposta":"E tu come stai?","pt_br":"E você como está?"}]}"""
            val respJson = JSONObject()
                .put("choices", org.json.JSONArray().put(
                    JSONObject().put("message", JSONObject().put("content", content))
                ))
                .toString()
            val bytes = respJson.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        httpServer.start()
        server = httpServer

        val mgr = LLMManager()
        val cfg = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = "http://127.0.0.1:${httpServer.address.port}/v1",
            customApiKey = "sk-local-test",
            customPrimaryModel = "test-model"
        )
        val hintsRes = mgr.generateReplyHints(
            lastTutorMessage = "Ciao! Come stai oggi?",
            targetLanguage = "it-IT",
            cefrLevel = "A1",
            config = cfg
        )
        assertTrue(hintsRes.isSuccess)
        val hints = hintsRes.getOrThrow()
        assertEquals(2, hints.size)
        assertEquals("Sto molto bene, grazie!" to "Estou muito bem, obrigado!", hints[0])
        assertEquals("E tu come stai?" to "E você como está?", hints[1])
    }

    @Test
    fun `Gemini and OpenAiCompat SSE stream requests set Accept-Encoding identity to avoid gzip buffering`() = runBlocking {
        val capturedEncodings = mutableListOf<String?>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                capturedEncodings.add(req.header("Accept-Encoding"))
                val ssePayload = if (req.url.toString().contains("generativelanguage")) {
                    "data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Ciao!\"}]}}]}\n\n"
                } else {
                    "data: {\"choices\":[{\"delta\":{\"content\":\"Ciao!\"}}]}\n\ndata: [DONE]\n\n"
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(ssePayload.toResponseBody("text/event-stream".toMediaType()))
                    .build()
            })
            .build()

        val gemini = GeminiLlmBackend(client = client, keyResolver = { it.geminiApiKey })
        val geminiRes = gemini.stream(
            req = LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")),
            cfg = LLMConfig(provider = LLMProvider.GEMINI, geminiApiKey = "AIzaTestKey123", geminiSelectedModel = "gemini-2.5-flash"),
            onDelta = {}
        )
        assertTrue(geminiRes is LlmResult.Ok)

        val openAi = OpenAiCompatLlmBackend(client = client)
        val openAiRes = openAi.stream(
            req = LlmRequest(system = "Tutor", turns = listOf("user" to "Ciao")),
            cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = OpenAiCompatLlmBackend.OPENROUTER_BASE_URL,
                customApiKey = "sk-or-test",
                customPrimaryModel = "openrouter/free"
            ),
            onDelta = {}
        )
        assertTrue(openAiRes is LlmResult.Ok)
        assertEquals(listOf("identity", "identity"), capturedEncodings)
    }
}
