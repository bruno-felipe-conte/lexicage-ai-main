package com.example.data.backup

import androidx.compose.runtime.Immutable
import com.example.core.language.LanguageCatalog
import com.example.data.local.Lema
import java.util.UUID

@Immutable
data class CsvVocabularyRow(
    val word: String,
    val translation: String,
    val exampleSentence: String,
    val tags: List<String>,
    val language: String
)

@Immutable
data class CsvParseResult(
    val rows: List<CsvVocabularyRow>,
    val skippedCount: Int
)

/**
 * Codec RFC-4180 para exportação e importação de vocabulário (D3 / RF-156).
 * Cabeçalho canônico: `palavra,traducao,frase,tags,idioma`.
 */
object VocabularyCsvCodec {

    private const val HEADER = "palavra,traducao,frase,tags,idioma"
    private const val UTF8_BOM = '\uFEFF'

    fun exportCsv(lemas: List<Lema>): String = buildString {
        appendLine(HEADER)
        lemas.forEach { item ->
            val tags = buildList {
                if (item.sourceOrigin.isNotBlank() && item.sourceOrigin != "DOCUMENT") add(item.sourceOrigin)
                if (item.isFavorite) add("favorito")
                if (item.isDifficult) add("dificil")
                if (item.isSuspended) add("suspenso")
            }.joinToString(";")

            appendLine(
                listOf(
                    escapeField(item.lema),
                    escapeField(item.traducao),
                    escapeField(item.fraseExemplo),
                    escapeField(tags),
                    escapeField(item.language)
                ).joinToString(",")
            )
        }
    }

    fun parseCsv(csvContent: String, fallbackLanguage: String?): CsvParseResult {
        val normalizedInput = csvContent.removePrefix(UTF8_BOM.toString())
        if (normalizedInput.isBlank()) {
            return CsvParseResult(rows = emptyList(), skippedCount = 0)
        }

        val parsedRecords = parseRfc4180Records(normalizedInput)
        if (parsedRecords.isEmpty()) {
            return CsvParseResult(rows = emptyList(), skippedCount = 0)
        }

        val firstRow = parsedRecords.first()
        val hasHeader = firstRow.isNotEmpty() && firstRow[0].trim().lowercase() in setOf("palavra", "word", "lema")
        val dataRecords = if (hasHeader) parsedRecords.drop(1) else parsedRecords

        val validRows = mutableListOf<CsvVocabularyRow>()
        var skipped = 0
        val normalizedFallback = fallbackLanguage
            ?.takeIf { it.isNotBlank() }
            ?.let { LanguageCatalog.normalizeToBcp47(it) }

        for (record in dataRecords) {
            if (record.all { it.isBlank() }) continue
            val word = record.getOrNull(0)?.trim().orEmpty()
            val translation = record.getOrNull(1)?.trim().orEmpty()
            val example = record.getOrNull(2)?.trim().orEmpty()
            val rawTags = record.getOrNull(3)?.trim().orEmpty()
            val rawLang = record.getOrNull(4)?.trim().orEmpty()

            val resolvedLang = when {
                rawLang.isNotBlank() -> LanguageCatalog.normalizeToBcp47(rawLang)
                else -> normalizedFallback
            }

            if (word.isBlank() || resolvedLang.isNullOrBlank()) {
                skipped++
                continue
            }

            val tags = rawTags.split(';', '|')
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()

            validRows += CsvVocabularyRow(
                word = word,
                translation = translation,
                exampleSentence = example,
                tags = tags,
                language = resolvedLang
            )
        }

        return CsvParseResult(rows = validRows, skippedCount = skipped)
    }

    fun toMergedLema(row: CsvVocabularyRow, documentoId: String): Lema {
        val isFav = row.tags.any { it.equals("favorito", ignoreCase = true) || it.equals("favorite", ignoreCase = true) }
        val isDiff = row.tags.any { it.equals("dificil", ignoreCase = true) || it.equals("difficult", ignoreCase = true) }
        val isSusp = row.tags.any { it.equals("suspenso", ignoreCase = true) || it.equals("suspended", ignoreCase = true) }
        val source = row.tags.firstOrNull {
            !it.equals("favorito", true) &&
                !it.equals("favorite", true) &&
                !it.equals("dificil", true) &&
                !it.equals("difficult", true) &&
                !it.equals("suspenso", true) &&
                !it.equals("suspended", true)
        } ?: "IMPORT_CSV"

        return Lema(
            id = "csv_${UUID.randomUUID()}",
            documentoId = documentoId,
            lema = row.word,
            classeGramatical = "Outro",
            traducao = row.translation,
            textShare = 1.0,
            globalUtility = 70,
            priorityScore = 70.0,
            tier = "ESSENTIAL",
            retentionState = 0,
            fraseExemplo = row.exampleSentence,
            fraseLacuna = if (row.exampleSentence.contains(row.word, ignoreCase = true)) {
                row.exampleSentence.replace(row.word, "___", ignoreCase = true)
            } else {
                ""
            },
            language = row.language,
            isFavorite = isFav,
            isDifficult = isDiff,
            isSuspended = isSusp,
            sourceOrigin = source
        )
    }

    private fun escapeField(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        if (!needsQuotes) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    private fun parseRfc4180Records(input: String): List<List<String>> {
        val records = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        currentField.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    currentField.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow += currentField.toString()
                        currentField.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < input.length && input[i + 1] == '\n') i++
                        currentRow += currentField.toString()
                        currentField.setLength(0)
                        records += currentRow.toList()
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow += currentField.toString()
                        currentField.setLength(0)
                        records += currentRow.toList()
                        currentRow.clear()
                    }
                    else -> currentField.append(ch)
                }
            }
            i++
        }
        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow += currentField.toString()
            records += currentRow.toList()
        }
        return records
    }
}
