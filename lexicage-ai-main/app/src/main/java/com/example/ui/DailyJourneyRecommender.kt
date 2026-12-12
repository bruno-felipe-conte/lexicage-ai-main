package com.example.ui

import androidx.compose.runtime.Immutable
import com.example.data.AppLanguage
import com.example.model.LemmaItem

@Immutable
enum class JourneyActionType {
    CAPTURE_FIRST_TEXT,
    REVIEW_DUE,
    PRACTICE_IN_CHAT
}

@Immutable
data class DailyJourneyRecommendation(
    val actionType: JourneyActionType,
    val badgeLabel: String,
    val title: String,
    val subtitle: String,
    val primaryCtaLabel: String,
    val estimatedMinutes: Int,
    val targetWord: String? = null,
    val resumeDocumentName: String? = null,
    val masteredCount: Int = 0,
    val activeLearningCount: Int = 0
)

/**
 * Motor puro e determinístico do Percurso Inteligente (ADR 0015 / Onda UX-1).
 * Escolhe 1 único próximo passo de baixo atrito (TTFA < 5s) sem remover liberdade do aluno.
 */
object DailyJourneyRecommender {

    fun recommend(
        lemmas: List<LemmaItem>,
        dailySlots: List<LemmaItem>,
        learnedWordsCount: Int,
        activeDocumentName: String,
        @Suppress("UNUSED_PARAMETER") language: AppLanguage
    ): DailyJourneyRecommendation {
        val mastered = maxOf(learnedWordsCount, lemmas.count { it.retentionState >= 3 })
        val activeLearning = lemmas.count { it.retentionState in 1..2 }
        val safeDoc = activeDocumentName.trim().takeIf { it.isNotBlank() }

        if (lemmas.isEmpty()) {
            return DailyJourneyRecommendation(
                actionType = JourneyActionType.CAPTURE_FIRST_TEXT,
                badgeLabel = "PRIMEIRO PASSO • 1 MIN",
                title = "Capture 3 palavras de um texto real",
                subtitle = "Cole um parágrafo curto ou carregue um texto de exemplo para ativar seu Tutor IA.",
                primaryCtaLabel = "Colar texto agora",
                estimatedMinutes = 1,
                resumeDocumentName = safeDoc,
                masteredCount = mastered,
                activeLearningCount = activeLearning
            )
        }

        val pendingDaily = dailySlots.filter { it.retentionState < 3 }
        if (pendingDaily.isNotEmpty()) {
            val count = pendingDaily.size
            val focusWord = pendingDaily.first().lemma
            return DailyJourneyRecommendation(
                actionType = JourneyActionType.REVIEW_DUE,
                badgeLabel = "PRÓXIMO PASSO • 2 MIN",
                title = "Consolidar $count ${if (count == 1) "palavra" else "palavras"} de hoje",
                subtitle = "Comece por '$focusWord' e depois use-a em 2 minutos de conversa com o Tutor.",
                primaryCtaLabel = "Praticar '$focusWord' no chat",
                estimatedMinutes = 2,
                targetWord = focusWord,
                resumeDocumentName = safeDoc,
                masteredCount = mastered,
                activeLearningCount = activeLearning
            )
        }

        val chatTarget = lemmas
            .filter { it.retentionState in 1..2 }
            .maxByOrNull { it.priorityScore }
            ?: lemmas.maxByOrNull { it.priorityScore }
            ?: lemmas.first()

        return DailyJourneyRecommendation(
            actionType = JourneyActionType.PRACTICE_IN_CHAT,
            badgeLabel = "PRÁTICA ATIVA • 3 MIN",
            title = "Use '${chatTarget.lemma}' em uma conversa",
            subtitle = "Suas revisões do dia estão em dia. Transforme vocabulário passivo em produção ativa.",
            primaryCtaLabel = "Abrir Tutor IA",
            estimatedMinutes = 3,
            targetWord = chatTarget.lemma,
            resumeDocumentName = safeDoc,
            masteredCount = mastered,
            activeLearningCount = activeLearning
        )
    }
}
