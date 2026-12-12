package com.example.language

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.ChatRepository
import com.example.data.TextAnalyzer
import com.example.data.UiPreferencesRepository
import com.example.data.VocabularyRepository
import com.example.data.document.DocumentContextRetriever
import com.example.data.language.LanguageDetector
import com.example.data.language.LanguagePresetRegistry
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.local.LexiCageDatabase
import com.example.model.ThemeConfig
import com.example.speech.SpeechManager
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LanguageSystemI03Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("lexicage_ui_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun resetDbSingleton() {
        runCatching {
            val field = LexiCageDatabase::class.java.getDeclaredField("INSTANCE")
            field.isAccessible = true
            (field.get(null) as? RoomDatabase)?.close()
            field.set(null, null)
        }
    }

    @Test
    fun languageDetector_distinguishesClosePairsAndSupportedLanguages() {
        val pt = LanguageDetector.detect(
            "Não podemos esquecer também que você já sabe pelo menos como são feitos os exercícios com muita calma para aprender."
        )
        assertEquals("pt", pt.isoCode)
        assertTrue("Confiança PT esperada >= 0.70, obtida ${pt.confidence}", pt.confidence >= 0.70f)
        assertFalse(pt.isLowConfidence)

        val es = LanguageDetector.detect(
            "Nosotros no podemos olvidar tampoco que los estudiantes ya saben muy bien cómo pero hay más ejercicios en la clase y mañana."
        )
        assertEquals("es", es.isoCode)
        assertTrue("Confiança ES esperada >= 0.70, obtida ${es.confidence}", es.confidence >= 0.70f)

        val it = LanguageDetector.detect(
            "Anche perché questo libro della biblioteca è molto più interessante di quello che abbiamo letto ieri con gli amici nella piazza."
        )
        assertEquals("it", it.isoCode)
        assertTrue("Confiança IT esperada >= 0.70, obtida ${it.confidence}", it.confidence >= 0.70f)

        val en = LanguageDetector.detect(
            "The quick brown fox jumps over the lazy dog while students learn how to speak with confidence in this class."
        )
        assertEquals("en", en.isoCode)
        assertTrue("Confiança EN esperada >= 0.70, obtida ${en.confidence}", en.confidence >= 0.70f)

        val fr = LanguageDetector.detect(
            "Les étudiants dans la salle travaillent avec beaucoup de patience pour apprendre cette langue très belle et sans hésitation."
        )
        assertEquals("fr", fr.isoCode)
        assertTrue("Confiança FR esperada >= 0.70, obtida ${fr.confidence}", fr.confidence >= 0.70f)

        val de = LanguageDetector.detect(
            "Die Studenten lernen heute mit viel Geduld die deutsche Sprache, weil sie bald nach Berlin reisen und dort arbeiten möchten."
        )
        assertEquals("de", de.isoCode)
        assertTrue("Confiança DE esperada >= 0.70, obtida ${de.confidence}", de.confidence >= 0.70f)

        val ja = LanguageDetector.detect(
            "私は毎日日本語を勉強しています。この本はとても面白くて役に立ちます。図書館で新しい言葉をたくさん覚えました。"
        )
        assertEquals("ja", ja.isoCode)
        assertTrue("Confiança JA esperada >= 0.70, obtida ${ja.confidence}", ja.confidence >= 0.70f)
    }

    @Test
    fun languageDetector_flagsShortTextAndMixedDocumentsWithLowConfidence() {
        val shortIt = LanguageDetector.detect("Ciao amico mio")
        assertTrue("Texto curto deve ter confiança < 0.70: ${shortIt.confidence}", shortIt.confidence < 0.70f)
        assertTrue(shortIt.isLowConfidence)

        val shortPt = LanguageDetector.detect("Não posso ir agora")
        assertTrue("Texto curto PT deve ter confiança < 0.70: ${shortPt.confidence}", shortPt.confidence < 0.70f)
        assertTrue(shortPt.isLowConfidence)

        val mixed = LanguageDetector.detect(
            "The quick student reads with confidence in this class and they also remember everything. " +
                "Anche questo libro della biblioteca è molto interessante perché abbiamo letto sempre con gli amici."
        )
        assertNotNull("Documento misto deve reportar secondaryCode", mixed.secondaryCode)
        assertTrue("Documento misto deve ter isLowConfidence=true", mixed.isLowConfidence)

        val empty = LanguageDetector.detect("   ")
        assertEquals("und", empty.isoCode)
        assertTrue(empty.isLowConfidence)
    }

    @Test
    fun textAnalyzer_appliesLanguageStopwordsAndProtectsNonItalianFromItalianHeuristics() {
        // Elisão italiana e dicionário morfológico só devem rodar para "it"
        assertEquals("d'água", TextAnalyzer.resolveLemma("d'água", "pt"))
        assertEquals("vado", TextAnalyzer.resolveLemma("vado", "en"))
        assertEquals("uomo", TextAnalyzer.resolveLemma("dell'uomo", "it"))
        assertEquals("andare", TextAnalyzer.resolveLemma("vado", "it"))

        // "care" em inglês não pode ser classificado como "Verbo" italiano (-are)
        assertEquals("Lema", TextAnalyzer.guessPos("care", "en"))
        assertEquals("Verbo", TextAnalyzer.guessPos("parlare", "it"))

        val ptResult = TextAnalyzer.analyzeText(
            rawText = "Não podemos continuar com isso porque vocês aprendem programação moderna rapidamente.",
            language = "pt"
        )
        val lemmas = ptResult.candidates.map { it.lemma }.toSet()
        assertFalse("Stopword 'não' deve ser removida em PT", "não" in lemmas)
        assertFalse("Stopword 'porque' deve ser removida em PT", "porque" in lemmas)
        assertTrue("Substantivo 'programação' deve ser mantido", "programação" in lemmas)
        assertTrue("Tradução PT não deve consultar dicionário italiano", ptResult.candidates.all { it.translation.isEmpty() })
    }

    @Test
    fun ingestionDetectsLanguageOnceAndPropagatesToSessionWithoutMutatingOnTranslationRequest() = runBlocking {
        resetDbSingleton()
        val db = LexiCageDatabase.getInstance(context)
        val vocab = VocabularyRepository(context)

        val englishText = """
            The solar system consists of the Sun and the objects that orbit around it during centuries.
            Astronomers discovered that planets move along elliptical paths through space and observe their moons with telescopes.
        """.trimIndent()

        // language = null -> aciona LanguageDetector uma única vez na ingestão
        val docId = vocab.processAndSaveTextSuspend("Astronomy.txt", englishText, language = null)
        assertNotNull(docId)
        val doc = db.documentoDao().getDocumentoById(docId!!)!!
        assertEquals("en-US", doc.idiomaDetectado)
        assertTrue(doc.idiomaConfianca >= 0.70f)

        val captured = CopyOnWriteArrayList<String>()
        val tutorJson = JSONObject()
            .put("reply", "The Sun is at the center of our solar system. ('solar system' significa 'sistema solar' em português.)")
            .put("reply_translation", "O Sol está no centro do nosso sistema solar.")
            .put("needs_correction", false)
            .put("corrected_text", "")
            .put("new_words", JSONArray())
            .put("verdicts", JSONArray())
            .put("grammar_tip", JSONObject.NULL)
            .put("suggested_vocabulary", JSONArray())
            .put("summary", "Solar system study")
            .toString()

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            captured.add(exchange.requestBody.readBytes().toString(Charsets.UTF_8))
            val resp = JSONObject().put(
                "choices",
                JSONArray().put(JSONObject().put("message", JSONObject().put("content", tutorJson)))
            ).toString().toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, resp.size.toLong())
            exchange.responseBody.use { it.write(resp) }
        }
        server.start()
        try {
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "test-key",
                customPrimaryModel = "mock-model",
                customFallbackModels = emptyList(),
                twoPhaseStreamingEnabled = false,
                ollamaEnabled = false
            )
            val repo = ChatRepository(context, db, LLMManager(context), vocab)
            delay(400)
            val sessionId = repo.openOrCreateDocumentSession(docId)
            repo.setActiveConversaId(sessionId)

            assertEquals("en-US", db.conversaDao().getConversaById(sessionId)?.targetLanguage)
            assertEquals("en-US", repo.activeSessionTargetLanguage.first())

            // Pedido pontual de tradução para português NÃO pode mudar targetLanguage da sessão
            repo.enviarMensagemEstudante(
                texto = "O que significa 'solar system' em português? Traduza por favor.",
                config = cfg,
                onStreamingChunk = null,
                onAiReplyReady = {}
            )

            assertEquals("en-US", db.conversaDao().getConversaById(sessionId)?.targetLanguage)
            val payload = captured.last()
            assertTrue("Prompt deve manter predefinição EN (en-US)", payload.contains("inglês (en-US)"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun longDocumentCapsTextoOriginalAndListQueryExcludesTextoOriginal() = runBlocking {
        resetDbSingleton()
        val db = LexiCageDatabase.getInstance(context)
        val vocab = VocabularyRepository(context)

        val shortText = "Questo testo breve parla di una biblioteca silenziosa con libri antichi."
        val longText = "Questo paragrafo racconta storie antiche nella grande biblioteca siciliana con astrolabi e stelle. "
            .repeat(140) // ~13.700 chars (> FULL_TEXT_STORE_LIMIT_CHARS = 12.000)

        val shortId = vocab.processAndSaveTextSuspend("Curto.txt", shortText, language = "it")!!
        val longId = vocab.processAndSaveTextSuspend("Longo.txt", longText, language = "it")!!

        val shortDocFull = db.documentoDao().getDocumentoById(shortId)!!
        val longDocFull = db.documentoDao().getDocumentoById(longId)!!

        assertNotNull("Documento curto deve persistir textoOriginal", shortDocFull.textoOriginal)
        assertNull("Documento longo não deve persistir textoOriginal gigante", longDocFull.textoOriginal)
        assertTrue(longDocFull.totalChunks > 5)

        val listed = db.documentoDao().getAllDocumentos().first()
        assertTrue("Listagem não deve arrastar textoOriginal em memória", listed.all { it.textoOriginal == null })

        // Documento longo sem textoOriginal mas com chunks continua recuperando via FTS4 (não é legado)
        val retrieved = DocumentContextRetriever.retrieve(longDocFull, "astrolabi", db.documentoChunkDao())
        assertFalse(retrieved.isLegacyWithoutText)
        assertTrue(retrieved.selectedChunks.isNotEmpty())
    }

    @Test
    fun speechManager_setActiveLocaleHandlesUnsupportedOrInvalidLocaleSafely() {
        val manager = SpeechManager(context)
        try {
            manager.onInit(TextToSpeech.SUCCESS)

            manager.setActiveLocale("en-US")
            assertEquals("en-US", manager.activeLocale.value)

            manager.setActiveLocale("ja-JP")
            assertEquals("ja-JP", manager.activeLocale.value)

            val supported = manager.setActiveLocale("xx-INVALID-LOCALE")
            assertFalse("Locale inválido deve retornar false e ativar fallback", supported)
            assertTrue(manager.isLocaleFallbackActive.value)

            // Valida tratamento explícito de LANG_MISSING_DATA e LANG_NOT_SUPPORTED sem crash
            assertFalse(manager.handleLanguageAvailability(null, TextToSpeech.LANG_MISSING_DATA))
            assertTrue(manager.isLocaleFallbackActive.value)
            assertFalse(manager.handleLanguageAvailability(null, TextToSpeech.LANG_NOT_SUPPORTED))
            assertTrue(manager.isLocaleFallbackActive.value)
            assertTrue(manager.handleLanguageAvailability(null, TextToSpeech.LANG_COUNTRY_AVAILABLE))
            assertFalse(manager.isLocaleFallbackActive.value)

            manager.setActiveLocale("")
            assertEquals("", manager.activeLocale.value)

            assertEquals("en-US", LanguagePresetRegistry.forCode("en").bcp47Locale)
            assertEquals("pt-PT", LanguagePresetRegistry.forCode("pt").bcp47Locale)
        } finally {
            manager.destroy()
        }
    }

    @Test
    fun uiPreferencesRepository_persistsFixedPtBrAppLanguageAndThemeIndependentlyFromSessionTargetLanguage() {
        val parchmentTheme = ThemeConfig.fromJson(ThemeConfig.PARCHMENT_AMBER_LIGHT_JSON)
        UiPreferencesRepository.saveLanguage(context, AppLanguage.PT)
        UiPreferencesRepository.saveTheme(context, parchmentTheme)

        assertEquals(AppLanguage.PT, UiPreferencesRepository.loadLanguage(context))
        assertEquals(parchmentTheme.themeName, UiPreferencesRepository.loadTheme(context).themeName)
    }
}

