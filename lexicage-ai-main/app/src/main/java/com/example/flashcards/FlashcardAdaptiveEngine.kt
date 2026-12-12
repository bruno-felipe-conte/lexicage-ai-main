package com.example.flashcards

import androidx.compose.runtime.Immutable
import com.example.data.local.FlashcardReviewLog
import com.example.model.FSRSCard
import com.example.model.FSRSRating
import com.example.model.FSRSStudyMode
import java.text.Normalizer
import java.util.TimeZone
import kotlin.math.abs

enum class SpellingVerdict {
    EXACT,
    ALMOST,
    WRONG
}

@Immutable
data class SpellingEvaluation(
    val verdict: SpellingVerdict,
    val suggestedRating: FSRSRating,
    val badgeText: String
)

@Immutable
data class FlashcardStatistics(
    val heatmapByDay: Map<Long, Int>,
    val forecastNext7Days: List<Int>,
    val newCount: Int,
    val learningCount: Int,
    val reviewCount: Int,
    val realRetention: Double,
    val desiredRetention: Double,
    val currentStreakDays: Int,
    val totalReviews: Int
)

/**
 * Motor puro de regras adaptativas, ortografia e estatísticas FSRS (Parte C / C2–C7).
 */
object FlashcardAdaptiveEngine {
    const val STABILITY_BAND_LOW_DAYS: Double = 3.0
    const val STABILITY_BAND_HIGH_DAYS: Double = 14.0
    const val LEECH_LAPSE_THRESHOLD: Int = 8

    fun isLeech(lapses: Int): Boolean = lapses >= LEECH_LAPSE_THRESHOLD

    fun epochDay(nowMillis: Long = System.currentTimeMillis()): Long {
        val offsetMs = TimeZone.getDefault().getOffset(nowMillis).toLong()
        return Math.floorDiv(nowMillis + offsetMs, 86_400_000L)
    }

    /**
     * Modo Misto adaptativo (C3) guiado pela estabilidade S do card:
     * - S < 3d -> NORMAL
     * - 3d <= S <= 14d -> CONTEXT ou LISTENING
     * - S > 14d -> SPELLING ou REVERSE
     */
    fun resolveAdaptiveMode(
        card: FSRSCard,
        dayEpoch: Long = epochDay()
    ): FSRSStudyMode {
        val parity = abs((card.id.hashCode().toLong() + dayEpoch)) % 2L == 0L
        return when {
            card.stability < STABILITY_BAND_LOW_DAYS -> FSRSStudyMode.NORMAL
            card.stability <= STABILITY_BAND_HIGH_DAYS -> if (parity) FSRSStudyMode.CONTEXT else FSRSStudyMode.LISTENING
            else -> if (parity) FSRSStudyMode.SPELLING else FSRSStudyMode.REVERSE
        }
    }

    /**
     * Filtra cards ativos respeitando:
     * - exclusão de suspensos, ignorados ("já sei") e enterrados hoje (`buriedUntilEpochDay >= todayEpochDay`)
     * - bury siblings: o mesmo lema não reaparece no mesmo dia se já tiver sido revisado hoje
     * - limites diários configuráveis (`newRemaining` e `reviewsRemaining`)
     */
    fun filterActiveStudyQueue(
        cards: List<FSRSCard>,
        reviewedLemmasToday: Set<String>,
        todayEpochDay: Long = epochDay(),
        newRemaining: Int = Int.MAX_VALUE,
        reviewsRemaining: Int = Int.MAX_VALUE
    ): List<FSRSCard> {
        val reviewedLower = reviewedLemmasToday.map { it.trim().lowercase() }.toSet()
        val seenLemmasInQueue = mutableSetOf<String>()
        var newUsed = 0
        var reviewsUsed = 0
        val out = mutableListOf<FSRSCard>()

        for (card in cards) {
            if (card.isSuspended || card.isIgnored || card.buriedUntilEpochDay >= todayEpochDay) {
                continue
            }
            val lemmaKey = card.lemma.trim().lowercase()
            if (lemmaKey in reviewedLower || !seenLemmasInQueue.add(lemmaKey)) {
                continue
            }
            val isNew = card.reps <= 0
            if (isNew) {
                if (newUsed >= newRemaining) continue
                newUsed++
            } else {
                if (reviewsUsed >= reviewsRemaining) continue
                reviewsUsed++
            }
            out.add(card)
        }
        return out
    }

