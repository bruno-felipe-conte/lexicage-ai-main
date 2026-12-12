package com.example.data

import com.example.data.local.Lema
import com.example.model.LemmaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Reactive Domain Events emitted across LexiCoreBridge / LexiPluginEventBus (SharedFlow)
 * so active plugins, connectors, and Room DB / SpacedRepetitionEngine communicate reactively.
 */
sealed interface LexiPluginEvent {
    data class OnLemmaExtracted(val sourceTitle: String, val count: Int, val words: List<String>) : LexiPluginEvent
    data class OnRetentionChanged(val lemmaId: String, val advanced: Boolean, val newStage: Int? = null) : LexiPluginEvent
    data class OnVaultSyncRequested(val format: String, val exportedCount: Int) : LexiPluginEvent
    data class OnPluginLifecycleChanged(val pluginId: String, val lifecycleState: PluginLifecycleState) : LexiPluginEvent
    data class OnDaily3Plus2Scheduled(val newLemmas: List<String>, val reviewLemmas: List<String>) : LexiPluginEvent
    data class OnPronunciationEvaluated(val score: Int, val reference: String, val feedback: String) : LexiPluginEvent
    data class OnFavoriteToggled(val lemmaId: String, val isFavorite: Boolean) : LexiPluginEvent
    data class OnDifficultyChanged(val lemmaId: String, val isDifficult: Boolean, val sourcePlugin: String = "") : LexiPluginEvent
}

object LexiPluginEventBus {
    private val _events = MutableSharedFlow<LexiPluginEvent>(replay = 1, extraBufferCapacity = 64)
    val events: SharedFlow<LexiPluginEvent> = _events.asSharedFlow()

    private val _lastEvent = MutableStateFlow<LexiPluginEvent?>(null)
    val lastEvent: StateFlow<LexiPluginEvent?> = _lastEvent.asStateFlow()

    private val _lastEventLog = MutableStateFlow<String?>(null)
    val lastEventLog: StateFlow<String?> = _lastEventLog.asStateFlow()

    private val _eventHistory = MutableStateFlow<List<LexiPluginEvent>>(emptyList())
    val eventHistory: StateFlow<List<LexiPluginEvent>> = _eventHistory.asStateFlow()

    fun emitEvent(event: LexiPluginEvent) {
        _events.tryEmit(event)
        _lastEvent.value = event
        _eventHistory.value = (_eventHistory.value + event).takeLast(25)
        _lastEventLog.value = formatEventLog(event)
    }

    fun formatEventLog(event: LexiPluginEvent): String = when (event) {
        is LexiPluginEvent.OnLemmaExtracted ->
            "EventBus: ${event.count} lemas extraídos de '${event.sourceTitle}'"
        is LexiPluginEvent.OnRetentionChanged -> {
            val suffix = event.newStage?.let { " -> Estágio $it/5" } ?: ""
            if (event.advanced) "EventBus: Retenção 3+2 avançada (${event.lemmaId}$suffix)"
            else "EventBus: Retenção reiniciada p/ Rev 1 (${event.lemmaId}$suffix)"
        }
        is LexiPluginEvent.OnVaultSyncRequested ->
            "EventBus: Vault '${event.format}' sincronizado (${event.exportedCount} notas)"
        is LexiPluginEvent.OnPluginLifecycleChanged ->
            "EventBus: Plugin '${event.pluginId}' -> ${event.lifecycleState.name}"
        is LexiPluginEvent.OnDaily3Plus2Scheduled ->
            "EventBus: Agenda 3+2 do Dia: ${event.newLemmas.size} novas (${event.newLemmas.take(3).joinToString()}) + ${event.reviewLemmas.size} revisões (${event.reviewLemmas.take(2).joinToString()})"
        is LexiPluginEvent.OnPronunciationEvaluated ->
            "EventBus: Pronúncia '${event.reference}' -> ${event.score}% (${event.feedback})"
        is LexiPluginEvent.OnFavoriteToggled ->
            "EventBus: Favorito ${if (event.isFavorite) "adicionado ❤️" else "removido 🤍"} (${event.lemmaId})"
        is LexiPluginEvent.OnDifficultyChanged ->
            "EventBus: Dificuldade ${if (event.isDifficult) "marcada ⚠️" else "resolvida ✅"} (${event.lemmaId})"
    }
}

/**
 * LexiCoreBridge
 * Reactive bridge using StateFlow (for continuous state snapshots from Room DB / SpacedRepetitionEngine)
 * and SharedFlow (for domain events between installable plugins and the base Room DB / SpacedRepetitionEngine).
 */
