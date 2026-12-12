package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.core.tts.TtsSettingsRepository
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.data.diagnostics.SensitiveDataRedactor
import com.example.data.llm.OpenAiCompatLlmBackend
import com.example.data.plugins.AnkiNotionSyncManager
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.ui.screens.plugins.DialoghiContextualWorkspace
import com.example.ui.screens.plugins.GradedStorytellerWorkspace
import com.example.ui.screens.plugins.StorieFilosofiaWorkspace
import com.example.ui.theme.MyApplicationTheme
import okhttp3.OkHttpClient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class E57Slice3PluginsWcagPerfR8Test {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleSpanishLemma(): LemmaItem = LemmaItem(
        id = "lem_es_1",
        lemma = "camino",
        pos = "Substantivo",
        translation = "caminho",
        textShare = 2.0,
        globalUtility = 80,
        priorityScore = 60.0,
        tier = Tier.ESSENTIAL,
        retentionState = 1,
        variations = emptyList(),
        exampleSentence = "El camino es largo.",
        language = "es-ES"
    )

    @Test
    fun security_redactsHfAndGoogleOauthTokens_andValidatesHttpsWithHttpUrl() {
        val raw = "hf_SecretHuggingFaceToken123 ya29.a0AfH6SMFakeOAuthTokenValue"
        val redacted = SensitiveDataRedactor.redact(raw)
        assertFalse(redacted.contains("SecretHuggingFaceToken123"))
        assertFalse(redacted.contains("a0AfH6SMFakeOAuthTokenValue"))
        assertTrue(redacted.contains("hf_[REDACTED]"))
        assertTrue(redacted.contains("ya29.[REDACTED]"))

        assertFalse(OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl("https://"))
        assertFalse(OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl("http://evil.example.com/v1"))
        assertTrue(OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl("https://openrouter.ai/api/v1"))
        assertTrue(OpenAiCompatLlmBackend.isAllowedCustomEndpointUrl("http://10.0.2.2:11434"))

        assertFalse(TtsSettingsRepository.isValidProxyUrl("https://"))
        assertFalse(TtsSettingsRepository.isValidProxyUrl("http://remote-tts.example.com"))
        assertTrue(TtsSettingsRepository.isValidProxyUrl("https://tts.example.com"))

        assertTrue(AnkiNotionSyncManager.testWebhook(OkHttpClient(), "https://").isFailure)
        assertTrue(AnkiNotionSyncManager.testWebhook(OkHttpClient(), "http://example.com/hook").isFailure)
    }

    @Test
    fun storieFilosofia_showsEditorialEmptyStateForNonItalianLanguage() {
        val bridge = LexiCoreBridge(
            lemmas = listOf(sampleSpanishLemma()),
            dailySlots = listOf(sampleSpanishLemma()),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "es-ES"
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                StorieFilosofiaWorkspace(bridge = bridge, theme = ThemeConfig.Default)
            }
        }
        composeRule.onNodeWithTag("storie_non_italian_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText("Estúdio Clássico curado para italiano").assertIsDisplayed()
    }

    @Test
    fun dialoghi_showsTargetLanguageEmptyStateEvenWithLemmasWhenUnset() {
        val bridge = LexiCoreBridge(
            lemmas = listOf(sampleSpanishLemma()),
            dailySlots = listOf(sampleSpanishLemma()),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = null
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                DialoghiContextualWorkspace(bridge = bridge, theme = ThemeConfig.Default)
            }
        }
        composeRule.onNodeWithTag("target_language_empty_state").assertIsDisplayed()
    }

    @Test
    fun gradedStoryteller_initialStoryUsesActiveTargetLanguage() {
        val bridge = LexiCoreBridge(
            lemmas = listOf(sampleSpanishLemma()),
            dailySlots = listOf(sampleSpanishLemma()),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "es-ES"
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                GradedStorytellerWorkspace(bridge = bridge, currentTheme = ThemeConfig.Default)
            }
        }
        composeRule.onNodeWithText("Ouvir Conto (ES)").assertIsDisplayed()
    }
}
