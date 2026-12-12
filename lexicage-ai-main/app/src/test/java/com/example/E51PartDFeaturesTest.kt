package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.language.StudyLanguageSettings
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.data.PluginRegistry
import com.example.data.backup.LocalBackupManager
import com.example.data.backup.VocabularyCsvCodec
import com.example.data.local.Conversa
import com.example.data.local.Documento
import com.example.data.local.FtsQuerySanitizer
import com.example.data.local.Lema
import com.example.data.local.LexiCageDatabase
import com.example.data.local.MensagemEntity
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.speech.ShadowingEvaluator
import com.example.speech.ShadowingWordStatus
import com.example.ui.components.LexiNavigationDrawerContent
import com.example.ui.components.ShadowingPracticeDialog
import com.example.ui.screens.plugins.FSRSFlashcardsWorkspace
import com.example.ui.theme.MyApplicationTheme
import com.example.widget.LexiDueCardsWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class E51PartDFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun d1_shadowingEvaluatorWerHighlightsAndDialogUi() {
        val exact = ShadowingEvaluator.evaluate("Café, s'il vous plaît!", "Cafe sil vous plait")
        assertEquals(100, exact.score)
        assertEquals(0.0, exact.wer, 0.001)
        assertTrue(exact.wordTokens.all { it.status == ShadowingWordStatus.MATCH })

        val subCase = ShadowingEvaluator.evaluate("Vorrei un caffè grande", "Vorrei un tè grande")
        assertTrue(subCase.score in 50..90)
        assertEquals(0.25, subCase.wer, 0.001)
        assertEquals(ShadowingWordStatus.MATCH, subCase.wordTokens[0].status)
        assertEquals(ShadowingWordStatus.MATCH, subCase.wordTokens[1].status)
        assertEquals(ShadowingWordStatus.SUBSTITUTION, subCase.wordTokens[2].status)
        assertEquals(ShadowingWordStatus.MATCH, subCase.wordTokens[3].status)

        val missingCase = ShadowingEvaluator.evaluate("Vorrei un grande", "Vorrei grande")
        assertEquals(ShadowingWordStatus.MATCH, missingCase.wordTokens[0].status)
        assertEquals(ShadowingWordStatus.MISSING, missingCase.wordTokens[1].status)
        assertEquals(ShadowingWordStatus.MATCH, missingCase.wordTokens[2].status)

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ShadowingPracticeDialog(
                    referenceText = "Bonjour mon ami",
                    targetLanguageCode = "fr-FR",
                    theme = ThemeConfig.Default,
                    onSpeakReference = {},
                    onDismiss = {},
                    onRequestSpokenEvaluation = { callback ->
                        callback("Bonjour ton")
                    }
                )
            }
        }
        val btn = composeRule.onNodeWithTag("shadowing_record_btn")
        btn.assertIsDisplayed()
        assertTrue(btn.getUnclippedBoundsInRoot().height >= 47.9.dp)
        btn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shadowing_score_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("shadowing_word_0", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("shadowing_word_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("shadowing_word_2", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun d2_migration14To15Fts4FavoritesSanitizationAndDrawerFilter() = runBlocking<Unit> {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dbName = "test_mig_14_15.db"
        app.deleteDatabase(dbName)

        // 1. Validar schema real da MIGRATION_14_15 preservando dados existentes
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(app)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(14) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `conversas` (`id` TEXT NOT NULL PRIMARY KEY, `titulo` TEXT NOT NULL, `resumo` TEXT NOT NULL, `criadaEm` INTEGER NOT NULL, `atualizadaEm` INTEGER NOT NULL, `primaryDocumentId` TEXT, `targetLanguage` TEXT NOT NULL, `targetLanguageConfidence` REAL NOT NULL, `mode` TEXT NOT NULL, `isPinned` INTEGER NOT NULL, `titleSource` TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `mensagens` (`id` TEXT NOT NULL PRIMARY KEY, `conversaId` TEXT NOT NULL, `autor` TEXT NOT NULL, `texto` TEXT NOT NULL, `bonusWordsJson` TEXT NOT NULL, `criadaEm` INTEGER NOT NULL, `correctedText` TEXT NOT NULL, `needsCorrection` INTEGER NOT NULL, `replyTranslation` TEXT NOT NULL, `mainTipText` TEXT NOT NULL, `suggestedVocabJson` TEXT NOT NULL, `wordCount` INTEGER NOT NULL, `analysisStatus` TEXT NOT NULL, FOREIGN KEY(`conversaId`) REFERENCES `conversas`(`id`) ON DELETE CASCADE)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        helper.writableDatabase.use { db ->
            db.execSQL("INSERT INTO conversas VALUES ('c_it', 'Cafeteria Roma', '', 100, 100, NULL, 'it-IT', 1.0, 'FREE_CHAT', 0, 'USER')")
            db.execSQL("INSERT INTO mensagens VALUES ('m_legacy', 'c_it', 'AI', 'Prendiamo un espresso al bar', '[]', 100, '', 0, '', '', '[]', 5, 'DONE')")
            LexiCageDatabase.MIGRATION_14_15.migrate(db)

            db.query("SELECT isFavorite FROM mensagens WHERE id = 'm_legacy'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(0, c.getInt(0))
            }
            db.query("SELECT m.id FROM mensagens m INNER JOIN mensagens_fts f ON m.rowid = f.docid WHERE mensagens_fts MATCH 'espresso*'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("m_legacy", c.getString(0))
            }
        }
        helper.close()
        app.deleteDatabase(dbName)

        // 2. Validar FTS4 + sanitização + favoritos + isolamento por idioma no banco Room completo
        val db = Room.inMemoryDatabaseBuilder(app, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.conversaDao().insertConversa(Conversa(id = "c_fr_1", titulo = "Boulangerie", targetLanguage = "fr-FR"))
            db.conversaDao().insertConversa(Conversa(id = "c_fr_2", titulo = "Gare", targetLanguage = "fr-FR"))
            db.conversaDao().insertConversa(Conversa(id = "c_es_1", titulo = "Cafetería", targetLanguage = "es-ES"))

            db.mensagemDao().insertMensagem(
                MensagemEntity(id = "m_fr_1", conversaId = "c_fr_1", autor = "AI", texto = "Je voudrais une baguette croustillante", isFavorite = true)
            )
            db.mensagemDao().insertMensagem(
                MensagemEntity(id = "m_fr_2", conversaId = "c_fr_2", autor = "USER", texto = "Le train arrive à midi", isFavorite = false)
            )
            db.mensagemDao().insertMensagem(
                MensagemEntity(id = "m_es_1", conversaId = "c_es_1", autor = "AI", texto = "Quiero una baguette también", isFavorite = true)
            )

            val sanitized = FtsQuerySanitizer.sanitize("baguette!? \"OR\" (croustillante)")
            assertEquals("baguette* OR* croustillante*", sanitized)

            val frHits = db.mensagemDao().searchMensagensFtsByLanguage("baguette*", "fr-FR")
            assertEquals(1, frHits.size)
            assertEquals("m_fr_1", frHits.first().messageId)

            val convIds = db.conversaDao().searchConversaIdsFtsByLanguage("baguette*", "%baguette%", "fr-FR")
            assertEquals(listOf("c_fr_1"), convIds)

            val favConvIds = db.conversaDao().getConversaIdsWithFavoritesByLanguageFlow("fr-FR").first().toSet()
            assertEquals(setOf("c_fr_1"), favConvIds)

            // 3. UI do Drawer: filtro "Favoritos" mantém apenas conversas favoritadas
            val frConversas = listOf(
                Conversa(id = "c_fr_1", titulo = "Boulangerie", targetLanguage = "fr-FR"),
                Conversa(id = "c_fr_2", titulo = "Gare", targetLanguage = "fr-FR")
            )
            composeRule.setContent {
                MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                    LexiNavigationDrawerContent(
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        activeTab = 1,
                        conversas = frConversas,
                        activeConversaId = "c_fr_1",
                        searchQuery = "",
                        searchResultIds = null,
                        isPermanentMode = true,
                        onSearchQueryChange = {},
                        onClearSearch = {},
                        onCollapseDrawer = {},
                        onNewFreeConversa = {},
                        onSelectTab = {},
                        onSelectConversa = {},
                        onRenameConversa = { _, _ -> },
                        onTogglePinConversa = { _, _ -> },
                        onDeleteConversa = {},
                        favoriteConversationIds = favConvIds
                    )
                }
            }
            composeRule.onNodeWithText("Boulangerie").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Gare").performScrollTo().assertIsDisplayed()
            val favBtn = composeRule.onNodeWithTag("drawer_filter_favorites").performScrollTo()
            assertTrue(favBtn.getUnclippedBoundsInRoot().height >= 47.9.dp)
            favBtn.performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Boulangerie").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Gare").assertDoesNotExist()
        } finally {
            db.close()
        }
    }

    @Test
    fun d3_csvCodecRfc4180AndBackupMergePreservesExistingProgressWithoutDeletion() = runBlocking<Unit> {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = LexiCageDatabase.getInstance(app)
        try {
            StudyLanguageSettings.getInstance(app).setTargetLanguage(null)

            // CSV sem idioma com fallback null não pode inventar italiano
            val skippedParse = VocabularyCsvCodec.parseCsv("palavra,traducao,frase,tags,idioma\nmaison,casa,\"Ma maison\",,\"\"", fallbackLanguage = null)
            assertEquals(0, skippedParse.rows.size)
            assertEquals(1, skippedParse.skippedCount)

            // CSV RFC-4180 com vírgula/aspas/BOM
            val exported = VocabularyCsvCodec.exportCsv(
                listOf(
                    Lema(
                        id = "l_csv",
                        documentoId = "d1",
                        lema = "caffè, nero",
                        classeGramatical = "Substantivo",
                        traducao = "café \"forte\"",
                        textShare = 1.0,
                        globalUtility = 90,
                        priorityScore = 90.0,
                        tier = "ESSENTIAL",
                        retentionState = 1,
                        fraseExemplo = "Prendo un caffè, per favore.",
                        fraseLacuna = "",
                        language = "it-IT",
                        isFavorite = true
                    )
                )
            )
            val roundTrip = VocabularyCsvCodec.parseCsv("\uFEFF$exported", fallbackLanguage = null)
            assertEquals(1, roundTrip.rows.size)
            assertEquals("caffè, nero", roundTrip.rows[0].word)
            assertEquals("café \"forte\"", roundTrip.rows[0].translation)
            assertEquals("it-IT", roundTrip.rows[0].language)

            // Semear dado existente valioso em Room e fazer backup + restore/import CSV merge
            StudyLanguageSettings.getInstance(app).setTargetLanguage("es-ES")
            val now = System.currentTimeMillis()
            db.documentoDao().insertDocumento(
                Documento(id = "doc_orig", nome = "Espanhol", totalPalavras = 20, criadoEm = now, idiomaDetectado = "es-ES")
            )
            db.lemaDao().insertLema(
                Lema(
                    id = "lem_es_orig",
                    documentoId = "doc_orig",
                    lema = "hablar",
                    classeGramatical = "Verbo",
                    traducao = "falar",
                    textShare = 3.0,
                    globalUtility = 95,
                    priorityScore = 95.0,
                    tier = "ESSENTIAL",
                    retentionState = 3,
                    fraseExemplo = "",
                    fraseLacuna = "",
                    repetitions = 5,
                    stability = 18.0,
                    language = "es-ES"
                )
            )

            val manager = LocalBackupManager(app, db)
            val (backupJson, _) = manager.exportBackupJson().getOrThrow()

            // Importar CSV contendo palavra existente + palavra nova
            val csvReport = manager.importCsvMerge(
                """
                palavra,traducao,frase,tags,idioma
                hablar,,"Me gusta hablar español.",favorito,es-ES
                caminar,caminhar,"Vamos a caminar.",viagem,es-ES
                """.trimIndent()
            ).getOrThrow()
            assertEquals(1, csvReport.inserted)
            assertEquals(1, csvReport.updated)

            // Progresso FSRS existente intacto, frase vazia preenchida por merge
            val mergedHablar = db.lemaDao().getLemaByLanguageAndWord("es-ES", "hablar")!!
            assertEquals(3, mergedHablar.retentionState)
            assertEquals(5, mergedHablar.repetitions)
            assertEquals(18.0, mergedHablar.stability, 0.001)
            assertEquals("falar", mergedHablar.traducao)
            assertEquals("Me gusta hablar español.", mergedHablar.fraseExemplo)
            assertNotNull(db.lemaDao().getLemaByLanguageAndWord("es-ES", "caminar"))

            // Restaurar JSON backup anterior NÃO apaga 'caminar' recém-inserido
            manager.importBackupJsonMerge(backupJson).getOrThrow()
            assertNotNull(db.lemaDao().getLemaByLanguageAndWord("es-ES", "caminar"))
            assertNotNull(db.lemaDao().getLemaByLanguageAndWord("es-ES", "hablar"))
        } finally {
            withContext(Dispatchers.IO) {
                db.clearAllTables()
            }
            StudyLanguageSettings.getInstance(app).resetForTest()
        }
    }

    @Test
    fun d4_widgetTextIntentAndFsrsDueFilterWithShadowingLaunch() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val noLang = LexiDueCardsWidgetProvider.formatWidgetText(app, dueCount = 4, targetLanguageCode = null)
        assertEquals("Escolha um idioma em Ajustes", noLang.countLine)

        val fiveDue = LexiDueCardsWidgetProvider.formatWidgetText(app, dueCount = 5, targetLanguageCode = "fr-FR")
        assertTrue(fiveDue.title.contains("francês", ignoreCase = true))
        assertEquals("5 cards vencidos", fiveDue.countLine)

        val intent = LexiDueCardsWidgetProvider.buildLaunchIntent(app)
        assertEquals(PluginRegistry.PLUGIN_FLASHCARDS, intent.getStringExtra(LexiDueCardsWidgetProvider.EXTRA_OPEN_PLUGIN_ID))
        assertEquals(LexiDueCardsWidgetProvider.FILTER_DUE_REVIEW, intent.getStringExtra(LexiDueCardsWidgetProvider.EXTRA_FSRS_INITIAL_FILTER))

        // FSRS aberto pelo deep-link "Revisão Devida" + botão Shadowing no verso
        val now = System.currentTimeMillis()
        val dueLemma = LemmaItem(
            id = "lem_due_w",
            lemma = "aller",
            pos = "Verbo",
            translation = "ir",
            textShare = 2.0,
            globalUtility = 90,
            priorityScore = 90.0,
            tier = Tier.ESSENTIAL,
            retentionState = 1,
            variations = emptyList(),
            exampleSentence = "Je vais à Paris.",
            dueAt = now - 10_000L,
            repetitions = 1,
            stability = 2.0,
            language = "fr-FR"
        )
        val bridge = LexiCoreBridge(
            lemmas = listOf(dueLemma),
            dailySlots = listOf(dueLemma),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "fr-FR"
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                FSRSFlashcardsWorkspace(
                    bridge = bridge,
                    theme = ThemeConfig.Default,
                    initialFilterOverride = "Revisão Devida"
                )
            }
        }
        composeRule.onNodeWithTag("btn_fsrs_show_answer").performScrollTo().performClick()
        composeRule.waitForIdle()
        val shadowingBtn = composeRule.onNodeWithTag("fsrs_shadowing_btn").performScrollTo()
        shadowingBtn.assertIsDisplayed()
        shadowingBtn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shadowing_practice_dialog").assertIsDisplayed()
    }
}
