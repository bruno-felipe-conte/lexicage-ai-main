package com.example.data.document

import com.example.data.WordCounter
import com.example.data.local.DocumentoChunk
import java.security.MessageDigest

/**
 * Pipeline determinístico (sem LLM) de normalização, hash, contagem e divisão em trechos
 * dos textos que alimentam o contexto do chat (I-02).
 */
object DocumentTextProcessor {

    private val hyphenBreakRegex = Regex("([\\p{L}])-\\n([\\p{Ll}])")
    private val blankLinesRegex = Regex("\\n{3,}")
    private val paragraphSplitRegex = Regex("\\n{2,}")
    private val sentenceSplitRegex = Regex("(?<=[.!?…])\\s+")
    private val headingKeywordRegex = Regex(
        "^(#{1,6}\\s+.+|(capitolo|capítulo|capitulo|chapter|cap\\.|sezione|seção|secao|section|parte|part)\\s+[\\p{L}\\p{N}ivxlcIVXLC.]+.*|\\d{1,2}([.)]\\d{1,2})*[.)]?\\s+\\p{Lu}.{2,60})$",
        RegexOption.IGNORE_CASE
    )

    fun normalizeText(rawText: String): String {
        if (rawText.isBlank()) return ""
        var text = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\u00A0', ' ')
        text = buildString(text.length) {
            for (ch in text) {
                if (ch == '\n' || ch == '\t' || ch.code >= 32) append(ch)
            }
        }
        text = hyphenBreakRegex.replace(text, "$1$2")
        text = text.lines().joinToString("\n") { it.replace(Regex("[ \\t]+"), " ").trim() }
        text = blankLinesRegex.replace(text, "\n\n")
        return text.trim()
    }

    fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun countWords(text: String): Int = WordCounter.count(text)

    fun estimateTokens(text: String): Int = ((text.length + 3) / 4).coerceAtLeast(1)

    internal fun isHeading(paragraph: String): Boolean {
        val p = paragraph.trim()
        if (p.isEmpty() || p.length > 80 || p.contains('\n')) return false
        if (headingKeywordRegex.matches(p)) return true
        val letters = p.filter { it.isLetter() }
        return letters.length >= 4 &&
            letters.all { it.isUpperCase() } &&
            !p.endsWith(".") && !p.endsWith(",")
    }

    private data class Piece(val text: String, val start: Int, val end: Int)

    private fun splitLongParagraph(text: String, start: Int, maxChars: Int): List<Piece> {
        val pieces = mutableListOf<Piece>()
        val sentences = sentenceSplitRegex.split(text)
        var cursor = 0
        val buffer = StringBuilder()
        var bufferStart = -1

        fun flush() {
            if (buffer.isNotEmpty()) {
                val t = buffer.toString().trim()
                pieces.add(Piece(t, start + bufferStart, start + bufferStart + t.length))
                buffer.clear()
                bufferStart = -1
            }
        }

        for (sentence in sentences) {
            val idx = text.indexOf(sentence, cursor).let { if (it < 0) cursor else it }
            cursor = idx + sentence.length
            if (sentence.length > maxChars) {
                flush()
                var offset = 0
                while (offset < sentence.length) {
                    val end = (offset + maxChars).coerceAtMost(sentence.length)
                    val part = sentence.substring(offset, end).trim()
                    if (part.isNotEmpty()) pieces.add(Piece(part, start + idx + offset, start + idx + end))
                    offset = end
                }
                continue
            }
            if (buffer.isNotEmpty() && buffer.length + sentence.length + 1 > maxChars) flush()
            if (buffer.isEmpty()) bufferStart = idx else buffer.append(' ')
            buffer.append(sentence)
        }
        flush()
        return pieces
    }

    private fun overlapTail(previous: String, overlapChars: Int): String {
        if (overlapChars <= 0 || previous.length <= overlapChars) return ""
        val tail = previous.takeLast(overlapChars)
        val firstSpace = tail.indexOf(' ')
        return if (firstSpace in 0 until tail.length - 1) tail.substring(firstSpace + 1) else tail
    }

