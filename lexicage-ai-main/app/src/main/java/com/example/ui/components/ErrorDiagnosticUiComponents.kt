package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.AppMetricsTracker
import com.example.data.diagnostics.DiagnosticEvent
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import com.example.model.ThemeConfig
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CircleShape
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

@Composable
fun ErrorDetailModal(
    event: DiagnosticEvent,
    theme: ThemeConfig,
    onDismiss: () -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LexiGlassModalContainer(
            theme = theme,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp)
                .widthIn(max = 500.dp)
                .testTag("error_detail_modal")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = when (event.severity) {
                                ErrorSeverity.WARN -> Icons.Filled.WarningAmber
                                ErrorSeverity.ERROR, ErrorSeverity.FATAL -> Icons.Filled.BugReport
                            },
                            contentDescription = null,
                            tint = colors.warning,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = event.code,
                            fontFamily = LexiFonts.Mono,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.chatBody,
                            color = colors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LexiPillBadge(
                        text = "${event.severity.labelPt} • ${event.domain.shortCode}",
                        containerColor = colors.accentSoft,
                        contentColor = colors.accent
                    )
                }

                Text(
                    text = "Operação: ${event.operation}",
                    fontFamily = LexiFonts.Ui,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.chipLabel,
                    color = colors.textPrimary
                )

                Text(
                    text = "Horário: ${event.timestampIso}",
                    fontFamily = LexiFonts.Mono,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )

                if (event.userMessage.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(tokens.radiusSmall),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text(
                            text = event.userMessage,
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            lineHeight = 18.sp,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                SelectionContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tokens.radiusSmall))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(tokens.radiusSmall))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Exceção: ${event.exceptionClass}",
                            fontFamily = LexiFonts.Mono,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.warning
                        )
                        Text(
                            text = event.technicalMessage,
                            fontFamily = LexiFonts.Mono,
                            style = MaterialTheme.typography.labelSmall,
                            lineHeight = 16.sp,
                            color = colors.textPrimary
                        )
                        if (event.rootCauseMessage.isNotBlank() && event.rootCauseMessage != event.technicalMessage) {
                            Text(
                                text = "Causa-Raiz: ${event.rootCauseMessage}",
                                fontFamily = LexiFonts.Mono,
                                style = MaterialTheme.typography.labelSmall,
                                lineHeight = 16.sp,
                                color = colors.accent
                            )
                        }
                        if (event.metadata.isNotEmpty()) {
                            Text(
                                text = "Contexto: ${event.metadata.entries.joinToString(", ") { "${it.key}=${it.value}" }}",
                                fontFamily = LexiFonts.Mono,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                        if (event.stackTraceSnippet.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = event.stackTraceSnippet,
                                fontFamily = LexiFonts.Mono,
                                style = MaterialTheme.typography.labelSmall,
                                lineHeight = 15.sp,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LexiActionButton(
                        text = "Copiar Diagnóstico",
                        icon = Icons.Filled.ContentCopy,
                        onClick = {
                            copyTextToClipboard(
                                context = context,
                                label = "LexiCage Error ${event.code}",
                                text = event.formatDetailedBlock(),
                                toastMessage = "Diagnóstico ${event.code} copiado!"
                            )
                        },
                        theme = theme,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("error_modal_copy_button")
                    )
                    LexiActionButton(
                        text = "Fechar",
                        onClick = onDismiss,
                        theme = theme,
                        outlined = true,
                        modifier = Modifier.testTag("error_modal_close_button")
                    )
                }
            }
        }
    }
}

