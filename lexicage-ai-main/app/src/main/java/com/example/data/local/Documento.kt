package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "documentos")
data class Documento(
    @PrimaryKey val id: String,
    val nome: String,
    val totalPalavras: Int,
    val criadoEm: Long = System.currentTimeMillis(),
    val tipoOrigem: String = "TEXT",
    val textoOriginal: String? = null,
    val idiomaDetectado: String,
    val idiomaConfianca: Float = 0f,
    val resumoEstrutural: String = "",
    val contentHash: String = "",
    val totalChunks: Int = 0
)
