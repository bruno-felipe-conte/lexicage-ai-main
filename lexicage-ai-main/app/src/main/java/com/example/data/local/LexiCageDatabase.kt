package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Documento::class,
        DocumentoChunk::class,
        DocumentoChunkFts::class,
        Lema::class,
        LemaOcorrencia::class,
        Variacao::class,
        Flashcard::class,
        Tag::class,
        LemmaTagCrossRef::class,
        DailyRetentionSnapshot::class,
        VocabolarioItemEntity::class,
        VocabolarioFtsEntity::class,
        Conversa::class,
        ConversaDocumento::class,
        MensagemEntity::class,
        MensagemFts::class,
        UsoPalavra::class,
        ErroGramatica::class,
        WordCardCacheEntity::class,
        VocabTetrisWordProgressEntity::class,
        VocabTetrisBoardEntity::class,
        FlashcardReviewLog::class
    ],
    version = 18,
    exportSchema = true
)
abstract class LexiCageDatabase : RoomDatabase() {
    abstract fun documentoDao(): DocumentoDao
    abstract fun documentoChunkDao(): DocumentoChunkDao
    abstract fun lemaDao(): LemaDao
    abstract fun lemaOcorrenciaDao(): LemaOcorrenciaDao
    abstract fun variacaoDao(): VariacaoDao
    abstract fun flashcardDao(): FlashcardDao
    abstract fun tagDao(): TagDao
    abstract fun dailyProgressDao(): DailyProgressDao
    abstract fun vocabolarioDao(): VocabolarioDao
    abstract fun conversaDao(): ConversaDao
    abstract fun mensagemDao(): MensagemDao
    abstract fun usoPalavraDao(): UsoPalavraDao
    abstract fun erroGramaticaDao(): ErroGramaticaDao
    abstract fun wordCardCacheDao(): WordCardCacheDao
    abstract fun vocabTetrisDao(): VocabTetrisDao
    abstract fun flashcardReviewLogDao(): FlashcardReviewLogDao

