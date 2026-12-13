package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.language.StudyLanguageSettings
import com.example.core.study.ChatConversationMode
import com.example.core.study.CorrectionRigor
import com.example.core.study.DailyReviewReminderWorker
import com.example.core.study.DailySessionRepository
import com.example.core.study.DailySessionStep
import com.example.core.study.ResponseLength
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.data.VocabularyRepository
import com.example.data.llm.ContextBudgetProfile
import com.example.data.llm.ContextPackBuilder
import com.example.data.local.Documento
import com.example.data.local.FlashcardReviewLog
import com.example.data.local.Lema
import com.example.data.local.LexiCageDatabase
import com.example.flashcards.FSRS
import com.example.flashcards.FlashcardAdaptiveEngine
import com.example.flashcards.FlashcardStatsCalculator
import com.example.flashcards.SpellingVerdict
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.FSRSCard
import com.example.model.FSRSRating
import com.example.model.FSRSStudyMode
import com.example.model.LemmaItem
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.ui.ConversaScreen
import com.example.ui.LexicoScreen
import com.example.ui.conversa.ChatSessionSummaryBuilder
import com.example.ui.screens.plugins.FSRSFlashcardsWorkspace
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.runBlocking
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class E50PartCFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleLemma(
        id: String = "lem_c1",
        lemma: String = "parlare",
        translation: String = "falar",
        lapses: Int = 0,
        repetitions: Int = 1,
        stability: Double = 2.0,
        dueAt: Long = System.currentTimeMillis() - 60_000L
    ): LemmaItem = LemmaItem(
        id = id,
        lemma = lemma,
        pos = "Verbo",
        translation = translation,
        textShare = 2.0,
        globalUtility = 80,
        priorityScore = 85.0,
        tier = Tier.ESSENTIAL,
        retentionState = if (repetitions > 0) 1 else 0,
        variations = emptyList(),
        exampleSentence = "Mi piace parlare.",
        dueAt = dueAt,
        repetitions = repetitions,
        stability = stability,
        difficulty = 5.0,
        lapses = lapses,
        language = "it-IT"
    )

    @Test
    fun c1_undoRevertsFsrsStateAndReviewLogInRoomAndUi() = runBlocking<Unit> {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = LexiCageDatabase.getInstance(app)
        try {
            StudyLanguageSettings.getInstance(app).setTargetLanguage("it-IT")
            val now = System.currentTimeMillis()
            db.documentoDao().insertDocumento(
                Documento(
                    id = "doc_c1",
                    nome = "Doc C1",
                    totalPalavras = 50,
                    criadoEm = now,
                    idiomaDetectado = "it-IT"
                )
            )
            db.lemaDao().insertLema(
                Lema(
                    id = "lem_undo_room",
                    documentoId = "doc_c1",
                    lema = "andare",
                    classeGramatical = "Verbo",
                    traducao = "ir",
                    textShare = 1.0,
                    globalUtility = 90,
                    priorityScore = 90.0,
                    tier = "ESSENTIAL",
                    retentionState = 1,
                    fraseExemplo = "Vado a casa.",
                    fraseLacuna = "___ a casa.",
                    dueAt = now - 5_000L,
                    intervalDays = 1,
                    repetitions = 1,
                    stability = 1.4,
                    difficulty = 5.0,
                    lastReviewAt = now - 86_400_000L,
                    language = "it-IT"
                )
            )

            val repo = VocabularyRepository(app)
            val receipt = repo.reviewLemmaWithFsrsReceipt(
                id = "lem_undo_room",
                rating = FSRSRating.GOOD,
                studyMode = FSRSStudyMode.NORMAL.name,
                desiredRetention = 0.90,
                now = now
            )
            assertNotNull(receipt)
            val afterReview = db.lemaDao().getLemaById("lem_undo_room")!!
            assertEquals(2, afterReview.repetitions)
            assertTrue(afterReview.stability > 1.4)
            assertEquals(1, db.flashcardReviewLogDao().countReviewsOnDay("it-IT", FlashcardAdaptiveEngine.epochDay(now)))

            assertTrue(repo.undoFsrsReview(receipt!!))
            val afterUndo = db.lemaDao().getLemaById("lem_undo_room")!!
            assertEquals(1, afterUndo.repetitions)
            assertEquals(1.4, afterUndo.stability, 0.001)
            assertEquals(0, db.flashcardReviewLogDao().countReviewsOnDay("it-IT", FlashcardAdaptiveEngine.epochDay(now)))

            // Parte UI com fila otimista: avaliar e clicar em Desfazer restaura o card
            val lemma = sampleLemma(id = "lem_undo_ui", lemma = "caffè")
            val bridge = LexiCoreBridge(
                lemmas = listOf(lemma),
                dailySlots = listOf(lemma),
                currentLanguage = AppLanguage.PT,
                activeTargetLanguage = "it-IT"
            )
            composeRule.setContent {
                MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                    FSRSFlashcardsWorkspace(bridge = bridge, theme = ThemeConfig.Default)
                }
            }
            composeRule.onNodeWithTag("btn_fsrs_show_answer").performScrollTo().performClick()
            composeRule.onNodeWithTag("btn_fsrs_good").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("btn_fsrs_undo").performScrollTo().assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("btn_fsrs_show_answer").performScrollTo().assertIsDisplayed()
        } finally {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                db.clearAllTables()
            }
            StudyLanguageSettings.getInstance(app).resetForTest()
        }
    }

    @Test
    fun c2_c3_c4_c7_adaptiveMixedBurySiblingsSpellingDesiredRetentionAndStats() {
        // C7: desired retention menor resulta em intervalo maior
        val interval85 = FSRS.nextInterval(stability = 10.0, desiredRetention = 0.85)
        val interval95 = FSRS.nextInterval(stability = 10.0, desiredRetention = 0.95)
        assertTrue("R=0.85 deve gerar intervalo maior que R=0.95", interval85 > interval95)

        // C3: faixas de estabilidade S no Modo Misto
        val lowS = FSRSCard(id = "1", lemma = "uno", translation = "um", pos = "N", ipa = "", exampleSentence = "", exampleTranslation = "", culturalNote = "", stability = 1.2)
        val midS = lowS.copy(id = "2", lemma = "due", stability = 7.5)
        val highS = lowS.copy(id = "3", lemma = "tre", stability = 25.0)
        assertEquals(FSRSStudyMode.NORMAL, FlashcardAdaptiveEngine.resolveAdaptiveMode(lowS, 100L))
        assertTrue(FlashcardAdaptiveEngine.resolveAdaptiveMode(midS, 100L) in setOf(FSRSStudyMode.CONTEXT, FSRSStudyMode.LISTENING))
        assertTrue(FlashcardAdaptiveEngine.resolveAdaptiveMode(highS, 100L) in setOf(FSRSStudyMode.SPELLING, FSRSStudyMode.REVERSE))

        // C3: bury siblings no mesmo dia
        val today = 20_000L
        val siblingCard = lowS.copy(id = "1b", lemma = "Uno")
        val buried = lowS.copy(id = "4", lemma = "quattro", buriedUntilEpochDay = today)
        val suspended = lowS.copy(id = "5", lemma = "cinque", isSuspended = true)
        val ignored = lowS.copy(id = "6", lemma = "sei", isIgnored = true)
        val queue = FlashcardAdaptiveEngine.filterActiveStudyQueue(
            cards = listOf(lowS, siblingCard, midS, buried, suspended, ignored),
            reviewedLemmasToday = setOf("due"),
            todayEpochDay = today
        )
        assertEquals(listOf("1"), queue.map { it.id })

        // C4: Ortografia com acento faltante -> "Quase" sugere Difícil; Timeout -> AGAIN
        val almostAccent = FlashcardAdaptiveEngine.evaluateSpellingAttempt("caffè", "caffe")
        assertEquals(SpellingVerdict.ALMOST, almostAccent.verdict)
        assertEquals("Quase", almostAccent.badgeText)
        assertEquals(FSRSRating.HARD, almostAccent.suggestedRating)

        val exactMatch = FlashcardAdaptiveEngine.evaluateSpellingAttempt("Caffè", "caffè")
        assertEquals(SpellingVerdict.EXACT, exactMatch.verdict)
        assertEquals(FSRSRating.GOOD, exactMatch.suggestedRating)
        assertEquals(FSRSRating.AGAIN, FlashcardAdaptiveEngine.suggestedRatingForTimeoutOrError())

        // C2/C7: Estatísticas batendo com ReviewLog
        val logs = listOf(
            FlashcardReviewLog(1, "1", "uno", "it-IT", 3, "NORMAL", 1000L, today, true, 1.0, 5.0, 0L, 1, 0, 0, 0, 1, 0L, 3.0, today * 86_400_000L),
            FlashcardReviewLog(2, "2", "due", "it-IT", 1, "MIXED", 2000L, today - 1, false, 2.0, 5.0, 0L, 1, 1, 0, 1, 2, 0L, 0.8, (today + 1) * 86_400_000L)
        )
        val stats = FlashcardStatsCalculator.compute(
            cards = listOf(
                lowS.copy(reps = 0),
                midS.copy(reps = 2, stability = 1.5),
                highS.copy(reps = 4, nextReview = (today + 1) * 86_400_000L)
            ),
            logs = logs,
            desiredRetention = 0.90,
            nowMillis = today * 86_400_000L -
                java.util.TimeZone.getDefault().getOffset(today * 86_400_000L).toLong() +
                12L * 3_600_000L
        )
        assertEquals(1, stats.newCount)
        assertEquals(1, stats.learningCount)
        assertEquals(1, stats.reviewCount)
        assertEquals(0.5, stats.realRetention, 0.01)
        assertEquals(2, stats.currentStreakDays)
    }

    @Test
    fun c5_c6_cardMenuAndLeechRecoveryUiDisplayed() {
        val leechCard = sampleLemma(id = "lem_leech", lemma = "comunque", translation = "contudo", lapses = 8)
        val bridge = LexiCoreBridge(
            lemmas = listOf(leechCard),
            dailySlots = listOf(leechCard),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "it-IT"
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                FSRSFlashcardsWorkspace(bridge = bridge, theme = ThemeConfig.Default)
            }
        }
        composeRule.onNodeWithTag("fsrs_leech_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("btn_fsrs_leech_mnemonic").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_fsrs_leech_example").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("fsrs_practice_in_chat_btn").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("fsrs_card_menu_btn", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fsrs_menu_suspend").assertIsDisplayed()
        composeRule.onNodeWithTag("fsrs_menu_bury").assertIsDisplayed()
        composeRule.onNodeWithTag("fsrs_menu_ignore").assertIsDisplayed()
        composeRule.onNodeWithTag("fsrs_menu_edit").assertIsDisplayed()
    }

    @Test
    fun c8_dailyReminderOnlyFiresWhenConfiguredDuePositiveAndPermitted() {
        assertFalse(DailyReviewReminderWorker.evaluateReminderDecision(null, 5, true))
        assertFalse(DailyReviewReminderWorker.evaluateReminderDecision("it-IT", 0, true))
        assertFalse(DailyReviewReminderWorker.evaluateReminderDecision("it-IT", 3, false))
        assertTrue(DailyReviewReminderWorker.evaluateReminderDecision("it-IT", 3, true))
    }

    @Test
    fun c9_c10_c12_correctionCardSummaryBuilderAndContextPackPedagogy() = runBlocking<Unit> {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = LexiCageDatabase.getInstance(app)
        try {
            StudyLanguageSettings.getInstance(app).setTargetLanguage("en-US")
            val repo = VocabularyRepository(app)
            val createdId = repo.createCorrectionCard("I goes home", "I go home", "en-US")
            assertNotNull(createdId)
            val inserted = db.lemaDao().getLemaById(createdId!!)!!
            assertEquals("en-US", inserted.language)
            assertEquals("Correção do chat", inserted.sourceOrigin)
            assertTrue(inserted.fraseLacuna.contains("→"))
        } finally {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                db.clearAllTables()
            }
            StudyLanguageSettings.getInstance(app).resetForTest()
        }

        // C10: resumo só a partir de 3 turnos de usuário
        val messages = listOf(
            ChatMessage(id = "u1", sender = MessageSender.USER, text = "I goes home", needsCorrection = true, correctedText = "I go home"),
            ChatMessage(id = "a1", sender = MessageSender.AI, text = "Nice try!", bonusWords = listOf(BonusWord("home", "casa"))),
            ChatMessage(id = "u2", sender = MessageSender.USER, text = "Ok"),
            ChatMessage(id = "a2", sender = MessageSender.AI, text = "Great!", suggestedVocabulary = listOf("street")),
            ChatMessage(id = "u3", sender = MessageSender.USER, text = "Walk on street")
        )
        assertFalse(ChatSessionSummaryBuilder.shouldOfferSummary(messages.take(3)))
        assertTrue(ChatSessionSummaryBuilder.shouldOfferSummary(messages))
        val summary = ChatSessionSummaryBuilder.build(messages)
        assertEquals(1, summary.corrections.size)
        assertEquals(2, summary.newWords.size)

        // C12/C13: Controles pedagógicos refletidos no ContextPackBuilder
        val pack = ContextPackBuilder.build(
            learnedWordsGlobal = emptyList(),
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = emptyList(),
            frequentErrors = emptyList(),
            rollingSummary = "Cafeteria",
            recentHistory = emptyList(),
            targetLanguage = "en-US",
            budgetProfile = ContextBudgetProfile.CLOUD,
            correctionRigor = CorrectionRigor.NONE,
            responseLength = ResponseLength.SHORT,
            conversationMode = ChatConversationMode.ROLEPLAY,
            roleplayScenarioTitle = "Café & Restaurante",
            roleplayScenarioContext = "Pedir café em inglês."
        )
        assertTrue(pack.systemInstruction.contains("NENHUMA"))
        assertTrue(pack.systemInstruction.contains("ROLEPLAY"))
        assertTrue(pack.conversationSystemInstruction.contains("1-2 frases"))
    }

    @Test
    fun c11_c14_c15_c16_chatTargetsLeanBubbleHintsAndDailySessionBridge() {
        val targetLemma = sampleLemma(id = "lem_t1", lemma = "magari", translation = "tomara")
        val msgs = listOf(
            ChatMessage(id = "u1", sender = MessageSender.USER, text = "Ciao", needsCorrection = true, correctedText = "Ciao, come stai?"),
            ChatMessage(
                id = "a1",
                sender = MessageSender.AI,
                text = "Tutto bene!",
                replyTranslation = "Tudo bem!"
            )
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = listOf(targetLemma),
                    dailyTargetLemmas = listOf(targetLemma),
                    usedTargetLemmas = setOf("magari"),
                    effectiveCefrLevel = "A2",
                    returnToCardId = "lem_t1",
                    messages = msgs,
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
                    onAskHint = {}
                )
            }
        }
        composeRule.waitForIdle()
        // C11: alvos do dia + usado
        composeRule.onNodeWithTag("chat_daily_targets_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_target_used_magari", useUnmergedTree = true).assertIsDisplayed()
        // E2 (RF-254): toggle global de traduções removido do sheet; tradução fica por frase no balão + menu ⋯
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("chat_global_translation_toggle").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_overflow_menu_a1", useUnmergedTree = true).assertExists()
        assertTrue(composeRule.onAllNodesWithTag("ai_toggle_translation_a1").fetchSemanticsNodes().isEmpty())
        // C15: dica de resposta visível em A2
        composeRule.onNodeWithTag("chat_reply_hint_btn").assertIsDisplayed()
        // C16: voltar ao card visível
        composeRule.onNodeWithTag("chat_return_to_card_btn").assertIsDisplayed()
    }

    @Test
    fun c15_c16_replyHintHiddenAboveA2AndDailySessionStatePersists() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = DailySessionRepository.getInstance(app)
        repo.resetForTest()
        val started = repo.startOrResume("fr-FR", listOf("bonjour"), hasDueCards = true, epochDay = 20_500L)
        assertEquals(DailySessionStep.REVIEW_DUE, started.step)
        val afterReview = repo.recordReview("fr-FR", epochDay = 20_500L)
        assertEquals(1, afterReview.reviewedCount)
        val step2 = repo.advanceStep("fr-FR", epochDay = 20_500L)
        assertEquals(DailySessionStep.CHAT_PRACTICE, step2.step)
        val reloaded = repo.loadForLanguage("fr-FR", epochDay = 20_500L)
        assertEquals(DailySessionStep.CHAT_PRACTICE, reloaded.step)

        val msgs = listOf(ChatMessage(id = "a1", sender = MessageSender.AI, text = "Bonjour!"))
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    effectiveCefrLevel = "B1",
                    messages = msgs,
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    targetLanguage = "fr-FR",
                    activeSessionTargetLanguage = "fr-FR",
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {}
                )
            }
        }
        assertTrue(composeRule.onAllNodesWithTag("chat_reply_hint_btn").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun c16_lexicoDisplaysDailySessionCard() {
        val lem = sampleLemma()
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                LexicoScreen(
                    lemmas = listOf(lem),
                    dailySlots = listOf(lem),
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    targetLanguageCode = "it-IT",
                    onSpeakText = {},
                    onConfirmReviewSuccess = {},
                    onConfirmReviewForgot = {},
                    onMarkMastered = {},
                    onRestoreLemma = {}
                )
            }
        }
        composeRule.onNodeWithTag("lexico_daily_session_card").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_start_daily_session").assertIsDisplayed()
    }

    @Test
    fun migration13To14_preservesLemasAndCreatesFlashcardReviewLogsTable() = runBlocking<Unit> {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dbName = "test_mig_13_14.db"
        app.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(app)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(13) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `documentos` (`id` TEXT NOT NULL PRIMARY KEY, `nome` TEXT NOT NULL, `totalPalavras` INTEGER NOT NULL, `criadoEm` INTEGER NOT NULL, `tipoOrigem` TEXT NOT NULL, `textoOriginal` TEXT, `idiomaDetectado` TEXT NOT NULL, `idiomaConfianca` REAL NOT NULL, `resumoEstrutural` TEXT NOT NULL, `contentHash` TEXT NOT NULL, `totalChunks` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `lemas` (`id` TEXT NOT NULL PRIMARY KEY, `documentoId` TEXT NOT NULL, `lema` TEXT NOT NULL, `classeGramatical` TEXT NOT NULL, `traducao` TEXT NOT NULL, `textShare` REAL NOT NULL, `globalUtility` INTEGER NOT NULL, `priorityScore` REAL NOT NULL, `tier` TEXT NOT NULL, `retentionState` INTEGER NOT NULL, `fraseExemplo` TEXT NOT NULL, `fraseLacuna` TEXT NOT NULL, `dueAt` INTEGER NOT NULL, `intervalDays` INTEGER NOT NULL, `repetitions` INTEGER NOT NULL, `clarityTier` INTEGER NOT NULL, `cefrRoom` TEXT NOT NULL, `language` TEXT NOT NULL, `stability` REAL NOT NULL, `difficulty` REAL NOT NULL, `lastReviewAt` INTEGER NOT NULL, `lapses` INTEGER NOT NULL, `isFavorite` INTEGER NOT NULL, `isDifficult` INTEGER NOT NULL, `practiceUses` INTEGER NOT NULL, `lastPracticedAt` INTEGER NOT NULL, FOREIGN KEY(`documentoId`) REFERENCES `documentos`(`id`) ON DELETE CASCADE)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        helper.writableDatabase.use { db ->
            db.execSQL("INSERT INTO documentos VALUES ('d1', 'Doc', 10, 1000, 'TEXT', NULL, 'it-IT', 1.0, '', '', 0)")
            db.execSQL("INSERT INTO lemas VALUES ('l1', 'd1', 'casa', 'Substantivo', 'casa', 1.0, 90, 90.0, 'ESSENTIAL', 1, 'La casa.', 'La ___.', 2000, 1, 1, 2, 'A1', 'it-IT', 2.0, 5.0, 1000, 0, 0, 0, 0, 0)")
            LexiCageDatabase.MIGRATION_13_14.migrate(db)
            val cols = mutableSetOf<String>()
            db.query("PRAGMA table_info(`lemas`)").use { c ->
                val idx = c.getColumnIndex("name")
                while (c.moveToNext()) cols.add(c.getString(idx))
            }
            assertTrue("isSuspended" in cols)
            assertTrue("mnemonicText" in cols)
            assertTrue("sourceOrigin" in cols)
            db.query("SELECT lema, isSuspended, sourceOrigin FROM lemas WHERE id = 'l1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("casa", c.getString(0))
                assertEquals(0, c.getInt(1))
                assertEquals("DOCUMENT", c.getString(2))
            }
            db.execSQL("INSERT INTO flashcard_review_logs (lemmaId, lemmaText, language, rating, studyMode, reviewedAt, epochDay, wasNew, prevStability, prevDifficulty, prevDueAt, prevIntervalDays, prevRepetitions, prevLapses, prevRetentionState, prevClarityTier, prevLastReviewAt, newStability, newDueAt) VALUES ('l1', 'casa', 'it-IT', 3, 'NORMAL', 1000, 10, 0, 2.0, 5.0, 2000, 1, 1, 0, 1, 2, 1000, 4.0, 3000)")
        }
        helper.close()
        app.deleteDatabase(dbName)
    }
}
