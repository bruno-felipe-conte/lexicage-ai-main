package com.example.data.sync

import com.example.core.language.LanguageCatalog
import com.example.data.language.UserLanguageProfileRepository
import com.example.data.llm.UsageEvaluator
import com.example.model.FSRSRating
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Parser tolerante a respostas de LLMs externas com validação estrita na borda (E52 / RF-134).
 */
object ExternalLlmSyncParser {

    const val SCHEMA_V1 = "lexicage_sync_v1"
    const val MAX_PAYLOAD_BYTES = 256 * 1024
    const val MAX_WORDS = 100
    const val MAX_GRAMMAR_ERRORS = 50

    private val HTML_TAG_REGEX = Regex("<[^>]*>")
    private val CONTROL_CHAR_REGEX = Regex("[\\p{Cntrl}&&[^\n\r\t]]")
    private val DATE_ISO_REGEX = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")

    fun parse(
        rawInput: String,
        defaultLanguage: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Result<ExternalSyncPayload> {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Cole o JSON gerado pela LLM externa antes de analisar."))
        }
        val bytes = trimmed.toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_PAYLOAD_BYTES) {
            return Result.failure(
                IllegalArgumentException("Payload excede o limite seguro de 256 KB (${bytes.size / 1024} KB).")
            )
        }

        val jsonCandidate = extractBalancedJsonObject(trimmed)
            ?: return Result.failure(
                IllegalArgumentException("Nenhum objeto JSON válido encontrado. Peça `/exportar` para a LLM externa.")
            )

        val cleanedJson = stripTrailingCommas(jsonCandidate)
        val root = runCatching { JSONObject(cleanedJson) }.getOrElse { err ->
            return Result.failure(
                IllegalArgumentException("JSON malformado: ${err.message ?: "verifique aspas e chaves"}.")
            )
        }

        val rawSchema = sanitizeText(root.optString("schema", ""), maxLen = 40)
        if (rawSchema.isNotBlank() && !rawSchema.equals(SCHEMA_V1, ignoreCase = true)) {
            return Result.failure(
                IllegalArgumentException("Versão de schema não suportada: \"$rawSchema\". Esperado \"$SCHEMA_V1\".")
            )
        }

        val wordsArray = root.optJSONArray("words")
        val errorsArray = root.optJSONArray("grammar_errors")
        if (rawSchema.isBlank() && wordsArray == null && errorsArray == null) {
            return Result.failure(
                IllegalArgumentException("JSON inválido: informe `schema: \"$SCHEMA_V1\"` ou os campos `words`/`grammar_errors`.")
            )
        }

        val fallbackLang = resolveBcp47OrNull(defaultLanguage)
        val rawLang = sanitizeText(root.optString("language", ""), maxLen = 16)
        val resolvedLang = resolveBcp47OrNull(rawLang) ?: fallbackLang
            ?: return Result.failure(
                IllegalArgumentException("Informe o idioma da sessão (`language`) ou configure um idioma de estudo em Ajustes.")
            )

        val sessionId = sanitizeText(root.optString("session_id", ""), maxLen = 120)
        val title = sanitizeText(root.optString("title", ""), maxLen = 120)
            .ifBlank { "Sessão Externa (${resolvedLang.uppercase(Locale.ROOT)})" }
        val summary = sanitizeText(root.optString("summary", ""), maxLen = 1200)
        val epochDay = parseEpochDay(sanitizeText(root.optString("session_date", ""), maxLen = 20), nowMs)

        val parsedWords = parseWords(wordsArray)
        val parsedErrors = parseGrammarErrors(errorsArray)

        if (parsedWords.isEmpty() && parsedErrors.isEmpty() && summary.isBlank()) {
            return Result.failure(
                IllegalArgumentException("O JSON não contém palavras, erros gramaticais nem resumo para importar.")
            )
        }

        val canonicalForHash = buildString {
            append(SCHEMA_V1).append('|')
            append(resolvedLang).append('|')
            append(title).append('|')
            append(summary).append('|')
            parsedWords.forEach { w ->
                append(w.lemma.lowercase(Locale.ROOT)).append(':')
                append(w.translation).append(':')
                append(w.rating?.name.orEmpty()).append(':')
                append(w.usedCorrectly?.toString().orEmpty()).append(';')
            }
            parsedErrors.forEach { e ->
                append(e.rule).append(':').append(e.snippet).append(':').append(e.correction).append(';')
            }
        }
        val contentHash = sha256Hex(canonicalForHash)
        val sessionKey = if (sessionId.isNotBlank()) {
            sha256Hex("${resolvedLang}|${sessionId.lowercase(Locale.ROOT)}")
        } else {
            contentHash
        }

