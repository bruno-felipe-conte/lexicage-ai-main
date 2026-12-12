package com.example

import android.app.Application
import android.content.ComponentName
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import com.example.core.language.StudyLanguageSettings
import com.example.core.tts.HybridTtsRouter
import com.example.core.tts.NetworkConnectivityChecker
import com.example.core.tts.TtsAudioOutput
import com.example.core.tts.TtsDiskCache
import com.example.core.tts.TtsLayer
import com.example.core.tts.TtsRequest
import com.example.core.tts.engines.SystemTtsAdapter
import com.example.core.tts.engines.SystemTtsEngine
import com.example.core.tts.engines.TtsEngine
import com.example.core.tts.playback.AudioPlaybackAdapter
import com.example.data.ChatRepository
import com.example.data.VocabularyRepository
import com.example.data.backup.LocalBackupManager
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.llm.LLMManager
import com.example.data.local.Conversa
import com.example.data.local.Documento
import com.example.data.local.Flashcard
import com.example.data.local.Lema
import com.example.data.local.LexiCageDatabase
import com.example.data.local.MensagemEntity
import com.example.data.local.Variacao
import com.example.ui.BaseViewModel
import com.example.widget.LexiDueCardsWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class E56CriticalP0FixesTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        AppErrorReporter.clearAll()
    }

    @Test
    fun aud01_selectActiveStudyLanguage_preservesPreviousItalianConversationLanguage() = runBlocking {
        val db = LexiCageDatabase.getInstance(app)
        val vm = BaseViewModel(app)
        try {
            vm.setTargetLanguage("it-IT")
            shadowOf(android.os.Looper.getMainLooper()).idle()
            delay(150)
            shadowOf(android.os.Looper.getMainLooper()).idle()

            val convItId = vm.chatRepository.criarNovaConversa("Chat Italiano", targetLanguage = "it-IT")
            vm.chatRepository.setActiveConversaId(convItId)
            shadowOf(android.os.Looper.getMainLooper()).idle()

            vm.selectActiveStudyLanguage("ja-JP")
            shadowOf(android.os.Looper.getMainLooper()).idle()
            delay(250)
            shadowOf(android.os.Looper.getMainLooper()).idle()

            val convItAfter = db.conversaDao().getConversaById(convItId)!!
            assertEquals("it-IT", convItAfter.targetLanguage)
            assertEquals("ja-JP", StudyLanguageSettings.getInstance(app).getTargetLanguageSync())
        } finally {
            vm.clearForTest()
            withContext(Dispatchers.IO) {
                db.clearAllTables()
                StudyLanguageSettings.getInstance(app).setTargetLanguage(null)
            }
            shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun aud06_returnToFlashcardAndStartDailySession_populateOverrides() = runBlocking {
        val db = LexiCageDatabase.getInstance(app)
        val vm = BaseViewModel(app)
        try {
            vm.dailySessionRepository.resetForTest()
            vm.setTargetLanguage("it-IT")
            shadowOf(android.os.Looper.getMainLooper()).idle()
            delay(150)
            shadowOf(android.os.Looper.getMainLooper()).idle()

            val now = System.currentTimeMillis()
            db.documentoDao().insertDocumento(
                Documento(id = "doc_aud06", nome = "Doc", totalPalavras = 1, criadoEm = now, idiomaDetectado = "it-IT")
            )
            db.lemaDao().insertLema(
                Lema(
                    id = "card_target_42",
                    documentoId = "doc_aud06",
                    lema = "andare",
                    classeGramatical = "Verbo",
                    traducao = "ir",
                    textShare = 1.0,
                    globalUtility = 90,
                    priorityScore = 90.0,
                    tier = "ESSENTIAL",
                    retentionState = 1,
                    fraseExemplo = "Vado via.",
                    fraseLacuna = "",
                    dueAt = now - 5_000L,
                    language = "it-IT"
                )
            )
            for (i in 0..30) {
                if (vm.lemmas.value.any { it.id == "card_target_42" }) break
                delay(30)
                shadowOf(android.os.Looper.getMainLooper()).idle()
            }

            vm.returnToFlashcard("card_target_42")
            assertEquals("card_target_42", vm.fsrsInitialCardIdOverride.value)

            vm.consumeFsrsOverrides()
            assertEquals(null, vm.fsrsInitialCardIdOverride.value)

            vm.startOrResumeDailySession()
            assertEquals("Revisão Devida", vm.fsrsInitialFilterOverride.value)
        } finally {
            vm.dailySessionRepository.resetForTest()
            vm.clearForTest()
            withContext(Dispatchers.IO) {
                db.clearAllTables()
                StudyLanguageSettings.getInstance(app).setTargetLanguage(null)
            }
            shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun aud08_systemTtsDeferredUntilPhrase1FinishesPlaying() = runBlocking {
        val phrase1File = File(app.cacheDir, "e56_phrase1.mp3").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val phrase1Finished = AtomicBoolean(false)
        val systemSpokenWhilePhrase1Active = AtomicBoolean(false)
        val systemSpokenCount = AtomicBoolean(false)

        val fakeOnline = object : TtsEngine {
            override val layer: TtsLayer = TtsLayer.ONLINE
            override suspend fun synthesize(request: TtsRequest): TtsAudioOutput {
                return if (request.text.contains("primeira")) {
                    TtsAudioOutput.EncodedFile(
                        file = phrase1File,
                        mimeType = "audio/mpeg",
                        applyPlayerSpeed = false,
                        providerTag = "online_test"
                    )
                } else {
                    throw IllegalStateException("offline on second sentence")
                }
            }
            override fun stop() = Unit
            override fun release() = Unit
        }

        val fakeSystem = SystemTtsEngine(object : SystemTtsAdapter {
            override suspend fun speakAndAwait(text: String, locale: Locale, speed: Float): Boolean {
                if (!phrase1Finished.get()) {
                    systemSpokenWhilePhrase1Active.set(true)
                }
                systemSpokenCount.set(true)
                return true
            }
            override fun setPreferredLocale(locale: Locale): Boolean = true
            override fun stop() = Unit
            override fun shutdown() = Unit
        })

        val fakeAdapter = object : AudioPlaybackAdapter {
            override suspend fun playEncodedFile(file: File, playbackSpeed: Float, applyPlayerSpeed: Boolean) {
                withContext(Dispatchers.IO) {
                    delay(220)
                }
                phrase1Finished.set(true)
            }
            override suspend fun playRawPcm(samples: FloatArray, sampleRate: Int) = Unit
            override fun stopImmediate() = Unit
            override fun release() = Unit
        }

        val router = HybridTtsRouter(
            context = app,
            diskCache = TtsDiskCache(app),
            networkChecker = NetworkConnectivityChecker { true },
            onlineEngineOverride = fakeOnline,
            systemEngineOverride = fakeSystem,
            playbackAdapterOverride = fakeAdapter
        )
        try {
            // Cada frase >= 25 chars para cruzar o limite de SentenceStreamBuffer
            router.appendStreamToken("Esta é a primeira frase longa transmitida online. ", locale = "pt-BR")
            router.appendStreamToken("Esta é a segunda frase longa para o sistema. ", locale = "pt-BR")
            router.flushStream(locale = "pt-BR")

            for (i in 0..60) {
                shadowOf(android.os.Looper.getMainLooper()).idleFor(40, java.util.concurrent.TimeUnit.MILLISECONDS)
                delay(40)
                if (systemSpokenCount.get() && !router.state.value.isSpeaking) break
            }

            assertTrue("SystemTtsEngine deveria falar a segunda frase", systemSpokenCount.get())
            assertFalse(
                "SystemTtsEngine NUNCA pode falar enquanto frase anterior ainda está tocando no prefetch",
                systemSpokenWhilePhrase1Active.get()
            )
        } finally {
            router.destroy()
            phrase1File.delete()
        }
    }

    @Test
    fun aud13_localBackupMergePreservesVariacaoAndFlashcardChildren() = runBlocking {
        val db = LexiCageDatabase.getInstance(app)
        try {
            val now = System.currentTimeMillis()
            db.documentoDao().insertDocumento(
                Documento(id = "doc_bkp", nome = "Italiano", totalPalavras = 10, criadoEm = now, idiomaDetectado = "it-IT")
            )
            db.lemaDao().insertLema(
                Lema(
                    id = "lem_merge_1",
                    documentoId = "doc_bkp",
                    lema = "parlare",
                    classeGramatical = "Verbo",
                    traducao = "",
                    textShare = 1.0,
                    globalUtility = 90,
                    priorityScore = 90.0,
                    tier = "ESSENTIAL",
                    retentionState = 2,
                    fraseExemplo = "",
                    fraseLacuna = "",
                    language = "it-IT",
                    isFavorite = false
                )
            )
            db.variacaoDao().insertVariacoes(
                listOf(Variacao(id = "var_parlare_1", lemaId = "lem_merge_1", forma = "parlo", contagem = 2))
            )
            db.flashcardDao().insertOrUpdate(
                Flashcard(
                    id = "fc_parlare_1",
                    lemmaId = "lem_merge_1",
                    frontText = "parlare",
                    backText = "falar",
                    exampleSentence = "Parlo italiano.",
                    clozeSentence = "[...] italiano."
                )
            )

            val backupJson = """
                {
                  "backupFormat": "lexicage_local_backup_v1",
                  "targetLanguage": "it-IT",
                  "documentos": [],
                  "lemas": [
                    {
                      "id": "lem_merge_1",
                      "documentoId": "doc_bkp",
                      "lema": "parlare",
                      "language": "it-IT",
                      "traducao": "falar",
                      "fraseExemplo": "Parlo bene.",
                      "isFavorite": true
                    }
                  ],
                  "conversas": [],
                  "mensagens": [],
                  "reviewLogs": []
                }
            """.trimIndent()

            val report = LocalBackupManager(app, db).importBackupJsonMerge(backupJson).getOrThrow()
            assertEquals(1, report.updated)

            val updatedLema = db.lemaDao().getLemaById("lem_merge_1")!!
            assertEquals("falar", updatedLema.traducao)
            assertTrue(updatedLema.isFavorite)
            assertEquals(1, db.variacaoDao().getVariacoesByLemaId("lem_merge_1").size)
            assertNotNull(db.flashcardDao().getByLemmaId("lem_merge_1"))
        } finally {
            withContext(Dispatchers.IO) {
                db.clearAllTables()
                StudyLanguageSettings.getInstance(app).setTargetLanguage(null)
            }
        }
    }

    @Test
    fun aud14_deleteConversaCleansFts4IndexWithoutCorruption() = runBlocking {
        val db = LexiCageDatabase.getInstance(app)
        val vocabRepo = VocabularyRepository(app)
        val chatRepo = ChatRepository(app, db, LLMManager(), vocabRepo)
        try {
            StudyLanguageSettings.getInstance(app).setTargetLanguage("it-IT")
            db.conversaDao().insertConversa(Conversa(id = "conv_fts_del", titulo = "Teste FTS", targetLanguage = "it-IT"))
            db.mensagemDao().insertMensagem(
                MensagemEntity(
                    id = "msg_fts_del_1",
                    conversaId = "conv_fts_del",
                    autor = "AI",
                    texto = "zanzariera extraordinária na conversa"
                )
            )

            assertEquals(listOf("conv_fts_del"), chatRepo.searchConversaIds("zanzariera"))

            chatRepo.excluirConversa("conv_fts_del")
            assertTrue(chatRepo.searchConversaIds("zanzariera").isEmpty())

            db.conversaDao().insertConversa(Conversa(id = "conv_fts_new", titulo = "Nova", targetLanguage = "it-IT"))
            db.mensagemDao().insertMensagem(
                MensagemEntity(
                    id = "msg_fts_new_1",
                    conversaId = "conv_fts_new",
                    autor = "AI",
                    texto = "zanzariera limpa novamente"
                )
            )
            assertEquals(listOf("conv_fts_new"), chatRepo.searchConversaIds("zanzariera"))
        } finally {
            withContext(Dispatchers.IO) {
                db.clearAllTables()
                StudyLanguageSettings.getInstance(app).setTargetLanguage(null)
            }
        }
    }

    @Test
    fun aud15_aud17_manifestWidgetExportedAndAllowBackupDisabled() {
        val pm = app.packageManager
        val widgetInfo = pm.getReceiverInfo(ComponentName(app, LexiDueCardsWidgetProvider::class.java), 0)
        assertTrue("Widget precisa estar exported=true", widgetInfo.exported)
        assertEquals(0, app.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }
}
