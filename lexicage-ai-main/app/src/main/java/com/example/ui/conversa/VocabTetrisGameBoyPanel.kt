package com.example.ui.conversa

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TetrisBackgroundStyle
import com.example.data.tetris.TetrisBoardState
import com.example.data.tetris.TetrisViewportSize
import com.example.data.tetris.VocabTetrisEngine
import com.example.model.ThemeConfig
import com.example.ui.theme.LexiDesignTokens
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiTokens
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CircleShape
import com.example.ui.theme.chipLabel
import com.example.ui.theme.bouncingClickable
import com.example.ui.theme.gentlePulse
import com.example.ui.ux.LocalReducedMotion
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

private fun viewportBoardHeight(size: TetrisViewportSize): Dp = when (size) {
    TetrisViewportSize.SMALL -> 156.dp
    TetrisViewportSize.MEDIUM -> 208.dp
    TetrisViewportSize.LARGE -> 264.dp
}

private fun boardBackdropBrush(
    theme: ThemeConfig,
    tokens: LexiDesignTokens,
    style: TetrisBackgroundStyle
): Brush {
    val colors = theme.colors
    return when (style) {
        TetrisBackgroundStyle.DARK_GAMEBOY,
        TetrisBackgroundStyle.TRANSLUCENT_CHAT ->
            Brush.verticalGradient(listOf(tokens.tetrisDarkBgStart, tokens.tetrisDarkBgEnd))
        TetrisBackgroundStyle.FOLLOW_THEME ->
            Brush.verticalGradient(listOf(colors.surface, colors.card))
    }
}

private fun pieceBaseColor(
    pieceId: String,
    tokens: LexiDesignTokens
): Color {
    val palette = tokens.tetrisPalette.ifEmpty { LexiDesignTokens.DEFAULT_TETRIS_PALETTE }
    return palette[abs(pieceId.hashCode()) % palette.size]
}

private fun countStudiedPieces(board: TetrisBoardState): Pair<Int, Int> {
    val uniqueWords = board.cells.map { it.word.lowercase(Locale.ROOT) }.distinct()
    val studied = uniqueWords.count { word ->
        (board.wordUses[word] ?: 0) >= VocabTetrisEngine.MAX_WORD_USES
    }
    return studied to uniqueWords.size
}

@Immutable
internal data class GridCoord(val x: Int, val y: Int)

@Immutable
internal data class WidestHorizontalRun(
    val row: Int,
    val startCol: Int,
    val endCol: Int
) {
    val span: Int get() = (endCol - startCol + 1).coerceAtLeast(1)
}

@Immutable
internal data class ContinuousPieceLoop(
    val vertices: List<GridCoord>,
    val turns: List<Int> // > 0 canto externo convexo (+90°), < 0 encontro interno côncavo (-90°)
)

@Immutable
internal data class ContinuousTetrisPiece(
    val pieceId: String,
    val word: String,
    val cells: Set<Pair<Int, Int>>,
    val minRow: Int,
    val maxRow: Int,
    val minCol: Int,
    val maxCol: Int,
    val widestRun: WidestHorizontalRun,
    val outerBoundaryEdgesCount: Int,
    val internalSharedEdgesCount: Int,
    val loops: List<ContinuousPieceLoop>
)

private data class BoundaryEdge(
    val from: GridCoord,
    val to: GridCoord,
    val dx: Int,
    val dy: Int
)

/**
 * Agrupa células por `pieceId` e calcula a silhueta contínua unificada (apenas perímetro externo,
 * sem arestas internas compartilhadas) + segmento horizontal mais largo para o rótulo (E64).
 */
