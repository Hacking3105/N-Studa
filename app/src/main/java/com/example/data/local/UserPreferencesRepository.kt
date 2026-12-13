package com.example.data.local

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.util.Calendar

private val Context.dataStore by preferencesDataStore(name = "nostuda_prefs")

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val XP = intPreferencesKey("xp")
        val STREAK_DAYS = intPreferencesKey("streak_days")
        val LAST_STUDY_EPOCH_DAY = longPreferencesKey("last_study_epoch_day")
        val COMPLETED_POMODOROS = intPreferencesKey("completed_pomodoros")
        val COMPLETED_QUIZZES = intPreferencesKey("completed_quizzes")
        val REVIEWED_FLASHCARDS = intPreferencesKey("reviewed_flashcards")
        val TOTAL_STUDY_MINUTES = intPreferencesKey("total_study_minutes")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val OFFLINE_ECONOMY_MODE = booleanPreferencesKey("offline_economy_mode")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val TTS_LANGUAGE_TAG = stringPreferencesKey("tts_language_tag")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val CONTINUE_WITHOUT_LOGIN = booleanPreferencesKey("continue_without_login")
        val CUSTOM_TUTOR_NOTE = stringPreferencesKey("custom_tutor_note")
    }

    val continueWithoutLoginFlow: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs -> prefs[Keys.CONTINUE_WITHOUT_LOGIN] ?: false }

    val customTutorNoteFlow: Flow<String> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs -> prefs[Keys.CUSTOM_TUTOR_NOTE] ?: "" }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data
        .catch { e ->
            Log.e("UserPrefsRepo", "DataStore read fallback", e)
            emit(emptyPreferences())
        }
        .map { prefs ->
            UserPreferences(
                xp = prefs[Keys.XP] ?: 120,
                streakDays = prefs[Keys.STREAK_DAYS] ?: 1,
                lastStudyEpochDay = prefs[Keys.LAST_STUDY_EPOCH_DAY] ?: 0L,
                completedPomodoros = prefs[Keys.COMPLETED_POMODOROS] ?: 0,
                completedQuizzes = prefs[Keys.COMPLETED_QUIZZES] ?: 0,
                reviewedFlashcards = prefs[Keys.REVIEWED_FLASHCARDS] ?: 0,
                totalStudyMinutes = prefs[Keys.TOTAL_STUDY_MINUTES] ?: 0,
                darkMode = prefs[Keys.DARK_MODE] ?: true,
                offlineEconomyMode = prefs[Keys.OFFLINE_ECONOMY_MODE] ?: true,
                ttsSpeed = prefs[Keys.TTS_SPEED] ?: 1.0f,
                ttsLanguageTag = prefs[Keys.TTS_LANGUAGE_TAG] ?: "pt-PT",
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true
            )
        }

    suspend fun setContinueWithoutLogin(enabled: Boolean) {
        safeEdit { it[Keys.CONTINUE_WITHOUT_LOGIN] = enabled }
    }

    suspend fun setCustomTutorNote(note: String) {
        safeEdit { it[Keys.CUSTOM_TUTOR_NOTE] = note.take(1000) }
    }

    suspend fun mergeCloudStats(
        xp: Int,
        streakDays: Int,
        completedPomodoros: Int,
        completedQuizzes: Int,
        reviewedFlashcards: Int,
        totalStudyMinutes: Int
    ) {
        safeEdit { prefs ->
            prefs[Keys.XP] = maxOf(prefs[Keys.XP] ?: 120, xp)
            prefs[Keys.STREAK_DAYS] = maxOf(prefs[Keys.STREAK_DAYS] ?: 1, streakDays)
            prefs[Keys.COMPLETED_POMODOROS] = maxOf(prefs[Keys.COMPLETED_POMODOROS] ?: 0, completedPomodoros)
            prefs[Keys.COMPLETED_QUIZZES] = maxOf(prefs[Keys.COMPLETED_QUIZZES] ?: 0, completedQuizzes)
            prefs[Keys.REVIEWED_FLASHCARDS] = maxOf(prefs[Keys.REVIEWED_FLASHCARDS] ?: 0, reviewedFlashcards)
            prefs[Keys.TOTAL_STUDY_MINUTES] = maxOf(prefs[Keys.TOTAL_STUDY_MINUTES] ?: 0, totalStudyMinutes)
        }
    }

    suspend fun addXpAndTouchStreak(deltaXp: Int, studyMinutes: Int = 0) {
        try {
            val today = currentEpochDay()
            context.dataStore.edit { prefs ->
                val currentXp = prefs[Keys.XP] ?: 120
                prefs[Keys.XP] = currentXp + deltaXp
                if (studyMinutes > 0) {
                    prefs[Keys.TOTAL_STUDY_MINUTES] = (prefs[Keys.TOTAL_STUDY_MINUTES] ?: 0) + studyMinutes
                }
                val lastDay = prefs[Keys.LAST_STUDY_EPOCH_DAY] ?: 0L
                val currentStreak = prefs[Keys.STREAK_DAYS] ?: 1
                prefs[Keys.STREAK_DAYS] = when {
                    lastDay == 0L -> 1
                    lastDay == today -> currentStreak
                    lastDay == today - 1L -> currentStreak + 1
                    else -> 1
                }
                prefs[Keys.LAST_STUDY_EPOCH_DAY] = today
            }
        } catch (e: Exception) {
            Log.e("UserPrefsRepo", "Failed to update XP/streak", e)
        }
    }

    suspend fun incrementPomodoros(minutes: Int) {
        try {
            context.dataStore.edit { prefs ->
                prefs[Keys.COMPLETED_POMODOROS] = (prefs[Keys.COMPLETED_POMODOROS] ?: 0) + 1
            }
            addXpAndTouchStreak(deltaXp = 45, studyMinutes = minutes)
        } catch (e: Exception) {
            Log.e("UserPrefsRepo", "Failed to increment Pomodoros", e)
        }
    }

    suspend fun incrementQuizzes(xpEarned: Int) {
        try {
            context.dataStore.edit { prefs ->
                prefs[Keys.COMPLETED_QUIZZES] = (prefs[Keys.COMPLETED_QUIZZES] ?: 0) + 1
            }
            addXpAndTouchStreak(deltaXp = xpEarned, studyMinutes = 5)
        } catch (e: Exception) {
            Log.e("UserPrefsRepo", "Failed to increment Quizzes", e)
        }
    }

    suspend fun incrementFlashcardReview() {
        try {
            context.dataStore.edit { prefs ->
                prefs[Keys.REVIEWED_FLASHCARDS] = (prefs[Keys.REVIEWED_FLASHCARDS] ?: 0) + 1
            }
            addXpAndTouchStreak(deltaXp = 10, studyMinutes = 1)
        } catch (e: Exception) {
            Log.e("UserPrefsRepo", "Failed to increment Flashcard review", e)
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        safeEdit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setOfflineEconomyMode(enabled: Boolean) {
        safeEdit { it[Keys.OFFLINE_ECONOMY_MODE] = enabled }
    }

    suspend fun setTtsSpeed(speed: Float) {
        safeEdit { it[Keys.TTS_SPEED] = speed }
    }

    suspend fun setTtsLanguageTag(tag: String) {
        safeEdit { it[Keys.TTS_LANGUAGE_TAG] = tag }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        safeEdit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    private suspend fun safeEdit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        try {
            context.dataStore.edit(block)
        } catch (e: Exception) {
            Log.e("UserPrefsRepo", "DataStore write failed", e)
        }
    }

    private fun currentEpochDay(): Long {
        val cal = Calendar.getInstance()
        return cal.timeInMillis / (1000L * 60L * 60L * 24L)
    }
}