    companion object {
        @Volatile
        private var INSTANCE: LexiCageDatabase? = null

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `conversas` (
                        `id` TEXT NOT NULL,
                        `titulo` TEXT NOT NULL,
                        `resumo` TEXT NOT NULL,
                        `criadaEm` INTEGER NOT NULL,
                        `atualizadaEm` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `conversa_documentos` (
                        `conversaId` TEXT NOT NULL,
                        `documentoId` TEXT NOT NULL,
                        PRIMARY KEY(`conversaId`, `documentoId`),
                        FOREIGN KEY(`conversaId`) REFERENCES `conversas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`documentoId`) REFERENCES `documentos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversa_documentos_conversaId` ON `conversa_documentos` (`conversaId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversa_documentos_documentoId` ON `conversa_documentos` (`documentoId`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `mensagens` (
                        `id` TEXT NOT NULL,
                        `conversaId` TEXT NOT NULL,
                        `autor` TEXT NOT NULL,
                        `texto` TEXT NOT NULL,
                        `bonusWordsJson` TEXT NOT NULL,
                        `criadaEm` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`conversaId`) REFERENCES `conversas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_mensagens_conversaId` ON `mensagens` (`conversaId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_mensagens_criadaEm` ON `mensagens` (`criadaEm`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `usos_palavra` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `lemma` TEXT NOT NULL,
                        `mensagemId` TEXT NOT NULL,
                        `conversaId` TEXT,
                        `diaEpoch` INTEGER NOT NULL,
                        `veredito` TEXT NOT NULL,
                        FOREIGN KEY(`conversaId`) REFERENCES `conversas`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_usos_palavra_lemma_mensagemId` ON `usos_palavra` (`lemma`, `mensagemId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_usos_palavra_lemma` ON `usos_palavra` (`lemma`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_usos_palavra_diaEpoch` ON `usos_palavra` (`diaEpoch`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_usos_palavra_conversaId` ON `usos_palavra` (`conversaId`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `erros_gramatica` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `conversaId` TEXT NOT NULL,
                        `mensagemId` TEXT NOT NULL,
                        `regra` TEXT NOT NULL,
                        `trecho` TEXT NOT NULL,
                        `correcao` TEXT NOT NULL,
                        `explicacao` TEXT NOT NULL,
                        `criadaEm` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`conversaId`) REFERENCES `conversas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_erros_gramatica_conversaId` ON `erros_gramatica` (`conversaId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_erros_gramatica_regra` ON `erros_gramatica` (`regra`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `dueAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `intervalDays` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `repetitions` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `clarityTier` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `cefrRoom` TEXT NOT NULL DEFAULT 'A1'")

                db.execSQL("ALTER TABLE `mensagens` ADD COLUMN `correctedText` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `mensagens` ADD COLUMN `needsCorrection` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `mensagens` ADD COLUMN `replyTranslation` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `mensagens` ADD COLUMN `mainTipText` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `mensagens` ADD COLUMN `suggestedVocabJson` TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `language` TEXT NOT NULL DEFAULT 'it'")
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `stability` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `difficulty` REAL NOT NULL DEFAULT 5.0")
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `lastReviewAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `lapses` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `isFavorite` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `isDifficult` INTEGER NOT NULL DEFAULT 0")

                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lemas_dueAt` ON `lemas` (`dueAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lemas_cefrRoom` ON `lemas` (`cefrRoom`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lemas_language_lema` ON `lemas` (`language`, `lema`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lema_ocorrencias` (
                        `documentoId` TEXT NOT NULL,
                        `lemaId` TEXT NOT NULL,
                        `contagem` INTEGER NOT NULL,
                        `textShare` REAL NOT NULL,
                        `fraseExemplo` TEXT NOT NULL,
                        PRIMARY KEY(`documentoId`, `lemaId`),
                        FOREIGN KEY(`documentoId`) REFERENCES `documentos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`lemaId`) REFERENCES `lemas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lema_ocorrencias_documentoId` ON `lema_ocorrencias` (`documentoId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lema_ocorrencias_lemaId` ON `lema_ocorrencias` (`lemaId`)")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `documentos` ADD COLUMN `tipoOrigem` TEXT NOT NULL DEFAULT 'LEGACY'")
                db.execSQL("ALTER TABLE `documentos` ADD COLUMN `textoOriginal` TEXT")
                db.execSQL("ALTER TABLE `documentos` ADD COLUMN `idiomaDetectado` TEXT NOT NULL DEFAULT 'it'")
                db.execSQL("ALTER TABLE `documentos` ADD COLUMN `idiomaConfianca` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `documentos` ADD COLUMN `resumoEstrutural` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `documentos` ADD COLUMN `contentHash` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `documentos` ADD COLUMN `totalChunks` INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `documento_chunks` (
                        `rowid` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `documentoId` TEXT NOT NULL,
                        `chunkIndex` INTEGER NOT NULL,
                        `heading` TEXT NOT NULL,
                        `texto` TEXT NOT NULL,
                        `charStart` INTEGER NOT NULL,
                        `charEnd` INTEGER NOT NULL,
                        `tokenEstimate` INTEGER NOT NULL,
                        FOREIGN KEY(`documentoId`) REFERENCES `documentos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_documento_chunks_documentoId_chunkIndex` ON `documento_chunks` (`documentoId`, `chunkIndex`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_documento_chunks_documentoId` ON `documento_chunks` (`documentoId`)"
                )
                db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS `documento_chunks_fts` USING FTS4(`documentoId` TEXT NOT NULL, `heading` TEXT NOT NULL, `texto` TEXT NOT NULL, content=`documento_chunks`)"
                )

                db.execSQL("ALTER TABLE `conversas` ADD COLUMN `primaryDocumentId` TEXT")
                db.execSQL("ALTER TABLE `conversas` ADD COLUMN `targetLanguage` TEXT NOT NULL DEFAULT 'it'")
                db.execSQL("ALTER TABLE `conversas` ADD COLUMN `targetLanguageConfidence` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `conversas` ADD COLUMN `mode` TEXT NOT NULL DEFAULT 'FREE_CHAT'")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversas_primaryDocumentId` ON `conversas` (`primaryDocumentId`)")
                db.execSQL(
                    """
                    UPDATE `conversas`
                    SET `primaryDocumentId` = (
                        SELECT `documentoId` FROM `conversa_documentos`
                        WHERE `conversa_documentos`.`conversaId` = `conversas`.`id`
                        ORDER BY `documentoId` DESC LIMIT 1
                    ),
                    `mode` = 'DOCUMENT_STUDY'
                    WHERE EXISTS (
                        SELECT 1 FROM `conversa_documentos`
                        WHERE `conversa_documentos`.`conversaId` = `conversas`.`id`
                    )
                    """.trimIndent()
                )

                db.execSQL("ALTER TABLE `mensagens` ADD COLUMN `wordCount` INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE `mensagens` ADD COLUMN `analysisStatus` TEXT NOT NULL DEFAULT 'DONE'")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `conversas` ADD COLUMN `isPinned` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `conversas` ADD COLUMN `titleSource` TEXT NOT NULL DEFAULT 'DEFAULT'")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_conversas_isPinned_atualizadaEm` ON `conversas` (`isPinned`, `atualizadaEm`)"
                )
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `word_card_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `lemmaId` TEXT,
                        `word` TEXT NOT NULL,
                        `languageCode` TEXT NOT NULL,
                        `nativeLanguageCode` TEXT NOT NULL,
                        `conceptStudied` TEXT NOT NULL,
                        `conceptNative` TEXT NOT NULL,
                        `translation` TEXT NOT NULL,
                        `meaning` TEXT NOT NULL,
                        `pronunciation` TEXT NOT NULL,
                        `exampleSentence` TEXT NOT NULL,
                        `exampleTranslation` TEXT NOT NULL,
                        `isVerb` INTEGER NOT NULL,
                        `verbInfinitive` TEXT NOT NULL,
                        `conjugationGroup` TEXT NOT NULL,
                        `currentFormLabel` TEXT NOT NULL,
                        `conjugationTableJson` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_word_card_cache_languageCode` ON `word_card_cache` (`languageCode`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_word_card_cache_lemmaId` ON `word_card_cache` (`lemmaId`)"
                )
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `practiceUses` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `lemas` ADD COLUMN `lastPracticedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vocab_tetris_word_progress` (
                        `wordKey` TEXT NOT NULL,
                        `languageCode` TEXT NOT NULL,
                        `word` TEXT NOT NULL,
                        `uses` INTEGER NOT NULL,
                        `lastPracticedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`wordKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_vocab_tetris_word_progress_languageCode` ON `vocab_tetris_word_progress` (`languageCode`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vocab_tetris_boards` (
                        `languageCode` TEXT NOT NULL,
                        `levelNumber` INTEGER NOT NULL,
                        `cols` INTEGER NOT NULL,
                        `rows` INTEGER NOT NULL,
                        `boardJson` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`languageCode`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val isoToBcp47 = listOf(
                    "it" to "it-IT",
                    "en" to "en-US",
                    "es" to "es-ES",
                    "fr" to "fr-FR",
                    "de" to "de-DE",
                    "ja" to "ja-JP",
                    "pt" to "pt-PT",
                    "ru" to "ru-RU",
                    "zh" to "zh-CN",
                    "nb" to "nb-NO",
                    "no" to "nb-NO",
                    "th" to "th-TH"
                )
                val caseSql = isoToBcp47.joinToString("\n") { (iso, bcp47) ->
                    "                            WHEN '$iso' THEN '$bcp47'"
                }
                val inClause = isoToBcp47.joinToString(", ") { (iso, _) -> "'$iso'" }

                fun normalizeColumnSql(table: String, column: String) {
                    db.execSQL(
                        """
                        UPDATE `$table`
                        SET `$column` = CASE LOWER(TRIM(`$column`))
$caseSql
                            ELSE `$column`
                        END
                        WHERE LOWER(TRIM(`$column`)) IN ($inClause)
                        """.trimIndent()
                    )
                }

                normalizeColumnSql("lemas", "language")
                normalizeColumnSql("documentos", "idiomaDetectado")
                normalizeColumnSql("conversas", "targetLanguage")
                normalizeColumnSql("daily_retention_snapshots", "languageCode")

                // 5. word_card_cache: normalizar languageCode (estudo) e nativeLanguageCode ('pt' -> 'pt-BR') + cacheKey sem colisão de PK
                normalizeColumnSql("word_card_cache", "languageCode")
                db.execSQL(
                    """
                    UPDATE `word_card_cache`
                    SET `nativeLanguageCode` = 'pt-BR'
                    WHERE LOWER(TRIM(`nativeLanguageCode`)) IN ('pt', 'pt-br', 'pt_br')
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TEMP TABLE `_tmp_word_card_cache` AS
                    SELECT
                        (`languageCode` || '|' || LOWER(TRIM(`word`)) || '|' || `nativeLanguageCode`) AS `newKey`,
                        `lemmaId`, `word`, `languageCode`, `nativeLanguageCode`,
                        `conceptStudied`, `conceptNative`, `translation`, `meaning`, `pronunciation`,
                        `exampleSentence`, `exampleTranslation`, `isVerb`, `verbInfinitive`,
                        `conjugationGroup`, `currentFormLabel`, `conjugationTableJson`, `source`, `updatedAt`
                    FROM `word_card_cache`
                    ORDER BY `updatedAt` ASC
                    """.trimIndent()
                )
                db.execSQL("DELETE FROM `word_card_cache`")
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO `word_card_cache` (
                        `cacheKey`, `lemmaId`, `word`, `languageCode`, `nativeLanguageCode`,
                        `conceptStudied`, `conceptNative`, `translation`, `meaning`, `pronunciation`,
                        `exampleSentence`, `exampleTranslation`, `isVerb`, `verbInfinitive`,
                        `conjugationGroup`, `currentFormLabel`, `conjugationTableJson`, `source`, `updatedAt`
                    )
                    SELECT
                        `newKey`, `lemmaId`, `word`, `languageCode`, `nativeLanguageCode`,
                        `conceptStudied`, `conceptNative`, `translation`, `meaning`, `pronunciation`,
                        `exampleSentence`, `exampleTranslation`, `isVerb`, `verbInfinitive`,
                        `conjugationGroup`, `currentFormLabel`, `conjugationTableJson`, `source`, `updatedAt`
                    FROM `_tmp_word_card_cache`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `_tmp_word_card_cache`")

                // 6. vocab_tetris_boards: PK = languageCode (preserva a versão com maior updatedAt se houver ambos ISO-2 e BCP-47)
                db.execSQL(
                    """
                    CREATE TEMP TABLE `_tmp_vocab_tetris_boards` AS
                    SELECT
                        CASE LOWER(TRIM(`languageCode`))
$caseSql
                            ELSE `languageCode`
                        END AS `normLang`,
                        `levelNumber`, `cols`, `rows`, `boardJson`, `updatedAt`
                    FROM `vocab_tetris_boards`
                    ORDER BY `updatedAt` ASC
                    """.trimIndent()
                )
                db.execSQL("DELETE FROM `vocab_tetris_boards`")
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO `vocab_tetris_boards` (
                        `languageCode`, `levelNumber`, `cols`, `rows`, `boardJson`, `updatedAt`
                    )
                    SELECT `normLang`, `levelNumber`, `cols`, `rows`, `boardJson`, `updatedAt`
                    FROM `_tmp_vocab_tetris_boards`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `_tmp_vocab_tetris_boards`")

                // 7. vocab_tetris_word_progress: PK = wordKey ('lang|word'), mescla MAX(uses) e MAX(lastPracticedAt)
                normalizeColumnSql("vocab_tetris_word_progress", "languageCode")
                db.execSQL(
                    """
                    CREATE TEMP TABLE `_tmp_vocab_tetris_progress` AS
                    SELECT
                        (`languageCode` || '|' || LOWER(TRIM(`word`))) AS `normKey`,
                        `languageCode`,
                        MIN(`word`) AS `word`,
                        MAX(`uses`) AS `uses`,
                        MAX(`lastPracticedAt`) AS `lastPracticedAt`
                    FROM `vocab_tetris_word_progress`
                    GROUP BY `languageCode`, LOWER(TRIM(`word`))
                    """.trimIndent()
                )
                db.execSQL("DELETE FROM `vocab_tetris_word_progress`")
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO `vocab_tetris_word_progress` (
                        `wordKey`, `languageCode`, `word`, `uses`, `lastPracticedAt`
                    )
                    SELECT `normKey`, `languageCode`, `word`, `uses`, `lastPracticedAt`
                    FROM `_tmp_vocab_tetris_progress`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `_tmp_vocab_tetris_progress`")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val existingCols = mutableSetOf<String>()
                db.query("PRAGMA table_info(`lemas`)").use { cursor ->
                    val nameIdx = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIdx >= 0) existingCols.add(cursor.getString(nameIdx))
                    }
                }
                if ("isSuspended" !in existingCols) {
                    db.execSQL("ALTER TABLE `lemas` ADD COLUMN `isSuspended` INTEGER NOT NULL DEFAULT 0")
                }
                if ("buriedUntilEpochDay" !in existingCols) {
                    db.execSQL("ALTER TABLE `lemas` ADD COLUMN `buriedUntilEpochDay` INTEGER NOT NULL DEFAULT 0")
                }
                if ("isIgnored" !in existingCols) {
                    db.execSQL("ALTER TABLE `lemas` ADD COLUMN `isIgnored` INTEGER NOT NULL DEFAULT 0")
                }
                if ("mnemonicText" !in existingCols) {
                    db.execSQL("ALTER TABLE `lemas` ADD COLUMN `mnemonicText` TEXT NOT NULL DEFAULT ''")
                }
                if ("sourceOrigin" !in existingCols) {
                    db.execSQL("ALTER TABLE `lemas` ADD COLUMN `sourceOrigin` TEXT NOT NULL DEFAULT 'DOCUMENT'")
                }

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `flashcard_review_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `lemmaId` TEXT NOT NULL,
                        `lemmaText` TEXT NOT NULL,
                        `language` TEXT NOT NULL,
                        `rating` INTEGER NOT NULL,
                        `studyMode` TEXT NOT NULL,
                        `reviewedAt` INTEGER NOT NULL,
                        `epochDay` INTEGER NOT NULL,
                        `wasNew` INTEGER NOT NULL,
                        `prevStability` REAL NOT NULL,
                        `prevDifficulty` REAL NOT NULL,
                        `prevDueAt` INTEGER NOT NULL,
                        `prevIntervalDays` INTEGER NOT NULL,
                        `prevRepetitions` INTEGER NOT NULL,
                        `prevLapses` INTEGER NOT NULL,
                        `prevRetentionState` INTEGER NOT NULL,
                        `prevClarityTier` INTEGER NOT NULL,
                        `prevLastReviewAt` INTEGER NOT NULL,
                        `newStability` REAL NOT NULL,
                        `newDueAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_flashcard_review_logs_lemmaId` ON `flashcard_review_logs` (`lemmaId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_flashcard_review_logs_language` ON `flashcard_review_logs` (`language`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_flashcard_review_logs_epochDay` ON `flashcard_review_logs` (`epochDay`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_flashcard_review_logs_reviewedAt` ON `flashcard_review_logs` (`reviewedAt`)")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val existingCols = mutableSetOf<String>()
                db.query("PRAGMA table_info(`mensagens`)").use { cursor ->
                    val nameIdx = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIdx >= 0) existingCols.add(cursor.getString(nameIdx))
                    }
                }
                if ("isFavorite" !in existingCols) {
                    db.execSQL("ALTER TABLE `mensagens` ADD COLUMN `isFavorite` INTEGER NOT NULL DEFAULT 0")
                }
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `mensagens_fts` USING FTS4(`texto` TEXT NOT NULL, content=`mensagens`)")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_mensagens_fts_BEFORE_UPDATE BEFORE UPDATE ON `mensagens` BEGIN DELETE FROM `mensagens_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_mensagens_fts_BEFORE_DELETE BEFORE DELETE ON `mensagens` BEGIN DELETE FROM `mensagens_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_mensagens_fts_AFTER_UPDATE AFTER UPDATE ON `mensagens` BEGIN INSERT INTO `mensagens_fts`(`docid`, `texto`) VALUES (NEW.`rowid`, NEW.`texto`); END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_mensagens_fts_AFTER_INSERT AFTER INSERT ON `mensagens` BEGIN INSERT INTO `mensagens_fts`(`docid`, `texto`) VALUES (NEW.`rowid`, NEW.`texto`); END")
                db.execSQL("INSERT INTO `mensagens_fts`(`mensagens_fts`) VALUES('rebuild')")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val aliasesToBcp47 = listOf(
                    "it" to "it-IT", "it-it" to "it-IT", "it_it" to "it-IT",
                    "en" to "en-US", "en-us" to "en-US", "en_us" to "en-US",
                    "es" to "es-ES", "es-es" to "es-ES", "es_es" to "es-ES",
                    "fr" to "fr-FR", "fr-fr" to "fr-FR", "fr_fr" to "fr-FR",
                    "de" to "de-DE", "de-de" to "de-DE", "de_de" to "de-DE",
                    "ja" to "ja-JP", "ja-jp" to "ja-JP", "ja_jp" to "ja-JP",
                    "pt" to "pt-PT", "pt-pt" to "pt-PT", "pt_pt" to "pt-PT",
                    "ru" to "ru-RU", "ru-ru" to "ru-RU", "ru_ru" to "ru-RU",
                    "zh" to "zh-CN", "zh-cn" to "zh-CN", "zh_cn" to "zh-CN",
                    "nb" to "nb-NO", "nb-no" to "nb-NO", "nb_no" to "nb-NO", "no" to "nb-NO",
                    "th" to "th-TH", "th-th" to "th-TH", "th_th" to "th-TH"
                )
                val caseSql = aliasesToBcp47.joinToString("\n") { (alias, bcp47) ->
                    "                            WHEN '$alias' THEN '$bcp47'"
                }
                val inClause = aliasesToBcp47.joinToString(", ") { (alias, _) -> "'$alias'" }

                fun normalizeColumnSql(table: String, column: String) {
                    db.execSQL(
                        """
                        UPDATE `$table`
                        SET `$column` = CASE LOWER(TRIM(`$column`))
$caseSql
                            ELSE `$column`
                        END
                        WHERE LOWER(TRIM(`$column`)) IN ($inClause)
                        """.trimIndent()
                    )
                }

                normalizeColumnSql("lemas", "language")
                normalizeColumnSql("documentos", "idiomaDetectado")
                normalizeColumnSql("conversas", "targetLanguage")
                normalizeColumnSql("daily_retention_snapshots", "languageCode")
                normalizeColumnSql("word_card_cache", "languageCode")
                normalizeColumnSql("vocab_tetris_word_progress", "languageCode")
                normalizeColumnSql("flashcard_review_logs", "language")

                db.execSQL(
                    """
                    UPDATE `word_card_cache`
                    SET `nativeLanguageCode` = 'pt-BR'
                    WHERE LOWER(TRIM(`nativeLanguageCode`)) IN ('pt', 'pt-br', 'pt_br')
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TEMP TABLE `_tmp_vocab_tetris_boards_16` AS
                    SELECT
                        CASE LOWER(TRIM(`languageCode`))
$caseSql
                            ELSE `languageCode`
                        END AS `normLang`,
                        `levelNumber`, `cols`, `rows`, `boardJson`, `updatedAt`
                    FROM `vocab_tetris_boards`
                    ORDER BY `updatedAt` ASC
                    """.trimIndent()
                )
                db.execSQL("DELETE FROM `vocab_tetris_boards`")
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO `vocab_tetris_boards` (
                        `languageCode`, `levelNumber`, `cols`, `rows`, `boardJson`, `updatedAt`
                    )
                    SELECT `normLang`, `levelNumber`, `cols`, `rows`, `boardJson`, `updatedAt`
                    FROM `_tmp_vocab_tetris_boards_16`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `_tmp_vocab_tetris_boards_16`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_conversas_targetLanguage` ON `conversas` (`targetLanguage`)")
            }
        }

        /**
         * Migration aditiva v16 -> v17 (E60 / RF-208, ADR 0051):
         * Adiciona `pronunciationPtBr` e `articulationTipPtBr` ao cache permanente de cards.
         */
        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val existingCols = mutableSetOf<String>()
                db.query("PRAGMA table_info(`word_card_cache`)").use { cursor ->
                    val nameIdx = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIdx >= 0) existingCols.add(cursor.getString(nameIdx))
                    }
                }
                if ("pronunciationPtBr" !in existingCols) {
                    db.execSQL(
                        "ALTER TABLE `word_card_cache` ADD COLUMN `pronunciationPtBr` TEXT NOT NULL DEFAULT ''"
                    )
                }
                if ("articulationTipPtBr" !in existingCols) {
                    db.execSQL(
                        "ALTER TABLE `word_card_cache` ADD COLUMN `articulationTipPtBr` TEXT NOT NULL DEFAULT ''"
                    )
                }
            }
        }

        /**
         * Migration aditiva v17 -> v18 (Fase 6 / Reportar resposta):
         * Adiciona `reportReason` e `reportedAt` em `mensagens`.
         */
        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val existingCols = mutableSetOf<String>()
                db.query("PRAGMA table_info(`mensagens`)").use { cursor ->
                    val nameIdx = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIdx >= 0) existingCols.add(cursor.getString(nameIdx))
                    }
                }
                if ("reportReason" !in existingCols) {
                    db.execSQL("ALTER TABLE `mensagens` ADD COLUMN `reportReason` TEXT NOT NULL DEFAULT ''")
                }
                if ("reportedAt" !in existingCols) {
                    db.execSQL("ALTER TABLE `mensagens` ADD COLUMN `reportedAt` INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        fun getInstance(context: Context): LexiCageDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LexiCageDatabase::class.java,
                    "lexicage_room.db"
                )
                    .addMigrations(
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17,
                        MIGRATION_17_18
                    )
                    .fallbackToDestructiveMigrationFrom(1, 2, 3, 4)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
