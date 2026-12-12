package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.example.model.FSRSCard
import com.example.model.FSRSRating

class FSRSUnitTest {
    @Test
    fun initStability_returns_value_within_bounds() {
        for (rating in 1..4) {
            val stability = FSRS.initStability(rating)
            assertTrue(
                "Stability $stability out of bounds for rating $rating",
                stability >= FSRS.MIN_STABILITY && stability <= FSRS.MAX_STABILITY
            )
        }
    }

    @Test
    fun nextInterval_respects_min_and_max() {
        val veryLow = FSRS.nextInterval(0.0)
        assertEquals(FSRS.MIN_INTERVAL, veryLow)
        val veryHigh = FSRS.nextInterval(FSRS.MAX_STABILITY * 10)
        assertTrue(veryHigh in FSRS.MIN_INTERVAL..FSRS.MAX_INTERVAL)
    }

    @Test
    fun review_good_increases_stability_and_reps() {
        val card = FSRSCard(
            id = "c1",
            lemma = "andare",
            translation = "ir",
            pos = "verbo",
            ipa = "/anˈda.re/",
            exampleSentence = "Dobbiamo andare.",
            exampleTranslation = "Devemos ir.",
            culturalNote = "Frequente",
            stability = 2.0,
            difficulty = 5.0,
            reps = 0
        )

        val updated = FSRS.review(card, FSRSRating.GOOD)
        assertEquals(1, updated.reps)
        assertTrue(updated.stability > 0.0)
        assertTrue(updated.nextReview > System.currentTimeMillis() - 1000)
    }
}
