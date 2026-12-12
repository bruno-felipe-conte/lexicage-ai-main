package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.ChatRepository
import com.example.data.LexiCoreBridge
import com.example.data.ParetoAnalysisResult
import com.example.data.RetentionStats
import com.example.data.VocabularyRepository
import com.example.data.audio.TtsAudioCache
import com.example.data.cache.LemmaCacheDatabase
import com.example.data.cache.LemmaCacheManager
import com.example.data.cache.StoriaRepository
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.local.Conversa
import com.example.data.local.Documento
import com.example.data.local.DocumentoChunk
import com.example.data.local.Lema
import com.example.data.local.LexiCageDatabase
import com.example.data.local.MensagemEntity
import com.example.flashcards.FSRS
import com.example.model.ChatMessage
import com.example.model.FSRSCard
import com.example.model.FSRSRating
import com.example.model.LemmaItem
import com.example.model.MessageSender
import com.example.model.ParagrafoStoria
import com.example.model.ParolaGlossario
import com.example.model.StoriaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.speech.SpeechManager
import com.example.ui.AjustesScreen
import com.example.ui.ConversaScreen
import com.example.ui.components.LexicalParetoRechartsDashboard
import com.example.ui.previewFsrsIntervalLabel
import com.example.ui.screens.VocabularyProgressDashboard
import com.example.ui.screens.plugins.FSRSFlashcardsWorkspace
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class StabilizationI07Test {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("lexicage_storage", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("lexicage_chats_storage", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("lexicage_llm_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        LemmaCacheDatabase.resetForTesting(null)
    }

    @Test
    fun fsrsFlashcardsWorkspace_passesLemmaId_andConversaUsesRealFsrsPreview() {
        val lemma = LemmaItem(
            id = "lem_id_42",
            lemma = "crepuscolo",
            pos = "Sostantivo",
            translation = "crepúsculo",
            textShare = 1.0,
            globalUtility = 40,
            priorityScore = 50.0,
            tier = Tier.NICHE,
            retentionState = 2,
            repetitions = 4,
            stability = 14.0,
            difficulty = 4.2,
            variations = emptyList(),
            exampleSentence = "Il crepuscolo sulla collina."
        )

        val expectedGood = "+${
            FSRS.nextInterval(
                FSRS.review(
                    FSRSCard(
                        id = lemma.id,
                        lemma = lemma.lemma,
                        translation = lemma.translation,
                        pos = lemma.pos,
                        ipa = "",
                        exampleSentence = lemma.exampleSentence,
                        exampleTranslation = "",
                        culturalNote = "",
                        stability = lemma.stability,
                        difficulty = lemma.difficulty,
                        retrievability = 1.0,
                        reps = lemma.repetitions,
                        lapses = lemma.lapses,
                        lastReview = lemma.lastReviewAt,
                        nextReview = lemma.dueAt
                    ),
                    FSRSRating.GOOD
                ).stability
            )
        }d"
        assertEquals("+10m", previewFsrsIntervalLabel(lemma, FSRSRating.AGAIN))
        assertEquals(expectedGood, previewFsrsIntervalLabel(lemma, FSRSRating.GOOD))

        var reviewedId: String? = null
        var reviewedRating: FSRSRating? = null
        val bridge = LexiCoreBridge(
            lemmas = listOf(lemma),
            dailySlots = listOf(lemma),
            currentLanguage = AppLanguage.PT,
            onReviewLemmaWithFsrs = { id, rating ->
                reviewedId = id
                reviewedRating = rating
            }
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                FSRSFlashcardsWorkspace(bridge = bridge, theme = ThemeConfig.Default)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_fsrs_show_answer").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_fsrs_good").performClick()
        assertEquals("lem_id_42", reviewedId)
        assertEquals(FSRSRating.GOOD, reviewedRating)
    }

    @Test
    fun conversaPostTurnSrsCard_displaysRealFsrsPreviewIntervals() {
        val lemma = LemmaItem(
            id = "lem_conv_1",
            lemma = "andare",
            pos = "Verbo",
            translation = "ir",
            textShare = 4.0,
            globalUtility = 95,
            priorityScore = 90.0,
            tier = Tier.ESSENTIAL,
            retentionState = 2,
            repetitions = 3,
            stability = 10.0,
            difficulty = 4.5,
            variations = emptyList(),
            exampleSentence = "Andiamo a casa."
        )
        val expectedGood = previewFsrsIntervalLabel(lemma, FSRSRating.GOOD)

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = listOf(lemma),
                    messages = listOf(ChatMessage(id = "a1", sender = MessageSender.AI, text = "Ciao!")),
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    targetLanguage = "it-IT",
                    postTurnSrsCard = lemma,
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
        composeRule.onNodeWithTag("srs_btn_good").assertIsDisplayed()
        composeRule.onNode(hasTestTag("srs_btn_good") and hasText("Lembrei") and hasText(expectedGood)).assertIsDisplayed()
        composeRule.onNodeWithTag("srs_btn_again").assertIsDisplayed()
        composeRule.onNode(hasTestTag("srs_btn_again") and hasText("Errei") and hasText("+10m")).assertIsDisplayed()
    }

    @Test
    fun resetDialogSeparatesSrsResetFromFullWipeSafelyWithFts4() = runBlocking {
        val db = LexiCageDatabase.getInstance(context)
        val repo = VocabularyRepository(context)
        db.documentoDao().insertDocumento(
            Documento(id = "doc_i07", nome = "Test.txt", totalPalavras = 10, totalChunks = 1, idiomaDetectado = "it-IT")
        )
        db.documentoChunkDao().insertChunks(
            listOf(
                DocumentoChunk(
                    documentoId = "doc_i07",
                    chunkIndex = 0,
                    heading = "H1",
                    texto = "La stella brilla nella notte.",
                    tokenEstimate = 5
                )
            )
        )
        db.lemaDao().insertLema(
            Lema(
                id = "lem_i07",
                documentoId = "doc_i07",
                lema = "stella",
                classeGramatical = "Sostantivo",
                traducao = "estrela",
                textShare = 1.0,
                globalUtility = 70,
                priorityScore = 70.0,
                tier = "ESSENTIAL",
                retentionState = 2,
                repetitions = 3,
                stability = 8.0,
                fraseExemplo = "La stella brilla.",
                fraseLacuna = "La [...] brilla.",
                language = "it-IT"
            )
        )
        db.conversaDao().insertConversa(Conversa(id = "conv_i07", titulo = "Teste", targetLanguage = "it-IT"))
        db.mensagemDao().insertMensagem(
            MensagemEntity(
                id = "msg_i07",
                conversaId = "conv_i07",
                autor = "USER",
                texto = "Ciao",
                bonusWordsJson = "[]",
                wordCount = 1
            )
        )

        var srsResetClicked = false
        var wipeAllClicked = false

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                AjustesScreen(
                    currentTheme = ThemeConfig.Default,
                    useLocalServer = false,
                    llmConfig = LLMConfig(),
                    availableGeminiModels = listOf("gemini-2.5-flash"),
                    isFetchingModels = false,
                    consolidatedCount = 1,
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
                    onResetDatabase = { srsResetClicked = true },
                    onWipeAllData = { wipeAllClicked = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_data").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("data_wipe_all_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("confirm_reset_srs_btn").assertIsDisplayed().performClick()
        assertTrue(srsResetClicked)
        assertFalse(wipeAllClicked)

        composeRule.onNodeWithTag("data_wipe_all_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_wipe_all_data_btn").assertIsDisplayed().performClick()
        assertTrue(wipeAllClicked)

        // Wipe real preserva integridade FTS4 (chunks apagados antes de documentos)
        repo.wipeAllDataSafely()
        assertTrue(db.documentoDao().getAllDocumentos().first().isEmpty())
        assertTrue(db.lemaDao().getAllLemasLight().first().isEmpty())
        assertEquals(0, db.documentoChunkDao().searchChunksFts("stella", "doc_i07", 5).size)
    }

    @Test
    fun speechManager_commitsSynthesizedFileToTtsAudioCache() {
        val speechManager = SpeechManager(context)
        speechManager.setActiveLocale("it-IT")
        speechManager.audioCache.clear()
        val key = TtsAudioCache.computeKey("buongiorno", 1.0f, locale = "it-IT")
        val tempFile = File(context.cacheDir, "audio_tts/tmp_test.wav").apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(128) { 7 })
        }

        assertTrue(speechManager.commitSynthesizedFileToCache(key, tempFile))
        assertFalse(tempFile.exists())
        val cached = speechManager.audioCache.getAudio(key)
        assertNotNull(cached)
        assertEquals(128L, cached!!.length())
        assertTrue(speechManager.measureCachedAudioLatencyMs("buongiorno", 1.0f) >= 0L)
        speechManager.destroy()
    }

    @Test
    fun honestEmptyStates_noFakeParetoOrEvolutionData_andStoriaWritesCanonicalTier() = runBlocking {
        LemmaCacheDatabase.resetForTesting(context)
        val cacheManager = LemmaCacheManager.getInstance(context)
        cacheManager.clearCache()

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                androidx.compose.foundation.layout.Column {
                    LexicalParetoRechartsDashboard(
                        colors = ThemeConfig.Default.colors,
                        cacheManager = cacheManager,
                        theme = ThemeConfig.Default
                    )
                    VocabularyProgressDashboard(
                        paretoResult = ParetoAnalysisResult.Empty,
                        retentionStats = RetentionStats(0, 0, 0, 0, 0),
                        dailySnapshots = emptyList(),
                        theme = ThemeConfig.Default
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pareto_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("cage_evolution_empty_state").assertIsDisplayed()

        // StoriaRepository grava tier canônico ESSENTIAL / NICHE em vez de story.livello ("A1"/"B2")
        val db = LexiCageDatabase.getInstance(context)
        db.lemaDao().deleteAllLemas()
        val storiaRepo = StoriaRepository(context)
        val story = StoriaItem(
            id = "st_i07",
            titulo = "Storia Test",
            tituloPt = "História Teste",
            autore = "Autore",
            epoca = "Moderna",
            livello = "B2",
            icone = "📖",
            isCustomUpload = false,
            xpRecompensa = 20,
            paragrafos = listOf(
                ParagrafoStoria(
                    id = "p0",
                    numero = 1,
                    testoIt = "La casa era silenziosa.",
                    testoPt = "A casa estava silenciosa.",
                    paroleGlossario = emptyList()
                )
            )
        )
        val glossary = ParolaGlossario(
            parola = "casa",
            lemma = "casa",
            classeGramatical = "Sostantivo",
            traduzionePt = "casa",
            ipa = "/ˈka.za/"
        )
        val bridge = LexiCoreBridge(emptyList(), emptyList(), AppLanguage.PT, activeTargetLanguage = "it-IT")
        val ok = storiaRepo.saveGlossaryWordToLexicalCage(story, story.paragrafos.first(), glossary, bridge)
        assertTrue(ok)
        val inserted = db.lemaDao().getLemaComVariacoesById("doc_storie_st_i07_casa")?.lema
        assertNotNull(inserted)
        assertTrue(inserted!!.tier == "ESSENTIAL" || inserted.tier == "NICHE")
    }

    @Test
    fun lemmaCacheDatabase_migration1To2_preservesDataAndCreatesStoriesTable() {
        val dbName = "test_lemma_cache_mig_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.delete()
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE `cached_lemma_extractions` (`textHash` TEXT NOT NULL, `language` TEXT NOT NULL, `lemasJson` TEXT NOT NULL, `originalTextSnippet` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `hitsCount` INTEGER NOT NULL, PRIMARY KEY(`textHash`))"
                        )
                        db.execSQL(
                            "INSERT INTO `cached_lemma_extractions` VALUES ('h1', 'it', '[]', 'Ciao', 1000, 3)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val sqlite = helper.writableDatabase
        LemmaCacheDatabase.MIGRATION_1_2.migrate(sqlite)

        sqlite.query("SELECT textHash, hitsCount FROM cached_lemma_extractions WHERE textHash='h1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("h1", c.getString(0))
            assertEquals(3, c.getInt(1))
        }
        sqlite.query("SELECT name FROM sqlite_master WHERE type='table' AND name='bilingual_stories'").use { c ->
            assertTrue(c.moveToFirst())
        }
        sqlite.close()
        dbFile.delete()
    }
}
