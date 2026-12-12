package com.example

import com.example.data.AppLanguage
import com.example.model.LemmaItem
import com.example.model.Tier
import com.example.ui.DailyJourneyRecommender
import com.example.ui.JourneyActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testes da Etapa 16 (ADR 0015 / Onda UX-1):
 * - Motor puro DailyJourneyRecommender (CAPTURE_FIRST_TEXT, REVIEW_DUE, PRACTICE_IN_CHAT).
 * - Suporte i18n PT e IT + preservação do documento ativo para retomada.
 */
class DailyJourneyRecommenderE16Test {

    private fun sampleLemma(
        id: String,
        lemma: String,
        retentionState: Int,
        priorityScore: Double = 10.0
    ): LemmaItem = LemmaItem(
        id = id,
        lemma = lemma,
        pos = "NOUN",
        translation = lemma,
        textShare = 1.0,
        globalUtility = 50,
        priorityScore = priorityScore,
        tier = Tier.ESSENTIAL,
        variations = emptyList(),
        exampleSentence = "Frase con $lemma.",
        retentionState = retentionState
    )

    @Test
    fun `retorna CAPTURE_FIRST_TEXT quando nao ha lemas`() {
        val rec = DailyJourneyRecommender.recommend(
            lemmas = emptyList(),
            dailySlots = emptyList(),
            learnedWordsCount = 0,
            activeDocumentName = "",
            language = AppLanguage.PT
        )

        assertEquals(JourneyActionType.CAPTURE_FIRST_TEXT, rec.actionType)
        assertEquals(1, rec.estimatedMinutes)
        assertNull(rec.targetWord)
        assertNull(rec.resumeDocumentName)
        assertTrue(rec.primaryCtaLabel.contains("Colar", ignoreCase = true))
    }

    @Test
    fun `retorna REVIEW_DUE quando ha dailySlots pendentes`() {
        val l1 = sampleLemma("1", "giornata", retentionState = 1)
        val l2 = sampleLemma("2", "raggiungere", retentionState = 0)
        val rec = DailyJourneyRecommender.recommend(
            lemmas = listOf(l1, l2),
            dailySlots = listOf(l1, l2),
            learnedWordsCount = 4,
            activeDocumentName = "Il Gattopardo",
            language = AppLanguage.PT
        )

        assertEquals(JourneyActionType.REVIEW_DUE, rec.actionType)
        assertEquals("giornata", rec.targetWord)
        assertEquals("Il Gattopardo", rec.resumeDocumentName)
        assertEquals(4, rec.masteredCount)
        assertTrue(rec.title.contains("2"))
    }

    @Test
    fun `retorna PRACTICE_IN_CHAT quando revisoes do dia estao concluidas em pt-BR`() {
        val masteredDaily = sampleLemma("1", "casa", retentionState = 3, priorityScore = 5.0)
        val learning = sampleLemma("2", "pensiero", retentionState = 2, priorityScore = 95.0)
        val rec = DailyJourneyRecommender.recommend(
            lemmas = listOf(masteredDaily, learning),
            dailySlots = listOf(masteredDaily),
            learnedWordsCount = 1,
            activeDocumentName = "Capitolo 1",
            language = AppLanguage.PT
        )

        assertEquals(JourneyActionType.PRACTICE_IN_CHAT, rec.actionType)
        assertEquals("pensiero", rec.targetWord)
        assertEquals(3, rec.estimatedMinutes)
        assertTrue(rec.title.contains("pensiero"))
        assertTrue(rec.primaryCtaLabel.contains("Tutor", ignoreCase = true))
    }
}