        return Result.success(
            ExternalSyncPayload(
                schema = SCHEMA_V1,
                sessionId = sessionId,
                language = resolvedLang,
                title = title,
                summary = summary,
                sessionDateEpochDay = epochDay,
                words = parsedWords,
                grammarErrors = parsedErrors,
                contentHash = contentHash,
                sessionKey = sessionKey
            )
        )
    }

    private fun parseWords(array: JSONArray?): List<ExternalSyncWordInput> {
        if (array == null || array.length() == 0) return emptyList()
        val seen = HashSet<String>()
        val result = mutableListOf<ExternalSyncWordInput>()
        val limit = minOf(array.length(), MAX_WORDS)
        for (i in 0 until limit) {
            val obj = array.optJSONObject(i) ?: continue
            val lemma = sanitizeText(obj.optString("lemma", ""), maxLen = 80)
            if (lemma.isBlank()) continue
            val key = lemma.lowercase(Locale.ROOT)
            if (!seen.add(key)) continue

            val pos = sanitizeText(obj.optString("pos", ""), maxLen = 40).ifBlank { "Lema" }
            val translation = sanitizeText(obj.optString("translation", ""), maxLen = 160)
            val example = sanitizeText(obj.optString("example", ""), maxLen = 400)
            val rating = parseRating(obj.opt("rating"))
            val usedCorrectly = if (obj.has("used_correctly") && !obj.isNull("used_correctly")) {
                when (val raw = obj.opt("used_correctly")) {
                    is Boolean -> raw
                    is String -> raw.trim().equals("true", ignoreCase = true)
                    else -> null
                }
            } else {
                null
            }

            result.add(
                ExternalSyncWordInput(
                    lemma = lemma,
                    pos = pos,
                    translation = translation,
                    example = example,
                    rating = rating,
                    usedCorrectly = usedCorrectly
                )
            )
        }
        return result
    }

    private fun parseGrammarErrors(array: JSONArray?): List<ExternalSyncGrammarErrorInput> {
        if (array == null || array.length() == 0) return emptyList()
        val result = mutableListOf<ExternalSyncGrammarErrorInput>()
        val limit = minOf(array.length(), MAX_GRAMMAR_ERRORS)
        for (i in 0 until limit) {
            val obj = array.optJSONObject(i) ?: continue
            val rule = sanitizeText(obj.optString("rule", ""), maxLen = 60)
                .ifBlank { "GRAMMAR" }
                .uppercase(Locale.ROOT)
            val snippet = sanitizeText(obj.optString("snippet", ""), maxLen = 240)
            val correction = sanitizeText(obj.optString("correction", ""), maxLen = 240)
            val explanation = sanitizeText(obj.optString("explanation", ""), maxLen = 500)
            if (snippet.isBlank() && correction.isBlank() && explanation.isBlank()) continue
            result.add(
                ExternalSyncGrammarErrorInput(
                    rule = rule,
                    snippet = snippet,
                    correction = correction,
                    explanation = explanation
                )
            )
        }
        return result
    }

    private fun parseRating(raw: Any?): FSRSRating? {
        val norm = raw?.toString()?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return when (norm) {
            "again", "0", "errei" -> FSRSRating.AGAIN
            "hard", "1", "dificil", "difícil" -> FSRSRating.HARD
            "good", "2", "lembrei", "bom" -> FSRSRating.GOOD
            "easy", "3", "facil", "fácil" -> FSRSRating.EASY
            else -> null
        }
    }

    private fun parseEpochDay(rawDate: String, nowMs: Long): Long {
        val match = DATE_ISO_REGEX.matchEntire(rawDate.trim())
        if (match != null) {
            val year = match.groupValues[1].toIntOrNull()
            val month = match.groupValues[2].toIntOrNull()
            val day = match.groupValues[3].toIntOrNull()
            if (year != null && month in 1..12 && day in 1..31) {
                val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                    clear()
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month!! - 1)
                    set(Calendar.DAY_OF_MONTH, day!!)
                }
                return cal.timeInMillis / 86_400_000L
            }
        }
        return UsageEvaluator.currentEpochDay(nowMs)
    }

    internal fun extractBalancedJsonObject(raw: String): String? {
        val fenceRegex = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val candidates = buildList {
            fenceRegex.find(raw)?.groupValues?.getOrNull(1)?.let { add(it.trim()) }
            add(raw)
        }
        for (source in candidates) {
            val extracted = scanFirstBalancedObject(source)
            if (extracted != null) return extracted
        }
        return null
    }

    private fun scanFirstBalancedObject(source: String): String? {
        val start = source.indexOf('{')
        if (start < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until source.length) {
            val ch = source[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (inString) {
                when (ch) {
                    '\\' -> escaped = true
                    '"' -> inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return source.substring(start, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    internal fun stripTrailingCommas(json: String): String {
        val sb = StringBuilder(json.length)
        var inString = false
        var escaped = false
        var i = 0
        while (i < json.length) {
            val ch = json[i]
            if (escaped) {
                sb.append(ch)
                escaped = false
                i++
                continue
            }
            if (inString) {
                sb.append(ch)
                if (ch == '\\') escaped = true else if (ch == '"') inString = false
                i++
                continue
            }
            if (ch == '"') {
                inString = true
                sb.append(ch)
                i++
                continue
            }
            if (ch == ',') {
                var j = i + 1
                while (j < json.length && json[j].isWhitespace()) j++
                if (j < json.length && (json[j] == '}' || json[j] == ']')) {
                    i++
                    continue
                }
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }

    private fun sanitizeText(raw: String?, maxLen: Int): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace(HTML_TAG_REGEX, "")
            .replace(CONTROL_CHAR_REGEX, "")
            .trim()
            .take(maxLen)
    }

    private fun resolveBcp47OrNull(raw: String?): String? {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return null
        LanguageCatalog.normalizeToBcp47(clean)?.let { return it }
        val normalizedTag = UserLanguageProfileRepository.normalizeBcp47Tag(clean)
        return normalizedTag.takeIf { UserLanguageProfileRepository.isValidBcp47(it) }
    }

    internal fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
