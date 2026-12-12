package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Immutable
data class StudyRhythmSnapshot(
    val last7DaysActive: List<Boolean> = List(7) { false }, // índice 6 = hoje
    val daysStudiedLast7: Int = 0,
    val weeklyGoalDays: Int = 4,
    val dailyWordGoal: Int = 5,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val studiedToday: Boolean = false,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val daysSinceLastStudy: Int = 0
)

/**
 * Repositório leve e não-punitivo de Ritmo Semanal, Meta Diária Flexível e Lembrete Opt-in
 * (ADR 0017 / Onda UX-3 + E43 RF-96 Quiet Hours & Retomada Gentil). Não altera o schema Room.
 */
class StudyRhythmRepository(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _snapshot = MutableStateFlow(computeSnapshot())
    val snapshot: StateFlow<StudyRhythmSnapshot> = _snapshot.asStateFlow()

    fun recordStudyActivity(dayKey: String = todayKey()) {
        val current = loadActiveDays().toMutableSet()
        current.add(dayKey)
        // Mantém histórico compacto dos últimos 60 dias
        val pruned = current.sorted().takeLast(60).toSet()
        prefs.edit().putStringSet(KEY_ACTIVE_DAYS, pruned).apply()
        _snapshot.value = computeSnapshot(dayKey)
    }

    fun setDailyWordGoal(goal: Int) {
        val clamped = when {
            goal <= 3 -> 3
            goal <= 5 -> 5
            else -> 10
        }
        prefs.edit().putInt(KEY_DAILY_WORD_GOAL, clamped).apply()
        _snapshot.value = computeSnapshot()
    }

    fun setWeeklyGoalDays(days: Int) {
        val clamped = days.coerceIn(2, 7)
        prefs.edit().putInt(KEY_WEEKLY_GOAL_DAYS, clamped).apply()
        _snapshot.value = computeSnapshot()
    }

    fun setReminderEnabled(enabled: Boolean, hour: Int = _snapshot.value.reminderHour) {
        val safeHour = hour.coerceIn(6, 22)
        prefs.edit()
            .putBoolean(KEY_REMINDER_ENABLED, enabled)
            .putInt(KEY_REMINDER_HOUR, safeHour)
            .apply()
        _snapshot.value = computeSnapshot()
        com.example.core.study.DailyReviewReminderScheduler.scheduleOrCancel(
            context = appContext,
            enabled = enabled,
            hour = safeHour,
            minute = 0
        )
        runCatching {
            androidx.work.WorkManager.getInstance(appContext)
                .cancelUniqueWork("lexicage_daily_gentle_reminder")
        }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_QUIET_HOURS_ENABLED, enabled).apply()
        _snapshot.value = computeSnapshot()
    }

    fun hasStudiedOn(dayKey: String = todayKey()): Boolean = loadActiveDays().contains(dayKey)

    fun clearHistory() {
        prefs.edit().remove(KEY_ACTIVE_DAYS).apply()
        _snapshot.value = computeSnapshot()
    }

    fun refresh(referenceDayKey: String = todayKey()) {
        _snapshot.value = computeSnapshot(referenceDayKey)
    }

    private fun loadActiveDays(): Set<String> =
        prefs.getStringSet(KEY_ACTIVE_DAYS, emptySet()).orEmpty()

    private fun computeSnapshot(referenceDayKey: String = todayKey()): StudyRhythmSnapshot {
        val activeDays = loadActiveDays()
        val last7Keys = last7DayKeys(referenceDayKey)
        val flags = last7Keys.map { activeDays.contains(it) }
        val quietEnabled = prefs.getBoolean(KEY_QUIET_HOURS_ENABLED, true)
        val daysGap = computeDaysSinceLastStudy(activeDays, referenceDayKey)
        return StudyRhythmSnapshot(
            last7DaysActive = flags,
            daysStudiedLast7 = flags.count { it },
            weeklyGoalDays = prefs.getInt(KEY_WEEKLY_GOAL_DAYS, DEFAULT_WEEKLY_GOAL_DAYS).coerceIn(2, 7),
            dailyWordGoal = prefs.getInt(KEY_DAILY_WORD_GOAL, DEFAULT_DAILY_WORD_GOAL),
            reminderEnabled = prefs.getBoolean(KEY_REMINDER_ENABLED, false),
            reminderHour = prefs.getInt(KEY_REMINDER_HOUR, DEFAULT_REMINDER_HOUR).coerceIn(6, 22),
            studiedToday = activeDays.contains(referenceDayKey),
            quietHoursEnabled = quietEnabled,
            quietStartHour = DEFAULT_QUIET_START_HOUR,
            quietEndHour = DEFAULT_QUIET_END_HOUR,
            daysSinceLastStudy = daysGap
        )
    }

    companion object {
        private const val PREFS_NAME = "lexicage_study_rhythm_prefs"
        private const val KEY_ACTIVE_DAYS = "active_study_days"
        private const val KEY_WEEKLY_GOAL_DAYS = "weekly_goal_days"
        private const val KEY_DAILY_WORD_GOAL = "daily_word_goal"
        private const val KEY_REMINDER_ENABLED = "reminder_enabled"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_QUIET_HOURS_ENABLED = "quiet_hours_enabled"

        const val DEFAULT_WEEKLY_GOAL_DAYS = 4
        const val DEFAULT_DAILY_WORD_GOAL = 5
        const val DEFAULT_REMINDER_HOUR = 20
        const val DEFAULT_QUIET_START_HOUR = 22
        const val DEFAULT_QUIET_END_HOUR = 7

        fun isWithinQuietHours(
            hourOfDay: Int,
            startHour: Int = DEFAULT_QUIET_START_HOUR,
            endHour: Int = DEFAULT_QUIET_END_HOUR
        ): Boolean {
            val h = ((hourOfDay % 24) + 24) % 24
            return if (startHour > endHour) {
                h >= startHour || h < endHour
            } else if (startHour < endHour) {
                h in startHour until endHour
            } else {
                false
            }
        }

        internal fun computeDaysSinceLastStudy(
            activeDays: Set<String>,
            referenceDayKey: String
        ): Int {
            if (activeDays.isEmpty() || activeDays.contains(referenceDayKey)) return 0
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val refMs = runCatching { fmt.parse(referenceDayKey)?.time }.getOrNull() ?: return 0
            val latestDay = activeDays.filter { it <= referenceDayKey }.maxOrNull() ?: return 0
            val latestMs = runCatching { fmt.parse(latestDay)?.time }.getOrNull() ?: return 0
            val diffDays = ((refMs - latestMs) / 86_400_000L).toInt()
            return diffDays.coerceAtLeast(0)
        }

        fun todayKey(): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return fmt.format(Calendar.getInstance().time)
        }

        internal fun last7DayKeys(referenceDayKey: String): List<String> {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val baseDate = runCatching { fmt.parse(referenceDayKey) }.getOrNull()
                ?: Calendar.getInstance().time
            val cal = Calendar.getInstance().apply { time = baseDate }
            val result = ArrayList<String>(7)
            for (offset in 6 downTo 0) {
                val copy = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
                result.add(fmt.format(copy.time))
            }
            return result
        }
    }
}
