package com.example.ui.lexico

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.wordcard.EnrichedWordCard
import com.example.data.wordcard.EnrichedWordCardUiState
import com.example.model.ThemeConfig
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiGlassModalContainer
import com.example.ui.components.LexiPillBadge
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.theme.chipLabel

/**
 * Modal reutilizável do Card Enriquecido + Tabela de Conjugação Verbal (E50 / RF-124, RF-125).
 * Consumido pelo Léxico e preparado para abertura direta ao tocar peças do Tetris (E51).
 */
@Composable
fun EnrichedWordCardModal(
    word: String,
    state: EnrichedWordCardUiState,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onDismiss: () -> Unit,
    onSpeak: (String) -> Unit,
    onRefreshWithAi: () -> Unit,
    onPracticeInChat: (String) -> Unit,
    onPracticeInWriting: ((String) -> Unit)? = null,
    onSpeakSlow: ((String) -> Unit)? = null,
    isSavedInSrs: Boolean? = null,
    onSaveToSrs: ((EnrichedWordCard) -> Unit)? = null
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
                .pointerInput(onDismiss) { detectTapGestures { onDismiss() } }
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            LexiGlassModalContainer(
                theme = theme,
                cornerRadius = tokens.radiusModal,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .testTag("enriched_word_card_modal")
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val loadedCard: EnrichedWordCard? = when (state) {
                    is EnrichedWordCardUiState.Loaded -> state.card
                    is EnrichedWordCardUiState.Error -> state.fallbackCard
                    is EnrichedWordCardUiState.Loading -> null
                }

                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val activeWord = loadedCard?.word ?: word
                        Box(
                            modifier = Modifier
                                .size(tokens.touchTargetMin)
                                .clip(CircleShape)
                                .background(colors.accentSoft)
                                .bouncingClickable { onSpeak(activeWord) }
                                .testTag("word_card_tts_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = I18n.t("listen_pronunciation", currentLanguage),
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .clip(RoundedCornerShape(tokens.radiusSmall))
                                .background(colors.surface)
                                .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(tokens.radiusSmall))
                                .bouncingClickable { (onSpeakSlow ?: onSpeak)(activeWord) }
                                .padding(horizontal = 8.dp)
                                .testTag("word_card_tts_slow_btn"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SlowMotionVideo,
                                contentDescription = "Ouvir devagar",
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "0,65x",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeWord,
                                style = typo.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val pronunciationPtBr = loadedCard?.pronunciationPtBr.orEmpty()
                            if (pronunciationPtBr.isNotBlank()) {
                                Text(
                                    text = "BR: $pronunciationPtBr",
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent,
                                    modifier = Modifier.testTag("word_card_pronunciation_ptbr")
                                )
                            }
                            val articulationTip = loadedCard?.articulationTipPtBr.orEmpty()
                            if (articulationTip.isNotBlank()) {
                                Text(
                                    text = articulationTip,
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelSmall,
                                    lineHeight = 14.sp,
                                    color = colors.textSecondary,
                                    modifier = Modifier.testTag("word_card_articulation_tip")
                                )
                            }
                            val pronunciation = loadedCard?.pronunciation.orEmpty()
                            if (pronunciation.isNotBlank()) {
                                Text(
                                    text = pronunciation,
                                    fontFamily = LexiFonts.Mono,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    modifier = Modifier.testTag("word_card_pronunciation")
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                            .testTag("word_card_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = I18n.t("close", currentLanguage),
                            tint = colors.textSecondary
                        )
                    }
                }

                when (state) {
                    is EnrichedWordCardUiState.Loading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                color = colors.accent,
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Enriquecendo card e conjugação...",
                                style = typo.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    is EnrichedWordCardUiState.Loaded -> {
                        if (!state.notice.isNullOrBlank()) {
                            OfflineNoticeBanner(
                                text = state.notice,
                                theme = theme
                            )
                        }
                        EnrichedCardDetailsBody(
                            card = state.card,
                            theme = theme,
                            onSpeak = onSpeak
                        )
                    }

                    is EnrichedWordCardUiState.Error -> {
                        OfflineNoticeBanner(
                            text = state.message,
                            theme = theme
                        )
                        state.fallbackCard?.let { fallback ->
                            EnrichedCardDetailsBody(
                                card = fallback,
                                theme = theme,
                                onSpeak = onSpeak
                            )
                        }
                    }
                }

                // Ações finais (>= 48dp)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onSaveToSrs != null && loadedCard != null) {
                        val saved = isSavedInSrs == true
                        LexiActionButton(
                            text = if (saved) {
                                I18n.t("saved_in_srs", currentLanguage)
                            } else {
                                I18n.t("save_to_srs", currentLanguage)
                            },
                            icon = if (saved) Icons.Default.CheckCircle else Icons.Default.BookmarkAdd,
                            outlined = true,
                            contentColor = if (saved) colors.success else colors.accent,
                            enabled = !saved,
                            onClick = { onSaveToSrs(loadedCard) },
                            theme = theme,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("word_card_save_srs_btn")
                        )
                    }

                    LexiActionButton(
                        text = "Atualizar com IA",
                        icon = Icons.Default.Refresh,
                        outlined = true,
                        contentColor = colors.accent,
                        enabled = state !is EnrichedWordCardUiState.Loading,
                        onClick = onRefreshWithAi,
                        theme = theme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("word_card_refresh_ai_btn")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LexiActionButton(
                            text = "Praticar no Chat",
                            icon = Icons.Default.AutoAwesome,
                            onClick = { onPracticeInChat(loadedCard?.word ?: word) },
                            theme = theme,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = tokens.touchTargetMin)
                                .testTag("word_card_practice_chat_btn")
                        )
                        if (onPracticeInWriting != null) {
                            LexiActionButton(
                                text = "Na Escrita",
                                icon = Icons.Default.EditNote,
                                outlined = true,
                                contentColor = colors.accent,
                                onClick = { onPracticeInWriting(loadedCard?.word ?: word) },
                                theme = theme,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("word_card_practice_writing_btn")
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun OfflineNoticeBanner(
    text: String,
    theme: ThemeConfig
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    Surface(
        color = colors.warningSoft,
        shape = RoundedCornerShape(tokens.radiusSmall),
        border = BorderStroke(1.dp, colors.warning),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("word_card_offline_notice")
    ) {
        Text(
            text = text,
            fontFamily = LexiFonts.Ui,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
            modifier = Modifier.padding(10.dp)
        )
    }
}

@Composable
private fun EnrichedCardDetailsBody(
    card: EnrichedWordCard,
    theme: ThemeConfig,
    onSpeak: (String) -> Unit
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val typo = MaterialTheme.typography

    // Conceito bilíngue
    LexiSurfaceCard(
        theme = theme,
        translucent = false,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 12.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Conceito (${card.languageCode.uppercase()})",
                style = typo.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colors.accent
            )
            Text(
                text = card.conceptStudied,
                style = typo.bodyMedium,
                color = colors.textPrimary,
                modifier = Modifier.testTag("word_card_concept_studied")
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.border.copy(alpha = 0.5f))
            )
            Text(
                text = "Conceito (${card.nativeLanguageCode.uppercase()})",
                style = typo.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colors.accent
            )
            Text(
                text = card.conceptNative,
                style = typo.bodyMedium,
                color = colors.textPrimary,
                modifier = Modifier.testTag("word_card_concept_native")
            )
        }
    }

    // Tradução & Significado
    LexiSurfaceCard(
        theme = theme,
        translucent = false,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 12.dp,
        modifier = Modifier.testTag("word_card_meaning")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Tradução: ${card.translation}",
                style = typo.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            Text(
                text = card.meaning,
                style = typo.bodySmall,
                color = colors.textSecondary
            )
        }
    }

    // Exemplo em contexto
    if (card.exampleSentence.isNotBlank()) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(tokens.radiusMedium),
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("word_card_example")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Exemplo em uso",
                        style = typo.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent
                    )
                    IconButton(
                        onClick = { onSpeak(card.exampleSentence) },
                        modifier = Modifier
                            .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                            .testTag("word_card_speak_example_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Ouvir exemplo",
                            tint = colors.accent
                        )
                    }
                }
                Text(
                    text = "“${card.exampleSentence}”",
                    style = typo.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = colors.textPrimary
                )
                if (card.exampleTranslation.isNotBlank()) {
                    Text(
                        text = card.exampleTranslation,
                        style = typo.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }

    // Tabela de Conjugação Verbal (RF-125)
    if (card.isVerb) {
        LexiSurfaceCard(
            theme = theme,
            translucent = false,
            cornerRadius = tokens.radiusMedium,
            contentPadding = 12.dp,
            modifier = Modifier.testTag("word_card_conjugation_section")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Conjugação Verbal",
                    style = typo.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )

                val highlightMeta = listOf(
                    card.verbInfinitive.takeIf { it.isNotBlank() },
                    card.conjugationGroup.takeIf { it.isNotBlank() },
                    card.currentFormLabel.takeIf { it.isNotBlank() }
                ).filterNotNull().joinToString(" · ")

                if (highlightMeta.isNotBlank()) {
                    LexiPillBadge(
                        text = highlightMeta,
                        containerColor = colors.accentSoft,
                        contentColor = colors.accent,
                        modifier = Modifier.testTag("word_card_conjugation_highlight_badge")
                    )
                }

                if (card.conjugationSections.isNotEmpty()) {
                    card.conjugationSections.forEach { section ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = section.tenseOrAspect,
                                style = typo.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary
                            )
                            section.rows.forEach { row ->
                                Surface(
                                    color = if (row.isHighlighted) colors.accentSoft else colors.background,
                                    shape = RoundedCornerShape(tokens.radiusSmall),
                                    border = BorderStroke(
                                        1.dp,
                                        if (row.isHighlighted) colors.accent else colors.border
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .let { base ->
                                            if (row.isHighlighted) {
                                                base.testTag("word_card_conjugation_active_row")
                                            } else {
                                                base
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = row.personOrLabel,
                                            fontFamily = LexiFonts.Ui,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (row.isHighlighted) FontWeight.Bold else FontWeight.Normal,
                                            color = if (row.isHighlighted) colors.accent else colors.textSecondary
                                        )
                                        Text(
                                            text = row.form,
                                            fontFamily = LexiFonts.Reading,
                                            style = MaterialTheme.typography.chipLabel,
                                            fontWeight = if (row.isHighlighted) FontWeight.Bold else FontWeight.Medium,
                                            color = if (row.isHighlighted) colors.accent else colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (!card.supportsConjugationTable) {
                    Text(
                        text = "Este idioma usa partículas/aspecto contextual no lugar de flexão por pessoa.",
                        style = typo.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}
