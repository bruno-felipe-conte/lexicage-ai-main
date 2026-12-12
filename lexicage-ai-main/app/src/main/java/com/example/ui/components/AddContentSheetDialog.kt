package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.local.Documento
import com.example.model.ThemeConfig
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bounceClick
import com.example.ui.theme.bouncingClickable

/**
 * Modal unificado de Entrada Dual ("+ Conteúdo") com dois caminhos de igual destaque:
 * Enviar Documento (PDF/TXT/MD) e Colar Texto (qualquer idioma).
 */
@Composable
fun AddContentSheetDialog(
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onDismiss: () -> Unit,
    onUploadDocumentClick: () -> Unit,
    onPasteTextClick: () -> Unit,
    onExternalLlmSyncClick: (() -> Unit)? = null,
    reusableDocuments: List<Documento> = emptyList(),
    onSelectExistingDocument: ((Documento) -> Unit)? = null
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val typo = MaterialTheme.typography

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background.copy(alpha = if (theme.isDark) 0.58f else 0.42f))
                .pointerInput(onDismiss) {
                    detectTapGestures { onDismiss() }
                }
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            LexiGlassModalContainer(
                theme = theme,
                cornerRadius = tokens.radiusModal,
                contentPadding = 20.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .testTag("add_content_sheet")
                    .pointerInput(Unit) {
                        detectTapGestures { /* Consome toques internos para não fechar no scrim */ }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = I18n.t("add_content", currentLanguage),
                                style = typo.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Escolha como adicionar um novo material de estudo",
                                style = typo.bodySmall,
                                color = colors.textSecondary
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                .bounceClick()
                                .testTag("add_content_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = I18n.t("close", currentLanguage),
                                tint = colors.textSecondary
                            )
                        }
                    }

                    // Caminho 1: Enviar Documento
                    Surface(
                        color = colors.accentSoft,
                        shape = RoundedCornerShape(tokens.radiusMedium),
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 72.dp)
                            .bouncingClickable {
                                onUploadDocumentClick()
                                onDismiss()
                            }
                            .testTag("add_content_upload_file_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = colors.card,
                                shape = RoundedCornerShape(tokens.radiusSmall),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.UploadFile,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = I18n.t("upload_document", currentLanguage),
                                    style = typo.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "PDF textual, TXT ou Markdown (até 10 MB)",
                                    style = typo.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }

                    // Caminho 2: Colar Texto
                    Surface(
                        color = colors.surface,
                        shape = RoundedCornerShape(tokens.radiusMedium),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 72.dp)
                            .bouncingClickable {
                                onPasteTextClick()
                                onDismiss()
                            }
                            .testTag("add_content_paste_text_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = colors.accentSoft,
                                shape = RoundedCornerShape(tokens.radiusSmall),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.ContentPaste,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = I18n.t("paste_text", currentLanguage),
                                    style = typo.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Cole um artigo, trecho de livro ou anotação em qualquer idioma",
                                    style = typo.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }

                    if (reusableDocuments.isNotEmpty() && onSelectExistingDocument != null) {
                        HorizontalDivider(color = colors.border)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_content_reusable_section"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Já importados em outros chats",
                                style = typo.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                reusableDocuments.forEach { doc ->
                                    Surface(
                                        color = colors.surface,
                                        shape = RoundedCornerShape(tokens.radiusSmall),
                                        border = BorderStroke(1.dp, colors.border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = tokens.touchTargetMin)
                                            .bouncingClickable {
                                                onSelectExistingDocument(doc)
                                                onDismiss()
                                            }
                                            .testTag("add_content_reuse_doc_${doc.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Description,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = doc.nome,
                                                    style = typo.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${doc.tipoOrigem} • ${doc.idiomaDetectado} • ${doc.totalPalavras} palavras",
                                                    style = typo.labelSmall,
                                                    color = colors.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    if (onExternalLlmSyncClick != null) {
                        // Caminho 3: Ponte de Estudo em LLM Externa (E52 / RF-136)
                        Surface(
                            color = colors.surface,
                            shape = RoundedCornerShape(tokens.radiusMedium),
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 72.dp)
                                .bouncingClickable {
                                    onExternalLlmSyncClick()
                                    onDismiss()
                                }
                                .testTag("add_content_external_llm_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = colors.accentSoft,
                                    shape = RoundedCornerShape(tokens.radiusSmall),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "LLM Externa (Prompt / JSON)",
                                        style = typo.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "Estude no ChatGPT, Claude ou Gemini e oficialize o JSON aqui",
                                        style = typo.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

