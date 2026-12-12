package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.local.Documento
import com.example.data.local.Lema
import com.example.data.local.LexiCageDatabase
import com.example.data.local.Variacao
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.model.VariationItem
import com.example.ui.BaseViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import com.example.data.local.calculateTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("LexiCage AI", appName)
    }

    @Test
    fun `verify room entities Documento Lema and Variacao with 3+2 queries`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = LexiCageDatabase.getInstance(context)

        val doc = Documento("doc_pt", "Livro.pdf", 500, idiomaDetectado = "it-IT")
        db.documentoDao().insertDocumento(doc)

        val lemaReview = Lema(
            id = "lem_rev_1",
            documentoId = "doc_pt",
            lema = "vedere",
            classeGramatical = "Verbo",
            traducao = "ver",
            textShare = 4.2,
            globalUtility = 92,
            priorityScore = 90.0,
            tier = "ESSENTIAL",
            retentionState = 1, // Review
            fraseExemplo = "Don Fabrizio vedeva la terra.",
            fraseLacuna = "Don Fabrizio [...] la terra.",
            language = "it-IT"
        )

        val lemaNew = Lema(
            id = "lem_new_1",
            documentoId = "doc_pt",
            lema = "sapere",
            classeGramatical = "Verbo",
            traducao = "saber",
            textShare = 3.0,
            globalUtility = 89,
            priorityScore = 85.0,
            tier = "ESSENTIAL",
            retentionState = 0, // New
            fraseExemplo = "Tutti sapevano la verità.",
            fraseLacuna = "Tutti [...] la verità.",
            language = "it-IT"
        )

        db.lemaDao().insertLemas(listOf(lemaReview, lemaNew))

        val variacao = Variacao("var_1", "lem_rev_1", "vedeva", 4)
        db.variacaoDao().insertVariacoes(listOf(variacao))

        val retrieved = db.lemaDao().getLemaComVariacoesById("lem_rev_1")
        assertNotNull(retrieved)
        assertEquals("vedere", retrieved?.lema?.lema)
        assertEquals(1, retrieved?.variacoes?.size)
        assertEquals("vedeva", retrieved?.variacoes?.first()?.forma)

        // Test 3+2 retention queries
        val reviews = db.lemaDao().getRevisoesDeOntem().first()
        val novas = db.lemaDao().getNovasPrioritarias(3).first()
        assertEquals(1, reviews.size)
        assertEquals(1, novas.size)
    }

    @Test
    fun `verify base viewmodel theme json reactivity and daily slots`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = BaseViewModel(app)
        try {
            val initialTheme = viewModel.themeConfig.value
            assertEquals("Cupertino Pure", initialTheme.themeName)

            val result = viewModel.applyThemeJson(ThemeConfig.PARCHMENT_AMBER_LIGHT_JSON)
            assertTrue(result.isSuccess)
            assertEquals("Pergaminho & Âmbar", viewModel.themeConfig.value.themeName)

            val slots = viewModel.getDailyTargetSlots()
            assertTrue("Daily slots should never exceed 5 items", slots.size <= 5)
        } finally {
            viewModel.clearForTest()
        }
    }

    @Test
    fun `verify LLMManager fallback logic and default models`() = runBlocking {
        val manager = LLMManager()
        assertTrue(manager.defaultGeminiModels.contains(LLMManager.DEFAULT_GEMINI_FALLBACK_MODEL))
        assertFalse(manager.defaultGeminiModels.contains("gemini-2.0-flash"))
        assertFalse(manager.defaultGeminiModels.contains("gemini-1.5-flash"))

        val dummyLemmas = listOf(
            LemmaItem(
                id = "1",
                lemma = "andare",
                pos = "Verbo",
                translation = "ir",
                textShare = 4.0,
                globalUtility = 95,
                priorityScore = 90.0,
                tier = Tier.ESSENTIAL,
                retentionState = 0,
                variations = listOf(VariationItem("vado", 2)),
                exampleSentence = "Io vado a casa."
            )
        )

        // With empty API key, Gemini gracefully falls back to native rule engine
        val response = manager.generate(
            userMessage = "Buon giorno!",
            history = emptyList(),
            allowedLemmas = dummyLemmas,
            config = LLMConfig(provider = LLMProvider.GEMINI, geminiApiKey = "")
        )

        assertNotNull(response.text)
        assertTrue("Fallback should trigger when key is empty", response.fallbackTriggered)
        assertEquals(LLMProvider.NATIVE, response.providerUsed)
    }

    @Test
    fun `verify writing lab canvas export and writing analysis pipeline`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val langSettings = com.example.core.language.StudyLanguageSettings.getInstance(app)
        langSettings.setTargetLanguage("it-IT")
        val viewModel = BaseViewModel(app)
        try {
            val manager = LLMManager()

            // Test stroke bounding box export
            val stroke = com.example.ui.screens.CanvasStroke(
                points = listOf(
                    androidx.compose.ui.geometry.Offset(50f, 50f),
                    androidx.compose.ui.geometry.Offset(100f, 120f)
                ),
                strokeWidth = 6f
            )
            val base64 = com.example.ui.screens.exportStrokesHighResolutionBase64(listOf(stroke))
            assertTrue("Exported Base64 should not be empty", base64.isNotBlank())

            // Test stroke persistence and undo/redo in ViewModel
            viewModel.addCanvasStroke(stroke)
            assertEquals(1, viewModel.canvasStrokes.value.size)
            viewModel.undoStroke()
            assertEquals(0, viewModel.canvasStrokes.value.size)
            viewModel.redoStroke()
            assertEquals(1, viewModel.canvasStrokes.value.size)

            // Test OCR pipeline (ADR 0007: sem chave deve falhar explicitamente em vez de devolver frase falsa)
            val ocrResult = manager.performHandwritingOcr(base64, LLMConfig(geminiApiKey = ""))
            assertTrue(ocrResult.isFailure)

            // Test Writing Analysis pipeline com texto explícito contendo erro
            val sampleWithError = "Oggi vado a scuola con molta fretta perche o dimenticato il libro sul tavolo della mia casa."
            val analysisResult = manager.analyzeWriting(
                sampleWithError,
                LLMConfig(geminiApiKey = ""),
                targetLanguageCode = "it-IT"
            )
            assertTrue(analysisResult.isSuccess)
            val analysis = analysisResult.getOrNull()
            assertNotNull(analysis)
            assertTrue("Should detect verb avere error 'o dimenticato'", analysis!!.corrections.any { it.originalSnippet.contains("o dimenticato") || it.correctedSnippet.contains("ho") })
            assertTrue("Should include style advices", analysis.styleAdvices.isNotEmpty())

            // Test ViewModel state
            viewModel.updateWritingDraftText("Testo di prova")
            assertEquals("Testo di prova", viewModel.writingDraftText.value)
            viewModel.runWritingAnalysis("o dimenticato il libro")
            assertNotNull(viewModel.writingDraftText.value)
        } finally {
            viewModel.clearForTest()
            langSettings.resetForTest()
        }
    }

    @Test
    fun `verify WritingLabViewModel analysis of consolidated text and ruled lines toggle`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val langSettings = com.example.core.language.StudyLanguageSettings.getInstance(app)
        langSettings.setTargetLanguage("it-IT")
        val labViewModel = com.example.ui.screens.WritingLabViewModel(app)
        try {
            assertTrue(labViewModel.showRuledLines.value)
            labViewModel.toggleRuledLines()
            org.junit.Assert.assertFalse(labViewModel.showRuledLines.value)

            labViewModel.setFocusMode(com.example.ui.screens.WritingFocusMode.CANVAS_FOCUSED)
            assertEquals(com.example.ui.screens.WritingFocusMode.CANVAS_FOCUSED, labViewModel.focusMode.value)

            // Test analyzeConsolidatedText
            val result = labViewModel.analyzeConsolidatedTextDirect("Io o mangiato la pizza perchè avevo fame.", LLMConfig(geminiApiKey = ""))
            assertNotNull(result)
            assertTrue("Analysis should identify grammar corrections", result!!.corrections.isNotEmpty())
            assertTrue("Analysis should include style advices", result.styleAdvices.isNotEmpty())
        } finally {
            labViewModel.clearForTest()
            langSettings.resetForTest()
        }
    }

    @Test
    fun `verify ParetoCalculator 80-20 coverage calculation`() {
        val sampleText = """
            Oggi vado a scuola con molta fretta perche o dimenticato il libro sul tavolo della mia casa.
            La casa e grande e la scuola e lontana. Vado a scuola ogni giorno con il mio amico.
        """.trimIndent()

        val pareto = com.example.data.ParetoCalculator.calculate(sampleText)
        assertTrue("Should count multiple words", pareto.totalTokens > 15)
        assertTrue("Unique lemas should be detected", pareto.uniqueLemmasCount > 5)
        assertTrue("Top 20 count should be at least 1", pareto.paretoTop20Count >= 1)
        assertTrue("Coverage percent should be positive", pareto.paretoCoveragePercent > 0.0)
        assertTrue("Highlights list should not be empty", pareto.paretoHighlightLemmas.isNotEmpty())

        val firstToken = pareto.lemmas.first()
        assertTrue("First token occurrences should be >= 1", firstToken.occurrences >= 1)
        assertTrue("First token should be marked essential", firstToken.isParetoEssential)
    }

    @Test
    fun `verify SpacedRepetitionEngine 3+2 stages progression and room integration`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = LexiCageDatabase.getInstance(context)
        val engine = com.example.data.SpacedRepetitionEngine(db)

        val words = listOf("andare", "parlare", "vedere", "sapere", "capire")
        val registered = engine.registerExtractedLemmas(
            documentoId = "doc_test_engine",
            documentName = "EngineTestDoc.txt",
            words = words,
            targetLanguage = "it-IT"
        )
        assertEquals(5, registered.size)

        val testLema = registered.first()
        db.lemaDao().updateRetentionState(testLema.id, 0)
        val freshLema = db.lemaDao().getLemaComVariacoesById(testLema.id)!!.lema
        assertEquals(0, freshLema.retentionState) // Starts at 0 (Nova)

        // Advance: 0 -> 1 (Revisão 1)
        val stage1 = engine.advanceRetention(testLema.id)
        assertEquals(1, stage1)

        // Advance: 1 -> 2 (Revisão 2)
        val stage2 = engine.advanceRetention(testLema.id)
        assertEquals(2, stage2)

        // Advance: 2 -> 3 (Saturado na escala canônica 0..3 / Dominada)
        val stage3 = engine.advanceRetention(testLema.id)
        assertEquals(3, stage3)

        // Avanços subsequentes mantêm teto canônico = 3
        val stage4 = engine.advanceRetention(testLema.id)
        assertEquals(3, stage4)

        val stage5 = engine.advanceRetention(testLema.id)
        assertEquals(3, stage5)

        // Fail recall -> drops back to 1 (Revisão 1)
        val resetStage = engine.failRetention(testLema.id)
        assertEquals(1, resetStage)

        // Verify Daily Target Slots (3+2 daily mix, up to 5 items)
        val dailySlots = engine.getDailyTargetSlots(5)
        assertTrue("Daily target slots should not exceed 5", dailySlots.size <= 5)
        assertTrue("Should include the word currently in review", dailySlots.any { it.lema.id == testLema.id })

        // Verify Retention Stats
        val stats = engine.getRetentionStats()
        assertTrue("Total count should be positive", stats.totalCount >= 5)
        assertTrue("Should have at least 1 in review", stats.emRevisaoCount >= 1)
    }

    @Test
    fun `verify VoiceConversationManager and offline Room persistence with lexical cage`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val langSettings = com.example.core.language.StudyLanguageSettings.getInstance(app)
        langSettings.setTargetLanguage("it-IT")
        val labViewModel = com.example.ui.screens.WritingLabViewModel(app)
        try {
            // 1. Persist extracted lemmas offline into Room
            val savedLemmas = labViewModel.persistDraftLemmasToRoomDirect(
                text = "Oggi vado a scuola e vedo la grande casa.",
                documentoId = "doc_offline_lab",
                documentName = "Lab Offline"
            )
            assertTrue("Should persist extracted lemmas into Room", savedLemmas.isNotEmpty())

            // 2. Simulate voice input through VoiceConversationManager and verify real-time lexical cage interaction
            val matched = labViewModel.processVoiceInputDirect("Io vado a scuola nella casa", appendToDraft = true)
            assertTrue("Spoken words matching Room lemmas should trigger lexical cage", matched.isNotEmpty())
            assertTrue("Matched cage lemmas state should update", labViewModel.matchedCageLemmas.value.contains("scuola") || labViewModel.matchedCageLemmas.value.contains("casa"))
            assertTrue("Retention state of matched lemma should advance to at least 1", matched.first().retentionState >= 1)

            // 3. Test VoiceConversationManager direct transcript state
            labViewModel.voiceConversationManager.processSpokenInput("Parlare italiano ogni giorno")
            assertEquals("Parlare italiano ogni giorno", labViewModel.voiceConversationManager.lastRecognizedText.value)
        } finally {
            labViewModel.clearForTest()
            langSettings.resetForTest()
        }
    }

    @Test
    fun `verify PluginRegistry lifecycle LexiPluginContract and LexiCoreBridge SharedFlow`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = LexiCageDatabase.getInstance(context)
        val engine = com.example.data.SpacedRepetitionEngine(db)
        val registry = com.example.data.PluginRegistry(context)
        com.example.ui.screens.bindPluginRegistryUIContracts(registry)

        // Verify all plugins exist in the catalog and implement LexiPluginContract
        val catalog = registry.plugins.value
        assertEquals("Catalog should contain all modular plugins and connectors", com.example.data.PluginRegistry.DEFAULT_CATALOG.size, catalog.size)
        catalog.forEach { descriptor ->
            assertNotNull("Every plugin must have a registered LexiPluginContract", registry.getContract(descriptor.id))
        }

        // Create LexiCoreBridge connected to SpacedRepetitionEngine & Room DB
        val bridge = com.example.data.LexiCoreBridge(
            lemmas = emptyList(),
            dailySlots = emptyList(),
            currentLanguage = com.example.data.AppLanguage.PT,
            activeTargetLanguage = "it-IT",
            spacedRepetitionEngine = engine
        )

        // Install Flashcards 3+2 and Obsidian Vault
        registry.installPluginImmediate(com.example.data.PluginRegistry.PLUGIN_FLASHCARDS, bridge)
        registry.installPluginImmediate(com.example.data.PluginRegistry.PLUGIN_OBSIDIAN_VAULT, bridge)
        val installed = registry.getInstalledPlugins()
        val available = registry.getAvailablePlugins()
        assertTrue(installed.any { it.id == com.example.data.PluginRegistry.PLUGIN_FLASHCARDS })
        assertTrue(installed.any { it.id == com.example.data.PluginRegistry.PLUGIN_OBSIDIAN_VAULT })
        assertEquals(com.example.data.PluginRegistry.DEFAULT_CATALOG.size, installed.size + available.size)

        // Initialize installed plugins (as done during MainActivity initialization)
        val initializedIds = registry.initializeInstalledPlugins(bridge)
        assertTrue(initializedIds.contains(com.example.data.PluginRegistry.PLUGIN_FLASHCARDS))
        assertTrue(registry.isPluginInitialized(com.example.data.PluginRegistry.PLUGIN_FLASHCARDS))

        // Verify reactive extraction and 3+2 stage progression through LexiCoreBridge SharedFlow
        val extracted = bridge.extractLemmasReactive("Artigo Sicília", listOf("crepuscolo", "astrolabio", "giardino"))
        assertEquals(3, extracted.size)
        val lastExtractedEvent = bridge.events.first()
        assertTrue(lastExtractedEvent is com.example.data.LexiPluginEvent.OnLemmaExtracted)

        val newStage = bridge.advanceRetentionReactive(extracted.first().id)
        assertTrue("Stage should advance in Room DB", newStage >= 1)
        val lastRetentionEvent = bridge.events.first()
        assertTrue(lastRetentionEvent is com.example.data.LexiPluginEvent.OnRetentionChanged)

        // Verify pin / unpin overflow control
        val flashcardsBeforePin = registry.plugins.value.first { it.id == com.example.data.PluginRegistry.PLUGIN_FLASHCARDS }
        assertTrue(flashcardsBeforePin.isPinnedToTopBar)
        registry.togglePinToTopBar(com.example.data.PluginRegistry.PLUGIN_FLASHCARDS)
        val flashcardsAfterUnpin = registry.plugins.value.first { it.id == com.example.data.PluginRegistry.PLUGIN_FLASHCARDS }
        org.junit.Assert.assertFalse(flashcardsAfterUnpin.isPinnedToTopBar)

        // Open and close plugin workspace
        registry.openPluginWorkspace(com.example.data.PluginRegistry.PLUGIN_FLASHCARDS)
        assertEquals(com.example.data.PluginRegistry.PLUGIN_FLASHCARDS, registry.activePluginWorkspaceId.value)

        // Uninstall closes active workspace and reverts status to Disponível
        registry.uninstallPlugin(com.example.data.PluginRegistry.PLUGIN_FLASHCARDS, bridge)
        org.junit.Assert.assertNull(registry.activePluginWorkspaceId.value)
        org.junit.Assert.assertFalse(registry.isPluginInitialized(com.example.data.PluginRegistry.PLUGIN_FLASHCARDS))
    }

    @Test
    fun `verify Vocabolario Room entities FTS and tier calculation`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = LexiCageDatabase.getInstance(context)
        val vocabolarioDao = db.vocabolarioDao()

        // 1. Seed items with different tiers, favorites, and difficult flags
        val sampleItems = listOf(
            com.example.data.local.VocabolarioItemEntity(
                id = "voc_tempo",
                lemma = "tempo",
                translationPt = "tempo, clima",
                pos = "sostantivo",
                genderPlural = "m. (pl. tempi)",
                ipa = "/ˈtɛm.po/",
                levelTemple = "Templo 1 (A1)",
                exampleSentenceIt = "Il tempo vola quando parliamo in italiano.",
                exampleSentencePt = "O tempo voa quando falamos em italiano.",
                isFavorite = true,
                isDifficult = false,
                frequencyRank = 1,
                masteryCount = 4
            ),
            com.example.data.local.VocabolarioItemEntity(
                id = "voc_andare",
                lemma = "andare",
                translationPt = "ir, caminhar",
                pos = "verbo",
                genderPlural = "v. irreg.",
                ipa = "/anˈda.re/",
                levelTemple = "Templo 1 (A1)",
                exampleSentenceIt = "Vado al bar per un caffè espresso.",
                exampleSentencePt = "Vou ao bar tomar um café expresso.",
                isFavorite = false,
                isDifficult = true,
                frequencyRank = 2,
                masteryCount = 3
            ),
            com.example.data.local.VocabolarioItemEntity(
                id = "voc_crepuscolo",
                lemma = "crepuscolo",
                translationPt = "crepúsculo, entardecer",
                pos = "sostantivo",
                genderPlural = "m. (pl. crepuscoli)",
                ipa = "/kreˈpus.ko.lo/",
                levelTemple = "Templo 3 (B1)",
                exampleSentenceIt = "Al crepuscolo saliamo sul colle.",
                exampleSentencePt = "Ao crepúsculo subimos a colina.",
                isFavorite = true,
                isDifficult = true,
                frequencyRank = 45,
                masteryCount = 0
            )
        )

        vocabolarioDao.insertAll(sampleItems)
        val count = vocabolarioDao.countTotal()
        assertEquals(3, count)

        // 2. Query stats and compute VocabolarioTier
        val stats = vocabolarioDao.getStats()
        assertEquals(3, stats.totalCount)
        assertEquals(2, stats.favoritesCount)
        assertEquals(2, stats.difficultCount)
        assertEquals(2, stats.masteredCount)

        val tier = stats.calculateTier()
        assertNotNull(tier)
        assertEquals(com.example.model.VocabolarioTier.NOVIZIO, tier)

        // 3. Test toggle favorite and difficult
        vocabolarioDao.toggleFavorite("voc_andare")
        val updatedAndare = vocabolarioDao.getById("voc_andare")
        assertTrue(updatedAndare!!.isFavorite)

        // 4. Test like search
        val found = vocabolarioDao.searchLike(
            query = "tempo",
            posFilter = "Todos",
            templeFilter = "Todos",
            onlyFavorites = false,
            onlyDifficult = false
        )
        assertNotNull(found)
    }

    @Test
    fun `verify Imitazione speech service phonetic matching and event emission`() = runBlocking {
        // 1. Evaluate identical phonetic match (100% expected)
        val perfectMatch = com.example.speech.PhoneticComparisonEngine.evaluateMatch(
            spokenText = "La grande casa di San Lorenzo custodiva secoli di storia.",
            referenceText = "La grande casa di San Lorenzo custodiva secoli di storia.",
            referenceIpa = "/la ˈɡran.de ˈka.za/"
        )
        assertEquals(100, perfectMatch.score)
        assertTrue(perfectMatch.isPerfect)
        assertEquals(50, perfectMatch.earnedXp)

        // 2. Evaluate close match with gemination handling
        val closeMatch = com.example.speech.PhoneticComparisonEngine.evaluateMatch(
            spokenText = "La grande cassa di San Lorenzo custodiva secoli di storia",
            referenceText = "La grande casa di San Lorenzo custodiva secoli di storia.",
            referenceIpa = "/la ˈɡran.de ˈka.za/"
        )
        assertTrue("Close match should score >= 75%", closeMatch.score >= 75)
        assertTrue(closeMatch.isAcceptable)

        // 3. Test LexiCoreBridge evaluation and domain event emission
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = LexiCageDatabase.getInstance(context)
        val engine = com.example.data.SpacedRepetitionEngine(db)
        val bridge = com.example.data.LexiCoreBridge(
            lemmas = emptyList(),
            dailySlots = emptyList(),
            currentLanguage = com.example.data.AppLanguage.PT,
            spacedRepetitionEngine = engine
        )

        var eventReceived: com.example.data.LexiPluginEvent.OnPronunciationEvaluated? = null
        val job = this.launch {
            bridge.events.collect { event ->
                if (event is com.example.data.LexiPluginEvent.OnPronunciationEvaluated) {
                    eventReceived = event
                }
            }
        }

        val evalResult = bridge.evaluatePronunciation(
            spokenText = "Don Fabrizio andava avanti",
            referenceText = "Don Fabrizio andava avanti e indietro lungo la biblioteca.",
            referenceIpa = "/don faˈbrit.tsjo/"
        )
        assertTrue(evalResult.score > 0)
        kotlinx.coroutines.delay(50)
        assertNotNull("Should emit OnPronunciationEvaluated over SharedFlow", eventReceived)
        assertEquals("Don Fabrizio andava avanti e indietro lungo la biblioteca.", eventReceived?.reference)
        job.cancel()
    }

    @Test
    fun `verify SpeechManager hands-free lifecycle and AI processing coordination`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val speechManager = com.example.speech.SpeechManager(context)

        // Ensure hands-free can be enabled and disabled cleanly
        speechManager.setHandsFree(true) { /* spoken */ }
        speechManager.notifyAiProcessing(true)
        speechManager.speak("Risposta AI di test")
        speechManager.stopSpeaking()
        speechManager.notifyAiProcessing(false)
        speechManager.setHandsFree(false) { }
        speechManager.destroy()
    }

    @Test
    fun `verify LLMConfig persistence in BaseViewModel`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val prefs = app.getSharedPreferences("lexicage_llm_prefs", Context.MODE_PRIVATE)

        // Seed with legacy/deprecated model to verify auto-migration (ADR 0007 + ADR 0012)
        prefs.edit()
            .putString("gemini_selected_model", "gemini-2.0-flash")
            .putString("gemini_api_key", "AIzaSyTestApiKey1234567890")
            .apply()

        val viewModel = com.example.ui.BaseViewModel(app)
        try {
            val loadedConfig = viewModel.llmConfig.value

            // Verify key is loaded and deprecated model is migrated to DEFAULT_GEMINI_FALLBACK_MODEL
            assertEquals("AIzaSyTestApiKey1234567890", loadedConfig.geminiApiKey)
            assertEquals(com.example.data.llm.LLMManager.DEFAULT_GEMINI_FALLBACK_MODEL, loadedConfig.geminiSelectedModel)

            // Verify update persists via LlmSettingsRepository (with encrypted key storage - ADR 0010)
            viewModel.updateGeminiApiKey("AIzaSyNewKeyUpdated999")
            viewModel.selectGeminiModel("gemini-2.5-flash")

            val reloaded = com.example.data.llm.LlmSettingsRepository.load(app)
            assertNotNull(reloaded)
            assertEquals("AIzaSyNewKeyUpdated999", reloaded!!.geminiApiKey)
            assertEquals("gemini-2.5-flash", reloaded.geminiSelectedModel)
        } finally {
            viewModel.clearForTest()
        }
    }
}




