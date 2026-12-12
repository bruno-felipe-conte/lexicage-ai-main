package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.model.VocabolarioTier
import kotlinx.coroutines.flow.Flow

/**
 * VocabolarioItemEntity
 * Room table for high-density vocabulary items (5.000 frequent terms).
 * Includes flags for 'Favorite' and 'Difficult', grammatical POS, frequency rank,
 * IPA transcription, level temple, and context sentences.
 */
@Entity(
    tableName = "vocabolario_items",
    indices = [
        Index(value = ["id"], unique = true),
        Index("lemma"),
        Index("isFavorite"),
        Index("isDifficult"),
        Index("pos"),
        Index("levelTemple"),
        Index("frequencyRank"),
        Index("tierLevel")
    ]
)
data class VocabolarioItemEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "rowid")
    val rowid: Int = 0,
    val id: String,
    val lemma: String,
    val translationPt: String,
    val pos: String, // "sostantivo", "verbo", "aggettivo", "avverbio", "preposizione", "congiunzione"
    val genderPlural: String, // e.g. "m. (pl. -i)", "f. (pl. -e)", "v. irreg."
    val ipa: String, // Phonetic transcription e.g. "/ˈtɛm.po/"
    val levelTemple: String, // "Templo 1 (A1)", "Templo 2 (A2)", "Templo 3 (B1)", "Templo 4 (B2)", "Templo 5 (C1)"
    val exampleSentenceIt: String,
    val exampleSentencePt: String,
    val isFavorite: Boolean = false,
    val isDifficult: Boolean = false,
    val tierLevel: String = "NOVIZIO", // "NOVIZIO", "APPRENDISTA", "VIAGGIATORE", "ERUDITO", "FILOSOFO"
    val frequencyRank: Int = 1,
    val masteryCount: Int = 0 // Repetition count or rating
)

/**
 * VocabolarioFtsEntity
 * Full-Text Search (FTS4) virtual table indexing lemma, translationPt, ipa, and example sentences
 * for lightning-fast sub-millisecond search across large datasets (5.000+ records).
 */
@Entity(tableName = "vocabolario_fts")
@Fts4(contentEntity = VocabolarioItemEntity::class)
data class VocabolarioFtsEntity(
    @PrimaryKey
    @ColumnInfo(name = "rowid")
    val rowid: Int,
    val lemma: String,
    val translationPt: String,
    val ipa: String,
    val exampleSentenceIt: String,
    val exampleSentencePt: String
)

/**
 * VocabolarioStatsDto
 * Summary DTO used to compute vocabulary mastery and calculate VocabolarioTier.
 */
data class VocabolarioStatsDto(
    val totalCount: Int,
    val favoritesCount: Int,
    val difficultCount: Int,
    val masteredCount: Int
)

/**
 * VocabolarioDao
 * High-performance Data Access Object with FTS4 full-text search, multifaceted filters,
 * reactive Flow streams, pagination/limit, and user vocabulary tier computation.
 */
