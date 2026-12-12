package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.AppLanguage
import com.example.data.StudyRhythmSnapshot
import com.example.model.ThemeConfig
import com.example.ui.LexicoScreen
import com.example.ui.ajustes.ADVANCED_GROUP_SETTINGS_CATEGORIES
import com.example.ui.ajustes.PRIMARY_SETTINGS_CATEGORIES
import com.example.ui.ajustes.SettingsCategory
import com.example.ui.ajustes.isPrimary
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Testes da Etapa 19 (ADR 0018 / Onda UX-4), atualizados no P14:
 * - Ajustes achatado: sem camadas Preferências/Avançado (`AjustesTabTier` removido);
 *   5 categorias principais + Dados no grupo recolhível "Avançado".
 * - Onboarding Relâmpago Inline (`quick_start_onboarding_card`) no estado vazio do LexicoScreen.
 */
@RunWith(RobolectricTestRunner::class)
class OnboardingAndSettingsTierE19Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ajustes achatado tem 5 categorias principais e Dados no grupo Avancado`() {
        assertEquals(
            listOf(
                SettingsCategory.PRACTICE,
                SettingsCategory.LANGUAGES,
                SettingsCategory.AI_TUTOR,
                SettingsCategory.VOICE_AUDIO,
                SettingsCategory.APPEARANCE
            ),
            PRIMARY_SETTINGS_CATEGORIES
        )
        assertEquals(listOf(SettingsCategory.DATA), ADVANCED_GROUP_SETTINGS_CATEGORIES)
        assertFalse(SettingsCategory.DATA.isPrimary)
        // Toda categoria continua alcançável pela raiz (nenhuma fica órfã).
        assertEquals(
            SettingsCategory.entries.toSet(),
            (PRIMARY_SETTINGS_CATEGORIES + ADVANCED_GROUP_SETTINGS_CATEGORIES).toSet()
        )
    }

    @Test
    fun `QuickStartOnboardingCard renderiza no estado vazio e permite selecionar meta diaria`() {
        var selectedGoal = 5
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                LexicoScreen(
                    lemmas = emptyList(),
                    dailySlots = emptyList(),
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    targetLanguageCode = "it-IT",
                    onSpeakText = {},
                    onConfirmReviewSuccess = {},
                    onConfirmReviewForgot = {},
                    onMarkMastered = {},
                    onRestoreLemma = {},
                    studyRhythm = StudyRhythmSnapshot(dailyWordGoal = selectedGoal),
                    onUpdateDailyWordGoal = { selectedGoal = it }
                )
            }
        }

        composeRule.onNodeWithTag("quick_start_onboarding_card").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_goal_chip_10").performClick()
        assertEquals(10, selectedGoal)
    }
}
