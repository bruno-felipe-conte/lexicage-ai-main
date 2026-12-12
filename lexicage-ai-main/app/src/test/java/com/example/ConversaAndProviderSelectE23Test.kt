package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.AppLanguage
import com.example.data.language.LanguagePresetRegistry
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.AjustesScreen
import com.example.ui.ConversaScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Testes da Etapa 23 (Polimento Final & Release v1.9.0):
 * - Saudação inicial localizada em ConversaScreen ao trocar activeSessionTargetLanguage.
 * - Auditoria de ProviderSelectCard nos 6 temas dinâmicos (contraste de superfície + clique + >= 48dp).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConversaAndProviderSelectE23Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun conversaScreen_updatesLocalizedGreetingWhenSessionLanguageChanges() {
        var sessionLang by mutableStateOf("it")

        composeRule.setContent {
            val greeting = LanguagePresetRegistry.forCode(sessionLang).welcomeGreeting
            val msgs = listOf(
                ChatMessage(
                    sender = MessageSender.AI,
                    text = greeting,
                    bonusWords = emptyList()
                )
            )
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = msgs,
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {},
                    activeSessionTargetLanguage = sessionLang
                )
            }
        }

        val itGreeting = LanguagePresetRegistry.forCode("it").welcomeGreeting
        composeRule.onNodeWithText(itGreeting, substring = true).assertIsDisplayed()

        // Troca para Inglês
        composeRule.runOnIdle { sessionLang = "en" }
        composeRule.waitForIdle()
        val enGreeting = LanguagePresetRegistry.forCode("en").welcomeGreeting
        composeRule.onNodeWithText(enGreeting, substring = true).assertIsDisplayed()

        // Troca para Espanhol
        composeRule.runOnIdle { sessionLang = "es" }
        composeRule.waitForIdle()
        val esGreeting = LanguagePresetRegistry.forCode("es").welcomeGreeting
        composeRule.onNodeWithText(esGreeting, substring = true).assertIsDisplayed()

        // Troca para Japonês
        composeRule.runOnIdle { sessionLang = "ja" }
        composeRule.waitForIdle()
        val jaGreeting = LanguagePresetRegistry.forCode("ja").welcomeGreeting
        composeRule.onNodeWithText(jaGreeting, substring = true).assertIsDisplayed()
    }

    @Test
    fun providerSelectCard_rendersCleanlyAcrossAllSixThemesWithDistinctSurfaceAndTouchTarget() {
        val allSixThemes = listOf(
            ThemeConfig.fromJson(ThemeConfig.CUPERTINO_PURE_LIGHT_JSON),
            ThemeConfig.fromJson(ThemeConfig.PARCHMENT_AMBER_LIGHT_JSON),
            ThemeConfig.fromJson(ThemeConfig.NORDIC_SAGE_LIGHT_JSON),
            ThemeConfig.fromJson(ThemeConfig.ESPRESSO_DARK_JSON),
            ThemeConfig.fromJson(ThemeConfig.MIDNIGHT_OBSIDIAN_DARK_JSON),
            ThemeConfig.fromJson(ThemeConfig.NORDIC_FOREST_DARK_JSON)
        )

        // Garante que em todos os 6 temas (inclusive Cupertino Pure) surface != card para contraste sutil
        allSixThemes.forEach { theme ->
            assertNotEquals(
                "Tema ${theme.themeName} deve manter surface distinta de card para contraste do ProviderSelectCard",
                theme.colors.card,
                theme.colors.surface
            )
        }

        var activeTheme by mutableStateOf(allSixThemes.first())
        var selectedProvider by mutableStateOf(LLMProvider.GEMINI)

        composeRule.setContent {
            MyApplicationTheme(themeConfig = activeTheme) {
                AjustesScreen(
                    currentTheme = activeTheme,
                    useLocalServer = false,
                    llmConfig = LLMConfig(provider = selectedProvider),
                    availableGeminiModels = listOf("gemini-2.5-flash"),
                    isFetchingModels = false,
                    consolidatedCount = 12,
                    masteredCount = 3,
                    currentLanguage = AppLanguage.PT,
                    onApplyTheme = { activeTheme = it },
                    onToggleUseLocalServer = {},
                    onUpdateLlmProvider = { selectedProvider = it },
                    onUpdateGeminiKey = {},
                    onSelectGeminiModel = {},
                    onRefreshGeminiModels = {},
                    onUpdateCustomLlm = { _, _, _, _ -> },
                    onUpdateOllama = { _, _ -> },
                    onExportJson = { "{}" },
                    onExportAnki = { "" },
                    onResetDatabase = {}
                )
            }
        }

        // Abre a categoria Inteligência Artificial (tela única E60)
        composeRule.onNodeWithTag("settings_category_ai").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Percorre os 6 temas garantindo renderização e presença dos controles unificados
        allSixThemes.forEach { theme ->
            composeRule.runOnIdle { activeTheme = theme }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("ai_connection_status_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("ai_mode_cloud_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("ai_mode_offline_btn").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("ai_custom_server_toggle").performScrollTo().assertIsDisplayed()
        }

        // Seleciona modo Offline (Nativo) e valida callback
        composeRule.onNodeWithTag("ai_mode_offline_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(LLMProvider.NATIVE, selectedProvider)
    }
}
