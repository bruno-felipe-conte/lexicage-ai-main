package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Desacopla a ocorrência de um lema em um documento específico do progresso SRS global do lema (ADR-0008).
 */
@Entity(
    tableName = "lema_ocorrencias",
    primaryKeys = ["documentoId", "lemaId"],
    foreignKeys = [
        ForeignKey(
            entity = Documento::class,
            parentColumns = ["id"],
            childColumns = ["documentoId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Lema::class,
            parentColumns = ["id"],
            childColumns = ["lemaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("documentoId"),
        Index("lemaId")
    ]
)
data class LemaOcorrencia(
    val documentoId: String,
    val lemaId: String,
    val contagem: Int,
    val textShare: Double,
    val fraseExemplo: String
)

@Dao
interface LemaOcorrenciaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOcorrencias(ocorrencias: List<LemaOcorrencia>)

    @Query("SELECT * FROM lema_ocorrencias WHERE documentoId = :docId")
    fun getOcorrenciasByDocumento(docId: String): Flow<List<LemaOcorrencia>>

    @Query("SELECT * FROM lema_ocorrencias WHERE documentoId = :docId")
    suspend fun getOcorrenciasByDocumentoSync(docId: String): List<LemaOcorrencia>

    /**
     * IDs distintos dos lemas presentes em vários documentos numa única consulta (ADR 0058, #11),
     * substituindo N chamadas a [getOcorrenciasByDocumentoSync] na montagem do contexto do chat.
     */
    @Query("SELECT DISTINCT lemaId FROM lema_ocorrencias WHERE documentoId IN (:docIds)")
    suspend fun getLemaIdsForDocumentos(docIds: List<String>): List<String>

    @Query("DELETE FROM lema_ocorrencias")
    suspend fun deleteAllOcorrencias()
}
