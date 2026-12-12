package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

// Alias for standard nomenclature
typealias Lemma = Lema

/**
 * Flashcard Entity
 * Associated with a Lemma, supporting front/back 3+2 flashcards with spring physics,
 * cloze sentence testing, and spaced repetition tracking.
 */
@Entity(
    tableName = "flashcards",
    foreignKeys = [
        ForeignKey(
            entity = Lema::class,
            parentColumns = ["id"],
            childColumns = ["lemmaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("lemmaId"),
        Index("dueTimestamp")
    ]
)
data class Flashcard(
    @PrimaryKey val id: String,
    val lemmaId: String,
    val frontText: String,
    val backText: String,
    val exampleSentence: String,
    val clozeSentence: String,
    val stage: Int = 0, // 0..5 (3+2 Spaced Repetition)
    val repsCount: Int = 0,
    val lapsesCount: Int = 0,
    val lastReviewedAt: Long = 0L,
    val dueTimestamp: Long = System.currentTimeMillis()
)

/**
 * Tag Entity
 * Allows categorizing lemmas (e.g., #pareto8020, #substantivo, #literatura, #novas, #revisoes)
 */
@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class Tag(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String = "#8C4A2F"
)

/**
 * Many-to-Many cross reference between Lemma and Tag
 */
@Entity(
    tableName = "lemma_tag_cross_ref",
    primaryKeys = ["lemmaId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = Lema::class,
            parentColumns = ["id"],
            childColumns = ["lemmaId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Tag::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("lemmaId"),
        Index("tagId")
    ]
)
data class LemmaTagCrossRef(
    val lemmaId: String,
    val tagId: String
)

/**
 * DailyRetentionSnapshot Entity
 * Persists historical daily retention snapshots for the Lexical Cage progression chart (D-6 .. Hoje).
 */
@Entity(
    tableName = "daily_retention_snapshots",
    indices = [Index(value = ["snapshotKey"], unique = true), Index("dayEpoch"), Index("languageCode")]
)
data class DailyRetentionSnapshot(
    @PrimaryKey val snapshotKey: String, // e.g. "en-US_20261110" or "en-US_0"
    val languageCode: String,
    val dayLabel: String, // "D-6", "D-5" .. "Hoje"
    val dayEpoch: Long,
    val newCount: Int,
    val reviewingCount: Int,
    val consolidatedCount: Int,
    val masteredCount: Int,
    val coveragePercent: Double
)

@Dao
interface FlashcardDao {
    @Query("SELECT * FROM flashcards WHERE lemmaId = :lemmaId LIMIT 1")
    suspend fun getByLemmaId(lemmaId: String): Flashcard?

    @Query("SELECT * FROM flashcards WHERE dueTimestamp <= :now ORDER BY dueTimestamp ASC")
    fun getDueFlashcards(now: Long = System.currentTimeMillis()): Flow<List<Flashcard>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(flashcard: Flashcard)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(flashcards: List<Flashcard>)

    @Query("UPDATE flashcards SET stage = :newStage, lastReviewedAt = :now, dueTimestamp = :nextDue WHERE id = :cardId")
    suspend fun updateStage(cardId: String, newStage: Int, now: Long, nextDue: Long)

    @Query("DELETE FROM flashcards WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun getAllTags(): Flow<List<Tag>>

    @Query("SELECT name FROM tags ORDER BY name ASC")
    fun getAllTagNames(): Flow<List<String>>

    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): Tag?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: Tag): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLemmaTagCrossRef(ref: LemmaTagCrossRef)

    @Transaction
    @Query("""
        SELECT t.* FROM tags t
        INNER JOIN lemma_tag_cross_ref r ON t.id = r.tagId
        WHERE r.lemmaId = :lemmaId
    """)
    suspend fun getTagsForLemma(lemmaId: String): List<Tag>
}

@Dao
interface DailyProgressDao {
    @Query("SELECT * FROM daily_retention_snapshots WHERE languageCode = :languageCode ORDER BY dayEpoch ASC")
    fun getSnapshotsForLanguage(languageCode: String): Flow<List<DailyRetentionSnapshot>>

    @Query("SELECT * FROM daily_retention_snapshots WHERE languageCode = :languageCode ORDER BY dayEpoch DESC LIMIT 7")
    suspend fun getLast7Days(languageCode: String): List<DailyRetentionSnapshot>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: DailyRetentionSnapshot)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(snapshots: List<DailyRetentionSnapshot>)

    @Query("DELETE FROM daily_retention_snapshots")
    suspend fun deleteAll()
}

/**
 * Histórico granular de revisões FSRS (Parte C / E50):
 * - C1: Snapshot completo pré-avaliação para Desfazer fiel (estado FSRS + log).
 * - C2/C3/C7: Limites diários, bury siblings no mesmo dia, heatmap, previsão 7d e retenção real.
 */
@Entity(
    tableName = "flashcard_review_logs",
    indices = [
        Index("lemmaId"),
        Index("language"),
        Index("epochDay"),
        Index("reviewedAt")
    ]
)
data class FlashcardReviewLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val lemmaId: String,
    val lemmaText: String,
    val language: String,
    val rating: Int,
    val studyMode: String,
    val reviewedAt: Long,
    val epochDay: Long,
    val wasNew: Boolean = false,
    val prevStability: Double,
    val prevDifficulty: Double,
    val prevDueAt: Long,
    val prevIntervalDays: Int,
    val prevRepetitions: Int,
    val prevLapses: Int,
    val prevRetentionState: Int,
    val prevClarityTier: Int,
    val prevLastReviewAt: Long,
    val newStability: Double,
    val newDueAt: Long
)

@Dao
interface FlashcardReviewLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: FlashcardReviewLog): Long

    @Query("DELETE FROM flashcard_review_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM flashcard_review_logs WHERE LOWER(language) = LOWER(:language) ORDER BY reviewedAt DESC")
    fun getAllForLanguageFlow(language: String): Flow<List<FlashcardReviewLog>>

    @Query("SELECT * FROM flashcard_review_logs WHERE LOWER(language) = LOWER(:language) ORDER BY reviewedAt DESC")
    suspend fun getAllForLanguage(language: String): List<FlashcardReviewLog>

    @Query("SELECT * FROM flashcard_review_logs WHERE LOWER(language) = LOWER(:language) AND epochDay >= :sinceEpochDay ORDER BY reviewedAt ASC")
    suspend fun getForLanguageSinceEpochDay(language: String, sinceEpochDay: Long): List<FlashcardReviewLog>

    @Query("SELECT DISTINCT LOWER(lemmaText) FROM flashcard_review_logs WHERE LOWER(language) = LOWER(:language) AND epochDay = :epochDay")
    suspend fun getReviewedLemmasOnDay(language: String, epochDay: Long): List<String>

    @Query("SELECT COUNT(*) FROM flashcard_review_logs WHERE LOWER(language) = LOWER(:language) AND epochDay = :epochDay AND wasNew = 1")
    suspend fun countNewReviewedOnDay(language: String, epochDay: Long): Int

    @Query("SELECT COUNT(*) FROM flashcard_review_logs WHERE LOWER(language) = LOWER(:language) AND epochDay = :epochDay")
    suspend fun countReviewsOnDay(language: String, epochDay: Long): Int

    @Query("SELECT * FROM flashcard_review_logs ORDER BY reviewedAt DESC")
    suspend fun getAll(): List<FlashcardReviewLog>

    @Query("DELETE FROM flashcard_review_logs")
    suspend fun deleteAll()
}
