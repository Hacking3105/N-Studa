package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Estudante",
    val xp: Long = 120L,
    val streakDays: Long = 1L,
    val completedPomodoros: Long = 0L,
    val completedQuizzes: Long = 0L,
    val reviewedFlashcards: Long = 0L,
    val totalStudyMinutes: Long = 0L,
    val darkMode: Boolean = true,
    val offlineEconomyMode: Boolean = true,
    val customTutorNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudManual(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val title: String = "",
    val subject: String = "Geral",
    val sourceType: String = "Apontamento",
    val rawContent: String = "",
    val summaryJson: String = "",
    val mindMapJson: String = "",
    val quizJson: String = "",
    val examJson: String = "",
    val youtubeJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudFlashcard(
    @DocumentId val id: String = "",
    val userId: String = "",
    val manualDocId: String = "",
    val front: String = "",
    val back: String = "",
    val repetitions: Long = 0L,
    val intervalDays: Long = 1L,
    val easeFactor: Double = 2.5,
    val nextReviewAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSchedule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val room: String = "",
    val professor: String = "",
    val dayOfWeek: Long = 1L,
    val startHour: Long = 9L,
    val startMinute: Long = 0L,
    val endHour: Long = 11L,
    val endMinute: Long = 0L,
    val lastClassTopics: String = "",
    val notifyBeforeMinutes: Long = 15L,
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudDeadline(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "",
    val type: String = "Prova",
    val dueTimestampMillis: Long = 0L,
    val difficulty: String = "Média",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudUpgradeNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appVersion: String = "1.0.0",
    val promptText: String = "",
    val status: String = "saved",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudReleaseInfo(
    @DocumentId val id: String = "",
    val latestVersionCode: Long = 0L,
    val latestVersionName: String = "",
    val releaseNotes: String = "",
    val downloadUrl: String = "",
    val channel: String = "Firebase App Distribution • Teste Interno",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

