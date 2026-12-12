package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChatRepository
import com.example.data.VocabularyRepository
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.local.Conversa
import com.example.data.local.LexiCageDatabase
import com.example.data.local.MensagemEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DrawerHistoryE44Test {

    private fun createInMemoryDb(context: Context): LexiCageDatabase {
        return Room.inMemoryDatabaseBuilder(context, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @Test
    fun migration9To10_addsIsPinnedAndTitleSourcePreservingExistingRows() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_9_10_${System.nanoTime()}.db"
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(9) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE `conversas` (
                            `id` TEXT NOT NULL PRIMARY KEY,
                            `titulo` TEXT NOT NULL,
                            `resumo` TEXT NOT NULL,
                            `criadaEm` INTEGER NOT NULL,
                            `atualizadaEm` INTEGER NOT NULL,
                            `primaryDocumentId` TEXT,
                            `targetLanguage` TEXT NOT NULL,
                            `targetLanguageConfidence` REAL NOT NULL,
                            `mode` TEXT NOT NULL
                        )
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase
        try {
            db.execSQL(
                "INSERT INTO `conversas` (`id`, `titulo`, `resumo`, `criadaEm`, `atualizadaEm`, `primaryDocumentId`, `targetLanguage`, `targetLanguageConfidence`, `mode`) " +
                    "VALUES ('c_old', 'Sessão Antiga', 'Resumo', 1000, 2000, NULL, 'it', 1.0, 'FREE_CHAT')"
            )

            LexiCageDatabase.MIGRATION_9_10.migrate(db)

            db.query("SELECT `titulo`, `atualizadaEm`, `isPinned`, `titleSource` FROM `conversas` WHERE `id` = 'c_old'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Sessão Antiga", cursor.getString(0))
                assertEquals(2000L, cursor.getLong(1))
                assertEquals(0, cursor.getInt(2))
                assertEquals("DEFAULT", cursor.getString(3))
            }

            db.query("SELECT name FROM sqlite_master WHERE type='index' AND name='index_conversas_isPinned_atualizadaEm'").use { idx ->
                assertTrue(idx.moveToFirst())
            }
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun daoOrdering_pinnedFirstThenAtualizadaEmDesc_andRenamePinPreserveTimestamp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = createInMemoryDb(context)
        try {
            val dao = db.conversaDao()
            dao.insertConversa(Conversa(id = "c1", titulo = "Antiga", criadaEm = 100L, atualizadaEm = 1000L, isPinned = false, targetLanguage = "it-IT"))
            dao.insertConversa(Conversa(id = "c2", titulo = "Recente", criadaEm = 200L, atualizadaEm = 5000L, isPinned = false, targetLanguage = "it-IT"))
            dao.insertConversa(Conversa(id = "c3", titulo = "Fixada Antiga", criadaEm = 50L, atualizadaEm = 500L, isPinned = true, targetLanguage = "it-IT"))

            val ordered = dao.getAllConversasFlow().first()
            assertEquals(listOf("c3", "c2", "c1"), ordered.map { it.id })

            // Renomear marca USER e não altera atualizadaEm
            dao.renameConversa("c1", "Renomeada Pelo Usuário")
            val renamed = dao.getConversaById("c1")!!
            assertEquals("Renomeada Pelo Usuário", renamed.titulo)
            assertEquals(Conversa.TITLE_SOURCE_USER, renamed.titleSource)
            assertEquals(1000L, renamed.atualizadaEm)

            // Pin/Unpin não altera atualizadaEm
            dao.setPinned("c1", true)
            val pinned = dao.getConversaById("c1")!!
            assertTrue(pinned.isPinned)
            assertEquals(1000L, pinned.atualizadaEm)

            val reordered = dao.getAllConversasFlow().first()
            assertEquals(listOf("c1", "c3", "c2"), reordered.map { it.id })
        } finally {
            db.close()
        }
    }

    @Test
    fun updateAutoTitleIfDefault_neverOverwritesUserTitle() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = createInMemoryDb(context)
        try {
            val dao = db.conversaDao()
            dao.insertConversa(Conversa(id = "c_def", titulo = "Conversa livre", titleSource = Conversa.TITLE_SOURCE_DEFAULT, targetLanguage = "it-IT"))
            dao.insertConversa(Conversa(id = "c_usr", titulo = "Meu Título", titleSource = Conversa.TITLE_SOURCE_USER, targetLanguage = "it-IT"))

            val updatedDef = dao.updateAutoTitleIfDefault("c_def", "Café em Roma")
            val updatedUsr = dao.updateAutoTitleIfDefault("c_usr", "Tentativa Sobrescrita")

            assertEquals(1, updatedDef)
            assertEquals(0, updatedUsr)
            assertEquals("Café em Roma", dao.getConversaById("c_def")?.titulo)
            assertEquals(Conversa.TITLE_SOURCE_AUTO, dao.getConversaById("c_def")?.titleSource)
            assertEquals("Meu Título", dao.getConversaById("c_usr")?.titulo)
            assertEquals(Conversa.TITLE_SOURCE_USER, dao.getConversaById("c_usr")?.titleSource)
        } finally {
            db.close()
        }
    }

    @Test
    fun searchConversas_matchesTitleAndMessagesAndEscapesSqlWildcards() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = createInMemoryDb(context)
        try {
            val cDao = db.conversaDao()
            val mDao = db.mensagemDao()
            cDao.insertConversa(Conversa(id = "c1", titulo = "Progresso 100% hoje", atualizadaEm = 3000L, targetLanguage = "it-IT"))
            cDao.insertConversa(Conversa(id = "c2", titulo = "Progresso 1000 hoje", atualizadaEm = 2000L, targetLanguage = "it-IT"))
            cDao.insertConversa(Conversa(id = "c3", titulo = "Outro assunto", atualizadaEm = 1000L, targetLanguage = "it-IT"))
            cDao.insertConversa(Conversa(id = "c4", titulo = "Código a_b", atualizadaEm = 4000L, targetLanguage = "it-IT"))
            cDao.insertConversa(Conversa(id = "c5", titulo = "Código axb", atualizadaEm = 3500L, targetLanguage = "it-IT"))

            mDao.insertMensagem(MensagemEntity(id = "m1", conversaId = "c3", autor = "USER", texto = "Vorrei parlare di cappuccino"))

            // Busca por conteúdo de mensagem
            val msgMatches = cDao.searchConversaIds(ChatRepository.escapeSqlLikePattern("cappuccino"))
            assertEquals(listOf("c3"), msgMatches)

            // Escape de '%' literal
            val percentMatches = cDao.searchConversaIds(ChatRepository.escapeSqlLikePattern("100%"))
            assertEquals(listOf("c1"), percentMatches)

            // Escape de '_' literal
            val underscoreMatches = cDao.searchConversaIds(ChatRepository.escapeSqlLikePattern("a_b"))
            assertEquals(listOf("c4"), underscoreMatches)
        } finally {
            db.close()
        }
    }

    @Test
    fun autoTitleHeuristic_andSanitizer_enforceFiveWordsLimit() = runBlocking {
        val heuristic = LLMManager.buildLocalHeuristicTitle("  ciao! vorrei imparare molte parole italiane oggi presto ")
        assertEquals("Ciao vorrei imparare molte parole", heuristic)
        assertTrue(heuristic.split(" ").size <= 5)

        val sanitized = LLMManager.sanitizeConversationTitle("Título: \"Viagem gastronômica pela Toscana antiga hoje\".\nLinha extra")
        assertEquals("Viagem gastronômica pela Toscana antiga", sanitized)
        assertFalse(sanitized.contains("\""))
        assertTrue(sanitized.split(" ").size <= 5)

        val mgr = LLMManager(ApplicationProvider.getApplicationContext())
        val nativeRes = mgr.generateConversationTitle(
            userMessage = "come posso ordinare un espresso al bar",
            aiReply = "Puoi dire...",
            uiLanguage = "pt",
            config = LLMConfig(provider = LLMProvider.NATIVE)
        )
        assertTrue(nativeRes.isSuccess)
        assertEquals("Come posso ordinare un espresso", nativeRes.getOrNull())
    }

    @Test
    fun startOrReuseFreeConversa_reusesEmptyFreeChatWithoutDuplicating() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = createInMemoryDb(context)
        try {
            val repo = ChatRepository(
                context = context,
                db = db,
                llmManager = LLMManager(context),
                vocabularyRepository = VocabularyRepository(context)
            )
            val firstId = repo.criarConversaLivre(titulo = "Conversa livre", targetLanguage = "it")
            val reusedId = repo.startOrReuseFreeConversa(targetLanguage = "it", defaultTitle = "Conversa livre")
            assertEquals(firstId, reusedId)

            // Após inserir mensagem, cria uma nova conversa livre
            db.mensagemDao().insertMensagem(
                MensagemEntity(id = "m_used", conversaId = firstId, autor = "USER", texto = "Ciao!")
            )
            val secondId = repo.startOrReuseFreeConversa(targetLanguage = "it", defaultTitle = "Conversa livre")
            assertNotEquals(firstId, secondId)

            // Se a conversa ativa for DOCUMENT_STUDY, mesmo vazia cria nova conversa livre
            val docConvId = repo.criarNovaConversa(titulo = "Doc study", documentoIds = emptyList(), targetLanguage = "it-IT")
            db.conversaDao().updatePrimaryDocument(docConvId, "doc_x", "DOCUMENT_STUDY", "it", 1f)
            val afterDocId = repo.startOrReuseFreeConversa(targetLanguage = "it", defaultTitle = "Conversa livre")
            assertNotEquals(docConvId, afterDocId)
        } finally {
            db.close()
        }
    }
}
