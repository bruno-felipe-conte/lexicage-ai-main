package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Conversa / Chat isolado com histórico e contexto próprios.
 */
@Entity(
    tableName = "conversas",
    indices = [
        Index("primaryDocumentId"),
        Index("targetLanguage"),
        Index(value = ["isPinned", "atualizadaEm"])
    ]
)
data class Conversa(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val titulo: String,
    val resumo: String = "",
    val criadaEm: Long = System.currentTimeMillis(),
    val atualizadaEm: Long = System.currentTimeMillis(),
    val primaryDocumentId: String? = null,
    val targetLanguage: String,
    val targetLanguageConfidence: Float = 0f,
    val mode: String = "FREE_CHAT",
    val isPinned: Boolean = false,
    val titleSource: String = TITLE_SOURCE_DEFAULT
) {
    companion object {
        const val TITLE_SOURCE_DEFAULT = "DEFAULT"
        const val TITLE_SOURCE_AUTO = "AUTO"
        const val TITLE_SOURCE_USER = "USER"
    }
}

/**
 * Associação N:N entre Conversa e Documento.
 * Permite associar um ou mais documentos a cada chat específico.
 */
@Entity(
    tableName = "conversa_documentos",
    primaryKeys = ["conversaId", "documentoId"],
    foreignKeys = [
        ForeignKey(
            entity = Conversa::class,
            parentColumns = ["id"],
            childColumns = ["conversaId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Documento::class,
            parentColumns = ["id"],
            childColumns = ["documentoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("conversaId"),
        Index("documentoId")
    ]
)
data class ConversaDocumento(
    val conversaId: String,
    val documentoId: String
)

/**
 * Mensagem individual persistida de um chat.
 */
@Entity(
    tableName = "mensagens",
    foreignKeys = [
        ForeignKey(
            entity = Conversa::class,
            parentColumns = ["id"],
            childColumns = ["conversaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("conversaId"),
        Index("criadaEm")
    ]
)
data class MensagemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val conversaId: String,
    val autor: String, // "USER" ou "AI"
    val texto: String,
    val bonusWordsJson: String = "[]",
    val criadaEm: Long = System.currentTimeMillis(),
    val correctedText: String = "",
    val needsCorrection: Boolean = false,
    val replyTranslation: String = "",
    val mainTipText: String = "",
    val suggestedVocabJson: String = "[]",
    val wordCount: Int = 0,
    val analysisStatus: String = "DONE",
    val isFavorite: Boolean = false,
    val reportReason: String = "",
    val reportedAt: Long = 0L
)

/**
 * Índice FTS4 sincronizado com `mensagens` para busca full-text instantânea no histórico (E51 / RF-155).
 */
@Fts4(contentEntity = MensagemEntity::class)
@Entity(tableName = "mensagens_fts")
data class MensagemFts(
    @ColumnInfo(name = "texto") val texto: String
)

/**
 * Registro de uso de uma palavra/lema pelo próprio estudante em uma mensagem.
 * Permite computar de forma estrita as palavras efetivamente aprendidas
 * (ex: 3 usos coerentes em >= 2 dias distintos).
 */
@Entity(
    tableName = "usos_palavra",
    foreignKeys = [
        ForeignKey(
            entity = Conversa::class,
            parentColumns = ["id"],
            childColumns = ["conversaId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["lemma", "mensagemId"], unique = true),
        Index("lemma"),
        Index("diaEpoch"),
        Index("conversaId")
    ]
)
data class UsoPalavra(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lemma: String,
    val mensagemId: String,
    val conversaId: String? = null,
    val diaEpoch: Long,
    val veredito: String = "CORRETO" // "CORRETO", "INCORRETO", "NAO_AVALIADO"
)

/**
 * Registro de erro gramatical identificado na produção escrita do usuário.
 * Alimenta conselhos pedagógicos pontuais e painel de erros recorrentes.
 */
@Entity(
    tableName = "erros_gramatica",
    foreignKeys = [
        ForeignKey(
            entity = Conversa::class,
            parentColumns = ["id"],
            childColumns = ["conversaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("conversaId"),
        Index("regra")
    ]
)
data class ErroGramatica(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversaId: String,
    val mensagemId: String = "",
    val regra: String, // Ex.: "CONCORDANZA", "ARTICOLO", "AUSILIARE", etc.
    val trecho: String,
    val correcao: String,
    val explicacao: String,
    val criadaEm: Long = System.currentTimeMillis()
)
