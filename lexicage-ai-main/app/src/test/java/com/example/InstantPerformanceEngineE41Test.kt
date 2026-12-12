package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.down
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.VocabularyRepository
import com.example.data.audio.TtsAudioCache
import com.example.data.cache.CachedLemmaItem
import com.example.data.cache.LemmaCacheManager
import com.example.data.diagnostics.AppMetricsTracker
import com.example.data.diagnostics.MetricCategory
import com.example.data.llm.ContextBudgetProfile
import com.example.data.llm.ContextPackBuilder
import com.example.data.local.Documento
import com.example.data.local.Lema
import com.example.data.local.LexiCageDatabase
import com.example.model.ChatMessage
import com.example.model.FSRSRating
import com.example.model.LemmaItem
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.ui.BaseViewModel
import com.example.ui.ConversaScreen
import com.example.ui.LexicoScreen
import com.example.ui.perf.OptimisticQueueController
import com.example.ui.perf.computeNextProgressiveWindowSize
import com.example.ui.perf.intentPrefetch
import com.example.ui.perf.shouldExpandProgressiveWindow
import com.example.ui.screens.WritingLabViewModel
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.lexiShimmer
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class InstantPerformanceEngineE41Test {

    @get:Rule
    val composeRule = createComposeRule()

    private fun testLemmaItem(
        id: String,
        lemma: String,
        translation: String,
        retentionState: Int = 1,
        dueAt: Long = 0L,
        exampleSentence: String = ""
    ) = LemmaItem(
        id = id,
        lemma = lemma,
        pos = "Sostantivo",
        translation = translation,
        textShare = 1.0,
        globalUtility = 80,
        priorityScore = 80.0,
        tier = Tier.ESSENTIAL,
        retentionState = retentionState,
        variations = emptyList(),
        exampleSentence = exampleSentence,
        dueAt = dueAt
    )

    @Test
    fun rf81_optimisticQueueController_advancesFrame0_blocksDoubleClick_andRollsBackOnError() {
        val controller = OptimisticQueueController()
        val items = listOf(
            testLemmaItem(id = "l1", lemma = "ciao", translation = "olá"),
            testLemmaItem(id = "l2", lemma = "grazie", translation = "obrigado")
        )

        assertTrue(controller.tryAdvance("l1"))
        assertFalse("Segundo toque no mesmo item em voo deve ser bloqueado", controller.tryAdvance("l1"))
        val afterAdvance = controller.filterVisible(items) { it.id }
        assertEquals(listOf("l2"), afterAdvance.map { it.id })

        controller.rollback("l1")
        val afterRollback = controller.filterVisible(items) { it.id }
        assertEquals(listOf("l1", "l2"), afterRollback.map { it.id })

        assertTrue(controller.tryAdvance("l1"))
        controller.markSettled("l1")
        controller.reconcile(setOf("l2"))
        assertTrue(controller.dismissedIds.isEmpty())
    }

    @Test
    fun rf81_baseViewModel_reconcilesOptimisticChatBubbleByUuidWithoutDuplication() {
        val optimistic = ChatMessage(
            id = "uuid-e41-1",
            text = "Buongiorno!",
            sender = MessageSender.USER,
            timestamp = 1000L
        )
        val pendingOnly = BaseViewModel.mergeOptimisticMessages(
            persistedMessages = emptyList(),
            activeConversaId = "conv_1",
            optimisticPairs = listOf("conv_1" to optimistic)
        )
        assertEquals(1, pendingOnly.size)
        assertEquals("uuid-e41-1", pendingOnly.first().id)

        val persisted = listOf(optimistic.copy(timestamp = 1005L))
        val reconciled = BaseViewModel.mergeOptimisticMessages(
            persistedMessages = persisted,
            activeConversaId = "conv_1",
            optimisticPairs = listOf("conv_1" to optimistic)
        )
        assertEquals("Mensagem persistida com mesmo UUID não deve duplicar", 1, reconciled.size)
    }

    @Test
    fun rf82_ttsAudioCache_servesL1RamAfterDiskDelete_andTrimsCleanly() {
        val tempDir = Files.createTempDirectory("e41_tts_l1").toFile()
        try {
            val cache = TtsAudioCache(tempDir, maxSizeBytes = 1024L * 1024L)
            val key = TtsAudioCache.computeKey("parlare", 1.0f, locale = "it-IT")
            val payload = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
            val savedFile = cache.saveAudio(key, payload)

            assertTrue(cache.hasInMemory(key))
            assertTrue(savedFile.delete())
            assertFalse(savedFile.exists())

            val l1Bytes = cache.getAudioBytes(key)
            assertNotNull("Hit em L1 RAM deve responder mesmo sem tocar o disco", l1Bytes)
            assertArrayEquals(payload, l1Bytes)

            cache.trimMemory()
            assertFalse(cache.hasInMemory(key))
            assertNull(cache.getAudioBytes(key))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun rf82_lemmaCacheManager_servesL1RamHit_andClearsCleanly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // O singleton do banco sobrevive entre testes da mesma JVM e pode apontar para a pasta de
        // dados (já apagada) de um teste anterior: no Windows isso dá SQLITE_CANTOPEN. Usa o banco
        // em memória próprio para testes.
        com.example.data.cache.LemmaCacheDatabase.resetForTesting(context)
        LemmaCacheManager.resetForTesting()
        val manager = LemmaCacheManager.getInstance(context)
        manager.clearCache()

        val sample = listOf(CachedLemmaItem(lemma = "casa", pos = "NOUN", translation = "casa", count = 2))
        manager.putCachedLemmas("La casa è bella", "it", sample)

        val hit = manager.getCachedLemmas("La casa è bella", "it")
        assertNotNull(hit)
        assertEquals("casa", hit!!.first().lemma)
        assertTrue(manager.totalHits.value >= 1)

        manager.clearCache()
        LemmaCacheManager.resetForTesting()
        com.example.data.cache.LemmaCacheDatabase.resetForTesting()
    }

    @Test
    fun rf82_intentPrefetch_firesOnPressWithoutConsumingClick() {
        var prefetched by mutableIntStateOf(0)
        var clicked by mutableIntStateOf(0)

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .intentPrefetch("ciao") { prefetched += 1 }
                        .clickable { clicked += 1 }
                        .testTag("e41_prefetch_target")
                )
            }
        }

        val node = composeRule.onNodeWithTag("e41_prefetch_target")
        node.performTouchInput { down(center) }
        composeRule.waitForIdle()
        assertEquals("Press deve disparar prefetch antes do Release", 1, prefetched)
        assertEquals("Click ainda não deve ter ocorrido no Down", 0, clicked)

        node.performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals("Release deve completar o clique normalmente sem ser consumido", 1, clicked)
    }

    @Test
    fun rf83_lemaDaoGetLemaById_andVocabularyRepositoryFsrsPersistWithoutJoin() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = LexiCageDatabase.getInstance(context)
        try {
            db.documentoDao().insertDocumento(
                Documento(id = "doc_e41", nome = "E41", totalPalavras = 10, idiomaDetectado = "it-IT")
            )
            db.lemaDao().insertLema(
                Lema(
                    id = "lem_e41_1",
                    documentoId = "doc_e41",
                    lema = "andare",
                    classeGramatical = "VERB",
                    traducao = "ir",
                    fraseExemplo = "Devo andare via.",
                    fraseLacuna = "Devo [...] via.",
                    tier = "ESSENTIAL",
                    textShare = 1.2,
                    globalUtility = 90,
                    priorityScore = 90.0,
                    retentionState = 1,
                    dueAt = 0L,
                    language = "it-IT"
                )
            )
            val direct = db.lemaDao().getLemaById("lem_e41_1")
            assertNotNull(direct)
            assertEquals("andare", direct!!.lema)

            val repo = VocabularyRepository(context)
            val result = repo.reviewLemmaWithFsrsResult("lem_e41_1", FSRSRating.GOOD)
            assertTrue(result.isSuccess)
            val updated = db.lemaDao().getLemaById("lem_e41_1")!!
            assertTrue(updated.repetitions >= 1)
            assertTrue(updated.stability > 0.0)
        } finally {
            db.lemaDao().deleteLemasByDocumento("doc_e41")
        }
    }

    @Test
    fun rf83_writingLabViewModel_debouncesPareto200msWithoutBlockingDraftInput() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = WritingLabViewModel(app)
        try {
            vm.updateDraftText("casa nuova bellissima oggi studio molto bene")
            assertEquals("casa nuova bellissima oggi studio molto bene", vm.draftText.value)
            shadowOf(Looper.getMainLooper()).idleFor(350L, TimeUnit.MILLISECONDS)
            val deadline = System.currentTimeMillis() + 2_000L
            while (vm.paretoResult.value.totalTokens < 5 && System.currentTimeMillis() < deadline) {
                shadowOf(Looper.getMainLooper()).idleFor(50L, TimeUnit.MILLISECONDS)
                delay(25L)
            }
            assertTrue(vm.paretoResult.value.totalTokens >= 5)
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun rf83_appMetricsTracker_recordsSnapshotImmediatelyAndPersistsAsync() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppMetricsTracker.init(context)
        AppMetricsTracker.clearAll()
        AppMetricsTracker.awaitPendingWritesForTest()

        AppMetricsTracker.record(
            category = MetricCategory.SYSTEM,
            operation = "e41.optimistic.fsrs",
            durationMs = 4L,
            success = true,
            detail = "frame0"
        )
        assertEquals(1, AppMetricsTracker.summarySnapshot().totalSamples)
        AppMetricsTracker.awaitPendingWritesForTest()

        val logFile = File(context.filesDir, "diagnostics/metrics_log.jsonl")
        assertTrue(logFile.exists())
        assertTrue(logFile.readText(Charsets.UTF_8).contains("e41.optimistic.fsrs"))

        AppMetricsTracker.clearAll()
        AppMetricsTracker.awaitPendingWritesForTest()
    }

    @Test
    fun rf84_progressiveWindowState_expandsAt75Percent_andGeminiSwrPersistsWithoutSecrets() {
        assertFalse(shouldExpandProgressiveWindow(lastVisibleIndex = 10, currentWindowSize = 40, totalCount = 100))
        assertTrue(shouldExpandProgressiveWindow(lastVisibleIndex = 30, currentWindowSize = 40, totalCount = 100))
        assertFalse(shouldExpandProgressiveWindow(lastVisibleIndex = 99, currentWindowSize = 100, totalCount = 100))
        assertEquals(80, computeNextProgressiveWindowSize(40, 100, 40))

        val app = ApplicationProvider.getApplicationContext<Application>()
        val swrPrefs = app.getSharedPreferences(BaseViewModel.SWR_PREFS_NAME, Context.MODE_PRIVATE)
        swrPrefs.edit().clear().commit()

        val vm = BaseViewModel(app)
        try {
            val models = listOf("gemini-2.5-flash", "gemini-2.5-pro")
            vm.saveCachedGeminiModelsSwr(models, nowMs = 1_000_000L)

            assertEquals(models, vm.loadCachedGeminiModelsSwr())
            assertFalse(vm.isGeminiModelsSwrExpired(nowMs = 1_000_000L + 60_000L))
            assertTrue(vm.isGeminiModelsSwrExpired(nowMs = 1_000_000L + BaseViewModel.GEMINI_MODELS_SWR_TTL_MS + 1L))
            val rawPrefs = swrPrefs.all.values.joinToString()
            assertFalse("SWR nunca deve guardar chave de API", rawPrefs.contains("AIza"))
            swrPrefs.edit().clear().commit()
        } finally {
            vm.clearForTest()
        }
    }

    @Test
    fun rf84_gpuOnlyWaveform_andShimmer_andLexicoQuickReviewRenderSafely() {
        val sampleLemmas = listOf(
            testLemmaItem(
                id = "l1",
                lemma = "ciao",
                translation = "olá",
                retentionState = 1,
                dueAt = 0L,
                exampleSentence = "Ciao amico!"
            ),
            testLemmaItem(
                id = "l2",
                lemma = "tempo",
                translation = "tempo",
                retentionState = 1,
                dueAt = 0L,
                exampleSentence = "Che bel tempo!"
            )
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .lexiShimmer(
                                baseColor = ThemeConfig.Default.colors.border,
                                highlightColor = ThemeConfig.Default.colors.card
                            )
                            .testTag("e41_shimmer_probe")
                    )
                    LexicoScreen(
                        lemmas = sampleLemmas,
                        dailySlots = emptyList(),
                        theme = ThemeConfig.Default,
                        currentLanguage = AppLanguage.PT,
                        onSpeakText = {},
                        onConfirmReviewSuccess = {},
                        onConfirmReviewForgot = {},
                        onMarkMastered = {},
                        onRestoreLemma = {},
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        composeRule.onNodeWithTag("e41_shimmer_probe").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_review_banner").assertIsDisplayed()
        composeRule.onNodeWithText("ciao").assertIsDisplayed()

        // Fluxo Parte B: revelar resposta e clicar em "Lembrei" para avançar otimisticamente no frame 0 para "tempo"
        composeRule.onNodeWithTag("review_show_answer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("review_remembered_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("tempo").assertIsDisplayed()
    }

    @Test
    fun rf85_bilingualMirror_rendersInlineBlockSpeakButton_48dp_andRespectsAuditoryBlur() {
        val spokenTexts = mutableListOf<String>()
        val msg = ChatMessage(
            id = "ai_e41_blocks",
            text = "Ciao amico mio!\n\nAndiamo al bar insieme?",
            replyTranslation = "Olá meu amigo!\n\nVamos ao bar juntos?",
            sender = MessageSender.AI,
            timestamp = 2000L
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = listOf(msg),
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = { spokenTexts.add(it) },
                    onAskHint = {}
                )
            }
        }

        val btn0 = composeRule.onNodeWithTag("ai_block_speak_button_ai_e41_blocks_0", useUnmergedTree = true)
        val btn1 = composeRule.onNodeWithTag("ai_block_speak_button_ai_e41_blocks_1", useUnmergedTree = true)
        btn0.assertIsDisplayed()
        btn1.assertIsDisplayed()

        val bounds0 = btn0.getUnclippedBoundsInRoot()
        assertTrue("Botão 🔊 inline deve ter >= 48dp", bounds0.width >= 48.dp && bounds0.height >= 48.dp)

        btn1.performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("Andiamo al bar insieme?"), spokenTexts)

        // Ativar Foco Auditivo oculta o botão inline para não expor bloco sob desfoque
        // (toggle no sheet "Ferramentas da sessão", aberto pelo "+" do composer)
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auditory_focus_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_session_tools_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blurred_message_container_ai_e41_blocks", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("ai_block_speak_button_ai_e41_blocks_0", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
    }

    @Test
    fun rf86_cleanEmptyChatStart_andFirstTurnDocumentFriendHookPrompt() {
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = emptyList(),
                    isListening = true,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {}
                )
            }
        }

        // Waveform GPU-only ativo em isListening = true e zero bolhas fabricadas
        composeRule.onNodeWithTag("chat_waveform_recorder").assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("ai_bubble_welcome", useUnmergedTree = true).fetchSemanticsNodes().size
        )

        val pack = ContextPackBuilder.build(
            learnedWordsGlobal = listOf("ciao", "bello"),
            chatDocumentLemmas = listOf(
                testLemmaItem(id = "d1", lemma = "ponte", translation = "ponte"),
                testLemmaItem(id = "d2", lemma = "tramonto", translation = "pôr do sol")
            ),
            candidateLemmasDetected = emptyList(),
            frequentErrors = emptyList(),
            rollingSummary = "",
            recentHistory = emptyList(),
            documentContextBlock = "Oggi a Firenze abbiamo visto il Ponte Vecchio al tramonto.",
            documentTitle = "Viaggio a Firenze",
            targetLanguage = "it",
            budgetProfile = ContextBudgetProfile.CLOUD
        )
        assertTrue(
            "1º turno com documento deve ativar abertura calorosa de amigos com novidades",
            pack.systemInstruction.contains("1º TURNO") ||
                pack.conversationSystemInstruction.contains("1º TURNO")
        )
        assertTrue(pack.documentContextBlock.contains("Ponte Vecchio"))
    }
}
