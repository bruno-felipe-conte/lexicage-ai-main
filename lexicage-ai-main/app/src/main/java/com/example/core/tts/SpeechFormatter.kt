package com.example.core.tts

/**
 * Funções puras para higienização de texto antes da síntese TTS, escape XML para SSML
 * e buffer incremental por frase durante streaming da LLM.
 */
object SpeechFormatter {

    private val CODE_BLOCK_REGEX = Regex("```[\\s\\S]*?```")
    private val INLINE_CODE_REGEX = Regex("`([^`]+)`")
    private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)]\\(([^)]+)\\)")
    private val MARKDOWN_HEADER_REGEX = Regex("(?m)^\\s{0,3}#{1,6}\\s+")
    private val BLOCKQUOTE_REGEX = Regex("(?m)^\\s{0,3}>\\s?")
    private val EMPHASIS_REGEX = Regex("(\\*\\*|__|~~|\\*|_)")
    private val LATEX_DISPLAY_OR_INLINE_REGEX = Regex("\\$\\$?([^$]+)\\$\\$?")
    private val LATEX_FRAC_REGEX = Regex("\\\\frac\\{([^}]+)\\}\\{([^}]+)\\}")
    private val LATEX_SQRT_REGEX = Regex("\\\\sqrt\\{([^}]+)\\}")
    private val WHITESPACE_REGEX = Regex("\\s+")

    private val ABBREVIATIONS = setOf(
        "dr.", "dra.", "sr.", "sra.", "prof.", "profa.", "ex.", "etc.", "e.g.", "i.e.", "pag.", "pág.", "fig."
    )

    fun sanitizeForSpeech(raw: String): String {
        if (raw.isBlank()) return ""
        var text = raw
        text = CODE_BLOCK_REGEX.replace(text, " Bloco de código omitido. ")
        text = INLINE_CODE_REGEX.replace(text, "$1")
        text = MARKDOWN_LINK_REGEX.replace(text, "$1")
        text = MARKDOWN_HEADER_REGEX.replace(text, "")
        text = BLOCKQUOTE_REGEX.replace(text, "")
        text = LATEX_DISPLAY_OR_INLINE_REGEX.replace(text) { match ->
            convertSimpleLatex(match.groupValues[1])
        }
        text = convertSimpleLatex(text)
        text = EMPHASIS_REGEX.replace(text, "")
        return WHITESPACE_REGEX.replace(text, " ").trim()
    }

    private fun convertSimpleLatex(expr: String): String {
        var out = expr
        out = LATEX_FRAC_REGEX.replace(out, "$1 dividido por $2")
        out = LATEX_SQRT_REGEX.replace(out, "raiz quadrada de $1")
        out = out
            .replace("\\times", " vezes ")
            .replace("\\cdot", " vezes ")
            .replace("\\div", " dividido por ")
            .replace("\\pm", " mais ou menos ")
            .replace("\\leq", " menor ou igual a ")
            .replace("\\geq", " maior ou igual a ")
            .replace("\\neq", " diferente de ")
            .replace("\\approx", " aproximadamente ")
            .replace("^2", " ao quadrado")
            .replace("^3", " ao cubo")
        return out
    }

    fun escapeXmlForSsml(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length + 16)
        for (ch in raw) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}

/**
 * Acumula tokens de streaming da LLM e emite frases completas apenas quando atingem
 * um delimitador natural e o mínimo de 25 caracteres, evitando quebrar abreviações.
 */
class SentenceStreamBuffer(private val minChars: Int = 25) {
    private val buffer = StringBuilder()

    @Synchronized
    fun appendToken(token: String): List<String> {
        if (token.isEmpty()) return emptyList()
        buffer.append(token)
        val emitted = mutableListOf<String>()

        var scanFrom = 0
        while (scanFrom < buffer.length) {
            val ch = buffer[scanFrom]
            val isDelimiter = ch == '.' || ch == '?' || ch == '!' || ch == ';' || ch == '\n'
            if (!isDelimiter) {
                scanFrom++
                continue
            }

            val candidateRaw = buffer.substring(0, scanFrom + 1)
            val candidateClean = SpeechFormatter.sanitizeForSpeech(candidateRaw)
            if (candidateClean.length >= minChars && !endsWithAbbreviation(candidateClean)) {
                emitted += candidateClean
                buffer.delete(0, scanFrom + 1)
                scanFrom = 0
            } else {
                scanFrom++
            }
        }
        return emitted
    }

    @Synchronized
    fun flush(): String? {
        if (buffer.isEmpty()) return null
        val cleaned = SpeechFormatter.sanitizeForSpeech(buffer.toString())
        buffer.clear()
        return cleaned.takeIf { it.isNotBlank() }
    }

    @Synchronized
    fun clear() {
        buffer.clear()
    }

    private fun endsWithAbbreviation(sentence: String): Boolean {
        val lower = sentence.trim().lowercase()
        val lastToken = lower.substringAfterLast(' ')
        return lastToken in setOf(
            "dr.", "dra.", "sr.", "sra.", "prof.", "profa.", "ex.", "etc.", "e.g.", "i.e.", "pag.", "pág.", "fig."
        )
    }
}
