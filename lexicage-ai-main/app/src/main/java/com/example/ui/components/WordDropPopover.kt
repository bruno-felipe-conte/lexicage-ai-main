package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.wordcard.EnrichedWordCard
import com.example.data.wordcard.EnrichedWordCardUiState
import com.example.model.ThemeConfig
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.ux.LocalReducedMotion
import kotlin.math.roundToInt
import com.example.ui.theme.chipLabel

/**
 * Resultado geométrico de posicionamento do balão-gota ancorado à palavra (E60 / RF-205).
 */
@Immutable
internal data class WordDropPlacement(
    val offsetX: Int,
    val offsetY: Int,
    val beakAtBottom: Boolean,
    val beakCenterXFraction: Float
)

/**
 * Calcula posição segura do balão-gota dentro do container pai, evitando corte nas bordas
 * e invertendo abaixo da palavra quando não houver folga suficiente no topo.
 */
internal fun computeWordDropPlacement(
    anchorInContainer: Offset,
    containerSize: IntSize,
    popupSize: IntSize,
    topSafeMarginPx: Int,
    horizontalMarginPx: Int,
    gapPx: Int
): WordDropPlacement {
    if (containerSize.width <= 0 || containerSize.height <= 0 || popupSize.width <= 0 || popupSize.height <= 0) {
        return WordDropPlacement(
            offsetX = horizontalMarginPx.coerceAtLeast(0),
            offsetY = topSafeMarginPx.coerceAtLeast(0),
            beakAtBottom = true,
            beakCenterXFraction = 0.5f
        )
    }

    val safeMargin = horizontalMarginPx.coerceAtLeast(0)
    val maxOffsetX = (containerSize.width - popupSize.width - safeMargin).coerceAtLeast(safeMargin)
    val idealOffsetX = (anchorInContainer.x - popupSize.width * 0.5f).roundToInt()
    val offsetX = idealOffsetX.coerceIn(safeMargin, maxOffsetX)

    val safeTop = topSafeMarginPx.coerceAtLeast(0)
    val aboveY = anchorInContainer.y.roundToInt() - popupSize.height - gapPx
    val maxOffsetY = (containerSize.height - popupSize.height - safeMargin).coerceAtLeast(safeTop)

    val (offsetY, beakAtBottom) = if (aboveY >= safeTop) {
        aboveY.coerceAtMost(maxOffsetY) to true
    } else {
        val belowY = (anchorInContainer.y.roundToInt() + gapPx)
            .coerceIn(safeTop, maxOffsetY)
        belowY to false
    }

    val beakFraction = ((anchorInContainer.x - offsetX) / popupSize.width.toFloat())
        .coerceIn(0.14f, 0.86f)

    return WordDropPlacement(
        offsetX = offsetX,
        offsetY = offsetY,
        beakAtBottom = beakAtBottom,
        beakCenterXFraction = beakFraction
    )
}

/**
 * Forma orgânica de gota/popover Liquid Glass com bico suave apontando para a palavra tocada.
 */
private fun dropBubbleShape(
    cornerRadiusPx: Float,
    beakWidthPx: Float,
    beakHeightPx: Float,
    beakAtBottom: Boolean,
    beakCenterXFraction: Float
): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@GenericShape

    val bh = beakHeightPx.coerceAtMost(h * 0.18f)
    val bw = beakWidthPx.coerceAtMost(w * 0.35f)
    val topBody = if (beakAtBottom) 0f else bh
    val bottomBody = if (beakAtBottom) h - bh else h
    val r = cornerRadiusPx.coerceAtMost(minOf(w, bottomBody - topBody) * 0.45f)

    val minBeakCenter = r + bw * 0.5f + 4f
    val maxBeakCenter = (w - r - bw * 0.5f - 4f).coerceAtLeast(minBeakCenter)
    val beakCenterX = (w * beakCenterXFraction).coerceIn(minBeakCenter, maxBeakCenter)
    val beakLeft = beakCenterX - bw * 0.5f
    val beakRight = beakCenterX + bw * 0.5f

    moveTo(r, topBody)

    if (!beakAtBottom) {
        lineTo(beakLeft, topBody)
        quadraticTo(
            beakCenterX - bw * 0.18f, topBody - bh * 0.45f,
            beakCenterX, 0f
        )
        quadraticTo(
            beakCenterX + bw * 0.18f, topBody - bh * 0.45f,
            beakRight, topBody
        )
    }

    lineTo(w - r, topBody)
    quadraticTo(w, topBody, w, topBody + r)
    lineTo(w, bottomBody - r)
    quadraticTo(w, bottomBody, w - r, bottomBody)

    if (beakAtBottom) {
        lineTo(beakRight, bottomBody)
        quadraticTo(
            beakCenterX + bw * 0.18f, bottomBody + bh * 0.45f,
            beakCenterX, h
        )
        quadraticTo(
            beakCenterX - bw * 0.18f, bottomBody + bh * 0.45f,
            beakLeft, bottomBody
        )
    }

    lineTo(r, bottomBody)
    quadraticTo(0f, bottomBody, 0f, bottomBody - r)
    lineTo(0f, topBody + r)
    quadraticTo(0f, topBody, r, topBody)
    close()
}

