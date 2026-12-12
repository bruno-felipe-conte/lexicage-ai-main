package com.example.ui.screens

import com.example.ui.theme.LexiFonts
import android.graphics.Bitmap
import android.graphics.Paint
import android.util.Base64
import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.I18n
import com.example.data.ocr.InkStrokeData
import com.example.data.ocr.OfflineOcrModelState
import com.example.model.ThemeConfig
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import androidx.compose.material3.MaterialTheme

@androidx.compose.runtime.Immutable
data class CanvasStroke(
    val points: List<Offset>,
    val strokeWidth: Float,
    val isEraser: Boolean = false,
    val timestamps: List<Long> = emptyList()
) {
    fun toInkStrokeData(): InkStrokeData = InkStrokeData(
        xs = points.map { it.x },
        ys = points.map { it.y },
        timestamps = timestamps
    )
}

/**
 * Funções geométricas de precisão para detecção de proximidade entre o ponto da borracha
 * e os segmentos que compõem cada traço no Canvas (Stroke Eraser).
 */
fun distancePointToSegment(p: Offset, a: Offset, b: Offset): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val l2 = dx * dx + dy * dy
    if (l2 == 0f) {
        val diffX = p.x - a.x
        val diffY = p.y - a.y
        return kotlin.math.sqrt(diffX * diffX + diffY * diffY)
    }
    val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / l2).coerceIn(0f, 1f)
    val projX = a.x + t * dx
    val projY = a.y + t * dy
    val diffX = p.x - projX
    val diffY = p.y - projY
    return kotlin.math.sqrt(diffX * diffX + diffY * diffY)
}

