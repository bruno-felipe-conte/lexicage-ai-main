package com.example.data.tasks

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** Estado de ciclo de vida de uma tarefa em segundo plano exibida no sheet "Tarefas". */
enum class TaskState {
    RUNNING,
    DONE,
    FAILED,
    CANCELED;

    val isTerminal: Boolean get() = this != RUNNING
}

/**
 * Instantâneo imutável de uma tarefa em segundo plano (download de modelo, sync, enriquecimento...).
 *
 * As ações (cancelar / tentar de novo) ficam registradas no [BackgroundTaskCenter] e são
 * acionadas pelo [id] via [BackgroundTaskCenter.cancel] e [BackgroundTaskCenter.retry]; aqui
 * só expomos se cada ação está disponível ([canCancel] / [canRetry]) para manter a classe estável
 * para o Compose (sem lambdas no `equals`).
 *
 * @property progress fração em `0f..1f`, ou `null` quando indeterminado.
 */
@Immutable
data class TaskStatus(
    val id: String,
    val title: String,
    val progress: Float?,
    val state: TaskState,
    val detail: String? = null,
    val canCancel: Boolean = false,
    val canRetry: Boolean = false,
    val startedAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    val isRunning: Boolean get() = state == TaskState.RUNNING
}

/**
 * Central única de tarefas em segundo plano (P#: sheet "Tarefas" + badge na top bar).
 *
 * Thread-safe: pode ser chamada de qualquer thread (workers, coroutines de IO, UI).
 * A lista em [tasks] é ordenada da tarefa iniciada mais recentemente para a mais antiga.
 */
