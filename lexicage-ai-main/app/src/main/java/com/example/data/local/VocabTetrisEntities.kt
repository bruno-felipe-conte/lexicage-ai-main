package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * Progresso persistente de uso de palavras (0..12) para o Tetris de Vocabulário (E51 / RF-128).
 * Evita desperdício quando o usuário pratica palavras que ainda não estão no tabuleiro atual.
 */
@Entity(
    tableName = "vocab_tetris_word_progress",
    indices = [Index("languageCode")]
)
data class VocabTetrisWordProgressEntity(
    @PrimaryKey val wordKey: String,
    val languageCode: String,
    val word: String,
    val uses: Int,
    val lastPracticedAt: Long
)

/**
 * Estado do tabuleiro ativo do Tetris de Vocabulário por idioma (E51 / RF-127, RF-129).
 */
@Entity(tableName = "vocab_tetris_boards")
data class VocabTetrisBoardEntity(
    @PrimaryKey val languageCode: String,
    val levelNumber: Int,
    val cols: Int,
    val rows: Int,
    val boardJson: String,
    val updatedAt: Long
)

@Dao
interface VocabTetrisDao {
    @Query("SELECT * FROM vocab_tetris_boards")
    suspend fun getAllBoards(): List<VocabTetrisBoardEntity>

    @Query("SELECT * FROM vocab_tetris_word_progress")
    suspend fun getAllProgress(): List<VocabTetrisWordProgressEntity>

    @Query("SELECT * FROM vocab_tetris_boards WHERE LOWER(languageCode) = LOWER(:languageCode) LIMIT 1")
    suspend fun getBoard(languageCode: String): VocabTetrisBoardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBoard(entity: VocabTetrisBoardEntity)

    @Query("DELETE FROM vocab_tetris_boards WHERE LOWER(languageCode) = LOWER(:languageCode)")
    suspend fun deleteBoard(languageCode: String): Int

    @Query("DELETE FROM vocab_tetris_boards")
    suspend fun deleteAllBoards()

    @Query("SELECT * FROM vocab_tetris_word_progress WHERE LOWER(languageCode) = LOWER(:languageCode)")
    suspend fun getProgressForLanguage(languageCode: String): List<VocabTetrisWordProgressEntity>

    @Query("SELECT * FROM vocab_tetris_word_progress WHERE wordKey = :wordKey LIMIT 1")
    suspend fun getProgressByKey(wordKey: String): VocabTetrisWordProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: VocabTetrisWordProgressEntity)

    @Query("DELETE FROM vocab_tetris_word_progress WHERE LOWER(languageCode) = LOWER(:languageCode)")
    suspend fun deleteProgressForLanguage(languageCode: String): Int

    @Query("DELETE FROM vocab_tetris_word_progress")
    suspend fun deleteAllProgress()
}
