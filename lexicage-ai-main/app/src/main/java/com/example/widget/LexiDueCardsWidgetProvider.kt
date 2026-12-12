package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.Immutable
import com.example.MainActivity
import com.example.R
import com.example.core.language.LanguageCatalog
import com.example.core.language.StudyLanguageSettings
import com.example.data.PluginRegistry
import com.example.data.local.LexiCageDatabase
import com.example.flashcards.FlashcardAdaptiveEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Immutable
data class DueCardsWidgetText(
    val title: String,
    val countLine: String,
    val subtitle: String
)

/**
 * Widget nativo da tela inicial exibindo `"N cards vencidos"` no idioma-alvo ativo
 * e abrindo os Flashcards diretamente no filtro `"Revisão Devida"` (D4 / RF-157).
 * Implementado sobre `AppWidgetProvider` + `RemoteViews` sem exigir alteração no `app/build.gradle.kts` (`BUR-14`).
 */
class LexiDueCardsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val targetCode = StudyLanguageSettings.getInstance(appContext).getTargetLanguageSync()
                val dueCount = if (targetCode == null) {
                    0
                } else {
                    val now = System.currentTimeMillis()
                    val todayEpoch = FlashcardAdaptiveEngine.epochDay(now)
                    LexiCageDatabase.getInstance(appContext).lemaDao().countDueActiveByLanguage(
                        language = targetCode,
                        now = now,
                        todayEpochDay = todayEpoch
                    )
                }
                val text = formatWidgetText(appContext, dueCount, targetCode)
                val launchIntent = buildLaunchIntent(appContext)
                val pendingIntent = PendingIntent.getActivity(
                    appContext,
                    WIDGET_REQUEST_CODE,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                for (widgetId in appWidgetIds) {
                    val views = RemoteViews(appContext.packageName, R.layout.widget_due_cards).apply {
                        setTextViewText(R.id.widget_due_cards_title, text.title)
                        setTextViewText(R.id.widget_due_cards_count, text.countLine)
                        setTextViewText(R.id.widget_due_cards_subtitle, text.subtitle)
                        setOnClickPendingIntent(R.id.widget_due_cards_root, pendingIntent)
                    }
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_PLUGIN_ID = "lexicage_open_plugin_id"
        const val EXTRA_FSRS_INITIAL_FILTER = "lexicage_fsrs_initial_filter"
        const val FILTER_DUE_REVIEW = "DUE_REVIEW"
        private const val WIDGET_REQUEST_CODE = 5104

        fun buildLaunchIntent(context: Context): Intent {
            return Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_PLUGIN_ID, PluginRegistry.PLUGIN_FLASHCARDS)
                putExtra(EXTRA_FSRS_INITIAL_FILTER, FILTER_DUE_REVIEW)
            }
        }

        fun formatWidgetText(
            context: Context,
            dueCount: Int,
            targetLanguageCode: String?
        ): DueCardsWidgetText {
            val normalized = LanguageCatalog.normalizeToBcp47(targetLanguageCode)
            val title = if (normalized != null) {
                context.getString(R.string.widget_due_cards_title, LanguageCatalog.nameOf(normalized))
            } else {
                context.getString(R.string.widget_due_cards_title_default)
            }
            val safeDue = dueCount.coerceAtLeast(0)
            val countLine = when {
                normalized == null -> context.getString(R.string.widget_due_cards_no_lang)
                safeDue == 1 -> context.getString(R.string.widget_due_cards_one)
                safeDue == 0 -> context.getString(R.string.widget_due_cards_none)
                else -> context.getString(R.string.widget_due_cards_count, safeDue)
            }
            val subtitle = context.getString(R.string.widget_due_cards_action)
            return DueCardsWidgetText(title = title, countLine = countLine, subtitle = subtitle)
        }

        fun requestRefresh(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext)
                val component = ComponentName(appContext, LexiDueCardsWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    val intent = Intent(appContext, LexiDueCardsWidgetProvider::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    appContext.sendBroadcast(intent)
                }
            }
        }
    }
}
