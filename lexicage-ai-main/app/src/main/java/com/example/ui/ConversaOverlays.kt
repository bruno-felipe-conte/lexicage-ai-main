package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.core.study.ChatConversationMode
import com.example.core.study.RoleplayScenarioCatalog
import com.example.core.study.StudyPreferences
import com.example.ui.components.ActionEmphasis
import com.example.ui.components.LexiSegmentedControl
import com.example.ui.conversa.ChatSessionSummaryBuilder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.analytics.lexiClarityMask
import com.example.data.local.Documento
import com.example.data.wordcard.EnrichedWordCardUiState
import com.example.data.wordcard.WordCardEnrichmentService
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.ConversationWordStats
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.speech.SpeechManager
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiGlassModalContainer
import com.example.ui.components.WordDropPopover
import com.example.ui.components.computeWordDropPlacement
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.chatBody
import com.example.ui.theme.chipLabel
import com.example.ui.theme.bounceClick
import com.example.ui.theme.bouncingClickable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.example.core.language.LanguageEntry

/**
 * Cabeçalho enxuto da Conversa (estilo Gemini): só o chip Documento+Idioma, o botão "Sessão" e,
 * quando aplicável, "Voltar ao card". Tetris, tradução global, Pedir Dica e Foco Auditivo ficam
 * exclusivamente no sheet "Ferramentas da sessão" aberto pelo "+" do composer (P15) — mesmas
 * testTags (`chat_tetris_toggle_btn`, `chat_global_translation_toggle`, `audio_hint_button`,
 * `auditory_focus_toggle`); `chat_audio_controls_toggle` passou a envolver o "+" do composer.
 */
