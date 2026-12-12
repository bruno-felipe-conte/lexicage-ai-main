package com.example.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CachedLemmaDao {
    @Query("SELECT * FROM cached_extracted_lemmas WHERE textHash = :textHash LIMIT 1")
    suspend fun getCachedExtraction(textHash: String): CachedLemmaExtraction?

    @Query("SELECT * FROM cached_extracted_lemmas WHERE textHash = :textHash LIMIT 1")
    fun observeCachedExtraction(textHash: String): Flow<CachedLemmaExtraction?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCache(cache: CachedLemmaExtraction)

    @Query("UPDATE cached_extracted_lemmas SET hitCount = hitCount + 1, timestamp = :newTimestamp WHERE textHash = :textHash")
    suspend fun incrementHit(textHash: String, newTimestamp: Long = System.currentTimeMillis())

    @Query("SELECT * FROM cached_extracted_lemmas ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentExtractions(limit: Int = 20): Flow<List<CachedLemmaExtraction>>

    @Query("SELECT COUNT(*) FROM cached_extracted_lemmas")
    fun getCacheCount(): Flow<Int>

    @Query("DELETE FROM cached_extracted_lemmas WHERE textHash = :textHash")
    suspend fun deleteByHash(textHash: String)

    @Query("DELETE FROM cached_extracted_lemmas")
    suspend fun clearCache()
}
