package com.example.core.language

import androidx.compose.runtime.Immutable
import java.util.Locale

/**
 * Estimativa fonética determinística e offline adaptada para falantes de Português do Brasil (E60 / RF-206, RF-209).
 */
@Immutable
data class PtBrPronunciationEstimate(
    val syllabicPtBr: String,
    val articulationTipPtBr: String
)

object PtBrPhoneticFallback {

    private const val MAX_OUTPUT_LEN = 120

    private val EDGE_PUNCTUATION = Regex("""^[^\p{L}\p{N}]+|[^\p{L}\p{N}]+$""")
    private val NON_LATIN_SCRIPT = Regex("""[\p{IsHan}\p{IsHiragana}\p{IsKatakana}\p{IsHangul}\p{IsCyrillic}\p{IsArabic}\p{IsHebrew}\p{IsThai}\p{IsDevanagari}\p{IsGreek}]""")
    private val VOWEL_GROUP = Regex("""[aeiouyàáâãäèéêëìíîïòóôõöùúûü]+""")

    fun estimate(languageCode: String?, word: String): PtBrPronunciationEstimate {
        val clean = word.trim().replace(EDGE_PUNCTUATION, "").trim()
        if (clean.isBlank()) {
            return PtBrPronunciationEstimate("", "")
        }
        if (NON_LATIN_SCRIPT.containsMatchIn(clean)) {
            return PtBrPronunciationEstimate(
                syllabicPtBr = clean.take(MAX_OUTPUT_LEN),
                articulationTipPtBr = "Ouça o áudio lento (0,65x) e use 'Enriquecer com IA' para leitura fonética detalhada em PT-BR."
            )
        }

        val iso = LanguageCatalog.normalizeIsoCode(languageCode)
            ?: languageCode?.trim()?.lowercase(Locale.ROOT)?.substringBefore('-')?.substringBefore('_')
            ?: ""

        val lower = clean.lowercase(Locale.ROOT)
        val (phoneticRaw, defaultStressFromEnd, tip) = when (iso) {
            "en" -> estimateEnglish(lower)
            "it" -> estimateItalian(lower)
            "fr" -> estimateFrench(lower)
            "es" -> estimateSpanish(lower)
            "de" -> estimateGerman(lower)
            else -> Triple(lower, 1, "")
        }

        val syllabic = formatSyllabicWithStress(
            phonetic = phoneticRaw,
            originalWord = clean,
            defaultStressFromEnd = defaultStressFromEnd
        ).take(MAX_OUTPUT_LEN)

        return PtBrPronunciationEstimate(
            syllabicPtBr = syllabic,
            articulationTipPtBr = tip
        )
    }

    private fun estimateEnglish(lower: String): Triple<String, Int, String> {
        var s = lower
        val tips = mutableListOf<String>()
        if (s.contains("th")) {
            tips += "Língua levemente entre os dentes no 'th', sem encostar nos lábios."
        } else if (s.startsWith("h")) {
            tips += "H inicial soprado suave, como o 'r' de 'rato'."
        } else if (s.contains("r")) {
            tips += "Enrole levemente a ponta da língua para trás no 'r', sem tocar o céu da boca."
        }

        s = s.replace("tion", "xãn")
            .replace("sion", "jãn")
            .replace("ought", "ót")
            .replace("aught", "ót")
            .replace("ough", "óf")
            .replace("igh", "ai")
            .replace("ph", "f")
            .replace("sh", "x")
            .replace("ch", "tch")
            .replace("qu", "ku")
            .replace(Regex("""^kn"""), "n")
            .replace(Regex("""^wr"""), "r")
            .replace("wh", "u")
            .replace("th", "t")
            .replace("ee", "i")
            .replace("ea", "i")
            .replace("oo", "u")
            .replace("ai", "ei")
            .replace("ay", "ei")
            .replace("ow", "au")
            .replace("ou", "au")
            .replace("aw", "ó")
            .replace("au", "ó")
            .replace("w", "u")
            .replace(Regex("""([^aeiou])e$"""), "$1")
            .replace(Regex("""^h"""), "r")
            .replace("j", "dj")

        val stressFromEnd = if (s.length <= 4) 0 else 1
        return Triple(s, stressFromEnd, tips.firstOrNull().orEmpty())
    }

    private fun estimateItalian(lower: String): Triple<String, Int, String> {
        var s = lower
        val tip = when {
            Regex("""([bcdfglmnpqrstvz])\1""").containsMatchIn(lower) ->
                "Prolongue levemente a consoante dobrada antes de soltar a sílaba."
            lower.contains("gli") || lower.contains("gn") ->
                "'gli' soa como 'lhi' em 'filho' e 'gn' como 'nh' em 'banho'."
            lower.contains("ci") || lower.contains("ce") || lower.contains("gi") || lower.contains("ge") ->
                "'c/g' antes de 'e/i' têm som firme de 'tch/dj'."
            else -> ""
        }

        s = s.replace("gli", "lhi")
            .replace("gn", "nh")
            .replace("sci", "xi")
            .replace("sce", "xê")
            .replace("chi", "ki")
            .replace("che", "kê")
            .replace("ghi", "gui")
            .replace("ghe", "guê")
            .replace("cia", "tcha")
            .replace("cio", "tcho")
            .replace("ciu", "tchu")
            .replace("gia", "dja")
            .replace("gio", "djô")
            .replace("giu", "dju")
            .replace("ci", "tchi")
            .replace("ce", "tchê")
            .replace("gi", "dji")
            .replace("ge", "djê")
            .replace("qu", "ku")
            .replace("z", "ts")

        val stressFromEnd = if (Regex("""[àèéìòóù]$""").containsMatchIn(lower)) 0 else 1
        return Triple(s, stressFromEnd, tip)
    }

