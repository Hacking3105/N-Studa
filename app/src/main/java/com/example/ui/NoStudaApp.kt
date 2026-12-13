package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.CloudSyncRepository
import com.example.domain.ManualSourceType
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutFromGoogle
import com.example.ui.components.AiStatusBanner
import com.example.ui.components.ImportManualSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.PracticeScreen
import com.example.ui.screens.SchedulePomodoroScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudyScreen
import com.example.ui.screens.TutorChatScreen
import com.example.ui.theme.NoStudaTheme
import com.example.util.DocumentImportHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import java.io.File

const val ROUTE_HOME = "home"
const val ROUTE_STUDY = "study"
const val ROUTE_PRACTICE = "practice"
const val ROUTE_CHAT = "chat"
const val ROUTE_SCHEDULE = "schedule"
const val ROUTE_SETTINGS = "settings"

private data class TopTabItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopTabs = listOf(
    TopTabItem(ROUTE_HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    TopTabItem(ROUTE_STUDY, R.string.nav_study, Icons.Rounded.AutoStories, Icons.Outlined.AutoStories),
    TopTabItem(ROUTE_PRACTICE, R.string.nav_practice, Icons.Rounded.Psychology, Icons.Outlined.Psychology),
    TopTabItem(ROUTE_CHAT, R.string.nav_chat, Icons.Rounded.SmartToy, Icons.Outlined.SmartToy),
    TopTabItem(ROUTE_SCHEDULE, R.string.nav_schedule, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth)
)

@Composable
fun NoStudaApp() {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { UserPreferencesRepository(context) }

    val authStateFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authStateFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    val continueWithoutLogin by prefsRepo.continueWithoutLoginFlow.collectAsStateWithLifecycle(initialValue = null)

    when {
        currentUser == null && continueWithoutLogin == null -> {
            NoStudaTheme(darkTheme = true) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
        currentUser == null && continueWithoutLogin == false -> {
            NoStudaTheme(darkTheme = true) {
                AuthScreen(
                    onAuthSuccess = {
                        scope.launch { prefsRepo.setContinueWithoutLogin(false) }
                    },
                    onContinueWithoutLogin = {
                        scope.launch { prefsRepo.setContinueWithoutLogin(true) }
                    }
                )
            }
        }
        else -> {
            val uid = currentUser?.uid
            val databaseId = remember(context) { context.getString(R.string.firestore_database_id) }
            val cloudSync = remember(uid, databaseId) {
                if (uid != null) CloudSyncRepository(FirebaseFirestore.getInstance(databaseId)) else null
            }

            key(uid ?: "offline_guest") {
                val vm: MainViewModel = viewModel(
                    key = uid ?: "offline_guest",
                    factory = MainViewModel.provideFactory(app, uid, cloudSync)
                )
                AuthenticatedOrGuestShell(
                    viewModel = vm,
                    currentUser = currentUser,
                    onConnectGoogleSuccess = {
                        scope.launch { prefsRepo.setContinueWithoutLogin(false) }
                    },
                    onSignOutComplete = {
                        scope.launch { prefsRepo.setContinueWithoutLogin(false) }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedOrGuestShell(
    viewModel: MainViewModel,
    currentUser: FirebaseUser?,
    onConnectGoogleSuccess: () -> Unit,
    onSignOutComplete: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME

    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val manuals by viewModel.manuals.collectAsStateWithLifecycle()
    val activeManual by viewModel.activeManual.collectAsStateWithLifecycle()
    val flashcards by viewModel.activeFlashcards.collectAsStateWithLifecycle()
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val deadlines by viewModel.deadlines.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val selectedPersona by viewModel.selectedPersona.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedChatMode.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isChatStreaming by viewModel.isChatStreaming.collectAsStateWithLifecycle()
    val dailyGoals by viewModel.dailyGoals.collectAsStateWithLifecycle()
    val completedGoals by viewModel.completedGoalTitles.collectAsStateWithLifecycle()
    val customYoutube by viewModel.customYoutube.collectAsStateWithLifecycle()

    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val customTutorNote by viewModel.customTutorNote.collectAsStateWithLifecycle()
    val upgradeNotes by viewModel.upgradeNotes.collectAsStateWithLifecycle()
    val releaseInfo by viewModel.releaseInfo.collectAsStateWithLifecycle()
    val isCheckingRelease by viewModel.isCheckingRelease.collectAsStateWithLifecycle()
    val releaseCheckStatus by viewModel.releaseCheckStatus.collectAsStateWithLifecycle()

    val pomodoroWorkMinutes by viewModel.pomodoroWorkMinutes.collectAsStateWithLifecycle()
    val pomodoroSecondsLeft by viewModel.pomodoroSecondsLeft.collectAsStateWithLifecycle()
    val pomodoroRunning by viewModel.pomodoroRunning.collectAsStateWithLifecycle()
    val isBreakPhase by viewModel.isBreakPhase.collectAsStateWithLifecycle()
    val pomodoroAiTip by viewModel.pomodoroAiTip.collectAsStateWithLifecycle()

    var showImportSheet by remember { mutableStateOf(false) }
    var scheduleInitialSubTab by remember { mutableIntStateOf(0) }

    var pendingTitle by remember { mutableStateOf("") }
    var pendingSubject by remember { mutableStateOf("") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importManualFromUri(uri, ManualSourceType.PDF, pendingTitle, pendingSubject)
        }
    }

    val txtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importManualFromUri(uri, ManualSourceType.TXT, pendingTitle, pendingSubject)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importManualFromUri(uri, ManualSourceType.IMAGE, pendingTitle, pendingSubject)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            val bmp = DocumentImportHelper.decodeScaledBitmap(context, uri)
            if (bmp != null) {
                viewModel.importOcrBitmap(bmp, pendingTitle, pendingSubject)
            }
        }
    }

    fun launchCameraCapture() {
        val dir = File(context.cacheDir, "ocr").apply { mkdirs() }
        val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            Toast.makeText(context, "Permissão de câmara necessária para Scanner OCR.", Toast.LENGTH_SHORT).show()
        }
    }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    NoStudaTheme(darkTheme = userPrefs.darkMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 840.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = if (currentRoute == ROUTE_SETTINGS) {
                                    stringResource(R.string.nav_settings)
                                } else {
                                    stringResource(R.string.app_name)
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        navigationIcon = {
                            if (currentRoute == ROUTE_SETTINGS) {
                                IconButton(
                                    onClick = { navController.popBackStack() },
                                    modifier = Modifier.testTag("settings_back_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                                }
                            }
                        },
                        actions = {
                            if (currentRoute != ROUTE_SETTINGS) {
                                IconButton(
                                    onClick = {
                                        scheduleInitialSubTab = 2
                                        navigateTopTab(ROUTE_SCHEDULE)
                                    },
                                    modifier = Modifier.testTag("topbar_pomodoro_btn")
                                ) {
                                    Icon(Icons.Rounded.Timer, contentDescription = "Abrir Pomodoro")
                                }
                                IconButton(
                                    onClick = { navController.navigate(ROUTE_SETTINGS) },
                                    modifier = Modifier.testTag("topbar_settings_btn")
                                ) {
                                    Icon(Icons.Rounded.Settings, contentDescription = "Definições")
                                }
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                bottomBar = {
                    if (!isExpanded && currentRoute != ROUTE_SETTINGS) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            TopTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                val label = stringResource(tab.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab.route == ROUTE_SCHEDULE) scheduleInitialSubTab = 0
                                        navigateTopTab(tab.route)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_tab_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isExpanded && currentRoute != ROUTE_SETTINGS) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            TopTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                val label = stringResource(tab.labelRes)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab.route == ROUTE_SCHEDULE) scheduleInitialSubTab = 0
                                        navigateTopTab(tab.route)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        AiStatusBanner(
                            aiState = aiState,
                            onDismissError = viewModel::clearAiError
                        )

                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HOME,
                            modifier = Modifier.weight(1f)
                        ) {
                            composable(ROUTE_HOME) {
                                HomeDashboardScreen(
                                    prefs = userPrefs,
                                    manuals = manuals,
                                    activeManual = activeManual,
                                    dailyGoals = dailyGoals,
                                    completedGoals = completedGoals,
                                    customYoutube = customYoutube,
                                    onSelectManual = viewModel::selectManual,
                                    onDeleteManual = viewModel::deleteManual,
                                    onOpenImport = { showImportSheet = true },
                                    onOpenStudyTab = { navigateTopTab(ROUTE_STUDY) },
                                    onOpenPracticeTab = { navigateTopTab(ROUTE_PRACTICE) },
                                    onOpenPomodoro = {
                                        scheduleInitialSubTab = 2
                                        navigateTopTab(ROUTE_SCHEDULE)
                                    },
                                    onRefreshDailyPlan = viewModel::refreshAdaptiveDailyPlan,
                                    onToggleGoal = viewModel::toggleDailyGoal
                                )
                            }

                            composable(ROUTE_STUDY) {
                                StudyScreen(
                                    manuals = manuals,
                                    activeManual = activeManual,
                                    flashcards = flashcards,
                                    ttsController = viewModel.ttsController,
                                    ttsState = ttsState,
                                    ttsSpeed = userPrefs.ttsSpeed,
                                    onSpeedChange = viewModel::setTtsSpeed,
                                    onSelectManual = viewModel::selectManual,
                                    onOpenImport = { showImportSheet = true },
                                    onReviewFlashcard = viewModel::reviewFlashcard
                                )
                            }

                            composable(ROUTE_PRACTICE) {
                                PracticeScreen(
                                    manuals = manuals,
                                    activeManual = activeManual,
                                    onSelectManual = viewModel::selectManual,
                                    onOpenImport = { showImportSheet = true },
                                    onRegenerateQuiz = viewModel::regenerateQuiz,
                                    onQuizCompleted = viewModel::recordQuizCompletion,
                                    onRecordMistake = viewModel::recordQuizMistake,
                                    onEvaluateEssay = viewModel::evaluateEssay
                                )
                            }

                            composable(ROUTE_CHAT) {
                                TutorChatScreen(
                                    activeManual = activeManual,
                                    messages = chatMessages,
                                    selectedPersona = selectedPersona,
                                    selectedMode = selectedMode,
                                    streamingReply = streamingReply,
                                    isStreaming = isChatStreaming,
                                    onSelectPersona = viewModel::setPersona,
                                    onSelectMode = viewModel::setChatMode,
                                    onSendMessage = viewModel::sendChatMessage,
                                    onClearChat = viewModel::clearChat
                                )
                            }

                            composable(ROUTE_SCHEDULE) {
                                SchedulePomodoroScreen(
                                    initialSubTab = scheduleInitialSubTab,
                                    schedules = schedules,
                                    deadlines = deadlines,
                                    pomodoroWorkMinutes = pomodoroWorkMinutes,
                                    pomodoroSecondsLeft = pomodoroSecondsLeft,
                                    pomodoroRunning = pomodoroRunning,
                                    isBreakPhase = isBreakPhase,
                                    pomodoroAiTip = pomodoroAiTip,
                                    onAddSchedule = viewModel::addSchedule,
                                    onDeleteSchedule = viewModel::deleteSchedule,
                                    onTestNotification = viewModel::sendTestClassNotification,
                                    onAddDeadline = viewModel::addDeadline,
                                    onToggleDeadline = viewModel::toggleDeadline,
                                    onDeleteDeadline = viewModel::deleteDeadline,
                                    onSetPomodoroDuration = viewModel::setPomodoroDuration,
                                    onTogglePomodoro = viewModel::togglePomodoro,
                                    onResetPomodoro = viewModel::resetPomodoro,
                                    onRequestBreakTip = viewModel::fetchPomodoroBreakTip
                                )
                            }

                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    prefs = userPrefs,
                                    currentUserId = currentUser?.uid,
                                    userDisplayName = currentUser?.displayName,
                                    userEmail = currentUser?.email,
                                    isSyncing = isSyncing,
                                    cloudSyncStatus = cloudSyncStatus,
                                    customTutorNote = customTutorNote,
                                    upgradeNotes = upgradeNotes,
                                    releaseInfo = releaseInfo,
                                    isCheckingRelease = isCheckingRelease,
                                    releaseCheckStatus = releaseCheckStatus,
                                    onCheckReleaseUpdate = { viewModel.checkForAppDistributionUpdate(manual = true) },
                                    onSyncNow = viewModel::syncNow,
                                    onConnectGoogleSuccess = onConnectGoogleSuccess,
                                    onSignOut = {
                                        signOutFromGoogle(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onSignOutComplete = onSignOutComplete
                                        )
                                    },
                                    onSaveCustomTutorNote = viewModel::updateCustomTutorNote,
                                    onSaveUpgradePrompt = viewModel::saveUpgradePromptToCloud,
                                    onBuildFormattedUpgradePrompt = viewModel::buildFormattedUpgradePrompt,
                                    onToggleDarkMode = viewModel::setDarkMode,
                                    onToggleOfflineEconomy = viewModel::setOfflineEconomy,
                                    onToggleNotifications = viewModel::setNotificationsEnabled,
                                    onChangeTtsSpeed = viewModel::setTtsSpeed,
                                    onChangeTtsLanguage = viewModel::setTtsLanguage
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showImportSheet) {
            ImportManualSheet(
                onDismiss = { showImportSheet = false },
                onPickPdf = { title, subject ->
                    pendingTitle = title
                    pendingSubject = subject
                    pdfLauncher.launch(arrayOf("application/pdf"))
                },
                onPickTxt = { title, subject ->
                    pendingTitle = title
                    pendingSubject = subject
                    txtLauncher.launch(arrayOf("text/plain"))
                },
                onPickImage = { title, subject ->
                    pendingTitle = title
                    pendingSubject = subject
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onCaptureCamera = { title, subject ->
                    pendingTitle = title
                    pendingSubject = subject
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        launchCameraCapture()
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                onSubmitTextNote = { title, subject, content ->
                    viewModel.importManualFromText(title, subject, content)
                }
            )
        }
    }
}
