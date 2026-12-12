package com.example.data.sync

import androidx.compose.runtime.Immutable
import com.example.model.FSRSRating

@Immutable
data class ExternalPromptOptions(
    val includeDailySlots: Boolean = true,
    val includeDifficultWords: Boolean = true,
    val includeGrammarErrors: Boolean = true,
    val topicHint: String = ""
)

@Immutable
data class ExternalSyncWordInput(
    val lemma: String,
    val pos: String = "Lema",
    val translation: String = "",
    val example: String = "",
    val rating: FSRSRating? = null,
    val usedCorrectly: Boolean? = null
)

@Immutable
data class ExternalSyncGrammarErrorInput(
    val rule: String,
    val snippet: String,
    val correction: String,
    val explanation: String
)

@Immutable
data class ExternalSyncPayload(
    val schema: String,
    val sessionId: String,
    val language: String,
    val title: String,
    val summary: String,
    val sessionDateEpochDay: Long,
    val words: List<ExternalSyncWordInput>,
    val grammarErrors: List<ExternalSyncGrammarErrorInput>,
    val contentHash: String,
    val sessionKey: String
)

@Immutable
data class ExternalSyncWordPreview(
    val index: Int,
    val input: ExternalSyncWordInput,
    val existsInDb: Boolean,
    val existingRetentionState: Int,
    val willFillEmptyTranslation: Boolean,
    val willApplyFsrs: Boolean,
    val isMasteredProtected: Boolean
)

@Immutable
data class ExternalSyncDryRunPreview(
    val payload: ExternalSyncPayload,
    val wordPreviews: List<ExternalSyncWordPreview>,
    val isDuplicateSession: Boolean,
    val warnings: List<String> = emptyList()
)

@Immutable
data class ExternalSyncCommitResult(
    val newWordsInserted: Int = 0,
    val existingWordsUpdated: Int = 0,
    val fsrsReviewsApplied: Int = 0,
    val usagesRecorded: Int = 0,
    val grammarErrorsRecorded: Int = 0,
    val practicedWordsCount: Int = 0,
    val conversationId: String? = null,
    val skippedAsDuplicate: Boolean = false
)
