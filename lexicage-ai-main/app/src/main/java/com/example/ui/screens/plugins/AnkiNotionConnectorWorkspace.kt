package com.example.ui.screens.plugins

import com.example.ui.theme.onColorFor
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LexiCoreBridge
import com.example.data.LexiPluginEvent
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.plugins.AnkiNotionSyncManager
import com.example.data.plugins.AnkiSrsFilter
import com.example.data.plugins.SyncHistoryRecord
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiBreathingStatusRow
import com.example.ui.components.LexiCopyMorphButton
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.ux.HapticStyle
import com.example.ui.ux.LexiHaptics
import com.example.ui.ux.LocalLexiHapticsEnabled
import com.example.data.analytics.lexiClarityMask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import com.example.ui.theme.chipLabel

@Composable
fun AnkiNotionConnectorWorkspace(
    bridge: LexiCoreBridge,
    currentTheme: ThemeConfig
) {
    val context = LocalContext.current
    val view = LocalView.current
    val hapticsEnabled = LocalLexiHapticsEnabled.current
    val isDeviceOnline by bridge.isDeviceOnlineState.collectAsState()
    val scope = rememberCoroutineScope()
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var srsFilter by remember { mutableStateOf(AnkiSrsFilter.ALL) }
    var webhookInput by remember(bridge.notionWebhookUrl) { mutableStateOf(bridge.notionWebhookUrl) }
    var isSyncing by remember { mutableStateOf(false) }
    var isTestingWebhook by remember { mutableStateOf(false) }
    var syncStatusMessage by remember { mutableStateOf<String?>(null) }
    var lastHistory by remember { mutableStateOf(AnkiNotionSyncManager.loadLastSyncHistory(context)) }

    val rawLemmas = bridge.lemmas
    val filteredLemmas = remember(rawLemmas, srsFilter, selectedTab) {
        if (selectedTab == 0) {
            AnkiNotionSyncManager.filterLemmas(rawLemmas, srsFilter)
        } else {
            rawLemmas
        }
    }

    val payloadPreview = remember(selectedTab, filteredLemmas) {
        if (selectedTab == 0) {
            AnkiNotionSyncManager.buildAnkiTsv(filteredLemmas)
        } else {
            buildNotionDatabasePayload(filteredLemmas)
        }
    }

    val httpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    val safExportTsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/tab-separated-values")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    AppErrorReporter.runCatchingReported(
                        domain = ErrorDomain.PLUGIN_WORKSPACE,
                        code = "ERR-PLUGIN-ANKI-SAF",
                        operation = "AnkiNotionConnectorWorkspace.exportTsv"
                    ) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(payloadPreview.toByteArray(Charsets.UTF_8))
                        } != null
                    }.getOrDefault(false)
                }
                syncStatusMessage = if (ok) {
                    bridge.publishEvent(
                        LexiPluginEvent.OnVaultSyncRequested("ANKI_SAF_TSV", filteredLemmas.size)
                    )
                    LexiHaptics.perform(view, HapticStyle.SUCCESS, hapticsEnabled)
                    "Arquivo .tsv exportado via SAF com sucesso (${filteredLemmas.size} cartões)!"
                } else {
                    LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                    "Falha ao gravar arquivo .tsv no local selecionado."
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Seleção de aba principal
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple(0, "Anki (.tsv Real)", "connector_tab_anki"),
                Triple(1, "Notion Webhook", "connector_tab_notion")
            ).forEach { (idx, label, tag) ->
                val selected = selectedTab == idx
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) colors.accent else colors.surface,
                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.border.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .bouncingClickable { selectedTab = idx }
                        .testTag(tag)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.chipLabel,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) onColorFor(colors.accent) else colors.textPrimary,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Filtros SRS na aba Anki (RF-57)
        if (selectedTab == 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnkiSrsFilter.values().forEach { filter ->
                    val isFilterSelected = srsFilter == filter
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (isFilterSelected) colors.accent.copy(alpha = 0.18f) else colors.background,
                        border = BorderStroke(1.dp, if (isFilterSelected) colors.accent else colors.border.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .bouncingClickable { srsFilter = filter }
                            .testTag("filter_anki_${filter.name.lowercase(Locale.ROOT)}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = filter.labelPt,
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isFilterSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isFilterSelected) colors.accent else colors.textSecondary
                            )
                        }
                    }
                }
            }
        }

        if (selectedTab == 1) {
            OutlinedTextField(
                value = webhookInput,
                onValueChange = {
                    webhookInput = it
                    bridge.onUpdateNotionWebhook(it)
                },
                label = { Text("URL do Webhook Notion / Zapier / n8n (HTTPS)", style = MaterialTheme.typography.bodySmall) },
                placeholder = { Text("https://hook.eu1.make.com/...", fontFamily = LexiFonts.Mono) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .lexiClarityMask()
            )

            LexiActionButton(
                text = if (isTestingWebhook) "Testando..." else "Testar Conexão Webhook",
                icon = Icons.Default.NetworkCheck,
                isLoading = isTestingWebhook,
                enabled = !isTestingWebhook && webhookInput.isNotBlank(),
                theme = currentTheme,
                emphasis = ActionEmphasis.SECONDARY,
                onClick = {
                    if (!isDeviceOnline) {
                        syncStatusMessage = "Sem conexão com a internet para testar o webhook."
                        LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                        return@LexiActionButton
                    }
                    isTestingWebhook = true
                    scope.launch {
                        try {
                            val testRes = withContext(Dispatchers.IO) {
                                AnkiNotionSyncManager.testWebhook(httpClient, webhookInput)
                            }
                            testRes.onSuccess { code ->
                                LexiHaptics.perform(view, HapticStyle.SUCCESS, hapticsEnabled)
                                syncStatusMessage = "Conexão com Webhook verificada com sucesso (HTTP $code)!"
                            }.onFailure { err ->
                                AppErrorReporter.report(
                                    domain = ErrorDomain.PLUGIN_WORKSPACE,
                                    code = "ERR-PLUGIN-ANKI-NOTION",
                                    operation = "AnkiNotionConnectorWorkspace.testWebhook",
                                    throwable = err,
                                    userMessage = "Falha no teste de webhook."
                                )
                                LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                syncStatusMessage = "Falha no teste: ${err.message}"
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            AppErrorReporter.report(
                                domain = ErrorDomain.PLUGIN_WORKSPACE,
                                code = "ERR-PLUGIN-ANKI-NOTION",
                                operation = "AnkiNotionConnectorWorkspace.testWebhook",
                                throwable = e,
                                userMessage = "Erro inesperado ao testar webhook."
                            )
                            LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                            syncStatusMessage = "Falha no teste: ${e.message}"
                        } finally {
                            isTestingWebhook = false
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("button_test_webhook")
            )
        }

        // Card Editorial com Preview do Payload + Cópia Tátil
        LexiSurfaceCard(
            theme = currentTheme,
            translucent = true,
            cornerRadius = tokens.radiusLarge,
            elevation = tokens.elevationCard,
            contentPadding = 14.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedTab == 0) "PREVIEW ANKI (.TSV)" else "PREVIEW NOTION (MARKDOWN)",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = LexiFonts.Mono),
                        color = colors.accent
                    )
                    LexiCopyMorphButton(
                        textToCopy = payloadPreview,
                        theme = currentTheme,
                        contentDescription = "Copiar preview do conector",
                        onCopied = {
                            LexiHaptics.perform(view, HapticStyle.LIGHT, hapticsEnabled)
                            syncStatusMessage = "Preview copiado para a área de transferência."
                        },
                        modifier = Modifier.testTag("anki_copy_morph_btn")
                    )
                }
                Text(
                    text = payloadPreview.take(900),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = LexiFonts.Mono,
                        lineHeight = 16.sp
                    ),
                    color = colors.textPrimary
                )
            }
        }

        // Histórico de Último Sync (RF-58)
        lastHistory?.let { h ->
            val dateStr = remember(h.timestampMillis) {
                SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(h.timestampMillis))
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = colors.background,
                border = BorderStroke(1.dp, colors.border.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Último sync: $dateStr • ${h.count} lemas • HTTP ${h.httpStatus}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = LexiFonts.Ui,
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.textSecondary,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }

        if (isSyncing || isTestingWebhook) {
            LexiBreathingStatusRow(
                label = if (isTestingWebhook) "Verificando endpoint HTTPS..." else "Sincronizando com webhook...",
                theme = currentTheme
            )
        }

        syncStatusMessage?.let { msg ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = colors.accentSoft,
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (selectedTab == 0) {
                LexiActionButton(
                    text = "Salvar .tsv (SAF)",
                    icon = Icons.Default.FileDownload,
                    onClick = {
                        val fileName = "LexiCage_Anki_${srsFilter.name.lowercase(Locale.ROOT)}_${System.currentTimeMillis() / 1000}.tsv"
                        safExportTsvLauncher.launch(fileName)
                    },
                    theme = currentTheme,
                    emphasis = ActionEmphasis.SECONDARY,
                    compact = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("button_saf_export_anki")
                )
            }

            LexiActionButton(
                text = when {
                    isSyncing -> "Enviando..."
                    selectedTab == 1 && webhookInput.isNotBlank() -> "Enviar & Copiar (${filteredLemmas.size})"
                    else -> "Copiar (${filteredLemmas.size})"
                },
                icon = if (selectedTab == 1 && webhookInput.isNotBlank()) Icons.Default.Sync else Icons.Default.ContentCopy,
                isLoading = isSyncing,
                enabled = !isSyncing,
                theme = currentTheme,
                emphasis = ActionEmphasis.PRIMARY,
                compact = true,
                onClick = {
                    AppErrorReporter.runCatchingReported(
                        domain = ErrorDomain.PLUGIN_WORKSPACE,
                        code = "ERR-PLUGIN-CLIPBOARD",
                        operation = "AnkiNotionConnectorWorkspace.copyPayload"
                    ) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("LexiCage Export", payloadPreview))
                    }
                    val formatName = if (selectedTab == 0) "ANKI_TSV" else "NOTION_MD"

                    val trimmedWebhook = webhookInput.trim()
                    if (selectedTab == 1 && trimmedWebhook.isNotBlank()) {
                        if (!isDeviceOnline) {
                            syncStatusMessage = "Sem conexão com a internet para enviar o webhook (payload copiado para o clipboard)."
                            LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                            return@LexiActionButton
                        }
                        isSyncing = true
                        scope.launch {
                            try {
                                val jsonPayload = JSONObject().apply {
                                    put("source", "LexiCageAI")
                                    put("count", filteredLemmas.size)
                                    put("markdown", payloadPreview)
                                    val arr = JSONArray()
                                    filteredLemmas.take(50).forEach { l ->
                                        arr.put(
                                            JSONObject().apply {
                                                put("lemma", l.lemma)
                                                put("translation", l.translation)
                                                put("pos", l.pos)
                                                put("stage_3plus2", l.retentionState)
                                                put("pareto_tier", l.tier.name)
                                            }
                                        )
                                    }
                                    put("lemmas", arr)
                                }
                                val res = withContext(Dispatchers.IO) {
                                    AnkiNotionSyncManager.sendWebhookWithRetry(httpClient, trimmedWebhook, jsonPayload.toString())
                                }
                                res.onSuccess { code ->
                                    val rec = SyncHistoryRecord(System.currentTimeMillis(), filteredLemmas.size, code, "Enviado com sucesso")
                                    AnkiNotionSyncManager.saveLastSyncHistory(context, rec)
                                    lastHistory = rec
                                    syncStatusMessage = "Webhook enviado com sucesso (HTTP $code) + copiado para clipboard!"
                                    bridge.publishEvent(LexiPluginEvent.OnVaultSyncRequested(formatName, filteredLemmas.size))
                                    LexiHaptics.perform(view, HapticStyle.SUCCESS, hapticsEnabled)
                                }.onFailure { err ->
                                    AppErrorReporter.report(
                                        domain = ErrorDomain.PLUGIN_WORKSPACE,
                                        code = "ERR-PLUGIN-ANKI-NOTION",
                                        operation = "AnkiNotionConnectorWorkspace.sendWebhook",
                                        throwable = err,
                                        userMessage = "Falha ao enviar webhook Notion."
                                    )
                                    syncStatusMessage = "Payload copiado; falha no webhook: ${err.message}"
                                    LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                }
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (e: Exception) {
                                AppErrorReporter.report(
                                    domain = ErrorDomain.PLUGIN_WORKSPACE,
                                    code = "ERR-PLUGIN-ANKI-NOTION",
                                    operation = "AnkiNotionConnectorWorkspace.sendWebhook",
                                    throwable = e,
                                    userMessage = "Erro inesperado ao enviar webhook Notion."
                                )
                                syncStatusMessage = "Payload copiado; falha no webhook: ${e.message}"
                                LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                            } finally {
                                isSyncing = false
                            }
                        }
                    } else {
                        syncStatusMessage = "${filteredLemmas.size} lemas copiados ($formatName) para a área de transferência."
                        bridge.publishEvent(LexiPluginEvent.OnVaultSyncRequested(formatName, filteredLemmas.size))
                        LexiHaptics.perform(view, HapticStyle.SUCCESS, hapticsEnabled)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("button_copy_connector_payload")
            )
        }
    }
}

