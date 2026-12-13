package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.ui.ux.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ceil

/** Glifo do cursor de streaming (bloco 3/8 à esquerda). */
const val LEXI_STREAMING_CURSOR: String = "▍"

/** Parâmetros padrão de [LexiStreamingText]. */
object LexiStreamingTextDefaults {
    /** Quantos caracteres finais aparecem com opacidade reduzida enquanto o texto é revelado. */
    const val FadeTailChars: Int = 12

    /** Opacidade mínima do último caractere da cauda. */
    const val TailMinAlpha: Float = 0.35f

    /**
     * Intervalo entre passos de revelação. Passos grossos (~25/s em vez de 60/s) reduzem o
     * trabalho por quadro; a revelação também avança por palavras inteiras.
     */
    const val RevealTickMs: Long = 40L

    /** Passo mínimo/máximo de revelação por tick (antes de completar a palavra corrente). */
    const val MinStep: Int = 4
    const val MaxStep: Int = 8

    /** Quantos caracteres além do passo podem ser revelados para completar uma palavra. */
    const val MaxWordExtend: Int = 16

    /**
     * Acima deste atraso (caracteres ainda não revelados) a revelação salta para perto do fim
     * (mantendo só [JumpKeepChars] a revelar), para não ficar atrás de streams rápidos da nuvem.
     */
    const val JumpBacklog: Int = 200
    const val JumpKeepChars: Int = 48

    /** Textos maiores que isto aparecem inteiros, sem animação de revelação nem cauda esmaecida. */
    const val LongTextChars: Int = 1500

    /** Período do pulso do cursor. */
    const val CursorPulseMs: Int = 530
}

/**
 * Próximo índice revelado a partir de [revealed] (função pura, testável).
 *
 * Revela 4–8 caracteres por tick conforme o atraso e completa a palavra corrente (até
 * [LexiStreamingTextDefaults.MaxWordExtend] caracteres a mais). Com atraso acima de
 * [LexiStreamingTextDefaults.JumpBacklog] salta para perto do fim; com texto acima de
 * [LexiStreamingTextDefaults.LongTextChars] revela tudo. Nunca corta um par substituto (emoji).
 */
internal fun lexiNextRevealIndex(text: String, revealed: Int): Int {
    val length = text.length
    val current = revealed.coerceIn(0, length)
    val backlog = length - current
    if (backlog <= 0) return length
    if (length > LexiStreamingTextDefaults.LongTextChars) return length
    if (backlog > LexiStreamingTextDefaults.JumpBacklog) {
        var target = length - LexiStreamingTextDefaults.JumpKeepChars
        // Recua até o início da palavra (limitado) para o salto não cortar palavras.
        val floor = (target - LexiStreamingTextDefaults.MaxWordExtend).coerceAtLeast(current + 1)
        while (target > floor && !text[target - 1].isWhitespace()) target--
        if (target in 1 until length && Character.isHighSurrogate(text[target - 1])) target++
        if (target > current) return target.coerceAtMost(length)
    }
    val step = when {
        backlog > 48 -> LexiStreamingTextDefaults.MaxStep
        backlog > 16 -> 6
        else -> LexiStreamingTextDefaults.MinStep
    }
    var next = (current + step).coerceAtMost(length)
    // Palavras inteiras: avança até o próximo espaço (limitado).
    val limit = (next + LexiStreamingTextDefaults.MaxWordExtend).coerceAtMost(length)
    while (next < limit && !text[next].isWhitespace()) next++
    if (next in 1 until length && Character.isHighSurrogate(text[next - 1])) next++
    return next.coerceAtMost(length)
}

/**
 * Texto de resposta em streaming (P8): revela [text] progressivamente (por palavras, a cada
 * ~[LexiStreamingTextDefaults.RevealTickMs]), mostra os últimos ~12 caracteres revelados com
 * opacidade menor e um cursor `▍` pulsante enquanto [isStreaming] (ou enquanto ainda há texto a
 * revelar).
 *
 * Desempenho:
 * - O [Text] é diagramado com todo o texto recebido; a revelação só recorta o desenho e ajusta a
 *   altura reportada (sem novo layout do parágrafo a cada passo). Novo layout ocorre apenas quando
 *   chega texto novo do stream.
 * - A cauda esmaecida é um gradiente desenhado sobre a última linha (máscara `DstIn`), sem spans
 *   por caractere.
 * - O cursor é uma camada própria: o pulso só altera o alpha da camada (sem redesenhar o texto).
 * - Texto acima de [LexiStreamingTextDefaults.LongTextChars] aparece inteiro; atraso acima de
 *   [LexiStreamingTextDefaults.JumpBacklog] salta para perto do fim.
 *
 * Com [LocalReducedMotion] o texto aparece inteiro de imediato, sem cauda esmaecida e com cursor
 * estático. Para acessibilidade expõe o [text] completo (sem cursor) como texto semântico.
 *
 * @param style estilo do texto; [color] tem prioridade sobre `style.color`.
 * @param cursorColor cor do cursor; por padrão a cor do texto.
 */
