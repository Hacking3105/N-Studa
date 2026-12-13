package com.example.data.remote

import android.util.Log
import com.example.data.local.DeadlineEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.ManualEntity
import com.example.data.local.ScheduleEntity
import com.example.domain.UserPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Utilizador deve estar autenticado com Google.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeProfile(uid: String): Flow<CloudUserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeUpgradeNotes(uid: String): Flow<List<CloudUpgradeNote>> = flow {
        val path = "users/$uid/upgrade_requests"
        emitAll(
            userDoc(uid).collection("upgrade_requests").snapshots()
                .map { snap ->
                    snap.toObjects(CloudUpgradeNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertUserProfile(
        displayName: String,
        prefs: UserPreferences,
        customTutorNote: String? = null
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val existingSnap = ref.get().await()
            val safeName = displayName.trim().ifBlank { "Estudante" }.take(80)
            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "xp" to prefs.xp.toLong().coerceAtLeast(0L),
                    "streakDays" to prefs.streakDays.toLong().coerceAtLeast(0L),
                    "completedPomodoros" to prefs.completedPomodoros.toLong().coerceAtLeast(0L),
                    "completedQuizzes" to prefs.completedQuizzes.toLong().coerceAtLeast(0L),
                    "reviewedFlashcards" to prefs.reviewedFlashcards.toLong().coerceAtLeast(0L),
                    "totalStudyMinutes" to prefs.totalStudyMinutes.toLong().coerceAtLeast(0L),
                    "darkMode" to prefs.darkMode,
                    "offlineEconomyMode" to prefs.offlineEconomyMode,
                    "customTutorNote" to customTutorNote.orEmpty().take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "xp" to prefs.xp.toLong().coerceAtLeast(0L),
                    "streakDays" to prefs.streakDays.toLong().coerceAtLeast(0L),
                    "completedPomodoros" to prefs.completedPomodoros.toLong().coerceAtLeast(0L),
                    "completedQuizzes" to prefs.completedQuizzes.toLong().coerceAtLeast(0L),
                    "reviewedFlashcards" to prefs.reviewedFlashcards.toLong().coerceAtLeast(0L),
                    "totalStudyMinutes" to prefs.totalStudyMinutes.toLong().coerceAtLeast(0L),
                    "darkMode" to prefs.darkMode,
                    "offlineEconomyMode" to prefs.offlineEconomyMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (customTutorNote != null) {
                    updateMap["customTutorNote"] = customTutorNote.take(1000)
                }
                ref.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCustomTutorNote(
        note: String,
        fallbackDisplayName: String = "Estudante",
        fallbackPrefs: UserPreferences = UserPreferences()
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                return upsertUserProfile(fallbackDisplayName, fallbackPrefs, note)
            }
            ref.update(
                mapOf(
                    "customTutorNote" to note.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushManual(manual: ManualEntity): Result<String> {
        var path = "users/unauthenticated/manuals"
        return try {
            val uid = requireUserId()
            val docId = "manual_${manual.id}"
            val ref = userDoc(uid).collection("manuals").document(docId)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "localId" to manual.id,
                    "title" to manual.title.ifBlank { "Manual" }.take(200),
                    "subject" to manual.subject.ifBlank { "Geral" }.take(120),
                    "sourceType" to manual.sourceType.ifBlank { "Apontamento" }.take(40),
                    "rawContent" to manual.rawContent.take(35000),
                    "summaryJson" to manual.summaryJson.take(60000),
                    "mindMapJson" to manual.mindMapJson.take(60000),
                    "quizJson" to manual.quizJson.take(60000),
                    "examJson" to manual.examJson.take(60000),
                    "youtubeJson" to manual.youtubeJson.take(25000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                ref.update(
                    mapOf(
                        "localId" to manual.id,
                        "title" to manual.title.ifBlank { "Manual" }.take(200),
                        "subject" to manual.subject.ifBlank { "Geral" }.take(120),
                        "sourceType" to manual.sourceType.ifBlank { "Apontamento" }.take(40),
                        "rawContent" to manual.rawContent.take(35000),
                        "summaryJson" to manual.summaryJson.take(60000),
                        "mindMapJson" to manual.mindMapJson.take(60000),
                        "quizJson" to manual.quizJson.take(60000),
                        "examJson" to manual.examJson.take(60000),
                        "youtubeJson" to manual.youtubeJson.take(25000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudManual(localId: Long): Result<Unit> {
        var path = "users/unauthenticated/manuals"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("manuals").document("manual_$localId")
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudManuals(): Result<List<CloudManual>> {
        var path = "users/unauthenticated/manuals"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("manuals")
            path = col.path
            val snap = col.get().await()
            val items = snap.toObjects(CloudManual::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun pushFlashcard(manualLocalId: Long, card: FlashcardEntity): Result<Unit> {
        var path = "users/unauthenticated/flashcards"
        return try {
            val uid = requireUserId()
            val docId = "fc_${manualLocalId}_${card.id}"
            val manualDocId = "manual_$manualLocalId"
            val ref = userDoc(uid).collection("flashcards").document(docId)
            path = ref.path
            val snap = ref.get().await()
            val safeEase = card.easeFactor.toDouble().coerceIn(1.0, 5.0)
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "manualDocId" to manualDocId,
                        "front" to card.front.ifBlank { "Conceito" }.take(1000),
                        "back" to card.back.ifBlank { "Definição" }.take(2000),
                        "repetitions" to card.repetitions.coerceIn(0, 10000),
                        "intervalDays" to card.intervalDays.coerceIn(0, 36500),
                        "easeFactor" to safeEase,
                        "nextReviewAtMillis" to card.nextReviewAt.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "manualDocId" to manualDocId,
                        "front" to card.front.ifBlank { "Conceito" }.take(1000),
                        "back" to card.back.ifBlank { "Definição" }.take(2000),
                        "repetitions" to card.repetitions.coerceIn(0, 10000),
                        "intervalDays" to card.intervalDays.coerceIn(0, 36500),
                        "easeFactor" to safeEase,
                        "nextReviewAtMillis" to card.nextReviewAt.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudFlashcardsForManual(manualDocId: String): Result<List<CloudFlashcard>> {
        var path = "users/unauthenticated/flashcards"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("flashcards")
            path = col.path
            val snap = col.whereEqualTo("manualDocId", manualDocId).get().await()
            Result.success(snap.toObjects(CloudFlashcard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun pushSchedule(schedule: ScheduleEntity): Result<Unit> {
        var path = "users/unauthenticated/schedules"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("schedules").document("sched_${schedule.id}")
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "subject" to schedule.subject.ifBlank { "Disciplina" }.take(120),
                        "room" to schedule.room.take(60),
                        "professor" to schedule.professor.take(120),
                        "dayOfWeek" to schedule.dayOfWeek.coerceIn(1, 7),
                        "startHour" to schedule.startHour.coerceIn(0, 23),
                        "startMinute" to schedule.startMinute.coerceIn(0, 59),
                        "endHour" to schedule.endHour.coerceIn(0, 23),
                        "endMinute" to schedule.endMinute.coerceIn(0, 59),
                        "lastClassTopics" to schedule.lastClassTopics.take(1000),
                        "notifyBeforeMinutes" to schedule.notifyBeforeMinutes.coerceIn(0, 120),
                        "notificationsEnabled" to schedule.notificationsEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "subject" to schedule.subject.ifBlank { "Disciplina" }.take(120),
                        "room" to schedule.room.take(60),
                        "professor" to schedule.professor.take(120),
                        "dayOfWeek" to schedule.dayOfWeek.coerceIn(1, 7),
                        "startHour" to schedule.startHour.coerceIn(0, 23),
                        "startMinute" to schedule.startMinute.coerceIn(0, 59),
                        "endHour" to schedule.endHour.coerceIn(0, 23),
                        "endMinute" to schedule.endMinute.coerceIn(0, 59),
                        "lastClassTopics" to schedule.lastClassTopics.take(1000),
                        "notifyBeforeMinutes" to schedule.notifyBeforeMinutes.coerceIn(0, 120),
                        "notificationsEnabled" to schedule.notificationsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudSchedule(localId: Long): Result<Unit> {
        var path = "users/unauthenticated/schedules"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("schedules").document("sched_$localId")
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudSchedules(): Result<List<CloudSchedule>> {
        var path = "users/unauthenticated/schedules"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("schedules")
            path = col.path
            val snap = col.get().await()
            Result.success(snap.toObjects(CloudSchedule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun pushDeadline(deadline: DeadlineEntity): Result<Unit> {
        var path = "users/unauthenticated/deadlines"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("deadlines").document("dead_${deadline.id}")
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "title" to deadline.title.ifBlank { "Avaliação" }.take(160),
                        "subject" to deadline.subject.ifBlank { "Geral" }.take(120),
                        "type" to deadline.type.ifBlank { "Prova" }.take(40),
                        "dueTimestampMillis" to deadline.dueTimestamp.coerceAtLeast(0L),
                        "difficulty" to deadline.difficulty.ifBlank { "Média" }.take(30),
                        "completed" to deadline.completed,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "title" to deadline.title.ifBlank { "Avaliação" }.take(160),
                        "subject" to deadline.subject.ifBlank { "Geral" }.take(120),
                        "type" to deadline.type.ifBlank { "Prova" }.take(40),
                        "dueTimestampMillis" to deadline.dueTimestamp.coerceAtLeast(0L),
                        "difficulty" to deadline.difficulty.ifBlank { "Média" }.take(30),
                        "completed" to deadline.completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudDeadline(localId: Long): Result<Unit> {
        var path = "users/unauthenticated/deadlines"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("deadlines").document("dead_$localId")
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudDeadlines(): Result<List<CloudDeadline>> {
        var path = "users/unauthenticated/deadlines"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("deadlines")
            path = col.path
            val snap = col.get().await()
            Result.success(snap.toObjects(CloudDeadline::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun saveUpgradePrompt(appVersion: String, promptText: String): Result<Unit> {
        var path = "users/unauthenticated/upgrade_requests"
        return try {
            val uid = requireUserId()
            val trimmed = promptText.trim()
            require(trimmed.isNotEmpty()) { "O prompt não pode estar vazio." }
            val ref = userDoc(uid).collection("upgrade_requests").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "appVersion" to appVersion.take(20),
                    "promptText" to trimmed.take(4000),
                    "status" to "saved",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("CloudSyncRepo", "saveUpgradePrompt failed", e)
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchReleaseInfo(): Result<CloudReleaseInfo?> {
        val path = "config/release_info"
        return try {
            requireUserId()
            val snap = db.collection("config").document("release_info").get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(
                    snap.toObject(CloudReleaseInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }
}
