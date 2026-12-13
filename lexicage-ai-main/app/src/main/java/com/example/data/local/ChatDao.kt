package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class LemmaProgressDto(
    val lemma: String,
    val totalUsos: Int,
    val totalDias: Int
)

data class RegraErroRecorrenteDto(
    val regra: String,
    val contagem: Int,
    val ultimoTrecho: String,
    val ultimaCorrecao: String,
    val ultimaExplicacao: String
)

data class ConversationWordStatsDto(
    val userWords: Int,
    val aiWords: Int,
    val totalWords: Int
)

data class MessageSearchHit(
    val messageId: String,
    val conversaId: String,
    val conversaTitulo: String,
    val autor: String,
    val texto: String,
    val criadaEm: Long,
    val isFavorite: Boolean
)

/**
 * Sanitiza entradas livres para consultas SQLite FTS4 MATCH seguras (E51 / RF-155).
 */
object FtsQuerySanitizer {
    fun sanitize(raw: String): String {
        val tokens = raw
            .trim()
            .replace(Regex("[^\\p{L}\\p{Nd}\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .distinct()
            .take(8)
        return tokens.joinToString(" ") { "$it*" }
    }
}

@Dao
interface ConversaDao {
    @Query(
        "SELECT id, titulo, '' AS resumo, criadaEm, atualizadaEm, primaryDocumentId, targetLanguage, targetLanguageConfidence, mode, isPinned, titleSource " +
            "FROM conversas ORDER BY isPinned DESC, atualizadaEm DESC"
    )
    fun getAllConversasFlow(): Flow<List<Conversa>>

    @Query(
        "SELECT id, titulo, '' AS resumo, criadaEm, atualizadaEm, primaryDocumentId, targetLanguage, targetLanguageConfidence, mode, isPinned, titleSource " +
            "FROM conversas WHERE targetLanguage = :language ORDER BY isPinned DESC, atualizadaEm DESC"
    )
    fun getAllConversasByLanguageFlow(language: String): Flow<List<Conversa>>

    @Query("SELECT targetLanguage FROM conversas WHERE TRIM(targetLanguage) != '' GROUP BY targetLanguage ORDER BY COUNT(*) DESC LIMIT 1")
    suspend fun getMostFrequentLanguage(): String?

    @Query("SELECT * FROM conversas WHERE id = :id LIMIT 1")
    suspend fun getConversaById(id: String): Conversa?

    @Query("SELECT * FROM conversas WHERE primaryDocumentId = :documentoId ORDER BY atualizadaEm DESC LIMIT 1")
    suspend fun getConversaByPrimaryDocumentId(documentoId: String): Conversa?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversa(conversa: Conversa)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConversaIgnore(conversa: Conversa): Long

    @Update
    suspend fun updateConversa(conversa: Conversa)

    @Query("UPDATE conversas SET atualizadaEm = :time WHERE id = :id")
    suspend fun touchConversa(id: String, time: Long = System.currentTimeMillis())

    @Query("UPDATE conversas SET resumo = :resumo, atualizadaEm = :time WHERE id = :id")
    suspend fun updateResumo(id: String, resumo: String, time: Long = System.currentTimeMillis())

    @Query("UPDATE conversas SET titulo = :titulo, atualizadaEm = :time WHERE id = :id")
    suspend fun updateTitulo(id: String, titulo: String, time: Long = System.currentTimeMillis())

    @Query("UPDATE conversas SET titulo = :titulo, titleSource = 'USER' WHERE id = :id")
    suspend fun renameConversa(id: String, titulo: String)

    @Query("UPDATE conversas SET titulo = :titulo, titleSource = 'AUTO' WHERE id = :id AND titleSource = 'DEFAULT'")
    suspend fun updateAutoTitleIfDefault(id: String, titulo: String): Int

    @Query("UPDATE conversas SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query(
        "SELECT c.id FROM conversas c " +
            "WHERE c.titulo LIKE :escapedPattern ESCAPE '\\' " +
            "OR EXISTS (" +
            "SELECT 1 FROM mensagens m WHERE m.conversaId = c.id AND m.texto LIKE :escapedPattern ESCAPE '\\'" +
            ") " +
            "ORDER BY c.isPinned DESC, c.atualizadaEm DESC"
    )
    suspend fun searchConversaIds(escapedPattern: String): List<String>

    @Query(
        "SELECT c.id FROM conversas c " +
            "WHERE LOWER(c.targetLanguage) = LOWER(:language) " +
            "AND (" +
            "c.titulo LIKE :escapedPattern ESCAPE '\\' " +
            "OR EXISTS (" +
            "SELECT 1 FROM mensagens m WHERE m.conversaId = c.id AND m.texto LIKE :escapedPattern ESCAPE '\\'" +
            ")" +
            ") " +
            "ORDER BY c.isPinned DESC, c.atualizadaEm DESC"
    )
    suspend fun searchConversaIdsByLanguage(escapedPattern: String, language: String): List<String>

    @Query(
        "UPDATE conversas SET primaryDocumentId = :documentoId, mode = :mode, " +
            "targetLanguage = :targetLanguage, targetLanguageConfidence = :confidence, atualizadaEm = :time " +
            "WHERE id = :id"
    )
    suspend fun updatePrimaryDocument(
        id: String,
        documentoId: String?,
        mode: String,
        targetLanguage: String,
        confidence: Float,
        time: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE conversas SET targetLanguage = :language, targetLanguageConfidence = :confidence, atualizadaEm = :time WHERE id = :id"
    )
    suspend fun updateTargetLanguage(
        id: String,
        language: String,
        confidence: Float,
        time: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM conversa_documentos WHERE conversaId = :id")
    suspend fun deleteConversaDocumentosByConversaId(id: String)

    @Query("DELETE FROM mensagens WHERE conversaId = :conversaId")
    suspend fun deleteMensagensByConversaId(conversaId: String)

    @Query("DELETE FROM mensagens")
    suspend fun deleteAllMensagensForSafeWipe()

    @Query("DELETE FROM conversas WHERE id = :id")
    suspend fun deleteConversaById(id: String)

    @Query("DELETE FROM conversa_documentos")
    suspend fun deleteAllConversaDocumentos()

    @Query("DELETE FROM conversas")
    suspend fun deleteAllConversas()

    @Transaction
    suspend fun deleteConversaSafely(id: String) {
        deleteConversaDocumentosByConversaId(id)
        deleteMensagensByConversaId(id)
        deleteConversaById(id)
    }

    @Transaction
    suspend fun deleteAllConversasSafely() {
        deleteAllConversaDocumentos()
        deleteAllMensagensForSafeWipe()
        deleteAllConversas()
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addDocumentoToConversa(ref: ConversaDocumento)

    @Query("DELETE FROM conversa_documentos WHERE conversaId = :conversaId AND documentoId = :documentoId")
    suspend fun removeDocumentoFromConversa(conversaId: String, documentoId: String)

    @Query(
        "SELECT d.id, d.nome, d.totalPalavras, d.criadoEm, d.tipoOrigem, NULL AS textoOriginal, " +
            "d.idiomaDetectado, d.idiomaConfianca, d.resumoEstrutural, d.contentHash, d.totalChunks " +
            "FROM documentos d INNER JOIN conversa_documentos cd ON d.id = cd.documentoId " +
            "WHERE cd.conversaId = :conversaId ORDER BY d.id DESC"
    )
    fun getDocumentosForConversaFlow(conversaId: String): Flow<List<Documento>>

    @Query("SELECT d.* FROM documentos d INNER JOIN conversa_documentos cd ON d.id = cd.documentoId WHERE cd.conversaId = :conversaId")
    suspend fun getDocumentosForConversa(conversaId: String): List<Documento>

    @Query("SELECT documentoId FROM conversa_documentos WHERE conversaId = :conversaId")
    suspend fun getDocumentoIdsForConversa(conversaId: String): List<String>

    @Query(
        "SELECT DISTINCT c.id FROM conversas c " +
            "WHERE c.targetLanguage = :language " +
            "AND (" +
            "c.titulo LIKE :escapedTitlePattern ESCAPE '\\' " +
            "OR EXISTS (" +
            "SELECT 1 FROM mensagens m " +
            "INNER JOIN mensagens_fts f ON m.rowid = f.docid " +
            "WHERE m.conversaId = c.id AND mensagens_fts MATCH :ftsQuery" +
            ")" +
            ") " +
            "ORDER BY c.isPinned DESC, c.atualizadaEm DESC"
    )
    suspend fun searchConversaIdsFtsByLanguage(
        ftsQuery: String,
        escapedTitlePattern: String,
        language: String
    ): List<String>

    @Query(
        "SELECT DISTINCT c.id FROM conversas c " +
            "INNER JOIN mensagens m ON m.conversaId = c.id " +
            "WHERE c.targetLanguage = :language AND m.isFavorite = 1"
    )
    fun getConversaIdsWithFavoritesByLanguageFlow(language: String): Flow<List<String>>
}

@Dao
interface MensagemDao {
    @Query("SELECT * FROM mensagens WHERE id = :id LIMIT 1")
    suspend fun getMensagemById(id: String): MensagemEntity?

    @Query("SELECT * FROM mensagens WHERE conversaId = :conversaId ORDER BY criadaEm ASC")
    fun getMensagensForConversaFlow(conversaId: String): Flow<List<MensagemEntity>>

    @Query("SELECT * FROM mensagens WHERE conversaId = :conversaId ORDER BY criadaEm ASC")
    suspend fun getMensagensForConversa(conversaId: String): List<MensagemEntity>

    @Query("SELECT COUNT(*) FROM mensagens WHERE conversaId = :conversaId")
    suspend fun countMensagensForConversa(conversaId: String): Int

    @Query("SELECT * FROM mensagens WHERE conversaId = :conversaId ORDER BY criadaEm DESC LIMIT :limit")
    suspend fun getUltimasMensagens(conversaId: String, limit: Int = 8): List<MensagemEntity>

    @Query("UPDATE mensagens SET correctedText = :correctedText, needsCorrection = :needsCorrection WHERE id = :id")
    suspend fun updateUserCorrection(id: String, correctedText: String, needsCorrection: Boolean)

    @Query("UPDATE mensagens SET correctedText = :correctedText, needsCorrection = :needsCorrection WHERE id = :id")
    suspend fun updateAiCorrection(id: String, correctedText: String, needsCorrection: Boolean)

    @Query("UPDATE mensagens SET wordCount = :wordCount WHERE id = :id")
    suspend fun updateWordCount(id: String, wordCount: Int)

    @Query("UPDATE mensagens SET analysisStatus = :status WHERE id = :id")
    suspend fun updateAnalysisStatus(id: String, status: String)

    /**
     * C5: a Fase 2 marca `PENDING` e só conclui ao fim da coroutine. Se o processo morrer no meio,
     * a mensagem ficaria sem análise e sem botão "Tentar análise" para sempre. Chamado no boot.
     */
    @Query("UPDATE mensagens SET analysisStatus = 'FAILED' WHERE analysisStatus = 'PENDING'")
    suspend fun failOrphanPendingAnalyses(): Int

    @Query(
        "UPDATE mensagens SET bonusWordsJson = :bonusWordsJson, replyTranslation = :replyTranslation, " +
            "mainTipText = :mainTipText, suggestedVocabJson = :suggestedVocabJson, " +
            "analysisStatus = :analysisStatus WHERE id = :id"
    )
    suspend fun updateAiAnalysis(
        id: String,
        bonusWordsJson: String,
        replyTranslation: String,
        mainTipText: String,
        suggestedVocabJson: String,
        analysisStatus: String
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMensagem(mensagem: MensagemEntity)

    @Query("DELETE FROM mensagens WHERE conversaId = :conversaId")
    suspend fun deleteMensagensForConversa(conversaId: String)

    @Query("DELETE FROM mensagens WHERE id = :id")
    suspend fun deleteMensagemById(id: String)

    @Query("DELETE FROM mensagens")
    suspend fun deleteAllMensagens()

    @Query("UPDATE mensagens SET texto = :texto, wordCount = :wordCount WHERE id = :id")
    suspend fun updateMensagemTextoAndWordCount(id: String, texto: String, wordCount: Int)

    @Query("UPDATE mensagens SET reportReason = :reason, reportedAt = :at WHERE id = :id")
    suspend fun setReport(id: String, reason: String, at: Long)

    @Query("SELECT * FROM mensagens WHERE reportedAt > 0 ORDER BY reportedAt DESC LIMIT 50")
    suspend fun getReported(): List<MensagemEntity>

    @Query("SELECT * FROM mensagens WHERE wordCount = -1 LIMIT :limit")
    suspend fun getMensagensPendingWordCountBackfill(limit: Int = 200): List<MensagemEntity>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN UPPER(autor) = 'USER' AND wordCount > 0 THEN wordCount ELSE 0 END), 0) AS userWords,
            COALESCE(SUM(CASE WHEN UPPER(autor) = 'AI' AND wordCount > 0 THEN wordCount ELSE 0 END), 0) AS aiWords,
            COALESCE(SUM(CASE WHEN wordCount > 0 THEN wordCount ELSE 0 END), 0) AS totalWords
        FROM mensagens
        WHERE conversaId = :conversaId
        """
    )
    fun observeWordStatsForConversa(conversaId: String): Flow<ConversationWordStatsDto>

    @Query("UPDATE mensagens SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query(
        "SELECT m.id AS messageId, m.conversaId AS conversaId, c.titulo AS conversaTitulo, " +
            "m.autor AS autor, m.texto AS texto, m.criadaEm AS criadaEm, m.isFavorite AS isFavorite " +
            "FROM mensagens m " +
            "INNER JOIN conversas c ON m.conversaId = c.id " +
            "WHERE c.targetLanguage = :language AND m.isFavorite = 1 " +
            "ORDER BY m.criadaEm DESC"
    )
    fun getFavoriteMensagensByLanguageFlow(language: String): Flow<List<MessageSearchHit>>

    @Query(
        "SELECT m.id AS messageId, m.conversaId AS conversaId, c.titulo AS conversaTitulo, " +
            "m.autor AS autor, m.texto AS texto, m.criadaEm AS criadaEm, m.isFavorite AS isFavorite " +
            "FROM mensagens m " +
            "INNER JOIN mensagens_fts f ON m.rowid = f.docid " +
            "INNER JOIN conversas c ON m.conversaId = c.id " +
            "WHERE mensagens_fts MATCH :ftsQuery AND c.targetLanguage = :language " +
            "ORDER BY m.criadaEm DESC LIMIT 60"
    )
    suspend fun searchMensagensFtsByLanguage(ftsQuery: String, language: String): List<MessageSearchHit>
}

@Dao
interface UsoPalavraDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUso(uso: UsoPalavra): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(usos: List<UsoPalavra>)

    /**
     * Palavras aprendidas: Usadas pelo próprio estudante de forma correta
     * pelo menos :minUsos vezes (padrão: 3) em pelo menos :minDias distintos (padrão: 2).
     */
    @Query("""
        SELECT lemma FROM usos_palavra
        WHERE veredito = 'CORRETO'
        GROUP BY lemma
        HAVING COUNT(*) >= :minUsos AND COUNT(DISTINCT diaEpoch) >= :minDias
        ORDER BY lemma ASC
    """)
    fun getPalavrasAprendidasFlow(minUsos: Int = 3, minDias: Int = 2): Flow<List<String>>

    @Query("""
        SELECT u.lemma FROM usos_palavra u
        INNER JOIN conversas c ON u.conversaId = c.id
        WHERE u.veredito = 'CORRETO' AND LOWER(c.targetLanguage) = LOWER(:language)
        GROUP BY u.lemma
        HAVING COUNT(*) >= :minUsos AND COUNT(DISTINCT u.diaEpoch) >= :minDias
        ORDER BY u.lemma ASC
    """)
    fun getPalavrasAprendidasByLanguageFlow(
        language: String,
        minUsos: Int = 3,
        minDias: Int = 2
    ): Flow<List<String>>

    @Query("""
        SELECT COUNT(*) FROM (
            SELECT lemma FROM usos_palavra
            WHERE veredito = 'CORRETO'
            GROUP BY lemma
            HAVING COUNT(*) >= :minUsos AND COUNT(DISTINCT diaEpoch) >= :minDias
        )
    """)
    fun countPalavrasAprendidasFlow(minUsos: Int = 3, minDias: Int = 2): Flow<Int>

    @Query("""
        SELECT COUNT(*) FROM (
            SELECT u.lemma FROM usos_palavra u
            INNER JOIN conversas c ON u.conversaId = c.id
            WHERE u.veredito = 'CORRETO' AND LOWER(c.targetLanguage) = LOWER(:language)
            GROUP BY u.lemma
            HAVING COUNT(*) >= :minUsos AND COUNT(DISTINCT u.diaEpoch) >= :minDias
        )
    """)
    fun countPalavrasAprendidasByLanguageFlow(
        language: String,
        minUsos: Int = 3,
        minDias: Int = 2
    ): Flow<Int>

    @Query("""
        SELECT COUNT(*) FROM (
            SELECT lemma FROM usos_palavra
            WHERE veredito = 'CORRETO'
            GROUP BY lemma
            HAVING COUNT(*) >= :minUsos AND COUNT(DISTINCT diaEpoch) >= :minDias
        )
    """)
    suspend fun countPalavrasAprendidas(minUsos: Int = 3, minDias: Int = 2): Int

    @Query("""
        SELECT lemma, COUNT(*) as totalUsos, COUNT(DISTINCT diaEpoch) as totalDias
        FROM usos_palavra
        WHERE lemma = :lemma AND veredito = 'CORRETO'
        GROUP BY lemma
        LIMIT 1
    """)
    suspend fun getProgressoLemma(lemma: String): LemmaProgressDto?

    @Query("SELECT lemma, COUNT(*) as totalUsos, COUNT(DISTINCT diaEpoch) as totalDias FROM usos_palavra WHERE veredito = 'CORRETO' GROUP BY lemma")
    fun getAllProgressosFlow(): Flow<List<LemmaProgressDto>>

    @Query("DELETE FROM usos_palavra")
    suspend fun deleteAllUsos()
}

@Dao
interface ErroGramaticaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertErro(erro: ErroGramatica)

    @Query("SELECT * FROM erros_gramatica WHERE conversaId = :conversaId ORDER BY criadaEm DESC")
    fun getErrosForConversaFlow(conversaId: String): Flow<List<ErroGramatica>>

    @Query("SELECT * FROM erros_gramatica ORDER BY criadaEm DESC LIMIT :limit")
    fun getUltimosErrosFlow(limit: Int = 20): Flow<List<ErroGramatica>>

    @Query("SELECT * FROM erros_gramatica WHERE conversaId = :conversaId ORDER BY criadaEm DESC LIMIT :limit")
    suspend fun getUltimosErrosForConversa(conversaId: String, limit: Int = 10): List<ErroGramatica>

    /**
     * Erros recorrentes agrupados por regra gramatical com contagem acumulada.
     */
    @Query("""
        SELECT 
            regra, 
            COUNT(*) as contagem, 
            MAX(trecho) as ultimoTrecho, 
            MAX(correcao) as ultimaCorrecao, 
            MAX(explicacao) as ultimaExplicacao
        FROM erros_gramatica
        GROUP BY regra
        ORDER BY contagem DESC
    """)
    fun getErrosRecorrentesFlow(): Flow<List<RegraErroRecorrenteDto>>

    @Query("""
        SELECT 
            e.regra, 
            COUNT(*) as contagem, 
            MAX(e.trecho) as ultimoTrecho, 
            MAX(e.correcao) as ultimaCorrecao, 
            MAX(e.explicacao) as ultimaExplicacao
        FROM erros_gramatica e
        INNER JOIN conversas c ON e.conversaId = c.id
        WHERE LOWER(c.targetLanguage) = LOWER(:language)
        GROUP BY e.regra
        ORDER BY contagem DESC
    """)
    fun getErrosRecorrentesByLanguageFlow(language: String): Flow<List<RegraErroRecorrenteDto>>

    @Query("DELETE FROM erros_gramatica")
    suspend fun deleteAllErros()
}