    private fun estimateFrench(lower: String): Triple<String, Int, String> {
        var s = lower
        val tip = when {
            lower.contains("u") && !lower.contains("ou") ->
                "Faça biquinho de 'u' enquanto pronuncia 'i'."
            lower.contains("r") ->
                "'r' suave no fundo da garganta, como um 'rr' leve."
            else -> ""
        }

        s = s.replace("eau", "ô")
            .replace("au", "ô")
            .replace("ou", "u")
            .replace("oi", "uá")
            .replace("ai", "ê")
            .replace("ei", "ê")
            .replace("ch", "x")
            .replace("gn", "nh")
            .replace("qu", "k")
            .replace("ph", "f")
            .replace(Regex("""e$"""), "")
            .let { str ->
                if (str.length > 2) str.replace(Regex("""[stdxpz]$"""), "") else str
            }

        return Triple(s.ifBlank { lower }, 0, tip)
    }

    private fun estimateSpanish(lower: String): Triple<String, Int, String> {
        var s = lower
        val tip = when {
            lower.contains("j") || lower.contains("ge") || lower.contains("gi") ->
                "'j' e 'g+e/i' têm som raspado forte na garganta, parecido com 'rr'."
            lower.contains("rr") ->
                "Vibre bem a ponta da língua no 'rr'."
            else -> ""
        }

        s = s.replace("ll", "lh")
            .replace("ñ", "nh")
            .replace("ch", "tch")
            .replace("qu", "k")
            .replace("ge", "rrê")
            .replace("gi", "rri")
            .replace("j", "rr")
            .replace("ce", "sê")
            .replace("ci", "si")
            .replace("z", "s")

        val accentFinal = Regex("""[áéíóú]$""").containsMatchIn(lower)
        val endsInConsonantNotNS = Regex("""[^aeiouáéíóúns]$""").containsMatchIn(lower)
        val stressFromEnd = if (accentFinal || endsInConsonantNotNS) 0 else 1
        return Triple(s, stressFromEnd, tip)
    }

    private fun estimateGerman(lower: String): Triple<String, Int, String> {
        var s = lower
        val tip = when {
            lower.contains("ü") || lower.contains("ö") ->
                "Em 'ü'/'ö', arredonde os lábios enquanto fala 'i'/'ê'."
            lower.contains("ch") ->
                "'ch' soa soprado suave (após e/i) ou gutural (após a/o/u)."
            else -> ""
        }

        s = s.replace("sch", "x")
            .replace("ei", "ai")
            .replace("eu", "ói")
            .replace("äu", "ói")
            .replace("ie", "i")
            .replace("ä", "é")
            .replace("ö", "ê")
            .replace("ü", "i")
            .replace("ß", "ss")
            .replace("qu", "kv")
            .replace("w", "v")
            .replace("v", "f")
            .replace("z", "ts")
            .replace("j", "i")

        // Em alemão a tônica costuma cair na 1ª sílaba do radical
        return Triple(s, Int.MAX_VALUE, tip)
    }

    private fun formatSyllabicWithStress(
        phonetic: String,
        originalWord: String,
        defaultStressFromEnd: Int
    ): String {
        val cleaned = phonetic.replace(Regex("""[^a-zA-Zà-üÀ-Ü'-]"""), "").trim()
        if (cleaned.isBlank()) return originalWord.uppercase(Locale.ROOT)

        val syllables = splitIntoSyllables(cleaned)
        if (syllables.isEmpty()) return cleaned.uppercase(Locale.ROOT)
        if (syllables.size == 1) return syllables[0].uppercase(Locale.ROOT)

        val accentedIdx = syllables.indexOfFirst { Regex("""[àáâãéêíòóôõúüÀÁÂÃÉÊÍÒÓÔÕÚ]""").containsMatchIn(it) }
        val stressIdx = when {
            accentedIdx >= 0 -> accentedIdx
            defaultStressFromEnd == Int.MAX_VALUE -> 0
            else -> (syllables.size - 1 - defaultStressFromEnd).coerceIn(0, syllables.lastIndex)
        }

        return syllables.mapIndexed { idx, syl ->
            if (idx == stressIdx) syl.uppercase(Locale.ROOT) else syl.lowercase(Locale.ROOT)
        }.joinToString("-")
    }

    private fun splitIntoSyllables(text: String): List<String> {
        val matches = VOWEL_GROUP.findAll(text).toList()
        if (matches.isEmpty()) return listOf(text)
        if (matches.size == 1) return listOf(text)

        val result = mutableListOf<String>()
        var start = 0
        for (i in 0 until matches.lastIndex) {
            val currEnd = matches[i].range.last + 1
            val nextStart = matches[i + 1].range.first
            val consonantsBetween = nextStart - currEnd
            val between = if (consonantsBetween > 0) {
                text.substring(currEnd, nextStart).lowercase(Locale.ROOT)
            } else {
                ""
            }
            val inseparableDigraph = setOf("lh", "nh", "ch", "dj", "tch", "qu", "gu")
            val cut = when {
                consonantsBetween <= 0 -> currEnd
                consonantsBetween == 1 -> currEnd
                between in inseparableDigraph -> currEnd
                else -> currEnd + 1
            }
            if (cut > start && cut <= text.length) {
                result += text.substring(start, cut)
                start = cut
            }
        }
        if (start < text.length) {
            result += text.substring(start)
        }
        return result.filter { it.isNotBlank() }
    }
}
