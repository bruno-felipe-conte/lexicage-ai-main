package com.example

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.core.language.StudyLanguageSettings
import com.example.core.study.ChatConversationMode
import com.example.core.study.CorrectionRigor
import com.example.core.study.StudyPreferences
import com.example.data.AppLanguage
import com.example.data.ChatRepository
import com.example.data.VocabularyRepository
import com.example.data.llm.ApiKeyAutoDetector
import com.example.data.llm.ContextBudgetProfile
import com.example.data.llm.ContextPackBuilder
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.data.llm.OpenAiCompatLlmBackend
import com.example.data.llm.ProbeHttpExecutor
import com.example.data.llm.ProbeHttpResponse
import com.example.data.llm.ThinkTagStreamFilter
import com.example.data.local.LexiCageDatabase
import com.example.data.wordcard.WordCardEnrichmentService
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.LemmaItem
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.speech.ShadowingEvaluator
import com.example.speech.SpeechManager
import com.example.ui.ConversaScreen
import com.example.ui.components.WordDropPopover
import com.example.ui.lexico.EnrichedWordCardModal
import com.example.ui.theme.MyApplicationTheme
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class E63ChatExhaustiveCoverageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun resetDbSingleton() {
        runCatching {
            val field = LexiCageDatabase::class.java.getDeclaredField("INSTANCE")
            field.isAccessible = true
            (field.get(null) as? RoomDatabase)?.close()
            field.set(null, null)
        }
    }

    @Test
    fun chat01_fullTwoPhaseTurn_deliversTranslationCorrectionGrammarTipGlossaryVerdictsSummaryAndUi() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        resetDbSingleton()
        StudyLanguageSettings.getInstance(app).resetForTest()
        StudyLanguageSettings.getInstance(app).setTargetLanguage("it-IT")
        val db = LexiCageDatabase.getInstance(app)
        val vocab = VocabularyRepository(app)
        val docId = vocab.processAndSaveTextSuspend(
            "ViaggioRoma.txt",
            "Il museo nazionale di Roma custodisce opere antiche e piazze storiche.",
            language = "it-IT"
        )!!

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val reqBody = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            val isStream = JSONObject(reqBody).optBoolean("stream", false)
            if (isStream) {
                val sse = listOf(
                    """data: {"choices":[{"delta":{"content":"<think>pensando em italiano</think>Che bello! Quando sei andato al museo?\n\n"}}]}""",
                    """data: {"choices":[{"delta":{"content":"Hai visitato anche le piazze storiche?"}}]}""",
                    """data: [DONE]"""
                ).joinToString("\n").toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "text/event-stream")
                exchange.sendResponseHeaders(200, sse.size.toLong())
                exchange.responseBody.use { it.write(sse) }
            } else {
                val phase2Json = """
                    {
                      "reply_translation": "Que legal! Quando você foi ao museu?\n\nVocê visitou também as praças históricas?",
                      "needs_correction": true,
                      "corrected_text": "Sono andato al museo ieri.",
                      "new_words": [
                        {"word": "museo", "translation_pt": "museu"},
                        {"word": "piazze", "translation_pt": "praças"}
                      ],
                      "verdicts": [
                        {"lemma": "museo", "correct": true}
                      ],
                      "grammar_tip": {
                        "rule": "VERBO",
                        "snippet": "vado ieri",
                        "correction": "sono andato ieri",
                        "explanation_pt": "Com 'ieri' no passado próximo, use o auxiliar essere + particípio: 'sono andato'."
                      },
                      "suggested_vocabulary": ["storia", "arte"],
                      "summary": "Viagem e visitas culturais a museus em Roma."
                    }
                """.trimIndent()
                val respBody = JSONObject().put(
                    "choices",
                    JSONArray().put(
                        JSONObject().put("message", JSONObject().put("content", phase2Json))
                    )
                ).toString().toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, respBody.size.toLong())
                exchange.responseBody.use { it.write(respBody) }
            }
        }
        server.start()

        val uiMessages: List<ChatMessage>
        try {
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "local-unit-test-token",
                customPrimaryModel = "openrouter/free",
                customFallbackModels = listOf("openrouter/auto"),
                twoPhaseStreamingEnabled = true,
                ollamaEnabled = false
            )
            val repo = ChatRepository(app, db, LLMManager(app), vocab)
            val convId = repo.openOrCreateDocumentSession(docId)
            val chunks = StringBuilder()

            val (turnRes, _) = repo.enviarMensagemEstudante(
                texto = "Io vado al museo ieri.",
                config = cfg,
                onStreamingChunk = { chunks.append(it) },
                onAiReplyReady = {},
                uiLanguage = "pt"
            )
            assertFalse(chunks.toString().contains("<think>"))
            assertTrue(turnRes.replyText.contains("Che bello!"))

            var aiEntity = db.mensagemDao().getMensagensForConversa(convId).last { it.autor == "AI" }
            for (i in 0..40) {
                delay(100)
                aiEntity = db.mensagemDao().getMensagemById(aiEntity.id)!!
                if (aiEntity.analysisStatus == "DONE") break
            }
            assertEquals("DONE", aiEntity.analysisStatus)
            assertTrue(aiEntity.replyTranslation.contains("Quando você foi ao museu?"))
            assertTrue(aiEntity.replyTranslation.contains("praças históricas?"))
            assertTrue(aiEntity.mainTipText.contains("sono andato"))
            assertTrue(aiEntity.bonusWordsJson.contains("piazze"))

            val userEntity = db.mensagemDao().getMensagensForConversa(convId).last { it.autor == "USER" }
            assertTrue(userEntity.needsCorrection)
            assertEquals("Sono andato al museo ieri.", userEntity.correctedText)

            uiMessages = repo.activeMensagensFlow.first()
        } finally {
            server.stop(0)
            withContext(Dispatchers.IO) { db.clearAllTables() }
            StudyLanguageSettings.getInstance(app).resetForTest()
        }

        // Renderiza ConversaScreen com as mensagens reais persistidas no Room
        val aiMsg = uiMessages.last { it.sender == MessageSender.AI }
        val userMsg = uiMessages.last { it.sender == MessageSender.USER }
        var createdCorrectionPair: Pair<String, String>? = null

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = uiMessages,
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    activeSessionTargetLanguage = "it-IT",
                    studyPrefs = StudyPreferences(correctionRigor = CorrectionRigor.ALL),
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {},
                    onCreateCorrectionCard = { wrong, fixed -> createdCorrectionPair = wrong to fixed }
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Tradução bloco a bloco + toggle individual + toggle global
        composeRule.onNodeWithTag("ai_translation_block_${aiMsg.id}_0", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("ai_translation_block_${aiMsg.id}_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("ai_paragraph_toggle_${aiMsg.id}_0", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(
            composeRule.onAllNodesWithTag("ai_translation_block_${aiMsg.id}_0", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
        composeRule.onNodeWithTag("ai_translation_block_${aiMsg.id}_1", useUnmergedTree = true).assertExists()

        // Toggle global oculta e reexibe ambos (no sheet "Ferramentas da sessão", aberto pelo "+")
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        // A linha expõe o estado liga/desliga (toggleableState) para assertIsOn/Off e TalkBack.
        composeRule.onNodeWithTag("chat_global_translation_toggle").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("chat_global_translation_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_global_translation_toggle").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("chat_global_translation_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_global_translation_toggle").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_translation_block_${aiMsg.id}_0", useUnmergedTree = true).assertExists()

        // 2. Dica gramatical na aba Dica
        composeRule.onNodeWithTag("tutor_tab_tip_${aiMsg.id}", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("sono andato", substring = true, useUnmergedTree = true).assertExists()

        // 3. Glossário na aba Glossário (N)
        composeRule.onNodeWithTag("tutor_tab_glossary_${aiMsg.id}", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bonus_word_chip_museo", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("bonus_word_chip_piazze", useUnmergedTree = true).assertExists()

        // 4. Correção da bolha do usuário + "Criar card da correção"
        composeRule.onNodeWithTag("user_correction_badge_${userMsg.id}", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_create_correction_card_${userMsg.id}", useUnmergedTree = true).performClick()
        assertEquals("Io vado al museo ieri." to "Sono andato al museo ieri.", createdCorrectionPair)
    }

    @Test
    fun chat02_wordTranslationPronunciationPtBrConjugationAndSlowAudio_cloudAndOfflineNative() = runBlocking {
        // 1. Parser com <think> + trailing comma para palavra com conjugação verbal completa
        val rawVerbResponse = """
            <think>Analisando forma verbal "vado"...</think>
            {
              "conceptStudied": "Prima persona singolare del verbo andare.",
              "conceptNative": "Primeira pessoa do singular de 'ir' no presente (eu vou).",
              "translation": "vou",
              "meaning": "Indica deslocamento no presente.",
              "pronunciation": "/ˈva.do/",
              "pronunciationPtBr": "VÁ-dô",
              "articulationTipPtBr": "Pronuncie o 'v' encostando suavemente o lábio inferior nos dentes superiores.",
              "exampleSentence": "Oggi vado al parco.",
              "exampleTranslation": "Hoje vou ao parque.",
              "isVerb": true,
              "verbInfinitive": "andare",
              "conjugationGroup": "1ª conjugação (-are), irregular no presente",
              "currentFormLabel": "1ª pessoa do singular — Presente do Indicativo",
              "conjugationSections": [
                {
                  "tenseOrAspect": "Presente",
                  "rows": [
                    {"personOrLabel": "io", "form": "vado", "isHighlighted": true},
                    {"personOrLabel": "tu", "form": "vai", "isHighlighted": false}
                  ]
                }
              ],
            }
        """.trimIndent()
        val verbCard = WordCardEnrichmentService.parseAiResponseToCard(
            rawText = rawVerbResponse,
            word = "vado",
            languageCode = "it-IT",
            nativeLanguageCode = "pt-BR",
            lemmaId = null,
            supportsConjugationTable = true
        )
        assertNotNull(verbCard)
        assertEquals("vou", verbCard!!.translation)
        assertEquals("VÁ-dô", verbCard.pronunciationPtBr)
        assertTrue(verbCard.articulationTipPtBr.contains("lábio"))
        assertEquals("/ˈva.do/", verbCard.pronunciation)
        assertTrue(verbCard.isVerb)
        assertEquals("andare", verbCard.verbInfinitive)
        assertTrue(verbCard.conjugationSections.first().rows.any { it.form == "vado" && it.isHighlighted })

        // 1b. Recuperação de JSON truncado no meio de conjugationSections (caso real observado em OpenRouter)
        val truncatedThoughtResponse = """
            {
              "conceptStudied": "thought",
              "conceptNative": "pensamento; passado de pensar",
              "translation": "pensamento / pensei",
              "meaning": "Substantivo ou passado do verbo think.",
              "pronunciation": "/θɔt/",
              "pronunciationPtBr": "TÓT",
              "articulationTipPtBr": "Língua leve entre os dentes no 'th'.",
              "exampleSentence": "I thought about that museum today.",
              "exampleTranslation": "Eu pensei naquele museu hoje.",
              "isVerb": true,
              "verbInfinitive": "think",
              "conjugationSections": [
                {
                  "tenseOrAspect": "Past",
                  "rows": [
                    {"personOrLabel": "I", "form": "thought", "isHighlighted": true},
                    {"personOrLabel": "you", "form": "thought", "isHighlighted": false
        """.trimIndent()
        val repairedThoughtCard = WordCardEnrichmentService.parseAiResponseToCard(
            rawText = truncatedThoughtResponse,
            word = "thought",
            languageCode = "en-US",
            nativeLanguageCode = "pt-BR",
            lemmaId = null,
            supportsConjugationTable = true
        )
        assertNotNull(repairedThoughtCard)
        assertEquals("pensamento / pensei", repairedThoughtCard!!.translation)
        assertEquals("TÓT", repairedThoughtCard.pronunciationPtBr)
        assertTrue(repairedThoughtCard.articulationTipPtBr.contains("dentes"))

        // 1c. Sinônimos de chaves retornados por OpenRouter/nemotron-3-ultra ("tense" + "conjugations")
        val synonymConjugationResponse = """
            {
              "conceptStudied": "thought",
              "conceptNative": "pensei (passado de think)",
              "translation": "pensei",
              "meaning": "Passado simples de pensar.",
              "pronunciation": "/θɔt/",
              "pronunciationPtBr": "THÓT",
              "articulationTipPtBr": "Coloque a ponta da língua entre os dentes.",
              "exampleSentence": "I thought about it yesterday.",
              "exampleTranslation": "Eu pensei nisso ontem.",
              "isVerb": true,
              "verbInfinitive": "think",
              "conjugationSections": [
                {
                  "tense": "Simple Past",
                  "conjugations": [
                    {"personOrLabel": "I", "form": "thought", "isHighlighted": true},
                    {"person": "you", "value": "thought", "highlighted": false}
                  ]
                }
              ]
            }
        """.trimIndent()
        val synonymThoughtCard = WordCardEnrichmentService.parseAiResponseToCard(
            rawText = synonymConjugationResponse,
            word = "thought",
            languageCode = "en-US",
            nativeLanguageCode = "pt-BR",
            lemmaId = null,
            supportsConjugationTable = true
        )
        assertNotNull(synonymThoughtCard)
        assertTrue(synonymThoughtCard!!.conjugationSections.isNotEmpty())
        assertEquals("Simple Past", synonymThoughtCard.conjugationSections.first().tenseOrAspect)
        assertEquals(2, synonymThoughtCard.conjugationSections.first().rows.size)
        assertTrue(synonymThoughtCard.conjugationSections.first().rows.first().isHighlighted)
        assertEquals("you", synonymThoughtCard.conjugationSections.first().rows[1].personOrLabel)

        // 2. Fallback offline / NATIVE (1B-1.7B) sem chamar modelo local: 0ms + pronúncia PT-BR
        val app = ApplicationProvider.getApplicationContext<Application>()
        resetDbSingleton()
        val db = LexiCageDatabase.getInstance(app)
        var llmCalled = false
        val service = WordCardEnrichmentService(
            dao = db.wordCardCacheDao(),
            aiFetcher = { _, _, _, _, _ ->
                llmCalled = true
                Result.failure(IllegalStateException("Não deveria chamar modelo local offline"))
            }
        )
        val offlineState = service.getOrEnrich(
            word = "famiglia",
            languageCode = "it-IT",
            posHint = "Substantivo",
            translationHint = "família",
            sentenceContext = "La mia famiglia abita qui.",
            allowCloudFetch = false
        )
        assertFalse(llmCalled)
        val loadedOffline = (offlineState as? com.example.data.wordcard.EnrichedWordCardUiState.Loaded)?.card
            ?: (offlineState as com.example.data.wordcard.EnrichedWordCardUiState.Error).fallbackCard!!
        assertEquals("família", loadedOffline.translation)
        assertTrue(loadedOffline.pronunciationPtBr.contains("lh", ignoreCase = true))

        // 3. Renderiza Balão-Gota + Modal Completo com áudio Normal (1.0x) e Devagar (0.65x) + conjugação
        val spokenRates = mutableListOf<Pair<String, Float>>()
        var savedFromModal = false
        var showFullModal by mutableStateOf(false)
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                if (!showFullModal) {
                    WordDropPopover(
                        word = "vado",
                        state = com.example.data.wordcard.EnrichedWordCardUiState.Loaded(verbCard),
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        isAlreadySavedInSrs = false,
                        beakAtBottom = true,
                        beakCenterXFraction = 0.5f,
                        onSpeakNormal = { spokenRates.add(it to SpeechManager.ISOLATED_NORMAL_RATE) },
                        onSpeakSlow = { spokenRates.add(it to SpeechManager.ISOLATED_SLOW_RATE) },
                        onSaveToSrs = {},
                        onOpenFullCard = { showFullModal = true },
                        onEnrichWithAi = {},
                        onDismiss = {}
                    )
                } else {
                    EnrichedWordCardModal(
                        word = "vado",
                        state = com.example.data.wordcard.EnrichedWordCardUiState.Loaded(verbCard),
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        onDismiss = {},
                        onSpeak = { spokenRates.add(it to SpeechManager.ISOLATED_NORMAL_RATE) },
                        onSpeakSlow = { spokenRates.add(it to SpeechManager.ISOLATED_SLOW_RATE) },
                        onRefreshWithAi = {},
                        onPracticeInChat = {},
                        isSavedInSrs = false,
                        onSaveToSrs = { savedFromModal = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("word_drop_pronunciation_ptbr").assertIsDisplayed()
        composeRule.onNodeWithTag("word_drop_articulation_tip").assertIsDisplayed()
        composeRule.onNodeWithTag("word_drop_concept_ptbr").assertIsDisplayed()
        composeRule.onNodeWithTag("bonus_word_listen_button").performClick()
        composeRule.onNodeWithTag("word_drop_listen_slow_btn").performClick()
        assertTrue(spokenRates.any { it.second == SpeechManager.ISOLATED_NORMAL_RATE })
        assertTrue(spokenRates.any { it.second == SpeechManager.ISOLATED_SLOW_RATE })

        composeRule.onNodeWithTag("word_drop_open_full_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("enriched_word_card_modal").assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_pronunciation_ptbr").assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_pronunciation").assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_conjugation_section").assertExists()
        composeRule.onNodeWithTag("word_card_tts_slow_btn").performClick()
        composeRule.onNodeWithTag("word_card_save_srs_btn").performClick()
        assertTrue(savedFromModal)
    }

    @Test
    fun chat03_replyHintsThinkingRepair_audioHint_autoTitle_conversationModes_andSyncMode() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val reqBodies = mutableListOf<String>()
        server.createContext("/") { exchange ->
            val rawReq = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            reqBodies.add(rawReq)
            val content = when {
                rawReq.contains("Sugest", ignoreCase = true) || rawReq.contains("hints") ->
                    """
                        <think>{"hints":[{"target":"erro","translation_pt":"ignorar"}]}</think>
                        {
                          "hints": [
                            {"target": "Vorrei ordinare un caffè, per favore.", "translation_pt": "Eu gostaria de pedir um café, por favor."},
                            {"target": "Qual è il piatto del giorno?", "translation_pt": "Qual é o prato do dia?"},
                          ],
                        }
                    """.trimIndent()
                rawReq.contains("título curto") -> "Pedido no Café Italiano"
                else ->
                    """
                        {
                          "reply": "Buongiorno! Cosa desidera ordinare?",
                          "reply_translation": "Bom dia! O que deseja pedir?",
                          "needs_correction": false,
                          "corrected_text": "",
                          "new_words": [{"word": "ordinare", "translation_pt": "pedir"}],
                          "verdicts": [],
                          "grammar_tip": null,
                          "suggested_vocabulary": ["contare"],
                          "summary": "Diálogo no café."
                        }
                    """.trimIndent()
            }
            val body = JSONObject().put(
                "choices",
                JSONArray().put(JSONObject().put("message", JSONObject().put("content", content)))
            ).toString().toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "local-unit-test-token",
                customPrimaryModel = "openrouter/free",
                customFallbackModels = emptyList(),
                twoPhaseStreamingEnabled = false,
                ollamaEnabled = false
            )
            val llm = LLMManager(app)
            val hints = llm.generateReplyHints(
                lastTutorMessage = "Buongiorno! Cosa desidera oggi?",
                targetLanguage = "it-IT",
                cefrLevel = "A1",
                config = cfg
            ).getOrThrow()
            assertEquals(2, hints.size)
            assertEquals("Vorrei ordinare un caffè, per favore.", hints[0].first)
            assertEquals("Eu gostaria de pedir um café, por favor.", hints[0].second)

            val title = llm.generateConversationTitle(
                userMessage = "Vorrei un caffè",
                aiReply = "Certo, ecco a lei!",
                config = cfg
            ).getOrThrow()
            assertEquals("Pedido no Café Italiano", title)

            val roleplayPack = ContextPackBuilder.build(
                learnedWordsGlobal = listOf("caffè"),
                chatDocumentLemmas = emptyList(),
                candidateLemmasDetected = emptyList(),
                frequentErrors = emptyList(),
                rollingSummary = "",
                recentHistory = emptyList(),
                targetLanguage = "it-IT",
                conversationMode = ChatConversationMode.ROLEPLAY,
                roleplayScenarioTitle = "Cafeteria em Roma",
                roleplayScenarioContext = "Cliente pedindo café da manhã.",
                budgetProfile = ContextBudgetProfile.CLOUD
            )
            assertTrue(roleplayPack.conversationSystemInstruction.contains("ROLEPLAY"))
            assertTrue(roleplayPack.conversationSystemInstruction.contains("Cafeteria em Roma"))

            val (syncTurn, _) = llm.generateTutorTurn(
                userMessage = "Ciao!",
                contextPack = roleplayPack,
                config = cfg
            )
            assertEquals("Buongiorno! Cosa desidera ordinare?", syncTurn.replyText)
            assertEquals("Bom dia! O que deseja pedir?", syncTurn.replyTranslation)
        } finally {
            server.stop(0)
        }

        // UI: 💡 Como responder?, Sessão (Palavras | Resumo), Alvos do dia 🎯 e ⚙ -> Pedir Dica + 🎧 Foco Auditivo
        var hintAsked = false
        val hintPair = "Vorrei un caffè, per favore." to "Eu gostaria de pedir um café, por favor."
        val targetLemma = LemmaItem(
            id = "t1",
            lemma = "ordinare",
            pos = "Verbo",
            translation = "pedir",
            textShare = 1.0,
            globalUtility = 90,
            priorityScore = 90.0,
            tier = com.example.model.Tier.ESSENTIAL,
            retentionState = 1,
            variations = emptyList(),
            exampleSentence = "Vorrei ordinare un caffè.",
            language = "it-IT"
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = listOf(targetLemma),
                    dailyTargetLemmas = listOf(targetLemma),
                    usedTargetLemmas = setOf("ordinare"),
                    messages = listOf(
                        ChatMessage(
                            id = "ai_h",
                            sender = MessageSender.AI,
                            text = "Cosa desidera ordinare?",
                            replyTranslation = "O que deseja pedir?"
                        )
                    ),
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    activeSessionTargetLanguage = "it-IT",
                    effectiveCefrLevel = "A1",
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = { hintAsked = true },
                    onRequestReplyHints = { _, _ -> listOf(hintPair) }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_daily_targets_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_target_used_ordinare", useUnmergedTree = true).assertExists()

        // 💡 Como responder?
        composeRule.onNodeWithTag("chat_reply_hint_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_reply_hints_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_reply_hint_option_0").assertIsDisplayed()

        // Sessão sheet + Resumo
        composeRule.onNodeWithTag("chat_word_count_pill").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_session_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_session_sheet_close_btn").performClick()
        composeRule.waitForIdle()

        // "+" -> sheet "Ferramentas da sessão" -> 🎧 Foco Auditivo & Pedir Dica
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auditory_focus_toggle").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("audio_hint_button").performScrollTo().performClick()
        assertTrue(hintAsked)
    }

    @Test
    fun chat04_openRouterAndOpenCode_rankingFallbackAndResponseFormatRetry() = runBlocking {
        // 1. Autodetecção + ranking OpenRouter (`openrouter/free` primeiro, sem Groq no fallback)
        val openRouterModelsBody = """
            {
              "data": [
                {"id": "stealth/tinsel-alpha"},
                {"id": "nvidia/nemotron-3.5-lightning:free"},
                {"id": "openrouter/auto"},
                {"id": "openrouter/free"},
                {"id": "google/gemma-4-26b-a4b-it:free"}
              ]
            }
        """.trimIndent()
        val openCodeModelsBody = """
            {
              "data": [
                {"id": "claude-haiku-4-5", "api": {"chat-completions": {}}},
                {"id": "big-pickle", "api": {"chat-completions": {}}},
                {"id": "mimo-v2.6-flash-free", "api": {"chat-completions": {}}}
              ]
            }
        """.trimIndent()
        val executor = ProbeHttpExecutor { url, _ ->
            when {
                url.contains("openrouter.ai") -> ProbeHttpResponse(200, openRouterModelsBody)
                url.contains("opencode.ai") -> ProbeHttpResponse(200, openCodeModelsBody)
                else -> ProbeHttpResponse(404, "{}")
            }
        }

        val orDetected = ApiKeyAutoDetector.detectAndValidate("sk-or-v1-sample-placeholder-token", executor)
        assertTrue(orDetected.isConnected)
        assertEquals("openrouter/free", orDetected.selectedModel)
        val orApplied = ApiKeyAutoDetector.applyDetectionToConfig(
            current = LLMConfig(customFallbackModels = listOf("llama-3.1-8b-instant")),
            rawInput = "sk-or-v1-sample-placeholder-token",
            detected = orDetected
        )
        assertFalse(orApplied.customFallbackModels.contains("llama-3.1-8b-instant"))
        assertTrue(orApplied.customFallbackModels.first().endsWith(":free"))
        assertTrue(orApplied.customFallbackModels.contains("openrouter/auto"))

        val ocDetected = ApiKeyAutoDetector.detectAndValidate("oc_sk_sample_placeholder_token", executor)
        assertTrue(ocDetected.isConnected)
        assertEquals("mimo-v2.6-flash-free", ocDetected.selectedModel)

        // 2. Fallback automático sem response_format quando upstream retorna HTTP 400
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val seenPayloads = mutableListOf<String>()
        val sawResponseFormatRejected = AtomicBoolean(false)
        server.createContext("/") { exchange ->
            val raw = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            seenPayloads.add(raw)
            val obj = JSONObject(raw)
            if (obj.has("response_format") && !sawResponseFormatRejected.getAndSet(true)) {
                val err = """{"error":{"message":"Provider returned error: response_format json_object is not supported for this model"}}"""
                    .toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(400, err.size.toLong())
                exchange.responseBody.use { it.write(err) }
            } else {
                val ok = JSONObject().put(
                    "choices",
                    JSONArray().put(
                        JSONObject().put("message", JSONObject().put("content", """{"reply_translation":"Tudo certo!"}"""))
                    )
                ).toString().toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, ok.size.toLong())
                exchange.responseBody.use { it.write(ok) }
            }
        }
        server.start()
        try {
            val backend = OpenAiCompatLlmBackend(OkHttpClient())
            val res = backend.complete(
                req = LlmRequest(system = "Retorne JSON", turns = listOf("user" to "Ciao"), json = true),
                cfg = LLMConfig(
                    provider = LLMProvider.CUSTOM_API,
                    customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                    customApiKey = "unit-test-token",
                    customPrimaryModel = "google/gemma-4-26b-a4b-it:free",
                    customFallbackModels = emptyList()
                )
            )
            assertTrue("Esperava sucesso no retry sem response_format, obtido: $res", res is LlmResult.Ok)
            assertEquals(2, seenPayloads.size)
            assertTrue(JSONObject(seenPayloads[0]).has("response_format"))
            assertFalse(JSONObject(seenPayloads[1]).has("response_format"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun chat05_nativeOfflineMode_compactPrompt_noEcho_andSecondaryChatControls() = runBlocking {
        // 1. Prompt compacto on-device (0.5B-1.7B): compacto (~40-60 palavras), sem sufixo "\nTutor:" e filtro <think>
        val nativePack = ContextPackBuilder.build(
            learnedWordsGlobal = listOf("casa", "strada"),
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = listOf("strada"),
            frequentErrors = emptyList(),
            rollingSummary = "",
            recentHistory = emptyList(),
            targetLanguage = "it-IT",
            budgetProfile = ContextBudgetProfile.ON_DEVICE
        )
        assertTrue(nativePack.conversationSystemInstruction.length < 480)
        val compactPromptSingle = com.example.data.llm.NativeOnDeviceLlmBackend.buildCompactNativeUserPrompt(listOf("user" to "Ciao!"))
        val compactPromptMulti = com.example.data.llm.NativeOnDeviceLlmBackend.buildCompactNativeUserPrompt(
            listOf("user" to "Ciao!", "model" to "Buongiorno!", "user" to "Come va?")
        )
        assertFalse(compactPromptSingle.contains("\nTutor:"))
        assertFalse(compactPromptMulti.endsWith("\nTutor:"))

        val filter = ThinkTagStreamFilter()
        val streamedOut = filter.feed("<think>ragionamento interno</think>") +
            filter.feed("Ciao! Come stai ") +
            filter.feed("oggi?") +
            filter.flush()
        assertEquals("Ciao! Come stai oggi?", streamedOut)

        // 2. ShadowingEvaluator DP palavra-a-palavra
        val eval = ShadowingEvaluator.evaluate("Buongiorno come stai oggi", "buongiorno stai oggi")
        assertTrue(eval.score in 60..90)
        assertTrue(eval.wordTokens.any { it.status == com.example.speech.ShadowingWordStatus.MISSING })

        // 3. Favorito + busca full-text FTS4 no ChatRepository
        val app = ApplicationProvider.getApplicationContext<Application>()
        resetDbSingleton()
        StudyLanguageSettings.getInstance(app).resetForTest()
        StudyLanguageSettings.getInstance(app).setTargetLanguage("it-IT")
        val db = LexiCageDatabase.getInstance(app)
        val vocab = VocabularyRepository(app)
        val repo = ChatRepository(app, db, LLMManager(app), vocab)
        val convId = repo.criarConversaLivre()
        val msg = com.example.data.local.MensagemEntity(
            id = "m_fts_1",
            conversaId = convId,
            autor = "AI",
            texto = "Il colosseo antico è meraviglioso a Roma.",
            replyTranslation = "O Coliseu antigo é maravilhoso em Roma.",
            criadaEm = 1234L
        )
        db.mensagemDao().insertMensagem(msg)
        db.mensagemDao().setFavorite("m_fts_1", true)
        val hits = repo.searchMessagesFts("colosseo")
        assertTrue(hits.any { it.messageId == "m_fts_1" })
        assertTrue(db.mensagemDao().getMensagemById("m_fts_1")!!.isFavorite)

        withContext(Dispatchers.IO) { db.clearAllTables() }
        StudyLanguageSettings.getInstance(app).resetForTest()
    }
}