/**
 * Função helper preservada para retrocompatibilidade direta.
 */
fun buildAnkiDeckPayload(lemmas: List<LemmaItem>): String {
    return AnkiNotionSyncManager.buildAnkiTsv(lemmas)
}

fun buildNotionDatabasePayload(lemmas: List<LemmaItem>): String = buildString {
    appendLine("# LexiCage — Base Léxica Notion")
    appendLine()
    lemmas.take(30).forEach { item ->
        val tierBadge = when (item.tier.name) {
            "TOP_500" -> "🥇 Top 500"
            "TOP_1000" -> "🥈 Top 1000"
            else -> "🥉 Expansão"
        }
        val stageDesc = when (item.retentionState) {
            0 -> "🌱 Novo (Estágio 0)"
            1 -> "⚡ Em Treino (Estágio 1)"
            2 -> "🔄 Revisão FSRS"
            3 -> "✨ Dominado (Ciclo 3+2)"
            else -> "Lema Ativo"
        }
        appendLine("### ${item.lemma} (${item.pos})")
        appendLine("- **Tradução:** ${item.translation}")
        appendLine("- **Estágio 3+2:** $stageDesc")
        appendLine("- **Tier Pareto:** $tierBadge")
        appendLine("- **Exemplo:** *${item.exampleSentence}*")
        if (item.variations.isNotEmpty()) {
            appendLine("- **Formas Flexionadas:** ${item.variations.joinToString(", ") { it.form }}")
        }
        appendLine()
    }
}
