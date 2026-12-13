package com.example.core.study

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Collections
import java.util.WeakHashMap

enum class CorrectionRigor(val labelPt: String) {
    NONE("Nenhuma"),
    SEVERE_ONLY("Só graves"),
    ALL("Tudo"),
    END_ONLY("Só no final")
}

enum class ResponseLength(val labelPt: String) {
    SHORT("Curta"),
    MEDIUM("Média"),
    LONG("Longa")
}

enum class ChatConversationMode(val labelPt: String) {
    FREE("Livre"),
    DOCUMENT_DEBATE("Debate do documento"),
    ROLEPLAY("Roleplay situacional")
}

@Immutable
data class StudyPreferences(
    val newCardsPerDay: Int = 10,
    val reviewsPerDay: Int = 100,
    val desiredRetention: Double = 0.90,
    val dailyReminderEnabled: Boolean = false,
    val dailyReminderHour: Int = 20,
    val dailyReminderMinute: Int = 0,
    val correctionRigor: CorrectionRigor = CorrectionRigor.ALL,
    val responseLength: ResponseLength = ResponseLength.MEDIUM,
    val manualCefrLevel: String = "AUTO",
    val conversationMode: ChatConversationMode = ChatConversationMode.FREE,
    val roleplayScenarioId: String = "",
    val globalShowTranslations: Boolean = false
)

/**
 * Preferências pedagógicas e limites FSRS da Parte C (E50 / unificação E60).
 * Combina DataStore Preferences com cache síncrono em SharedPreferences
 * para atualização instantânea de UI e isolamento seguro em Robolectric.
 */
