package com.example

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import com.example.core.language.LanguageCatalog
import com.example.core.language.PtBrPhoneticFallback
import com.example.core.tts.OnlineTtsProvider
import com.example.core.tts.SpokenWordHighlight
import com.example.core.tts.TtsSettings
import com.example.core.tts.VoiceCatalog
import com.example.core.tts.engines.EdgeNeuralTtsClient
import com.example.core.tts.playback.estimateWordTimings
import com.example.data.AppLanguage
import com.example.data.UiPreferencesRepository
import com.example.data.llm.LLMConfig
import com.example.data.wordcard.EnrichedWordCard
import com.example.data.wordcard.EnrichedWordCardUiState
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.AjustesScreen
import com.example.ui.ConversaScreen
import com.example.ui.LexiTopBar
import com.example.ui.TopBarMode
import com.example.ui.ajustes.SettingsCategory
import com.example.ui.resolveBlockWordHighlightRange
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class E2NavigationTtsPhoneticsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rf250_edgeNeuralGoldenVectorDefaultProviderAndAll12LocalesVoices() {
        // Golden vector verificado contra nexomente/node_modules/msedge-tts/dist/SecMsGec.js
        val exactVector = EdgeNeuralTtsClient.computeSecMsGecV2(
            "1338000000000000006A5AA1D4EAFF4E9FB37E23D68491D6F4"
        )
        assertEquals(
            "E4BEBCEF36D6D402-42F1A44C8593F8E827E5EA3C7788E5506FFD98B0CB90377A0FB30790CB07C84A",
            exactVector
        )
        val synthUrl = EdgeNeuralTtsClient.buildSynthUrl("conn-123", nowMs = 1_743_465_600_000L)
        assertTrue(synthUrl.contains("Sec-MS-GEC="))
        assertTrue(synthUrl.contains("Sec-MS-GEC-Version=2-143.0.3650.96"))
        assertTrue(synthUrl.contains("ConnectionId=conn-123"))

        // EDGE_FREE é o provedor online padrão
        val defaultCfg = TtsSettings()
        assertEquals(OnlineTtsProvider.EDGE_FREE, defaultCfg.onlineProvider)

        // 3 vozes do nexomente em pt-BR
        val ptBrVoices = VoiceCatalog.voicesFor(OnlineTtsProvider.EDGE_FREE, "pt-BR").map { it.id }
        assertTrue(ptBrVoices.contains("pt-BR-FranciscaNeural"))
        assertTrue(ptBrVoices.contains("pt-BR-AntonioNeural"))
        assertTrue(ptBrVoices.contains("pt-BR-ThalitaMultilingualNeural"))

        // Todos os 11 idiomas selecionáveis possuem vozes nativas dedicadas
        assertEquals(11, LanguageCatalog.allStudyLanguages.size)
        LanguageCatalog.allStudyLanguages.forEach { lang ->
            val voices = VoiceCatalog.voicesFor(OnlineTtsProvider.EDGE_FREE, lang.bcp47Code)
            assertTrue("Sem voz EDGE_FREE para ${lang.bcp47Code}", voices.isNotEmpty())
            assertTrue(
                "Voz compatível esperada para ${lang.bcp47Code}",
                VoiceCatalog.isVoiceCompatibleWithLocale(
                    OnlineTtsProvider.EDGE_FREE,
                    VoiceCatalog.defaultVoiceId(OnlineTtsProvider.EDGE_FREE, lang.bcp47Code),
                    lang.bcp47Code
                )
            )
        }
    }

    @Test
    fun rf251_phoneticFallbackAndPromptRuleCoverAll11Languages() {
        val samples = mapOf(
            "it-IT" to "famiglia",
            "en-US" to "thought",
            "es-ES" to "calle",
            "fr-FR" to "bonjour",
            "de-DE" to "schule",
            "pt-PT" to "pequeno",
            "nb-NO" to "kjøkken",
            "ru-RU" to "молоко",
            "ja-JP" to "わたし",
            "zh-CN" to "zhongguo",
            "th-TH" to "sawasdee"
        )
        assertEquals(LanguageCatalog.allStudyLanguages.size, samples.size)
        samples.forEach { (locale, word) ->
            val est = PtBrPhoneticFallback.estimate(locale, word)
            assertTrue("Silábica vazia para $locale", est.syllabicPtBr.isNotBlank())
            assertTrue(
                "Regra de prompt vazia para $locale",
                PtBrPhoneticFallback.languagePhoneticPromptRule(locale).length > 30
            )
        }
        val russian = PtBrPhoneticFallback.estimate("ru-RU", "молоко")
        assertTrue(
            russian.syllabicPtBr.contains("ma", ignoreCase = true) ||
                russian.syllabicPtBr.contains("l", ignoreCase = true)
        )
        val japanese = PtBrPhoneticFallback.estimate("ja-JP", "すみません")
        assertTrue(japanese.syllabicPtBr.contains("-"))
    }

    @Test
    fun rf255_estimateWordTimingsAndBlockHighlightRangeSupportSingleAndFullPlayback() {
        val timings = estimateWordTimings("Ciao amico mio!", totalDurationMs = 1500L)
        assertEquals(3, timings.size)
        assertTrue(timings[1].offsetMs > timings[0].offsetMs)

        val block = "Oggi vado al parco."
        val singleRange = resolveBlockWordHighlightRange(
            origBlock = block,
            spokenText = block,
            startChar = 5,
            endChar = 9
        )
        assertEquals(5 until 9, singleRange)

        val fullMsg = "Ciao amico.\n\nOggi vado al parco."
        val vadoIdx = fullMsg.indexOf("vado")
        val fullRange = resolveBlockWordHighlightRange(
            origBlock = block,
            spokenText = fullMsg,
            startChar = vadoIdx,
            endChar = vadoIdx + 4
        )
        assertEquals(5 until 9, fullRange)

        // Palavra em outro bloco não deve iluminar este bloco
        val otherBlockRange = resolveBlockWordHighlightRange(
            origBlock = "Ciao amico.",
            spokenText = fullMsg,
            startChar = vadoIdx,
            endChar = vadoIdx + 4
        )
        assertNull(otherBlockRange)
    }

    @Test
    fun rf249_ajustesTopBarBackButtonNavigatesOutWithoutConversation() {
        var backClicks = 0
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                LexiTopBar(
                    activeDocName = "",
                    solidCoverage = 0.0,
                    todayCoverage = 0.0,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    mode = TopBarMode.COMPACT,
                    contextTitle = "Ajustes",
                    onNavigateBack = { backClicks++ }
                )
            }
        }
        composeRule.waitForIdle()
        val backBtn = composeRule.onNodeWithTag("top_bar_back_to_chat_button")
        backBtn.assertIsDisplayed()
        assertTrue(backBtn.getUnclippedBoundsInRoot().height >= 47.9.dp)
        backBtn.performClick()
        assertEquals(1, backClicks)
    }

    @Test
    fun rf252_rf253_rf254_chatWordDropAllWordsTranslateBelowAudioAndOverflowMenu() {
        val spoken = mutableListOf<String>()
        val tappedWords = mutableListOf<String>()
        var wordDropState by mutableStateOf<EnrichedWordCardUiState?>(null)
        val msg = ChatMessage(
            id = "m1",
            sender = MessageSender.AI,
            text = "Questo libro.\n\nParliamo insieme.",
            replyTranslation = "Este livro.\n\nConversamos juntos.",
            bonusWords = listOf(BonusWord(word = "libro", translation = "livro"))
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
                    activeSessionTargetLanguage = "it-IT",
                    targetLanguage = "it-IT",
                    audioWordHighlightEnabled = true,
                    activeWordHighlight = SpokenWordHighlight(
                        spokenText = msg.text,
                        startChar = 7,
                        endChar = 12
                    ),
                    wordDropState = wordDropState,
                    onOpenWordDrop = { word, _, _ ->
                        tappedWords.add(word)
                        val est = PtBrPhoneticFallback.estimate("it-IT", word)
                        wordDropState = EnrichedWordCardUiState.Loaded(
                            card = EnrichedWordCard(
                                cacheKey = "k_$word",
                                word = word,
                                languageCode = "it-IT",
                                nativeLanguageCode = "pt-BR",
                                conceptStudied = "Substantivo masculino.",
                                conceptNative = "Objeto de leitura.",
                                translation = "livro",
                                meaning = "Livro.",
                                pronunciation = "/ˈli.bro/",
                                exampleSentence = msg.text,
                                exampleTranslation = msg.replyTranslation.orEmpty(),
                                isVerb = false,
                                verbInfinitive = "",
                                conjugationGroup = "",
                                currentFormLabel = "",
                                conjugationSections = emptyList(),
                                supportsConjugationTable = false,
                                source = "TEST",
                                pronunciationPtBr = est.syllabicPtBr,
                                articulationTipPtBr = est.articulationTipPtBr
                            )
                        )
                    },
                    onDismissWordDrop = { wordDropState = null },
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = { spoken.add(it) },
                    onAskHint = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Tradução oculta inicialmente + botão de tradução abaixo do botão de áudio da frase (>= 48dp)
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_block_m1_0", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        val audioBounds = composeRule.onNodeWithTag("ai_block_speak_button_m1_0", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val translateBounds = composeRule.onNodeWithTag("ai_paragraph_toggle_m1_0", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(audioBounds.height >= 47.9.dp)
        assertTrue(translateBounds.height >= 47.9.dp)
        assertTrue("Ícone de tradução deve ficar abaixo do áudio isolado", translateBounds.top >= audioBounds.bottom - 1.dp)

        // Clicar no botão de tradução expande e recolhe suavemente
        composeRule.onNodeWithTag("ai_paragraph_toggle_m1_0", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_translation_block_m1_0", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("ai_paragraph_toggle_m1_0", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("ai_translation_block_m1_0", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        // Clicar em palavra NÃO-bônus ("Parliamo insieme.") abre WordDrop com pronúncia melhorada
        composeRule.onNodeWithText("Parliamo insieme.", useUnmergedTree = true)
            .performTouchInput { click(Offset(20f, centerY)) }
        composeRule.waitForIdle()
        assertTrue(
            "Esperava toque em palavra não-bônus de 'Parliamo insieme.', mas veio tappedWords=$tappedWords",
            tappedWords.any { it.equals("Parliamo", ignoreCase = true) || it.equals("insieme", ignoreCase = true) }
        )
        composeRule.onNodeWithTag("bonus_word_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("word_drop_pronunciation_ptbr", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("bonus_word_close_button").performClick()
        composeRule.waitForIdle()

        // Botão global de traduções foi removido do Session Tools Sheet
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("chat_global_translation_toggle").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()

        // Rodapé enxuto: Favoritar, Reportar, ⋯ fora; Reproduzir tudo, Copiar, Repetir frase, Regenerar dentro de ⋯
        composeRule.onNodeWithTag("msg_favorite_btn_m1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("ai_report_button_m1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("ai_overflow_menu_m1", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("ai_speak_button_m1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("ai_copy_button_m1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("ai_regenerate_button_m1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("ai_overflow_menu_m1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_speak_button_m1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("ai_copy_button_m1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("ai_shadowing_btn_m1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("ai_regenerate_button_m1", useUnmergedTree = true).assertExists()
    }

    @Test
    fun rf255_ajustesAppearanceSwitchControlsWordHighlightPreference() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        assertTrue(UiPreferencesRepository.loadAudioWordHighlightEnabled(app))
        var currentEnabled by mutableStateOf(true)
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AjustesScreen(
                    currentTheme = ThemeConfig.Default,
                    useLocalServer = false,
                    llmConfig = LLMConfig(),
                    availableGeminiModels = emptyList(),
                    isFetchingModels = false,
                    consolidatedCount = 0,
                    masteredCount = 0,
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
                    onResetDatabase = {},
                    initialCategory = SettingsCategory.APPEARANCE,
                    audioWordHighlightEnabled = currentEnabled,
                    onSetAudioWordHighlightEnabled = { enabled ->
                        currentEnabled = enabled
                        UiPreferencesRepository.saveAudioWordHighlightEnabled(app, enabled)
                    }
                )
            }
        }
        composeRule.waitForIdle()
        val switchNode = composeRule.onNodeWithTag("switch_audio_word_highlight_enabled")
        switchNode.performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertFalse(currentEnabled)
        assertFalse(UiPreferencesRepository.loadAudioWordHighlightEnabled(app))
        // Restaura padrão para não poluir testes irmãos
        UiPreferencesRepository.saveAudioWordHighlightEnabled(app, true)
    }
}
