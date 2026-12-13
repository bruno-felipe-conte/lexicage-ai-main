package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.core.language.LanguageCatalog
import com.example.core.language.NativeLanguage
import com.example.core.language.StudyLanguageSettings
import com.example.core.study.ChatConversationMode
import com.example.core.study.DailySessionRepository
import com.example.core.study.RoleplayScenarioCatalog
import com.example.core.study.StudyPreferencesRepository
import com.example.data.document.DocumentContextRetriever
import com.example.data.document.DocumentTextProcessor
import com.example.data.llm.ContextBudgetProfile
import com.example.data.llm.ContextPack
import com.example.data.llm.ContextPackBuilder
import com.example.data.llm.withLanguageReinforcement
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.llm.TutorTurnResult
import com.example.data.llm.UsageEvaluator
import com.example.data.local.Conversa
import com.example.data.local.ConversaDocumento
import com.example.data.local.Documento
import com.example.data.local.ErroGramatica
import com.example.data.local.FtsQuerySanitizer
import com.example.data.local.LexiCageDatabase
import com.example.data.local.MensagemEntity
import com.example.data.local.MessageSearchHit
import com.example.data.local.RegraErroRecorrenteDto
import com.example.data.local.UsoPalavra
import com.example.model.BonusWord
import com.example.model.ChatMessage
import com.example.model.ConversationWordStats
import com.example.model.LemmaItem
import com.example.model.MessageSender
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class TargetLanguageNotConfiguredException(message: String) : IllegalStateException(message)

/**
 * ChatRepository
 * Gerencia histórico de conversas, persistência de mensagens, associação N:N entre conversas e documentos,
 * vocabulário global aprendido (3 usos coerentes em >= 2 dias distintos) e conselhos de gramática.
 */
