package com.example.data.cache

import android.content.Context
import android.util.Log
import com.example.data.LexiCoreBridge
import com.example.data.LexiPluginEvent
import com.example.data.local.Documento
import com.example.data.local.Lema
import com.example.data.local.LexiCageDatabase
import com.example.model.ParagrafoStoria
import com.example.model.ParolaGlossario
import com.example.model.StoriaClassicsCatalog
import com.example.model.StoriaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Locale

data class StoriaRecord(
    val story: StoriaItem,
    val completed: Boolean,
    val exploredIndices: Set<Int>,
    val updatedAtMs: Long
)

class StoriaRepository(private val context: Context) {

    private val appContext = context.applicationContext
    private val cacheDb = LemmaCacheDatabase.getInstance(appContext)
    private val storiaDao = cacheDb.storiaDao()
    private val lexiDb = LexiCageDatabase.getInstance(appContext)
    private val xpPrefs = appContext.getSharedPreferences(PREFS_XP, Context.MODE_PRIVATE)

    suspend fun ensureClassicsSeeded() = withContext(Dispatchers.IO) {
        val existing = storiaDao.getAllStories().associateBy { it.id }
        val toInsert = StoriaClassicsCatalog.PRELOADED_STORIES.mapNotNull { classic ->
            if (existing.containsKey(classic.id)) null
            else StoriaEntity.fromStoriaItem(
                item = classic,
                completed = false,
                exploredIndices = emptySet(),
                updatedAtMs = 1L
            )
        }
        if (toInsert.isNotEmpty()) {
            storiaDao.upsertAll(toInsert)
        }
    }

    fun observeStories(): Flow<List<StoriaRecord>> {
        return storiaDao.observeAllStories().map { entities ->
            entities.map { entity ->
                StoriaRecord(
                    story = entity.toStoriaItem(),
                    completed = entity.completed,
                    exploredIndices = entity.exploredIndices(),
                    updatedAtMs = entity.updatedAtMs
                )
            }
        }
    }

    suspend fun saveCustomStory(story: StoriaItem) = withContext(Dispatchers.IO) {
        storiaDao.upsert(
            StoriaEntity.fromStoriaItem(
                item = story,
                completed = false,
                exploredIndices = emptySet(),
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun markParagraphExplored(
        storyId: String,
        paragraphNumber: Int,
        totalParagraphs: Int
    ): Set<Int> = withContext(Dispatchers.IO) {
        val current = storiaDao.getById(storyId) ?: return@withContext setOf(paragraphNumber)
        val nextExplored = (current.exploredIndices() + paragraphNumber).sorted().toSet()
        storiaDao.updateProgress(
            id = storyId,
            exploredCsv = nextExplored.joinToString(","),
            completed = current.completed,
            updatedAtMs = current.updatedAtMs
        )
        nextExplored
    }

    suspend fun completeStudySession(
        story: StoriaItem,
        bridge: LexiCoreBridge
    ): Int = withContext(Dispatchers.IO) {
        val current = storiaDao.getById(story.id)
        val alreadyCompleted = current?.completed == true
        val allIndices = story.paragrafos.map { it.numero }.toSet()
        storiaDao.updateProgress(
            id = story.id,
            exploredCsv = allIndices.sorted().joinToString(","),
            completed = true,
            updatedAtMs = System.currentTimeMillis()
        )
        val totalXp = if (!alreadyCompleted) {
            val updated = getTotalStudioXp() + story.xpRecompensa
            xpPrefs.edit().putInt(KEY_TOTAL_XP, updated).apply()
            updated
        } else {
            getTotalStudioXp()
        }

        val learnedLemmas = story.paragrafos
            .flatMap { it.paroleGlossario }
            .map { it.lemma }
            .distinct()

        if (learnedLemmas.isNotEmpty()) {
            bridge.publishEvent(
                LexiPluginEvent.OnLemmaExtracted(
                    sourceTitle = "Estúdio: ${story.titulo} (+${story.xpRecompensa} XP)",
                    count = learnedLemmas.size,
                    words = learnedLemmas
                )
            )
        }
        totalXp
    }

    suspend fun deleteCustomStory(storyId: String) = withContext(Dispatchers.IO) {
        val entity = storiaDao.getById(storyId)
        if (entity != null && entity.isCustomUpload) {
            storiaDao.deleteById(storyId)
        }
    }

    suspend fun saveGlossaryWordToLexicalCage(
        story: StoriaItem,
        paragraph: ParagrafoStoria,
        glossaryWord: ParolaGlossario,
        bridge: LexiCoreBridge
    ): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val docId = "doc_storie_${story.id}"
            val docDao = lexiDb.documentoDao()
            val resolvedLang = com.example.core.language.LanguageCatalog.normalizeToBcp47(bridge.activeTargetLanguage)
                ?: com.example.core.language.StudyLanguageSettings.getInstance(context).getTargetLanguage()
                ?: return@withContext false
            if (docDao.getDocumentoById(docId) == null) {
                docDao.insertDocumento(
                    Documento(
                        id = docId,
                        nome = story.titulo,
                        totalPalavras = story.paragrafos.sumOf {
                            it.testoIt.split(Regex("\\s+")).size
                        },
                        criadoEm = System.currentTimeMillis(),
                        idiomaDetectado = resolvedLang
                    )
                )
            }

            val cleanLemma = glossaryWord.lemma.trim().lowercase(Locale.ROOT)
                .ifBlank { glossaryWord.parola.trim().lowercase(Locale.ROOT) }
            val lemmaId = "${docId}_$cleanLemma"
            val cloze = Regex(Regex.escape(glossaryWord.parola), RegexOption.IGNORE_CASE)
                .replaceFirst(paragraph.testoIt, "_____")
            val zipf = com.example.data.TextAnalyzer.estimateGlobalUtility(cleanLemma, resolvedLang)
            val resolvedTier = if (zipf >= 50) "ESSENTIAL" else "NICHE"
            val lemaEntity = Lema(
                id = lemmaId,
                documentoId = docId,
                lema = cleanLemma,
                classeGramatical = glossaryWord.classeGramatical.ifBlank { "Lema" },
                traducao = "${glossaryWord.traduzionePt} (${glossaryWord.ipa})",
                textShare = 0.05,
                globalUtility = zipf,
                priorityScore = zipf.toDouble(),
                tier = resolvedTier,
                retentionState = 0, // Estágio 0 (Novo) para o ciclo 3+2
                fraseExemplo = paragraph.testoIt,
                fraseLacuna = cloze,
                language = resolvedLang
            )
            lexiDb.lemaDao().insertLema(lemaEntity)
            bridge.publishEvent(
                LexiPluginEvent.OnLemmaExtracted(
                    sourceTitle = story.titulo,
                    count = 1,
                    words = listOf(cleanLemma)
                )
            )
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to insert glossary word into Room", e)
            // Fallback via bridge extraction callback
            try {
                bridge.onExtractLemmas(story.titulo, listOf(glossaryWord.lemma))
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun getTotalStudioXp(): Int = xpPrefs.getInt(KEY_TOTAL_XP, 0)

    companion object {
        private const val TAG = "StoriaRepository"
        private const val PREFS_XP = "lexicage_storie_xp_prefs"
        private const val KEY_TOTAL_XP = "storie_total_xp_v1"
    }
}
