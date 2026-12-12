package com.example.chat

import com.example.data.llm.UsageEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageEvaluatorTest {

    @Test
    fun testDetectLemmaCandidatesExactAndVariations() {
        val lemmaMap = mapOf(
            "andare" to listOf("vado", "vai", "andiamo", "andato"),
            "casa" to listOf("case"),
            "mangiare" to listOf("mangio", "mangia")
        )

        val text = "Oggi vado a casa e mangio una mela."
        val detected = UsageEvaluator.detectLemmaCandidates(text, lemmaMap)

        assertTrue(detected.contains("andare"))
        assertTrue(detected.contains("casa"))
        assertTrue(detected.contains("mangiare"))
    }

    @Test
    fun testDetectLemmaCandidatesDoesNotMatchSubstrings() {
        val lemmaMap = mapOf(
            "gatto" to listOf("gatti")
        )

        // "gattofilo" ou "ricattatore" não devem ativar "gatto"
        val text = "Sono un gattofilo appassionato."
        val detected = UsageEvaluator.detectLemmaCandidates(text, lemmaMap)

        assertFalse("Substrings não devem ser confundidas com a palavra", detected.contains("gatto"))
    }

    @Test
    fun testDetectLemmaCandidatesPunctuationAndCaseInsensitive() {
        val lemmaMap = mapOf(
            "tempo" to listOf("tempi")
        )

        val text = "Che bel TEMPO, non trovi?!"
        val detected = UsageEvaluator.detectLemmaCandidates(text, lemmaMap)

        assertTrue(detected.contains("tempo"))
    }

    @Test
    fun testParrotEchoDetectionRejectsRepetition() {
        val aiMessage = "Oggi il cielo è molto sereno a Roma e fa un caldo piacevole."
        // Usuário repete quase tudo da IA
        val parrotUser = "Oggi il cielo è molto sereno a Roma e fa un caldo"

        assertTrue(UsageEvaluator.isEchoOrParrot(parrotUser, aiMessage))
    }

    @Test
    fun testParrotEchoDetectionAllowsOriginalUserResponse() {
        val aiMessage = "Oggi il cielo è molto sereno a Roma e fa un caldo piacevole."
        val originalUser = "Preferisco restare a casa a leggere un bel libro."

        assertFalse(UsageEvaluator.isEchoOrParrot(originalUser, aiMessage))
    }

    @Test
    fun testCurrentEpochDayConsistency() {
        val day1 = UsageEvaluator.currentEpochDay(1700000000000L)
        val day2 = UsageEvaluator.currentEpochDay(1700000000000L + 86_400_000L)
        assertEquals(day1 + 1, day2)
    }
}
