package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.core.language.StudyLanguageSettings
import com.example.core.study.DailyReviewReminderWorker
import com.example.data.AppLanguage
import com.example.data.ChatRepository
import com.example.data.VocabularyRepository
import com.example.data.backup.VocabularyCsvCodec
import com.example.data.language.LanguageDetector
import com.example.data.llm.LLMManager
import com.example.data.local.Conversa
import com.example.data.local.Documento
import com.example.data.local.ErroGramatica
import com.example.data.local.FlashcardReviewLog
import com.example.data.local.Lema
import com.example.data.local.LexiCageDatabase
import com.example.data.local.UsoPalavra
import com.example.flashcards.FlashcardAdaptiveEngine
import com.example.ui.components.DrawerFilterState
import com.example.ui.components.filterConversasForDrawer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class E57Slice1LanguagesMigrationWidgetTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        runBlocking { StudyLanguageSettings.getInstance(app).resetForTest() }
    }

    @After
    fun tearDown() {
        runBlocking {
            withContext(Dispatchers.IO) {
                LexiCageDatabase.getInstance(app).clearAllTables()
            }
            StudyLanguageSettings.getInstance(app).resetForTest()
        }
    }

    @Test
    fun aud20_languageDetector_distinguishesChineseJapaneseAndThai() {
        val zh = LanguageDetector.detect(
            "我每天都在学习中文，这本书非常有趣，我在图书馆学到了很多新的词语和表达方式。"
        )
        assertEquals("zh", zh.isoCode)
        assertFalse("Chinês longo não deve cair em baixa confiança: ${zh.confidence}", zh.isLowConfidence)

        val ja = LanguageDetector.detect(
            "私は毎日日本語を勉強しています。この本はとても面白くて役に立ちます。"
        )
        assertEquals("ja", ja.isoCode)
        assertFalse(ja.isLowConfidence)

        val th = LanguageDetector.detect(
            "ฉันเรียนภาษาไทยทุกวันและหนังสือเล่มนี้น่าสนใจมากเลยค่ะ"
        )
        assertEquals("th", th.isoCode)
        assertFalse("Tailandês longo deve ter alta confiança: ${th.confidence}", th.isLowConfidence)
    }

    @Test
    fun aud38_migration15To16_normalizesRemainingIso2CodesAcrossTables() = runBlocking {
        val db = LexiCageDatabase.getInstance(app)
        db.documentoDao().insertDocumento(
            Documento(id = "doc_zh", nome = "Doc ZH", totalPalavras = 10, idiomaDetectado = "zh")
        )
        db.lemaDao().insertLema(
            Lema(
                id = "lem_nb",
                documentoId = "doc_zh",
                lema = "bok",
                classeGramatical = "Substantivo",
                traducao = "livro",
                textShare = 1.0,
                globalUtility = 50,
                priorityScore = 50.0,
                tier = "ESSENTIAL",
                retentionState = 0,
                fraseExemplo = "En bok",
                fraseLacuna = "En ___",
                language = "nb_no"
            )
        )
        db.conversaDao().insertConversa(
            Conversa(id = "conv_th", titulo = "Chat TH", targetLanguage = "th")
        )
        db.flashcardReviewLogDao().insertLog(
            FlashcardReviewLog(
                lemmaId = "lem_nb",
                lemmaText = "bok",
                language = "ru",
                rating = 3,
                studyMode = "NORMAL",
                reviewedAt = 1000L,
                epochDay = 1L,
                wasNew = false,
                prevStability = 1.0,
                prevDifficulty = 5.0,
                prevDueAt = 2000L,
                prevIntervalDays = 1,
                prevRepetitions = 1,
                prevLapses = 0,
                prevRetentionState = 1,
                prevClarityTier = 2,
                prevLastReviewAt = 1000L,
                newStability = 2.0,
                newDueAt = 3000L
            )
        )

        val supportDb = db.openHelper.writableDatabase
        LexiCageDatabase.MIGRATION_15_16.migrate(supportDb)

        assertEquals("zh-CN", db.documentoDao().getDocumentoById("doc_zh")?.idiomaDetectado)
        assertEquals("nb-NO", db.lemaDao().getLemaById("lem_nb")?.language)
        assertEquals("th-TH", db.conversaDao().getConversaById("conv_th")?.targetLanguage)
        assertEquals(1, db.flashcardReviewLogDao().getAllForLanguage("ru-RU").size)
    }

    @Test
    fun aud39_vocabularyCsvCodec_roundTripsQuotesCommasAndNewlines() {
        val lema = Lema(
            id = "lem_csv_1",
            documentoId = "doc_1",
            lema = "amico",
            classeGramatical = "Sostantivo",
            traducao = "amigo, \"parceiro\"",
            textShare = 1.0,
            globalUtility = 90,
            priorityScore = 90.0,
            tier = "ESSENTIAL",
            retentionState = 1,
            fraseExemplo = "Ciao, \"amico\"\nCome stai?",
            fraseLacuna = "Ciao, ___",
            language = "it-IT",
            isFavorite = true
        )
        val csv = VocabularyCsvCodec.exportCsv(listOf(lema))
        val parsed = VocabularyCsvCodec.parseCsv(csv, fallbackLanguage = null)
        assertEquals(0, parsed.skippedCount)
        assertEquals(1, parsed.rows.size)
        val row = parsed.rows.first()
        assertEquals("amico", row.word)
        assertEquals("amigo, \"parceiro\"", row.translation)
        assertEquals("Ciao, \"amico\"\nCome stai?", row.exampleSentence)
        assertEquals("it-IT", row.language)
    }

    @Test
    fun aud40_countDueActiveByLanguage_excludesSuspendedIgnoredBuriedAndOtherLanguages() = runBlocking {
        val db = LexiCageDatabase.getInstance(app)
        db.documentoDao().insertDocumento(Documento(id = "doc_w", nome = "Widget", totalPalavras = 4, idiomaDetectado = "it-IT"))
        val now = 1_700_000_000_000L
        val today = FlashcardAdaptiveEngine.epochDay(now)
        db.lemaDao().insertLemas(
            listOf(
                Lema("l_due", "doc_w", "casa", "Substantivo", "casa", 1.0, 80, 80.0, "ESSENTIAL", 1, "La casa", "La ___", dueAt = now - 1000L, language = "it-IT"),
                Lema("l_susp", "doc_w", "pane", "Substantivo", "pão", 1.0, 80, 80.0, "ESSENTIAL", 1, "Il pane", "Il ___", dueAt = now - 1000L, language = "it-IT", isSuspended = true),
                Lema("l_ign", "doc_w", "vino", "Substantivo", "vinho", 1.0, 80, 80.0, "ESSENTIAL", 1, "Il vino", "Il ___", dueAt = now - 1000L, language = "it-IT", isIgnored = true),
                Lema("l_bur", "doc_w", "mare", "Substantivo", "mar", 1.0, 80, 80.0, "ESSENTIAL", 1, "Il mare", "Il ___", dueAt = now - 1000L, language = "it-IT", buriedUntilEpochDay = today),
                Lema("l_en", "doc_w", "book", "Noun", "livro", 1.0, 80, 80.0, "ESSENTIAL", 1, "A book", "A ___", dueAt = now - 1000L, language = "en-US")
            )
        )
        assertEquals(1, db.lemaDao().countDueActiveByLanguage("it-IT", now, today))
        assertEquals(1, db.lemaDao().countDueActiveByLanguage("en-US", now, today))
    }

    @Test
    fun aud22_dailyReviewReminderWorker_buildsPendingIntentAndHonorsQuietHours() {
        val pi = DailyReviewReminderWorker.buildLaunchPendingIntent(app)
        assertNotNull(pi)
        assertFalse(DailyReviewReminderWorker.evaluateReminderDecision(targetLanguage = null, dueCount = 3, hasPermission = true, isQuietHour = false))
        assertFalse(DailyReviewReminderWorker.evaluateReminderDecision(targetLanguage = "it-IT", dueCount = 3, hasPermission = true, isQuietHour = true))
        assertTrue(DailyReviewReminderWorker.evaluateReminderDecision(targetLanguage = "it-IT", dueCount = 2, hasPermission = true, isQuietHour = false))
    }

    @Test
    fun aud19_aud37_chatStatsAndDrawerFilterIsolateByNormalizedLanguage() = runBlocking {
        val db = LexiCageDatabase.getInstance(app)
        val vocabRepo = VocabularyRepository(app)
        val chatRepo = ChatRepository(app, db, LLMManager(), vocabRepo)
        db.conversaDao().insertConversa(Conversa(id = "c_it", titulo = "Roma", targetLanguage = "it-IT"))
        db.conversaDao().insertConversa(Conversa(id = "c_en", titulo = "London", targetLanguage = "en-US"))

        listOf(1L, 2L, 3L).forEachIndexed { idx, day ->
            db.usoPalavraDao().insertUso(UsoPalavra(lemma = "casa", mensagemId = "mit_$idx", conversaId = "c_it", diaEpoch = day, veredito = "CORRETO"))
            db.usoPalavraDao().insertUso(UsoPalavra(lemma = "house", mensagemId = "men_$idx", conversaId = "c_en", diaEpoch = day, veredito = "CORRETO"))
        }
        db.erroGramaticaDao().insertErro(ErroGramatica(conversaId = "c_it", regra = "ARTICOLO_IT", trecho = "il amic", correcao = "l'amico", explicacao = "elision"))
        db.erroGramaticaDao().insertErro(ErroGramatica(conversaId = "c_en", regra = "TENSE_EN", trecho = "he go", correcao = "he goes", explicacao = "3rd person"))

        StudyLanguageSettings.getInstance(app).setTargetLanguage("en-US")
        val learnedEn = chatRepo.palavrasAprendidasFlow.first()
        val errorsEn = chatRepo.errosRecorrentesFlow.first()
        assertEquals(listOf("house"), learnedEn)
        assertEquals(listOf("TENSE_EN"), errorsEn.map { it.regra })
        assertEquals(emptyList<String>(), chatRepo.searchConversaIds("Roma"))
        assertEquals(listOf("c_en"), chatRepo.searchConversaIds("London"))

        val legacyConv = Conversa(id = "c_legacy", titulo = "Vecchia", targetLanguage = "it")
        val filtered = filterConversasForDrawer(
            conversas = listOf(legacyConv, Conversa(id = "c_en2", titulo = "NY", targetLanguage = "en-US")),
            searchQuery = "",
            searchResultIds = null,
            filterState = DrawerFilterState(languageCode = "it-IT")
        )
        assertEquals(listOf("c_legacy"), filtered.map { it.id })
    }
}