@Composable
fun DiagnosticsCenterSection(
    theme: ThemeConfig,
    extraReportContext: Map<String, String> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val context = LocalContext.current

    val events by AppErrorReporter.events.collectAsState()
    val lastFatalCrash by AppErrorReporter.lastFatalCrash.collectAsState()
    val metricSamples by AppMetricsTracker.samples.collectAsState()
    val metricsSummary = remember(metricSamples) { AppMetricsTracker.summarySnapshot() }

    var selectedDomain by remember { mutableStateOf<ErrorDomain?>(null) }
    var inspectedEvent by remember { mutableStateOf<DiagnosticEvent?>(null) }

    val filteredEvents = remember(events, selectedDomain) {
        if (selectedDomain == null) events else events.filter { it.domain == selectedDomain }
    }

    LexiSurfaceCard(
        theme = theme,
        modifier = modifier
            .fillMaxWidth()
            .testTag("diagnostics_center_section")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.BugReport,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Central de Diagnóstico & Erros",
                            fontFamily = LexiFonts.Reading,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.chatBody,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${events.size} evento(s) registrados localmente (100% offline • segredos ocultos)",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            if (lastFatalCrash != null) {
                val crash = lastFatalCrash!!
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fatal_crash_banner"),
                    shape = RoundedCornerShape(tokens.radiusSmall),
                    color = colors.warningSoft,
                    border = BorderStroke(1.dp, colors.warning)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "⚠️ Crash detectado na sessão anterior (${crash.code})",
                            fontFamily = LexiFonts.Ui,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${crash.exceptionClass}: ${crash.technicalMessage}",
                            fontFamily = LexiFonts.Mono,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { inspectedEvent = crash },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("inspect_fatal_crash_button")
                            ) {
                                Text(
                                    text = "Ver Causa do Crash",
                                    fontFamily = LexiFonts.Ui,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accent
                                )
                            }
                            TextButton(
                                onClick = { AppErrorReporter.dismissLastFatalCrash() },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dismiss_fatal_crash_button")
                            ) {
                                Text(
                                    text = "Dispensar",
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Filtros horizontais por domínio (>= 48dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DiagnosticDomainFilterChip(
                    label = "Todos (${events.size})",
                    selected = selectedDomain == null,
                    theme = theme,
                    testTag = "diag_filter_ALL",
                    onClick = { selectedDomain = null }
                )
                ErrorDomain.entries.forEach { domain ->
                    val count = events.count { it.domain == domain }
                    DiagnosticDomainFilterChip(
                        label = "${domain.shortCode} ($count)",
                        selected = selectedDomain == domain,
                        theme = theme,
                        testTag = "diag_filter_${domain.name}",
                        onClick = {
                            selectedDomain = if (selectedDomain == domain) null else domain
                        }
                    )
                }
            }

            // Resumo de Telemetria de Desempenho (E30 / AppMetricsTracker)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(tokens.radiusSmall))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(tokens.radiusSmall))
                    .padding(10.dp)
                    .testTag("diagnostics_metrics_summary")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "📊 Métricas de Desempenho (${metricsSummary.totalSamples} amostras • ${metricsSummary.successRatePercent}% OK)",
                        fontFamily = LexiFonts.Ui,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (metricsSummary.llmSamples > 0) {
                            val tpsTxt = metricsSummary.lastTokensPerSec?.let {
                                " • ${String.format(java.util.Locale.US, "%.1f", it)} tok/s"
                            } ?: ""
                            "LLM (${metricsSummary.llmSamples}): média ${metricsSummary.avgLlmLatencyMs}ms • máx ${metricsSummary.maxLlmLatencyMs}ms • TTFT ${metricsSummary.avgTtftMs}ms$tpsTxt"
                        } else {
                            "Aguardando turnos de IA ou OCR para registrar latência, TTFT e tok/s."
                        },
                        fontFamily = LexiFonts.Mono,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LexiActionButton(
                    text = "Copiar Relatório",
                    icon = Icons.Filled.ContentCopy,
                    onClick = {
                        val report = AppErrorReporter.buildDiagnosticReport(extraReportContext) +
                            AppMetricsTracker.buildMetricsReportSection()
                        copyTextToClipboard(
                            context = context,
                            label = "Relatório de Diagnóstico LexiCage",
                            text = report,
                            toastMessage = "Relatório completo (erros + métricas) copiado!"
                        )
                    },
                    theme = theme,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("diagnostics_copy_report_button")
                )
                LexiActionButton(
                    text = "Limpar",
                    icon = Icons.Filled.DeleteOutline,
                    onClick = {
                        AppErrorReporter.clearAll()
                        AppMetricsTracker.clearAll()
                        Toast.makeText(context, "Registros e métricas limpos.", Toast.LENGTH_SHORT).show()
                    },
                    theme = theme,
                    outlined = true,
                    modifier = Modifier.testTag("diagnostics_clear_button")
                )
            }

            if (filteredEvents.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(tokens.radiusSmall))
                        .background(colors.surface)
                        .padding(12.dp)
                        .testTag("diagnostics_empty_state")
                ) {
                    Text(
                        text = "Nenhum erro registrado neste filtro. Quando ocorrer qualquer falha de IA, áudio, OCR, PDF ou banco, a causa técnica aparecerá aqui.",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelMedium,
                        lineHeight = 17.sp,
                        color = colors.textSecondary
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filteredEvents.take(15).forEach { ev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(tokens.radiusSmall))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(tokens.radiusSmall))
                                .bouncingClickable { inspectedEvent = ev }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("diagnostic_event_item_${ev.id}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = when (ev.severity) {
                                            ErrorSeverity.WARN -> Icons.Filled.WarningAmber
                                            ErrorSeverity.ERROR, ErrorSeverity.FATAL -> Icons.Filled.ErrorOutline
                                        },
                                        contentDescription = null,
                                        tint = if (ev.severity == ErrorSeverity.WARN) colors.warning else colors.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = ev.code,
                                        fontFamily = LexiFonts.Mono,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accent
                                    )
                                    Text(
                                        text = "• ${ev.operation}",
                                        fontFamily = LexiFonts.Ui,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = ev.userMessage.ifBlank { ev.technicalMessage },
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ver Causa",
                                fontFamily = LexiFonts.Ui,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent
                            )
                        }
                    }
                }
            }
        }
    }

    inspectedEvent?.let { ev ->
        ErrorDetailModal(
            event = ev,
            theme = theme,
            onDismiss = { inspectedEvent = null }
        )
    }
}

@Composable
private fun DiagnosticDomainFilterChip(
    label: String,
    selected: Boolean,
    theme: ThemeConfig,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = theme.colors
    val onAccent = if (theme.isDark) colors.background else colors.card
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(if (selected) colors.accent else colors.surface)
            .border(
                width = 1.dp,
                color = if (selected) colors.accent else colors.border,
                shape = CircleShape
            )
            .bouncingClickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = LexiFonts.Ui,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) onAccent else colors.textSecondary
        )
    }
}

internal fun copyTextToClipboard(
    context: Context,
    label: String,
    text: String,
    toastMessage: String
) {
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    }
}
