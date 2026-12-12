package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "lemas",
    foreignKeys = [
        ForeignKey(
            entity = Documento::class,
            parentColumns = ["id"],
            childColumns = ["documentoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("documentoId"),
        Index("retentionState"),
        Index("priorityScore"),
        Index("dueAt"),
        Index("cefrRoom"),
        Index(value = ["language", "lema"])
    ]
)
data class Lema(
    @PrimaryKey val id: String,
    val documentoId: String,
    val lema: String,
    val classeGramatical: String,
    val traducao: String,
    val textShare: Double,
    val globalUtility: Int,
    val priorityScore: Double,
    val tier: String, // "ESSENTIAL" or "NICHE"
    val retentionState: Int = 0, // 0 = Nova, 1 = Em Revisão, 2 = Consolidada, 3 = Dominada
    val fraseExemplo: String,
    val fraseLacuna: String,
    val dueAt: Long = System.currentTimeMillis() + 12L * 3600_000L,
    val intervalDays: Int = 1,
    val repetitions: Int = 0,
    val clarityTier: Int = com.example.model.LemmaItem.computeClarityTier(retentionState),
    val cefrRoom: String = com.example.model.LemmaItem.computeCefrRoom(globalUtility),
    val language: String,
    val stability: Double = 0.0,
    val difficulty: Double = 5.0,
    val lastReviewAt: Long = 0L,
    val lapses: Int = 0,
    val isFavorite: Boolean = false,
    val isDifficult: Boolean = false,
    val practiceUses: Int = 0,
    val lastPracticedAt: Long = 0L,
    val isSuspended: Boolean = false,
    val buriedUntilEpochDay: Long = 0L,
    val isIgnored: Boolean = false,
    val mnemonicText: String = "",
    val sourceOrigin: String = "DOCUMENT"
)
