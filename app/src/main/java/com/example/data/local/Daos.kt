package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UsageEntryDao {
    @Query("SELECT * FROM usage_entries ORDER BY date DESC, createdAt DESC")
    fun observeAll(): Flow<List<UsageEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: UsageEntryEntity)

    @Query("DELETE FROM usage_entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM usage_entries")
    suspend fun clearAll()
}

@Dao
interface HabitCompletionDao {
    @Query("SELECT * FROM habit_completions")
    fun observeAll(): Flow<List<HabitCompletionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(completion: HabitCompletionEntity)

    @Query("DELETE FROM habit_completions WHERE date = :date AND habitIndex = :habitIndex")
    suspend fun delete(date: String, habitIndex: Int)

    @Query("DELETE FROM habit_completions")
    suspend fun clearAll()
}

@Dao
interface AssessmentDao {
    @Query("SELECT * FROM assessment_results WHERE id = 1 LIMIT 1")
    fun observeLatest(): Flow<AssessmentResultEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(result: AssessmentResultEntity)

    @Query("DELETE FROM assessment_results")
    suspend fun clearAll()
}

@Dao
interface FeedbackDao {
    @Query("SELECT * FROM feedback_messages ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<FeedbackMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: FeedbackMessageEntity)

    @Query("DELETE FROM feedback_messages")
    suspend fun clearAll()
}
