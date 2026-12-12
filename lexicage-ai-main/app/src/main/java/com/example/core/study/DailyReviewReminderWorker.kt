package com.example.core.study

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.core.language.LanguageCatalog
import com.example.core.language.StudyLanguageSettings
import com.example.data.StudyRhythmRepository
import com.example.data.local.LexiCageDatabase
import com.example.flashcards.FlashcardAdaptiveEngine
import com.example.widget.LexiDueCardsWidgetProvider
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Worker WorkManager de lembrete diário de revisão FSRS (Parte C / C8).
 * - Conta somente cards ativos e vencidos do idioma-alvo configurado.
 * - Exige POST_NOTIFICATIONS no Android 13+.
 * - Não dispara notificação se não houver idioma configurado ou se `dueCount == 0`.
 */
class DailyReviewReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val targetLang = LanguageCatalog.normalizeToBcp47(
            StudyLanguageSettings.getInstance(applicationContext).getTargetLanguage()
        ) ?: return Result.success()

        val hasPermission = hasNotificationPermission(applicationContext)
        val rhythmSnap = runCatching { StudyRhythmRepository(applicationContext).snapshot.value }.getOrNull()
        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val isQuietHour = rhythmSnap != null &&
            rhythmSnap.quietHoursEnabled &&
            StudyRhythmRepository.isWithinQuietHours(
                hourOfDay = currentHour,
                startHour = rhythmSnap.quietStartHour,
                endHour = rhythmSnap.quietEndHour
            )
        val db = LexiCageDatabase.getInstance(applicationContext)
        val now = System.currentTimeMillis()
        val dueCount = db.lemaDao().countDueActiveByLanguage(
            language = targetLang,
            now = now,
            todayEpochDay = FlashcardAdaptiveEngine.epochDay(now)
        )

        if (!evaluateReminderDecision(
                targetLanguage = targetLang,
                dueCount = dueCount,
                hasPermission = hasPermission,
                isQuietHour = isQuietHour
            )
        ) {
            return Result.success()
        }

        runCatching {
            ensureChannel(applicationContext)
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return Result.success()
            val pendingIntent = buildLaunchPendingIntent(applicationContext)
            val langName = LanguageCatalog.nameOf(targetLang)
            val title = applicationContext.getString(R.string.notification_due_title)
            val body = applicationContext.getString(R.string.notification_due_body, dueCount, langName)
            val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            nm.notify(NOTIFICATION_ID, notification)
        }
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "lexicage_daily_review"
        const val UNIQUE_WORK_NAME = "lexicage_daily_review_reminder"
        private const val NOTIFICATION_ID = 50_008
        private const val REMINDER_REQUEST_CODE = 50_009

        fun buildLaunchPendingIntent(context: Context): PendingIntent {
            val launchIntent = LexiDueCardsWidgetProvider.buildLaunchIntent(context)
            return PendingIntent.getActivity(
                context,
                REMINDER_REQUEST_CODE,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun evaluateReminderDecision(
            targetLanguage: String?,
            dueCount: Int,
            hasPermission: Boolean,
            isQuietHour: Boolean = false
        ): Boolean {
            return !targetLanguage.isNullOrBlank() && dueCount > 0 && hasPermission && !isQuietHour
        }

        fun hasNotificationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        internal fun computeInitialDelayMillis(
            hour: Int,
            minute: Int,
            nowMillis: Long = System.currentTimeMillis()
        ): Long {
            val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val next = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
                set(Calendar.MINUTE, minute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now.timeInMillis) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            return (next.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.notification_due_channel_name),
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = context.getString(R.string.notification_due_channel_desc)
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }
    }
}

object DailyReviewReminderScheduler {
    fun scheduleOrCancel(
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int
    ): Boolean {
        val wm = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() ?: return false
        return if (!enabled) {
            runCatching { wm.cancelUniqueWork(DailyReviewReminderWorker.UNIQUE_WORK_NAME) }
            true
        } else {
            runCatching {
                val delayMs = DailyReviewReminderWorker.computeInitialDelayMillis(hour, minute)
                val request = PeriodicWorkRequestBuilder<DailyReviewReminderWorker>(24, TimeUnit.HOURS)
                    .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                    .addTag(DailyReviewReminderWorker.UNIQUE_WORK_NAME)
                    .build()
                wm.enqueueUniquePeriodicWork(
                    DailyReviewReminderWorker.UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
                )
                true
            }.getOrDefault(false)
        }
    }
}
