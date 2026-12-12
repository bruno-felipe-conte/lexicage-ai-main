package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.core.study.DailyReviewReminderWorker
import com.example.data.StudyRhythmRepository
import com.example.data.StudyRhythmSnapshot
import com.example.data.llm.FallbackChain
import com.example.data.llm.LLMConfig
import com.example.data.llm.LlmBackend
import com.example.data.llm.LlmCircuitBreaker
import com.example.data.llm.LlmError
import com.example.data.llm.LlmRequest
import com.example.data.llm.LlmResult
import com.example.data.local.Documento
import com.example.model.ChatMessage
import com.example.model.LemmaItem
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.ConversaScreen
import com.example.ui.LexicoScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.ux.ChatDraftStore
import com.example.ui.ux.HapticStyle
import com.example.ui.ux.LexiHaptics
import com.example.ui.ux.UxSensoryPrefsRepository
import com.example.ui.ux.resolveReducedMotion
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class MasterPatternsE43Test {

    @get:Rule
    val composeRule = createComposeRule()

    // ------------------------------------------------------------------
    // 1. RF-95: LlmCircuitBreaker & FallbackChain
    // ------------------------------------------------------------------

    @Test
    fun circuitBreaker_opensOn3InfraFailures_recoversOnHalfOpenSuccess_andIgnoresAuth401() = runTest {
        var nowMs = 1_000L
        val cb = LlmCircuitBreaker(
            failureThreshold = 3,
            cooldownMs = 30_000L,
            clock = { nowMs }
        )

        // 401/Auth e 400 nunca devem abrir o circuito
        repeat(5) {
            cb.recordFailure("gemini", LlmError.Auth)
            cb.recordFailure("gemini", LlmError.Http(400, "Bad request"))
        }
        assertEquals(LlmCircuitBreaker.CircuitState.CLOSED, cb.stateOf("gemini"))
        assertTrue(cb.canAttempt("gemini"))

        // 3 falhas de infraestrutura (503 / Timeout) abrem o circuito
        cb.recordFailure("gemini", LlmError.Http(503, "Unavailable"))
        cb.recordFailure("gemini", LlmError.Timeout)
        assertEquals(LlmCircuitBreaker.CircuitState.CLOSED, cb.stateOf("gemini"))
        cb.recordFailure("gemini", LlmError.Http(500, "Server error"))
        assertEquals(LlmCircuitBreaker.CircuitState.OPEN, cb.stateOf("gemini"))
        assertFalse(cb.canAttempt("gemini"))

        // Após cooldown 30s transita para HALF_OPEN e permite sonda
        nowMs += 30_000L
        assertEquals(LlmCircuitBreaker.CircuitState.HALF_OPEN, cb.stateOf("gemini"))
        assertTrue(cb.canAttempt("gemini"))

        // Sucesso na sonda fecha o circuito
        cb.recordSuccess("gemini")
        assertEquals(LlmCircuitBreaker.CircuitState.CLOSED, cb.stateOf("gemini"))

        // Em FallbackChain, backend com circuito OPEN é pulado sem bloquear fallback
        var primaryCalls = 0
        var fallbackCalls = 0
        val primaryBackend = object : LlmBackend {
            override val id = "gemini"
            override val isOnline = true
            override fun isConfigured(cfg: LLMConfig) = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult {
                primaryCalls++
                return LlmResult.Fail(LlmError.Http(503, "Down"), id)
            }
            override suspend fun stream(req: LlmRequest, cfg: LLMConfig, onDelta: (String) -> Unit) = complete(req, cfg)
        }
        val fallbackBackend = object : LlmBackend {
            override val id = "custom"
            override val isOnline = true
            override fun isConfigured(cfg: LLMConfig) = true
            override suspend fun complete(req: LlmRequest, cfg: LLMConfig): LlmResult {
                fallbackCalls++
                return LlmResult.Ok("Ciao!", "custom-ok")
            }
            override suspend fun stream(req: LlmRequest, cfg: LLMConfig, onDelta: (String) -> Unit) = complete(req, cfg)
        }
        var chainTime = 1_000L
        val chainCb = LlmCircuitBreaker(failureThreshold = 2, cooldownMs = 30_000L, clock = { chainTime })
        val chain = FallbackChain(
            backends = mapOf("gemini" to primaryBackend, "custom" to fallbackBackend),
            isOnlineProvider = { true },
            circuitBreaker = chainCb
        )
        val req = LlmRequest(system = "sys", turns = listOf("user" to "hi"))
        val cfg = LLMConfig()

        chain.run(req, cfg, listOf("gemini"))
        chain.run(req, cfg, listOf("gemini"))
        assertEquals(2, primaryCalls)
        assertEquals(LlmCircuitBreaker.CircuitState.OPEN, chainCb.stateOf("gemini"))

        // Na 3ª chamada dentro do cooldown, não chama primaryBackend e vai direto ao fallback
        val res = chain.run(req, cfg, listOf("gemini", "custom"))
        assertTrue(res is LlmResult.Ok)
        assertEquals(2, primaryCalls)
        assertEquals(1, fallbackCalls)
    }

    // ------------------------------------------------------------------
    // 2. RF-94: ReducedMotion & LexiHaptics
    // ------------------------------------------------------------------

    @Test
    fun reducedMotionProvider_andSensoryPrefs_resolveCorrectly() {
        assertTrue(resolveReducedMotion(systemReduced = true, userOverride = null))
        assertFalse(resolveReducedMotion(systemReduced = false, userOverride = null))
        assertTrue(resolveReducedMotion(systemReduced = false, userOverride = true))
        assertFalse(resolveReducedMotion(systemReduced = true, userOverride = false))

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo = UxSensoryPrefsRepository(context)
        repo.clear()
        assertEquals(null, repo.state.value.reducedMotionOverride)
        assertTrue(repo.state.value.hapticsEnabled)

        repo.setReducedMotionOverride(true)
        repo.setHapticsEnabled(false)
        assertEquals(true, repo.state.value.reducedMotionOverride)
        assertFalse(repo.state.value.hapticsEnabled)

        // Seguro mesmo com view nula / desabilitado
        LexiHaptics.perform(null, HapticStyle.SUCCESS, enabled = true)
        repo.clear()
    }

    // ------------------------------------------------------------------
    // 3. RF-93: ChatDraftStore (isolamento por conversaId + clearAll)
    // ------------------------------------------------------------------

    @Test
    fun chatDraftStore_isolatesByConversaId_andClearsSafely() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = ChatDraftStore(context)
        store.clearAll()

        store.saveDraft("conv_a", "Buongiorno amico")
        store.saveDraft("conv_b", "Come va oggi?")

        assertEquals("Buongiorno amico", store.getDraft("conv_a"))
        assertEquals("Come va oggi?", store.getDraft("conv_b"))

        store.clearDraft("conv_a")
        assertEquals("", store.getDraft("conv_a"))
        assertEquals("Come va oggi?", store.getDraft("conv_b"))

        store.clearAll()
        assertEquals("", store.getDraft("conv_b"))
    }

    // ------------------------------------------------------------------
    // 4. RF-96: Quiet Hours & Retenção Sem Culpa (daysSinceLastStudy)
    // ------------------------------------------------------------------

    @Test
    fun quietHours_andDaysSinceLastStudy_behaveDeterministically() {
        assertTrue(StudyRhythmRepository.isWithinQuietHours(22, startHour = 22, endHour = 7))
        assertTrue(StudyRhythmRepository.isWithinQuietHours(2, startHour = 22, endHour = 7))
        assertTrue(StudyRhythmRepository.isWithinQuietHours(6, startHour = 22, endHour = 7))
        assertFalse(StudyRhythmRepository.isWithinQuietHours(7, startHour = 22, endHour = 7))
        assertFalse(StudyRhythmRepository.isWithinQuietHours(15, startHour = 22, endHour = 7))
        assertFalse(StudyRhythmRepository.isWithinQuietHours(21, startHour = 22, endHour = 7))

        assertTrue(StudyRhythmRepository.isWithinQuietHours(22, startHour = 22, endHour = 7))
        assertFalse(StudyRhythmRepository.isWithinQuietHours(19, startHour = 22, endHour = 7))

        val daysGap = StudyRhythmRepository.computeDaysSinceLastStudy(
            activeDays = setOf("2026-11-20", "2026-11-24"),
            referenceDayKey = "2026-11-28"
        )
        assertEquals(4, daysGap)
    }

    // ------------------------------------------------------------------
    // 5. RF-92, RF-93, RF-95, RF-96: UI Controls in ConversaScreen & LexicoScreen
    // ------------------------------------------------------------------

    @Test
    fun conversaScreen_showsStop_partialBadge_regenerate_edit_offlinePill_andContextExclusion() {
        var stopClicked = 0
        var regenerateClicked = 0
        var editedPair: Pair<String, String>? = null
        var excludeToggled = 0

        val doc = Documento(id = "doc_1", nome = "Il Gattopardo.txt", totalPalavras = 500, idiomaDetectado = "it-IT")
        val userMsg = ChatMessage(id = "u1", sender = MessageSender.USER, text = "Ciao tutor!")
        val aiMsg = ChatMessage(
            id = "a1",
            sender = MessageSender.AI,
            text = "Nel giardino antico il silenzio...",
            replyTranslation = "No jardim antigo o silêncio...",
            analysisStatus = "PARTIAL_INTERRUPTED"
        )

        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default, reducedMotion = true) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = listOf(userMsg, aiMsg),
                    isListening = false,
                    isHandsFree = false,
                    isGenerating = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {},
                    activeConversaId = "conv_e43",
                    activeDocument = doc,
                    targetLanguage = "it-IT",
                    activeSessionTargetLanguage = "it-IT",
                    isDeviceOnline = false,
                    excludeDocumentFromNextTurn = true,
                    onStopGeneration = { stopClicked++ },
                    onRegenerateLastResponse = { regenerateClicked++ },
                    onEditAndResubmitMessage = { id, txt -> editedPair = id to txt },
                    onToggleExcludeDocumentFromNextTurn = { excludeToggled++ }
                )
            }
        }

        composeRule.onNodeWithTag("offline_status_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_context_excluded_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_doc_language_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_toggle_exclude_doc_btn").performClick()
        assertEquals(1, excludeToggled)

        composeRule.onNodeWithTag("ai_partial_interrupted_badge_a1").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_overflow_menu_a1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_regenerate_button_a1").performClick()
        assertEquals(1, regenerateClicked)

        composeRule.onNodeWithTag("user_edit_resubmit_button_u1").performClick()
        composeRule.onAllNodesWithTag("edit_resubmit_dialog").onFirst().assertIsDisplayed()
        composeRule.onNodeWithTag("edit_resubmit_text_field").performTextReplacement("Buongiorno amico!")
        composeRule.onNodeWithTag("edit_resubmit_confirm_btn").performClick()
        assertEquals("u1" to "Buongiorno amico!", editedPair)
        assertEquals(0, stopClicked)
    }

    @Test
    fun conversaScreen_showsStopButtonWhenGenerating() {
        var stopClicks = 0
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = emptyList(),
                    isListening = false,
                    isHandsFree = false,
                    isGenerating = true,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {},
                    onStopGeneration = { stopClicks++ }
                )
            }
        }
        composeRule.onNodeWithTag("chat_stop_generation_button").assertIsDisplayed().performClick()
        assertEquals(1, stopClicks)
    }

    @Test
    fun lexicoScreen_showsAndDismissesGentleReengagementBannerAfter3DaysPause() {
        val sampleLemma = LemmaItem(
            id = "l1",
            lemma = "dimora",
            pos = "Sostantivo",
            translation = "morada",
            textShare = 1.5,
            globalUtility = 80,
            priorityScore = 60.0,
            tier = com.example.model.Tier.ESSENTIAL,
            retentionState = 1,
            variations = emptyList(),
            exampleSentence = "Una dimora antica."
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                LexicoScreen(
                    lemmas = listOf(sampleLemma),
                    dailySlots = listOf(sampleLemma),
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onSpeakText = {},
                    onConfirmReviewSuccess = {},
                    onConfirmReviewForgot = {},
                    onMarkMastered = {},
                    onRestoreLemma = {},
                    studyRhythm = StudyRhythmSnapshot(daysSinceLastStudy = 4)
                )
            }
        }
        composeRule.onNodeWithTag("gentle_reengagement_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("dismiss_reengagement_banner_btn").performClick()
        assertEquals(0, composeRule.onAllNodesWithTag("gentle_reengagement_banner").fetchSemanticsNodes().size)
    }
}
