package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.model.ThemeConfig
import com.example.ui.screens.WritingLabScreen
import com.example.ui.screens.plugins.ItalianArticleReaderWorkspace
import com.example.ui.screens.plugins.SocraticCageRoleplayWorkspace
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class E57Slice1ComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aud19_writingLabScreen_withoutTargetLanguage_rendersTargetLanguageEmptyState() {
        var navigatedToLanguages = false
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                WritingLabScreen(
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    draftText = "",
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
                    targetLanguageCode = null,
                    onGoToLanguageSettings = { navigatedToLanguages = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("target_language_empty_state").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("card_text_section").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("btn_go_to_study_language_settings").performClick()
        assertTrue(navigatedToLanguages)
    }

    @Test
    fun aud18_curatedPlugins_withoutTargetLanguage_renderTargetLanguageEmptyState() {
        val bridge = LexiCoreBridge(
            lemmas = emptyList(),
            dailySlots = emptyList(),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = null
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                androidx.compose.foundation.layout.Column {
                    ItalianArticleReaderWorkspace(bridge = bridge, currentTheme = ThemeConfig.Default)
                    SocraticCageRoleplayWorkspace(bridge = bridge, currentTheme = ThemeConfig.Default)
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("target_language_empty_state").fetchSemanticsNodes().size == 2)
    }
}
