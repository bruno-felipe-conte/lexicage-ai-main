package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LemaDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLemasIgnore(lemas: List<Lema>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLemas(lemas: List<Lema>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLemaIgnore(lema: Lema): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLema(lema: Lema)

    @Transaction
    @Query("SELECT * FROM lemas WHERE documentoId = :docId ORDER BY priorityScore DESC")
    fun getLemasComVariacoes(docId: String): Flow<List<LemaComVariacoes>>

    @Transaction
    @Query("SELECT * FROM lemas ORDER BY priorityScore DESC")
    fun getAllLemasComVariacoes(): Flow<List<LemaComVariacoes>>

    @Transaction
    @Query("SELECT * FROM lemas WHERE language = :language ORDER BY priorityScore DESC")
    fun getAllLemasComVariacoesByLanguage(language: String): Flow<List<LemaComVariacoes>>

    /** Projeção leve sem join de variações para listas extensas (ADR-0009). */
    @Query("SELECT * FROM lemas ORDER BY priorityScore DESC")
    fun getAllLemasLight(): Flow<List<Lema>>

    @Query("SELECT * FROM lemas WHERE language = :language ORDER BY priorityScore DESC")
    fun getAllLemasLightByLanguage(language: String): Flow<List<Lema>>

    /** Busca lemas com tradução pendente para enriquecimento assíncrono em lote via LLM (ADR-0009). */
    @Query("SELECT * FROM lemas WHERE TRIM(traducao) = '' ORDER BY priorityScore DESC LIMIT :limite")
    suspend fun getLemasWithoutTranslation(limite: Int = 20): List<Lema>

    @Query("SELECT * FROM lemas WHERE language = :language AND TRIM(traducao) = '' ORDER BY priorityScore DESC LIMIT :limite")
    suspend fun getLemasWithoutTranslationByLanguage(language: String, limite: Int = 20): List<Lema>

    @Query("SELECT language FROM lemas WHERE TRIM(language) != '' GROUP BY language ORDER BY COUNT(*) DESC LIMIT 1")
    suspend fun getMostFrequentLanguage(): String?

    @Query("SELECT * FROM lemas WHERE id = :id LIMIT 1")
    suspend fun getLemaById(id: String): Lema?

    @Transaction
    @Query("SELECT * FROM lemas WHERE id = :id LIMIT 1")
    suspend fun getLemaComVariacoesById(id: String): LemaComVariacoes?

    @Query("SELECT * FROM lemas WHERE language = :language AND LOWER(lema) = LOWER(:word) LIMIT 1")
    suspend fun getLemaByLanguageAndWord(language: String, word: String): Lema?

    // Revisões vencidas (dueAt <= now) na escala unificada 1..3
    @Transaction
    @Query("SELECT * FROM lemas WHERE retentionState >= 1 AND dueAt <= :now ORDER BY dueAt ASC, priorityScore DESC LIMIT :limite")
    fun getRevisoesVencidas(now: Long, limite: Int = 20): Flow<List<LemaComVariacoes>>

    @Transaction
    @Query("SELECT * FROM lemas WHERE language = :language AND retentionState >= 1 AND dueAt <= :now ORDER BY dueAt ASC, priorityScore DESC LIMIT :limite")
    fun getRevisoesVencidasByLanguage(language: String, now: Long, limite: Int = 20): Flow<List<LemaComVariacoes>>

    // Mantido para compatibilidade
    @Transaction
    @Query("SELECT * FROM lemas WHERE retentionState = 1 ORDER BY priorityScore DESC LIMIT 2")
    fun getRevisoesDeOntem(): Flow<List<LemaComVariacoes>>

    // Remaining new words (retentionState = 0) ordered by highest priorityScore
    @Transaction
    @Query("SELECT * FROM lemas WHERE retentionState = 0 ORDER BY priorityScore DESC LIMIT :limite")
    fun getNovasPrioritarias(limite: Int): Flow<List<LemaComVariacoes>>

    @Transaction
    @Query("SELECT * FROM lemas WHERE language = :language AND retentionState = 0 ORDER BY priorityScore DESC LIMIT :limite")
    fun getNovasPrioritariasByLanguage(language: String, limite: Int): Flow<List<LemaComVariacoes>>

    @Query("UPDATE lemas SET retentionState = :novoEstado, clarityTier = :clarityTier WHERE id = :id")
    suspend fun updateRetentionState(
        id: String,
        novoEstado: Int,
        clarityTier: Int = com.example.model.LemmaItem.computeClarityTier(novoEstado)
    )

    @Query(
        "UPDATE lemas SET retentionState = :novoEstado, dueAt = :dueAt, intervalDays = :intervalDays, " +
            "repetitions = :repetitions, clarityTier = :clarityTier, stability = :stability, " +
            "difficulty = :difficulty, lastReviewAt = :lastReviewAt, lapses = :lapses WHERE id = :id"
    )
    suspend fun updateFsrsReview(
        id: String,
        novoEstado: Int,
        dueAt: Long,
        intervalDays: Int,
        repetitions: Int,
        clarityTier: Int,
        stability: Double,
        difficulty: Double,
        lastReviewAt: Long,
        lapses: Int
    )

    @Query("UPDATE lemas SET retentionState = :novoEstado, dueAt = :dueAt, intervalDays = :intervalDays, repetitions = :repetitions, clarityTier = :clarityTier WHERE id = :id")
    suspend fun updateSrsReview(id: String, novoEstado: Int, dueAt: Long, intervalDays: Int, repetitions: Int, clarityTier: Int)

    @Query("UPDATE lemas SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: String, isFavorite: Boolean)

    @Query("UPDATE lemas SET isDifficult = :isDifficult WHERE id = :id")
    suspend fun updateDifficult(id: String, isDifficult: Boolean)

    @Query("UPDATE lemas SET traducao = :traducao WHERE id = :id")
    suspend fun updateTranslation(id: String, traducao: String)

    @Query(
        "UPDATE lemas SET retentionState = 0, dueAt = 0, intervalDays = 1, repetitions = 0, " +
            "clarityTier = 1, stability = 0.0, difficulty = 5.0, lastReviewAt = 0, lapses = 0"
    )
    suspend fun resetAllRetentionStates()

    @Query("DELETE FROM lemas WHERE documentoId = :docId")
    suspend fun deleteLemasByDocumento(docId: String)

    @Query("DELETE FROM lemas WHERE LOWER(language) = LOWER(:language)")
    suspend fun deleteLemasByLanguage(language: String): Int

    @Query(
        "UPDATE lemas SET practiceUses = CASE WHEN practiceUses < 12 THEN practiceUses + 1 ELSE 12 END, " +
            "lastPracticedAt = :now WHERE id = :id"
    )
    suspend fun incrementPracticeUsesById(id: String, now: Long)

    @Query(
        "UPDATE lemas SET practiceUses = CASE WHEN practiceUses < 12 THEN practiceUses + 1 ELSE 12 END, " +
            "lastPracticedAt = :now WHERE LOWER(language) = LOWER(:language) AND LOWER(lema) = LOWER(:word)"
    )
    suspend fun incrementPracticeUsesByLanguageAndWord(language: String, word: String, now: Long): Int

    @Query("SELECT * FROM lemas WHERE LOWER(language) = LOWER(:language) ORDER BY practiceUses ASC, priorityScore DESC")
    suspend fun getLemasForLanguageSync(language: String): List<Lema>

    @Query("UPDATE lemas SET isSuspended = :suspended WHERE id = :id")
    suspend fun setSuspended(id: String, suspended: Boolean)

    @Query("UPDATE lemas SET buriedUntilEpochDay = :epochDay WHERE id = :id")
    suspend fun setBuriedUntil(id: String, epochDay: Long)

    @Query("UPDATE lemas SET isIgnored = :ignored WHERE id = :id")
    suspend fun setIgnored(id: String, ignored: Boolean)

    @Query("UPDATE lemas SET traducao = :translation, fraseExemplo = :exampleSentence WHERE id = :id")
    suspend fun updateCardContent(id: String, translation: String, exampleSentence: String)

    @Query(
        "UPDATE lemas SET traducao = :traducao, fraseExemplo = :fraseExemplo, " +
            "mnemonicText = :mnemonicText, practiceUses = :practiceUses, isFavorite = :isFavorite WHERE id = :id"
    )
    suspend fun updateLemaMergeFields(
        id: String,
        traducao: String,
        fraseExemplo: String,
        mnemonicText: String,
        practiceUses: Int,
        isFavorite: Boolean
    )

    @Query("UPDATE lemas SET mnemonicText = :mnemonic WHERE id = :id")
    suspend fun updateMnemonic(id: String, mnemonic: String)

    @Query(
        "SELECT COUNT(*) FROM lemas WHERE LOWER(language) = LOWER(:language) " +
            "AND isSuspended = 0 AND isIgnored = 0 AND buriedUntilEpochDay < :todayEpochDay " +
            "AND retentionState >= 1 AND dueAt <= :now"
    )
    suspend fun countDueActiveByLanguage(language: String, now: Long, todayEpochDay: Long): Int

    @Query("DELETE FROM lemas")
    suspend fun deleteAllLemas()
}