class StudyPreferencesRepository private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> }
    )

    private val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = scope,
        produceFile = { appContext.preferencesDataStoreFile("lexicage_study_prefs") }
    )

    private val syncPrefs = appContext.getSharedPreferences(
        "lexicage_study_prefs_sync",
        Context.MODE_PRIVATE
    )

    private val _preferencesFlow = MutableStateFlow(loadFromSyncPrefs())
    val preferencesFlow: StateFlow<StudyPreferences> = _preferencesFlow.asStateFlow()

    init {
        migrateLegacyRhythmReminderIfNeeded()
    }

    val current: StudyPreferences
        get() = _preferencesFlow.value

    private fun loadFromSyncPrefs(): StudyPreferences {
        return StudyPreferences(
            newCardsPerDay = syncPrefs.getInt(K_NEW_PER_DAY, 10).coerceIn(1, 200),
            reviewsPerDay = syncPrefs.getInt(K_REVIEWS_PER_DAY, 100).coerceIn(5, 1000),
            desiredRetention = syncPrefs.getString(K_DESIRED_RETENTION, "0.90")
                ?.toDoubleOrNull()
                ?.coerceIn(0.85, 0.95) ?: 0.90,
            dailyReminderEnabled = syncPrefs.getBoolean(K_REMINDER_ENABLED, false),
            dailyReminderHour = syncPrefs.getInt(K_REMINDER_HOUR, 20).coerceIn(0, 23),
            dailyReminderMinute = syncPrefs.getInt(K_REMINDER_MINUTE, 0).coerceIn(0, 59),
            correctionRigor = parseEnum(syncPrefs.getString(K_CORRECTION_RIGOR, null), CorrectionRigor.ALL),
            responseLength = parseEnum(syncPrefs.getString(K_RESPONSE_LENGTH, null), ResponseLength.MEDIUM),
            manualCefrLevel = syncPrefs.getString(K_MANUAL_CEFR, "AUTO")?.takeIf { it.isNotBlank() } ?: "AUTO",
            conversationMode = parseEnum(syncPrefs.getString(K_CHAT_MODE, null), ChatConversationMode.FREE),
            roleplayScenarioId = syncPrefs.getString(K_ROLEPLAY_ID, "").orEmpty(),
            globalShowTranslations = syncPrefs.getBoolean(K_GLOBAL_TRANSLATIONS, false)
        )
    }

    private fun migrateLegacyRhythmReminderIfNeeded() {
        if (syncPrefs.getBoolean(K_MIGRATED_LEGACY_RHYTHM_REMINDER, false)) return
        runCatching {
            if (!syncPrefs.contains(K_REMINDER_ENABLED)) {
                val legacyPrefs = appContext.getSharedPreferences("lexicage_study_rhythm", Context.MODE_PRIVATE)
                if (legacyPrefs.contains("reminder_enabled")) {
                    val legacyEnabled = legacyPrefs.getBoolean("reminder_enabled", false)
                    val legacyHour = legacyPrefs.getInt("reminder_hour", 20).coerceIn(0, 23)
                    setDailyReminder(enabled = legacyEnabled, hour = legacyHour, minute = 0)
                    if (legacyEnabled) {
                        DailyReviewReminderScheduler.scheduleOrCancel(
                            context = appContext,
                            enabled = true,
                            hour = legacyHour,
                            minute = 0
                        )
                    }
                }
            }
            runCatching {
                androidx.work.WorkManager.getInstance(appContext)
                    .cancelUniqueWork(LEGACY_GENTLE_REMINDER_WORK_NAME)
            }
            syncPrefs.edit().putBoolean(K_MIGRATED_LEGACY_RHYTHM_REMINDER, true).apply()
        }
    }

    private fun <T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return fallback.declaringJavaClass.enumConstants?.firstOrNull { it.name == raw } ?: fallback
    }

    private fun commit(transform: (StudyPreferences) -> StudyPreferences) {
        val updated = transform(_preferencesFlow.value).let { p ->
            p.copy(
                newCardsPerDay = p.newCardsPerDay.coerceIn(1, 200),
                reviewsPerDay = p.reviewsPerDay.coerceIn(5, 1000),
                desiredRetention = p.desiredRetention.coerceIn(0.85, 0.95),
                dailyReminderHour = p.dailyReminderHour.coerceIn(0, 23),
                dailyReminderMinute = p.dailyReminderMinute.coerceIn(0, 59),
                manualCefrLevel = p.manualCefrLevel.trim().uppercase().takeIf {
                    it in setOf("AUTO", "A1", "A2", "B1", "B2", "C1")
                } ?: "AUTO"
            )
        }
        _preferencesFlow.value = updated
        syncPrefs.edit()
            .putInt(K_NEW_PER_DAY, updated.newCardsPerDay)
            .putInt(K_REVIEWS_PER_DAY, updated.reviewsPerDay)
            .putString(K_DESIRED_RETENTION, updated.desiredRetention.toString())
            .putBoolean(K_REMINDER_ENABLED, updated.dailyReminderEnabled)
            .putInt(K_REMINDER_HOUR, updated.dailyReminderHour)
            .putInt(K_REMINDER_MINUTE, updated.dailyReminderMinute)
            .putString(K_CORRECTION_RIGOR, updated.correctionRigor.name)
            .putString(K_RESPONSE_LENGTH, updated.responseLength.name)
            .putString(K_MANUAL_CEFR, updated.manualCefrLevel)
            .putString(K_CHAT_MODE, updated.conversationMode.name)
            .putString(K_ROLEPLAY_ID, updated.roleplayScenarioId)
            .putBoolean(K_GLOBAL_TRANSLATIONS, updated.globalShowTranslations)
            .apply()
        scope.launch {
            runCatching {
                dataStore.edit { prefs ->
                    prefs[KEY_NEW_PER_DAY] = updated.newCardsPerDay
                    prefs[KEY_REVIEWS_PER_DAY] = updated.reviewsPerDay
                    prefs[KEY_DESIRED_RETENTION] = updated.desiredRetention
                    prefs[KEY_REMINDER_ENABLED] = updated.dailyReminderEnabled
                    prefs[KEY_REMINDER_HOUR] = updated.dailyReminderHour
                    prefs[KEY_REMINDER_MINUTE] = updated.dailyReminderMinute
                    prefs[KEY_CORRECTION_RIGOR] = updated.correctionRigor.name
                    prefs[KEY_RESPONSE_LENGTH] = updated.responseLength.name
                    prefs[KEY_MANUAL_CEFR] = updated.manualCefrLevel
                    prefs[KEY_CHAT_MODE] = updated.conversationMode.name
                    prefs[KEY_ROLEPLAY_ID] = updated.roleplayScenarioId
                    prefs[KEY_GLOBAL_TRANSLATIONS] = updated.globalShowTranslations
                }
            }
        }
    }

    fun setNewCardsPerDay(value: Int) = commit { it.copy(newCardsPerDay = value) }
    fun setReviewsPerDay(value: Int) = commit { it.copy(reviewsPerDay = value) }
    fun setDesiredRetention(value: Double) = commit { it.copy(desiredRetention = value) }
    fun setDailyReminder(enabled: Boolean, hour: Int = current.dailyReminderHour, minute: Int = current.dailyReminderMinute) =
        commit { it.copy(dailyReminderEnabled = enabled, dailyReminderHour = hour, dailyReminderMinute = minute) }
    fun setCorrectionRigor(rigor: CorrectionRigor) = commit { it.copy(correctionRigor = rigor) }
    fun setResponseLength(length: ResponseLength) = commit { it.copy(responseLength = length) }
    fun setManualCefrLevel(level: String) = commit { it.copy(manualCefrLevel = level) }
    fun setConversationMode(mode: ChatConversationMode, scenarioId: String = current.roleplayScenarioId) =
        commit { it.copy(conversationMode = mode, roleplayScenarioId = scenarioId) }
    fun setGlobalShowTranslations(show: Boolean) = commit { it.copy(globalShowTranslations = show) }

    suspend fun resetForTest() {
        syncPrefs.edit().clear().apply()
        _preferencesFlow.value = StudyPreferences()
        runCatching { dataStore.edit { it.clear() } }
    }

    companion object {
        private const val LEGACY_GENTLE_REMINDER_WORK_NAME = "lexicage_daily_gentle_reminder"
        private const val K_MIGRATED_LEGACY_RHYTHM_REMINDER = "migrated_legacy_rhythm_reminder_v1"
        private const val K_NEW_PER_DAY = "new_per_day"
        private const val K_REVIEWS_PER_DAY = "reviews_per_day"
        private const val K_DESIRED_RETENTION = "desired_retention"
        private const val K_REMINDER_ENABLED = "reminder_enabled"
        private const val K_REMINDER_HOUR = "reminder_hour"
        private const val K_REMINDER_MINUTE = "reminder_minute"
        private const val K_CORRECTION_RIGOR = "correction_rigor"
        private const val K_RESPONSE_LENGTH = "response_length"
        private const val K_MANUAL_CEFR = "manual_cefr"
        private const val K_CHAT_MODE = "chat_mode"
        private const val K_ROLEPLAY_ID = "roleplay_id"
        private const val K_GLOBAL_TRANSLATIONS = "global_translations"

        private val KEY_NEW_PER_DAY = intPreferencesKey(K_NEW_PER_DAY)
        private val KEY_REVIEWS_PER_DAY = intPreferencesKey(K_REVIEWS_PER_DAY)
        private val KEY_DESIRED_RETENTION = doublePreferencesKey(K_DESIRED_RETENTION)
        private val KEY_REMINDER_ENABLED = booleanPreferencesKey(K_REMINDER_ENABLED)
        private val KEY_REMINDER_HOUR = intPreferencesKey(K_REMINDER_HOUR)
        private val KEY_REMINDER_MINUTE = intPreferencesKey(K_REMINDER_MINUTE)
        private val KEY_CORRECTION_RIGOR = stringPreferencesKey(K_CORRECTION_RIGOR)
        private val KEY_RESPONSE_LENGTH = stringPreferencesKey(K_RESPONSE_LENGTH)
        private val KEY_MANUAL_CEFR = stringPreferencesKey(K_MANUAL_CEFR)
        private val KEY_CHAT_MODE = stringPreferencesKey(K_CHAT_MODE)
        private val KEY_ROLEPLAY_ID = stringPreferencesKey(K_ROLEPLAY_ID)
        private val KEY_GLOBAL_TRANSLATIONS = booleanPreferencesKey(K_GLOBAL_TRANSLATIONS)

        private val INSTANCES = Collections.synchronizedMap(WeakHashMap<Context, StudyPreferencesRepository>())

        fun getInstance(context: Context): StudyPreferencesRepository {
            val appCtx = context.applicationContext
            return synchronized(INSTANCES) {
                INSTANCES.getOrPut(appCtx) {
                    StudyPreferencesRepository(appCtx).also { it.migrateLegacyRhythmReminderIfNeeded() }
                }
            }
        }
    }
}
