package com.example.chat

import com.example.data.llm.ContextPack
import com.example.data.llm.GgufInferenceEngine
import com.example.data.llm.GrammarRule
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmError
import com.example.data.llm.LlmTurnException
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.TutorTurnParser
import com.example.data.llm.UsageEvaluator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LlmAuditBugFixesE4Test {

    @Test
    fun `1_1 generateTutorTurn throws actionable LlmTurnException without fake reply when unconfigured`() = runBlocking {
        val manager = LLMManager()
        val pack = ContextPack(
            systemInstruction = "Test",
            recentHistory = emptyList(),
            candidateLemmasToJudge = listOf("andare", "casa"),
            rollingSummary = "Tema di prova"
        )
        try {
            manager.generateTutorTurn(
                userMessage = "Io vado a casa",
                contextPack = pack,
                config = LLMConfig(provider = LLMProvider.GEMINI, geminiApiKey = "", ollamaEnabled = false)
            )
            fail("generateTutorTurn não deve retornar fallback silencioso sem provedor configurado")
        } catch (e: LlmTurnException) {
            assertEquals(LlmError.NotConfigured, e.llmError)
            assertTrue("Erro deve sinalizar necessidade de configuração", e.requiresConfiguration)
            assertTrue(e.message.contains("Ajustes") || e.message.contains("Gemini"))
            assertFalse("Não deve retornar texto italiano fictício", e.message.contains("la nostra conversazione"))
        }
    }

    @Test
    fun `1_2 parser supports grammarTip as string, strips JSON null and think blocks, and handles escaped quotes`() {
        val raw = """
            <think>Raciocínio interno com { "fake": true }</think>
            {
              "reply": "Molto bene!",
              "reply_translation": null,
              "corrected_text": null,
              "grammarTip": "Use 'ho' com H para o verbo avere."
            }
        """.trimIndent()

        val result = TutorTurnParser.parse(raw, emptyList(), userInput = "o mangiato")
        assertEquals("Molto bene!", result.replyText)
        assertEquals("JSON null não pode virar string 'null'", "", result.replyTranslation)
        assertEquals("", result.correctedText)
        assertNotNull("grammarTip como string deve ser preservado", result.grammarTip)
        assertEquals(GrammarRule.ALTRO, result.grammarTip?.rule)
        assertEquals("Use 'ho' com H para o verbo avere.", result.grammarTip?.explanationPt)

        // sanitizeFallback com aspas escapadas em JSON truncado
        val brokenWithQuotes = """{"reply": "Lui ha detto \"ciao\" ieri", "broken": """
        val brokenRes = TutorTurnParser.parse(brokenWithQuotes, emptyList())
        assertEquals("""Lui ha detto "ciao" ieri""", brokenRes.replyText)
    }

    @Test
    fun `1_3 performHandwritingOcr returns failure when api key is missing`() = runBlocking {
        val manager = LLMManager()
        val res = manager.performHandwritingOcr("iVBORw0KGgo=", LLMConfig(geminiApiKey = ""))
        assertTrue("OCR sem chave deve falhar explicitamente", res.isFailure)
    }

    @Test
    fun `1_4 GgufInferenceEngine loadModel returns false and generate throws without native lib`() {
        val tmp = File.createTempFile("test_model_", ".gguf")
        try {
            tmp.writeBytes(byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 0, 0, 0, 0))
            val engine = GgufInferenceEngine()
            val loaded = engine.loadModel(tmp)
            assertFalse("Sem lib nativa, loadModel deve retornar false", loaded)
            try {
                engine.generate("Ciao")
                fail("generate() deveria lançar IllegalStateException sem lib nativa")
            } catch (_: IllegalStateException) {
                // esperado
            }
            engine.close()
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun `1_5 NativeLlmManager uses 2048 max tokens and trims oversized prompts preserving user tail`() {
        assertEquals(2048, NativeLlmManager.ON_DEVICE_MAX_TOKENS)
        val hugeSystem = "Regola ".repeat(2000)
        val userPrompt = "Historico antigo ".repeat(500) + "\nStudente: Ciao Marco!\nTutor:"
        val fitted = NativeLlmManager.fitPromptToTokenBudget(hugeSystem, userPrompt, maxInputTokens = 200)
        assertTrue(NativeLlmManager.estimateTokens(fitted) <= 210)
        assertTrue("Final do prompt (mensagem do aluno) deve ser preservado", fitted.endsWith("Studente: Ciao Marco!\nTutor:"))
    }

    @Test
    fun `1_6 and 1_7 default models updated, ollama opt-in and fetchAvailableGeminiModels fails without key`() = runBlocking {
        val defaults = LLMConfig()
        assertEquals("gemini-2.5-flash", LLMManager.DEFAULT_GEMINI_FALLBACK_MODEL)
        assertEquals(LLMManager.DEFAULT_GEMINI_FALLBACK_MODEL, defaults.geminiSelectedModel)
        assertFalse(defaults.ollamaEnabled)
        assertFalse(defaults.customFallbackModels.contains("mixtral-8x7b-32768"))
        assertFalse(defaults.customFallbackModels.contains("gemma2-9b-it"))

        val manager = LLMManager()
        val modelsRes = manager.fetchAvailableGeminiModels("")
        assertTrue("Sem chave, fetchAvailableGeminiModels deve retornar failure", modelsRes.isFailure)
    }

    @Test
    fun `section_7 UsageEvaluator splits typographic apostrophe, ignores diacritics and uses inverted index`() {
        val map = mapOf(
            "amico" to listOf("amici", "amica"),
            "perché" to listOf("perché")
        )
        val index = UsageEvaluator.buildInvertedIndex(map)
        val detected = UsageEvaluator.detectLemmaCandidatesWithIndex(
            "Ho visto l’amico ieri perche pioveva.",
            index
        )
        assertTrue("Deve separar apóstrofo tipográfico l’amico", detected.contains("amico"))
        assertTrue("Deve detectar 'perche' sem acento para o lema 'perché'", detected.contains("perché"))
    }
}
