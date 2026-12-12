package com.example.chat

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.NativeLlmModelSpec
import com.example.data.llm.NativeModelDownloadWorker
import com.example.data.llm.NativeModelInstallState
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicReference

/**
 * Testes da Etapa 15 (ADR 0014 / BUR-08):
 * - NativeModelDownloadWorker (WorkManager foreground dataSync) nunca serializa hfToken em Data.
 * - Download completo com validação SHA-256 e atualização de estado para Installed.
 * - Retomada HTTP Range (206) a partir de arquivo `.part` pré-existente.
 * - Rejeição de arquivo com SHA-256 divergente e limpeza segura do `.part`.
 */
@RunWith(RobolectricTestRunner::class)
class LiteRtAndWorkManagerE15Test {

    private lateinit var context: Context
    private val testSpec = NativeLlmModelSpec.CATALOG.first()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val modelsDir = File(context.filesDir, "native_llms")
        modelsDir.listFiles()?.forEach { it.delete() }
        NativeLlmManager.getInstance(context).refreshInstalledStates()
    }

    @Test
    fun `buildInputData nunca serializa hfToken no Data do WorkManager`() {
        val manager = NativeLlmManager.getInstance(context)
        manager.updateHfToken("hf_super_secret_token_e15")

        val data = NativeModelDownloadWorker.buildInputData(testSpec.id)
        val map = data.keyValueMap

        assertEquals(testSpec.id, data.getString(NativeModelDownloadWorker.KEY_MODEL_ID))
        assertFalse("hfToken não pode existir nas chaves do Data", map.keys.any { it.contains("token", ignoreCase = true) })
        assertFalse("Valor do hfToken não pode vazar no Data", map.values.any { it.toString().contains("hf_super_secret") })
    }

    @Test
    fun `NativeModelDownloadWorker baixa modelo com validacao SHA-256 e marca Installed`() = runBlocking {
        val payload = "conteudo-modelo-litertlm-valido-e15".toByteArray(Charsets.UTF_8)
        val expectedSha = sha256Hex(payload)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/model.litertlm") { exchange ->
            exchange.sendResponseHeaders(200, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }
        server.start()
        try {
            val input = Data.Builder()
                .putString(NativeModelDownloadWorker.KEY_MODEL_ID, testSpec.id)
                .putString(NativeModelDownloadWorker.KEY_OVERRIDE_URL, "http://127.0.0.1:${server.address.port}/model.litertlm")
                .putString(NativeModelDownloadWorker.KEY_EXPECTED_SHA256, expectedSha)
                .build()

            val worker = TestListenableWorkerBuilder<NativeModelDownloadWorker>(context)
                .setInputData(input)
                .build()

            val result = worker.doWork()
            assertTrue("Esperado Result.success, veio $result", result is ListenableWorker.Result.Success)

            val state = NativeLlmManager.getInstance(context).installStates.value[testSpec.id]
            assertTrue(state is NativeModelInstallState.Installed)
            assertEquals(payload.size.toLong(), (state as NativeModelInstallState.Installed).fileSizeBytes)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `NativeModelDownloadWorker retoma download parcial via HTTP Range 206`() = runBlocking {
        val part1 = "PRIMEIRA_METADE_".toByteArray(Charsets.UTF_8)
        val part2 = "SEGUNDA_METADE_OK".toByteArray(Charsets.UTF_8)
        val fullPayload = part1 + part2
        val expectedSha = sha256Hex(fullPayload)

        val modelsDir = File(context.filesDir, "native_llms").apply { mkdirs() }
        File(modelsDir, "${testSpec.id}.litertlm.part").writeBytes(part1)

        val capturedRange = AtomicReference<String>("")
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/resume.litertlm") { exchange ->
            capturedRange.set(exchange.requestHeaders.getFirst("Range") ?: "")
            exchange.sendResponseHeaders(206, part2.size.toLong())
            exchange.responseBody.use { it.write(part2) }
        }
        server.start()
        try {
            val input = Data.Builder()
                .putString(NativeModelDownloadWorker.KEY_MODEL_ID, testSpec.id)
                .putString(NativeModelDownloadWorker.KEY_OVERRIDE_URL, "http://127.0.0.1:${server.address.port}/resume.litertlm")
                .putString(NativeModelDownloadWorker.KEY_EXPECTED_SHA256, expectedSha)
                .build()

            val worker = TestListenableWorkerBuilder<NativeModelDownloadWorker>(context)
                .setInputData(input)
                .build()

            val result = worker.doWork()
            assertTrue(result is ListenableWorker.Result.Success)
            assertEquals("bytes=${part1.size}-", capturedRange.get())

            val installed = File(modelsDir, "${testSpec.id}.litertlm")
            assertTrue(installed.exists())
            assertEquals(String(fullPayload, Charsets.UTF_8), installed.readText(Charsets.UTF_8))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `NativeModelDownloadWorker falha e apaga part quando SHA-256 diverge`() = runBlocking {
        val payload = "arquivo-corrompido".toByteArray(Charsets.UTF_8)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/corrupt.litertlm") { exchange ->
            exchange.sendResponseHeaders(200, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }
        server.start()
        try {
            val input = Data.Builder()
                .putString(NativeModelDownloadWorker.KEY_MODEL_ID, testSpec.id)
                .putString(NativeModelDownloadWorker.KEY_OVERRIDE_URL, "http://127.0.0.1:${server.address.port}/corrupt.litertlm")
                .putString(NativeModelDownloadWorker.KEY_EXPECTED_SHA256, "0".repeat(64))
                .build()

            val worker = TestListenableWorkerBuilder<NativeModelDownloadWorker>(context)
                .setInputData(input)
                .build()

            val result = worker.doWork()
            assertTrue(result is ListenableWorker.Result.Failure)

            val partFile = File(File(context.filesDir, "native_llms"), "${testSpec.id}.litertlm.part")
            assertFalse("Arquivo corrompido .part deve ser removido", partFile.exists())
            val state = NativeLlmManager.getInstance(context).installStates.value[testSpec.id]
            assertTrue(state is NativeModelInstallState.Error)
        } finally {
            server.stop(0)
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
    }
}
