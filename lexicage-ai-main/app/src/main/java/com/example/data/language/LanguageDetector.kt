package com.example.data.language

import com.example.core.language.LanguageCatalog
import java.util.Locale

data class LanguageDetectionResult(
    val isoCode: String,
    val confidence: Float,
    val isLowConfidence: Boolean,
    val secondaryCode: String? = null
)

/**
 * Detector heurístico offline (< 5 ms) para identificar o idioma predominante
 * de um documento ou texto no momento da ingestão (Etapa I-03).
 * Todos os marcadores e assinaturas linguísticas residem exclusivamente no [LanguageCatalog].
 */
object LanguageDetector {

    const val LOW_CONFIDENCE_THRESHOLD = 0.70f

    private val wordRegex = Regex("[\\p{L}]+(?:['’][\\p{L}]+)*")

    fun detect(rawText: String): LanguageDetectionResult {
        if (rawText.isBlank()) {
            return LanguageDetectionResult("und", 0f, isLowConfidence = true)
        }

        val sample = rawText.take(8_000)

        // Detecção imediata para escritas sem espaço / CJK configuradas no catálogo (tailandês, japonês vs chinês)
        val thaiCount = sample.count { ch -> ch in '\u0E00'..'\u0E7F' }
        val kanaCount = sample.count { ch ->
            ch in '\u3040'..'\u309F' || ch in '\u30A0'..'\u30FF' || ch in '\uFF65'..'\uFF9F'
        }
        val cjkCount = sample.count { ch -> ch in '\u4E00'..'\u9FFF' }
        val nonWsChars = sample.count { !it.isWhitespace() }.coerceAtLeast(1)

        if (thaiCount >= 3 || thaiCount.toFloat() / nonWsChars > 0.25f) {
            val rawConf = (0.76f + (thaiCount.coerceAtMost(24) / 100f)).coerceAtMost(0.98f)
            val conf = when {
                thaiCount < 12 -> rawConf.coerceAtMost(0.55f)
                thaiCount < 24 -> rawConf.coerceAtMost(0.65f)
                else -> rawConf
            }
            return LanguageDetectionResult(
                isoCode = LanguageCatalog.thaiIsoCode,
                confidence = conf,
                isLowConfidence = conf < LOW_CONFIDENCE_THRESHOLD
            )
        }

        if (kanaCount >= 3 || (kanaCount > 0 && (kanaCount + cjkCount).toFloat() / nonWsChars > 0.25f)) {
            val jaSize = kanaCount + cjkCount
            val rawConf = (0.72f + (kanaCount.coerceAtMost(20) / 80f)).coerceAtMost(0.98f)
            val conf = when {
                jaSize < 12 -> rawConf.coerceAtMost(0.55f)
                jaSize < 24 -> rawConf.coerceAtMost(0.65f)
                else -> rawConf
            }
            return LanguageDetectionResult(
                isoCode = LanguageCatalog.japaneseIsoCode,
                confidence = conf,
                isLowConfidence = conf < LOW_CONFIDENCE_THRESHOLD
            )
        }

        if (cjkCount >= 3 && cjkCount.toFloat() / nonWsChars > 0.25f) {
            val rawConf = (0.74f + (cjkCount.coerceAtMost(24) / 100f)).coerceAtMost(0.98f)
            val conf = when {
                cjkCount < 10 -> rawConf.coerceAtMost(0.55f)
                cjkCount < 20 -> rawConf.coerceAtMost(0.65f)
                else -> rawConf
            }
            return LanguageDetectionResult(
                isoCode = LanguageCatalog.chineseIsoCode,
                confidence = conf,
                isLowConfidence = conf < LOW_CONFIDENCE_THRESHOLD
            )
        }

        val tokens = wordRegex.findAll(sample.lowercase(Locale.ROOT)).map { it.value }.toList()
        if (tokens.isEmpty()) {
            return LanguageDetectionResult("und", 0f, isLowConfidence = true)
        }

        val entries = LanguageCatalog.allStudyLanguages.filter { !it.isNoSpaceScript }
        val scores = linkedMapOf<String, Float>().apply {
            for (entry in entries) {
                put(entry.isoCode, 0f)
            }
        }

        for (entry in entries) {
            var score = LanguageCatalog.scoreOrthographyAndMorphology(entry.isoCode, sample, tokens)
            for (token in tokens) {
                if (token in entry.detectionStrongMarkers) {
                    score += 2.7f
                } else if (token in entry.detectionMarkers) {
                    score += 1.5f
                }
            }
            scores[entry.isoCode] = (scores[entry.isoCode] ?: 0f) + score
        }

        val ranked = scores.entries.sortedByDescending { it.value }
        val top = ranked.firstOrNull() ?: return LanguageDetectionResult("und", 0.25f, isLowConfidence = true)
        val second = ranked.getOrNull(1)
        val totalScore = scores.values.sum()

        if (top.value <= 0f || totalScore <= 0f) {
            return LanguageDetectionResult("und", 0.25f, isLowConfidence = true)
        }

        val dominance = top.value / totalScore
        val marginRatio = if (second != null) ((top.value - second.value) / top.value).coerceIn(0f, 1f) else 1f
        val isMixed = second != null && second.value >= 3f && (second.value / top.value) >= 0.45f

        var confidence = (0.45f + dominance * 0.35f + marginRatio * 0.20f).coerceIn(0.25f, 0.98f)
        if (isMixed) {
            confidence = confidence.coerceAtMost(0.68f)
        }
        confidence = when {
            tokens.size < 6 -> confidence.coerceAtMost(0.55f)
            tokens.size < 12 -> confidence.coerceAtMost(0.65f)
            else -> confidence
        }

        return LanguageDetectionResult(
            isoCode = top.key,
            confidence = confidence,
            isLowConfidence = confidence < LOW_CONFIDENCE_THRESHOLD,
            secondaryCode = if (isMixed) second?.key else null
        )
    }
}

