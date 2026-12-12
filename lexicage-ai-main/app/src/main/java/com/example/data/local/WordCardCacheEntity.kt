package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * Cache local permanente de Cards de Palavra Enriquecidos e Tabelas de Conjugação (E50 / RF-126).
 * Migration estritamente aditiva v10 -> v11 (ADR 0040).
 */
@Entity(
    tableName = "word_card_cache",
    indices = [
        Index("languageCode"),
        Index("lemmaId")
    ]
)
data class WordCardCacheEntity(
    @PrimaryKey val cacheKey: String,
    val lemmaId: String? = null,
    val word: String,
    val languageCode: String,
    val nativeLanguageCode: String,
    val conceptStudied: String,
    val conceptNative: String,
    val translation: String,
    val meaning: String,
    val pronunciation: String,
    val exampleSentence: String,
    val exampleTranslation: String,
    val isVerb: Boolean,
    val verbInfinitive: String,
    val conjugationGroup: String,
    val currentFormLabel: String,
    val conjugationTableJson: String,
    val source: String,
    val updatedAt: Long,
    val pronunciationPtBr: String = "",
    val articulationTipPtBr: String = ""
)

@Dao
interface WordCardCacheDao {
    @Query("SELECT * FROM word_card_cache")
    suspend fun getAll(): List<WordCardCacheEntity>

    @Query("SELECT * FROM word_card_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getByKey(cacheKey: String): WordCardCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WordCardCacheEntity)

    @Query("DELETE FROM word_card_cache WHERE LOWER(languageCode) = LOWER(:languageCode)")
    suspend fun deleteByLanguage(languageCode: String): Int

    @Query("DELETE FROM word_card_cache")
    suspend fun deleteAll()
}
