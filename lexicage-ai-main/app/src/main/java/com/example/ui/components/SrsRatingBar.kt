package com.example.ui.components

import com.example.ui.theme.onColorFor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.flashcards.FSRS
import com.example.model.FSRSCard
import com.example.model.FSRSRating
import com.example.model.ThemeConfig
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import androidx.compose.material3.MaterialTheme

/**
 * Barra unificada de avaliação SRS (Errei / Difícil / Lembrei / Fácil) com intervalo previsto
 * calculado via [FSRS.previewIntervals], reutilizada em Flashcards, QuickReviewBanner e Chat (Parte B).
 */
@Composable
fun SrsRatingBar(
    intervals: Map<FSRSRating, String>,
    theme: ThemeConfig,
    onSelectRating: (FSRSRating) -> Unit,
    modifier: Modifier = Modifier,
    suggestedRating: FSRSRating? = null,
    tagForRating: (FSRSRating) -> String = { "srs_btn_${it.name.lowercase()}" }
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val onAccentColor = onColorFor(colors.accent)

    val againLabel = stringResource(R.string.srs_btn_again)
    val hardLabel = stringResource(R.string.srs_btn_hard)
    val goodLabel = stringResource(R.string.srs_btn_good)
    val easyLabel = stringResource(R.string.srs_btn_easy)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("srs_rating_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FSRSRating.entries.forEach { rating ->
            val isSuggested = suggestedRating == rating
            val label = when (rating) {
                FSRSRating.AGAIN -> againLabel
                FSRSRating.HARD -> hardLabel
                FSRSRating.GOOD -> goodLabel
                FSRSRating.EASY -> easyLabel
            }
            val interval = intervals[rating].orEmpty()
            val containerColor = when (rating) {
                FSRSRating.AGAIN -> colors.surface
                FSRSRating.HARD -> colors.warningSoft
                FSRSRating.GOOD -> colors.accent
                FSRSRating.EASY -> colors.successSoft
            }
            val contentColor = when (rating) {
                FSRSRating.AGAIN -> colors.textSecondary
                FSRSRating.HARD -> colors.warning
                FSRSRating.GOOD -> onAccentColor
                FSRSRating.EASY -> colors.success
            }
            val borderColor = when {
                isSuggested -> colors.accent
                rating == FSRSRating.AGAIN -> colors.border
                rating == FSRSRating.HARD -> colors.warning.copy(alpha = 0.45f)
                rating == FSRSRating.GOOD -> colors.accent
                else -> colors.success.copy(alpha = 0.45f)
            }
            val borderWidth = if (isSuggested) 2.dp else 1.dp

            Surface(
                color = containerColor,
                shape = RoundedCornerShape(tokens.radiusSmall),
                border = BorderStroke(borderWidth, borderColor),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = tokens.touchTargetMin)
                    .bouncingClickable { onSelectRating(rating) }
                    .testTag(tagForRating(rating))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (isSuggested) "★ $label" else label,
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (rating == FSRSRating.GOOD || isSuggested) FontWeight.Bold else FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (interval.isNotBlank()) {
                        Text(
                            text = interval,
                            fontFamily = LexiFonts.Mono,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = contentColor.copy(alpha = 0.88f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SrsRatingBar(
    card: FSRSCard,
    theme: ThemeConfig,
    onSelectRating: (FSRSRating) -> Unit,
    modifier: Modifier = Modifier,
    suggestedRating: FSRSRating? = null,
    desiredRetention: Double = FSRS.TARGET_R,
    tagForRating: (FSRSRating) -> String = { "srs_btn_${it.name.lowercase()}" }
) {
    val intervals = remember(card.id, card.stability, card.difficulty, card.reps, card.lapses, desiredRetention) {
        FSRS.previewIntervals(card, desiredRetention = desiredRetention)
    }
    SrsRatingBar(
        intervals = intervals,
        theme = theme,
        onSelectRating = onSelectRating,
        modifier = modifier,
        suggestedRating = suggestedRating,
        tagForRating = tagForRating
    )
}
