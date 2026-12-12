package com.example

import android.content.Context
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.example.core.language.LanguageCatalog
import com.example.core.language.NativeLanguage
import com.example.core.language.StudyLanguageSettings
import com.example.data.AppLanguage
import com.example.data.ChatRepository
import com.example.data.I18n
import com.example.data.LexiCoreBridge
import com.example.data.PluginDescriptor
import com.example.data.PluginPermission
import com.example.data.PluginRegistry
import com.example.data.PluginCategory
import com.example.data.InstallState
import com.example.data.VocabularyRepository
import com.example.data.local.Conversa
import com.example.data.local.Documento
import com.example.data.local.Lema
import com.example.data.local.LexiCageDatabase
import com.example.flashcards.FSRS
import com.example.model.FSRSCard
import com.example.model.FSRSRating
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.ui.ConversaScreen
import com.example.ui.LexicoScreen
import com.example.ui.lexico.quickReviewBannerItem
import com.example.ui.screens.PluginStoreScreen
import com.example.ui.screens.plugins.FSRSFlashcardsWorkspace
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class E49LanguageAndSrsOverhaulTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        I18n.init(context)
        runBlocking<Unit> {
            StudyLanguageSettings.getInstance(context).resetForTest()
        }
    }

    @Test
    fun cleanInstall_hasNullTargetLanguage_andShowsEmptyStatesInConversaLexicoAndFlashcards() {
        assertNull(StudyLanguageSettings.getInstance(context).getTargetLanguageSync())
        assertEquals("pt-BR", NativeLanguage.BCP47_CODE)

        var settingsClicks = 0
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
                    targetLanguage = null,
                    activeSessionTargetLanguage = null,
                    onGoToSettings = { settingsClicks++ },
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

        composeRule.onNodeWithTag("target_language_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_go_to_study_language_settings").performClick()
        assertEquals(1, settingsClicks)

        // Mesmo digitando texto, não permite envio sem idioma-alvo
        composeRule.onNodeWithTag("conversa_text_input").performTextInput("Hello world")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("conversa_send_button").assertIsNotEnabled()
    }

    @Test
    fun cleanInstall_lexicoAndFlashcardsShowTargetLanguageEmptyState() {
        var screenMode by mutableIntStateOf(0)
        val emptyBridge = LexiCoreBridge(
            lemmas = emptyList(),
            dailySlots = emptyList(),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = null
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                if (screenMode == 0) {
                    LexicoScreen(
                        lemmas = emptyList(),
                        dailySlots = emptyList(),
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        onSpeakText = {},
                        onConfirmReviewSuccess = {},
                        onConfirmReviewForgot = {},
                        onMarkMastered = {},
                        onRestoreLemma = {},
                        targetLanguageCode = null,
                        onGoToSettings = {},
                        activeDocumentName = "",
                        learnedWordsCount = 0,
                        studyRhythm = com.example.data.StudyRhythmSnapshot(),
                        onUpdateDailyWordGoal = {}
                    )
                } else {
                    FSRSFlashcardsWorkspace(bridge = emptyBridge, theme = ThemeConfig.Default)
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("target_language_empty_state").assertIsDisplayed()

        composeRule.runOnIdle { screenMode = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("target_language_empty_state").assertIsDisplayed()
    }

    @Test
    fun switchTargetLanguage_filtersWithoutErasingHistoricalData() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.documentoDao().insertDocumento(
                Documento(id = "doc_it", nome = "IT", totalPalavras = 10, idiomaDetectado = "it-IT")
            )
            db.documentoDao().insertDocumento(
                Documento(id = "doc_en", nome = "EN", totalPalavras = 10, idiomaDetectado = "en-US")
            )
            db.lemaDao().insertLema(
                Lema(
                    id = "lem_it",
                    documentoId = "doc_it",
                    lema = "casa",
                    classeGramatical = "Sostantivo",
                    traducao = "casa",
                    textShare = 3.0,
                    globalUtility = 90,
                    priorityScore = 80.0,
                    tier = "ESSENTIAL",
                    fraseExemplo = "La casa grande.",
                    fraseLacuna = "La ___ grande.",
                    language = "it-IT"
                )
            )
            db.lemaDao().insertLema(
                Lema(
                    id = "lem_en",
                    documentoId = "doc_en",
                    lema = "book",
                    classeGramatical = "Lema",
                    traducao = "livro",
                    textShare = 2.0,
                    globalUtility = 85,
                    priorityScore = 75.0,
                    tier = "ESSENTIAL",
                    fraseExemplo = "Read the book.",
                    fraseLacuna = "Read the ___.",
                    language = "en-US"
                )
            )

            assertEquals(listOf("casa"), db.lemaDao().getAllLemasLightByLanguage("it-IT").first().map { it.lema })
            assertEquals(listOf("book"), db.lemaDao().getAllLemasLightByLanguage("en-US").first().map { it.lema })
            // Nenhum dado italiano foi apagado ao filtrar para en-US
            assertEquals(1, db.lemaDao().getAllLemasLightByLanguage("it-IT").first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun migration12To13_normalizesLegacyCodes_acrossAllSevenTablesAndLegacyInferencePreservesExistingInstall() = runBlocking {
        // Nome curto: no Windows o caminho do .db (pasta temporária do Robolectric + nome do teste)
        // não pode passar de 260 caracteres (MAX_PATH).
        val dbName = "m1213_${java.util.UUID.randomUUID().toString().take(8)}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(12) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `lemas` (`id` TEXT NOT NULL PRIMARY KEY, `language` TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `documentos` (`id` TEXT NOT NULL PRIMARY KEY, `idiomaDetectado` TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `conversas` (`id` TEXT NOT NULL PRIMARY KEY, `targetLanguage` TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `daily_retention_snapshots` (`snapshotKey` TEXT NOT NULL PRIMARY KEY, `languageCode` TEXT NOT NULL)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `word_card_cache` (
                                `cacheKey` TEXT NOT NULL PRIMARY KEY, `lemmaId` TEXT, `word` TEXT NOT NULL,
                                `languageCode` TEXT NOT NULL, `nativeLanguageCode` TEXT NOT NULL,
                                `conceptStudied` TEXT NOT NULL, `conceptNative` TEXT NOT NULL,
                                `translation` TEXT NOT NULL, `meaning` TEXT NOT NULL, `pronunciation` TEXT NOT NULL,
                                `exampleSentence` TEXT NOT NULL, `exampleTranslation` TEXT NOT NULL,
                                `isVerb` INTEGER NOT NULL, `verbInfinitive` TEXT NOT NULL,
                                `conjugationGroup` TEXT NOT NULL, `currentFormLabel` TEXT NOT NULL,
                                `conjugationTableJson` TEXT NOT NULL, `source` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `vocab_tetris_boards` (
                                `languageCode` TEXT NOT NULL PRIMARY KEY, `levelNumber` INTEGER NOT NULL,
                                `cols` INTEGER NOT NULL, `rows` INTEGER NOT NULL,
                                `boardJson` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `vocab_tetris_word_progress` (
                                `wordKey` TEXT NOT NULL PRIMARY KEY, `languageCode` TEXT NOT NULL,
                                `word` TEXT NOT NULL, `uses` INTEGER NOT NULL, `lastPracticedAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL("INSERT INTO `lemas` VALUES ('l1', 'it')")
                        db.execSQL("INSERT INTO `documentos` VALUES ('d1', 'en')")
                        db.execSQL("INSERT INTO `conversas` VALUES ('c1', 'no')")
                        db.execSQL("INSERT INTO `daily_retention_snapshots` VALUES ('s1', 'it')")
                        db.execSQL("INSERT INTO `word_card_cache` VALUES ('it|casa|pt', 'l1', 'casa', 'it', 'pt', 'a', 'b', 'casa', 'c', 'd', 'e', 'f', 0, '', '', '', '[]', 'AI', 100)")
                        db.execSQL("INSERT INTO `vocab_tetris_boards` VALUES ('it', 2, 8, 8, '{\"cells\":[]}', 200)")
                        db.execSQL("INSERT INTO `vocab_tetris_boards` VALUES ('it-IT', 1, 8, 8, '{\"cells\":[]}', 100)")
                        db.execSQL("INSERT INTO `vocab_tetris_word_progress` VALUES ('it|casa', 'it', 'casa', 5, 100)")
                        db.execSQL("INSERT INTO `vocab_tetris_word_progress` VALUES ('it-IT|casa', 'it-IT', 'casa', 8, 250)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val writable = helper.writableDatabase
            LexiCageDatabase.MIGRATION_12_13.migrate(writable)

            writable.query("SELECT `language` FROM `lemas` WHERE `id`='l1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("it-IT", c.getString(0))
            }
            writable.query("SELECT `idiomaDetectado` FROM `documentos` WHERE `id`='d1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("en-US", c.getString(0))
            }
            writable.query("SELECT `targetLanguage` FROM `conversas` WHERE `id`='c1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("nb-NO", c.getString(0))
            }
            writable.query("SELECT `languageCode` FROM `daily_retention_snapshots` WHERE `snapshotKey`='s1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("it-IT", c.getString(0))
            }
            writable.query("SELECT `cacheKey`, `languageCode`, `nativeLanguageCode` FROM `word_card_cache`").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("it-IT|casa|pt-BR", c.getString(0))
                assertEquals("it-IT", c.getString(1))
                assertEquals("pt-BR", c.getString(2))
            }
            writable.query("SELECT `languageCode`, `levelNumber` FROM `vocab_tetris_boards`").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("it-IT", c.getString(0))
                assertEquals(2, c.getInt(1)) // manteve registro mais recente (updatedAt = 200)
                assertFalse(c.moveToNext())
            }
            writable.query("SELECT `wordKey`, `languageCode`, `uses`, `lastPracticedAt` FROM `vocab_tetris_word_progress`").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("it-IT|casa", c.getString(0))
                assertEquals("it-IT", c.getString(1))
                assertEquals(8, c.getInt(2)) // MAX(uses) sem perda de progresso
                assertEquals(250L, c.getLong(3))
                assertFalse(c.moveToNext())
            }

            val settings = StudyLanguageSettings.getInstance(context)
            assertNull(settings.inferAndPersistIfUnset(null))
            settings.resetForTest()
            assertEquals("it-IT", settings.inferAndPersistIfUnset("it"))
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun pluginStore_hidesItalianCuratedPluginsWhenStudyingEnglish() {
        val samplePlugins = listOf(
            PluginDescriptor(
                id = PluginRegistry.PLUGIN_FLASHCARDS,
                namePt = "Flashcards",
                shortBadgePt = "FSRS",
                descriptionPt = "SRS",
                iconGlyph = "🗂️",
                category = PluginCategory.STUDY_TOOL,
                version = "1.0.0",
                sizeKb = 100,
                permissions = setOf(PluginPermission.READ_LEXICON),
                installState = InstallState.NOT_INSTALLED,
                isCuratedItalianOnly = false
            ),
            PluginDescriptor(
                id = PluginRegistry.PLUGIN_ITALIAN_READER,
                namePt = "Leitor Curado",
                shortBadgePt = "Leitor",
                descriptionPt = "Artigos",
                iconGlyph = "📰",
                category = PluginCategory.STUDY_TOOL,
                version = "1.0.0",
                sizeKb = 100,
                permissions = setOf(PluginPermission.READ_LEXICON),
                installState = InstallState.NOT_INSTALLED,
                isCuratedItalianOnly = true
            )
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                PluginStoreScreen(
                    plugins = samplePlugins,
                    currentTheme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onDownloadPlugin = {},
                    onUninstallPlugin = {},
                    onOpenPlugin = {},
                    onTogglePinPlugin = {},
                    activeTargetLanguage = "en-US"
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Flashcards").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Leitor Curado").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun parteB_flashcards_previewIntervalsNonMutating_flipBeforeRate_parameterizedReversePrompt_andTts() {
        val card = FSRSCard(
            id = "c_es",
            lemma = "camino",
            translation = "caminho",
            pos = "Lema",
            ipa = "/camino/",
            exampleSentence = "El camino es largo.",
            exampleTranslation = "",
            culturalNote = "",
            stability = 6.0,
            difficulty = 4.2,
            reps = 2
        )
        val intervals = FSRS.previewIntervals(card)
        assertEquals("+10m", intervals[FSRSRating.AGAIN])
        assertEquals(4, intervals.size)
        assertEquals(2, card.reps)
        assertEquals(6.0, card.stability, 0.001)

        val spoken = mutableListOf<String>()
        val dueLemma = LemmaItem(
            id = "l_due",
            lemma = "camino",
            pos = "Lema",
            translation = "caminho",
            textShare = 3.0,
            globalUtility = 90,
            priorityScore = 80.0,
            tier = Tier.ESSENTIAL,
            retentionState = 1,
            repetitions = 2,
            stability = 5.0,
            difficulty = 4.0,
            dueAt = System.currentTimeMillis() - 60_000L,
            exampleSentence = "El camino es largo.",
            variations = emptyList()
        )
        val bridge = LexiCoreBridge(
            lemmas = listOf(dueLemma),
            dailySlots = listOf(dueLemma),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "es-ES",
            onSpeakText = { spoken += it }
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                FSRSFlashcardsWorkspace(bridge = bridge, theme = ThemeConfig.Default)
            }
        }
        composeRule.waitForIdle()

        // B3: Não exibe pílula de estabilidade ruidosa na frente do card
        assertTrue(composeRule.onAllNodesWithText("Estabilidade FSRS:", substring = true).fetchSemanticsNodes().isEmpty())

        // B5: Botão TTS na frente toca o lema
        composeRule.onNodeWithTag("fsrs_front_tts_btn").performClick()
        assertEquals(listOf("camino"), spoken)

        // B6: Antes de virar, exibe Mostrar resposta e não exibe os 4 botões SRS
        composeRule.onNodeWithTag("btn_fsrs_show_answer").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("btn_fsrs_good").fetchSemanticsNodes().isEmpty())

        // B4: Modo Reverso usa idioma em estudo em pt-BR ("espanhol"), nunca "italiano"
        composeRule.onNodeWithText("Reverso", substring = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Como se diz este termo em espanhol?").assertIsDisplayed()

        // Vira e mostra 4 botões SRS + TTS no verso (palavra + exemplo)
        composeRule.onNodeWithTag("btn_fsrs_show_answer").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_fsrs_again").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_fsrs_hard").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_fsrs_good").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_fsrs_easy").assertIsDisplayed()
        composeRule.onNodeWithTag("fsrs_back_example_tts_btn").performClick()
        assertTrue(spoken.contains("El camino es largo."))
    }

    @Test
    fun parteB_quickReviewBanner_requiresRevealFirst_andChatUsesSingleDocLanguageChip() {
        val sample = LemmaItem(
            id = "qr_1",
            lemma = "libro",
            pos = "Lema",
            translation = "livro",
            textShare = 2.0,
            globalUtility = 80,
            priorityScore = 70.0,
            tier = Tier.ESSENTIAL,
            retentionState = 1,
            repetitions = 1,
            stability = 3.0,
            difficulty = 4.5,
            dueAt = 0L,
            exampleSentence = "Leo un libro.",
            variations = emptyList()
        )
        var showChat by mutableStateOf(false)
        val doc = Documento(
            id = "doc_es",
            nome = "Quijote.txt",
            tipoOrigem = "TXT",
            totalPalavras = 200,
            idiomaDetectado = "es-ES"
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                if (!showChat) {
                    LazyColumn {
                        quickReviewBannerItem(
                            currentReviewItem = sample,
                            pendingCount = 1,
                            theme = ThemeConfig.Default,
                            currentLanguage = AppLanguage.PT,
                            onSpeakText = {},
                            onConfirmReviewForgot = {},
                            onConfirmReviewSuccess = {},
                            onConfirmReviewEasy = {},
                            onConfirmReviewHard = {}
                        )
                    }
                } else {
                    ConversaScreen(
                        dailySlots = emptyList(),
                        messages = emptyList(),
                        isListening = false,
                        isHandsFree = false,
                        speechRate = 1.0f,
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        activeDocument = doc,
                        activeSessionTargetLanguage = "es-ES",
                        targetLanguage = "es-ES",
                        onSpeechRateChange = {},
                        onToggleHandsFree = {},
                        onToggleListening = {},
                        onSendMessage = {},
                        onSpeakText = {},
                        onAskHint = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // B7: QuickReviewBanner inicia com "Ver resposta" antes dos 4 botões SRS
        composeRule.onNodeWithTag("review_show_answer_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("review_forgot_button").assertIsDisplayed()
        composeRule.onNodeWithTag("review_hard_button").assertIsDisplayed()
        composeRule.onNodeWithTag("review_remembered_button").assertIsDisplayed()
        composeRule.onNodeWithTag("review_easy_button").assertIsDisplayed()

        // B8: Chat usa chip único chat_doc_language_chip sem chat_active_document_pill
        composeRule.runOnIdle { showChat = true }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("chat_active_document_pill").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("chat_doc_language_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_doc_language_modal").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_toggle_exclude_doc_btn").assertIsDisplayed()
    }
}
