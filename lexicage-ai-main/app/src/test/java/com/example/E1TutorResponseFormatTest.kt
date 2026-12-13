package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.example.data.AppLanguage
import com.example.data.extractFirstLineReformulation
import com.example.data.llm.ContextBudgetProfile
import com.example.data.llm.ContextPackBuilder
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.ConversaScreen
import com.example.ui.buildSentenceTranslationPairs
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class E1TutorResponseFormatTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun buildSentenceTranslationPairs_splitsMultipleSentencesAndHandlesFallbacks() {
        val multi = buildSentenceTranslationPairs(
            originalText = "Ciao! Come stai oggi? Tutto bene.",
            translationText = "Oi! Como você está hoje? Tudo bem."
        )
        assertEquals(
            listOf(
                "Ciao!" to "Oi!",
                "Come stai oggi?" to "Como você está hoje?",
                "Tutto bene." to "Tudo bem."
            ),
            multi
        )

        val mismatched = buildSentenceTranslationPairs(
            originalText = "Prima frase. Seconda frase.",
            translationText = "Apenas uma tradução."
        )
        assertEquals(
            listOf(
                "Prima frase." to "Apenas uma tradução.",
                "Seconda frase." to null
            ),
            mismatched
        )

        val noTrans = buildSentenceTranslationPairs(
            originalText = "Solo testo italiano.",
            translationText = null
        )
        assertEquals(listOf("Solo testo italiano." to null), noTrans)
    }

    @Test
    fun extractFirstLineReformulation_separatesTopLineWithoutDroppingSingleLine() {
        val (ref2, body2) = extractFirstLineReformulation(
            "Sono andato al bar.\n\nChe bello! Che cosa hai ordinato?"
        )
        assertEquals("Sono andato al bar.", ref2)
        assertEquals("Che bello! Che cosa hai ordinato?", body2)

        val (ref1, body1) = extractFirstLineReformulation("Ciao! Come stai?")
        assertEquals("", ref1)
        assertEquals("Ciao! Come stai?", body1)

        val (refEmpty, bodyEmpty) = extractFirstLineReformulation("   ")
        assertEquals("", refEmpty)
        assertEquals("", bodyEmpty)
    }

    @Test
    fun contextPackBuilder_instructsNaturalFirstLineInCloudAndOnDevice() {
        val cloudPack = ContextPackBuilder.build(
            learnedWordsGlobal = listOf("andare"),
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = emptyList(),
            frequentErrors = emptyList(),
            rollingSummary = "",
            recentHistory = emptyList(),
            targetLanguage = "it-IT",
            budgetProfile = ContextBudgetProfile.CLOUD
        )
        assertTrue(cloudPack.conversationSystemInstruction.contains("PRIMEIRA LINHA DA RESPOSTA"))
        assertTrue(cloudPack.conversationSystemInstruction.contains("contemporâneo e idiomático"))
        assertTrue(cloudPack.systemInstruction.contains("reformulação natural"))

        val onDevicePack = ContextPackBuilder.build(
            learnedWordsGlobal = emptyList(),
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = emptyList(),
            frequentErrors = emptyList(),
            rollingSummary = "",
            recentHistory = emptyList(),
            targetLanguage = "it-IT",
            budgetProfile = ContextBudgetProfile.ON_DEVICE
        )
        assertTrue(onDevicePack.conversationSystemInstruction.contains("1ª linha"))
        assertTrue(onDevicePack.conversationSystemInstruction.length < 450)
    }

    @Test
    fun ui_displaysTopReformulation_clickPerSentenceTranslation_andThreeOccludedPills() {
        val userMsg = ChatMessage(
            id = "u1",
            sender = MessageSender.USER,
            text = "Io andare al bar.",
            needsCorrection = true,
            correctedText = "Sono andato al bar."
        )
        val aiMsg = ChatMessage(
            id = "a1",
            sender = MessageSender.AI,
            text = "Che bello! Cosa hai preso lì?",
            correctedText = "Sono andato al bar.",
            needsCorrection = true,
            replyTranslation = "Que legal! O que você pediu lá?",
            mainTip = "Use 'sono andato' para ação concluída no passado.",
            suggestedVocabulary = listOf("caffè", "brioche"),
            bonusWords = listOf(BonusWord("preso", "pegou / pediu"))
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = listOf(userMsg, aiMsg),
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
                    onAskHint = {}
                )
            }
        }
        composeRule.waitForIdle()

        // 1. 1ª linha exibida no topo da bolha do tutor e suprimida na bolha do usuário
        composeRule.onNodeWithTag("ai_reformulation_toggle_a1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("ai_reformulation_text_a1", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("user_correction_badge_u1").fetchSemanticsNodes().isEmpty())

        // 2. Tradução inicia oculta; sem item dedicado ai_toggle_translation; clicar na frase expande e oculta
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_block_a1_0", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_block_a1_1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("ai_overflow_menu_a1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("ai_toggle_translation_a1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("ai_overflow_menu_a1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ai_paragraph_toggle_a1_0", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_translation_block_a1_0", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_block_a1_1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("ai_paragraph_toggle_a1_0", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_block_a1_0", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        // 3. Três pílulas inicialmente oclusas (>= 48dp): Dicas · Vocabulário · Glossário
        listOf("tutor_tab_tip_a1", "tutor_tab_vocab_a1", "tutor_tab_glossary_a1").forEach { tag ->
            val bounds = composeRule.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertTrue("$tag height=${bounds.height}", bounds.height >= 47.9.dp)
        }
        assertTrue(composeRule.onAllNodesWithTag("tutor_panel_tip_a1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("tutor_panel_vocab_a1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("tutor_panel_glossary_a1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("tutor_tab_vocab_a1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tutor_panel_vocab_a1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("caffè", useUnmergedTree = true).assertExists()
    }
}
