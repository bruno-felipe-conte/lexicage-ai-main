package com.example.data.sync

import com.example.core.language.LanguageCatalog
import com.example.core.language.NativeLanguage
import com.example.data.AppLanguage
import com.example.data.diagnostics.SensitiveDataRedactor
import com.example.data.local.RegraErroRecorrenteDto

/**
 * Construtor puro do Prompt de Sessão Externa (E52 / RF-133).
 *
 * Nunca inclui chaves de API ou histórico completo de conversas; aplica
 * [SensitiveDataRedactor.redact] em todo texto montado antes de entregar à UI.
 */
object ExternalLlmPromptBuilder {

    fun buildPrompt(
        targetLanguageCode: String,
        targetLanguageName: String,
        customDirective: String = "",
        uiLanguage: AppLanguage = AppLanguage.PT,
        options: ExternalPromptOptions = ExternalPromptOptions(),
        dailyWords: List<String> = emptyList(),
        difficultWords: List<String> = emptyList(),
        recurringErrors: List<RegraErroRecorrenteDto> = emptyList()
    ): String {
        val cleanLangCode = LanguageCatalog.normalizeToBcp47(targetLanguageCode)
            ?: targetLanguageCode.trim().takeIf { it.isNotBlank() }
            ?: "und"
        val cleanLangName = SensitiveDataRedactor.redact(
            targetLanguageName.trim().ifBlank {
                if (cleanLangCode == "und") "idioma em estudo" else LanguageCatalog.displayNameOf(cleanLangCode)
            }
        )
        val cleanDirective = SensitiveDataRedactor.redact(customDirective.trim()).take(400)
        val cleanTopic = SensitiveDataRedactor.redact(options.topicHint.trim()).take(160)

        val dailyList = if (options.includeDailySlots) {
            dailyWords.asSequence()
                .map { SensitiveDataRedactor.redact(it.trim()) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(10)
                .toList()
        } else {
            emptyList()
        }

        val difficultList = if (options.includeDifficultWords) {
            difficultWords.asSequence()
                .map { SensitiveDataRedactor.redact(it.trim()) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(10)
                .toList()
        } else {
            emptyList()
        }

        val errorsList = if (options.includeGrammarErrors) {
            recurringErrors.asSequence()
                .take(5)
                .map { err ->
                    val rule = SensitiveDataRedactor.redact(err.regra.trim())
                    val tip = SensitiveDataRedactor.redact(err.ultimaExplicacao.trim()).take(120)
                    if (tip.isNotBlank()) "$rule ($tip)" else rule
                }
                .filter { it.isNotBlank() }
                .toList()
        } else {
            emptyList()
        }

        val uiLangLabel = NativeLanguage.DISPLAY_NAME_PT

        val rawPrompt = buildString {
            appendLine("Você é meu tutor particular de $cleanLangName ($cleanLangCode) em uma sessão externa sincronizável com o aplicativo LexiCage AI.")
            appendLine()
            appendLine("REGRAS DA SESSÃO:")
            appendLine("1. Converse naturalmente em $cleanLangName, mantendo nível acessível (i+1) e incentivando minha produção ativa.")
            appendLine("2. Quando eu errar algo, corrija com gentileza no máximo 1 ponto principal por turno, explicando em $uiLangLabel de forma curta.")
            appendLine("3. Acompanhe internamente durante toda a conversa: palavras novas que aprendi, palavras que acertei/errei, frases de exemplo reais e erros gramaticais recorrentes.")
            if (cleanDirective.isNotBlank()) {
                appendLine("4. Diretiva pedagógica do idioma: $cleanDirective")
            }
            if (cleanTopic.isNotBlank()) {
                appendLine("- Tema sugerido para hoje: $cleanTopic")
            }
            if (dailyList.isNotEmpty()) {
                appendLine("- Palavras da minha meta diária para puxar na conversa: ${dailyList.joinToString(", ")}")
            }
            if (difficultList.isNotEmpty()) {
                appendLine("- Palavras difíceis ou em revisão para reforçar: ${difficultList.joinToString(", ")}")
            }
            if (errorsList.isNotEmpty()) {
                appendLine("- Pontos gramaticais em que costumo errar: ${errorsList.joinToString("; ")}")
            }
            appendLine()
            appendLine("EXPORTAÇÃO PARA O LEXICAGE AI (OBRIGATÓRIO AO ENCERRAR):")
            appendLine("Quando eu digitar `/exportar` (ou pedir \"gerar JSON LexiCage\"), responda EXCLUSIVAMENTE com um único bloco JSON válido seguindo exatamente o contrato `lexicage_sync_v1` abaixo, sem texto antes ou depois:")
            appendLine()
            appendLine("```json")
            appendLine("{")
            appendLine("  \"schema\": \"lexicage_sync_v1\",")
            appendLine("  \"session_id\": \"YYYY-MM-DD-tema-curto\",")
            appendLine("  \"language\": \"$cleanLangCode\",")
            appendLine("  \"title\": \"Título curto da conversa\",")
            appendLine("  \"summary\": \"Resumo objetivo do que foi praticado e evoluções principais.\",")
            appendLine("  \"session_date\": \"YYYY-MM-DD\",")
            appendLine("  \"words\": [")
            appendLine("    {")
            appendLine("      \"lemma\": \"palavra_base\",")
            appendLine("      \"pos\": \"Substantivo|Verbo|Adjetivo|Advérbio|Expressão\",")
            appendLine("      \"translation\": \"tradução curta em $uiLangLabel\",")
            appendLine("      \"example\": \"Frase real em $cleanLangName usada na conversa.\",")
            appendLine("      \"rating\": \"again|hard|good|easy\",")
            appendLine("      \"used_correctly\": true")
            appendLine("    }")
            appendLine("  ],")
            appendLine("  \"grammar_errors\": [")
            appendLine("    {")
            appendLine("      \"rule\": \"CODIGO_REGRA\",")
            appendLine("      \"snippet\": \"trecho escrito por mim\",")
            appendLine("      \"correction\": \"forma correta\",")
            appendLine("      \"explanation\": \"explicação curta em $uiLangLabel\"")
            appendLine("    }")
            appendLine("  ]")
            appendLine("}")
            appendLine("```")
            append("Comece agora me cumprimentando em $cleanLangName e puxando o primeiro assunto!")
        }

        return SensitiveDataRedactor.redact(rawPrompt)
    }
}
