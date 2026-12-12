package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.UiPreferencesRepository
import com.example.ui.components.LexiGlassModalContainer
import com.example.ui.theme.LocalLexiTokens
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.WritingPracticeMode
import com.example.data.analytics.lexiClarityMask
import com.example.data.ParetoAnalysisResult
import com.example.data.ParetoCalculator
import com.example.data.RetentionStats
import com.example.model.GrammarCorrection
import com.example.model.StyleAdvice
import com.example.model.ThemeConfig
import com.example.model.WritingAnalysisResult
import com.example.ui.components.LexiSectionHeader
import com.example.ui.theme.LexiFonts
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CircleShape
import com.example.ui.theme.chipLabel
import com.example.ui.theme.chatBody

// ─────────────────────────────────────────────────────────────────────────────
// Constantes e helpers
// ─────────────────────────────────────────────────────────────────────────────

private const val GOOD_SCORE_THRESHOLD = 80

// Animações criadas uma única vez
private val SectionEnter: EnterTransition =
    fadeIn(tween(280)) + expandVertically(
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
    )
private val SectionExit: ExitTransition =
    fadeOut(tween(200)) + shrinkVertically(tween(240))

/** Usa I18n quando a chave existe; senão cai no fallback. */
private fun tr(key: String, lang: AppLanguage, fallback: String): String {
    val value = I18n.t(key, lang)
    return if (value.isBlank() || value == key) fallback else value
}

/** Contagem de palavras sem alocar Regex a cada recomposição. */
private fun countWords(text: String): Int {
    var count = 0
    var inWord = false
    for (c in text) {
        if (c.isWhitespace()) {
            inWord = false
        } else if (!inWord) {
            inWord = true
            count++
        }
    }
    return count
}

/** Marca a 1ª ocorrência de cada trecho com o estilo dado. */
private fun highlightSnippets(
    text: String,
    snippets: List<String>,
    style: SpanStyle
): AnnotatedString = buildAnnotatedString {
    append(text)
    var cursor = 0
    snippets.forEach { snippet ->
        if (snippet.isBlank()) return@forEach
        var idx = text.indexOf(snippet, cursor)
        if (idx < 0) idx = text.indexOf(snippet)
        if (idx >= 0) {
            addStyle(style, idx, idx + snippet.length)
            cursor = idx + snippet.length
        }
    }
}

/**
 * Observa se há caneta/dedo desenhando sobre o Canvas para travar o scroll da página,
 * impedindo que a palma da mão role a tela durante a escrita.
 */
