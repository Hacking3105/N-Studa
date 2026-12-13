package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.ai.GeminiAiService
import com.example.data.local.AppDatabase
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DeadlineEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.JsonPackCodec
import com.example.data.local.ManualEntity
import com.example.data.local.ScheduleEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.CloudReleaseInfo
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.CloudUpgradeNote
import com.example.data.repository.AnkiRating
import com.example.data.repository.StudyRepository
import com.example.domain.AiUiState
import com.example.domain.DailyStudyGoal
import com.example.domain.ManualSourceType
import com.example.domain.StudyChatMode
import com.example.domain.TutorPersona
import com.example.domain.UserPreferences
import com.example.domain.YoutubeRecommendation
import com.example.notifications.NotificationHelper
import com.example.util.DocumentImportHelper
import com.example.util.LocalTtsController
import com.example.util.TtsPlaybackState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(
    application: Application,
    val currentUserId: String?,
    private val cloudSync: CloudSyncRepository?
) : AndroidViewModel(application) {
    companion object {
        private const val TAG = "MainViewModel"
        const val APP_VERSION = BuildConfig.VERSION_NAME
        const val APP_VERSION_CODE = BuildConfig.VERSION_CODE
        const val DISTRIBUTION_CHANNEL = "Firebase App Distribution • Teste Interno"

        fun provideFactory(
            application: Application,
            currentUserId: String?,
            cloudSync: CloudSyncRepository?
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(application, currentUserId, cloudSync) as T
            }
        }
    }

    private val db = AppDatabase.getInstance(application)
    private val ai = GeminiAiService()
    private val repo = StudyRepository(db, ai)
    private val prefsRepo = UserPreferencesRepository(application)
    val ttsController = LocalTtsController(application)

    val userPrefs: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val manuals: StateFlow<List<ManualEntity>> = repo.manualsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedManualId = MutableStateFlow<Long?>(null)
    val activeManual: StateFlow<ManualEntity?> = combine(manuals, _selectedManualId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeFlashcards: StateFlow<List<FlashcardEntity>> = activeManual
        .flatMapLatest { manual ->
            if (manual == null) flowOf(emptyList()) else repo.observeFlashcards(manual.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val schedules: StateFlow<List<ScheduleEntity>> = repo.schedulesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val deadlines: StateFlow<List<DeadlineEntity>> = repo.deadlinesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatMessages: StateFlow<List<ChatMessageEntity>> = repo.chatMessagesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentMistakes = repo.recentMistakesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ttsState: StateFlow<TtsPlaybackState> = ttsController.state

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    // Cloud sync & Remote Upgrade state
    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _cloudSyncStatus = MutableStateFlow<String?>(
        if (currentUserId == null) "Modo Local (Offline)" else "A ligar ao Firebase..."
    )
    val cloudSyncStatus: StateFlow<String?> = _cloudSyncStatus.asStateFlow()

    private val _customTutorNote = MutableStateFlow("")
    val customTutorNote: StateFlow<String> = _customTutorNote.asStateFlow()

    private val _upgradeNotes = MutableStateFlow<List<CloudUpgradeNote>>(emptyList())
    val upgradeNotes: StateFlow<List<CloudUpgradeNote>> = _upgradeNotes.asStateFlow()

    private val _releaseInfo = MutableStateFlow<CloudReleaseInfo?>(null)
    val releaseInfo: StateFlow<CloudReleaseInfo?> = _releaseInfo.asStateFlow()

    private val _isCheckingRelease = MutableStateFlow(false)
    val isCheckingRelease: StateFlow<Boolean> = _isCheckingRelease.asStateFlow()

    private val _releaseCheckStatus = MutableStateFlow<String?>(null)
    val releaseCheckStatus: StateFlow<String?> = _releaseCheckStatus.asStateFlow()

    // Chat state
    private val _selectedPersona = MutableStateFlow(TutorPersona.DIDACTIC_PROFESSOR)
    val selectedPersona: StateFlow<TutorPersona> = _selectedPersona.asStateFlow()

    private val _selectedChatMode = MutableStateFlow(StudyChatMode.TUTOR)
    val selectedChatMode: StateFlow<StudyChatMode> = _selectedChatMode.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _isChatStreaming = MutableStateFlow(false)
    val isChatStreaming: StateFlow<Boolean> = _isChatStreaming.asStateFlow()

    // Daily adaptive plan & YouTube recommendations
    private val _dailyGoals = MutableStateFlow<List<DailyStudyGoal>>(emptyList())
    val dailyGoals: StateFlow<List<DailyStudyGoal>> = _dailyGoals.asStateFlow()

    private val _completedGoalTitles = MutableStateFlow<Set<String>>(emptySet())
    val completedGoalTitles: StateFlow<Set<String>> = _completedGoalTitles.asStateFlow()

    private val _customYoutube = MutableStateFlow<List<YoutubeRecommendation>>(emptyList())
    val customYoutube: StateFlow<List<YoutubeRecommendation>> = _customYoutube.asStateFlow()

    // Pomodoro state
    private val _pomodoroWorkMinutes = MutableStateFlow(25)
    val pomodoroWorkMinutes: StateFlow<Int> = _pomodoroWorkMinutes.asStateFlow()

    private val _pomodoroSecondsLeft = MutableStateFlow(25 * 60)
    val pomodoroSecondsLeft: StateFlow<Int> = _pomodoroSecondsLeft.asStateFlow()

    private val _pomodoroRunning = MutableStateFlow(false)
    val pomodoroRunning: StateFlow<Boolean> = _pomodoroRunning.asStateFlow()

    private val _isBreakPhase = MutableStateFlow(false)
    val isBreakPhase: StateFlow<Boolean> = _isBreakPhase.asStateFlow()

    private val _pomodoroAiTip = MutableStateFlow<String?>(null)
    val pomodoroAiTip: StateFlow<String?> = _pomodoroAiTip.asStateFlow()

    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            userPrefs.collect { prefs ->
                ttsController.configure(prefs.ttsSpeed, prefs.ttsLanguageTag)
            }
        }

        viewModelScope.launch {
            prefsRepo.customTutorNoteFlow.collect { localNote ->
                if (currentUserId == null || _customTutorNote.value.isBlank()) {
                    _customTutorNote.value = localNote
                }
            }
        }

        val uid = currentUserId
        val syncRepo = cloudSync
        if (uid != null && syncRepo != null) {
            viewModelScope.launch {
                syncRepo.observeProfile(uid)
                    .catch { err ->
                        Log.w(TAG, "Profile listener warning: ${err.message}")
                    }
                    .collect { profile ->
                        if (profile != null) {
                            if (profile.customTutorNote.isNotBlank()) {
                                _customTutorNote.value = profile.customTutorNote
                                prefsRepo.setCustomTutorNote(profile.customTutorNote)
                            }
                            prefsRepo.mergeCloudStats(
                                xp = profile.xp.toInt(),
                                streakDays = profile.streakDays.toInt(),
                                completedPomodoros = profile.completedPomodoros.toInt(),
                                completedQuizzes = profile.completedQuizzes.toInt(),
                                reviewedFlashcards = profile.reviewedFlashcards.toInt(),
                                totalStudyMinutes = profile.totalStudyMinutes.toInt()
                            )
                        }
                    }
            }

            viewModelScope.launch {
                syncRepo.observeUpgradeNotes(uid)
                    .catch { err ->
                        Log.w(TAG, "Upgrade notes listener warning: ${err.message}")
                    }
                    .collect { notes ->
                        _upgradeNotes.value = notes
                    }
            }

            syncNow()
        }
    }

    fun syncNow() {
        val uid = currentUserId ?: return
        val syncRepo = cloudSync ?: return
        if (_isSyncing.value) return

        viewModelScope.launch {
            _isSyncing.value = true
            _cloudSyncStatus.value = "A sincronizar base de dados Firebase..."
            try {
                val displayName = Firebase.auth.currentUser?.displayName ?: "Estudante"
                val currentPrefs = prefsRepo.preferencesFlow.first()
                val localTutorNote = prefsRepo.customTutorNoteFlow.first()

                syncRepo.upsertUserProfile(
                    displayName = displayName,
                    prefs = currentPrefs,
                    customTutorNote = localTutorNote.ifBlank { null }
                ).getOrThrow()

                // 1) Sync Manuals & Flashcards bidirectionally
                val localManuals = repo.getAllManualsOnce()
                val cloudManuals = syncRepo.fetchCloudManuals().getOrThrow()

                val localManualKeys = localManuals.map {
                    it.title.trim().lowercase() to it.subject.trim().lowercase()
                }.toSet()
                val cloudManualKeys = cloudManuals.map {
                    it.title.trim().lowercase() to it.subject.trim().lowercase()
                }.toSet()

                for (local in localManuals) {
                    val key = local.title.trim().lowercase() to local.subject.trim().lowercase()
                    if (key !in cloudManualKeys) {
                        syncRepo.pushManual(local)
                        val cards = repo.getFlashcardsOnce(local.id)
                        cards.forEach { card -> syncRepo.pushFlashcard(local.id, card) }
                    }
                }

                for (cloud in cloudManuals) {
                    val key = cloud.title.trim().lowercase() to cloud.subject.trim().lowercase()
                    if (key !in localManualKeys) {
                        val cloudCards = syncRepo.fetchCloudFlashcardsForManual(cloud.id).getOrDefault(emptyList())
                        val localEntity = ManualEntity(
                            title = cloud.title,
                            subject = cloud.subject,
                            sourceType = cloud.sourceType,
                            rawContent = cloud.rawContent,
                            summaryJson = cloud.summaryJson,
                            mindMapJson = cloud.mindMapJson,
                            quizJson = cloud.quizJson,
                            examJson = cloud.examJson,
                            youtubeJson = cloud.youtubeJson
                        )
                        val cardEntities = cloudCards.map { fc ->
                            FlashcardEntity(
                                manualId = 0L,
                                front = fc.front,
                                back = fc.back,
                                repetitions = fc.repetitions.toInt(),
                                intervalDays = fc.intervalDays.toInt(),
                                easeFactor = fc.easeFactor.toFloat(),
                                nextReviewAt = fc.nextReviewAtMillis
                            )
                        }
                        repo.insertCloudManualLocally(localEntity, cardEntities)
                    }
                }

                // 2) Sync Schedules bidirectionally
                val localSchedules = repo.getAllSchedulesOnce()
                val cloudSchedules = syncRepo.fetchCloudSchedules().getOrThrow()
                val localSchedKeys = localSchedules.map {
                    "${it.subject.trim().lowercase()}_${it.dayOfWeek}_${it.startHour}_${it.startMinute}"
                }.toSet()
                val cloudSchedKeys = cloudSchedules.map {
                    "${it.subject.trim().lowercase()}_${it.dayOfWeek}_${it.startHour}_${it.startMinute}"
                }.toSet()

                for (localSched in localSchedules) {
                    val key = "${localSched.subject.trim().lowercase()}_${localSched.dayOfWeek}_${localSched.startHour}_${localSched.startMinute}"
                    if (key !in cloudSchedKeys) {
                        syncRepo.pushSchedule(localSched)
                    }
                }

                for (cloudSched in cloudSchedules) {
                    val key = "${cloudSched.subject.trim().lowercase()}_${cloudSched.dayOfWeek}_${cloudSched.startHour}_${cloudSched.startMinute}"
                    if (key !in localSchedKeys) {
                        val entity = ScheduleEntity(
                            subject = cloudSched.subject,
                            room = cloudSched.room,
                            professor = cloudSched.professor,
                            dayOfWeek = cloudSched.dayOfWeek.toInt(),
                            startHour = cloudSched.startHour.toInt(),
                            startMinute = cloudSched.startMinute.toInt(),
                            endHour = cloudSched.endHour.toInt(),
                            endMinute = cloudSched.endMinute.toInt(),
                            lastClassTopics = cloudSched.lastClassTopics,
                            notifyBeforeMinutes = cloudSched.notifyBeforeMinutes.toInt(),
                            notificationsEnabled = cloudSched.notificationsEnabled
                        )
                        val insertedId = repo.saveSchedule(entity)
                        if (userPrefs.value.notificationsEnabled) {
                            NotificationHelper.scheduleClassReminder(getApplication(), entity.copy(id = insertedId))
                        }
                    }
                }

                // 3) Sync Deadlines bidirectionally
                val localDeadlines = repo.getAllDeadlinesOnce()
                val cloudDeadlines = syncRepo.fetchCloudDeadlines().getOrThrow()
                val localDeadKeys = localDeadlines.map {
                    "${it.title.trim().lowercase()}_${it.subject.trim().lowercase()}_${it.dueTimestamp}"
                }.toSet()
                val cloudDeadKeys = cloudDeadlines.map {
                    "${it.title.trim().lowercase()}_${it.subject.trim().lowercase()}_${it.dueTimestampMillis}"
                }.toSet()

                for (localDead in localDeadlines) {
                    val key = "${localDead.title.trim().lowercase()}_${localDead.subject.trim().lowercase()}_${localDead.dueTimestamp}"
                    if (key !in cloudDeadKeys) {
                        syncRepo.pushDeadline(localDead)
                    }
                }

                for (cloudDead in cloudDeadlines) {
                    val key = "${cloudDead.title.trim().lowercase()}_${cloudDead.subject.trim().lowercase()}_${cloudDead.dueTimestampMillis}"
                    if (key !in localDeadKeys) {
                        repo.saveDeadline(
                            DeadlineEntity(
                                title = cloudDead.title,
                                subject = cloudDead.subject,
                                type = cloudDead.type,
                                dueTimestamp = cloudDead.dueTimestampMillis,
                                difficulty = cloudDead.difficulty,
                                completed = cloudDead.completed
                            )
                        )
                    }
                }

                _cloudSyncStatus.value = "Sincronizado com Firebase (${uid.take(6)})"
                checkForAppDistributionUpdate(manual = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Cloud sync failed", e)
                _cloudSyncStatus.value = "Offline / Pendente: ${e.localizedMessage ?: "verifica ligação"}"
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun checkForAppDistributionUpdate(manual: Boolean = true) {
        val syncRepo = cloudSync
        if (currentUserId == null || syncRepo == null) {
            if (manual) {
                _releaseCheckStatus.value = "Liga a tua conta Google para verificar novas builds no Firebase App Distribution."
            }
            return
        }
        if (_isCheckingRelease.value) return

        viewModelScope.launch {
            _isCheckingRelease.value = true
            try {
                val res = syncRepo.fetchReleaseInfo()
                res.onSuccess { info ->
                    _releaseInfo.value = info
                    if (info != null && info.latestVersionCode > APP_VERSION_CODE) {
                        _releaseCheckStatus.value = "Nova build disponível: v${info.latestVersionName} (Build ${info.latestVersionCode})"
                    } else if (manual || info != null) {
                        _releaseCheckStatus.value = "Estás na versão mais recente (v$APP_VERSION • Build $APP_VERSION_CODE)."
                    }
                }.onFailure { err ->
                    if (manual) {
                        _releaseCheckStatus.value = "Não foi possível verificar atualizações (${err.localizedMessage ?: "sem ligação"})."
                    }
                }
            } finally {
                _isCheckingRelease.value = false
            }
        }
    }

    private fun pushProfileStatsToCloud() {
        val syncRepo = cloudSync ?: return
        if (currentUserId == null) return
        viewModelScope.launch {
            val displayName = Firebase.auth.currentUser?.displayName ?: "Estudante"
            val prefs = prefsRepo.preferencesFlow.first()
            syncRepo.upsertUserProfile(displayName, prefs, null)
        }
    }

    private fun pushManualAndCardsToCloud(manualId: Long) {
        val syncRepo = cloudSync ?: return
        if (currentUserId == null) return
        viewModelScope.launch {
            val manual = repo.getManualById(manualId) ?: return@launch
            syncRepo.pushManual(manual)
            val cards = repo.getFlashcardsOnce(manualId)
            cards.forEach { card -> syncRepo.pushFlashcard(manualId, card) }
        }
    }

    fun updateCustomTutorNote(note: String) {
        val trimmed = note.trim().take(1000)
        _customTutorNote.value = trimmed
        viewModelScope.launch {
            prefsRepo.setCustomTutorNote(trimmed)
            val syncRepo = cloudSync
            if (currentUserId != null && syncRepo != null) {
                val displayName = Firebase.auth.currentUser?.displayName ?: "Estudante"
                val prefs = prefsRepo.preferencesFlow.first()
                val res = syncRepo.updateCustomTutorNote(trimmed, displayName, prefs)
                _cloudSyncStatus.value = if (res.isSuccess) {
                    "Instrução remota do Tutor atualizada na nuvem"
                } else {
                    "Guardado localmente; erro ao enviar para nuvem"
                }
            }
        }
    }

    fun saveUpgradePromptToCloud(promptText: String) {
        val trimmed = promptText.trim()
        if (trimmed.isBlank()) return
        val syncRepo = cloudSync ?: return
        if (currentUserId == null) return
        viewModelScope.launch {
            val res = syncRepo.saveUpgradePrompt(APP_VERSION, trimmed)
            _cloudSyncStatus.value = if (res.isSuccess) {
                "Prompt de upgrade guardado na Firebase!"
            } else {
                "Não foi possível guardar na nuvem: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun buildFormattedUpgradePrompt(userRequest: String): String {
        val req = userRequest.trim().ifBlank { "Adiciona novos recursos de estudo e melhorias de UX." }
        return """
            [UPGRADE NÔ STUDA v$APP_VERSION]
            Estou a usar a versão $APP_VERSION do Nô Studa (Android Kotlin + Jetpack Compose, Firebase AI Logic, Firestore, Room Offline-First, Google Sign-In).
            Por favor implementa o seguinte upgrade no projeto mantendo a base de dados Firestore e o modo offline compatíveis:
            
            Pedido de evolução:
            $req
        """.trimIndent()
    }

    fun selectManual(id: Long) {
        _selectedManualId.value = id
        ttsController.stop()
    }

    fun clearAiError() {
        if (_aiState.value is AiUiState.Error) _aiState.value = AiUiState.Idle
    }

    fun importManualFromUri(
        uri: Uri,
        sourceType: ManualSourceType,
        customTitle: String,
        subject: String
    ) {
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading("A extrair e gerar pacote de estudo offline...")
            try {
                val context = getApplication<Application>()
                var rawText = ""
                var images: List<Bitmap> = emptyList()

                withContext(Dispatchers.IO) {
                    when (sourceType) {
                        ManualSourceType.TXT -> {
                            rawText = DocumentImportHelper.readTextFromUri(context, uri)
                        }
                        ManualSourceType.PDF -> {
                            images = DocumentImportHelper.renderPdfPagesToBitmaps(context, uri, maxPages = 4)
                        }
                        ManualSourceType.IMAGE -> {
                            DocumentImportHelper.decodeScaledBitmap(context, uri)?.let {
                                images = listOf(it)
                            }
                        }
                        ManualSourceType.NOTE -> Unit
                    }
                }

                if (rawText.isBlank() && images.isEmpty()) {
                    _aiState.value = AiUiState.Error("Não foi possível ler o ficheiro selecionado.")
                    return@launch
                }

                val newId = repo.importAndGenerateManual(
                    title = customTitle.ifBlank { "Manual de $subject" },
                    subject = subject.ifBlank { "Geral" },
                    sourceType = sourceType,
                    rawText = rawText,
                    images = images
                )
                _selectedManualId.value = newId
                prefsRepo.addXpAndTouchStreak(deltaXp = 40, studyMinutes = 2)
                pushManualAndCardsToCloud(newId)
                pushProfileStatsToCloud()
                _aiState.value = AiUiState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Manual generation timed out", e)
                _aiState.value = AiUiState.Error("Tempo esgotado ao processar o manual. Verifica a ligação e tenta novamente.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Manual import failed", e)
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "Erro ao gerar pacote de estudo.")
            }
        }
    }

    fun importManualFromText(title: String, subject: String, contentText: String) {
        if (contentText.isBlank()) return
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading("A sintetizar resumo, mapa mental, flashcards e quiz...")
            try {
                val newId = repo.importAndGenerateManual(
                    title = title.ifBlank { "Apontamentos de $subject" },
                    subject = subject.ifBlank { "Geral" },
                    sourceType = ManualSourceType.NOTE,
                    rawText = contentText,
                    images = emptyList()
                )
                _selectedManualId.value = newId
                prefsRepo.addXpAndTouchStreak(deltaXp = 35, studyMinutes = 2)
                pushManualAndCardsToCloud(newId)
                pushProfileStatsToCloud()
                _aiState.value = AiUiState.Idle
            } catch (e: TimeoutCancellationException) {
                _aiState.value = AiUiState.Error("Tempo esgotado na síntese IA. Tenta novamente.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Text manual import failed", e)
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "Erro ao processar apontamentos.")
            }
        }
    }

    fun importOcrBitmap(bitmap: Bitmap, title: String, subject: String) {
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading("A digitalizar apontamentos por OCR e criar flashcards...")
            try {
                val newId = repo.importAndGenerateManual(
                    title = title.ifBlank { "Scan de $subject" },
                    subject = subject.ifBlank { "Geral" },
                    sourceType = ManualSourceType.IMAGE,
                    rawText = "Extrai todo o texto da fotografia de apontamentos/quadro/slides e estrutura os conceitos.",
                    images = listOf(bitmap)
                )
                _selectedManualId.value = newId
                prefsRepo.addXpAndTouchStreak(deltaXp = 45, studyMinutes = 2)
                pushManualAndCardsToCloud(newId)
                pushProfileStatsToCloud()
                _aiState.value = AiUiState.Idle
            } catch (e: TimeoutCancellationException) {
                _aiState.value = AiUiState.Error("Tempo esgotado no OCR. Tenta novamente.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "OCR bitmap import failed", e)
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "Falha no OCR da imagem.")
            }
        }
    }

    fun deleteManual(manualId: Long) {
        viewModelScope.launch {
            repo.deleteManual(manualId)
            if (_selectedManualId.value == manualId) {
                _selectedManualId.value = null
            }
            if (currentUserId != null) {
                cloudSync?.deleteCloudManual(manualId)
            }
        }
    }

    fun regenerateQuiz() {
        val manual = activeManual.value ?: return
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading("A criar novo desafio Duolingo...")
            try {
                repo.regenerateQuizForManual(manual)
                pushManualAndCardsToCloud(manual.id)
                _aiState.value = AiUiState.Idle
            } catch (e: TimeoutCancellationException) {
                _aiState.value = AiUiState.Error("Tempo esgotado ao gerar novo quiz.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quiz regeneration failed", e)
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "Falha ao atualizar quiz.")
            }
        }
    }

    fun recordQuizCompletion(xpEarned: Int) {
        viewModelScope.launch {
            prefsRepo.incrementQuizzes(xpEarned)
            pushProfileStatsToCloud()
        }
    }

    fun recordQuizMistake(topicHint: String) {
        val manual = activeManual.value ?: return
        viewModelScope.launch {
            repo.recordQuizMistake(manual.id, manual.subject, topicHint)
        }
    }

    fun reviewFlashcard(card: FlashcardEntity, rating: AnkiRating) {
        viewModelScope.launch {
            repo.reviewFlashcard(card, rating)
            prefsRepo.incrementFlashcardReview()
            if (currentUserId != null && cloudSync != null) {
                val updated = repo.getFlashcardsOnce(card.manualId).firstOrNull { it.id == card.id }
                if (updated != null) {
                    cloudSync.pushFlashcard(card.manualId, updated)
                }
            }
            pushProfileStatsToCloud()
        }
    }

    suspend fun evaluateEssay(question: String, expectedPoints: String, answer: String): String {
        return try {
            repo.evaluateEssay(question, expectedPoints, answer)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Essay evaluation failed", e)
            "Avaliação automática offline: compara a tua resposta com os pontos-chave ($expectedPoints)."
        }
    }

    // Tutor Chat
    fun setPersona(persona: TutorPersona) {
        _selectedPersona.value = persona
    }

    fun setChatMode(mode: StudyChatMode) {
        _selectedChatMode.value = mode
    }

    fun sendChatMessage(text: String, attachedImageUri: Uri? = null) {
        if (text.isBlank() && attachedImageUri == null) return
        val promptText = text.ifBlank { "Analisa esta imagem/código e explica passo a passo." }
        val persona = _selectedPersona.value
        val mode = _selectedChatMode.value
        val manual = activeManual.value

        viewModelScope.launch {
            _isChatStreaming.value = true
            _streamingReply.value = ""
            _aiState.value = AiUiState.Idle
            try {
                val bitmap = attachedImageUri?.let { uri ->
                    withContext(Dispatchers.IO) {
                        DocumentImportHelper.decodeScaledBitmap(getApplication(), uri, maxDim = 1024)
                    }
                }
                val historyPairs = chatMessages.value.map { it.role to it.text }
                repo.insertChatMessage(manual?.id, "user", promptText, persona, mode)

                val summary = manual?.let { JsonPackCodec.decodeSummary(it.summaryJson) }
                val manualContext = manual?.let {
                    buildString {
                        appendLine("Manual: ${it.title} (${it.subject})")
                        appendLine(summary?.overview ?: it.rawContent)
                    }
                }

                val fullReply = repo.streamTutorReply(
                    persona = persona,
                    mode = mode,
                    activeManualContext = manualContext,
                    history = historyPairs,
                    userMessage = promptText,
                    attachedBitmap = bitmap,
                    customTutorNote = _customTutorNote.value
                ) { partial ->
                    _streamingReply.value = partial
                }

                if (fullReply.isNotBlank()) {
                    repo.insertChatMessage(manual?.id, "model", fullReply, persona, mode)
                    prefsRepo.addXpAndTouchStreak(deltaXp = 15, studyMinutes = 1)
                    pushProfileStatsToCloud()
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _aiState.value = AiUiState.Error("O Tutor demorou a responder. Tenta novamente.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat error", e)
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "Erro ao comunicar com o Tutor IA.")
            } finally {
                _streamingReply.value = ""
                _isChatStreaming.value = false
            }
        }
    }

    fun clearChat() {
        viewModelScope.launch { repo.clearChatHistory() }
    }

    // Daily Plan & YouTube
    fun refreshAdaptiveDailyPlan() {
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading("A criar plano diário e curadoria no YouTube...")
            try {
                val subjects = (manuals.value.map { it.subject } + schedules.value.map { it.subject })
                    .distinct()
                val mistakes = recentMistakes.value.map { "${it.subject}: ${it.topicHint}" }.distinct()
                val upcoming = deadlines.value.filter { !it.completed }.take(5).map { "${it.title} (${it.subject})" }
                val (goals, yt) = repo.generateDailyPlan(subjects, mistakes, upcoming)
                _dailyGoals.value = goals
                _customYoutube.value = yt
                _aiState.value = AiUiState.Idle
            } catch (e: TimeoutCancellationException) {
                _aiState.value = AiUiState.Error("Tempo esgotado ao gerar plano diário.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Daily plan failed", e)
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "Erro ao gerar plano diário.")
            }
        }
    }

    fun toggleDailyGoal(title: String) {
        val current = _completedGoalTitles.value.toMutableSet()
        if (!current.add(title)) {
            current.remove(title)
        } else {
            viewModelScope.launch {
                prefsRepo.addXpAndTouchStreak(deltaXp = 20)
                pushProfileStatsToCloud()
            }
        }
        _completedGoalTitles.value = current
    }

    // Schedule & Deadlines
    fun addSchedule(
        subject: String,
        room: String,
        professor: String,
        dayOfWeek: Int,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        lastTopics: String,
        notifyBefore: Int
    ) {
        viewModelScope.launch {
            val entity = ScheduleEntity(
                subject = subject,
                room = room,
                professor = professor,
                dayOfWeek = dayOfWeek,
                startHour = startHour,
                startMinute = startMinute,
                endHour = endHour,
                endMinute = endMinute,
                lastClassTopics = lastTopics,
                notifyBeforeMinutes = notifyBefore,
                notificationsEnabled = userPrefs.value.notificationsEnabled
            )
            val id = repo.saveSchedule(entity)
            val saved = entity.copy(id = id)
            if (userPrefs.value.notificationsEnabled) {
                NotificationHelper.scheduleClassReminder(getApplication(), saved)
            }
            if (currentUserId != null) {
                cloudSync?.pushSchedule(saved)
            }
        }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch {
            repo.deleteSchedule(id)
            if (currentUserId != null) {
                cloudSync?.deleteCloudSchedule(id)
            }
        }
    }

    fun sendTestClassNotification(schedule: ScheduleEntity) {
        NotificationHelper.showImmediateReminder(
            context = getApplication(),
            subject = schedule.subject,
            room = schedule.room,
            lastTopics = schedule.lastClassTopics,
            minutesBefore = schedule.notifyBeforeMinutes,
            notifId = (schedule.id.toInt() + 500)
        )
    }

    fun addDeadline(
        title: String,
        subject: String,
        type: String,
        daysFromNow: Int,
        difficulty: String
    ) {
        viewModelScope.launch {
            val due = System.currentTimeMillis() + daysFromNow.coerceAtLeast(0) * 24L * 60L * 60L * 1000L
            val entity = DeadlineEntity(
                title = title,
                subject = subject,
                type = type,
                dueTimestamp = due,
                difficulty = difficulty
            )
            val id = repo.saveDeadline(entity)
            if (currentUserId != null) {
                cloudSync?.pushDeadline(entity.copy(id = id))
            }
        }
    }

    fun toggleDeadline(item: DeadlineEntity) {
        viewModelScope.launch {
            val updated = repo.toggleDeadlineCompleted(item)
            if (currentUserId != null) {
                cloudSync?.pushDeadline(updated)
            }
        }
    }

    fun deleteDeadline(id: Long) {
        viewModelScope.launch {
            repo.deleteDeadline(id)
            if (currentUserId != null) {
                cloudSync?.deleteCloudDeadline(id)
            }
        }
    }

    // Pomodoro
    fun setPomodoroDuration(minutes: Int) {
        timerJob?.cancel()
        _pomodoroRunning.value = false
        _isBreakPhase.value = false
        _pomodoroWorkMinutes.value = minutes
        _pomodoroSecondsLeft.value = minutes * 60
    }

    fun togglePomodoro() {
        if (_pomodoroRunning.value) {
            timerJob?.cancel()
            _pomodoroRunning.value = false
        } else {
            _pomodoroRunning.value = true
            timerJob = viewModelScope.launch {
                while (_pomodoroSecondsLeft.value > 0 && _pomodoroRunning.value) {
                    delay(1000L)
                    _pomodoroSecondsLeft.value = _pomodoroSecondsLeft.value - 1
                }
                if (_pomodoroSecondsLeft.value == 0) {
                    onPomodoroPhaseComplete()
                }
            }
        }
    }

    fun resetPomodoro() {
        timerJob?.cancel()
        _pomodoroRunning.value = false
        _isBreakPhase.value = false
        _pomodoroSecondsLeft.value = _pomodoroWorkMinutes.value * 60
    }

    fun fetchPomodoroBreakTip() {
        viewModelScope.launch {
            try {
                val tip = repo.generatePomodoroTip(activeManual.value?.subject)
                _pomodoroAiTip.value = tip
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pomodoroAiTip.value = "Respira fundo, alonga o pescoço e bebe água antes de continuar!"
            }
        }
    }

    private suspend fun onPomodoroPhaseComplete() {
        _pomodoroRunning.value = false
        if (!_isBreakPhase.value) {
            prefsRepo.incrementPomodoros(_pomodoroWorkMinutes.value)
            pushProfileStatsToCloud()
            _isBreakPhase.value = true
            _pomodoroSecondsLeft.value = 5 * 60
            fetchPomodoroBreakTip()
        } else {
            _isBreakPhase.value = false
            _pomodoroSecondsLeft.value = _pomodoroWorkMinutes.value * 60
        }
    }

    // Settings
    fun setDarkMode(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setDarkMode(enabled)
        pushProfileStatsToCloud()
    }

    fun setOfflineEconomy(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setOfflineEconomyMode(enabled)
        pushProfileStatsToCloud()
    }

    fun setTtsSpeed(speed: Float) = viewModelScope.launch { prefsRepo.setTtsSpeed(speed) }
    fun setTtsLanguage(tag: String) = viewModelScope.launch { prefsRepo.setTtsLanguageTag(tag) }
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setNotificationsEnabled(enabled) }

    override fun onCleared() {
        ttsController.release()
        super.onCleared()
    }
}
