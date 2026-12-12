package com.example

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.data.UnsupportedDocumentException
import com.example.data.tasks.BackgroundTaskCenter
import com.example.data.tasks.TaskState
import com.example.data.tasks.TaskStatus
import com.example.ui.BaseViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

/**
 * Importação de documento no sheet "Tarefas":
 * - falha ao LER o arquivo (stream com erro / > 10 MB) → FAILED sem "Tentar de novo" (o retry
 *   releria o mesmo nada e falharia sempre); a mensagem pede para escolher o arquivo de novo;
 * - conteúdo não suportado (binário, PDF sem texto...) → FAILED sem "Tentar de novo";
 * - demais falhas DEPOIS da leitura (LLM/IO/idioma) → FAILED com "Tentar de novo", que reaproveita os bytes;
 * - ao limpar o ViewModel, os retries que capturam o viewModelScope dele são descartados.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DocumentImportRetryTest {

    private lateinit var app: Application
    private val center = BackgroundTaskCenter.global

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun isDocumentImportRetryable_soNaoRepeteFalhaDeLeitura() {
        assertFalse(
            BaseViewModel.isDocumentImportRetryable(
                Result.failure<Any?>(BaseViewModel.DocumentUnreadableException("ilegível"))
            )
        )
        // Conteúdo que os mesmos bytes nunca vão resolver (binário, PDF sem texto...) também não.
        assertFalse(
            BaseViewModel.isDocumentImportRetryable(
                Result.failure<Any?>(UnsupportedDocumentException("Formato de arquivo não suportado"))
            )
        )
        // Falhas transitórias (LLM / IO / extração) mantêm o retry.
        assertTrue(BaseViewModel.isDocumentImportRetryable(Result.failure<Any?>(IllegalStateException("LLM indisponível"))))
        assertTrue(BaseViewModel.isDocumentImportRetryable(Result.failure<Any?>(IOException("timeout"))))
        assertTrue(BaseViewModel.isDocumentImportRetryable(Result.success<Any?>(null)))
    }

    @Test
    fun arquivoBinario_terminaSemTentarDeNovo() = runBlocking {
        val name = "binario-retry-test.bin"
        val taskId = BaseViewModel.documentImportTaskId(name)
        center.dismiss(taskId)
        val vm = BaseViewModel(app)
        try {
            // Bytes lidos com sucesso, mas binários: repetir com os mesmos bytes falharia igual.
            val binary = ByteArray(64) { if (it % 2 == 0) 0 else 7 }
            vm.ingestDocument(name, ByteArrayInputStream(binary))

            val failed = awaitTerminal(taskId)
            assertEquals(TaskState.FAILED, failed.state)
            assertFalse("Formato não suportado não pode oferecer \"Tentar de novo\"", failed.canRetry)
            assertTrue(failed.detail.orEmpty().contains("Formato de arquivo não suportado"))
            assertFalse(vm.retryBackgroundTask(taskId))
            assertEquals(TaskState.FAILED, center.get(taskId)!!.state)
        } finally {
            vm.clearForTest()
            center.dismiss(taskId)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun falhaAoLerArquivo_terminaSemTentarDeNovo() = runBlocking {
        val name = "ilegivel-retry-test.pdf"
        val taskId = BaseViewModel.documentImportTaskId(name)
        center.dismiss(taskId)
        val vm = BaseViewModel(app)
        try {
            val brokenStream = object : InputStream() {
                override fun read(): Int = throw IOException("stream quebrado")
                override fun read(b: ByteArray, off: Int, len: Int): Int = throw IOException("stream quebrado")
            }
            vm.ingestDocument(name, brokenStream)

            val task = awaitTerminal(taskId)
            assertEquals(TaskState.FAILED, task.state)
            assertFalse("Falha de leitura não pode oferecer \"Tentar de novo\"", task.canRetry)
            assertTrue(task.detail.orEmpty().contains("Escolha o arquivo de novo"))
            assertFalse(vm.retryBackgroundTask(taskId))
            assertEquals(TaskState.FAILED, center.get(taskId)!!.state)
        } finally {
            vm.clearForTest()
            center.dismiss(taskId)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun falhaDepoisDaLeitura_mantemTentarDeNovo_eLimparViewModelDescartaRetry() = runBlocking {
        val name = "sem-vocabulario-retry-test.txt"
        val taskId = BaseViewModel.documentImportTaskId(name)
        center.dismiss(taskId)
        val vm = BaseViewModel(app)
        var cleared = false
        try {
            // Bytes lidos com sucesso (texto, não binário), mas a ingestão falha depois da leitura
            // por um motivo que não é "conteúdo não suportado" (idioma não confirmado / nada
            // extraído): o usuário pode ajustar os Ajustes e tentar de novo com os mesmos bytes.
            vm.ingestDocument(name, ByteArrayInputStream(ByteArray(0)))

            val failed = awaitTerminal(taskId)
            assertEquals(TaskState.FAILED, failed.state)
            assertTrue("Falha após a leitura deve oferecer \"Tentar de novo\"", failed.canRetry)
            assertFalse(failed.detail.orEmpty().contains("Escolha o arquivo de novo"))

            // O retry reaproveita os bytes guardados (o stream original já foi consumido):
            // chega de novo à ingestão (falha retentável), não à falha de leitura.
            assertTrue(vm.retryBackgroundTask(taskId))
            val retried = awaitTerminal(taskId)
            assertEquals(TaskState.FAILED, retried.state)
            assertTrue(retried.canRetry)
            assertFalse(retried.detail.orEmpty().contains("Escolha o arquivo de novo"))

            // A central vive pelo processo; o VM limpo não pode deixar retry apontando para o scope morto.
            vm.clearForTest()
            cleared = true
            assertFalse(center.get(taskId)!!.canRetry)
            assertFalse(center.retry(taskId))
            // E a central de processo não segura mais o ViewModel limpo.
            assertNull(center.ownerOf(taskId))
        } finally {
            if (!cleared) vm.clearForTest()
            center.dismiss(taskId)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    private suspend fun awaitTerminal(taskId: String): TaskStatus {
        repeat(400) {
            shadowOf(Looper.getMainLooper()).idle()
            val task = center.get(taskId)
            if (task != null && task.state.isTerminal) return task
            delay(25)
        }
        fail("Tarefa $taskId não terminou: ${center.get(taskId)}")
        throw IllegalStateException("unreachable")
    }
}
