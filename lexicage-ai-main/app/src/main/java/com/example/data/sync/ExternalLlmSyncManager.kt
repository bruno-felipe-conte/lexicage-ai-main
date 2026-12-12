package com.example.data.sync

import android.content.Context
import android.content.SharedPreferences
import com.example.data.ChatRepository
import com.example.data.StudyRhythmRepository
import com.example.data.TetrisBoardSize
import com.example.data.TextAnalyzer
import com.example.data.VocabularyRepository
import com.example.data.WordCounter
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.local.Conversa
import com.example.data.local.ConversaDocumento
import com.example.data.local.Documento
import com.example.data.local.ErroGramatica
import com.example.data.local.Lema
import com.example.data.local.LemaOcorrencia
import com.example.data.local.LexiCageDatabase
import com.example.data.local.MensagemEntity
import com.example.data.local.UsoPalavra
import com.example.data.local.Variacao
import com.example.data.tetris.VocabTetrisRepository
import com.example.model.LemmaItem
import com.example.model.RetentionLevel
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Orquestrador de pré-visualização (dry-run), merge conservador e idempotência
 * para sessões externas importadas via `lexicage_sync_v1` (E52 / RF-135).
 */
class ExternalLlmSyncManager(
    context: Context,
    private val db: LexiCageDatabase,
    private val vocabularyRepository: VocabularyRepository,
    private val chatRepository: ChatRepository,
    private val vocabTetrisRepository: VocabTetrisRepository,
    private val studyRhythmRepository: StudyRhythmRepository
) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    suspend fun buildDryRunPreview(payload: ExternalSyncPayload): ExternalSyncDryRunPreview =
        withContext(Dispatchers.IO) {
            val lemaDao = db.lemaDao()
            val wordPreviews = payload.words.mapIndexed { index, word ->
                val existing = lemaDao.getLemaByLanguageAndWord(payload.language, word.lemma)
                val existsInDb = existing != null
                val existingState = existing?.retentionState ?: RetentionLevel.NEW.code
                val isMastered = existingState >= RetentionLevel.MASTERED.code
                val willFillEmptyTranslation = existing != null &&
                    existing.traducao.isBlank() &&
                    word.translation.isNotBlank()
                val willApplyFsrs = word.rating != null

                ExternalSyncWordPreview(
                    index = index,
                    input = word,
                    existsInDb = existsInDb,
                    existingRetentionState = existingState,
                    willFillEmptyTranslation = willFillEmptyTranslation,
                    willApplyFsrs = willApplyFsrs,
                    isMasteredProtected = isMastered
                )
            }

            val isDuplicate = isAlreadyImported(payload.sessionKey) || isAlreadyImported(payload.contentHash)
            val warnings = buildList {
                if (isDuplicate) {
                    add("Esta sessão externa já foi importada anteriormente.")
                }
                val masteredCount = wordPreviews.count { it.isMasteredProtected }
                if (masteredCount > 0) {
                    add("$masteredCount palavra(s) já dominada(s) serão mantidas no nível máximo.")
                }
            }

            ExternalSyncDryRunPreview(
                payload = payload,
                wordPreviews = wordPreviews,
                isDuplicateSession = isDuplicate,
                warnings = warnings
            )
        }

    suspend fun commitSync(
        preview: ExternalSyncDryRunPreview,
        selectedWordIndices: Set<Int>,
        selectedErrorIndices: Set<Int>,
        saveConversation: Boolean,
        boardSize: TetrisBoardSize = TetrisBoardSize.STANDARD_8X8,
        allowDuplicateOverride: Boolean = false,
        /**
         * Progresso real da oficialização (itens gravados / total de palavras + erros
         * selecionados), chamado na thread de IO. O chamador limita a frequência na UI.
         */
        onProgress: ((done: Int, total: Int) -> Unit)? = null
    ): Result<ExternalSyncCommitResult> = withContext(Dispatchers.IO) {
        try {
            val payload = preview.payload
            if (preview.isDuplicateSession && !allowDuplicateOverride) {
                return@withContext Result.success(
                    ExternalSyncCommitResult(skippedAsDuplicate = true)
                )
            }

            val selectedWords = preview.wordPreviews.filter { it.index in selectedWordIndices }
            val selectedErrors = payload.grammarErrors.filterIndexed { idx, _ -> idx in selectedErrorIndices }

            if (selectedWords.isEmpty() && selectedErrors.isEmpty() && !(saveConversation && payload.summary.isNotBlank())) {
                return@withContext Result.failure(
                    IllegalArgumentException("Selecione ao menos uma palavra, erro ou resumo para oficializar.")
                )
            }

            val nowMs = System.currentTimeMillis()
            val keySuffix = payload.sessionKey.take(12)
            val docId = "doc_ext_$keySuffix"

            var createdConversationId: String? = null
            var newWordsInserted = 0
            var existingWordsUpdated = 0
            var fsrsReviewsApplied = 0
            var usagesRecorded = 0
            var grammarErrorsRecorded = 0
            var distinctPracticed: List<String> = emptyList()

            val progressTotal = selectedWords.size + selectedErrors.size
            var progressDone = 0
            fun reportProgress() {
                if (onProgress == null || progressTotal <= 0) return
                runCatching { onProgress?.invoke(progressDone, progressTotal) }
            }
            reportProgress()

            db.withTransaction {
                if (selectedWords.isNotEmpty() || saveConversation) {
                    db.documentoDao().insertDocumentoIgnore(
                        Documento(
                            id = docId,
                            nome = "LLM Externa: ${payload.title}",
                            totalPalavras = selectedWords.size.coerceAtLeast(1),
                            criadoEm = nowMs,
                            tipoOrigem = "EXTERNAL_LLM",
                            idiomaDetectado = payload.language,
                            idiomaConfianca = 1.0f,
                            resumoEstrutural = payload.summary.take(300),
                            contentHash = payload.contentHash
                        )
                    )
                }

                if (saveConversation && (payload.summary.isNotBlank() || selectedErrors.isNotEmpty() || selectedWords.isNotEmpty())) {
                    val convId = "conv_ext_$keySuffix"
                    val insertedConv = db.conversaDao().insertConversaIgnore(
                        Conversa(
                            id = convId,
                            titulo = "🌐 ${payload.title}".take(120),
                            resumo = payload.summary,
                            criadaEm = nowMs,
                            atualizadaEm = nowMs,
                            primaryDocumentId = docId,
                            targetLanguage = payload.language,
                            targetLanguageConfidence = 1.0f,
                            mode = "EXTERNAL_SYNC"
                        )
                    )
                    if (insertedConv == -1L) {
                        db.conversaDao().touchConversa(convId, nowMs)
                        if (payload.summary.isNotBlank()) {
                            db.conversaDao().updateResumo(convId, payload.summary, nowMs)
                        }
                    }
                    db.conversaDao().addDocumentoToConversa(ConversaDocumento(convId, docId))

                    val summaryMessageText = buildSummaryMessageText(payload, selectedWords.map { it.input }, selectedErrors)
                    if (summaryMessageText.isNotBlank()) {
                        db.mensagemDao().insertMensagem(
                            MensagemEntity(
                                id = "msg_ext_$keySuffix",
                                conversaId = convId,
                                autor = "AI",
                                texto = summaryMessageText,
                                criadaEm = nowMs,
                                wordCount = WordCounter.count(summaryMessageText, payload.language),
                                analysisStatus = "DONE"
                            )
                        )
                    }
                    createdConversationId = convId
                }

                val lemaDao = db.lemaDao()
                val variacaoDao = db.variacaoDao()
                val ocorrenciaDao = db.lemaOcorrenciaDao()
                val usoPalavraDao = db.usoPalavraDao()
                val practicedWords = mutableListOf<String>()

                for (item in selectedWords) {
                    val w = item.input
                    val slug = TextAnalyzer.slugify(w.lemma)
                    val existing = lemaDao.getLemaByLanguageAndWord(payload.language, w.lemma)
                    var targetLemmaId: String

                    if (existing == null) {
                        val candidateId = "lem_ext_${payload.language}_$slug"
                        val zipf = TextAnalyzer.estimateGlobalUtility(w.lemma, payload.language)
                        val tier = if (zipf >= 50) "ESSENTIAL" else "NICHE"
                        val pos = w.pos.takeIf { it.isNotBlank() } ?: TextAnalyzer.guessPos(w.lemma, payload.language)
                        val cloze = if (w.example.isNotBlank()) {
                            w.example.replace(Regex("\\b${Regex.escape(w.lemma)}\\b", RegexOption.IGNORE_CASE), "[...]")
                        } else {
                            ""
                        }
                        val baseLema = Lema(
                            id = candidateId,
                            documentoId = docId,
                            lema = w.lemma,
                            classeGramatical = pos,
                            traducao = w.translation,
                            textShare = 0.0,
                            globalUtility = zipf,
                            priorityScore = zipf.toDouble(),
                            tier = tier,
                            retentionState = RetentionLevel.NEW.code,
                            fraseExemplo = w.example,
                            fraseLacuna = cloze,
                            dueAt = nowMs + 12L * 3_600_000L,
                            language = payload.language
                        )
                        val insertRow = lemaDao.insertLemaIgnore(baseLema)
                        val resolvedInserted = if (insertRow != -1L) {
                            targetLemmaId = candidateId
                            true
                        } else {
                            val altId = "${candidateId}_${java.util.UUID.randomUUID().toString().take(6)}"
                            val retryRow = lemaDao.insertLemaIgnore(baseLema.copy(id = altId))
                            if (retryRow != -1L) {
                                targetLemmaId = altId
                                true
                            } else {
                                targetLemmaId = candidateId
                                false
                            }
                        }
                        if (resolvedInserted) {
                            variacaoDao.insertVariacoes(
                                listOf(
                                    Variacao(
                                        id = "${targetLemmaId}_$slug",
                                        lemaId = targetLemmaId,
                                        forma = w.lemma,
                                        contagem = 1
                                    )
                                )
                            )
                            ocorrenciaDao.insertOcorrencias(
                                listOf(
                                    LemaOcorrencia(
                                        documentoId = docId,
                                        lemaId = targetLemmaId,
                                        contagem = 1,
                                        textShare = 0.0,
                                        fraseExemplo = w.example
                                    )
                                )
                            )
                            newWordsInserted++
                        }

                        if (w.rating != null) {
                            vocabularyRepository.reviewLemmaWithFsrs(targetLemmaId, w.rating, now = nowMs)
                            fsrsReviewsApplied++
                        }
                    } else {
                        targetLemmaId = existing.id
                        if (existing.traducao.isBlank() && w.translation.isNotBlank()) {
                            lemaDao.updateTranslation(existing.id, w.translation)
                        }
                        if (w.rating != null) {
                            val wasMastered = existing.retentionState >= RetentionLevel.MASTERED.code
                            vocabularyRepository.reviewLemmaWithFsrs(existing.id, w.rating, now = nowMs)
                            if (wasMastered) {
                                lemaDao.updateRetentionState(
                                    id = existing.id,
                                    novoEstado = RetentionLevel.MASTERED.code,
                                    clarityTier = LemmaItem.computeClarityTier(RetentionLevel.MASTERED.code)
                                )
                            }
                            fsrsReviewsApplied++
                        }
                        existingWordsUpdated++
                    }

                    if (w.usedCorrectly != null) {
                        val insertedUsoId = usoPalavraDao.insertUso(
                            UsoPalavra(
                                lemma = w.lemma.lowercase(Locale.ROOT),
                                mensagemId = "ext_${keySuffix}_$slug",
                                conversaId = createdConversationId,
                                diaEpoch = payload.sessionDateEpochDay,
                                veredito = if (w.usedCorrectly) "CORRETO" else "INCORRETO"
                            )
                        )
                        if (insertedUsoId != -1L) {
                            usagesRecorded++
                        }
                    }

                    if (w.usedCorrectly == true || w.rating != null) {
                        practicedWords.add(w.lemma)
                    }
                    progressDone++
                    reportProgress()
                }

                distinctPracticed = practicedWords
                    .map { it.trim().lowercase(Locale.ROOT) }
                    .filter { it.isNotBlank() }
                    .distinct()
                if (distinctPracticed.isNotEmpty()) {
                    vocabTetrisRepository.recordPracticeWords(
                        words = distinctPracticed,
                        languageCode = payload.language,
                        boardSize = boardSize,
                        nowMs = nowMs
                    )
                }

                if (selectedErrors.isNotEmpty()) {
                    val targetConvId = createdConversationId
                        ?: chatRepository.ensureDefaultConversaExists(payload.language)
                    val erroDao = db.erroGramaticaDao()
                    if (!targetConvId.isNullOrBlank()) {
                        selectedErrors.forEachIndexed { idx, err ->
                            erroDao.insertErro(
                                ErroGramatica(
                                    conversaId = targetConvId,
                                    mensagemId = "ext_${keySuffix}_err_$idx",
                                    regra = err.rule,
                                    trecho = err.snippet,
                                    correcao = err.correction,
                                    explicacao = err.explanation,
                                    criadaEm = nowMs
                                )
                            )
                            grammarErrorsRecorded++
                            progressDone++
                            reportProgress()
                        }
                    }
                }
            }
            if (progressDone < progressTotal) {
                // Erros sem conversa de destino não são gravados; a barra fecha mesmo assim.
                progressDone = progressTotal
                reportProgress()
            }

            markImported(payload.sessionKey, payload.contentHash)
            studyRhythmRepository.recordStudyActivity()

            Result.success(
                ExternalSyncCommitResult(
                    newWordsInserted = newWordsInserted,
                    existingWordsUpdated = existingWordsUpdated,
                    fsrsReviewsApplied = fsrsReviewsApplied,
                    usagesRecorded = usagesRecorded,
                    grammarErrorsRecorded = grammarErrorsRecorded,
                    practicedWordsCount = distinctPracticed.size,
                    conversationId = createdConversationId,
                    skippedAsDuplicate = false
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            AppErrorReporter.report(
                domain = ErrorDomain.STORAGE_SECURITY,
                code = "ERR-EXTERNAL-SYNC-COMMIT",
                operation = "ExternalLlmSyncManager.commitSync",
                throwable = e,
                userMessage = "Falha ao oficializar sessão externa no banco local."
            )
            Result.failure(e)
        }
    }

    private fun buildSummaryMessageText(
        payload: ExternalSyncPayload,
        words: List<ExternalSyncWordInput>,
        errors: List<ExternalSyncGrammarErrorInput>
    ): String = buildString {
        appendLine("Resumo importado de sessão externa: ${payload.title}")
        if (payload.summary.isNotBlank()) {
            appendLine()
            appendLine(payload.summary)
        }
        if (words.isNotEmpty()) {
            appendLine()
            appendLine("Vocabulário oficializado (${words.size}): ${words.take(15).joinToString(", ") { it.lemma }}")
        }
        if (errors.isNotEmpty()) {
            appendLine("Pontos gramaticais registrados (${errors.size}): ${errors.take(5).joinToString(", ") { it.rule }}")
        }
    }.trim()

    @Synchronized
    fun isAlreadyImported(keyOrHash: String): Boolean {
        val clean = keyOrHash.trim()
        if (clean.isBlank()) return false
        return loadImportedKeys().contains(clean)
    }

    @Synchronized
    private fun markImported(sessionKey: String, contentHash: String) {
        val current = loadImportedKeys().toMutableList()
        if (sessionKey.isNotBlank() && sessionKey !in current) current.add(sessionKey)
        if (contentHash.isNotBlank() && contentHash !in current) current.add(contentHash)
        val trimmed = current.takeLast(MAX_HISTORY_KEYS)
        prefs.edit().putString(KEY_IMPORTED_SESSIONS, trimmed.joinToString(",")).apply()
    }

    private fun loadImportedKeys(): List<String> {
        val raw = prefs.getString(KEY_IMPORTED_SESSIONS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    }

    @Synchronized
    fun clearImportedHistory() {
        prefs.edit().remove(KEY_IMPORTED_SESSIONS).apply()
    }

    companion object {
        private const val PREFS_NAME = "lexicage_external_sync"
        private const val KEY_IMPORTED_SESSIONS = "imported_session_keys"
        private const val MAX_HISTORY_KEYS = 200
    }
}
