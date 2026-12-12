package com.example.ui.screens.plugins

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LexiCoreBridge
import com.example.data.LexiPluginEvent
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.plugins.ObsidianVaultExporter
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiBreathingStatusRow
import com.example.ui.components.LexiCopyMorphButton
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.ux.HapticStyle
import com.example.ui.ux.LexiHaptics
import com.example.ui.ux.LocalLexiHapticsEnabled
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ObsidianVaultSyncWorkspace(
    bridge: LexiCoreBridge,
    currentTheme: ThemeConfig
) {
    val context = LocalContext.current
    val view = LocalView.current
    val hapticsEnabled = LocalLexiHapticsEnabled.current
    val scope = rememberCoroutineScope()
    val colors = currentTheme.colors
    val tokens = LocalLexiTokens.current
    val lemmas = bridge.lemmas
    var vaultUriInput by remember(bridge.obsidianVaultUri) { mutableStateOf(bridge.obsidianVaultUri) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSyncing by remember { mutableStateOf(false) }

    val targetLemma = lemmas.firstOrNull()
    val markdownContent = remember(targetLemma, lemmas) {
        if (targetLemma != null) {
            ObsidianVaultExporter.buildAtomicNoteContent(targetLemma, lemmas)
        } else {
            "# LexiCage Vault\nNenhum lema carregado ainda."
        }
    }

    val fullVaultBundle = remember(lemmas) {
        lemmas.take(50).joinToString("\n\n---\n\n") { item ->
            ObsidianVaultExporter.buildAtomicNoteContent(item, lemmas)
        }.ifBlank { markdownContent }
    }

    // Seletor de pasta real via Storage Access Framework (SAF OpenDocumentTree)
    val openTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            val uriStr = uri.toString()
            vaultUriInput = uriStr
            bridge.onUpdateObsidianVaultUri(uriStr)
            statusMessage = "Pasta do Vault vinculada via SAF com permissão persistida."
        }
    }

    val safExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    AppErrorReporter.runCatchingReported(
                        domain = ErrorDomain.PLUGIN_WORKSPACE,
                        code = "ERR-PLUGIN-OBSIDIAN-SYNC",
                        operation = "ObsidianVaultSyncWorkspace.exportMarkdown"
                    ) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(fullVaultBundle.toByteArray(Charsets.UTF_8))
                        } != null
                    }.getOrDefault(false)
                }
                statusMessage = if (ok) {
                    bridge.publishEvent(
                        LexiPluginEvent.OnVaultSyncRequested("OBSIDIAN_SAF_MD", lemmas.size)
                    )
                    LexiHaptics.perform(view, HapticStyle.SUCCESS, hapticsEnabled)
                    "Vault Markdown (.md) exportado via SAF (${lemmas.size} lemas)!"
                } else {
                    LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                    "Falha ao gravar arquivo .md no destino escolhido."
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OutlinedTextField(
            value = vaultUriInput,
            onValueChange = {
                vaultUriInput = it
                bridge.onUpdateObsidianVaultUri(it)
            },
            label = { Text("URI / Pasta do Vault Obsidian (SAF)", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        LexiActionButton(
            text = "Selecionar Pasta do Vault (SAF)",
            icon = Icons.Default.FolderOpen,
            onClick = { openTreeLauncher.launch(null) },
            theme = currentTheme,
            emphasis = ActionEmphasis.SECONDARY,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("button_pick_obsidian_vault")
        )

        // Card Editorial com Markdown Pré-visualizado + Cópia Tátil sem inflar altura
        LexiSurfaceCard(
            theme = currentTheme,
            translucent = true,
            cornerRadius = tokens.radiusLarge,
            elevation = tokens.elevationCard,
            contentPadding = 12.dp
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = markdownContent,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = LexiFonts.Mono,
                        lineHeight = 15.sp
                    ),
                    color = colors.textPrimary,
                    maxLines = 7,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 44.dp)
                )
                LexiCopyMorphButton(
                    textToCopy = markdownContent,
                    theme = currentTheme,
                    contentDescription = "Copiar nota Markdown",
                    onCopied = {
                        LexiHaptics.perform(view, HapticStyle.LIGHT, hapticsEnabled)
                        statusMessage = "Nota Markdown copiada para a área de transferência."
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("obsidian_copy_morph_btn")
                )
            }
        }

        if (isSyncing) {
            LexiBreathingStatusRow(
                label = "Sincronizando Vault Obsidian (${lemmas.size} lemas)...",
                theme = currentTheme
            )
        }

        statusMessage?.let { msg ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = colors.successSoft,
                border = BorderStroke(1.dp, colors.success.copy(alpha = 0.35f))
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.textPrimary,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LexiActionButton(
                text = "Salvar .md",
                icon = Icons.Default.FileDownload,
                onClick = {
                    val fileName = "LexiCage_Vault_${System.currentTimeMillis() / 1000}.md"
                    safExportLauncher.launch(fileName)
                },
                theme = currentTheme,
                emphasis = ActionEmphasis.SECONDARY,
                compact = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("button_saf_export_obsidian")
            )

            LexiActionButton(
                text = if (isSyncing) "Sincronizando..." else "Sincronizar",
                icon = Icons.Default.Sync,
                isLoading = isSyncing,
                enabled = !isSyncing,
                theme = currentTheme,
                emphasis = ActionEmphasis.PRIMARY,
                compact = true,
                onClick = {
                    val treeUri = runCatching { Uri.parse(vaultUriInput) }.getOrNull()
                    if (treeUri != null && treeUri.scheme == "content") {
                        scope.launch {
                            isSyncing = true
                            try {
                                val syncRes = withContext(Dispatchers.IO) {
                                    ObsidianVaultExporter.syncVaultSaf(context, treeUri, lemmas)
                                }
                                syncRes.onSuccess { res ->
                                    bridge.publishEvent(
                                        LexiPluginEvent.OnVaultSyncRequested("OBSIDIAN_SAF_INCREMENTAL", res.totalProcessed)
                                    )
                                    LexiHaptics.perform(view, HapticStyle.SUCCESS, hapticsEnabled)
                                    statusMessage = "Sync concluído: ${res.createdCount} criadas, ${res.updatedCount} atualizadas, ${res.skippedManualCount} manuais preservadas."
                                }.onFailure { err ->
                                    AppErrorReporter.report(
                                        domain = ErrorDomain.PLUGIN_WORKSPACE,
                                        code = "ERR-PLUGIN-OBSIDIAN-SYNC",
                                        operation = "ObsidianVaultSyncWorkspace.syncVaultSaf",
                                        throwable = err,
                                        userMessage = "Erro no sync SAF do Obsidian."
                                    )
                                    LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                    statusMessage = "Erro no sync SAF: ${err.message}"
                                }
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (e: Exception) {
                                AppErrorReporter.report(
                                    domain = ErrorDomain.PLUGIN_WORKSPACE,
                                    code = "ERR-PLUGIN-OBSIDIAN-SYNC",
                                    operation = "ObsidianVaultSyncWorkspace.syncVaultSaf",
                                    throwable = e,
                                    userMessage = "Erro inesperado no sync SAF do Obsidian."
                                )
                                LexiHaptics.perform(view, HapticStyle.ERROR, hapticsEnabled)
                                statusMessage = "Erro no sync SAF: ${e.message}"
                            } finally {
                                isSyncing = false
                            }
                        }
                    } else {
                        // Fallback para Clipboard se pasta SAF ainda não configurada
                        AppErrorReporter.runCatchingReported(
                            domain = ErrorDomain.PLUGIN_WORKSPACE,
                            code = "ERR-PLUGIN-CLIPBOARD",
                            operation = "ObsidianVaultSyncWorkspace.copyBundle"
                        ) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Obsidian Atomic Note", fullVaultBundle))
                        }
                        bridge.publishEvent(
                            LexiPluginEvent.OnVaultSyncRequested("OBSIDIAN_MD", lemmas.size)
                        )
                        LexiHaptics.perform(view, HapticStyle.SUCCESS, hapticsEnabled)
                        statusMessage = "Notas copiadas para área de transferência (${lemmas.size}). Selecione a pasta SAF para gravação direta."
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("button_sync_obsidian_vault")
            )
        }
    }
}

/**
 * Função helper preservada para retrocompatibilidade direta.
 */
fun buildObsidianAtomicNote(target: LemmaItem, all: List<LemmaItem>): String {
    return ObsidianVaultExporter.buildAtomicNoteContent(target, all)
}
