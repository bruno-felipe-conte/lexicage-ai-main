package com.example.data

import com.example.data.local.Documento
import com.example.data.local.Lema
import com.example.data.local.LemaComVariacoes
import com.example.data.local.LexiCageDatabase
import com.example.data.local.Variacao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.Locale
import java.util.UUID

data class RetentionStats(
    val novasCount: Int,
    val emRevisaoCount: Int,
    val consolidadasCount: Int,
    val dominadasCount: Int,
    val totalCount: Int,
    val stageBreakdown: Map<RetentionPhase, Int> = emptyMap()
)

enum class RetentionPhase(val stage: Int, val label: String, val shortLabel: String) {
    NOVA(0, "Nova", "Nova"),
    REVISAO_1(1, "Revisão 1", "Rev 1"),
    REVISAO_2(2, "Revisão 2", "Rev 2"),
    REVISAO_3(3, "Revisão 3", "Rev 3"),
    CONSOLIDACAO_1(4, "Consolidação 1", "Cons 1"),
    CONSOLIDACAO_2(5, "Consolidação 2 (Dominada)", "Cons 2");

    companion object {
        fun fromStage(stage: Int): RetentionPhase {
            return entries.firstOrNull { it.stage == stage } ?: if (stage >= 5) CONSOLIDACAO_2 else NOVA
        }
    }
}

/**
 * SpacedRepetitionEngine
 * Manages the 3+2 spaced repetition retention lifecycle:
 * - 3 Initial Review cycles (Stages 1, 2, 3)
 * - 2 Consolidation phases (Stages 4 and 5)
 * Seamlessly integrated with the Room Database (LexiCageDatabase) for offline persistence.
 */
class SpacedRepetitionEngine(private val db: LexiCageDatabase) {

    private val lemaDao = db.lemaDao()
    private val docDao = db.documentoDao()
    private val varDao = db.variacaoDao()

    /**
     * Advances a lemma forward in the unified 0..3 retention cycle upon successful recall.
     * Transitions: 0 (Nova) -> 1 (Em Revisão) -> 2 (Consolidada) -> 3 (Dominada)
     */
    suspend fun advanceRetention(lemmaId: String): Int {
        val item = lemaDao.getLemaComVariacoesById(lemmaId) ?: return -1
        val current = item.lema.retentionState
        val nextState = (current + 1).coerceAtMost(3)
        lemaDao.updateRetentionState(lemmaId, nextState)
        return nextState
    }

    /**
     * Handles recall failure (user forgot the word), returning it to Learning (1) for immediate reinforcement.
     */
    suspend fun failRetention(lemmaId: String): Int {
        val resetState = 1
        lemaDao.updateSrsReview(
            id = lemmaId,
            novoEstado = resetState,
            dueAt = System.currentTimeMillis(),
            intervalDays = 1,
            repetitions = 0,
            clarityTier = com.example.model.LemmaItem.computeClarityTier(resetState)
        )
        return resetState
    }

    /**
     * Directly marks a lemma as consolidated (state 2).
     */
    suspend fun markConsolidated(lemmaId: String) {
        lemaDao.updateRetentionState(lemmaId, 2)
    }

    /**
     * Directly marks a lemma as fully mastered (state 3).
     */
    suspend fun markMastered(lemmaId: String) {
        lemaDao.updateRetentionState(lemmaId, 3)
    }

    /**
     * Restores a lemma to new state.
     */
    suspend fun restoreToNew(lemmaId: String) {
        lemaDao.updateRetentionState(lemmaId, 0)
    }

    /**
     * Retrieves the daily 5-slots goal (3+2 daily mix: up to 2 due review words + up to 3 new priority words).
     */
    suspend fun getDailyTargetSlots(totalGoal: Int = 5, now: Long = System.currentTimeMillis()): List<LemaComVariacoes> {
        val all = lemaDao.getAllLemasComVariacoes().first()
        val reviews = all.filter { it.lema.retentionState in 1..2 && it.lema.dueAt <= now }
            .sortedBy { it.lema.dueAt }
            .take(2)
        val neededNew = (totalGoal - reviews.size).coerceAtLeast(0)
        val news = all.filter { it.lema.retentionState == 0 }
            .sortedByDescending { it.lema.priorityScore }
            .take(neededNew)
        return reviews + news
    }

    /**
     * Observes all lemas with their variations from Room Database for offline-first reactivity.
     */
    fun getAllLemasFlow(): Flow<List<LemaComVariacoes>> {
        return lemaDao.getAllLemasComVariacoes()
    }

    fun getAllLemasFlowByLanguage(language: String): Flow<List<LemaComVariacoes>> {
        val resolved = com.example.core.language.LanguageCatalog.normalizeToBcp47(language) ?: language
        return lemaDao.getAllLemasComVariacoesByLanguage(resolved)
    }

    /**
     * Retrieves overall retention distribution stats including exact 3+2 stage breakdown.
     */
    suspend fun getRetentionStats(): RetentionStats {
        val all = lemaDao.getAllLemasComVariacoes().first()
        return computeStatsFromList(all)
    }