@Composable
private fun Modifier.trackDrawingActivity(
    stylusOnly: Boolean,
    onActiveChange: (Boolean) -> Unit
): Modifier {
    val currentOnChange by rememberUpdatedState(onActiveChange)
    DisposableEffect(Unit) { onDispose { currentOnChange(false) } }
    return this.pointerInput(stylusOnly) {
        awaitPointerEventScope {
            var active = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val now = event.changes.any { change ->
                    change.pressed && (
                        !stylusOnly ||
                            change.type == PointerType.Stylus ||
                            change.type == PointerType.Eraser
                        )
                }
                if (now != active) {
                    active = now
                    currentOnChange(now)
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Tela principal
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WritingLabScreen(
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    draftText: String,
    strokes: List<CanvasStroke>,
    canUndo: Boolean,
    canRedo: Boolean,
    showRuledLines: Boolean = true,
    onToggleRuledLines: () -> Unit = {},
    paretoResult: ParetoAnalysisResult? = null,
    retentionStats: RetentionStats = RetentionStats(0, 0, 0, 0, 0),
    isVoiceListening: Boolean = false,
    voiceFeedbackMessage: String? = null,
    matchedCageLemmas: List<String> = emptyList(),
    onToggleVoiceInput: () -> Unit = {},
    onSyncOfflineToRoom: (() -> Unit)? = null,
    analysisResult: WritingAnalysisResult?,
    isPerformingOcr: Boolean,
    isAnalyzingWriting: Boolean,
    ocrNotice: String?,
    onUpdateDraftText: (String) -> Unit,
    onAddStroke: (CanvasStroke) -> Unit,
    onUndoStroke: () -> Unit,
    onRedoStroke: () -> Unit,
    onClearStrokes: () -> Unit,
    onConvertOcr: (String) -> Unit,
    onAnalyzeWriting: (String) -> Unit,
    onClearAnalysis: () -> Unit,
    isStylusOnlyMode: Boolean = false,
    onToggleStylusOnlyMode: () -> Unit = {},
    onRemoveStroke: ((CanvasStroke) -> Unit)? = null,
    onRemoveStrokes: ((List<CanvasStroke>) -> Unit)? = null,
    lastTranscribedText: String? = null,
    ocrErrorNotice: String? = null,
    onDismissOcrNotice: (() -> Unit)? = null,
    targetLanguageCode: String? = null,
    isOcrOfflineBlocked: Boolean = false,
    offlineOcrModelState: com.example.data.ocr.OfflineOcrModelState = com.example.data.ocr.OfflineOcrModelState.Unknown,
    onDownloadOfflineOcrModel: (() -> Unit)? = null,
    writingPracticeMode: WritingPracticeMode = WritingPracticeMode.TYPED,
    preloadedPracticeWord: String? = null,
    onOpenWritingSettings: (() -> Unit)? = null,
    onGoToLanguageSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val uiFont = LexiFonts.Ui
    val serifFont = LexiFonts.Reading
    val targetPreset = remember(targetLanguageCode) {
        com.example.core.language.LanguageCatalog.entryOrNull(targetLanguageCode)
    }
    if (targetPreset == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            com.example.ui.components.TargetLanguageEmptyState(
                theme = theme,
                onGoToSettings = { onGoToLanguageSettings?.invoke() ?: onOpenWritingSettings?.invoke() }
            )
        }
        return
    }

    // Slot E51: pré-carrega palavra sugerida sem duplicar edições
    var lastAppliedPreloadedWord by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(preloadedPracticeWord) {
        val candidate = preloadedPracticeWord?.trim().orEmpty()
        if (candidate.isNotBlank() && candidate != lastAppliedPreloadedWord) {
            lastAppliedPreloadedWord = candidate
            onUpdateDraftText(candidate)
        }
    }

    // ── Avisos ───────────────────────────────────────────────────────────────
    var localNotice by remember { mutableStateOf<String?>(null) }
    var dismissedOcrNotice by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(ocrNotice) { if (ocrNotice == null) dismissedOcrNotice = null }
    LaunchedEffect(draftText) { if (draftText.isNotBlank()) localNotice = null }
    val visibleOcrNotice = ocrNotice?.takeIf { it != dismissedOcrNotice }
    val effectiveNotice = localNotice ?: visibleOcrNotice

    // ── Derivados ───────────────────────────────────────────────────────────
    val wordCount = remember(draftText) { countWords(draftText) }
    val pareto = remember(draftText, paretoResult) {
        paretoResult ?: ParetoCalculator.calculate(draftText)
    }

    // ── Scroll / foco ────────────────────────────────────────────────────────
    val scrollState = rememberScrollState()
    var isDrawingActive by remember { mutableStateOf(false) }
    var isEditorFocused by remember { mutableStateOf(false) }
    val focusChromeAlpha by animateFloatAsState(
        targetValue = if (isEditorFocused) 0.52f else 1f,
        animationSpec = tween(220),
        label = "writingFocusDim"
    )

    // Rola até o resultado quando uma análise NOVA chega
    val resultRequester = remember { BringIntoViewRequester() }
    val initialResult = remember { analysisResult }
    LaunchedEffect(analysisResult) {
        if (analysisResult != null && analysisResult !== initialResult) {
            resultRequester.bringIntoView()
        }
    }

    val context = LocalContext.current
    val tokens = LocalLexiTokens.current
    var showModeTipPopup by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(writingPracticeMode) {
        val today = System.currentTimeMillis() / 86_400_000L
        if (UiPreferencesRepository.shouldShowWritingModeTip(context, today)) {
            UiPreferencesRepository.markWritingModeTipShown(context, today)
            showModeTipPopup = true
        }
    }

    val activeModeTitle = when (writingPracticeMode) {
        WritingPracticeMode.TYPED -> tr(
            "writing_mode_active_typed",
            currentLanguage,
            "Modo ativo: Escrita Digitada"
        )
        WritingPracticeMode.HANDWRITING -> tr(
            "writing_mode_active_handwriting",
            currentLanguage,
            "Modo ativo: Escrita à Mão"
        )
    }

    if (showModeTipPopup) {
        Dialog(
            onDismissRequest = { showModeTipPopup = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            LexiGlassModalContainer(
                theme = theme,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 420.dp)
                    .testTag("writing_mode_tip_popup")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = activeModeTitle,
                        fontFamily = serifFont,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Você pode alternar entre teclado e escrita à mão a qualquer momento em Ajustes > Prática.",
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.chipLabel,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                UiPreferencesRepository.dismissWritingModeTipPermanently(context)
                                showModeTipPopup = false
                            },
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("writing_mode_tip_never_btn")
                        ) {
                            Text(
                                text = "Não ver mais",
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                        if (onOpenWritingSettings != null) {
                            TextButton(
                                onClick = {
                                    showModeTipPopup = false
                                    onOpenWritingSettings()
                                },
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("writing_open_settings_btn")
                            ) {
                                Text(
                                    text = tr("writing_change_mode_action", currentLanguage, "Alterar"),
                                    fontFamily = uiFont,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accent
                                )
                            }
                        }
                        TextButton(
                            onClick = { showModeTipPopup = false },
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("writing_mode_tip_ok_btn")
                        ) {
                            Text(
                                text = "Entendi",
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent
                            )
                        }
                    }
                }
            }
        }
    }

    val triggerAnalyze: () -> Unit = {
        val textToAnalyze = draftText.ifBlank { lastTranscribedText.orEmpty() }
        if (textToAnalyze.isBlank()) {
            localNotice = I18n.t("text_empty_warning", currentLanguage)
        } else {
            onAnalyzeWriting(textToAnalyze)
        }
    }

    var progressDrawerExpanded by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(scrollState, enabled = !isDrawingActive)
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = focusChromeAlpha }
        ) {
            LexiSectionHeader(
                title = I18n.t("writing_lab_title", currentLanguage),
                subtitle = I18n.t("writing_lab_subtitle", currentLanguage),
                theme = theme,
                compact = true
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (effectiveNotice != null) {
            NoticeBanner(
                message = effectiveNotice,
                closeLabel = tr("notice_close", currentLanguage, "Fechar aviso"),
                onDismiss = {
                    if (localNotice != null) {
                        localNotice = null
                    } else {
                        dismissedOcrNotice = ocrNotice
                        onDismissOcrNotice?.invoke()
                    }
                },
                theme = theme,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }

        if (writingPracticeMode == WritingPracticeMode.HANDWRITING) {
            // ── Modo exclusivo: Escrita à Mão ──────────────────────────────
            CollapsibleSectionCard(
                title = I18n.t("mode_canvas", currentLanguage),
                icon = Icons.Default.Create,
                badge = if (strokes.isNotEmpty()) {
                    "(${strokes.size} ${tr("strokes_word", currentLanguage, "traços")})"
                } else null,
                expanded = true,
                canCollapse = false,
                onToggle = {},
                theme = theme,
                currentLanguage = currentLanguage,
                modifier = Modifier
                    .testTag("card_canvas_section")
                    .lexiClarityMask()
            ) {
                Box(
                    modifier = Modifier.trackDrawingActivity(isStylusOnlyMode) { isDrawingActive = it }
                ) {
                    DrawingCanvas(
                        strokes = strokes,
                        onAddStroke = onAddStroke,
                        onUndo = onUndoStroke,
                        onRedo = onRedoStroke,
                        onClear = onClearStrokes,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        showRuledLines = showRuledLines,
                        onToggleRuledLines = onToggleRuledLines,
                        isStylusOnlyMode = isStylusOnlyMode,
                        onToggleStylusOnlyMode = onToggleStylusOnlyMode,
                        onRemoveStroke = onRemoveStroke,
                        onRemoveStrokes = onRemoveStrokes,
                        lastTranscribedText = lastTranscribedText,
                        ocrErrorNotice = ocrErrorNotice,
                        onFocusDraftText = {},
                        theme = theme,
                        currentLanguage = currentLanguage,
                        onExportAndPerformOcr = { base64 -> onConvertOcr(base64) },
                        isPerformingOcr = isPerformingOcr,
                        isOcrOfflineBlocked = isOcrOfflineBlocked,
                        offlineOcrModelState = offlineOcrModelState,
                        onDownloadOfflineOcrModel = onDownloadOfflineOcrModel
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            val recognizedText = draftText.ifBlank { lastTranscribedText.orEmpty() }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("writing_ocr_preview_card")
                    .lexiClarityMask(),
                colors = CardDefaults.cardColors(containerColor = colors.card),
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, colors.border)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = tr("writing_ocr_preview_title", currentLanguage, "Texto reconhecido da escrita à mão"),
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.chipLabel,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = recognizedText.ifBlank {
                            tr(
                                "writing_ocr_preview_empty",
                                currentLanguage,
                                "Escreva à mão no quadro acima e toque em Transcrever para analisar."
                            )
                        },
                        fontFamily = serifFont,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (recognizedText.isNotBlank()) colors.textPrimary else colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AnalyzeWritingActionButton(
                        isAnalyzing = isAnalyzingWriting,
                        enabled = !isAnalyzingWriting && !isPerformingOcr,
                        theme = theme,
                        currentLanguage = currentLanguage,
                        onClick = triggerAnalyze
                    )
                }
            }
        } else {
            // ── Modo exclusivo: Escrita Digitada (padrão) ────────────────────
            CollapsibleSectionCard(
                title = I18n.t("mode_keyboard", currentLanguage),
                icon = Icons.Default.Keyboard,
                badge = if (wordCount > 0) {
                    "($wordCount ${tr("words_word", currentLanguage, "palavras")})"
                } else null,
                expanded = true,
                canCollapse = false,
                onToggle = {},
                theme = theme,
                currentLanguage = currentLanguage,
                modifier = Modifier
                    .testTag("card_text_section")
                    .lexiClarityMask()
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = onUpdateDraftText,
                    placeholder = {
                        val langDisplay = targetPreset?.namePtBr ?: "seu idioma de estudo"
                        Text(
                            text = String.format(
                                I18n.t("text_placeholder", currentLanguage),
                                langDisplay
                            ),
                            fontFamily = serifFont,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 220.dp)
                        .onFocusChanged { isEditorFocused = it.isFocused }
                        .testTag("input_draft_text"),
                    textStyle = TextStyle(
                        fontFamily = serifFont,
                        fontSize = 15.sp,
                        color = colors.textPrimary,
                        lineHeight = 22.sp
                    ),
                    shape = MaterialTheme.shapes.extraSmall,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.background,
                        unfocusedContainerColor = colors.background,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border,
                        cursorColor = colors.accent
                    ),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Default
                    )
                )

                AnimatedVisibility(
                    visible = draftText.length >= 900,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(150))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "${draftText.length}/1200",
                            fontFamily = LexiFonts.Ui,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (draftText.length >= 1080) colors.warning else colors.textSecondary,
                            modifier = Modifier.testTag("writing_late_char_counter")
                        )
                    }
                }

                if (draftText.isBlank() && targetPreset != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        onClick = { onUpdateDraftText(targetPreset.sampleWritingText) },
                        color = colors.accentSoft,
                        shape = MaterialTheme.shapes.extraSmall,
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .padding(vertical = 2.dp)
                            .testTag("chip_load_sample_writing")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = I18n.t("load_sample_writing", currentLanguage),
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.accent
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                VoiceCageBar(
                    isListening = isVoiceListening,
                    feedbackMessage = voiceFeedbackMessage,
                    matchedLemmas = matchedCageLemmas,
                    onToggle = onToggleVoiceInput,
                    theme = theme,
                    currentLanguage = currentLanguage,
                    targetLanguageDisplayName = targetPreset?.namePtBr ?: "idioma selecionado"
                )

                Spacer(modifier = Modifier.height(10.dp))

                AnalyzeWritingActionButton(
                    isAnalyzing = isAnalyzingWriting,
                    enabled = !isAnalyzingWriting && !isPerformingOcr,
                    theme = theme,
                    currentLanguage = currentLanguage,
                    onClick = triggerAnalyze
                )

                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // ── 3) Gaveta recolhida de progresso (E55 / RF-162) ────────────────
        CollapsibleSectionCard(
            title = "Meu Progresso",
            icon = Icons.Default.AutoAwesome,
            badge = if (retentionStats.totalCount > 0) "${retentionStats.totalCount} palavras" else null,
            expanded = progressDrawerExpanded,
            canCollapse = true,
            onToggle = { progressDrawerExpanded = !progressDrawerExpanded },
            theme = theme,
            currentLanguage = currentLanguage,
            modifier = Modifier.testTag("writing_progress_drawer")
        ) {
            VocabularyProgressDashboard(
                paretoResult = pareto,
                retentionStats = retentionStats,
                theme = theme,
                onSyncOfflineToRoom = onSyncOfflineToRoom
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // ── 4) Feedback estruturado ──────────────────────────────────────
        if (analysisResult != null) {
            AnalysisResultCard(
                result = analysisResult,
                draftText = draftText,
                theme = theme,
                currentLanguage = currentLanguage,
                onApplyCorrected = { onUpdateDraftText(analysisResult.correctedText) },
                onClear = onClearAnalysis,
                modifier = Modifier
                    .bringIntoViewRequester(resultRequester)
                    .testTag("card_analysis_result")
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun AnalyzeWritingActionButton(
    isAnalyzing: Boolean,
    enabled: Boolean,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onClick: () -> Unit
) {
    val colors = theme.colors
    val uiFont = LexiFonts.Ui
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = Color.White
        ),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("button_analyze_writing")
    ) {
        if (isAnalyzing) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = Color.White,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = I18n.t("analysis_progress", currentLanguage),
                fontFamily = uiFont,
                style = MaterialTheme.typography.chipLabel,
                fontWeight = FontWeight.Bold
            )
        } else {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = I18n.t("analyze_text", currentLanguage),
                fontFamily = uiFont,
                style = MaterialTheme.typography.chipLabel,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Componentes
// ─────────────────────────────────────────────────────────────────────────────

/** Card com cabeçalho "acordeão" com alvos >= 48dp e acessibilidade. */
@Composable
private fun CollapsibleSectionCard(
    title: String,
    icon: ImageVector,
    badge: String?,
    expanded: Boolean,
    canCollapse: Boolean,
    onToggle: () -> Unit,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = theme.colors
    val uiFont = LexiFonts.Ui
    val expandLabel = tr("expand", currentLanguage, "Expandir")
    val collapseLabel = tr("collapse", currentLanguage, "Recolher")
    val expandedState = tr("state_expanded", currentLanguage, "Expandido")
    val collapsedState = tr("state_collapsed", currentLanguage, "Recolhido")

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.card),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(
                        enabled = !expanded || canCollapse,
                        role = Role.Button,
                        onClickLabel = if (expanded) collapseLabel else expandLabel,
                        onClick = onToggle
                    )
                    .semantics { stateDescription = if (expanded) expandedState else collapsedState }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    if (badge != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = badge,
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = SectionEnter,
                exit = SectionExit
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun NoticeBanner(
    message: String,
    closeLabel: String,
    onDismiss: () -> Unit,
    theme: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    Surface(
        color = colors.surface,
        shape = MaterialTheme.shapes.extraSmall,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, top = 2.dp, bottom = 2.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp).width(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = closeLabel,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun VoiceCageBar(
    isListening: Boolean,
    feedbackMessage: String?,
    matchedLemmas: List<String>,
    onToggle: () -> Unit,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    targetLanguageDisplayName: String = ""
) {
    val colors = theme.colors
    val uiFont = LexiFonts.Ui
    val lemmas = remember(matchedLemmas) { matchedLemmas.distinct() }

    Surface(
        color = colors.surface,
        shape = MaterialTheme.shapes.extraSmall,
        border = BorderStroke(1.dp, if (isListening) colors.accent else colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_cage_bar")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isListening) {
                            tr("voice_listening", currentLanguage, "Ouvindo...")
                        } else {
                            tr("voice_title", currentLanguage, "Recite o texto")
                        },
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.chipLabel,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isListening) colors.accent else colors.textPrimary
                    )
                    val defaultHint = if (targetLanguageDisplayName.isNotBlank()) {
                        "Sua fala em $targetLanguageDisplayName vira texto aqui"
                    } else {
                        "Escolha um idioma em Ajustes"
                    }
                    Text(
                        text = feedbackMessage ?: defaultHint,
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                val tint = if (isListening) colors.warning else colors.accent
                Surface(
                    onClick = onToggle,
                    color = if (isListening) colors.warningSoft else colors.accentSoft,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, tint),
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("button_voice_input")
                ) {
                    Box(
                        modifier = Modifier.padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (isListening) {
                                tr("voice_stop", currentLanguage, "Parar")
                            } else {
                                tr("voice_start", currentLanguage, "Recite o texto")
                            },
                            tint = tint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (lemmas.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                val retentionWord = tr("retention_word", currentLanguage, "Retenção")
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Text(
                            text = tr("cage_active", currentLanguage, "Gaiola Ativada:"),
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.success
                        )
                    }
                    items(lemmas, key = { it }) { lemma ->
                        Surface(
                            color = colors.successSoft,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "✓ $lemma (+1 $retentionWord)",
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.success,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalysisResultCard(
    result: WritingAnalysisResult,
    draftText: String,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onApplyCorrected: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val uiFont = LexiFonts.Ui
    val serifFont = LexiFonts.Reading

    val draft = draftText.trim()
    val alreadyApplied = draft == result.correctedText.trim()
    val isStale = !alreadyApplied && draft != result.originalText.trim()

    val warningSpan = SpanStyle(
        color = colors.warning,
        background = colors.warningSoft,
        fontWeight = FontWeight.Bold
    )
    val successSpan = SpanStyle(
        color = colors.success,
        background = colors.successSoft,
        fontWeight = FontWeight.Bold
    )
    val highlightedOriginal = remember(result, theme) {
        highlightSnippets(result.originalText, result.corrections.map { it.originalSnippet }, warningSpan)
    }
    val highlightedCorrected = remember(result, theme) {
        highlightSnippets(result.correctedText, result.corrections.map { it.correctedSnippet }, successSpan)
    }

    val badgeBg = when {
        result.isHeuristic -> colors.accentSoft
        result.overallScore >= GOOD_SCORE_THRESHOLD -> colors.successSoft
        else -> colors.warningSoft
    }
    val badgeTint = when {
        result.isHeuristic -> colors.accent
        result.overallScore >= GOOD_SCORE_THRESHOLD -> colors.success
        else -> colors.warning
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.card),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Título + nota
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = I18n.t("writing_analysis_title", currentLanguage),
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.chatBody,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${result.corrections.size} " +
                            tr("corrections_count", currentLanguage, "correções identificadas"),
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }

                Surface(color = badgeBg, shape = CircleShape) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (result.isHeuristic) Icons.Default.Info else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = badgeTint,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (result.isHeuristic) {
                                tr("heuristic_badge", currentLanguage, "Heurística Local")
                            } else {
                                "${result.overallScore} / 100"
                            },
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeTint
                        )
                    }
                }
            }

            if (isStale) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(color = colors.warningSoft, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = tr(
                            "analysis_stale",
                            currentLanguage,
                            "Você editou o texto depois desta análise — analise de novo para atualizar."
                        ),
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.warning,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = I18n.t("original_vs_corrected", currentLanguage),
                fontFamily = uiFont,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textSecondary
            )

            Spacer(modifier = Modifier.height(6.dp))

            SelectionContainer {
                Column {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface, MaterialTheme.shapes.extraSmall)
                            .border(1.dp, colors.border, MaterialTheme.shapes.extraSmall)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = I18n.t("original_text_label", currentLanguage).uppercase(),
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.textSecondary,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = highlightedOriginal,
                            fontFamily = serifFont,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            lineHeight = 20.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.accentSoft.copy(alpha = 0.35f), MaterialTheme.shapes.extraSmall)
                            .border(1.dp, colors.accent.copy(alpha = 0.3f), MaterialTheme.shapes.extraSmall)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = I18n.t("corrected_text_label", currentLanguage).uppercase(),
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = highlightedCorrected,
                            fontFamily = serifFont,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 20.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onApplyCorrected,
                    enabled = !alreadyApplied,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = Color.White
                    ),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("button_apply_correction")
                ) {
                    Text(
                        text = tr("apply_correction", currentLanguage, "Usar texto corrigido"),
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onClear,
                    shape = MaterialTheme.shapes.extraSmall,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("button_clear_analysis")
                ) {
                    Text(
                        text = tr("clear_analysis", currentLanguage, "Limpar"),
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = I18n.t("grammar_corrections", currentLanguage),
                fontFamily = uiFont,
                style = MaterialTheme.typography.chipLabel,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (result.corrections.isEmpty()) {
                Surface(
                    color = colors.successSoft,
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = I18n.t("no_errors_found", currentLanguage),
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.success,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            } else {
                result.corrections.forEach { corr ->
                    CorrectionItem(correction = corr, theme = theme)
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            if (result.styleAdvices.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = I18n.t("style_advice", currentLanguage),
                    fontFamily = uiFont,
                    style = MaterialTheme.typography.chipLabel,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                result.styleAdvices.forEach { advice ->
                    StyleAdviceItem(
                        advice = advice,
                        theme = theme,
                        suggestionPrefix = tr("suggestion_prefix", currentLanguage, "Sugestão")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun CorrectionItem(
    correction: GrammarCorrection,
    theme: ThemeConfig
) {
    val colors = theme.colors
    val uiFont = LexiFonts.Ui

    val line = remember(correction, theme) {
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = colors.warning,
                    fontWeight = FontWeight.Bold,
                    textDecoration = TextDecoration.LineThrough
                )
            ) { append(correction.originalSnippet) }
            append("  →  ")
            withStyle(
                SpanStyle(
                    color = colors.success,
                    background = colors.successSoft,
                    fontWeight = FontWeight.Bold
                )
            ) { append(correction.correctedSnippet) }
        }
    }

    Surface(
        color = colors.surface,
        shape = MaterialTheme.shapes.extraSmall,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = line,
                fontFamily = uiFont,
                style = MaterialTheme.typography.chipLabel,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = correction.explanation,
                fontFamily = uiFont,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun StyleAdviceItem(
    advice: StyleAdvice,
    theme: ThemeConfig,
    suggestionPrefix: String
) {
    val colors = theme.colors
    val uiFont = LexiFonts.Ui

    Surface(
        color = colors.card,
        shape = MaterialTheme.shapes.extraSmall,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = advice.title,
                fontFamily = uiFont,
                style = MaterialTheme.typography.chipLabel,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = advice.description,
                fontFamily = uiFont,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                lineHeight = 16.sp
            )
            if (advice.suggestion.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = colors.accentSoft.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "$suggestionPrefix: ${advice.suggestion}",
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.accent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}
