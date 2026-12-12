package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(
    tableName = "documento_chunks",
    foreignKeys = [
        ForeignKey(
            entity = Documento::class,
            parentColumns = ["id"],
            childColumns = ["documentoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["documentoId", "chunkIndex"], unique = true),
        Index("documentoId")
    ]
)
data class DocumentoChunk(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "rowid")
    val rowid: Long = 0,
    val documentoId: String,
    val chunkIndex: Int,
    val heading: String = "",
    val texto: String,
    val charStart: Int = 0,
    val charEnd: Int = 0,
    val tokenEstimate: Int = 0
)

@Entity(tableName = "documento_chunks_fts")
@Fts4(contentEntity = DocumentoChunk::class)
data class DocumentoChunkFts(
    @PrimaryKey
    @ColumnInfo(name = "rowid")
    val rowid: Long,
    val documentoId: String,
    val heading: String,
    val texto: String
)

@Dao
interface DocumentoChunkDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<DocumentoChunk>)

    @Query("SELECT * FROM documento_chunks WHERE documentoId = :documentoId ORDER BY chunkIndex ASC")
    suspend fun getChunksForDocument(documentoId: String): List<DocumentoChunk>

    @Query("SELECT * FROM documento_chunks WHERE documentoId = :documentoId ORDER BY chunkIndex ASC LIMIT :limit")
    suspend fun getFirstChunksForDocument(documentoId: String, limit: Int): List<DocumentoChunk>

    @Query("SELECT * FROM documento_chunks WHERE documentoId = :documentoId ORDER BY chunkIndex DESC LIMIT :limit")
    suspend fun getLastChunksForDocument(documentoId: String, limit: Int): List<DocumentoChunk>

    @Query("SELECT * FROM documento_chunks WHERE documentoId = :documentoId AND chunkIndex IN (:indices) ORDER BY chunkIndex ASC")
    suspend fun getChunksByIndices(documentoId: String, indices: List<Int>): List<DocumentoChunk>

    @Query("SELECT COUNT(*) FROM documento_chunks WHERE documentoId = :documentoId")
    suspend fun countChunksForDocument(documentoId: String): Int

    @Query(
        """
        SELECT c.* FROM documento_chunks c
        JOIN documento_chunks_fts fts ON c.rowid = fts.rowid
        WHERE c.documentoId = :documentoId
          AND documento_chunks_fts MATCH :ftsQuery
        ORDER BY c.chunkIndex ASC
        LIMIT :limit
        """
    )
    suspend fun searchChunksFts(
        documentoId: String,
        ftsQuery: String,
        limit: Int = 5
    ): List<DocumentoChunk>

    @Query(
        """
        SELECT * FROM documento_chunks
        WHERE documentoId = :documentoId
          AND (texto LIKE '%' || :term || '%' OR heading LIKE '%' || :term || '%')
        ORDER BY chunkIndex ASC
        LIMIT :limit
        """
    )
    suspend fun searchChunksLike(
        documentoId: String,
        term: String,
        limit: Int = 5
    ): List<DocumentoChunk>

    @Query("SELECT COUNT(*) FROM documento_chunks_fts WHERE documentoId = :documentoId")
    suspend fun countFtsEntriesForDocument(documentoId: String): Int

    @Query("DELETE FROM documento_chunks WHERE documentoId = :documentoId")
    suspend fun deleteChunksForDocument(documentoId: String)
}

