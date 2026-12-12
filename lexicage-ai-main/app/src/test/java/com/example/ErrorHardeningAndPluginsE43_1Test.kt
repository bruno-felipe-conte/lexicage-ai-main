package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.LexiCoreBridge
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.llm.FallbackChain
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LlmBackend
import com.example.data.llm.LlmCircuitBreaker
import com.example.data.llm.LlmError
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.model.Tier
import com.example.ui.BaseViewModel
import com.example.ui.screens.ActivePluginWorkspaceModal
import com.example.ui.screens.plugins.FSRSFlashcardsWorkspace
import com.example.ui.screens.plugins.GradedStorytellerWorkspace
import com.example.ui.screens.plugins.SocraticCageRoleplayWorkspace
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.ux.ChatDraftStore
import com.example.ui.ux.ConnectivityStatusObserver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ErrorHardeningAndPluginsE43_1Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        AppErrorReporter.clearAll()
    }

    @After
    fun tearDown() {
        AppErrorReporter.clearAll()
    }

    private fun sampleLemmas(): List<LemmaItem> = listOf(
        LemmaItem(
            id = "tempo_1",
            lemma = "tempo",
            pos = "Sostantivo",
            translation = "tempo",
            textShare = 1.5,
            globalUtility = 80,
            priorityScore = 60.0,
            tier = Tier.ESSENTIAL,
            retentionState = 1,
            variations = emptyList(),
            exampleSentence = "Il tempo vola."
        ),
        LemmaItem(
            id = "casa_2",
            lemma = "casa",
            pos = "Sostantivo",
            translation = "casa",
            textShare = 1.4,
            globalUtility = 85,
            priorityScore = 65.0,
            tier = Tier.ESSENTIAL,
            retentionState = 0,
            variations = emptyList(),
            exampleSentence = "La mia casa è calma."
        )
    )

    // ------------------------------------------------------------------
    // 1. RF-97: LlmCircuitBreaker HALF_OPEN single-probe + FallbackChain exception safety
    // ------------------------------------------------------------------

    @Test
    fun circuitBreaker_halfOpenAllowsSingleProbe_andFallbackChainCatchesUnexpectedBackendCrash() = runTest {
        var nowMs = 1_000L
        val cb = LlmCircuitBreaker(
            failureThreshold = 2,
            cooldownMs = 30_000L,
            clock = { nowMs }
        )

        cb.recordFailure("gemini", LlmError.Timeout)
        cb.recordFailure("gemini", LlmError.Http(503, "Down"))
        assertEquals(LlmCircuitBreaker.CircuitState.OPEN, cb.stateOf("gemini"))
        assertFalse(cb.canAttempt("gemini"))

        // Avança cooldown -> entra em HALF_OPEN liberando exatamente 1 sonda
        nowMs += 30_000L
        assertTrue(cb.canAttempt("gemini"))
        assertFalse(cb.canAttempt("gemini"))

        // Falha na sonda reabre imediatamente o circuito e reseta cooldown
        cb.recordFailure("gemini", LlmError.Http(500, "Still down"))
        assertEquals(LlmCircuitBreaker.CircuitState.OPEN, cb.stateOf("gemini"))
        assertFalse(cb.canAttempt("gemini"))

        // Novo ciclo até HALF_OPEN -> cliente 401 libera nova sonda sem reabrir o circuito
        nowMs += 30_000L
        assertTrue(cb.canAttempt("gemini"))
        cb.recordFailure("gemini", LlmError.Auth)
        assertEquals(LlmCircuitBreaker.CircuitState.HALF_OPEN, cb.stateOf("gemini"))
        assertTrue(cb.canAttempt("gemini"))

        // FallbackChain captura exceção inesperada (RuntimeException) de backend e avança ao fallback
        val crashingPrimary = object : LlmBackend {
            override val id = "gemini"
            override val isOnline = true
            override fun isConfigured(cfg: LLMConfig) = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult {
                throw IllegalStateException("Unexpected JSON engine crash")
            }
            override suspend fun stream(req: LlmRequest, cfg: LLMConfig, onDelta: (String) -> Unit): LlmResult {
                throw IllegalStateException("Unexpected stream crash")
            }
        }
        val healthyFallback = object : LlmBackend {
            override val id = "custom"
            override val isOnline = true
            override fun isConfigured(cfg: LLMConfig) = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult =
                LlmResult.Ok("Tutto bene!", "custom-recovered")
            override suspend fun stream(req: LlmRequest, cfg: LLMConfig, onDelta: (String) -> Unit): LlmResult {
                onDelta("Tutto bene!")
                return LlmResult.Ok("Tutto bene!", "custom-recovered")
            }
        }
        val chainCb = LlmCircuitBreaker(failureThreshold = 1, cooldownMs = 30_000L, clock = { nowMs })
        val chain = FallbackChain(
            backends = mapOf("gemini" to crashingPrimary, "custom" to healthyFallback),
            isOnlineProvider = { true },
            circuitBreaker = chainCb
        )
        val res = chain.run(
            req = LlmRequest(system = "sys", turns = listOf("user" to "ciao")),
            cfg = LLMConfig(),
            order = listOf("gemini", "custom")
        )
        assertTrue(res is LlmResult.Ok)
        assertEquals(LlmCircuitBreaker.CircuitState.OPEN, chainCb.stateOf("gemini"))
    }

    // ------------------------------------------------------------------
    // 2. RF-97: ConnectivityStatusObserver cold-start offline & ChatDraftStore safety
    // ------------------------------------------------------------------

    @Test
    fun connectivityObserver_reportsOfflineWhenNoActiveNetworkAndFlagFalse() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val shadowCm = org.robolectric.Shadows.shadowOf(cm)
        shadowCm.clearAllNetworks()
        @Suppress("DEPRECATION")
        shadowCm.setActiveNetworkInfo(null)

        val offlineObserver = ConnectivityStatusObserver(
            context = context,
            assumeOnlineWhenNoActiveNetwork = false
        )
        assertFalse(offlineObserver.isOnline.value)
        offlineObserver.stop()

        val testObserver = ConnectivityStatusObserver(context = context)
        assertTrue(testObserver.isOnline.value)
        testObserver.stop()

        val draftStore = ChatDraftStore(context)
        draftStore.clearAll()
        draftStore.saveDraft("conv_safe", "Buon giorno")
        assertEquals("Buon giorno", draftStore.getDraft("conv_safe"))
        draftStore.clearAll()
        assertEquals("", draftStore.getDraft("conv_safe"))
    }

    // ------------------------------------------------------------------
    // 3. RF-97: BaseViewModel.stopGeneration tolerates throwing audio callback
    // ------------------------------------------------------------------

    @Test
    fun baseViewModel_stopGeneration_reportsAudioCallbackErrorAndDoesNotThrow() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val store = androidx.lifecycle.ViewModelStore()
        val viewModel = BaseViewModel(app)
        store.put("e43_1_test_vm", viewModel)
        try {
            viewModel.stopGeneration(onStopAudio = {
                throw IllegalStateException("Audio stop callback simulated error")
            })
            assertTrue(
                AppErrorReporter.events.value.any { it.code == "ERR-STOP-AUDIO" }
            )
        } finally {
            store.clear()
        }
    }

    // ------------------------------------------------------------------
    // 4. RF-98: ActivePluginWorkspaceModal exibe pill offline reativa via LexiCoreBridge
    // ------------------------------------------------------------------

    @Test
    fun activePluginWorkspaceModal_showsAndHidesOfflinePillReactively() {
        val onlineState = MutableStateFlow(false)
        val bridge = LexiCoreBridge(
            lemmas = sampleLemmas(),
            dailySlots = sampleLemmas(),
            currentLanguage = AppLanguage.PT,
            isDeviceOnlineState = onlineState
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ActivePluginWorkspaceModal(
                    pluginId = "graded_storyteller",
                    bridge = bridge,
                    currentTheme = ThemeConfig.Default,
                    onClose = {}
                )
            }
        }

        composeRule.onNodeWithTag("plugin_offline_status_pill").assertIsDisplayed()

        composeRule.runOnUiThread {
            onlineState.value = true
        }
        composeRule.waitForIdle()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("plugin_offline_status_pill").fetchSemanticsNodes().size
        )
    }

    // ------------------------------------------------------------------
    // 5. RF-98: Workspaces IA sincronizados reportam falha e mantêm UI recuperada
    // ------------------------------------------------------------------

    @Test
    fun gradedStoryteller_reportsFallbackAndResetsLoadingOnFailure() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sharedLlm = LLMManager(context)
        val bridge = LexiCoreBridge(
            lemmas = sampleLemmas(),
            dailySlots = sampleLemmas(),
            currentLanguage = AppLanguage.PT,
            sharedLlmManager = sharedLlm
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                GradedStorytellerWorkspace(
                    bridge = bridge,
                    currentTheme = ThemeConfig.Default
                )
            }
        }

        composeRule.onNodeWithTag("button_generate_graded_story").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("graded_storyteller_status_notice")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("graded_storyteller_status_notice").assertIsDisplayed()
        assertTrue(
            AppErrorReporter.events.value.any { it.code.startsWith("ERR-PLUGIN-STORYTELLER") }
        )
    }

    @Test
    fun socraticRoleplay_reportsFallbackAndResetsLoadingOnFailure() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sharedLlm = LLMManager(context)
        val bridge = LexiCoreBridge(
            lemmas = sampleLemmas(),
            dailySlots = sampleLemmas(),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "it-IT",
            sharedLlmManager = sharedLlm
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                SocraticCageRoleplayWorkspace(
                    bridge = bridge,
                    currentTheme = ThemeConfig.Default
                )
            }
        }

        composeRule.onNodeWithTag("socratic_cage_input").performTextInput("Buonasera!")
        composeRule.onNodeWithTag("button_socratic_send").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("socratic_status_notice")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("socratic_status_notice").assertIsDisplayed()
        assertTrue(
            AppErrorReporter.events.value.any { it.code.startsWith("ERR-PLUGIN-SOCRATIC") }
        )
    }

    // ------------------------------------------------------------------
    // 6. RF-98: FSRSFlashcardsWorkspace respeita ReducedMotion sem regressão
    // ------------------------------------------------------------------

    @Test
    fun fsrsFlashcards_worksSmoothlyWithReducedMotionEnabled() {
        val bridge = LexiCoreBridge(
            lemmas = sampleLemmas(),
            dailySlots = sampleLemmas(),
            currentLanguage = AppLanguage.PT,
            activeTargetLanguage = "it-IT"
        )

        composeRule.setContent {
            MyApplicationTheme(
                themeConfig = ThemeConfig.Default,
                reducedMotion = true,
                hapticsEnabled = false
            ) {
                FSRSFlashcardsWorkspace(
                    bridge = bridge,
                    theme = ThemeConfig.Default
                )
            }
        }

        composeRule.onNodeWithTag("fsrs_interactive_flashcard").assertIsDisplayed()
        composeRule.onNodeWithTag("fsrs_interactive_flashcard").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_fsrs_good").assertIsDisplayed()
    }
}
