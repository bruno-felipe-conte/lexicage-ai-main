package com.example.chat

import android.content.Context
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChatRepository
import com.example.data.VocabularyRepository
import com.example.data.llm.ContextBudgetProfile
import com.example.data.llm.ContextPackBuilder
import com.example.data.llm.GrammarRule
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.TutorTurnParser
import com.example.data.local.LexiCageDatabase
import com.example.data.local.MensagemEntity
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PedagogicalTwoPhaseI04Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun resetDbSingleton() {
        runCatching {
            val field = LexiCageDatabase::class.java.getDeclaredField("INSTANCE")
            field.isAccessible = true
            (field.get(null) as? RoomDatabase)?.close()
            field.set(null, null)
        }
    }

    @Test
    fun fitSystemAndPromptToBudget_accountsForSystemInstructionAndPreservesOutputReserve() {
        val hugeSystem = "Regola pedagogica molto dettagliata. ".repeat(500)
        val tail = "Studente: Come posso usare la parola astrolabio?\nTutor:"
        val hugePrompt = "Turno vecchio di esempio. ".repeat(400) + "\n" + tail

        val (trimmedSys, trimmedPrompt) = NativeLlmManager.fitSystemAndPromptToBudget(
            systemInstruction = hugeSystem,
            prompt = hugePrompt,
            maxInputTokens = NativeLlmManager.ON_DEVICE_MAX_INPUT_TOKENS
        )

        val totalTokens = NativeLlmManager.estimateTokens(trimmedSys) + NativeLlmManager.estimateTokens(trimmedPrompt)
        assertTrue(
            "system + prompt ($totalTokens) devem caber com folga de saída na janela de 2048 tokens",
            totalTokens <= NativeLlmManager.ON_DEVICE_MAX_INPUT_TOKENS + 2
        )
        assertTrue("Final do prompt do usuário deve ser preservado", trimmedPrompt.endsWith(tail))
        assertTrue(trimmedSys.isNotEmpty())
    }

    @Test
    fun contextPackBuilder_appliesCloudVsOnDeviceBudgetsAndFivePillarsGrounding() {
        val history12 = (1..12).map { i ->
            MensagemEntity(
                id = "m$i",
                conversaId = "c1",
                autor = if (i % 2 == 1) "USER" else "AI",
                texto = "Messaggio numero $i"
            )
        }
        val longSummary = "Argomento continuo ".repeat(40) // > 600 chars

        val cloudPack = ContextPackBuilder.build(
            learnedWordsGlobal = listOf("andare"),
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = listOf("astrolabio"),
            frequentErrors = emptyList(),
            rollingSummary = longSummary,
            recentHistory = history12,
            documentContextBlock = "Trecho relevante do texto.",
            documentTitle = "Astronomia",
            targetLanguage = "it-IT",
            budgetProfile = ContextBudgetProfile.CLOUD,
            documentSummary = "Resumo estrutural do texto",
            nicheVocabulary = listOf("astrolabio", "crepuscolo")
        )
        assertEquals(10, cloudPack.recentHistory.size)
        assertTrue(cloudPack.rollingSummary.length <= 600)
        assertTrue(cloudPack.rollingSummary.length > 200)
        assertTrue(cloudPack.systemInstruction.contains("<documento_resumo>"))
        assertTrue(cloudPack.systemInstruction.contains("<trechos_relevantes>"))
        assertTrue(cloudPack.systemInstruction.contains("<vocabulario_nicho>"))
        assertTrue(cloudPack.conversationSystemInstruction.contains("5 PILARES"))
        assertTrue(cloudPack.conversationSystemInstruction.contains("3 NÍVEIS"))

        val devicePack = ContextPackBuilder.build(
            learnedWordsGlobal = listOf("andare"),
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = listOf("astrolabio"),
            frequentErrors = emptyList(),
            rollingSummary = longSummary,
            recentHistory = history12,
            documentContextBlock = "Trecho relevante.",
            documentTitle = "Astronomia",
            targetLanguage = "it-IT",
            budgetProfile = ContextBudgetProfile.ON_DEVICE,
            documentSummary = "Resumo curto",
            nicheVocabulary = listOf("astrolabio")
        )
        assertEquals(4, devicePack.recentHistory.size)
        assertTrue(devicePack.rollingSummary.length <= 200)

        // Novas categorias agnósticas e usage_feedback retrocompatível no TutorTurnParser
        val parsed = TutorTurnParser.parse(
            """
            {
              "reply": "Ottima scelta!",
              "reply_translation": "Ótima escolha!",
              "needs_correction": false,
              "corrected_text": "",
              "new_words": [],
              "verdicts": [],
              "grammar_tip": {
                "rule": "LEXICAL_USAGE",
                "snippet": "astrolabio",
                "correction": "astrolabio d'ottone",
                "explanation_pt": "Combinação natural no contexto."
              },
              "usage_feedback": "Uso adequado ao registro literário.",
              "suggested_vocabulary": [],
              "summary": "Uso lexical"
            }
            """.trimIndent(),
            emptyList()
        )
        assertEquals(GrammarRule.LEXICAL_USAGE, parsed.grammarTip?.rule)
        assertEquals("Uso adequado ao registro literário.", parsed.usageFeedback)
        assertEquals(GrammarRule.CONTEXTUAL_PRECISION, GrammarRule.fromString("CONTEXTUAL_PRECISION"))
    }

    @Test
    fun cloudTwoPhaseFlow_persistsPendingImmediatelyAndUpdatesRoomAsyncAfterSessionSwitch() = runBlocking {
        resetDbSingleton()
        val db = LexiCageDatabase.getInstance(context)
        val vocab = VocabularyRepository(context)
        val docId = vocab.processAndSaveTextSuspend(
            "Roma.txt",
            "Il viaggio a Roma inizia vicino al Colosseo e prosegue attraverso le piazze storiche della capitale italiana.",
            language = "it"
        )!!

        val phase1Sse = listOf(
            """data: {"choices":[{"delta":{"content":"Che bel "}}]}""",
            """data: {"choices":[{"delta":{"content":"viaggio a Roma!"}}]}""",
            """data: [DONE]"""
        ).joinToString("\n").toByteArray(Charsets.UTF_8)
        val phase2Body = JSONObject().put(
            "choices",
            JSONArray().put(
                JSONObject().put(
                    "message",
                    JSONObject().put(
                        "content",
                        JSONObject()
                            .put("reply_translation", "Que bela viagem a Roma!")
                            .put("needs_correction", true)
                            .put("corrected_text", "Oggi vado a Roma.")
                            .put("new_words", JSONArray().put(JSONObject().put("word", "piazza").put("translation_pt", "praça")))
                            .put("verdicts", JSONArray())
                            .put("grammar_tip", JSONObject.NULL)
                            .put("suggested_vocabulary", JSONArray().put("colosseo"))
                            .put("usage_feedback", "Boa tentativa contextual.")
                            .put("summary", "Viagem para Roma")
                            .toString()
                    )
                )
            )
        ).toString().toByteArray(Charsets.UTF_8)

        val calls = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            if (calls.incrementAndGet() == 1) {
                exchange.responseHeaders.add("Content-Type", "text/event-stream")
                exchange.sendResponseHeaders(200, phase1Sse.size.toLong())
                exchange.responseBody.use { it.write(phase1Sse) }
            } else {
                Thread.sleep(350) // Simula Fase 2 rodando após retorno da Fase 1 e troca de sessão
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, phase2Body.size.toLong())
                exchange.responseBody.use { it.write(phase2Body) }
            }
        }
        server.start()
        try {
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "sk-test",
                customPrimaryModel = "mock-model",
                customFallbackModels = emptyList(),
                twoPhaseStreamingEnabled = true,
                ollamaEnabled = false
            )
            val repo = ChatRepository(context, db, LLMManager(context), vocab)
            delay(300)
            val sessionA = repo.openOrCreateDocumentSession(docId)
            val sessionB = repo.criarNovaConversa("Outra Sessao", targetLanguage = "it-IT")
            repo.setActiveConversaId(sessionA)

            var ttsReply = ""
            val chunks = CopyOnWriteArrayList<String>()
            val (result, _) = repo.enviarMensagemEstudante(
                texto = "Oggi va a Roma.",
                config = cfg,
                onStreamingChunk = { chunks.add(it) },
                onAiReplyReady = { ttsReply = it },
                uiLanguage = "pt"
            )

            assertEquals("Che bel viaggio a Roma!", result.replyText)
            assertEquals("Che bel viaggio a Roma!", ttsReply)
            assertTrue(chunks.isNotEmpty())

            val immediateMsgs = db.mensagemDao().getMensagensForConversa(sessionA)
            val aiImmediate = immediateMsgs.last { it.autor == "AI" }
            assertEquals("PENDING", aiImmediate.analysisStatus)

            // Troca de sessão imediatamente antes da Fase 2 terminar
            repo.setActiveConversaId(sessionB)

            // Aguarda conclusão assíncrona da Fase 2 na sessão A
            var updatedAi = aiImmediate
            for (attempt in 0..30) {
                delay(100)
                updatedAi = db.mensagemDao().getMensagemById(aiImmediate.id)!!
                if (updatedAi.analysisStatus == "DONE") break
            }

            assertEquals("DONE", updatedAi.analysisStatus)
            assertEquals("Que bela viagem a Roma!", updatedAi.replyTranslation)
            assertTrue(updatedAi.bonusWordsJson.contains("piazza"))
            val updatedUser = db.mensagemDao().getMensagensForConversa(sessionA).first { it.autor == "USER" }
            assertTrue(updatedUser.needsCorrection)
            assertEquals("Oggi vado a Roma.", updatedUser.correctedText)
            assertTrue("Sessão B deve permanecer vazia", db.mensagemDao().getMensagensForConversa(sessionB).isEmpty())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun cloudPhase2Failure_marksMessageFailedWithoutGlobalException() = runBlocking {
        resetDbSingleton()
        val db = LexiCageDatabase.getInstance(context)
        val vocab = VocabularyRepository(context)

        val phase1Sse = listOf(
            """data: {"choices":[{"delta":{"content":"Risposta valida!"}}]}""",
            """data: [DONE]"""
        ).joinToString("\n").toByteArray(Charsets.UTF_8)

        val calls = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            if (calls.incrementAndGet() == 1) {
                exchange.responseHeaders.add("Content-Type", "text/event-stream")
                exchange.sendResponseHeaders(200, phase1Sse.size.toLong())
                exchange.responseBody.use { it.write(phase1Sse) }
            } else {
                val err = "error".toByteArray(Charsets.UTF_8)
                exchange.sendResponseHeaders(500, err.size.toLong())
                exchange.responseBody.use { it.write(err) }
            }
        }
        server.start()
        try {
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "sk-test",
                customPrimaryModel = "mock-model",
                customFallbackModels = emptyList(),
                twoPhaseStreamingEnabled = true,
                ollamaEnabled = false
            )
            val repo = ChatRepository(context, db, LLMManager(context), vocab)
            delay(300)
            val convId = repo.criarNovaConversa("Teste Falha Fase 2", targetLanguage = "it-IT")

            val (result, _) = repo.enviarMensagemEstudante(
                texto = "Ciao!",
                config = cfg,
                onStreamingChunk = {},
                onAiReplyReady = {}
            )
            assertEquals("Risposta valida!", result.replyText)

            var aiMsg = db.mensagemDao().getMensagensForConversa(convId).last { it.autor == "AI" }
            for (attempt in 0..30) {
                delay(100)
                aiMsg = db.mensagemDao().getMensagemById(aiMsg.id)!!
                if (aiMsg.analysisStatus == "FAILED") break
            }
            assertEquals("FAILED", aiMsg.analysisStatus)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun sameContentAndUiLanguage_omitsReplyTranslation_andOnDemandAnalysisUpdatesSkippedOrFailed() = runBlocking {
        resetDbSingleton()
        val db = LexiCageDatabase.getInstance(context)
        val vocab = VocabularyRepository(context)
        val docPtId = vocab.processAndSaveTextSuspend(
            "Brasil.txt",
            "Não podemos esquecer também que você já conhece muito bem esta cidade histórica e seus museus.",
            language = null
        )!!

        val phase1Sse = listOf(
            """data: {"choices":[{"delta":{"content":"Ótimo comentário sobre os museus!"}}]}""",
            """data: [DONE]"""
        ).joinToString("\n").toByteArray(Charsets.UTF_8)
        val phase2Body = JSONObject().put(
            "choices",
            JSONArray().put(
                JSONObject().put(
                    "message",
                    JSONObject().put(
                        "content",
                        JSONObject()
                            .put("reply_translation", "Tradução que deve ser omitida")
                            .put("needs_correction", false)
                            .put("corrected_text", "")
                            // Ao menos 1 item pedagógico: com a tradução omitida (mesmo idioma),
                            // uma análise sem nada é tratada como falha (LLMManager.isPhase2TotallyEmpty).
                            .put(
                                "new_words",
                                JSONArray().put(
                                    JSONObject().put("word", "museus").put("translation_pt", "museus")
                                )
                            )
                            .put("verdicts", JSONArray())
                            .put("grammar_tip", JSONObject.NULL)
                            .put("suggested_vocabulary", JSONArray())
                            .put("summary", "Museus da cidade")
                            .toString()
                    )
                )
            )
        ).toString().toByteArray(Charsets.UTF_8)

        val promptsSeen = CopyOnWriteArrayList<String>()
        val calls = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            promptsSeen.add(exchange.requestBody.readBytes().toString(Charsets.UTF_8))
            val n = calls.incrementAndGet()
            if (n == 1) {
                exchange.responseHeaders.add("Content-Type", "text/event-stream")
                exchange.sendResponseHeaders(200, phase1Sse.size.toLong())
                exchange.responseBody.use { it.write(phase1Sse) }
            } else {
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, phase2Body.size.toLong())
                exchange.responseBody.use { it.write(phase2Body) }
            }
        }
        server.start()
        try {
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "sk-test",
                customPrimaryModel = "mock-model",
                customFallbackModels = emptyList(),
                twoPhaseStreamingEnabled = true,
                ollamaEnabled = false
            )
            val repo = ChatRepository(context, db, LLMManager(context), vocab)
            delay(300)
            val sessionPt = repo.openOrCreateDocumentSession(docPtId)

            repo.enviarMensagemEstudante(
                texto = "Quero falar sobre os museus.",
                config = cfg,
                onStreamingChunk = {},
                onAiReplyReady = {},
                uiLanguage = "pt"
            )

            var aiMsg = db.mensagemDao().getMensagensForConversa(sessionPt).last { it.autor == "AI" }
            for (attempt in 0..30) {
                delay(100)
                aiMsg = db.mensagemDao().getMensagemById(aiMsg.id)!!
                if (aiMsg.analysisStatus == "DONE") break
            }
            assertEquals("DONE", aiMsg.analysisStatus)
            assertEquals("Quando contentLanguage == uiLanguage, replyTranslation deve ser omitido", "", aiMsg.replyTranslation)

            // Valida analyzeMessageOnDemand em mensagem marcada como SKIPPED (simulando turno NATIVE offline)
            val skippedUser = MensagemEntity(id = "u_skip", conversaId = sessionPt, autor = "USER", texto = "Gosto de museus", criadaEm = System.currentTimeMillis() + 10)
            val skippedAi = MensagemEntity(id = "a_skip", conversaId = sessionPt, autor = "AI", texto = "Muito bem!", criadaEm = System.currentTimeMillis() + 20, analysisStatus = "SKIPPED")
            db.mensagemDao().insertMensagem(skippedUser)
            db.mensagemDao().insertMensagem(skippedAi)

            val ok = repo.analyzeMessageOnDemand("a_skip", cfg, uiLanguage = "en")
            assertTrue(ok)
            val enriched = db.mensagemDao().getMensagemById("a_skip")!!
            assertEquals("DONE", enriched.analysisStatus)
            assertEquals("Tradução que deve ser omitida", enriched.replyTranslation)

            // Falha sob demanda marca FAILED sem lançar exceção
            val badCfg = cfg.copy(customApiKey = "")
            val failedOk = repo.analyzeMessageOnDemand("a_skip", badCfg, uiLanguage = "en")
            assertFalse(failedOk)
            assertEquals("FAILED", db.mensagemDao().getMensagemById("a_skip")!!.analysisStatus)
        } finally {
            server.stop(0)
        }
    }
}

