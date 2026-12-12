package com.example

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.TetrisBoardSize
import com.example.data.local.Documento
import com.example.data.local.Lema
import com.example.data.local.LexiCageDatabase
import com.example.data.tetris.TetrisCell
import com.example.data.tetris.TetrominoType
import com.example.data.tetris.VocabTetrisEngine
import com.example.data.tetris.VocabTetrisRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VocabTetrisEngineE51Test {

    private lateinit var app: Application
    private val tempDbFiles = mutableListOf<String>()

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        tempDbFiles.forEach { name ->
            app.deleteDatabase(name)
            File(app.getDatabasePath(name).path).delete()
        }
    }

    @Test
    fun rf127_generator_fillsAllConfiguredSizesWithoutHolesAndContiguousTetrominoes() {
        listOf(
            TetrisBoardSize.COMPACT_8X6 to 12,
            TetrisBoardSize.STANDARD_8X8 to 16,
            TetrisBoardSize.WIDE_8X12 to 24
        ).forEach { (size, expectedPieces) ->
            val words = (1..expectedPieces).map { "parola$it" }
            val cells = VocabTetrisEngine.generateFullBoard(
                rows = size.rows,
                cols = size.cols,
                words = words,
                levelNumber = 1,
                seed = 42L
            )
            assertEquals(size.rows * size.cols, cells.size)
            val coords = cells.map { it.row to it.col }.toSet()
            assertEquals("Sem buracos nem duplicatas para ${size.name}", size.rows * size.cols, coords.size)

            val byPiece = cells.groupBy { it.pieceId }
            assertEquals(expectedPieces, byPiece.size)
            byPiece.values.forEach { pieceCells ->
                assertEquals(4, pieceCells.size)
                assertEquals(1, pieceCells.map { it.word }.distinct().size)
                assertTrue("Peça deve ser 4-conexa", isConnectedQuad(pieceCells))
            }
        }
    }

    @Test
    fun rf128_practiceIncrementsMaxOncePerTurn_andAccumulatesOffBoardWordsWithoutWaste() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(app, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.documentoDao().insertDocumento(
                Documento(
                    id = "doc_tetris",
                    nome = "Leitura",
                    totalPalavras = 50,
                    criadoEm = 1000L,
                    idiomaDetectado = "it-IT",
                    idiomaConfianca = 1f
                )
            )
            db.lemaDao().insertLemas(
                listOf(
                    Lema(
                        id = "lem_casa",
                        documentoId = "doc_tetris",
                        lema = "casa",
                        classeGramatical = "Sostantivo",
                        traducao = "casa",
                        textShare = 10.0,
                        globalUtility = 90,
                        priorityScore = 95.0,
                        tier = "ESSENTIAL",
                        fraseExemplo = "La casa.",
                        fraseLacuna = "La ___.",
                        language = "it-IT"
                    ),
                    Lema(
                        id = "lem_extra",
                        documentoId = "doc_tetris",
                        lema = "stella",
                        classeGramatical = "Sostantivo",
                        traducao = "estrela",
                        textShare = 5.0,
                        globalUtility = 60,
                        priorityScore = 50.0,
                        tier = "ESSENTIAL",
                        fraseExemplo = "Una stella.",
                        fraseLacuna = "Una ___.",
                        language = "it-IT"
                    )
                )
            )

            val repo = VocabTetrisRepository(db.vocabTetrisDao(), db.lemaDao())
            val initial = repo.loadOrCreateBoard("it-IT", TetrisBoardSize.COMPACT_8X6)
            assertEquals(1, initial.levelNumber)

            // Turno 1 repete "casa" e usa uma palavra fora do tabuleiro ("galassia")
            val tokensTurn1 = VocabTetrisEngine.extractNormalizedWords("casa casa CASA galassia galassia")
            val afterTurn1 = repo.recordPracticeWords(tokensTurn1, "it-IT", TetrisBoardSize.COMPACT_8X6)

            // Máximo +1 por turno por palavra
            assertEquals(1, afterTurn1.wordUses["casa"])
            assertEquals(1, afterTurn1.wordUses["galassia"])
            assertEquals(1, db.lemaDao().getLemaById("lem_casa")?.practiceUses)

            // Turno 2 fortalece "galassia" novamente fora do tabuleiro atual
            val afterTurn2 = repo.recordPracticeWords(listOf("galassia"), "it-IT", TetrisBoardSize.COMPACT_8X6)
            assertEquals(2, afterTurn2.wordUses["galassia"])

            // Limpar o tabuleiro manualmente para forçar novo nível e confirmar que "galassia" preserva seus 2 usos
            db.vocabTetrisDao().deleteBoard("it-IT")
            val nextBoard = repo.loadOrCreateBoard("it-IT", TetrisBoardSize.COMPACT_8X6)
            assertEquals(2, nextBoard.wordUses["galassia"])
        } finally {
            db.close()
        }
    }

    @Test
    fun rf129_lineClearAndGravityPreserveSplitPieceWordIdentity_andAdvanceLevelOnEmpty() = runBlocking {
        // Tabuleiro 2x4 com 2 peças onde peça P2 fica partida entre linha 0 e linha 1
        val cells = listOf(
            TetrisCell(0, 0, "p1", "uno", TetrominoType.T),
            TetrisCell(0, 1, "p1", "uno", TetrominoType.T),
            TetrisCell(0, 2, "p1", "uno", TetrominoType.T),
            TetrisCell(0, 3, "p2", "due", TetrominoType.L), // parte superior da p2
            TetrisCell(1, 0, "p1", "uno", TetrominoType.T),
            TetrisCell(1, 1, "p2", "due", TetrominoType.L),
            TetrisCell(1, 2, "p2", "due", TetrominoType.L),
            TetrisCell(1, 3, "p2", "due", TetrominoType.L)
        )
        // Faz linha 0 ter "uno" (12) + "due" (12) completos enquanto se testarmos somente linha 1 completa:
        val splitCells = listOf(
            TetrisCell(0, 0, "p_top", "alfa", TetrominoType.I),
            TetrisCell(0, 1, "p_split", "beta", TetrominoType.L), // sobrevive na linha 0 -> cai para linha 1
            TetrisCell(0, 2, "p_top", "alfa", TetrominoType.I),
            TetrisCell(0, 3, "p_top", "alfa", TetrominoType.I),
            TetrisCell(1, 0, "p_full", "gamma", TetrominoType.O),
            TetrisCell(1, 1, "p_split", "beta", TetrominoType.L), // estava na linha 1 que será eliminada
            TetrisCell(1, 2, "p_full", "gamma", TetrominoType.O),
            TetrisCell(1, 3, "p_full", "gamma", TetrominoType.O)
        )
        val uses = mapOf(
            "alfa" to 3,
            "beta" to 12,
            "gamma" to 12
        )
        val res = VocabTetrisEngine.resolveCompletedLinesAndGravity(
            cells = splitCells,
            rows = 2,
            cols = 4,
            wordUses = uses
        )
        assertEquals(1, res.clearedRowCount)
        assertEquals(4, res.nextCells.size)
        // Todas as células da linha 0 desceram para row = 1 mantendo pieceId e word da peça partida
        assertTrue(res.nextCells.all { it.row == 1 })
        val survivingSplitCell = res.nextCells.first { it.col == 1 }
        assertEquals("p_split", survivingSplitCell.pieceId)
        assertEquals("beta", survivingSplitCell.word)
        assertEquals(8, cells.size)

        // Quando todas as palavras chegam a 12 usos no repositório, o nível avança automaticamente
        val db = Room.inMemoryDatabaseBuilder(app, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = VocabTetrisRepository(db.vocabTetrisDao(), db.lemaDao())
            val b1 = repo.loadOrCreateBoard("it", TetrisBoardSize.COMPACT_8X6)
            assertEquals(1, b1.levelNumber)
            val boardWords = b1.cells.map { it.word }.distinct()
            var latest = b1
            repeat(12) {
                latest = repo.recordPracticeWords(boardWords, "it", TetrisBoardSize.COMPACT_8X6)
            }
            assertEquals(2, latest.levelNumber)
            assertTrue(latest.totalLinesCleared >= TetrisBoardSize.COMPACT_8X6.rows)
        } finally {
            db.close()
        }
    }

    @Test
    fun rf131_suggestionPrioritizesAlmostCompleteRow_andOptionalFadeDoesNotMutateUses() {
        val cells = listOf(
            // Linha 0: falta só 1 célula não-cheia ("chiave")
            TetrisCell(0, 0, "p1", "fatta", TetrominoType.O),
            TetrisCell(0, 1, "p1", "fatta", TetrominoType.O),
            TetrisCell(0, 2, "p1", "fatta", TetrominoType.O),
            TetrisCell(0, 3, "p2", "chiave", TetrominoType.I),
            // Linha 1: todas vazias
            TetrisCell(1, 0, "p3", "lento", TetrominoType.T),
            TetrisCell(1, 1, "p3", "lento", TetrominoType.T),
            TetrisCell(1, 2, "p3", "lento", TetrominoType.T),
            TetrisCell(1, 3, "p4", "altro", TetrominoType.Z)
        )
        val uses = mapOf("fatta" to 12, "chiave" to 6, "lento" to 1, "altro" to 1)
        val suggested = VocabTetrisEngine.suggestNextWord(cells, cols = 4, wordUses = uses)
        assertEquals("chiave", suggested)

        val now = 2_000_000_000L
        val tenDaysAgo = now - 10L * 86_400_000L
        val noFade = VocabTetrisEngine.computeVisualStrength(6, tenDaysAgo, fadeEnabled = false, nowMs = now)
        val withFade = VocabTetrisEngine.computeVisualStrength(6, tenDaysAgo, fadeEnabled = true, nowMs = now)
        assertEquals(0.5f, noFade, 0.001f)
        assertTrue("Fade opcional deve atenuar força visual após dias sem prática", withFade < noFade)
    }

    @Test
    fun rnf45_migration11To12_preservesExistingDataAndCreatesTetrisTables() = runBlocking {
        // Nome curto: no Windows o caminho do .db não pode passar de 260 caracteres (MAX_PATH).
        val dbName = "m1112_${UUID.randomUUID().toString().take(8)}.db"
        tempDbFiles.add(dbName)

        val schema11File = File("schemas/com.example.data.local.LexiCageDatabase/11.json")
            .let { if (it.exists()) it else File("app/schemas/com.example.data.local.LexiCageDatabase/11.json") }
        assertTrue("Schema 11.json deve existir", schema11File.exists())

        val schemaJson = org.json.JSONObject(schema11File.readText())
        val setupQueries = schemaJson.getJSONObject("database").getJSONArray("setupQueries")
        val tables = schemaJson.getJSONObject("database").getJSONArray("entities")

        val helper = object : SQLiteOpenHelper(app, dbName, null, 11) {
            override fun onCreate(db: SQLiteDatabase) {
                for (i in 0 until tables.length()) {
                    val entity = tables.getJSONObject(i)
                    val tableName = entity.getString("tableName")
                    val createSql = entity.getString("createSql").replace("\${TABLE_NAME}", tableName)
                    db.execSQL(createSql)
                    val ftsSync = entity.optJSONArray("ftsSyncTriggers")
                    if (ftsSync != null) {
                        for (t in 0 until ftsSync.length()) {
                            db.execSQL(ftsSync.getString(t))
                        }
                    }
                    val indices = entity.optJSONArray("indices")
                    if (indices != null) {
                        for (k in 0 until indices.length()) {
                            db.execSQL(indices.getJSONObject(k).getString("createSql").replace("\${TABLE_NAME}", tableName))
                        }
                    }
                }
                for (i in 0 until setupQueries.length()) {
                    db.execSQL(setupQueries.getString(i))
                }
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        helper.writableDatabase.use { db ->
            db.execSQL("INSERT INTO documentos (id, nome, totalPalavras, criadoEm, tipoOrigem, idiomaDetectado, idiomaConfianca, resumoEstrutural, contentHash, totalChunks) VALUES ('doc_v11', 'Livro', 50, 1234, 'TEXT', 'it', 1.0, '', '', 0)")
            db.execSQL(
                "INSERT INTO lemas VALUES ('lem_v11', 'doc_v11', 'acqua', 'Sostantivo', 'água', 3.0, 90, 80.0, 'ESSENTIAL', 1, 'Bevo acqua.', 'Bevo ___.', 5000, 1, 1, 2, 'A1', 'it', 1.0, 5.0, 4000, 0, 0, 0)"
            )
            db.execSQL(
                "INSERT INTO word_card_cache VALUES ('it|acqua|pt', 'lem_v11', 'acqua', 'it', 'pt', 'Liquido', 'Água', 'água', 'Substantivo', '/ak.kwa/', 'Acqua fresca', 'Água fresca', 0, '', '', '', '[]', 'AI', 1000)"
            )
        }
        helper.close()

        val upgraded = Room.databaseBuilder(app, LexiCageDatabase::class.java, dbName)
            .addMigrations(
                LexiCageDatabase.MIGRATION_11_12,
                LexiCageDatabase.MIGRATION_12_13,
                LexiCageDatabase.MIGRATION_13_14,
                LexiCageDatabase.MIGRATION_14_15,
                LexiCageDatabase.MIGRATION_15_16,
                LexiCageDatabase.MIGRATION_16_17,
                LexiCageDatabase.MIGRATION_17_18
            )
            .allowMainThreadQueries()
            .build()
        try {
            val preservedLema = upgraded.lemaDao().getLemaById("lem_v11")
            assertNotNull(preservedLema)
            assertEquals(0, preservedLema!!.practiceUses)
            assertEquals("it-IT", preservedLema.language)
            assertNotNull(upgraded.wordCardCacheDao().getByKey("it-IT|acqua|pt-BR"))

            val repo = VocabTetrisRepository(upgraded.vocabTetrisDao(), upgraded.lemaDao())
            val board = repo.loadOrCreateBoard("it-IT", TetrisBoardSize.STANDARD_8X8)
            assertEquals(64, board.cells.size)
        } finally {
            upgraded.close()
        }
    }

    private fun isConnectedQuad(cells: List<TetrisCell>): Boolean {
        val remaining = cells.map { it.row to it.col }.toMutableSet()
        val start = remaining.first()
        val stack = ArrayDeque<Pair<Int, Int>>().apply { add(start) }
        remaining.remove(start)
        var visited = 0
        while (stack.isNotEmpty()) {
            val (r, c) = stack.removeFirst()
            visited++
            listOf(r - 1 to c, r + 1 to c, r to c - 1, r to c + 1).forEach { nb ->
                if (remaining.remove(nb)) {
                    stack.add(nb)
                }
            }
        }
        return visited == cells.size
    }
}
