package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.example.data.AppLanguage
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.model.ThemeConfig
import com.example.ui.ConversaScreen
import com.example.ui.components.LexiGlassInputBar
import com.example.ui.components.resolveAiModelShortName
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class AntigravityComposerE48Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun resolveAiModelShortName_formatsAllProvidersSafely() {
        assertEquals(
            "2.5 Flash",
            resolveAiModelShortName(LLMConfig(provider = LLMProvider.GEMINI, geminiSelectedModel = "gemini-2.5-flash"))
        )
        assertEquals(
            "2.5 Pro",
            resolveAiModelShortName(LLMConfig(provider = LLMProvider.GEMINI, geminiSelectedModel = "gemini-2.5-pro"))
        )
        assertEquals(
            "gpt-4o-mini",
            resolveAiModelShortName(LLMConfig(provider = LLMProvider.CUSTOM_API, customPrimaryModel = "openai/gpt-4o-mini"))
        )
        assertNull(
            resolveAiModelShortName(LLMConfig(provider = LLMProvider.CUSTOM_API, customPrimaryModel = ""))
        )
        assertEquals(
            "qwen2.5:3b",
            resolveAiModelShortName(LLMConfig(provider = LLMProvider.OLLAMA, ollamaModel = "qwen2.5:3b"))
        )
        assertEquals(
            "Local",
            resolveAiModelShortName(LLMConfig(provider = LLMProvider.NATIVE))
        )
    }

    @Test
    fun twoTierComposer_on360dp_preservesFullWidthInputSelectorAndVoiceToSendMorph() {
        var configState by mutableStateOf(
            LLMConfig(
                provider = LLMProvider.GEMINI,
                geminiApiKey = "test-key",
                geminiSelectedModel = "gemini-2.5-flash"
            )
        )
        var isGeneratingState by mutableStateOf(false)
        var isListeningState by mutableStateOf(false)
        var isHandsFreeState by mutableStateOf(false)
        var sentMessage: String? = null
        var stoppedGeneration = false

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Box(modifier = Modifier.width(360.dp).height(700.dp)) {
                    ConversaScreen(
                        dailySlots = emptyList(),
                        messages = emptyList(),
                        isListening = isListeningState,
                        isHandsFree = isHandsFreeState,
                        isGenerating = isGeneratingState,
                        speechRate = 1.0f,
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        targetLanguage = "it-IT",
                        onSpeechRateChange = {},
                        onToggleHandsFree = { isHandsFreeState = !isHandsFreeState },
                        onToggleListening = { isListeningState = !isListeningState },
                        onSendMessage = { sentMessage = it },
                        onSpeakText = {},
                        onAskHint = {},
                        onStopGeneration = { stoppedGeneration = true },
                        llmConfig = configState,
                        availableGeminiModels = listOf("gemini-2.5-flash", "gemini-2.5-pro"),
                        onSelectProvider = { p -> configState = configState.copy(provider = p) },
                        onSelectGeminiModel = { m -> configState = configState.copy(geminiSelectedModel = m) }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Cartão duplo e campo de largura total (>= 260dp em 360dp)
        composeRule.onNodeWithTag("chat_composer_container").assertIsDisplayed()
        val inputBounds = composeRule.onNodeWithTag("conversa_text_input").getUnclippedBoundsInRoot()
        assertTrue("Esperava largura >= 260dp em 360dp, obtido ${inputBounds.width}", inputBounds.width >= 260.dp)

        // Andar 2: + (>= 48dp), seletor embutido (>= 48dp), microfone (>= 48dp) e botão circular hands-free (>= 48dp)
        val attachBounds = composeRule.onNodeWithTag("chat_attach_button").getUnclippedBoundsInRoot()
        val selectorBounds = composeRule.onNodeWithTag("chat_ai_status_chip").getUnclippedBoundsInRoot()
        val micBounds = composeRule.onNodeWithTag("push_to_talk_button").getUnclippedBoundsInRoot()
        val handsFreeBounds = composeRule.onNodeWithTag("hands_free_toggle_button").getUnclippedBoundsInRoot()
        assertTrue(attachBounds.width >= 47.9.dp && attachBounds.height >= 47.9.dp)
        assertTrue(selectorBounds.height >= 47.9.dp)
        assertTrue(micBounds.width >= 47.9.dp && micBounds.height >= 47.9.dp)
        assertTrue(handsFreeBounds.width >= 47.9.dp && handsFreeBounds.height >= 47.9.dp)

        // Troca de modelo via seletor embutido
        composeRule.onNodeWithText("2.5 Flash").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_ai_status_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("provider_option_gemini").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("provider_gemini_model_gemini-2.5-pro").performClick()
        composeRule.waitForIdle()
        assertEquals("gemini-2.5-pro", configState.geminiSelectedModel)
        composeRule.onNodeWithText("2.5 Pro").assertIsDisplayed()

        // Digitar texto faz morph para Enviar circular (>= 48dp) e envia limpando o campo
        composeRule.onNodeWithTag("conversa_text_input").performTextReplacement("Ciao, come stai?")
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("push_to_talk_button").fetchSemanticsNodes().isEmpty())
        val sendNode = composeRule.onNodeWithTag("conversa_send_button")
        sendNode.assertIsDisplayed()
        assertTrue(sendNode.getUnclippedBoundsInRoot().height >= 47.9.dp)
        sendNode.performClick()
        composeRule.waitForIdle()
        assertEquals("Ciao, come stai?", sentMessage)
        composeRule.onNodeWithTag("push_to_talk_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hands_free_toggle_button").assertIsDisplayed()

        // Estado isGenerating: botão Stop circular (>= 48dp) e seletor bloqueado
        isGeneratingState = true
        composeRule.waitForIdle()
        val stopNode = composeRule.onNodeWithTag("chat_stop_generation_button")
        stopNode.assertIsDisplayed()
        assertTrue(stopNode.getUnclippedBoundsInRoot().height >= 47.9.dp)
        composeRule.onNodeWithTag("chat_ai_status_chip").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("provider_option_custom").fetchSemanticsNodes().isEmpty())
        stopNode.performClick()
        composeRule.waitForIdle()
        assertTrue(stoppedGeneration)

        // Estado isListening: gravador waveform dentro do mesmo cartão
        isGeneratingState = false
        isListeningState = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_waveform_recorder").assertIsDisplayed()
    }

    @Test
    fun allSixThemes_andLexiGlassInputBar_renderCleanlyWithoutCollisions() {
        val themes = listOf(
            ThemeConfig.fromJson(ThemeConfig.CUPERTINO_PURE_LIGHT_JSON),
            ThemeConfig.fromJson(ThemeConfig.PARCHMENT_AMBER_LIGHT_JSON),
            ThemeConfig.fromJson(ThemeConfig.NORDIC_SAGE_LIGHT_JSON),
            ThemeConfig.fromJson(ThemeConfig.ESPRESSO_DARK_JSON),
            ThemeConfig.fromJson(ThemeConfig.MIDNIGHT_OBSIDIAN_DARK_JSON),
            ThemeConfig.fromJson(ThemeConfig.NORDIC_FOREST_DARK_JSON)
        )
        var themeIndex by mutableIntStateOf(0)
        var textState by mutableStateOf("")

        composeRule.setContent {
            val activeTheme = themes[themeIndex]
            MyApplicationTheme(themeConfig = activeTheme) {
                LexiGlassInputBar(
                    textInput = textState,
                    onTextInputChange = { textState = it },
                    onSendMessage = {},
                    isListening = false,
                    onToggleListening = {},
                    isHandsFree = false,
                    onToggleHandsFree = {},
                    theme = activeTheme,
                    currentLanguage = AppLanguage.PT
                )
            }
        }

        themes.indices.forEach { idx ->
            themeIndex = idx
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("conversa_text_input").assertIsDisplayed()
            composeRule.onNodeWithTag("push_to_talk_button").assertIsDisplayed()
            composeRule.onNodeWithTag("hands_free_toggle_button").assertIsDisplayed()
        }

        textState = "Testo pronto"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("conversa_send_button").assertIsDisplayed()
    }
}
