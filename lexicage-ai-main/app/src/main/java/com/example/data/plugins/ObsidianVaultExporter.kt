package com.example.data.plugins

import android.content.Context
import android.net.Uri
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.documentfile.provider.DocumentFile
import com.example.model.LemmaItem

@Immutable
data class ObsidianSyncResult(
    val createdCount: Int,
    val updatedCount: Int,
    val skippedManualCount: Int,
    val totalProcessed: Int
)

/**
 * Utilitário desacoplado de exportação e sincronização atômica para Obsidian Vault (E25 / RF-55, RF-56).
 * Gera arquivos .md com frontmatter YAML, wikilinks [[...]] e preserva notas manuais do usuário.
 */
object ObsidianVaultExporter {

    const val LEXICAGE_MANAGED_KEY = "lexicage_managed: true"

    /**
     * Gera o conteúdo Markdown de uma nota atômica para Obsidian.
     * Inclui metadados estruturados (stage_3plus2, pareto_tier, frequencia_obra) e wikilinks.
     */
    fun buildAtomicNoteContent(target: LemmaItem, all: List<LemmaItem>): String {
        val related = all.filter { it.id != target.id && it.lemma.isNotBlank() }
            .take(3)
            .joinToString(" ") { "[[${it.lemma}]]" }
        val forms = target.variations.joinToString(", ") { "${it.form} (${it.count}x)" }
        val totalFreq = target.variations.sumOf { it.count }.coerceAtLeast(target.globalUtility)

        return buildString {
            appendLine("---")
            appendLine("lemma: \"${target.lemma}\"")
            appendLine(LEXICAGE_MANAGED_KEY)
            appendLine("stage_3plus2: ${target.retentionState}")
            appendLine("pareto_tier: ${target.tier.name}")
            appendLine("frequencia_obra: $totalFreq")
            appendLine("---")
            appendLine("# [[${target.lemma}]]")
            appendLine("- Tradução: ${target.translation}")
            appendLine("- Formas flexivas: ${forms.ifBlank { target.lemma }}")
            appendLine("- Exemplo: ${target.exampleSentence}")
            if (related.isNotBlank()) {
                appendLine("- Conexões: $related")
            }
        }
    }

    /**
     * Verifica se uma nota existente foi gerada e é gerenciada pelo LexiCage AI.
     */
    fun isLexiCageManagedNote(existingContent: String): Boolean {
        return existingContent.contains(LEXICAGE_MANAGED_KEY)
    }

    /**
     * Sanitiza o nome do lema para uso seguro como nome de arquivo, prevenindo caracteres ilegais e traversal.
     */
    fun sanitizeFilename(lemma: String): String {
        return lemma.trim()
            .replace("..", "_")
            .replace(Regex("['\\\\/:*?\"<>|]+"), "_")
            .replace(Regex("_+"), "_")
            .trimEnd('_')
            .ifBlank { "nota" }
    }

    /**
     * Executa a sincronização incremental das notas atômicas no diretório SAF do Obsidian.
     * - Cria notas novas para lemas inexistentes no Vault.
     * - Atualiza notas existentes SOMENTE se forem gerenciadas pelo LexiCage (`lexicage_managed: true`).
     * - PRESERVA intactas notas manuais que o usuário porventura tenha criado com o mesmo nome (RF-56).
     */
    fun syncVaultSaf(
        context: Context,
        treeUri: Uri,
        lemmas: List<LemmaItem>
    ): Result<ObsidianSyncResult> = runCatching {
        val dir = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalArgumentException("URI de diretório SAF inválida ou inacessível.")
        if (!dir.canWrite()) {
            throw SecurityException("Sem permissão de escrita no diretório do Obsidian Vault.")
        }

        var created = 0
        var updated = 0
        var skipped = 0

        val existingByName = dir.listFiles()
            .mapNotNull { file -> file.name?.let { it to file } }
            .toMap()

        for (lemma in lemmas) {
            val safeName = sanitizeFilename(lemma.lemma)
            val fileName = "$safeName.md"
            val existingFile = existingByName[fileName]
            val newContent = buildAtomicNoteContent(lemma, lemmas)

            if (existingFile != null) {
                val currentText = context.contentResolver.openInputStream(existingFile.uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                } ?: ""

                if (isLexiCageManagedNote(currentText)) {
                    context.contentResolver.openOutputStream(existingFile.uri, "wt")?.use { out ->
                        out.write(newContent.toByteArray(Charsets.UTF_8))
                    }
                    updated++
                } else {
                    // Nota manual do usuário -> PRESERVADA sem sobrescrever (RF-56)
                    skipped++
                }
            } else {
                val newFile = dir.createFile("text/markdown", fileName)
                    ?: throw IllegalStateException("Falha ao criar arquivo $fileName no Vault.")
                context.contentResolver.openOutputStream(newFile.uri)?.use { out ->
                    out.write(newContent.toByteArray(Charsets.UTF_8))
                }
                created++
            }
        }

        ObsidianSyncResult(
            createdCount = created,
            updatedCount = updated,
            skippedManualCount = skipped,
            totalProcessed = lemmas.size
        )
    }
}
