package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.AppLanguage
import com.example.data.NavStyle
import com.example.data.UiPreferencesRepository
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.ConversaScreen
import com.example.ui.LexiTopBar
import com.example.ui.TopBarMode
import com.example.ui.components.LexiProviderSelector
import com.example.ui.theme.MyApplicationTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class DrawerPhase3E46Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun providerSelector_switchesProvidersAndModels_andDisablesWhenGenerating() {
        var configState by mutableStateOf(
            LLMConfig(
                provider = LLMProvider.GEMINI,
                geminiApiKey = "test-key",
                geminiSelectedModel = "gemini-2.5-flash"
            )
        )
        var isGeneratingState by mutableStateOf(false)
        var openSettingsCalled = false

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                LexiTopBar(
                    activeDocName = "Il Gattopardo",
                    solidCoverage = 20.0,
                    todayCoverage = 5.0,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onImportDocClick = {},
                    mode = TopBarMode.COMPACT,
                    contextTitle = "Conversa",
                    onOpenDrawer = {},
                    compactTrailingContent = {
                        LexiProviderSelector(
                            llmConfig = configState,
                            availableGeminiModels = listOf("gemini-2.5-flash", "gemini-2.5-pro"),
                            isGenerating = isGeneratingState,
                            theme = ThemeConfig.Default,
                            currentLanguage = AppLanguage.PT,
                            onSelectProvider = { p -> configState = configState.copy(provider = p) },
                            onSelectGeminiModel = { m -> configState = configState.copy(geminiSelectedModel = m) },
                            onOpenAiSettings = { openSettingsCalled = true }
                        )
                    }
                )
            }
        }
        composeRule.waitForIdle()

        val chip = composeRule.onNodeWithTag("chat_ai_status_chip")
        chip.assertIsDisplayed()
        assertTrue(chip.getUnclippedBoundsInRoot().height >= 47.9.dp)

        // Troca para Gemini Pro via sublista de modelos
        chip.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("provider_option_gemini").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("provider_gemini_model_gemini-2.5-pro").performClick()
        composeRule.waitForIdle()
        assertEquals(LLMProvider.GEMINI, configState.provider)
        assertEquals("gemini-2.5-pro", configState.geminiSelectedModel)

        // Troca para Ollama
        chip.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("provider_option_ollama").performClick()
        composeRule.waitForIdle()
        assertEquals(LLMProvider.OLLAMA, configState.provider)

        // Troca para Offline
        chip.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("provider_option_native").performClick()
        composeRule.waitForIdle()
        assertEquals(LLMProvider.NATIVE, configState.provider)

        // Durante geração ativa, clicar no chip não abre o dropdown
        isGeneratingState = true
        composeRule.waitForIdle()
        chip.performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("provider_option_custom").fetchSemanticsNodes().isEmpty())

        // Reabilita e abre configurações
        isGeneratingState = false
        composeRule.waitForIdle()
        chip.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("provider_option_settings").performClick()
        composeRule.waitForIdle()
        assertTrue(openSettingsCalled)
    }

    @Test
    fun chatInputAttachAndEditorialEmptyState_fitCleanlyOn360dp() {
        var messagesState by mutableStateOf<List<ChatMessage>>(emptyList())
        var attachClicked = false

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Box(modifier = Modifier.width(360.dp).height(700.dp)) {
                    ConversaScreen(
                        dailySlots = emptyList(),
                        messages = messagesState,
                        isListening = false,
                        isHandsFree = false,
                        speechRate = 1.0f,
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        targetLanguage = "it-IT",
                        onSpeechRateChange = {},
                        onToggleHandsFree = {},
                        onToggleListening = {},
                        onSendMessage = {},
                        onSpeakText = {},
                        onAskHint = {},
                        onOpenAddContent = { attachClicked = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Estado vazio editorial centralizado visível
        composeRule.onNodeWithTag("chat_empty_editorial_greeting").assertIsDisplayed()
        composeRule.onNodeWithText("Sobre o que vamos conversar hoje?").assertIsDisplayed()

        // Botão + >= 48dp e campo de texto >= 140dp em tela compacta de 360dp
        val attachBounds = composeRule.onNodeWithTag("chat_attach_button").getUnclippedBoundsInRoot()
        val inputBounds = composeRule.onNodeWithTag("conversa_text_input").getUnclippedBoundsInRoot()
        assertTrue(attachBounds.height >= 47.9.dp)
        assertTrue(attachBounds.width >= 47.9.dp)
        assertTrue("Campo de texto ficou com largura ${inputBounds.width} < 140dp", inputBounds.width >= 140.dp)

        composeRule.onNodeWithTag("chat_attach_button").performClick()
        composeRule.waitForIdle()
        assertTrue(attachClicked)

        // Com mensagens, estado vazio editorial desaparece
        messagesState = listOf(
            ChatMessage(
                id = "m1",
                sender = MessageSender.USER,
                text = "Ciao!"
            )
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_empty_editorial_greeting").assertDoesNotExist()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class DrawerPhase3MainActivityE46Test {

    @get:Rule
    val activityRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetToDefaultDrawer() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        UiPreferencesRepository.saveNavStyle(ctx, NavStyle.DRAWER)
    }

    @After
    fun restoreDefaultDrawer() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        UiPreferencesRepository.saveNavStyle(ctx, NavStyle.DRAWER)
    }

    @Test
    fun defaultDrawerModeHidesDock_topBarShowsNewChatAndProviderSelector_andAjustesSwitchesToDock() {
        activityRule.waitForIdle()

        // Padrão DRAWER: Dock oculto, TopBar exibe seletor + nova conversa (>= 48dp)
        activityRule.onNodeWithTag("lexi_bottom_dock_container").assertDoesNotExist()
        val providerChip = activityRule.onNodeWithTag("chat_ai_status_chip")
        val newChatBtn = activityRule.onNodeWithTag("top_bar_new_chat_button")
        providerChip.assertIsDisplayed()
        newChatBtn.assertIsDisplayed()
        assertTrue(providerChip.getUnclippedBoundsInRoot().height >= 47.9.dp)
        assertTrue(newChatBtn.getUnclippedBoundsInRoot().height >= 47.9.dp)

        // Abrir Drawer e navegar via tag canônica tab_button_ajustes
        activityRule.onNodeWithTag("chat_sessions_button").performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("tab_button_ajustes").performClick()
        activityRule.waitForIdle()

        // Navega para Aparência e alterna NAV_STYLE para DOCK verificando que Dock aparece (ADR 0038)
        activityRule.onNodeWithTag("settings_category_appearance").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("nav_style_dock_btn").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("lexi_bottom_dock_container").assertIsDisplayed()

        // Voltar para DRAWER oculta Dock novamente
        activityRule.onNodeWithTag("nav_style_drawer_btn").performScrollTo().performClick()
        activityRule.waitForIdle()
        activityRule.onNodeWithTag("lexi_bottom_dock_container").assertDoesNotExist()
    }
}
