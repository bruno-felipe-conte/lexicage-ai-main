package com.example.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import com.example.ui.ux.LocalReducedMotion
import kotlinx.coroutines.delay

/**
 * Tokens de movimento do design system: durações, easing e molas calmas (sem quique),
 * no espírito do M3/Gemini. Sempre combine com [LocalReducedMotion].
 */
object LexiMotion {
    /** Durações canônicas (ms). */
    const val Short = 150
    const val Medium = 300
    const val Long = 500

    /** Easing "emphasized" do M3. */
    val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Escala ao pressionar (sutil, 97%). */
    const val PressScale = 0.97f

    /** Opacidade ao pressionar. */
    const val PressAlpha = 0.88f

    /** Ciclo do brilho em gradiente do estado "pensando". */
    const val ThinkingGlowMs = 1600

    /** Ciclo do shimmer de carregamento. */
    const val ShimmerMs = 1400

    /** Intervalo de revelação do streaming (~1 frame a 60 fps). */
    const val StreamTickMs = 16

    /** Mola padrão para entradas/transições: amortecida (0.9), sem quique perceptível. */
    fun <T> springDefault(): SpringSpec<T> =
        spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)

    /** Mola de pressionar: sem quique, resposta rápida. */
    fun <T> springPress(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
}

/**
 * Microinteração tátil de feedback de clique com mola calma ([LexiMotion.springPress]).
 * Fornece escala sutil (97%), leve redução de opacidade e semântica Role.Button para TalkBack.
 * Respeita [LocalReducedMotion] (RF-94 / E43).
 */
fun Modifier.bouncingClickable(
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClick: () -> Unit
): Modifier = composed {
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion) {
        return@composed this.clickable(
            enabled = enabled,
            role = role,
            onClick = onClick
        )
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) LexiMotion.PressScale else 1f,
        animationSpec = LexiMotion.springPress(),
        label = "bounceScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (isPressed && enabled) LexiMotion.PressAlpha else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "bounceAlpha"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick
        )
}

/**
 * Modifier puro para animação de escala ao pressionar (mola calma, 97%)
 * em botões e superfícies que já possuem gerenciamento próprio de onClick.
 */
fun Modifier.bounceClick(): Modifier = composed {
    if (LocalReducedMotion.current) return@composed this
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) LexiMotion.PressScale else 1f,
        animationSpec = LexiMotion.springPress(),
        label = "bounceScaleModifier"
    )

    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Pulso sutil em GPU (graphicsLayer) para estados ativos como microfone ouvindo ou gravação.
 * Desativado automaticamente quando [LocalReducedMotion] for verdadeiro (RF-94 / E43).
 */
fun Modifier.gentlePulse(active: Boolean): Modifier = composed {
    if (!active || LocalReducedMotion.current) return@composed this
    val transition = rememberInfiniteTransition(label = "gentlePulse")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    this.graphicsLayer {
        scaleX = pulse
        scaleY = pulse
    }
}

/**
 * Entrada escalonada suave para cards e seções principais.
 */
@Composable
fun LexiStaggeredReveal(
    index: Int = 0,
    content: @Composable () -> Unit
) {
    if (LocalReducedMotion.current) {
        content()
        return
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (index > 0) delay((index.coerceAtMost(6) * 35L))
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(220)) +
            slideInVertically(
                animationSpec = tween(240, easing = FastOutSlowInEasing),
                initialOffsetY = { (it * 0.08f).toInt() }
            )
    ) {
        content()
    }
}

/**
 * Efeito shimmer de alta performance para Skeletons de carregamento.
 * Utiliza interpolação linear acelerada em GPU com gradiente contínuo (estático sob Reduced Motion).
 */
fun Modifier.lexiShimmer(
    baseColor: Color,
    highlightColor: Color
): Modifier = composed {
    if (LocalReducedMotion.current) {
        return@composed this.background(baseColor)
    }
    val transition = rememberInfiniteTransition(label = "lexiShimmer")
    val translateAnim = transition.animateFloat(
        initialValue = -350f,
        targetValue = 950f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = LexiMotion.ShimmerMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerTranslate"
    )

    val colors = remember(baseColor, highlightColor) {
        listOf(baseColor, highlightColor, baseColor)
    }

    this.drawWithCache {
        onDrawBehind {
            val offset = translateAnim.value
            drawRect(
                brush = Brush.linearGradient(
                    colors = colors,
                    start = Offset(offset, offset),
                    end = Offset(offset + 260f, offset + 260f)
                )
            )
        }
    }
}
