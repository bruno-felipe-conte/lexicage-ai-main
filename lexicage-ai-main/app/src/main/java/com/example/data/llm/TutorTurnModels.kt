package com.example.data.llm

/**
 * Modelos de dados para o turno pedagógico estruturado do Tutor LexiCage.
 */
data class TutorVerdict(
    val lemma: String,
    val correct: Boolean
)

enum class GrammarRule(val code: String, val labelPt: String) {
    ARTICOLO("ARTICOLO", "Uso do Artigo (il, lo, la, l', i, gli, le)"),
    PREPOSIZIONI_ARTICOLATE("PREPOSIZIONI_ARTICOLATE", "Preposições Articuladas (del, al, dal, nel, sul)"),
    CONCORDANZA("CONCORDANZA", "Concordância de Gênero e Número"),
    AUSILIARE("AUSILIARE", "Escolha do Auxiliar (essere vs avere)"),
    PASSATO_PROSSIMO("PASSATO_PROSSIMO", "Passato Prossimo & Particípio"),
    IMPERFETTO_VS_PASSATO("IMPERFETTO_VS_PASSATO", "Imperfetto vs Passato Prossimo"),
    CONGIUNTIVO("CONGIUNTIVO", "Modo Subjuntivo (Congiuntivo)"),
    CONDIZIONALE("CONDIZIONALE", "Modo Condicional"),
    PRONOMI_CLITICI("PRONOMI_CLITICI", "Pronomes Clíticos (mi, ti, ci, vi, ne, ci)"),
    PRONOMI_RELATIVI("PRONOMI_RELATIVI", "Pronomes Relativos (che, cui, il quale)"),
    ORDINE_PAROLE("ORDINE_PAROLE", "Ordem das Palavras na Frase"),
    PREPOSIZIONI("PREPOSIZIONI", "Regência de Preposições simples"),
    ACCENTI_ORTOGRAFIA("ACCENTI_ORTOGRAFIA", "Acentuação e Ortografia"),
    CONIUGAZIONE("CONIUGAZIONE", "Conjugação e Desinências Verbais"),
    NEGAZIONE("NEGAZIONE", "Estrutura de Negação (non... mai, ecc.)"),
    LEXICAL_USAGE("LEXICAL_USAGE", "Uso Lexical e Colocação"),
    CONTEXTUAL_PRECISION("CONTEXTUAL_PRECISION", "Precisão Contextual e Registro"),
    ALTRO("ALTRO", "Dica Geral de Fluência e Expressão");

    companion object {
        fun fromString(str: String?): GrammarRule {
            if (str.isNullOrBlank()) return ALTRO
            val normalized = str.trim().uppercase()
            return entries.firstOrNull { it.code == normalized || it.name == normalized } ?: ALTRO
        }
    }
}

data class GrammarAdvice(
    val rule: GrammarRule,
    val snippet: String,
    val correction: String,
    val explanationPt: String
)

data class BonusWordItem(
    val word: String,
    val translationPt: String
)

data class TutorTurnResult(
    val replyText: String,
    val replyTranslation: String = "",
    val correctedText: String = "",
    val needsCorrection: Boolean = false,
    val newWords: List<BonusWordItem> = emptyList(),
    val verdicts: List<TutorVerdict> = emptyList(),
    val grammarTip: GrammarAdvice? = null,
    val rollingSummary: String? = null,
    val suggestedVocabulary: List<String> = emptyList(),
    val parseFailed: Boolean = false,
    val usageFeedback: String = ""
)

class LlmTurnException(
    val llmError: LlmError,
    override val message: String,
    val requiresConfiguration: Boolean = false
) : IllegalStateException(message)
