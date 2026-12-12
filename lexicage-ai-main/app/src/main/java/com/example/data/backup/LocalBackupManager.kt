package com.example.data.backup

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import com.example.core.language.LanguageCatalog
import com.example.core.language.StudyLanguageSettings
import com.example.core.study.StudyPreferencesRepository
import com.example.data.local.Conversa
import com.example.data.local.Documento
import com.example.data.local.FlashcardReviewLog
import com.example.data.local.Lema
import com.example.data.local.LexiCageDatabase
import com.example.data.local.MensagemEntity
import com.example.data.local.VocabTetrisBoardEntity
import com.example.data.local.VocabTetrisWordProgressEntity
import com.example.data.local.WordCardCacheEntity
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

@Immutable
data class ImportMergeReport(
    val inserted: Int,
    val updated: Int,
    val skipped: Int
)

/**
 * Gerenciador de exportação/importação CSV e backup/restore local via SAF (D3 / RF-156 / RNF-49).
 * REGRA INEGOCIÁVEL: Toda restauração ou importação realiza MERGE conservador e NUNCA apaga dados existentes.
 */
class LocalBackupManager(
    private val context: Context,
    private val db: LexiCageDatabase = LexiCageDatabase.getInstance(context)
) {
    private val languageSettings = StudyLanguageSettings.getInstance(context)
    private val studyPrefsRepo = StudyPreferencesRepository.getInstance(context)
    private val documentoDao = db.documentoDao()
    private val lemaDao = db.lemaDao()
    private val conversaDao = db.conversaDao()
    private val mensagemDao = db.mensagemDao()
    private val reviewLogDao = db.flashcardReviewLogDao()
    private val vocabTetrisDao = db.vocabTetrisDao()
    private val wordCardCacheDao = db.wordCardCacheDao()

    suspend fun exportCsvForLanguage(languageCode: String? = languageSettings.getTargetLanguageSync()): Result<Pair<String, Int>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolved = LanguageCatalog.normalizeToBcp47(languageCode)
                val lemas = if (resolved != null) {
                    lemaDao.getAllLemasLightByLanguage(resolved).first()
                } else {
                    lemaDao.getAllLemasLight().first()
                }
                VocabularyCsvCodec.exportCsv(lemas) to lemas.size
            }
        }

    suspend fun exportCsvToUri(uri: Uri, languageCode: String? = languageSettings.getTargetLanguageSync()): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (csv, count) = exportCsvForLanguage(languageCode).getOrThrow()
                writeTextToUri(uri, csv)
                count
            }
        }

    suspend fun importCsvFromUri(uri: Uri): Result<ImportMergeReport> = withContext(Dispatchers.IO) {
        runCatching {
            val content = readTextFromUri(uri)
            importCsvMerge(content, languageSettings.getTargetLanguageSync()).getOrThrow()
        }
    }

    suspend fun importCsvMerge(
        csvContent: String,
        fallbackLanguage: String? = languageSettings.getTargetLanguageSync()
    ): Result<ImportMergeReport> = withContext(Dispatchers.IO) {
        try {
            val parsed = VocabularyCsvCodec.parseCsv(csvContent, fallbackLanguage)
            var inserted = 0
            var updated = 0
            var skipped = parsed.skippedCount

            db.withTransaction {
                val ensuredDocs = mutableSetOf<String>()
                for (row in parsed.rows) {
                    val docId = "csv_import_${row.language.lowercase().replace('-', '_')}"
                    if (docId !in ensuredDocs) {
                        documentoDao.insertDocumentoIgnore(
                            Documento(
                                id = docId,
                                nome = "Importação CSV (${LanguageCatalog.nameOf(row.language)})",
                                totalPalavras = 0,
                                criadoEm = System.currentTimeMillis(),
                                tipoOrigem = "CSV_IMPORT",
                                idiomaDetectado = row.language,
                                idiomaConfianca = 1f
                            )
                        )
                        ensuredDocs.add(docId)
                    }

                    val existing = lemaDao.getLemaByLanguageAndWord(row.language, row.word)
                    if (existing == null) {
                        val candidate = VocabularyCsvCodec.toMergedLema(row, docId)
                        if (lemaDao.insertLemaIgnore(candidate) == -1L) {
                            lemaDao.insertLemaIgnore(candidate.copy(id = "csv_${java.util.UUID.randomUUID()}"))
                        }
                        inserted++
                    } else {
                        val newTranslation = existing.traducao.ifBlank { row.translation }
                        val newExample = existing.fraseExemplo.ifBlank { row.exampleSentence }
                        if (newTranslation != existing.traducao || newExample != existing.fraseExemplo) {
                            lemaDao.updateCardContent(existing.id, newTranslation, newExample)
                            updated++
                        } else {
                            skipped++
                        }
                    }
                }
            }

            if (languageSettings.getTargetLanguageSync() == null && parsed.rows.isNotEmpty()) {
                languageSettings.inferAndPersistIfUnset(parsed.rows.first().language)
            }

            Result.success(ImportMergeReport(inserted = inserted, updated = updated, skipped = skipped))
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    /**
     * @param includeConversations S3: `false` exporta só vocabulário/progresso (sem conversas,
     * mensagens e correções do aluno — os dados mais sensíveis do backup).
     */
    suspend fun exportBackupJson(includeConversations: Boolean = true): Result<Pair<String, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val docs = documentoDao.getAllDocumentos().first()
            val lemas = lemaDao.getAllLemasLight().first()
            val conversas = if (includeConversations) conversaDao.getAllConversasFlow().first() else emptyList()
            val allMessages = mutableListOf<MensagemEntity>()
            for (conv in conversas) {
                allMessages += mensagemDao.getMensagensForConversa(conv.id)
            }
            val allLogs = reviewLogDao.getAll()
            val tetrisBoards = vocabTetrisDao.getAllBoards()
            val tetrisProgress = vocabTetrisDao.getAllProgress()
            val wordCards = wordCardCacheDao.getAll()

            val root = JSONObject().apply {
                put("backupFormat", BACKUP_FORMAT_V2)
                put("schemaVersion", 17)
                put("exportedAt", System.currentTimeMillis())
                put("targetLanguage", languageSettings.getTargetLanguageSync() ?: JSONObject.NULL)
                put("documentos", JSONArray().apply {
                    docs.forEach { d ->
                        put(JSONObject().apply {
                            put("id", d.id)
                            put("nome", d.nome)
                            put("totalPalavras", d.totalPalavras)
                            put("criadoEm", d.criadoEm)
                            put("tipoOrigem", d.tipoOrigem)
                            put("idiomaDetectado", d.idiomaDetectado)
                            put("idiomaConfianca", d.idiomaConfianca.toDouble())
                            put("resumoEstrutural", d.resumoEstrutural)
                            put("contentHash", d.contentHash)
                            put("totalChunks", d.totalChunks)
                        })
                    }
                })
                put("lemas", JSONArray().apply {
                    lemas.forEach { l ->
                        put(JSONObject().apply {
                            put("id", l.id)
                            put("documentoId", l.documentoId)
                            put("lema", l.lema)
                            put("classeGramatical", l.classeGramatical)
                            put("traducao", l.traducao)
                            put("textShare", l.textShare)
                            put("globalUtility", l.globalUtility)
                            put("priorityScore", l.priorityScore)
                            put("tier", l.tier)
                            put("retentionState", l.retentionState)
                            put("fraseExemplo", l.fraseExemplo)
                            put("fraseLacuna", l.fraseLacuna)
                            put("dueAt", l.dueAt)
                            put("intervalDays", l.intervalDays)
                            put("repetitions", l.repetitions)
                            put("clarityTier", l.clarityTier)
                            put("cefrRoom", l.cefrRoom)
                            put("language", l.language)
                            put("stability", l.stability)
                            put("difficulty", l.difficulty)
                            put("lastReviewAt", l.lastReviewAt)
                            put("lapses", l.lapses)
                            put("isFavorite", l.isFavorite)
                            put("isDifficult", l.isDifficult)
                            put("practiceUses", l.practiceUses)
                            put("lastPracticedAt", l.lastPracticedAt)
                            put("isSuspended", l.isSuspended)
                            put("buriedUntilEpochDay", l.buriedUntilEpochDay)
                            put("isIgnored", l.isIgnored)
                            put("mnemonicText", l.mnemonicText)
                            put("sourceOrigin", l.sourceOrigin)
                        })
                    }
                })
                put("conversas", JSONArray().apply {
                    conversas.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("titulo", c.titulo)
                            put("resumo", c.resumo)
                            put("criadaEm", c.criadaEm)
                            put("atualizadaEm", c.atualizadaEm)
                            put("primaryDocumentId", c.primaryDocumentId ?: JSONObject.NULL)
                            put("targetLanguage", c.targetLanguage)
                            put("targetLanguageConfidence", c.targetLanguageConfidence.toDouble())
                            put("mode", c.mode)
                            put("isPinned", c.isPinned)
                            put("titleSource", c.titleSource)
                        })
                    }
                })
                put("mensagens", JSONArray().apply {
                    allMessages.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("conversaId", m.conversaId)
                            put("autor", m.autor)
                            put("texto", m.texto)
                            put("bonusWordsJson", m.bonusWordsJson)
                            put("criadaEm", m.criadaEm)
                            put("correctedText", m.correctedText)
                            put("needsCorrection", m.needsCorrection)
                            put("replyTranslation", m.replyTranslation)
                            put("mainTipText", m.mainTipText)
                            put("suggestedVocabJson", m.suggestedVocabJson)
                            put("wordCount", m.wordCount)
                            put("analysisStatus", m.analysisStatus)
                            put("isFavorite", m.isFavorite)
                            put("reportReason", m.reportReason)
                            put("reportedAt", m.reportedAt)
                        })
                    }
                })
                put("reviewLogs", JSONArray().apply {
                    allLogs.forEach { r ->
                        put(JSONObject().apply {
                            put("lemmaId", r.lemmaId)
                            put("lemmaText", r.lemmaText)
                            put("language", r.language)
                            put("rating", r.rating)
                            put("studyMode", r.studyMode)
                            put("reviewedAt", r.reviewedAt)
                            put("epochDay", r.epochDay)
                            put("wasNew", r.wasNew)
                            put("prevStability", r.prevStability)
                            put("prevDifficulty", r.prevDifficulty)
                            put("prevDueAt", r.prevDueAt)
                            put("prevIntervalDays", r.prevIntervalDays)
                            put("prevRepetitions", r.prevRepetitions)
                            put("prevLapses", r.prevLapses)
                            put("prevRetentionState", r.prevRetentionState)
                            put("prevClarityTier", r.prevClarityTier)
                            put("prevLastReviewAt", r.prevLastReviewAt)
                            put("newStability", r.newStability)
                            put("newDueAt", r.newDueAt)
                        })
                    }
                })
                put("vocabTetrisBoards", JSONArray().apply {
                    tetrisBoards.forEach { b ->
                        put(JSONObject().apply {
                            put("languageCode", b.languageCode)
                            put("levelNumber", b.levelNumber)
                            put("cols", b.cols)
                            put("rows", b.rows)
                            put("boardJson", b.boardJson)
                            put("updatedAt", b.updatedAt)
                        })
                    }
                })
                put("vocabTetrisWordProgress", JSONArray().apply {
                    tetrisProgress.forEach { p ->
                        put(JSONObject().apply {
                            put("wordKey", p.wordKey)
                            put("languageCode", p.languageCode)
                            put("word", p.word)
                            put("uses", p.uses)
                            put("lastPracticedAt", p.lastPracticedAt)
                        })
                    }
                })
                put("wordCardCache", JSONArray().apply {
                    wordCards.forEach { c ->
                        put(JSONObject().apply {
                            put("cacheKey", c.cacheKey)
                            put("lemmaId", c.lemmaId ?: JSONObject.NULL)
                            put("word", c.word)
                            put("languageCode", c.languageCode)
                            put("nativeLanguageCode", c.nativeLanguageCode)
                            put("conceptStudied", c.conceptStudied)
                            put("conceptNative", c.conceptNative)
                            put("translation", c.translation)
                            put("meaning", c.meaning)
                            put("pronunciation", c.pronunciation)
                            put("exampleSentence", c.exampleSentence)
                            put("exampleTranslation", c.exampleTranslation)
                            put("isVerb", c.isVerb)
                            put("verbInfinitive", c.verbInfinitive)
                            put("conjugationGroup", c.conjugationGroup)
                            put("currentFormLabel", c.currentFormLabel)
                            put("conjugationTableJson", c.conjugationTableJson)
                            put("source", c.source)
                            put("updatedAt", c.updatedAt)
                            put("pronunciationPtBr", c.pronunciationPtBr)
                            put("articulationTipPtBr", c.articulationTipPtBr)
                        })
                    }
                })
            }

            val totalItems = lemas.size + conversas.size + allMessages.size +
                tetrisBoards.size + tetrisProgress.size + wordCards.size
            root.toString(2) to totalItems
        }
    }

    /**
     * @param password S3: quando não nulo/vazio, o JSON é cifrado com AES-256-GCM (chave derivada
     * por PBKDF2 da senha) antes de ser gravado; a senha não é guardada pelo app.
     */
    suspend fun exportBackupToUri(
        uri: Uri,
        password: CharArray? = null,
        includeConversations: Boolean = true
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val (json, total) = exportBackupJson(includeConversations).getOrThrow()
            val payload = if (password != null && password.isNotEmpty()) BackupCrypto.encrypt(json, password) else json
            writeTextToUri(uri, payload)
            total
        }
    }

    /** @throws BackupPasswordRequiredException (dentro do Result) se o arquivo for cifrado e a senha faltar/errar. */
    suspend fun importBackupFromUri(uri: Uri, password: CharArray? = null): Result<ImportMergeReport> = withContext(Dispatchers.IO) {
        runCatching {
            val content = readTextFromUri(uri)
            importBackupJsonMerge(content, password).getOrThrow()
        }
    }

    suspend fun importBackupJsonMerge(
        rawContent: String,
        password: CharArray? = null
    ): Result<ImportMergeReport> = withContext(Dispatchers.IO) {
        try {
            require(rawContent.isNotBlank()) { "Arquivo de backup vazio." }
            val jsonContent = if (BackupCrypto.isEncryptedEnvelope(rawContent)) {
                BackupCrypto.decrypt(rawContent, password)
            } else {
                rawContent
            }
            val root = JSONObject(jsonContent)
            val format = root.optString("backupFormat", "")
            require(format == BACKUP_FORMAT_V1 || format == BACKUP_FORMAT_V2) {
                "Formato de backup não reconhecido: $format"
            }

            var inserted = 0
            var updated = 0
            var skipped = 0

            db.withTransaction {
                val docsArray = root.optJSONArray("documentos") ?: JSONArray()
                for (i in 0 until docsArray.length()) {
                    val obj = docsArray.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val lang = LanguageCatalog.normalizeToBcp47(obj.optString("idiomaDetectado", ""))
                    if (id.isBlank() || lang == null) {
                        skipped++
                        continue
                    }
                    val doc = Documento(
                        id = id,
                        nome = obj.optString("nome", "Documento"),
                        totalPalavras = obj.optInt("totalPalavras", 0),
                        criadoEm = obj.optLong("criadoEm", System.currentTimeMillis()),
                        tipoOrigem = obj.optString("tipoOrigem", "TEXT"),
                        textoOriginal = null,
                        idiomaDetectado = lang,
                        idiomaConfianca = obj.optDouble("idiomaConfianca", 1.0).toFloat(),
                        resumoEstrutural = obj.optString("resumoEstrutural", ""),
                        contentHash = obj.optString("contentHash", ""),
                        totalChunks = obj.optInt("totalChunks", 0)
                    )
                    if (documentoDao.insertDocumentoIgnore(doc) != -1L) inserted++ else skipped++
                }

                val lemasArray = root.optJSONArray("lemas") ?: JSONArray()
                for (i in 0 until lemasArray.length()) {
                    val obj = lemasArray.optJSONObject(i) ?: continue
                    val word = obj.optString("lema", "").trim()
                    val docId = obj.optString("documentoId", "").trim()
                    val lang = LanguageCatalog.normalizeToBcp47(obj.optString("language", ""))
                    if (word.isBlank() || lang == null || docId.isBlank()) {
                        skipped++
                        continue
                    }
                    if (documentoDao.getDocumentoById(docId) == null) {
                        documentoDao.insertDocumentoIgnore(
                            Documento(
                                id = docId,
                                nome = "Backup (${LanguageCatalog.nameOf(lang)})",
                                totalPalavras = 0,
                                criadoEm = System.currentTimeMillis(),
                                tipoOrigem = "BACKUP_RESTORE",
                                idiomaDetectado = lang,
                                idiomaConfianca = 1f
                            )
                        )
                    }

                    val existing = lemaDao.getLemaByLanguageAndWord(lang, word)
                    if (existing == null) {
                        val newId = obj.optString("id", "").ifBlank { "bk_${java.util.UUID.randomUUID()}" }
                        val candidate = Lema(
                            id = newId,
                            documentoId = docId,
                            lema = word,
                            classeGramatical = obj.optString("classeGramatical", "Outro"),
                            traducao = obj.optString("traducao", ""),
                            textShare = obj.optDouble("textShare", 1.0),
                            globalUtility = obj.optInt("globalUtility", 50),
                            priorityScore = obj.optDouble("priorityScore", 50.0),
                            tier = obj.optString("tier", "ESSENTIAL"),
                            retentionState = obj.optInt("retentionState", 0),
                            fraseExemplo = obj.optString("fraseExemplo", ""),
                            fraseLacuna = obj.optString("fraseLacuna", ""),
                            dueAt = obj.optLong("dueAt", 0L),
                            intervalDays = obj.optInt("intervalDays", 1),
                            repetitions = obj.optInt("repetitions", 0),
                            clarityTier = obj.optInt("clarityTier", 1),
                            cefrRoom = obj.optString("cefrRoom", "A1"),
                            language = lang,
                            stability = obj.optDouble("stability", 0.0),
                            difficulty = obj.optDouble("difficulty", 5.0),
                            lastReviewAt = obj.optLong("lastReviewAt", 0L),
                            lapses = obj.optInt("lapses", 0),
                            isFavorite = obj.optBoolean("isFavorite", false),
                            isDifficult = obj.optBoolean("isDifficult", false),
                            practiceUses = obj.optInt("practiceUses", 0),
                            lastPracticedAt = obj.optLong("lastPracticedAt", 0L),
                            isSuspended = obj.optBoolean("isSuspended", false),
                            buriedUntilEpochDay = obj.optLong("buriedUntilEpochDay", 0L),
                            isIgnored = obj.optBoolean("isIgnored", false),
                            mnemonicText = obj.optString("mnemonicText", ""),
                            sourceOrigin = obj.optString("sourceOrigin", "BACKUP_RESTORE")
                        )
                        if (lemaDao.insertLemaIgnore(candidate) == -1L) {
                            lemaDao.insertLemaIgnore(candidate.copy(id = "bk_${java.util.UUID.randomUUID()}"))
                        }
                        inserted++
                    } else {
                        val mergedTranslation = existing.traducao.ifBlank { obj.optString("traducao", "") }
                        val mergedExample = existing.fraseExemplo.ifBlank { obj.optString("fraseExemplo", "") }
                        val mergedMnemonic = existing.mnemonicText.ifBlank { obj.optString("mnemonicText", "") }
                        val mergedPractice = max(existing.practiceUses, obj.optInt("practiceUses", 0))
                        val mergedFavorite = existing.isFavorite || obj.optBoolean("isFavorite", false)
                        if (mergedTranslation != existing.traducao ||
                            mergedExample != existing.fraseExemplo ||
                            mergedMnemonic != existing.mnemonicText ||
                            mergedPractice != existing.practiceUses ||
                            mergedFavorite != existing.isFavorite
                        ) {
                            lemaDao.updateLemaMergeFields(
                                id = existing.id,
                                traducao = mergedTranslation,
                                fraseExemplo = mergedExample,
                                mnemonicText = mergedMnemonic,
                                practiceUses = mergedPractice,
                                isFavorite = mergedFavorite
                            )
                            updated++
                        } else {
                            skipped++
                        }
                    }
                }

                val convsArray = root.optJSONArray("conversas") ?: JSONArray()
                for (i in 0 until convsArray.length()) {
                    val obj = convsArray.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val lang = LanguageCatalog.normalizeToBcp47(obj.optString("targetLanguage", ""))
                    if (id.isBlank() || lang == null) {
                        skipped++
                        continue
                    }
                    if (conversaDao.getConversaById(id) == null) {
                        val primaryDocId = obj.optString("primaryDocumentId", "").takeIf {
                            it.isNotBlank() && it != "null" && documentoDao.getDocumentoById(it) != null
                        }
                        val insertedConv = conversaDao.insertConversaIgnore(
                            Conversa(
                                id = id,
                                titulo = obj.optString("titulo", "Conversa restaurada"),
                                resumo = obj.optString("resumo", ""),
                                criadaEm = obj.optLong("criadaEm", System.currentTimeMillis()),
                                atualizadaEm = obj.optLong("atualizadaEm", System.currentTimeMillis()),
                                primaryDocumentId = primaryDocId,
                                targetLanguage = lang,
                                targetLanguageConfidence = obj.optDouble("targetLanguageConfidence", 1.0).toFloat(),
                                mode = obj.optString("mode", "FREE_CHAT"),
                                isPinned = obj.optBoolean("isPinned", false),
                                titleSource = obj.optString("titleSource", Conversa.TITLE_SOURCE_DEFAULT)
                            )
                        )
                        if (insertedConv != -1L) inserted++ else skipped++
                    } else {
                        skipped++
                    }
                }

                val msgsArray = root.optJSONArray("mensagens") ?: JSONArray()
                for (i in 0 until msgsArray.length()) {
                    val obj = msgsArray.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val convId = obj.optString("conversaId", "").trim()
                    if (id.isBlank() || convId.isBlank() || conversaDao.getConversaById(convId) == null) {
                        skipped++
                        continue
                    }
                    val existingMsg = mensagemDao.getMensagemById(id)
                    if (existingMsg == null) {
                        mensagemDao.insertMensagem(
                            MensagemEntity(
                                id = id,
                                conversaId = convId,
                                autor = obj.optString("autor", "USER"),
                                texto = obj.optString("texto", ""),
                                bonusWordsJson = obj.optString("bonusWordsJson", "[]"),
                                criadaEm = obj.optLong("criadaEm", System.currentTimeMillis()),
                                correctedText = obj.optString("correctedText", ""),
                                needsCorrection = obj.optBoolean("needsCorrection", false),
                                replyTranslation = obj.optString("replyTranslation", ""),
                                mainTipText = obj.optString("mainTipText", ""),
                                suggestedVocabJson = obj.optString("suggestedVocabJson", "[]"),
                                wordCount = obj.optInt("wordCount", 0),
                                analysisStatus = obj.optString("analysisStatus", "DONE"),
                                isFavorite = obj.optBoolean("isFavorite", false),
                                reportReason = obj.optString("reportReason", ""),
                                reportedAt = obj.optLong("reportedAt", 0L)
                            )
                        )
                        inserted++
                    } else {
                        var didUpdate = false
                        if (!existingMsg.isFavorite && obj.optBoolean("isFavorite", false)) {
                            mensagemDao.setFavorite(existingMsg.id, true)
                            didUpdate = true
                        }
                        val importedReportedAt = obj.optLong("reportedAt", 0L)
                        if (existingMsg.reportedAt == 0L && importedReportedAt > 0L) {
                            mensagemDao.setReport(
                                existingMsg.id,
                                obj.optString("reportReason", ""),
                                importedReportedAt
                            )
                            didUpdate = true
                        }
                        if (didUpdate) updated++ else skipped++
                    }
                }

                val logsArray = root.optJSONArray("reviewLogs") ?: JSONArray()
                val existingKeysByLang = mutableMapOf<String, MutableSet<String>>()
                for (i in 0 until logsArray.length()) {
                    val obj = logsArray.optJSONObject(i) ?: continue
                    val lang = LanguageCatalog.normalizeToBcp47(obj.optString("language", "")) ?: continue
                    val keys = existingKeysByLang.getOrPut(lang) {
                        reviewLogDao.getAllForLanguage(lang)
                            .mapTo(mutableSetOf()) { "${it.lemmaId}|${it.reviewedAt}|${it.rating}" }
                    }
                    val lemmaId = obj.optString("lemmaId", "")
                    val reviewedAt = obj.optLong("reviewedAt", 0L)
                    val rating = obj.optInt("rating", 3)
                    val dedupKey = "$lemmaId|$reviewedAt|$rating"
                    if (dedupKey in keys) {
                        skipped++
                        continue
                    }
                    keys.add(dedupKey)
                    reviewLogDao.insertLog(
                        FlashcardReviewLog(
                            lemmaId = lemmaId,
                            lemmaText = obj.optString("lemmaText", ""),
                            language = lang,
                            rating = rating,
                            studyMode = obj.optString("studyMode", "NORMAL"),
                            reviewedAt = reviewedAt,
                            epochDay = obj.optLong("epochDay", 0L),
                            wasNew = obj.optBoolean("wasNew", false),
                            prevStability = obj.optDouble("prevStability", 0.0),
                            prevDifficulty = obj.optDouble("prevDifficulty", 5.0),
                            prevDueAt = obj.optLong("prevDueAt", 0L),
                            prevIntervalDays = obj.optInt("prevIntervalDays", 1),
                            prevRepetitions = obj.optInt("prevRepetitions", 0),
                            prevLapses = obj.optInt("prevLapses", 0),
                            prevRetentionState = obj.optInt("prevRetentionState", 0),
                            prevClarityTier = obj.optInt("prevClarityTier", 1),
                            prevLastReviewAt = obj.optLong("prevLastReviewAt", 0L),
                            newStability = obj.optDouble("newStability", 1.0),
                            newDueAt = obj.optLong("newDueAt", 0L)
                        )
                    )
                    inserted++
                }

                // Merge conservador do progresso do Tetris de Vocabulário (v2)
                val progressArray = root.optJSONArray("vocabTetrisWordProgress") ?: JSONArray()
                for (i in 0 until progressArray.length()) {
                    val obj = progressArray.optJSONObject(i) ?: continue
                    val wordKey = obj.optString("wordKey", "").trim()
                    val word = obj.optString("word", "").trim()
                    val lang = LanguageCatalog.normalizeToBcp47(obj.optString("languageCode", ""))
                    if (wordKey.isBlank() || word.isBlank() || lang == null) {
                        skipped++
                        continue
                    }
                    val incomingUses = obj.optInt("uses", 0).coerceAtLeast(0)
                    val incomingPracticedAt = obj.optLong("lastPracticedAt", 0L).coerceAtLeast(0L)
                    val existing = vocabTetrisDao.getProgressByKey(wordKey)
                    if (existing == null) {
                        vocabTetrisDao.upsertProgress(
                            VocabTetrisWordProgressEntity(
                                wordKey = wordKey,
                                languageCode = lang,
                                word = word,
                                uses = incomingUses,
                                lastPracticedAt = incomingPracticedAt
                            )
                        )
                        inserted++
                    } else {
                        val mergedUses = max(existing.uses, incomingUses)
                        val mergedPracticedAt = max(existing.lastPracticedAt, incomingPracticedAt)
                        if (mergedUses != existing.uses || mergedPracticedAt != existing.lastPracticedAt) {
                            vocabTetrisDao.upsertProgress(
                                existing.copy(
                                    uses = mergedUses,
                                    lastPracticedAt = mergedPracticedAt
                                )
                            )
                            updated++
                        } else {
                            skipped++
                        }
                    }
                }

                // Merge conservador dos tabuleiros ativos do Tetris (v2)
                val boardsArray = root.optJSONArray("vocabTetrisBoards") ?: JSONArray()
                for (i in 0 until boardsArray.length()) {
                    val obj = boardsArray.optJSONObject(i) ?: continue
                    val lang = LanguageCatalog.normalizeToBcp47(obj.optString("languageCode", ""))
                    val boardJson = obj.optString("boardJson", "").trim()
                    if (lang == null || boardJson.isBlank()) {
                        skipped++
                        continue
                    }
                    val incomingLevel = obj.optInt("levelNumber", 1).coerceAtLeast(1)
                    val incomingCols = obj.optInt("cols", 8).coerceAtLeast(1)
                    val incomingRows = obj.optInt("rows", 8).coerceAtLeast(1)
                    val incomingUpdatedAt = obj.optLong("updatedAt", 0L).coerceAtLeast(0L)
                    val existing = vocabTetrisDao.getBoard(lang)
                    if (existing == null) {
                        vocabTetrisDao.upsertBoard(
                            VocabTetrisBoardEntity(
                                languageCode = lang,
                                levelNumber = incomingLevel,
                                cols = incomingCols,
                                rows = incomingRows,
                                boardJson = boardJson,
                                updatedAt = incomingUpdatedAt
                            )
                        )
                        inserted++
                    } else if (
                        incomingLevel > existing.levelNumber ||
                        (incomingLevel == existing.levelNumber && incomingUpdatedAt > existing.updatedAt)
                    ) {
                        vocabTetrisDao.upsertBoard(
                            VocabTetrisBoardEntity(
                                languageCode = existing.languageCode,
                                levelNumber = incomingLevel,
                                cols = incomingCols,
                                rows = incomingRows,
                                boardJson = boardJson,
                                updatedAt = incomingUpdatedAt
                            )
                        )
                        updated++
                    } else {
                        skipped++
                    }
                }

                // Merge conservador do cache permanente de cards v17 (v2)
                val wordCardsArray = root.optJSONArray("wordCardCache") ?: JSONArray()
                for (i in 0 until wordCardsArray.length()) {
                    val obj = wordCardsArray.optJSONObject(i) ?: continue
                    val cacheKey = obj.optString("cacheKey", "").trim()
                    val word = obj.optString("word", "").trim()
                    val lang = LanguageCatalog.normalizeToBcp47(obj.optString("languageCode", ""))
                    if (cacheKey.isBlank() || word.isBlank() || lang == null) {
                        skipped++
                        continue
                    }
                    val incomingLemmaId = obj.optString("lemmaId", "").takeIf {
                        it.isNotBlank() && it != "null"
                    }
                    val incomingEntity = WordCardCacheEntity(
                        cacheKey = cacheKey,
                        lemmaId = incomingLemmaId,
                        word = word,
                        languageCode = lang,
                        nativeLanguageCode = obj.optString("nativeLanguageCode", "pt-BR").ifBlank { "pt-BR" },
                        conceptStudied = obj.optString("conceptStudied", ""),
                        conceptNative = obj.optString("conceptNative", ""),
                        translation = obj.optString("translation", ""),
                        meaning = obj.optString("meaning", ""),
                        pronunciation = obj.optString("pronunciation", ""),
                        exampleSentence = obj.optString("exampleSentence", ""),
                        exampleTranslation = obj.optString("exampleTranslation", ""),
                        isVerb = obj.optBoolean("isVerb", false),
                        verbInfinitive = obj.optString("verbInfinitive", ""),
                        conjugationGroup = obj.optString("conjugationGroup", ""),
                        currentFormLabel = obj.optString("currentFormLabel", ""),
                        conjugationTableJson = obj.optString("conjugationTableJson", "[]"),
                        source = obj.optString("source", "BACKUP_RESTORE"),
                        updatedAt = obj.optLong("updatedAt", 0L),
                        pronunciationPtBr = obj.optString("pronunciationPtBr", ""),
                        articulationTipPtBr = obj.optString("articulationTipPtBr", "")
                    )
                    val existing = wordCardCacheDao.getByKey(cacheKey)
                    if (existing == null) {
                        wordCardCacheDao.upsert(incomingEntity)
                        inserted++
                    } else {
                        val preferIncoming = incomingEntity.updatedAt > existing.updatedAt
                        val merged = existing.copy(
                            lemmaId = existing.lemmaId ?: incomingEntity.lemmaId,
                            conceptStudied = if (preferIncoming && incomingEntity.conceptStudied.isNotBlank()) incomingEntity.conceptStudied else existing.conceptStudied.ifBlank { incomingEntity.conceptStudied },
                            conceptNative = if (preferIncoming && incomingEntity.conceptNative.isNotBlank()) incomingEntity.conceptNative else existing.conceptNative.ifBlank { incomingEntity.conceptNative },
                            translation = if (preferIncoming && incomingEntity.translation.isNotBlank()) incomingEntity.translation else existing.translation.ifBlank { incomingEntity.translation },
                            meaning = if (preferIncoming && incomingEntity.meaning.isNotBlank()) incomingEntity.meaning else existing.meaning.ifBlank { incomingEntity.meaning },
                            pronunciation = if (preferIncoming && incomingEntity.pronunciation.isNotBlank()) incomingEntity.pronunciation else existing.pronunciation.ifBlank { incomingEntity.pronunciation },
                            exampleSentence = if (preferIncoming && incomingEntity.exampleSentence.isNotBlank()) incomingEntity.exampleSentence else existing.exampleSentence.ifBlank { incomingEntity.exampleSentence },
                            exampleTranslation = if (preferIncoming && incomingEntity.exampleTranslation.isNotBlank()) incomingEntity.exampleTranslation else existing.exampleTranslation.ifBlank { incomingEntity.exampleTranslation },
                            pronunciationPtBr = if (preferIncoming && incomingEntity.pronunciationPtBr.isNotBlank()) incomingEntity.pronunciationPtBr else existing.pronunciationPtBr.ifBlank { incomingEntity.pronunciationPtBr },
                            articulationTipPtBr = if (preferIncoming && incomingEntity.articulationTipPtBr.isNotBlank()) incomingEntity.articulationTipPtBr else existing.articulationTipPtBr.ifBlank { incomingEntity.articulationTipPtBr },
                            updatedAt = max(existing.updatedAt, incomingEntity.updatedAt)
                        )
                        if (merged != existing) {
                            wordCardCacheDao.upsert(merged)
                            updated++
                        } else {
                            skipped++
                        }
                    }
                }
            }

            val backupTarget = LanguageCatalog.normalizeToBcp47(root.optString("targetLanguage", ""))
            if (languageSettings.getTargetLanguageSync() == null && backupTarget != null) {
                languageSettings.inferAndPersistIfUnset(backupTarget)
            }

            Result.success(ImportMergeReport(inserted = inserted, updated = updated, skipped = skipped))
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun writeTextToUri(uri: Uri, content: String) {
        val resolver = context.contentResolver
        val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: resolver.openOutputStream(uri)
        stream?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Não foi possível abrir o arquivo de destino via SAF.")
    }

    private fun readTextFromUri(uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            val buffer = ByteArray(8192)
            val output = java.io.ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_BACKUP_BYTES) {
                    error("Arquivo excede o limite máximo de 20 MB.")
                }
                output.write(buffer, 0, read)
            }
            output.toString(Charsets.UTF_8.name())
        } ?: error("Não foi possível ler o arquivo selecionado via SAF.")
    }

    companion object {
        const val BACKUP_FORMAT_V1 = "lexicage_local_backup_v1"
        const val BACKUP_FORMAT_V2 = "lexicage_local_backup_v2"
        const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
    }
}
