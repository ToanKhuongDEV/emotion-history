package com.emotiondiary.data.db

import android.content.Context
import com.emotiondiary.BuildConfig
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.emotiondiary.data.dao.DiaryEntryDao
import com.emotiondiary.data.entity.DiaryEntry

/**
 * AppDatabase — Room database singleton.
 * Version 2 — added isPinned column to diary_entries.
 * Migration 1→2: ALTER TABLE adds isPinned INTEGER NOT NULL DEFAULT 0.
 */
@Database(
    entities = [DiaryEntry::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun diaryEntryDao(): DiaryEntryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /** Migration 1 → 2: add isPinned column (default false = 0). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE diary_entries ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "emotion_diary_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    // DEV ONLY: destroys DB if schema changes without migration.
                    // Remove this line before production release to protect user data.
                    .apply { if (BuildConfig.DEBUG) fallbackToDestructiveMigration(dropAllTables = true) }
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
