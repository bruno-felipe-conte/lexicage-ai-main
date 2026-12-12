package com.example.ui.lexico

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.flashcards.FSRS
import com.example.model.FSRSCard
import com.example.model.FSRSRating
import com.example.model.LemmaItem
import com.example.model.ThemeConfig
import com.example.ui.components.LexiActionButton
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.components.SrsRatingBar
import com.example.ui.components.TtsPlayButton
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.gentlePulse

/**
 * Banner modular de revisão rápida FSRS em fila reativa (dueAt <= now) com fluxo
 * Ver resposta -> 4 botões de avaliação + intervalos (Parte B / B7).
 */
fun LazyListScope.quickReviewBannerItem(
    currentReviewItem: LemmaItem?,
    pendingCount: Int,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onSpeakText: (String) -> Unit,
    onConfirmReviewForgot: (String) -> Unit,
    onConfirmReviewSuccess: (String) -> Unit,
    onConfirmReviewEasy: (String) -> Unit,
    onConfirmReviewHard: (String) -> Unit = onConfirmReviewForgot,
    onPrefetchAudio: (String) -> Unit = {}
) {
    if (currentReviewItem == null) return
    item(key = "quick_review_banner_${currentReviewItem.id}") {
        val colors = theme.colors
        val tokens = LocalLexiTokens.current
        val typo = MaterialTheme.typography
        var isRevealed by rememberSaveable(currentReviewItem.id) { mutableStateOf(false) }

        val previewCard = remember(
            currentReviewItem.id,
            currentReviewItem.stability,
            currentReviewItem.difficulty,
            currentReviewItem.repetitions,
            currentReviewItem.lapses,
            currentReviewItem.dueAt,
            currentReviewItem.lastReviewAt
        ) {
            FSRSCard(
                id = currentReviewItem.id,
                lemma = currentReviewItem.lemma,
                translation = currentReviewItem.translation,
                pos = currentReviewItem.pos,
                ipa = "",
                exampleSentence = currentReviewItem.exampleSentence,
                exampleTranslation = "",
                culturalNote = "",
                stability = if (currentReviewItem.stability > 0.0) currentReviewItem.stability else 1.0,
                difficulty = if (currentReviewItem.difficulty > 0.0) currentReviewItem.difficulty else 5.0,
                reps = currentReviewItem.repetitions,
                lapses = currentReviewItem.lapses,
                lastReview = currentReviewItem.lastReviewAt,
                nextReview = currentReviewItem.dueAt
            )
        }
        val intervals = remember(previewCard) { FSRS.previewIntervals(previewCard) }

        LexiSurfaceCard(
            theme = theme,
            translucent = false,
            cornerRadius = tokens.radiusLarge,
            contentPadding = 16.dp,
            modifier = Modifier.testTag("quick_review_banner")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .gentlePulse(active = true)
                            .clip(CircleShape)
                            .background(colors.warning)
                    )
                    Text(
                        text = String.format(
                            I18n.t("review_banner", currentLanguage),
                            pendingCount
                        ),
                        style = typo.labelLarge,
                        color = colors.textPrimary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TtsPlayButton(
                        textToSpeak = currentReviewItem.lemma,
                        theme = theme,
                        onSpeak = onSpeakText,
                        onPrefetch = onPrefetchAudio,
                        prefetchKey = currentReviewItem.id,
                        contentDescription = I18n.t("listen_pronunciation", currentLanguage),
                        testTagValue = "review_tts_lemma_btn"
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentReviewItem.lemma,
                            style = typo.titleLarge,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        if (isRevealed) {
                            Text(
                                text = currentReviewItem.translation,
                                style = typo.bodyMedium,
                                color = colors.accent
                            )
                            val example = currentReviewItem.exampleSentence
                            if (example.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "“$example”",
                                        style = typo.bodySmall,
                                        color = colors.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TtsPlayButton(
                                        textToSpeak = example,
                                        theme = theme,
                                        onSpeak = onSpeakText,
                                        onPrefetch = onPrefetchAudio,
                                        prefetchKey = "${currentReviewItem.id}_ex",
                                        contentDescription = stringResource(R.string.flashcard_listen_example),
                                        testTagValue = "review_tts_example_btn"
                                    )
                                }
                            }
                        } else {
                            val promptSentence = currentReviewItem.clozeSentence.ifBlank { currentReviewItem.exampleSentence }
                            if (promptSentence.isNotBlank()) {
                                Text(
                                    text = promptSentence,
                                    style = typo.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!isRevealed) {
                    LexiActionButton(
                        text = stringResource(R.string.flashcard_show_answer),
                        onClick = { isRevealed = true },
                        theme = theme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("review_show_answer_button")
                    )
                } else {
                    SrsRatingBar(
                        intervals = intervals,
                        theme = theme,
                        onSelectRating = { rating ->
                            when (rating) {
                                FSRSRating.AGAIN -> onConfirmReviewForgot(currentReviewItem.id)
                                FSRSRating.HARD -> onConfirmReviewHard(currentReviewItem.id)
                                FSRSRating.GOOD -> onConfirmReviewSuccess(currentReviewItem.id)
                                FSRSRating.EASY -> onConfirmReviewEasy(currentReviewItem.id)
                            }
                        },
                        tagForRating = { rating ->
                            when (rating) {
                                FSRSRating.AGAIN -> "review_forgot_button"
                                FSRSRating.HARD -> "review_hard_button"
                                FSRSRating.GOOD -> "review_remembered_button"
                                FSRSRating.EASY -> "review_easy_button"
                            }
                        }
                    )
                }
            }
        }
    }
}
