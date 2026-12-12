package com.example

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.data.cache.CachedLemmaItem
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.NativeLlmModelSpec
import com.example.data.llm.NativeModelInstallState
import com.example.speech.SpeechManager
import com.example.speech.VoiceConversationManager
import com.example.speech.VoiceToTextLemmaService
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LlmAndSpeechPipelineTest {

    private lateinit var context: Context
    private var server: HttpServer? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        com.example.data.cache.LemmaCacheDatabase.resetForTesting(context)
        com.example.data.cache.LemmaCacheManager.resetForTesting()
        LLMManager.bindContext(context)
    }

    @After
    fun tearDown() {
        server?.stop(0)
        server = null
        com.example.data.cache.LemmaCacheDatabase.resetForTesting(null)
        com.example.data.cache.LemmaCacheManager.resetForTesting()
    }

    private fun startMockHttpServer(handler: (String, String) -> Pair<Int, String>): String {
        server?.stop(0)
        val httpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        httpServer.createContext("/") { exchange ->
            try {
                val lengthStr = exchange.requestHeaders.getFirst("Content-Length")
                val length = lengthStr?.toIntOrNull() ?: 0
                if (length > 0) {
                    val bodyBytes = ByteArray(length)
                    var readTotal = 0
                    while (readTotal < length) {
                        val r = exchange.requestBody.read(bodyBytes, readTotal, length - readTotal)
                        if (r == -1) break
                        readTotal += r
                    }
                }
                val path = exchange.requestURI.path
                val (code, responseText) = handler(path, "")
                val bytes = responseText.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.set("Content-Type", "application/json; charset=utf-8")
                exchange.responseHeaders.set("Connection", "close")
                exchange.sendResponseHeaders(code, bytes.size.toLong())
                exchange.responseBody.write(bytes)
                exchange.responseBody.flush()
            } catch (_: Exception) {
            } finally {
                exchange.close()
            }
        }
        httpServer.executor = java.util.concurrent.Executors.newCachedThreadPool()
        httpServer.start()
        server = httpServer
        return "http://127.0.0.1:${httpServer.address.port}"
    }

    @Test
    fun ocrNeverReturnsHardcodedFakeTextOnBlankOrMissingKey() = runBlocking {
        val llm = LLMManager()
        val configNoKey = LLMConfig(provider = LLMProvider.GEMINI, geminiApiKey = "")

        val blankRes = llm.performHandwritingOcr("", configNoKey)
        assertTrue("OCR com imagem vazia deve retornar Result.failure", blankRes.isFailure)

        val noKeyRes = llm.performHandwritingOcr("iVBORw0KGgo=", configNoKey)
        assertTrue("OCR sem chave Gemini deve retornar Result.failure (ADR 0007)", noKeyRes.isFailure)
    }

    @Test
    fun customApiAndOllamaRouteWritingAnalysisAndFreeformPrompts() = runBlocking {
        val baseUrl = startMockHttpServer { path, _ ->
            val analysisJson = JSONObject().apply {
                put("correctedText", "Oggi vado a casa subito.")
                put(
                    "corrections",
                    JSONArray().put(
                        JSONObject().apply {
                            put("originalSnippet", "vadò")
                            put("correctedSnippet", "vado")
                            put("explanation", "Presente indicativo di andare non porta accento.")
                        }
                    )
                )
                put(
                    "styleAdvices",
                    JSONArray().put(
                        JSONObject().apply {
                            put("title", "Chiarezza")
                            put("description", "Frase lineare.")
                            put("suggestion", "Ottima struttura.")
                        }
                    )
                )
                put("overallScore", 91)
            }.toString()

            val payload = if (path.contains("/api/generate")) {
                JSONObject().put("response", analysisJson).toString()
            } else {
                JSONObject().put(
                    "choices",
                    JSONArray().put(
                        JSONObject().put(
                            "message",
                            JSONObject().put("content", analysisJson)
                        )
                    )
                ).toString()
            }
            200 to payload
        }

        val llm = LLMManager()

        val customConfig = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = "$baseUrl/v1",
            customApiKey = "test-key-123",
            customPrimaryModel = "qwen2.5-7b"
        )
        val writingCustom = llm.analyzeWriting("Oggi vadò a casa.", customConfig)
        assertTrue(writingCustom.isSuccess)
        val resCustom = writingCustom.getOrThrow()
        assertEquals("Oggi vado a casa subito.", resCustom.correctedText)
        assertEquals(91, resCustom.overallScore)
        assertEquals(1, resCustom.corrections.size)

        val ollamaConfig = LLMConfig(
            provider = LLMProvider.OLLAMA,
            ollamaBaseUrl = baseUrl,
            ollamaModel = "gemma3"
        )
        val freeformOllama = llm.generateFreeformPrompt(
            systemInstruction = "Italiano breve.",
            userPrompt = "Analizza questa frase.",
            config = ollamaConfig
        )
        assertTrue(freeformOllama.isSuccess)
        assertTrue(freeformOllama.getOrThrow().first.contains("Oggi vado a casa subito."))
    }

    @Test
    fun enrichBilingualStoryParsesStrictJsonAndFallsBackSafelyOffline() = runBlocking {
        val storyJson = JSONObject().apply {
            put("titulo", "Il Giardino di San Lorenzo")
            put("titulo_pt", "O Jardim de San Lorenzo")
            put("autore", "Giuseppe Tomasi")
            put("epoca", "Prosa Moderna")
            put("livello", "B1")
            put(
                "paragrafos",
                JSONArray().put(
                    JSONObject().apply {
                        put("numero", 1)
                        put("testo_it", "L'odore di rosmarino saliva dal giardino antico.")
                        put("testo_pt", "O aroma de alecrim subia do jardim antigo.")
                        put(
                            "parole_glossario",
                            JSONArray().put(
                                JSONObject().apply {
                                    put("parola", "rosmarino")
                                    put("lemma", "rosmarino")
                                    put("traduzione_pt", "alecrim")
                                    put("ipa", "/rozmaˈrino/")
                                    put("classe_gramatical", "Sostantivo")
                                }
                            )
                        )
                    }
                )
            )
        }.toString()

        val baseUrl = startMockHttpServer { _, _ ->
            val chatPayload = JSONObject().put(
                "choices",
                JSONArray().put(
                    JSONObject().put("message", JSONObject().put("content", storyJson))
                )
            ).toString()
            200 to chatPayload
        }

        val llm = LLMManager()
        val customConfig = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = "$baseUrl/v1",
            customApiKey = "key",
            customPrimaryModel = "llama-3"
        )

        val onlineOutcome = llm.enrichBilingualStoryWithOutcome(
            rawText = "L'odore di rosmarino saliva dal giardino antico.",
            targetLevel = "B1",
            config = customConfig,
            optionalTitle = "San Lorenzo"
        )
        assertFalse(onlineOutcome.usedOfflineFallback)
        assertEquals("Il Giardino di San Lorenzo", onlineOutcome.story.titulo)
        assertEquals(1, onlineOutcome.story.paragrafos.size)
        assertEquals("rosmarino", onlineOutcome.story.paragrafos.first().paroleGlossario.first().lemma)

        val offlineConfig = LLMConfig(
            provider = LLMProvider.OLLAMA,
            ollamaBaseUrl = "http://127.0.0.1:9",
            ollamaModel = "offline-none"
        )
        val offlineOutcome = llm.enrichBilingualStoryWithOutcome(
            rawText = "Quando scende la sera sulla casa antica, il vento porta quiete.",
            targetLevel = "B1",
            config = offlineConfig,
            optionalTitle = "Sera Antica"
        )
        assertTrue(offlineOutcome.usedOfflineFallback)
        assertTrue(offlineOutcome.story.paragrafos.isNotEmpty())
        assertEquals("Sera Antica", offlineOutcome.story.titulo)
    }

    @Test
    fun persistAndLoadLlmConfigRoundTripsAllProviders() {
        val expected = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            geminiApiKey = "gem-key",
            geminiSelectedModel = "gemini-2.5-flash",
            ollamaBaseUrl = "http://192.168.0.10:11434",
            ollamaModel = "qwen3:1.7b",
            customBaseUrl = "https://api.openai.com/v1",
            customApiKey = "sk-custom",
            customPrimaryModel = "gpt-4o-mini",
            customFallbackModels = listOf("gpt-4.1-mini")
        )
        LLMManager.persistConfig(context, expected)
        val loaded = LLMManager.loadPersistedConfig(context)
        assertNotNull(loaded)
        assertEquals(expected, loaded)
        assertEquals(expected.customBaseUrl, LLMManager.resolveEffectiveConfig().customBaseUrl)
    }

    @Test
    fun nativeLlmCancelDownloadAndRejectInvalidImportFile() {
        runBlocking {
            val nativeManager = NativeLlmManager.getInstance(context)
            nativeManager.cancelDownload("gemma3_1b_it")
            val state = nativeManager.installStates.value["gemma3_1b_it"]
            assertTrue(
                "Cancelar download não pode deixar erro espúrio: $state",
                state is NativeModelInstallState.NotInstalled || state is NativeModelInstallState.Installed
            )

            val qwenSpec = NativeLlmModelSpec.CATALOG.first { it.id.contains("qwen", ignoreCase = true) }
            val tinyFile = File(context.cacheDir, "tiny_invalid_model.litertlm").apply {
                writeText("too-small")
            }
            val importResult = CompletableDeferred<Pair<Boolean, String>>()
            nativeManager.importLocalModel(qwenSpec, Uri.fromFile(tinyFile)) { ok, msg ->
                importResult.complete(ok to msg)
            }
            val deadline = System.currentTimeMillis() + 5000L
            while (!importResult.isCompleted && System.currentTimeMillis() < deadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(25L)
            }
            assertTrue("Import callback should complete promptly", importResult.isCompleted)
            val (ok, msg) = importResult.await()
            assertFalse("Arquivo inválido (< 10KB) deve ser rejeitado", ok)
            assertTrue(msg.isNotBlank())
            tinyFile.delete()
            Unit
        }
    }

    @Test
    fun voiceAndSpeechServicesHandleMissingPermissionAndEmptySpeechSafely() = runBlocking {
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val voiceLemmaService = VoiceToTextLemmaService(context, testScope)
        voiceLemmaService.startRecording()
        assertFalse(
            "Sem permissão RECORD_AUDIO, isRecording deve permanecer false",
            voiceLemmaService.isRecording.value
        )
        assertTrue(
            "Deve reportar status claro de permissão/serviço",
            voiceLemmaService.statusMessage.value.isNotBlank()
        )

        val voiceConv = VoiceConversationManager(context)
        voiceConv.startListening()
        assertFalse(
            "VoiceConversationManager sem permissão deve manter isListening=false",
            voiceConv.isListening.value
        )
        assertFalse(voiceConv.errorMessage.value.isNullOrBlank())

        val speechManager = SpeechManager(context)
        speechManager.speak("")
        speechManager.stopSpeaking()
        speechManager.startListening {}
        assertFalse(speechManager.isListening.value)

        val baseUrl = startMockHttpServer { _, _ ->
            val lemmasJson = """[{"lemma":"camminare","pos":"VERB","translation":"caminhar","count":1}]"""
            200 to JSONObject().put(
                "choices",
                JSONArray().put(
                    JSONObject().put("message", JSONObject().put("content", lemmasJson))
                )
            ).toString()
        }
        val customConfig = LLMConfig(
            provider = LLMProvider.CUSTOM_API,
            customBaseUrl = "$baseUrl/v1",
            customApiKey = "test",
            customPrimaryModel = "gemma"
        )
        val extractedDeferred = CompletableDeferred<List<CachedLemmaItem>>()
        voiceLemmaService.extractLemmas(
            text = "Domani voglio camminare nel parco.",
            languageCode = "it",
            llmConfig = customConfig
        ) { items ->
            extractedDeferred.complete(items)
        }
        val items = kotlinx.coroutines.withTimeout(25_000L) {
            extractedDeferred.await()
        }
        assertTrue(items.isNotEmpty())
        assertEquals("camminare", items.first().lemma)
        assertFalse(voiceLemmaService.isProcessingLemmas.value)

        voiceLemmaService.destroy()
        voiceConv.destroy()
        speechManager.destroy()
        testScope.cancel()
    }
}
