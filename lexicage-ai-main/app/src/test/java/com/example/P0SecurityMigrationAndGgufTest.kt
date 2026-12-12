package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.example.data.PluginRegistry
import com.example.data.llm.NativeLlmManager
import com.example.data.llm.ThinkTagStreamFilter
import com.example.data.local.LexiCageDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class P0SecurityMigrationAndGgufTest {

    @Test
    fun notionWebhook_rejectsCleartextHttpAndPersistsHttps() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val registry = PluginRegistry.getInstance(context)
        registry.updateNotionWebhookUrl("")

        // Bloqueia HTTP em texto claro na borda do cliente
        registry.updateNotionWebhookUrl("http://insecure.example.com/hook")
        assertEquals("", registry.notionWebhookUrl.value)

        // Aceita HTTPS seguro
        val secureUrl = "https://hook.eu1.make.com/lexicage-test-token"
        registry.updateNotionWebhookUrl(secureUrl)
        assertEquals(secureUrl, registry.notionWebhookUrl.value)

        // Limpa estado para não poluir outros testes Robolectric
        registry.updateNotionWebhookUrl("")
    }

    @Test
    fun migration8To9_preservesSrsLemmasAndCreatesFts4AndConversaColumns() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_8_9_${System.nanoTime()}.db"
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(8) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE `documentos` (
                            `id` TEXT NOT NULL PRIMARY KEY,
                            `nome` TEXT NOT NULL,
                            `dataImportacao` INTEGER NOT NULL,
                            `totalTokens` INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE `lemas` (
                            `id` TEXT NOT NULL PRIMARY KEY,
                            `documentoId` TEXT,
                            `lema` TEXT NOT NULL,
                            `retentionState` INTEGER NOT NULL,
                            `stability` REAL NOT NULL,
                            `dueAt` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE `conversas` (
                            `id` TEXT NOT NULL PRIMARY KEY,
                            `titulo` TEXT NOT NULL,
                            `criadaEm` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE `conversa_documentos` (
                            `conversaId` TEXT NOT NULL,
                            `documentoId` TEXT NOT NULL,
                            PRIMARY KEY(`conversaId`, `documentoId`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE `mensagens` (
                            `id` TEXT NOT NULL PRIMARY KEY,
                            `conversaId` TEXT NOT NULL,
                            `texto` TEXT NOT NULL
                        )
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase

        // Popula dados reais no schema v8
        db.execSQL(
            "INSERT INTO `documentos` (`id`, `nome`, `dataImportacao`, `totalTokens`) VALUES ('doc_1', 'Il Gattopardo', 1700000000, 120)"
        )
        db.execSQL(
            "INSERT INTO `lemas` (`id`, `documentoId`, `lema`, `retentionState`, `stability`, `dueAt`) VALUES ('lem_1', 'doc_1', 'silenzio', 2, 14.5, 1700500000)"
        )
        db.execSQL(
            "INSERT INTO `conversas` (`id`, `titulo`, `criadaEm`) VALUES ('conv_1', 'Sessão 1', 1700000100)"
        )
        db.execSQL(
            "INSERT INTO `conversa_documentos` (`conversaId`, `documentoId`) VALUES ('conv_1', 'doc_1')"
        )
        db.execSQL(
            "INSERT INTO `mensagens` (`id`, `conversaId`, `texto`) VALUES ('msg_1', 'conv_1', 'Ciao!')"
        )

        // Executa MIGRATION_8_9 real
        LexiCageDatabase.MIGRATION_8_9.migrate(db)

        // 1. Progresso SRS em `lemas` permaneceu 100% intacto
        db.query("SELECT `lema`, `retentionState`, `stability`, `dueAt` FROM `lemas` WHERE `id` = 'lem_1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("silenzio", c.getString(0))
            assertEquals(2, c.getInt(1))
            assertEquals(14.5, c.getDouble(2), 0.001)
            assertEquals(1700500000L, c.getLong(3))
        }

        // 2. Novas colunas de `conversas` populadas automaticamente a partir de `conversa_documentos`
        db.query("SELECT `primaryDocumentId`, `targetLanguage`, `mode` FROM `conversas` WHERE `id` = 'conv_1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("doc_1", c.getString(0))
            assertEquals("it", c.getString(1))
            assertEquals("DOCUMENT_STUDY", c.getString(2))
        }

        // 3. Novas colunas de `mensagens` com defaults corretos
        db.query("SELECT `wordCount`, `analysisStatus` FROM `mensagens` WHERE `id` = 'msg_1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(-1, c.getInt(0))
            assertEquals("DONE", c.getString(1))
        }

        // 4. Tabelas `documento_chunks` e FTS4 criadas e funcionais
        db.execSQL(
            "INSERT INTO `documento_chunks` (`documentoId`, `chunkIndex`, `heading`, `texto`, `charStart`, `charEnd`, `tokenEstimate`) VALUES ('doc_1', 0, 'Cap 1', 'silenzio nel palazzo', 0, 20, 4)"
        )
        db.execSQL(
            "INSERT INTO `documento_chunks_fts` (`docid`, `documentoId`, `heading`, `texto`) VALUES (1, 'doc_1', 'Cap 1', 'silenzio nel palazzo')"
        )
        db.query("SELECT COUNT(*) FROM `documento_chunks_fts` WHERE `documento_chunks_fts` MATCH 'silenzio'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }

        db.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun ggufMemoryBudget_blocksInsufficientRamAndAllowsSufficientRam() {
        val qwen17bBytes = 1_560L * 1024L * 1024L // ~1.56 GB
        val lowAvailRam = 1_200L * 1024L * 1024L  // 1.2 GB livre
        val highAvailRam = 2_600L * 1024L * 1024L // 2.6 GB livre

        val err = NativeLlmManager.checkGgufMemoryBudget(qwen17bBytes, lowAvailRam)
        assertNotNull("Deve retornar erro claro quando RAM livre é insuficiente", err)
        assertTrue(err!!.contains("RAM livre insuficiente"))

        val ok = NativeLlmManager.checkGgufMemoryBudget(qwen17bBytes, highAvailRam)
        assertNull("Deve permitir load quando há RAM livre suficiente", ok)
    }

    @Test
    fun qwen3Prompt_injectsNoThinkAndFilterStripsHiddenReasoning() {
        val formatted = NativeLlmManager.formatGgufPromptForModel(
            modelHint = "qwen3-1.7b-q6_k.gguf",
            systemInstruction = "Você é um tutor.",
            prompt = "Ciao!"
        )
        assertTrue(formatted.contains("/no_think"))
        assertTrue(formatted.contains("<|im_start|>system"))

        val filter = ThinkTagStreamFilter()
        val raw = "<think>analisando gramatica italiana...</think>Ciao! Come stai oggi?"
        val cleaned = (filter.feed(raw) + filter.flush()).trim()
        assertEquals("Ciao! Come stai oggi?", cleaned)
    }
}
