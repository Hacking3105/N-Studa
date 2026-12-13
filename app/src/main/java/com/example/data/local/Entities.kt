package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "manuals")
data class ManualEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val subject: String,
    val sourceType: String,
    val rawContent: String,
    val summaryJson: String,
    val mindMapJson: String,
    val quizJson: String,
    val examJson: String,
    val youtubeJson: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "flashcards")
data class FlashcardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val manualId: Long,
    val front: String,
    val back: String,
    val repetitions: Int = 0,
    val intervalDays: Int = 1,
    val easeFactor: Float = 2.5f,
    val nextReviewAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subject: String,
    val room: String,
    val professor: String,
    val dayOfWeek: Int, // 1 = Seg .. 7 = Dom
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val lastClassTopics: String,
    val notifyBeforeMinutes: Int = 15,
    val notificationsEnabled: Boolean = true
)

@Entity(tableName = "deadlines")
data class DeadlineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val subject: String,
    val type: String,
    val dueTimestamp: Long,
    val difficulty: String,
    val completed: Boolean = false
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val manualId: Long?,
    val role: String, // "user" or "model"
    val text: String,
    val personaName: String,
    val modeName: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "quiz_mistakes")
data class QuizMistakeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val manualId: Long,
    val subject: String,
    val topicHint: String,
    val timestamp: Long = System.currentTimeMillis()
)
