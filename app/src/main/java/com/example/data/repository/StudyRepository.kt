package com.example.data.repository

import android.graphics.Bitmap
import com.example.ai.GeminiAiService
import com.example.data.local.AppDatabase
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DeadlineEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.JsonPackCodec
import com.example.data.local.ManualEntity
import com.example.data.local.QuizMistakeEntity
import com.example.data.local.ScheduleEntity
import com.example.domain.DailyStudyGoal
import com.example.domain.DuolingoQuizPack
import com.example.domain.ManualSourceType
import com.example.domain.StudyChatMode
import com.example.domain.TutorPersona
import com.example.domain.YoutubeRecommendation
import kotlinx.coroutines.flow.Flow
import kotlin.math.max
import kotlin.math.roundToInt

enum class AnkiRating(val label: String, val quality: Int) {
    HARD("Difícil", 2),
    MEDIUM("Médio", 4),
    EASY("Fácil", 5)
}

class StudyRepository(
    private val db: AppDatabase,
    private val ai: GeminiAiService
) {
    val manualsFlow: Flow<List<ManualEntity>> = db.manualDao().observeAll()
    val schedulesFlow: Flow<List<ScheduleEntity>> = db.scheduleDao().observeAll()
    val deadlinesFlow: Flow<List<DeadlineEntity>> = db.deadlineDao().observeAll()
    val chatMessagesFlow: Flow<List<ChatMessageEntity>> = db.chatDao().observeAll()
    val recentMistakesFlow: Flow<List<QuizMistakeEntity>> = db.quizMistakeDao().observeRecent()

    fun observeFlashcards(manualId: Long): Flow<List<FlashcardEntity>> =
        db.flashcardDao().observeByManual(manualId)

    suspend fun importAndGenerateManual(
        title: String,
        subject: String,
        sourceType: ManualSourceType,
        rawText: String,
        images: List<Bitmap>
    ): Long {
        val pack = ai.generateStudyPackage(
            title = title,
            subject = subject,
            rawText = rawText,
            images = images
        )

        val manualId = db.manualDao().insert(
            ManualEntity(
                title = pack.summary.title.ifBlank { title },
                subject = subject.ifBlank { "Geral" },
                sourceType = sourceType.label,
                rawContent = rawText.ifBlank { pack.summary.overview },
                summaryJson = JsonPackCodec.encodeSummary(pack.summary),
                mindMapJson = JsonPackCodec.encodeMindMap(pack.mindMap),
                quizJson = JsonPackCodec.encodeQuiz(pack.quiz),
                examJson = JsonPackCodec.encodeExam(pack.exam),
                youtubeJson = JsonPackCodec.encodeYoutube(pack.youtubeSuggestions)
            )
        )

        val cards = pack.flashcards.map { (front, back) ->
            FlashcardEntity(
                manualId = manualId,
                front = front,
                back = back,
                nextReviewAt = System.currentTimeMillis()
            )
        }
        if (cards.isNotEmpty()) {
            db.flashcardDao().insertAll(cards)
        }
        return manualId
    }

    suspend fun regenerateQuizForManual(manual: ManualEntity): DuolingoQuizPack {
        val summary = JsonPackCodec.decodeSummary(manual.summaryJson)
        val contextText = buildString {
            appendLine(summary?.overview ?: manual.rawContent)
            summary?.keyPoints?.forEach { appendLine("- $it") }
        }
        val newQuiz = ai.regenerateQuiz(manual.title, contextText)
        db.manualDao().update(
            manual.copy(
                quizJson = JsonPackCodec.encodeQuiz(newQuiz),
                updatedAt = System.currentTimeMillis()
            )
        )
        return newQuiz
    }

    suspend fun getManualById(id: Long): ManualEntity? = db.manualDao().getById(id)
    suspend fun getAllManualsOnce(): List<ManualEntity> = db.manualDao().getAllOnce()
    suspend fun getFlashcardsOnce(manualId: Long): List<FlashcardEntity> = db.flashcardDao().getByManualOnce(manualId)
    suspend fun getAllSchedulesOnce(): List<ScheduleEntity> = db.scheduleDao().getAllOnce()
    suspend fun getAllDeadlinesOnce(): List<DeadlineEntity> = db.deadlineDao().getAllOnce()

    suspend fun insertCloudManualLocally(manual: ManualEntity, flashcards: List<FlashcardEntity>): Long {
        val manualId = db.manualDao().insert(manual)
        if (flashcards.isNotEmpty()) {
            db.flashcardDao().insertAll(flashcards.map { it.copy(manualId = manualId) })
        }
        return manualId
    }

    suspend fun deleteManual(manualId: Long) {
        db.flashcardDao().deleteByManual(manualId)
        db.manualDao().deleteById(manualId)
    }

    suspend fun reviewFlashcard(card: FlashcardEntity, rating: AnkiRating) {
        val q = rating.quality
        val newEase = max(1.3f, card.easeFactor + (0.1f - (5 - q) * (0.08f + (5 - q) * 0.02f)))
        val (newReps, newIntervalDays) = if (q < 3) {
            0 to 1
        } else {
            val reps = card.repetitions + 1
            val interval = when (reps) {
                1 -> 1
                2 -> 3
                else -> (card.intervalDays * newEase).roundToInt().coerceAtLeast(1)
            }
            reps to interval
        }
        val millisPerDay = 24L * 60L * 60L * 1000L
        val nextAt = if (rating == AnkiRating.HARD) {
            System.currentTimeMillis() + 10L * 60L * 1000L // 10 min retry for Difícil
        } else {
            System.currentTimeMillis() + newIntervalDays * millisPerDay
        }
        db.flashcardDao().update(
            card.copy(
                repetitions = newReps,
                intervalDays = newIntervalDays,
                easeFactor = newEase,
                nextReviewAt = nextAt
            )
        )
    }

    suspend fun recordQuizMistake(manualId: Long, subject: String, topicHint: String) {
        db.quizMistakeDao().insert(
            QuizMistakeEntity(
                manualId = manualId,
                subject = subject,
                topicHint = topicHint
            )
        )
    }

    suspend fun saveSchedule(item: ScheduleEntity): Long = db.scheduleDao().insert(item)
    suspend fun deleteSchedule(id: Long) = db.scheduleDao().deleteById(id)

    suspend fun saveDeadline(item: DeadlineEntity): Long = db.deadlineDao().insert(item)
    suspend fun toggleDeadlineCompleted(item: DeadlineEntity): DeadlineEntity {
        val updated = item.copy(completed = !item.completed)
        db.deadlineDao().update(updated)
        return updated
    }
    suspend fun deleteDeadline(id: Long) = db.deadlineDao().deleteById(id)

    suspend fun insertChatMessage(
        manualId: Long?,
        role: String,
        text: String,
        persona: TutorPersona,
        mode: StudyChatMode
    ): Long {
        return db.chatDao().insert(
            ChatMessageEntity(
                manualId = manualId,
                role = role,
                text = text,
                personaName = persona.title,
                modeName = mode.title
            )
        )
    }

    suspend fun clearChatHistory() = db.chatDao().clearAll()

    suspend fun streamTutorReply(
        persona: TutorPersona,
        mode: StudyChatMode,
        activeManualContext: String?,
        history: List<Pair<String, String>>,
        userMessage: String,
        attachedBitmap: Bitmap? = null,
        customTutorNote: String = "",
        onDelta: (String) -> Unit
    ): String = ai.streamTutorReply(
        persona = persona,
        mode = mode,
        activeManualContext = activeManualContext,
        history = history,
        userMessage = userMessage,
        attachedBitmap = attachedBitmap,
        customTutorNote = customTutorNote,
        onDelta = onDelta
    )

    suspend fun generateDailyPlan(
        subjects: List<String>,
        mistakes: List<String>,
        deadlines: List<String>
    ): Pair<List<DailyStudyGoal>, List<YoutubeRecommendation>> =
        ai.generateDailyPlanAndYoutube(subjects, mistakes, deadlines)

    suspend fun generatePomodoroTip(subject: String?): String =
        ai.generatePomodoroBreakTip(subject)

    suspend fun evaluateEssay(question: String, expectedPoints: String, answer: String): String =
        ai.evaluateEssayAnswer(question, expectedPoints, answer)
}