class LexiCoreBridge(
    lemmas: List<LemmaItem>,
    dailySlots: List<LemmaItem>,
    val currentLanguage: AppLanguage,
    val notionWebhookUrl: String = "",
    val obsidianVaultUri: String = "/LexiCage_Vault/Lemmas/",
    val spacedRepetitionEngine: SpacedRepetitionEngine? = null,
    val onSpeakText: (String) -> Unit = {},
    val onAdvanceRetention: (String) -> Unit = {},
    val onFailRetention: (String) -> Unit = {},
    val onExtractLemmas: (title: String, words: List<String>) -> Unit = { _, _ -> },
    val onUpdateNotionWebhook: (String) -> Unit = {},
    val onUpdateObsidianVaultUri: (String) -> Unit = {},
    val onEmitEvent: (LexiPluginEvent) -> Unit = { LexiPluginEventBus.emitEvent(it) },
    val imitazioneService: com.example.speech.ImitazioneService? = null,
    val onToggleFavorite: (String) -> Unit = {},
    val onSetDifficult: (lemmaId: String, isDifficult: Boolean) -> Unit = { _, _ -> },
    val isPluginInstalled: (String) -> Boolean = { true },
    val favoritesSetState: StateFlow<Set<String>> = MutableStateFlow(emptySet()),
    val difficultSetState: StateFlow<Set<String>> = MutableStateFlow(emptySet()),
    val onPracticeWordInChat: (String) -> Unit = {},
    val onReviewLemmaWithFsrs: (lemmaId: String, rating: com.example.model.FSRSRating) -> Unit = { lemmaId, rating ->
        if (rating == com.example.model.FSRSRating.AGAIN) onFailRetention(lemmaId) else onAdvanceRetention(lemmaId)
    },
    val onIngestRawText: (title: String, rawText: String) -> Unit = { title, text ->
        onExtractLemmas(title, text.split(Regex("\\s+")).filter { it.length >= 2 })
    },
    val activeTargetLanguage: String? = null,
    val onGoToSettings: () -> Unit = {},
    val googleDocsAccessToken: String = "",
    val onUpdateGoogleDocsToken: (String) -> Unit = {},
    val isDeviceOnlineState: StateFlow<Boolean> = MutableStateFlow(true),
    val sharedLlmManager: com.example.data.llm.LLMManager? = null,
    val onPrefetchAudio: (String) -> Unit = {},
    val onReviewLemmaOptimistic: (
        lemmaId: String,
        rating: com.example.model.FSRSRating,
        onSettled: () -> Unit,
        onError: (Throwable) -> Unit
    ) -> Unit = { lemmaId, rating, onSettled, onError ->
        try {
            onReviewLemmaWithFsrs(lemmaId, rating)
            onSettled()
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (t: Throwable) {
            onError(t)
        }
    },
    /**
     * PL5: variante com o modo de estudo (NORMAL/REVERSE/CONTEXT/LISTENING/SPELLING/SURVIVAL) para o
     * log de revisões. O padrão delega a [onReviewLemmaOptimistic] e descarta o modo.
     */
    val onReviewLemmaOptimisticInMode: (
        lemmaId: String,
        rating: com.example.model.FSRSRating,
        studyMode: String,
        onSettled: () -> Unit,
        onError: (Throwable) -> Unit
    ) -> Unit = { lemmaId, rating, _, onSettled, onError ->
        onReviewLemmaOptimistic(lemmaId, rating, onSettled, onError)
    },
    val reviewLogsState: StateFlow<List<com.example.data.local.FlashcardReviewLog>> = MutableStateFlow(emptyList()),
    val studyPreferencesState: StateFlow<com.example.core.study.StudyPreferences> =
        MutableStateFlow(com.example.core.study.StudyPreferences()),
    val lastReviewReceiptState: StateFlow<FsrsReviewReceipt?> = MutableStateFlow(null),
    val onReviewLemmaWithReceipt: suspend (
        lemmaId: String,
        rating: com.example.model.FSRSRating,
        studyMode: String,
        desiredRetention: Double
    ) -> FsrsReviewReceipt? = { lemmaId, rating, _, _ ->
        onReviewLemmaWithFsrs(lemmaId, rating)
        null
    },
    val onUndoFsrsReview: suspend (FsrsReviewReceipt) -> Boolean = { false },
    val onSuspendCard: (String, Boolean) -> Unit = { _, _ -> },
    val onBuryCardToday: (String) -> Unit = {},
    val onIgnoreCard: (String, Boolean) -> Unit = { _, _ -> },
    val onEditCardContent: (id: String, translation: String, exampleSentence: String) -> Unit = { _, _, _ -> },
    val onSaveMnemonic: (id: String, mnemonic: String) -> Unit = { _, _ -> },
    val onGenerateLeechMnemonic: suspend (lemma: String, translation: String, targetLanguage: String?) -> String? = { _, _, _ -> null },
    val onGenerateLeechExample: suspend (lemma: String, translation: String, targetLanguage: String?) -> String? = { _, _, _ -> null },
    val onPracticeCardInChatWithReturn: (lemmaId: String, lemmaText: String) -> Unit = { _, word ->
        onPracticeWordInChat(word)
    }
) {
    private val bridgeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // StateFlow state streams for reactive plugin consumption
    private val _lemmasState = MutableStateFlow(lemmas)
    val lemmasState: StateFlow<List<LemmaItem>> = _lemmasState.asStateFlow()
    val lemmas: List<LemmaItem> get() = _lemmasState.value

    private val _dailySlotsState = MutableStateFlow(dailySlots)
    val dailySlotsState: StateFlow<List<LemmaItem>> = _dailySlotsState.asStateFlow()
    val dailySlots: List<LemmaItem> get() = _dailySlotsState.value

    private val _retentionStatsState = MutableStateFlow<RetentionStats?>(null)
    val retentionStatsState: StateFlow<RetentionStats?> = _retentionStatsState.asStateFlow()

    private val _lastEventState = MutableStateFlow<LexiPluginEvent?>(LexiPluginEventBus.lastEvent.value)
    val lastEventState: StateFlow<LexiPluginEvent?> = _lastEventState.asStateFlow()

    val lastEventLog: StateFlow<String?> get() = LexiPluginEventBus.lastEventLog

    // SharedFlow event stream for reactive communication between plugins and Room/SpacedRepetitionEngine
    private val _bridgeEvents = MutableSharedFlow<LexiPluginEvent>(replay = 1, extraBufferCapacity = 64)
    val events: SharedFlow<LexiPluginEvent> = _bridgeEvents.asSharedFlow()

    val globalEvents: SharedFlow<LexiPluginEvent> get() = LexiPluginEventBus.events

    init {
        if (spacedRepetitionEngine != null) {
            bridgeScope.launch(Dispatchers.IO) {
                runCatching {
                    _retentionStatsState.value = spacedRepetitionEngine.getRetentionStats()
                }
            }
        }
    }

    /**
     * Updates the current lemmas and daily slots StateFlows when Room emits new data.
     */
    fun updateLexiconSnapshot(updatedLemmas: List<LemmaItem>, updatedDailySlots: List<LemmaItem>) {
        _lemmasState.value = updatedLemmas
        _dailySlotsState.value = updatedDailySlots
    }

    /**
     * Publishes a domain event to both the instance SharedFlow, StateFlow, and global LexiPluginEventBus.
     */
    fun publishEvent(event: LexiPluginEvent) {
        _lastEventState.value = event
        _bridgeEvents.tryEmit(event)
        onEmitEvent(event)
    }

    /**
     * Advances a lemma's 3+2 stage in Room via SpacedRepetitionEngine and emits OnRetentionChanged over SharedFlow.
     */
    suspend fun advanceRetentionReactive(lemmaId: String): Int {
        val newStage = spacedRepetitionEngine?.advanceRetention(lemmaId) ?: -1
        runCatching { _retentionStatsState.value = spacedRepetitionEngine?.getRetentionStats() }
        onAdvanceRetention(lemmaId)
        publishEvent(
            LexiPluginEvent.OnRetentionChanged(
                lemmaId = lemmaId,
                advanced = true,
                newStage = if (newStage >= 0) newStage else null
            )
        )
        return newStage
    }

    /**
     * Resets a lemma's 3+2 stage to Review 1 in Room via SpacedRepetitionEngine and emits OnRetentionChanged over SharedFlow.
     */
    suspend fun failRetentionReactive(lemmaId: String): Int {
        val newStage = spacedRepetitionEngine?.failRetention(lemmaId) ?: 1
        runCatching { _retentionStatsState.value = spacedRepetitionEngine?.getRetentionStats() }
        onFailRetention(lemmaId)
        publishEvent(
            LexiPluginEvent.OnRetentionChanged(
                lemmaId = lemmaId,
                advanced = false,
                newStage = if (newStage >= 0) newStage else 1
            )
        )
        return newStage
    }

    /**
     * Extracts and persists lemmas into Room DB via SpacedRepetitionEngine and emits OnLemmaExtracted over SharedFlow.
     */
    suspend fun extractLemmasReactive(sourceTitle: String, words: List<String>): List<Lema> {
        val resolvedLang = com.example.core.language.LanguageCatalog.normalizeToBcp47(activeTargetLanguage)
        val persisted = if (resolvedLang != null) {
            spacedRepetitionEngine?.registerExtractedLemmas(
                documentoId = "doc_plugin_${sourceTitle.hashCode().toUInt().toString(16)}",
                documentName = sourceTitle,
                words = words,
                targetLanguage = resolvedLang
            ) ?: emptyList()
        } else {
            emptyList()
        }
        runCatching { _retentionStatsState.value = spacedRepetitionEngine?.getRetentionStats() }
        onExtractLemmas(sourceTitle, words)
        publishEvent(
            LexiPluginEvent.OnLemmaExtracted(
                sourceTitle = sourceTitle,
                count = words.size,
                words = words
            )
        )
        return persisted
    }

    /**
     * Evaluates pronunciation for the 'Imitazione' plugin flow, emitting OnPronunciationEvaluated
     * across the reactive SharedFlow event bus.
     */
    fun evaluatePronunciation(
        spokenText: String,
        referenceText: String,
        referenceIpa: String = ""
    ): com.example.speech.PhoneticMatchResult {
        val result = com.example.speech.PhoneticComparisonEngine.evaluateMatch(
            spokenText = spokenText,
            referenceText = referenceText,
            referenceIpa = referenceIpa
        )
        publishEvent(
            LexiPluginEvent.OnPronunciationEvaluated(
                score = result.score,
                reference = referenceText,
                feedback = result.feedback
            )
        )
        return result
    }
}