internal fun buildContinuousTetrisPieces(board: TetrisBoardState): List<ContinuousTetrisPiece> {
    if (board.cells.isEmpty()) return emptyList()
    val grouped = board.cells.groupBy { it.pieceId }
    return grouped.map { (pieceId, pieceCells) ->
        val word = pieceCells.first().word
        val cellSet = pieceCells.mapTo(LinkedHashSet()) { it.row to it.col }
        val minRow = cellSet.minOf { it.first }
        val maxRow = cellSet.maxOf { it.first }
        val minCol = cellSet.minOf { it.second }
        val maxCol = cellSet.maxOf { it.second }

        val centerRow = (minRow + maxRow) / 2f
        val runs = buildList {
            for (r in minRow..maxRow) {
                val colsInRow = cellSet.filter { it.first == r }.map { it.second }.sorted()
                if (colsInRow.isEmpty()) continue
                var start = colsInRow.first()
                var prev = start
                for (i in 1 until colsInRow.size) {
                    val cur = colsInRow[i]
                    if (cur == prev + 1) {
                        prev = cur
                    } else {
                        add(WidestHorizontalRun(r, start, prev))
                        start = cur
                        prev = cur
                    }
                }
                add(WidestHorizontalRun(r, start, prev))
            }
        }
        val widestRun = runs.maxWith(
            compareBy<WidestHorizontalRun>(
                { it.span },
                { -abs(it.row - centerRow) },
                { -it.row },
                { -it.startCol }
            )
        )

        var sharedInternal = 0
        val boundaryEdges = ArrayList<BoundaryEdge>(cellSet.size * 2)
        for ((r, c) in cellSet) {
            if ((r to c + 1) in cellSet) sharedInternal++
            if ((r + 1 to c) in cellSet) sharedInternal++

            // Sentido horário em coordenadas de tela (Y cresce para baixo -> interior à direita)
            if ((r - 1 to c) !in cellSet) {
                boundaryEdges.add(BoundaryEdge(GridCoord(c, r), GridCoord(c + 1, r), dx = 1, dy = 0))
            }
            if ((r to c + 1) !in cellSet) {
                boundaryEdges.add(BoundaryEdge(GridCoord(c + 1, r), GridCoord(c + 1, r + 1), dx = 0, dy = 1))
            }
            if ((r + 1 to c) !in cellSet) {
                boundaryEdges.add(BoundaryEdge(GridCoord(c + 1, r + 1), GridCoord(c, r + 1), dx = -1, dy = 0))
            }
            if ((r to c - 1) !in cellSet) {
                boundaryEdges.add(BoundaryEdge(GridCoord(c, r + 1), GridCoord(c, r), dx = 0, dy = -1))
            }
        }

        val loops = traceSimplifiedBoundaryLoops(boundaryEdges)
        ContinuousTetrisPiece(
            pieceId = pieceId,
            word = word,
            cells = cellSet,
            minRow = minRow,
            maxRow = maxRow,
            minCol = minCol,
            maxCol = maxCol,
            widestRun = widestRun,
            outerBoundaryEdgesCount = boundaryEdges.size,
            internalSharedEdgesCount = sharedInternal,
            loops = loops
        )
    }
}

