package com.example.chat

import com.example.data.llm.GrammarRule
import com.example.data.llm.TutorTurnParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TutorTurnParserTest {

    @Test
    fun testParseValidJsonWithFences() {
        val raw = """
            ```json
            {
              "reply": "Molto bene! Dove vai esattamente?",
              "newWords": [
                { "word": "stazione", "translationPt": "estação" }
              ],
              "verdicts": [
                { "lemma": "andare", "correct": true },
                { "lemma": "inventato", "correct": true }
              ],
              "grammarTip": {
                "rule": "PREPOSIZIONI_ARTICOLATE",
                "snippet": "vado in stazione",
                "correction": "vado alla stazione",
                "explanationPt": "Usa 'a + articolo' para estações de trem."
              },
              "summary": "O estudante mencionou que vai viajar."
            }
            ```
        """.trimIndent()

        val candidatesSent = listOf("andare", "casa")
        val result = TutorTurnParser.parse(raw, candidatesSent)

        assertEquals("Molto bene! Dove vai esattamente?", result.replyText)
        assertEquals(1, result.newWords.size)
        assertEquals("stazione", result.newWords[0].word)

        // Segurança: "inventato" NÃO estava nos candidatos enviados, deve ser filtrado fora
        assertEquals(1, result.verdicts.size)
        assertEquals("andare", result.verdicts[0].lemma)
        assertTrue(result.verdicts[0].correct)

        assertNotNull(result.grammarTip)
        assertEquals(GrammarRule.PREPOSIZIONI_ARTICOLATE, result.grammarTip?.rule)
        assertEquals("vado alla stazione", result.grammarTip?.correction)

        assertEquals("O estudante mencionou que vai viajar.", result.rollingSummary)
    }

    @Test
    fun testParseAlternativeJsonKeysFromScreenshot() {
        // Exatamente o payload gerado pela LLM no print do usuário
        val raw = """
            {
              "italianResponse": "Ciao! Benvenuto! Come stai?",
              "newWords": [
                {
                  "word": "Ciao",
                  "translation": "Olá"
                },
                {
                  "word": "Benvenuto",
                  "translation": "Bem-vindo"
                },
                {
                  "word": "Come stai?",
                  "translation": "Como você está?"
                }
              ],
              "wordUseCheck": [],
              "grammarTip": null,
              "currentTopic": "Chat geral de prática de conversação em italiano."
            }
        """.trimIndent()

        val result = TutorTurnParser.parse(raw, listOf("ciao"))

        // O texto da conversa NÃO pode conter chaves ou formatação JSON
        assertEquals("Ciao! Benvenuto! Come stai?", result.replyText)
        assertFalse(result.replyText.contains("{"))
        assertFalse(result.replyText.contains("}"))
        assertFalse(result.replyText.contains("\"italianResponse\""))

        // Novas palavras e traduções capturadas com sucesso
        assertEquals(3, result.newWords.size)
        assertEquals("Ciao", result.newWords[0].word)
        assertEquals("Olá", result.newWords[0].translationPt)
        assertEquals("Benvenuto", result.newWords[1].word)
        assertEquals("Bem-vindo", result.newWords[1].translationPt)

        // Resumo extraído de currentTopic
        assertEquals("Chat geral de prática de conversação em italiano.", result.rollingSummary)
    }

    @Test
    fun testParseMalformedJsonFallsBackGracefully() {
        val raw = "Questa è una semplice resposta testuale senza JSON."
        val result = TutorTurnParser.parse(raw, listOf("andare"))

        assertEquals("Questa è una semplice resposta testuale senza JSON.", result.replyText)
        assertTrue(result.newWords.isEmpty())
        assertTrue(result.verdicts.isEmpty())
        assertNull(result.grammarTip)
        assertNull(result.rollingSummary)
    }

    @Test
    fun testParseCorruptedJsonNeverLeaksJsonSyntax() {
        // Exemplo onde o JSON está corrompido, mas tem uma chave de resposta
        val raw = """{"italianResponse": "Buongiorno a tutti!", "broken": """
        val result = TutorTurnParser.parse(raw, emptyList())

        assertEquals("Buongiorno a tutti!", result.replyText)
        assertFalse(result.replyText.contains("{"))
    }

    @Test
    fun testParseEmptyInputProvidesDefaultPrompt() {
        val result = TutorTurnParser.parse("", emptyList())
        assertEquals("", result.replyText)
        assertTrue(result.newWords.isEmpty())
        assertTrue(result.verdicts.isEmpty())
    }

    @Test
    fun testExtractStreamingReplyIncompleteJson() {
        val partial1 = """{"reply": "Ciao! Come """
        assertEquals("Ciao! Come ", TutorTurnParser.extractStreamingReply(partial1))

        val partial2 = """{"reply": "Ciao! Come stai? Oggi andiamo", "newWords": ["""
        assertEquals("Ciao! Come stai? Oggi andiamo", TutorTurnParser.extractStreamingReply(partial2))
    }

    @Test
    fun testExtractStreamingReplyAlternativeKeys() {
        val partial = """
            ```json
            {
              "italianResponse": "Molto piacere! Di dove sei?
        """.trimIndent()
        assertEquals("Molto piacere! Di dove sei?", TutorTurnParser.extractStreamingReply(partial).trim())
    }

    @Test
    fun testExtractStreamingReplyPlainText() {
        val plain = "Ciao! Io sono il tuo tutor di italiano."
        assertEquals(plain, TutorTurnParser.extractStreamingReply(plain))
    }

    @Test
    fun testExtractStreamingReplyWaitingForKey() {
        val opening = "{\n  \"summary\": \"in progress\",\n  "
        assertEquals("", TutorTurnParser.extractStreamingReply(opening))
    }
}
