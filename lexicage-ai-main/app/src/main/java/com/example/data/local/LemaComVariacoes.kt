package com.example.data.local

import androidx.room.Embedded
import androidx.room.Relation
import com.example.model.LemmaItem
import com.example.model.Tier
import com.example.model.VariationItem

data class LemaComVariacoes(
    @Embedded val lema: Lema,
    @Relation(
        parentColumn = "id",
        entityColumn = "lemaId"
    )
    val variacoes: List<Variacao>
) {
    fun toDomainModel(): LemmaItem {
        val clampedRetention = lema.retentionState.coerceIn(0, 3)
        return LemmaItem(
            id = lema.id,
            lemma = lema.lema,
            pos = lema.classeGramatical,
            translation = lema.traducao,
            textShare = lema.textShare,
            globalUtility = lema.globalUtility,
            priorityScore = lema.priorityScore,
            tier = if (lema.tier == "ESSENTIAL") Tier.ESSENTIAL else Tier.NICHE,
            retentionState = clampedRetention,
            variations = variacoes.map { VariationItem(it.forma, it.contagem) },
            exampleSentence = lema.fraseExemplo,
            clozeSentence = lema.fraseLacuna,
            isFavorite = lema.isFavorite,
            isDifficult = lema.isDifficult,
            dueAt = lema.dueAt,
            intervalDays = lema.intervalDays.coerceAtLeast(0),
            repetitions = lema.repetitions.coerceAtLeast(0),
            stability = lema.stability.coerceAtLeast(0.0),
            difficulty = lema.difficulty.coerceIn(1.0, 10.0),
            lastReviewAt = lema.lastReviewAt.coerceAtLeast(0L),
            lapses = lema.lapses.coerceAtLeast(0),
            language = lema.language,
            clarityTier = LemmaItem.computeClarityTier(clampedRetention),
            cefrRoom = lema.cefrRoom.ifBlank { LemmaItem.computeCefrRoom(lema.globalUtility) },
            practiceUses = lema.practiceUses.coerceIn(0, 12),
            lastPracticedAt = lema.lastPracticedAt.coerceAtLeast(0L),
            isSuspended = lema.isSuspended,
            buriedUntilEpochDay = lema.buriedUntilEpochDay,
            isIgnored = lema.isIgnored,
            documentoId = lema.documentoId,
            mnemonicText = lema.mnemonicText,
            sourceOrigin = lema.sourceOrigin
        )
    }
}
