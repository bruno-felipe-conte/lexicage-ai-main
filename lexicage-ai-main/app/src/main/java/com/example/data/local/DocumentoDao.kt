package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentoDao {
    /**
     * Usa IGNORE + UPDATE em vez de REPLACE para nunca disparar DELETE CASCADE nos lemas existentes (ADR-0008).
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDocumentoIgnore(documento: Documento): Long

    @Update
    suspend fun updateDocumento(documento: Documento)

    @Transaction
    suspend fun insertDocumento(documento: Documento) {
        val insertedId = insertDocumentoIgnore(documento)
        if (insertedId == -1L) {
            updateDocumento(documento)
        }
    }

    @Query("SELECT * FROM documentos ORDER BY criadoEm DESC LIMIT 1")
    fun getDocumentoAtivo(): Flow<Documento?>

    @Query("SELECT * FROM documentos WHERE idiomaDetectado = :language ORDER BY criadoEm DESC LIMIT 1")
    fun getDocumentoAtivoByLanguage(language: String): Flow<Documento?>

    @Query(
        "SELECT id, nome, totalPalavras, criadoEm, tipoOrigem, NULL AS textoOriginal, " +
            "idiomaDetectado, idiomaConfianca, resumoEstrutural, contentHash, totalChunks " +
            "FROM documentos ORDER BY criadoEm DESC"
    )
    fun getAllDocumentos(): Flow<List<Documento>>

    @Query(
        "SELECT id, nome, totalPalavras, criadoEm, tipoOrigem, NULL AS textoOriginal, " +
            "idiomaDetectado, idiomaConfianca, resumoEstrutural, contentHash, totalChunks " +
            "FROM documentos WHERE idiomaDetectado = :language ORDER BY criadoEm DESC"
    )
    fun getAllDocumentosByLanguage(language: String): Flow<List<Documento>>

    @Query("SELECT idiomaDetectado FROM documentos WHERE TRIM(idiomaDetectado) != '' GROUP BY idiomaDetectado ORDER BY COUNT(*) DESC LIMIT 1")
    suspend fun getMostFrequentLanguage(): String?

    @Query("SELECT * FROM documentos WHERE id = :id LIMIT 1")
    suspend fun getDocumentoById(id: String): Documento?

    /**
     * Carrega vários documentos numa única consulta (ADR 0058, #11). A ordem do resultado NÃO segue
     * [ids]; o chamador reordena se precisar.
     */
    @Query("SELECT * FROM documentos WHERE id IN (:ids)")
    suspend fun getDocumentosByIds(ids: List<String>): List<Documento>

    @Query("SELECT * FROM documentos WHERE contentHash = :hash AND contentHash != '' LIMIT 1")
    suspend fun getDocumentoByHash(hash: String): Documento?

    @Query("DELETE FROM documento_chunks WHERE documentoId = :documentoId")
    suspend fun deleteChunksForDocumento(documentoId: String)

    @Query("DELETE FROM documentos WHERE id = :id")
    suspend fun deleteDocumentoRawById(id: String)

    /**
     * Remove explicitamente os chunks antes de apagar o documento para acionar os triggers
     * BEFORE DELETE do FTS4 em vez de depender de ON DELETE CASCADE.
     */
    @Transaction
    suspend fun deleteDocumentoById(id: String) {
        deleteChunksForDocumento(id)
        deleteDocumentoRawById(id)
    }

    @Query("DELETE FROM documento_chunks")
    suspend fun deleteAllChunks()

    @Query("DELETE FROM documentos")
    suspend fun deleteAllDocumentosRaw()

    @Transaction
    suspend fun deleteAllDocumentosSafely() {
        deleteAllChunks()
        deleteAllDocumentosRaw()
    }
}
