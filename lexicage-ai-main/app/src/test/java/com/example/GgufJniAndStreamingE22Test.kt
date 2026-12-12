package com.example

import com.example.data.llm.GgufInferenceEngine
import com.example.data.llm.NativeLlmManager
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GgufJniAndStreamingE22Test {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun ggufMemoryBudget_enforces140PercentFloorAndSuggestsQ4km() {
        val qwenQ6Bytes = 1_560L * 1024L * 1024L // ~1.56 GB
        val expectedMin14x = (qwenQ6Bytes * 1.4).toLong() // ~2.18 GB
        val required = NativeLlmManager.estimateRequiredGgufRamBytes(qwenQ6Bytes)
        assertTrue(
            "Estimativa de RAM deve respeitar piso de 1.4x (esperado >= $expectedMin14x, atual=$required)",
            required >= expectedMin14x
        )

        // 2.0 GB disponível (< 2.18 GB) deve ser bloqueado com sugestão de Q4_K_M
        val ram2Gb = 2_000L * 1024L * 1024L
        val blockedMsg = NativeLlmManager.checkGgufMemoryBudget(qwenQ6Bytes, ram2Gb)
        assertNotNull("Deve bloquear quando availMem < 1.4x do arquivo GGUF", blockedMsg)
        assertTrue("Mensagem deve mencionar Q4_K_M", blockedMsg!!.contains("Q4_K_M"))

        // 2.3 GB disponível (> 2.18 GB) deve ser permitido
        val ram23Gb = 2_300L * 1024L * 1024L
        val ok = NativeLlmManager.checkGgufMemoryBudget(qwenQ6Bytes, ram23Gb)
        assertNull("Deve liberar quando availMem >= 1.4x", ok)
    }

    @Test
    fun ggufMemoryBudget_smallModelStillAccountsForKvCacheAndOverhead() {
        val smallModelBytes = 400L * 1024L * 1024L // 400 MB -> 1.4x = 560 MB, mas KV+overhead = 784 MB
        val required = NativeLlmManager.estimateRequiredGgufRamBytes(smallModelBytes, contextTokens = 2048)
        assertTrue(
            "Modelos pequenos ainda precisam reservar KV cache + overhead (atual=$required)",
            required >= smallModelBytes + 384L * 1024L * 1024L
        )
    }

    @Test
    fun resolveGgufPromptWithFallback_prefersNativeMetadataEvenWhenFileRenamed() {
        val nativeGemmaPrompt = "<start_of_turn>user\nSystem\n\nHello<end_of_turn>\n<start_of_turn>model\n"
        val resolved = NativeLlmManager.resolveGgufPromptWithFallback(
            modelHint = "meu_arquivo_renomeado.gguf",
            systemInstruction = "System",
            prompt = "Hello",
            nativeTemplateFormatter = { _, _ -> nativeGemmaPrompt }
        )
        assertEquals(nativeGemmaPrompt, resolved)
    }

    @Test
    fun resolveGgufPromptWithFallback_fallsBackToChatMlWhenMetadataUnavailable() {
        val resolved = NativeLlmManager.resolveGgufPromptWithFallback(
            modelHint = "custom_renamed_model.gguf",
            systemInstruction = "You are a tutor.",
            prompt = "Explain ser vs estar.",
            nativeTemplateFormatter = { _, _ -> null }
        )
        assertTrue(resolved.contains("<|im_start|>system\nYou are a tutor.<|im_end|>"))
        assertTrue(resolved.contains("<|im_start|>user\nExplain ser vs estar.<|im_end|>"))
        assertTrue(resolved.endsWith("<|im_start|>assistant\n"))
    }

    @Test
    fun ggufEngine_handlesMissingNativeLibSafelyAndValidatesMagicHeader() {
        val validFile = tempFolder.newFile("valid.gguf").apply {
            writeBytes(byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 3, 0, 0, 0))
        }
        val invalidFile = tempFolder.newFile("invalid.gguf").apply {
            writeText("NOT_A_GGUF_FILE")
        }
        assertTrue(GgufInferenceEngine.isValidGgufHeader(validFile))
        assertFalse(GgufInferenceEngine.isValidGgufHeader(invalidFile))

        val engine = GgufInferenceEngine()
        // Em Robolectric (JVM host), libllama_android.so não está carregada: formatChatTemplate deve retornar null sem crash
        assertNull(engine.formatChatTemplate("sys", "usr"))

        val streamResult = runCatching {
            runBlocking { engine.streamGenerate("hello").toList() }
        }
        assertTrue("streamGenerate sem modelo carregado deve falhar com IllegalStateException", streamResult.isFailure)
        assertTrue(streamResult.exceptionOrNull() is IllegalStateException)
        engine.close()
    }

    @Test
    fun ggufEngine_capsThreadsAt4ForBigLittleMobileStability() {
        assertEquals(2, GgufInferenceEngine.optimalThreadCount(1))
        assertEquals(2, GgufInferenceEngine.optimalThreadCount(2))
        assertEquals(3, GgufInferenceEngine.optimalThreadCount(3))
        assertEquals(4, GgufInferenceEngine.optimalThreadCount(4))
        assertEquals(4, GgufInferenceEngine.optimalThreadCount(6))
        assertEquals(4, GgufInferenceEngine.optimalThreadCount(8))
    }

    @Test
    fun countPerformanceCores_detectsBigCoresFromMaxFrequencies() {
        val bigLittle = listOf(2_840_000L) + List(3) { 2_420_000L } + List(4) { 1_800_000L }
        assertEquals(4, GgufInferenceEngine.countPerformanceCores(bigLittle))
        assertEquals(0, GgufInferenceEngine.countPerformanceCores(emptyList()))
        assertEquals(6, GgufInferenceEngine.countPerformanceCores(List(6) { 2_000_000L }))
    }

    @Test
    fun recommendedThreadCount_doesNotMixLittleCoresOnCloseClockSoCs() {
        // Helio G99 / Dimensity 700: 2x A76 2.2 GHz + 6x A55 2.0 GHz, sem cpu_capacity.
        val closeClocks = List(2) { 2_200_000L } + List(6) { 2_000_000L }
        assertEquals(4, GgufInferenceEngine.recommendedThreadCountFor(emptyList(), closeClocks, 8))
        // Unisoc T606: clocks iguais em 8 núcleos -> teto antigo de 4.
        assertEquals(4, GgufInferenceEngine.recommendedThreadCountFor(emptyList(), List(8) { 1_600_000L }, 8))
        // Com cpu_capacity (EAS), os 2 A76 são separados dos A55 independentemente do clock.
        val capacities = List(2) { 1024L } + List(6) { 400L }
        assertEquals(2, GgufInferenceEngine.recommendedThreadCountFor(capacities, closeClocks, 8))
        // 1+3+4 (prime + big + little) via capacidade.
        val primeBigLittle = listOf(1024L) + List(3) { 870L } + List(4) { 380L }
        assertEquals(4, GgufInferenceEngine.recommendedThreadCountFor(primeBigLittle, emptyList(), 8))
        // Sem sysfs: fallback para optimalThreadCount.
        assertEquals(4, GgufInferenceEngine.recommendedThreadCountFor(emptyList(), emptyList(), 8))
        // Quad-core homogêneo continua usando os 4 núcleos.
        assertEquals(4, GgufInferenceEngine.recommendedThreadCountFor(emptyList(), List(4) { 2_000_000L }, 4))
    }

    @Test
    fun defaultThreadsBatch_matchesNativeBaseline() {
        assertEquals(4, GgufInferenceEngine.defaultThreadsBatch(2))
        assertEquals(6, GgufInferenceEngine.defaultThreadsBatch(4))
        assertEquals(6, GgufInferenceEngine.defaultThreadsBatch(6))
        assertEquals(8, GgufInferenceEngine.defaultThreadsBatch(8))
    }
}
