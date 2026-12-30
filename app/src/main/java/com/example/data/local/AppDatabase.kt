package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UsageEntryEntity::class,
        HabitCompletionEntity::class,
        AssessmentResultEntity::class,
        FeedbackMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun usageEntryDao(): UsageEntryDao
    abstract fun habitCompletionDao(): HabitCompletionDao
    abstract fun assessmentDao(): AssessmentDao
    abstract fun feedbackDao(): FeedbackDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "digital_balance.db"
                ).build().also { instance = it }
            }
    }
}
