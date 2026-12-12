package com.example.ui.screens

import com.example.ui.theme.LexiFonts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.language.LanguageCatalog
import com.example.data.ParetoAnalysisResult
import com.example.data.RetentionPhase
import com.example.data.RetentionStats
import com.example.data.local.DailyRetentionSnapshot
import com.example.model.ThemeConfig
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.chipLabel
import com.example.ui.components.LexiSurfaceCard
import com.example.ui.theme.LocalLexiTokens
import com.example.ui.theme.bouncingClickable
import com.example.ui.theme.chatBody

/**
 * LexicalCageEvolutionChart
 * Recharts / D3-inspired interactive Area & Bezier Spline Chart in Jetpack Compose Canvas
 * displaying the user's daily progress in the "Gaiola Léxica" (evolution of lemma retention over time).
 */
@Composable
fun LexicalCageEvolutionChart(
    snapshots: List<DailyRetentionSnapshot>,
    targetLanguageCode: String? = null,
    theme: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLexiTokens.current
    val colors = theme.colors
    val uiFont = LexiFonts.Ui
    val monoFont = LexiFonts.Mono

    val effectiveSnapshots = snapshots

    var selectedDayIndex by remember(effectiveSnapshots.size) {
        mutableIntStateOf((effectiveSnapshots.size - 1).coerceAtLeast(0))
    }
    val activeSnapshot = effectiveSnapshots.getOrNull(
        selectedDayIndex.coerceIn(0, (effectiveSnapshots.size - 1).coerceAtLeast(0))
    )

    LexiSurfaceCard(
        theme = theme,
        containerColor = colors.background,
        cornerRadius = tokens.radiusSmall,
        contentPadding = tokens.spacingSm,
        modifier = modifier.testTag("chart_lexical_cage_evolution")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ShowChart,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Evolução Diária",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1
                        )
                        val langEntry = LanguageCatalog.entryOrNull(targetLanguageCode)
                        val langHeaderText = if (langEntry != null) {
                            "${langEntry.flagEmoji} ${langEntry.displayNamePt} • Retenção acumulada"
                        } else {
                            "Retenção acumulada"
                        }
                        Text(
                            text = langHeaderText,
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (activeSnapshot != null) {
                    Surface(
                        color = colors.successSoft,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, colors.success.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${activeSnapshot.dayLabel}: ${activeSnapshot.coveragePercent.toInt()}%",
                            fontFamily = monoFont,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.success,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1
                        )
                    }
                }
            }

            if (effectiveSnapshots.isEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Sem histórico diário registrado ainda. Complete revisões para acompanhar sua curva real.",
                    fontFamily = uiFont,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cage_evolution_empty_state")
                )
            } else {

            Spacer(modifier = Modifier.height(10.dp))

            // Recharts / D3-style Smooth Cubic Bezier Area + Dual Line Canvas
            val maxLemmas = remember(effectiveSnapshots) {
                effectiveSnapshots.maxOfOrNull {
                    (it.masteredCount + it.consolidatedCount + it.reviewingCount + it.newCount).coerceAtLeast(1)
                } ?: 10
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(125.dp) // A8: literal intencional (altura de gráfico)
                    .testTag("canvas_lexical_cage_d3")
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val width = size.width
                    val height = size.height
                    val n = effectiveSnapshots.size.coerceAtLeast(2)
                    val stepX = width / (n - 1).toFloat()
                    val chartH = height * 0.84f
                    val topPad = height * 0.08f

                    // Horizontal dashed reference grid (25%, 50%, 75%, 100%)
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    for (g in 1..3) {
                        val y = topPad + chartH * (1f - g / 3f)
                        drawLine(
                            color = colors.border,
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 1f,
                            pathEffect = dashEffect
                        )
                    }

                    // Compute coordinates for Series 1: Retained (Mastered + Consolidated)
                    val retainedPoints = effectiveSnapshots.mapIndexed { idx, snap ->
                        val retained = snap.masteredCount + snap.consolidatedCount
                        val ratio = (retained.toFloat() / maxLemmas.toFloat()).coerceIn(0.05f, 1f)
                        Offset(
                            x = idx * stepX,
                            y = topPad + chartH * (1f - ratio)
                        )
                    }

                    // Compute coordinates for Series 2: Active 3+2 Cycle (Retained + Reviewing)
                    val activeCyclePoints = effectiveSnapshots.mapIndexed { idx, snap ->
                        val activeTotal = snap.masteredCount + snap.consolidatedCount + snap.reviewingCount
                        val ratio = (activeTotal.toFloat() / maxLemmas.toFloat()).coerceIn(0.08f, 1f)
                        Offset(
                            x = idx * stepX,
                            y = topPad + chartH * (1f - ratio)
                        )
                    }

                    // Helper to build smooth cubic Bezier path (D3 cardinal/monotone spline style)
                    fun buildSmoothBezierPath(pts: List<Offset>): Path {
                        val path = Path()
                        if (pts.isEmpty()) return path
                        path.moveTo(pts.first().x, pts.first().y)
                        for (i in 0 until pts.size - 1) {
                            val p0 = pts[i]
                            val p1 = pts[i + 1]
                            val controlX1 = p0.x + (p1.x - p0.x) * 0.45f
                            val controlX2 = p0.x + (p1.x - p0.x) * 0.55f
                            path.cubicTo(controlX1, p0.y, controlX2, p1.y, p1.x, p1.y)
                        }
                        return path
                    }

                    // Draw Area under Active 3+2 Cycle Curve
                    if (activeCyclePoints.size >= 2) {
                        val cycleLinePath = buildSmoothBezierPath(activeCyclePoints)
                        val cycleAreaPath = Path().apply {
                            addPath(cycleLinePath)
                            lineTo(activeCyclePoints.last().x, height)
                            lineTo(activeCyclePoints.first().x, height)
                            close()
                        }
                        drawPath(
                            path = cycleAreaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    colors.accent.copy(alpha = 0.24f),
                                    colors.accent.copy(alpha = 0.02f)
                                ),
                                startY = 0f,
                                endY = height
                            )
                        )
                        drawPath(
                            path = cycleLinePath,
                            color = colors.accent,
                            style = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Draw Area & Smooth Line for Retained Lemmas (Consolidated + Mastered)
                    if (retainedPoints.size >= 2) {
                        val retainedLinePath = buildSmoothBezierPath(retainedPoints)
                        val retainedAreaPath = Path().apply {
                            addPath(retainedLinePath)
                            lineTo(retainedPoints.last().x, height)
                            lineTo(retainedPoints.first().x, height)
                            close()
                        }
                        drawPath(
                            path = retainedAreaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    colors.success.copy(alpha = 0.32f),
                                    colors.success.copy(alpha = 0.03f)
                                ),
                                startY = 0f,
                                endY = height
                            )
                        )
                        drawPath(
                            path = retainedLinePath,
                            color = colors.success,
                            style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Vertical crosshair for selected day + interactive data nodes
                    val selIdx = selectedDayIndex.coerceIn(0, n - 1)
                    val selX = selIdx * stepX
                    drawLine(
                        color = colors.accent.copy(alpha = 0.45f),
                        start = Offset(selX, topPad),
                        end = Offset(selX, height),
                        strokeWidth = 1.5f,
                        pathEffect = dashEffect
                    )

                    activeCyclePoints.forEachIndexed { idx, pt ->
                        drawCircle(
                            color = colors.card,
                            radius = if (idx == selIdx) 5.5f else 4f,
                            center = pt
                        )
                        drawCircle(
                            color = colors.accent,
                            radius = if (idx == selIdx) 4f else 2.5f,
                            center = pt
                        )
                    }

                    retainedPoints.forEachIndexed { idx, pt ->
                        drawCircle(
                            color = colors.card,
                            radius = if (idx == selIdx) 6.5f else 4.5f,
                            center = pt
                        )
                        drawCircle(
                            color = colors.success,
                            radius = if (idx == selIdx) 4.8f else 3f,
                            center = pt
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Interactive Day Selector Axis Pills (D-6 .. Hoje, WCAG >= 48dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(tokens.spacingXs)
            ) {
                effectiveSnapshots.forEachIndexed { idx, snap ->
                    val isSelected = idx == selectedDayIndex
                    Surface(
                        color = if (isSelected) colors.accentSoft else Color.Transparent,
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier
                            .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                            .bouncingClickable { selectedDayIndex = idx }
                            .testTag("cage_chart_day_${snap.dayLabel}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = tokens.spacingSm, vertical = tokens.spacingXs)
                        ) {
                            Text(
                                text = snap.dayLabel,
                                fontFamily = monoFont,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) colors.accent else colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Tooltip Summary Strip for Selected Day
            if (activeSnapshot != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = colors.card,
                    shape = MaterialTheme.shapes.extraSmall,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(
                            color = colors.success,
                            label = "Retidas: ${activeSnapshot.masteredCount + activeSnapshot.consolidatedCount}",
                            textColor = colors.textPrimary,
                            font = uiFont
                        )
                        LegendDot(
                            color = colors.accent,
                            label = "Revisão: ${activeSnapshot.reviewingCount}",
                            textColor = colors.textPrimary,
                            font = uiFont
                        )
                        LegendDot(
                            color = colors.warning,
                            label = "Novas: ${activeSnapshot.newCount}",
                            textColor = colors.textSecondary,
                            font = uiFont
                        )
                    }
                }
            }
            }
        }
    }
}

/**
 * VocabularyProgressDashboard
 * Interactive data visualization dashboard displaying:
 * 0. The Temporal Evolution of Lemma Retention in the Lexical Cage (Recharts/D3-style curve).
 * 1. The 3+2 Spaced Repetition Retention Stage Breakdown (3 Initial Reviews + 2 Consolidations) backed by Room offline storage.
 * 2. The Pareto (80/20) Vocabulary Coverage curve (frequency bars + cumulative 80% threshold line) and vital 20% lemma highlights.
 */
@Composable
fun VocabularyProgressDashboard(
    paretoResult: ParetoAnalysisResult,
    retentionStats: RetentionStats,
    theme: ThemeConfig,
    dailySnapshots: List<DailyRetentionSnapshot> = emptyList(),
    targetLanguageCode: String? = null,
    onSyncOfflineToRoom: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLexiTokens.current
    val colors = theme.colors
    val uiFont = LexiFonts.Ui
    val serifFont = LexiFonts.Reading
    val seriesColors = remember(theme) {
        listOf(colors.accent, colors.success, colors.warning, colors.textSecondary)
    }

    LexiSurfaceCard(
        theme = theme,
        cornerRadius = tokens.radiusSmall,
        contentPadding = tokens.spacingMd,
        modifier = modifier.testTag("vocabulary_progress_dashboard")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header Row with Offline Room Status & Sync Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Timeline,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Progresso do Vocabulário",
                            fontFamily = serifFont,
                            style = MaterialTheme.typography.chatBody,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${retentionStats.totalCount} lemas persistidos offline no Room",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }

                if (onSyncOfflineToRoom != null) {
                    Surface(
                        color = colors.accentSoft,
                        shape = MaterialTheme.shapes.extraSmall,
                        border = BorderStroke(tokens.borderHairline, colors.accent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .heightIn(min = tokens.touchTargetMin)
                            .bouncingClickable { onSyncOfflineToRoom() }
                            .testTag("button_sync_offline_room")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = "Salvar Offline no Room",
                                tint = colors.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Salvar Offline",
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                } else {
                    Surface(
                        color = colors.successSoft,
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = colors.success,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Room Offline",
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.success
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // =========================================================
            // SECTION 0: DAILY PROGRESS IN THE LEXICAL CAGE (D3/RECHARTS CURVE)
            // =========================================================
            LexicalCageEvolutionChart(
                snapshots = dailySnapshots,
                targetLanguageCode = targetLanguageCode,
                theme = theme
            )

            Spacer(modifier = Modifier.height(12.dp))

            // =========================================================
            // SECTION 1: 3+2 SPACED REPETITION RETENTION EVOLUTION CHART
            // =========================================================
            Surface(
                color = colors.background,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Domínio das Palavras",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.chipLabel,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Revisões e palavras dominadas",
                            fontFamily = uiFont,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val phases = RetentionPhase.entries
                    val counts = phases.map { phase ->
                        retentionStats.stageBreakdown[phase] ?: when (phase) {
                            RetentionPhase.NOVA -> retentionStats.novasCount
                            RetentionPhase.REVISAO_1 -> retentionStats.emRevisaoCount
                            RetentionPhase.REVISAO_2 -> 0
                            RetentionPhase.REVISAO_3 -> 0
                            RetentionPhase.CONSOLIDACAO_1 -> retentionStats.consolidadasCount
                            RetentionPhase.CONSOLIDACAO_2 -> retentionStats.dominadasCount
                        }
                    }
                    val maxCount = (counts.maxOrNull() ?: 1).coerceAtLeast(1)

                    // Canvas Bar + Progression Line Chart for 3+2 Stages
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp) // A8: literal intencional (altura de gráfico)
                            .testTag("chart_retention_3_plus_2")
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val width = size.width
                            val height = size.height
                            val barCount = phases.size
                            val slotWidth = width / barCount
                            val barWidth = (slotWidth * 0.48f).coerceAtMost(42f)

                            // Horizontal grid lines
                            val gridDash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            for (step in 1..3) {
                                val y = height * (1f - step / 3f)
                                drawLine(
                                    color = colors.border,
                                    start = Offset(0f, y),
                                    end = Offset(width, y),
                                    strokeWidth = 1f,
                                    pathEffect = gridDash
                                )
                            }

                            val points = mutableListOf<Offset>()

                            for (i in phases.indices) {
                                val count = counts[i]
                                val ratio = (count.toFloat() / maxCount.toFloat()).coerceIn(0.06f, 1f)
                                val barHeight = ratio * (height * 0.82f)
                                val left = i * slotWidth + (slotWidth - barWidth) / 2f
                                val top = height - barHeight

                                val barColor = when (phases[i]) {
                                    RetentionPhase.NOVA -> seriesColors[3].copy(alpha = 0.45f)
                                    RetentionPhase.REVISAO_1,
                                    RetentionPhase.REVISAO_2,
                                    RetentionPhase.REVISAO_3 -> seriesColors[2]
                                    RetentionPhase.CONSOLIDACAO_1 -> seriesColors[0]
                                    RetentionPhase.CONSOLIDACAO_2 -> seriesColors[1]
                                }

                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(left, top),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )

                                points.add(Offset(left + barWidth / 2f, top))
                            }

                            // Connect centers with smooth progression curve
                            if (points.size >= 2) {
                                val linePath = Path().apply {
                                    moveTo(points.first().x, points.first().y)
                                    for (idx in 1 until points.size) {
                                        lineTo(points[idx].x, points[idx].y)
                                    }
                                }
                                drawPath(
                                    path = linePath,
                                    color = colors.accent,
                                    style = Stroke(
                                        width = 3f,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                                points.forEach { pt ->
                                    drawCircle(
                                        color = colors.card,
                                        radius = 5f,
                                        center = pt
                                    )
                                    drawCircle(
                                        color = colors.accent,
                                        radius = 3.5f,
                                        center = pt
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Stage Labels & Counts Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        phases.forEachIndexed { idx, phase ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${counts[idx]}",
                                    fontFamily = uiFont,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = phase.shortLabel,
                                    fontFamily = uiFont,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // =========================================================
            // SECTION 2: PARETO (80/20) CUMULATIVE COVERAGE CHART & PILLS
            // =========================================================
            Surface(
                color = colors.background,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_pareto_coverage")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Insights,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Cobertura de Pareto (80/20)",
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            color = colors.accentSoft,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${paretoResult.paretoCoveragePercent}% cobertura",
                                fontFamily = uiFont,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "O top 20% dos lemas essenciais (${paretoResult.paretoTop20Count} de ${paretoResult.uniqueLemmasCount}) responde por ${paretoResult.paretoCoveragePercent}% de todas as ${paretoResult.totalTokens} palavras redigidas.",
                        fontFamily = uiFont,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )

                    val chartTokens = paretoResult.lemmas.take(10)
                    if (chartTokens.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))

                        // Pareto Dual-Chart: Frequency Bars + Cumulative 80% Curve
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(105.dp) // A8: literal intencional (altura de gráfico)
                                .testTag("chart_pareto_curve")
                        ) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val width = size.width
                                val height = size.height
                                val n = chartTokens.size
                                val slotW = width / n
                                val barW = (slotW * 0.52f).coerceAtMost(36f)
                                val maxOccur = (chartTokens.maxOfOrNull { it.occurrences } ?: 1).coerceAtLeast(1)

                                // 80% Pareto threshold dashed line
                                val y80 = height * (1f - 0.80f)
                                drawLine(
                                    color = colors.warning.copy(alpha = 0.75f),
                                    start = Offset(0f, y80),
                                    end = Offset(width, y80),
                                    strokeWidth = 2f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                                )

                                val cumulativePoints = mutableListOf<Offset>()

                                for (i in chartTokens.indices) {
                                    val tk = chartTokens[i]
                                    val barRatio = (tk.occurrences.toFloat() / maxOccur.toFloat()).coerceIn(0.08f, 1f)
                                    val barH = barRatio * (height * 0.78f)
                                    val left = i * slotW + (slotW - barW) / 2f
                                    val top = height - barH

                                    drawRoundRect(
                                        color = if (tk.isParetoEssential) colors.accent else colors.border,
                                        topLeft = Offset(left, top),
                                        size = Size(barW, barH),
                                        cornerRadius = CornerRadius(4f, 4f)
                                    )

                                    val cumY = height * (1f - (tk.cumulativePercent.toFloat() / 100f).coerceIn(0f, 1f))
                                    cumulativePoints.add(Offset(left + barW / 2f, cumY))
                                }

                                if (cumulativePoints.size >= 2) {
                                    val curvePath = Path().apply {
                                        moveTo(cumulativePoints.first().x, cumulativePoints.first().y)
                                        for (idx in 1 until cumulativePoints.size) {
                                            lineTo(cumulativePoints[idx].x, cumulativePoints[idx].y)
                                        }
                                    }
                                    drawPath(
                                        path = curvePath,
                                        color = colors.success,
                                        style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                    cumulativePoints.forEach { pt ->
                                        drawCircle(color = colors.success, radius = 4f, center = pt)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Legend row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LegendDot(color = colors.accent, label = "Vital 20% (Essencial)", textColor = colors.textSecondary, font = uiFont)
                            LegendDot(color = colors.success, label = "Curva Acumulada", textColor = colors.textSecondary, font = uiFont)
                            LegendDot(color = colors.warning, label = "Limiar 80%", textColor = colors.textSecondary, font = uiFont)
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Horizontal scrollable pills of top lemmas
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            paretoResult.lemmas.take(8).forEach { token ->
                                Surface(
                                    color = if (token.isParetoEssential) colors.accentSoft else colors.card,
                                    shape = MaterialTheme.shapes.extraSmall,
                                    border = BorderStroke(
                                        1.dp,
                                        if (token.isParetoEssential) colors.accent.copy(alpha = 0.4f) else colors.border
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = token.lemma,
                                            fontFamily = uiFont,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (token.isParetoEssential) FontWeight.Bold else FontWeight.Normal,
                                            color = if (token.isParetoEssential) colors.accent else colors.textPrimary
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "×${token.occurrences} (${token.cumulativePercent.toInt()}%)",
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
            }
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
    textColor: Color,
    font: FontFamily
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            fontFamily = font,
            style = MaterialTheme.typography.labelSmall,
            color = textColor
        )
    }
}
