package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ThemeColors
import com.example.ui.theme.LexiMotion
import com.example.ui.ux.LocalReducedMotion
import androidx.compose.material3.MaterialTheme

/** Descrição acessível padrão do esqueleto de carregamento da Conversa. */
const val LEXI_SHIMMER_LOADING_REPLY_DESCRIPTION: String = "Carregando resposta"

/** Descrição acessível padrão do esqueleto de extração de lemas. */
const val LEXI_SHIMMER_LEMMA_EXTRACTION_DESCRIPTION: String = "Extraindo lemas morfológicos..."

private val ShimmerPlaceholderShape = com.example.ui.theme.LexiShapes.extraSmall

@Composable
fun rememberLexiShimmerBrush(colors: ThemeColors): Brush {
    if (LocalReducedMotion.current) {
        return Brush.linearGradient(
            colors = listOf(
                colors.border.copy(alpha = 0.28f),
                colors.accentSoft.copy(alpha = 0.45f)
            )
        )
    }
    val transition = rememberInfiniteTransition(label = "lexi_shimmer_transition")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1100f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lexi_shimmer_offset"
    )

    val shimmerColors = listOf(
        colors.border.copy(alpha = 0.28f),
        colors.accentSoft.copy(alpha = 0.78f),
        colors.border.copy(alpha = 0.28f)
    )

    return Brush.linearGradient(
        colors = shimmerColors,
        start = Offset(x = translateAnim - 320f, y = 0f),
        end = Offset(x = translateAnim, y = 180f)
    )
}

/**
 * Preenchimento shimmer de um placeholder (esqueleto) como Modifier (P9).
 *
 * Usa `drawWithCache` com a largura REAL do elemento: a faixa de brilho tem ~60% da largura e
 * atravessa o placeholder de ponta a ponta a cada [LexiMotion.ShimmerMs], qualquer que seja o
 * tamanho. O progresso é lido só na fase de desenho (sem recomposição por frame). Com
 * [LocalReducedMotion] o preenchimento é um gradiente estático.
 *
 * Substitui `clip(shape).background(rememberLexiShimmerBrush(colors))`.
 */
fun Modifier.lexiShimmerPlaceholder(
    colors: ThemeColors,
    shape: Shape = ShimmerPlaceholderShape
): Modifier = composed {
    val baseColor = colors.border.copy(alpha = 0.28f)
    if (LocalReducedMotion.current) {
        val staticBrush = remember(baseColor, colors.accentSoft) {
            Brush.linearGradient(listOf(baseColor, colors.accentSoft.copy(alpha = 0.45f)))
        }
        return@composed this
            .clip(shape)
            .background(staticBrush)
    }
    val highlightColor = colors.accentSoft.copy(alpha = 0.78f)
    val progress = rememberInfiniteTransition(label = "lexi_shimmer_placeholder").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = LexiMotion.ShimmerMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lexi_shimmer_placeholder_progress"
    )
    val shimmerColors = remember(baseColor, highlightColor) {
        listOf(baseColor, highlightColor, baseColor)
    }
    this.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val width = size.width
        val band = (width * 0.6f).coerceAtLeast(48.dp.toPx())
        onDrawBehind {
            // Percorre de -band até width: a faixa entra pela esquerda e sai pela direita.
            val startX = -band + progress.value * (width + band)
            drawOutline(
                outline = outline,
                brush = Brush.horizontalGradient(
                    colors = shimmerColors,
                    startX = startX,
                    endX = startX + band
                )
            )
        }
    }
}

@Composable
fun LemmaResultsShimmerCard(
    colors: ThemeColors,
    modifier: Modifier = Modifier,
    loadingDescription: String = LEXI_SHIMMER_LEMMA_EXTRACTION_DESCRIPTION
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .testTag("lemma_extraction_shimmer")
            .clearAndSetSemantics {
                contentDescription = loadingDescription
                liveRegion = LiveRegionMode.Polite
            },
        shape = MaterialTheme.shapes.small,
        color = colors.background,
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Extraindo lemas morfológicos...",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent
                )
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(16.dp)
                        .lexiShimmerPlaceholder(colors, MaterialTheme.shapes.extraSmall)
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isNarrow = maxWidth < 340.dp
                if (isNarrow) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) {
                            ShimmerLemmaTilePlaceholder(
                                colors = colors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ShimmerLemmaTilePlaceholder(
                                    colors = colors,
                                    modifier = Modifier.weight(1f)
                                )
                                ShimmerLemmaTilePlaceholder(
                                    colors = colors,
                                    modifier = Modifier.weight(1f)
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
private fun ShimmerLemmaTilePlaceholder(
    colors: ThemeColors,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(colors.surface)
            .border(1.dp, colors.border.copy(alpha = 0.4f), MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(13.dp)
                    .lexiShimmerPlaceholder(colors)
            )
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(11.dp)
                    .lexiShimmerPlaceholder(colors)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(11.dp)
                .lexiShimmerPlaceholder(colors)
        )
    }
}

/**
 * Esqueleto da resposta da Conversa enquanto a IA pensa.
 *
 * @param label rótulo do cabeçalho do card; `null` omite o cabeçalho (ex.: quando o balão
 *   "pensando" já mostra a etapa da geração). Antes era fixo em "Extraindo lemas...", que não
 *   descreve o chat.
 * @param loadingDescription anúncio do TalkBack (região viva educada).
 * @param framed `false` remove fundo/borda/recuo próprios para usar o esqueleto dentro de outro balão.
 */
@Composable
fun ConversaShimmerResultCard(
    colors: ThemeColors,
    modifier: Modifier = Modifier,
    label: String? = null,
    loadingDescription: String = lexiString("chat_loading_reply_a11y", LEXI_SHIMMER_LOADING_REPLY_DESCRIPTION),
    framed: Boolean = true
) {
    val cardShape = RoundedCornerShape(
        topStart = 12.dp,
        topEnd = 12.dp,
        bottomStart = 2.dp,
        bottomEnd = 12.dp
    )
    Column(
        modifier = modifier
            .fillMaxWidth(if (framed) 0.86f else 1f)
            .then(
                if (framed) {
                    Modifier
                        .clip(cardShape)
                        .background(colors.card)
                        .border(1.dp, colors.border, MaterialTheme.shapes.small)
                        .padding(12.dp)
                } else {
                    Modifier
                }
            )
            .testTag("conversa_lemma_shimmer")
            .clearAndSetSemantics {
                contentDescription = loadingDescription
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (label != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.accent
                )
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(12.dp)
                        .lexiShimmerPlaceholder(colors)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .height(13.dp)
                .lexiShimmerPlaceholder(colors)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .height(13.dp)
                .lexiShimmerPlaceholder(colors)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.58f)
                .height(13.dp)
                .lexiShimmerPlaceholder(colors)
        )

        Spacer(modifier = Modifier.height(2.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .width(74.dp)
                    .height(22.dp)
                    .lexiShimmerPlaceholder(colors, MaterialTheme.shapes.extraSmall)
            )
            Box(
                modifier = Modifier
                    .width(88.dp)
                    .height(22.dp)
                    .lexiShimmerPlaceholder(colors, MaterialTheme.shapes.extraSmall)
            )
        }
    }
}