private fun traceSimplifiedBoundaryLoops(edges: List<BoundaryEdge>): List<ContinuousPieceLoop> {
    if (edges.isEmpty()) return emptyList()
    val visited = BooleanArray(edges.size)
    val outgoing = HashMap<GridCoord, MutableList<Int>>()
    edges.forEachIndexed { idx, edge ->
        outgoing.getOrPut(edge.from) { mutableListOf() }.add(idx)
    }

    val loops = mutableListOf<ContinuousPieceLoop>()
    for (startIdx in edges.indices) {
        if (visited[startIdx]) continue
        val rawPts = mutableListOf<GridCoord>()
        var currentIdx = startIdx
        var guard = 0
        val startVertex = edges[startIdx].from
        while (!visited[currentIdx] && guard <= edges.size) {
            visited[currentIdx] = true
            val edge = edges[currentIdx]
            rawPts.add(edge.from)
            val nextVertex = edge.to
            if (nextVertex == startVertex && rawPts.size >= 4) break

            val candidates = outgoing[nextVertex].orEmpty().filter { !visited[it] }
            if (candidates.isEmpty()) break
            // Em vértices de encontro diagonal (peça partida), prioriza curva à direita (-dy, dx)
            val nextIdx = if (candidates.size == 1) {
                candidates.first()
            } else {
                val rightDx = -edge.dy
                val rightDy = edge.dx
                candidates.firstOrNull { edges[it].dx == rightDx && edges[it].dy == rightDy }
                    ?: candidates.firstOrNull { edges[it].dx == edge.dx && edges[it].dy == edge.dy }
                    ?: candidates.first()
            }
            currentIdx = nextIdx
            guard++
        }

        if (rawPts.size < 4) continue
        val m = rawPts.size
        val corners = buildList {
            for (i in 0 until m) {
                val prev = rawPts[(i - 1 + m) % m]
                val curr = rawPts[i]
                val next = rawPts[(i + 1) % m]
                val d1x = (curr.x - prev.x).coerceIn(-1, 1)
                val d1y = (curr.y - prev.y).coerceIn(-1, 1)
                val d2x = (next.x - curr.x).coerceIn(-1, 1)
                val d2y = (next.y - curr.y).coerceIn(-1, 1)
                if (d1x != d2x || d1y != d2y) {
                    add(curr)
                }
            }
        }
        if (corners.size < 4) continue
        val n = corners.size
        val turns = List(n) { i ->
            val prev = corners[(i - 1 + n) % n]
            val curr = corners[i]
            val next = corners[(i + 1) % n]
            val d1x = (curr.x - prev.x).coerceIn(-1, 1)
            val d1y = (curr.y - prev.y).coerceIn(-1, 1)
            val d2x = (next.x - curr.x).coerceIn(-1, 1)
            val d2y = (next.y - curr.y).coerceIn(-1, 1)
            d1x * d2y - d1y * d2x
        }
        loops.add(ContinuousPieceLoop(corners, turns))
    }
    return loops
}

private fun buildContinuousPiecePath(
    piece: ContinuousTetrisPiece,
    cellWidthPx: Float,
    cellHeightPx: Float,
    outerGapPx: Float,
    outerCornerRadiusPx: Float
): Path {
    val path = Path()
    if (cellWidthPx <= 0f || cellHeightPx <= 0f || piece.loops.isEmpty()) return path
    val halfGap = (outerGapPx / 2f).coerceIn(0f, minOf(cellWidthPx, cellHeightPx) * 0.25f)

    for (loop in piece.loops) {
        val pts = loop.vertices
        val n = pts.size
        if (n < 4) continue

        val insetPts = ArrayList<Offset>(n)
        for (i in 0 until n) {
            val prev = pts[(i - 1 + n) % n]
            val curr = pts[i]
            val next = pts[(i + 1) % n]
            val d1x = (curr.x - prev.x).coerceIn(-1, 1)
            val d1y = (curr.y - prev.y).coerceIn(-1, 1)
            val d2x = (next.x - curr.x).coerceIn(-1, 1)
            val d2y = (next.y - curr.y).coerceIn(-1, 1)
            val n1x = -d1y
            val n1y = d1x
            val n2x = -d2y
            val n2y = d2x
            insetPts.add(
                Offset(
                    x = curr.x * cellWidthPx + (n1x + n2x) * halfGap,
                    y = curr.y * cellHeightPx + (n1y + n2y) * halfGap
                )
            )
        }

        val entries = ArrayList<Offset>(n)
        val exits = ArrayList<Offset>(n)
        val rounded = BooleanArray(n)

        for (i in 0 until n) {
            val pPrev = insetPts[(i - 1 + n) % n]
            val pCurr = insetPts[i]
            val pNext = insetPts[(i + 1) % n]
            val dx1 = pCurr.x - pPrev.x
            val dy1 = pCurr.y - pPrev.y
            val len1 = hypot(dx1, dy1)
            val dx2 = pNext.x - pCurr.x
            val dy2 = pNext.y - pCurr.y
            val len2 = hypot(dx2, dy2)

            val isConvexOuter = loop.turns[i] > 0
            val r = if (isConvexOuter && len1 > 0f && len2 > 0f) {
                minOf(outerCornerRadiusPx, len1 * 0.45f, len2 * 0.45f)
            } else {
                0f
            }

            if (r > 0.5f) {
                rounded[i] = true
                entries.add(Offset(pCurr.x - (dx1 / len1) * r, pCurr.y - (dy1 / len1) * r))
                exits.add(Offset(pCurr.x + (dx2 / len2) * r, pCurr.y + (dy2 / len2) * r))
            } else {
                rounded[i] = false
                entries.add(pCurr)
                exits.add(pCurr)
            }
        }

        path.moveTo(exits[0].x, exits[0].y)
        for (k in 1..n) {
            val i = k % n
            path.lineTo(entries[i].x, entries[i].y)
            if (rounded[i]) {
                val pCurr = insetPts[i]
                path.quadraticTo(pCurr.x, pCurr.y, exits[i].x, exits[i].y)
            }
        }
        path.close()
    }
    return path
}

