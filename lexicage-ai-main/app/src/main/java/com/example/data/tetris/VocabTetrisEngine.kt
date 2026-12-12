package com.example.data.tetris

import androidx.compose.runtime.Immutable
import com.example.core.language.LanguageCatalog
import java.util.ArrayDeque
import java.util.Locale
import kotlin.random.Random

@Immutable
enum class TetrominoType {
    I, O, T, S, Z, J, L
}

@Immutable
enum class TetrisViewportSize {
    SMALL,
    MEDIUM,
    LARGE
}

@Immutable
data class TetrisCell(
    val row: Int,
    val col: Int,
    val pieceId: String,
    val word: String,
    val tetrominoType: TetrominoType
)

@Immutable
data class TetrisBoardState(
    val languageCode: String,
    val levelNumber: Int,
    val cols: Int,
    val rows: Int,
    val cells: List<TetrisCell>,
    val wordUses: Map<String, Int>,
    val wordLastPracticedAt: Map<String, Long>,
    val suggestedWord: String? = null,
    val lastPulsedWords: Set<String> = emptySet(),
    val lastClearedRowCount: Int = 0,
    val totalLinesCleared: Int = 0
)

@Immutable
data class LineResolutionResult(
    val nextCells: List<TetrisCell>,
    val clearedRowCount: Int
)

/**
 * Motor puro e determinístico do Tetris de Vocabulário (E51 / RF-127, RF-128, RF-129, RF-131).
 */
object VocabTetrisEngine {

    const val MAX_WORD_USES = 12
    const val FADE_START_DAYS = 3L
    const val FADE_FULL_DAYS = 14L
    const val MIN_FADE_STRENGTH = 0.35f
    private const val DAY_MS = 86_400_000L
    private const val MAX_BACKTRACK_STEPS = 2_500

    private data class ShapeVariant(
        val type: TetrominoType,
        val offsets: List<Pair<Int, Int>> // relativos à célula âncora (0,0) mais acima/esquerda
    )

