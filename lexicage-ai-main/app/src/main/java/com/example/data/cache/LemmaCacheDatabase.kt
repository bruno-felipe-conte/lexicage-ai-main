package com.example.data.cache

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CachedLemmaExtraction::class, StoriaEntity::class],
    version = 2,
    exportSchema = false
)
abstract class LemmaCacheDatabase : RoomDatabase() {
    abstract fun cachedLemmaDao(): CachedLemmaDao
    abstract fun storiaDao(): StoriaDao

    companion object {
        @Volatile
        private var INSTANCE: LemmaCacheDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bilingual_stories` (
                        `id` TEXT NOT NULL,
                        `titulo` TEXT NOT NULL,
                        `tituloPt` TEXT NOT NULL,
                        `autore` TEXT NOT NULL,
                        `epoca` TEXT NOT NULL,
                        `livello` TEXT NOT NULL,
                        `icone` TEXT NOT NULL,
                        `isCustomUpload` INTEGER NOT NULL,
                        `xpRecompensa` INTEGER NOT NULL,
                        `paragrafosJson` TEXT NOT NULL,
                        `completed` INTEGER NOT NULL,
                        `exploredParagraphIndicesCsv` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): LemmaCacheDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LemmaCacheDatabase::class.java,
                    "lexicage_lemma_cache.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun resetForTesting(context: Context? = null) {
            synchronized(this) {
                try {
                    if (INSTANCE?.isOpen == true) {
                        INSTANCE?.close()
                    }
                } catch (_: Exception) {}
                INSTANCE = if (context != null) {
                    Room.inMemoryDatabaseBuilder(
                        context.applicationContext,
                        LemmaCacheDatabase::class.java
                    )
                        .allowMainThreadQueries()
                        .build()
                } else {
                    null
                }
            }
        }
    }
}
