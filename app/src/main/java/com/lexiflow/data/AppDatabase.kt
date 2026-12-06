package com.lexiflow.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

/**
 * DATA SAFETY RULES for future versions:
 *  1. Bump `version` and add a Migration to [Migrations.ALL] for EVERY schema change.
 *  2. NEVER call fallbackToDestructiveMigration(): it would wipe the user's learning data.
 *  3. Commit the JSON files in app/schemas so migrations can be verified.
 */
@Database(
    entities = [Lesson::class, Item::class, ReviewState::class, ReviewLog::class, QuizResult::class],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun lessonDao(): LessonDao
    abstract fun itemDao(): ItemDao
    abstract fun reviewDao(): ReviewDao
    abstract fun quizDao(): QuizDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "lexiflow.db")
                .addMigrations(*Migrations.ALL)
                .build().also { instance = it }
        }
    }
}

object Migrations {
    val ALL: Array<Migration> = emptyArray() // version 1 is the first release
}
