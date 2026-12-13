package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ThemeConfig
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.theme.gentlePulse
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.chipLabel

/**
 * Confirmação embutida sem modal (E40 / RF-77):
 * 1º toque expande suavemente para "Confirmar?" por [timeoutMs] (padrão 3s);
 * 2º toque confirma a ação; sem 2º toque retorna automaticamente ao ícone original.
 */
@Composable
fun LexiInlineConfirmButton(
    icon: ImageVector,
    confirmLabel: String,
    onConfirm: () -> Unit,
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    timeoutMs: Long = 3000L
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    var isConfirming by remember { mutableStateOf(false) }

    LaunchedEffect(isConfirming) {
        if (isConfirming) {
            delay(timeoutMs)
            isConfirming = false
        }
    }

    val shape = RoundedCornerShape(tokens.radiusPill)
    Box(
        modifier = modifier
            .widthIn(min = tokens.touchTargetMin)
            .heightIn(min = tokens.touchTargetMin)
            .animateContentSize(animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f))
            .clip(shape)
            .background(if (isConfirming) colors.warningSoft else Color.Transparent)
            .then(
                if (isConfirming) {
                    Modifier.border(1.dp, colors.warning.copy(alpha = 0.7f), shape)
                } else {
                    Modifier
                }
            )
            .bouncingClickable {
                if (!isConfirming) {
                    isConfirming = true
                } else {
                    isConfirming = false
                    onConfirm()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (isConfirming) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = colors.warning,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = confirmLabel,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.warning,
                    maxLines = 1,
                    softWrap = false
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Botão de cópia com morphing suave Copiar -> Check (E40 / RF-77) por [resetDelayMs] ms.
 */
@Composable
fun LexiCopyMorphButton(
    textToCopy: String,
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    onCopied: () -> Unit = {},
    contentDescription: String = "Copiar texto",
    resetDelayMs: Long = 1500L
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val clipboard = LocalClipboardManager.current
    val currentTextToCopy by rememberUpdatedState(textToCopy)
    val currentOnCopied by rememberUpdatedState(onCopied)
    var copyPulseCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(copyPulseCount) {
        if (copyPulseCount > 0) {
            delay(resetDelayMs)
            copyPulseCount = 0
        }
    }

    val isCopied = copyPulseCount > 0
    Box(
        modifier = modifier
            .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
            .clip(CircleShape)
            .bouncingClickable {
                clipboard.setText(AnnotatedString(currentTextToCopy))
                copyPulseCount += 1
                currentOnCopied()
            },
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = isCopied,
            transitionSpec = {
                (fadeIn(tween(150)) + scaleIn(initialScale = 0.72f))
                    .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.72f))
            },
            label = "copyMorph"
        ) { isDone ->
            Icon(
                imageVector = if (isDone) Icons.Filled.Check else Icons.Filled.ContentCopy,
                contentDescription = contentDescription,
                tint = if (isDone) colors.success else colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Botão "Pressionar para confirmar" (Hold-to-Confirm 1,2s — E40 / RF-77) para ações críticas.
 */
@Composable
fun LexiHoldToConfirmButton(
    label: String,
    onConfirmed: () -> Unit,
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    holdDurationMs: Long = 1200L
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentOnConfirmed by rememberUpdatedState(onConfirmed)
    val fillTint = colors.warning.copy(alpha = 0.28f)
    val shape = RoundedCornerShape(tokens.radiusMedium)

    Box(
        modifier = modifier
            .heightIn(min = tokens.touchTargetMin)
            .clip(shape)
            .background(colors.warningSoft)
            .border(1.dp, colors.warning.copy(alpha = 0.65f), shape)
            .drawBehind {
                val p = progress.value.coerceIn(0f, 1f)
                if (p > 0f) {
                    drawRect(
                        color = fillTint,
                        size = Size(width = size.width * p, height = size.height)
                    )
                }
            }
            .pointerInput(holdDurationMs) {
                detectTapGestures(
                    onPress = {
                        var completed = false
                        val animJob = scope.launch {
                            progress.snapTo(0f)
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = holdDurationMs.toInt().coerceAtLeast(200),
                                    easing = LinearEasing
                                )
                            )
                            completed = true
                            currentOnConfirmed()
                            progress.snapTo(0f)
                        }
                        tryAwaitRelease()
                        if (!completed) {
                            animJob.cancel()
                            scope.launch {
                                progress.animateTo(0f, tween(180))
                            }
                        }
                    }
                )
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = LexiFonts.Ui,
            style = MaterialTheme.typography.chipLabel,
            fontWeight = FontWeight.SemiBold,
            color = colors.warning,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Pílula discreta de "Desfazer" com linha de tempo de [durationMs] ms encolhendo (E40 / RF-77).
 */
@Composable
fun LexiUndoBanner(
    message: String,
    undoLabel: String,
    onUndo: () -> Unit,
    onTimeout: () -> Unit,
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    durationMs: Long = 5000L,
    eventKey: Any = message
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val remainingFraction = remember { Animatable(1f) }
    val currentOnTimeout by rememberUpdatedState(onTimeout)
    var dismissed by remember(eventKey) { mutableStateOf(false) }
    var timerJob by remember(eventKey) { mutableStateOf<Job?>(null) }

    LaunchedEffect(eventKey, durationMs) {
        dismissed = false
        val job = launch {
            remainingFraction.snapTo(1f)
            remainingFraction.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = durationMs.toInt().coerceAtLeast(300), easing = LinearEasing)
            )
            if (!dismissed) {
                currentOnTimeout()
            }
        }
        timerJob = job
        job.join()
    }

    val shape = RoundedCornerShape(tokens.radiusMedium)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("lexi_undo_banner"),
        shape = shape,
        color = colors.card,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = message,
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.chipLabel,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(
                    onClick = {
                        dismissed = true
                        timerJob?.cancel()
                        onUndo()
                    },
                    modifier = Modifier
                        .heightIn(min = tokens.touchTargetMin)
                        .testTag("lexi_undo_action_btn")
                ) {
                    Text(
                        text = undoLabel,
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chipLabel,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(remainingFraction.value.coerceIn(0f, 1f))
                    .height(2.dp)
                    .background(colors.accent)
            )
        }
    }
}

/**
 * Indicador de pensamento orgânico com ponto pulsante suave (E40 / RF-80).
 */
@Composable
fun LexiBreathingStatusRow(
    label: String,
    theme: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .gentlePulse(active = true)
                .background(colors.accent)
        )
        Text(
            text = label,
            fontFamily = LexiFonts.Ui,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = colors.textSecondary
        )
    }
}

/**
 * Máscara de gradiente alpha (DstIn offscreen) nas bordas de viewport roláveis horizontalmente (E40.1).
 * Deve ser aplicada ANTES de `.horizontalScroll(...)`.
 */
fun Modifier.horizontalEdgeFade(
    showStart: Boolean = true,
    showEnd: Boolean = true,
    edgeWidth: Dp = 16.dp
): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val px = edgeWidth.toPx().coerceAtMost(size.width / 4f)
        if (px > 0f && size.height > 0f) {
            if (showStart) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color.Transparent.copy(alpha = 1f)),
                        startX = 0f,
                        endX = px
                    ),
                    topLeft = Offset.Zero,
                    size = Size(px, size.height),
                    blendMode = BlendMode.DstIn
                )
            }
            if (showEnd) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent.copy(alpha = 1f), Color.Transparent),
                        startX = size.width - px,
                        endX = size.width
                    ),
                    topLeft = Offset(size.width - px, 0f),
                    size = Size(px, size.height),
                    blendMode = BlendMode.DstIn
                )
            }
        }
    }
