package com.example.speech

import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * PhoneticMatchResult
 * Detailed outcome of phonetic & orthographic similarity evaluation between user speech and target text.
 */
data class PhoneticMatchResult(
    val score: Int, // 0..100
    val rawSpokenText: String,
    val referenceText: String,
    val phoneticReferenceIpa: String,
    val feedback: String,
    val isPerfect: Boolean = score >= 90,
    val isAcceptable: Boolean = score >= 60,
    val earnedXp: Int = calculateXp(score)
) {
    companion object {
        fun calculateXp(score: Int): Int = when {
            score >= 90 -> 50
            score >= 75 -> 35
            score >= 60 -> 20
            score > 0 -> 10
            else -> 0
        }
    }
}

/**
 * PhoneticComparisonEngine
 * Implements phonetic normalization, double consonant gemination checks,
 * Levenshtein-Damerau edit distance, and phonetic feature scoring.
 */
object PhoneticComparisonEngine {

    /**
     * Calculates phonetic and textual similarity score between 0 and 100.
     */
    fun evaluateMatch(spokenText: String, referenceText: String, referenceIpa: String = ""): PhoneticMatchResult {
        val normSpoken = normalizePhonetic(spokenText)
        val normRef = normalizePhonetic(referenceText)

        if (normSpoken.isBlank()) {
            return PhoneticMatchResult(
                score = 0,
                rawSpokenText = spokenText,
                referenceText = referenceText,
                phoneticReferenceIpa = referenceIpa,
                feedback = "Nenhuma fala detectada. Repita a frase com clareza."
            )
        }

        if (normSpoken == normRef) {
            return PhoneticMatchResult(
                score = 100,
                rawSpokenText = spokenText,
                referenceText = referenceText,
                phoneticReferenceIpa = referenceIpa,
                feedback = "Excelente! Pronúncia impecável com cadência natural."
            )
        }

        // Levenshtein distance on normalized strings
        val distance = computeLevenshteinDistance(normSpoken, normRef)
        val maxLength = max(normSpoken.length, normRef.length)
        val textSimilarity = if (maxLength > 0) {
            ((1.0 - (distance.toDouble() / maxLength.toDouble())) * 100.0).toInt().coerceIn(0, 100)
        } else 0

        // Bonus/penalty based on phonetic consonant patterns:
        val geminateBonus = evaluateGemination(normSpoken, normRef)

        // Word tokens overlap
        val tokenOverlap = computeTokenOverlap(normSpoken, normRef)

        val finalScore = ((textSimilarity * 0.6) + (tokenOverlap * 0.3) + (geminateBonus * 0.1))
            .toInt()
            .coerceIn(0, 100)

        val feedback = when {
            finalScore >= 90 -> "Excelente! Pronúncia impecável com cadência natural."
            finalScore >= 75 -> "Muito bem! Boa articulação e entonação clara."
            finalScore >= 60 -> "Bom! Atenção à articulação de consoantes e vogais tônicas."
            finalScore >= 35 -> "Repita novamente. Concentre-se nas pausas e no ritmo."
            else -> "Pronúncia divergente. Ouça a referência e tente novamente."
        }

        return PhoneticMatchResult(
            score = finalScore,
            rawSpokenText = spokenText,
            referenceText = referenceText,
            phoneticReferenceIpa = referenceIpa,
            feedback = feedback
        )
    }

    private fun normalizePhonetic(text: String): String {
        return text.lowercase(Locale.ROOT)
            .replace(Regex("[.,/#!$%^&*;:{}=\\-_`~()?'\"]"), "")
            .replace("à", "a")
            .replace("á", "a")
            .replace("è", "e")
            .replace("é", "e")
            .replace("ì", "i")
            .replace("í", "i")
            .replace("ò", "o")
            .replace("ó", "o")
            .replace("ù", "u")
            .replace("ú", "u")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun computeTokenOverlap(spoken: String, reference: String): Int {
        val sTokens = spoken.split(" ").filter { it.isNotBlank() }.toSet()
        val rTokens = reference.split(" ").filter { it.isNotBlank() }.toSet()
        if (rTokens.isEmpty()) return 0
        val common = sTokens.intersect(rTokens).size
        return ((common.toDouble() / rTokens.size.toDouble()) * 100).toInt().coerceIn(0, 100)
    }

    private fun evaluateGemination(spoken: String, reference: String): Int {
        val geminates = listOf("tt", "ss", "ll", "rr", "pp", "cc", "bb", "ff", "gg", "mm", "nn", "zz")
        var expectedGeminates = 0
        var matchedGeminates = 0
        geminates.forEach { gem ->
            if (reference.contains(gem)) {
                expectedGeminates++
                if (spoken.contains(gem)) {
                    matchedGeminates++
                }
            }
        }
        return if (expectedGeminates > 0) {
            ((matchedGeminates.toDouble() / expectedGeminates.toDouble()) * 100).toInt()
        } else {
            100
        }
    }

    private fun computeLevenshteinDistance(s1: String, s2: String): Int {
        val costs = IntArray(s2.length + 1) { it }
        for (i in 1..s1.length) {
            costs[0] = i
            var nw = i - 1
            for (j in 1..s2.length) {
                val cj = min(
                    1 + min(costs[j], costs[j - 1]),
                    if (s1[i - 1] == s2[j - 1]) nw else nw + 1
                )
                nw = costs[j]
                costs[j] = cj
            }
        }
        return costs[s2.length]
    }
}
