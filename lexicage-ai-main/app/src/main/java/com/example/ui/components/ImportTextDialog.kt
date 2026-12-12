package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.language.LanguageCatalog
import com.example.data.language.LanguageDetector
import com.example.model.ThemeConfig
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bounceClick
import com.example.ui.theme.bouncingClickable
import androidx.compose.material3.MaterialTheme

/**
 * Diálogo de Importação / Colagem de Texto
 * Agnóstico de idioma: aceita textos em qualquer idioma suportado para indexação local,
 * detecção automática de idioma e abertura de sessão dedicada no Chat.
 */
@Composable
fun ImportTextDialog(
    theme: ThemeConfig,
    onDismiss: () -> Unit,
    onExtractText: (title: String, text: String) -> Unit,
    targetLanguage: String? = null,
    onExtractTextWithLanguage: ((title: String, text: String, language: String?) -> Unit)? = null
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val uiFont = LexiFonts.Ui
    val serifFont = LexiFonts.Reading
    val monoFont = LexiFonts.Mono
    val clipboardManager = LocalClipboardManager.current

    var title by remember { mutableStateOf("") }
    var contentText by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }
    var manuallySelectedLang by remember(targetLanguage) { mutableStateOf(LanguageCatalog.normalizeToBcp47(targetLanguage)) }

    val detection = remember(contentText, targetLanguage) {
        if (targetLanguage == null && contentText.trim().length >= 16) {
            LanguageDetector.detect(contentText)
        } else {
            null
        }
    }
    val detectedEntry = remember(detection) {
        detection?.takeIf { !it.isLowConfidence }?.let { LanguageCatalog.entryOrNull(it.isoCode) }
    }
    val resolvedImportLang = remember(targetLanguage, manuallySelectedLang, detectedEntry) {
        LanguageCatalog.normalizeToBcp47(targetLanguage)
            ?: manuallySelectedLang
            ?: detectedEntry?.bcp47Code
    }

    val wordCount = remember(contentText) {
        contentText.trim().split(Regex("""\s+""")).filter { it.isNotBlank() }.size
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.border,
        focusedContainerColor = colors.surface.copy(alpha = if (theme.isDark) 0.55f else 0.65f),
        unfocusedContainerColor = colors.surface.copy(alpha = if (theme.isDark) 0.45f else 0.50f),
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary,
        focusedPlaceholderColor = colors.textSecondary,
        unfocusedPlaceholderColor = colors.textSecondary,
        cursorColor = colors.accent
    )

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
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            LexiGlassModalContainer(
                theme = theme,
                cornerRadius = tokens.radiusModal,
                contentPadding = 20.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { /* Consome toques internos para não fechar o scrim */ }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Cabeçalho com ícone e botão fechar >= 48dp
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = colors.accentSoft,
                                shape = RoundedCornerShape(tokens.radiusSmall),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Colar Texto para Aprender",
                                    fontFamily = serifFont,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Detecção automática de idioma, índice e sessão no Chat",
                                    fontFamily = uiFont,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                .bounceClick()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Fechar",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Campo de Título Opcional
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Título do texto ou capítulo (opcional)", style = MaterialTheme.typography.labelMedium) },
                        placeholder = { Text("Ex: Artigo, capítulo de livro ou anotação", style = MaterialTheme.typography.labelMedium) },
                        singleLine = true,
                        shape = RoundedCornerShape(tokens.radiusMedium),
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Ações do campo de texto (Colar da Área de Transferência >= 48dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Texto para estudar (qualquer idioma):",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        LexiActionButton(
                            text = "Colar",
                            onClick = {
                                clipboardManager.getText()?.let {
                                    contentText = it.text
                                }
                            },
                            theme = theme,
                            icon = Icons.Default.ContentPaste,
                            outlined = true,
                            contentColor = colors.accent,
                            modifier = Modifier.heightIn(min = tokens.touchTargetMin)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Área de Texto
                    OutlinedTextField(
                        value = contentText,
                        onValueChange = { contentText = it },
                        placeholder = {
                            Text(
                                "Cole aqui qualquer artigo, notícia, trecho de livro ou anotação para estudar...",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        },
                        shape = RoundedCornerShape(tokens.radiusMedium),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 220.dp),
                        colors = textFieldColors
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    if (targetLanguage == null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.import_choose_language_desc),
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = colors.textPrimary
                            )
                            if (detectedEntry != null) {
                                Text(
                                    text = stringResource(R.string.import_confirm_detected_lang, detectedEntry.namePtBr),
                                    fontFamily = monoFont,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent
                                )
                            }
                            val importLanguageOptions = remember {
                                LanguageCatalog.allStudyLanguages.map { entry ->
                                    LexiLanguageOption(
                                        code = entry.bcp47Code,
                                        flagEmoji = entry.flagEmoji,
                                        title = entry.namePtBr,
                                        subtitle = entry.bcp47Code,
                                        testTag = "import_lang_chip_${entry.isoCode}"
                                    )
                                }
                            }
                            LexiLanguageDrawerSelector(
                                theme = theme,
                                options = importLanguageOptions,
                                selectedCode = resolvedImportLang,
                                onSelect = { opt -> manuallySelectedLang = opt.code },
                                placeholderText = stringResource(R.string.import_choose_language_title),
                                toggleTestTag = "import_lang_drawer_toggle",
                                listTestTag = "import_lang_drawer_list"
                            )
                        }
                    }

                    // Contador de Palavras
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "$wordCount palavras detectadas",
                            fontFamily = monoFont,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (wordCount > 0) colors.accent else colors.textSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    val canSubmit = contentText.isNotBlank() && !isProcessing &&
                        (onExtractTextWithLanguage == null || resolvedImportLang != null)

                    // Botão de Processamento Local (>= 48dp, contraste dark-theme seguro)
                    LexiActionButton(
                        text = if (isProcessing) "Processando..." else "Processar Texto",
                        onClick = {
                            if (canSubmit) {
                                isProcessing = true
                                val finalTitle = title.ifBlank { "Texto Colado (${wordCount} palavras)" }
                                if (onExtractTextWithLanguage != null) {
                                    onExtractTextWithLanguage(finalTitle, contentText, resolvedImportLang)
                                } else {
                                    onExtractText(finalTitle, contentText)
                                }
                                onDismiss()
                            }
                        },
                        theme = theme,
                        icon = Icons.Default.AutoAwesome,
                        isLoading = isProcessing,
                        enabled = canSubmit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("import_text_submit_btn")
                    )
                }
            }
        }
    }
}
