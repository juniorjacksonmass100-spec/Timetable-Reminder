package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cloud.CloudSyncClient
import com.example.cloud.TimetableSyncWorker
import com.example.data.AppReleaseCatalog
import com.example.data.FreeVenuesFinder
import com.example.data.ScheduleStateHelper
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.notification.AlarmScheduler
import com.example.notification.NotificationHelper
import com.example.data.model.LibraryDocumentEntity
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.AdaptiveNavigationShell
import com.example.ui.components.AppUpdatesDialog
import com.example.ui.components.CampusNewsBottomSheet
import com.example.ui.components.ChangePasswordDialog
import com.example.ui.components.DailyStreakCelebrationDialog
import com.example.ui.components.DailyWelcomeOverlay
import com.example.ui.components.DailyWelcomePrefs
import com.example.ui.components.FreeVenuesDialog
import com.example.ui.components.LectureCheckInDialog
import com.example.ui.components.PdfViewerDialog
import com.example.ui.components.ReportErrorDialog
import com.example.ui.components.StatusUpdatesCategoryDialog
import com.example.ui.components.StudySyncBackground
import com.example.ui.components.rememberStatusUpdatesState
import com.example.ui.screens.*
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.StudySyncTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : FragmentActivity() {

    private var latestIntentState by mutableStateOf<Intent?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        latestIntentState = intent
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_MyApplication)
        super.onCreate(savedInstanceState)
        latestIntentState = intent
        enableEdgeToEdge()

        NotificationHelper.createNotificationChannels(this)

        TimetableSyncWorker.schedulePeriodicSync(applicationContext)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AlarmScheduler.rescheduleAll(applicationContext)
            } catch (_: Throwable) {
            }
        }

        setContent {
            val viewModel: MainViewModel = viewModel()
            val palette by viewModel.activePalette.collectAsState()
            val profile by viewModel.userProfile.collectAsState()
            val isProfileLoaded by viewModel.isProfileLoaded.collectAsState()
            val currentScreen by viewModel.currentScreen.collectAsState()
            val showAdminPortal by viewModel.showAdminPortal.collectAsState()
            val adminOpenResetsTab by viewModel.adminOpenResetsTab.collectAsState()
            val adminOpenSubmissionsTab by viewModel.adminOpenSubmissionsTab.collectAsState()
            val availableUpdate by viewModel.availableUpdate.collectAsState()
            val latestUpdateCandidate by viewModel.latestUpdateCandidate.collectAsState()
            val appReleases by viewModel.appReleases.collectAsState()
            val pendingCheckIn by viewModel.pendingLectureCheckIn.collectAsState()
            val pendingStreakCelebration by viewModel.pendingStreakCelebration.collectAsState()
            val assignments by viewModel.allAssignments.collectAsState()
            val announcements by viewModel.activeAnnouncements.collectAsState()
            val focusState by viewModel.focusUiState.collectAsState()
            val timetables by viewModel.allTimetables.collectAsState()
            val programs by viewModel.allPrograms.collectAsState()
            val ifmVenuesState by viewModel.ifmVenuesState.collectAsState()
            val isSyncing by viewModel.isSyncing.collectAsState()
            val category by viewModel.currentCategory.collectAsState()
            val userNickname by viewModel.userNickname.collectAsState()
            val showOnboardingWizard by viewModel.showOnboardingWizard.collectAsState()
            val focusSessions by viewModel.allFocusSessions.collectAsState()
            val habitLogs by viewModel.allHabitLogs.collectAsState()
            val appStreakState by viewModel.appStreakState.collectAsState()
            val currentIntent = latestIntentState

            val appStrings = remember(profile.language) { stringsFor(profile.language) }
            val isSw = appStrings.languageCode == "sw"

            LaunchedEffect(palette.isDark) {
                val controller = WindowInsetsControllerCompat(window, window.decorView)
                controller.isAppearanceLightStatusBars = !palette.isDark
                controller.isAppearanceLightNavigationBars = !palette.isDark
            }

            var showMoreStatusUpdates by remember { mutableStateOf(false) }
            var showMoreNewsSheet by remember { mutableStateOf(false) }
            var showMoreFreeVenues by remember { mutableStateOf(false) }
            var showMoreReportError by remember { mutableStateOf(false) }
            var showMoreAppUpdates by remember { mutableStateOf(false) }

            // External PDF viewer state (strictly local import when opened via ACTION_VIEW)
            var externalPdfToOpen by remember { mutableStateOf<LibraryDocumentEntity?>(null) }
            var lastHandledPdfUri by remember { mutableStateOf<String?>(null) }

            // Password recovery deep link token (from Gmail reset link studysync://reset-password#access_token=...)
            var recoveryAccessToken by remember { mutableStateOf<String?>(null) }

            // Full-screen daily welcome overlay (once per calendar day)
            var showDailyWelcome by remember {
                mutableStateOf(DailyWelcomePrefs.shouldShowToday(this@MainActivity))
            }
            // Weekly Progress Check-In dialog (Sunday, or Monday catch-up if missed)
            var showWeeklyCheckIn by remember {
                mutableStateOf(com.example.data.UserExperiencePrefs.shouldShowWeeklyCheckInNow(this@MainActivity))
            }

            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDailyStates()
                viewModel.checkAdminPasswordResetAlerts(this@MainActivity)
                viewModel.checkAdminLibrarySubmissionAlerts(this@MainActivity)
            }

            LaunchedEffect(profile.isLoggedIn, profile.role, profile.accessToken) {
                if (profile.isLoggedIn && profile.role == "admin" && profile.accessToken.isNotBlank()) {
                    viewModel.checkAdminPasswordResetAlerts(this@MainActivity)
                    viewModel.checkAdminLibrarySubmissionAlerts(this@MainActivity)
                }
            }

            val requireSecureWindow = (isProfileLoaded && profile.isLoggedIn && currentScreen == AppScreen.DIARY) || showAdminPortal
            DisposableEffect(requireSecureWindow) {
                if (requireSecureWindow) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { _ -> }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            LaunchedEffect(currentIntent) {
                val action = currentIntent?.action
                when (action) {
                    com.example.receiver.NotificationActionReceiver.ACTION_FOCUS_PAUSE,
                    com.example.receiver.NotificationActionReceiver.ACTION_FOCUS_RESUME,
                    com.example.receiver.NotificationActionReceiver.ACTION_FOCUS_STOP -> {
                        viewModel.refreshFocusStateFromPrefs()
                        currentIntent?.action = null
                        latestIntentState = null
                    }
                }

                val courseName = currentIntent?.getStringExtra(NotificationHelper.EXTRA_CHECKIN_COURSE_NAME)
                if (!courseName.isNullOrBlank()) {
                    val courseCode = currentIntent.getStringExtra(NotificationHelper.EXTRA_CHECKIN_COURSE_CODE).orEmpty()
                    val sessionType = currentIntent.getStringExtra(NotificationHelper.EXTRA_CHECKIN_SESSION_TYPE) ?: "Lecture"
                    viewModel.openLectureCheckIn(
                        courseCode = courseCode,
                        courseName = courseName,
                        sessionType = sessionType
                    )
                    currentIntent.removeExtra(NotificationHelper.EXTRA_CHECKIN_COURSE_NAME)
                    latestIntentState = null
                }

                if (currentIntent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_NEWS, false) == true) {
                    viewModel.navigateTo(AppScreen.DASHBOARD)
                    viewModel.requestOpenNewsSheet()
                    currentIntent.removeExtra(NotificationHelper.EXTRA_OPEN_NEWS)
                    latestIntentState = null
                }

                if (currentIntent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_ASSIGNMENTS, false) == true) {
                    viewModel.navigateTo(AppScreen.ASSIGNMENTS)
                    currentIntent.removeExtra(NotificationHelper.EXTRA_OPEN_ASSIGNMENTS)
                    latestIntentState = null
                }

                if (currentIntent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_REMINDERS, false) == true) {
                    viewModel.navigateTo(AppScreen.REMINDERS)
                    currentIntent.removeExtra(NotificationHelper.EXTRA_OPEN_REMINDERS)
                    latestIntentState = null
                }

                if (currentIntent?.getBooleanExtra(com.example.widget.WidgetRefreshHelper.EXTRA_OPEN_FOCUS, false) == true) {
                    viewModel.navigateTo(AppScreen.FOCUS)
                    currentIntent.removeExtra(com.example.widget.WidgetRefreshHelper.EXTRA_OPEN_FOCUS)
                    latestIntentState = null
                }

                if (currentIntent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_SMART_PLAN, false) == true) {
                    viewModel.navigateTo(AppScreen.SMART_PLAN)
                    currentIntent.removeExtra(NotificationHelper.EXTRA_OPEN_SMART_PLAN)
                    latestIntentState = null
                }

                if (currentIntent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_ADMIN_RESETS, false) == true) {
                    viewModel.openAdminPortal(openResetsTab = true)
                    currentIntent.removeExtra(NotificationHelper.EXTRA_OPEN_ADMIN_RESETS)
                    latestIntentState = null
                }

                if (currentIntent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_ADMIN_SUBMISSIONS, false) == true) {
                    viewModel.openAdminPortal(openSubmissionsTab = true)
                    currentIntent.removeExtra(NotificationHelper.EXTRA_OPEN_ADMIN_SUBMISSIONS)
                    latestIntentState = null
                }

                // Handle Gmail password recovery deep link (studysync://reset-password#access_token=...)
                val recoveryUri = currentIntent?.data
                if (currentIntent?.action == Intent.ACTION_VIEW &&
                    recoveryUri != null &&
                    recoveryUri.scheme.equals("studysync", ignoreCase = true) &&
                    recoveryUri.host.equals("reset-password", ignoreCase = true)
                ) {
                    val rawParams = (recoveryUri.fragment ?: recoveryUri.query).orEmpty()
                    val tokenParam = rawParams.split("&")
                        .firstOrNull { it.startsWith("access_token=") }
                        ?.substringAfter("access_token=")
                        ?.takeIf { it.isNotBlank() }
                    if (tokenParam != null) {
                        recoveryAccessToken = Uri.decode(tokenParam)
                    } else {
                        Toast.makeText(
                            this@MainActivity,
                            "Reset link expired or incomplete. Please request a new reset email.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    currentIntent.action = null
                    currentIntent.data = null
                    latestIntentState = null
                }

                // Handle external PDF opens (WPS-like "Open with Timetable Reminder")
                val intentUri = currentIntent?.data
                val isPdfViewIntent = currentIntent?.action == Intent.ACTION_VIEW &&
                    intentUri != null && (
                    currentIntent.type?.equals("application/pdf", ignoreCase = true) == true ||
                        intentUri.toString().lowercase(Locale.US).endsWith(".pdf")
                    )
                if (isPdfViewIntent && intentUri != null) {
                    val uriKey = intentUri.toString()
                    if (uriKey != lastHandledPdfUri) {
                        lastHandledPdfUri = uriKey
                        currentIntent.action = null
                        currentIntent.data = null
                        latestIntentState = null
                        viewModel.importLocalPdf(
                            uri = intentUri,
                            category = LibraryDocumentEntity.CATEGORY_NOTES,
                            courseCode = ""
                        ) { res ->
                            res.onSuccess { importedDoc ->
                                externalPdfToOpen = importedDoc
                            }.onFailure { err ->
                                Toast.makeText(
                                    this@MainActivity,
                                    err.message ?: "Could not open this PDF file.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }
            }

            CompositionLocalProvider(LocalAppStrings provides appStrings) {
                StudySyncTheme(
                    palette = palette,
                    reducedMotion = profile.reducedMotion
                ) {
                    val perf = LocalDevicePerformance.current
                    val pendingAssignmentsCount = remember(assignments) {
                        assignments.count { !it.isCompleted }
                    }
                    val hasAppUpdateAvailable = remember(appReleases, latestUpdateCandidate, availableUpdate) {
                        val newestRemoteCode = maxOf(
                            latestUpdateCandidate?.latestAppVersion ?: 0,
                            availableUpdate?.latestAppVersion ?: 0,
                            appReleases.firstOrNull()?.versionCode ?: 0
                        )
                        newestRemoteCode > BuildConfig.VERSION_CODE
                    }
                    val isIfmUser = remember(profile.university) {
                        FreeVenuesFinder.isSupportedForUniversity(profile.university)
                    }
                    val currentDayOfWeek = remember(category) {
                        ScheduleStateHelper.calendarDayToIsoDay(Calendar.getInstance().get(Calendar.DAY_OF_WEEK))
                    }
                    val todayTimetables = remember(timetables, currentDayOfWeek) {
                        ScheduleStateHelper.filterUpcomingTimetables(timetables)
                            .filter { it.dayOfWeek == currentDayOfWeek && it.isEnabled }
                            .sortedBy { it.startTime }
                    }
                    val currentTimeStr = remember(category) {
                        SimpleDateFormat("HH:mm", Locale.US).format(Date())
                    }
                    val statusUpdatesState = rememberStatusUpdatesState(
                        announcements = announcements,
                        todayClasses = todayTimetables,
                        currentTimeStr = currentTimeStr,
                        universityLabel = profile.university,
                        onMarkAnnouncementRead = { announcementId ->
                            viewModel.markAnnouncementRead(announcementId)
                        }
                    )

                    StudySyncBackground(profile = profile) {
                        if (!isProfileLoaded) {
                            AppLaunchSplash(contentDescription = appStrings.appName)
                        } else if (!profile.isLoggedIn) {
                            AuthScreen(
                                viewModel = viewModel,
                                onRequestAdminPortal = { viewModel.openAdminPortal() }
                            )
                        } else {
                            val rootHaptics = com.example.ui.theme.rememberAppHaptics()
                            BackHandler(enabled = currentScreen != AppScreen.DASHBOARD) {
                                rootHaptics.back()
                                viewModel.navigateTo(AppScreen.DASHBOARD)
                            }

                            Scaffold(
                                containerColor = Color.Transparent
                            ) { _ ->
                                AdaptiveNavigationShell(
                                    currentScreen = currentScreen,
                                    pendingAssignmentsCount = pendingAssignmentsCount,
                                    unreadStatusCount = statusUpdatesState.unreadCount,
                                    isFocusActive = focusState.isRunning || focusState.isPaused,
                                    hasAppUpdateAvailable = hasAppUpdateAvailable,
                                    isIfmUser = isIfmUser,
                                    onNavigate = { viewModel.navigateTo(it) },
                                    onOpenStatusUpdates = { showMoreStatusUpdates = true },
                                    onOpenFreeVenues = { showMoreFreeVenues = true },
                                    onInviteClassmates = {
                                        val shareText = AppReleaseCatalog.buildInviteShareText(profile.stream, isSw)
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, appStrings.appName)
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        startActivity(Intent.createChooser(shareIntent, appStrings.inviteClassmatesTitle))
                                    },
                                    onOpenReportError = { showMoreReportError = true },
                                    onOpenAppUpdates = { showMoreAppUpdates = true },
                                    announcements = announcements,
                                    isSw = isSw,
                                    todayClassesCount = todayTimetables.size
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        val dur = perf.transitionDurationMs
                                        AnimatedContent(
                                            targetState = currentScreen,
                                            transitionSpec = {
                                                if (perf.reducedMotion || perf.isLowEndDevice) {
                                                    fadeIn(animationSpec = tween(dur, easing = FastOutSlowInEasing)) togetherWith
                                                        fadeOut(animationSpec = tween((dur * 0.65f).toInt().coerceAtLeast(60)))
                                                } else {
                                                    (fadeIn(animationSpec = tween(dur, easing = FastOutSlowInEasing)) +
                                                        scaleIn(
                                                            initialScale = 0.98f,
                                                            animationSpec = tween(dur, easing = FastOutSlowInEasing)
                                                        )) togetherWith
                                                        fadeOut(animationSpec = tween((dur * 0.6f).toInt().coerceAtLeast(80)))
                                                }
                                            },
                                            label = "screen_transition"
                                        ) { screen ->
                                            when (screen) {
                                                AppScreen.DASHBOARD -> DashboardScreen(viewModel = viewModel)
                                                AppScreen.FOCUS -> FocusScreen(viewModel = viewModel)
                                                AppScreen.TIMETABLE -> TimetableScreen(viewModel = viewModel)
                                                AppScreen.ASSIGNMENTS -> AssignmentsScreen(viewModel = viewModel)
                                                AppScreen.REMINDERS -> RemindersScreen(viewModel = viewModel)
                                                AppScreen.ROUTINE -> RoutineScreen(viewModel = viewModel)
                                                AppScreen.CALENDAR -> CalendarScreen(viewModel = viewModel)
                                                AppScreen.LIBRARY -> LibraryScreen(viewModel = viewModel)
                                                AppScreen.NOTES -> NotesScreen(viewModel = viewModel)
                                                AppScreen.GOALS -> GoalsScreen(viewModel = viewModel)
                                                AppScreen.DIARY -> DiaryScreen(viewModel = viewModel)
                                                AppScreen.HABITS -> HabitsScreen(viewModel = viewModel)
                                                AppScreen.SMART_PLAN -> SmartPlanScreen(viewModel = viewModel)
                                                AppScreen.ACHIEVEMENTS -> AchievementsScreen(viewModel = viewModel)
                                                AppScreen.PROGRESS -> ProgressScreen(viewModel = viewModel)
                                                AppScreen.GPA_TRACKER -> GpaTrackerScreen(viewModel = viewModel)
                                                AppScreen.PERSONALISATION -> PersonalisationScreen(viewModel = viewModel)
                                                AppScreen.SETTINGS -> SettingsScreen(viewModel = viewModel)
                                            }
                                        }

                                        val portalActive by viewModel.smartPlanPortalActive.collectAsState()
                                        val portalOriginPair by viewModel.smartPlanPortalOrigin.collectAsState()
                                        if (portalActive && currentScreen == AppScreen.SMART_PLAN) {
                                            com.example.ui.components.SmartPlanPortalOverlay(
                                                launchOrigin = portalOriginPair?.let { pair ->
                                                    androidx.compose.ui.geometry.Offset(pair.first, pair.second)
                                                },
                                                reducedMotion = profile.reducedMotion,
                                                onFinished = { viewModel.consumeSmartPlanPortal() }
                                            )
                                        }
                                    }
                                }
                            }

                            if (showMoreStatusUpdates) {
                                StatusUpdatesCategoryDialog(
                                    state = statusUpdatesState,
                                    hasAppUpdateAvailable = hasAppUpdateAvailable,
                                    reducedMotion = profile.reducedMotion,
                                    onMarkAllAnnouncementsRead = { viewModel.markAllAnnouncementsRead() },
                                    onOpenNewsSheet = {
                                        showMoreNewsSheet = true
                                        viewModel.markAllAnnouncementsRead()
                                    },
                                    onOpenAppUpdates = { showMoreAppUpdates = true },
                                    onOpenTimetable = { viewModel.navigateTo(AppScreen.TIMETABLE) },
                                    onDismiss = { showMoreStatusUpdates = false }
                                )
                            }

                            if (showMoreNewsSheet) {
                                CampusNewsBottomSheet(
                                    announcements = announcements,
                                    todayClasses = todayTimetables,
                                    currentTimeStr = currentTimeStr,
                                    streamName = profile.stream,
                                    onDismiss = { showMoreNewsSheet = false }
                                )
                            }

                            if (showMoreFreeVenues && isIfmUser) {
                                FreeVenuesDialog(
                                    university = profile.university,
                                    syncState = ifmVenuesState,
                                    isTimetableSuspended = profile.isTimetableSuspended,
                                    suspensionMessage = profile.timetableSuspensionMessage,
                                    onRefreshLive = { force -> viewModel.refreshIfmCampusVenues(force) },
                                    initialDayOfWeek = currentDayOfWeek,
                                    onDismiss = { showMoreFreeVenues = false }
                                )
                            }

                            if (showMoreReportError) {
                                ReportErrorDialog(
                                    profile = profile,
                                    onDismiss = { showMoreReportError = false }
                                )
                            }

                            if (showMoreAppUpdates) {
                                AppUpdatesDialog(
                                    releases = appReleases,
                                    availableUpdate = latestUpdateCandidate ?: availableUpdate,
                                    isChecking = isSyncing,
                                    onCheckNow = { viewModel.checkForUpdates(manual = true) },
                                    onDismiss = { showMoreAppUpdates = false }
                                )
                            }
                        }

                        if (showAdminPortal) {
                            AdminPortalDialog(
                                viewModel = viewModel,
                                openResetsInitially = adminOpenResetsTab,
                                openSubmissionsInitially = adminOpenSubmissionsTab,
                                onDismiss = { viewModel.closeAdminPortal() }
                            )
                        }

                        val activeRecoveryToken = recoveryAccessToken
                        if (activeRecoveryToken != null) {
                            ChangePasswordDialog(
                                titleOverride = if (isSw) "Weka Neno la Siri Jipya" else "Set New Password",
                                onSubmit = { newPwd ->
                                    CloudSyncClient.updateMyPassword(activeRecoveryToken, newPwd)
                                },
                                onSuccessClose = {
                                    recoveryAccessToken = null
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (isSw) "Neno la siri limewekwa! Sasa unaweza kuingia." else "Password updated! You can now sign in.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                },
                                onDismiss = { recoveryAccessToken = null }
                            )
                        }

                        pendingCheckIn?.let { target ->
                            LectureCheckInDialog(
                                target = target,
                                onDismiss = { viewModel.dismissLectureCheckIn() },
                                onSubmit = { rating, note ->
                                    viewModel.submitLectureCheckIn(rating = rating, note = note)
                                }
                            )
                        }

                        if (profile.isLoggedIn && pendingCheckIn == null && !showAdminPortal) {
                            pendingStreakCelebration?.let { streakOutcome ->
                                DailyStreakCelebrationDialog(
                                    outcome = streakOutcome,
                                    reducedMotion = profile.reducedMotion,
                                    onDismiss = { viewModel.dismissStreakCelebration() }
                                )
                            }
                        }

                        // Built-in PDF viewer when opened externally via ACTION_VIEW (SOURCE_LOCAL -> screenshots allowed)
                        val openExternalDoc = externalPdfToOpen
                        if (openExternalDoc != null) {
                            PdfViewerDialog(
                                document = openExternalDoc,
                                onPageChanged = { page -> viewModel.updateLibraryReadingProgress(openExternalDoc.id, page) },
                                onDismiss = { externalPdfToOpen = null }
                            )
                        }

                        // Post-signup animated personalization wizard (new accounts only)
                        val canShowWizard = showOnboardingWizard &&
                            isProfileLoaded &&
                            profile.isLoggedIn &&
                            !showAdminPortal &&
                            openExternalDoc == null
                        if (canShowWizard) {
                            com.example.ui.components.OnboardingWizardOverlay(
                                initialFullName = profile.name,
                                initialNickname = userNickname,
                                initialThemeStyle = profile.themeStyle,
                                reducedMotion = profile.reducedMotion,
                                onPreviewThemeStyle = { styleKey -> viewModel.setThemeStyle(styleKey) },
                                onComplete = { nick, styleKey, intention ->
                                    viewModel.completeOnboardingWizard(nick, styleKey, intention)
                                }
                            )
                        }

                        // Warm full-screen daily welcome shown once on the first open of a new calendar day
                        val canShowDailyWelcome = showDailyWelcome &&
                            !canShowWizard &&
                            isProfileLoaded &&
                            profile.isLoggedIn &&
                            !showAdminPortal &&
                            pendingCheckIn == null &&
                            pendingStreakCelebration == null &&
                            openExternalDoc == null
                        if (canShowDailyWelcome) {
                            LaunchedEffect(Unit) {
                                DailyWelcomePrefs.markShownToday(this@MainActivity)
                            }
                            DailyWelcomeOverlay(
                                studentName = profile.name,
                                streamLabel = profile.stream,
                                classesTodayCount = todayTimetables.size,
                                pendingTasksCount = pendingAssignmentsCount,
                                reducedMotion = profile.reducedMotion,
                                nickname = userNickname,
                                themeStyle = profile.themeStyle,
                                onDismiss = {
                                    DailyWelcomePrefs.markShownToday(this@MainActivity)
                                    showDailyWelcome = false
                                }
                            )
                        }

                        // Weekly Progress Check-In dialog (Sunday, or Monday catch-up if Sunday was missed)
                        val canShowWeeklyCheckIn = showWeeklyCheckIn &&
                            !canShowWizard &&
                            !canShowDailyWelcome &&
                            isProfileLoaded &&
                            profile.isLoggedIn &&
                            !showAdminPortal &&
                            pendingCheckIn == null &&
                            pendingStreakCelebration == null &&
                            openExternalDoc == null
                        if (canShowWeeklyCheckIn) {
                            val now = remember { System.currentTimeMillis() }
                            val isMondayCatchUp = remember {
                                java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.MONDAY
                            }
                            val weeklyStats = remember(focusSessions, assignments, habitLogs, appStreakState.currentStreak) {
                                val sevenDaysAgo = now - 7L * 24L * 3_600_000L
                                val recentFocus = focusSessions.filter { it.completedAtMillis >= sevenDaysAgo }
                                com.example.ui.components.WeeklyReviewStats(
                                    focusMinutes = recentFocus.sumOf { it.durationMinutes },
                                    focusSessions = recentFocus.size,
                                    completedTasks = assignments.count { it.isCompleted },
                                    habitCheckIns = habitLogs.count { !it.isDeleted && it.updatedAtMillis >= sevenDaysAgo },
                                    streakDays = appStreakState.currentStreak,
                                    isMondayCatchUp = isMondayCatchUp
                                )
                            }
                            LaunchedEffect(Unit) {
                                com.example.data.UserExperiencePrefs.markWeeklyCheckInShown(this@MainActivity)
                            }
                            com.example.ui.components.WeeklyProgressCheckInDialog(
                                nickname = userNickname.ifBlank { profile.name.trim().substringBefore(" ") },
                                stats = weeklyStats,
                                onOpenProgress = {
                                    com.example.data.UserExperiencePrefs.markWeeklyCheckInShown(this@MainActivity)
                                    showWeeklyCheckIn = false
                                    viewModel.navigateTo(AppScreen.PROGRESS)
                                },
                                onDismiss = {
                                    com.example.data.UserExperiencePrefs.markWeeklyCheckInShown(this@MainActivity)
                                    showWeeklyCheckIn = false
                                }
                            )
                        }

                        availableUpdate?.let { update ->
                            val isMandatoryMigration = update.minAppVersion > BuildConfig.VERSION_CODE
                            val matchingRelease = appReleases.firstOrNull { it.versionCode == update.latestAppVersion }
                            val versionLabel = matchingRelease?.versionName
                                ?.takeIf { it.isNotBlank() }
                                ?: update.latestAppVersion.toString()
                            val cleanReleaseSummary = matchingRelease?.changesSummary?.takeIf {
                                it.isNotBlank() &&
                                    !it.contains("DraftTHREE", ignoreCase = true) &&
                                    !it.contains("Draft 3", ignoreCase = true)
                            }
                            val cleanUpdateSummary = update.changeSummary.takeIf {
                                it.isNotBlank() &&
                                    !it.contains("DraftTHREE", ignoreCase = true) &&
                                    !it.contains("Draft 3", ignoreCase = true) &&
                                    !it.contains("Timetable (", ignoreCase = true)
                            }
                            AlertDialog(
                                onDismissRequest = {
                                    if (!isMandatoryMigration) viewModel.dismissUpdateDialog()
                                },
                                shape = RoundedCornerShape(AppRadii.xl),
                                containerColor = palette.surface,
                                properties = DialogProperties(
                                    dismissOnBackPress = !isMandatoryMigration,
                                    dismissOnClickOutside = !isMandatoryMigration
                                ),
                                title = {
                                    Text(
                                        text = if (isMandatoryMigration) {
                                            appStrings.playMigrationTitle
                                        } else {
                                            appStrings.updatesRecommendedTitle(versionLabel)
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary
                                    )
                                },
                                text = {
                                    Text(
                                        text = if (isMandatoryMigration) {
                                            appStrings.playMigrationBody
                                        } else {
                                            cleanReleaseSummary
                                                ?: cleanUpdateSummary
                                                ?: if (appStrings.languageCode == "sw") {
                                                    "Toleo jipya la Kumbusho la Ratiba linapatikana Google Play. Gusa Sasisha Sasa kusasisha au Baadaye kuendelea."
                                                } else {
                                                    "A new update for Timetable Reminder is available on Google Play. Tap Update Now to continue or Later to dismiss."
                                                }
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            val playUrl = AppReleaseCatalog.resolvePlayStoreUpdateUrl(update.updateUrl)
                                            val targetUri = if (playUrl == AppReleaseCatalog.PLAY_STORE_URL) {
                                                Uri.parse(AppReleaseCatalog.PLAY_MARKET_URI)
                                            } else {
                                                Uri.parse(playUrl)
                                            }
                                            try {
                                                startActivity(Intent(Intent.ACTION_VIEW, targetUri))
                                            } catch (_: Exception) {
                                                try {
                                                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(playUrl)))
                                                } catch (_: Exception) {}
                                            }
                                            if (!isMandatoryMigration) {
                                                viewModel.dismissUpdateDialog()
                                            }
                                        },
                                        shape = RoundedCornerShape(AppRadii.md),
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                                    ) {
                                        Text(
                                            text = if (isMandatoryMigration) {
                                                appStrings.playMigrationCta
                                            } else {
                                                appStrings.updatesUpdateNow
                                            },
                                            color = palette.onPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                },
                                dismissButton = if (!isMandatoryMigration) {
                                    {
                                        TextButton(onClick = { viewModel.dismissUpdateDialog() }) {
                                            Text(appStrings.updatesLater, color = palette.textSecondary)
                                        }
                                    }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppLaunchSplash(contentDescription: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(id = R.color.splash_navy)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_launcher_mark),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(112.dp)
        )
    }
}

