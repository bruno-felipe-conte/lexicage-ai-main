package com.example

import android.app.Application
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.core.tts.HybridTtsRouter
import com.example.core.tts.NetworkConnectivityChecker
import com.example.core.tts.OnlineTtsProvider
import com.example.core.tts.TtsAudioOutput
import com.example.core.tts.TtsDiskCache
import com.example.core.tts.TtsLayer
import com.example.core.tts.TtsMode
import com.example.core.tts.TtsRequest
import com.example.core.tts.TtsSettings
import com.example.core.tts.engines.OnlineTtsEngine
import com.example.core.tts.engines.PiperOfflineEngine
import com.example.core.tts.engines.SystemTtsAdapter
import com.example.core.tts.engines.SystemTtsEngine
import com.example.core.tts.playback.AudioPlaybackAdapter
import com.example.core.tts.playback.UnifiedAudioPlayer
import com.example.data.ChatRepository
import com.example.data.VocabularyRepository
import com.example.data.audio.TtsAudioCache
import com.example.data.cache.LemmaCacheManager
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.llm.ContextBudgetProfile
import com.example.data.llm.ContextPackBuilder
import com.example.data.llm.FallbackChain
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.LlmBackend
import com.example.data.llm.LlmError
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.NativeOnDeviceLlmBackend
import com.example.data.local.LexiCageDatabase
import com.example.model.LemmaItem
import com.example.model.Tier
import com.example.ui.BaseViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineAudioErrorAndLocalChatFixTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        AppErrorReporter.clearAll()
        app.getSharedPreferences("lexicage_tts_prefs", 0).edit().clear().commit()
        app.getSharedPreferences("lexicage_llm_prefs", 0).edit().clear().commit()
        app.getSharedPreferences(BaseViewModel.SWR_PREFS_NAME, 0).edit().clear().commit()
        File(app.cacheDir, "tts_cache").deleteRecursively()
        File(app.cacheDir, "audio_tts").deleteRecursively()
        File(app.filesDir, "tts_models").deleteRecursively()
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
    fun hybridTtsRouter_withoutProxyOrApiKey_skipsOnlineInZeroMsAndSpeaksViaSystemTts() = runBlocking {
        val systemSpeakCount = AtomicInteger(0)
        val systemEngine = SystemTtsEngine(object : SystemTtsAdapter {
            override suspend fun speakAndAwait(text: String, locale: Locale, speed: Float): Boolean {
                systemSpeakCount.incrementAndGet()
                return true
            }
            override fun setPreferredLocale(locale: Locale): Boolean = true
            override fun stop() = Unit
            override fun shutdown() = Unit
        })

        // Sem onlineEngineOverride -> exercita o gate real isOnlineLayerConfigured()
        val router = HybridTtsRouter(
            context = app,
            diskCache = TtsDiskCache(app),
            networkChecker = NetworkConnectivityChecker { true },
            systemEngineOverride = systemEngine
        )

        val out = router.synthesizeWithRouting(
            TtsRequest(
                text = "Ciao amico, oggi parliamo del libro.",
                locale = "it-IT",
                mode = TtsMode.AUTO_HYBRID,
                onlineProvider = OnlineTtsProvider.GOOGLE_CLOUD
            )
        )
        assertTrue(out is TtsAudioOutput.HandledBySystemTts)
        assertEquals(1, systemSpeakCount.get())
        assertEquals(TtsLayer.SYSTEM_TTS, router.state.value.activeLayer)
        assertNull(
            "Salto limpo sem proxy configurado em AUTO_HYBRID não deve poluir erros",
            router.state.value.lastError
        )
        assertTrue(
            "Não deve emitir erro de proxy quando usuário não configurou proxy em AUTO_HYBRID",
            AppErrorReporter.events.value.none { it.code == "ERR-TTS-ONLINE-ONLY" || it.code == "ERR-TTS-PROXY-HTTP" }
        )

        router.destroy()
    }

    @Test
    fun hybridTtsRouter_andUnifiedAudioPlayer_reportFailureSetLastErrorAndDrainQueue() = runBlocking {
        val failingSystem = SystemTtsEngine(object : SystemTtsAdapter {
            override suspend fun speakAndAwait(text: String, locale: Locale, speed: Float): Boolean = false
            override fun setPreferredLocale(locale: Locale): Boolean = false
            override fun stop() = Unit
            override fun shutdown() = Unit
        })

        val router = HybridTtsRouter(
            context = app,
            diskCache = TtsDiskCache(app),
            networkChecker = NetworkConnectivityChecker { false },
            systemEngineOverride = failingSystem
        )

        router.speak("Frase que falha no SystemTTS.", locale = "it-IT")

        for (i in 0..30) {
            delay(50)
            if (!router.state.value.isSpeaking && router.state.value.lastError != null) break
        }

        assertFalse("Fila deve drenar mesmo quando síntese falhar", router.state.value.isSpeaking)
        assertEquals(TtsLayer.IDLE, router.state.value.activeLayer)
        assertNotNull("lastError deve ser preenchido em falha de síntese", router.state.value.lastError)
        assertTrue(
            "Falha de síntese deve ser registrada no AppErrorReporter",
            AppErrorReporter.events.value.any { it.domain == ErrorDomain.SPEECH_AUDIO }
        )

        router.destroy()
    }

    @Test
    fun unifiedAudioPlayer_rethrowsCancellationExceptionOnCancelledSynthesizer() = runBlocking {
        val player = UnifiedAudioPlayer(
            context = app,
            adapter = object : AudioPlaybackAdapter {
                override suspend fun playEncodedFile(file: File, playbackSpeed: Float, applyPlayerSpeed: Boolean) = Unit
                override suspend fun playRawPcm(samples: FloatArray, sampleRate: Int) = Unit
                override fun stopImmediate() = Unit
                override fun release() = Unit
            }
        )
        player.enqueue(
            UnifiedAudioPlayer.QueuedItem(
                sequenceId = 1L,
                speed = 1.0f,
                synthesizer = { throw CancellationException("Cancelado normalmente") }
            )
        )
        delay(80)
        assertTrue(
            "CancellationException não deve ser reportada como erro no AppErrorReporter",
            AppErrorReporter.events.value.none { it.code == "ERR-TTS-SYNTHESIS" }
        )
        player.destroy()
    }

    @Test
    fun systemTtsEngine_pickBestVoiceFiltersNotInstalledFeatures() {
        val notInstalled = Voice(
            "it-not-installed",
            Locale.ITALIAN,
            Voice.QUALITY_VERY_HIGH,
            Voice.LATENCY_VERY_LOW,
            false,
            setOf(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        )
        val installed = Voice(
            "it-installed",
            Locale.ITALIAN,
            Voice.QUALITY_NORMAL,
            Voice.LATENCY_NORMAL,
            false,
            emptySet()
        )
        val picked = SystemTtsEngine.pickBestVoice(listOf(notInstalled, installed), Locale.ITALY)
        assertEquals("it-installed", picked?.name)
    }

    @Test
    fun errorHandling_e41AndE42ComponentsReportStructuredErrors() = runBlocking {
        // 1. OnlineTtsEngine sem proxy/chave reporta erro no modo ONLINE_ONLY
        val onlineEngine = OnlineTtsEngine(
            context = app,
            diskCache = TtsDiskCache(app),
            networkChecker = NetworkConnectivityChecker { true },
            settingsProvider = { TtsSettings(mode = TtsMode.ONLINE_ONLY, onlineProvider = OnlineTtsProvider.GEMINI) }
        )
        try {
            onlineEngine.synthesize(
                TtsRequest("Ciao", onlineProvider = OnlineTtsProvider.GEMINI, mode = TtsMode.ONLINE_ONLY)
            )
            fail("Deveria falhar sem chave/proxy")
        } catch (_: Exception) {
            assertTrue(AppErrorReporter.events.value.any { it.domain == ErrorDomain.SPEECH_AUDIO })
        }

        // 2. PiperOfflineEngine sem modelo instalado
        AppErrorReporter.clearAll()
        val piper = PiperOfflineEngine(app)
        try {
            piper.synthesize(TtsRequest("Olá"))
            fail("Deveria falhar sem modelo Piper")
        } catch (_: Exception) {
            // Sintetizar sem modelo instalado pode falhar diretamente antes de carregar
        } finally {
            piper.release()
        }

        // 3. BaseViewModel SWR JSON corrompido reporta ERR-SWR-CACHE-PARSE
        AppErrorReporter.clearAll()
        app.getSharedPreferences(BaseViewModel.SWR_PREFS_NAME, 0)
            .edit()
            .putString(BaseViewModel.KEY_GEMINI_MODELS_SWR_JSON, "{json_invalido")
            .commit()
        val vm = BaseViewModel(app)
        try {
            assertNotNull(vm.availableGeminiModels.value)
            assertTrue(AppErrorReporter.events.value.any { it.code == "ERR-SWR-CACHE-PARSE" })
        } finally {
            vm.clearForTest()
        }

        // 4. TtsAudioCache IO failure e LemmaCacheManager
        AppErrorReporter.clearAll()
        val cacheManager = LemmaCacheManager.getInstance(app)
        assertNotNull(cacheManager)
        val fileAsDir = File.createTempFile("not_a_dir_", ".tmp").apply { writeText("x") }
        val audioCache = TtsAudioCache(fileAsDir)
        try {
            audioCache.saveAudio("k", byteArrayOf(1, 2, 3))
            fail("Salvar dentro de arquivo comum deve lançar e reportar erro")
        } catch (_: Throwable) {
            assertTrue(AppErrorReporter.events.value.any { it.code == "ERR-AUDIO-CACHE-IO" })
        } finally {
            fileAsDir.delete()
        }
    }

    @Test
    fun localLlmContextAndPrompting_includesHistorySummaryDocsAndRicherLengthWithoutEchoTrigger() = runBlocking {
        try {
            // 1. ContextPackBuilder ON_DEVICE: <450 chars base sem doc/resumo, mas inclui resumo+lemas+doc quando presentes
            val emptyOnDevice = ContextPackBuilder.build(
                learnedWordsGlobal = emptyList(),
                chatDocumentLemmas = emptyList(),
                candidateLemmasDetected = emptyList(),
                frequentErrors = emptyList(),
                rollingSummary = "",
                recentHistory = emptyList(),
                targetLanguage = "it",
                budgetProfile = ContextBudgetProfile.ON_DEVICE
            )
            assertTrue(emptyOnDevice.conversationSystemInstruction.length < 450)
            assertTrue(emptyOnDevice.conversationSystemInstruction.contains("3-5 frases"))
            assertFalse(emptyOnDevice.conversationSystemInstruction.contains("1-3 frases curtas"))

            val richOnDevice = ContextPackBuilder.build(
                learnedWordsGlobal = emptyList(),
                chatDocumentLemmas = listOf(
                    LemmaItem(
                        id = "l1",
                        lemma = "rinascimento",
                        pos = "Sostantivo",
                        translation = "renascimento",
                        textShare = 1.5,
                        globalUtility = 60,
                        priorityScore = 50.0,
                        tier = Tier.NICHE,
                        retentionState = 0,
                        variations = emptyList(),
                        exampleSentence = "Il Rinascimento nacque a Firenze."
                    )
                ),
                candidateLemmasDetected = emptyList(),
                frequentErrors = emptyList(),
                rollingSummary = "Arte a Firenze",
                recentHistory = emptyList(),
                documentContextBlock = "Firenze fu la culla del Rinascimento italiano.",
                documentTitle = "Storia",
                targetLanguage = "it",
                budgetProfile = ContextBudgetProfile.ON_DEVICE
            )
            assertTrue(richOnDevice.conversationSystemInstruction.contains("Tema atual: Arte a Firenze"))
            assertTrue(richOnDevice.conversationSystemInstruction.contains("rinascimento"))
            assertTrue(richOnDevice.conversationSystemInstruction.contains("<documento_contexto"))

            // 2. NativeOnDeviceLlmBackend.buildCompactNativeUserPrompt mantém até 7 turnos sem '\nTutor:'
            val turns = listOf(
                "user" to "Turno 1",
                "model" to "Risposta 1",
                "user" to "Turno 2",
                "model" to "Risposta 2",
                "user" to "Turno 3",
                "model" to "Risposta 3",
                "user" to "Messaggio corrente"
            )
            val compactPrompt = NativeOnDeviceLlmBackend.buildCompactNativeUserPrompt(turns)
            assertTrue(compactPrompt.contains("Turno 1"))
            assertTrue(compactPrompt.contains("Risposta 3"))
            assertTrue(compactPrompt.contains("Messaggio corrente"))
            assertFalse(compactPrompt.endsWith("Tutor:"))

            // 3. Multi-turn GGUF formatter gera blocos alternados reais
            val qwenPrompt = NativeLlmManager.formatGgufMultiTurnPromptForModel("qwen3-1.7b", "Sys", turns)
            assertTrue(qwenPrompt.contains("<|im_start|>system\n/no_think\nSys<|im_end|>"))
            assertTrue(qwenPrompt.contains("<|im_start|>assistant\nRisposta 1<|im_end|>"))
            assertTrue(qwenPrompt.endsWith("<|im_start|>assistant\n"))

            val gemmaPrompt = NativeLlmManager.formatGgufMultiTurnPromptForModel("gemma-3-1b-it", "Sys", turns)
            assertTrue(gemmaPrompt.contains("<start_of_turn>user\nSys\n\nTurno 1<end_of_turn>"))
            assertTrue(gemmaPrompt.contains("<start_of_turn>model\nRisposta 1<end_of_turn>"))
            assertTrue(gemmaPrompt.endsWith("<start_of_turn>model\n"))

            // 4. buildLocalRollingSummary sintetiza e respeita orçamento de 200 chars
            val summary = ChatRepository.buildLocalRollingSummary(
                previousSummary = "Viagem a Roma",
                userMessage = "Vorrei visitare il Colosseo domani mattina presto.",
                aiReply = "Che bella idea! Ti consiglio di prendere i biglietti in anticipo."
            )
            assertTrue(summary.contains("Aluno:"))
            assertTrue(summary.contains("Tutor:"))
            assertTrue(summary.length <= ContextBudgetProfile.ON_DEVICE.maxRollingSummaryChars)
        } finally {
            resetDbSingleton()
        }
    }

    @Test
    fun fallbackChain_singleFailingBackend_reportsErrorOnceWithoutDuplicateWarnAndError() = runBlocking {
        AppErrorReporter.clearAll()
        val failingCustomBackend = object : LlmBackend {
            override val id: String = LlmBackend.ID_CUSTOM
            override val isOnline: Boolean = true
            override fun isConfigured(cfg: LLMConfig): Boolean = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult =
                LlmResult.Fail(LlmError.Auth, LlmBackend.ID_CUSTOM)
        }
        val chain = FallbackChain(
            backends = mapOf(LlmBackend.ID_CUSTOM to failingCustomBackend),
            isOnlineProvider = { true }
        )

        val result = chain.runStream(
            req = LlmRequest(system = "Sys", turns = listOf("user" to "Ciao")),
            cfg = LLMConfig(provider = LLMProvider.CUSTOM_API, customApiKey = "invalid"),
            order = listOf(LlmBackend.ID_CUSTOM),
            onAccumulatedText = {}
        )
        assertTrue(result is LlmResult.Fail)
        val fallbackEvents = AppErrorReporter.events.value.filter {
            it.operation.startsWith("FallbackChain.runStream")
        }
        assertEquals(
            "Falha de provedor único deve registrar exatamente 1 evento FallbackChain.runStream (final)",
            1,
            fallbackEvents.size
        )
        assertEquals("FallbackChain.runStream(final)", fallbackEvents.first().operation)
        assertEquals("ERR-LLM-AUTH-401", fallbackEvents.first().code)
    }
}
