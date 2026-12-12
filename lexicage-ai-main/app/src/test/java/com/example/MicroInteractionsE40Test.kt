package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.down
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.example.data.AppLanguage
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.ConversaScreen
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiCopyMorphButton
import com.example.ui.components.LexiGlassBottomDock
import com.example.ui.components.LexiHoldToConfirmButton
import com.example.ui.components.LexiInlineConfirmButton
import com.example.ui.components.LexiSegmentedControl
import com.example.ui.components.LexiUndoBanner
import com.example.ui.resolveMessageWordSpans
import com.example.ui.screens.WritingLabScreen
import com.example.ui.theme.MyApplicationTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class MicroInteractionsE40Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun inlineConfirm_copyMorph_undoBanner_andInPlaceLoading_preserveLayoutAndHitbox() {
        var deleted by mutableStateOf(false)
        var copiedCount by mutableIntStateOf(0)
        var undone by mutableStateOf(false)
        var loading by mutableStateOf(false)

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LexiInlineConfirmButton(
                        icon = Icons.Filled.DeleteOutline,
                        confirmLabel = "Confirmar?",
                        onConfirm = { deleted = true },
                        theme = ThemeConfig.Default,
                        modifier = Modifier.testTag("e40_inline_confirm")
                    )
                    LexiCopyMorphButton(
                        textToCopy = "Buona serata!",
                        theme = ThemeConfig.Default,
                        onCopied = { copiedCount += 1 },
                        modifier = Modifier.testTag("e40_copy_morph")
                    )
                    LexiUndoBanner(
                        message = "Sessão arquivada",
                        undoLabel = "Desfazer",
                        onUndo = { undone = true },
                        onTimeout = {},
                        theme = ThemeConfig.Default
                    )
                    LexiActionButton(
                        text = "Analisar Agora",
                        onClick = {},
                        theme = ThemeConfig.Default,
                        isLoading = loading,
                        modifier = Modifier.testTag("e40_loading_btn")
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // 1. Inline Confirm: 1º toque mostra Confirmar? sem deletar; 2º confirma
        val confirmNode = composeRule.onNodeWithTag("e40_inline_confirm")
        assertTrue(confirmNode.getUnclippedBoundsInRoot().height >= 47.9.dp)
        confirmNode.performClick()
        composeRule.waitForIdle()
        assertFalse(deleted)
        composeRule.onNodeWithText("Confirmar?").assertIsDisplayed()
        confirmNode.performClick()
        composeRule.waitForIdle()
        assertTrue(deleted)

        // 2. Copy Morph >= 48dp e callback disparado
        val copyNode = composeRule.onNodeWithTag("e40_copy_morph")
        assertTrue(copyNode.getUnclippedBoundsInRoot().height >= 47.9.dp)
        assertTrue(copyNode.getUnclippedBoundsInRoot().width >= 47.9.dp)
        copyNode.performClick()
        assertEquals(1, copiedCount)

        // 3. Undo Banner >= 48dp e ação Desfazer
        val undoBtn = composeRule.onNodeWithTag("lexi_undo_action_btn")
        assertTrue(undoBtn.getUnclippedBoundsInRoot().height >= 47.9.dp)
        undoBtn.performClick()
        assertTrue(undone)

        // 4. In-Place Loading preserva exatamente a largura original do botão
        val idleWidth = composeRule.onNodeWithTag("e40_loading_btn").getUnclippedBoundsInRoot().width
        composeRule.runOnIdle { loading = true }
        composeRule.waitForIdle()
        val loadingBounds = composeRule.onNodeWithTag("e40_loading_btn").getUnclippedBoundsInRoot()
        assertTrue(loadingBounds.height >= 47.9.dp)
        assertTrue(abs(loadingBounds.width.value - idleWidth.value) <= 1f)
        composeRule.onNodeWithTag("action_button_loading_spinner", useUnmergedTree = true).assertExists()
    }

    @Test
    fun conversaScreen_morphsMicToSend_switchesToWaveform_showsLateCounterAndBreathingStatus() {
        var listening by mutableStateOf(false)
        var generating by mutableStateOf(false)
        val msg = ChatMessage(
            id = "m1",
            sender = MessageSender.AI,
            text = "Che bella giornata oggi!",
            replyTranslation = "Que belo dia hoje!"
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = listOf(msg),
                    isListening = listening,
                    isHandsFree = false,
                    isGenerating = generating,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {}
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Menu ⋯ + copiar no balão >= 48dp e estado inicial vazio com microfone
        assertTrue(composeRule.onNodeWithTag("ai_overflow_menu_m1", useUnmergedTree = true).getUnclippedBoundsInRoot().height >= 47.9.dp)
        composeRule.onNodeWithTag("ai_overflow_menu_m1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onNodeWithTag("ai_copy_button_m1", useUnmergedTree = true).getUnclippedBoundsInRoot().height >= 47.9.dp)
        composeRule.onNodeWithTag("ai_copy_button_m1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onNodeWithTag("push_to_talk_button").getUnclippedBoundsInRoot().height >= 47.9.dp)
        assertTrue(composeRule.onAllNodesWithTag("conversa_send_button").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("conversa_late_char_counter").fetchSemanticsNodes().isEmpty())

        // 2. Ao digitar texto, microfone faz morphing para botão Enviar no mesmo slot
        composeRule.onNodeWithTag("conversa_text_input").performTextReplacement("Ciao amico!")
        composeRule.waitForIdle()
        assertTrue(composeRule.onNodeWithTag("conversa_send_button").getUnclippedBoundsInRoot().height >= 47.9.dp)
        assertTrue(composeRule.onAllNodesWithTag("push_to_talk_button").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("conversa_late_char_counter").fetchSemanticsNodes().isEmpty())

        // 3. Contador tardio surge ao atingir 75% (450/600)
        composeRule.onNodeWithTag("conversa_text_input").performTextReplacement("a".repeat(460))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("conversa_late_char_counter").assertIsDisplayed()

        // 4. Modo Waveform inline quando isListening = true
        composeRule.runOnIdle { listening = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_waveform_recorder").assertIsDisplayed()
        assertTrue(composeRule.onNodeWithTag("push_to_talk_button").getUnclippedBoundsInRoot().height >= 47.9.dp)

        // 5. Pensamento orgânico durante geração
        composeRule.runOnIdle {
            listening = false
            generating = true
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_breathing_status").assertExists()
    }

    @Test
    fun dockAndSegmented_renderSlidingIndicators_andWritingShowsLateCounterAt75Percent() {
        var selectedTab by mutableIntStateOf(0)
        var segIndex by mutableIntStateOf(0)
        var draft by mutableStateOf("Ciao")

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LexiSegmentedControl(
                        items = listOf("Aba 1" to "seg_a", "Aba 2" to "seg_b", "Aba 3" to "seg_c"),
                        selectedIndex = segIndex,
                        onSelect = { segIndex = it },
                        theme = ThemeConfig.Default
                    )
                    LexiGlassBottomDock(
                        selectedTab = selectedTab,
                        activePluginWorkspaceId = null,
                        onSelectTab = { selectedTab = it },
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT
                    )
                    WritingLabScreen(
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        draftText = draft,
                        strokes = emptyList(),
                        canUndo = false,
                        canRedo = false,
                        analysisResult = null,
                        isPerformingOcr = false,
                        isAnalyzingWriting = false,
                        ocrNotice = null,
                        onUpdateDraftText = { draft = it },
                        onAddStroke = {},
                        onUndoStroke = {},
                        onRedoStroke = {},
                        onClearStrokes = {},
                        onConvertOcr = {},
                        onAnalyzeWriting = {},
                        onClearAnalysis = {},
                        targetLanguageCode = "it-IT"
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // ADR 0038 / RF-121: WritingLabScreen agora usa modo exclusivo via Configurações, mantendo o LexiSegmentedControl de topo do teste ativo.
        assertTrue(composeRule.onAllNodesWithTag("segmented_sliding_pill", useUnmergedTree = true).fetchSemanticsNodes().size >= 1)
        composeRule.onNodeWithTag("dock_sliding_indicator", useUnmergedTree = true).assertExists()
        // P13: o dock tem 3 destinos (Conversa, Biblioteca = tab_button_lexico, Você = tab_button_ajustes);
        // Escrita e Plugins viraram sub-abas de Biblioteca e Você.
        listOf("tab_button_lexico", "tab_button_conversa", "tab_button_ajustes").forEach { tag ->
            assertTrue(composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot().height >= 47.9.dp)
        }
        composeRule.onNodeWithTag("seg_c").performClick()
        composeRule.onNodeWithTag("tab_button_conversa").performClick()
        composeRule.waitForIdle()
        assertEquals(2, segIndex)
        assertEquals(1, selectedTab)

        // Contador tardio em WritingLab oculto com 4 chars e visível com >= 900 chars
        assertTrue(composeRule.onAllNodesWithTag("writing_late_char_counter").fetchSemanticsNodes().isEmpty())
        composeRule.runOnIdle { draft = "x".repeat(910) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("writing_late_char_counter").assertExists()
    }

    @Test
    fun resolveMessageWordSpans_preservesMultiWordBonusExpressionsAndSingleWordsWithoutOverlap() {
        val spans = resolveMessageWordSpans(
            text = "Buon giorno amico, per favore!",
            bonusWords = listOf(
                BonusWord(word = "buon giorno", translation = "bom dia"),
                BonusWord(word = "per favore", translation = "por favor")
            )
        )
        assertEquals(listOf("Buon giorno", "amico", "per favore"), spans.map { it.word })
        assertEquals("bom dia", spans[0].matchedBonus?.translation)
        assertEquals(null, spans[1].matchedBonus)
        assertEquals("por favor", spans[2].matchedBonus?.translation)
    }

    @Test
    fun holdToConfirm_ignoresShortTap_andTriggersOnceAfterFullHold() {
        var confirmCount by mutableIntStateOf(0)
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                LexiHoldToConfirmButton(
                    label = "Segure para resetar",
                    onConfirmed = { confirmCount += 1 },
                    theme = ThemeConfig.Default,
                    holdDurationMs = 800L,
                    modifier = Modifier.testTag("hold_btn")
                )
            }
        }
        composeRule.waitForIdle()

        // Toque curto (< 800ms) não confirma
        composeRule.onNodeWithTag("hold_btn").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertEquals(0, confirmCount)

        // Hold completo (> 800ms) confirma exatamente 1 vez
        composeRule.onNodeWithTag("hold_btn").performTouchInput {
            down(center)
        }
        composeRule.mainClock.advanceTimeBy(950L)
        composeRule.onNodeWithTag("hold_btn").performTouchInput {
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, confirmCount)
    }

    @Test
    fun undoBanner_cancelsTimeoutWhenUndone() {
        var undoCount by mutableIntStateOf(0)
        var timeoutCount by mutableIntStateOf(0)

        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.setContent {
                MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                    LexiUndoBanner(
                        message = "Conversa arquivada",
                        undoLabel = "Desfazer",
                        onUndo = { undoCount += 1 },
                        onTimeout = { timeoutCount += 1 },
                        theme = ThemeConfig.Default,
                        durationMs = 2000L
                    )
                }
            }
            composeRule.mainClock.advanceTimeBy(200L)
            composeRule.onNodeWithTag("lexi_undo_action_btn").performClick()
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.mainClock.autoAdvance = true
            composeRule.mainClock.advanceTimeBy(2500L)
            composeRule.waitForIdle()
            assertEquals(1, undoCount)
            assertEquals(0, timeoutCount)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun segmentedControl_narrowScrollableEqualWidth_omitsFixedSlidingPillAndRendersCleanly() {
        var selected by mutableIntStateOf(0)
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Box(modifier = Modifier.width(180.dp)) {
                    LexiSegmentedControl(
                        items = (0..4).map { "Tab $it" to "narrow_seg_$it" },
                        selectedIndex = selected,
                        onSelect = { selected = it },
                        theme = ThemeConfig.Default,
                        scrollable = true,
                        equalWidthWhenScrollable = true
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("segmented_sliding_pill", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("narrow_seg_1").performClick()
        composeRule.waitForIdle()
        assertEquals(1, selected)
    }
}
