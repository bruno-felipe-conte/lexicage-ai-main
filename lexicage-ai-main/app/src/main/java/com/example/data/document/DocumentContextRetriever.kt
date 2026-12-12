package com.example.data.document

import com.example.data.local.Documento
import com.example.data.local.DocumentoChunk
import com.example.data.local.DocumentoChunkDao

data class RetrievedDocumentContext(
    val documento: Documento,
    val isLegacyWithoutText: Boolean,
    val isFullTextMode: Boolean,
    val structuralSummary: String,
    val selectedChunks: List<DocumentoChunk>,
    val formattedContextBlock: String
)

data class RetrievedMultiDocumentContext(
    val documentos: List<Documento>,
    val formattedContextBlock: String,
    val combinedTitle: String,
    val combinedSummary: String,
    val perDocContexts: List<RetrievedDocumentContext>
)

/**
 * Recuperação local de contexto (FTS4 + âncoras estruturais) para o chat (I-02).
 * Nenhuma mensagem do usuário chega crua ao `MATCH`: a query é sempre reconstruída
 * a partir de tokens alfanuméricos e a execução é protegida por fallback.
 */
object DocumentContextRetriever {

    private val tokenRegex = Regex("[\\p{L}\\p{N}]{3,}")
    private val reservedOperators = setOf("and", "or", "not", "near")
    private val stopwords = setOf(
        // PT
        "que", "uma", "uns", "umas", "com", "para", "por", "como", "mais", "mas", "foi", "são", "sao", "dos", "das",
        "nos", "nas", "ele", "ela", "isso", "esse", "essa", "este", "esta", "seu", "sua", "tem", "ser", "está",
        // IT
        "che", "non", "per", "con", "una", "uno", "del", "della", "dei", "delle", "gli", "nel", "nella", "sono",
        "come", "più", "piu", "anche", "alla", "dal", "dalla", "questo", "questa", "cosa", "chi",
        // EN
        "the", "and", "for", "are", "was", "with", "this", "that", "from", "have", "what", "who", "how", "about",
        // ES / FR / DE
        "los", "las", "del", "por", "con", "est", "les", "des", "une", "pas", "und", "der", "die", "das", "ist"
    )

    private val startIntent = Regex(
        "(inizio|início|inicio|começo|comeco|introdu|beginning|start|primeir|prima parte|first)",
        RegexOption.IGNORE_CASE
    )
    private val endIntent = Regex(
        "(\\bfine\\b|\\bfim\\b|final|conclus|ending|\\bend\\b|ultim|último|last)",
        RegexOption.IGNORE_CASE
    )
    private val summaryIntent = Regex(
        "(riassun|resum|sumar|summary|overview|visão geral|visao geral|di cosa parla|sobre o que|trama|argomento|tema)",
        RegexOption.IGNORE_CASE
    )

    private fun cleanTokens(rawQuery: String): List<String> =
        tokenRegex.findAll(rawQuery.lowercase())
            .map { it.value }
            .filter { it !in reservedOperators && it !in stopwords }
            .distinct()
            .toList()

