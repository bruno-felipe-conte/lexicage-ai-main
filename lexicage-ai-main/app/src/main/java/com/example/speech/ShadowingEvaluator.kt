package com.example.speech

import androidx.compose.runtime.Immutable
import java.text.Normalizer
import kotlin.math.max
import kotlin.math.roundToInt

@Immutable
enum class ShadowingWordStatus {
    MATCH,
    SUBSTITUTION,
    MISSING
}

@Immutable
data class ShadowingWordToken(
    val displayWord: String,
    val spokenWord: String?,
    val status: ShadowingWordStatus
)

@Immutable
data class ShadowingEvaluation(
    val referenceText: String,
    val spokenText: String,
    val score: Int,
    val wer: Double,
    val wordTokens: List<ShadowingWordToken>
)

/**
 * Avaliador de shadowing baseado em alinhamento DP palavra a palavra e WER normalizado (D1 / RF-154).
 * Funciona de forma agnóstica de idioma a partir da normalização Unicode NFD.
 */
object ShadowingEvaluator {

    private data class WordPair(val display: String, val normalized: String)

    fun normalizeWord(raw: String): String {
        val decomposed = Normalizer.normalize(raw.lowercase().trim(), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^\\p{L}\\p{Nd}]"), "")
    }

    private fun isNoSpaceScriptChar(ch: Char): Boolean {
        val code = ch.code
        return code in 0x3040..0x30FF ||
            code in 0x4E00..0x9FFF ||
            code in 0x3400..0x4DBF ||
            code in 0x0E00..0x0E7F
    }

    private fun tokenizeDisplay(text: String): List<WordPair> {
        val result = mutableListOf<WordPair>()
        for (rawToken in text.trim().split(Regex("\\s+"))) {
            if (rawToken.isBlank()) continue
            if (rawToken.any { isNoSpaceScriptChar(it) }) {
                val latinBuf = StringBuilder()
                for (ch in rawToken) {
                    if (isNoSpaceScriptChar(ch)) {
                        if (latinBuf.isNotEmpty()) {
                            val token = latinBuf.toString()
                            val norm = normalizeWord(token)
                            if (norm.isNotBlank()) result.add(WordPair(display = token, normalized = norm))
                            latinBuf.clear()
                        }
                        val normChar = normalizeWord(ch.toString())
                        if (normChar.isNotBlank()) {
                            result.add(WordPair(display = ch.toString(), normalized = normChar))
                        }
                    } else {
                        latinBuf.append(ch)
                    }
                }
                if (latinBuf.isNotEmpty()) {
                    val token = latinBuf.toString()
                    val norm = normalizeWord(token)
                    if (norm.isNotBlank()) result.add(WordPair(display = token, normalized = norm))
                }
            } else {
                val norm = normalizeWord(rawToken)
                if (norm.isNotBlank()) {
                    result.add(WordPair(display = rawToken, normalized = norm))
                }
            }
        }
        return result
    }

    fun evaluate(referenceText: String, spokenText: String): ShadowingEvaluation {
        val refWords = tokenizeDisplay(referenceText)
        val hypWords = tokenizeDisplay(spokenText)

        if (refWords.isEmpty()) {
            return ShadowingEvaluation(
                referenceText = referenceText,
                spokenText = spokenText,
                score = if (hypWords.isEmpty()) 100 else 0,
                wer = 0.0,
                wordTokens = emptyList()
            )
        }

        if (hypWords.isEmpty()) {
            return ShadowingEvaluation(
                referenceText = referenceText,
                spokenText = spokenText,
                score = 0,
                wer = 1.0,
                wordTokens = refWords.map {
                    ShadowingWordToken(
                        displayWord = it.display,
                        spokenWord = null,
                        status = ShadowingWordStatus.MISSING
                    )
                }
            )
        }

        val n = refWords.size
        val m = hypWords.size
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i
        for (j in 0..m) dp[0][j] = j

        for (i in 1..n) {
            for (j in 1..m) {
                val costSub = if (refWords[i - 1].normalized == hypWords[j - 1].normalized) 0 else 1
                val sub = dp[i - 1][j - 1] + costSub
                val del = dp[i - 1][j] + 1
                val ins = dp[i][j - 1] + 1
                dp[i][j] = minOf(sub, del, ins)
            }
        }

        val edits = dp[n][m]
        val wer = (edits.toDouble() / max(1, n).toDouble()).coerceAtLeast(0.0)
        val score = ((1.0 - wer.coerceIn(0.0, 1.0)) * 100.0).roundToInt().coerceIn(0, 100)

        // Backtrack para destacar palavra a palavra na referência
        val aligned = Array<ShadowingWordToken?>(n) { null }
        var i = n
        var j = m
        while (i > 0 || j > 0) {
            when {
                i > 0 && j > 0 && refWords[i - 1].normalized == hypWords[j - 1].normalized && dp[i][j] == dp[i - 1][j - 1] -> {
                    aligned[i - 1] = ShadowingWordToken(
                        displayWord = refWords[i - 1].display,
                        spokenWord = hypWords[j - 1].display,
                        status = ShadowingWordStatus.MATCH
                    )
                    i--
                    j--
                }
                i > 0 && j > 0 && dp[i][j] == dp[i - 1][j - 1] + 1 -> {
                    aligned[i - 1] = ShadowingWordToken(
                        displayWord = refWords[i - 1].display,
                        spokenWord = hypWords[j - 1].display,
                        status = ShadowingWordStatus.SUBSTITUTION
                    )
                    i--
                    j--
                }
                i > 0 && dp[i][j] == dp[i - 1][j] + 1 -> {
                    aligned[i - 1] = ShadowingWordToken(
                        displayWord = refWords[i - 1].display,
                        spokenWord = null,
                        status = ShadowingWordStatus.MISSING
                    )
                    i--
                }
                else -> {
                    // Inserção extra no falado não corresponde a token novo da referência
                    j--
                }
            }
        }

        val finalTokens = aligned.mapIndexed { idx, token ->
            token ?: ShadowingWordToken(refWords[idx].display, null, ShadowingWordStatus.MISSING)
        }

        return ShadowingEvaluation(
            referenceText = referenceText,
            spokenText = spokenText,
            score = score,
            wer = wer,
            wordTokens = finalTokens
        )
    }
}
