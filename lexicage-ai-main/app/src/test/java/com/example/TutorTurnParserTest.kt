package com.example

import com.example.data.llm.TutorTurnParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TutorTurnParserTest {

    @Test
    fun extractStreamingReply_decodesUnicodeEscapesAndHandlesIncompleteTail() {
        // 1. \u00e8 completo -> è
        val chunkComplete = """{"reply": "Oggi \u00e8 una bella giornata"""
        assertEquals("Oggi è una bella giornata", TutorTurnParser.extractStreamingReply(chunkComplete))

        // 2. \u00 incompleto no fim do chunk -> para antes do escape incompleto sem exibir \u00 cru
        val chunkIncomplete = """{"reply": "Citt\u00"""
        assertEquals("Citt", TutorTurnParser.extractStreamingReply(chunkIncomplete))
    }

    @Test
    fun parse_truncatedJsonWithEscapedQuotes_recoversReplyWithoutGenericFallback() {
        val truncatedWithQuotes = """{"reply": "Hai detto \"ciao\" molto bene, continuiamo"""
        val result = TutorTurnParser.parse(truncatedWithQuotes, emptyList(), "Ciao")
        assertFalse(result.parseFailed)
        assertEquals("Hai detto \"ciao\" molto bene, continuiamo", result.replyText)
    }

    @Test
    fun parse_emptyReplyOrUnrecoverableJson_setsParseFailedWithoutGenericItalianPhrase() {
        // Modelo mandou só correção sem reply
        val onlyCorrection = """{"needs_correction": true, "corrected_text": "Io sono"}"""
        val res1 = TutorTurnParser.parse(onlyCorrection, emptyList(), "Io è")
        assertTrue(res1.parseFailed)
        assertEquals("", res1.replyText)

        // JSON truncado antes da chave reply
        val brokenJson = """{"needs_correc"""
        val res2 = TutorTurnParser.parse(brokenJson, emptyList(), "Ciao")
        assertTrue(res2.parseFailed)
        assertEquals("", res2.replyText)
    }

    @Test
    fun parse_codeFencesThinkBlocksAndNestedMessageObject() {
        val raw = """
            <think>Analisando turno do aluno...</think>
            ```json
            {
              "message": {
                "reply": "Buonasera! Come posso aiutarti?"
              },
              "reply_translation": "Boa noite! Como posso te ajudar?"
            }
            ```
        """.trimIndent()
        val result = TutorTurnParser.parse(raw, emptyList(), "Buonasera")
        assertFalse(result.parseFailed)
        assertEquals("Buonasera! Come posso aiutarti?", result.replyText)
        assertEquals("Boa noite! Como posso te ajudar?", result.replyTranslation)
    }

    @Test
    fun parse_curlyApostropheAndTypographicQuotes_doNotTriggerFalseCorrection() {
        val userInput = "Anch'io ho letto \"L'amica geniale\"..."
        val llmCorrected = "Anch’io ho letto “L’amica geniale”… –"
        val json = """
            {
              "reply": "Ottima scelta!",
              "needs_correction": true,
              "corrected_text": "$llmCorrected"
            }
        """.trimIndent()
        val result = TutorTurnParser.parse(json, emptyList(), userInput)
        assertFalse(result.needsCorrection)
        assertEquals("", result.correctedText)
    }

    @Test
    fun parse_verdictWithoutCorrectKeyAndGlossWithoutTranslation_areIgnored() {
        val json = """
            {
              "reply": "Parliamo del crepuscolo.",
              "new_words": [
                {"word": "crepuscolo", "translation_pt": ""},
                {"word": "tramonto", "translation_pt": "pôr do sol"}
              ],
              "verdicts": [
                {"lemma": "casa"},
                {"lemma": "andare", "correct": true}
              ]
            }
        """.trimIndent()
        val result = TutorTurnParser.parse(json, listOf("casa", "andare"), "Vado a casa")
        // Descarta 'crepuscolo' sem tradução (não insere 'novo termo')
        assertEquals(1, result.newWords.size)
        assertEquals("tramonto", result.newWords[0].word)
        assertEquals("pôr do sol", result.newWords[0].translationPt)

        // Ignora veredito de 'casa' sem chave booleana 'correct'/'isCorrect'
        assertEquals(1, result.verdicts.size)
        assertEquals("andare", result.verdicts[0].lemma)
        assertTrue(result.verdicts[0].correct)
    }
}
