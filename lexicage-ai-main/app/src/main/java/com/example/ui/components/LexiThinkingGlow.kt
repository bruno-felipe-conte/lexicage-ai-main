package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LexiMotion
import com.example.ui.ux.LocalReducedMotion

/**
 * Brilho em gradiente animado do estado "pensando" (P9 / estilo Gemini).
 *
 * Desenha um halo suave atrás do conteúdo e um contorno nítido por cima, ambos com um gradiente
 * linear que percorre o contorno em loop a cada [LexiMotion.ThinkingGlowMs]. As cores vêm do tema
 * (`LocalLexiTokens.current.thinkingGradient`), nunca de literais.
 *
 * A animação só invalida o desenho (o progresso é lido dentro de `onDrawWithContent`), sem
 * recomposição nem novo layout por frame. Com [LocalReducedMotion] o gradiente fica estático.
 *
 * Aplique ANTES de `clip`/`background` na cadeia para que o halo possa vazar levemente além da borda.
 *
 * @param shape forma do contorno (a mesma usada no `clip` do balão).
 * @param gradient cores do gradiente, ex.: `LocalLexiTokens.current.thinkingGradient`.
 * @param enabled `false` devolve o modifier sem efeito.
 */
fun Modifier.lexiThinkingGlow(
    shape: Shape,
    gradient: List<Color>,
    enabled: Boolean = true,
    strokeWidth: Dp = 1.5.dp,
    haloWidth: Dp = 6.dp,
    haloAlpha: Float = 0.22f
): Modifier = composed {
    if (!enabled || gradient.isEmpty()) return@composed this
    val reducedMotion = LocalReducedMotion.current
    val progress: State<Float> = if (reducedMotion) {
        remember { mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "lexiThinkingGlow").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = LexiMotion.ThinkingGlowMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "lexiThinkingGlowShift"
        )
    }
    // Repete a 1ª cor no fim para o TileMode.Repeated fechar o loop sem emenda visível.
    val loopColors = remember(gradient) {
        if (gradient.size == 1) listOf(gradient[0], gradient[0]) else gradient + gradient.first()
    }
    this.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val stroke = Stroke(width = strokeWidth.toPx())
        val halo = Stroke(width = haloWidth.toPx())
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        onDrawWithContent {
            val p = progress.value
            val brush = Brush.linearGradient(
                colors = loopColors,
                start = Offset(p * w, p * h),
                end = Offset(w + p * w, h + p * h),
                tileMode = TileMode.Repeated
            )
            drawOutline(outline = outline, brush = brush, alpha = haloAlpha, style = halo)
            drawContent()
            drawOutline(outline = outline, brush = brush, style = stroke)
        }
    }
}
