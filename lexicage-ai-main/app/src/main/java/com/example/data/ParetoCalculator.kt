package com.example.data

import com.example.model.LemmaItem
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

data class ParetoToken(
    val lemma: String,
    val occurrences: Int,
    val textFrequencyPercent: Double,
    val cumulativePercent: Double,
    val isParetoEssential: Boolean
)

data class ParetoAnalysisResult(
    val totalTokens: Int,
    val uniqueLemmasCount: Int,
    val paretoTop20Count: Int,
    val coverage80Count: Int,
    val paretoCoveragePercent: Double,
    val lemmas: List<ParetoToken>,
    val paretoHighlightLemmas: List<String>
) {
    companion object {
        val Empty = ParetoAnalysisResult(
            totalTokens = 0,
            uniqueLemmasCount = 0,
            paretoTop20Count = 0,
            coverage80Count = 0,
            paretoCoveragePercent = 0.0,
            lemmas = emptyList(),
            paretoHighlightLemmas = emptyList()
        )
    }
}

object ParetoCalculator {

    /**
     * Calculates the Pareto (80/20) vocabulary coverage for a given text,
     * cross-referencing words with known lemmas/variations to highlight the
     * vital 20% most frequent words that account for the core of the user's writing.
     */
    fun calculate(text: String, knownLemmas: List<LemmaItem> = emptyList()): ParetoAnalysisResult {
        if (text.isBlank()) return ParetoAnalysisResult.Empty

        // Normalize text and split into words
        val clean = text.lowercase(Locale.ROOT)
            .replace(Regex("""[.,/#!${'$'}%^&*;:{}=\-_`~()?"'«»“”\n\r\t]"""), " ")
        val rawTokens = clean.split(Regex("""\s+""")).filter { it.length >= 2 }

        if (rawTokens.isEmpty()) return ParetoAnalysisResult.Empty

        // Map variations and forms to base lemmas
        val formToLemmaMap = mutableMapOf<String, String>()
        for (item in knownLemmas) {
            val base = item.lemma.lowercase(Locale.ROOT)
            formToLemmaMap[base] = base
            for (v in item.variations) {
                formToLemmaMap[v.form.lowercase(Locale.ROOT)] = base
            }
        }

        // Count occurrences per lemma
        val occurrencesMap = mutableMapOf<String, Int>()
        for (token in rawTokens) {
            val lemma = formToLemmaMap[token] ?: token
            occurrencesMap[lemma] = (occurrencesMap[lemma] ?: 0) + 1
        }

        val totalTokens = rawTokens.size
        val uniqueLemmasCount = occurrencesMap.size

        // Sort descending by occurrence count
        val sortedEntries = occurrencesMap.entries.sortedByDescending { it.value }

        // Top 20% threshold of unique lemmas
        val top20Count = ceil(uniqueLemmasCount * 0.20).toInt().coerceAtLeast(1)

        var runningCumulative = 0
        var countFor80 = 0
        val tokensList = mutableListOf<ParetoToken>()
        val paretoHighlights = mutableListOf<String>()

        for (index in sortedEntries.indices) {
            val entry = sortedEntries[index]
            val lemmaKey = entry.key
            val occurrences = entry.value
            runningCumulative += occurrences

            val freqPercent = (occurrences.toDouble() / totalTokens * 1000.0).roundToInt() / 10.0
            val cumPercent = (runningCumulative.toDouble() / totalTokens * 1000.0).roundToInt() / 10.0

            val isTop20 = index < top20Count
            val isUnder80 = cumPercent <= 80.0 || (tokensList.isEmpty() || tokensList.last().cumulativePercent < 80.0)

            val isEssential = isTop20 || isUnder80
            if (isEssential) {
                paretoHighlights.add(lemmaKey)
            }
            if (isUnder80) {
                countFor80++
            }

            tokensList.add(
                ParetoToken(
                    lemma = lemmaKey,
                    occurrences = occurrences,
                    textFrequencyPercent = freqPercent,
                    cumulativePercent = cumPercent,
                    isParetoEssential = isEssential
                )
            )
        }

        // Calculate actual coverage achieved by the top 20% of lemas
        val top20Tokens = tokensList.take(top20Count)
        val coverageOfTop20 = if (top20Tokens.isNotEmpty()) top20Tokens.last().cumulativePercent else 0.0

        return ParetoAnalysisResult(
            totalTokens = totalTokens,
            uniqueLemmasCount = uniqueLemmasCount,
            paretoTop20Count = top20Count,
            coverage80Count = countFor80.coerceAtLeast(1),
            paretoCoveragePercent = coverageOfTop20,
            lemmas = tokensList,
            paretoHighlightLemmas = paretoHighlights
        )
    }
}
