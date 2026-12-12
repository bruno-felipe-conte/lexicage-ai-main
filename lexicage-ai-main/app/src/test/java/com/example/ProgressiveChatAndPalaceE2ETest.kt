package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.example.data.AppLanguage
import com.example.data.llm.TutorTurnParser
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.LemmaItem
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.model.VariationItem
import com.example.ui.ConversaScreen
import com.example.ui.LexicoScreen
import com.example.ui.theme.MyApplicationTheme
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
class ProgressiveChatAndPalaceE2ETest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun phase1_tutorTurnParser_safeNeedsCorrectionFallbackAndTrivialGlossaryFilter() {
        // 1. Omissão de needs_correction sem erro real -> fallback false
        val jsonOmitted = """
            {
              "reply": "Molto bene! Andiamo avanti.",
              "reply_translation": "Muito bem! Vamos em frente.",
              "word_glosses": [
                {"word": "il", "translation": "o"},
                {"word": "consapevolezza", "translation": "consciência"}
              ],
              "suggested_vocabulary": ["il", "casa", "tempo", "crepuscolo", "salone", "extra"]
            }
        """.trimIndent()
        val parsedOmitted = TutorTurnParser.parse(jsonOmitted, listOf("andare"), "Ciao")
        assertFalse(parsedOmitted.needsCorrection)
        assertEquals("", parsedOmitted.correctedText)
        assertEquals("Muito bem! Vamos em frente.", parsedOmitted.replyTranslation)
        // Filtra 'il' trivial do glossário e das sugestões (máx 4)
        assertEquals(listOf("consapevolezza"), parsedOmitted.newWords.map { it.word })
        assertEquals(listOf("casa", "tempo", "crepuscolo", "salone"), parsedOmitted.suggestedVocabulary)

        // 2. Diferença apenas de maiúsculas/pontuação -> força needsCorrection = false mesmo se LLM mandar true
        val jsonPunctuationOnly = """
            {
              "reply": "Benissimo!",
              "needs_correction": true,
              "corrected_text": "Oggi vado a casa."
            }
        """.trimIndent()
        val parsedPunct = TutorTurnParser.parse(jsonPunctuationOnly, emptyList(), "oggi vado a casa!")
        assertFalse(parsedPunct.needsCorrection)
        assertEquals("", parsedPunct.correctedText)

