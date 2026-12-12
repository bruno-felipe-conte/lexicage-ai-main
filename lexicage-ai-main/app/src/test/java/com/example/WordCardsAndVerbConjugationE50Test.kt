package com.example

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.local.LexiCageDatabase
import com.example.data.wordcard.ConjugationRow
import com.example.data.wordcard.ConjugationSection
import com.example.data.wordcard.EnrichedWordCard
import com.example.data.wordcard.EnrichedWordCardUiState
import com.example.data.wordcard.WordCardEnrichmentService
import com.example.model.ThemeConfig
import com.example.ui.lexico.EnrichedWordCardModal
import com.example.ui.theme.MyApplicationTheme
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class WordCardsAndVerbConjugationE50Test {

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

    @Test
    fun rf124_enrichedWordCardModal_rendersBilingualConceptPronunciationMeaningAndExampleWith48dpTargets() {
        var spoken = ""
        var chatWord = ""
        var writingWord = ""

        val sampleCard = EnrichedWordCard(
            cacheKey = "it|andiamo|pt",
            word = "andiamo",
            languageCode = "it",
            nativeLanguageCode = "pt",
            conceptStudied = "Azione di spostarsi verso un luogo insieme ad altri.",
            conceptNative = "Movimento em grupo em direção a um destino.",
            translation = "nós vamos",
            meaning = "1ª pessoa do plural de andare (ir); também usado como convite ('vamos!').",
            pronunciation = "/anˈdja.mo/",
            exampleSentence = "Domani andiamo al mare insieme.",
            exampleTranslation = "Amanhã vamos ao mar juntos.",
            isVerb = true,
            verbInfinitive = "andare",
            conjugationGroup = "Irregular (-are)",
            currentFormLabel = "1ª plural — Presente do Indicativo",
            conjugationSections = listOf(
                ConjugationSection(
                    tenseOrAspect = "Presente do Indicativo",
                    rows = listOf(
                        ConjugationRow("io", "vado", isHighlighted = false),
                        ConjugationRow("tu", "vai", isHighlighted = false),
                        ConjugationRow("noi", "andiamo", isHighlighted = true)
                    )
                )
            ),
            supportsConjugationTable = true,
            source = "AI"
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                EnrichedWordCardModal(
                    word = "andiamo",
                    state = EnrichedWordCardUiState.Loaded(sampleCard),
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onDismiss = {},
                    onSpeak = { spoken = it },
                    onRefreshWithAi = {},
                    onPracticeInChat = { chatWord = it },
                    onPracticeInWriting = { writingWord = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("enriched_word_card_modal").assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_pronunciation").assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_concept_studied").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_concept_native").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_meaning").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_example").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_conjugation_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_conjugation_highlight_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("word_card_conjugation_active_row").performScrollTo().assertIsDisplayed()

        listOf(
            "word_card_tts_btn",
            "word_card_close_btn",
            "word_card_speak_example_btn",
            "word_card_refresh_ai_btn",
            "word_card_practice_chat_btn",
            "word_card_practice_writing_btn"
        ).forEach { tag ->
            val node = composeRule.onNodeWithTag(tag).performScrollTo()
            assertTrue("$tag precisa de alvo >= 48dp", node.getUnclippedBoundsInRoot().height >= 47.9.dp)
        }

        composeRule.onNodeWithTag("word_card_tts_btn").performClick()
        assertEquals("andiamo", spoken)
        composeRule.onNodeWithTag("word_card_practice_chat_btn").performScrollTo().performClick()
        assertEquals("andiamo", chatWord)
        composeRule.onNodeWithTag("word_card_practice_writing_btn").performScrollTo().performClick()
        assertEquals("andiamo", writingWord)
    }

    @Test
    fun rf125_parseAiResponse_autoHighlightsVerbForm_andRespectsIsolatingLanguages() {
        val rawAiJson = """
            ```json
            {
              "conceptStudied": "Comer alimentos.",
              "conceptNative": "Ato de ingerir alimentos.",
              "translation": "comemos",
              "meaning": "Primeira pessoa do plural no presente.",
              "pronunciation": "/koˈme.mos/",
              "exampleSentence": "Nosotros comemos temprano.",
              "exampleTranslation": "Nós comemos cedo.",
              "isVerb": true,
              "verbInfinitive": "comer",
              "conjugationGroup": "2ª conjugação (-er)",
              "currentFormLabel": "nosotros — Presente",
              "conjugationSections": [
                {
                  "tenseOrAspect": "Presente",
                  "rows": [
                    {"personOrLabel": "yo", "form": "como", "isHighlighted": false},
                    {"personOrLabel": "nosotros", "form": "comemos", "isHighlighted": false}
                  ]
                }
              ]
            }
            ```
        """.trimIndent()

        val inflected = WordCardEnrichmentService.parseAiResponseToCard(
            rawText = rawAiJson,
            word = "comemos",
            languageCode = "es",
            nativeLanguageCode = "pt",
            lemmaId = "lem_es_comer",
            supportsConjugationTable = true
        )
        assertNotNull(inflected)
        assertTrue(inflected!!.isVerb)
        val rows = inflected.conjugationSections.first().rows
        assertFalse(rows[0].isHighlighted)
        assertTrue(rows[1].isHighlighted)

        // Idioma isolante (Chinês): suprime tabela sintética e mantém nota linguística
        val isolatingCard = EnrichedWordCard(
            cacheKey = "zh|吃|pt",
            word = "吃",
            languageCode = "zh",
            nativeLanguageCode = "pt",
            conceptStudied = "用嘴咀嚼并咽下食物。",
            conceptNative = "Comer.",
            translation = "comer",
            meaning = "Verbo invariável usado com partículas como 了 ou 过.",
            pronunciation = "chī",
            exampleSentence = "我喜欢吃水果。",
            exampleTranslation = "Eu gosto de comer frutas.",
            isVerb = true,
            verbInfinitive = "吃",
            conjugationGroup = "Partículas aspectuais (了 / 过 / 在)",
            currentFormLabel = "Forma invariável",
            conjugationSections = emptyList(),
            supportsConjugationTable = false,
            source = "AI"
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                EnrichedWordCardModal(
                    word = "吃",
                    state = EnrichedWordCardUiState.Loaded(isolatingCard),
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onDismiss = {},
                    onSpeak = {},
                    onRefreshWithAi = {},
                    onPracticeInChat = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("word_card_conjugation_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("partículas/aspecto contextual", substring = true).performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("word_card_conjugation_active_row").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun rf126_wordCardEnrichmentService_cachesInRoomAndServesOfflineWithoutSecondAiCall() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(app, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            var aiCalls = 0
            val service = WordCardEnrichmentService(
                dao = db.wordCardCacheDao(),
                aiFetcher = { word, _, _, _, _ ->
                    aiCalls++
                    if (aiCalls > 1) {
                        Result.failure(IllegalStateException("Offline"))
                    } else {
                        Result.success(
                            """
                        {
                          "conceptStudied": "Libro di carta o digitale per la lettura.",
                          "conceptNative": "Conjunto de páginas escritas reunidas.",
                          "translation": "livro",
                          "meaning": "Obra literária ou didática.",
                          "pronunciation": "/ˈli.bro/",
                          "exampleSentence": "Leggo un libro ogni sera.",
                          "exampleTranslation": "Leio um livro toda noite.",
                          "isVerb": false,
                          "verbInfinitive": "",
                          "conjugationGroup": "",
                          "currentFormLabel": "",
                          "conjugationSections": []
                        }
                        """.trimIndent()
                        )
                    }
                }
            )

            // 1. Primeira chamada consulta IA e grava no Room
            val first = service.getOrEnrich(word = "libro", languageCode = "it", nativeLanguageCode = "pt")
            assertTrue(first is EnrichedWordCardUiState.Loaded)
            assertEquals(1, aiCalls)

            // 2. Segunda chamada atende 100% offline direto do cache Room sem chamar IA
            val second = service.getOrEnrich(word = "libro", languageCode = "it", nativeLanguageCode = "pt")
            assertTrue(second is EnrichedWordCardUiState.Loaded)
            assertEquals("livro", (second as EnrichedWordCardUiState.Loaded).card.translation)
            assertEquals(1, aiCalls)

            // 3. Se forceRefresh falhar offline, preserva último card salvo e informa aviso sem perder cache
            val refreshedOffline = service.getOrEnrich(
                word = "libro",
                languageCode = "it",
                nativeLanguageCode = "pt",
                forceRefresh = true
            )
            assertTrue(refreshedOffline is EnrichedWordCardUiState.Loaded)
            assertNotNull((refreshedOffline as EnrichedWordCardUiState.Loaded).notice)
        } finally {
            db.close()
        }
    }

    @Test
    fun rf126_wordCardEnrichmentService_returnsFallbackErrorWithoutPollutingRoomCacheWhenOffline() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(app, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val service = WordCardEnrichmentService(
                dao = db.wordCardCacheDao(),
                aiFetcher = { _, _, _, _, _ ->
                    Result.failure(IllegalStateException("Sem internet"))
                }
            )
            val res = service.getOrEnrich(
                word = "parlare",
                languageCode = "it",
                posHint = "Verbo",
                translationHint = "falar",
                exampleHint = "Mi piace parlare italiano."
            )
            assertTrue(res is EnrichedWordCardUiState.Error)
            val err = res as EnrichedWordCardUiState.Error
            assertEquals("falar", err.fallbackCard?.translation)
            // Cache permanente não foi poluído com fallback transitório
            assertEquals(null, db.wordCardCacheDao().getByKey("it-IT|parlare|pt-BR"))
        } finally {
            db.close()
        }
    }

    @Test
    fun rnf44_migration10To11_preservesExistingDataAndCreatesWordCardCacheTable() = runBlocking {
        // Nome curto: no Windows o caminho do .db não pode passar de 260 caracteres (MAX_PATH).
        val dbName = "m1011_${UUID.randomUUID().toString().take(8)}.db"
        tempDbFiles.add(dbName)

        // Lê esquema canônico v10 e cria DB v10 real via SQLiteOpenHelper
        val schema10File = File("schemas/com.example.data.local.LexiCageDatabase/10.json")
            .let { if (it.exists()) it else File("app/schemas/com.example.data.local.LexiCageDatabase/10.json") }
        assertTrue("Schema 10.json deve existir", schema10File.exists())

        val schemaJson = org.json.JSONObject(schema10File.readText())
        val setupQueries = schemaJson.getJSONObject("database").getJSONArray("setupQueries")
        val tables = schemaJson.getJSONObject("database").getJSONArray("entities")

        val helper = object : SQLiteOpenHelper(app, dbName, null, 10) {
            override fun onCreate(db: SQLiteDatabase) {
                for (i in 0 until tables.length()) {
                    val entity = tables.getJSONObject(i)
                    val tableName = entity.getString("tableName")
                    val createSql = entity.getString("createSql").replace("\${TABLE_NAME}", tableName)
                    db.execSQL(createSql)
                    val ftsSync = entity.optJSONArray("ftsSyncTriggers")
                    if (ftsSync != null) {
                        for (t in 0 until ftsSync.length()) {
                            db.execSQL(ftsSync.getString(t))
                        }
                    }
                    val indices = entity.optJSONArray("indices")
                    if (indices != null) {
                        for (k in 0 until indices.length()) {
                            db.execSQL(indices.getJSONObject(k).getString("createSql").replace("\${TABLE_NAME}", tableName))
                        }
                    }
                }
                for (i in 0 until setupQueries.length()) {
                    db.execSQL(setupQueries.getString(i))
                }
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        helper.writableDatabase.use { db ->
            db.execSQL("INSERT INTO documentos (id, nome, totalPalavras, criadoEm, tipoOrigem, idiomaDetectado, idiomaConfianca, resumoEstrutural, contentHash, totalChunks) VALUES ('doc_v10', 'Cap 1', 100, 1234, 'TEXT', 'it', 1.0, '', '', 0)")
            db.execSQL(
                "INSERT INTO lemas VALUES ('lem_v10', 'doc_v10', 'parlare', 'Verbo', 'falar', 3.0, 90, 80.0, 'ESSENTIAL', 1, 'Parlo italiano.', '___ italiano.', 5000, 1, 1, 2, 'A1', 'it', 1.0, 5.0, 4000, 0, 0, 0)"
            )
        }
        helper.close()

        val upgraded = Room.databaseBuilder(app, LexiCageDatabase::class.java, dbName)
            .addMigrations(
                LexiCageDatabase.MIGRATION_10_11,
                LexiCageDatabase.MIGRATION_11_12,
                LexiCageDatabase.MIGRATION_12_13,
                LexiCageDatabase.MIGRATION_13_14,
                LexiCageDatabase.MIGRATION_14_15,
                LexiCageDatabase.MIGRATION_15_16,
                LexiCageDatabase.MIGRATION_16_17,
                LexiCageDatabase.MIGRATION_17_18
            )
            .allowMainThreadQueries()
            .build()
        try {
            val preserved = upgraded.lemaDao().getLemaById("lem_v10")
            assertNotNull(preserved)
            assertEquals("parlare", preserved!!.lemmaOrValue())
            assertEquals("it-IT", preserved.language)

            val dao = upgraded.wordCardCacheDao()
            val svc = WordCardEnrichmentService(
                dao = dao,
                aiFetcher = { _, _, _, _, _ ->
                    Result.success("""{"conceptStudied":"Parlare","conceptNative":"Falar","translation":"falar","meaning":"Comunicar","pronunciation":"/parˈla.re/","exampleSentence":"Parlo ora.","exampleTranslation":"Falo agora.","isVerb":true,"verbInfinitive":"parlare","conjugationGroup":"-are","currentFormLabel":"infinitivo","conjugationSections":[]}""")
                }
            )
            val loaded = svc.getOrEnrich("parlare", "it")
            assertTrue(loaded is EnrichedWordCardUiState.Loaded)
            assertNotNull(dao.getByKey("it-IT|parlare|pt-BR"))
        } finally {
            upgraded.close()
        }
    }

    private fun com.example.data.local.Lema.lemmaOrValue(): String = lema
}
