package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class BonusWord(
    val word: String,
    val translation: String,
    val startIndex: Int = 0,
    val endIndex: Int = 0
)

@Immutable
data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val bonusWords: List<BonusWord> = emptyList(),
    val timestamp: Long = System.currentTimeMillis(),
    val correctedText: String = "",
    val needsCorrection: Boolean = false,
    val replyTranslation: String? = null,
    val mainTip: String? = null,
    val suggestedVocabulary: List<String> = emptyList(),
    val analysisStatus: String = "DONE",
    val isFavorite: Boolean = false,
    val reportReason: String = "",
    val reportedAt: Long = 0L
)

@Immutable
sealed interface ImportUiState {
    data object Idle : ImportUiState
    data class Processing(val fileName: String) : ImportUiState
    data class Success(val documentId: String, val fileName: String, val detectedLanguage: String) : ImportUiState
    data class Error(val message: String) : ImportUiState
}

@Immutable
data class GeminiConnectionState(
    val isTesting: Boolean = false,
    val isConnected: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false
)

@Immutable
data class ChatTurnError(
    val lastUserText: String,
    val message: String,
    val canConfigureAi: Boolean = false,
    val diagnosticCode: String? = null,
    val diagnosticEventId: String? = null,
    /** Conversa em que o erro ocorreu (C6): a tela só exibe erros da conversa ativa. */
    val conversaId: String? = null
)

@Immutable
data class ConversationWordStats(
    val userWords: Int = 0,
    val aiWords: Int = 0,
    val totalWords: Int = 0
)

enum class SrsRating(val code: Int) {
    AGAIN(0),
    HARD(1),
    GOOD(2),
    EASY(3);

    companion object {
        fun fromCode(code: Int): SrsRating = entries.firstOrNull { it.code == code } ?: GOOD
    }
}

enum class MessageSender {
    USER,
    AI
}
