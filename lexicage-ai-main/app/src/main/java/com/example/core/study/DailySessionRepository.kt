package com.example.core.study

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.core.language.LanguageCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Collections
import java.util.WeakHashMap

enum class DailySessionStep {
    IDLE,
    REVIEW_DUE,
    CHAT_PRACTICE,
    SUMMARY_SAVE,
    COMPLETED
}

@Immutable
data class DailySessionState(
    val language: String = "",
    val epochDay: Long = 0L,
    val step: DailySessionStep = DailySessionStep.IDLE,
    val reviewedCount: Int = 0,
    val difficultLemmas: List<String> = emptyList(),
    val chatTurnsCompleted: Int = 0,
    val savedCardsCount: Int = 0,
    val returnToCardId: String? = null
)

/**
 * Máquina de estados persistida para a "Sessão do dia" (Parte C / C16):
 * encadeia (1) Revisão dos vencidos -> (2) Conversa com lemas difíceis -> (3) Resumo com novos cards.
 * Também guarda `returnToCardId` quando o usuário entra no Chat via "Praticar no Chat".
 */
class DailySessionRepository private constructor(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "lexicage_daily_session_state",
        Context.MODE_PRIVATE
    )

    private val _stateFlow = MutableStateFlow(DailySessionState())
    val stateFlow: StateFlow<DailySessionState> = _stateFlow.asStateFlow()

    fun currentEpochDay(nowMillis: Long = System.currentTimeMillis()): Long {
        return nowMillis / 86_400_000L
    }

    fun loadForLanguage(language: String?, epochDay: Long = currentEpochDay()): DailySessionState {
        val normLang = LanguageCatalog.normalizeToBcp47(language).orEmpty()
        if (normLang.isBlank()) {
            val empty = DailySessionState(epochDay = epochDay)
            _stateFlow.value = empty
            return empty
        }
        val prefix = keyPrefix(normLang, epochDay)
        val stepName = prefs.getString("${prefix}_step", null)
        val step = DailySessionStep.entries.firstOrNull { it.name == stepName } ?: DailySessionStep.IDLE
        val difficultRaw = prefs.getString("${prefix}_difficult", "").orEmpty()
        val difficult = difficultRaw.split("|").map { it.trim() }.filter { it.isNotBlank() }
        val loaded = DailySessionState(
            language = normLang,
            epochDay = epochDay,
            step = step,
            reviewedCount = prefs.getInt("${prefix}_reviewed", 0),
            difficultLemmas = difficult,
            chatTurnsCompleted = prefs.getInt("${prefix}_chat_turns", 0),
            savedCardsCount = prefs.getInt("${prefix}_saved_cards", 0),
            returnToCardId = prefs.getString(KEY_RETURN_CARD_ID, null)?.takeIf { it.isNotBlank() }
        )
        _stateFlow.value = loaded
        return loaded
    }

    fun startOrResume(
        language: String?,
        difficultLemmas: List<String>,
        hasDueCards: Boolean,
        epochDay: Long = currentEpochDay()
    ): DailySessionState {
        val current = loadForLanguage(language, epochDay)
        if (current.language.isBlank()) return current
        if (current.step != DailySessionStep.IDLE && current.step != DailySessionStep.COMPLETED) {
            return current
        }
        val firstStep = if (hasDueCards) DailySessionStep.REVIEW_DUE else DailySessionStep.CHAT_PRACTICE
        val next = current.copy(
            step = firstStep,
            difficultLemmas = difficultLemmas.distinct().take(5)
        )
        persist(next)
        return next
    }

    fun advanceStep(language: String?, epochDay: Long = currentEpochDay()): DailySessionState {
        val current = loadForLanguage(language, epochDay)
        if (current.language.isBlank()) return current
        val nextStep = when (current.step) {
            DailySessionStep.IDLE -> DailySessionStep.REVIEW_DUE
            DailySessionStep.REVIEW_DUE -> DailySessionStep.CHAT_PRACTICE
            DailySessionStep.CHAT_PRACTICE -> DailySessionStep.SUMMARY_SAVE
            DailySessionStep.SUMMARY_SAVE, DailySessionStep.COMPLETED -> DailySessionStep.COMPLETED
        }
        val next = current.copy(step = nextStep)
        persist(next)
        return next
    }

    fun skipCurrentStep(language: String?, epochDay: Long = currentEpochDay()): DailySessionState {
        return advanceStep(language, epochDay)
    }

    fun recordReview(language: String?, epochDay: Long = currentEpochDay()): DailySessionState {
        val current = loadForLanguage(language, epochDay)
        if (current.language.isBlank()) return current
        val next = current.copy(reviewedCount = current.reviewedCount + 1)
        persist(next)
        return next
    }

    fun recordChatTurn(language: String?, epochDay: Long = currentEpochDay()): DailySessionState {
        val current = loadForLanguage(language, epochDay)
        if (current.language.isBlank()) return current
        val next = current.copy(chatTurnsCompleted = current.chatTurnsCompleted + 1)
        persist(next)
        return next
    }

    fun markCompleted(language: String?, savedCardsCount: Int = 0, epochDay: Long = currentEpochDay()): DailySessionState {
        val current = loadForLanguage(language, epochDay)
        if (current.language.isBlank()) return current
        val next = current.copy(
            step = DailySessionStep.COMPLETED,
            savedCardsCount = current.savedCardsCount + savedCardsCount.coerceAtLeast(0)
        )
        persist(next)
        return next
    }

    fun setReturnToCardId(cardId: String?) {
        val clean = cardId?.trim()?.takeIf { it.isNotBlank() }
        if (clean == null) {
            prefs.edit().remove(KEY_RETURN_CARD_ID).apply()
        } else {
            prefs.edit().putString(KEY_RETURN_CARD_ID, clean).apply()
        }
        _stateFlow.value = _stateFlow.value.copy(returnToCardId = clean)
    }

    fun clearReturnToCardId() = setReturnToCardId(null)

    fun clearAll() {
        prefs.edit().clear().apply()
        _stateFlow.value = DailySessionState()
    }

    fun resetForTest() = clearAll()

    private fun keyPrefix(normLang: String, epochDay: Long): String = "ds_${normLang}_$epochDay"

    private fun persist(state: DailySessionState) {
        val prefix = keyPrefix(state.language, state.epochDay)
        prefs.edit()
            .putString("${prefix}_step", state.step.name)
            .putInt("${prefix}_reviewed", state.reviewedCount)
            .putString("${prefix}_difficult", state.difficultLemmas.joinToString("|"))
            .putInt("${prefix}_chat_turns", state.chatTurnsCompleted)
            .putInt("${prefix}_saved_cards", state.savedCardsCount)
            .apply()
        _stateFlow.value = state
    }

    companion object {
        private const val KEY_RETURN_CARD_ID = "return_to_card_id"
        private val INSTANCES = Collections.synchronizedMap(WeakHashMap<Context, DailySessionRepository>())

        fun getInstance(context: Context): DailySessionRepository {
            val appCtx = context.applicationContext
            return synchronized(INSTANCES) {
                INSTANCES.getOrPut(appCtx) { DailySessionRepository(appCtx) }
            }
        }
    }
}