    fun splitIntoChunks(
        documentoId: String,
        normalizedText: String,
        targetChunkChars: Int = 1100,
        overlapChars: Int = 140
    ): List<DocumentoChunk> {
        if (normalizedText.isBlank()) return emptyList()

        val paragraphs = mutableListOf<Piece>()
        var last = 0
        for (m in paragraphSplitRegex.findAll(normalizedText)) {
            val seg = normalizedText.substring(last, m.range.first)
            if (seg.isNotBlank()) paragraphs.add(Piece(seg.trim(), last, m.range.first))
            last = m.range.last + 1
        }
        normalizedText.substring(last).takeIf { it.isNotBlank() }?.let {
            paragraphs.add(Piece(it.trim(), last, normalizedText.length))
        }

        val maxParagraph = (targetChunkChars * 1.3).toInt()
        val chunks = mutableListOf<DocumentoChunk>()
        val buffer = StringBuilder()
        var bufferStart = 0
        var bufferEnd = 0
        var currentHeading = ""
        var bufferHeading = ""
        var lastFlushedText = ""
        var boundaryAtHeading = true
        var headingOnly = false

        fun flush() {
            headingOnly = false
            val text = buffer.toString().trim()
            if (text.isEmpty()) {
                buffer.clear()
                return
            }
            chunks.add(
                DocumentoChunk(
                    documentoId = documentoId,
                    chunkIndex = chunks.size,
                    heading = bufferHeading,
                    texto = text,
                    charStart = bufferStart,
                    charEnd = bufferEnd,
                    tokenEstimate = estimateTokens(text)
                )
            )
            lastFlushedText = text
            buffer.clear()
        }

        fun append(piece: Piece) {
            if (buffer.isEmpty()) {
                bufferHeading = currentHeading
                bufferStart = piece.start
                if (!boundaryAtHeading) {
                    val tail = overlapTail(lastFlushedText, overlapChars)
                    if (tail.isNotEmpty()) buffer.append(tail).append(' ')
                }
                boundaryAtHeading = false
            } else {
                buffer.append("\n\n")
            }
            buffer.append(piece.text)
            bufferEnd = piece.end
        }

        for (para in paragraphs) {
            if (isHeading(para.text)) {
                flush()
                currentHeading = para.text
                boundaryAtHeading = true
                append(para)
                headingOnly = true
                continue
            }
            val pieces = if (para.text.length > maxParagraph) {
                splitLongParagraph(para.text, para.start, targetChunkChars)
            } else {
                listOf(para)
            }
            for (piece in pieces) {
                if (buffer.isNotEmpty() && !headingOnly && buffer.length + piece.text.length + 2 > targetChunkChars) flush()
                append(piece)
                headingOnly = false
            }
        }
        flush()
        return chunks
    }

    fun buildStructuralSummary(
        title: String,
        normalizedText: String,
        chunks: List<DocumentoChunk>,
        maxChars: Int = 700
    ): String {
        if (normalizedText.isBlank()) return ""
        val headings = chunks.map { it.heading }.filter { it.isNotBlank() }.distinct().take(6)
        val opening = normalizedText.take(220).replace(Regex("\\s+"), " ").trim()
        val closing = if (normalizedText.length > 520) {
            normalizedText.takeLast(180).replace(Regex("\\s+"), " ").trim()
        } else {
            ""
        }
        val sb = StringBuilder()
        sb.append("Titolo: ").append(title.trim())
        sb.append(" | Sezioni: ").append(chunks.size.coerceAtLeast(1)).append(" trechos")
        if (headings.isNotEmpty()) sb.append(" | Cabeçalhos: ").append(headings.joinToString("; "))
        sb.append(" | Início: ").append(opening)
        if (closing.isNotEmpty()) sb.append(" | Fim: ").append(closing)
        val result = sb.toString()
        return if (result.length > maxChars) result.take(maxChars).trimEnd() else result
    }
}
