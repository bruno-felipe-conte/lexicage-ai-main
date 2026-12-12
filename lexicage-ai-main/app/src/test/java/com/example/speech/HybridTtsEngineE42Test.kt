package com.example.speech

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Intent
import android.media.AudioManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.core.tts.HybridTtsRouter
import com.example.core.tts.NetworkConnectivityChecker
import com.example.core.tts.OnlineTtsProvider
import com.example.core.tts.PiperModelSpec
import com.example.core.tts.SentenceStreamBuffer
import com.example.core.tts.SpeechFormatter
import com.example.core.tts.TtsAudioOutput
import com.example.core.tts.TtsDiskCache
import com.example.core.tts.TtsLayer
import com.example.core.tts.TtsMode
import com.example.core.tts.TtsRequest
import com.example.core.tts.TtsSettings
import com.example.core.tts.TtsSettingsRepository
import com.example.core.tts.VoiceCatalog
import com.example.core.tts.download.PiperModelDownloadWorker
import com.example.core.tts.download.PiperModelStorageManager
import com.example.core.tts.engines.OnlineTtsEngine
import com.example.core.tts.engines.PiperGeneratedAudio
import com.example.core.tts.engines.PiperNativeRuntime
import com.example.core.tts.engines.PiperOfflineEngine
import com.example.core.tts.engines.PiperSession
import com.example.core.tts.engines.SystemTtsAdapter
import com.example.core.tts.engines.SystemTtsEngine
import com.example.core.tts.playback.AudioPlaybackAdapter
import com.example.core.tts.playback.UnifiedAudioPlayer
import com.example.data.AppLanguage
import com.example.data.llm.LLMConfig
import com.example.data.llm.LlmSettingsRepository
import com.example.data.llm.LLMProvider
import com.example.model.ThemeConfig
import com.example.ui.AjustesScreen
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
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
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HybridTtsEngineE42Test {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private var mockServer: HttpServer? = null

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("lexicage_tts_prefs", 0).edit().clear().commit()
        File(app.cacheDir, "tts_cache").deleteRecursively()
        File(app.filesDir, "tts_models").deleteRecursively()
    }

    @After
    fun tearDown() {
        mockServer?.stop(0)
        mockServer = null
    }

    private fun startMockHttp(handler: (String, String) -> Triple<Int, String, ByteArray>): String {
        mockServer?.stop(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { ex ->
            val body = ex.requestBody.readBytes().toString(Charsets.UTF_8)
            val (code, mime, bytes) = handler(ex.requestURI.path, body)
            ex.responseHeaders.set("Content-Type", mime)
            ex.responseHeaders.set("X-TTS-Provider", "mock")
            ex.sendResponseHeaders(code, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
        mockServer = server
        return "http://127.0.0.1:${server.address.port}"
    }

    @Test
    fun speechFormatter_sanitizesMarkdownLatexAndStreamsSentences() {
        val raw = "## Título\nVeja [docs](https://lexicage.app) e **negrito**: ```val x = 1``` e \$\\frac{4}{2} + x^2\$."
        val clean = SpeechFormatter.sanitizeForSpeech(raw)
        assertFalse(clean.contains("```"))
        assertFalse(clean.contains("**"))
        assertFalse(clean.contains("https://"))
        assertTrue(clean.contains("Bloco de código omitido."))
        assertTrue(clean.contains("docs"))
        assertTrue(clean.contains("4 dividido por 2"))

        val escaped = SpeechFormatter.escapeXmlForSsml("A & B < \"C\" > 'D'")
        assertEquals("A &amp; B &lt; &quot;C&quot; &gt; &apos;D&apos;", escaped)

        val stream = SentenceStreamBuffer(minChars = 25)
        // Abreviação curta "Dr." não deve quebrar a frase prematuramente
        val firstChunk = stream.appendToken("Olá Dr. ")
        assertTrue("Não deve emitir abreviação curta", firstChunk.isEmpty())

        val secondChunk = stream.appendToken("Marcos chegou cedo hoje no centro. ")
        assertEquals(1, secondChunk.size)
        assertTrue(secondChunk.first().contains("Dr. Marcos chegou cedo hoje no centro."))

        stream.appendToken("Restante final")
        assertEquals("Restante final", stream.flush())
    }

    @Test
    fun diskCache_lruHitsAndEvictionBelow40MbTarget() {
        val tempDir = File(app.cacheDir, "tts_cache_test_${System.nanoTime()}").apply { mkdirs() }
        val cache = TtsDiskCache(
            cacheDir = tempDir,
            maxSizeBytes = 100L,
            trimTargetBytes = 60L
        )
        val k1 = TtsDiskCache.computeKey("google_cloud", "v1", 1.0f, "Frase um")
        val k2 = TtsDiskCache.computeKey("google_cloud", "v1", 1.0f, "Frase dois")
        val k3 = TtsDiskCache.computeKey("google_cloud", "v1", 1.0f, "Frase tres")

        val f1 = cache.putAtomic(k1, "ogg", ByteArray(45) { 1 })
        f1.setLastModified(1_000L)
        val f2 = cache.putAtomic(k2, "ogg", ByteArray(45) { 2 })
        f2.setLastModified(2_000L)

        // Acessar k1 promove ele no LRU -> k2 vira o mais antigo
        val hit1 = cache.get(k1)
        assertNotNull(hit1)
        hit1!!.setLastModified(5_000L)

        // Inserir k3 (45 bytes) excede 100B e deve podar k2 até <= 60B (restam k3 ou k1)
        cache.putAtomic(k3, "ogg", ByteArray(45) { 3 })
        assertTrue("Tamanho após poda deve respeitar <= 90B (obtido ${cache.currentSizeBytes()})", cache.currentSizeBytes() <= 90L)
        assertEquals(null, cache.get(k2))
        assertNotNull(cache.get(k3))

        tempDir.deleteRecursively()
    }

    @Test
    fun onlineEngine_supportsProxyProvidersAndGeminiDirectWithWavHeader() = runBlocking {
        val receivedPayloads = mutableListOf<String>()
        val baseUrl = startMockHttp { path, body ->
            receivedPayloads += "$path::$body"
            when {
                path.endsWith("/api/tts") -> Triple(200, "audio/ogg", "OggS-audio".toByteArray())
                path.contains("gemini-2.5-flash-preview-tts") -> {
                    val b64 = android.util.Base64.encodeToString(byteArrayOf(1, 2, 3, 4), android.util.Base64.NO_WRAP)
                    val json = JSONObject().put(
                        "candidates",
                        JSONArray().put(
                            JSONObject().put(
                                "content",
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(
                                        JSONObject().put(
                                            "inlineData",
                                            JSONObject().put("mimeType", "audio/L16;rate=24000").put("data", b64)
                                        )
                                    )
                                )
                            )
                        )
                    ).toString()
                    Triple(200, "application/json", json.toByteArray())
                }
                else -> Triple(404, "text/plain", ByteArray(0))
            }
        }

        val cache = TtsDiskCache(app)
        var settings = TtsSettings(
            mode = TtsMode.ONLINE_ONLY,
            onlineProvider = OnlineTtsProvider.GOOGLE_CLOUD,
            voiceId = "pt-BR-Chirp3-HD-Achernar",
            speed = 1.25f,
            proxyBaseUrl = baseUrl
        )
        val engine = OnlineTtsEngine(
            context = app,
            diskCache = cache,
            networkChecker = { true },
            settingsProvider = { settings },
            geminiDirectBaseUrl = baseUrl
        )

        val chirpOut = engine.synthesize(
            TtsRequest(
                text = "Olá Chirp!",
                locale = "pt-BR",
                onlineProvider = OnlineTtsProvider.GOOGLE_CLOUD,
                voiceId = "pt-BR-Chirp3-HD-Achernar",
                speed = 1.25f
            )
        ) as TtsAudioOutput.EncodedFile
        assertTrue("Chirp3-HD deve delegar velocidade ao player", chirpOut.applyPlayerSpeed)
        assertTrue(chirpOut.file.exists())

        // Gemini direto sem proxyUrl (BYOK) encapsulando audio/L16 em WAV RIFF
        LlmSettingsRepository.save(app, LLMConfig(provider = LLMProvider.GEMINI, geminiApiKey = "fake-gemini-key"))
        settings = settings.copy(
            onlineProvider = OnlineTtsProvider.GEMINI,
            voiceId = "Kore",
            proxyBaseUrl = ""
        )
        val geminiOut = engine.synthesize(
            TtsRequest(
                text = "Ciao Gemini!",
                locale = "it-IT",
                onlineProvider = OnlineTtsProvider.GEMINI,
                voiceId = "Kore",
                stylePrompt = "Amigável"
            )
        ) as TtsAudioOutput.EncodedFile
        val wavHeader = geminiOut.file.readBytes().take(4).toByteArray().toString(Charsets.US_ASCII)
        assertEquals("RIFF", wavHeader)
    }

    @Test
    fun offlineAndNetworkDrop_fallbackInstantlyToPiperThenSystemTts() = runBlocking {
        val onlineCalls = AtomicInteger(0)
        val onlineAvailable = AtomicBoolean(false)
        val storage = PiperModelStorageManager(app)
        val ptSpec = VoiceCatalog.piperModels.first { it.id == "piper_pt_br_faber" }

        // Simula modelo Piper instalado no filesDir
        val modelDir = storage.modelDir(ptSpec.id).apply { mkdirs() }
        File(modelDir, ptSpec.modelFileName).writeBytes(byteArrayOf(1, 2, 3))
        File(modelDir, ptSpec.tokensFileName).writeText("a 0\n")

        val releaseCount = AtomicInteger(0)
        val capturedThreads = AtomicInteger(0)
        val fakeRuntime = object : PiperNativeRuntime {
            override fun isAvailable(): Boolean = true
            override fun load(modelDir: File, spec: PiperModelSpec, numThreads: Int): PiperSession {
                capturedThreads.set(numThreads)
                return object : PiperSession {
                    override fun generate(text: String, sid: Int, speed: Float): PiperGeneratedAudio =
                        PiperGeneratedAudio(floatArrayOf(0.1f, -0.1f), 22050)

                    override fun release() {
                        releaseCount.incrementAndGet()
                    }
                }
            }
        }
        val fakeOnline = object : com.example.core.tts.engines.TtsEngine {
            override val layer: TtsLayer = TtsLayer.ONLINE
            override suspend fun synthesize(request: TtsRequest): TtsAudioOutput {
                onlineCalls.incrementAndGet()
                val file = File(app.cacheDir, "fake_online_${onlineCalls.get()}.ogg").apply {
                    writeBytes("OggS".toByteArray())
                }
                return TtsAudioOutput.EncodedFile(file, "audio/ogg", applyPlayerSpeed = true, providerTag = "google_cloud")
            }
            override fun stop() = Unit
            override fun release() = Unit
        }

        val systemCalls = AtomicInteger(0)
        val fakeSystem = SystemTtsEngine(object : SystemTtsAdapter {
            override suspend fun speakAndAwait(text: String, locale: Locale, speed: Float): Boolean {
                systemCalls.incrementAndGet()
                return true
            }
            override fun setPreferredLocale(locale: Locale): Boolean = true
            override fun stop() = Unit
            override fun shutdown() = Unit
        })

        val piper = PiperOfflineEngine(
            context = app,
            storageManager = storage,
            runtime = fakeRuntime,
            idleTimeoutMs = 150L
        )
        val router = HybridTtsRouter(
            context = app,
            diskCache = TtsDiskCache(app),
            networkChecker = NetworkConnectivityChecker { onlineAvailable.get() },
            storageManager = storage,
            onlineEngineOverride = fakeOnline,
            piperEngineOverride = piper,
            systemEngineOverride = fakeSystem
        )

        // 1) Modo Avião desde o início -> 0ms skip, não chama engine online e cai no Piper
        assertFalse("Lazy Load: não deve carregar Piper antes da 1ª fala", piper.isLoadedInRam())
        val offlineRes = router.synthesizeWithRouting(TtsRequest("Modo avião ativo agora.", locale = "pt-BR"))
        assertTrue(offlineRes is TtsAudioOutput.RawPcm)
        assertEquals(0, onlineCalls.get())
        assertEquals(2, capturedThreads.get())
        assertTrue(piper.isLoadedInRam())

        // 2) TTL libera Piper da RAM automaticamente
        delay(280L)
        assertFalse("TTL de inatividade deve descarregar Piper da RAM", piper.isLoadedInRam())
        assertTrue(releaseCount.get() >= 1)

        // 3) Frase 1 online -> rede cai -> Frase 2 via Piper sem erro
        onlineAvailable.set(true)
        val phrase1 = router.synthesizeWithRouting(TtsRequest("Primeira frase online.", locale = "pt-BR"))
        assertTrue(phrase1 is TtsAudioOutput.EncodedFile)
        assertEquals(1, onlineCalls.get())

        onlineAvailable.set(false)
        val phrase2 = router.synthesizeWithRouting(TtsRequest("Segunda frase após queda da rede.", locale = "pt-BR"))
        assertTrue(phrase2 is TtsAudioOutput.RawPcm)

        // 4) onTrimMemory libera imediatamente RAM
        router.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
        delay(80L)
        assertFalse(piper.isLoadedInRam())

        // 5) Offline sem modelo Piper instalado -> cai na Camada 3 (SystemTtsEngine)
        storage.deleteModel(ptSpec.id)
        val sysFallback = router.synthesizeWithRouting(TtsRequest("Fallback Android nativo.", locale = "pt-BR"))
        assertTrue(sysFallback is TtsAudioOutput.HandledBySystemTts)
        assertEquals(1, systemCalls.get())

        router.destroy()
    }

    @Test
    fun piperStorageManager_discardsCorruptedDownloadOnChecksumMismatch() {
        val storage = PiperModelStorageManager(app)
        val spec = VoiceCatalog.piperModels.first { it.id == "piper_pt_br_faber" }
        val staging = storage.downloadingDir(spec.id).apply { mkdirs() }
        val downloaded = File(staging, "pkg.tar.bz2").apply { writeText("corrupted-bytes") }
        File(staging, spec.modelFileName).writeText("model")
        File(staging, spec.tokensFileName).writeText("tokens")

        val ok = storage.promoteArchiveOrDirectoryFromStaging(
            spec = spec,
            stagingDir = staging,
            expectedSha256 = "0000000000000000000000000000000000000000000000000000000000000000",
            downloadedFileForChecksum = downloaded
        )
        assertFalse("SHA-256 inválido deve rejeitar promoção", ok)
        assertFalse(storage.isInstalled(spec))
        assertFalse("Staging corrompido deve ser descartado", staging.exists())
    }

    @Test
    fun unifiedAudioPlayer_bargeInAndBecomingNoisyStopImmediately() {
        val stopCalls = AtomicInteger(0)
        val extStopCalls = AtomicInteger(0)
        val fakeAdapter = object : AudioPlaybackAdapter {
            override suspend fun playEncodedFile(file: File, playbackSpeed: Float, applyPlayerSpeed: Boolean) = Unit
            override suspend fun playRawPcm(samples: FloatArray, sampleRate: Int) = Unit
            override fun stopImmediate() {
                stopCalls.incrementAndGet()
            }
            override fun release() = Unit
        }
        val player = UnifiedAudioPlayer(
            context = app,
            adapter = fakeAdapter,
            onStopExternalEngines = { extStopCalls.incrementAndGet() }
        )
        val t0 = System.nanoTime()
        player.stopAll()
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000L
        assertTrue("Barge-in deve completar em < 100ms (foi ${elapsedMs}ms)", elapsedMs < 100L)
        assertTrue(stopCalls.get() >= 1)
        assertTrue(extStopCalls.get() >= 1)

        // Simula desconexão de fone Bluetooth (ACTION_AUDIO_BECOMING_NOISY)
        val field = UnifiedAudioPlayer::class.java.getDeclaredField("becomingNoisyReceiver")
        field.isAccessible = true
        val receiver = field.get(player) as android.content.BroadcastReceiver
        val beforeStop = stopCalls.get()
        receiver.onReceive(app, Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        assertTrue(stopCalls.get() > beforeStop)

        player.destroy()
    }

    @Test
    fun ajustesUi_supportsBasicVoiceModesAndAdvancedCloudProvidersAndHttpsValidation() {
        val router = HybridTtsRouter(app)
        var isAdvanced by mutableStateOf(false)
        // P14: o atalho "voz avançada" agora abre a seção própria VOICE (antes AI_PROVIDERS).
        var advancedSection by mutableStateOf(com.example.ui.AdvancedSettingsSection.AI_PROVIDERS)

        composeRule.setContent {
            AjustesScreen(
                currentTheme = ThemeConfig.Default,
                useLocalServer = false,
                llmConfig = LLMConfig(provider = LLMProvider.GEMINI),
                availableGeminiModels = listOf("gemini-2.5-flash"),
                isFetchingModels = false,
                consolidatedCount = 2,
                masteredCount = 1,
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
                onResetDatabase = {},
                isAdvancedFullscreen = isAdvanced,
                advancedSection = advancedSection,
                onOpenAdvancedSettings = { section ->
                    advancedSection = section
                    isAdvanced = true
                },
                onCloseAdvancedSettings = { isAdvanced = false },
                onSelectAdvancedSection = { advancedSection = it },
                hybridTtsRouter = router,
                activeStudyLocale = "pt-BR"
            )
        }

        composeRule.onNodeWithTag("settings_category_voice").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_settings_basic_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tts_mode_offline").performScrollTo().performClick()
        assertEquals(TtsMode.OFFLINE_ONLY, router.settings.value.mode)

        composeRule.onNodeWithTag("tts_mode_online").performClick()
        assertEquals(TtsMode.ONLINE_ONLY, router.settings.value.mode)

        composeRule.onNodeWithTag("tts_open_cloud_advanced_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(com.example.ui.AdvancedSettingsSection.VOICE, advancedSection)
        composeRule.onNodeWithTag("voice_cloud_advanced_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tts_provider_azure").performScrollTo().performClick()
        assertEquals(OnlineTtsProvider.AZURE, router.settings.value.onlineProvider)

        composeRule.onNodeWithTag("tts_provider_gemini").performClick()
        assertEquals(OnlineTtsProvider.GEMINI, router.settings.value.onlineProvider)

        // Validação de borda HTTPS: rejeita http:// externo
        composeRule.onNodeWithTag("tts_proxy_url_field").performScrollTo().performTextReplacement("http://externo.inseguro.com")
        composeRule.onNodeWithTag("tts_save_proxy_btn").performScrollTo().performClick()
        composeRule.onNodeWithText("Use URL segura https:// (ou loopback local).").assertIsDisplayed()

        // Aceita https:// válido
        composeRule.onNodeWithTag("tts_proxy_url_field").performTextReplacement("https://tts.lexicage.app")
        composeRule.onNodeWithTag("tts_save_proxy_btn").performClick()
        assertEquals("https://tts.lexicage.app", TtsSettingsRepository.load(app).proxyBaseUrl)

        router.destroy()
    }

    private fun buildTarBz2Bytes(entries: List<Pair<String, ByteArray>>): ByteArray {
        val baos = ByteArrayOutputStream()
        BZip2CompressorOutputStream(baos).use { bzOut ->
            TarArchiveOutputStream(bzOut).use { tarOut ->
                tarOut.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                for ((name, bytes) in entries) {
                    val entry = TarArchiveEntry(name)
                    entry.size = bytes.size.toLong()
                    tarOut.putArchiveEntry(entry)
                    tarOut.write(bytes)
                    tarOut.closeArchiveEntry()
                }
                tarOut.finish()
            }
        }
        return baos.toByteArray()
    }

    @Test
    fun piperStorageManager_extractsRealTarBz2FlattensAndRejectsZipSlip() {
        val storage = PiperModelStorageManager(app)
        val spec = VoiceCatalog.piperModels.first { it.id == "piper_it_it_paola" }
        val staging = storage.downloadingDir(spec.id).apply { mkdirs() }
        val partFile = File(staging, PiperModelDownloadWorker.PART_FILE_NAME)

        val validTarBz2 = buildTarBz2Bytes(
            listOf(
                "vits-piper-it_IT-paola-medium/${spec.modelFileName}" to "ONNX_MODEL_BYTES".toByteArray(),
                "vits-piper-it_IT-paola-medium/${spec.tokensFileName}" to "a 0\n".toByteArray(),
                "vits-piper-it_IT-paola-medium/espeak-ng-data/phontab" to byteArrayOf(7, 8, 9)
            )
        )
        FileOutputStream(partFile).use { it.write(validTarBz2) }

        val extracted = storage.extractArchiveToStaging(
            archiveFile = partFile,
            sourceUrl = spec.downloadUrl,
            spec = spec,
            stagingDir = staging
        )
        assertTrue("Extração .tar.bz2 real deve ter sucesso", extracted)
        assertFalse("Arquivo .part deve ser removido após extração", partFile.exists())

        val promoted = storage.promoteArchiveOrDirectoryFromStaging(spec = spec, stagingDir = staging, expectedSha256 = null)
        assertTrue("Promoção deve instalar pacote Piper", promoted)
        assertTrue(storage.isInstalled(spec))
        assertTrue(
            "Subdiretório espeak-ng-data/phontab deve ser preservado na pasta final",
            File(storage.modelDir(spec.id), "espeak-ng-data/phontab").exists()
        )

        // Testa rejeição Zip-Slip (../evil.txt)
        val maliciousStaging = storage.downloadingDir("zip_slip_test").apply { mkdirs() }
        val maliciousPart = File(maliciousStaging, PiperModelDownloadWorker.PART_FILE_NAME)
        val evilOutsideFile = File(maliciousStaging.parentFile, "evil.txt").apply { delete() }
        val evilTarBz2 = buildTarBz2Bytes(
            listOf(
                "../evil.txt" to "PWNED".toByteArray(),
                "vits-piper-it_IT-paola-medium/${spec.modelFileName}" to "MODEL".toByteArray(),
                "vits-piper-it_IT-paola-medium/${spec.tokensFileName}" to "a 0\n".toByteArray()
            )
        )
        FileOutputStream(maliciousPart).use { it.write(evilTarBz2) }
        val maliciousExtracted = storage.extractArchiveToStaging(
            archiveFile = maliciousPart,
            sourceUrl = spec.downloadUrl,
            spec = spec,
            stagingDir = maliciousStaging
        )
        assertFalse("Entrada Zip-Slip (../evil.txt) deve ser rejeitada", maliciousExtracted)
        assertFalse("Nenhum arquivo pode ser gravado fora do staging", evilOutsideFile.exists())
        maliciousStaging.deleteRecursively()
    }

    @Test
    fun piperDownloadWorker_resumesWithHttp206PartialContentAndInstallsTarBz2() = runBlocking {
        val storage = PiperModelStorageManager(app)
        val spec = VoiceCatalog.piperModels.first { it.id == "piper_it_it_paola" }
        val archiveBytes = buildTarBz2Bytes(
            listOf(
                "vits-piper-it_IT-paola-medium/${spec.modelFileName}" to ByteArray(256) { 0x2A },
                "vits-piper-it_IT-paola-medium/${spec.tokensFileName}" to "a 0\nb 1\n".toByteArray(),
                "vits-piper-it_IT-paola-medium/espeak-ng-data/phontab" to byteArrayOf(1, 2, 3, 4)
            )
        )

        val rangeSeen = AtomicBoolean(false)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/piper.tar.bz2") { ex ->
            val rangeHeader = ex.requestHeaders.getFirst("Range")
            if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                rangeSeen.set(true)
                val start = rangeHeader.removePrefix("bytes=").substringBefore('-').toIntOrNull() ?: 0
                val slice = archiveBytes.copyOfRange(start.coerceIn(0, archiveBytes.size), archiveBytes.size)
                ex.responseHeaders.add("Content-Range", "bytes $start-${archiveBytes.size - 1}/${archiveBytes.size}")
                ex.sendResponseHeaders(206, slice.size.toLong())
                ex.responseBody.use { it.write(slice) }
            } else {
                ex.sendResponseHeaders(200, archiveBytes.size.toLong())
                ex.responseBody.use { it.write(archiveBytes) }
            }
        }
        server.start()
        mockServer = server

        // Pré-grava metade inicial no package.download.part simulando retomada após SocketException
        val staging = storage.downloadingDir(spec.id).apply { mkdirs() }
        val halfLen = archiveBytes.size / 2
        File(staging, PiperModelDownloadWorker.PART_FILE_NAME).writeBytes(archiveBytes.copyOfRange(0, halfLen))

        val worker = TestListenableWorkerBuilder<PiperModelDownloadWorker>(app)
            .setInputData(
                workDataOf(
                    PiperModelDownloadWorker.KEY_MODEL_ID to spec.id,
                    PiperModelDownloadWorker.KEY_OVERRIDE_URL to "http://127.0.0.1:${server.address.port}/piper.tar.bz2"
                )
            )
            .build()

        val result = worker.doWork()
        assertTrue("Worker deve concluir com sucesso após resume HTTP 206", result is ListenableWorker.Result.Success)
        assertTrue("Requisição HTTP deve enviar cabeçalho Range", rangeSeen.get())
        assertTrue("Modelo Piper deve ficar instalado após extração .tar.bz2", storage.isInstalled(spec))
    }
}
