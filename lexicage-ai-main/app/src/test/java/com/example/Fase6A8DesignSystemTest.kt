package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.core.ocr.InkExport
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.ParetoAnalysisResult
import com.example.data.RetentionStats
import com.example.data.WritingPracticeMode
import com.example.data.local.DailyRetentionSnapshot
import com.example.data.ocr.OfflineOcrModelState
import com.example.model.GrammarCorrection
import com.example.model.StyleAdvice
import com.example.model.ThemeConfig
import com.example.model.WritingAnalysisResult
import com.example.ui.screens.CanvasStroke
import com.example.ui.screens.DrawingCanvas
import com.example.ui.screens.VocabularyProgressDashboard
import com.example.ui.screens.WritingLabScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Fase6A8DesignSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val darkTheme: ThemeConfig by lazy {
        ThemeConfig.fromJson(ThemeConfig.MIDNIGHT_OBSIDIAN_DARK_JSON)
    }

    private fun sampleAnalysis(): WritingAnalysisResult = WritingAnalysisResult(
        originalText = "Io andare al ristorante ieri.",
        correctedText = "Sono andato al ristorante ieri.",
        corrections = listOf(
            GrammarCorrection("Io andare", "Sono andato", "Use o passato prossimo no passado.")
        ),
        styleAdvices = listOf(
            StyleAdvice("Fluência", "Naturalidade", "Prefira passato prossimo para ações concluídas.")
        ),
        overallScore = 88,
        isHeuristic = false
    )

    private fun sampleSnapshots(): List<DailyRetentionSnapshot> = listOf(
        DailyRetentionSnapshot(
            snapshotKey = "it-IT_1",
            languageCode = "it-IT",
            dayLabel = "D-1",
            dayEpoch = 1L,
            newCount = 2,
            reviewingCount = 3,
            consolidatedCount = 4,
            masteredCount = 5,
            coveragePercent = 65.0
        ),
        DailyRetentionSnapshot(
            snapshotKey = "it-IT_2",
            languageCode = "it-IT",
            dayLabel = "Hoje",
            dayEpoch = 2L,
            newCount = 1,
            reviewingCount = 2,
            consolidatedCount = 5,
            masteredCount = 6,
            coveragePercent = 72.0
        )
    )

    @Test
    fun a8_writingLabScreen_preservesAllTags_lightAndDark() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        I18n.init(ctx)
        val uiPrefs = ctx.getSharedPreferences("lexicage_ui_prefs", Context.MODE_PRIVATE)
        uiPrefs.edit().clear().apply()

        val activeTheme = mutableStateOf(ThemeConfig.Default)
        val requiredTypedTags = listOf(
            "writing_mode_tip_popup",
            "writing_mode_tip_never_btn",
            "writing_open_settings_btn",
            "writing_mode_tip_ok_btn",
            "card_text_section",
            "input_draft_text",
            "chip_load_sample_writing",
            "voice_cage_bar",
            "button_voice_input",
            "button_analyze_writing",
            "writing_progress_drawer",
            "card_analysis_result",
            "button_apply_correction",
            "button_clear_analysis"
        )

        try {
            composeRule.setContent {
                val currentTheme = activeTheme.value
                MyApplicationTheme(themeConfig = currentTheme) {
                    WritingLabScreen(
                        theme = currentTheme,
                        currentLanguage = AppLanguage.PT,
                        draftText = "",
                        strokes = emptyList(),
                        canUndo = false,
                        canRedo = false,
                        analysisResult = sampleAnalysis(),
                        isPerformingOcr = false,
                        isAnalyzingWriting = false,
                        ocrNotice = null,
                        onUpdateDraftText = {},
                        onAddStroke = {},
                        onUndoStroke = {},
                        onRedoStroke = {},
                        onClearStrokes = {},
                        onConvertOcr = {},
                        onAnalyzeWriting = {},
                        onClearAnalysis = {},
                        writingPracticeMode = WritingPracticeMode.TYPED,
                        targetLanguageCode = "it-IT",
                        onOpenWritingSettings = {}
                    )
                }
            }

            listOf(ThemeConfig.Default, darkTheme).forEach { nextTheme ->
                activeTheme.value = nextTheme
                composeRule.waitForIdle()
                requiredTypedTags.forEach { tag ->
                    composeRule.onNodeWithTag(tag, useUnmergedTree = true).assertExists()
                }
            }
        } finally {
            uiPrefs.edit().clear().apply()
        }
    }

    @Test
    fun a8_writingLabHandwritingAndLateCounter_preserveTags() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        I18n.init(ctx)
        val uiPrefs = ctx.getSharedPreferences("lexicage_ui_prefs", Context.MODE_PRIVATE)
        uiPrefs.edit().putBoolean("writing_mode_tip_dismissed", true).apply()

        try {
            composeRule.setContent {
                MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                    WritingLabScreen(
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        draftText = "a".repeat(950),
                        strokes = emptyList(),
                        canUndo = false,
                        canRedo = false,
                        analysisResult = null,
                        isPerformingOcr = false,
                        isAnalyzingWriting = false,
                        ocrNotice = null,
                        onUpdateDraftText = {},
                        onAddStroke = {},
                        onUndoStroke = {},
                        onRedoStroke = {},
                        onClearStrokes = {},
                        onConvertOcr = {},
                        onAnalyzeWriting = {},
                        onClearAnalysis = {},
                        writingPracticeMode = WritingPracticeMode.TYPED,
                        targetLanguageCode = "it-IT"
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("writing_late_char_counter", useUnmergedTree = true).assertExists()
        } finally {
            uiPrefs.edit().clear().apply()
        }
    }

    @Test
    fun a8_vocabularyProgressDashboard_preservesAllTags_lightAndDark() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        I18n.init(ctx)
        val activeTheme = mutableStateOf(ThemeConfig.Default)

        composeRule.setContent {
            val currentTheme = activeTheme.value
            MyApplicationTheme(themeConfig = currentTheme) {
                VocabularyProgressDashboard(
                    paretoResult = ParetoAnalysisResult.Empty,
                    retentionStats = RetentionStats(
                        novasCount = 2,
                        emRevisaoCount = 3,
                        consolidadasCount = 4,
                        dominadasCount = 5,
                        totalCount = 14
                    ),
                    theme = currentTheme,
                    dailySnapshots = sampleSnapshots(),
                    targetLanguageCode = "it-IT",
                    onSyncOfflineToRoom = {}
                )
            }
        }

        listOf(ThemeConfig.Default, darkTheme).forEach { nextTheme ->
            activeTheme.value = nextTheme
            composeRule.waitForIdle()
            listOf(
                "vocabulary_progress_dashboard",
                "button_sync_offline_room",
                "chart_lexical_cage_evolution",
                "canvas_lexical_cage_d3",
                "cage_chart_day_D-1",
                "cage_chart_day_Hoje",
                "chart_retention_3_plus_2",
                "card_pareto_coverage"
            ).forEach { tag ->
                composeRule.onNodeWithTag(tag, useUnmergedTree = true).assertExists()
            }
        }
    }

    @Test
    fun a8_drawingCanvasAndInkExport_preserveTagsAndBlackOnWhiteOcr() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        I18n.init(ctx)

        val stroke = CanvasStroke(
            points = listOf(Offset(10f, 10f), Offset(60f, 40f)),
            strokeWidth = 6f,
            timestamps = listOf(100L, 140L)
        )
        val encoded = InkExport.exportStrokesHighResolutionBase64(listOf(stroke))
        assertTrue(encoded.isNotBlank())

        val activeTheme = mutableStateOf(ThemeConfig.Default)
        composeRule.setContent {
            val currentTheme = activeTheme.value
            MyApplicationTheme(themeConfig = currentTheme) {
                DrawingCanvas(
                    strokes = listOf(stroke),
                    onAddStroke = {},
                    onUndo = {},
                    onRedo = {},
                    onClear = {},
                    canUndo = true,
                    canRedo = true,
                    theme = currentTheme,
                    currentLanguage = AppLanguage.PT,
                    onExportAndPerformOcr = {},
                    isPerformingOcr = false,
                    lastTranscribedText = "ciao mondo",
                    ocrErrorNotice = "Erro de rede simulado",
                    onFocusDraftText = {},
                    isOcrOfflineBlocked = true,
                    offlineOcrModelState = OfflineOcrModelState.Unknown,
                    onDownloadOfflineOcrModel = {}
                )
            }
        }

        listOf(ThemeConfig.Default, darkTheme).forEach { nextTheme ->
            activeTheme.value = nextTheme
            composeRule.waitForIdle()
            listOf(
                "drawing_canvas_view",
                "button_pen_mode",
                "button_eraser_mode",
                "button_toggle_stylus_only",
                "button_toggle_ruled_lines",
                "button_undo",
                "button_redo",
                "button_clear",
                "button_convert_ocr",
                "button_download_offline_ocr_model",
                "card_ocr_success_feedback",
                "button_view_in_draft",
                "card_ocr_error_feedback"
            ).forEach { tag ->
                composeRule.onNodeWithTag(tag, useUnmergedTree = true).assertExists()
            }
        }
    }
}