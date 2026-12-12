package com.example.data.cache

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cached_extracted_lemmas",
    indices = [
        Index(value = ["textHash"]),
        Index(value = ["languageCode"]),
        Index(value = ["timestamp"])
    ]
)
data class CachedLemmaExtraction(
    @PrimaryKey
    val textHash: String,
    val textSnippet: String,
    val languageCode: String,
    val lemasJson: String,
    val lemmaCount: Int,
    val timestamp: Long = System.currentTimeMillis(),
    val hitCount: Int = 1
)
