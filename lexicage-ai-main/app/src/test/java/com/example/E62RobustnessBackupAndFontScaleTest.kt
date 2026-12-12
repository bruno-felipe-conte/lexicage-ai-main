package com.example

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.core.language.StudyLanguageSettings
import com.example.core.study.CorrectionRigor
import com.example.core.study.StudyPreferences
import com.example.core.tts.OnlineTtsProvider
import com.example.core.tts.TtsDiskCache
import com.example.core.tts.TtsMode
import com.example.core.tts.TtsRequest
import com.example.core.tts.TtsSettings
import com.example.core.tts.engines.OnlineTtsEngine
import com.example.data.AppLanguage
import com.example.data.ChatRepository
import com.example.data.VocabularyRepository
import com.example.data.backup.LocalBackupManager
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.TutorTurnParser
import com.example.data.local.LexiCageDatabase
import com.example.data.local.MensagemEntity
import com.example.data.local.VocabTetrisBoardEntity
import com.example.data.local.VocabTetrisWordProgressEntity
import com.example.data.local.WordCardCacheEntity
import com.example.data.wordcard.EnrichedWordCard
import com.example.data.wordcard.EnrichedWordCardUiState
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.AjustesScreen
import com.example.ui.ConversaScreen
import com.example.ui.components.WordDropPopover
import com.example.ui.theme.MyApplicationTheme
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class E62RobustnessBackupAndFontScaleTest {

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
    fun rf201_jsonRepair_andPhase2FailureNoticeAndRetry_workEndToEnd() = runBlocking {
        // 1. Valida reparo determinístico de JSON ruidoso e truncado
        val noisyJson = """
            <think>pensando na resposta...</think>
            ```json
            {
              // comentário não-padrão // interno
              "reply_translation": "Oi // tudo bem?",
              "needs_correction": false,
              "corrected_text": "",
              "new_words": [
                {"word": "museo", "translation_pt": "museu",},
              ],
            }
            ```
        """.trimIndent()
        val repairedNoisy = TutorTurnParser.repairJsonObject(noisyJson)
        val parsedNoisy = JSONObject(repairedNoisy)
        assertEquals("Oi // tudo bem?", parsedNoisy.getString("reply_translation"))

        val truncatedJson = """{"reply_translation": "Olá amigo", "main_tip": "Use sempre"""
        val repairedTruncated = TutorTurnParser.repairJsonObject(truncatedJson)
        val parsedTruncated = JSONObject(repairedTruncated)
        assertEquals("Olá amigo", parsedTruncated.getString("reply_translation"))
        assertEquals("Use sempre", parsedTruncated.getString("main_tip"))

        // 2. Valida falha Fase 2 -> phase2FailureNotice + FAILED -> retry sob demanda com JSON reparado -> DONE
        val app = ApplicationProvider.getApplicationContext<Application>()
        resetDbSingleton()
        StudyLanguageSettings.getInstance(app).resetForTest()
        StudyLanguageSettings.getInstance(app).setTargetLanguage("it-IT")
        val db = LexiCageDatabase.getInstance(app)
        val vocab = VocabularyRepository(app)
        val docId = vocab.processAndSaveTextSuspend(
            "Roma.txt",
            "Il museo nazionale di Roma conserva molte opere antiche.",
            language = "it-IT"
        )!!

        val callCount = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.requestBody.readBytes()
            val n = callCount.incrementAndGet()
            if (n == 1) {
                val err = """{"error":"upstream fail"}""".toByteArray(Charsets.UTF_8)
                exchange.sendResponseHeaders(500, err.size.toLong())
                exchange.responseBody.use { it.write(err) }
            } else {
                val body = JSONObject().put(
                    "choices",
                    JSONArray().put(
                        JSONObject().put(
                            "message",
                            JSONObject().put("content", noisyJson)
                        )
                    )
                ).toString().toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }
        server.start()
        try {
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "sk-test-e62",
                customPrimaryModel = "mock-e62",
                customFallbackModels = emptyList(),
                twoPhaseStreamingEnabled = true,
                ollamaEnabled = false
            )
            val repo = ChatRepository(app, db, LLMManager(app), vocab)
            val convId = repo.openOrCreateDocumentSession(docId)
            val uMsg = MensagemEntity(
                id = "u_e62",
                conversaId = convId,
                autor = "USER",
                texto = "Mi piace il museo.",
                criadaEm = 1000L
            )
            val aMsg = MensagemEntity(
                id = "a_e62",
                conversaId = convId,
                autor = "AI",
                texto = "Bellissimo posto!",
                criadaEm = 2000L,
                analysisStatus = "SKIPPED"
            )
            db.mensagemDao().insertMensagem(uMsg)
            db.mensagemDao().insertMensagem(aMsg)

            val firstTryOk = repo.analyzeMessageOnDemand("a_e62", cfg, uiLanguage = "pt")
            assertFalse(firstTryOk)
            assertEquals("FAILED", db.mensagemDao().getMensagemById("a_e62")!!.analysisStatus)
            assertNotNull(repo.phase2FailureNotice.value)

            val retryOk = repo.analyzeMessageOnDemand("a_e62", cfg, uiLanguage = "pt")
            assertTrue(retryOk)
            val updated = db.mensagemDao().getMensagemById("a_e62")!!
            assertEquals("DONE", updated.analysisStatus)
            assertEquals("Oi // tudo bem?", updated.replyTranslation)
            assertNull(repo.phase2FailureNotice.value)
        } finally {
            server.stop(0)
            withContext(Dispatchers.IO) { db.clearAllTables() }
            StudyLanguageSettings.getInstance(app).resetForTest()
        }

        // 3. UI: aviso de falha e botão "Tentar análise" >= 48dp clicável
        var retriedMsgId = ""
        val failedUiMsg = ChatMessage(
            id = "m_fail",
            sender = MessageSender.AI,
            text = "Come stai oggi?",
            analysisStatus = "FAILED"
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = listOf(failedUiMsg),
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    activeSessionTargetLanguage = "it-IT",
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {},
                    onAnalyzeMessageOnDemand = { retriedMsgId = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_analysis_failed_notice_m_fail").assertIsDisplayed()
        val btn = composeRule.onNodeWithTag("chat_analyze_on_demand_m_fail")
        btn.assertIsDisplayed()
        assertTrue(btn.getUnclippedBoundsInRoot().height >= 47.9.dp)
        btn.performClick()
        assertEquals("m_fail", retriedMsgId)
    }

    @Test
    fun rf202_onlineTtsEngineStop_cancelsInFlightCallPromptly() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val cache = TtsDiskCache(app)
        val serverSocket = ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))
        val accepted = AtomicBoolean(false)
        val acceptThread = Thread {
            runCatching {
                val client = serverSocket.accept()
                accepted.set(true)
                Thread.sleep(6000)
                runCatching { client.close() }
            }
        }.apply {
            isDaemon = true
            start()
        }

        val engine = OnlineTtsEngine(
            context = app,
            diskCache = cache,
            networkChecker = { true },
            settingsProvider = {
                TtsSettings(
                    mode = TtsMode.ONLINE_ONLY,
                    onlineProvider = OnlineTtsProvider.GOOGLE_CLOUD,
                    voiceId = "it-IT-Chirp3-HD-Orus",
                    proxyBaseUrl = "http://127.0.0.1:${serverSocket.localPort}/api/tts"
                )
            }
        )

        try {
            val startedAt = System.currentTimeMillis()
            val deferred = async(Dispatchers.IO) {
                engine.synthesize(
                    TtsRequest(
                        text = "Buongiorno, amico!",
                        locale = "it-IT",
                        onlineProvider = OnlineTtsProvider.GOOGLE_CLOUD
                    )
                )
            }
            for (i in 0..30) {
                if (accepted.get()) break
                delay(50)
            }
            delay(80)
            engine.stop()

            var canceledOrInterrupted = false
            try {
                deferred.await()
            } catch (_: CancellationException) {
                canceledOrInterrupted = true
            } catch (_: Throwable) {
                canceledOrInterrupted = true
            }
            val elapsedMs = System.currentTimeMillis() - startedAt
            assertTrue("Chamada deveria cancelar após stop()", canceledOrInterrupted)
            assertTrue("stop() deveria cancelar bem antes do timeout de 4.5s (elapsed=${elapsedMs}ms)", elapsedMs < 2500L)
        } finally {
            runCatching { serverSocket.close() }
            acceptThread.interrupt()
        }
    }

    @Test
    fun rf203_localBackupV2_preservesTetrisAndWordCardV17_andSupportsV1Merge() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        StudyLanguageSettings.getInstance(app).resetForTest()
        val db = Room.inMemoryDatabaseBuilder(app, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.vocabTetrisDao().upsertBoard(
                VocabTetrisBoardEntity(
                    languageCode = "it-IT",
                    levelNumber = 3,
                    cols = 8,
                    rows = 8,
                    boardJson = """{"cells":["casa","libro"]}""",
                    updatedAt = 2000L
                )
            )
            db.vocabTetrisDao().upsertProgress(
                VocabTetrisWordProgressEntity(
                    wordKey = "it-IT|casa",
                    languageCode = "it-IT",
                    word = "casa",
                    uses = 4,
                    lastPracticedAt = 1500L
                )
            )
            db.wordCardCacheDao().upsert(
                WordCardCacheEntity(
                    cacheKey = "it-IT|casa|pt-BR",
                    lemmaId = null,
                    word = "casa",
                    languageCode = "it-IT",
                    nativeLanguageCode = "pt-BR",
                    conceptStudied = "Edificio per abitare.",
                    conceptNative = "Moradia, lar.",
                    translation = "casa",
                    meaning = "Substantivo feminino.",
                    pronunciation = "/ˈka.za/",
                    exampleSentence = "La mia casa è grande.",
                    exampleTranslation = "Minha casa é grande.",
                    isVerb = false,
                    verbInfinitive = "",
                    conjugationGroup = "",
                    currentFormLabel = "",
                    conjugationTableJson = "[]",
                    source = "AI",
                    updatedAt = 3000L,
                    pronunciationPtBr = "KÁ-za",
                    articulationTipPtBr = "O 's' entre vogais soa como 'z'."
                )
            )

            val backup = LocalBackupManager(app, db)
            val (jsonV2, totalExported) = backup.exportBackupJson().getOrThrow()
            assertEquals(LocalBackupManager.BACKUP_FORMAT_V2, JSONObject(jsonV2).getString("backupFormat"))
            assertTrue(totalExported >= 3)

            withContext(Dispatchers.IO) { db.clearAllTables() }
            assertTrue(db.wordCardCacheDao().getAll().isEmpty())

            // Restaura v2
            backup.importBackupJsonMerge(jsonV2).getOrThrow()
            val restoredBoard = db.vocabTetrisDao().getBoard("it-IT")!!
            assertEquals(3, restoredBoard.levelNumber)
            assertEquals("""{"cells":["casa","libro"]}""", restoredBoard.boardJson)
            val restoredProg = db.vocabTetrisDao().getProgressByKey("it-IT|casa")!!
            assertEquals(4, restoredProg.uses)
            val restoredCard = db.wordCardCacheDao().getByKey("it-IT|casa|pt-BR")!!
            assertEquals("KÁ-za", restoredCard.pronunciationPtBr)
            assertEquals("O 's' entre vogais soa como 'z'.", restoredCard.articulationTipPtBr)

            // Merge conservador não rebaixa progresso local superior nem apaga card novo
            db.vocabTetrisDao().upsertProgress(restoredProg.copy(uses = 10, lastPracticedAt = 9000L))
            db.vocabTetrisDao().upsertBoard(restoredBoard.copy(levelNumber = 5, updatedAt = 9000L))
            db.wordCardCacheDao().upsert(restoredCard.copy(cacheKey = "it-IT|tempo|pt-BR", word = "tempo"))

            backup.importBackupJsonMerge(jsonV2).getOrThrow()
            assertEquals(10, db.vocabTetrisDao().getProgressByKey("it-IT|casa")!!.uses)
            assertEquals(5, db.vocabTetrisDao().getBoard("it-IT")!!.levelNumber)
            assertNotNull(db.wordCardCacheDao().getByKey("it-IT|tempo|pt-BR"))

            // Compatibilidade cross-version com BACKUP_FORMAT_V1 legado
            val v1Payload = JSONObject()
                .put("backupFormat", LocalBackupManager.BACKUP_FORMAT_V1)
                .put("documentos", JSONArray())
                .put("lemas", JSONArray())
                .put("conversas", JSONArray())
                .put("mensagens", JSONArray())
                .put("reviewLogs", JSONArray())
                .toString()
            val v1Report = backup.importBackupJsonMerge(v1Payload).getOrThrow()
            assertNotNull(v1Report)
        } finally {
            db.close()
            StudyLanguageSettings.getInstance(app).resetForTest()
        }
    }

    @Test
    fun rf204_legacyServerUrlAndJarBak_areRemoved() {
        val candidateBakPaths = listOf(
            File("app/libs/lexicage-classes.jar.bak"),
            File("../app/libs/lexicage-classes.jar.bak"),
            File("libs/lexicage-classes.jar.bak")
        )
        candidateBakPaths.forEach { file ->
            assertFalse("Artefato legado não deveria existir: ${file.path}", file.exists())
        }
        val legacyMethods = VocabularyRepository::class.java.declaredMethods
            .map { it.name }
            .filter { it.contains("ServerUrl", ignoreCase = true) }
        assertTrue("VocabularyRepository não deve expor serverUrl legado: $legacyMethods", legacyMethods.isEmpty())
    }

    @Test
    fun rnf64_fontScale200Percent_rendersMainScreensWithoutOverflowCrashAndPreserves48dpTargets() {
        val failedMsg = ChatMessage(
            id = "m_fs",
            sender = MessageSender.AI,
            text = "Buongiorno! Come va la tua giornata oggi?",
            replyTranslation = "Bom dia! Como está o seu dia hoje?",
            analysisStatus = "FAILED"
        )
        val sampleDropCard = EnrichedWordCard(
            cacheKey = "it-IT|buongiorno|pt-BR",
            word = "Buongiorno",
            languageCode = "it-IT",
            nativeLanguageCode = "pt-BR",
            conceptStudied = "Saluto cortese.",
            conceptNative = "Saudação formal ou cordial.",
            translation = "bom dia",
            meaning = "Cumprimento.",
            pronunciation = "/bwonˈdʒor.no/",
            pronunciationPtBr = "buôn-DJÔR-no",
            articulationTipPtBr = "Pronuncie 'gi' como 'dj'.",
            exampleSentence = "Buongiorno a tutti!",
            exampleTranslation = "Bom dia a todos!",
            isVerb = false,
            verbInfinitive = "",
            conjugationGroup = "",
            currentFormLabel = "",
            conjugationSections = emptyList(),
            supportsConjugationTable = false,
            source = "AI"
        )

        var screenStage by mutableIntStateOf(0)
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f)
            ) {
                MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                    when (screenStage) {
                        0 -> ConversaScreen(
                            dailySlots = emptyList(),
                            messages = listOf(failedMsg),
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
                            onAskHint = {}
                        )
                        1 -> AjustesScreen(
                            currentTheme = ThemeConfig.Default,
                            useLocalServer = false,
                            llmConfig = LLMConfig(),
                            availableGeminiModels = emptyList(),
                            isFetchingModels = false,
                            consolidatedCount = 12,
                            masteredCount = 4,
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
                        else -> WordDropPopover(
                            word = "Buongiorno",
                            state = EnrichedWordCardUiState.Loaded(sampleDropCard),
                            theme = ThemeConfig.Default,
                            currentLanguage = AppLanguage.PT,
                            isAlreadySavedInSrs = false,
                            beakAtBottom = true,
                            beakCenterXFraction = 0.5f,
                            onSpeakNormal = {},
                            onSpeakSlow = {},
                            onSaveToSrs = {},
                            onOpenFullCard = {},
                            onEnrichWithAi = {},
                            onDismiss = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("conversa_text_input").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_analysis_failed_notice_m_fs").assertIsDisplayed()
        assertTrue(composeRule.onNodeWithTag("push_to_talk_button").getUnclippedBoundsInRoot().height >= 47.9.dp)
        assertTrue(composeRule.onNodeWithTag("chat_analyze_on_demand_m_fs").getUnclippedBoundsInRoot().height >= 47.9.dp)

        screenStage = 1
        composeRule.waitForIdle()
        listOf(
            "settings_category_practice",
            "settings_category_ai",
            "settings_category_data"
        ).forEach { tag ->
            val node = composeRule.onNodeWithTag(tag)
            node.assertIsDisplayed()
            assertTrue("$tag altura < 48dp em fontScale=2.0", node.getUnclippedBoundsInRoot().height >= 47.9.dp)
        }

        screenStage = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bonus_word_dialog").assertIsDisplayed()
        assertTrue(composeRule.onNodeWithTag("word_drop_listen_slow_btn").getUnclippedBoundsInRoot().height >= 47.9.dp)
        assertTrue(composeRule.onNodeWithTag("word_drop_open_full_btn").getUnclippedBoundsInRoot().height >= 47.9.dp)
    }
}
