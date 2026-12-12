package com.example.ui.conversa

import androidx.compose.runtime.Immutable
import com.example.model.ChatMessage
import com.example.model.MessageSender

@Immutable
data class SummaryCorrectionItem(
    val wrongText: String,
    val correctedText: String
)

@Immutable
data class SummaryNewWordItem(
    val word: String,
    val translationPt: String
)

@Immutable
data class ChatSessionSummary(
    val userTurnCount: Int,
    val corrections: List<SummaryCorrectionItem>,
    val newWords: List<SummaryNewWordItem>
)

/**
 * Construtor puro do resumo pós-sessão do Chat (Parte C / C10).
 * Deriva erros e palavras novas diretamente do que a Fase 2 já retornou, sem chamada extra ao LLM.
 */
object ChatSessionSummaryBuilder {
    const val MIN_USER_TURNS_FOR_SUMMARY = 3

    fun shouldOfferSummary(messages: List<ChatMessage>): Boolean {
        return messages.count { it.sender == MessageSender.USER } >= MIN_USER_TURNS_FOR_SUMMARY
    }

    fun build(messages: List<ChatMessage>): ChatSessionSummary {
        val userTurns = messages.count { it.sender == MessageSender.USER }
        val corrections = messages.asSequence()
            .filter { it.sender == MessageSender.USER && it.needsCorrection && it.correctedText.isNotBlank() }
            .map { SummaryCorrectionItem(wrongText = it.text.trim(), correctedText = it.correctedText.trim()) }
            .distinctBy { it.correctedText.lowercase() }
            .toList()

        val wordsMap = LinkedHashMap<String, SummaryNewWordItem>()
        for (msg in messages) {
            if (msg.sender != MessageSender.AI) continue
            for (bw in msg.bonusWords) {
                val w = bw.word.trim()
                val key = w.lowercase()
                if (w.isNotBlank() && !wordsMap.containsKey(key)) {
                    wordsMap[key] = SummaryNewWordItem(
                        word = w,
                        translationPt = bw.translation.trim()
                    )
                }
            }
            for (suggested in msg.suggestedVocabulary) {
                val w = suggested.trim()
                val key = w.lowercase()
                if (w.isNotBlank() && !wordsMap.containsKey(key)) {
                    wordsMap[key] = SummaryNewWordItem(
                        word = w,
                        translationPt = ""
                    )
                }
            }
        }
        return ChatSessionSummary(
            userTurnCount = userTurns,
            corrections = corrections,
            newWords = wordsMap.values.toList()
        )
    }
}
