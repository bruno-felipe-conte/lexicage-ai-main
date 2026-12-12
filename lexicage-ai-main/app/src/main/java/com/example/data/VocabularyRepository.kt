package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.core.language.LanguageCatalog
import com.example.core.language.StudyLanguageSettings
import com.example.data.document.DocumentTextProcessor
import com.example.data.language.LanguageDetector
import com.example.data.local.Documento
import com.example.data.local.FlashcardReviewLog
import com.example.data.local.Lema
import com.example.data.local.LemaOcorrencia
import com.example.data.local.LexiCageDatabase
import com.example.data.local.Variacao
import com.example.flashcards.FSRS
import com.example.flashcards.FlashcardAdaptiveEngine
import com.example.model.FSRSCard
import com.example.model.FSRSRating
import com.example.model.LemmaItem
import com.example.model.RetentionLevel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Falha de importação causada pelo CONTEÚDO do arquivo (formato binário/não suportado, PDF sem
 * camada de texto, protegido por senha, corrompido ou acima do limite): repetir com os mesmos
 * bytes falharia do mesmo jeito, então quem chama não deve oferecer "tentar de novo".
 * Falhas transitórias (LLM, rede, IO) continuam usando outras exceções.
 */
class UnsupportedDocumentException(message: String) : IllegalArgumentException(message)

data class FsrsReviewReceipt(
    val logId: Long,
    val lemmaId: String,
    val lemmaText: String,
    val rating: FSRSRating,
    val prevStability: Double,
    val prevDifficulty: Double,
    val prevDueAt: Long,
    val prevIntervalDays: Int,
    val prevRepetitions: Int,
    val prevLapses: Int,
    val prevRetentionState: Int,
    val prevClarityTier: Int,
    val prevLastReviewAt: Long
)

class VocabularyRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = LexiCageDatabase.getInstance(appContext)
    private val docDao = db.documentoDao()
    private val chunkDao = db.documentoChunkDao()
    private val lemmaDao = db.lemaDao()
    private val ocorrenciaDao = db.lemaOcorrenciaDao()
    private val variationDao = db.variacaoDao()
    private val reviewLogDao = db.flashcardReviewLogDao()
    private val prefs: SharedPreferences = appContext.getSharedPreferences("lexicage_storage", Context.MODE_PRIVATE)
    private val languageSettings = StudyLanguageSettings.getInstance(appContext)

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e ->
            Log.e(TAG, "Falha assíncrona no VocabularyRepository: ${e.message}", e)
        }
    )

    private val _activeDocumentName = MutableStateFlow(prefs.getString("active_doc_name", "") ?: "")
    val activeDocumentName: StateFlow<String> = _activeDocumentName.asStateFlow()

    private val _lastImportNotice = MutableStateFlow<String?>(null)
    val lastImportNotice: StateFlow<String?> = _lastImportNotice.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val allDocumentos: Flow<List<Documento>> = languageSettings.targetLanguageFlow.flatMapLatest { activeLang ->
        if (activeLang == null) flowOf(emptyList()) else docDao.getAllDocumentosByLanguage(activeLang)
    }

    val allDocumentosAllLanguages: Flow<List<Documento>> = docDao.getAllDocumentos()

    suspend fun inferMostFrequentLanguage(): String? = withContext(Dispatchers.IO) {
        val candidate = lemmaDao.getMostFrequentLanguage()
            ?: docDao.getMostFrequentLanguage()
            ?: db.conversaDao().getMostFrequentLanguage()
        LanguageCatalog.normalizeToBcp47(candidate)
    }

    private val _useLocalServer = MutableStateFlow(prefs.getBoolean("use_local_server", false))
    val useLocalServer: StateFlow<Boolean> = _useLocalServer.asStateFlow()

    // Persistent Sets for Favorites (❤️) and Difficulties (⚠️) — sincronizados com Room + memória atômica
    private val _favoritesSet = MutableStateFlow<Set<String>>(
        prefs.getStringSet("lexicage_favorites", emptySet())?.toSet() ?: emptySet()
    )
    val favoritesSet: StateFlow<Set<String>> = _favoritesSet.asStateFlow()

    private val _difficultSet = MutableStateFlow<Set<String>>(
        prefs.getStringSet("lexicage_difficults", emptySet())?.toSet() ?: emptySet()
    )
    val difficultSet: StateFlow<Set<String>> = _difficultSet.asStateFlow()

    // Observable flow of all lemas with their variations from Room filtered by active targetLanguage (A4 / A8)
    @OptIn(ExperimentalCoroutinesApi::class)
    val lemmasFlow: Flow<List<LemmaItem>> = combine(
        languageSettings.targetLanguageFlow.flatMapLatest { activeLang ->
            if (activeLang == null) flowOf(emptyList()) else lemmaDao.getAllLemasComVariacoesByLanguage(activeLang)
        },
        _favoritesSet,
        _difficultSet
    ) { list, favs, diffs ->
        list.map { comVariacoes ->
            val domain = comVariacoes.toDomainModel()
            domain.copy(
                isFavorite = domain.isFavorite || favs.contains(domain.id) || favs.contains(domain.lemma.lowercase(Locale.ROOT)),
                isDifficult = domain.isDifficult || diffs.contains(domain.id) || diffs.contains(domain.lemma.lowercase(Locale.ROOT))
            )
        }
    }

    val lemmasState: StateFlow<List<LemmaItem>> = lemmasFlow
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val reviewLogsFlow: Flow<List<FlashcardReviewLog>> = languageSettings.targetLanguageFlow.flatMapLatest { activeLang ->
        if (activeLang == null) flowOf(emptyList()) else reviewLogDao.getAllForLanguageFlow(activeLang)
    }

    val reviewLogsState: StateFlow<List<FlashcardReviewLog>> = reviewLogsFlow
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    fun toggleFavorite(lemmaIdOrWord: String) {
        val key = lemmaIdOrWord.trim()
        if (key.isBlank()) return
        var willBeFavorite = false
        _favoritesSet.update { current ->
            val next = current.toMutableSet()
            willBeFavorite = !next.contains(key)
            if (willBeFavorite) next.add(key) else next.remove(key)
            next.toSet()
        }
        prefs.edit().putStringSet("lexicage_favorites", _favoritesSet.value).apply()
        scope.launch { lemmaDao.updateFavorite(key, willBeFavorite) }
        LexiPluginEventBus.emitEvent(LexiPluginEvent.OnFavoriteToggled(key, willBeFavorite))
    }

    fun setFavorite(lemmaIdOrWord: String, isFavorite: Boolean) {
        val key = lemmaIdOrWord.trim()
        if (key.isBlank()) return
        var changed = false
        _favoritesSet.update { current ->
            val next = current.toMutableSet()
            changed = if (isFavorite) next.add(key) else next.remove(key)
            next.toSet()
        }
        if (changed) {
            prefs.edit().putStringSet("lexicage_favorites", _favoritesSet.value).apply()
            scope.launch { lemmaDao.updateFavorite(key, isFavorite) }
            LexiPluginEventBus.emitEvent(LexiPluginEvent.OnFavoriteToggled(key, isFavorite))
        }
    }

    fun setDifficult(lemmaIdOrWord: String, isDifficult: Boolean, source: String = "") {
        val key = lemmaIdOrWord.trim()
        if (key.isBlank()) return
        var changed = false
        _difficultSet.update { current ->
            val next = current.toMutableSet()
            changed = if (isDifficult) next.add(key) else next.remove(key)
            next.toSet()
        }
        if (changed) {
            prefs.edit().putStringSet("lexicage_difficults", _difficultSet.value).apply()
            scope.launch { lemmaDao.updateDifficult(key, isDifficult) }
            LexiPluginEventBus.emitEvent(LexiPluginEvent.OnDifficultyChanged(key, isDifficult, source))
        }
    }

    fun toggleDifficult(lemmaIdOrWord: String) {
        val key = lemmaIdOrWord.trim()
        if (key.isBlank()) return
        var willBeDifficult = false
        _difficultSet.update { current ->
            val next = current.toMutableSet()
            willBeDifficult = !next.contains(key)
            if (willBeDifficult) next.add(key) else next.remove(key)
            next.toSet()
        }
        prefs.edit().putStringSet("lexicage_difficults", _difficultSet.value).apply()
        scope.launch { lemmaDao.updateDifficult(key, willBeDifficult) }
        LexiPluginEventBus.emitEvent(LexiPluginEvent.OnDifficultyChanged(key, willBeDifficult))
    }

    fun loadSampleDocument(targetLanguage: String? = null) {
        scope.launch {
            loadSampleDocumentSuspend(targetLanguage)
        }
    }

    suspend fun loadSampleDocumentSuspend(targetLanguage: String? = null): String? {
        val resolved = LanguageCatalog.normalizeToBcp47(targetLanguage)
            ?: languageSettings.getTargetLanguage()
            ?: return null
        val seed = LanguageCatalog.demoSeedFor(resolved) ?: return null
        seedInitialDocument(resolved, seed)
        _activeDocumentName.value = seed.fileName
        prefs.edit().putString("active_doc_name", seed.fileName).apply()
        return "doc_default_$resolved"
    }

    fun setUseLocalServer(use: Boolean) {
        _useLocalServer.value = use
        prefs.edit().putBoolean("use_local_server", use).apply()
    }

    // Pareto 2-Layer Calculation (Escala unificada 0..3, limitado a 0..100%)
    fun getSolidCoverage(lemmas: List<LemmaItem>): Double {
        val total = lemmas
            .filter {
                it.retentionState >= 2 &&
                    !it.id.startsWith("lem_chat_") &&
                    !it.id.startsWith("lem_doc_writing_lab_")
            }
            .sumOf { it.textShare }
            .coerceIn(0.0, 100.0)
        return (total * 10.0).roundToInt() / 10.0
    }

    fun getTodayCoverage(lemmas: List<LemmaItem>): Double {
        val solid = getSolidCoverage(lemmas)
        val total = lemmas
            .filter {
                it.retentionState == 1 &&
                    !it.id.startsWith("lem_chat_") &&
                    !it.id.startsWith("lem_doc_writing_lab_")
            }
            .sumOf { it.textShare }
            .coerceIn(0.0, (100.0 - solid).coerceAtLeast(0.0))
        return (total * 10.0).roundToInt() / 10.0
    }

    /**
     * Regra Diária 3+2 Persistida por Dia Local (ADR-0008):
     * - Seleciona até 2 revisões realmente vencidas (retentionState in 1..2 && dueAt <= now)
     *   + até 3 novas prioritárias (retentionState == 0), totalizando até 5 slots fixos no dia.
     * - Persiste os IDs do plano do dia para que a meta não deslize indefinidamente ao revisar.
     */
    fun getDailyTargetSlots(
        lemmas: List<LemmaItem>,
        now: Long = System.currentTimeMillis(),
        totalGoal: Int = 5
    ): List<LemmaItem> {
        if (lemmas.isEmpty()) return emptyList()
        val effectiveGoal = totalGoal.coerceIn(1, 20)
        val todayKey = currentLocalDayKey(now)
        val savedDayKey = prefs.getInt(KEY_DAILY_PLAN_DAY, -1)
        val savedGoal = prefs.getInt(KEY_DAILY_PLAN_GOAL, -1)
        val savedIdsRaw = prefs.getString(KEY_DAILY_PLAN_IDS, "").orEmpty()
        val byId = lemmas.associateBy { it.id }

        if (savedDayKey == todayKey && savedGoal == effectiveGoal && savedIdsRaw.isNotBlank()) {
            val savedSlots = savedIdsRaw.split(',').mapNotNull { byId[it.trim()] }
            if (savedSlots.isNotEmpty()) {
                return savedSlots.take(effectiveGoal)
            }
        }

        val maxReviews = if (effectiveGoal >= 2) ((effectiveGoal * 2) / 5).coerceAtLeast(1) else 0
        val dueReviews = lemmas
            .filter { it.retentionState in 1..2 && it.dueAt <= now }
            .sortedWith(compareBy<LemmaItem> { it.dueAt }.thenByDescending { it.priorityScore })
            .take(maxReviews)
        val neededNew = (effectiveGoal - dueReviews.size).coerceAtLeast(0)
        val news = lemmas
            .filter { it.retentionState == 0 }
            .sortedByDescending { it.priorityScore }
            .take(neededNew)
        val plan = (dueReviews + news).take(effectiveGoal)

        if (plan.isNotEmpty()) {
            prefs.edit()
                .putInt(KEY_DAILY_PLAN_DAY, todayKey)
                .putInt(KEY_DAILY_PLAN_GOAL, effectiveGoal)
                .putString(KEY_DAILY_PLAN_IDS, plan.joinToString(",") { it.id })
                .apply()
        }
        return plan
    }

    fun updateRetentionState(id: String, newState: Int) {
        val clamped = newState.coerceIn(0, 3)
        scope.launch {
            lemmaDao.updateRetentionState(
                id = id,
                novoEstado = clamped,
                clarityTier = LemmaItem.computeClarityTier(clamped)
            )
        }
    }

    /**
     * Executa uma revisão FSRS-4.5 real em um lema e persiste stability, difficulty,
     * dueAt, intervalDays, repetitions, lapses, lastReviewAt, retentionState (0..3) e clarityTier.
     */
    suspend fun reviewLemmaWithFsrs(
        id: String,
        rating: FSRSRating,
        now: Long = System.currentTimeMillis(),
        desiredRetention: Double = FSRS.TARGET_R,
        studyMode: String = "NORMAL"
    ): Int = withContext(Dispatchers.IO) {
        val receipt = reviewLemmaWithFsrsReceipt(
            id = id,
            rating = rating,
            studyMode = studyMode,
            desiredRetention = desiredRetention,
            now = now
        )
        if (receipt == null) return@withContext 1
        if (rating == FSRSRating.AGAIN) 0 else FSRS.nextInterval(
            stability = lemmaDao.getLemaById(id)?.stability ?: FSRS.DEFAULT_STABILITY,
            desiredRetention = desiredRetention
        )
    }

    /**
     * Executa revisão FSRS-4.5 gravando snapshot pré-avaliação em [FlashcardReviewLog]
     * para permitir Desfazer fiel (C1), estatísticas (C7) e bury siblings (C3).
     */
    suspend fun reviewLemmaWithFsrsReceipt(
        id: String,
        rating: FSRSRating,
        studyMode: String = "NORMAL",
        desiredRetention: Double = FSRS.TARGET_R,
        now: Long = System.currentTimeMillis()
    ): FsrsReviewReceipt? = withContext(Dispatchers.IO) {
        val existing = lemmaDao.getLemaById(id) ?: return@withContext null
        val card = FSRSCard(
            id = existing.id,
            lemma = existing.lema,
            translation = existing.traducao,
            pos = existing.classeGramatical,
            ipa = "",
            exampleSentence = existing.fraseExemplo,
            exampleTranslation = "",
            culturalNote = "",
            stability = existing.stability,
            difficulty = existing.difficulty,
            retrievability = 1.0,
            reps = existing.repetitions,
            lapses = existing.lapses,
            lastReview = existing.lastReviewAt,
            nextReview = existing.dueAt
        )
        val updated = FSRS.review(
            card = card,
            rating = rating,
            now = now,
            desiredRetention = desiredRetention
        )
        val isLapse = rating == FSRSRating.AGAIN
        val intervalDays = if (isLapse) 0 else FSRS.nextInterval(updated.stability, desiredRetention)
        val derivedRetention = FSRS.deriveRetentionState(updated.reps, updated.stability)
        val nextClarity = LemmaItem.computeClarityTier(derivedRetention)

        lemmaDao.updateFsrsReview(
            id = existing.id,
            novoEstado = derivedRetention,
            dueAt = updated.nextReview,
            intervalDays = intervalDays,
            repetitions = updated.reps,
            clarityTier = nextClarity,
            stability = updated.stability,
            difficulty = updated.difficulty,
            lastReviewAt = updated.lastReview,
            lapses = updated.lapses
        )
        val logId = reviewLogDao.insertLog(
            FlashcardReviewLog(
                lemmaId = existing.id,
                lemmaText = existing.lema,
                language = existing.language,
                rating = rating.value,
                studyMode = studyMode,
                reviewedAt = now,
                epochDay = FlashcardAdaptiveEngine.epochDay(now),
                wasNew = existing.repetitions <= 0,
                prevStability = existing.stability,
                prevDifficulty = existing.difficulty,
                prevDueAt = existing.dueAt,
                prevIntervalDays = existing.intervalDays,
                prevRepetitions = existing.repetitions,
                prevLapses = existing.lapses,
                prevRetentionState = existing.retentionState,
                prevClarityTier = existing.clarityTier,
                prevLastReviewAt = existing.lastReviewAt,
                newStability = updated.stability,
                newDueAt = updated.nextReview
            )
        )
        FsrsReviewReceipt(
            logId = logId,
            lemmaId = existing.id,
            lemmaText = existing.lema,
            rating = rating,
            prevStability = existing.stability,
            prevDifficulty = existing.difficulty,
            prevDueAt = existing.dueAt,
            prevIntervalDays = existing.intervalDays,
            prevRepetitions = existing.repetitions,
            prevLapses = existing.lapses,
            prevRetentionState = existing.retentionState,
            prevClarityTier = existing.clarityTier,
            prevLastReviewAt = existing.lastReviewAt
        )
    }

    suspend fun undoFsrsReview(receipt: FsrsReviewReceipt): Boolean = withContext(Dispatchers.IO) {
        lemmaDao.getLemaById(receipt.lemmaId) ?: return@withContext false
        lemmaDao.updateFsrsReview(
            id = receipt.lemmaId,
            novoEstado = receipt.prevRetentionState,
            dueAt = receipt.prevDueAt,
            intervalDays = receipt.prevIntervalDays,
            repetitions = receipt.prevRepetitions,
            clarityTier = receipt.prevClarityTier,
            stability = receipt.prevStability,
            difficulty = receipt.prevDifficulty,
            lastReviewAt = receipt.prevLastReviewAt,
            lapses = receipt.prevLapses
        )
        reviewLogDao.deleteById(receipt.logId)
        true
    }

    suspend fun suspendLemma(id: String, suspended: Boolean) = withContext(Dispatchers.IO) {
        lemmaDao.setSuspended(id, suspended)
    }

    suspend fun buryLemmaToday(
        id: String,
        todayEpochDay: Long = FlashcardAdaptiveEngine.epochDay()
    ) = withContext(Dispatchers.IO) {
        lemmaDao.setBuriedUntil(id, todayEpochDay)
    }

    suspend fun ignoreLemma(id: String, ignored: Boolean) = withContext(Dispatchers.IO) {
        lemmaDao.setIgnored(id, ignored)
    }

    suspend fun updateLemmaContent(
        id: String,
        translation: String,
        exampleSentence: String
    ) = withContext(Dispatchers.IO) {
        lemmaDao.updateCardContent(id, translation.trim(), exampleSentence.trim())
    }

    suspend fun saveLemmaMnemonic(id: String, mnemonic: String) = withContext(Dispatchers.IO) {
        lemmaDao.updateMnemonic(id, mnemonic.trim())
    }

    suspend fun createCorrectionCard(
        wrongText: String,
        correctedText: String,
        targetLanguage: String?
    ): String? = withContext(Dispatchers.IO) {
        val cleanWrong = wrongText.trim()
        val cleanCorrected = correctedText.trim()
        val normLang = LanguageCatalog.normalizeToBcp47(targetLanguage ?: languageSettings.getTargetLanguage())
            ?: return@withContext null
        if (cleanCorrected.isBlank()) return@withContext null

        val now = System.currentTimeMillis()
        val docId = "doc_corrections_$normLang"
        if (docDao.getDocumentoById(docId) == null) {
            docDao.insertDocumento(
                Documento(
                    id = docId,
                    nome = "Correções do chat ($normLang)",
                    totalPalavras = 0,
                    criadoEm = now,
                    tipoOrigem = "CHAT_CORRECTION",
                    textoOriginal = null,
                    idiomaDetectado = normLang,
                    idiomaConfianca = 1.0f,
                    resumoEstrutural = "Cards gerados a partir de correções no chat.",
                    contentHash = docId,
                    totalChunks = 0
                )
            )
        }
        val lemmaId = "corr_${UUID.randomUUID().toString().take(12)}"
        val cloze = if (cleanWrong.isNotBlank()) "$cleanWrong → $cleanCorrected" else cleanCorrected
        val lemaEntity = Lema(
            id = lemmaId,
            documentoId = docId,
            lema = cleanCorrected,
            classeGramatical = "Expressão",
            traducao = cleanWrong.ifBlank { "Forma natural sugerida" },
            textShare = 1.0,
            globalUtility = 75,
            priorityScore = 82.0,
            tier = "ESSENTIAL",
            retentionState = 1,
            fraseExemplo = cleanCorrected,
            fraseLacuna = cloze,
            dueAt = now,
            intervalDays = 1,
            repetitions = 0,
            language = normLang,
            stability = 1.0,
            difficulty = 5.0,
            sourceOrigin = "Correção do chat"
        )
        lemmaDao.insertLema(lemaEntity)
        lemmaId
    }

    suspend fun reviewLemmaWithFsrsResult(
        id: String,
        rating: FSRSRating,
        now: Long = System.currentTimeMillis()
    ): Result<Int> = runCatching {
        reviewLemmaWithFsrs(id, rating, now)
    }

    fun confirmReviewSuccess(id: String) {
        scope.launch {
            reviewLemmaWithFsrs(id, FSRSRating.GOOD)
        }
    }

    fun confirmReviewEasy(id: String) {
        scope.launch {
            reviewLemmaWithFsrs(id, FSRSRating.EASY)
        }
    }

    fun confirmReviewForgot(id: String) {
        scope.launch {
            reviewLemmaWithFsrs(id, FSRSRating.AGAIN)
        }
    }

    fun markMastered(id: String) {
        scope.launch {
            val now = System.currentTimeMillis()
            val existing = lemmaDao.getLemaById(id) ?: return@launch
            val nextStability = existing.stability.coerceAtLeast(30.0)
            val nextInterval = FSRS.nextInterval(nextStability).coerceAtLeast(30)
            val nextDueAt = FSRS.computeNextDueAt(now = now, intervalDays = nextInterval, isLapse = false)
            lemmaDao.updateFsrsReview(
                id = id,
                novoEstado = RetentionLevel.MASTERED.code,
                dueAt = nextDueAt,
                intervalDays = nextInterval,
                repetitions = existing.repetitions.coerceAtLeast(1),
                clarityTier = LemmaItem.computeClarityTier(RetentionLevel.MASTERED.code),
                stability = nextStability,
                difficulty = existing.difficulty,
                lastReviewAt = now,
                lapses = existing.lapses
            )
        }
    }

    fun restoreLemma(id: String) {
        scope.launch {
            lemmaDao.updateFsrsReview(
                id = id,
                novoEstado = RetentionLevel.NEW.code,
                dueAt = 0L,
                intervalDays = 1,
                repetitions = 0,
                clarityTier = 1,
                stability = 0.0,
                difficulty = FSRS.DEFAULT_DIFFICULTY,
                lastReviewAt = 0L,
                lapses = 0
            )
        }
    }

    /**
     * Salva uma palavra bônus (i+1) do Chat diretamente no banco SRS e no Palácio da Memória.
     * - Usa upsertDocumento seguro (sem DELETE CASCADE).
     * - Usa slug Unicode seguro com idioma (TextAnalyzer.slugify).
     * - Ignora duplicatas (language + lema case-insensitive).
     */
    suspend fun saveBonusWordToSrs(
        word: String,
        translation: String,
        contextSentence: String = "",
        targetLanguage: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanWord = word.trim()
        val cleanTrans = translation.trim()
        if (cleanWord.isBlank() || cleanTrans.isBlank()) return@withContext false

        val langCode = LanguageCatalog.normalizeToBcp47(targetLanguage)
            ?: languageSettings.getTargetLanguage()
            ?: return@withContext false
        val existingInDb = lemmaDao.getLemaByLanguageAndWord(langCode, cleanWord)
        if (existingInDb != null) return@withContext false

        val chatDocId = "doc_chat_bonus_$langCode"
        docDao.insertDocumento(
            Documento(
                id = chatDocId,
                nome = "Vocabulário do Chat",
                totalPalavras = 100,
                idiomaDetectado = langCode
            )
        )

        val safeSlug = TextAnalyzer.slugify(cleanWord)
        val lemmaId = "lem_chat_${langCode}_$safeSlug"
        if (lemmaDao.getLemaById(lemmaId) != null) return@withContext false

        val zipf = TextAnalyzer.estimateGlobalUtility(cleanWord, langCode)
        val tier = if (zipf >= 50) "ESSENTIAL" else "NICHE"
        val pos = TextAnalyzer.guessPos(cleanWord, langCode)
        val example = contextSentence.trim()
        val gap = if (example.isNotBlank()) {
            example.replace(Regex("\\b${Regex.escape(cleanWord)}\\b", RegexOption.IGNORE_CASE), "[...]")
        } else {
            ""
        }

        val lema = Lema(
            id = lemmaId,
            documentoId = chatDocId,
            lema = cleanWord,
            classeGramatical = pos,
            traducao = cleanTrans,
            textShare = 0.0,
            globalUtility = zipf,
            priorityScore = zipf.toDouble(),
            tier = tier,
            retentionState = RetentionLevel.NEW.code,
            fraseExemplo = example,
            fraseLacuna = gap,
            dueAt = System.currentTimeMillis() + 12L * 3_600_000L,
            language = langCode
        )
        lemmaDao.insertLemaIgnore(lema)
        variationDao.insertVariacoes(
            listOf(
                Variacao(
                    id = "${lemmaId}_$safeSlug",
                    lemaId = lemmaId,
                    forma = cleanWord,
                    contagem = 1
                )
            )
        )
        true
    }

    fun matchSpokenInput(spokenText: String, lemmas: List<LemmaItem>): List<String> {
        val matchedIds = mutableListOf<String>()
        val dailySlots = getDailyTargetSlots(lemmas)

        for (item in dailySlots) {
            if (TextAnalyzer.matchesSpokenInput(spokenText, item.lemma, item.variations)) {
                matchedIds.add(item.id)
            }
        }
        return matchedIds
    }

    fun resetRetentionDatabase() {
        scope.launch {
            lemmaDao.resetAllRetentionStates()
            prefs.edit()
                .remove(KEY_DAILY_PLAN_DAY)
                .remove(KEY_DAILY_PLAN_GOAL)
                .remove(KEY_DAILY_PLAN_IDS)
                .apply()
        }
    }

    /**
     * Apaga integralmente todos os dados locais do usuário (documentos, chunks FTS4,
     * conversas, mensagens, vocabulário e caches), preservando integridade FTS4 ao deletar
     * `documento_chunks` antes de `documentos`.
     */
    suspend fun wipeAllDataSafely() = withContext(Dispatchers.IO) {
        db.mensagemDao().deleteAllMensagens()
        db.usoPalavraDao().deleteAllUsos()
        db.erroGramaticaDao().deleteAllErros()
        db.flashcardReviewLogDao().deleteAll()
        db.dailyProgressDao().deleteAll()
        db.wordCardCacheDao().deleteAll()
        db.vocabTetrisDao().deleteAllBoards()
        db.vocabTetrisDao().deleteAllProgress()
        db.conversaDao().deleteAllConversaDocumentos()
        db.conversaDao().deleteAllConversasSafely()
        ocorrenciaDao.deleteAllOcorrencias()
        variationDao.deleteAllVariacoes()
        lemmaDao.deleteAllLemas()
        docDao.deleteAllDocumentosSafely()

        _favoritesSet.value = emptySet()
        _difficultSet.value = emptySet()
        _activeDocumentName.value = ""
        _lastImportNotice.value = null
        prefs.edit()
            .remove("active_doc_name")
            .remove(KEY_DAILY_PLAN_DAY)
            .remove(KEY_DAILY_PLAN_GOAL)
            .remove(KEY_DAILY_PLAN_IDS)
            .remove("lexicage_favorites")
            .remove("lexicage_difficults")
            .apply()
        runCatching {
            com.example.data.cache.LemmaCacheManager.getInstance(appContext).clearCache()
        }
    }

    suspend fun deleteVocabularyForLanguage(languageCode: String): Int = withContext(Dispatchers.IO) {
        val clean = languageCode.trim()
        db.wordCardCacheDao().deleteByLanguage(clean)
        db.vocabTetrisDao().deleteBoard(clean)
        db.vocabTetrisDao().deleteProgressForLanguage(clean)
        lemmaDao.deleteLemasByLanguage(clean)
    }

    fun clearAllApplicationData() {
        scope.launch {
            wipeAllDataSafely()
        }
    }

    fun exportAsJson(lemmas: List<LemmaItem>): String {
        val arr = JSONArray()
        for (item in lemmas) {
            val varsArr = JSONArray()
            for (v in item.variations) {
                varsArr.put(JSONObject().apply {
                    put("form", v.form)
                    put("count", v.count)
                })
            }
            val obj = JSONObject().apply {
                put("id", item.id)
                put("lemma", item.lemma)
                put("language", item.language)
                put("pos", item.pos)
                put("translation", item.translation)
                put("retentionState", item.retentionState)
                put("tier", item.tier.name)
                put("cefrRoom", item.cefrRoom)
                put("textShare", item.textShare)
                put("globalUtility", item.globalUtility)
                put("exampleSentence", item.exampleSentence)
                put("isFavorite", item.isFavorite)
                put("isDifficult", item.isDifficult)
                put("dueAt", item.dueAt)
                put("intervalDays", item.intervalDays)
                put("repetitions", item.repetitions)
                put("stability", item.stability)
                put("difficulty", item.difficulty)
                put("lastReviewAt", item.lastReviewAt)
                put("lapses", item.lapses)
                put("variations", varsArr)
            }
            arr.put(obj)
        }
        return arr.toString(2)
    }

    fun exportAsAnkiCsv(lemmas: List<LemmaItem>): String {
        val sb = StringBuilder()
        sb.append("#separator:Semicolon\n")
        sb.append("#html:true\n")
        sb.append("#tags:LexiCage\n")
        sb.append("Front;Back;Context;Status\n")
        for (item in lemmas) {
            val status = RetentionLevel.fromCode(item.retentionState).labelPt
            val vars = item.variations.joinToString(", ") { "${it.form} (${it.count}x)" }
            val front = TextAnalyzer.escapeCsvField("<b>${item.lemma}</b> <i>(${item.pos})</i><br><small>$vars</small>")
            val back = TextAnalyzer.escapeCsvField(item.translation)
            val context = TextAnalyzer.escapeCsvField(item.exampleSentence)
            sb.append("$front;$back;$context;$status\n")
        }
        return sb.toString()
    }

    fun ingestDocument(name: String, inputStream: InputStream, language: String? = null) {
        scope.launch(Dispatchers.IO) {
            ingestDocumentSuspend(name, inputStream, language)
        }
    }

    suspend fun ingestDocumentSuspend(
        name: String,
        inputStream: InputStream,
        language: String? = null,
        extractToLexicon: Boolean = true
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val bytes = try {
            inputStream.use { PdfTextExtractor.readBoundedBytes(it) }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (e: Exception) {
            val msg = "Erro ao ler arquivo: ${e.message}"
            _lastImportNotice.value = msg
            return@withContext Result.failure(IllegalStateException(msg))
        }
        if (bytes == null) {
            val msg = "Arquivo excede o limite de 10 MB."
            _lastImportNotice.value = msg
            return@withContext Result.failure(IllegalStateException(msg))
        }
        ingestDocumentBytesSuspend(
            name = name,
            bytes = bytes,
            language = language,
            extractToLexicon = extractToLexicon
        )
    }

    suspend fun ingestDocumentBytesSuspend(
        name: String,
        bytes: ByteArray,
        language: String? = null,
        extractToLexicon: Boolean = true
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        if (bytes.size > PdfTextExtractor.MAX_PDF_BYTES) {
            val msg = "Arquivo excede o limite de 10 MB."
            _lastImportNotice.value = msg
            return@withContext Result.failure(UnsupportedDocumentException(msg))
        }
        val isPdf = name.endsWith(".pdf", ignoreCase = true) || PdfTextExtractor.isPdfHeader(bytes)
        val rawText = if (isPdf) {
            when (val pdfRes = PdfTextExtractor.extractTextFromBytes(bytes, appContext)) {
                is PdfExtractionResult.Success -> pdfRes.text
                is PdfExtractionResult.Error -> {
                    // Determinístico para os mesmos bytes (sem texto, senha, corrompido...).
                    _lastImportNotice.value = pdfRes.userMessage
                    return@withContext Result.failure(UnsupportedDocumentException(pdfRes.userMessage))
                }
            }
        } else {
            val sampleLen = minOf(bytes.size, 8192)
            var hasNullByte = false
            var controlBytes = 0
            for (i in 0 until sampleLen) {
                val b = bytes[i].toInt() and 0xFF
                if (b == 0) {
                    hasNullByte = true
                    break
                }
                if (b < 0x20 && b != 0x09 && b != 0x0A && b != 0x0D) {
                    controlBytes++
                }
            }
            val isLikelyBinary = hasNullByte || (sampleLen > 0 && (controlBytes.toDouble() / sampleLen) > 0.15)
            if (isLikelyBinary) {
                val msg = "Formato de arquivo não suportado para \"$name\". Envie PDF textual, TXT ou Markdown."
                _lastImportNotice.value = msg
                return@withContext Result.failure(UnsupportedDocumentException(msg))
            }
            bytes.toString(Charsets.UTF_8)
        }
        ingestTextWithLanguageSuspend(
            name = name,
            rawText = rawText,
            language = language,
            sourceType = if (isPdf) "PDF" else "TXT",
            extractToLexicon = extractToLexicon
        )
    }

    suspend fun ingestRawTextSuspend(
        name: String = "Texto Colado",
        rawText: String,
        language: String? = null,
        extractToLexicon: Boolean = true
    ): Result<Pair<String, String>> = ingestTextWithLanguageSuspend(
        name = name,
        rawText = rawText,
        language = language,
        sourceType = "TEXT",
        extractToLexicon = extractToLexicon
    )

    private suspend fun ingestTextWithLanguageSuspend(
        name: String,
        rawText: String,
        language: String?,
        sourceType: String,
        extractToLexicon: Boolean = true
    ): Result<Pair<String, String>> {
        val docId = processAndSaveTextSuspend(
            name = name,
            rawText = rawText,
            language = language,
            sourceType = sourceType,
            extractToLexicon = extractToLexicon
        )
        if (docId == null) {
            val reason = _lastImportNotice.value
                ?: "Não foi possível extrair conteúdo válido de \"$name\"."
            _lastImportNotice.value = reason
            return Result.failure(IllegalStateException(reason))
        }
        val storedDoc = withContext(Dispatchers.IO) { docDao.getDocumentoById(docId) }
        val lang = LanguageCatalog.normalizeToBcp47(storedDoc?.idiomaDetectado)
            ?: languageSettings.getTargetLanguage()
            ?: return Result.failure(IllegalStateException("Escolha o idioma do documento antes de importar."))
        return Result.success(docId to lang)
    }

    /** Carrega variações sob demanda para projeção leve (ADR-0009). */
    suspend fun getVariationsForLemma(lemmaId: String): List<com.example.model.VariationItem> =
        withContext(Dispatchers.IO) {
            variationDao.getVariacoesByLemaId(lemmaId).map {
                com.example.model.VariationItem(it.forma, it.contagem)
            }
        }

    /** Enriquecimento assíncrono em lote de traduções vazias via LLM (ADR-0009). */
    fun triggerBatchTranslationEnrichment(
        llmManager: com.example.data.llm.LLMManager = com.example.data.llm.LLMManager(appContext),
        sourceLanguage: String = "",
        languageCode: String? = null
    ) {
        scope.launch {
            val resolvedCode = LanguageCatalog.normalizeToBcp47(languageCode)
                ?: languageSettings.getTargetLanguage()
                ?: return@launch
            val resolvedName = sourceLanguage.ifBlank { LanguageCatalog.nameOf(resolvedCode) }
            LemmaTranslationEnricher.enrichMissingTranslations(
                lemaDao = lemmaDao,
                llmManager = llmManager,
                sourceLanguage = resolvedName,
                languageFilter = resolvedCode
            )
        }
    }

    fun ingestRawText(name: String = "Texto Colado", rawText: String, language: String? = null) {
        scope.launch {
            processAndSaveTextSuspend(name, rawText, language)
        }
    }

    fun extractWordsFromText(rawText: String, title: String = "Texto Colado", language: String? = null) {
        ingestRawText(title, rawText, language)
    }

    fun processAndSaveText(name: String, rawText: String, language: String? = null) {
        scope.launch {
            processAndSaveTextSuspend(name, rawText, language)
        }
    }

    suspend fun processAndSaveTextSuspend(
        name: String,
        rawText: String,
        language: String? = null,
        sourceType: String = "TEXT",
        extractToLexicon: Boolean = true
    ): String? = withContext(Dispatchers.Default) {
        val normalizedText = DocumentTextProcessor.normalizeText(rawText)
        val (resolvedLanguage, resolvedConfidence) = if (!language.isNullOrBlank()) {
            val normalizedCode = LanguageCatalog.normalizeToBcp47(language)
            if (normalizedCode == null) {
                val msg = "Escolha o idioma de estudo nas configurações antes de importar este documento."
                _lastImportNotice.value = msg
                return@withContext null
            }
            normalizedCode to 1.0f
        } else {
            val activeTarget = languageSettings.getTargetLanguage()
            val detected = LanguageDetector.detect(normalizedText)
            val detectedBcp47 = LanguageCatalog.normalizeToBcp47(detected.isoCode)
            val resolved = when {
                detectedBcp47 != null && !detected.isLowConfidence -> detectedBcp47 to detected.confidence
                activeTarget != null -> activeTarget to 0.5f
                else -> {
                    val msg = "Não foi possível confirmar o idioma do documento. Escolha o idioma nas configurações."
                    _lastImportNotice.value = msg
                    return@withContext null
                }
            }
            resolved
        }

        val invalidReason = TextAnalyzer.detectInvalidDocumentContent(rawText, name)
        if (invalidReason != null) {
            _lastImportNotice.value = invalidReason
            Log.w(TAG, "Importação rejeitada ($name): $invalidReason")
            return@withContext null
        }

        val analysis = if (extractToLexicon) {
            val masteredWords = lemmasState.value
                .filter {
                    it.retentionState >= RetentionLevel.MASTERED.code &&
                        it.language.equals(resolvedLanguage, ignoreCase = true)
                }
                .map { it.lemma }
                .toSet()

            val analyzed = TextAnalyzer.analyzeText(
                rawText = rawText,
                fileName = name,
                language = resolvedLanguage,
                maxLemmas = 25,
                knownMasteredLemmas = masteredWords
            )
            if (analyzed.rejectedReason != null) {
                _lastImportNotice.value = analyzed.rejectedReason
                Log.w(TAG, "Importação rejeitada ($name): ${analyzed.rejectedReason}")
                return@withContext null
            }
            if (analyzed.candidates.isEmpty()) return@withContext null
            analyzed
        } else {
            val fallbackWordCount = WordCounter.count(normalizedText, resolvedLanguage)
            if (normalizedText.isBlank() || fallbackWordCount < 1) {
                _lastImportNotice.value = "Documento vazio."
                return@withContext null
            }
            null
        }

        val totalWords = analysis?.totalWords ?: WordCounter.count(normalizedText, resolvedLanguage)

        _lastImportNotice.value = null
        val docId = "doc_${UUID.randomUUID()}"
        val chunks = DocumentTextProcessor.splitIntoChunks(docId, normalizedText)
        val docEntity = Documento(
            id = docId,
            nome = name,
            totalPalavras = totalWords,
            tipoOrigem = sourceType,
            textoOriginal = normalizedText.takeIf { it.length <= FULL_TEXT_STORE_LIMIT_CHARS },
            idiomaDetectado = resolvedLanguage,
            idiomaConfianca = resolvedConfidence,
            resumoEstrutural = DocumentTextProcessor.buildStructuralSummary(name, normalizedText, chunks),
            contentHash = DocumentTextProcessor.sha256(normalizedText),
            totalChunks = chunks.size
        )

        val newLemaEntities = mutableListOf<Lema>()
        val variationEntities = mutableListOf<Variacao>()
        val ocorrenciaEntities = mutableListOf<LemaOcorrencia>()

        withContext(Dispatchers.IO) {
            docDao.insertDocumento(docEntity)
            if (chunks.isNotEmpty()) {
                chunkDao.deleteChunksForDocument(docId)
                chunkDao.insertChunks(chunks)
            }

            if (extractToLexicon && analysis != null) {
                for (cand in analysis.candidates) {
                    // Desduplicação global por (language, lema): preserva progresso SRS existente!
                    val existing = lemmaDao.getLemaByLanguageAndWord(resolvedLanguage, cand.lemma)
                    val targetLemmaId = existing?.id ?: "lem_${resolvedLanguage}_${TextAnalyzer.slugify(cand.lemma)}"

                    if (existing == null) {
                        newLemaEntities.add(
                            Lema(
                                id = targetLemmaId,
                                documentoId = docId,
                                lema = cand.lemma,
                                classeGramatical = cand.pos,
                                traducao = cand.translation,
                                textShare = cand.textShare,
                                globalUtility = cand.globalUtility,
                                priorityScore = cand.priorityScore,
                                tier = cand.tier,
                                retentionState = RetentionLevel.NEW.code,
                                fraseExemplo = cand.exampleSentence,
                                fraseLacuna = cand.clozeSentence,
                                dueAt = System.currentTimeMillis() + 12L * 3_600_000L,
                                intervalDays = 1,
                                repetitions = 0,
                                clarityTier = 1,
                                cefrRoom = cand.cefrRoom,
                                language = resolvedLanguage
                            )
                        )
                    }

                    ocorrenciaEntities.add(
                        LemaOcorrencia(
                            documentoId = docId,
                            lemaId = targetLemmaId,
                            contagem = cand.totalOccurrences,
                            textShare = cand.textShare,
                            fraseExemplo = cand.exampleSentence
                        )
                    )

                    for (v in cand.variations) {
                        variationEntities.add(
                            Variacao(
                                id = "${targetLemmaId}_${TextAnalyzer.slugify(v.form)}",
                                lemaId = targetLemmaId,
                                forma = v.form,
                                contagem = v.count
                            )
                        )
                    }
                }

                if (newLemaEntities.isNotEmpty()) {
                    lemmaDao.insertLemasIgnore(newLemaEntities)
                    if (newLemaEntities.any { it.traducao.isBlank() }) {
                        triggerBatchTranslationEnrichment(
                            sourceLanguage = LanguageCatalog.nameOf(resolvedLanguage),
                            languageCode = resolvedLanguage
                        )
                    }
                }
                if (variationEntities.isNotEmpty()) {
                    variationDao.insertVariacoes(variationEntities)
                }
                if (ocorrenciaEntities.isNotEmpty()) {
                    ocorrenciaDao.insertOcorrencias(ocorrenciaEntities)
                }

                _activeDocumentName.value = name
                prefs.edit().putString("active_doc_name", name).apply()

                LexiPluginEventBus.emitEvent(
                    LexiPluginEvent.OnLemmaExtracted(
                        sourceTitle = name,
                        count = analysis.candidates.size,
                        words = analysis.candidates.map { it.lemma }
                    )
                )
            } else {
                _activeDocumentName.value = name
                prefs.edit().putString("active_doc_name", name).apply()
            }
        }
        docId
    }

    suspend fun deleteDocumentSafely(docId: String) = withContext(Dispatchers.IO) {
        docDao.deleteDocumentoById(docId)
    }

    private suspend fun seedInitialDocument(
        targetLanguage: String,
        seed: com.example.core.language.CatalogDemoSeed
    ) {
        val docId = "doc_default_$targetLanguage"
        val sampleText = seed.text
        val sampleChunks = DocumentTextProcessor.splitIntoChunks(docId, sampleText)
        val doc = Documento(
            id = docId,
            nome = seed.fileName,
            totalPalavras = seed.totalWords,
            tipoOrigem = "SAMPLE",
            textoOriginal = sampleText,
            idiomaDetectado = targetLanguage,
            resumoEstrutural = DocumentTextProcessor.buildStructuralSummary(
                seed.fileName, sampleText, sampleChunks
            ),
            contentHash = DocumentTextProcessor.sha256(sampleText),
            totalChunks = sampleChunks.size
        )
        // Seguro: insertDocumento usa IGNORE + UPDATE (não dispara DELETE CASCADE!)
        docDao.insertDocumento(doc)
        chunkDao.deleteChunksForDocument(docId)
        if (sampleChunks.isNotEmpty()) chunkDao.insertChunks(sampleChunks)

        if (seed.lemmas.isEmpty()) {
            return
        }

        val now = System.currentTimeMillis()
        val pastDue = now - 3_600_000L
        val futureDue = now + 24L * 3_600_000L

        val lemasToSeed = seed.lemmas.map { item ->
            val due = if (item.isPastDue) pastDue else futureDue
            Lema(
                id = "${targetLanguage}_${item.id}",
                documentoId = docId,
                lema = item.lemma,
                classeGramatical = item.pos,
                traducao = item.translation,
                textShare = item.textShare,
                globalUtility = item.globalUtility,
                priorityScore = item.priorityScore,
                tier = item.tier,
                retentionState = item.retentionState,
                fraseExemplo = item.exampleSentence,
                fraseLacuna = item.clozeSentence,
                dueAt = due,
                intervalDays = item.intervalDays,
                repetitions = item.repetitions,
                stability = item.stability,
                difficulty = item.difficulty,
                lastReviewAt = if (item.repetitions > 0) now - 86_400_000L else 0L,
                language = targetLanguage
            )
        }
        lemmaDao.insertLemasIgnore(lemasToSeed)

        val variationsToSeed = seed.lemmas.flatMapIndexed { lIdx, item ->
            val lemmaEntityId = "${targetLanguage}_${item.id}"
            item.variations.mapIndexed { vIdx, (form, count) ->
                Variacao("${lemmaEntityId}_v_${lIdx}_$vIdx", lemmaEntityId, form, count)
            }
        }
        if (variationsToSeed.isNotEmpty()) {
            variationDao.insertVariacoes(variationsToSeed)
        }
    }

    private fun currentLocalDayKey(now: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    internal fun close() {
        scope.cancel()
    }

    companion object {
        private const val TAG = "VocabularyRepository"
        private const val KEY_DAILY_PLAN_DAY = "daily_plan_day_key"
        private const val KEY_DAILY_PLAN_GOAL = "daily_plan_goal"
        private const val KEY_DAILY_PLAN_IDS = "daily_plan_lemma_ids"
        const val FULL_TEXT_STORE_LIMIT_CHARS = 12_000
    }
}
