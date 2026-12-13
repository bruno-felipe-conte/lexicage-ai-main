package com.example

import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import com.example.core.tts.TtsSettings
import com.example.core.tts.TtsState
import com.example.data.AppLanguage
import com.example.data.TetrisBackgroundStyle
import com.example.data.TetrisBoardSize
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMProvider
import com.example.data.tetris.TetrisBoardState
import com.example.data.tetris.VocabTetrisEngine
import com.example.model.ChatMessage
import com.example.model.ConversationWordStats
import com.example.model.LemmaItem
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.AjustesScreen
import com.example.ui.ConversaScreen
import com.example.ui.ajustes.VoiceBasicSettingsCardContent
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class E59ConversationTetrisAndUiHygieneTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rf188_voiceBasicSettingsCardContent_hidesPiperWithoutSherpaRuntime() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                VoiceBasicSettingsCardContent(
                    context = context,
                    currentTheme = ThemeConfig.Default,
                    settings = TtsSettings(),
                    state = TtsState(),
                    activeStudyLocale = "it-IT",
                    onSelectMode = {},
                    onSpeedChange = {},
                    onDownloadPiper = {},
                    onRemovePiper = {},
                    onTestVoice = {},
                    onStopVoice = {},
                    onOpenVoiceAdvanced = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("voice_settings_basic_card").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("tts_piper_download_btn").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("tts_piper_runtime_notice").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun rf189_and_rf190_practiceCategory_removesDuplicateReminderSwitch_andTetrisAppearanceHasSubtitles() {
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AjustesScreen(
                    currentTheme = ThemeConfig.Default,
                    useLocalServer = false,
                    llmConfig = LLMConfig(provider = LLMProvider.GEMINI),
                    availableGeminiModels = emptyList(),
                    isFetchingModels = false,
                    consolidatedCount = 12,
                    masteredCount = 3,
                    currentLanguage = AppLanguage.PT,
                    onApplyTheme = {},
                    onToggleUseLocalServer = {},
                    onUpdateLlmProvider = {},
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
        composeRule.waitForIdle()

        // Entra em Prática: switch duplicado ausente, lembrete único FSRS e meta diária mantida
        composeRule.onNodeWithTag("settings_category_practice").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("study_rhythm_settings_card").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("switch_daily_reminder_enabled").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("switch_fsrs_daily_reminder").performScrollTo().assertIsDisplayed()

        // Volta e entra em Aparência: confere rótulos sem reticências e opção Translúcido
        composeRule.onNodeWithTag("settings_category_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_appearance").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tetris_appearance_slot_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("8×8 · 16 palavras").assertIsDisplayed()
        composeRule.onNodeWithTag("tetris_bg_translucent_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun rf191_singleOverlayRule_sessionTabs_popoverWithoutSpeed_replyHintButton_andConnectedProvidersOnly() {
        val board = sampleBoard()
        val aiMsg = ChatMessage(
            id = "ai1",
            sender = MessageSender.AI,
            text = "Ciao! Come va oggi?\n\nVuoi parlare di musica?",
            replyTranslation = "Oi! Como vai hoje?\n\nQuer falar de música?",
            timestamp = 2000L
        )
        val userMsg = ChatMessage(
            id = "u1",
            sender = MessageSender.USER,
            text = "Ciao tutor!",
            timestamp = 1000L
        )
        val targets = listOf(
            LemmaItem(
                id = "l1",
                lemma = "fiducia",
                pos = "Sostantivo",
                translation = "confiança",
                textShare = 1.0,
                globalUtility = 80,
                priorityScore = 80.0,
                tier = com.example.model.Tier.ESSENTIAL,
                retentionState = 1,
                variations = emptyList(),
                exampleSentence = "Ho fiducia in te.",
                language = "it-IT"
            )
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = targets,
                    dailyTargetLemmas = targets,
                    messages = listOf(userMsg, aiMsg),
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    targetLanguage = "it-IT",
                    activeSessionTargetLanguage = "it-IT",
                    effectiveCefrLevel = "A1",
                    conversationWordStats = ConversationWordStats(userWords = 2, aiWords = 7, totalWords = 9),
                    llmConfig = LLMConfig(
                        provider = LLMProvider.GEMINI,
                        geminiApiKey = "AIzaTestOnlyKey1234567890",
                        geminiSelectedModel = "gemini-2.5-flash"
                    ),
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {},
                    tetrisBoardState = board,
                    isTetrisEnabled = true,
                    onRequestReplyHints = { _, _ -> listOf("Sto bene!" to "Estou bem!") }
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Mini-Tetris visível por padrão (~96dp); botão Sessão e chip conectado sem "Configurar IA…"
        composeRule.onNodeWithTag("tetris_mini_board_trigger").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("chat_open_summary_btn").fetchSemanticsNodes().isEmpty())

        // 2. Sheet "Ferramentas da sessão" (via "+" do composer) sem Velocidade (speech_rate_toggle)
        // e com 🎧 Foco Auditivo + Pedir Dica (substitui o antigo popover ⚙ do cabeçalho)
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("session_tools_sheet").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("speech_rate_toggle").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("auditory_focus_toggle").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("audio_hint_button").performScrollTo().assertIsDisplayed()

        // 3. Abrir Sessão (Palavras | Resumo) e alternar para aba Resumo
        composeRule.onNodeWithTag("chat_word_count_pill").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_session_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_word_count_breakdown").assertIsDisplayed()
        composeRule.onNodeWithTag("session_tab_summary").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_session_summary_dialog").assertIsDisplayed()

        // 4. Regra 1 painel por vez: abrir Tetris fecha Sessão automaticamente
        composeRule.onNodeWithTag("tetris_mini_board_trigger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tetris_expanded_sheet").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("chat_session_sheet").fetchSemanticsNodes().isEmpty())

        // 5. Botão 💡 na barra de digitação abre chat_reply_hints_sheet e fecha Tetris
        val hintBtn = composeRule.onNodeWithTag("chat_reply_hint_btn")
        hintBtn.assertIsDisplayed()
        assertTrue(hintBtn.getUnclippedBoundsInRoot().height >= 47.9.dp)
        hintBtn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_reply_hints_sheet").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("tetris_expanded_sheet").fetchSemanticsNodes().isEmpty())

        // 6. Chip de modelo na barra lista apenas provedores conectados e não exibe "Configurar IA…"
        composeRule.onNodeWithTag("chat_ai_status_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("provider_option_gemini").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("provider_option_custom").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("provider_option_settings").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun rf192_and_rf194_paragraphTranslationToggleIndividual_andTetrisTalkBackSemantics() {
        val board = sampleBoard()
        val aiMsg = ChatMessage(
            id = "pmsg",
            sender = MessageSender.AI,
            text = "Primo paragrafo.\n\nSecondo paragrafo.",
            replyTranslation = "Primeiro parágrafo.\n\nSegundo parágrafo.",
            timestamp = 1500L
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = listOf(aiMsg),
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    targetLanguage = "it-IT",
                    activeSessionTargetLanguage = "it-IT",
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {},
                    tetrisBoardState = board,
                    isTetrisEnabled = true
                )
            }
        }
        composeRule.waitForIdle()

        // Frases iniciam com tradução oculta; 1º toque na frase 0 exibe apenas bloco 0; 2º toque oculta
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_block_pmsg_0", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_block_pmsg_1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("ai_paragraph_toggle_pmsg_0", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_translation_block_pmsg_0", useUnmergedTree = true).assertExists()
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_block_pmsg_1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("ai_paragraph_toggle_pmsg_0", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_block_pmsg_0", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        // Semântica acessível na peça do Tetris ("<palavra>, <N> de 12 usos")
        composeRule.onNodeWithTag("tetris_mini_board_trigger").performClick()
        composeRule.waitForIdle()
        val firstCell = board.cells.first()
        composeRule.onNodeWithTag("tetris_piece_${firstCell.word.lowercase(Locale.ROOT)}")
            .assertContentDescriptionContains("${firstCell.word}, 4 de 12 usos")
    }

    private fun sampleBoard(): TetrisBoardState {
        val words = VocabTetrisEngine.essentialFallbackWordsFor("it-IT").take(16)
        val cells = VocabTetrisEngine.generateFullBoard(
            rows = 8,
            cols = 8,
            words = words,
            levelNumber = 1,
            seed = 77L
        )
        val uses = words.associate { it.lowercase(Locale.ROOT) to 4 }
        return TetrisBoardState(
            languageCode = "it-IT",
            levelNumber = 1,
            cols = 8,
            rows = 8,
            cells = cells,
            wordUses = uses,
            wordLastPracticedAt = emptyMap(),
            suggestedWord = VocabTetrisEngine.suggestNextWord(cells, 8, uses),
            lastPulsedWords = emptySet()
        )
    }
}
