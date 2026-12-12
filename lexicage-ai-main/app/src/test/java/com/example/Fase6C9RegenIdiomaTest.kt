package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.language.StudyLanguageSettings
import com.example.data.ChatRepository
import com.example.data.VocabularyRepository
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.llm.ContextBudgetProfile
import com.example.data.llm.ContextPackBuilder
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmSettingsRepository
import com.example.data.llm.NativeOnDeviceLlmBackend
import com.example.data.local.Conversa
import com.example.data.local.LexiCageDatabase
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Fase6C9RegenIdiomaTest {

    private val portugueseReply =
        "Olá! Hoje vamos conversar sobre a sua rotina de manhã e contar tudo com muita calma e paciência."
    private val italianReply =
        "Ciao! Oggi parliamo della tua giornata e raccontiamo tutto quello che fai la mattina con molta calma."

    @Test
    fun pureUnit_languageReinforcementPrefixesPromptsAndKeepsNativeCompact() {
        val pack = ContextPackBuilder.build(
            learnedWordsGlobal = listOf("casa", "pane"),
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = emptyList(),
            frequentErrors = emptyList(),
            rollingSummary = "",
            recentHistory = emptyList(),
            targetLanguage = "it-IT",
            budgetProfile = ContextBudgetProfile.ON_DEVICE,
            languageReinforcement = true
        )
        assertTrue(pack.systemInstruction.startsWith("RESPONDA EXCLUSIVAMENTE EM ITALIANO"))
        assertTrue(pack.conversationSystemInstruction.startsWith("RESPONDA EXCLUSIVAMENTE EM ITALIANO"))

        val basePrompt = NativeOnDeviceLlmBackend.buildCompactNativeUserPrompt(listOf("user" to "Ciao amico"))
        val reinforcedPrompt = NativeOnDeviceLlmBackend.buildCompactNativeUserPrompt(
            listOf("user" to "Ciao amico"),
            languageReinforcementTarget = "it-IT"
        )
        val extraWords = reinforcedPrompt.split(Regex("\\s+")).size - basePrompt.split(Regex("\\s+")).size
        assertTrue("acrescimo deve ser <= 8 palavras, foi $extraWords", extraWords in 1..8)
        assertTrue(reinforcedPrompt.contains("Rispondi solo in italiano."))
    }

    @Test
    fun ollamaLoopback_wrongLanguageTriggersOneSilentRegenAndPersistsItalian() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bodies = CopyOnWriteArrayList<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var chatHits = 0
        server.createContext("/api/chat") { ex ->
            val reqBody = ex.requestBody.bufferedReader().readText()
            bodies.add(reqBody)
            val payload = JSONObject(reqBody)
            val isStream = payload.optBoolean("stream", false)
            if (isStream) {
                chatHits++
                val text = if (chatHits == 1) portugueseReply else italianReply
                val ndjson = buildString {
                    append(JSONObject().put("message", JSONObject().put("content", text)).put("done", false).toString())
                    append("\n")
                    append(JSONObject().put("done", true).toString())
                    append("\n")
                }.toByteArray()
                ex.responseHeaders.add("Content-Type", "application/x-ndjson")
                ex.sendResponseHeaders(200, ndjson.size.toLong())
                ex.responseBody.use { it.write(ndjson) }
            } else {
                val json = JSONObject().put("message", JSONObject().put("content", "{}")).toString().toByteArray()
                ex.sendResponseHeaders(200, json.size.toLong())
                ex.responseBody.use { it.write(json) }
            }
        }
        server.start()

        val db = Room.inMemoryDatabaseBuilder(context, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val langSettings = StudyLanguageSettings.getInstance(context)
        val prevLang = langSettings.getTargetLanguageSync()
        try {
            langSettings.setTargetLanguage("it-IT")
            val cid = "conv-c9-1"
            db.conversaDao().insertConversa(Conversa(id = cid, titulo = "C9", targetLanguage = "it-IT"))
            val repo = ChatRepository(context, db, LLMManager(context), VocabularyRepository(context))
            repo.setActiveConversaId(cid)

            var resetCount = 0
            val resetJob = launch { repo.streamingResetSignal.collect { resetCount++ } }

            val cfg = LLMConfig(
                provider = LLMProvider.OLLAMA,
                ollamaEnabled = true,
                ollamaBaseUrl = "http://127.0.0.1:${server.address.port}",
                ollamaModel = "qwen3:1.7b",
                twoPhaseStreamingEnabled = true,
                nativeLanguageRegenEnabled = true
            )
            val (turnResult, _) = repo.enviarMensagemEstudante(
                texto = "Parliamo della mattina",
                config = cfg,
                onStreamingChunk = {},
                onAiReplyReady = {}
            )
            resetJob.cancel()

            assertEquals(2, chatHits)
            assertEquals(1, resetCount)
            assertTrue(bodies.size >= 2)
            assertTrue(bodies[1].contains("RESPONDA EXCLUSIVAMENTE EM ITALIANO"))
            assertEquals(italianReply, turnResult.replyText)
            assertNull(repo.languageMismatchNotice.value)
            assertTrue(AppErrorReporter.events.value.any { it.code == "INFO-REPLY-LANGUAGE-REGEN" && it.metadata["success"] == "true" })
        } finally {
            server.stop(0)
            db.close()
            langSettings.setTargetLanguage(prevLang)
            LlmSettingsRepository.clearSecrets(context)
        }
    }

    @Test
    fun ollamaLoopback_whenBothWrong_keepsFirstReplyAndEmitsMismatchNotice() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var chatHits = 0
        server.createContext("/api/chat") { ex ->
            val payload = JSONObject(ex.requestBody.bufferedReader().readText())
            if (payload.optBoolean("stream", false)) {
                chatHits++
                val text = if (chatHits == 1) portugueseReply else "$portugueseReply Segunda tentativa."
                val ndjson = (JSONObject().put("message", JSONObject().put("content", text)).put("done", false).toString() +
                    "\n" + JSONObject().put("done", true).toString() + "\n").toByteArray()
                ex.sendResponseHeaders(200, ndjson.size.toLong())
                ex.responseBody.use { it.write(ndjson) }
            } else {
                val json = JSONObject().put("message", JSONObject().put("content", "{}")).toString().toByteArray()
                ex.sendResponseHeaders(200, json.size.toLong())
                ex.responseBody.use { it.write(json) }
            }
        }
        server.start()

        val db = Room.inMemoryDatabaseBuilder(context, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val langSettings = StudyLanguageSettings.getInstance(context)
        val prevLang = langSettings.getTargetLanguageSync()
        try {
            langSettings.setTargetLanguage("it-IT")
            val cid = "conv-c9-2"
            db.conversaDao().insertConversa(Conversa(id = cid, titulo = "C9b", targetLanguage = "it-IT"))
            val repo = ChatRepository(context, db, LLMManager(context), VocabularyRepository(context))
            repo.setActiveConversaId(cid)

            val cfg = LLMConfig(
                provider = LLMProvider.OLLAMA,
                ollamaEnabled = true,
                ollamaBaseUrl = "http://127.0.0.1:${server.address.port}",
                ollamaModel = "qwen3:1.7b",
                twoPhaseStreamingEnabled = true,
                nativeLanguageRegenEnabled = true
            )
            val (turnResult, _) = repo.enviarMensagemEstudante(
                texto = "Parliamo della mattina",
                config = cfg,
                onStreamingChunk = {},
                onAiReplyReady = {}
            )

            assertEquals(2, chatHits)
            assertEquals(portugueseReply, turnResult.replyText)
            assertNotNull(repo.languageMismatchNotice.value)
            assertTrue(AppErrorReporter.events.value.any { it.code == "INFO-REPLY-LANGUAGE-REGEN" && it.metadata["success"] == "false" })
        } finally {
            server.stop(0)
            db.close()
            langSettings.setTargetLanguage(prevLang)
        }
    }

    @Test
    fun cloudProvider_doesNotAutoRegenerate_onlyOneRequest() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var streamHits = 0
        server.createContext("/v1/chat/completions") { ex ->
            val req = JSONObject(ex.requestBody.bufferedReader().readText())
            if (req.optBoolean("stream", false)) {
                streamHits++
                val sse = "data: " + JSONObject().put(
                    "choices",
                    org.json.JSONArray().put(
                        JSONObject().put("delta", JSONObject().put("content", portugueseReply))
                    )
                ).toString() + "\n\ndata: [DONE]\n\n"
                val bytes = sse.toByteArray()
                ex.responseHeaders.add("Content-Type", "text/event-stream")
                ex.sendResponseHeaders(200, bytes.size.toLong())
                ex.responseBody.use { it.write(bytes) }
            } else {
                val body = JSONObject().put(
                    "choices",
                    org.json.JSONArray().put(
                        JSONObject().put("message", JSONObject().put("content", "{}"))
                    )
                ).toString().toByteArray()
                ex.sendResponseHeaders(200, body.size.toLong())
                ex.responseBody.use { it.write(body) }
            }
        }
        server.start()

        val db = Room.inMemoryDatabaseBuilder(context, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val langSettings = StudyLanguageSettings.getInstance(context)
        val prevLang = langSettings.getTargetLanguageSync()
        try {
            langSettings.setTargetLanguage("it-IT")
            val cid = "conv-c9-3"
            db.conversaDao().insertConversa(Conversa(id = cid, titulo = "C9c", targetLanguage = "it-IT"))
            val repo = ChatRepository(context, db, LLMManager(context), VocabularyRepository(context))
            repo.setActiveConversaId(cid)

            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "sk-test",
                customPrimaryModel = "test-model",
                twoPhaseStreamingEnabled = true,
                nativeLanguageRegenEnabled = true
            )
            repo.enviarMensagemEstudante(
                texto = "Parliamo della mattina",
                config = cfg,
                onStreamingChunk = {},
                onAiReplyReady = {}
            )

            assertEquals(1, streamHits)
            assertNotNull(repo.languageMismatchNotice.value)
        } finally {
            server.stop(0)
            db.close()
            langSettings.setTargetLanguage(prevLang)
        }
    }
}