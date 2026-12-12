package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.tasks.TaskState
import com.example.data.tasks.TaskStatus
import com.example.model.ThemeConfig
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable

/**
 * Botão "Tarefas" da top bar com badge de tarefas em execução (P15 / BackgroundTaskCenter).
 * Alvo de toque >= 48dp; o badge só aparece quando [runningCount] > 0.
 */
@Composable
fun LexiTasksButton(
    runningCount: Int,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val label = lexiString("tasks_title", "Tarefas", currentLanguage)
    val description = if (runningCount > 0) {
        "$label: $runningCount ${lexiString("tasks_running_suffix", "em andamento", currentLanguage)}"
    } else {
        label
    }
    Box(
        modifier = modifier
            .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
            .clip(RoundedCornerShape(tokens.radiusPill))
            .bouncingClickable(onClick = onClick)
            .semantics { contentDescription = description }
            .testTag("top_bar_tasks_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Outlined.TaskAlt,
                contentDescription = null,
                tint = if (runningCount > 0) colors.accent else colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            if (runningCount > 0) {
                Surface(
                    color = colors.accent,
                    contentColor = colors.background,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 8.dp, y = (-6).dp)
                        .sizeIn(minWidth = 16.dp, minHeight = 16.dp)
                        .testTag("top_bar_tasks_badge")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (runningCount > 9) "9+" else runningCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.background,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Sheet "Tarefas": lista as tarefas da [com.example.data.tasks.BackgroundTaskCenter] com progresso,
 * "Cancelar" (tarefas em execução canceláveis), "Tentar de novo" (falhas/canceladas com retry)
 * e "Dispensar" (tarefas encerradas).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LexiTasksSheet(
    tasks: List<TaskStatus>,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onDismiss: () -> Unit,
    onCancelTask: (String) -> Unit,
    onRetryTask: (String) -> Unit,
    onDismissTask: (String) -> Unit,
    onClearFinished: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = tokens.radiusModal, topEnd = tokens.radiusModal)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = tokens.spacingMd)
                .padding(bottom = tokens.spacingMd)
                .testTag("tasks_sheet"),
            verticalArrangement = Arrangement.spacedBy(tokens.spacingSm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lexiString("tasks_title", "Tarefas", currentLanguage),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                val hasFinished = tasks.any { it.state == TaskState.DONE || it.state == TaskState.CANCELED }
                if (hasFinished) {
                    TaskTextAction(
                        text = lexiString("tasks_clear_finished", "Limpar concluídas", currentLanguage),
                        theme = theme,
                        onClick = onClearFinished,
                        modifier = Modifier.testTag("tasks_clear_finished_btn")
                    )
                }
            }

            if (tasks.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = tokens.spacingLg)
                        .testTag("tasks_empty_state"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(tokens.spacingSm)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TaskAlt,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = lexiString("tasks_empty", "Nenhuma tarefa em segundo plano", currentLanguage),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .testTag("tasks_list"),
                    verticalArrangement = Arrangement.spacedBy(tokens.spacingSm)
                ) {
                    items(tasks, key = { it.id }) { task ->
                        TaskRow(
                            task = task,
                            theme = theme,
                            currentLanguage = currentLanguage,
                            onCancel = { onCancelTask(task.id) },
                            onRetry = { onRetryTask(task.id) },
                            onDismissTask = { onDismissTask(task.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: TaskStatus,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDismissTask: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val stateLabel = when (task.state) {
        TaskState.RUNNING -> task.progress?.let { "${Math.round(it * 100)}%" }
            ?: lexiString("tasks_state_running", "Em andamento", currentLanguage)
        TaskState.DONE -> lexiString("tasks_state_done", "Concluída", currentLanguage)
        TaskState.FAILED -> lexiString("tasks_state_failed", "Falhou", currentLanguage)
        TaskState.CANCELED -> lexiString("tasks_state_canceled", "Cancelada", currentLanguage)
    }
    val stateColor = when (task.state) {
        TaskState.RUNNING -> colors.accent
        TaskState.DONE -> colors.success
        TaskState.FAILED -> colors.warning
        TaskState.CANCELED -> colors.textSecondary
    }
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(tokens.radiusMedium),
        border = BorderStroke(tokens.borderHairline, colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_item_${task.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = tokens.spacingMd, vertical = tokens.spacingSm),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when (task.state) {
                        TaskState.RUNNING -> Icons.Outlined.TaskAlt
                        TaskState.DONE -> Icons.Filled.CheckCircle
                        TaskState.FAILED -> Icons.Filled.ErrorOutline
                        TaskState.CANCELED -> Icons.Outlined.Block
                    },
                    contentDescription = null,
                    tint = stateColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(tokens.spacingSm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!task.detail.isNullOrBlank()) {
                        Text(
                            text = task.detail,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = stateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = stateColor,
                    maxLines = 1,
                    modifier = Modifier.testTag("task_state_${task.id}")
                )
                if (task.state.isTerminal) {
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                            .clip(RoundedCornerShape(tokens.radiusPill))
                            .bouncingClickable(onClick = onDismissTask)
                            .testTag("task_dismiss_${task.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = lexiString("tasks_dismiss", "Dispensar", currentLanguage),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (task.state == TaskState.RUNNING) {
                val progress = task.progress
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = colors.accent,
                        trackColor = colors.border,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.radiusPill))
                            .testTag("task_progress_${task.id}")
                    )
                } else {
                    LinearProgressIndicator(
                        color = colors.accent,
                        trackColor = colors.border,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.radiusPill))
                            .testTag("task_progress_${task.id}")
                    )
                }
            }

            val showCancel = task.state == TaskState.RUNNING && task.canCancel
            val showRetry = task.canRetry && (task.state == TaskState.FAILED || task.state == TaskState.CANCELED)
            if (showCancel || showRetry) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm, Alignment.End)
                ) {
                    if (showCancel) {
                        TaskTextAction(
                            text = lexiString("tasks_cancel", "Cancelar", currentLanguage),
                            theme = theme,
                            onClick = onCancel,
                            modifier = Modifier.testTag("task_cancel_${task.id}")
                        )
                    }
                    if (showRetry) {
                        TaskTextAction(
                            text = lexiString("tasks_retry", "Tentar de novo", currentLanguage),
                            theme = theme,
                            onClick = onRetry,
                            leadingRefreshIcon = true,
                            modifier = Modifier.testTag("task_retry_${task.id}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskTextAction(
    text: String,
    theme: ThemeConfig,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingRefreshIcon: Boolean = false
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Row(
        modifier = modifier
            .heightIn(min = tokens.touchTargetMin)
            .clip(RoundedCornerShape(tokens.radiusPill))
            .bouncingClickable(onClick = onClick)
            .padding(horizontal = tokens.spacingSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacingXs)
    ) {
        if (leadingRefreshIcon) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = colors.accent,
            maxLines = 1
        )
    }
}

/**
 * Limita a frequência de atualizações de progresso enviadas à
 * [com.example.data.tasks.BackgroundTaskCenter] (padrão: no máximo 4 por segundo por tarefa),
 * evitando recomposições excessivas do sheet "Tarefas" e do badge da top bar.
 *
 * Thread-safe; mudanças de estado (início/fim/falha) não devem passar por aqui — só progresso.
 */
class TaskProgressThrottle(
    private val minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val lastEmitMs = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** `true` se [taskId] pode receber uma nova atualização agora (e registra o instante). */
    fun tryAcquire(taskId: String, force: Boolean = false): Boolean {
        val now = clock()
        var allowed = false
        lastEmitMs.compute(taskId) { _, last ->
            if (force || last == null || now - last >= minIntervalMs) {
                allowed = true
                now
            } else {
                last
            }
        }
        return allowed
    }

    /** Esquece o histórico de [taskId] (ex.: ao concluir), para a próxima execução emitir de imediato. */
    fun reset(taskId: String) {
        lastEmitMs.remove(taskId)
    }

    companion object {
        /** 250 ms = no máximo ~4 atualizações por segundo. */
        const val DEFAULT_MIN_INTERVAL_MS = 250L
    }
}