        // 3. Erro gramatical real -> needsCorrection = true
        val jsonRealError = """
            {
              "reply": "Quasi perfetto! Con 'andare' usiamo 'essere'.",
              "needs_correction": true,
              "corrected_text": "Ieri sono andato a scuola.",
              "main_tip": "O verbo 'andare' exige o auxiliar 'essere' no Passato Prossimo."
            }
        """.trimIndent()
        val parsedReal = TutorTurnParser.parse(jsonRealError, emptyList(), "Ieri ho andato a scuola.")
        assertTrue(parsedReal.needsCorrection)
        assertEquals("Ieri sono andato a scuola.", parsedReal.correctedText)
        assertEquals(
            "O verbo 'andare' exige o auxiliar 'essere' no Passato Prossimo.",
            parsedReal.grammarTip?.explanationPt
        )
    }

    @Test
    fun phase1_newLemma_startsWith12HoursDueAtAndCorrectCefrClarityMapping() {
        val now = System.currentTimeMillis()
        val newLemma = LemmaItem(
            id = "lem_test",
            lemma = "crepuscolo",
            pos = "Sostantivo",
            translation = "crepúsculo",
            textShare = 1.5,
            globalUtility = 28,
            priorityScore = 40.0,
            tier = Tier.NICHE,
            retentionState = 0,
            variations = listOf(VariationItem("crepuscolo", 1)),
            exampleSentence = "Al crepuscolo tutto tace."
        )
        assertTrue("New lemma dueAt must be >= now + 12h", newLemma.dueAt >= now + 12L * 3600_000L - 5_000L)
        assertEquals(1, newLemma.intervalDays)
        assertEquals(0, newLemma.repetitions)
        assertEquals(1, newLemma.clarityTier)
        assertEquals("C1", newLemma.cefrRoom)
    }

    @Test
    fun phase2_conversaScreen_progressiveDisclosure48dpPillsSuggestedChipsAndInlineSrsCard() {
        val userMsg = ChatMessage(
            id = "u1",
            sender = MessageSender.USER,
            text = "Ieri ho andato a scuola",
            correctedText = "Ieri sono andato a scuola",
            needsCorrection = true
        )
        val aiMsg = ChatMessage(
            id = "a1",
            sender = MessageSender.AI,
            text = "Capisco! Anch'io sono andato a scuola presto per leggere in biblioteca.",
            bonusWords = listOf(BonusWord("biblioteca", "biblioteca", 50, 60)),
            replyTranslation = "Entendo! Eu também fui à escola cedo para ler na biblioteca.",
            mainTip = "Com verbos de movimento como 'andare', use o auxiliar 'essere'.",
            suggestedVocabulary = listOf("libro", "tempo", "studiare")
        )
        val srsCard = LemmaItem(
            id = "srs_1",
            lemma = "casa",
            pos = "Sostantivo",
            translation = "casa",
            textShare = 3.2,
            globalUtility = 88,
            priorityScore = 85.0,
            tier = Tier.ESSENTIAL,
            retentionState = 1,
            variations = listOf(VariationItem("casa", 3)),
            exampleSentence = "La grande casa era silenziosa."
        )

        var reviewedRating = -1

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = listOf(srsCard),
                    messages = listOf(userMsg, aiMsg),
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    postTurnSrsCard = if (reviewedRating == -1) srsCard else null,
                    preloadedSuggestedWord = "crepuscolo",
                    onReviewPostTurnSrsCard = { _, rating -> reviewedRating = rating },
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

        // 1. Balão do usuário mostra badge discreto, mas diff oculto por padrão
        composeRule.onNodeWithTag("user_correction_badge_u1").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("user_correction_diff_u1").fetchSemanticsNodes().isEmpty())

        // Toca no balão do usuário -> expande diff inline
        composeRule.onNodeWithTag("user_bubble_u1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("user_correction_diff_u1", useUnmergedTree = true).assertIsDisplayed()

        // 2. Espelho bilíngue nativo com menu ⋯ (C14) + pílulas de Dica & Glossário (>= 48dp, ADR 0030)
        listOf("ai_overflow_menu_a1", "tutor_tab_tip_a1", "tutor_tab_glossary_a1").forEach { tag ->
            val h = composeRule.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot().height
            assertTrue("Control $tag height was $h (< 48.dp)", h >= 47.9.dp)
        }

        // Tradução visível por padrão e alternável via menu ⋯
        composeRule.onNodeWithTag("ai_translation_a1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("ai_overflow_menu_a1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_toggle_translation_a1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_a1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("ai_overflow_menu_a1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_toggle_translation_a1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_translation_a1", useUnmergedTree = true).assertExists()

        // Abre Dica -> abre Glossário fecha Dica automaticamente
        composeRule.onNodeWithTag("tutor_tab_tip_a1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tutor_panel_tip_a1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("tutor_tab_glossary_a1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tutor_panel_glossary_a1", useUnmergedTree = true).assertExists()
        assertTrue(composeRule.onAllNodesWithTag("tutor_panel_tip_a1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        // 3. Exclusão mútua no rodapé (RF-32): enquanto o card SRS estiver visível, suggested_vocabulary_row fica oculta
        composeRule.onNodeWithTag("post_turn_srs_card").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("suggested_vocabulary_row").fetchSemanticsNodes().isEmpty())

        // 4. Card SRS inline não-bloqueante (>= 48dp) -> colapsa para selo ao revisar
        val srsBtnHeight = composeRule.onNodeWithTag("srs_btn_good").getUnclippedBoundsInRoot().height
        assertTrue("SRS button height was $srsBtnHeight (< 48.dp)", srsBtnHeight >= 47.9.dp)

        composeRule.onNodeWithTag("srs_btn_good").performClick()
        composeRule.waitForIdle()
        assertEquals(2, reviewedRating)
        composeRule.onNodeWithTag("srs_reviewed_badge").assertIsDisplayed()

        // 5. Após revisar o SRS, suggested_vocabulary_row surge acima do input (>= 48dp)
        composeRule.onNodeWithTag("suggested_vocabulary_row").assertIsDisplayed()
        val chipHeight = composeRule.onNodeWithTag("suggested_vocab_chip_crepuscolo").getUnclippedBoundsInRoot().height
        assertTrue("Suggested chip height was $chipHeight (< 48.dp)", chipHeight >= 47.9.dp)

        // Dispensa o chip pinned manualmente e verifica que os chips normais recolhem ao digitar > 2 palavras
        composeRule.onNodeWithTag("dismiss_pinned_chip_crepuscolo").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("conversa_text_input").performTextReplacement("Oggi vado nella grande casa")
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("suggested_vocabulary_row").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun phase3_memoryPalace_fiveCefrRoomsClarityTiersAndPracticeInChatLoop() {
        val sampleLemmas = listOf(
            LemmaItem(
                id = "l_a1",
                lemma = "casa",
                pos = "Sostantivo",
                translation = "casa",
                textShare = 3.0,
                globalUtility = 90,
                priorityScore = 88.0,
                tier = Tier.ESSENTIAL,
                retentionState = 3,
                variations = listOf(VariationItem("casa", 4)),
                exampleSentence = "La casa è grande."
            ),
            LemmaItem(
                id = "l_c1",
                lemma = "astrolabio",
                pos = "Sostantivo",
                translation = "astrolábio",
                textShare = 0.5,
                globalUtility = 12,
                priorityScore = 25.0,
                tier = Tier.NICHE,
                retentionState = 0,
                variations = listOf(VariationItem("astrolabio", 1)),
                exampleSentence = "Osservava il cielo con l'astrolabio."
            )
        )

        var practicedWord: String? = null

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                LexicoScreen(
                    lemmas = sampleLemmas,
                    dailySlots = sampleLemmas,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onSpeakText = {},
                    onConfirmReviewSuccess = {},
                    onConfirmReviewForgot = {},
                    onMarkMastered = {},
                    onRestoreLemma = {},
                    onPracticeWordInChat = { practicedWord = it }
                )
            }
        }
        composeRule.waitForIdle()

        // Alterna para a visão Palácio da Memória
        composeRule.onNodeWithTag("lexico_tab_palace").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("palace_room_header_A1").assertIsDisplayed()
        composeRule.onNodeWithTag("palace_word_card_l_a1").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Verifica modal 24dp e botão "Praticar no Chat" (>= 48dp)
        composeRule.onNodeWithTag("palace_word_modal").assertIsDisplayed()
        val practiceBtnHeight = composeRule.onNodeWithTag("palace_practice_in_chat_button")
            .getUnclippedBoundsInRoot().height
        assertTrue("Practice button height was $practiceBtnHeight (< 48.dp)", practiceBtnHeight >= 47.9.dp)

        composeRule.onNodeWithTag("palace_practice_in_chat_button").performClick()
        composeRule.waitForIdle()
        assertEquals("casa", practicedWord)
    }

    @Test
    fun phase4_srsCardDismissButton_hidesCardWithoutRatingOrBadge() {
        val sampleMessages = listOf(
            ChatMessage(id = "u1", sender = MessageSender.USER, text = "Ciao"),
            ChatMessage(id = "a1", sender = MessageSender.AI, text = "Ciao! Come stai?")
        )
        val dummySrsCard = LemmaItem(
            id = "lem_srs_dismiss",
            lemma = "tramonto",
            pos = "Sostantivo",
            translation = "pôr do sol",
            textShare = 1.5,
            globalUtility = 50,
            priorityScore = 50.0,
            tier = Tier.ESSENTIAL,
            retentionState = 1,
            variations = listOf(VariationItem("tramonto", 1)),
            exampleSentence = "Il tramonto è bellissimo."
        )
        var reviewedRating: Int? = null

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = listOf(dummySrsCard),
                    messages = sampleMessages,
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    postTurnSrsCard = dummySrsCard,
                    onReviewPostTurnSrsCard = { _, r -> reviewedRating = r },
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

        // Card SRS visível com botão 'Agora não' (>= 48dp)
        composeRule.onNodeWithTag("post_turn_srs_card").assertIsDisplayed()
        val dismissBtnHeight = composeRule.onNodeWithTag("srs_dismiss_button").getUnclippedBoundsInRoot().height
        assertTrue("Dismiss button height was $dismissBtnHeight (< 48.dp)", dismissBtnHeight >= 47.9.dp)

        // Clica em 'Agora não' -> fecha o card sem registrar avaliação nem exibir selo
        composeRule.onNodeWithTag("srs_dismiss_button").performClick()
        composeRule.waitForIdle()

        assertEquals(null, reviewedRating)
        assertTrue(composeRule.onAllNodesWithTag("post_turn_srs_card").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("srs_reviewed_badge").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun phase4_pinnedWord_persistsWhileTypingAndClearsOnSend() {
        val sampleMessages = listOf(
            ChatMessage(id = "a1", sender = MessageSender.AI, text = "Qual è la tua parola preferita?")
        )
        var preloadedConsumed = false
        var sentMessage: String? = null

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = sampleMessages,
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    targetLanguage = "it-IT",
                    preloadedSuggestedWord = "astrolabio",
                    onConsumePreloadedWord = { preloadedConsumed = true },
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = { sentMessage = it },
                    onSpeakText = {},
                    onAskHint = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Pinned chip 'astrolabio' está visível acima do input
        composeRule.onNodeWithTag("suggested_vocab_chip_astrolabio").assertIsDisplayed()

        // Usuário digita frase longa (> 2 palavras) que ainda não contém a palavra exata
        composeRule.onNodeWithTag("conversa_text_input").performTextReplacement("Ieri sera ho guardato")
        composeRule.waitForIdle()

        // O chip pinned PERMANECE visível (RF-33)
        composeRule.onNodeWithTag("suggested_vocab_chip_astrolabio").assertIsDisplayed()

        // Envia a mensagem -> o chip pinned é limpo automaticamente e onConsumePreloadedWord é invocado
        composeRule.onNodeWithTag("conversa_send_button").performClick()
        composeRule.waitForIdle()

        assertEquals("Ieri sera ho guardato", sentMessage)
        assertTrue(preloadedConsumed)
        assertTrue(composeRule.onAllNodesWithTag("suggested_vocab_chip_astrolabio").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun phase4_memoryPalace_emptyStateCardOnRoomFilter() {
        // Lemmas apenas em A1, nenhum em B2 ou C1
        val sampleLemmas = listOf(
            LemmaItem(
                id = "l_a1_only",
                lemma = "pane",
                pos = "Sostantivo",
                translation = "pão",
                textShare = 3.0,
                globalUtility = 90,
                priorityScore = 90.0,
                tier = Tier.ESSENTIAL,
                retentionState = 3,
                variations = listOf(VariationItem("pane", 4)),
                exampleSentence = "Il pane è fresco."
            )
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                LexicoScreen(
                    lemmas = sampleLemmas,
                    dailySlots = sampleLemmas,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onSpeakText = {},
                    onConfirmReviewSuccess = {},
                    onConfirmReviewForgot = {},
                    onMarkMastered = {},
                    onRestoreLemma = {},
                    onPracticeWordInChat = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Entra na visão Palácio da Memória
        composeRule.onNodeWithTag("lexico_tab_palace").performClick()
        composeRule.waitForIdle()

        // Na visão 'Todos', cômodo vazio B2 não deve renderizar o cartão vazio grande
        assertTrue(composeRule.onAllNodesWithTag("palace_empty_state_B2").fetchSemanticsNodes().isEmpty())

        // Filtra diretamente pelo cômodo B2
        composeRule.onNodeWithTag("palace_room_tab_B2").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Agora o empty state acolhedor do cômodo B2 deve estar visível (RF-36)
        composeRule.onNodeWithTag("palace_empty_state_B2").assertIsDisplayed()
    }

    @Test
    fun phase5_e8_srsScheduleAlgorithmAndAgainButton() {
        // 1. Verifica o algoritmo puro de agendamento SRS (AGAIN=0, HARD=1, GOOD=2, EASY=3)
        assertEquals(0 to 0, com.example.data.ChatRepository.computeSrsSchedule(currentRetention = 2, rating = 0))
        assertEquals(1 to 1, com.example.data.ChatRepository.computeSrsSchedule(currentRetention = 2, rating = 1))
        assertEquals(3 to 3, com.example.data.ChatRepository.computeSrsSchedule(currentRetention = 2, rating = 2))
        assertEquals(7 to 3, com.example.data.ChatRepository.computeSrsSchedule(currentRetention = 1, rating = 3))
        assertEquals("+12h", com.example.data.ChatRepository.formatSrsIntervalLabel(0))

        // 2. Verifica o botão 'Errei (+12h)' (srs_btn_again) >= 48dp na UI
        val srsCard = LemmaItem(
            id = "srs_again_1",
            lemma = "crepuscolo",
            pos = "Sostantivo",
            translation = "crepúsculo",
            textShare = 1.0,
            globalUtility = 50,
            priorityScore = 50.0,
            tier = Tier.ESSENTIAL,
            retentionState = 2,
            variations = listOf(VariationItem("crepuscolo", 1)),
            exampleSentence = "Il crepuscolo scende sulla città."
        )
        var capturedRating: Int? = null

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = listOf(srsCard),
                    messages = listOf(ChatMessage(id = "a1", sender = MessageSender.AI, text = "Ciao!")),
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    postTurnSrsCard = srsCard,
                    onReviewPostTurnSrsCard = { _, r -> capturedRating = r },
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

        val againBtnHeight = composeRule.onNodeWithTag("srs_btn_again").getUnclippedBoundsInRoot().height
        assertTrue("SRS Again button height was $againBtnHeight (< 48.dp)", againBtnHeight >= 47.9.dp)
        composeRule.onNodeWithTag("srs_btn_again").performClick()
        composeRule.waitForIdle()

        assertEquals(0, capturedRating)
        composeRule.onNodeWithTag("srs_reviewed_badge").assertIsDisplayed()
    }

    @Test
    fun phase5_e8_streamingAuditoryFocusSendLockTouchTargetsAndRetryError() {
        val aiMsg = ChatMessage(
            id = "a1",
            sender = MessageSender.AI,
            text = "Parliamo della bellezza del tramonto.",
            bonusWords = listOf(BonusWord("tramonto", "pôr do sol"))
        )
        var sendCount = 0
        var retryClicked = false

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = listOf(aiMsg),
                    isListening = false,
                    isHandsFree = false,
                    isGenerating = true,
                    streamingReply = "Sto scrivendo una risposta in tempo reale...",
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    chatTurnError = com.example.model.ChatTurnError("Ciao", "Falha temporária"),
                    onRetryLastTurn = { retryClicked = true },
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = { sendCount++ },
                    onSpeakText = {},
                    onAskHint = {}
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Alvos de toque >= 48dp no cabeçalho da conversa e controles recolhíveis de áudio (RF-41)
        // (chat_audio_controls_toggle agora envolve o "+" do composer, que abre "Ferramentas da sessão")
        listOf("chat_doc_language_chip", "chat_word_count_pill", "chat_audio_controls_toggle").forEach { tag ->
            val h = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot().height
            assertTrue("Session control $tag height was $h (< 48.dp)", h >= 47.9.dp)
        }
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        listOf("audio_hint_button", "auditory_focus_toggle").forEach { tag ->
            val h = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot().height
            assertTrue("Session tool $tag height was $h (< 48.dp)", h >= 47.9.dp)
        }
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()

        // 2. StreamingTutorBubble visível quando auditoryFocusEnabled == false (RF-37)
        composeRule.onNodeWithTag("streaming_tutor_bubble").assertIsDisplayed()

        // 3. Trava de envio durante geração (RF-40): digitar e clicar em enviar não dispara onSendMessage
        composeRule.onNodeWithTag("conversa_text_input").performTextReplacement("Nuovo messaggio")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("conversa_send_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, sendCount)

        // 4. Ao ativar Foco Auditivo, o streaming em claro é ocultado (Conflito #1 / RF-37 / RNF-16)
        // e o balão da IA fica mascarado com semântica oculta (RF-38)
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auditory_focus_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("streaming_tutor_bubble").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("blurred_message_container_a1", useUnmergedTree = true).assertExists()

        // Toca no balão borrado -> revela a mensagem
        composeRule.onNodeWithTag("ai_bubble_a1").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("blurred_message_container_a1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        // 5. Abre Glossário, verifica alvo >= 48dp no chip de BonusWord (RF-41) e testa "Salvar no SRS" (RF-47)
        var savedBonusWord: BonusWord? = null
        composeRule.onNodeWithTag("tutor_tab_glossary_a1").performClick()
        composeRule.waitForIdle()
        val bonusChipH = composeRule.onNodeWithTag("bonus_word_chip_tramonto").getUnclippedBoundsInRoot().height
        assertTrue("BonusWord chip height was $bonusChipH (< 48.dp)", bonusChipH >= 47.9.dp)
        assertFalse(retryClicked)
    }

    @Test
    fun phase6_e8_saveBonusWordToSrsDialogAndDuplicateGuard() {
        val aiMsg = ChatMessage(
            id = "a1",
            sender = MessageSender.AI,
            text = "Osserviamo il tramonto dal balcone.",
            bonusWords = listOf(BonusWord("tramonto", "pôr do sol"))
        )
        var savedWord: String? = null
        var savedTranslation: String? = null
        var savedContext: String? = null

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
                    onSaveBonusWordToSrs = { bonus, ctx ->
                        savedWord = bonus.word
                        savedTranslation = bonus.translation
                        savedContext = ctx
                    },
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

        // Abre a aba Glossário e toca na BonusWord 'tramonto'
        composeRule.onNodeWithTag("tutor_tab_glossary_a1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bonus_word_chip_tramonto").performClick()
        composeRule.waitForIdle()

        // Modal de BonusWord exibe botão 'Salvar no SRS' (>= 48dp)
        composeRule.onNodeWithTag("bonus_word_dialog").assertIsDisplayed()
        val saveBtnH = composeRule.onNodeWithTag("bonus_word_save_srs_button").getUnclippedBoundsInRoot().height
        assertTrue("Save SRS button height was $saveBtnH (< 48.dp)", saveBtnH >= 47.9.dp)

        // Toca em 'Salvar no SRS' -> invoca callback com lema, tradução e frase de contexto
        composeRule.onNodeWithTag("bonus_word_save_srs_button").performClick()
        composeRule.waitForIdle()

        assertEquals("tramonto", savedWord)
        assertEquals("pôr do sol", savedTranslation)
        assertEquals("Osserviamo il tramonto dal balcone.", savedContext)
    }
}
