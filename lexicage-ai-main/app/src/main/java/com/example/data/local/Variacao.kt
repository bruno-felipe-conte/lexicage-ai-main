package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "variacoes",
    foreignKeys = [
        ForeignKey(
            entity = Lema::class,
            parentColumns = ["id"],
            childColumns = ["lemaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("lemaId"),
        Index("forma")
    ]
)
data class Variacao(
    @PrimaryKey val id: String,
    val lemaId: String,
    val forma: String,
    val contagem: Int
)