@Dao
interface VocabolarioDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<VocabolarioItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: VocabolarioItemEntity)

    @Update
    suspend fun update(item: VocabolarioItemEntity)

    @Query("SELECT * FROM vocabolario_items ORDER BY frequencyRank ASC")
    fun getAllFlow(): Flow<List<VocabolarioItemEntity>>

    @Query("SELECT * FROM vocabolario_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): VocabolarioItemEntity?

    @Query("SELECT * FROM vocabolario_items WHERE lemma = :lemma COLLATE NOCASE LIMIT 1")
    suspend fun getByLemma(lemma: String): VocabolarioItemEntity?

    @Query(
        """
        SELECT * FROM vocabolario_items 
        WHERE (:posFilter IS NULL OR :posFilter = 'Todos' OR pos = :posFilter COLLATE NOCASE)
          AND (:templeFilter IS NULL OR :templeFilter = 'Todos' OR levelTemple LIKE :templeFilter || '%')
          AND (:onlyFavorites = 0 OR isFavorite = 1)
          AND (:onlyDifficult = 0 OR isDifficult = 1)
        ORDER BY frequencyRank ASC
        LIMIT :limit OFFSET :offset
        """
    )
    fun getFilteredFlow(
        posFilter: String?,
        templeFilter: String?,
        onlyFavorites: Boolean,
        onlyDifficult: Boolean,
        limit: Int = 200,
        offset: Int = 0
    ): Flow<List<VocabolarioItemEntity>>

    /**
     * Fast full-text search query leveraging FTS4 virtual table joined to vocabolario_items.
     */
    @Query(
        """
        SELECT v.* FROM vocabolario_items v
        JOIN vocabolario_fts fts ON v.rowid = fts.rowid
        WHERE vocabolario_fts MATCH :searchQuery
          AND (:posFilter IS NULL OR :posFilter = 'Todos' OR v.pos = :posFilter COLLATE NOCASE)
          AND (:templeFilter IS NULL OR :templeFilter = 'Todos' OR v.levelTemple LIKE :templeFilter || '%')
          AND (:onlyFavorites = 0 OR v.isFavorite = 1)
          AND (:onlyDifficult = 0 OR v.isDifficult = 1)
        ORDER BY v.frequencyRank ASC
        LIMIT :limit
        """
    )
    fun searchFts(
        searchQuery: String,
        posFilter: String?,
        templeFilter: String?,
        onlyFavorites: Boolean,
        onlyDifficult: Boolean,
        limit: Int = 100
    ): Flow<List<VocabolarioItemEntity>>

    /**
     * Fallback LIKE search for simple partial matches (Italian or Portuguese).
     */
    @Query(
        """
        SELECT * FROM vocabolario_items
        WHERE (lemma LIKE '%' || :query || '%' OR translationPt LIKE '%' || :query || '%')
          AND (:posFilter IS NULL OR :posFilter = 'Todos' OR pos = :posFilter COLLATE NOCASE)
          AND (:templeFilter IS NULL OR :templeFilter = 'Todos' OR levelTemple LIKE :templeFilter || '%')
          AND (:onlyFavorites = 0 OR isFavorite = 1)
          AND (:onlyDifficult = 0 OR isDifficult = 1)
        ORDER BY frequencyRank ASC
        LIMIT :limit
        """
    )
    fun searchLike(
        query: String,
        posFilter: String?,
        templeFilter: String?,
        onlyFavorites: Boolean,
        onlyDifficult: Boolean,
        limit: Int = 100
    ): Flow<List<VocabolarioItemEntity>>

    @Query("UPDATE vocabolario_items SET isFavorite = NOT isFavorite WHERE id = :id")
    suspend fun toggleFavorite(id: String)

    @Query("UPDATE vocabolario_items SET isDifficult = NOT isDifficult WHERE id = :id")
    suspend fun toggleDifficult(id: String)

    @Query("UPDATE vocabolario_items SET isFavorite = :isFav WHERE id = :id")
    suspend fun setFavorite(id: String, isFav: Boolean)

    @Query("UPDATE vocabolario_items SET isDifficult = :isDiff WHERE id = :id")
    suspend fun setDifficult(id: String, isDiff: Boolean)

    @Query("UPDATE vocabolario_items SET masteryCount = masteryCount + 1 WHERE id = :id")
    suspend fun incrementMastery(id: String)

    @Query("SELECT COUNT(*) FROM vocabolario_items")
    suspend fun countTotal(): Int

    @Query("SELECT COUNT(*) FROM vocabolario_items WHERE isFavorite = 1")
    fun countFavoritesFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM vocabolario_items WHERE isDifficult = 1")
    fun countDifficultFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM vocabolario_items WHERE masteryCount >= 3")
    fun countMasteredFlow(): Flow<Int>

    /**
     * Aggregates stats to calculate user vocabulary tier.
     */
    @Query(
        """
        SELECT 
            COUNT(*) AS totalCount,
            CAST(TOTAL(CASE WHEN isFavorite = 1 THEN 1 ELSE 0 END) AS INTEGER) AS favoritesCount,
            CAST(TOTAL(CASE WHEN isDifficult = 1 THEN 1 ELSE 0 END) AS INTEGER) AS difficultCount,
            CAST(TOTAL(CASE WHEN masteryCount >= 3 THEN 1 ELSE 0 END) AS INTEGER) AS masteredCount
        FROM vocabolario_items
        """
    )
    fun getStatsFlow(): Flow<VocabolarioStatsDto>

    @Query(
        """
        SELECT 
            COUNT(*) AS totalCount,
            CAST(TOTAL(CASE WHEN isFavorite = 1 THEN 1 ELSE 0 END) AS INTEGER) AS favoritesCount,
            CAST(TOTAL(CASE WHEN isDifficult = 1 THEN 1 ELSE 0 END) AS INTEGER) AS difficultCount,
            CAST(TOTAL(CASE WHEN masteryCount >= 3 THEN 1 ELSE 0 END) AS INTEGER) AS masteredCount
        FROM vocabolario_items
        """
    )
    suspend fun getStats(): VocabolarioStatsDto
}

/**
 * Extension on VocabolarioStatsDto to compute VocabolarioTier.
 */
fun VocabolarioStatsDto.calculateTier(): VocabolarioTier {
    return VocabolarioTier.fromCount(masteredCount)
}
