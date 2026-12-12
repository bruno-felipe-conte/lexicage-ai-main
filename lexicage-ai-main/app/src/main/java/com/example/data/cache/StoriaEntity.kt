package com.example.data.cache

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.StoriaItem
import com.example.model.StoriaJsonCodec

@Entity(tableName = "bilingual_stories")
data class StoriaEntity(
    @PrimaryKey val id: String,
    val titulo: String,
    val tituloPt: String,
    val autore: String,
    val epoca: String,
    val livello: String,
    val icone: String,
    val isCustomUpload: Boolean,
    val xpRecompensa: Int,
    val paragrafosJson: String,
    val completed: Boolean = false,
    val exploredParagraphIndicesCsv: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun toStoriaItem(): StoriaItem {
        return StoriaItem(
            id = id,
            titulo = titulo,
            tituloPt = tituloPt,
            autore = autore,
            epoca = epoca,
            livello = livello,
            icone = icone,
            isCustomUpload = isCustomUpload,
            xpRecompensa = xpRecompensa,
            paragrafos = StoriaJsonCodec.paragraphsFromJson(paragrafosJson)
        )
    }

    fun exploredIndices(): Set<Int> {
        if (exploredParagraphIndicesCsv.isBlank()) return emptySet()
        return exploredParagraphIndicesCsv
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
    }

    companion object {
        fun fromStoriaItem(
            item: StoriaItem,
            completed: Boolean = false,
            exploredIndices: Set<Int> = emptySet(),
            updatedAtMs: Long = System.currentTimeMillis()
        ): StoriaEntity {
            return StoriaEntity(
                id = item.id,
                titulo = item.titulo,
                tituloPt = item.tituloPt,
                autore = item.autore,
                epoca = item.epoca,
                livello = item.livello,
                icone = item.icone,
                isCustomUpload = item.isCustomUpload,
                xpRecompensa = item.xpRecompensa,
                paragrafosJson = StoriaJsonCodec.paragraphsToJson(item.paragrafos),
                completed = completed,
                exploredParagraphIndicesCsv = exploredIndices.sorted().joinToString(","),
                updatedAtMs = updatedAtMs
            )
        }
    }
}
