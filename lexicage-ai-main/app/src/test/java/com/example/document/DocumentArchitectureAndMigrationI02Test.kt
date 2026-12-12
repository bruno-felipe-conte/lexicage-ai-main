package com.example.document

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChatRepository
import com.example.data.VocabularyRepository
import com.example.data.document.DocumentContextRetriever
import com.example.data.document.DocumentTextProcessor
import com.example.data.llm.LLMConfig
import com.example.data.llm.LLMManager
import com.example.data.llm.LLMProvider
import com.example.data.local.Documento
import com.example.data.local.DocumentoChunk
import com.example.data.local.LexiCageDatabase
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DocumentArchitectureAndMigrationI02Test {

    private lateinit var context: Context
    private val createdDbNames = mutableListOf<String>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        createdDbNames.forEach { runCatching { context.deleteDatabase(it) } }
    }

    private fun newInMemoryDb(): LexiCageDatabase =
        Room.inMemoryDatabaseBuilder(context, LexiCageDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    private fun resetDbSingleton() {
        runCatching {
            val field = LexiCageDatabase::class.java.getDeclaredField("INSTANCE")
            field.isAccessible = true
            (field.get(null) as? RoomDatabase)?.close()
            field.set(null, null)
        }
    }

    private fun longText(): String = (1..10).joinToString("\n\n") { n ->
        val special = when (n) {
            5 -> " L'astrolabio di rame segnava la rotta delle costellazioni."
            10 -> " Il capitolo conclusivo racconta il ritorno finale a casa."
            else -> ""
        }
        "Capitolo $n\n\n" +
            "Questo paragrafo descrive la vita quotidiana nella grande casa siciliana durante il capitolo numero $n con molti dettagli ordinari. "
                .repeat(8) + special
    }

    private suspend fun insertDocument(
        db: LexiCageDatabase,
        id: String,
        name: String,
        text: String
    ): Documento {
        val normalized = DocumentTextProcessor.normalizeText(text)
        val chunks = DocumentTextProcessor.splitIntoChunks(id, normalized)
        val doc = Documento(
            id = id,
            nome = name,
            totalPalavras = DocumentTextProcessor.countWords(normalized),
            tipoOrigem = "TEXT",
            textoOriginal = normalized,
            resumoEstrutural = DocumentTextProcessor.buildStructuralSummary(name, normalized, chunks),
            contentHash = DocumentTextProcessor.sha256(normalized),
            totalChunks = chunks.size,
            idiomaDetectado = "it-IT"
        )
        db.documentoDao().insertDocumento(doc)
        db.documentoChunkDao().insertChunks(chunks)
        return doc
    }

    private fun ftsIntegrityCheck(db: LexiCageDatabase) {
        db.openHelper.writableDatabase.execSQL(
            "INSERT INTO documento_chunks_fts(documento_chunks_fts) VALUES('integrity-check')"
        )
    }

    // ───────────────────────── Migração v8 → v9 ─────────────────────────

    private val v8Ddl = listOf(
        "CREATE TABLE IF NOT EXISTS `documentos` (`id` TEXT NOT NULL, `nome` TEXT NOT NULL, `totalPalavras` INTEGER NOT NULL, `criadoEm` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `lemas` (`id` TEXT NOT NULL, `documentoId` TEXT NOT NULL, `lema` TEXT NOT NULL, `classeGramatical` TEXT NOT NULL, `traducao` TEXT NOT NULL, `textShare` REAL NOT NULL, `globalUtility` INTEGER NOT NULL, `priorityScore` REAL NOT NULL, `tier` TEXT NOT NULL, `retentionState` INTEGER NOT NULL, `fraseExemplo` TEXT NOT NULL, `fraseLacuna` TEXT NOT NULL, `dueAt` INTEGER NOT NULL, `intervalDays` INTEGER NOT NULL, `repetitions` INTEGER NOT NULL, `clarityTier` INTEGER NOT NULL, `cefrRoom` TEXT NOT NULL, `language` TEXT NOT NULL, `stability` REAL NOT NULL, `difficulty` REAL NOT NULL, `lastReviewAt` INTEGER NOT NULL, `lapses` INTEGER NOT NULL, `isFavorite` INTEGER NOT NULL, `isDifficult` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`documentoId`) REFERENCES `documentos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_lemas_documentoId` ON `lemas` (`documentoId`)",
        "CREATE INDEX IF NOT EXISTS `index_lemas_retentionState` ON `lemas` (`retentionState`)",
        "CREATE INDEX IF NOT EXISTS `index_lemas_priorityScore` ON `lemas` (`priorityScore`)",
        "CREATE INDEX IF NOT EXISTS `index_lemas_dueAt` ON `lemas` (`dueAt`)",
        "CREATE INDEX IF NOT EXISTS `index_lemas_cefrRoom` ON `lemas` (`cefrRoom`)",
        "CREATE INDEX IF NOT EXISTS `index_lemas_language_lema` ON `lemas` (`language`, `lema`)",
        "CREATE TABLE IF NOT EXISTS `lema_ocorrencias` (`documentoId` TEXT NOT NULL, `lemaId` TEXT NOT NULL, `contagem` INTEGER NOT NULL, `textShare` REAL NOT NULL, `fraseExemplo` TEXT NOT NULL, PRIMARY KEY(`documentoId`, `lemaId`), FOREIGN KEY(`documentoId`) REFERENCES `documentos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`lemaId`) REFERENCES `lemas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_lema_ocorrencias_documentoId` ON `lema_ocorrencias` (`documentoId`)",
        "CREATE INDEX IF NOT EXISTS `index_lema_ocorrencias_lemaId` ON `lema_ocorrencias` (`lemaId`)",
        "CREATE TABLE IF NOT EXISTS `variacoes` (`id` TEXT NOT NULL, `lemaId` TEXT NOT NULL, `forma` TEXT NOT NULL, `contagem` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`lemaId`) REFERENCES `lemas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_variacoes_lemaId` ON `variacoes` (`lemaId`)",
        "CREATE INDEX IF NOT EXISTS `index_variacoes_forma` ON `variacoes` (`forma`)",
        "CREATE TABLE IF NOT EXISTS `flashcards` (`id` TEXT NOT NULL, `lemmaId` TEXT NOT NULL, `frontText` TEXT NOT NULL, `backText` TEXT NOT NULL, `exampleSentence` TEXT NOT NULL, `clozeSentence` TEXT NOT NULL, `stage` INTEGER NOT NULL, `repsCount` INTEGER NOT NULL, `lapsesCount` INTEGER NOT NULL, `lastReviewedAt` INTEGER NOT NULL, `dueTimestamp` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`lemmaId`) REFERENCES `lemas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_flashcards_lemmaId` ON `flashcards` (`lemmaId`)",
        "CREATE INDEX IF NOT EXISTS `index_flashcards_dueTimestamp` ON `flashcards` (`dueTimestamp`)",
        "CREATE TABLE IF NOT EXISTS `tags` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `colorHex` TEXT NOT NULL, PRIMARY KEY(`id`))",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)",
        "CREATE TABLE IF NOT EXISTS `lemma_tag_cross_ref` (`lemmaId` TEXT NOT NULL, `tagId` TEXT NOT NULL, PRIMARY KEY(`lemmaId`, `tagId`), FOREIGN KEY(`lemmaId`) REFERENCES `lemas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_lemma_tag_cross_ref_lemmaId` ON `lemma_tag_cross_ref` (`lemmaId`)",
        "CREATE INDEX IF NOT EXISTS `index_lemma_tag_cross_ref_tagId` ON `lemma_tag_cross_ref` (`tagId`)",
        "CREATE TABLE IF NOT EXISTS `daily_retention_snapshots` (`snapshotKey` TEXT NOT NULL, `languageCode` TEXT NOT NULL, `dayLabel` TEXT NOT NULL, `dayEpoch` INTEGER NOT NULL, `newCount` INTEGER NOT NULL, `reviewingCount` INTEGER NOT NULL, `consolidatedCount` INTEGER NOT NULL, `masteredCount` INTEGER NOT NULL, `coveragePercent` REAL NOT NULL, PRIMARY KEY(`snapshotKey`))",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_daily_retention_snapshots_snapshotKey` ON `daily_retention_snapshots` (`snapshotKey`)",
        "CREATE INDEX IF NOT EXISTS `index_daily_retention_snapshots_dayEpoch` ON `daily_retention_snapshots` (`dayEpoch`)",
        "CREATE INDEX IF NOT EXISTS `index_daily_retention_snapshots_languageCode` ON `daily_retention_snapshots` (`languageCode`)",
        "CREATE TABLE IF NOT EXISTS `vocabolario_items` (`rowid` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `id` TEXT NOT NULL, `lemma` TEXT NOT NULL, `translationPt` TEXT NOT NULL, `pos` TEXT NOT NULL, `genderPlural` TEXT NOT NULL, `ipa` TEXT NOT NULL, `levelTemple` TEXT NOT NULL, `exampleSentenceIt` TEXT NOT NULL, `exampleSentencePt` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `isDifficult` INTEGER NOT NULL, `tierLevel` TEXT NOT NULL, `frequencyRank` INTEGER NOT NULL, `masteryCount` INTEGER NOT NULL)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_vocabolario_items_id` ON `vocabolario_items` (`id`)",
        "CREATE INDEX IF NOT EXISTS `index_vocabolario_items_lemma` ON `vocabolario_items` (`lemma`)",
        "CREATE INDEX IF NOT EXISTS `index_vocabolario_items_isFavorite` ON `vocabolario_items` (`isFavorite`)",
        "CREATE INDEX IF NOT EXISTS `index_vocabolario_items_isDifficult` ON `vocabolario_items` (`isDifficult`)",
        "CREATE INDEX IF NOT EXISTS `index_vocabolario_items_pos` ON `vocabolario_items` (`pos`)",
        "CREATE INDEX IF NOT EXISTS `index_vocabolario_items_levelTemple` ON `vocabolario_items` (`levelTemple`)",
        "CREATE INDEX IF NOT EXISTS `index_vocabolario_items_frequencyRank` ON `vocabolario_items` (`frequencyRank`)",
        "CREATE INDEX IF NOT EXISTS `index_vocabolario_items_tierLevel` ON `vocabolario_items` (`tierLevel`)",
        "CREATE VIRTUAL TABLE IF NOT EXISTS `vocabolario_fts` USING FTS4(`lemma` TEXT NOT NULL, `translationPt` TEXT NOT NULL, `ipa` TEXT NOT NULL, `exampleSentenceIt` TEXT NOT NULL, `exampleSentencePt` TEXT NOT NULL, content=`vocabolario_items`)",
        "CREATE TABLE IF NOT EXISTS `conversas` (`id` TEXT NOT NULL, `titulo` TEXT NOT NULL, `resumo` TEXT NOT NULL, `criadaEm` INTEGER NOT NULL, `atualizadaEm` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `conversa_documentos` (`conversaId` TEXT NOT NULL, `documentoId` TEXT NOT NULL, PRIMARY KEY(`conversaId`, `documentoId`), FOREIGN KEY(`conversaId`) REFERENCES `conversas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`documentoId`) REFERENCES `documentos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_conversa_documentos_conversaId` ON `conversa_documentos` (`conversaId`)",
        "CREATE INDEX IF NOT EXISTS `index_conversa_documentos_documentoId` ON `conversa_documentos` (`documentoId`)",
        "CREATE TABLE IF NOT EXISTS `mensagens` (`id` TEXT NOT NULL, `conversaId` TEXT NOT NULL, `autor` TEXT NOT NULL, `texto` TEXT NOT NULL, `bonusWordsJson` TEXT NOT NULL, `criadaEm` INTEGER NOT NULL, `correctedText` TEXT NOT NULL, `needsCorrection` INTEGER NOT NULL, `replyTranslation` TEXT NOT NULL, `mainTipText` TEXT NOT NULL, `suggestedVocabJson` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`conversaId`) REFERENCES `conversas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_mensagens_conversaId` ON `mensagens` (`conversaId`)",
        "CREATE INDEX IF NOT EXISTS `index_mensagens_criadaEm` ON `mensagens` (`criadaEm`)",
        "CREATE TABLE IF NOT EXISTS `usos_palavra` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `lemma` TEXT NOT NULL, `mensagemId` TEXT NOT NULL, `conversaId` TEXT, `diaEpoch` INTEGER NOT NULL, `veredito` TEXT NOT NULL, FOREIGN KEY(`conversaId`) REFERENCES `conversas`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_usos_palavra_lemma_mensagemId` ON `usos_palavra` (`lemma`, `mensagemId`)",
        "CREATE INDEX IF NOT EXISTS `index_usos_palavra_lemma` ON `usos_palavra` (`lemma`)",
        "CREATE INDEX IF NOT EXISTS `index_usos_palavra_diaEpoch` ON `usos_palavra` (`diaEpoch`)",
        "CREATE INDEX IF NOT EXISTS `index_usos_palavra_conversaId` ON `usos_palavra` (`conversaId`)",
        "CREATE TABLE IF NOT EXISTS `erros_gramatica` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `conversaId` TEXT NOT NULL, `mensagemId` TEXT NOT NULL, `regra` TEXT NOT NULL, `trecho` TEXT NOT NULL, `correcao` TEXT NOT NULL, `explicacao` TEXT NOT NULL, `criadaEm` INTEGER NOT NULL, FOREIGN KEY(`conversaId`) REFERENCES `conversas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_erros_gramatica_conversaId` ON `erros_gramatica` (`conversaId`)",
        "CREATE INDEX IF NOT EXISTS `index_erros_gramatica_regra` ON `erros_gramatica` (`regra`)",
        "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
        "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'v8-test-hash')"
    )

    @Test
    fun migration_8_to_9_preservesAllDataSetsWordCountSentinelAndEnablesFts4Triggers() = runBlocking {
        // Nome curto: no Windows o caminho do .db não pode passar de 260 caracteres (MAX_PATH).
        val dbName = "m89_${UUID.randomUUID().toString().take(8)}.db"
        createdDbNames.add(dbName)

        val helper = object : SQLiteOpenHelper(context, dbName, null, 8) {
            override fun onCreate(db: SQLiteDatabase) {
                v8Ddl.forEach { db.execSQL(it) }
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        helper.writableDatabase.let { db ->
            db.execSQL("INSERT INTO documentos VALUES ('doc_legacy', 'Livro Antigo.pdf', 1200, 1000)")
            db.execSQL(
                "INSERT INTO lemas VALUES ('lem_old', 'doc_legacy', 'casa', 'Sostantivo', 'casa', 2.5, 80, 70.0, 'ESSENTIAL', 1, " +
                    "'La casa è grande.', 'La [...] è grande.', 5000, 3, 2, 2, 'A1', 'it', 1.5, 5.0, 4000, 0, 0, 0)"
            )
            db.execSQL("INSERT INTO variacoes VALUES ('var_old', 'lem_old', 'case', 2)")
            db.execSQL("INSERT INTO lema_ocorrencias VALUES ('doc_legacy', 'lem_old', 4, 2.5, 'La casa è grande.')")
            db.execSQL("INSERT INTO conversas VALUES ('conv_doc', 'Chat do livro', 'resumo', 10, 20)")
            db.execSQL("INSERT INTO conversas VALUES ('conv_free', 'Chat livre', '', 11, 21)")
            db.execSQL("INSERT INTO conversa_documentos VALUES ('conv_doc', 'doc_legacy')")
            db.execSQL(
                "INSERT INTO mensagens VALUES ('msg_1', 'conv_doc', 'USER', 'Ciao, come stai oggi?', '[]', 100, '', 0, '', '', '[]')"
            )
            db.execSQL(
                "INSERT INTO mensagens VALUES ('msg_2', 'conv_doc', 'AI', 'Sto bene, grazie!', '[]', 200, '', 0, 'Estou bem!', '', '[]')"
            )
        }
        helper.close()

        val room = Room.databaseBuilder(context, LexiCageDatabase::class.java, dbName)
            .addMigrations(
                LexiCageDatabase.MIGRATION_8_9,
                LexiCageDatabase.MIGRATION_9_10,
                LexiCageDatabase.MIGRATION_10_11,
                LexiCageDatabase.MIGRATION_11_12,
                LexiCageDatabase.MIGRATION_12_13,
                LexiCageDatabase.MIGRATION_13_14,
                LexiCageDatabase.MIGRATION_14_15,
                LexiCageDatabase.MIGRATION_15_16,
                LexiCageDatabase.MIGRATION_16_17,
                LexiCageDatabase.MIGRATION_17_18
            )
            .allowMainThreadQueries()
            .build()
        try {
            // Documento legado preservado, sem texto inventado
            val doc = room.documentoDao().getDocumentoById("doc_legacy")
            assertNotNull(doc)
            assertEquals("Livro Antigo.pdf", doc!!.nome)
            assertEquals(1200, doc.totalPalavras)
            assertEquals("LEGACY", doc.tipoOrigem)
            assertNull(doc.textoOriginal)
            assertEquals(0, doc.totalChunks)

            // Lema + variação + ocorrência preservados
            val lema = room.lemaDao().getLemaComVariacoesById("lem_old")
            assertNotNull(lema)
            assertEquals(1, lema!!.variacoes.size)
            assertEquals(1, room.lemaOcorrenciaDao().getOcorrenciasByDocumentoSync("doc_legacy").size)

            // Conversas: backfill de modo/documento primário
            val convDoc = room.conversaDao().getConversaById("conv_doc")
            assertNotNull(convDoc)
            assertEquals("doc_legacy", convDoc!!.primaryDocumentId)
            assertEquals("DOCUMENT_STUDY", convDoc.mode)
            assertEquals("resumo", convDoc.resumo)
            val convFree = room.conversaDao().getConversaById("conv_free")
            assertNotNull(convFree)
            assertNull(convFree!!.primaryDocumentId)
            assertEquals("FREE_CHAT", convFree.mode)

            // Mensagens preservadas com sentinela wordCount = -1
            val msgs = room.mensagemDao().getMensagensForConversa("conv_doc")
            assertEquals(2, msgs.size)
            assertTrue(msgs.all { it.wordCount == -1 })
            assertTrue(msgs.all { it.analysisStatus == "DONE" })
            assertEquals("Ciao, come stai oggi?", msgs.first { it.id == "msg_1" }.texto)

            // Triggers FTS4 funcionam no banco migrado
            val newText = "Capitolo 1\n\nL'astrolabio misura la posizione delle stelle nel cielo notturno."
            val newDoc = insertDocument(room, "doc_new", "Novo.txt", newText)
            assertEquals(1, room.documentoChunkDao().countChunksForDocument(newDoc.id))
            assertEquals(1, room.documentoChunkDao().searchChunksFts("doc_new", "astrolabio*", 5).size)
            ftsIntegrityCheck(room)
        } finally {
            room.close()
        }
    }

    // ───────────────────────── Exclusão segura ─────────────────────────

    @Test
    fun deleteDocumentoById_removesChunksAndFtsEntriesInsideTransaction() = runBlocking {
        val db = newInMemoryDb()
        try {
            val chunks = (0..2).map { i ->
                DocumentoChunk(
                    documentoId = "doc_del",
                    chunkIndex = i,
                    heading = "Capitolo $i",
                    texto = "Trecho numero $i parla di astrolabio e costellazioni",
                    charStart = i * 100,
                    charEnd = i * 100 + 90,
                    tokenEstimate = 20
                )
            }
            db.documentoDao().insertDocumento(Documento("doc_del", "Del.txt", 30, textoOriginal = "x", totalChunks = 3, idiomaDetectado = "it-IT"))
            db.documentoChunkDao().insertChunks(chunks)

            assertEquals(3, db.documentoChunkDao().countChunksForDocument("doc_del"))
            assertEquals(3, db.documentoChunkDao().countFtsEntriesForDocument("doc_del"))
            assertTrue(db.documentoChunkDao().searchChunksFts("doc_del", "astrolabio*", 5).isNotEmpty())
            ftsIntegrityCheck(db)

            db.documentoDao().deleteDocumentoById("doc_del")

            assertNull(db.documentoDao().getDocumentoById("doc_del"))
            assertEquals(0, db.documentoChunkDao().countChunksForDocument("doc_del"))
            assertEquals(0, db.documentoChunkDao().countFtsEntriesForDocument("doc_del"))
            assertTrue(db.documentoChunkDao().searchChunksFts("doc_del", "astrolabio*", 5).isEmpty())
            // O índice FTS4 externo permanece consistente com a tabela de conteúdo
            ftsIntegrityCheck(db)
        } finally {
            db.close()
        }
    }

    // ───────────────────────── Sanitização FTS4 ─────────────────────────

    @Test
    fun ftsQuerySanitization_handlesAdversarialOperatorsAndPunctuationWithoutSQLiteException() = runBlocking {
        assertEquals(
            "ciao* OR foo* OR bar* OR test*",
            DocumentContextRetriever.sanitizeFtsQuery("\"ciao\" AND (OR NOT NEAR) -foo:bar *test*")
        )
        assertEquals("", DocumentContextRetriever.sanitizeFtsQuery(""))
        assertEquals("", DocumentContextRetriever.sanitizeFtsQuery("a o de da"))
        assertEquals("", DocumentContextRetriever.sanitizeFtsQuery("\"\" *** --- ::: ()()"))

        val db = newInMemoryDb()
        try {
            val doc = insertDocument(db, "doc_fts", "Longo.txt", longText())
            val hostile = listOf(
                "\"ciao\" AND (OR NOT NEAR) -foo:bar *test*",
                "\"\"\"\" *** --- ::: ()()",
                "",
                "a o de da",
                "astrolabio OR",
                "NEAR/2 astrolabio",
                "col:astrolabio ^ + { } [ ]",
                "'; DROP TABLE documentos; --"
            )
            for (q in hostile) {
                val ctx = DocumentContextRetriever.retrieve(doc, q, db.documentoChunkDao())
                assertFalse("Consulta hostil '$q' deve retornar contexto válido", ctx.formattedContextBlock.isBlank())
            }
            assertNotNull(db.documentoDao().getDocumentoById("doc_fts"))
        } finally {
            db.close()
        }
    }

    // ───────────────────────── Estratégias de recuperação ─────────────────────────

    @Test
    fun documentContextRetriever_selectsFullTextForShortDocsFtsChunksForLongDocsAndIsHonestForLegacyDocs() = runBlocking {
        val db = newInMemoryDb()
        try {
            val dao = db.documentChunkDaoForTest()

            val shortText = "Testo breve su una casa grande."
            val shortDoc = insertDocument(db, "doc_short", "Breve.txt", shortText)
            val shortCtx = DocumentContextRetriever.retrieve(shortDoc, "casa", dao)
            assertTrue(shortCtx.isFullTextMode)
            assertTrue(shortCtx.formattedContextBlock.contains(shortText))

            val longDoc = insertDocument(db, "doc_long", "Longo.txt", longText())
            assertTrue(longDoc.totalChunks >= 8)

            val specific = DocumentContextRetriever.retrieve(longDoc, "Cosa dice l'astrolabio?", dao)
            assertFalse(specific.isFullTextMode)
            assertTrue(specific.selectedChunks.any { it.texto.contains("astrolabio") })

            val ending = DocumentContextRetriever.retrieve(longDoc, "Qual è la conclusione?", dao)
            assertTrue(ending.selectedChunks.any { it.chunkIndex == longDoc.totalChunks - 1 })

            val local = DocumentContextRetriever.retrieve(longDoc, "Cosa dice l'astrolabio?", dao, isLocalModel = true)
            assertFalse(local.isFullTextMode)
            assertTrue(local.selectedChunks.size <= 2)
            assertTrue(local.formattedContextBlock.length <= 2_400)

            val legacy = Documento(id = "doc_legacy", nome = "Antigo.pdf", totalPalavras = 500, tipoOrigem = "LEGACY", idiomaDetectado = "it-IT")
            val legacyCtx = DocumentContextRetriever.retrieve(legacy, "qualsiasi cosa", dao)
            assertTrue(legacyCtx.isLegacyWithoutText)
            assertTrue(legacyCtx.selectedChunks.isEmpty())
            assertTrue(legacyCtx.formattedContextBlock.contains("AVVISO"))
        } finally {
            db.close()
        }
    }

    private fun LexiCageDatabase.documentChunkDaoForTest() = this.documentoChunkDao()

    // ───────────────────────── Sessões isoladas ─────────────────────────

    @Test
    fun isolatedDocumentSessions_injectOnlyActiveDocumentContextAndRecordRealWordCount() = runBlocking {
        resetDbSingleton()
        val db = LexiCageDatabase.getInstance(context)
        val vocab = VocabularyRepository(context)

        val textA = """
            L'astrolabio è uno strumento antico che misura l'altezza delle stelle sopra l'orizzonte.
            Gli astronomi osservavano le costellazioni durante le notti limpide e annotavano ogni movimento dei pianeti.
            Il telescopio permise di scoprire nuove galassie lontane e di studiare la luce delle stelle.
        """.trimIndent()
        val textB = """
            La carbonara è un piatto tradizionale romano preparato con uova, guanciale e pecorino.
            I cuochi preparano la pasta con pazienza e mescolano il condimento fuori dal fuoco.
            Il ristorante serve ogni giorno porzioni abbondanti di spaghetti, formaggio e pepe nero.
        """.trimIndent()

        val docAId = vocab.processAndSaveTextSuspend("Astronomia.txt", textA, "it")
        val docBId = vocab.processAndSaveTextSuspend("Cucina.txt", textB, "it")
        assertNotNull("Documento A deve ser ingerido", docAId)
        assertNotNull("Documento B deve ser ingerido", docBId)

        val captured = CopyOnWriteArrayList<String>()
        val tutorJson = JSONObject()
            .put("reply", "Certo! Parliamone con calma.")
            .put("reply_translation", "Claro! Vamos conversar com calma.")
            .put("needs_correction", false)
            .put("corrected_text", "")
            .put("new_words", JSONArray())
            .put("verdicts", JSONArray())
            .put("grammar_tip", JSONObject.NULL)
            .put("suggested_vocabulary", JSONArray())
            .put("summary", "Conversa curta")
            .toString()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            captured.add(exchange.requestBody.readBytes().toString(Charsets.UTF_8))
            val resp = JSONObject().put(
                "choices",
                JSONArray().put(JSONObject().put("message", JSONObject().put("content", tutorJson)))
            ).toString().toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, resp.size.toLong())
            exchange.responseBody.use { it.write(resp) }
        }
        server.start()
        try {
            val cfg = LLMConfig(
                provider = LLMProvider.CUSTOM_API,
                customBaseUrl = "http://127.0.0.1:${server.address.port}/v1",
                customApiKey = "test-key",
                customPrimaryModel = "mock-model",
                customFallbackModels = emptyList(),
                twoPhaseStreamingEnabled = false,
                ollamaEnabled = false
            )
            val repo = ChatRepository(context, db, LLMManager(context), vocab)
            delay(600)
            repo.ensureDefaultConversaExists()

            // Sessão do Documento A
            val sessionA = repo.openOrCreateDocumentSession(docAId!!)
            repo.setActiveConversaId(sessionA)
            repo.enviarMensagemEstudante("Parlami dell'astrolabio", cfg, null, {})
            val payloadA = captured.last()
            assertTrue(payloadA.contains("astrolabio"))
            assertTrue(payloadA.contains("documento_contexto"))
            assertFalse("Documento B não pode vazar para a sessão A", payloadA.contains("carbonara"))

            val convA = db.conversaDao().getConversaById(sessionA)!!
            assertEquals("DOCUMENT_STUDY", convA.mode)
            assertEquals(docAId, convA.primaryDocumentId)

            val msgsA = db.mensagemDao().getMensagensForConversa(sessionA)
            assertEquals(2, msgsA.size)
            assertTrue("wordCount real (não sentinela)", msgsA.all { it.wordCount > 0 })
            assertEquals(2, msgsA.first { it.autor == "USER" }.wordCount)

            // Reabrir a sessão reaproveita a mesma conversa
            assertEquals(sessionA, repo.openOrCreateDocumentSession(docAId))

            // Sessão do Documento B
            val sessionB = repo.openOrCreateDocumentSession(docBId!!)
            repo.setActiveConversaId(sessionB)
            repo.enviarMensagemEstudante("Parlami della ricetta", cfg, null, {})
            val payloadB = captured.last()
            assertTrue(payloadB.contains("carbonara"))
            assertFalse("Documento A não pode vazar para a sessão B", payloadB.contains("astrolabio"))

            // Conversa livre não recebe nenhum documento
            val free = repo.criarNovaConversa("Livre")
            repo.setActiveConversaId(free)
            repo.enviarMensagemEstudante("Ciao, come stai oggi?", cfg, null, {})
            val payloadFree = captured.last()
            assertFalse(payloadFree.contains("documento_contexto"))
            assertFalse(payloadFree.contains("astrolabio"))
            assertFalse(payloadFree.contains("carbonara"))
            assertEquals("FREE_CHAT", db.conversaDao().getConversaById(free)!!.mode)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun rf208_migration16to17_preservesWordCardCache_andAddsPtBrPronunciationColumnsIdempotently() {
        // Nome curto: no Windows o caminho do .db não pode passar de 260 caracteres (MAX_PATH).
        val dbName = "m1617_${UUID.randomUUID().toString().take(8)}.db"
        createdDbNames += dbName
        val v16SchemaFile = listOf(
            java.io.File("schemas/com.example.data.local.LexiCageDatabase/16.json"),
            java.io.File("app/schemas/com.example.data.local.LexiCageDatabase/16.json")
        ).first { it.exists() }
        val dbJson = JSONObject(v16SchemaFile.readText()).getJSONObject("database")
        val entities = dbJson.getJSONArray("entities")
        val setupQueries = dbJson.getJSONArray("setupQueries")

        val helper = object : SQLiteOpenHelper(context, dbName, null, 16) {
            override fun onCreate(db: SQLiteDatabase) {
                for (i in 0 until entities.length()) {
                    val entity = entities.getJSONObject(i)
                    val tableName = entity.getString("tableName")
                    val createSql = entity.getString("createSql").replace("\${TABLE_NAME}", tableName)
                    db.execSQL(createSql)
                    val indices = entity.optJSONArray("indices")
                    if (indices != null) {
                        for (j in 0 until indices.length()) {
                            val idxSql = indices.getJSONObject(j)
                                .getString("createSql")
                                .replace("\${TABLE_NAME}", tableName)
                            db.execSQL(idxSql)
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
                "INSERT INTO word_card_cache VALUES ('en-US|thought|pt-BR', NULL, 'thought', 'en-US', 'pt-BR', 'Past tense of think.', 'Pensamento / pensou.', 'pensamento', 'Ideia ou passado de think.', '/θɔːt/', 'I thought about it.', 'Eu pensei nisso.', 0, '', '', '', '[]', 'AI', 1000)"
            )
        }
        helper.close()

        val upgraded = Room.databaseBuilder(context, LexiCageDatabase::class.java, dbName)
            .addMigrations(LexiCageDatabase.MIGRATION_16_17, LexiCageDatabase.MIGRATION_17_18)
            .allowMainThreadQueries()
            .build()
        try {
            val entity = runBlocking { upgraded.wordCardCacheDao().getByKey("en-US|thought|pt-BR") }
            assertNotNull(entity)
            assertEquals("thought", entity!!.word)
            assertEquals("", entity.pronunciationPtBr)
            assertEquals("", entity.articulationTipPtBr)

            // Idempotência da migration
            LexiCageDatabase.MIGRATION_16_17.migrate(upgraded.openHelper.writableDatabase)
        } finally {
            upgraded.close()
        }
    }
}

