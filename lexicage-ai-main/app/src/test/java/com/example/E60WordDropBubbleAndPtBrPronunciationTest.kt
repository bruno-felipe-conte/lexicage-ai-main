package com.example

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.core.language.PtBrPhoneticFallback
import com.example.core.study.CorrectionRigor
import com.example.core.study.StudyPreferences
import com.example.core.tts.HybridTtsRouter
import com.example.core.tts.NetworkConnectivityChecker
import com.example.core.tts.TtsAudioOutput
import com.example.core.tts.TtsDiskCache
import com.example.core.tts.TtsLayer
import com.example.core.tts.TtsRequest
import com.example.core.tts.engines.TtsEngine
import com.example.core.tts.playback.AudioPlaybackAdapter
import com.example.data.AppLanguage
import com.example.data.local.LexiCageDatabase
import com.example.data.local.WordCardCacheEntity
import com.example.data.wordcard.EnrichedWordCard
import com.example.data.wordcard.EnrichedWordCardUiState
import com.example.data.wordcard.WordCardEnrichmentService
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.speech.SpeechManager
import com.example.ui.ConversaScreen
import com.example.ui.components.computeWordDropPlacement
import com.example.ui.lexico.EnrichedWordCardModal
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class E60WordDropBubbleAndPtBrPronunciationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private val tempDbFiles = mutableListOf<String>()

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        tempDbFiles.forEach { name ->
            app.deleteDatabase(name)
            File(app.getDatabasePath(name).path).delete()
        }
    }

    private fun newInMemoryDb(): LexiCageDatabase =
        Room.inMemoryDatabaseBuilder(app, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    @Test
    fun rf206_ptBrPhoneticFallback_generatesStressedSyllablesAndTipsAcrossLanguages() {
        val thought = PtBrPhoneticFallback.estimate("en-US", "thought")
        assertTrue(thought.syllabicPtBr.contains("TÓT"))
        assertTrue(thought.articulationTipPtBr.contains("'th'", ignoreCase = true))

        val famiglia = PtBrPhoneticFallback.estimate("it-IT", "famiglia")
        assertTrue(famiglia.syllabicPtBr.contains("lhi", ignoreCase = true))
        assertTrue(famiglia.syllabicPtBr.any { it.isUpperCase() })
        assertTrue(famiglia.articulationTipPtBr.contains("lhi", ignoreCase = true))

        val bonjour = PtBrPhoneticFallback.estimate("fr-FR", "bonjour")
        assertTrue(bonjour.syllabicPtBr.any { it.isUpperCase() })
        assertTrue(bonjour.articulationTipPtBr.isNotBlank())

        val calle = PtBrPhoneticFallback.estimate("es-ES", "calle")
        assertTrue(calle.syllabicPtBr.contains("lh", ignoreCase = true))
        assertTrue(calle.syllabicPtBr.any { it.isUpperCase() })

        val schule = PtBrPhoneticFallback.estimate("de-DE", "schule")
        assertTrue(schule.syllabicPtBr.startsWith("XU", ignoreCase = true))

        val japanese = PtBrPhoneticFallback.estimate("ja-JP", "日本語")
        assertEquals("日本語", japanese.syllabicPtBr)
        assertTrue(japanese.articulationTipPtBr.contains("0,65x"))
    }

    @Test
    fun rf208_rf209_serviceUsesContextOnFirstFetch_cachesAtZeroMs_upgradesLegacy_andRespectsOffline() {
        runBlocking {
            val db = newInMemoryDb()
            try {
                val dao = db.wordCardCacheDao()
                var capturedContext = ""
                var networkCalls = 0
                val service = WordCardEnrichmentService(
                    dao = dao,
                    aiFetcher = { _, _, _, _, _ -> error("Should prefer contextualAiFetcher") },
                    contextualAiFetcher = { _, _, _, _, _, sentenceCtx ->
                        networkCalls++
                        capturedContext = sentenceCtx
                        Result.success(
                            """
                            {
                              "conceptStudied": "Passado do verbo think.",
                              "conceptNative": "<b>Pensou</b>; ideia formada na mente.",
                              "translation": "pensou / pensamento",
                              "meaning": "Usado aqui como passado de 'think' (achar/pensar).",
                              "pronunciation": "/θɔːt/",
                              "pronunciationPtBr": "tót (<b>TÓT</b>)",
                              "articulationTipPtBr": "Língua leve entre os dentes no 'th'.",
                              "exampleSentence": "I thought it was great.",
                              "exampleTranslation": "Eu achei ótimo.",
                              "isVerb": false
                            }
                            """.trimIndent()
                        )
                    }
                )

                // 1. Offline / Nativo (allowCloudFetch = false) não chama IA
                val offlineResult = service.getOrEnrich(
                    word = "thought",
                    languageCode = "en-US",
                    translationHint = "pensou",
                    sentenceContext = "I thought about that yesterday.",
                    allowCloudFetch = false
                )
                assertTrue(offlineResult is EnrichedWordCardUiState.Loaded)
                val offlineCard = (offlineResult as EnrichedWordCardUiState.Loaded).card
                assertEquals("LOCAL_FALLBACK", offlineCard.source)
                assertTrue(offlineCard.pronunciationPtBr.isNotBlank())
                assertEquals(0, networkCalls)

                // 2. Primeira chamada online envia frase de contexto e sanitiza HTML
                val first = service.getOrEnrich(
                    word = "thought",
                    languageCode = "en-US",
                    sentenceContext = "I thought about that yesterday.",
                    allowCloudFetch = true
                )
                assertTrue(first is EnrichedWordCardUiState.Loaded)
                val firstCard = (first as EnrichedWordCardUiState.Loaded).card
                assertEquals(1, networkCalls)
                assertEquals("I thought about that yesterday.", capturedContext)
                assertEquals("Pensou; ideia formada na mente.", firstCard.conceptNative)
                assertFalse(firstCard.conceptNative.contains("<b>"))
                assertTrue(firstCard.pronunciationPtBr.contains("TÓT"))
                assertTrue(firstCard.articulationTipPtBr.contains("dentes"))

                // 3. Segunda chamada usa cache em 0ms sem chamar IA novamente
                val cached = service.getOrEnrich(
                    word = "thought",
                    languageCode = "en-US",
                    sentenceContext = "Outra frase",
                    allowCloudFetch = true
                )
                assertTrue(cached is EnrichedWordCardUiState.Loaded)
                assertEquals(1, networkCalls)
                assertFalse((cached as EnrichedWordCardUiState.Loaded).needsBackgroundPtBrRefresh)

                // 4. Card legado (v16 sem pronunciationPtBr) abre imediato com fallback local e pede refresh silencioso
                dao.upsert(
                    WordCardCacheEntity(
                        cacheKey = "it-IT|ciao|pt-BR",
                        word = "ciao",
                        languageCode = "it-IT",
                        nativeLanguageCode = "pt-BR",
                        conceptStudied = "Saluto informale.",
                        conceptNative = "Cumprimento informal.",
                        translation = "olá / tchau",
                        meaning = "Usado ao chegar ou sair.",
                        pronunciation = "/ˈtʃa.o/",
                        exampleSentence = "Ciao amico!",
                        exampleTranslation = "Olá amigo!",
                        isVerb = false,
                        verbInfinitive = "",
                        conjugationGroup = "",
                        currentFormLabel = "",
                        conjugationTableJson = "[]",
                        source = "AI",
                        updatedAt = 1000L,
                        pronunciationPtBr = "",
                        articulationTipPtBr = ""
                    )
                )
                val legacy = service.getOrEnrich(
                    word = "ciao",
                    languageCode = "it-IT",
                    allowCloudFetch = true
                )
                assertTrue(legacy is EnrichedWordCardUiState.Loaded)
                val legacyLoaded = legacy as EnrichedWordCardUiState.Loaded
                assertTrue(legacyLoaded.card.pronunciationPtBr.isNotBlank())
                assertTrue(legacyLoaded.needsBackgroundPtBrRefresh)
                assertEquals(1, networkCalls)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun rf205_dualVerification_wordDropPlacementNeverClipsAtTopLeftOrRightEdges() {
        val container = IntSize(width = 1080, height = 2200)
        val popup = IntSize(width = 880, height = 460)
        val topSafe = 160
        val margin = 32
        val gap = 20

        // 1. No meio -> posiciona acima com bico embaixo
        val mid = computeWordDropPlacement(Offset(540f, 1100f), container, popup, topSafe, margin, gap)
        assertTrue(mid.beakAtBottom)
        assertTrue(mid.offsetY >= topSafe)
        assertTrue(mid.offsetX >= margin)
        assertTrue(mid.offsetX + popup.width <= container.width - margin)

        // 2. Perto do topo -> inverte abaixo da palavra sem invadir topSafe
        val nearTop = computeWordDropPlacement(Offset(540f, 190f), container, popup, topSafe, margin, gap)
        assertFalse(nearTop.beakAtBottom)
        assertTrue(nearTop.offsetY >= 190)
        assertTrue(nearTop.offsetY + popup.height <= container.height - margin)

        // 3. Borda esquerda e borda direita -> clampa dentro das margens horizontais e mantém bico interno
        val leftEdge = computeWordDropPlacement(Offset(18f, 900f), container, popup, topSafe, margin, gap)
        assertEquals(margin, leftEdge.offsetX)
        assertTrue(leftEdge.beakCenterXFraction in 0.14f..0.86f)

        val rightEdge = computeWordDropPlacement(Offset(1070f, 900f), container, popup, topSafe, margin, gap)
        assertEquals(container.width - popup.width - margin, rightEdge.offsetX)
        assertTrue(rightEdge.beakCenterXFraction in 0.14f..0.86f)
    }

    @Test
    fun rf207_isolatedWordRates_doNotMutateGlobalSpeechSettings() {
        runBlocking {
            assertEquals(1.0f, SpeechManager.ISOLATED_NORMAL_RATE, 0.001f)
            assertEquals(0.65f, SpeechManager.ISOLATED_SLOW_RATE, 0.001f)

            val recordedRequests = CopyOnWriteArrayList<TtsRequest>()
            val tempAudio = File(app.cacheDir, "fake_tts_${UUID.randomUUID()}.mp3").apply {
                writeBytes(byteArrayOf(1, 2, 3, 4))
            }
            val fakeOnlineEngine = object : TtsEngine {
                override val layer: TtsLayer = TtsLayer.ONLINE
                override suspend fun synthesize(request: TtsRequest): TtsAudioOutput {
                    recordedRequests.add(request)
                    return TtsAudioOutput.EncodedFile(
                        file = tempAudio,
                        mimeType = "audio/mpeg",
                        applyPlayerSpeed = false,
                        providerTag = "test_online"
                    )
                }
                override fun stop() = Unit
                override fun release() = Unit
            }
            val fakeAdapter = object : AudioPlaybackAdapter {
                override suspend fun playEncodedFile(file: File, playbackSpeed: Float, applyPlayerSpeed: Boolean) = Unit
                override suspend fun playRawPcm(samples: FloatArray, sampleRate: Int) = Unit
                override fun stopImmediate() = Unit
                override fun release() = Unit
            }

            val router = HybridTtsRouter(
                context = app,
                diskCache = TtsDiskCache(File(app.cacheDir, "tts_e60_test_${UUID.randomUUID()}")),
                networkChecker = object : NetworkConnectivityChecker {
                    override fun hasValidatedInternet(): Boolean = true
                },
                onlineEngineOverride = fakeOnlineEngine,
                playbackAdapterOverride = fakeAdapter
            )
            try {
                router.setSpeed(1.15f)
                assertEquals(1.15f, router.settings.value.speed, 0.001f)

                router.speak("thought", locale = "en-US", speedOverride = SpeechManager.ISOLATED_SLOW_RATE)
                delay(200)
                router.speak("thought", locale = "en-US", speedOverride = SpeechManager.ISOLATED_NORMAL_RATE)
                delay(200)

                assertTrue(recordedRequests.any { it.speed == SpeechManager.ISOLATED_SLOW_RATE })
                assertTrue(recordedRequests.any { it.speed == SpeechManager.ISOLATED_NORMAL_RATE })
                assertEquals(
                    "Velocidade global do usuário jamais deve ser alterada por áudio isolado",
                    1.15f,
                    router.settings.value.speed,
                    0.001f
                )
            } finally {
                router.destroy()
                tempAudio.delete()
            }
        }
    }

    @Test
    fun rf205_rf207_rf210_conversaWordDropAndUserCorrectionTap_renderPtBrControlsAndFullCard() {
        val isolatedCalls = mutableListOf<Pair<String, Float>>()
        var promotedToFull = false
        var openedWord = ""

        val aiMsg = ChatMessage(
            id = "ai1",
            sender = MessageSender.AI,
            text = "Thought is powerful.",
            replyTranslation = "O pensamento é poderoso.",
            bonusWords = listOf(BonusWord(word = "Thought", translation = "pensamento"))
        )
        val userMsg = ChatMessage(
            id = "u1",
            sender = MessageSender.USER,
            text = "I thinked about it.",
            needsCorrection = true,
            correctedText = "I thought about it."
        )

        val dropCard = EnrichedWordCard(
            cacheKey = "en-US|thought|pt-BR",
            word = "Thought",
            languageCode = "en-US",
            nativeLanguageCode = "pt-BR",
            conceptStudied = "An idea or opinion produced by thinking.",
            conceptNative = "Ideia formada pela mente; também o passado de think.",
            translation = "pensamento / pensou",
            meaning = "Substantivo ou passado do verbo think.",
            pronunciation = "/θɔːt/",
            pronunciationPtBr = "TÓT",
            articulationTipPtBr = "Língua leve entre os dentes no 'th'.",
            exampleSentence = "A good thought!",
            exampleTranslation = "Um bom pensamento!",
            isVerb = false,
            verbInfinitive = "",
            conjugationGroup = "",
            currentFormLabel = "",
            conjugationSections = emptyList(),
            supportsConjugationTable = true,
            source = "AI"
        )
        var dropState by mutableStateOf<EnrichedWordCardUiState?>(null)

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = listOf(aiMsg, userMsg),
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    activeSessionTargetLanguage = "en-US",
                    studyPrefs = StudyPreferences(correctionRigor = CorrectionRigor.ALL),
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {},
                    wordDropState = dropState,
                    onOpenWordDrop = { word, _, _ ->
                        openedWord = word
                        dropState = EnrichedWordCardUiState.Loaded(dropCard.copy(word = word))
                    },
                    onDismissWordDrop = { dropState = null },
                    onPromoteWordDropToFullCard = { promotedToFull = true },
                    onSpeakIsolatedWord = { w, rate -> isolatedCalls.add(w to rate) }
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Toque na palavra da bolha da IA abre balão-gota + áudio 1.0x + pronúncia PT-BR
        val aiTextNode = composeRule.onNodeWithText("Thought is powerful.", useUnmergedTree = true)
        aiTextNode.performTouchInput { click(Offset(5f, centerY)) }
        composeRule.waitForIdle()

        assertTrue(
            "Esperava chamada de áudio isolado para 'Thought', obtido isolatedCalls=$isolatedCalls, openedWord='$openedWord'",
            isolatedCalls.any { it.first.equals("Thought", ignoreCase = true) && it.second == SpeechManager.ISOLATED_NORMAL_RATE }
        )
        assertEquals("Thought", openedWord)
        composeRule.onNodeWithTag("bonus_word_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("word_drop_pronunciation_ptbr").assertIsDisplayed()
        composeRule.onNodeWithTag("word_drop_articulation_tip").assertIsDisplayed()
        composeRule.onNodeWithTag("word_drop_concept_ptbr").assertIsDisplayed()

        // Verifica alvos >= 48dp nos botões do balão-gota
        listOf(
            "bonus_word_listen_button",
            "word_drop_listen_slow_btn",
            "bonus_word_save_srs_button",
            "word_drop_open_full_btn",
            "bonus_word_close_button"
        ).forEach { tag ->
            val h = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot().height
            assertTrue("$tag altura=$h (< 48dp)", h >= 47.9.dp)
        }

        // Tocar 0.65x dispara áudio devagar isolado
        composeRule.onNodeWithTag("word_drop_listen_slow_btn").performClick()
        assertTrue(isolatedCalls.any { it.second == SpeechManager.ISOLATED_SLOW_RATE })

        // Tocar 'Ver completo' promove para Card Completo e fecha gota
        composeRule.onNodeWithTag("word_drop_open_full_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(promotedToFull)

        // 2. Expande correção na bolha do usuário e toca palavra corrigida -> abre balão-gota
        composeRule.onNodeWithTag("user_correction_badge_u1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("user_correction_text_u1", useUnmergedTree = true)
            .performTouchInput { click(Offset(6f, centerY)) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bonus_word_dialog").assertIsDisplayed()
    }

    @Test
    fun rf210_enrichedWordCardModal_showsPtBrPronunciationSlowAudioAndSaveSrs() {
        var normalSpoken = ""
        var slowSpoken = ""
        var savedToSrs = false

        val sampleCard = EnrichedWordCard(
            cacheKey = "en-US|thought|pt-BR",
            word = "thought",
            languageCode = "en-US",
            nativeLanguageCode = "pt-BR",
            conceptStudied = "Product of thinking.",
            conceptNative = "Ideia pensada.",
            translation = "pensamento",
            meaning = "Substantivo ou passado de think.",
            pronunciation = "/θɔːt/",
            pronunciationPtBr = "TÓT",
            articulationTipPtBr = "Língua leve entre os dentes.",
            exampleSentence = "What a thought!",
            exampleTranslation = "Que ideia!",
            isVerb = false,
            verbInfinitive = "",
            conjugationGroup = "",
            currentFormLabel = "",
            conjugationSections = emptyList(),
            supportsConjugationTable = true,
            source = "AI"
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                EnrichedWordCardModal(
                    word = "thought",
                    state = EnrichedWordCardUiState.Loaded(sampleCard),
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onDismiss = {},
                    onSpeak = { normalSpoken = it },
                    onSpeakSlow = { slowSpoken = it },
                    isSavedInSrs = false,
                    onSaveToSrs = { savedToSrs = true },
                    onRefreshWithAi = {},
                    onPracticeInChat = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("word_card_pronunciation_ptbr").assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_articulation_tip").assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_pronunciation").assertIsDisplayed()

        assertTrue(composeRule.onNodeWithTag("word_card_tts_slow_btn").getUnclippedBoundsInRoot().height >= 47.9.dp)
        assertTrue(composeRule.onNodeWithTag("word_card_save_srs_btn").getUnclippedBoundsInRoot().height >= 47.9.dp)

        composeRule.onNodeWithTag("word_card_tts_btn").performClick()
        assertEquals("thought", normalSpoken)
        composeRule.onNodeWithTag("word_card_tts_slow_btn").performClick()
        assertEquals("thought", slowSpoken)
        composeRule.onNodeWithTag("word_card_save_srs_btn").performClick()
        assertTrue(savedToSrs)
    }
}
