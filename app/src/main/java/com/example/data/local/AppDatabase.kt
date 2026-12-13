package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ManualEntity::class,
        FlashcardEntity::class,
        ScheduleEntity::class,
        DeadlineEntity::class,
        ChatMessageEntity::class,
        QuizMistakeEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun manualDao(): ManualDao
    abstract fun flashcardDao(): FlashcardDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun deadlineDao(): DeadlineDao
    abstract fun chatDao(): ChatDao
    abstract fun quizMistakeDao(): QuizMistakeDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "nostuda_offline_db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
