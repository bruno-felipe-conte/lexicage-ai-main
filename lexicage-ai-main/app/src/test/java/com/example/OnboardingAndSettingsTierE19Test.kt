package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.AppLanguage
import com.example.data.StudyRhythmSnapshot
import com.example.model.ThemeConfig
import com.example.ui.AjustesTabTier
import com.example.ui.LexicoScreen
import com.example.ui.ajustesTierFor
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Testes da Etapa 19 (ADR 0018 / Onda UX-4):
 * - Classificação Preferências vs. Avançado em AjustesScreen (`ajustesTierFor`).
 * - Onboarding Relâmpago Inline (`quick_start_onboarding_card`) no estado vazio do LexicoScreen.
 */
@RunWith(RobolectricTestRunner::class)
class OnboardingAndSettingsTierE19Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ajustesTierFor separa Assistente IA de Preferencias e Dados`() {
        assertEquals(AjustesTabTier.ADVANCED, ajustesTierFor(0))    // Assistente IA
        assertEquals(AjustesTabTier.PREFERENCES, ajustesTierFor(1)) // Preferências
        assertEquals(AjustesTabTier.PREFERENCES, ajustesTierFor(2)) // Dados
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
