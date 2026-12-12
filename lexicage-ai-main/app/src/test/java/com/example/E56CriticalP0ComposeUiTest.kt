package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.ui.screens.plugins.FSRSFlashcardsWorkspace
import com.example.ui.screens.plugins.ImitazioneShadowingWorkspace
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class E56CriticalP0ComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aud04_spellingAlmostBadge_remainsVisibleAfterFlip() {
        val sample = LemmaItem(
            id = "lem_spell_1",
            lemma = "conoscere",
            pos = "Verbo",
            translation = "conhecer",
            textShare = 1.0,
            globalUtility = 80,
            priorityScore = 80.0,
            tier = Tier.ESSENTIAL,
            retentionState = 1,
            variations = emptyList(),
            exampleSentence = "Voglio conoscere Milano.",
            dueAt = System.currentTimeMillis() - 1_000L,
            repetitions = 1,
            stability = 3.0,
            difficulty = 5.0
        )
        val bridge = LexiCoreBridge(
            lemmas = listOf(sample),
            dailySlots = listOf(sample),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "it-IT",
            isPluginInstalled = { true }
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                FSRSFlashcardsWorkspace(
                    bridge = bridge,
                    theme = ThemeConfig.Default
                )
            }
        }

        composeRule.onNodeWithText("Escrita", substring = true).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fsrs_spelling_input").performScrollTo().performTextInput("conoscer")
        composeRule.onNodeWithTag("btn_fsrs_validate_spelling").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("fsrs_spelling_almost_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fsrs_suggested_rating_hint").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aud11_imitazioneInEnglishDoesNotDivideByZero() {
        val bridge = LexiCoreBridge(
            lemmas = emptyList(),
            dailySlots = emptyList(),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "en-US",
            isPluginInstalled = { true }
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ImitazioneShadowingWorkspace(bridge = bridge, theme = ThemeConfig.Default)
            }
        }
        composeRule.onNodeWithTag("imitazione_empty_state").assertIsDisplayed()
    }

    @Test
    fun aud16_themeLightIgnoresDarkSystemSetting() {
        var resolvedBg = androidx.compose.ui.graphics.Color.Unspecified
        composeRule.setContent {
            MyApplicationTheme(
                themeConfig = ThemeConfig.Default,
                darkTheme = true
            ) {
                resolvedBg = MaterialTheme.colorScheme.background
            }
        }
        composeRule.waitForIdle()
        assertEquals(ThemeConfig.Default.colors.background, resolvedBg)
    }
}
