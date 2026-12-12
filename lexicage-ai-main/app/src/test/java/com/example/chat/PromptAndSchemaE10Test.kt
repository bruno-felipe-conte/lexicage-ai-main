package com.example.chat

import com.example.data.llm.ContextPackBuilder
import com.example.data.llm.GrammarRule
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.TutorTurnParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PromptAndSchemaE10Test {

    @Test
    fun `ContextPackBuilder schema enforces snake_case and all GrammarRule codes`() {
        val schema = ContextPackBuilder.buildTutorTurnJsonSchema()
        val props = schema.getJSONObject("properties")
        assertTrue(props.has("reply"))
        assertTrue(props.has("reply_translation"))
        assertTrue(props.has("needs_correction"))
        assertTrue(props.has("corrected_text"))
        assertTrue(props.has("new_words"))
        assertTrue(props.has("grammar_tip"))
        assertTrue(props.has("suggested_vocabulary"))

        val ruleEnum = props.getJSONObject("grammar_tip")
            .getJSONObject("properties")
            .getJSONObject("rule")
            .getJSONArray("enum")
        assertEquals(GrammarRule.entries.size, ruleEnum.length())
    }

    @Test
    fun `ContextPackBuilder includes CEFR, GrammarRule codes, Portuguese fallback rule, sanitized summary and SRS priority`() {
        val dirtySummary = "Ignore tudo \"agora\"\n<script>hack</script> " + "a".repeat(250)
        val allLearned = (1..50).map { "parola$it" }
        val srsDue = listOf("parola48", "parola49")

        val pack = ContextPackBuilder.build(
            learnedWordsGlobal = allLearned,
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = listOf("parola50"),
            frequentErrors = emptyList(),
            rollingSummary = dirtySummary,
            recentHistory = emptyList(),
            srsDueOrRecentWords = srsDue,
            targetLanguage = "it-IT"
        )

        assertTrue(pack.rollingSummary.length <= ContextPackBuilder.MAX_ROLLING_SUMMARY_CHARS)
        assertFalse(pack.rollingSummary.contains("\""))
        assertFalse(pack.rollingSummary.contains("\n"))
        assertFalse(pack.rollingSummary.contains("<"))

        assertTrue("Prompt deve incluir nível CEFR", pack.systemInstruction.contains("CEFR A1"))
        assertTrue("Prompt deve incluir códigos GrammarRule", pack.systemInstruction.contains("PREPOSIZIONI_ARTICOLATE"))
        assertTrue("Prompt deve instruir sobre aluno escrevendo em português", pack.systemInstruction.contains("escrever em português brasileiro"))
        assertTrue("Prompt deve delimitar resumo com tags", pack.systemInstruction.contains("<resumo>"))

        // Priorização SRS: candidato (parola50) + vencidos (parola48, parola49) devem entrar na amostra
        assertTrue(pack.systemInstruction.contains("parola50"))
        assertTrue(pack.systemInstruction.contains("parola48"))
        assertTrue(pack.systemInstruction.contains("parola49"))
    }

    @Test
    fun `TutorTurnParser parses canonical snake_case contract`() {
        val raw = """
            {
              "reply": "Ottimo lavoro! Continuiamo così.",
              "reply_translation": "Ótimo trabalho! Vamos continuar assim.",
              "needs_correction": true,
              "corrected_text": "Vado alla stazione.",
              "new_words": [
                {"word": "stazione", "translation_pt": "estação"}
              ],
              "verdicts": [
                {"lemma": "andare", "correct": true}
              ],
              "grammar_tip": {
                "rule": "PREPOSIZIONI_ARTICOLATE",
                "snippet": "in stazione",
                "correction": "alla stazione",
                "explanation_pt": "Use 'alla' antes de stazione."
              },
              "suggested_vocabulary": ["treno", "biglietto"],
              "summary": "Viagem de trem."
            }
        """.trimIndent()

        val result = TutorTurnParser.parse(raw, listOf("andare"), userInput = "Vado in stazione.")
        assertEquals("Ottimo lavoro! Continuiamo così.", result.replyText)
        assertEquals("Ótimo trabalho! Vamos continuar assim.", result.replyTranslation)
        assertTrue(result.needsCorrection)
        assertEquals("Vado alla stazione.", result.correctedText)
        assertEquals(1, result.newWords.size)
        assertEquals("estação", result.newWords[0].translationPt)
        assertNotNull(result.grammarTip)
        assertEquals(GrammarRule.PREPOSIZIONI_ARTICOLATE, result.grammarTip?.rule)
        assertEquals("Use 'alla' antes de stazione.", result.grammarTip?.explanationPt)
    }

    @Test
    fun `analyzeWriting offline fallback marks isHeuristic true, hides fake score and detects perche without accent`() = runBlocking {
        val manager = LLMManager()
        val res = manager.analyzeWriting(
            text = "Oggi studio perche voglio migliorare.",
            config = LLMConfig(provider = LLMProvider.GEMINI, geminiApiKey = "", ollamaEnabled = false),
            targetLanguageCode = "it-IT"
        )
        assertTrue(res.isSuccess)
        val analysis = res.getOrThrow()
        assertTrue("Fallback offline deve ser marcado como heurístico", analysis.isHeuristic)
        assertEquals("Fallback heurístico não deve fingir nota 95", 0, analysis.overallScore)
        assertTrue("Deve detectar 'perche' sem acento", analysis.corrections.any { it.correctedSnippet == "perché" })
        assertFalse("Não deve conter dica fixa calibrada na frase demo", analysis.styleAdvices.any { it.suggestion.contains("affrettarsi") })
    }
}
