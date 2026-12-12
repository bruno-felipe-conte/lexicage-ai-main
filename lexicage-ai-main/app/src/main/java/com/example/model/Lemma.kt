package com.example.model

import androidx.compose.runtime.Immutable

enum class Tier {
    ESSENTIAL,
    NICHE
}

/**
 * Escala canônica unificada de retenção (0..3) derivada de reps e stability do FSRS-4.5 (ADR-0008).
 */
enum class RetentionLevel(val code: Int, val labelPt: String) {
    NEW(0, "Nova"),
    LEARNING(1, "Em Revisão"),
    CONSOLIDATED(2, "Consolidada"),
    MASTERED(3, "Dominada");

    companion object {
        fun fromCode(code: Int): RetentionLevel = when {
            code <= 0 -> NEW
            code == 1 -> LEARNING
            code == 2 -> CONSOLIDATED
            else -> MASTERED
        }
    }
}

@Immutable
data class VariationItem(
    val form: String,
    val count: Int
)

@Immutable
data class LemmaItem(
    val id: String,
    val lemma: String,
    val pos: String, // e.g. "Verbo", "Sostantivo", "Aggettivo", "Espressione"
    val translation: String,
    val textShare: Double, // e.g. 4.1 (%)
    val globalUtility: Int, // 0 to 100 Zipf-derived score
    val priorityScore: Double, // (textShareNormalized * 0.4) + (globalUtility * 0.6)
    val tier: Tier,
    val retentionState: Int, // 0 = Nova, 1 = Em Revisão, 2 = Consolidada, 3 = Dominada
    val variations: List<VariationItem>,
    val exampleSentence: String,
    val clozeSentence: String = "",
    val isFavorite: Boolean = false,
    val isDifficult: Boolean = false,
    val dueAt: Long = System.currentTimeMillis() + 12L * 3600_000L,
    val intervalDays: Int = 1,
    val repetitions: Int = 0,
    val stability: Double = 0.0,
    val difficulty: Double = 5.0,
    val lastReviewAt: Long = 0L,
    val lapses: Int = 0,
    val language: String = "",
    val clarityTier: Int = computeClarityTier(retentionState),
    val cefrRoom: String = computeCefrRoom(globalUtility),
    val practiceUses: Int = 0,
    val lastPracticedAt: Long = 0L,
    val isSuspended: Boolean = false,
    val buriedUntilEpochDay: Long = 0L,
    val isIgnored: Boolean = false,
    /** PL4a: documento de origem (deck "Desta conversa" nos Flashcards). */
    val documentoId: String = "",
    val mnemonicText: String = "",
    val sourceOrigin: String = "DOCUMENT"
) {
    val totalOccurrences: Int
        get() = variations.sumOf { it.count }.coerceAtLeast(1)

    val formsCount: Int
        get() = variations.size

    val retentionLevel: RetentionLevel
        get() = RetentionLevel.fromCode(retentionState)

    companion object {
        fun computeClarityTier(retentionState: Int): Int = when {
            retentionState <= 0 -> 1
            retentionState == 1 -> 2
            retentionState == 2 -> 3
            else -> 4
        }

        fun computeCefrRoom(globalUtility: Int): String = when {
            globalUtility >= 85 -> "A1"
            globalUtility >= 70 -> "A2"
            globalUtility >= 50 -> "B1"
            globalUtility >= 30 -> "B2"
            else -> "C1"
        }
    }
}
