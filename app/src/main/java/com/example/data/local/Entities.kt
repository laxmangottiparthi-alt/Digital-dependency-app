package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "usage_entries")
data class UsageEntryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val minutes: Int,
    val purpose: String,
    val date: String,
    val createdAt: Long
)

@Entity(tableName = "habit_completions", primaryKeys = ["date", "habitIndex"])
data class HabitCompletionEntity(
    val date: String,
    val habitIndex: Int
)

@Entity(tableName = "assessment_results")
data class AssessmentResultEntity(
    @PrimaryKey val id: Int = 1,
    val score: Int,
    val date: String
)

@Entity(tableName = "feedback_messages")
data class FeedbackMessageEntity(
    @PrimaryKey val id: String,
    val name: String,
    val email: String,
    val message: String,
    val date: String,
    val createdAt: Long
)