class BackgroundTaskCenter(
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    private class TaskActions(
        val onCancel: (() -> Unit)?,
        val onRetry: (() -> Unit)?,
        /** Dono dos callbacks (ex.: o ViewModel cujo `viewModelScope` eles capturam); ver [revokeRetries]. */
        val owner: Any? = null
    )

    private val _tasks = MutableStateFlow<List<TaskStatus>>(emptyList())
    val tasks: StateFlow<List<TaskStatus>> = _tasks.asStateFlow()

    private val actions = ConcurrentHashMap<String, TaskActions>()
    private val startOrder = ConcurrentHashMap<String, Long>()
    private val orderSeq = AtomicLong(0L)

    /** Tarefa atual pelo [id], ou `null`. */
    fun get(id: String): TaskStatus? = _tasks.value.firstOrNull { it.id == id }

    /** Quantidade de tarefas em execução (útil para o badge da top bar). */
    fun runningCount(): Int = _tasks.value.count { it.state == TaskState.RUNNING }

    /**
     * Inicia (ou reinicia, se o [id] já existir) uma tarefa em [TaskState.RUNNING].
     *
     * @param onCancel ação disparada por [cancel]; se `null` a tarefa não é cancelável.
     * @param onRetry ação disparada por [retry] após falha/cancelamento; se `null` não há "tentar de novo".
     * @param owner dono dos callbacks (ex.: o ViewModel); [revokeRetries] com o mesmo dono
     *   descarta o "tentar de novo" quando os callbacks deixam de ser válidos.
     * @return o id da tarefa.
     */
    fun start(
        title: String,
        id: String = UUID.randomUUID().toString(),
        progress: Float? = null,
        detail: String? = null,
        onCancel: (() -> Unit)? = null,
        onRetry: (() -> Unit)? = null,
        owner: Any? = null
    ): String {
        val now = clock()
        actions[id] = TaskActions(onCancel = onCancel, onRetry = onRetry, owner = owner)
        startOrder[id] = orderSeq.incrementAndGet()
        val status = TaskStatus(
            id = id,
            title = title,
            progress = normalizeProgress(progress),
            state = TaskState.RUNNING,
            detail = detail,
            canCancel = onCancel != null,
            canRetry = false,
            startedAtMs = now,
            updatedAtMs = now
        )
        _tasks.update { current -> sortNewestFirst(current.filterNot { it.id == id } + status) }
        return id
    }

    /**
     * Atualiza o progresso de uma tarefa em execução. [progress] `null` = indeterminado;
     * [detail]/[title] `null` mantêm o valor atual. Ignorado se a tarefa não estiver em execução.
     */
    fun update(id: String, progress: Float?, detail: String? = null, title: String? = null) {
        mutateRunning(id) { task ->
            task.copy(
                progress = normalizeProgress(progress),
                detail = detail ?: task.detail,
                title = title ?: task.title,
                updatedAtMs = clock()
            )
        }
    }

    /**
     * Conclui a tarefa com sucesso. Tarefas concluídas nunca mais precisam dos callbacks
     * (não há cancelar nem "tentar de novo"), então eles são liberados — evita que a central
     * de processo mantenha vivo o dono (ex.: um ViewModel) até o usuário dispensar a tarefa.
     */
    fun finish(id: String, detail: String? = null) {
        var finished = false
        mutateRunning(id) { task ->
            finished = true
            task.copy(
                state = TaskState.DONE,
                progress = 1f,
                detail = detail ?: task.detail,
                canCancel = false,
                canRetry = false,
                updatedAtMs = clock()
            )
        }
        if (finished && get(id)?.state == TaskState.DONE) {
            actions.remove(id)
        }
    }

    /**
     * Marca a tarefa como falha; "tentar de novo" fica disponível se houver `onRetry` e
     * [retryable] for `true`. Com `retryable = false` (falha que repetir não resolve, ex.: o
     * arquivo não pôde ser lido) o `onRetry` registrado é descartado e [retry] passa a ser no-op.
     */
    fun fail(id: String, message: String? = null, retryable: Boolean = true) {
        if (!retryable && get(id)?.state == TaskState.RUNNING) {
            dropRetryAction(id)
        }
        mutateRunning(id) { task ->
            task.copy(
                state = TaskState.FAILED,
                detail = message ?: task.detail,
                canCancel = false,
                canRetry = retryable && actions[id]?.onRetry != null,
                updatedAtMs = clock()
            )
        }
    }

    /**
     * Descarta o "tentar de novo" de todas as tarefas registradas por [owner] (ex.: no
     * `onCleared()` de um ViewModel, cujos callbacks capturam um `viewModelScope` já cancelado).
     * As tarefas continuam na lista, apenas sem a ação de retry.
     *
     * Além do retry, solta toda referência ao [owner] guardada pela central (que é de processo):
     * o registro passa a `owner = null`, e o `onCancel` só é mantido para tarefas ainda em
     * execução (nas encerradas ele nunca mais é usado). Assim o dono (ex.: um ViewModel já
     * limpo, com seu Application e repositórios) deixa de ser alcançável a partir de [global].
     */
    fun revokeRetries(owner: Any) {
        val ownedIds = actions.entries
            .filter { (_, a) -> a.owner === owner }
            .map { it.key }
        if (ownedIds.isEmpty()) return
        val revoked = mutableSetOf<String>()
        ownedIds.forEach { id ->
            val stillRunning = get(id)?.state == TaskState.RUNNING
            actions.computeIfPresent(id) { _, current ->
                if (current.owner !== owner) {
                    current
                } else {
                    if (current.onRetry != null) revoked += id
                    TaskActions(
                        onCancel = if (stillRunning) current.onCancel else null,
                        onRetry = null,
                        owner = null
                    )
                }
            }
        }
        if (revoked.isEmpty()) return
        _tasks.update { list ->
            list.map { task ->
                if (task.id in revoked && task.canRetry) task.copy(canRetry = false, updatedAtMs = clock()) else task
            }
        }
    }

    /** Remove o `onRetry` de [id] (mantendo `onCancel`); `true` se havia um retry a remover. */
    private fun dropRetryAction(id: String): Boolean {
        var dropped = false
        actions.computeIfPresent(id) { _, current ->
            if (current.onRetry == null) {
                current
            } else {
                dropped = true
                TaskActions(onCancel = current.onCancel, onRetry = null, owner = current.owner)
            }
        }
        return dropped
    }

    /** Somente para testes: o dono ainda referenciado pelos callbacks de [id], ou `null`. */
    internal fun ownerOf(id: String): Any? = actions[id]?.owner

    /** Somente para testes: `true` se a central ainda guarda callbacks para [id]. */
    internal fun hasActions(id: String): Boolean = actions.containsKey(id)

    /**
     * Cancela a tarefa: dispara o `onCancel` registrado (se [invokeCallback]) e marca
     * [TaskState.CANCELED]. Use `invokeCallback = false` quando o cancelamento já ocorreu na origem.
     *
     * @return `true` se a tarefa estava em execução e foi cancelada.
     */
    fun cancel(id: String, invokeCallback: Boolean = true): Boolean {
        val current = get(id) ?: return false
        if (current.state != TaskState.RUNNING) return false
        if (invokeCallback) {
            runCatching { actions[id]?.onCancel?.invoke() }
        }
        var changed = false
        mutateRunning(id) { task ->
            changed = true
            task.copy(
                state = TaskState.CANCELED,
                canCancel = false,
                canRetry = actions[id]?.onRetry != null,
                updatedAtMs = clock()
            )
        }
        return changed
    }

    /**
     * Reexecuta uma tarefa em [TaskState.FAILED] ou [TaskState.CANCELED] que tenha `onRetry`:
     * volta para [TaskState.RUNNING] (progresso indeterminado) e dispara o callback.
     *
     * @return `true` se o retry foi disparado.
     */
    fun retry(id: String): Boolean {
        val current = get(id) ?: return false
        if (current.state != TaskState.FAILED && current.state != TaskState.CANCELED) return false
        val retryAction = actions[id]?.onRetry ?: return false
        var changed = false
        _tasks.update { list ->
            list.map { task ->
                if (task.id == id && (task.state == TaskState.FAILED || task.state == TaskState.CANCELED)) {
                    changed = true
                    task.copy(
                        state = TaskState.RUNNING,
                        progress = null,
                        canCancel = actions[id]?.onCancel != null,
                        canRetry = false,
                        updatedAtMs = clock()
                    )
                } else {
                    task
                }
            }
        }
        if (changed) {
            runCatching { retryAction.invoke() }
        }
        return changed
    }

    /** Remove a tarefa da lista (não cancela; use [cancel] antes se estiver em execução). */
    fun dismiss(id: String) {
        actions.remove(id)
        startOrder.remove(id)
        _tasks.update { list -> list.filterNot { it.id == id } }
    }

    /** Remove todas as tarefas concluídas ou canceladas (mantém as falhas para "tentar de novo"). */
    fun clearFinished() {
        val removable = _tasks.value
            .filter { it.state == TaskState.DONE || it.state == TaskState.CANCELED }
            .map { it.id }
            .toSet()
        if (removable.isEmpty()) return
        removable.forEach {
            actions.remove(it)
            startOrder.remove(it)
        }
        _tasks.update { list -> list.filterNot { it.id in removable } }
    }

    /** Limpa tudo (uso em testes / wipe de dados). */
    fun clearAll() {
        actions.clear()
        startOrder.clear()
        _tasks.value = emptyList()
    }

    private inline fun mutateRunning(id: String, crossinline transform: (TaskStatus) -> TaskStatus) {
        _tasks.update { list ->
            list.map { task ->
                if (task.id == id && task.state == TaskState.RUNNING) transform(task) else task
            }
        }
    }

    private fun sortNewestFirst(list: List<TaskStatus>): List<TaskStatus> =
        list.sortedByDescending { startOrder[it.id] ?: 0L }

    companion object {
        /** Instância de processo compartilhada por ViewModels, workers e componentes. */
        val global: BackgroundTaskCenter by lazy { BackgroundTaskCenter() }

        internal fun normalizeProgress(progress: Float?): Float? {
            if (progress == null || progress.isNaN()) return null
            return progress.coerceIn(0f, 1f)
        }
    }
}
