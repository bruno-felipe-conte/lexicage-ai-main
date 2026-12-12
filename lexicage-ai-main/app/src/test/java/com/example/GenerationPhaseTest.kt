package com.example

import com.example.ui.GenerationPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationPhaseTest {

    @Test
    fun isActive_onlyFalseForIdle() {
        GenerationPhase.values().forEach { phase ->
            assertEquals(phase != GenerationPhase.IDLE, phase.isActive)
        }
    }

    @Test
    fun i18nKey_definedForEveryActivePhase() {
        assertNull(GenerationPhase.IDLE.i18nKey)
        val keys = GenerationPhase.values().filter { it.isActive }.map { it.i18nKey }
        keys.forEach { assertNotNull(it) }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun estimateTokensPerSecond_requiresMinimumWindowAndText() {
        assertNull(GenerationPhase.estimateTokensPerSecond(generatedChars = 400, elapsedMs = 0L))
        assertNull(GenerationPhase.estimateTokensPerSecond(generatedChars = 400, elapsedMs = 100L))
        assertNull(GenerationPhase.estimateTokensPerSecond(generatedChars = 0, elapsedMs = 1_000L))
        assertNull(GenerationPhase.estimateTokensPerSecond(generatedChars = -5, elapsedMs = 1_000L))
    }

    @Test
    fun estimateTokensPerSecond_usesFourCharsPerToken() {
        // 400 chars ~ 100 tokens em 2 s = 50 tok/s
        val tps = GenerationPhase.estimateTokensPerSecond(generatedChars = 400, elapsedMs = 2_000L)
        assertEquals(50f, tps!!, 0.001f)
    }

    @Test
    fun resolveNativePhase_loadingThenPrefill() {
        var phase = GenerationPhase.BUILDING_CONTEXT
        phase = GenerationPhase.resolveNativePhase(phase, isPreparingModel = true, isRunningInference = true, sawNativeInference = true, fallbackPossible = false)
        assertEquals(GenerationPhase.LOADING_MODEL, phase)
        phase = GenerationPhase.resolveNativePhase(phase, isPreparingModel = false, isRunningInference = true, sawNativeInference = true, fallbackPossible = false)
        assertEquals(GenerationPhase.PREFILL, phase)
    }

    @Test
    fun resolveNativePhase_warmupEndingBeforeInferenceReturnsToBuildingContext() {
        var phase = GenerationPhase.resolveNativePhase(GenerationPhase.BUILDING_CONTEXT, isPreparingModel = true, isRunningInference = false, sawNativeInference = false, fallbackPossible = true)
        assertEquals(GenerationPhase.LOADING_MODEL, phase)
        phase = GenerationPhase.resolveNativePhase(phase, isPreparingModel = false, isRunningInference = false, sawNativeInference = false, fallbackPossible = true)
        assertEquals(GenerationPhase.BUILDING_CONTEXT, phase)
    }

    @Test
    fun resolveNativePhase_nativeEndedWithoutTokensMeansCloudFallbackOnlyWhenPossible() {
        assertEquals(
            GenerationPhase.FALLBACK_CLOUD,
            GenerationPhase.resolveNativePhase(GenerationPhase.PREFILL, isPreparingModel = false, isRunningInference = false, sawNativeInference = true, fallbackPossible = true)
        )
        assertEquals(
            GenerationPhase.PREFILL,
            GenerationPhase.resolveNativePhase(GenerationPhase.PREFILL, isPreparingModel = false, isRunningInference = false, sawNativeInference = true, fallbackPossible = false)
        )
    }

    @Test
    fun resolveNativePhase_neverRegressesFromStreamingFallbackOrIdle() {
        listOf(GenerationPhase.STREAMING, GenerationPhase.FALLBACK_CLOUD, GenerationPhase.IDLE).forEach { current ->
            assertEquals(
                current,
                GenerationPhase.resolveNativePhase(current, isPreparingModel = true, isRunningInference = true, sawNativeInference = true, fallbackPossible = true)
            )
            assertEquals(
                current,
                GenerationPhase.resolveNativePhase(current, isPreparingModel = false, isRunningInference = false, sawNativeInference = true, fallbackPossible = true)
            )
        }
        assertTrue(GenerationPhase.STREAMING.isActive)
        assertFalse(GenerationPhase.IDLE.isActive)
    }
}
