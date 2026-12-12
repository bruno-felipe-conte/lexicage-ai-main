package com.example.data.tetris

import com.example.core.language.LanguageCatalog
import com.example.data.TetrisBoardSize
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.language.UserLanguageProfileRepository
import com.example.data.local.LemaDao
import com.example.data.local.VocabTetrisBoardEntity
import com.example.data.local.VocabTetrisDao
import com.example.data.local.VocabTetrisWordProgressEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Repositório de persistência e progressão infinita do Tetris de Vocabulário (E51 / RF-127..129).
 */
class VocabTetrisRepository(
    private val tetrisDao: VocabTetrisDao,
    private val lemaDao: LemaDao
) {
    private val mutex = Mutex()
    private val _boardState = MutableStateFlow<TetrisBoardState?>(null)
    val boardState: StateFlow<TetrisBoardState?> = _boardState.asStateFlow()

    suspend fun loadOrCreateBoard(
        languageCode: String,
        boardSize: TetrisBoardSize
    ): TetrisBoardState = withContext(Dispatchers.IO) {
        mutex.withLock {
            val lang = normalizeLanguage(languageCode)
            val (wordUses, wordLastPracticed) = loadProgressMaps(lang)
            val savedEntity = tetrisDao.getBoard(lang)

            val loaded = if (savedEntity != null &&
                savedEntity.cols == boardSize.cols &&
                savedEntity.rows == boardSize.rows
            ) {
                parseBoardFromEntity(savedEntity, lang, wordUses, wordLastPracticed)
            } else {
                null
            }

            val finalState = if (loaded != null && loaded.cells.isNotEmpty()) {
                val resolved = VocabTetrisEngine.resolveCompletedLinesAndGravity(
                    cells = loaded.cells,
                    rows = loaded.rows,
                    cols = loaded.cols,
                    wordUses = wordUses
                )
                if (resolved.nextCells.isEmpty()) {
                    createAndPersistLevelBoard(
                        lang = lang,
                        levelNumber = loaded.levelNumber + 1,
                        boardSize = boardSize,
                        wordUses = wordUses,
                        wordLastPracticed = wordLastPracticed,
                        totalLinesCleared = loaded.totalLinesCleared + resolved.clearedRowCount,
                        lastClearedRowCount = resolved.clearedRowCount
                    )
                } else {
                    val updated = loaded.copy(
                        cells = resolved.nextCells,
                        suggestedWord = VocabTetrisEngine.suggestNextWord(
                            resolved.nextCells,
                            boardSize.cols,
                            wordUses
                        ),
                        totalLinesCleared = loaded.totalLinesCleared + resolved.clearedRowCount,
                        lastClearedRowCount = resolved.clearedRowCount
                    )
                    if (resolved.clearedRowCount > 0) {
                        persistBoard(updated)
                    }
                    updated
                }
            } else {
                val nextLevel = savedEntity?.let { entity ->
                    if (entity.cols == boardSize.cols && entity.rows == boardSize.rows) {
                        entity.levelNumber + 1
                    } else {
                        entity.levelNumber
                    }
                } ?: 1
                createAndPersistLevelBoard(
                    lang = lang,
                    levelNumber = nextLevel,
                    boardSize = boardSize,
                    wordUses = wordUses,
                    wordLastPracticed = wordLastPracticed,
                    totalLinesCleared = 0,
                    lastClearedRowCount = 0
                )
            }

            _boardState.value = finalState
            finalState
        }
    }

    /**
     * Registra uso (+1 por turno por palavra única) direto no `Lema` e na tabela anti-desperdício,
     * atualiza cores, resolve linhas completas + gravidade e avança para o próximo nível se esvaziar.
     */
    suspend fun recordPracticeWords(
        words: Collection<String>,
        languageCode: String,
        boardSize: TetrisBoardSize,
        nowMs: Long = System.currentTimeMillis()
    ): TetrisBoardState = withContext(Dispatchers.IO) {
        val cleanTokens = words
            .mapNotNull { it.trim().lowercase(Locale.ROOT).takeIf { tok -> tok.isNotBlank() } }
            .distinct()

        val current = loadOrCreateBoard(languageCode, boardSize)
        if (cleanTokens.isEmpty()) return@withContext current

        return@withContext mutex.withLock {
            val lang = normalizeLanguage(languageCode)
            val boardNow = _boardState.value?.takeIf { it.languageCode == lang } ?: current
            val mutableUses = boardNow.wordUses.toMutableMap()
            val mutableTimes = boardNow.wordLastPracticedAt.toMutableMap()
            val boardWordsLower = boardNow.cells.map { it.word.lowercase(Locale.ROOT) }.toSet()
            val pulsed = hashSetOf<String>()

            for (token in cleanTokens) {
                try {
                    lemaDao.incrementPracticeUsesByLanguageAndWord(lang, token, nowMs)
                    val key = progressKey(lang, token)
                    val existing = tetrisDao.getProgressByKey(key)
                    val baseUses = maxOf(existing?.uses ?: 0, mutableUses[token] ?: 0)
                    val nextUses = (baseUses + 1).coerceAtMost(VocabTetrisEngine.MAX_WORD_USES)
                    tetrisDao.upsertProgress(
                        VocabTetrisWordProgressEntity(
                            wordKey = key,
                            languageCode = lang,
                            word = existing?.word ?: token,
                            uses = nextUses,
                            lastPracticedAt = nowMs
                        )
                    )
                    mutableUses[token] = nextUses
                    mutableTimes[token] = nowMs
                    if (token in boardWordsLower) {
                        pulsed.add(token)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    AppErrorReporter.report(
                        domain = ErrorDomain.STORAGE_SECURITY,
                        code = "ERR-TETRIS-PROGRESS",
                        operation = "VocabTetrisRepository.recordPracticeWords($token)",
                        throwable = e,
                        userMessage = "Não foi possível salvar progresso da palavra no Tetris."
                    )
                }
            }

            val resolved = VocabTetrisEngine.resolveCompletedLinesAndGravity(
                cells = boardNow.cells,
                rows = boardNow.rows,
                cols = boardNow.cols,
                wordUses = mutableUses
            )

            val updated = if (resolved.nextCells.isEmpty()) {
                createAndPersistLevelBoard(
                    lang = lang,
                    levelNumber = boardNow.levelNumber + 1,
                    boardSize = boardSize,
                    wordUses = mutableUses,
                    wordLastPracticed = mutableTimes,
                    totalLinesCleared = boardNow.totalLinesCleared + resolved.clearedRowCount,
                    lastClearedRowCount = resolved.clearedRowCount,
                    nowMs = nowMs
                )
            } else {
                val next = boardNow.copy(
                    cells = resolved.nextCells,
                    wordUses = mutableUses,
                    wordLastPracticedAt = mutableTimes,
                    suggestedWord = VocabTetrisEngine.suggestNextWord(
                        resolved.nextCells,
                        boardNow.cols,
                        mutableUses
                    ),
                    lastPulsedWords = pulsed,
                    lastClearedRowCount = resolved.clearedRowCount,
                    totalLinesCleared = boardNow.totalLinesCleared + resolved.clearedRowCount
                )
                persistBoard(next, nowMs)
                next
            }

            _boardState.value = updated
            updated
        }
    }

    private suspend fun createAndPersistLevelBoard(
        lang: String,
        levelNumber: Int,
        boardSize: TetrisBoardSize,
        wordUses: Map<String, Int>,
        wordLastPracticed: Map<String, Long>,
        totalLinesCleared: Int,
        lastClearedRowCount: Int,
        nowMs: Long = System.currentTimeMillis()
    ): TetrisBoardState {
        val pieceCount = (boardSize.rows * boardSize.cols) / 4
        val dbLemmas = lemaDao.getLemasForLanguageSync(lang)

        // Prioriza palavras novas do conteúdo ainda não dominadas (< 12 usos); completa com essenciais se faltar
        val unlearnedFromContent = dbLemmas
            .filter { (wordUses[it.lema.lowercase(Locale.ROOT)] ?: it.practiceUses) < VocabTetrisEngine.MAX_WORD_USES }
            .map { it.lema }
        val pool = (unlearnedFromContent +
            dbLemmas.map { it.lema } +
            VocabTetrisEngine.essentialFallbackWordsFor(lang))
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(pieceCount.coerceAtLeast(1))

        val cells = VocabTetrisEngine.generateFullBoard(
            rows = boardSize.rows,
            cols = boardSize.cols,
            words = pool,
            levelNumber = levelNumber,
            seed = nowMs
        )

        val state = TetrisBoardState(
            languageCode = lang,
            levelNumber = levelNumber,
            cols = boardSize.cols,
            rows = boardSize.rows,
            cells = cells,
            wordUses = wordUses,
            wordLastPracticedAt = wordLastPracticed,
            suggestedWord = VocabTetrisEngine.suggestNextWord(cells, boardSize.cols, wordUses),
            lastPulsedWords = emptySet(),
            lastClearedRowCount = lastClearedRowCount,
            totalLinesCleared = totalLinesCleared
        )
        persistBoard(state, nowMs)
        return state
    }

    private suspend fun loadProgressMaps(lang: String): Pair<Map<String, Int>, Map<String, Long>> {
        val uses = mutableMapOf<String, Int>()
        val times = mutableMapOf<String, Long>()
        lemaDao.getLemasForLanguageSync(lang).forEach { lema ->
            val key = lema.lema.trim().lowercase(Locale.ROOT)
            if (key.isNotBlank()) {
                uses[key] = maxOf(uses[key] ?: 0, lema.practiceUses.coerceIn(0, VocabTetrisEngine.MAX_WORD_USES))
                times[key] = maxOf(times[key] ?: 0L, lema.lastPracticedAt)
            }
        }
        tetrisDao.getProgressForLanguage(lang).forEach { row ->
            val key = row.word.trim().lowercase(Locale.ROOT)
            if (key.isNotBlank()) {
                uses[key] = maxOf(uses[key] ?: 0, row.uses.coerceIn(0, VocabTetrisEngine.MAX_WORD_USES))
                times[key] = maxOf(times[key] ?: 0L, row.lastPracticedAt)
            }
        }
        return uses to times
    }

    private suspend fun persistBoard(
        state: TetrisBoardState,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val payload = JSONObject().apply {
            put("totalLinesCleared", state.totalLinesCleared)
            put("cells", JSONArray().apply {
                state.cells.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("r", c.row)
                            put("c", c.col)
                            put("p", c.pieceId)
                            put("w", c.word)
                            put("t", c.tetrominoType.name)
                        }
                    )
                }
            })
        }.toString()

        tetrisDao.upsertBoard(
            VocabTetrisBoardEntity(
                languageCode = state.languageCode,
                levelNumber = state.levelNumber,
                cols = state.cols,
                rows = state.rows,
                boardJson = payload,
                updatedAt = nowMs
            )
        )
    }

    private fun parseBoardFromEntity(
        entity: VocabTetrisBoardEntity,
        lang: String,
        wordUses: Map<String, Int>,
        wordLastPracticed: Map<String, Long>
    ): TetrisBoardState? {
        return AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-TETRIS-BOARD-PARSE",
            operation = "VocabTetrisRepository.parseBoardFromEntity($lang)",
            userMessage = "Tabuleiro corrompido regenerado automaticamente."
        ) {
            val obj = JSONObject(entity.boardJson)
            val totalLines = obj.optInt("totalLinesCleared", 0)
            val cellsArr = obj.getJSONArray("cells")
            val cells = buildList(cellsArr.length()) {
                for (i in 0 until cellsArr.length()) {
                    val cObj = cellsArr.getJSONObject(i)
                    val type = runCatching { TetrominoType.valueOf(cObj.getString("t")) }
                        .getOrDefault(TetrominoType.O)
                    add(
                        TetrisCell(
                            row = cObj.getInt("r"),
                            col = cObj.getInt("c"),
                            pieceId = cObj.getString("p"),
                            word = cObj.getString("w"),
                            tetrominoType = type
                        )
                    )
                }
            }
            TetrisBoardState(
                languageCode = lang,
                levelNumber = entity.levelNumber,
                cols = entity.cols,
                rows = entity.rows,
                cells = cells,
                wordUses = wordUses,
                wordLastPracticedAt = wordLastPracticed,
                suggestedWord = VocabTetrisEngine.suggestNextWord(cells, entity.cols, wordUses),
                totalLinesCleared = totalLines
            )
        }.getOrNull()
    }

    companion object {
        private fun normalizeLanguage(languageCode: String): String {
            LanguageCatalog.normalizeToBcp47(languageCode)?.let { return it }
            val normalizedBcp47 = UserLanguageProfileRepository.normalizeBcp47Tag(languageCode)
            if (normalizedBcp47.isNotBlank() && UserLanguageProfileRepository.isValidBcp47(normalizedBcp47)) {
                return normalizedBcp47
            }
            throw IllegalArgumentException("Idioma-alvo inválido ou não configurado para o Tetris.")
        }

        fun progressKey(languageCode: String, word: String): String {
            val lang = normalizeLanguage(languageCode)
            val clean = word.trim().lowercase(Locale.ROOT)
            return "$lang|$clean"
        }
    }
}
