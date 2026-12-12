package com.example

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.LemmaTranslationEnricher
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.local.Lema
import com.example.data.local.LexiCageDatabase
import com.example.ui.screens.WritingLabViewModel
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Testes da Etapa 20 (ADR 0019):
 * - WritingLabViewModel repassa targetLanguageCode para LLMManager.analyzeWriting.
 * - generateNativeWritingAnalysis é agnóstico de idioma (não aplica regras italianas em inglês)
 *   e detecta métricas universais (repetição lexical, espaços duplicados, pontuação final).
 * - LemmaTranslationEnricher agrupa lemas misturados por idioma e reduz batchSize para 4 em NATIVE.
 */
@RunWith(RobolectricTestRunner::class)
class WritingAndEnricherE20Test {

    @Test
    fun `WritingLabViewModel repassa targetLanguageCode da sessao para analyzeWriting`() = runBlocking {
        val capturedBodies = CopyOnWriteArrayList<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val reqBody = exchange.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            capturedBodies.add(reqBody)
            val resp = """
                {
                  "choices": [{
                    "message": {
                      "content": "{\"correctedText\":\"I went to school today.\",\"corrections\":[],\"styleAdvices\":[],\"overallScore\":95}"
                    }
                  }]
                }
            """.trimIndent().toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, resp.size.toLong())
            exchange.responseBody.use { it.write(resp) }
        }
        server.start()
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = WritingLabViewModel(app)
        try {
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "sk-test-e20",
                customPrimaryModel = "llama-3.3-70b-versatile",
                customFallbackModels = emptyList()
            )
            val result = vm.analyzeConsolidatedTextDirect(
                text = "I go to school yesterday.",
                config = cfg,
                targetLanguageCode = "en"
            )

            assertNotNull(result)
            assertEquals(95, result!!.overallScore)
            assertTrue(
                "Prompt deve referenciar English no systemInstruction",
                capturedBodies.any { it.contains("English", ignoreCase = true) }
            )
        } finally {
            vm.clearForTest()
            server.stop(0)
        }
    }

    @Test
    fun `analise offline em ingles e agnostica de idioma e aplica metricas universais`() = runBlocking {
        val manager = LLMManager(context = null)
        val offlineCfg = LLMConfig(
            provider = LLMProvider.NATIVE,
            geminiApiKey = "",
            allowCloudFallbackInNative = false
        )
        val res = manager.analyzeWriting(
            text = "Today  people people people write notes perche daccordo",
            config = offlineCfg,
            targetLanguageCode = "en"
        )

        val analysis = res.getOrThrow()
        assertTrue(analysis.isHeuristic)
        assertEquals(0, analysis.overallScore)
        assertFalse(
            "Não deve aplicar correção italiana 'perché' em redação em inglês",
            analysis.corrections.any { it.correctedSnippet == "perché" || it.correctedSnippet == "d'accordo" }
        )
        assertTrue(
            "Deve detectar espaço duplicado",
            analysis.corrections.any { it.originalSnippet == "  " }
        )
        assertTrue(
            "Deve detectar repetição lexical universal",
            analysis.styleAdvices.any { it.title.contains("Repetição", ignoreCase = true) }
        )
        assertTrue(
            "Deve informar o idioma da sessão no aviso",
            analysis.styleAdvices.any { it.title.contains("Inglês", ignoreCase = true) }
        )
    }

    @Test
    fun `LemmaTranslationEnricher separa lotes por idioma na mesma fila e usa batch 4 em NATIVE`() = runBlocking {
        assertEquals(4, LemmaTranslationEnricher.batchSizeFor(LLMConfig(provider = LLMProvider.NATIVE)))
        assertEquals(20, LemmaTranslationEnricher.batchSizeFor(LLMConfig(provider = LLMProvider.GEMINI)))

        val capturedPrompts = CopyOnWriteArrayList<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val reqBody = exchange.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            capturedPrompts.add(reqBody)
            val contentJson = if (reqBody.contains("inglês", ignoreCase = true) || reqBody.contains("ingles", ignoreCase = true)) {
                """{"translations":{"window":"janela","forest":"floresta"}}"""
            } else {
                """{"translations":{"finestra":"janela","bosco":"bosque"}}"""
            }
            val resp = """{"choices":[{"message":{"content":${org.json.JSONObject.quote(contentJson)}}}]}"""
                .toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, resp.size.toLong())
            exchange.responseBody.use { it.write(resp) }
        }
        server.start()

        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.documentoDao().insertDocumento(
                com.example.data.local.Documento(
                    id = "doc_e20",
                    nome = "Doc E20",
                    totalPalavras = 4,
                    criadoEm = System.currentTimeMillis(),
                    idiomaDetectado = "en-US"
                )
            )
            val dao = db.lemaDao()
            fun makeLema(id: String, word: String, lang: String) = Lema(
                id = id,
                documentoId = "doc_e20",
                lema = word,
                classeGramatical = "NOUN",
                traducao = "",
                textShare = 1.0,
                globalUtility = 50,
                priorityScore = 10.0,
                tier = "ESSENTIAL",
                fraseExemplo = "Example $word",
                fraseLacuna = "Example ___",
                language = lang
            )
            dao.insertLema(makeLema("en_1", "window", "en"))
            dao.insertLema(makeLema("it_1", "finestra", "it"))
            dao.insertLema(makeLema("en_2", "forest", "en"))
            dao.insertLema(makeLema("it_2", "bosco", "it"))

            val manager = LLMManager(context = null)
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "sk-test-e20",
                customPrimaryModel = "llama-3.3-70b-versatile",
                customFallbackModels = emptyList()
            )
            val updated = LemmaTranslationEnricher.enrichMissingTranslations(
                lemaDao = dao,
                llmManager = manager,
                config = cfg
            )

            assertEquals(4, updated)
            assertEquals("Deve disparar 2 lotes separados (1 por idioma)", 2, capturedPrompts.size)
            assertEquals("janela", dao.getLemaByLanguageAndWord("en", "window")?.traducao)
            assertEquals("floresta", dao.getLemaByLanguageAndWord("en", "forest")?.traducao)
            assertEquals("janela", dao.getLemaByLanguageAndWord("it", "finestra")?.traducao)
            assertEquals("bosque", dao.getLemaByLanguageAndWord("it", "bosco")?.traducao)
        } finally {
            db.close()
            server.stop(0)
        }
    }
}