/**
 * Balão em formato de gota Liquid Glass para consulta rápida de palavra no Chat (E60 / RF-205..RF-210).
 */
@Composable
fun WordDropPopover(
    word: String,
    state: EnrichedWordCardUiState,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    isAlreadySavedInSrs: Boolean,
    beakAtBottom: Boolean,
    beakCenterXFraction: Float,
    onSpeakNormal: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    onSaveToSrs: (EnrichedWordCard?) -> Unit,
    onOpenFullCard: () -> Unit,
    onEnrichWithAi: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val typo = MaterialTheme.typography
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current

    val cornerPx = with(density) { tokens.radiusModal.toPx() }
    val beakWPx = with(density) { 22.dp.toPx() }
    val beakHPx = with(density) { 11.dp.toPx() }
    val bubbleShape = dropBubbleShape(
        cornerRadiusPx = cornerPx,
        beakWidthPx = beakWPx,
        beakHeightPx = beakHPx,
        beakAtBottom = beakAtBottom,
        beakCenterXFraction = beakCenterXFraction
    )

    val loadedCard: EnrichedWordCard? = when (state) {
        is EnrichedWordCardUiState.Loaded -> state.card
        is EnrichedWordCardUiState.Error -> state.fallbackCard
        is EnrichedWordCardUiState.Loading -> null
    }
    val displayWord = loadedCard?.word?.takeIf { it.isNotBlank() } ?: word

    val enterAnim = if (reducedMotion) {
        fadeIn()
    } else {
        fadeIn() + scaleIn(
            initialScale = 0.90f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 460f)
        )
    }
    val exitAnim = if (reducedMotion) fadeOut() else fadeOut() + scaleOut(targetScale = 0.94f)

    AnimatedVisibility(
        visible = true,
        enter = enterAnim,
        exit = exitAnim,
        modifier = modifier
    ) {
        val topBeakPad = if (beakAtBottom) 14.dp else 23.dp
        val bottomBeakPad = if (beakAtBottom) 23.dp else 14.dp

        Box(
            modifier = Modifier
                .widthIn(min = 264.dp, max = 336.dp)
                .shadow(
                    elevation = if (theme.isDark) 16.dp else 12.dp,
                    shape = bubbleShape,
                    clip = false
                )
                .clip(bubbleShape)
                .background(tokens.surfaceModalTranslucent)
                .border(BorderStroke(tokens.borderHairline, tokens.cardElevatedBorder), bubbleShape)
                .padding(start = 14.dp, end = 14.dp, top = topBeakPad, bottom = bottomBeakPad)
                .semantics {
                    contentDescription = "Detalhes da palavra $displayWord"
                }
                .testTag("bonus_word_dialog")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Cabeçalho compacto: palavra + controles de áudio isolado + fechar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = displayWord,
                        style = typo.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(tokens.touchTargetMin)
                                .clip(CircleShape)
                                .background(colors.accentSoft)
                                .bouncingClickable { onSpeakNormal(displayWord) }
                                .semantics {
                                    contentDescription = "Ouvir $displayWord em velocidade normal"
                                }
                                .testTag("bonus_word_listen_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = I18n.t("listen_pronunciation", currentLanguage),
                                tint = colors.accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .clip(RoundedCornerShape(tokens.radiusSmall))
                                .background(colors.surface)
                                .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(tokens.radiusSmall))
                                .bouncingClickable { onSpeakSlow(displayWord) }
                                .padding(horizontal = 8.dp)
                                .semantics {
                                    contentDescription = "Ouvir $displayWord devagar"
                                }
                                .testTag("word_drop_listen_slow_btn"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SlowMotionVideo,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "0,65x",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                                .testTag("bonus_word_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = I18n.t("close", currentLanguage),
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Pronúncia estruturada por idioma + leitura silabada PT-BR
                val ptBrPron = loadedCard?.pronunciationPtBr.orEmpty()
                val nativePron = loadedCard?.pronunciation.orEmpty().trim()
                if (ptBrPron.isNotBlank()) {
                    Surface(
                        color = colors.accentSoft,
                        shape = RoundedCornerShape(tokens.radiusSmall),
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Como falar (BR): $ptBrPron",
                                fontFamily = LexiFonts.Ui,
                                style = MaterialTheme.typography.chipLabel,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("word_drop_pronunciation_ptbr")
                            )
                            if (nativePron.isNotBlank() &&
                                !nativePron.equals(displayWord, ignoreCase = true) &&
                                !nativePron.equals("/${displayWord.lowercase()}/", ignoreCase = true)
                            ) {
                                Text(
                                    text = "Fonética / IPA: $nativePron",
                                    fontFamily = LexiFonts.Mono,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("word_drop_pronunciation_native")
                                )
                            }
                            val tip = loadedCard?.articulationTipPtBr.orEmpty()
                            if (tip.isNotBlank()) {
                                Text(
                                    text = "Dica de boca: $tip",
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    lineHeight = 17.sp,
                                    color = colors.textSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("word_drop_articulation_tip")
                                )
                            }
                        }
                    }
                }

                // Conceito & significado em PT-BR (ou carregamento)
                when (state) {
                    is EnrichedWordCardUiState.Loading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Buscando conceito e pronúncia...",
                                style = typo.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }

                    else -> {
                        val concept = loadedCard?.conceptNative
                            ?.takeIf { it.isNotBlank() }
                            ?: loadedCard?.translation
                            ?.takeIf { it.isNotBlank() }
                            ?: "Palavra selecionada do diálogo."
                        val translation = loadedCard?.translation.orEmpty()

                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.testTag("word_drop_concept_ptbr")
                        ) {
                            if (translation.isNotBlank() && !concept.equals(translation, ignoreCase = true)) {
                                Text(
                                    text = translation,
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.chipLabel,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = concept,
                                style = typo.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val needsEnrichButton = state is EnrichedWordCardUiState.Error ||
                            loadedCard?.source == "LOCAL_FALLBACK"
                        if (needsEnrichButton) {
                            val notice = (state as? EnrichedWordCardUiState.Loaded)?.notice
                                ?: (state as? EnrichedWordCardUiState.Error)?.message
                            if (!notice.isNullOrBlank()) {
                                Text(
                                    text = notice,
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = onEnrichWithAi,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = tokens.touchTargetMin)
                                    .testTag("word_drop_enrich_ai_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Enriquecer com IA",
                                    fontFamily = LexiFonts.Ui,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent
                                )
                            }
                        }
                    }
                }

                // Rodapé: Salvar no SRS + Ver completo (>= 48dp cada)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            if (!isAlreadySavedInSrs) {
                                onSaveToSrs(loadedCard)
                            }
                        },
                        enabled = !isAlreadySavedInSrs,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("bonus_word_save_srs_button")
                    ) {
                        Icon(
                            imageVector = if (isAlreadySavedInSrs) Icons.Filled.CheckCircle else Icons.Filled.BookmarkAdd,
                            contentDescription = null,
                            tint = if (isAlreadySavedInSrs) colors.success else colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isAlreadySavedInSrs) {
                                I18n.t("saved_in_srs", currentLanguage)
                            } else {
                                I18n.t("save_to_srs", currentLanguage)
                            },
                            color = if (isAlreadySavedInSrs) colors.success else colors.accent,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    TextButton(
                        onClick = onOpenFullCard,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = tokens.touchTargetMin)
                            .testTag("word_drop_open_full_btn")
                    ) {
                        Text(
                            text = "Ver completo",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
