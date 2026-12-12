package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.example.data.AppLanguage
import com.example.data.TetrisBackgroundStyle
import com.example.data.TetrisBoardSize
import com.example.data.tetris.TetrisBoardState
import com.example.data.tetris.VocabTetrisEngine
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.ConversaScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.ux.LocalReducedMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class VocabTetrisChatGameBoyUiE51Test {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleBoard(): TetrisBoardState {
        val words = VocabTetrisEngine.essentialFallbackWordsFor("it-IT").take(16)
        val cells = VocabTetrisEngine.generateFullBoard(
            rows = 8,
            cols = 8,
            words = words,
            levelNumber = 1,
            seed = 99L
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
            lastPulsedWords = setOf(words.first().lowercase(Locale.ROOT))
        )
    }

    @Test
    fun rf130_and_rf193_miniBoardDefaultOn_expandsToNonModalSheet_andSupportsTranslucentBackdrop() {
        val board = sampleBoard()
        var tappedWord = ""

        val messages = listOf(
            ChatMessage(
                id = "m1",
                sender = MessageSender.USER,
                text = "Ciao tutor!",
                timestamp = 1000L
            ),
            ChatMessage(
                id = "m2",
                sender = MessageSender.AI,
                text = "Ciao! Come va oggi?",
                timestamp = 2000L
            )
        )

        composeRule.setContent {
            var enabled by remember { mutableStateOf(true) }
            var bgStyle by remember { mutableStateOf(TetrisBackgroundStyle.DARK_GAMEBOY) }
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = messages,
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
                    tetrisBoardSize = TetrisBoardSize.STANDARD_8X8,
                    tetrisBackgroundStyle = bgStyle,
                    isTetrisEnabled = enabled,
                    onToggleTetris = {
                        if (enabled && bgStyle == TetrisBackgroundStyle.DARK_GAMEBOY) {
                            bgStyle = TetrisBackgroundStyle.TRANSLUCENT_CHAT
                        } else {
                            enabled = !enabled
                        }
                    },
                    onTapTetrisWord = { tappedWord = it }
                )
            }
        }
        composeRule.waitForIdle()

        // RF-193: Mini-tabuleiro visível por padrão no topo (~96dp); sheet fechado até toque.
        // O toggle do Tetris vive no sheet "Ferramentas da sessão" (aberto pelo "+" do composer).
        val toggleBtn = composeRule.onNodeWithTag("chat_tetris_toggle_btn")
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        toggleBtn.performScrollTo().assertIsDisplayed()
        // A linha do sheet expõe o estado liga/desliga (toggleableState) para TalkBack.
        toggleBtn.assertIsOn()
        assertTrue(toggleBtn.getUnclippedBoundsInRoot().height >= 47.9.dp)
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("chat_tetris_toggle_btn").fetchSemanticsNodes().isEmpty())
        val miniStrip = composeRule.onNodeWithTag("tetris_mini_board_trigger")
        miniStrip.assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("tetris_expanded_sheet").fetchSemanticsNodes().isEmpty())

        // Tocar no mini-tabuleiro expande sheet não modal + controles sem P/M/G na Conversa
        miniStrip.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tetris_expanded_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("tetris_board_grid").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("tetris_viewport_small_btn").fetchSemanticsNodes().isEmpty())
        assertTrue(
            "tetris_suggested_word_chip deve ter alvo >= 48dp",
            composeRule.onNodeWithTag("tetris_suggested_word_chip").getUnclippedBoundsInRoot().height >= 47.9.dp
        )

        // Tocar na peça verifica semantics TalkBack e dispara card enriquecido
        val firstWord = board.cells.first().word.lowercase(Locale.ROOT)
        val pieceNode = composeRule.onNodeWithTag("tetris_piece_$firstWord")
        pieceNode.assertContentDescriptionContains("4 de 12 usos", substring = true)
        pieceNode.performClick()
        assertEquals(board.cells.first().word, tappedWord)

        // Fechar sheet + testar modo TRANSLUCENT_CHAT
        composeRule.onNodeWithTag("tetris_sheet_close_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("tetris_expanded_sheet").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        toggleBtn.performScrollTo().performClick() // alterna para TRANSLUCENT_CHAT no mock acima
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tetris_translucent_backdrop").assertIsDisplayed()
        composeRule.onNodeWithTag("tetris_vertical_fade_overlay").assertIsDisplayed()

        toggleBtn.performScrollTo().assertIsOn()
        toggleBtn.performClick() // desliga o Tetris completamente (sheet segue aberto)
        composeRule.waitForIdle()
        toggleBtn.performScrollTo().assertIsOff()
        assertTrue(composeRule.onAllNodesWithTag("tetris_mini_board_trigger").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun tetrisLigadoSemIdiomaDeEstudo_continuaDesligavelPeloSheet() {
        var enabled by mutableStateOf(true)
        var toggleCalls = 0
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = emptyList(),
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    targetLanguage = null,
                    activeSessionTargetLanguage = null,
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {},
                    isTetrisEnabled = enabled,
                    onToggleTetris = {
                        toggleCalls++
                        enabled = !enabled
                    },
                    onTapTetrisWord = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        // Sem idioma de estudo o Tetris ligado ainda precisa poder ser DESLIGADO (único controle).
        val toggleBtn = composeRule.onNodeWithTag("chat_tetris_toggle_btn")
        toggleBtn.performScrollTo().assertIsEnabled().assertIsOn()
        toggleBtn.performClick()
        composeRule.waitForIdle()
        assertEquals(1, toggleCalls)
        // Já desligado e sem idioma: ligar fica indisponível até escolher um idioma.
        toggleBtn.performScrollTo().assertIsOff().assertIsNotEnabled()
    }

    @Test
    fun rf132_and_rnf45_respectsDarkThemeAppearanceAndReducedMotion() {
        val board = sampleBoard()
        val darkTheme = ThemeConfig.fromJson(ThemeConfig.MIDNIGHT_OBSIDIAN_DARK_JSON)

        composeRule.setContent {
            CompositionLocalProvider(LocalReducedMotion provides true) {
                MyApplicationTheme(themeConfig = darkTheme) {
                    ConversaScreen(
                        dailySlots = emptyList(),
                        messages = emptyList(),
                        isListening = false,
                        isHandsFree = false,
                        speechRate = 1.0f,
                        theme = darkTheme,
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
                        tetrisBoardSize = TetrisBoardSize.COMPACT_8X6,
                        tetrisBackgroundStyle = TetrisBackgroundStyle.FOLLOW_THEME,
                        tetrisFadeEnabled = true,
                        isTetrisEnabled = true,
                        onToggleTetris = {},
                        onTapTetrisWord = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tetris_mini_board_trigger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tetris_board_grid").assertIsDisplayed()
    }
}