fun isPointNearStroke(point: Offset, stroke: CanvasStroke, threshold: Float): Boolean {
    if (stroke.points.isEmpty()) return false
    if (stroke.points.size == 1) {
        val p = stroke.points.first()
        val dx = p.x - point.x
        val dy = p.y - point.y
        return kotlin.math.sqrt(dx * dx + dy * dy) <= threshold
    }
    for (i in 0 until stroke.points.size - 1) {
        if (distancePointToSegment(point, stroke.points[i], stroke.points[i + 1]) <= threshold) {
            return true
        }
    }
    return false
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DrawingCanvas(
    strokes: List<CanvasStroke>,
    onAddStroke: (CanvasStroke) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClear: () -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    theme: ThemeConfig,
    currentLanguage: AppLanguage,
    onExportAndPerformOcr: (String) -> Unit,
    isPerformingOcr: Boolean,
    showRuledLines: Boolean = true,
    onToggleRuledLines: () -> Unit = {},
    isStylusOnlyMode: Boolean = false,
    onToggleStylusOnlyMode: () -> Unit = {},
    onRemoveStroke: ((CanvasStroke) -> Unit)? = null,
    onRemoveStrokes: ((List<CanvasStroke>) -> Unit)? = null,
    lastTranscribedText: String? = null,
    ocrErrorNotice: String? = null,
    onFocusDraftText: (() -> Unit)? = null,
    isOcrOfflineBlocked: Boolean = false,
    offlineOcrModelState: OfflineOcrModelState = OfflineOcrModelState.Unknown,
    onDownloadOfflineOcrModel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = theme.colors
    val uiFont = LexiFonts.Ui
    val canUseOfflineOcr = offlineOcrModelState == OfflineOcrModelState.Ready
    val effectiveOcrOfflineBlocked = isOcrOfflineBlocked && !canUseOfflineOcr

    var strokeWidthDp by remember { mutableFloatStateOf(4f) }
    var isEraserMode by remember { mutableStateOf(false) }
    var internalShowRuledLines by remember { mutableStateOf(showRuledLines) }
    val effectiveRuledLines = showRuledLines

    var isStylusActive by remember { mutableStateOf(false) }
    var activePointerType by remember { mutableStateOf<PointerType?>(null) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    var currentPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var currentTimestamps by remember { mutableStateOf<List<Long>>(emptyList()) }
    var localWarning by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        val toolbarGlassAlpha = if (theme.isDark) 0.78f else 0.74f
        val toolbarVolumetricBorder = Brush.verticalGradient(
            listOf(
                if (theme.isDark) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.60f),
                colors.border.copy(alpha = 0.40f)
            )
        )

        // Toolbar with Palm Rejection Indicator & Controls (WCAG >= 48dp touch targets)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface.copy(alpha = toolbarGlassAlpha), MaterialTheme.shapes.small)
                .border(androidx.compose.foundation.BorderStroke(1.dp, toolbarVolumetricBorder), MaterialTheme.shapes.small)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Mode Selectors: Pen / Eraser
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (!isEraserMode) colors.accentSoft else Color.Transparent,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { isEraserMode = false }
                        .testTag("button_pen_mode")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Create,
                            contentDescription = I18n.t("pen", currentLanguage),
                            tint = if (!isEraserMode) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = I18n.t("pen", currentLanguage),
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (!isEraserMode) colors.accent else colors.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isEraserMode) colors.accentSoft else Color.Transparent,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { isEraserMode = true }
                        .testTag("button_eraser_mode")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = I18n.t("eraser", currentLanguage),
                            tint = if (isEraserMode) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = I18n.t("eraser", currentLanguage),
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (isEraserMode) colors.accent else colors.textSecondary
                        )
                    }
                }
            }

            // Stroke Width Selector (2dp, 4dp, 8dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(2f to "Fino", 4f to "Médio", 8f to "Grosso").forEach { (width, _) ->
                    val isSelected = strokeWidthDp == width
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isSelected) colors.card else Color.Transparent,
                        border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, colors.border) else null,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clickable { strokeWidthDp = width }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width.dp + 4.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) colors.accent else colors.textPrimary)
                            )
                        }
                    }
                }
            }

            // Ruled Lines, Stylus-Only Mode, Undo, Redo, Clear
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Modo Caneta Exclusiva (Palm Rejection Estrito) Toggle Button
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isStylusOnlyMode) colors.accentSoft else Color.Transparent,
                    border = if (isStylusOnlyMode) androidx.compose.foundation.BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)) else null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { onToggleStylusOnlyMode() }
                        .padding(horizontal = 2.dp)
                        .testTag("button_toggle_stylus_only")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PanTool,
                            contentDescription = if (isStylusOnlyMode) "Modo Caneta Exclusiva Ativo (Dedo Bloqueado)" else "Modo Caneta e Dedo",
                            tint = if (isStylusOnlyMode) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isStylusOnlyMode) "Apenas Caneta" else "Caneta/Dedo",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (isStylusOnlyMode) colors.accent else colors.textSecondary
                        )
                    }
                }

                // Ruled Lines (Pautas) Toggle Button
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (effectiveRuledLines) colors.accentSoft else Color.Transparent,
                    border = if (effectiveRuledLines) androidx.compose.foundation.BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)) else null,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable {
                            internalShowRuledLines = !internalShowRuledLines
                            onToggleRuledLines()
                        }
                        .padding(horizontal = 2.dp)
                        .testTag("button_toggle_ruled_lines")
                ) {
                    Box(
                        modifier = Modifier.padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.FormatLineSpacing,
                            contentDescription = I18n.t("ruled_lines", currentLanguage),
                            tint = if (effectiveRuledLines) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.size(48.dp).testTag("button_undo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = I18n.t("undo", currentLanguage),
                        tint = if (canUndo) colors.textPrimary else colors.textSecondary.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.size(48.dp).testTag("button_redo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = I18n.t("redo", currentLanguage),
                        tint = if (canRedo) colors.textPrimary else colors.textSecondary.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onClear,
                    enabled = strokes.isNotEmpty(),
                    modifier = Modifier.size(48.dp).testTag("button_clear")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = I18n.t("clear_canvas", currentLanguage),
                        tint = if (strokes.isNotEmpty()) colors.textPrimary else colors.textSecondary.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (panOffset != Offset.Zero) {
                    IconButton(
                        onClick = { panOffset = Offset.Zero },
                        modifier = Modifier.size(48.dp).testTag("button_reset_pan")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CenterFocusStrong,
                            contentDescription = "Centralizar tela",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (isStylusOnlyMode) {
            Text(
                text = "Modo Caneta Exclusiva: Apoio da palma permitido (toques de dedo bloqueados no papel)",
                color = colors.accent,
                fontFamily = uiFont,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        } else if (isStylusActive) {
            Text(
                text = "Stylus detectada: Rejeição de palma ativa (toques acidentais ignorados)",
                color = colors.accent,
                fontFamily = uiFont,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Drawing Canvas Surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .background(Color.White)
                .border(1.dp, colors.border, MaterialTheme.shapes.extraSmall)
                // Native MotionEvent filter for hardware stylus detection & strict palm rejection
                .pointerInteropFilter { motionEvent ->
                    val toolType = motionEvent.getToolType(0)
                    if (toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER) {
                        isStylusActive = true
                    }
                    // Palm Rejection Estrito: Se o modo Caneta Exclusiva estiver ativo, rejeita toques simples de dedo
                    if (isStylusOnlyMode && toolType == MotionEvent.TOOL_TYPE_FINGER && motionEvent.pointerCount == 1) {
                        return@pointerInteropFilter true // consome e ignora dedo no canvas
                    }
                    // Palm Rejection: Se a stylus esteve ativa, rejeita eventos de dedo com grande área de contato
                    if (isStylusActive && toolType == MotionEvent.TOOL_TYPE_FINGER && motionEvent.size > 0.35f) {
                        return@pointerInteropFilter true // consome e ignora repouso da palma
                    }
                    false
                }
                .pointerInput(isEraserMode, strokeWidthDp, isStylusOnlyMode, strokes) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val activeChanges = event.changes.filter { it.pressed }

                            if (activeChanges.size >= 2) {
                                // GESTO DE 2 DEDOS: ROLAGEM / PAN DO CANVAS
                                currentPoints = emptyList()
                                var deltaX = 0f
                                var deltaY = 0f
                                for (change in activeChanges) {
                                    val d = change.position - change.previousPosition
                                    deltaX += d.x
                                    deltaY += d.y
                                    change.consume()
                                }
                                val avgDelta = Offset(deltaX / activeChanges.size, deltaY / activeChanges.size)
                                panOffset = Offset(
                                    x = (panOffset.x + avgDelta.x).coerceIn(-1500f, 1500f),
                                    y = (panOffset.y + avgDelta.y).coerceIn(-4000f, 4000f)
                                )
                            } else if (activeChanges.size == 1) {
                                val change = activeChanges.first()
                                val isStylus = change.type == PointerType.Stylus || change.type == PointerType.Eraser
                                if (isStylus) {
                                    isStylusActive = true
                                }

                                // Se Modo Caneta Exclusiva estiver ativo e não for hardware stylus/eraser, descarta terminantemente
                                if (isStylusOnlyMode && !isStylus) {
                                    change.consume()
                                } else {
                                    val canvasPoint = change.position - panOffset

                                    if (isEraserMode) {
                                        // BORRACHA DE TRAÇO INTELIGENTE: apaga o traço individual tocado ou cruzado
                                        val eraserRadius = (strokeWidthDp * 3.5f).coerceAtLeast(24f)
                                        val hitStrokes = strokes.filter { stroke ->
                                            isPointNearStroke(canvasPoint, stroke, eraserRadius + stroke.strokeWidth / 2f)
                                        }
                                        if (hitStrokes.isNotEmpty()) {
                                            if (onRemoveStrokes != null) {
                                                onRemoveStrokes(hitStrokes)
                                            } else {
                                                hitStrokes.forEach { onRemoveStroke?.invoke(it) }
                                            }
                                        }
                                        change.consume()
                                    } else {
                                        when (event.type) {
                                            PointerEventType.Press -> {
                                                currentPoints = listOf(canvasPoint)
                                                currentTimestamps = listOf(change.uptimeMillis)
                                                change.consume()
                                            }
                                            PointerEventType.Move -> {
                                                if (currentPoints.isNotEmpty()) {
                                                    val lastTs = currentTimestamps.lastOrNull() ?: 0L
                                                    val nextTs = maxOf(change.uptimeMillis, lastTs + 1L)
                                                    currentPoints = currentPoints + canvasPoint
                                                    currentTimestamps = currentTimestamps + nextTs
                                                    change.consume()
                                                }
                                            }
                                            PointerEventType.Release -> {
                                                if (currentPoints.isNotEmpty()) {
                                                    onAddStroke(
                                                        CanvasStroke(
                                                            points = currentPoints,
                                                            strokeWidth = strokeWidthDp * 2.5f,
                                                            isEraser = false,
                                                            timestamps = currentTimestamps
                                                        )
                                                    )
                                                    currentPoints = emptyList()
                                                    currentTimestamps = emptyList()
                                                    change.consume()
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                if (currentPoints.isNotEmpty() && !isEraserMode) {
                                    onAddStroke(
                                        CanvasStroke(
                                            points = currentPoints,
                                            strokeWidth = strokeWidthDp * 2.5f,
                                            isEraser = false,
                                            timestamps = currentTimestamps
                                        )
                                    )
                                    currentPoints = emptyList()
                                    currentTimestamps = emptyList()
                                }
                            }
                        }
                    }
                }
                .testTag("drawing_canvas_view")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                clipRect {
                    // 1. Ruled Lines (Caderno Pautado)
                    if (effectiveRuledLines) {
                        val lineSpacing = 32.dp.toPx()
                        val startY = ((panOffset.y % lineSpacing) + lineSpacing) % lineSpacing
                        var y = startY
                        while (y < size.height) {
                            drawLine(
                                color = colors.border,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1f
                            )
                            y += lineSpacing
                        }
                    }

                    // 2. Draw Committed Strokes
                    strokes.forEach { stroke ->
                        if (stroke.points.size > 1) {
                            val path = Path().apply {
                                val first = stroke.points.first() + panOffset
                                moveTo(first.x, first.y)
                                for (i in 1 until stroke.points.size) {
                                    val p = stroke.points[i] + panOffset
                                    lineTo(p.x, p.y)
                                }
                            }
                            drawPath(
                                path = path,
                                color = if (stroke.isEraser) Color.White else Color.Black,
                                style = Stroke(
                                    width = stroke.strokeWidth,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        } else if (stroke.points.isNotEmpty()) {
                            drawCircle(
                                color = if (stroke.isEraser) Color.White else Color.Black,
                                radius = stroke.strokeWidth / 2,
                                center = stroke.points.first() + panOffset
                            )
                        }
                    }

                    // 3. Draw Active In-Progress Stroke (incluindo ponto único em tempo real)
                    if (currentPoints.size > 1) {
                        val path = Path().apply {
                            val first = currentPoints.first() + panOffset
                            moveTo(first.x, first.y)
                            for (i in 1 until currentPoints.size) {
                                val p = currentPoints[i] + panOffset
                                lineTo(p.x, p.y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = if (isEraserMode) Color.White else Color.Black,
                            style = Stroke(
                                width = strokeWidthDp * 2.5f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    } else if (currentPoints.isNotEmpty()) {
                        drawCircle(
                            color = if (isEraserMode) Color.White else Color.Black,
                            radius = (strokeWidthDp * 2.5f) / 2,
                            center = currentPoints.first() + panOffset
                        )
                    }
                }
            }

            if (strokes.isEmpty() && currentPoints.isEmpty()) {
                Text(
                    text = "Escreva aqui (toque para ponto, 2 dedos para rolar)...",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = uiFont,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // High Resolution Export and OCR Trigger Button
        Button(
            onClick = {
                if (strokes.isEmpty()) {
                    localWarning = I18n.t("canvas_empty_warning", currentLanguage)
                    return@Button
                }
                val base64 = exportStrokesHighResolutionBase64(strokes)
                if (base64.isNotBlank()) {
                    onExportAndPerformOcr(base64)
                } else {
                    localWarning = I18n.t("canvas_empty_warning", currentLanguage)
                }
            },
            enabled = !isPerformingOcr && !effectiveOcrOfflineBlocked,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.surface,
                contentColor = colors.accent
            ),
            shape = MaterialTheme.shapes.extraSmall,
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("button_convert_ocr")
        ) {
            if (isPerformingOcr) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = colors.accent,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = I18n.t("ocr_progress", currentLanguage),
                    fontFamily = uiFont,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            } else if (effectiveOcrOfflineBlocked) {
                Text(
                    text = "OCR indisponível offline • Requer Gemini ou modelo Digital Ink",
                    fontFamily = uiFont,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.textSecondary
                )
            } else {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isOcrOfflineBlocked && canUseOfflineOcr) {
                        "Converter Caligrafia (Offline)"
                    } else {
                        I18n.t("convert_to_text", currentLanguage)
                    },
                    fontFamily = uiFont,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Download sob demanda do modelo ML Kit Digital Ink (~20 MB) quando offline sem modelo local
        if (effectiveOcrOfflineBlocked && onDownloadOfflineOcrModel != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onDownloadOfflineOcrModel,
                enabled = offlineOcrModelState != OfflineOcrModelState.Downloading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentSoft,
                    contentColor = colors.accent
                ),
                shape = MaterialTheme.shapes.extraSmall,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("button_download_offline_ocr_model")
            ) {
                if (offlineOcrModelState == OfflineOcrModelState.Downloading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = colors.accent,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Baixando modelo de caligrafia offline (~20 MB)...",
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Text(
                        text = "Baixar OCR 100% Offline (~20 MB)",
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Feedback Imediato de OCR (Sucesso / Erro)
        if (!lastTranscribedText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = colors.accentSoft,
                shape = MaterialTheme.shapes.extraSmall,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_ocr_success_feedback")
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Texto reconhecido e inserido no rascunho:",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = lastTranscribedText,
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                    if (onFocusDraftText != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onFocusDraftText,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            shape = MaterialTheme.shapes.extraSmall,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("button_view_in_draft")
                        ) {
                            Text(
                                text = "Ver no rascunho de digitação manual",
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        if (!ocrErrorNotice.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = colors.surface,
                shape = MaterialTheme.shapes.extraSmall,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.accent.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_ocr_error_feedback")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ocrErrorNotice,
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Seus traços foram preservados intactos no papel para nova tentativa.",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Image processing logic for DrawingCanvas:
 * 1. Computes stroke bounding box (minX, minY, maxX, maxY).
 * 2. Crops edges with ~20px padding.
 * 3. Renders in high resolution onto a solid white #FFFFFF bitmap with crisp #000000 black strokes.
 * 4. Compresses as PNG and encodes to Base64 for Gemini Vision API.
 */
fun exportStrokesHighResolutionBase64(strokes: List<CanvasStroke>, scale: Float = 1.5f): String {
    val activeStrokes = strokes.filter { !it.isEraser && it.points.isNotEmpty() }
    if (activeStrokes.isEmpty()) return ""

    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = Float.MIN_VALUE
    var maxY = Float.MIN_VALUE

    activeStrokes.forEach { stroke ->
        stroke.points.forEach { pt ->
            minX = min(minX, pt.x)
            minY = min(minY, pt.y)
            maxX = max(maxX, pt.x)
            maxY = max(maxY, pt.y)
        }
    }

    if (maxX <= minX) {
        maxX = minX + 4f
    }
    if (maxY <= minY) {
        maxY = minY + 4f
    }

    val padding = 20f
    val cropMinX = max(0f, minX - padding)
    val cropMinY = max(0f, minY - padding)
    val rawW = (maxX - minX) + padding * 2
    val rawH = (maxY - minY) + padding * 2

    val targetW = (rawW * scale).toInt().coerceIn(160, 2048)
    val targetH = (rawH * scale).toInt().coerceIn(160, 2048)

    val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)

    // Solid white background
    canvas.drawColor(android.graphics.Color.WHITE)

    val strokePaint = Paint().apply {
        color = android.graphics.Color.BLACK
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    val eraserPaint = Paint().apply {
        color = android.graphics.Color.WHITE
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    strokes.forEach { stroke ->
        val paint = if (stroke.isEraser) eraserPaint else strokePaint
        paint.strokeWidth = (stroke.strokeWidth * scale).coerceAtLeast(4f)

        if (stroke.points.size > 1) {
            val path = android.graphics.Path().apply {
                val first = stroke.points.first()
                moveTo((first.x - cropMinX) * scale, (first.y - cropMinY) * scale)
                for (i in 1 until stroke.points.size) {
                    val p = stroke.points[i]
                    lineTo((p.x - cropMinX) * scale, (p.y - cropMinY) * scale)
                }
            }
            canvas.drawPath(path, paint)
        } else if (stroke.points.isNotEmpty()) {
            val p = stroke.points.first()
            canvas.drawCircle((p.x - cropMinX) * scale, (p.y - cropMinY) * scale, paint.strokeWidth / 2, paint)
        }
    }

    val outputStream = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
    return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
}