    /**
     * Avalia tentativa digitada em Ortografia (C4):
     * - normaliza acentos e caixa
     * - exato -> Bom
     * - distância <= 1 ou erro só de acento/caixa exata sem diacrítico -> "Quase" (sugere Difícil)
     * - errado -> Repetir
     */
    fun evaluateSpellingAttempt(expected: String, input: String): SpellingEvaluation {
        val rawExpected = expected.trim()
        val rawInput = input.trim()
        if (rawInput.isBlank()) {
            return SpellingEvaluation(SpellingVerdict.WRONG, FSRSRating.AGAIN, "Repetir")
        }
        val normExpected = stripAccentsAndLower(rawExpected)
        val normInput = stripAccentsAndLower(rawInput)
        return when {
            rawExpected.equals(rawInput, ignoreCase = true) -> {
                SpellingEvaluation(SpellingVerdict.EXACT, FSRSRating.GOOD, "Exato")
            }
            normExpected == normInput || levenshteinDistance(normExpected, normInput) <= 1 -> {
                SpellingEvaluation(SpellingVerdict.ALMOST, FSRSRating.HARD, "Quase")
            }
            else -> {
                SpellingEvaluation(SpellingVerdict.WRONG, FSRSRating.AGAIN, "Errado")
            }
        }
    }

    fun suggestedRatingForTimeoutOrError(): FSRSRating = FSRSRating.AGAIN

    fun stripAccentsAndLower(text: String): String {
        val decomposed = Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase()
            .replace(Regex("\\s+"), " ")
    }

    internal fun levenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = minOf(
                    curr[j] + 1,
                    prev[j + 1] + 1,
                    prev[j] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}

object FlashcardStatsCalculator {
    fun compute(
        cards: List<FSRSCard>,
        logs: List<FlashcardReviewLog>,
        desiredRetention: Double = FSRS.TARGET_R,
        nowMillis: Long = System.currentTimeMillis()
    ): FlashcardStatistics {
        val today = FlashcardAdaptiveEngine.epochDay(nowMillis)
        val activeCards = cards.filter { !it.isSuspended && !it.isIgnored }
        val newCount = activeCards.count { it.reps <= 0 }
        val learningCount = activeCards.count { it.reps > 0 && it.stability < FlashcardAdaptiveEngine.STABILITY_BAND_LOW_DAYS }
        val reviewCount = activeCards.count { it.reps > 0 && it.stability >= FlashcardAdaptiveEngine.STABILITY_BAND_LOW_DAYS }

        val heatmap = LinkedHashMap<Long, Int>()
        for (offset in 27 downTo 0) {
            heatmap[today - offset] = 0
        }
        for (log in logs) {
            if (log.epochDay in (today - 27)..today) {
                heatmap[log.epochDay] = (heatmap[log.epochDay] ?: 0) + 1
            }
        }

        val forecast = MutableList(7) { 0 }
        for (card in activeCards) {
            val dueDay = FlashcardAdaptiveEngine.epochDay(card.nextReview)
            val delta = (dueDay - today).toInt()
            if (delta <= 0) {
                forecast[0] = forecast[0] + 1
            } else if (delta in 1..6) {
                forecast[delta] = forecast[delta] + 1
            }
        }

        val totalReviews = logs.size
        val passedReviews = logs.count { it.rating >= FSRSRating.HARD.value }
        val realRetention = if (totalReviews > 0) passedReviews.toDouble() / totalReviews else desiredRetention

        val activeDays = logs.map { it.epochDay }.toSet()
        var streak = 0
        var cursor = if (today in activeDays) today else today - 1
        while (cursor in activeDays) {
            streak++
            cursor--
        }

        return FlashcardStatistics(
            heatmapByDay = heatmap,
            forecastNext7Days = forecast,
            newCount = newCount,
            learningCount = learningCount,
            reviewCount = reviewCount,
            realRetention = realRetention,
            desiredRetention = desiredRetention.coerceIn(0.85, 0.95),
            currentStreakDays = streak,
            totalReviews = totalReviews
        )
    }
}