class ChatRepository(
    private val context: Context,
    private val db: LexiCageDatabase,
    private val llmManager: LLMManager,
    private val vocabularyRepository: VocabularyRepository
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("lexicage_chats_storage", Context.MODE_PRIVATE)
    private val languageSettings = StudyLanguageSettings.getInstance(context)
    private val conversaDao = db.conversaDao()
    private val mensagemDao = db.mensagemDao()
    private val usoPalavraDao = db.usoPalavraDao()
    private val erroGramaticaDao = db.erroGramaticaDao()
    private val documentoDao = db.documentoDao()
    private val documentoChunkDao = db.documentoChunkDao()
    private val lemaOcorrenciaDao = db.lemaOcorrenciaDao()

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e ->
            android.util.Log.w("ChatRepository", "Erro em tarefa assíncrona de análise: ${e.message}")
        }
    )

    // Conversas filtradas pelo idioma-alvo ativo (A4)
    @OptIn(ExperimentalCoroutinesApi::class)
    val conversasFlow: Flow<List<Conversa>> = languageSettings.targetLanguageFlow.flatMapLatest { activeLang ->
        if (activeLang == null) flowOf(emptyList()) else conversaDao.getAllConversasByLanguageFlow(activeLang)
    }

    private val _activeConversaId = MutableStateFlow(
        prefs.getString("active_conversa_id", "") ?: ""
    )
    val activeConversaId: StateFlow<String> = _activeConversaId.asStateFlow()

    private val _phase2FailureNotice = MutableStateFlow<String?>(null)
    val phase2FailureNotice: StateFlow<String?> = _phase2FailureNotice.asStateFlow()

    fun clearPhase2FailureNotice() {
        _phase2FailureNotice.value = null
    }

    /** C9: aviso quando a resposta da Fase 1 veio num idioma diferente do idioma-alvo da conversa. */
    private val _languageMismatchNotice = MutableStateFlow<String?>(null)
    val languageMismatchNotice: StateFlow<String?> = _languageMismatchNotice.asStateFlow()

    /** C9 parte 2: avisa o ViewModel para limpar o streaming parcial quando ocorre regeneração automática de idioma. */
    private val _streamingResetSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val streamingResetSignal: SharedFlow<Unit> = _streamingResetSignal.asSharedFlow()

    fun clearLanguageMismatchNotice() {
        _languageMismatchNotice.value = null
    }

    val activeSessionTargetLanguage: Flow<String?> = combine(
        _activeConversaId,
        conversasFlow,
        languageSettings.targetLanguageFlow
    ) { activeId, list, configuredLang ->
        val found = list.firstOrNull { it.id == activeId } ?: list.firstOrNull()
        LanguageCatalog.normalizeToBcp47(found?.targetLanguage) ?: configuredLang
    }

    // Documentos da conversa ativa
    @OptIn(ExperimentalCoroutinesApi::class)
    val activeConversaDocumentos: Flow<List<Documento>> = _activeConversaId.flatMapLatest { id ->
        if (id.isBlank()) flowOf(emptyList()) else conversaDao.getDocumentosForConversaFlow(id)
    }

    // Mensagens da conversa ativa convertidas para ChatMessage
    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMensagensFlow: Flow<List<ChatMessage>> = _activeConversaId.flatMapLatest { id ->
        if (id.isBlank()) flowOf(emptyList()) else mensagemDao.getMensagensForConversaFlow(id).map { list ->
            list.map { it.toChatMessage() }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeConversationWordStatsFlow: Flow<ConversationWordStats> = _activeConversaId.flatMapLatest { id ->
        if (id.isBlank()) {
            flowOf(ConversationWordStats())
        } else {
            mensagemDao.observeWordStatsForConversa(id).map { dto ->
                ConversationWordStats(
                    userWords = dto.userWords,
                    aiWords = dto.aiWords,
                    totalWords = dto.totalWords
                )
            }
        }
    }

    private val _lastPersistedAiMessageId = MutableStateFlow<String?>(null)
    val lastPersistedAiMessageId: StateFlow<String?> = _lastPersistedAiMessageId.asStateFlow()

    // Vocabulário Global Efetivamente Aprendido isolado pelo idioma-alvo ativo (3 usos em 2 dias)
    @OptIn(ExperimentalCoroutinesApi::class)
    val palavrasAprendidasFlow: Flow<List<String>> = languageSettings.targetLanguageFlow.flatMapLatest { activeLang ->
        val normalized = LanguageCatalog.normalizeToBcp47(activeLang)
        if (normalized == null) {
            flowOf(emptyList())
        } else {
            usoPalavraDao.getPalavrasAprendidasByLanguageFlow(language = normalized, minUsos = 3, minDias = 2)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val countPalavrasAprendidasFlow: Flow<Int> = languageSettings.targetLanguageFlow.flatMapLatest { activeLang ->
        val normalized = LanguageCatalog.normalizeToBcp47(activeLang)
        if (normalized == null) {
            flowOf(0)
        } else {
            usoPalavraDao.countPalavrasAprendidasByLanguageFlow(language = normalized, minUsos = 3, minDias = 2)
        }
    }

    val countPalavrasAprendidasState: StateFlow<Int> = countPalavrasAprendidasFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = 0
    )

    // Erros gramaticais recorrentes isolados pelo idioma-alvo ativo
    @OptIn(ExperimentalCoroutinesApi::class)
    val errosRecorrentesFlow: Flow<List<RegraErroRecorrenteDto>> = languageSettings.targetLanguageFlow.flatMapLatest { activeLang ->
        val normalized = LanguageCatalog.normalizeToBcp47(activeLang)
        if (normalized == null) {
            flowOf(emptyList())
        } else {
            erroGramaticaDao.getErrosRecorrentesByLanguageFlow(normalized)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val favoriteConversationIdsFlow: Flow<Set<String>> = languageSettings.targetLanguageFlow.flatMapLatest { activeLang ->
        if (activeLang == null) {
            flowOf(emptySet())
        } else {
            conversaDao.getConversaIdsWithFavoritesByLanguageFlow(activeLang).map { it.toSet() }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val favoriteMessagesFlow: Flow<List<MessageSearchHit>> = languageSettings.targetLanguageFlow.flatMapLatest { activeLang ->
        if (activeLang == null) {
            flowOf(emptyList())
        } else {
            mensagemDao.getFavoriteMensagensByLanguageFlow(activeLang)
        }
    }

    suspend fun toggleMessageFavorite(messageId: String) = withContext(Dispatchers.IO) {
        val current = mensagemDao.getMensagemById(messageId) ?: return@withContext
        mensagemDao.setFavorite(messageId, !current.isFavorite)
    }

    suspend fun searchMessagesFts(query: String): List<MessageSearchHit> = withContext(Dispatchers.IO) {
        val activeLang = languageSettings.getTargetLanguage() ?: return@withContext emptyList()
        val ftsQuery = FtsQuerySanitizer.sanitize(query)
        if (ftsQuery.isBlank()) return@withContext emptyList()
        mensagemDao.searchMensagensFtsByLanguage(ftsQuery = ftsQuery, language = activeLang)
    }

    // SRS post_turn_hook anti-fadiga (a cada 4 turnos, máx 3 por sessão de 15 min)
    private var sessionStartTimeMs: Long = System.currentTimeMillis()
    private var turnCountInSession: Int = 0
    private var srsCardsShownInSession: Int = 0

    private val _postTurnSrsCard = MutableStateFlow<LemmaItem?>(null)
    val postTurnSrsCard: StateFlow<LemmaItem?> = _postTurnSrsCard.asStateFlow()

    private val studyPreferences = StudyPreferencesRepository.getInstance(context)
    private val dailySessionRepository = DailySessionRepository.getInstance(context)

    private val _usedTargetLemmas = MutableStateFlow<Set<String>>(emptySet())
    val usedTargetLemmas: StateFlow<Set<String>> = _usedTargetLemmas.asStateFlow()

    fun clearUsedTargetLemmas() {
        _usedTargetLemmas.value = emptySet()
    }

    // Palavra pré-carregada pelo botão "Praticar no Chat" do Palácio da Memória
    private val _preloadedSuggestedWord = MutableStateFlow<String?>(null)
    val preloadedSuggestedWord: StateFlow<String?> = _preloadedSuggestedWord.asStateFlow()

    fun preloadWordForChatPractice(word: String?) {
        _preloadedSuggestedWord.value = word?.trim()?.takeIf { it.isNotBlank() }
    }

    init {
        scope.launch {
            // C5: análises PENDING deixadas por um processo morto viram FAILED (reabre "Tentar análise").
            runCatching { mensagemDao.failOrphanPendingAnalyses() }
        }
        scope.launch {
            runCatching {
                val inferred = vocabularyRepository.inferMostFrequentLanguage()
                languageSettings.inferAndPersistIfUnset(inferred)
            }
            ensureDefaultConversaExists()
            backfillLegacyWordCounts()
        }
    }

    /** Recalcula em background o wordCount de mensagens legadas marcadas com sentinela (-1). */
    suspend fun backfillLegacyWordCounts(): Int = withContext(Dispatchers.IO) {
        val langCache = mutableMapOf<String, String>()
        var updated = 0
        while (true) {
            val batch = mensagemDao.getMensagensPendingWordCountBackfill(limit = 200)
            if (batch.isEmpty()) break
            for (msg in batch) {
                val lang = langCache.getOrPut(msg.conversaId) {
                    LanguageCatalog.normalizeToBcp47(conversaDao.getConversaById(msg.conversaId)?.targetLanguage)
                        ?: NativeLanguage.BCP47_CODE
                }
                val counted = WordCounter.count(msg.texto, lang).coerceAtLeast(0)
                mensagemDao.updateWordCount(msg.id, counted)
                updated++
            }
        }
        updated
    }

    suspend fun updateMensagemTexto(mensagemId: String, novoTexto: String) = withContext(Dispatchers.IO) {
        val existing = mensagemDao.getMensagemById(mensagemId) ?: return@withContext
        val lang = LanguageCatalog.normalizeToBcp47(conversaDao.getConversaById(existing.conversaId)?.targetLanguage)
            ?: NativeLanguage.BCP47_CODE
        val counted = WordCounter.count(novoTexto, lang)
        mensagemDao.updateMensagemTextoAndWordCount(mensagemId, novoTexto, counted)
    }

    suspend fun deleteMensagem(mensagemId: String) = withContext(Dispatchers.IO) {
        cancelPhase2For(mensagemId)
        mensagemDao.deleteMensagemById(mensagemId)
    }

    /** Fase 2 em voo por `aiMsgId` (C4). */
    private val phase2Jobs = java.util.concurrent.ConcurrentHashMap<String, Job>()

    private fun cancelPhase2For(aiMsgId: String) {
        phase2Jobs.remove(aiMsgId)?.cancel()
    }

    /**
     * Persiste resposta parcial da IA quando o usuário aciona `Stop Generation` com tokens já gerados (RF-92 / E43).
     * Se [partialText] estiver vazio, retorna `null` sem criar balão vazio.
     */
    suspend fun persistPartialInterruptedAiMessage(
        conversaId: String,
        partialText: String,
        targetLanguage: String,
        interruptedAtMs: Long = System.currentTimeMillis()
    ): String? = withContext(Dispatchers.IO) {
        val clean = partialText.trim()
        if (clean.isBlank()) return@withContext null
        val targetConvId = conversaId.ifBlank { ensureDefaultConversaExists() ?: return@withContext null }
        val aiMsgId = UUID.randomUUID().toString()
        val aiEntity = MensagemEntity(
            id = aiMsgId,
            conversaId = targetConvId,
            autor = "AI",
            texto = clean,
            bonusWordsJson = "[]",
            // C7: fixa o instante do "Parar" para o parcial não aparecer depois da próxima mensagem.
            criadaEm = interruptedAtMs,
            wordCount = WordCounter.count(clean, targetLanguage),
            analysisStatus = "PARTIAL_INTERRUPTED"
        )
        mensagemDao.insertMensagem(aiEntity)
        _lastPersistedAiMessageId.value = aiMsgId
        conversaDao.touchConversa(targetConvId)
        aiMsgId
    }

    /**
     * Remove a última resposta `AI` (se houver) e devolve o texto da última mensagem `USER`
     * para regenerar o turno mantendo o mesmo contexto (RF-92 / E43).
     */
    suspend fun prepareRegenerateLastTurn(conversaId: String): String? = withContext(Dispatchers.IO) {
        val targetConvId = conversaId.ifBlank { ensureDefaultConversaExists() ?: return@withContext null }
        val history = mensagemDao.getMensagensForConversa(targetConvId)
        val lastMsg = history.lastOrNull() ?: return@withContext null
        if (lastMsg.autor.equals("AI", ignoreCase = true)) {
            cancelPhase2For(lastMsg.id)
            mensagemDao.deleteMensagemById(lastMsg.id)
        }
        history.lastOrNull { it.autor.equals("USER", ignoreCase = true) }?.texto
    }

    /**
     * Atualiza a mensagem [userMessageId] com [newText] e remove respostas `AI` subsequentes
     * para reenvio limpo e idempotente (RF-92 / E43).
     */
    suspend fun prepareEditAndResubmit(
        conversaId: String,
        userMessageId: String,
        newText: String
    ): Boolean = withContext(Dispatchers.IO) {
        val clean = newText.trim()
        if (clean.isBlank()) return@withContext false
        val targetConvId = conversaId.ifBlank { ensureDefaultConversaExists() ?: return@withContext false }
        val history = mensagemDao.getMensagensForConversa(targetConvId)
        val userIdx = history.indexOfFirst { it.id == userMessageId && it.autor.equals("USER", ignoreCase = true) }
        if (userIdx < 0) return@withContext false
        updateMensagemTexto(userMessageId, clean)
        mensagemDao.updateUserCorrection(userMessageId, "", false)
        for (idx in (userIdx + 1) until history.size) {
            cancelPhase2For(history[idx].id)
            mensagemDao.deleteMensagemById(history[idx].id)
        }
        conversaDao.touchConversa(targetConvId)
        true
    }

    suspend fun ensureDefaultConversaExists(explicitTargetLanguage: String? = null): String? {
        val activeLang = LanguageCatalog.normalizeToBcp47(explicitTargetLanguage)
            ?: languageSettings.getTargetLanguage()
            ?: return null
        val existingForLang = conversaDao.getAllConversasByLanguageFlow(activeLang).first()
        if (existingForLang.isEmpty()) {
            val defaultId = UUID.randomUUID().toString()
            val defaultChat = Conversa(
                id = defaultId,
                titulo = "Conversa livre",
                resumo = "",
                targetLanguage = activeLang,
                mode = "FREE_CHAT"
            )
            conversaDao.insertConversa(defaultChat)
            setActiveConversaId(defaultId)
            return defaultId
        }
        val currentActiveId = _activeConversaId.value
        val currentStillValid = currentActiveId.isNotBlank() && existingForLang.any { it.id == currentActiveId }
        if (!currentStillValid) {
            val firstId = existingForLang.first().id
            setActiveConversaId(firstId)
            return firstId
        }
        return currentActiveId
    }

    fun setActiveConversaId(id: String) {
        _activeConversaId.value = id
        prefs.edit().putString("active_conversa_id", id).apply()
    }

    suspend fun criarNovaConversa(
        titulo: String,
        documentoIds: List<String> = emptyList(),
        targetLanguage: String? = null
    ): String = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val primaryDocId = documentoIds.firstOrNull()
        val primaryDoc = primaryDocId?.let { documentoDao.getDocumentoById(it) }
        val resolvedLang = LanguageCatalog.normalizeToBcp47(targetLanguage)
            ?: LanguageCatalog.normalizeToBcp47(primaryDoc?.idiomaDetectado)
            ?: languageSettings.getTargetLanguage()
            ?: throw TargetLanguageNotConfiguredException("Escolha o idioma que você quer aprender antes de criar uma conversa.")
        val nova = Conversa(
            id = id,
            titulo = titulo.ifBlank { "Nova Conversa" },
            resumo = primaryDoc?.resumoEstrutural?.take(200).orEmpty(),
            primaryDocumentId = primaryDocId,
            targetLanguage = resolvedLang,
            targetLanguageConfidence = primaryDoc?.idiomaConfianca ?: 1.0f,
            mode = if (primaryDocId != null) "DOCUMENT_STUDY" else "FREE_CHAT"
        )
        conversaDao.insertConversa(nova)
        for (docId in documentoIds) {
            conversaDao.addDocumentoToConversa(ConversaDocumento(id, docId))
        }
        setActiveConversaId(id)
        id
    }

    suspend fun criarConversaLivre(titulo: String = "Conversa livre", targetLanguage: String? = null): String = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val normalizedLang = LanguageCatalog.normalizeToBcp47(targetLanguage)
            ?: languageSettings.getTargetLanguage()
            ?: throw TargetLanguageNotConfiguredException("Escolha o idioma que você quer aprender antes de criar uma conversa.")
        val nova = Conversa(
            id = id,
            titulo = titulo.ifBlank { "Conversa livre" },
            resumo = "",
            primaryDocumentId = null,
            targetLanguage = normalizedLang,
            targetLanguageConfidence = 1.0f,
            mode = "FREE"
        )
        conversaDao.insertConversa(nova)
        setActiveConversaId(id)
        id
    }

    suspend fun updateSessionTargetLanguage(
        conversaId: String,
        isoOrBcp47Code: String,
        source: String = "USER_OVERRIDE"
    ) = withContext(Dispatchers.IO) {
        val normalized = LanguageCatalog.normalizeToBcp47(isoOrBcp47Code) ?: return@withContext
        val targetId = conversaId.ifBlank { ensureDefaultConversaExists(normalized) ?: return@withContext }
        conversaDao.updateTargetLanguage(
            id = targetId,
            language = normalized,
            confidence = 1.0f
        )
        prefs.edit().putString("lang_source_$targetId", source).apply()
    }

    /** Reaproveita a sessão isolada do documento ou cria uma nova em modo DOCUMENT_STUDY. */
    suspend fun openOrCreateDocumentSession(documentoId: String): String = withContext(Dispatchers.IO) {
        val existing = conversaDao.getConversaByPrimaryDocumentId(documentoId)
        if (existing != null) {
            setActiveConversaId(existing.id)
            return@withContext existing.id
        }
        val doc = documentoDao.getDocumentoById(documentoId)
        val title = doc?.nome ?: "Documento"
        criarNovaConversa(title, listOf(documentoId), targetLanguage = doc?.idiomaDetectado)
    }

    suspend fun excluirConversa(id: String) = withContext(Dispatchers.IO) {
        val currentActive = _activeConversaId.value
        conversaDao.deleteConversaSafely(id)
        val remaining = conversasFlow.first()
        if (remaining.isEmpty()) {
            ensureDefaultConversaExists()
        } else if (currentActive == id || remaining.none { it.id == currentActive }) {
            setActiveConversaId(remaining.first().id)
        }
    }

    suspend fun atualizarTituloConversa(id: String, novoTitulo: String) = withContext(Dispatchers.IO) {
        conversaDao.updateTitulo(id, novoTitulo)
    }

    suspend fun renameConversa(id: String, novoTitulo: String) = withContext(Dispatchers.IO) {
        val clean = novoTitulo.trim()
        if (clean.isNotBlank()) {
            conversaDao.renameConversa(id, clean)
        }
    }

    suspend fun setConversaPinned(id: String, pinned: Boolean) = withContext(Dispatchers.IO) {
        conversaDao.setPinned(id, pinned)
    }

    suspend fun searchConversaIds(query: String): List<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext emptyList()
        val activeLang = LanguageCatalog.normalizeToBcp47(languageSettings.getTargetLanguage())
            ?: return@withContext emptyList()
        val ftsQuery = FtsQuerySanitizer.sanitize(clean)
        if (ftsQuery.isNotBlank()) {
            conversaDao.searchConversaIdsFtsByLanguage(
                ftsQuery = ftsQuery,
                escapedTitlePattern = escapeSqlLikePattern(clean),
                language = activeLang
            )
        } else {
            conversaDao.searchConversaIdsByLanguage(
                escapedPattern = escapeSqlLikePattern(clean),
                language = activeLang
            )
        }
    }

    suspend fun startOrReuseFreeConversa(
        targetLanguage: String? = null,
        defaultTitle: String = "Conversa livre"
    ): String = withContext(Dispatchers.IO) {
        val resolvedLang = LanguageCatalog.normalizeToBcp47(targetLanguage)
            ?: languageSettings.getTargetLanguage()
            ?: throw TargetLanguageNotConfiguredException("Escolha o idioma que você quer aprender antes de iniciar uma conversa.")
        val currentId = _activeConversaId.value
        if (currentId.isNotBlank()) {
            val active = conversaDao.getConversaById(currentId)
            val activeConvLang = LanguageCatalog.normalizeToBcp47(active?.targetLanguage)
            if (active != null && activeConvLang == resolvedLang && (active.mode == "FREE" || active.mode == "FREE_CHAT")) {
                val msgCount = mensagemDao.countMensagensForConversa(active.id)
                if (msgCount == 0) {
                    return@withContext active.id
                }
            }
        }
        criarConversaLivre(titulo = defaultTitle, targetLanguage = resolvedLang)
    }

    suspend fun associarDocumento(conversaId: String, documentoId: String) = withContext(Dispatchers.IO) {
        conversaDao.addDocumentoToConversa(ConversaDocumento(conversaId, documentoId))
        val conversa = conversaDao.getConversaById(conversaId)
        if (conversa != null && conversa.primaryDocumentId.isNullOrBlank()) {
            val doc = documentoDao.getDocumentoById(documentoId)
            val preservedLang = LanguageCatalog.normalizeToBcp47(conversa.targetLanguage)
                ?: LanguageCatalog.normalizeToBcp47(doc?.idiomaDetectado)
                ?: conversa.targetLanguage
            val preservedConfidence = if (LanguageCatalog.normalizeToBcp47(conversa.targetLanguage) != null) {
                conversa.targetLanguageConfidence
            } else {
                doc?.idiomaConfianca ?: conversa.targetLanguageConfidence
            }
            conversaDao.updatePrimaryDocument(
                id = conversaId,
                documentoId = documentoId,
                mode = "DOCUMENT_STUDY",
                targetLanguage = preservedLang,
                confidence = preservedConfidence
            )
        }
        conversaDao.touchConversa(conversaId)
    }

    suspend fun desassociarDocumento(conversaId: String, documentoId: String) = withContext(Dispatchers.IO) {
        conversaDao.removeDocumentoFromConversa(conversaId, documentoId)
        val remainingIds = conversaDao.getDocumentoIdsForConversa(conversaId)
        val conversa = conversaDao.getConversaById(conversaId)
        if (conversa != null) {
            if (remainingIds.isEmpty()) {
                conversaDao.updatePrimaryDocument(
                    id = conversaId,
                    documentoId = null,
                    mode = "FREE_CHAT",
                    targetLanguage = conversa.targetLanguage,
                    confidence = conversa.targetLanguageConfidence
                )
            } else if (conversa.primaryDocumentId == documentoId || conversa.primaryDocumentId.isNullOrBlank()) {
                conversaDao.updatePrimaryDocument(
                    id = conversaId,
                    documentoId = remainingIds.first(),
                    mode = "DOCUMENT_STUDY",
                    targetLanguage = conversa.targetLanguage,
                    confidence = conversa.targetLanguageConfidence
                )
            }
        }
        conversaDao.touchConversa(conversaId)
    }

    /**
     * Envia mensagem do usuário, processa candidatos locais, monta o ContextPack enxuto,
     * executa a inferência e registra os vereditos e eventuais conselhos de gramática.
     */
    suspend fun enviarMensagemEstudante(
        texto: String,
        config: LLMConfig,
        onStreamingChunk: ((String) -> Unit)? = null,
        onAiReplyReady: (String) -> Unit,
        skipUserInsert: Boolean = false,
        uiLanguage: String = NativeLanguage.BCP47_CODE,
        precomputedUserMsgId: String? = null,
        excludeDocumentContext: Boolean = false,
        onBeforePersistAiReply: (() -> Unit)? = null,
        /** Chamado logo após o ContextPack ficar pronto, antes da chamada ao LLM (GenerationPhase.PREFILL). */
        onContextReady: (() -> Unit)? = null
    ): Pair<TutorTurnResult, String> = withContext(Dispatchers.IO) {
        val activeExisting = _activeConversaId.value
            .takeIf { it.isNotBlank() }
            ?.let { conversaDao.getConversaById(it) }
        val conversaId = if (activeExisting != null && LanguageCatalog.normalizeToBcp47(activeExisting.targetLanguage) != null) {
            activeExisting.id
        } else {
            ensureDefaultConversaExists()
                ?: throw TargetLanguageNotConfiguredException("Escolha o idioma que você quer aprender antes de conversar.")
        }
        val conversaObj = conversaDao.getConversaById(conversaId)
        val sessionTargetLanguage = LanguageCatalog.normalizeToBcp47(conversaObj?.targetLanguage)
            ?: languageSettings.getTargetLanguage()
            ?: throw TargetLanguageNotConfiguredException("Escolha o idioma que você quer aprender antes de conversar.")
        val userMsgId: String
        if (skipUserInsert) {
            userMsgId = mensagemDao.getUltimasMensagens(conversaId, limit = 1)
                .firstOrNull { it.autor.equals("USER", ignoreCase = true) }?.id
                ?: UUID.randomUUID().toString()
        } else {
            userMsgId = precomputedUserMsgId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            // 1. Salva a mensagem do usuário no banco Room
            val userEntity = MensagemEntity(
                id = userMsgId,
                conversaId = conversaId,
                autor = "USER",
                texto = texto,
                bonusWordsJson = "[]",
                criadaEm = System.currentTimeMillis(),
                wordCount = WordCounter.count(texto, sessionTargetLanguage)
            )
            mensagemDao.insertMensagem(userEntity)
            conversaDao.touchConversa(conversaId)
        }

        // 2. Coleta contexto isolado da sessão com orçamento por perfil (Cloud vs On-Device)
        val budgetProfile = if (config.provider == LLMProvider.NATIVE) {
            ContextBudgetProfile.ON_DEVICE
        } else {
            ContextBudgetProfile.CLOUD
        }
        val sessionTargetForLearned = LanguageCatalog.normalizeToBcp47(conversaObj?.targetLanguage)
            ?: languageSettings.getTargetLanguage()
        val allLemmasGlobal = vocabularyRepository.lemmasState.value
        val lemmaFormsMap = lemmaFormsMapFor(allLemmasGlobal)
        val detectedCandidates = UsageEvaluator.detectLemmaCandidates(texto, lemmaFormsMap)
        val isLocalModel = config.provider == LLMProvider.NATIVE

        // #11 (ADR 0058): consultas Room independentes em paralelo; lemas/documentos da sessão via IN (...).
        val gathered = coroutineScope {
            val learnedDeferred = async {
                if (sessionTargetForLearned != null) {
                    usoPalavraDao.getPalavrasAprendidasByLanguageFlow(
                        language = sessionTargetForLearned,
                        minUsos = 3,
                        minDias = 2
                    ).first()
                } else {
                    emptyList<String>()
                }
            }
            val recentDeferred = async {
                mensagemDao.getUltimasMensagens(conversaId, limit = budgetProfile.maxRecentMessages + 1)
            }
            val errorsDeferred = async {
                erroGramaticaDao.getUltimosErrosForConversa(conversaId, limit = 10)
            }
            val docIdsThisChat = if (excludeDocumentContext) emptyList() else conversaDao.getDocumentoIdsForConversa(conversaId)
            val sessionDocIds = if (excludeDocumentContext) {
                emptyList()
            } else {
                (listOfNotNull(conversaObj?.primaryDocumentId?.takeIf { it.isNotBlank() }) + docIdsThisChat)
                    .distinct()
            }
            val lemaIdsDeferred = async {
                if (sessionDocIds.isEmpty()) emptySet<String>() else lemaOcorrenciaDao.getLemaIdsForDocumentos(sessionDocIds).toSet()
            }
            val docContextDeferred = async<com.example.data.document.RetrievedMultiDocumentContext?> {
                if (sessionDocIds.isEmpty()) return@async null
                val byId = documentoDao.getDocumentosByIds(sessionDocIds).associateBy { it.id }
                val attachedDocs = sessionDocIds.mapNotNull { byId[it] }
                if (attachedDocs.isEmpty()) return@async null
                runCatching {
                    DocumentContextRetriever.retrieveMultiple(
                        documentos = attachedDocs,
                        userQuery = texto,
                        chunkDao = documentoChunkDao,
                        isLocalModel = isLocalModel
                    )
                }.getOrNull()
            }
            ChatContextQueries(
                learnedGlobal = learnedDeferred.await(),
                recentRaw = recentDeferred.await(),
                frequentErrors = errorsDeferred.await(),
                sessionLemmaIds = lemaIdsDeferred.await(),
                retrievedDocs = docContextDeferred.await()
            )
        }
        val allLearnedGlobal = gathered.learnedGlobal
        val chatDocLemmas = if (gathered.sessionLemmaIds.isEmpty()) {
            emptyList()
        } else {
            allLemmasGlobal.filter { it.id in gathered.sessionLemmaIds }
        }

        val nicheVocabulary = chatDocLemmas
            .sortedWith(compareByDescending<LemmaItem> { it.tier.name == "NICHE" }.thenByDescending { it.priorityScore })
            .take(budgetProfile.maxNicheVocabItems)
            .map { it.lemma }

        val retrieved = gathered.retrievedDocs
        val documentContextBlock = retrieved?.formattedContextBlock ?: ""
        val documentTitle = retrieved?.combinedTitle ?: ""
        val documentSummary = retrieved?.combinedSummary ?: ""

        val recentEntities = gathered.recentRaw
            .reversed()
            .filterNot { it.id == userMsgId }
            .takeLast(budgetProfile.maxRecentMessages)
        val isFirstAiReply = recentEntities.none { it.autor.equals("AI", ignoreCase = true) }
        val rollingSummary = conversaObj?.resumo ?: ""

        val lastAiMessage = recentEntities.filter { it.autor == "AI" }.lastOrNull()?.texto
        val isEcho = UsageEvaluator.isEchoOrParrot(texto, lastAiMessage)

        val frequentErrors = gathered.frequentErrors

        val normalizedUiLang = LanguageCatalog.normalizeToBcp47(uiLanguage) ?: NativeLanguage.BCP47_CODE
        val uiIso = LanguageCatalog.normalizeIsoCode(uiLanguage) ?: NativeLanguage.ISO_CODE
        val sessionIso = LanguageCatalog.normalizeIsoCode(sessionTargetLanguage)
        val skipTranslation = sessionIso != null && sessionIso.equals(uiIso, ignoreCase = true)

        val prefsNow = studyPreferences.current
        val manualCefr = prefsNow.manualCefrLevel.takeIf { !it.equals("AUTO", ignoreCase = true) }
        val (rpTitle, rpContext) = if (prefsNow.conversationMode == ChatConversationMode.ROLEPLAY) {
            RoleplayScenarioCatalog.resolveTitleAndContext(
                context,
                prefsNow.roleplayScenarioId,
                sessionTargetLanguage
            )
        } else {
            "" to ""
        }
        val nowMs = System.currentTimeMillis()
        val dueWords = allLemmasGlobal
            .filter { !it.isSuspended && !it.isIgnored && it.retentionState >= 1 && it.dueAt <= nowMs }
            .sortedBy { it.dueAt }
            .take(3)
            .map { it.lemma }

        val contextPack = ContextPackBuilder.build(
            learnedWordsGlobal = allLearnedGlobal,
            chatDocumentLemmas = chatDocLemmas,
            candidateLemmasDetected = if (isEcho) emptyList() else detectedCandidates,
            frequentErrors = frequentErrors,
            rollingSummary = rollingSummary,
            recentHistory = recentEntities,
            srsDueOrRecentWords = dueWords,
            cefrLevelOverride = manualCefr,
            documentContextBlock = documentContextBlock,
            documentTitle = documentTitle,
            targetLanguage = sessionTargetLanguage,
            budgetProfile = budgetProfile,
            documentSummary = documentSummary,
            nicheVocabulary = nicheVocabulary,
            uiLanguage = normalizedUiLang,
            correctionRigor = prefsNow.correctionRigor,
            responseLength = prefsNow.responseLength,
            conversationMode = prefsNow.conversationMode,
            roleplayScenarioTitle = rpTitle,
            roleplayScenarioContext = rpContext
        )
        onContextReady?.invoke()

        // 4. Fluxo desacoplado em 2 fases (I-04): Fase 1 imediata + Fase 2 assíncrona no Cloud / SKIPPED no NATIVE
        // No modo NATIVE (GGUF on-device), manter Fase 1 conversacional evita gerar JSON monolítico lento em CPU mobile.
        if ((config.twoPhaseStreamingEnabled || config.provider == LLMProvider.NATIVE) && onStreamingChunk != null) {
            suspend fun runPhase1(pack: ContextPack): Pair<String, String> =
                llmManager.generateConversationReplyPhase1(
                    userMessage = texto,
                    contextPack = pack,
                    config = config,
                    onStreamingChunk = onStreamingChunk
                )

            var (replyText, modelUsed) = runPhase1(contextPack)
            var mismatchNotice = if (!isEcho) {
                detectReplyLanguageMismatch(replyText, sessionTargetLanguage)
            } else {
                null
            }

            if (mismatchNotice != null && config.nativeLanguageRegenEnabled && isLocalOnDeviceProvider(config)) {
                _streamingResetSignal.tryEmit(Unit)
                val secondAttempt = try {
                    runPhase1(contextPack.withLanguageReinforcement())
                } catch (ce: kotlin.coroutines.cancellation.CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    null
                }
                if (secondAttempt != null) {
                    val (reply2, model2) = secondAttempt
                    val secondMismatch = detectReplyLanguageMismatch(reply2, sessionTargetLanguage)
                    val succeeded = secondMismatch == null
                    com.example.data.diagnostics.AppErrorReporter.report(
                        domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
                        code = "INFO-REPLY-LANGUAGE-REGEN",
                        operation = "ChatRepository.enviarMensagemEstudante",
                        throwable = null,
                        userMessage = if (succeeded) {
                            "Idioma da resposta corrigido automaticamente."
                        } else {
                            "Regeneração automática manteve idioma divergente."
                        },
                        severity = com.example.data.diagnostics.ErrorSeverity.WARN,
                        metadata = mapOf(
                            "success" to succeeded.toString(),
                            "model" to model2
                        )
                    )
                    if (succeeded) {
                        replyText = reply2
                        modelUsed = model2
                        mismatchNotice = null
                    } else {
                        onStreamingChunk(replyText)
                    }
                } else {
                    onStreamingChunk(replyText)
                }
            }

            val aiMsgId = UUID.randomUUID().toString()
            // ADR 0058: Fase 2 on-device é opt-in (LLMConfig.onDevicePhase2Enabled, padrão false).
            val isNativeOffline = config.provider == LLMProvider.NATIVE && !config.onDevicePhase2Enabled
            val initialStatus = if (isNativeOffline) "SKIPPED" else "PENDING"

            val (extractedReformulation, conversationBody) = extractFirstLineReformulation(replyText)
            val aiEntity = MensagemEntity(
                id = aiMsgId,
                conversaId = conversaId,
                autor = "AI",
                texto = conversationBody,
                bonusWordsJson = "[]",
                criadaEm = System.currentTimeMillis(),
                correctedText = extractedReformulation,
                needsCorrection = extractedReformulation.isNotBlank(),
                wordCount = WordCounter.count(conversationBody, sessionTargetLanguage),
                analysisStatus = initialStatus
            )
            onBeforePersistAiReply?.invoke()
            mensagemDao.insertMensagem(aiEntity)
            _lastPersistedAiMessageId.value = aiMsgId
            conversaDao.touchConversa(conversaId)
            maybeScheduleAutoTitle(
                conversa = conversaObj,
                isFirstAiReply = isFirstAiReply,
                userMessage = texto,
                aiReply = conversationBody,
                uiLanguage = normalizedUiLang,
                config = config
            )
            maybeTriggerPostTurnSrsCard(allLemmasGlobal)
            onAiReplyReady(conversationBody)
            // C9: verificação do idioma da resposta (modelos pequenos on-device respondem em pt/en).
            mismatchNotice?.let { notice ->
                _languageMismatchNotice.value = notice
                com.example.data.diagnostics.AppErrorReporter.report(
                    domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
                    code = "WARN-REPLY-LANGUAGE-MISMATCH",
                    operation = "ChatRepository.enviarMensagemEstudante",
                    throwable = null,
                    userMessage = notice,
                    severity = com.example.data.diagnostics.ErrorSeverity.WARN,
                    metadata = mapOf("backend" to modelUsed.orEmpty(), "expected" to sessionTargetLanguage.orEmpty())
                )
            }

            if (isNativeOffline) {
                val updatedLocalSummary = buildLocalRollingSummary(
                    previousSummary = rollingSummary,
                    userMessage = texto,
                    aiReply = replyText,
                    maxChars = budgetProfile.maxRollingSummaryChars
                )
                if (updatedLocalSummary.isNotBlank()) {
                    com.example.data.diagnostics.AppErrorReporter.runCatchingReported(
                        domain = com.example.data.diagnostics.ErrorDomain.STORAGE_SECURITY,
                        code = "ERR-CHAT-LOCAL-SUMMARY",
                        operation = "ChatRepository.enviarMensagemEstudante(updateLocalSummary)",
                        userMessage = "Falha ao atualizar resumo local da conversa.",
                        severity = com.example.data.diagnostics.ErrorSeverity.WARN
                    ) {
                        conversaDao.updateResumo(conversaId, updatedLocalSummary)
                    }
                }
                dailySessionRepository.recordChatTurn(sessionTargetLanguage)
            } else {
                // C4: a Fase 2 fica rastreável por aiMsgId para ser cancelada se o turno for
                // apagado (Regenerar / Editar / Excluir) antes de ela terminar.
                val phase2Job = scope.launch {
                    val phase2Res = llmManager.runPedagogicalAnalysisPhase2(
                        userMessage = texto,
                        tutorReply = conversationBody,
                        contextPack = contextPack,
                        config = config,
                        skipTranslation = skipTranslation
                    )
                    persistPhase2Outcome(
                        conversaId = conversaId,
                        userMsgId = userMsgId,
                        aiMsgId = aiMsgId,
                        isEcho = isEcho,
                        skipTranslation = skipTranslation,
                        phase2Res = phase2Res
                    )
                }
                phase2Jobs[aiMsgId] = phase2Job
                phase2Job.invokeOnCompletion { phase2Jobs.remove(aiMsgId, phase2Job) }
            }

            return@withContext TutorTurnResult(
                replyText = conversationBody,
                correctedText = extractedReformulation,
                needsCorrection = extractedReformulation.isNotBlank()
            ) to modelUsed
        }

        // Fluxo síncrono (twoPhaseStreamingEnabled == false ou onStreamingChunk == null)
        val (rawTurnResult, modelUsed) = llmManager.generateTutorTurn(
            userMessage = texto,
            contextPack = contextPack,
            config = config,
            onStreamingChunk = onStreamingChunk
        )
        val turnResult = if (skipTranslation) {
            rawTurnResult.copy(replyTranslation = "")
        } else {
            rawTurnResult
        }

        if (turnResult.parseFailed || turnResult.replyText.isBlank()) {
            throw IllegalStateException("Não foi possível interpretar a resposta do tutor. Toque em tentar novamente.")
        }

        val (fallbackReformulation, cleanBody) = if (turnResult.correctedText.isBlank()) {
            extractFirstLineReformulation(turnResult.replyText)
        } else {
            "" to turnResult.replyText.trim()
        }
        val aiReformulation = turnResult.correctedText.trim().ifBlank { fallbackReformulation }
        val finalTurnResult = turnResult.copy(
            replyText = cleanBody,
            correctedText = aiReformulation
        )

        val aiMsgId = UUID.randomUUID().toString()
        val bonusWordsJson = serializeBonusWords(finalTurnResult.newWords)
        val suggestedJson = JSONArray(finalTurnResult.suggestedVocabulary).toString()
        val mainTipStr = formatGrammarTip(finalTurnResult)
        val aiEntity = MensagemEntity(
            id = aiMsgId,
            conversaId = conversaId,
            autor = "AI",
            texto = cleanBody,
            bonusWordsJson = bonusWordsJson,
            criadaEm = System.currentTimeMillis(),
            correctedText = aiReformulation,
            needsCorrection = finalTurnResult.needsCorrection || aiReformulation.isNotBlank(),
            replyTranslation = finalTurnResult.replyTranslation,
            mainTipText = mainTipStr,
            suggestedVocabJson = suggestedJson,
            wordCount = WordCounter.count(cleanBody, sessionTargetLanguage),
            analysisStatus = "DONE"
        )
        onBeforePersistAiReply?.invoke()
        mensagemDao.insertMensagem(aiEntity)
        _lastPersistedAiMessageId.value = aiMsgId
        conversaDao.touchConversa(conversaId)
        maybeScheduleAutoTitle(
            conversa = conversaObj,
            isFirstAiReply = isFirstAiReply,
            userMessage = texto,
            aiReply = cleanBody,
            uiLanguage = normalizedUiLang,
            config = config
        )
        maybeTriggerPostTurnSrsCard(allLemmasGlobal)
        persistSideEffects(conversaId, userMsgId, isEcho, finalTurnResult)

        onAiReplyReady(cleanBody)
        finalTurnResult to modelUsed
    }

    /** Resultado das consultas paralelas de contexto do turno (#11 / ADR 0058). */
    private class ChatContextQueries(
        val learnedGlobal: List<String>,
        val recentRaw: List<MensagemEntity>,
        val frequentErrors: List<ErroGramatica>,
        val sessionLemmaIds: Set<String>,
        val retrievedDocs: com.example.data.document.RetrievedMultiDocumentContext?
    )

    /**
     * Cache do mapa lema → formas (#11 / ADR 0058). Recalculado somente quando a lista de lemas
     * do [VocabularyRepository] muda de identidade (novo snapshot do StateFlow).
     */
    @Volatile
    private var lemmaFormsCache: Pair<List<LemmaItem>, Map<String, List<String>>>? = null

    private fun lemmaFormsMapFor(lemmas: List<LemmaItem>): Map<String, List<String>> {
        val cached = lemmaFormsCache
        if (cached != null && cached.first === lemmas) return cached.second
        val built = lemmas.associate { item ->
            item.lemma to (item.variations.map { it.form } + item.lemma)
        }
        lemmaFormsCache = lemmas to built
        return built
    }

    private fun maybeScheduleAutoTitle(
        conversa: Conversa?,
        isFirstAiReply: Boolean,
        userMessage: String,
        aiReply: String,
        uiLanguage: String,
        config: LLMConfig
    ) {
        if (!isFirstAiReply || conversa == null) return
        if (conversa.mode != "FREE" && conversa.mode != "FREE_CHAT") return
        if (conversa.titleSource != Conversa.TITLE_SOURCE_DEFAULT) return

        scope.launch {
            runCatching {
                val candidate = if (config.provider == LLMProvider.NATIVE) {
                    LLMManager.buildLocalHeuristicTitle(userMessage)
                } else {
                    llmManager.generateConversationTitle(
                        userMessage = userMessage,
                        aiReply = aiReply,
                        uiLanguage = uiLanguage,
                        config = config
                    ).getOrNull().orEmpty()
                }
                if (candidate.isNotBlank()) {
                    conversaDao.updateAutoTitleIfDefault(conversa.id, candidate)
                }
            }.onFailure { err ->
                android.util.Log.w("ChatRepository", "Auto-título ignorado: ${err.message}")
            }
        }
    }

    /**
     * Dispara a Fase 2 sob demanda para mensagens marcadas como SKIPPED (modo offline)
     * ou FAILED, atualizando o registro por ID de forma isolada e sem lançar erro global.
     */
    suspend fun analyzeMessageOnDemand(
        aiMessageId: String,
        config: LLMConfig,
        uiLanguage: String = NativeLanguage.BCP47_CODE
    ): Boolean = withContext(Dispatchers.IO) {
        val aiMsg = mensagemDao.getMensagemById(aiMessageId) ?: return@withContext false
        if (!aiMsg.autor.equals("AI", ignoreCase = true)) return@withContext false

        val allMsgs = mensagemDao.getMensagensForConversa(aiMsg.conversaId)
        val aiIndex = allMsgs.indexOfFirst { it.id == aiMessageId }
        val userMsg = if (aiIndex > 0) {
            allMsgs.subList(0, aiIndex).lastOrNull { it.autor.equals("USER", ignoreCase = true) }
        } else {
            allMsgs.lastOrNull { it.autor.equals("USER", ignoreCase = true) && it.criadaEm <= aiMsg.criadaEm }
        } ?: return@withContext false

        mensagemDao.updateAnalysisStatus(aiMessageId, "PENDING")

        val conversaObj = conversaDao.getConversaById(aiMsg.conversaId)
        val sessionTargetLanguage = LanguageCatalog.normalizeToBcp47(conversaObj?.targetLanguage)
            ?: languageSettings.getTargetLanguage()
            ?: return@withContext false
        val allLearnedGlobal = usoPalavraDao.getPalavrasAprendidasByLanguageFlow(
            language = sessionTargetLanguage,
            minUsos = 3,
            minDias = 2
        ).first()
        val allLemmasGlobal = vocabularyRepository.lemmasState.value
        val lemmaFormsMap = lemmaFormsMapFor(allLemmasGlobal)
        val detectedCandidates = UsageEvaluator.detectLemmaCandidates(userMsg.texto, lemmaFormsMap)
        val normalizedUiLang = LanguageCatalog.normalizeToBcp47(uiLanguage) ?: NativeLanguage.BCP47_CODE
        val uiIso = LanguageCatalog.normalizeIsoCode(uiLanguage) ?: NativeLanguage.ISO_CODE
        val sessionIso = LanguageCatalog.normalizeIsoCode(sessionTargetLanguage)
        val skipTranslation = sessionIso != null && sessionIso.equals(uiIso, ignoreCase = true)

        val prefsNow = studyPreferences.current
        val manualCefr = prefsNow.manualCefrLevel.takeIf { !it.equals("AUTO", ignoreCase = true) }
        val (rpTitle, rpContext) = if (prefsNow.conversationMode == ChatConversationMode.ROLEPLAY) {
            RoleplayScenarioCatalog.resolveTitleAndContext(
                context,
                prefsNow.roleplayScenarioId,
                sessionTargetLanguage
            )
        } else {
            "" to ""
        }

        val contextPack = ContextPackBuilder.build(
            learnedWordsGlobal = allLearnedGlobal,
            chatDocumentLemmas = emptyList(),
            candidateLemmasDetected = detectedCandidates,
            frequentErrors = erroGramaticaDao.getUltimosErrosForConversa(aiMsg.conversaId, limit = 10),
            rollingSummary = conversaObj?.resumo.orEmpty(),
            recentHistory = allMsgs.takeLast(ContextBudgetProfile.CLOUD.maxRecentMessages),
            cefrLevelOverride = manualCefr,
            targetLanguage = sessionTargetLanguage,
            budgetProfile = if (config.provider == LLMProvider.NATIVE) ContextBudgetProfile.ON_DEVICE else ContextBudgetProfile.CLOUD,
            uiLanguage = normalizedUiLang,
            correctionRigor = prefsNow.correctionRigor,
            responseLength = prefsNow.responseLength,
            conversationMode = prefsNow.conversationMode,
            roleplayScenarioTitle = rpTitle,
            roleplayScenarioContext = rpContext
        )

        runCatching { mensagemDao.updateAnalysisStatus(aiMsg.id, "PENDING") }
        val phase2Res = llmManager.runPedagogicalAnalysisPhase2(
            userMessage = userMsg.texto,
            tutorReply = aiMsg.texto,
            contextPack = contextPack,
            config = config,
            skipTranslation = skipTranslation
        )
        persistPhase2Outcome(
            conversaId = aiMsg.conversaId,
            userMsgId = userMsg.id,
            aiMsgId = aiMsg.id,
            isEcho = false,
            skipTranslation = skipTranslation,
            phase2Res = phase2Res
        )
        phase2Res.isSuccess
    }

    private suspend fun persistPhase2Outcome(
        conversaId: String,
        userMsgId: String,
        aiMsgId: String,
        isEcho: Boolean,
        skipTranslation: Boolean,
        phase2Res: Result<TutorTurnResult>
    ) {
        // C4: turno apagado durante a análise → nenhum efeito colateral (usos, erros, resumo).
        val currentAiMsg = mensagemDao.getMensagemById(aiMsgId) ?: return
        val turnResult = phase2Res.getOrNull()
        if (turnResult == null) {
            runCatching { mensagemDao.updateAnalysisStatus(aiMsgId, "FAILED") }
            val failure = phase2Res.exceptionOrNull()
            com.example.data.diagnostics.AppErrorReporter.report(
                domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
                code = "ERR-CHAT-PHASE2-ANALYSIS",
                operation = "ChatRepository.persistPhase2Outcome",
                throwable = failure,
                userMessage = "A análise pedagógica deste turno falhou. Use 'Tentar análise' na mensagem.",
                severity = com.example.data.diagnostics.ErrorSeverity.WARN,
                metadata = mapOf("aiMsgId" to aiMsgId)
            )
            _phase2FailureNotice.value = "Análise pedagógica falhou neste turno. Toque em 'Tentar análise' na mensagem."
            return
        }
        runCatching {
            val allowCorrection = studyPreferences.current.correctionRigor != com.example.core.study.CorrectionRigor.NONE
            if (allowCorrection && currentAiMsg.correctedText.isBlank() && turnResult.correctedText.isNotBlank()) {
                mensagemDao.updateAiCorrection(
                    id = aiMsgId,
                    correctedText = turnResult.correctedText.trim(),
                    needsCorrection = turnResult.needsCorrection
                )
            }
            val bonusWordsJson = serializeBonusWords(turnResult.newWords)
            val suggestedJson = JSONArray(turnResult.suggestedVocabulary).toString()
            val mainTipStr = formatGrammarTip(turnResult)
            val replyTranslation = if (skipTranslation) "" else turnResult.replyTranslation
            mensagemDao.updateAiAnalysis(
                id = aiMsgId,
                bonusWordsJson = bonusWordsJson,
                replyTranslation = replyTranslation,
                mainTipText = mainTipStr,
                suggestedVocabJson = suggestedJson,
                analysisStatus = "DONE"
            )
            persistSideEffects(conversaId, userMsgId, isEcho, turnResult)
            _phase2FailureNotice.value = null
        }.onFailure { err ->
            runCatching { mensagemDao.updateAnalysisStatus(aiMsgId, "FAILED") }
            com.example.data.diagnostics.AppErrorReporter.report(
                domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
                code = "ERR-CHAT-PHASE2-ANALYSIS",
                operation = "ChatRepository.persistPhase2Outcome",
                throwable = err,
                userMessage = "Erro ao salvar análise pedagógica deste turno.",
                severity = com.example.data.diagnostics.ErrorSeverity.WARN,
                metadata = mapOf("aiMsgId" to aiMsgId)
            )
            _phase2FailureNotice.value = "Análise pedagógica falhou neste turno. Toque em 'Tentar análise' na mensagem."
        }
    }

    private suspend fun persistSideEffects(
        conversaId: String,
        userMsgId: String,
        isEcho: Boolean,
        turnResult: TutorTurnResult
    ) {
        if (!isEcho && turnResult.verdicts.isNotEmpty()) {
            val diaHoje = UsageEvaluator.currentEpochDay()
            val newlyUsed = mutableSetOf<String>()
            for (v in turnResult.verdicts) {
                usoPalavraDao.insertUso(
                    UsoPalavra(
                        lemma = v.lemma.lowercase(),
                        mensagemId = userMsgId,
                        conversaId = conversaId,
                        diaEpoch = diaHoje,
                        veredito = if (v.correct) "CORRETO" else "INCORRETO"
                    )
                )
                if (v.correct) {
                    newlyUsed.add(v.lemma.lowercase())
                }
            }
            if (newlyUsed.isNotEmpty()) {
                _usedTargetLemmas.value = _usedTargetLemmas.value + newlyUsed
                val returnCardId = dailySessionRepository.stateFlow.value.returnToCardId
                if (!returnCardId.isNullOrBlank()) {
                    val matched = vocabularyRepository.lemmasState.value.firstOrNull {
                        it.id == returnCardId && it.lemma.lowercase() in newlyUsed
                    }
                    if (matched != null) {
                        _postTurnSrsCard.value = matched
                    }
                }
            }
        }
        val activeLang = languageSettings.getTargetLanguageSync()
        if (!activeLang.isNullOrBlank()) {
            dailySessionRepository.recordChatTurn(activeLang)
        }
        if (turnResult.grammarTip != null) {
            val tip = turnResult.grammarTip
            erroGramaticaDao.insertErro(
                ErroGramatica(
                    conversaId = conversaId,
                    mensagemId = userMsgId,
                    regra = tip.rule.code,
                    trecho = tip.snippet,
                    correcao = tip.correction,
                    explicacao = tip.explanationPt
                )
            )
        }
        if (!turnResult.rollingSummary.isNullOrBlank()) {
            conversaDao.updateResumo(conversaId, turnResult.rollingSummary)
        }
    }

    private fun formatGrammarTip(turnResult: TutorTurnResult): String {
        val tipText = turnResult.grammarTip?.let { tip ->
            when {
                tip.explanationPt.isNotBlank() && tip.correction.isNotBlank() ->
                    "${tip.explanationPt} (Ex: ${tip.correction})"
                tip.explanationPt.isNotBlank() -> tip.explanationPt
                tip.correction.isNotBlank() -> "Forma sugerida: ${tip.correction}"
                else -> ""
            }
        }.orEmpty()
        if (tipText.isNotBlank()) return tipText
        return turnResult.usageFeedback.trim()
    }

    private fun maybeTriggerPostTurnSrsCard(allLemmasGlobal: List<LemmaItem>) {
        val now = System.currentTimeMillis()
        if (now - sessionStartTimeMs > 15L * 60_000L) {
            sessionStartTimeMs = now
            turnCountInSession = 0
            srsCardsShownInSession = 0
        }
        turnCountInSession++
        if (turnCountInSession > 0 && turnCountInSession % 4 == 0 && srsCardsShownInSession < 3) {
            val todayEpoch = com.example.flashcards.FlashcardAdaptiveEngine.epochDay(now)
            val dueCard = allLemmasGlobal
                .filter {
                    !it.isSuspended &&
                        !it.isIgnored &&
                        it.buriedUntilEpochDay < todayEpoch &&
                        it.retentionState < 3 &&
                        it.dueAt <= now
                }
                .minByOrNull { it.dueAt }
            if (dueCard != null) {
                _postTurnSrsCard.value = dueCard
                srsCardsShownInSession++
            }
        }
    }

    private fun serializeBonusWords(list: List<com.example.data.llm.BonusWordItem>): String {
        val arr = JSONArray()
        for (item in list) {
            arr.put(JSONObject().apply {
                put("word", item.word)
                put("translation", item.translationPt)
            })
        }
        return arr.toString()
    }

    suspend fun reviewPostTurnSrsCard(lemmaId: String, rating: Int): Int = withContext(Dispatchers.IO) {
        val fsrsRating = when (rating) {
            0 -> com.example.model.FSRSRating.AGAIN
            1 -> com.example.model.FSRSRating.HARD
            2 -> com.example.model.FSRSRating.GOOD
            else -> com.example.model.FSRSRating.EASY
        }
        val nextDays = vocabularyRepository.reviewLemmaWithFsrs(
            id = lemmaId,
            rating = fsrsRating,
            desiredRetention = studyPreferences.current.desiredRetention
        )
        _postTurnSrsCard.value = null
        nextDays
    }

    fun dismissPostTurnSrsCard() {
        _postTurnSrsCard.value = null
    }

    companion object {
        fun escapeSqlLikePattern(raw: String): String {
            val escaped = raw
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
            return "%$escaped%"
        }
        /**
         * Calcula (intervalDays, nextRetentionState) para os ratings SRS:
         * - 0 (AGAIN / Errei): 0 dias (+12h), retentionState = 0
         * - 1 (HARD / Difícil): 1 dia, retentionState = 1
         * - 2 (GOOD / Lembrei): 3 dias, retentionState = (atual + 1).coerceAtMost(3)
         * - 3 (EASY / Fácil): 7 dias, retentionState = (atual + 2).coerceAtMost(3)
         */
        fun computeSrsSchedule(currentRetention: Int, rating: Int): Pair<Int, Int> {
            val nextDays = when (rating) {
                0 -> 0
                1 -> 1
                2 -> 3
                else -> 7
            }
            val nextRetention = when (rating) {
                0 -> 0
                1 -> 1
                2 -> (currentRetention + 1).coerceAtMost(3)
                else -> (currentRetention + 2).coerceAtMost(3)
            }
            return nextDays to nextRetention
        }

        /** C9: tamanho mínimo para a heurística do [com.example.data.language.LanguageDetector] ser confiável. */
        /**
         * C9 parte 2: considera on-device o provedor `NATIVE` e `OLLAMA` apontando para loopback.
         */
        internal fun isLocalOnDeviceProvider(config: LLMConfig): Boolean {
            if (config.provider == LLMProvider.NATIVE) return true
            if (config.provider == LLMProvider.OLLAMA) {
                val host = config.ollamaBaseUrl.trim().toHttpUrlOrNull()?.host?.lowercase().orEmpty()
                return host in setOf("127.0.0.1", "localhost", "::1", "10.0.2.2")
            }
            return false
        }

        private const val LANGUAGE_CHECK_MIN_CHARS = 60
        private const val LANGUAGE_CHECK_MIN_WORDS = 12

        /**
         * C9: devolve um aviso em pt-BR se [replyText] estiver, com confiança, num idioma diferente de
         * [expectedBcp47]; `null` quando está no idioma certo, quando o texto é curto demais ou quando
         * o detector não tem confiança (evita falsos positivos em respostas curtas/mistas).
         */
        internal fun detectReplyLanguageMismatch(replyText: String, expectedBcp47: String?): String? {
            val expectedIso = expectedBcp47?.substringBefore('-')?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
            val text = replyText.trim()
            if (text.length < LANGUAGE_CHECK_MIN_CHARS) return null
            if (text.split(Regex("\\s+")).size < LANGUAGE_CHECK_MIN_WORDS) return null
            val detection = com.example.data.language.LanguageDetector.detect(text)
            if (detection.isLowConfidence || detection.isoCode == "und") return null
            val detectedIso = detection.isoCode.substringBefore('-').lowercase()
            if (detectedIso == expectedIso) return null
            val expectedName = com.example.core.language.LanguageCatalog.entryOrNull(expectedIso)?.displayNamePt ?: expectedIso
            val detectedName = com.example.core.language.LanguageCatalog.entryOrNull(detectedIso)?.displayNamePt ?: detectedIso
            return "O tutor respondeu em $detectedName em vez de $expectedName. Toque em Regenerar para tentar de novo."
        }

        fun formatSrsIntervalLabel(intervalDays: Int): String = when (intervalDays) {
            0 -> "+12h"
            1 -> "+1 dia"
            else -> "+$intervalDays dias"
        }

        internal fun buildLocalRollingSummary(
            previousSummary: String,
            userMessage: String,
            aiReply: String,
            maxChars: Int = ContextBudgetProfile.ON_DEVICE.maxRollingSummaryChars
        ): String {
            val cleanUser = ContextPackBuilder.sanitizeSummary(userMessage, 90)
            val cleanAi = ContextPackBuilder.sanitizeSummary(aiReply, 90)
            val turnEssence = listOfNotNull(
                cleanUser.takeIf { it.isNotBlank() }?.let { "Aluno: $it" },
                cleanAi.takeIf { it.isNotBlank() }?.let { "Tutor: $it" }
            ).joinToString(" | ")
            if (turnEssence.isBlank()) {
                return ContextPackBuilder.sanitizeSummary(previousSummary, maxChars)
            }
            val cleanPrev = ContextPackBuilder.sanitizeSummary(previousSummary, (maxChars / 2).coerceAtLeast(40))
            val combined = if (cleanPrev.isBlank()) {
                turnEssence
            } else {
                "$cleanPrev; $turnEssence"
            }
            return ContextPackBuilder.sanitizeSummary(combined, maxChars)
        }
    }

    internal fun close() {
        scope.cancel()
    }

    suspend fun reportAiMessage(
        aiMsgId: String,
        reason: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val cleanReason = reason.trim().take(200).ifBlank { "Sem motivo especificado" }
        mensagemDao.setReport(aiMsgId, cleanReason, nowMs)
        com.example.data.diagnostics.AppErrorReporter.report(
            domain = com.example.data.diagnostics.ErrorDomain.LLM_CLOUD,
            code = "USER-REPORTED-REPLY",
            operation = "ChatRepository.reportAiMessage",
            throwable = null,
            userMessage = cleanReason,
            severity = com.example.data.diagnostics.ErrorSeverity.WARN,
            metadata = mapOf("messageId" to aiMsgId),
            nowMs = nowMs
        )
    }

    suspend fun getReportedMessages(): List<MensagemEntity> = mensagemDao.getReported()

    private fun MensagemEntity.toChatMessage(): ChatMessage {
        val bonusList = mutableListOf<BonusWord>()
        runCatching {
            val arr = JSONArray(bonusWordsJson)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val word = obj.getString("word")
                val trans = obj.getString("translation")
                val start = texto.indexOf(word, ignoreCase = true)
                val end = if (start >= 0) start + word.length else 0
                bonusList.add(BonusWord(word, trans, start.coerceAtLeast(0), end))
            }
        }
        val suggestedList = mutableListOf<String>()
        runCatching {
            val arr = JSONArray(suggestedVocabJson)
            for (i in 0 until arr.length()) {
                val w = arr.optString(i, "").trim()
                if (w.isNotBlank()) suggestedList.add(w)
            }
        }
        return ChatMessage(
            id = id,
            sender = if (autor.equals("USER", ignoreCase = true)) MessageSender.USER else MessageSender.AI,
            text = texto,
            bonusWords = bonusList,
            timestamp = criadaEm,
            correctedText = correctedText,
            needsCorrection = needsCorrection,
            replyTranslation = replyTranslation.takeIf { it.isNotBlank() },
            mainTip = mainTipText.takeIf { it.isNotBlank() },
            suggestedVocabulary = suggestedList,
            analysisStatus = analysisStatus,
            isFavorite = isFavorite,
            reportReason = reportReason,
            reportedAt = reportedAt
        )
    }
}

internal fun extractFirstLineReformulation(rawReply: String): Pair<String, String> {
    val trimmed = rawReply.replace("\r\n", "\n").trim()
    if (trimmed.isEmpty()) return "" to ""
    val firstBreak = trimmed.indexOf('\n')
    if (firstBreak < 0) return "" to trimmed
    val firstLine = trimmed.substring(0, firstBreak).trim()
    val body = trimmed.substring(firstBreak + 1).trimStart('\n', '\r', ' ', '\t').trim()
    if (firstLine.isEmpty() || body.isEmpty()) return "" to trimmed
    return firstLine to body
}