    /** Retorna `token1* OR token2*` seguro, ou `""` se nada utilizável restar. */
    fun sanitizeFtsQuery(rawQuery: String, maxTerms: Int = 8): String {
        val tokens = cleanTokens(rawQuery).take(maxTerms)
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" OR ") { "$it*" }
    }

    suspend fun retrieve(
        documento: Documento,
        userQuery: String,
        chunkDao: DocumentoChunkDao,
        isLocalModel: Boolean = false
    ): RetrievedDocumentContext {
        val originalText = documento.textoOriginal.orEmpty()
        val totalChunks = runCatching { chunkDao.countChunksForDocument(documento.id) }.getOrDefault(0)

        if (originalText.isBlank() && totalChunks == 0) {
            val block = "AVVISO: il testo originale di \"${documento.nome}\" non è memorizzato (documento legacy). " +
                "Non inventare il contenuto: usa solo il vocabolario noto e dichiara che il testo integrale non è disponibile."
            return RetrievedDocumentContext(
                documento = documento,
                isLegacyWithoutText = true,
                isFullTextMode = false,
                structuralSummary = documento.resumoEstrutural,
                selectedChunks = emptyList(),
                formattedContextBlock = block
            )
        }

        val fullTextLimit = if (isLocalModel) 2_400 else 6_000
        if (originalText.isNotBlank() && originalText.length <= fullTextLimit) {
            return RetrievedDocumentContext(
                documento = documento,
                isLegacyWithoutText = false,
                isFullTextMode = true,
                structuralSummary = documento.resumoEstrutural,
                selectedChunks = emptyList(),
                formattedContextBlock = "Titolo: ${documento.nome}\nTesto integrale:\n$originalText"
            )
        }

        val maxChunks = if (isLocalModel) 2 else 4
        val maxContextChars = if (isLocalModel) 2_200 else 5_500
        val selected = LinkedHashMap<Int, DocumentoChunk>()

        val wantsStart = startIntent.containsMatchIn(userQuery)
        val wantsEnd = endIntent.containsMatchIn(userQuery)
        val wantsSummary = summaryIntent.containsMatchIn(userQuery)

        runCatching {
            if (wantsStart || wantsSummary) {
                chunkDao.getFirstChunksForDocument(documento.id, 1).forEach { selected[it.chunkIndex] = it }
            }
            if (wantsEnd || wantsSummary) {
                chunkDao.getLastChunksForDocument(documento.id, 1).forEach { selected[it.chunkIndex] = it }
            }
        }

        val safeQuery = sanitizeFtsQuery(userQuery)
        if (safeQuery.isNotEmpty()) {
            val ftsHits = runCatching {
                chunkDao.searchChunksFts(documento.id, safeQuery, maxChunks)
            }.getOrDefault(emptyList())
            ftsHits.forEach { if (selected.size < maxChunks) selected.putIfAbsent(it.chunkIndex, it) }

            if (ftsHits.isEmpty()) {
                val term = cleanTokens(userQuery).maxByOrNull { it.length }
                if (term != null) {
                    runCatching { chunkDao.searchChunksLike(documento.id, term, maxChunks) }
                        .getOrDefault(emptyList())
                        .forEach { if (selected.size < maxChunks) selected.putIfAbsent(it.chunkIndex, it) }
                }
            }
        }

        if (selected.isEmpty()) {
            runCatching { chunkDao.getFirstChunksForDocument(documento.id, 1) }
                .getOrDefault(emptyList())
                .forEach { selected[it.chunkIndex] = it }
        }

        val ordered = selected.values.sortedBy { it.chunkIndex }.take(maxChunks)
        val sb = StringBuilder()
        sb.append("Titolo: ").append(documento.nome).append('\n')
        if (documento.resumoEstrutural.isNotBlank()) {
            sb.append("Struttura: ").append(documento.resumoEstrutural).append('\n')
        }
        val finalChunks = mutableListOf<DocumentoChunk>()
        for (chunk in ordered) {
            val header = "[Trecho #${chunk.chunkIndex + 1}" +
                (if (chunk.heading.isNotBlank()) " — ${chunk.heading}" else "") + "]\n"
            val remaining = maxContextChars - sb.length - header.length
            if (remaining < 120 && finalChunks.isNotEmpty()) break
            val body = if (chunk.texto.length > remaining) chunk.texto.take(remaining.coerceAtLeast(120)) else chunk.texto
            sb.append(header).append(body).append("\n\n")
            finalChunks.add(chunk)
        }

        return RetrievedDocumentContext(
            documento = documento,
            isLegacyWithoutText = false,
            isFullTextMode = false,
            structuralSummary = documento.resumoEstrutural,
            selectedChunks = finalChunks,
            formattedContextBlock = sb.toString().trim()
        )
    }

    /**
     * Recupera contexto consolidado de múltiplos documentos anexados ao mesmo chat,
     * respeitando orçamento rígido de caracteres por perfil (nuvem vs. on-device).
     */
    suspend fun retrieveMultiple(
        documentos: List<Documento>,
        userQuery: String,
        chunkDao: DocumentoChunkDao,
        isLocalModel: Boolean = false
    ): RetrievedMultiDocumentContext {
        if (documentos.isEmpty()) {
            return RetrievedMultiDocumentContext(
                documentos = emptyList(),
                formattedContextBlock = "",
                combinedTitle = "",
                combinedSummary = "",
                perDocContexts = emptyList()
            )
        }
        val cappedDocs = documentos.take(4)
        if (cappedDocs.size == 1) {
            val single = retrieve(
                documento = cappedDocs.first(),
                userQuery = userQuery,
                chunkDao = chunkDao,
                isLocalModel = isLocalModel
            )
            return RetrievedMultiDocumentContext(
                documentos = cappedDocs,
                formattedContextBlock = single.formattedContextBlock,
                combinedTitle = cappedDocs.first().nome,
                combinedSummary = cappedDocs.first().resumoEstrutural,
                perDocContexts = listOf(single)
            )
        }

        val totalMaxChars = if (isLocalModel) 2_400 else 6_500
        val perDocBudget = (totalMaxChars / cappedDocs.size).coerceAtLeast(400)
        val perDocContexts = mutableListOf<RetrievedDocumentContext>()
        val sb = StringBuilder()

        cappedDocs.forEachIndexed { idx, doc ->
            val ctx = retrieve(
                documento = doc,
                userQuery = userQuery,
                chunkDao = chunkDao,
                isLocalModel = isLocalModel
            )
            perDocContexts.add(ctx)
            val header = "=== Documento ${idx + 1}: ${doc.nome} ===\n"
            val remainingTotal = totalMaxChars - sb.length - header.length
            if (remainingTotal >= 200) {
                val allowedForThisDoc = minOf(perDocBudget, remainingTotal)
                val block = ctx.formattedContextBlock
                val snippet = if (block.length > allowedForThisDoc) {
                    block.take((allowedForThisDoc - 3).coerceAtLeast(120)).trimEnd() + "..."
                } else {
                    block
                }
                if (snippet.isNotBlank()) {
                    sb.append(header).append(snippet).append("\n\n")
                }
            }
        }

        val combinedTitle = "${cappedDocs.first().nome} (+${documentos.size - 1})"
        val combinedSummary = cappedDocs
            .mapNotNull { it.resumoEstrutural.takeIf(String::isNotBlank) }
            .joinToString(" | ")
            .take(400)

        return RetrievedMultiDocumentContext(
            documentos = cappedDocs,
            formattedContextBlock = sb.toString().trim(),
            combinedTitle = combinedTitle,
            combinedSummary = combinedSummary,
            perDocContexts = perDocContexts
        )
    }
}

