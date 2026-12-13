package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.example.data.AppLanguage
import com.example.data.llm.ContextBudgetProfile
import com.example.data.llm.ContextPackBuilder
import com.example.data.local.Documento
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.ConversaScreen
import com.example.ui.buildBilingualMirrorBlocks
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ConversaCleanStartAndBilingualMirrorE39Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun buildBilingualMirrorBlocks_alignsSingleMultiAndOverflowParagraphs() {
        val twoBlocks = buildBilingualMirrorBlocks(
            originalText = "Ciao! Ho letto il capitolo.\n\nCosa ne pensi della scelta?",
            translationText = "Oi! Li o capítulo.\n\nO que você acha da escolha?"
        )
        assertEquals(2, twoBlocks.size)
        assertEquals("Ciao! Ho letto il capitolo." to "Oi! Li o capítulo.", twoBlocks[0])
        assertEquals("Cosa ne pensi della scelta?" to "O que você acha da escolha?", twoBlocks[1])

        val lineBlocks = buildBilingualMirrorBlocks(
            originalText = "Prima frase.\nSeconda frase.",
            translationText = "Primeira frase.\nSegunda frase."
        )
        assertEquals(2, lineBlocks.size)
        assertEquals("Prima frase." to "Primeira frase.", lineBlocks[0])
        assertEquals("Seconda frase." to "Segunda frase.", lineBlocks[1])

        val overflowBlocks = buildBilingualMirrorBlocks(
            originalText = "Blocco unico.",
            translationText = "Bloco um.\n\nBloco dois."
        )
        assertEquals(1, overflowBlocks.size)
        assertEquals("Blocco unico." to "Bloco um.\nBloco dois.", overflowBlocks[0])

        val noTrans = buildBilingualMirrorBlocks("Ciao amico!", null)
        assertEquals(listOf("Ciao amico!" to null), noTrans)
    }

    @Test
    fun cleanStart_omitsFakeWelcomeAndEmptyCard_andShowsActiveDocPillOnlyWhenLoaded() {
        var docState by mutableStateOf<Documento?>(null)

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
                    activeDocument = docState,
                    targetLanguage = "it-IT",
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

        // Sem mensagens fakes nem card "Quer estudar..." no início limpo
        assertTrue(composeRule.onAllNodesWithTag("chat_empty_add_content_btn").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("chat_active_document_pill").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("conversa_text_input").assertIsDisplayed()
        composeRule.onNodeWithTag("push_to_talk_button").assertIsDisplayed()

        // Ao anexar documento, pílula translúcida aparece acima da barra com hitbox >= 48dp
        composeRule.runOnIdle {
            docState = Documento(
                id = "doc_1",
                nome = "Capítulo 1 — Maquiavel",
                tipoOrigem = "PDF",
                totalPalavras = 240,
                idiomaDetectado = "it"
            )
        }
        composeRule.waitForIdle()

        val pillNode = composeRule.onNodeWithTag("chat_doc_language_chip")
        pillNode.assertIsDisplayed()
        assertTrue(pillNode.getUnclippedBoundsInRoot().height >= 47.9.dp)
        assertTrue(composeRule.onAllNodesWithTag("chat_active_document_pill").fetchSemanticsNodes().isEmpty())
        // ADR-0055 (E65): o título aparece no chip superior e na faixa de anexos acima do compositor.
        assertTrue(
            composeRule.onAllNodesWithText("Capítulo 1 — Maquiavel", substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        )
    }

    @Test
    fun contextPackBuilder_addsFriendlyDocHookOnCloud_keepsOnDeviceCompact_andRequestsParagraphBreaks() {
        val cloudFirstTurn = ContextPackBuilder.build(
            learnedWordsGlobal = listOf("libro", "tempo", "storia"),
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = emptyList(),
            frequentErrors = emptyList(),
            rollingSummary = "",
            recentHistory = emptyList(),
            documentTitle = "Il Principe",
            documentSummary = "Analisi del potere politico.",
            targetLanguage = "it",
            budgetProfile = ContextBudgetProfile.CLOUD
        )
        assertTrue(cloudFirstTurn.conversationSystemInstruction.contains("amigo entusiasmado"))
        assertTrue(cloudFirstTurn.conversationSystemInstruction.contains("1º TURNO"))
        assertTrue(cloudFirstTurn.systemInstruction.contains("reply_translation"))
        assertTrue(cloudFirstTurn.systemInstruction.contains("\\n\\n"))

        val onDevicePack = ContextPackBuilder.build(
            learnedWordsGlobal = listOf("casa"),
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = emptyList(),
            frequentErrors = emptyList(),
            rollingSummary = "",
            recentHistory = emptyList(),
            targetLanguage = "it",
            budgetProfile = ContextBudgetProfile.ON_DEVICE
        )
        assertTrue(onDevicePack.conversationSystemInstruction.length < 450)

        val analysis = ContextPackBuilder.buildAnalysisPrompt(
            userMessage = "Ciao!",
            tutorReply = "Che bello sentirti!",
            contextPack = cloudFirstTurn,
            skipTranslation = false
        )
        assertTrue(analysis.first.contains("\\n\\n"))
    }

    @Test
    fun bilingualMirrorBubble_rendersBlocks_eyeToggle_wordTapTtsAndSrs_blurIsolation_andSixThemes() {
        val spokenTexts = mutableListOf<String>()
        val savedSrsWords = mutableListOf<String>()
        val msg = ChatMessage(
            id = "m1",
            sender = MessageSender.AI,
            text = "Meraviglioso! Questo capitolo esplora la fortuna.\n\nChe ne dici di questa idea?",
            replyTranslation = "Maravilhoso! Este capítulo explora a fortuna.\n\nO que você acha dessa ideia?",
            bonusWords = listOf(BonusWord(word = "Meraviglioso", translation = "maravilhoso"), BonusWord(word = "esplora", translation = "explora")),
            mainTip = "Use 'Che ne dici' para pedir opinião."
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = listOf(msg),
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = { spokenTexts.add(it) },
                    onSaveBonusWordToSrs = { b, _ -> savedSrsWords.add(b.word) },
                    onAskHint = {}
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Traduções inicialmente ocultas por frase + botão de áudio e menu ⋯ (C14) >= 48dp
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_m1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_block_m1_0", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_block_m1_1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onNodeWithTag("ai_overflow_menu_m1", useUnmergedTree = true).getUnclippedBoundsInRoot().height >= 47.9.dp)
        assertTrue(composeRule.onNodeWithTag("ai_block_speak_button_m1_0", useUnmergedTree = true).getUnclippedBoundsInRoot().height >= 47.9.dp)
        assertTrue(composeRule.onAllNodesWithTag("tutor_tab_translate_m1").fetchSemanticsNodes().isEmpty())

        // 2. Botão "Reproduzir tudo" dentro do menu ⋯ (E2-1)
        composeRule.onNodeWithTag("ai_overflow_menu_m1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onNodeWithTag("ai_speak_button_m1", useUnmergedTree = true).getUnclippedBoundsInRoot().height >= 47.9.dp)
        composeRule.onNodeWithTag("ai_speak_button_m1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(spokenTexts.contains(msg.text))

        // 3. Clique direto na frase expande e oculta tradução (sem ai_toggle_translation no menu ⋯)
        composeRule.onNodeWithTag("ai_paragraph_toggle_m1_0", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_translation_m1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("ai_paragraph_toggle_m1_0", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_m1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        // 4. Toque em palavra individual ("Meraviglioso") dispara TTS isolado e abre diálogo para SRS
        composeRule.onNodeWithText("Meraviglioso!", useUnmergedTree = true)
            .performTouchInput { click(Offset(20f, centerY)) }
        composeRule.waitForIdle()
        assertTrue(spokenTexts.any { it.equals("Meraviglioso", ignoreCase = true) })
        composeRule.onNodeWithTag("bonus_word_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("bonus_word_save_srs_button").performClick()
        composeRule.waitForIdle()
        assertTrue(savedSrsWords.any { it.equals("Meraviglioso", ignoreCase = true) })
        composeRule.onNodeWithTag("bonus_word_close_button").performClick()
        composeRule.waitForIdle()

        // 5. Foco Auditivo oculta também a tradução até revelar
        // (o toggle vive no sheet "Ferramentas da sessão", aberto pelo "+" do composer)
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auditory_focus_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blurred_message_container_m1", useUnmergedTree = true).assertExists()
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_m1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun bilingualMirrorBubble_rendersCleanlyAcrossAllSixDynamicThemes() {
        val themes = listOf(
            ThemeConfig.fromJson(ThemeConfig.CUPERTINO_PURE_LIGHT_JSON),
            ThemeConfig.fromJson(ThemeConfig.PARCHMENT_AMBER_LIGHT_JSON),
            ThemeConfig.fromJson(ThemeConfig.NORDIC_SAGE_LIGHT_JSON),
            ThemeConfig.fromJson(ThemeConfig.ESPRESSO_DARK_JSON),
            ThemeConfig.fromJson(ThemeConfig.MIDNIGHT_OBSIDIAN_DARK_JSON),
            ThemeConfig.fromJson(ThemeConfig.NORDIC_FOREST_DARK_JSON)
        )
        var themeState by mutableStateOf(themes.first())
        val msg = ChatMessage(
            id = "theme_m1",
            sender = MessageSender.AI,
            text = "Andiamo al caffè!",
            replyTranslation = "Vamos ao café!"
        )
        val doc = Documento(
            id = "d_t",
            nome = "Dialogo 1",
            tipoOrigem = "TEXT",
            totalPalavras = 10,
            idiomaDetectado = "it"
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = themeState) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = listOf(msg),
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = themeState,
                    currentLanguage = AppLanguage.PT,
                    activeDocument = doc,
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
        composeRule.onNodeWithTag("ai_paragraph_toggle_theme_m1_0", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        themes.forEach { t ->
            composeRule.runOnIdle { themeState = t }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("ai_bubble_theme_m1").assertIsDisplayed()
            composeRule.onNodeWithTag("ai_translation_theme_m1", useUnmergedTree = true).assertExists()
            composeRule.onNodeWithTag("chat_doc_language_chip").assertIsDisplayed()
        }
    }
}
