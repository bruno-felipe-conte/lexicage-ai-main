package com.example.data.llm

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robustez nativa/LLM:
 * - clamp de n_batch/n_ubatch (espelho JVM do que o llama.cpp/JNI aplicam);
 * - máquina de estados do warmup on-device (nunca preso em PREPARING; READY só para o modelo ativo);
 * - setters sem ViewModel de analysisModel / onDevicePhase2Enabled.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NativeRobustnessWarmupBatchTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("lexicage_llm_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        LLMManager.latestObservedConfig = null
        LLMManager.boundAppContext = null
    }

    @After
    fun tearDown() {
        LLMManager.latestObservedConfig = null
        LLMManager.boundAppContext = null
    }

    // ---- Batch clamp ----

    @Test
    fun clampBatchSizes_batchNeverExceedsContext() {
        val sizes = GgufInferenceEngine.clampBatchSizes(contextLength = 256, nBatch = 512, nUbatch = 256)
        assertEquals(256, sizes.nBatch)
        assertTrue(sizes.nUbatch <= sizes.nBatch)
    }

    @Test
    fun clampBatchSizes_ubatchNeverExceedsBatch() {
        val sizes = GgufInferenceEngine.clampBatchSizes(contextLength = 4096, nBatch = 128, nUbatch = 512)
        assertEquals(128, sizes.nBatch)
        assertEquals(128, sizes.nUbatch)
    }

    @Test
    fun clampBatchSizes_keepsValidValuesUnchanged() {
        val sizes = GgufInferenceEngine.clampBatchSizes(
            contextLength = 2048,
            nBatch = GgufInferenceEngine.DEFAULT_N_BATCH,
            nUbatch = GgufInferenceEngine.DEFAULT_N_UBATCH
        )
        assertEquals(GgufInferenceEngine.DEFAULT_N_BATCH, sizes.nBatch)
        assertEquals(GgufInferenceEngine.DEFAULT_N_UBATCH, sizes.nUbatch)
    }

    @Test
    fun clampBatchSizes_nonPositiveValuesUseDefaultsAndStayPositive() {
        val sizes = GgufInferenceEngine.clampBatchSizes(contextLength = 0, nBatch = 0, nUbatch = -1)
        assertEquals(GgufInferenceEngine.DEFAULT_N_BATCH, sizes.nBatch)
        assertEquals(GgufInferenceEngine.DEFAULT_N_UBATCH, sizes.nUbatch)

        val tiny = GgufInferenceEngine.clampBatchSizes(contextLength = 1, nBatch = 512, nUbatch = 256)
        assertEquals(1, tiny.nBatch)
        assertEquals(1, tiny.nUbatch)
    }

    // ---- Warm-up state machine ----

    @Test
    fun warmupTerminalState_successWithSameActiveModelIsReady() {
        val state = NativeLlmManager.resolveWarmupTerminalState(
            warmedModelId = "qwen-0.5b",
            activeModelIdAtEnd = "qwen-0.5b",
            outcome = NativeLlmManager.WarmupOutcome.SUCCEEDED
        )
        assertEquals(NativeWarmupState.READY, state)
    }

    @Test
    fun warmupTerminalState_failureWithSameActiveModelIsFailed() {
        val state = NativeLlmManager.resolveWarmupTerminalState(
            warmedModelId = "qwen-0.5b",
            activeModelIdAtEnd = "qwen-0.5b",
            outcome = NativeLlmManager.WarmupOutcome.FAILED
        )
        assertEquals(NativeWarmupState.FAILED, state)
    }

    @Test
    fun warmupTerminalState_activeModelChangedIsIdleNeverReady() {
        for (outcome in NativeLlmManager.WarmupOutcome.values()) {
            val changed = NativeLlmManager.resolveWarmupTerminalState(
                warmedModelId = "qwen-0.5b",
                activeModelIdAtEnd = "gemma-1b",
                outcome = outcome
            )
            assertEquals(NativeWarmupState.IDLE, changed)
            val cleared = NativeLlmManager.resolveWarmupTerminalState(
                warmedModelId = "qwen-0.5b",
                activeModelIdAtEnd = null,
                outcome = outcome
            )
            assertEquals(NativeWarmupState.IDLE, cleared)
        }
    }

    @Test
    fun warmupTerminalState_neverPreparing() {
        val actives = listOf("a", "b", null)
        for (outcome in NativeLlmManager.WarmupOutcome.values()) {
            for (active in actives) {
                val state = NativeLlmManager.resolveWarmupTerminalState("a", active, outcome)
                assertTrue(state != NativeWarmupState.PREPARING)
            }
        }
    }

    @Test
    fun shouldRetryWarmUp_onlyWhenModelChangedAndIdleWithAttemptsLeft() {
        assertTrue(
            NativeLlmManager.shouldRetryWarmUpForNewModel(
                modelIdBefore = "a",
                modelIdAfter = "b",
                stateAfter = NativeWarmupState.IDLE,
                attemptsSoFar = 1
            )
        )
        // Mesmo modelo: falha real, não repete.
        assertFalse(
            NativeLlmManager.shouldRetryWarmUpForNewModel("a", "a", NativeWarmupState.FAILED, 1)
        )
        // Modelo removido: nada a aquecer.
        assertFalse(
            NativeLlmManager.shouldRetryWarmUpForNewModel("a", null, NativeWarmupState.IDLE, 1)
        )
        // Estado não-IDLE (ex.: outro warmup já em curso): não duplica.
        assertFalse(
            NativeLlmManager.shouldRetryWarmUpForNewModel("a", "b", NativeWarmupState.PREPARING, 1)
        )
        // Tentativas esgotadas.
        assertFalse(
            NativeLlmManager.shouldRetryWarmUpForNewModel(
                "a",
                "b",
                NativeWarmupState.IDLE,
                attemptsSoFar = NativeLlmManager.MAX_WARMUP_ATTEMPTS
            )
        )
    }

    // ---- VM-free setters ----

    @Test
    fun withAnalysisModel_nullBlankOrDeprecatedFallsBackToDefault() {
        val base = LLMConfig(analysisModel = "gemini-2.5-flash")
        assertEquals(
            LlmModelDefaults.DEFAULT_GEMINI_ANALYSIS_MODEL,
            LlmSettingsRepository.withAnalysisModel(base, null).analysisModel
        )
        assertEquals(
            LlmModelDefaults.DEFAULT_GEMINI_ANALYSIS_MODEL,
            LlmSettingsRepository.withAnalysisModel(base, "   ").analysisModel
        )
        assertEquals(
            LlmModelDefaults.DEFAULT_GEMINI_ANALYSIS_MODEL,
            LlmSettingsRepository.withAnalysisModel(base, "gemini-1.5-flash").analysisModel
        )
        assertEquals(
            "gemini-2.5-pro",
            LlmSettingsRepository.withAnalysisModel(base, "  gemini-2.5-pro ").analysisModel
        )
    }

    @Test
    fun withOnDevicePhase2Enabled_onlyTouchesThatField() {
        val base = LLMConfig(provider = LLMProvider.NATIVE, geminiApiKey = "k")
        val on = LlmSettingsRepository.withOnDevicePhase2Enabled(base, true)
        assertTrue(on.onDevicePhase2Enabled)
        assertEquals(base.copy(onDevicePhase2Enabled = true), on)
        assertSame(base, LlmSettingsRepository.withOnDevicePhase2Enabled(base, false))
    }

    @Test
    fun repositorySetters_persistAndPreserveOtherFields() {
        val base = LLMConfig(provider = LLMProvider.GEMINI, geminiApiKey = "AIzaSetterTest")
        LlmSettingsRepository.save(context, base)

        LlmSettingsRepository.setAnalysisModel(context, "gemini-2.5-pro")
        LlmSettingsRepository.setOnDevicePhase2Enabled(context, true)

        val loaded = LlmSettingsRepository.load(context)
        assertNotNull(loaded)
        assertEquals("gemini-2.5-pro", loaded!!.analysisModel)
        assertTrue(loaded.onDevicePhase2Enabled)
        assertEquals(LLMProvider.GEMINI, loaded.provider)
        assertEquals("AIzaSetterTest", loaded.geminiApiKey)
    }

    @Test
    fun llmManagerSetters_requireBoundContextAndUpdateCache() {
        assertNull(LLMManager.setAnalysisModel("gemini-2.5-pro"))
        assertNull(LLMManager.setOnDevicePhase2Enabled(true))

        LLMManager.latestObservedConfig = LLMConfig(provider = LLMProvider.NATIVE)
        LLMManager.boundAppContext = context

        val afterModel = LLMManager.setAnalysisModel("gemini-2.5-pro")
        assertEquals("gemini-2.5-pro", afterModel?.analysisModel)
        val afterPhase2 = LLMManager.setOnDevicePhase2Enabled(true)
        assertNotNull(afterPhase2)
        assertTrue(afterPhase2!!.onDevicePhase2Enabled)
        assertEquals("gemini-2.5-pro", afterPhase2.analysisModel)
        assertEquals(LLMProvider.NATIVE, afterPhase2.provider)

        // Cache em memória e persistência coerentes.
        assertEquals(afterPhase2, LLMManager.resolveEffectiveConfig())
        val persisted = LlmSettingsRepository.load(context)
        assertEquals("gemini-2.5-pro", persisted?.analysisModel)
        assertEquals(true, persisted?.onDevicePhase2Enabled)
    }
}
