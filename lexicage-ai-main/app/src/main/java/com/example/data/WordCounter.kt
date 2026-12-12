package com.example.data

import com.example.core.language.LanguageCatalog
import java.text.BreakIterator
import java.util.Locale

/**
 * Contador único de palavras compatível com JVM e Android (Etapa I-05).
 * - Para idiomas com espaço: usa regex Unicode tratando acentos, apóstrofos internos e hífens.
 * - Para idiomas sem espaço (CJK/Tailandês/etc.) ou texto misto: usa [BreakIterator.getWordInstance]
 *   filtrando segmentos com ao menos um caractere alfanumérico (`isLetterOrDigit`).
 */
object WordCounter {

    private val spaceDelimitedWordRegex = Regex("[\\p{L}\\p{N}]+(?:['’\\-][\\p{L}\\p{N}]+)*")

    fun count(text: String, languageCode: String = ""): Int {
        if (text.isBlank()) return 0
        val entry = LanguageCatalog.entryOrNull(languageCode)
        val rawLower = languageCode.trim().lowercase(Locale.ROOT)
        val isNoSpace = entry?.isNoSpaceScript == true || rawLower in LanguageCatalog.noSpaceIsoCodes
        return if (isNoSpace || containsNoSpaceScript(text)) {
            val locale = entry?.ttsLocale ?: if (rawLower.isNotBlank()) Locale.forLanguageTag(rawLower) else Locale.ROOT
            countWithBreakIterator(text, locale)
        } else {
            spaceDelimitedWordRegex.findAll(text).count()
        }
    }

    private fun countWithBreakIterator(text: String, locale: Locale): Int {
        val iterator = BreakIterator.getWordInstance(locale)
        iterator.setText(text)
        var start = iterator.first()
        var end = iterator.next()
        var count = 0
        while (end != BreakIterator.DONE) {
            val segment = text.substring(start, end)
            if (segment.any { it.isLetterOrDigit() }) {
                count++
            }
            start = end
            end = iterator.next()
        }
        return count
    }

    internal fun containsNoSpaceScript(text: String): Boolean = text.any { ch ->
        ch in '\u3040'..'\u30FF' || // Hiragana & Katakana
            ch in '\u4E00'..'\u9FFF' || // CJK Unified Ideographs
            ch in '\u3400'..'\u4DBF' || // CJK Extension A
            ch in '\u0E00'..'\u0E7F' || // Thai
            ch in '\u0E80'..'\u0EFF' || // Lao
            ch in '\u1780'..'\u17FF' || // Khmer
            ch in '\u1000'..'\u109F' || // Myanmar
            ch in '\uAC00'..'\uD7AF'    // Hangul Syllables
    }
}