    private val allShapeVariants: List<ShapeVariant> by lazy {
        val baseShapes = listOf(
            TetrominoType.I to listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3),
            TetrominoType.O to listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1),
            TetrominoType.T to listOf(0 to 0, 0 to 1, 0 to 2, 1 to 1),
            TetrominoType.S to listOf(0 to 1, 0 to 2, 1 to 0, 1 to 1),
            TetrominoType.Z to listOf(0 to 0, 0 to 1, 1 to 1, 1 to 2),
            TetrominoType.J to listOf(0 to 0, 1 to 0, 1 to 1, 1 to 2),
            TetrominoType.L to listOf(0 to 2, 1 to 0, 1 to 1, 1 to 2)
        )
        buildList {
            baseShapes.forEach { (type, pts) ->
                val seen = HashSet<List<Pair<Int, Int>>>()
                var cur = pts
                repeat(4) {
                    val anchor = cur.minWith(compareBy<Pair<Int, Int>>({ it.first }, { it.second }))
                    val normalized = cur
                        .map { (r, c) -> (r - anchor.first) to (c - anchor.second) }
                        .sortedWith(compareBy({ it.first }, { it.second }))
                    if (seen.add(normalized)) {
                        add(ShapeVariant(type, normalized))
                    }
                    cur = cur.map { (r, c) -> c to -r }
                }
            }
        }
    }

    /**
     * Gera um tabuleiro preenchido 100% sem buracos usando backtracking com poda modular (% 4).
     * Retorna exatamente `(rows * cols) / 4` peças ligadas às palavras fornecidas.
     */
    fun generateFullBoard(
        rows: Int,
        cols: Int,
        words: List<String>,
        levelNumber: Int = 1,
        seed: Long = System.currentTimeMillis()
    ): List<TetrisCell> {
        require(rows > 0 && cols > 0 && (rows * cols) % 4 == 0) {
            "Dimensão do tabuleiro Tetris inválida: ${rows}x$cols (células precisam ser múltiplo de 4)."
        }
        val pieceCount = (rows * cols) / 4
        val distinctWords = prepareBoardWords(words, pieceCount)
        val grid = Array(rows) { IntArray(cols) { -1 } }
        val chosenTypes = arrayOfNulls<TetrominoType>(pieceCount)
        val rng = Random(seed + levelNumber * 31L)
        var steps = 0

        fun allEmptyComponentsMultipleOfFour(): Boolean {
            val visited = Array(rows) { BooleanArray(cols) }
            val queue = ArrayDeque<Pair<Int, Int>>()
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if (grid[r][c] == -1 && !visited[r][c]) {
                        var compSize = 0
                        visited[r][c] = true
                        queue.add(r to c)
                        while (queue.isNotEmpty()) {
                            val (cr, cc) = queue.removeFirst()
                            compSize++
                            if (cr > 0 && grid[cr - 1][cc] == -1 && !visited[cr - 1][cc]) {
                                visited[cr - 1][cc] = true
                                queue.add(cr - 1 to cc)
                            }
                            if (cr + 1 < rows && grid[cr + 1][cc] == -1 && !visited[cr + 1][cc]) {
                                visited[cr + 1][cc] = true
                                queue.add(cr + 1 to cc)
                            }
                            if (cc > 0 && grid[cr][cc - 1] == -1 && !visited[cr][cc - 1]) {
                                visited[cr][cc - 1] = true
                                queue.add(cr to cc - 1)
                            }
                            if (cc + 1 < cols && grid[cr][cc + 1] == -1 && !visited[cr][cc + 1]) {
                                visited[cr][cc + 1] = true
                                queue.add(cr to cc + 1)
                            }
                        }
                        if (compSize % 4 != 0) return false
                    }
                }
            }
            return true
        }

        fun solve(pieceIdx: Int): Boolean {
            if (pieceIdx == pieceCount) return true
            if (++steps > MAX_BACKTRACK_STEPS) return false

            var anchorR = -1
            var anchorC = -1
            outer@ for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if (grid[r][c] == -1) {
                        anchorR = r
                        anchorC = c
                        break@outer
                    }
                }
            }
            if (anchorR == -1) return false

            val candidates = allShapeVariants.shuffled(rng)
            for (variant in candidates) {
                var fits = true
                for ((dr, dc) in variant.offsets) {
                    val nr = anchorR + dr
                    val nc = anchorC + dc
                    if (nr !in 0 until rows || nc !in 0 until cols || grid[nr][nc] != -1) {
                        fits = false
                        break
                    }
                }
                if (!fits) continue

                for ((dr, dc) in variant.offsets) {
                    grid[anchorR + dr][anchorC + dc] = pieceIdx
                }
                chosenTypes[pieceIdx] = variant.type

                if (allEmptyComponentsMultipleOfFour() && solve(pieceIdx + 1)) {
                    return true
                }

                for ((dr, dc) in variant.offsets) {
                    grid[anchorR + dr][anchorC + dc] = -1
                }
                chosenTypes[pieceIdx] = null
            }
            return false
        }

        val solved = solve(0)
        if (!solved) {
            // Fallback determinístico sem buracos garantido para 2x2 / 1x4
            for (r in 0 until rows) grid[r].fill(-1)
            var idx = 0
            if (rows % 2 == 0 && cols % 2 == 0) {
                for (r in 0 until rows step 2) {
                    for (c in 0 until cols step 2) {
                        grid[r][c] = idx
                        grid[r][c + 1] = idx
                        grid[r + 1][c] = idx
                        grid[r + 1][c + 1] = idx
                        chosenTypes[idx] = TetrominoType.O
                        idx++
                    }
                }
            } else {
                for (r in 0 until rows) {
                    for (c in 0 until cols step 4) {
                        repeat(4) { d -> grid[r][c + d] = idx }
                        chosenTypes[idx] = TetrominoType.I
                        idx++
                    }
                }
            }
        }

        return buildList(rows * cols) {
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val pIdx = grid[r][c]
                    val word = distinctWords[pIdx]
                    add(
                        TetrisCell(
                            row = r,
                            col = c,
                            pieceId = "lvl${levelNumber}_p$pIdx",
                            word = word,
                            tetrominoType = chosenTypes[pIdx] ?: TetrominoType.O
                        )
                    )
                }
            }
        }
    }

    /**
     * Calcula a força visual derivada `0f..1f` a partir do nível de usos `0..12` e do
     * esmaecimento opcional (desligado por padrão; nunca altera o número de usos nem linhas já removidas).
     */
    fun computeVisualStrength(
        uses: Int,
        lastPracticedAt: Long = 0L,
        fadeEnabled: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): Float {
        val clampedUses = uses.coerceIn(0, MAX_WORD_USES)
        if (clampedUses == 0) return 0f
        val base = clampedUses.toFloat() / MAX_WORD_USES.toFloat()
        if (!fadeEnabled || clampedUses >= MAX_WORD_USES || lastPracticedAt <= 0L) {
            return base
        }
        val elapsedDays = ((nowMs - lastPracticedAt).coerceAtLeast(0L)) / DAY_MS.toFloat()
        if (elapsedDays <= FADE_START_DAYS) return base
        val decayProgress = ((elapsedDays - FADE_START_DAYS) / (FADE_FULL_DAYS - FADE_START_DAYS).toFloat())
            .coerceIn(0f, 1f)
        val multiplier = 1f - decayProgress * (1f - MIN_FADE_STRENGTH)
        return (base * multiplier).coerceIn(0.05f, base)
    }

    /**
     * Elimina todas as linhas com `cols` células completamente acesas (`uses >= 12`)
     * e aplica gravidade por coluna preservando o `pieceId` e `word` mesmo em peças partidas.
     */
    fun resolveCompletedLinesAndGravity(
        cells: List<TetrisCell>,
        rows: Int,
        cols: Int,
        wordUses: Map<String, Int>
    ): LineResolutionResult {
        if (cells.isEmpty()) return LineResolutionResult(emptyList(), 0)

        val cellsByRow = cells.groupBy { it.row }
        val clearedRows = HashSet<Int>()
        for (r in 0 until rows) {
            val rowCells = cellsByRow[r].orEmpty()
            if (rowCells.size == cols && rowCells.all { cell ->
                    (wordUses[cell.word.lowercase(Locale.ROOT)] ?: 0) >= MAX_WORD_USES
                }
            ) {
                clearedRows.add(r)
            }
        }

        if (clearedRows.isEmpty()) {
            return LineResolutionResult(cells, 0)
        }

        val surviving = cells.filterNot { it.row in clearedRows }
        val shifted = surviving.map { cell ->
            val dropBy = clearedRows.count { clearedRow -> clearedRow > cell.row }
            if (dropBy > 0) cell.copy(row = cell.row + dropBy) else cell
        }.sortedWith(compareBy({ it.row }, { it.col }))

        return LineResolutionResult(
            nextCells = shifted,
            clearedRowCount = clearedRows.size
        )
    }

    /**
     * Indica a próxima palavra do tabuleiro que mais aproxima linhas de completarem (RF-131).
     */
    fun suggestNextWord(
        cells: List<TetrisCell>,
        cols: Int,
        wordUses: Map<String, Int>
    ): String? {
        if (cells.isEmpty()) return null
        val rowsMap = cells.groupBy { it.row }
        val rowRemainingCount = rowsMap.mapValues { (_, rowCells) ->
            val unlit = rowCells.count { (wordUses[it.word.lowercase(Locale.ROOT)] ?: 0) < MAX_WORD_USES }
            if (unlit <= 0) cols else unlit
        }

        val candidates = cells
            .filter { (wordUses[it.word.lowercase(Locale.ROOT)] ?: 0) < MAX_WORD_USES }
            .groupBy { it.word.lowercase(Locale.ROOT) }
        if (candidates.isEmpty()) return null

        var bestWord: String? = null
        var bestScore = Float.NEGATIVE_INFINITY

        candidates.forEach { (normalizedWord, wordCells) ->
            val displayWord = wordCells.first().word
            val lineProximityScore = wordCells.sumOf { cell ->
                val rem = (rowRemainingCount[cell.row] ?: cols).coerceAtLeast(1)
                (1.0 / rem.toDouble())
            }.toFloat()
            val usesBonus = (wordUses[normalizedWord] ?: 0).toFloat() / (MAX_WORD_USES * 2f)
            val score = lineProximityScore + usesBonus
            if (score > bestScore) {
                bestScore = score
                bestWord = displayWord
            }
        }
        return bestWord
    }

    fun extractNormalizedWords(text: String): Set<String> {
        if (text.isBlank()) return emptySet()
        val result = linkedSetOf<String>()
        val wordRegex = Regex("[\\p{L}][\\p{L}'’\\-]*")
        wordRegex.findAll(text).forEach { match ->
            val clean = match.value.trim().lowercase(Locale.ROOT)
            if (clean.isNotEmpty()) {
                result.add(clean)
            }
        }
        // Inclui caracteres CJK individuais caso texto venha sem espaços em chinês/japonês
        text.forEach { ch ->
            val block = Character.UnicodeBlock.of(ch)
            if (block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
                block == Character.UnicodeBlock.HIRAGANA ||
                block == Character.UnicodeBlock.KATAKANA
            ) {
                result.add(ch.toString())
            }
        }
        return result
    }

    private fun prepareBoardWords(words: List<String>, countNeeded: Int): List<String> {
        val unique = linkedSetOf<String>()
        words.forEach { w ->
            val clean = w.trim()
            if (clean.isNotBlank()) unique.add(clean)
        }
        val base = unique.toMutableList()
        if (base.isEmpty()) {
            base.addAll(LanguageCatalog.genericTetrisFallbackWords)
        }
        var suffixIdx = 1
        val result = mutableListOf<String>()
        while (result.size < countNeeded) {
            for (item in base) {
                if (result.size >= countNeeded) break
                val candidate = if (suffixIdx == 1 || item !in result) item else "$item ($suffixIdx)"
                result.add(candidate)
            }
            suffixIdx++
        }
        return result
    }

    fun essentialFallbackWordsFor(languageCode: String): List<String> =
        LanguageCatalog.essentialTetrisWordsFor(languageCode)
}