    fun computeStatsFromList(all: List<LemaComVariacoes>): RetentionStats {
        var novas = 0
        var revisoes = 0
        var consolidadas = 0
        var dominadas = 0
        val breakdown = mutableMapOf<RetentionPhase, Int>()
        RetentionPhase.entries.forEach { breakdown[it] = 0 }

        for (item in all) {
            val phase = RetentionPhase.fromStage(item.lema.retentionState)
            breakdown[phase] = (breakdown[phase] ?: 0) + 1
            when (item.lema.retentionState) {
                0 -> novas++
                1 -> revisoes++
                2 -> consolidadas++
                else -> dominadas++
            }
        }

        return RetentionStats(
            novasCount = novas,
            emRevisaoCount = revisoes,
            consolidadasCount = consolidadas,
            dominadasCount = dominadas,
            totalCount = all.size,
            stageBreakdown = breakdown
        )
    }

    /**
     * Matches spoken or written user text against the lexical cage in Room Database
     * using exact word boundaries (ADR-0008) and advances the unified 0..3 retention state.
     */
    suspend fun matchAndAdvanceLexicalCage(
        inputText: String,
        targetLanguage: String? = null
    ): List<Lema> {
        if (inputText.isBlank()) return emptyList()
        val resolvedLang = targetLanguage?.let {
            com.example.core.language.LanguageCatalog.normalizeToBcp47(it) ?: it
        }
        val allLemas = if (resolvedLang != null) {
            lemaDao.getAllLemasComVariacoesByLanguage(resolvedLang).first()
        } else {
            lemaDao.getAllLemasComVariacoes().first()
        }
        val matched = mutableListOf<Lema>()

        for (item in allLemas) {
            val variations = item.variacoes.map { com.example.model.VariationItem(it.forma, it.contagem) }
            if (TextAnalyzer.matchesSpokenInput(inputText, item.lema.lema, variations)) {
                val nextStage = (item.lema.retentionState + 1).coerceAtMost(3)
                if (nextStage != item.lema.retentionState) {
                    lemaDao.updateRetentionState(item.lema.id, nextStage)
                }
                matched.add(item.lema.copy(retentionState = nextStage))
            }
        }
        return matched
    }

    /**
     * Ingests and persists extracted lemas from user documents or WritingLab into Room for offline use.
     * Preserves existing retention state if the lemma was already registered under the same document.
     */
    suspend fun registerExtractedLemmas(
        documentoId: String,
        documentName: String,
        words: List<String>,
        targetLanguage: String? = null
    ): List<Lema> {
        val resolvedLang = com.example.core.language.LanguageCatalog.normalizeToBcp47(targetLanguage)
            ?: return emptyList()
        val cleanWords = words.map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.length >= 2 }
        if (cleanWords.isEmpty()) return emptyList()

        val doc = Documento(documentoId, documentName, cleanWords.size, idiomaDetectado = resolvedLang)
        docDao.insertDocumento(doc)

        val existingInDoc = lemaDao.getAllLemasComVariacoes().first()
            .filter { it.lema.documentoId == documentoId }
            .associateBy { it.lema.lema.lowercase(Locale.ROOT) }

        val frequencyMap = cleanWords.groupingBy { it }.eachCount()
        val totalWords = cleanWords.size.toDouble().coerceAtLeast(1.0)

        val lemaEntities = mutableListOf<Lema>()
        val varEntities = mutableListOf<Variacao>()

        for ((word, count) in frequencyMap) {
            val textShare = (count / totalWords) * 100.0
            val priorityScore = textShare * 10.0 + (if (count > 2) 20.0 else 5.0)
            val existing = existingInDoc[word]
            val lemmaId = existing?.lema?.id ?: "lem_${documentoId}_${word.hashCode().toUInt().toString(16)}"
            val preservedRetention = existing?.lema?.retentionState ?: 0

            val lema = Lema(
                id = lemmaId,
                documentoId = documentoId,
                lema = word,
                classeGramatical = existing?.lema?.classeGramatical ?: "Lema",
                traducao = existing?.lema?.traducao ?: word,
                textShare = (textShare * 10.0).toInt() / 10.0,
                globalUtility = existing?.lema?.globalUtility ?: 80,
                priorityScore = priorityScore,
                tier = if (textShare >= 1.5) "ESSENTIAL" else "NICHE",
                retentionState = preservedRetention,
                fraseExemplo = existing?.lema?.fraseExemplo ?: "Praticar o termo '$word'.",
                fraseLacuna = existing?.lema?.fraseLacuna ?: "Praticar o termo '[...]'.",
                language = existing?.lema?.language ?: resolvedLang
            )
            lemaEntities.add(lema)

            val varId = existing?.variacoes?.firstOrNull()?.id ?: "var_${lemmaId}_1"
            val variacao = Variacao(
                id = varId,
                lemaId = lemmaId,
                forma = word,
                contagem = count
            )
            varEntities.add(variacao)
        }

        lemaDao.insertLemas(lemaEntities)
        varDao.insertVariacoes(varEntities)
        return lemaEntities
    }
}