/**
 * Mini-tabuleiro fixo (~96dp) no topo da Conversa (E59 / RF-193).
 * Exibe apenas células coloridas + HUD ("Nv.N", barra de progresso e "N de M palavras").
 * Tocar expande o tabuleiro completo como bottom sheet não modal.
 */
@Composable
fun VocabTetrisMiniStrip(
    board: TetrisBoardState,
    backgroundStyle: TetrisBackgroundStyle,
    fadeEnabled: Boolean,
    theme: ThemeConfig,
    onExpandSheet: () -> Unit,
    modifier: Modifier = Modifier,
    liquidState: State<GravityLiquidState> = rememberUpdatedState(GravityLiquidState.STATIC_DOWN)
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val (studiedCount, totalWords) = remember(board.cells, board.wordUses) {
        countStudiedPieces(board)
    }
    val progress = if (totalWords > 0) studiedCount.toFloat() / totalWords.toFloat() else 0f

    Surface(
        color = colors.surface,
        border = BorderStroke(tokens.borderHairline, colors.border),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp, max = 104.dp)
            .bouncingClickable(onClick = onExpandSheet)
            .semantics(mergeDescendants = true) {
                contentDescription = "Mini-tabuleiro Tetris nível ${board.levelNumber}, $studiedCount de $totalWords palavras concluídas. Toque para abrir."
            }
            .testTag("tetris_mini_board_trigger")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VocabTetrisMiniPreviewGrid(
                board = board,
                backgroundStyle = backgroundStyle,
                fadeEnabled = fadeEnabled,
                theme = theme,
                modifier = Modifier.size(72.dp),
                liquidState = liquidState
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = colors.accentSoft,
                        shape = RoundedCornerShape(tokens.radiusSmall),
                        border = BorderStroke(tokens.borderHairline, colors.accent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Nv.${board.levelNumber}",
                            fontFamily = LexiFonts.Mono,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Text(
                        text = "$studiedCount de $totalWords palavras",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 2
                    )
                }

                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    color = colors.accent,
                    trackColor = colors.border.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )

                Text(
                    text = if (board.suggestedWord != null) {
                        "Sugerida: ${board.suggestedWord} · Toque para abrir"
                    } else {
                        "Toque no tabuleiro para praticar peças"
                    },
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun VocabTetrisMiniPreviewGrid(
    board: TetrisBoardState,
    backgroundStyle: TetrisBackgroundStyle,
    fadeEnabled: Boolean,
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    liquidState: State<GravityLiquidState> = rememberUpdatedState(GravityLiquidState.STATIC_DOWN)
) {
    val tokens = LocalLexiTokens.current
    val backdropBrush = boardBackdropBrush(theme, tokens, backgroundStyle)
    val pieces = remember(board.cells) { buildContinuousTetrisPieces(board) }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(tokens.radiusSmall))
            .background(backdropBrush)
            .border(1.dp, theme.colors.border, RoundedCornerShape(tokens.radiusSmall))
            .padding(4.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (board.rows <= 0 || board.cols <= 0) return@Canvas
            val cellW = size.width / board.cols.toFloat()
            val cellH = size.height / board.rows.toFloat()
            val gapPx = 1.dp.toPx()
            val halfGap = gapPx / 2f
            val cornerPx = 2.dp.toPx()
            val strokePx = 0.6.dp.toPx()
            val currentLiquid = liquidState.value

            for (piece in pieces) {
                val normWord = piece.word.lowercase(Locale.ROOT)
                val uses = board.wordUses[normWord] ?: 0
                val lastAt = board.wordLastPracticedAt[normWord] ?: 0L
                val strength = VocabTetrisEngine.computeVisualStrength(
                    uses = uses,
                    lastPracticedAt = lastAt,
                    fadeEnabled = fadeEnabled
                )
                val isStudied = uses >= VocabTetrisEngine.MAX_WORD_USES
                val baseColor = pieceBaseColor(piece.pieceId, tokens)
                val bgColor = when {
                    isStudied -> baseColor
                    strength > 0f -> baseColor.copy(alpha = 0.18f)
                    else -> baseColor.copy(alpha = 0.16f)
                }

                val path = buildContinuousPiecePath(
                    piece = piece,
                    cellWidthPx = cellW,
                    cellHeightPx = cellH,
                    outerGapPx = gapPx,
                    outerCornerRadiusPx = cornerPx
                )
                drawPath(path = path, color = bgColor)

                if (!isStudied && strength > 0f) {
                    val fillFraction = liquidFillFractionForStrength(strength, isMiniPreview = true)
                    val paths = buildLiquidFillAndMeniscusPaths(
                        piece = piece,
                        cellWidthPx = cellW,
                        cellHeightPx = cellH,
                        liquidState = currentLiquid,
                        fillFraction = fillFraction
                    )
                    clipPath(path) {
                        drawPath(
                            path = paths.fillPath,
                            color = baseColor.copy(alpha = (0.45f + strength * 0.45f).coerceIn(0.45f, 0.9f))
                        )
                        drawPath(
                            path = paths.meniscusPath,
                            color = theme.colors.card.copy(alpha = 0.28f),
                            style = Stroke(width = 0.8.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                drawPath(
                    path = path,
                    color = baseColor.copy(alpha = 0.55f),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

/**
 * Sheet NÃO modal (sem scrim escurecendo o fundo) do Tetris completo na Conversa (E59 / RF-193).
 */
@Composable
fun VocabTetrisExpandedSheet(
    board: TetrisBoardState,
    viewportSize: TetrisViewportSize,
    backgroundStyle: TetrisBackgroundStyle,
    fadeEnabled: Boolean,
    theme: ThemeConfig,
    onDismiss: () -> Unit,
    onTapWord: (String) -> Unit,
    modifier: Modifier = Modifier,
    liquidState: State<GravityLiquidState> = rememberUpdatedState(GravityLiquidState.STATIC_DOWN)
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val (studiedCount, totalWords) = remember(board.cells, board.wordUses) {
        countStudiedPieces(board)
    }

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(topStart = tokens.radiusModal, topEnd = tokens.radiusModal),
        border = BorderStroke(tokens.borderHairline, colors.border),
        shadowElevation = tokens.elevationFloating,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 356.dp)
            .testTag("tetris_expanded_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Alça discreta de arrastar
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.border)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Nv.${board.levelNumber} · $studiedCount de $totalWords palavras",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.chipLabel,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 2
                    )

                    val suggested = board.suggestedWord
                    if (!suggested.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = tokens.touchTargetMin)
                                .bouncingClickable { onTapWord(suggested) }
                                .testTag("tetris_suggested_word_chip"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = colors.accentSoft,
                                shape = RoundedCornerShape(tokens.radiusSmall),
                                border = BorderStroke(1.dp, colors.accent)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = "Sugerida",
                                        tint = colors.accent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = suggested,
                                        fontFamily = LexiFonts.Ui,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accent,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .sizeIn(minWidth = tokens.touchTargetMin, minHeight = tokens.touchTargetMin)
                        .testTag("tetris_sheet_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Fechar tabuleiro",
                        tint = colors.textSecondary
                    )
                }
            }

            VocabTetrisBoardGrid(
                board = board,
                viewportSize = viewportSize,
                backgroundStyle = backgroundStyle,
                fadeEnabled = fadeEnabled,
                theme = theme,
                onTapWord = onTapWord,
                liquidState = liquidState
            )
        }
    }
}

/**
 * Grade interativa do Tetris de Vocabulário com estágios de força `0..12`,
 * preenchimento progressivo independente de cor e TalkBack acessível (E59 / RF-194).
 */
@Composable
fun VocabTetrisBoardGrid(
    board: TetrisBoardState,
    viewportSize: TetrisViewportSize,
    backgroundStyle: TetrisBackgroundStyle,
    fadeEnabled: Boolean,
    theme: ThemeConfig,
    onTapWord: (String) -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    liquidState: State<GravityLiquidState> = rememberUpdatedState(GravityLiquidState.STATIC_DOWN)
) {
    val colors = theme.colors
    val tokens = LocalLexiTokens.current
    val reducedMotion = LocalReducedMotion.current
    val boardHeight = viewportBoardHeight(viewportSize)
    val backdropBrush = boardBackdropBrush(theme, tokens, backgroundStyle)
    val pieces = remember(board.cells) { buildContinuousTetrisPieces(board) }
    val isDarkBoard = backgroundStyle != TetrisBackgroundStyle.FOLLOW_THEME

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(boardHeight)
            .clip(RoundedCornerShape(tokens.radiusMedium))
            .background(backdropBrush)
            .border(1.5.dp, colors.border, RoundedCornerShape(tokens.radiusMedium))
            .padding(6.dp)
            .testTag("tetris_board_grid")
    ) {
        if (board.rows <= 0 || board.cols <= 0) return@BoxWithConstraints
        val cellWidthDp = maxWidth / board.cols.toFloat()
        val cellHeightDp = maxHeight / board.rows.toFloat()

        for (piece in pieces) {
            val normWord = piece.word.lowercase(Locale.ROOT)
            val uses = board.wordUses[normWord] ?: 0
            val cappedUses = uses.coerceIn(0, VocabTetrisEngine.MAX_WORD_USES)
            val lastAt = board.wordLastPracticedAt[normWord] ?: 0L
            val strength = VocabTetrisEngine.computeVisualStrength(
                uses = uses,
                lastPracticedAt = lastAt,
                fadeEnabled = fadeEnabled
            )
            val pieceColor = pieceBaseColor(piece.pieceId, tokens)
            val isStudied = cappedUses >= VocabTetrisEngine.MAX_WORD_USES
            val targetBg = when {
                isStudied -> pieceColor
                cappedUses > 0 -> pieceColor.copy(alpha = 0.16f)
                else -> pieceColor.copy(alpha = if (isDarkBoard) 0.16f else 0.12f)
            }
            val animatedColor by animateColorAsState(
                targetValue = targetBg,
                animationSpec = tween(durationMillis = if (reducedMotion) 0 else 280),
                label = "tetrisPieceColor"
            )
            val isPulsing = !reducedMotion && (normWord in board.lastPulsedWords)
            val isSuggested = board.suggestedWord?.equals(piece.word, ignoreCase = true) == true

            val borderStrokeColor = when {
                isSuggested -> colors.warning
                isStudied -> colors.textPrimary.copy(alpha = 0.35f)
                cappedUses > 0 -> pieceColor.copy(alpha = 0.80f)
                else -> pieceColor.copy(alpha = 0.50f)
            }
            val labelColor = when {
                isStudied -> tokens.tetrisStudiedInk
                isDarkBoard -> pieceColor
                else -> colors.textPrimary
            }
            val run = piece.widestRun
            val wordFontSize = when {
                run.span == 1 && piece.word.length >= 6 -> 8.5.sp
                piece.word.length <= 6 -> 11.sp
                piece.word.length <= 9 -> 10.sp
                else -> 9.sp
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .gentlePulse(active = isPulsing)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cellW = size.width / board.cols.toFloat()
                    val cellH = size.height / board.rows.toFloat()
                    val gapPx = 2.dp.toPx()
                    val halfGap = gapPx / 2f
                    val outerCornerPx = (tokens.radiusSmall / 2).toPx()
                    val strokePx = (if (isSuggested) 1.5.dp else 1.dp).toPx()

                    val piecePath = buildContinuousPiecePath(
                        piece = piece,
                        cellWidthPx = cellW,
                        cellHeightPx = cellH,
                        outerGapPx = gapPx,
                        outerCornerRadiusPx = outerCornerPx
                    )
                    drawPath(path = piecePath, color = animatedColor)

                    if (!isStudied && strength > 0f) {
                        val currentLiquid = liquidState.value
                        val fillFraction = liquidFillFractionForStrength(strength, isMiniPreview = false)
                        val paths = buildLiquidFillAndMeniscusPaths(
                            piece = piece,
                            cellWidthPx = cellW,
                            cellHeightPx = cellH,
                            liquidState = currentLiquid,
                            fillFraction = fillFraction
                        )
                        clipPath(piecePath) {
                            drawPath(
                                path = paths.fillPath,
                                color = pieceColor.copy(alpha = 0.62f)
                            )
                            drawPath(
                                path = paths.meniscusPath,
                                color = colors.card.copy(alpha = 0.30f),
                                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }

                    drawPath(
                        path = piecePath,
                        color = borderStrokeColor,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // Zonas de toque exatas por célula da peça (sem retângulo vazando em peças L/T/Z)
                if (interactive) {
                    for ((r, c) in piece.cells) {
                        val inPrimaryRun = r == piece.widestRun.row &&
                            c in piece.widestRun.startCol..piece.widestRun.endCol
                        if (!inPrimaryRun) {
                            Box(
                                modifier = Modifier
                                    .offset(x = cellWidthDp * c, y = cellHeightDp * r)
                                    .size(width = cellWidthDp, height = cellHeightDp)
                                    .bouncingClickable { onTapWord(piece.word) }
                            )
                        }
                    }
                }

                // Segmento horizontal mais largo: rótulo legível + testTag único + semântica TalkBack
                Box(
                    modifier = Modifier
                        .offset(x = cellWidthDp * run.startCol, y = cellHeightDp * run.row)
                        .size(width = cellWidthDp * run.span, height = cellHeightDp)
                        .let { base ->
                            if (interactive) {
                                base
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = "${piece.word}, $cappedUses de ${VocabTetrisEngine.MAX_WORD_USES} usos"
                                    }
                                    .bouncingClickable { onTapWord(piece.word) }
                                    .testTag("tetris_piece_$normWord")
                            } else {
                                base
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 3.dp)
                    ) {
                        if (isStudied) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = labelColor,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                        Text(
                            text = piece.word,
                            fontFamily = LexiFonts.Ui,
                            fontSize = wordFontSize,
                            lineHeight = (wordFontSize.value + 2f).sp,
                            fontWeight = FontWeight.Bold,
                            color = labelColor,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Camada de fundo translúcida + fade vertical suave preservando nitidez na base da conversa (RF-130/E59).
 */
@Composable
fun VocabTetrisTranslucentBackdrop(
    board: TetrisBoardState,
    viewportSize: TetrisViewportSize,
    backgroundStyle: TetrisBackgroundStyle,
    fadeEnabled: Boolean,
    theme: ThemeConfig,
    onTapWord: (String) -> Unit,
    modifier: Modifier = Modifier,
    liquidState: State<GravityLiquidState> = rememberUpdatedState(GravityLiquidState.STATIC_DOWN)
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .alpha(0.32f)
            .testTag("tetris_translucent_backdrop")
    ) {
        VocabTetrisBoardGrid(
            board = board,
            viewportSize = viewportSize,
            backgroundStyle = backgroundStyle,
            fadeEnabled = fadeEnabled,
            theme = theme,
            onTapWord = onTapWord,
            interactive = false,
            liquidState = liquidState
        )
    }
}

@Composable
fun VocabTetrisVerticalFadeScrim(
    theme: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val bg = theme.colors.background
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        bg.copy(alpha = 0.68f),
                        bg.copy(alpha = 0.25f),
                        Color.Transparent
                    )
                )
            )
            .testTag("tetris_vertical_fade_overlay")
    )
}
