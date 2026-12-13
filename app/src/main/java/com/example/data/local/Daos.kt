package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ManualDao {
    @Query("SELECT * FROM manuals ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ManualEntity>>

    @Query("SELECT * FROM manuals ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<ManualEntity>

    @Query("SELECT * FROM manuals WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ManualEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(manual: ManualEntity): Long

    @Update
    suspend fun update(manual: ManualEntity)

    @Query("DELETE FROM manuals WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface FlashcardDao {
    @Query("SELECT * FROM flashcards WHERE manualId = :manualId ORDER BY nextReviewAt ASC")
    fun observeByManual(manualId: Long): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards WHERE manualId = :manualId")
    suspend fun getByManualOnce(manualId: Long): List<FlashcardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FlashcardEntity>)

    @Update
    suspend fun update(item: FlashcardEntity)

    @Query("DELETE FROM flashcards WHERE manualId = :manualId")
    suspend fun deleteByManual(manualId: Long)
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY dayOfWeek ASC, startHour ASC, startMinute ASC")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules ORDER BY dayOfWeek ASC, startHour ASC, startMinute ASC")
    suspend fun getAllOnce(): List<ScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ScheduleEntity): Long

    @Update
    suspend fun update(item: ScheduleEntity)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface DeadlineDao {
    @Query("SELECT * FROM deadlines ORDER BY completed ASC, dueTimestamp ASC")
    fun observeAll(): Flow<List<DeadlineEntity>>

    @Query("SELECT * FROM deadlines ORDER BY completed ASC, dueTimestamp ASC")
    suspend fun getAllOnce(): List<DeadlineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DeadlineEntity): Long

    @Update
    suspend fun update(item: DeadlineEntity)

    @Query("DELETE FROM deadlines WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Dao
interface QuizMistakeDao {
    @Query("SELECT * FROM quiz_mistakes ORDER BY timestamp DESC LIMIT 20")
    fun observeRecent(): Flow<List<QuizMistakeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: QuizMistakeEntity)
}