@Composable
fun LexiStreamingText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    cursorColor: Color = Color.Unspecified,
    isStreaming: Boolean = true,
    fadeTailChars: Int = LexiStreamingTextDefaults.FadeTailChars
) {
    val reducedMotion = LocalReducedMotion.current
    val textColor = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    val resolvedCursorColor = cursorColor.takeOrElse { textColor }
    val textLength = text.length
    val skipAnimation = reducedMotion || textLength > LexiStreamingTextDefaults.LongTextChars

    val revealedState = remember { mutableIntStateOf(if (skipAnimation) textLength else 0) }
    val tick = remember { StreamingTickHolder() }

    LaunchedEffect(text, skipAnimation) {
        if (skipAnimation) {
            revealedState.intValue = text.length
            return@LaunchedEffect
        }
        if (revealedState.intValue > text.length) revealedState.intValue = text.length
        while (revealedState.intValue < text.length) {
            val now = withFrameMillis { it }
            val elapsed = now - tick.lastTickMs
            if (tick.lastTickMs >= 0L && elapsed in 0 until LexiStreamingTextDefaults.RevealTickMs) {
                delay(LexiStreamingTextDefaults.RevealTickMs - elapsed)
                continue
            }
            tick.lastTickMs = now
            revealedState.intValue = lexiNextRevealIndex(text, revealedState.intValue)
        }
    }

    // Lido só em layout/desenho (não recompõe a cada passo).
    val currentRevealed: () -> Int = {
        if (skipAnimation) textLength else revealedState.intValue.coerceIn(0, textLength)
    }
    // Recompõe apenas quando a revelação termina/recomeça.
    val stillRevealing by remember(textLength, skipAnimation) {
        derivedStateOf { !skipAnimation && revealedState.intValue < textLength }
    }
    val showCursor = isStreaming || stillRevealing
    val fadeTail = !skipAnimation && showCursor && fadeTailChars > 0

    val annotated = remember(text, showCursor) {
        buildAnnotatedString {
            append(text)
            if (showCursor) {
                // Reserva o espaço do cursor no fim; o desenho visível fica na camada do cursor.
                withStyle(SpanStyle(color = Color.Transparent)) {
                    append(LEXI_STREAMING_CURSOR)
                }
            }
        }
    }

    val cursorAlpha: State<Float> = if (showCursor && !reducedMotion) {
        rememberInfiniteTransition(label = "lexiStreamingCursor").animateFloat(
            initialValue = 1f,
            targetValue = 0.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = LexiStreamingTextDefaults.CursorPulseMs,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "lexiStreamingCursorAlpha"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val layoutHolder = remember { StreamingLayoutHolder() }
    val clipPathHolder = remember { Path() }
    val semanticText = remember(text) { AnnotatedString(text) }
    // A4: leitores de tela não recebem cada delta (ruído), mas são avisados quando a resposta
    // termina; o nó é um irmão porque `clearAndSetSemantics` apaga a semântica dos descendentes.
    val announceDone = !isStreaming && !stillRevealing && text.isNotBlank()
    val doneLabel = com.example.data.I18n.tOr("streaming_reply_done", "Resposta do tutor concluída")

    Box(modifier = modifier, propagateMinConstraints = true) {
        if (announceDone) {
            Box(
                modifier = Modifier
                    .size(1.dp)
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = doneLabel
                    }
            )
        }
    Box(
        modifier = Modifier.clearAndSetSemantics { this.text = semanticText },
        propagateMinConstraints = true
    ) {
        Text(
            text = annotated,
            modifier = Modifier
                // Altura reportada = até a linha revelada (o parágrafo não é diagramado de novo).
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val textLayout = layoutHolder.layout
                    val revealed = currentRevealed()
                    val height = if (textLayout == null || revealed >= textLength) {
                        placeable.height
                    } else {
                        val line = textLayout.getLineForOffset(revealed)
                        ceil(textLayout.getLineBottom(line)).toInt()
                            .coerceIn(constraints.minHeight, placeable.height)
                    }
                    layout(placeable.width, height) { placeable.place(0, 0) }
                }
                .graphicsLayer {
                    compositingStrategy = if (fadeTail) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    }
                }
                .drawWithContent {
                    val textLayout = layoutHolder.layout
                    val revealed = currentRevealed()
                    if (textLayout == null || (revealed >= textLength && !fadeTail)) {
                        drawContent()
                        return@drawWithContent
                    }
                    val line = textLayout.getLineForOffset(revealed)
                    val lineTop = textLayout.getLineTop(line)
                    val lineBottom = textLayout.getLineBottom(line)
                    val x = textLayout.getHorizontalPosition(revealed, usePrimaryDirection = true)
                    val rtl = textLayout.getParagraphDirection(revealed) == ResolvedTextDirection.Rtl
                    if (revealed >= textLength) {
                        drawContent()
                    } else {
                        val path = clipPathHolder
                        path.reset()
                        if (lineTop > 0f) path.addRect(Rect(0f, 0f, size.width, lineTop))
                        if (rtl) {
                            path.addRect(Rect(x, lineTop, size.width, lineBottom))
                        } else {
                            path.addRect(Rect(0f, lineTop, x, lineBottom))
                        }
                        clipPath(path) { this@drawWithContent.drawContent() }
                    }
                    if (fadeTail && revealed > 0) {
                        var tailStart = (revealed - fadeTailChars).coerceAtLeast(0)
                        if (textLayout.getLineForOffset(tailStart) != line) {
                            tailStart = textLayout.getLineStart(line)
                        }
                        val startX = textLayout.getHorizontalPosition(tailStart, usePrimaryDirection = true)
                        if (abs(x - startX) > 1f) {
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        textColor.copy(alpha = 1f),
                                        textColor.copy(alpha = LexiStreamingTextDefaults.TailMinAlpha)
                                    ),
                                    startX = startX,
                                    endX = x
                                ),
                                topLeft = Offset(minOf(startX, x), lineTop),
                                size = Size(abs(x - startX), lineBottom - lineTop),
                                blendMode = BlendMode.DstIn
                            )
                        }
                    }
                },
            color = textColor,
            style = style,
            onTextLayout = { layoutHolder.layout = it }
        )
        if (showCursor) {
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    // Pulso: só o alpha da camada muda (sem redesenhar texto nem cursor).
                    .graphicsLayer { alpha = cursorAlpha.value.coerceIn(0f, 1f) }
                    .drawBehind {
                        val textLayout = layoutHolder.layout ?: return@drawBehind
                        val revealed = currentRevealed()
                        val left: Float
                        val top: Float
                        val lineHeight: Float
                        if (revealed >= textLength) {
                            // Cursor no glifo reservado ao fim do texto.
                            val layoutText = textLayout.layoutInput.text
                            val cursorIndex = layoutText.length - 1
                            if (cursorIndex < 0 ||
                                layoutText.text.substring(cursorIndex) != LEXI_STREAMING_CURSOR
                            ) {
                                return@drawBehind
                            }
                            val box = runCatching { textLayout.getBoundingBox(cursorIndex) }.getOrNull()
                                ?: return@drawBehind
                            left = box.left
                            top = box.top
                            lineHeight = box.height
                        } else {
                            val line = textLayout.getLineForOffset(revealed)
                            left = textLayout.getHorizontalPosition(revealed, usePrimaryDirection = true)
                            top = textLayout.getLineTop(line)
                            lineHeight = textLayout.getLineBottom(line) - top
                        }
                        val barHeight = lineHeight * 0.72f
                        val barWidth = (lineHeight * 0.24f).coerceAtLeast(2.dp.toPx())
                        drawRect(
                            color = resolvedCursorColor,
                            topLeft = Offset(left + 1.dp.toPx(), top + (lineHeight - barHeight) / 2f),
                            size = Size(barWidth, barHeight)
                        )
                    }
            )
        }
    }
    }
}

private class StreamingLayoutHolder {
    var layout: TextLayoutResult? = null
}

private class StreamingTickHolder {
    var lastTickMs: Long = -1L
}
