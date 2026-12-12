package com.example.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StoriaDao {
    @Query("SELECT * FROM bilingual_stories ORDER BY isCustomUpload DESC, updatedAtMs DESC")
    fun observeAllStories(): Flow<List<StoriaEntity>>

    @Query("SELECT * FROM bilingual_stories ORDER BY isCustomUpload DESC, updatedAtMs DESC")
    suspend fun getAllStories(): List<StoriaEntity>

    @Query("SELECT * FROM bilingual_stories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): StoriaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: StoriaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<StoriaEntity>)

    @Query(
        "UPDATE bilingual_stories SET exploredParagraphIndicesCsv = :exploredCsv, completed = :completed, updatedAtMs = :updatedAtMs WHERE id = :id"
    )
    suspend fun updateProgress(
        id: String,
        exploredCsv: String,
        completed: Boolean,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM bilingual_stories WHERE id = :id")
    suspend fun deleteById(id: String)
}