@Composable
internal fun ChatCompactHeaderBar(
    theme: ThemeConfig,
    activeLangEntry: LanguageEntry?,
    sessionTitleLabel: String,
    wordCountLabel: String,
    returnToCardId: String?,
    activeOverlayState: MutableState<ChatActiveOverlay>,
    sessionSheetTabIndexState: MutableIntState,
    showDocLanguageModalState: MutableState<Boolean>,
    onReturnToCard: (String) -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val uiFont = LexiFonts.Ui
    val monoFont = LexiFonts.Mono
    var activeOverlay by activeOverlayState
    var sessionSheetTabIndex by sessionSheetTabIndexState
    var showDocLanguageModal by showDocLanguageModalState
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .testTag("chat_compact_header_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = tokens.touchTargetMin)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Chip Documento + Idioma Detectado (elipse permitida apenas para nome de doc longo)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = tokens.touchTargetMin)
                    .bouncingClickable { showDocLanguageModal = true }
                    .testTag("chat_doc_language_chip"),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = tokens.visualChipHeight)
                        .clip(RoundedCornerShape(tokens.radiusSmall))
                        .background(colors.card)
                        .border(0.75.dp, colors.border, RoundedCornerShape(tokens.radiusSmall))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeLangEntry != null) {
                            "${activeLangEntry.flagEmoji} $sessionTitleLabel • ${activeLangEntry.bcp47Code}"
                        } else {
                            "🌐 $sessionTitleLabel"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        fontFamily = uiFont,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 2. Botão único "Sessão" (unifica contagem de palavras + aba Resumo — E59 / RF-191)
            val sessionOpen = activeOverlay == ChatActiveOverlay.SESSION_SHEET
            Box(
                modifier = Modifier
                    .heightIn(min = tokens.touchTargetMin)
                    .bouncingClickable {
                        sessionSheetTabIndex = 0
                        activeOverlay = if (sessionOpen) {
                            ChatActiveOverlay.NONE
                        } else {
                            ChatActiveOverlay.SESSION_SHEET
                        }
                    }
                    .testTag("chat_word_count_pill"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = tokens.visualChipHeight)
                        .clip(RoundedCornerShape(tokens.radiusSmall))
                        .background(if (sessionOpen) colors.accentSoft else colors.card)
                        .border(
                            width = 0.75.dp,
                            color = if (sessionOpen) colors.accent else colors.border,
                            shape = RoundedCornerShape(tokens.radiusSmall)
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Sessão",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (sessionOpen) colors.accent else colors.textPrimary,
                        fontFamily = uiFont,
                        maxLines = 1
                    )
                    Text(
                        text = wordCountLabel,
                        fontWeight = FontWeight.SemiBold,
                        color = if (sessionOpen) colors.accent else colors.textSecondary,
                        fontFamily = monoFont,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
            }

            // 4c. Botão "Voltar ao card" quando veio de Flashcard (C16)
            if (!returnToCardId.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .heightIn(min = tokens.touchTargetMin)
                        .bouncingClickable { onReturnToCard(returnToCardId) }
                        .testTag("chat_return_to_card_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = tokens.visualChipHeight)
                            .clip(RoundedCornerShape(tokens.radiusSmall))
                            .background(colors.accentSoft)
                            .border(0.75.dp, colors.accent, RoundedCornerShape(tokens.radiusSmall))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.example.R.string.chat_return_to_card),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            fontFamily = uiFont
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.border)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BoxScope.ChatSessionSheet(
    messages: List<ChatMessage>,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    conversationWordStats: ConversationWordStats,
    expandedUserWordFreqs: List<Pair<String, Int>>,
    activeOverlayState: MutableState<ChatActiveOverlay>,
    sessionSheetTabIndexState: MutableIntState,
    summarySavedBannerState: MutableState<String?>,
    onCreateCorrectionCard: (wrongText: String, correctedText: String) -> Unit,
    onSaveSummaryWords: (List<Pair<String, String>>) -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val readingFont = LexiFonts.Reading
    val uiFont = LexiFonts.Ui
    val monoFont = LexiFonts.Mono
    var activeOverlay by activeOverlayState
    var sessionSheetTabIndex by sessionSheetTabIndexState
    var summarySavedBanner by summarySavedBannerState
    val summary = remember(messages) { ChatSessionSummaryBuilder.build(messages) }
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(topStart = tokens.radiusModal, topEnd = tokens.radiusModal),
        border = BorderStroke(tokens.borderHairline, colors.border),
        shadowElevation = tokens.elevationFloating,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 330.dp)
            .align(Alignment.BottomCenter)
            .testTag("chat_session_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sessão",
                    fontFamily = readingFont,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.chatBody,
                    color = colors.textPrimary
                )
                IconButton(
                    onClick = { activeOverlay = ChatActiveOverlay.NONE },
                    modifier = Modifier
                        .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                        .testTag("chat_session_sheet_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Fechar sessão",
                        tint = colors.textSecondary
                    )
                }
            }

            LexiSegmentedControl(
                items = listOf(
                    "Palavras" to "session_tab_words",
                    "Resumo" to "session_tab_summary"
                ),
                selectedIndex = sessionSheetTabIndex,
                onSelect = { sessionSheetTabIndex = it },
                theme = theme
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (sessionSheetTabIndex == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_word_count_breakdown"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${I18n.t("word_count_you", currentLanguage)}: ${conversationWordStats.userWords}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                fontFamily = monoFont
                            )
                            Text(
                                text = "${I18n.t("word_count_assistant", currentLanguage)}: ${conversationWordStats.aiWords}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                fontFamily = monoFont
                            )
                            Text(
                                text = "${I18n.t("word_count_total", currentLanguage)}: ${conversationWordStats.totalWords}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                                fontFamily = monoFont
                            )
                        }
                        if (expandedUserWordFreqs.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_word_freq_list"),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                expandedUserWordFreqs.take(24).forEach { (word, count) ->
                                    Surface(
                                        color = colors.accentSoft,
                                        shape = RoundedCornerShape(tokens.radiusSmall),
                                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                                        modifier = Modifier.testTag("chat_word_freq_chip_$word")
                                    ) {
                                        Text(
                                            text = "${count}x $word",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.accent,
                                            fontFamily = monoFont,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "Envie mensagens no idioma estudado para acompanhar as palavras usadas nesta conversa.",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                                fontFamily = uiFont
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_session_summary_dialog"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Turnos na sessão: ${summary.userTurnCount}",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        if (summary.corrections.isNotEmpty()) {
                            Text(
                                text = "Correções registradas:",
                                fontFamily = uiFont,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent
                            )
                            summary.corrections.forEach { corr ->
                                Text(
                                    text = "• ${corr.wrongText} → ${corr.correctedText}",
                                    fontFamily = readingFont,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary
                                )
                            }
                            LexiActionButton(
                                text = androidx.compose.ui.res.stringResource(
                                    com.example.R.string.chat_save_summary_corrections,
                                    summary.corrections.size
                                ),
                                onClick = {
                                    summary.corrections.forEach { corr ->
                                        onCreateCorrectionCard(corr.wrongText, corr.correctedText)
                                    }
                                    summarySavedBanner = "${summary.corrections.size} cards de correção salvos."
                                    activeOverlay = ChatActiveOverlay.NONE
                                },
                                theme = theme,
                                emphasis = ActionEmphasis.SECONDARY,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("btn_save_summary_corrections")
                            )
                        }
                        if (summary.newWords.isNotEmpty()) {
                            Text(
                                text = "Palavras novas (${summary.newWords.size}):",
                                fontFamily = uiFont,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent
                            )
                            summary.newWords.forEach { item ->
                                val pt = if (item.translationPt.isNotBlank()) " — ${item.translationPt}" else ""
                                Text(
                                    text = "• ${item.word}$pt",
                                    fontFamily = uiFont,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary
                                )
                            }
                            LexiActionButton(
                                text = androidx.compose.ui.res.stringResource(
                                    com.example.R.string.chat_save_summary_words,
                                    summary.newWords.size
                                ),
                                onClick = {
                                    onSaveSummaryWords(summary.newWords.map { it.word to it.translationPt })
                                    summarySavedBanner = "${summary.newWords.size} palavras salvas no deck."
                                    activeOverlay = ChatActiveOverlay.NONE
                                },
                                theme = theme,
                                emphasis = ActionEmphasis.PRIMARY,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("btn_save_summary_words")
                            )
                        }
                        if (summary.corrections.isEmpty() && summary.newWords.isEmpty()) {
                            Text(
                                text = "Nenhuma correção ou palavra nova acumulada nesta conversa ainda.",
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChatReplyHintsSheet(
    isImeVisible: Boolean,
    isLoadingReplyHints: Boolean,
    theme: ThemeConfig,
    replyHintsState: MutableState<List<Pair<String, String>>>,
    pendingHintToInsertState: MutableState<String?>,
    activeOverlayState: MutableState<ChatActiveOverlay>
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val readingFont = LexiFonts.Reading
    val uiFont = LexiFonts.Ui
    var replyHints by replyHintsState
    var pendingHintToInsert by pendingHintToInsertState
    var activeOverlay by activeOverlayState
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(topStart = tokens.radiusMedium, topEnd = tokens.radiusMedium),
        border = BorderStroke(tokens.borderHairline, colors.border),
        shadowElevation = tokens.elevationCard,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = if (isImeVisible) 76.dp else 210.dp)
            .testTag("chat_reply_hints_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isLoadingReplyHints && replyHints.isEmpty()) {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.example.R.string.chat_reply_hint_loading),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.textSecondary,
                    fontFamily = uiFont
                )
            } else if (isImeVisible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    replyHints.forEachIndexed { idx, (targetText, _) ->
                        Surface(
                            color = colors.accentSoft,
                            shape = RoundedCornerShape(tokens.radiusPill),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .bouncingClickable {
                                    pendingHintToInsert = targetText
                                    replyHints = emptyList()
                                    activeOverlay = ChatActiveOverlay.NONE
                                }
                                .testTag("chat_reply_hint_option_$idx")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = targetText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    fontFamily = readingFont
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.example.R.string.chat_reply_hint_btn),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                        fontFamily = uiFont
                    )
                    IconButton(
                        onClick = { activeOverlay = ChatActiveOverlay.NONE },
                        modifier = Modifier.sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Fechar sugestões",
                            tint = colors.textSecondary
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    replyHints.forEachIndexed { idx, (targetText, ptText) ->
                        Surface(
                            color = colors.accentSoft,
                            shape = RoundedCornerShape(tokens.radiusSmall),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = tokens.touchTargetMin)
                                .bouncingClickable {
                                    pendingHintToInsert = targetText
                                    replyHints = emptyList()
                                    activeOverlay = ChatActiveOverlay.NONE
                                }
                                .testTag("chat_reply_hint_option_$idx")
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    text = targetText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    fontFamily = readingFont
                                )
                                if (ptText.isNotBlank()) {
                                    Text(
                                        text = ptText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary,
                                        fontFamily = uiFont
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

@Composable
internal fun ChatWordDropOverlay(
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    selectedBonusWordState: MutableState<BonusWord?>,
    selectedBonusContext: String,
    wordDropAnchorInRootState: MutableState<Offset?>,
    activeOverlayState: MutableState<ChatActiveOverlay>,
    rootCoordsRef: LayoutCoordsRef,
    rootSize: IntSize,
    locallySavedBonusWords: SnapshotStateMap<String, Boolean>,
    savedLemmaWords: Set<String>,
    dailySlots: List<LemmaItem>,
    wordDropState: EnrichedWordCardUiState?,
    effectiveTargetLanguage: String?,
    closeWordDropOverlay: () -> Unit,
    onSpeakIsolatedWord: ((word: String, rate: Float) -> Unit)?,
    onSpeakText: (String) -> Unit,
    onSaveBonusWordToSrs: (BonusWord, String) -> Unit,
    onPromoteWordDropToFullCard: () -> Unit,
    onRefreshWordDropWithAi: () -> Unit
) {
    val density = LocalDensity.current
    var selectedBonusWord by selectedBonusWordState
    var wordDropAnchorInRoot by wordDropAnchorInRootState
    var activeOverlay by activeOverlayState
    val bonus = selectedBonusWord!!
    val normalizedKey = bonus.word.trim().lowercase()
    val isAlreadySaved = locallySavedBonusWords[normalizedKey] == true ||
        savedLemmaWords.any { it.equals(bonus.word.trim(), ignoreCase = true) } ||
        dailySlots.any { it.lemma.equals(bonus.word.trim(), ignoreCase = true) }

    val effectiveWordDropState = wordDropState ?: remember(bonus, selectedBonusContext, effectiveTargetLanguage) {
        EnrichedWordCardUiState.Loaded(
            card = WordCardEnrichmentService.buildLocalFallbackCard(
                word = bonus.word,
                languageCode = effectiveTargetLanguage ?: "en-US",
                translationHint = bonus.translation,
                exampleHint = selectedBonusContext
            )
        )
    }

    var popupSize by remember(bonus.word) { mutableStateOf(IntSize.Zero) }
    val anchorInContainer = remember(wordDropAnchorInRoot, rootSize) {
        val rawAnchor = wordDropAnchorInRoot
        val coords = rootCoordsRef.value
        when {
            rawAnchor != null && coords != null && coords.isAttached -> {
                val rootPos = coords.positionInRoot()
                Offset(rawAnchor.x - rootPos.x, rawAnchor.y - rootPos.y)
            }
            rawAnchor != null -> rawAnchor
            rootSize.width > 0 && rootSize.height > 0 -> {
                Offset(rootSize.width * 0.5f, rootSize.height * 0.42f)
            }
            else -> Offset(200f, 320f)
        }
    }
    val topSafeMarginPx = with(density) { 64.dp.roundToPx() }
    val horizontalMarginPx = with(density) { 12.dp.roundToPx() }
    val gapPx = with(density) { 8.dp.roundToPx() }
    val placement = remember(anchorInContainer, rootSize, popupSize) {
        computeWordDropPlacement(
            anchorInContainer = anchorInContainer,
            containerSize = rootSize,
            popupSize = popupSize,
            topSafeMarginPx = topSafeMarginPx,
            horizontalMarginPx = horizontalMarginPx,
            gapPx = gapPx
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(24f)
            .pointerInput(Unit) {
                detectTapGestures { closeWordDropOverlay() }
            }
    ) {
        WordDropPopover(
            word = bonus.word,
            state = effectiveWordDropState,
            theme = theme,
            currentLanguage = currentLanguage,
            isAlreadySavedInSrs = isAlreadySaved,
            beakAtBottom = if (wordDropAnchorInRoot != null) placement.beakAtBottom else false,
            beakCenterXFraction = if (wordDropAnchorInRoot != null) placement.beakCenterXFraction else 0.5f,
            onSpeakNormal = { text ->
                onSpeakIsolatedWord?.invoke(text, SpeechManager.ISOLATED_NORMAL_RATE) ?: onSpeakText(text)
            },
            onSpeakSlow = { text ->
                onSpeakIsolatedWord?.invoke(text, SpeechManager.ISOLATED_SLOW_RATE) ?: onSpeakText(text)
            },
            onSaveToSrs = { card ->
                if (!isAlreadySaved) {
                    locallySavedBonusWords[normalizedKey] = true
                    val resolvedBonus = if (bonus.translation.isBlank() && card != null && card.translation.isNotBlank()) {
                        bonus.copy(translation = card.translation)
                    } else {
                        bonus
                    }
                    onSaveBonusWordToSrs(resolvedBonus, selectedBonusContext)
                }
            },
            onOpenFullCard = {
                selectedBonusWord = null
                wordDropAnchorInRoot = null
                activeOverlay = ChatActiveOverlay.NONE
                onPromoteWordDropToFullCard()
            },
            onEnrichWithAi = onRefreshWordDropWithAi,
            onDismiss = closeWordDropOverlay,
            modifier = Modifier
                .then(
                    if (rootSize.width > 0 && rootSize.height > 0 && popupSize.width > 0 && popupSize.height > 0) {
                        Modifier.offset { IntOffset(placement.offsetX, placement.offsetY) }
                    } else {
                        Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 16.dp)
                    }
                )
                .onGloballyPositioned { coords ->
                    if (popupSize != coords.size) {
                        popupSize = coords.size
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { /* consome toque dentro do balão */ }
                }
        )
    }
}

@Composable
internal fun ChatEditResubmitDialog(
    targetMsg: ChatMessage,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    editingUserMessageState: MutableState<ChatMessage?>,
    editingDraftTextState: MutableState<String>,
    onEditAndResubmitMessage: (String, String) -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val readingFont = LexiFonts.Reading
    val uiFont = LexiFonts.Ui
    var editingUserMessage by editingUserMessageState
    var editingDraftText by editingDraftTextState
    Dialog(
        onDismissRequest = { editingUserMessage = null },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background.copy(alpha = if (theme.isDark) 0.58f else 0.42f))
                .pointerInput(Unit) { detectTapGestures { editingUserMessage = null } }
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            LexiGlassModalContainer(
                theme = theme,
                cornerRadius = tokens.radiusModal,
                contentPadding = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .testTag("edit_resubmit_dialog")
                    .pointerInput(Unit) { detectTapGestures { } }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Editar e reenviar",
                        fontFamily = readingFont,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Uma nova resposta será gerada a partir desta mensagem.",
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    OutlinedTextField(
                        value = editingDraftText,
                        onValueChange = { editingDraftText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp)
                            .lexiClarityMask()
                            .testTag("edit_resubmit_text_field"),
                        textStyle = TextStyle(fontSize = 14.sp, color = colors.textPrimary, fontFamily = uiFont),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { editingUserMessage = null },
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("edit_resubmit_cancel_btn")
                        ) {
                            Text(
                                text = I18n.t("close", currentLanguage),
                                color = colors.textSecondary,
                                fontFamily = uiFont
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        LexiActionButton(
                            text = "Reenviar",
                            onClick = {
                                val updated = editingDraftText.trim()
                                if (updated.isNotEmpty()) {
                                    onEditAndResubmitMessage(targetMsg.id, updated)
                                    editingUserMessage = null
                                }
                            },
                            enabled = editingDraftText.isNotBlank(),
                            theme = theme,
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("edit_resubmit_confirm_btn")
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatDocLanguageModal(
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    showDocLanguageModalState: MutableState<Boolean>,
    activeSessionTargetLanguage: String?,
    activeDocument: Documento?,
    effectiveAttachedDocs: List<Documento>,
    excludeDocumentFromNextTurn: Boolean,
    studyPrefs: StudyPreferences,
    onAccentTextColor: Color,
    onOverrideSessionLanguage: (String) -> Unit,
    onToggleExcludeDocumentFromNextTurn: () -> Unit,
    onDetachDocument: (String) -> Unit,
    onOpenAddContent: () -> Unit,
    onSelectConversationMode: (ChatConversationMode, String) -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val readingFont = LexiFonts.Reading
    val uiFont = LexiFonts.Ui
    var showDocLanguageModal by showDocLanguageModalState
    val currentEntry = com.example.core.language.LanguageCatalog.entryOrNull(activeSessionTargetLanguage)
    Dialog(
        onDismissRequest = { showDocLanguageModal = false },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background.copy(alpha = if (theme.isDark) 0.58f else 0.42f))
                .pointerInput(Unit) { detectTapGestures { showDocLanguageModal = false } }
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            LexiGlassModalContainer(
                theme = theme,
                cornerRadius = tokens.radiusModal,
                contentPadding = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .testTag("chat_doc_language_modal")
                    .pointerInput(Unit) { detectTapGestures { } }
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = activeDocument?.nome ?: I18n.t("free_chat_label", currentLanguage),
                                    fontFamily = readingFont,
                                    style = MaterialTheme.typography.chatBody,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (currentEntry != null) {
                                        "${currentEntry.flagEmoji} Idioma ativo: ${currentEntry.displayNamePt}"
                                    } else {
                                        "🌐 Nenhum idioma selecionado"
                                    },
                                    fontFamily = uiFont,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent
                                )
                            }
                        }
                        IconButton(
                            onClick = { showDocLanguageModal = false },
                            modifier = Modifier
                                .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                .bounceClick()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = I18n.t("close", currentLanguage),
                                tint = colors.textSecondary
                            )
                        }
                    }

                    activeDocument?.resumoEstrutural?.takeIf { it.isNotBlank() }?.let { summary ->
                        Surface(
                            color = colors.surface,
                            shape = RoundedCornerShape(tokens.radiusSmall),
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = summary,
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Text(
                        text = "Corrigir idioma desta sessão:",
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )

                    val sessionLanguageOptions = remember {
                        com.example.core.language.LanguageCatalog.allStudyLanguages.map { entry ->
                            com.example.ui.components.LexiLanguageOption(
                                code = entry.bcp47Code,
                                flagEmoji = entry.flagEmoji,
                                title = entry.displayNamePt,
                                subtitle = entry.bcp47Code,
                                testTag = "chat_lang_override_${entry.isoCode}"
                            )
                        }
                    }
                    com.example.ui.components.LexiLanguageDrawerSelector(
                        theme = theme,
                        options = sessionLanguageOptions,
                        selectedCode = activeSessionTargetLanguage,
                        onSelect = { opt ->
                            onOverrideSessionLanguage(opt.code)
                            showDocLanguageModal = false
                        },
                        placeholderText = "Selecionar idioma desta sessão",
                        toggleTestTag = "chat_lang_override_drawer_toggle",
                        listTestTag = "chat_lang_override_drawer_list"
                    )

                    if (effectiveAttachedDocs.isNotEmpty()) {
                        androidx.compose.material3.HorizontalDivider(color = colors.border)
                        LexiActionButton(
                            text = androidx.compose.ui.res.stringResource(
                                if (excludeDocumentFromNextTurn) {
                                    com.example.R.string.chat_resume_doc_turn
                                } else {
                                    com.example.R.string.chat_pause_doc_turn
                                }
                            ),
                            onClick = {
                                onToggleExcludeDocumentFromNextTurn()
                                showDocLanguageModal = false
                            },
                            outlined = !excludeDocumentFromNextTurn,
                            containerColor = if (excludeDocumentFromNextTurn) colors.warningSoft else colors.surface,
                            contentColor = if (excludeDocumentFromNextTurn) colors.warning else colors.accent,
                            theme = theme,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("chat_toggle_exclude_doc_btn")
                        )
                    }

                    androidx.compose.material3.HorizontalDivider(color = colors.border)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_attached_docs_section"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Conteúdos neste chat (${effectiveAttachedDocs.size})",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        if (effectiveAttachedDocs.isEmpty()) {
                            Text(
                                text = "Nenhum documento ou texto anexado a este chat ainda.",
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        } else {
                            effectiveAttachedDocs.forEach { doc ->
                                Surface(
                                    color = colors.surface,
                                    shape = RoundedCornerShape(tokens.radiusSmall),
                                    border = BorderStroke(1.dp, colors.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Description,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = doc.nome,
                                                fontFamily = uiFont,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${doc.tipoOrigem} • ${doc.idiomaDetectado}",
                                                fontFamily = uiFont,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary,
                                                maxLines = 1
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDetachDocument(doc.id) },
                                            modifier = Modifier
                                                .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                                .bounceClick()
                                                .testTag("chat_detach_doc_${doc.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Desvincular ${doc.nome}",
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        LexiActionButton(
                            text = "Adicionar conteúdo a este chat",
                            icon = Icons.Filled.Add,
                            onClick = {
                                showDocLanguageModal = false
                                onOpenAddContent()
                            },
                            outlined = true,
                            contentColor = colors.accent,
                            theme = theme,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("chat_session_add_content_btn")
                        )
                    }

                    androidx.compose.material3.HorizontalDivider(color = colors.border)
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.example.R.string.chat_mode_title),
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChatConversationMode.entries.forEach { mode ->
                            val selected = studyPrefs.conversationMode == mode
                            Surface(
                                color = if (selected) colors.accentSoft else colors.surface,
                                shape = RoundedCornerShape(tokens.radiusPill),
                                border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                                modifier = Modifier
                                    .heightIn(min = tokens.touchTargetMin)
                                    .bouncingClickable {
                                        val scenarioId = if (mode == ChatConversationMode.ROLEPLAY && studyPrefs.roleplayScenarioId.isBlank()) {
                                            RoleplayScenarioCatalog.scenarios.first().id
                                        } else {
                                            studyPrefs.roleplayScenarioId
                                        }
                                        onSelectConversationMode(mode, scenarioId)
                                    }
                                    .testTag("chat_mode_${mode.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = mode.labelPt,
                                        fontFamily = uiFont,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) colors.accent else colors.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (studyPrefs.conversationMode == ChatConversationMode.ROLEPLAY) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RoleplayScenarioCatalog.scenarios.forEach { scenario ->
                                val selected = studyPrefs.roleplayScenarioId == scenario.id
                                Surface(
                                    color = if (selected) colors.accent else colors.card,
                                    shape = RoundedCornerShape(tokens.radiusSmall),
                                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                                    modifier = Modifier
                                        .heightIn(min = tokens.touchTargetMin)
                                        .bouncingClickable {
                                            onSelectConversationMode(ChatConversationMode.ROLEPLAY, scenario.id)
                                            showDocLanguageModal = false
                                        }
                                        .testTag("chat_roleplay_${scenario.id}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = androidx.compose.ui.res.stringResource(scenario.titleRes),
                                            fontFamily = uiFont,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) onAccentTextColor else colors.textPrimary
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
}
