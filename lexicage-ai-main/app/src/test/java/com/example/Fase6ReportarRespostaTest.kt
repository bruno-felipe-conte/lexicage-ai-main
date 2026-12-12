package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.ChatRepository
import com.example.data.VocabularyRepository
import com.example.data.backup.LocalBackupManager
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.llm.LLMManager
import com.example.data.local.Conversa
import com.example.data.local.LexiCageDatabase
import com.example.data.local.MensagemEntity
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.ThemeConfig
import com.example.ui.ConversaScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Fase6ReportarRespostaTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun migration17To18_addsColumnsAndPreservesRows() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_mig_17_18_${System.nanoTime()}.db"
        val v17Schema = listOf(
            File("schemas/com.example.data.local.LexiCageDatabase/17.json"),
            File("app/schemas/com.example.data.local.LexiCageDatabase/17.json")
        ).first { it.exists() }
        val dbJson = JSONObject(v17Schema.readText()).getJSONObject("database")
        val entities = dbJson.getJSONArray("entities")
        val setupQueries = dbJson.getJSONArray("setupQueries")

        val helper = object : SQLiteOpenHelper(context, dbName, null, 17) {
            override fun onCreate(db: SQLiteDatabase) {
                for (i in 0 until entities.length()) {
                    val entity = entities.getJSONObject(i)
                    val tableName = entity.getString("tableName")
                    db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", tableName))
                    val indices = entity.optJSONArray("indices")
                    if (indices != null) {
                        for (j in 0 until indices.length()) {
                            db.execSQL(
                                indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tableName)
                            )
                        }
                    }
                }
                for (i in 0 until setupQueries.length()) {
                    db.execSQL(setupQueries.getString(i))
                }
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        helper.writableDatabase.use { db ->
            db.execSQL(
                "INSERT INTO conversas VALUES ('c1', 'Chat', '', 1000, 1000, NULL, 'it-IT', 1.0, 'FREE_CHAT', 0, 'DEFAULT')"
            )
            db.execSQL(
                "INSERT INTO mensagens VALUES ('m1', 'c1', 'AI', 'Ciao amico', '[]', 1000, '', 0, '', '', '[]', 2, 'DONE', 0)"
            )
        }
        helper.close()

        val upgraded = Room.databaseBuilder(context, LexiCageDatabase::class.java, dbName)
            .addMigrations(LexiCageDatabase.MIGRATION_17_18)
            .allowMainThreadQueries()
            .build()
        try {
            val cols = mutableSetOf<String>()
            upgraded.openHelper.writableDatabase.query("PRAGMA table_info(`mensagens`)").use { c ->
                val idx = c.getColumnIndex("name")
                while (c.moveToNext()) if (idx >= 0) cols.add(c.getString(idx))
            }
            assertTrue("reportReason" in cols)
            assertTrue("reportedAt" in cols)

            val row = runBlocking { upgraded.mensagemDao().getMensagemById("m1") }!!
            assertEquals("Ciao amico", row.texto)
            assertEquals("", row.reportReason)
            assertEquals(0L, row.reportedAt)

            LexiCageDatabase.MIGRATION_17_18.migrate(upgraded.openHelper.writableDatabase)
        } finally {
            upgraded.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun repositoryReport_persistsAndLogsDiagnosticEvent() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.conversaDao().insertConversa(Conversa(id = "conv-r1", titulo = "Teste", targetLanguage = "it-IT"))
            db.mensagemDao().insertMensagem(
                MensagemEntity(id = "msg-ai-1", conversaId = "conv-r1", autor = "AI", texto = "Risposta di test")
            )
            val repo = ChatRepository(context, db, LLMManager(context), VocabularyRepository(context))
            repo.reportAiMessage("msg-ai-1", "Informação incorreta", nowMs = 123456L)

            val reported = repo.getReportedMessages()
            assertEquals(1, reported.size)
            assertEquals("msg-ai-1", reported.first().id)
            assertEquals("Informação incorreta", reported.first().reportReason)
            assertEquals(123456L, reported.first().reportedAt)
            assertTrue(AppErrorReporter.events.value.any { it.code == "USER-REPORTED-REPLY" })
        } finally {
            db.close()
        }
    }

    @Test
    fun backupRoundTrip_preservesReportReasonAndReportedAt() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = LexiCageDatabase.getInstance(context)
        val cid = "conv-bk-${System.nanoTime()}"
        val mid = "msg-bk-${System.nanoTime()}"
        try {
            db.conversaDao().insertConversa(Conversa(id = cid, titulo = "Bk", targetLanguage = "it-IT"))
            db.mensagemDao().insertMensagem(
                MensagemEntity(
                    id = mid,
                    conversaId = cid,
                    autor = "AI",
                    texto = "Testo",
                    reportReason = "Conteúdo inadequado",
                    reportedAt = 987654L
                )
            )
            val manager = LocalBackupManager(context)
            val json = manager.exportBackupJson(includeConversations = true).getOrThrow().first
            db.mensagemDao().deleteMensagemById(mid)
            db.conversaDao().deleteConversaById(cid)

            val res = manager.importBackupJsonMerge(json)
            assertTrue(res.isSuccess)
            val restored = db.mensagemDao().getMensagemById(mid)!!
            assertEquals("Conteúdo inadequado", restored.reportReason)
            assertEquals(987654L, restored.reportedAt)
        } finally {
            db.mensagemDao().deleteMensagemById(mid)
            db.conversaDao().deleteConversaById(cid)
        }
    }

    @Test
    fun composeUi_reportButtonOnlyOnAiAndDialogConfirmsReason() {
        var reportedPair: Pair<String, String>? = null
        val messages = listOf(
            ChatMessage(id = "u1", sender = MessageSender.USER, text = "Ciao"),
            ChatMessage(id = "a1", sender = MessageSender.AI, text = "Ciao! Come stai?")
        )
        composeRule.setContent {
            MyApplicationTheme(themeConfig = ThemeConfig.Default) {
                ConversaScreen(
                    dailySlots = emptyList(),
                    messages = messages,
                    isListening = false,
                    isHandsFree = false,
                    speechRate = 1.0f,
                    theme = ThemeConfig.Default,
                    currentLanguage = AppLanguage.PT,
                    onSpeechRateChange = {},
                    onToggleHandsFree = {},
                    onToggleListening = {},
                    onSendMessage = {},
                    onSpeakText = {},
                    onAskHint = {},
                    targetLanguage = "it-IT",
                    onReportAiMessage = { id, reason -> reportedPair = id to reason }
                )
            }
        }

        assertEquals(0, composeRule.onAllNodesWithTag("ai_report_button_u1").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("ai_report_button_a1").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("ai_report_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_report_confirm").performClick()

        assertEquals("a1" to "Idioma errado", reportedPair)
    }
}