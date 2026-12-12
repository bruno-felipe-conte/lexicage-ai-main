package com.example

import com.example.data.tasks.BackgroundTaskCenter
import com.example.data.tasks.TaskState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundTaskCenterTest {

    private var now = 1_000L
    private val center = BackgroundTaskCenter(clock = { now })

    @Test
    fun start_addsRunningTaskWithNormalizedProgress() {
        val id = center.start(title = "Modelo", id = "t1", progress = 1.7f, detail = "Baixando")
        assertEquals("t1", id)
        val task = center.get("t1")
        assertNotNull(task)
        assertEquals(TaskState.RUNNING, task!!.state)
        assertEquals(1f, task.progress!!, 0f)
        assertEquals("Baixando", task.detail)
        assertFalse(task.canCancel)
        assertFalse(task.canRetry)
        assertEquals(1, center.runningCount())
    }

    @Test
    fun start_generatesIdWhenNotProvided_andNanProgressIsIndeterminate() {
        val id = center.start(title = "Sync", progress = Float.NaN)
        assertTrue(id.isNotBlank())
        assertNull(center.get(id)!!.progress)
    }

    @Test
    fun tasks_areOrderedNewestFirst() {
        center.start(title = "A", id = "a")
        now += 10
        center.start(title = "B", id = "b")
        now += 10
        center.start(title = "C", id = "c")
        assertEquals(listOf("c", "b", "a"), center.tasks.value.map { it.id })
        // Reiniciar uma tarefa existente a leva para o topo sem duplicar.
        center.start(title = "A2", id = "a")
        assertEquals(listOf("a", "c", "b"), center.tasks.value.map { it.id })
        assertEquals("A2", center.get("a")!!.title)
    }

    @Test
    fun update_changesProgressAndKeepsDetailWhenNull() {
        center.start(title = "Modelo", id = "t1", progress = 0.1f, detail = "Iniciando")
        now = 2_000L
        center.update("t1", progress = 0.5f)
        val task = center.get("t1")!!
        assertEquals(0.5f, task.progress!!, 0.0001f)
        assertEquals("Iniciando", task.detail)
        assertEquals(2_000L, task.updatedAtMs)
        center.update("t1", progress = null, detail = "Verificando")
        assertNull(center.get("t1")!!.progress)
        assertEquals("Verificando", center.get("t1")!!.detail)
    }

    @Test
    fun finish_marksDoneAndIgnoresLaterUpdates() {
        center.start(title = "Modelo", id = "t1", progress = 0.2f, onCancel = {})
        center.finish("t1")
        val done = center.get("t1")!!
        assertEquals(TaskState.DONE, done.state)
        assertEquals(1f, done.progress!!, 0f)
        assertFalse(done.canCancel)
        center.update("t1", progress = 0.3f)
        assertEquals(TaskState.DONE, center.get("t1")!!.state)
        assertEquals(1f, center.get("t1")!!.progress!!, 0f)
        assertEquals(0, center.runningCount())
    }

    @Test
    fun fail_enablesRetryOnlyWhenRetryCallbackExists() {
        center.start(title = "Sem retry", id = "a")
        center.fail("a", "Erro de rede")
        assertEquals(TaskState.FAILED, center.get("a")!!.state)
        assertEquals("Erro de rede", center.get("a")!!.detail)
        assertFalse(center.get("a")!!.canRetry)

        center.start(title = "Com retry", id = "b", onRetry = {})
        center.fail("b")
        assertTrue(center.get("b")!!.canRetry)
    }

    @Test
    fun fail_notRetryable_dropsRetryEvenWithCallback() {
        var retryCalls = 0
        center.start(title = "Importar", id = "doc", onCancel = {}, onRetry = { retryCalls++ })
        center.fail("doc", "Escolha o arquivo de novo", retryable = false)
        val task = center.get("doc")!!
        assertEquals(TaskState.FAILED, task.state)
        assertEquals("Escolha o arquivo de novo", task.detail)
        assertFalse(task.canRetry)
        assertFalse(center.retry("doc"))
        assertEquals(0, retryCalls)
        assertEquals(TaskState.FAILED, center.get("doc")!!.state)

        // Reiniciar a tarefa com um novo retry volta a permitir "tentar de novo" (falha retentável).
        center.start(title = "Importar", id = "doc", onRetry = { retryCalls++ })
        center.fail("doc", "Erro de extração")
        assertTrue(center.get("doc")!!.canRetry)
        assertTrue(center.retry("doc"))
        assertEquals(1, retryCalls)
    }

    @Test
    fun fail_notRetryableOnFinishedTask_keepsExistingRetry() {
        center.start(title = "Modelo", id = "t1", onRetry = {})
        center.fail("t1", "falhou")
        // Já encerrada: uma 2ª chamada é ignorada e não mexe no retry registrado.
        center.fail("t1", "outra", retryable = false)
        assertTrue(center.get("t1")!!.canRetry)
        assertEquals("falhou", center.get("t1")!!.detail)
    }

    @Test
    fun revokeRetries_dropsOnlyRetriesOfTheGivenOwner() {
        val ownerA = Any()
        val ownerB = Any()
        var retryCalls = 0
        center.start(title = "A falha", id = "a1", onRetry = { retryCalls++ }, owner = ownerA)
        center.start(title = "A rodando", id = "a2", onRetry = { retryCalls++ }, owner = ownerA)
        center.start(title = "B falha", id = "b1", onRetry = { retryCalls++ }, owner = ownerB)
        center.fail("a1")
        center.fail("b1")
        assertTrue(center.get("a1")!!.canRetry)

        center.revokeRetries(ownerA)

        assertFalse(center.get("a1")!!.canRetry)
        assertFalse(center.retry("a1"))
        // Tarefa do dono revogado ainda em execução: ao falhar/cancelar não oferece retry.
        center.fail("a2")
        assertFalse(center.get("a2")!!.canRetry)
        // Outro dono não é afetado.
        assertTrue(center.get("b1")!!.canRetry)
        assertTrue(center.retry("b1"))
        assertEquals(1, retryCalls)
    }

    @Test
    fun revokeRetries_releasesEveryReferenceToTheOwner() {
        val ownerA = Any()
        val ownerB = Any()
        var cancelCalls = 0
        center.start(title = "A falha", id = "a1", onRetry = {}, owner = ownerA)
        center.start(title = "A rodando", id = "a2", onCancel = { cancelCalls++ }, onRetry = {}, owner = ownerA)
        center.start(title = "A sem retry", id = "a3", onCancel = {}, owner = ownerA)
        center.start(title = "B", id = "b1", onRetry = {}, owner = ownerB)
        center.fail("a1")
        center.fail("a3")
        assertTrue(center.get("a1")!!.canRetry)

        center.revokeRetries(ownerA)

        // Nenhuma tarefa do dono revogado (com ou sem retry, encerrada ou não) o referencia mais.
        assertNull(center.ownerOf("a1"))
        assertNull(center.ownerOf("a2"))
        assertNull(center.ownerOf("a3"))
        assertFalse(center.get("a1")!!.canRetry)
        // A tarefa ainda em execução continua cancelável pelo callback original.
        assertTrue(center.cancel("a2"))
        assertEquals(1, cancelCalls)
        assertFalse(center.get("a2")!!.canRetry)
        // Outro dono continua referenciado.
        assertTrue(center.ownerOf("b1") === ownerB)
    }

    @Test
    fun finish_releasesCallbacksOfTheTask() {
        val owner = Any()
        center.start(title = "Modelo", id = "t1", onCancel = {}, onRetry = {}, owner = owner)
        assertTrue(center.hasActions("t1"))
        center.finish("t1")
        assertEquals(TaskState.DONE, center.get("t1")!!.state)
        assertFalse(center.hasActions("t1"))
        assertNull(center.ownerOf("t1"))
        assertFalse(center.retry("t1"))
    }

    @Test
    fun cancel_invokesCallbackAndMarksCanceled() {
        var cancelCalls = 0
        center.start(title = "Modelo", id = "t1", onCancel = { cancelCalls++ }, onRetry = {})
        assertTrue(center.get("t1")!!.canCancel)
        assertTrue(center.cancel("t1"))
        assertEquals(1, cancelCalls)
        val task = center.get("t1")!!
        assertEquals(TaskState.CANCELED, task.state)
        assertFalse(task.canCancel)
        assertTrue(task.canRetry)
        // Cancelar de novo não dispara o callback.
        assertFalse(center.cancel("t1"))
        assertEquals(1, cancelCalls)
    }

    @Test
    fun cancel_withoutInvokingCallback_marksCanceledOnly() {
        var cancelCalls = 0
        center.start(title = "Modelo", id = "t1", onCancel = { cancelCalls++ })
        assertTrue(center.cancel("t1", invokeCallback = false))
        assertEquals(0, cancelCalls)
        assertEquals(TaskState.CANCELED, center.get("t1")!!.state)
    }

    @Test
    fun cancel_callbackThatThrowsStillMarksCanceled() {
        center.start(title = "Modelo", id = "t1", onCancel = { throw IllegalStateException("boom") })
        assertTrue(center.cancel("t1"))
        assertEquals(TaskState.CANCELED, center.get("t1")!!.state)
    }

    @Test
    fun retry_restartsFailedTaskAndInvokesCallback() {
        var retryCalls = 0
        center.start(title = "Modelo", id = "t1", progress = 0.4f, onCancel = {}, onRetry = { retryCalls++ })
        // Retry só vale para tarefas falhas/canceladas.
        assertFalse(center.retry("t1"))
        center.fail("t1", "falhou")
        assertTrue(center.retry("t1"))
        assertEquals(1, retryCalls)
        val task = center.get("t1")!!
        assertEquals(TaskState.RUNNING, task.state)
        assertNull(task.progress)
        assertTrue(task.canCancel)
        assertFalse(task.canRetry)
    }

    @Test
    fun retry_withoutCallbackIsNoOp() {
        center.start(title = "Modelo", id = "t1")
        center.fail("t1")
        assertFalse(center.retry("t1"))
        assertEquals(TaskState.FAILED, center.get("t1")!!.state)
        assertFalse(center.retry("inexistente"))
    }

    @Test
    fun dismissAndClearFinished_removeTasks() {
        center.start(title = "A", id = "a")
        center.start(title = "B", id = "b")
        center.start(title = "C", id = "c")
        center.start(title = "D", id = "d")
        center.finish("a")
        center.cancel("b")
        center.fail("c")
        center.clearFinished()
        assertEquals(setOf("c", "d"), center.tasks.value.map { it.id }.toSet())
        center.dismiss("c")
        assertEquals(listOf("d"), center.tasks.value.map { it.id })
        center.clearAll()
        assertTrue(center.tasks.value.isEmpty())
    }

    @Test
    fun normalizeProgress_clampsAndHandlesNull() {
        assertNull(BackgroundTaskCenter.normalizeProgress(null))
        assertNull(BackgroundTaskCenter.normalizeProgress(Float.NaN))
        assertEquals(0f, BackgroundTaskCenter.normalizeProgress(-0.5f)!!, 0f)
        assertEquals(0.25f, BackgroundTaskCenter.normalizeProgress(0.25f)!!, 0f)
        assertEquals(1f, BackgroundTaskCenter.normalizeProgress(3f)!!, 0f)
    }
}
