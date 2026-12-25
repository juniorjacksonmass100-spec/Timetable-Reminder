package com.example.ui

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.audio.SoundInfo
import com.example.audio.SoundPlayer
import com.example.cloud.CloudLibraryDocumentRow
import com.example.cloud.CloudSyncClient
import com.example.cloud.CloudVersionInfo
import com.example.cloud.RealtimeAnnouncementListener
import com.example.data.AppDatabase
import com.example.data.AppReleaseCatalog
import com.example.data.AppReleaseNote
import com.example.data.AppStreakPrefs
import com.example.data.AppStreakState
import com.example.data.AuthActionResult
import com.example.data.FocusSessionPrefs
import com.example.data.FreeVenuesFinder
import com.example.data.IfmVenuesSnapshot
import com.example.data.IfmVenuesSyncState
import com.example.data.Repository
import com.example.data.StreakVisitOutcome
import com.example.data.UniversityTimetablesCatalog
import com.example.data.model.*
import com.example.i18n.LanguagePrefs
import com.example.i18n.stringsFor
import com.example.notification.AlarmScheduler
import com.example.notification.NotificationHelper
import com.example.notification.SmartDailyWorker
import com.example.parser.OfflineTimetableParser
import com.example.parser.ParsedTimetableEntry
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppScreen(val title: String) {
    DASHBOARD("Home"),
    FOCUS("Focus Mode"),
    TIMETABLE("Timetable"),
    ASSIGNMENTS("Assignments"),
    REMINDERS("Reminders"),
    ROUTINE("My Routine"),
    CALENDAR("Calendar"),
    LIBRARY("Library"),
    NOTES("Notes"),
    GOALS("Goals"),
    DIARY("Diary"),
    HABITS("Habits"),
    SMART_PLAN("Smart Plan"),
    ACHIEVEMENTS("Achievements"),
    PROGRESS("Progress"),
    GPA_TRACKER("GPA Tracker"),
    PERSONALISATION("Personalisation"),
    SETTINGS("Settings")
}

data class FocusUiState(
    val durationMinutes: Int = 25,
    val modeLabel: String = "25m Pomodoro",
    val linkedCourseCode: String = "",
    val linkedCourseName: String = "",
    val soundMode: String = "CHIME", // "CHIME", "AMBIENT_AND_CHIME", "VIBRATE_ONLY"
    val ambientSoundKey: String = "sound_soft_piano",
    val chimeSoundKey: String = "sound_morning_chime",
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val remainingSeconds: Int = 25 * 60,
    val endEpochMillis: Long = 0L,
    val completedBannerMinutes: Int? = null,
    val showDndPermissionPrompt: Boolean = false
)

sealed class AuthUiState {
    data object Idle : AuthUiState()
    data class Loading(val message: String) : AuthUiState()
    data class Info(val message: String) : AuthUiState()
    data class Error(val message: String) : AuthUiState()
}

data class PendingLectureCheckIn(
    val courseCode: String,
    val courseName: String,
    val sessionType: String
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: Repository = Repository(
        AppDatabase.getInstance(application).appDao(),
        application
    )

    private val _currentScreen = MutableStateFlow(AppScreen.DASHBOARD)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _authUiState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val authUiState: StateFlow<AuthUiState> = _authUiState.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _availableUpdate = MutableStateFlow<CloudVersionInfo?>(null)
    val availableUpdate: StateFlow<CloudVersionInfo?> = _availableUpdate.asStateFlow()

    private val _latestUpdateCandidate = MutableStateFlow<CloudVersionInfo?>(null)
    val latestUpdateCandidate: StateFlow<CloudVersionInfo?> = _latestUpdateCandidate.asStateFlow()

    private val _appReleases = MutableStateFlow(
        AppReleaseCatalog.mergeReleases(CloudSyncClient.loadCachedAppReleases(application))
    )
    val appReleases: StateFlow<List<AppReleaseNote>> = _appReleases.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    private val _deleteAccountError = MutableStateFlow<String?>(null)
    val deleteAccountError: StateFlow<String?> = _deleteAccountError.asStateFlow()

    private val _focusUiState = MutableStateFlow(FocusUiState())
    val focusUiState: StateFlow<FocusUiState> = _focusUiState.asStateFlow()

    private var focusTickerJob: Job? = null

    private val _adminUsersRefreshTick = MutableStateFlow(0L)
    val adminUsersRefreshTick: StateFlow<Long> = _adminUsersRefreshTick.asStateFlow()

    private val _activeUsersCount = MutableStateFlow(0)
    val activeUsersCount: StateFlow<Int> = _activeUsersCount.asStateFlow()

    private val _showAdminPortal = MutableStateFlow(false)
    val showAdminPortal: StateFlow<Boolean> = _showAdminPortal.asStateFlow()

    private val _adminOpenResetsTab = MutableStateFlow(false)
    val adminOpenResetsTab: StateFlow<Boolean> = _adminOpenResetsTab.asStateFlow()

    private val _adminOpenSubmissionsTab = MutableStateFlow(false)
    val adminOpenSubmissionsTab: StateFlow<Boolean> = _adminOpenSubmissionsTab.asStateFlow()

    private val _pendingLectureCheckIn = MutableStateFlow<PendingLectureCheckIn?>(null)
    val pendingLectureCheckIn: StateFlow<PendingLectureCheckIn?> = _pendingLectureCheckIn.asStateFlow()

    private val _appStreakState = MutableStateFlow(AppStreakState())
    val appStreakState: StateFlow<AppStreakState> = _appStreakState.asStateFlow()

    private val _latestStreakOutcome = MutableStateFlow<StreakVisitOutcome?>(null)
    val latestStreakOutcome: StateFlow<StreakVisitOutcome?> = _latestStreakOutcome.asStateFlow()

    private val _pendingStreakCelebration = MutableStateFlow<StreakVisitOutcome?>(null)
    val pendingStreakCelebration: StateFlow<StreakVisitOutcome?> = _pendingStreakCelebration.asStateFlow()

    private val _openNewsSheetRequested = MutableStateFlow(false)
    val openNewsSheetRequested: StateFlow<Boolean> = _openNewsSheetRequested.asStateFlow()

    private val _assignmentsInitialFilter = MutableStateFlow<String?>(null)
    val assignmentsInitialFilter: StateFlow<String?> = _assignmentsInitialFilter.asStateFlow()

    private val _pendingTimetableDay = MutableStateFlow<Int?>(null)
    val pendingTimetableDay: StateFlow<Int?> = _pendingTimetableDay.asStateFlow()

    private val _pendingReminderFocusId = MutableStateFlow<Long?>(null)
    val pendingReminderFocusId: StateFlow<Long?> = _pendingReminderFocusId.asStateFlow()

    private val _pendingAssignmentFocusId = MutableStateFlow<Long?>(null)
    val pendingAssignmentFocusId: StateFlow<Long?> = _pendingAssignmentFocusId.asStateFlow()

    private val _ifmVenuesState = MutableStateFlow(IfmVenuesSyncState())
    val ifmVenuesState: StateFlow<IfmVenuesSyncState> = _ifmVenuesState.asStateFlow()

    private val _todayDateKey = MutableStateFlow(
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    )

    private val _isProfileLoaded = MutableStateFlow(false)
    val isProfileLoaded: StateFlow<Boolean> = _isProfileLoaded.asStateFlow()

    val cachedLoggedInHint: Boolean =
        SessionPrefs.isLoggedIn(application)

    private val _userNickname = MutableStateFlow(com.example.data.UserExperiencePrefs.getNickname(application))
    val userNickname: StateFlow<String> = _userNickname.asStateFlow()

    private val _showOnboardingWizard = MutableStateFlow(com.example.data.UserExperiencePrefs.isWizardPending(application))
    val showOnboardingWizard: StateFlow<Boolean> = _showOnboardingWizard.asStateFlow()

    val userProfile: StateFlow<UserProfile> = repository.userProfile
        .onEach { raw ->
            SessionPrefs.setLoggedIn(getApplication(), raw?.isLoggedIn == true)
            _isProfileLoaded.value = true
        }
        .map { it ?: UserProfile() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserProfile())

    val allPrograms: StateFlow<List<ProgramEntity>> = repository.allPrograms
        .map { list ->
            list.ifEmpty { UniversityTimetablesCatalog.getPrograms(getApplication()) }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            UniversityTimetablesCatalog.getPrograms(application)
        )

    val allTimetables: StateFlow<List<TimetableItem>> = repository.allTimetableItems
        .onEach { list ->
            runCatching {
                com.example.widget.NextClassSnapshotStore.saveFromEntities(application, list)
                com.example.widget.WidgetRefreshHelper.refreshNextClassWidget(application)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAssignments: StateFlow<List<AssignmentEntity>> = repository.allAssignments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val todayCompletedSessionIds: StateFlow<Set<Long>> = _todayDateKey
        .flatMapLatest { dateKey ->
            repository.sessionCompletionsForDate(dateKey).map { list ->
                list.map { it.timetableId }.toSet()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val allRoutines: StateFlow<List<RoutineItem>> = repository.allRoutineItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allReminders: StateFlow<List<ReminderItem>> = repository.allReminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLectureCheckIns: StateFlow<List<LectureCheckInEntity>> = repository.allLectureCheckIns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Phase 2: Personal Library & Synced Study Notes
    val allLibraryDocuments: StateFlow<List<LibraryDocumentEntity>> = repository.allLibraryDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allStudyNotes: StateFlow<List<StudyNoteEntity>> = repository.allStudyNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _cloudLibraryCatalog = MutableStateFlow<List<CloudLibraryDocumentRow>>(emptyList())
    val cloudLibraryCatalog: StateFlow<List<CloudLibraryDocumentRow>> = _cloudLibraryCatalog.asStateFlow()

    private val _isSyncingLibrary = MutableStateFlow(false)
    val isSyncingLibrary: StateFlow<Boolean> = _isSyncingLibrary.asStateFlow()

    private val _downloadingDocIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadingDocIds: StateFlow<Set<String>> = _downloadingDocIds.asStateFlow()

    private val _libraryCatalogOffline = MutableStateFlow(false)
    val libraryCatalogOffline: StateFlow<Boolean> = _libraryCatalogOffline.asStateFlow()

    private val _isSyncingNotes = MutableStateFlow(false)
    val isSyncingNotes: StateFlow<Boolean> = _isSyncingNotes.asStateFlow()

    // Phase 3: Personal Goals, Habit Tracker & Device-Only Diary
    val allGoals: StateFlow<List<PersonalGoalEntity>> = repository.allGoals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHabits: StateFlow<List<HabitItemEntity>> = repository.allHabits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHabitLogs: StateFlow<List<HabitLogEntity>> = repository.allHabitLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDiaryEntries: StateFlow<List<DiaryEntryEntity>> = repository.allDiaryEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isSyncingGoals = MutableStateFlow(false)
    val isSyncingGoals: StateFlow<Boolean> = _isSyncingGoals.asStateFlow()

    private val _isSyncingHabits = MutableStateFlow(false)
    val isSyncingHabits: StateFlow<Boolean> = _isSyncingHabits.asStateFlow()

    // Phase 4: On-Device Smart Companion & Achievements
    val allAchievements: StateFlow<List<AchievementStateEntity>> = repository.allAchievements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allXpEvents: StateFlow<List<XpEventEntity>> = repository.allXpEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val smartPreferences: StateFlow<SmartPreferenceEntity> = repository.smartPreferences
        .map { it ?: SmartPreferenceEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SmartPreferenceEntity())

    private val _isSyncingAchievements = MutableStateFlow(false)
    val isSyncingAchievements: StateFlow<Boolean> = _isSyncingAchievements.asStateFlow()

    // Lightweight Smart Plan 3-stage opening portal state (tap origin coordinates in root px)
    private val _smartPlanPortalActive = MutableStateFlow(false)
    val smartPlanPortalActive: StateFlow<Boolean> = _smartPlanPortalActive.asStateFlow()

    private val _smartPlanPortalOrigin = MutableStateFlow<Pair<Float, Float>?>(null)
    val smartPlanPortalOrigin: StateFlow<Pair<Float, Float>?> = _smartPlanPortalOrigin.asStateFlow()

    val allRoutineLogs: StateFlow<List<RoutineLogEntity>> = repository.allRoutineLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFocusSessions: StateFlow<List<FocusSessionEntity>> = repository.allFocusSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeAnnouncements: StateFlow<List<AnnouncementEntity>> = combine(
        repository.activeAnnouncements,
        userProfile
    ) { list, profile ->
        val now = System.currentTimeMillis()
        list.filter { item ->
            val notExpired = item.expiresAtMillis == 0L || item.expiresAtMillis > now
            val uniOk = item.targetUniversity.equals("ALL", true) ||
                item.targetUniversity.equals(profile.university, true)
            val streamOk = CloudSyncClient.matchesTargetStream(item.targetStream, profile.stream)
            notExpired && uniOk && streamOk
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val academicSettings: StateFlow<AcademicNotificationSettings> = repository.academicSettings
        .map { it ?: AcademicNotificationSettings() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AcademicNotificationSettings())

    private val _currentCategory = MutableStateFlow(TimeThemeEngine.getCurrentCategory())
    val currentCategory: StateFlow<TimeCategory> = _currentCategory.asStateFlow()

    private val _selectedThemeId = MutableStateFlow(
        com.example.ui.theme.AppThemeCatalog.normalizeThemeId(
            com.example.data.ThemeExperiencePrefs.getSelectedThemeId(application)
        )
    )
    val selectedThemeId: StateFlow<String> = _selectedThemeId.asStateFlow()

    private val _isGlassMode = MutableStateFlow(
        com.example.data.ThemeExperiencePrefs.isGlassModeEnabled(application)
    )
    val isGlassMode: StateFlow<Boolean> = _isGlassMode.asStateFlow()

    val activePalette: StateFlow<TimeThemePalette> = combine(
        userProfile,
        _currentCategory,
        _selectedThemeId,
        _isGlassMode
    ) { profile, category, themeId, glassEnabled ->
        val legacyStyle = ThemeStyle.parse(profile.themeStyle)
        val isDark = when (profile.themeMode) {
            "PERMANENT_LIGHT" -> false
            "PERMANENT_DARK" -> true
            else -> category == TimeCategory.NIGHT || category == TimeCategory.DAWN
        }
        com.example.ui.theme.AppThemeCatalog.resolvePalette(
            selectedThemeId = themeId,
            category = category,
            isDark = isDark,
            isGlassMode = glassEnabled,
            legacyStyle = legacyStyle
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        com.example.ui.theme.AppThemeCatalog.resolvePalette(
            selectedThemeId = com.example.ui.theme.AppThemeCatalog.normalizeThemeId(
                com.example.data.ThemeExperiencePrefs.getSelectedThemeId(application)
            ),
            category = TimeThemeEngine.getCurrentCategory(),
            isDark = true,
            isGlassMode = com.example.data.ThemeExperiencePrefs.isGlassModeEnabled(application),
            legacyStyle = ThemeStyle.GENTS
        )
    )

    private val _currentPlayingSound = MutableStateFlow<String?>(null)
    val currentPlayingSound: StateFlow<String?> = _currentPlayingSound.asStateFlow()

    private val realtimeListener = RealtimeAnnouncementListener(
        onAnnouncementEvent = { announcement, isInsert ->
            repository.handleIncomingAnnouncement(
                announcement = announcement,
                notifySystemShade = isInsert
            )
        },
        onAnnouncementRemoved = { id ->
            repository.removeCachedAnnouncement(id)
        },
        onTimetableVersionChanged = { stream, version, isSuspended, officialTestsEnabled ->
            val updated = repository.handleRemoteTimetableVersionBump(
                stream = stream,
                newVersion = version,
                isSuspended = isSuspended,
                officialTestsEnabled = officialTestsEnabled
            )
            if (updated) {
                val updatedProfile = repository.getUserProfileSync()
                val strings = stringsFor(updatedProfile?.language ?: userProfile.value.language)
                if (updatedProfile?.isTimetableSuspended == true) {
                    FreeVenuesFinder.clearCachedIfmTimetables(getApplication())
                    _ifmVenuesState.value = IfmVenuesSyncState(allStreamsSuspended = true)
                    _syncMessage.value = updatedProfile.timetableSuspensionMessage.ifBlank {
                        strings.timetableSuspendedDefaultBody
                    }
                } else {
                    _syncMessage.value = strings.timetableLiveUpdatedToast(stream)
                    if (updatedProfile != null && FreeVenuesFinder.isSupportedForUniversity(updatedProfile.university)) {
                        refreshIfmCampusVenues(force = true)
                    }
                }
            }
        },
        onProfilesChanged = {
            _adminUsersRefreshTick.value = System.currentTimeMillis()
        },
        onAppReleasesChanged = {
            refreshAppReleasesInternal()
        }
    )

    private val focusPrefsListener =
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            refreshFocusStateFromPrefs()
        }

    init {
        viewModelScope.launch {
            while (isActive) {
                _currentCategory.value = TimeThemeEngine.getCurrentCategory()
                delay(60000L)
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.rolloverRoutinesForNewDayIfNeeded()
                repository.ensureAndRefreshProgramsCatalog()
                checkForUpdatesInternal(manual = false)
                refreshActiveUsersCountInternal()
                val profile = repository.getUserProfileSync()
                if (profile != null && (profile.isLoggedIn || profile.isOnboarded)) {
                    repository.syncOfficialTestsForUser(profile.university, profile.stream)
                    realtimeListener.start(profile.accessToken.takeIf { it.isNotBlank() })
                    recordDailyAppStreakInternal()
                    if (smartPreferences.value.smartNotificationsEnabled) {
                        SmartDailyWorker.schedule(getApplication())
                    }
                }
            } catch (t: Throwable) {
                android.util.Log.w("MainViewModel", "Startup background sync failed safely", t)
            }
        }

        restoreFocusSessionOnLaunch()
        FocusSessionPrefs.registerListener(getApplication(), focusPrefsListener)

        viewModelScope.launch(Dispatchers.IO) {
            val profile = repository.getUserProfileSync()
            if (profile?.isTimetableSuspended == true) {
                FreeVenuesFinder.clearCachedIfmTimetables(getApplication())
                _ifmVenuesState.value = IfmVenuesSyncState(allStreamsSuspended = true)
            } else {
                val cached = FreeVenuesFinder.loadCachedSnapshot(getApplication())
                if (cached != null) {
                    _ifmVenuesState.value = IfmVenuesSyncState(
                        snapshot = cached,
                        isFromOfflineCache = false
                    )
                }
            }
        }

        viewModelScope.launch {
            userProfile.collect { profile ->
                val userKey = profile.authUserId.ifBlank { "guest" }
                _appStreakState.value = AppStreakPrefs.loadState(getApplication(), userKey)
                if (profile.isTimetableSuspended) {
                    if (_ifmVenuesState.value.snapshot != null) {
                        _ifmVenuesState.value = IfmVenuesSyncState(allStreamsSuspended = true)
                    }
                }
                if (profile.isLoggedIn || profile.isOnboarded) {
                    realtimeListener.start(profile.accessToken.takeIf { it.isNotBlank() })
                    realtimeListener.updateToken(profile.accessToken.takeIf { it.isNotBlank() })
                } else {
                    realtimeListener.stop()
                    _pendingStreakCelebration.value = null
                    _latestStreakOutcome.value = null
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        FocusSessionPrefs.unregisterListener(getApplication(), focusPrefsListener)
        focusTickerJob?.cancel()
        SoundPlayer.stopFocusAmbientLoop()
        realtimeListener.stop()
    }

    fun navigateTo(screen: AppScreen) {
        _currentScreen.value = screen
    }

    fun openSmartPlanWithPortal(originX: Float? = null, originY: Float? = null) {
        _smartPlanPortalOrigin.value = if (originX != null && originY != null && originX > 0f && originY > 0f) {
            originX to originY
        } else {
            null
        }
        _smartPlanPortalActive.value = true
        _currentScreen.value = AppScreen.SMART_PLAN
    }

    fun consumeSmartPlanPortal() {
        _smartPlanPortalActive.value = false
    }

    fun openAssignmentsWithFilter(filter: String) {
        _assignmentsInitialFilter.value = filter
        _currentScreen.value = AppScreen.ASSIGNMENTS
    }

    fun consumeAssignmentsFilter(): String? {
        val pending = _assignmentsInitialFilter.value
        _assignmentsInitialFilter.value = null
        return pending
    }

    fun openTimetableForDay(isoDay: Int) {
        _pendingTimetableDay.value = isoDay.coerceIn(1, 7)
        _currentScreen.value = AppScreen.TIMETABLE
    }

    fun consumePendingTimetableDay(): Int? {
        val day = _pendingTimetableDay.value
        _pendingTimetableDay.value = null
        return day
    }

    fun openAssignmentFromCalendar(assignmentId: Long, filterCategory: String = "ALL") {
        _assignmentsInitialFilter.value = filterCategory
        _pendingAssignmentFocusId.value = assignmentId
        _currentScreen.value = AppScreen.ASSIGNMENTS
    }

    fun consumePendingAssignmentFocusId(): Long? {
        val id = _pendingAssignmentFocusId.value
        _pendingAssignmentFocusId.value = null
        return id
    }

    fun openReminderFromCalendar(reminderId: Long) {
        _pendingReminderFocusId.value = reminderId
        _currentScreen.value = AppScreen.REMINDERS
    }

    fun consumePendingReminderFocusId(): Long? {
        val id = _pendingReminderFocusId.value
        _pendingReminderFocusId.value = null
        return id
    }

    fun requestOpenNewsSheet() {
        _currentScreen.value = AppScreen.DASHBOARD
        _openNewsSheetRequested.value = true
    }

    fun consumeOpenNewsSheet() {
        _openNewsSheetRequested.value = false
    }

    fun refreshDailyStates() {
        _todayDateKey.value = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.rolloverRoutinesForNewDayIfNeeded()
                repository.syncOfficialTestsForUser()
                recordDailyAppStreakInternal()
                checkForUpdatesInternal(manual = false)
                refreshActiveUsersCountInternal()
            } catch (t: Throwable) {
                android.util.Log.w("MainViewModel", "Daily resume refresh failed safely", t)
            }
        }
        refreshFocusStateFromPrefs()
    }

    private suspend fun recordDailyAppStreakInternal() {
        val outcome = repository.recordAndSyncDailyAppVisit() ?: return
        _appStreakState.value = outcome.state
        if (outcome.isFirstVisitToday || _latestStreakOutcome.value == null) {
            _latestStreakOutcome.value = outcome
        }
        if (outcome.shouldShowCelebrationDialog && _pendingStreakCelebration.value == null) {
            _pendingStreakCelebration.value = outcome
        }
    }

    fun dismissStreakCelebration() {
        val userKey = userProfile.value.authUserId.ifBlank { "guest" }
        val updated = AppStreakPrefs.markCelebratedToday(getApplication(), userKey)
        _appStreakState.value = updated
        _pendingStreakCelebration.value = null
    }

    private suspend fun refreshActiveUsersCountInternal() {
        CloudSyncClient.fetchActiveUsersCount()
            .onSuccess { count ->
                if (count > 0) _activeUsersCount.value = count
            }
    }

    fun setLanguage(languageCode: String) {
        viewModelScope.launch {
            repository.updateLanguage(languageCode)
        }
    }

    // --- Authentication & Auto-Provisioning ---
    fun clearAuthStatus() {
        _authUiState.value = AuthUiState.Idle
    }

    fun signIn(identifier: String, password: String) {
        if (identifier.isBlank() || password.isBlank()) {
            _authUiState.value = AuthUiState.Error("Please enter your phone number (or email) and password.")
            return
        }
        viewModelScope.launch {
            _authUiState.value = AuthUiState.Loading("Signing you in...")
            when (val result = repository.signIn(identifier, password)) {
                is AuthActionResult.Success -> {
                    _authUiState.value = AuthUiState.Idle
                    _currentScreen.value = AppScreen.DASHBOARD
                    viewModelScope.launch(Dispatchers.IO) {
                        recordDailyAppStreakInternal()
                    }
                }
                is AuthActionResult.InfoMessage -> {
                    _authUiState.value = AuthUiState.Info(result.message)
                }
                is AuthActionResult.Error -> {
                    _authUiState.value = AuthUiState.Error(result.message)
                }
            }
        }
    }

    fun signUpWithPhone(
        fullName: String,
        phoneNumber: String,
        password: String,
        termsAccepted: Boolean,
        university: String,
        campus: String,
        course: String,
        yearLevel: Int,
        stream: String,
        groupName: String,
        themeStyle: String? = null
    ) {
        if (fullName.isBlank()) {
            _authUiState.value = AuthUiState.Error("Please enter your full name.")
            return
        }
        val normalizedPhone = com.example.cloud.PhoneAuthHelper.normalizeTanzanianMobile(phoneNumber)
        if (normalizedPhone == null) {
            val isSw = userProfile.value.language == "sw"
            val msg = com.example.cloud.PhoneAuthHelper.tanzanianMobileValidationError(phoneNumber, isSw)
                ?: "Please enter a valid Tanzanian mobile number (e.g. 0712 345 678 or +255 712 345 678)."
            _authUiState.value = AuthUiState.Error(msg)
            return
        }
        if (password.length < 6) {
            _authUiState.value = AuthUiState.Error("Password must be at least 6 characters.")
            return
        }
        if (!termsAccepted) {
            _authUiState.value = AuthUiState.Error(
                "Please read and agree to the Terms & Privacy Conditions to create your account."
            )
            return
        }
        if (university.isBlank() || stream.isBlank()) {
            _authUiState.value = AuthUiState.Error(
                "Please choose your university and academic programme."
            )
            return
        }
        val acceptedAt = System.currentTimeMillis()
        val chosenStyle = themeStyle?.let { ThemeStyle.parse(it).key }
        viewModelScope.launch {
            if (chosenStyle != null) {
                repository.saveUserProfile(userProfile.value.copy(themeStyle = chosenStyle))
            }
            val groupLabel = if (groupName == "ALL") "All" else groupName
            _authUiState.value = AuthUiState.Loading("Setting up your $stream ($groupLabel) timetable...")
            when (
                val result = repository.signUpWithPhone(
                    phoneNumber = normalizedPhone,
                    password = password,
                    fullName = fullName,
                    termsAcceptedAtMillis = acceptedAt,
                    university = university,
                    campus = campus,
                    course = course,
                    yearLevel = yearLevel,
                    stream = stream,
                    groupName = groupName
                )
            ) {
                is AuthActionResult.Success -> {
                    val app = getApplication<Application>()
                    val firstName = fullName.trim().substringBefore(" ").trim()
                    if (firstName.isNotEmpty() && com.example.data.UserExperiencePrefs.getNickname(app).isBlank()) {
                        com.example.data.UserExperiencePrefs.setNickname(app, firstName)
                        _userNickname.value = firstName
                    }
                    com.example.data.UserExperiencePrefs.markWizardPendingForNewSignup(app)
                    _showOnboardingWizard.value = true
                    _authUiState.value = AuthUiState.Idle
                    _currentScreen.value = AppScreen.DASHBOARD
                    viewModelScope.launch(Dispatchers.IO) {
                        recordDailyAppStreakInternal()
                    }
                }
                is AuthActionResult.InfoMessage -> {
                    _authUiState.value = AuthUiState.Info(result.message)
                }
                is AuthActionResult.Error -> {
                    _authUiState.value = AuthUiState.Error(result.message)
                }
            }
        }
    }

    fun switchProgramSelection(
        university: String,
        campus: String,
        course: String,
        yearLevel: Int,
        newStream: String,
        newGroup: String
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            repository.switchProgramSelection(university, campus, course, yearLevel, newStream, newGroup)
            val grpLabel = if (newGroup == "ALL") "All Students" else newGroup
            _syncMessage.value = "Updated schedule to $newStream • $grpLabel"
            _isSyncing.value = false
        }
    }

    fun checkForUpdates(manual: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            checkForUpdatesInternal(manual = manual)
        }
    }

    private suspend fun refreshAppReleasesInternal() {
        val token = repository.getUserProfileSync()?.accessToken?.takeIf { it.isNotBlank() }
        val cached = CloudSyncClient.loadCachedAppReleases(getApplication())
        val remoteReleases = CloudSyncClient.fetchAppReleases(token)
        if (!remoteReleases.isNullOrEmpty()) {
            CloudSyncClient.cacheAppReleases(getApplication(), remoteReleases)
        }
        val merged = AppReleaseCatalog.mergeReleases(remoteReleases ?: cached)
        _appReleases.value = merged
        val newest = merged.firstOrNull { it.versionCode > BuildConfig.VERSION_CODE }
        if (newest != null && (_latestUpdateCandidate.value?.latestAppVersion ?: 0) < newest.versionCode) {
            _latestUpdateCandidate.value = CloudVersionInfo(
                stream = "APP",
                version = newest.versionCode,
                changeSummary = newest.changesSummary,
                minAppVersion = 1,
                latestAppVersion = newest.versionCode,
                updateUrl = AppReleaseCatalog.resolvePlayStoreUpdateUrl(newest.downloadUrl)
            )
        }
    }

    private suspend fun checkForUpdatesInternal(manual: Boolean) {
        if (manual) _isSyncing.value = true
        try {
            val info = repository.checkForRemoteUpdates(notifyOnUpdate = !manual)
            refreshAppReleasesInternal()
            val candidateFromStream = info?.takeIf { it.latestAppVersion > BuildConfig.VERSION_CODE }?.let { raw ->
                val matchingRelease = _appReleases.value.firstOrNull { it.versionCode == raw.latestAppVersion }
                val cleanSummary = when {
                    matchingRelease?.changesSummary?.isNotBlank() == true -> matchingRelease.changesSummary
                    raw.changeSummary.contains("DraftTHREE", ignoreCase = true) ||
                        raw.changeSummary.contains("Draft 3", ignoreCase = true) ||
                        raw.changeSummary.contains("Timetable (", ignoreCase = true) -> "Update available"
                    else -> raw.changeSummary
                }
                raw.copy(
                    changeSummary = cleanSummary,
                    updateUrl = AppReleaseCatalog.resolvePlayStoreUpdateUrl(raw.updateUrl)
                )
            }
            if (candidateFromStream != null) {
                _latestUpdateCandidate.value = candidateFromStream
                if (candidateFromStream.minAppVersion > BuildConfig.VERSION_CODE) {
                    _availableUpdate.value = candidateFromStream
                }
            } else {
                val newestRelease = _appReleases.value.firstOrNull {
                    it.versionCode > BuildConfig.VERSION_CODE
                }
                if (newestRelease != null) {
                    val minAllowed = (newestRelease.versionCode - 2).coerceAtLeast(1)
                    val fallbackCandidate = CloudVersionInfo(
                        stream = "APP",
                        version = newestRelease.versionCode,
                        changeSummary = newestRelease.changesSummary,
                        minAppVersion = minAllowed,
                        latestAppVersion = newestRelease.versionCode,
                        updateUrl = AppReleaseCatalog.resolvePlayStoreUpdateUrl(newestRelease.downloadUrl)
                    )
                    _latestUpdateCandidate.value = fallbackCandidate
                    if (fallbackCandidate.minAppVersion > BuildConfig.VERSION_CODE) {
                        _availableUpdate.value = fallbackCandidate
                    }
                } else {
                    _latestUpdateCandidate.value = null
                }
            }
            if (manual) {
                val p = repository.getUserProfileSync()
                if (p != null) {
                    repository.provisionTimetableForUser(p.stream, p.groupName, p.accessToken, notifyOnUpdate = false)
                    repository.syncOfficialTestsForUser(p.university, p.stream)
                }
                val latest = repository.getUserProfileSync()
                val strings = stringsFor(latest?.language ?: userProfile.value.language)
                _syncMessage.value = if (latest?.isTimetableSuspended == true) {
                    latest.timetableSuspensionMessage.ifBlank { strings.timetableSuspendedDefaultBody }
                } else {
                    strings.notifTestBody
                }
            }
        } catch (_: Exception) {
            if (manual) {
                _syncMessage.value = stringsFor(userProfile.value.language).errorGenericOffline
            }
        } finally {
            if (manual) _isSyncing.value = false
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    fun dismissUpdateDialog() {
        _availableUpdate.value = null
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            _currentScreen.value = AppScreen.DASHBOARD
        }
    }

    fun clearDeleteAccountError() {
        _deleteAccountError.value = null
    }

    fun deleteAccount(onSuccess: () -> Unit = {}) {
        if (_isDeletingAccount.value) return
        viewModelScope.launch {
            _isDeletingAccount.value = true
            _deleteAccountError.value = null
            val result = repository.deleteAccount()
            if (result.isSuccess) {
                focusTickerJob?.cancel()
                SoundPlayer.stopFocusAmbientLoop()
                SoundPlayer.stopSound()
                _focusUiState.value = FocusUiState()
                _availableUpdate.value = null
                _latestUpdateCandidate.value = null
                _pendingLectureCheckIn.value = null
                _showAdminPortal.value = false
                _currentScreen.value = AppScreen.DASHBOARD
                onSuccess()
            } else {
                _deleteAccountError.value = result.exceptionOrNull()?.message
                    ?: "Could not delete account. Please ensure you are online and try again."
            }
            _isDeletingAccount.value = false
        }
    }

    // --- Smart Post-Lecture Check-In ("How was the lecture?") ---
    fun openLectureCheckIn(courseCode: String, courseName: String, sessionType: String) {
        _pendingLectureCheckIn.value = PendingLectureCheckIn(courseCode, courseName, sessionType)
    }

    fun dismissLectureCheckIn() {
        _pendingLectureCheckIn.value = null
    }

    fun submitLectureCheckIn(rating: String, note: String) {
        val target = _pendingLectureCheckIn.value ?: return
        _pendingLectureCheckIn.value = null
        viewModelScope.launch {
            repository.submitLectureCheckIn(
                courseCode = target.courseCode,
                courseName = target.courseName,
                sessionType = target.sessionType,
                rating = rating,
                note = note
            )
            _syncMessage.value = "Check-in saved for ${target.courseName}!"
        }
    }

    // --- Hidden Admin Portal ---
    fun openAdminPortal(openResetsTab: Boolean = false, openSubmissionsTab: Boolean = false) {
        _adminOpenResetsTab.value = openResetsTab
        _adminOpenSubmissionsTab.value = openSubmissionsTab
        _showAdminPortal.value = true
    }

    fun closeAdminPortal() {
        _showAdminPortal.value = false
        _adminOpenResetsTab.value = false
        _adminOpenSubmissionsTab.value = false
        checkForUpdates(manual = false)
    }

    fun changePassword(newPassword: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.changePassword(newPassword))
        }
    }

    fun checkAdminPasswordResetAlerts(context: android.content.Context) {
        val current = userProfile.value
        if (!current.isLoggedIn || current.role != "admin" || current.accessToken.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            CloudSyncClient.adminFetchPasswordResetRequests(current.accessToken)
                .onSuccess { rows ->
                    val pending = rows.filter { it.status == "PENDING" }
                    val latest = pending.maxByOrNull { it.createdAtMillis } ?: return@onSuccess
                    val label = latest.fullNameHint.ifBlank { latest.phoneNumber }
                        .let { if (latest.fullNameHint.isNotBlank()) "$it (${latest.phoneNumber})" else it }
                    com.example.notification.NotificationHelper.notifyAdminIfNewResetRequest(
                        context = context.applicationContext,
                        pendingCount = pending.size,
                        latestCreatedAtMillis = latest.createdAtMillis,
                        latestRequesterLabel = label
                    )
                }
        }
    }

    fun checkAdminLibrarySubmissionAlerts(context: android.content.Context) {
        val current = userProfile.value
        if (!current.isLoggedIn || current.role != "admin" || current.accessToken.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            com.example.cloud.LibrarySubmissionsCloudSync.adminFetchSubmissions(current.accessToken)
                .onSuccess { rows ->
                    val pending = rows.filter { it.status == com.example.cloud.CloudLibrarySubmissionRow.STATUS_PENDING }
                    val latest = pending.maxByOrNull { it.createdAtMillis } ?: return@onSuccess
                    val submitter = latest.submitterName.ifBlank { "Student" }
                    com.example.notification.NotificationHelper.notifyAdminIfNewLibrarySubmission(
                        context = context.applicationContext,
                        pendingCount = pending.size,
                        latestCreatedAtMillis = latest.createdAtMillis,
                        latestTitle = latest.title,
                        submitterLabel = submitter
                    )
                }
        }
    }

    fun markAnnouncementRead(id: String) {
        viewModelScope.launch {
            repository.markAnnouncementRead(id)
        }
    }

    fun markAllAnnouncementsRead() {
        viewModelScope.launch {
            repository.markAllAnnouncementsRead()
        }
    }

    fun cacheBroadcastedAnnouncement(
        announcement: AnnouncementEntity,
        notifySystemShade: Boolean = false
    ) {
        viewModelScope.launch {
            repository.handleIncomingAnnouncement(announcement, notifySystemShade = notifySystemShade)
        }
    }

    fun removeCachedAnnouncement(id: String) {
        viewModelScope.launch {
            repository.removeCachedAnnouncement(id)
        }
    }

    // --- Profile & Personalisation ---
    fun updateName(newName: String) {
        viewModelScope.launch {
            repository.saveUserProfile(userProfile.value.copy(name = newName))
        }
    }

    fun setAvatarUri(uri: Uri) {
        viewModelScope.launch {
            val savedPath = repository.copyImageToAppStorage(uri, "avatar_${System.currentTimeMillis()}.jpg")
            if (savedPath != null) {
                repository.saveUserProfile(userProfile.value.copy(avatarUri = savedPath))
            }
        }
    }

    fun removeAvatar() {
        viewModelScope.launch {
            repository.saveUserProfile(userProfile.value.copy(avatarUri = null))
        }
    }

    fun setCustomBackground(uri: Uri) {
        viewModelScope.launch {
            val savedPath = repository.copyImageToAppStorage(uri, "bg_${System.currentTimeMillis()}.jpg")
            if (savedPath != null) {
                repository.saveUserProfile(userProfile.value.copy(customBackgroundUri = savedPath))
            }
        }
    }

    fun setBuiltinBackground(drawableName: String) {
        viewModelScope.launch {
            repository.saveUserProfile(userProfile.value.copy(customBackgroundUri = drawableName))
        }
    }

    fun resetBackgroundToDefault() {
        viewModelScope.launch {
            repository.saveUserProfile(userProfile.value.copy(customBackgroundUri = null))
        }
    }

    fun updateBackgroundEffects(blur: Float, brightness: Float) {
        viewModelScope.launch {
            repository.saveUserProfile(
                userProfile.value.copy(
                    backgroundBlur = blur,
                    backgroundBrightness = brightness
                )
            )
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            repository.saveUserProfile(userProfile.value.copy(themeMode = mode))
        }
    }

    fun setThemeStyle(style: String) {
        viewModelScope.launch {
            val normalized = ThemeStyle.parse(style).key
            com.example.data.ThemeExperiencePrefs.setSelectedThemeId(getApplication(), "")
            _selectedThemeId.value = ""
            repository.saveUserProfile(userProfile.value.copy(themeStyle = normalized))
        }
    }

    fun selectThemePreset(themeId: String) {
        val clean = themeId.trim().uppercase()
        com.example.data.ThemeExperiencePrefs.setSelectedThemeId(getApplication(), clean)
        _selectedThemeId.value = clean
        val preset = com.example.ui.theme.AppThemeCatalog.findPreset(clean)
        if (preset != null) {
            viewModelScope.launch {
                repository.saveUserProfile(userProfile.value.copy(themeStyle = preset.baseStyle.key))
            }
        }
    }

    fun setGlassMode(enabled: Boolean) {
        com.example.data.ThemeExperiencePrefs.setGlassModeEnabled(getApplication(), enabled)
        _isGlassMode.value = enabled
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch {
            repository.saveUserProfile(userProfile.value.copy(reducedMotion = enabled))
        }
    }

    fun updateNickname(nickname: String) {
        val clean = nickname.trim().take(24)
        com.example.data.UserExperiencePrefs.setNickname(getApplication(), clean)
        _userNickname.value = clean
    }

    fun completeOnboardingWizard(nickname: String, themeStyle: String, focusIntention: String) {
        val app = getApplication<Application>()
        val cleanNick = nickname.trim().take(24)
        if (cleanNick.isNotEmpty()) {
            com.example.data.UserExperiencePrefs.setNickname(app, cleanNick)
            _userNickname.value = cleanNick
        }
        if (focusIntention.isNotBlank()) {
            com.example.data.UserExperiencePrefs.setFocusIntention(app, focusIntention)
        }
        val normalizedStyle = ThemeStyle.parse(themeStyle).key
        viewModelScope.launch {
            repository.saveUserProfile(userProfile.value.copy(themeStyle = normalizedStyle))
        }
        com.example.data.UserExperiencePrefs.markWizardCompleted(app)
        _showOnboardingWizard.value = false
    }

    // --- Timetable ---
    fun addTimetableItem(item: TimetableItem) {
        viewModelScope.launch {
            repository.insertTimetableItem(item)
        }
    }

    fun updateTimetableItem(item: TimetableItem) {
        viewModelScope.launch {
            repository.updateTimetableItem(item)
        }
    }

    fun deleteTimetableItem(item: TimetableItem) {
        viewModelScope.launch {
            repository.deleteTimetableItem(item)
        }
    }

    fun restoreOfficialTimetable() {
        viewModelScope.launch {
            _isSyncing.value = true
            val ok = repository.restoreOfficialTimetable()
            val updated = repository.getUserProfileSync()
            val strings = stringsFor(updated?.language ?: userProfile.value.language)
            _syncMessage.value = when {
                updated?.isTimetableSuspended == true -> {
                    FreeVenuesFinder.clearCachedIfmTimetables(getApplication())
                    _ifmVenuesState.value = IfmVenuesSyncState(allStreamsSuspended = true)
                    updated.timetableSuspensionMessage.ifBlank { strings.timetableSuspendedDefaultBody }
                }
                ok -> strings.timetableRestoreOfficialSuccess
                else -> strings.errorGenericOffline
            }
            _isSyncing.value = false
        }
    }

    fun importParsedTimetable(entries: List<ParsedTimetableEntry>) {
        viewModelScope.launch {
            val items = OfflineTimetableParser.toTimetableItems(entries)
            repository.replaceTimetable(items)
        }
    }

    // --- Daily Lecture / Tutorial Completion ("Done ✓") ---
    fun toggleSessionCompleted(item: TimetableItem) {
        val currentDateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        _todayDateKey.value = currentDateKey
        viewModelScope.launch {
            repository.toggleSessionCompletion(item, currentDateKey)
        }
    }

    // --- Assignments ---
    fun addAssignment(
        title: String,
        courseCode: String,
        courseName: String,
        lecturer: String,
        dueDateTimeMillis: Long,
        notes: String,
        notifyThreeDaysBefore: Boolean,
        notifyOneDayBefore: Boolean,
        notifySixHoursBefore: Boolean,
        notifyOneHourBefore: Boolean,
        notifyAtDueTime: Boolean,
        soundKey: String,
        itemCategory: String = "ASSIGNMENT",
        venue: String = "",
        notifySevenDaysBefore: Boolean = false,
        notifyTwoHoursBefore: Boolean = false
    ) {
        viewModelScope.launch {
            repository.insertAssignment(
                AssignmentEntity(
                    title = title,
                    courseCode = courseCode,
                    courseName = courseName,
                    lecturer = lecturer,
                    dueDateTimeMillis = dueDateTimeMillis,
                    notes = notes,
                    notifyThreeDaysBefore = notifyThreeDaysBefore,
                    notifyOneDayBefore = notifyOneDayBefore,
                    notifySixHoursBefore = notifySixHoursBefore,
                    notifyOneHourBefore = notifyOneHourBefore,
                    notifyAtDueTime = notifyAtDueTime,
                    soundKey = soundKey,
                    itemCategory = itemCategory,
                    venue = venue,
                    notifySevenDaysBefore = notifySevenDaysBefore,
                    notifyTwoHoursBefore = notifyTwoHoursBefore
                )
            )
        }
    }

    fun updateAssignment(
        existing: AssignmentEntity,
        title: String,
        courseCode: String,
        courseName: String,
        lecturer: String,
        dueDateTimeMillis: Long,
        notes: String,
        notifyThreeDaysBefore: Boolean,
        notifyOneDayBefore: Boolean,
        notifySixHoursBefore: Boolean,
        notifyOneHourBefore: Boolean,
        notifyAtDueTime: Boolean,
        soundKey: String,
        itemCategory: String = existing.itemCategory,
        venue: String = existing.venue,
        notifySevenDaysBefore: Boolean = existing.notifySevenDaysBefore,
        notifyTwoHoursBefore: Boolean = existing.notifyTwoHoursBefore
    ) {
        viewModelScope.launch {
            repository.updateAssignment(
                existing.copy(
                    title = title,
                    courseCode = courseCode,
                    courseName = courseName,
                    lecturer = lecturer,
                    dueDateTimeMillis = dueDateTimeMillis,
                    notes = notes,
                    notifyThreeDaysBefore = notifyThreeDaysBefore,
                    notifyOneDayBefore = notifyOneDayBefore,
                    notifySixHoursBefore = notifySixHoursBefore,
                    notifyOneHourBefore = notifyOneHourBefore,
                    notifyAtDueTime = notifyAtDueTime,
                    soundKey = soundKey,
                    itemCategory = itemCategory,
                    venue = venue,
                    notifySevenDaysBefore = notifySevenDaysBefore,
                    notifyTwoHoursBefore = notifyTwoHoursBefore
                )
            )
        }
    }

    fun toggleAssignment(item: AssignmentEntity) {
        viewModelScope.launch {
            repository.toggleAssignment(item)
        }
    }

    fun deleteAssignment(item: AssignmentEntity) {
        viewModelScope.launch {
            repository.deleteAssignment(item)
        }
    }

    // --- Daily Routine ---
    fun addRoutineItem(
        title: String,
        category: String,
        startTime: String,
        endTime: String,
        priority: String,
        soundKey: String,
        daysCsv: String = "1,2,3,4,5,6,7"
    ) {
        viewModelScope.launch {
            repository.insertRoutineItem(
                RoutineItem(
                    title = title,
                    category = category,
                    startTime = startTime,
                    endTime = endTime,
                    priority = priority,
                    soundKey = soundKey,
                    daysCsv = daysCsv.ifBlank { "1,2,3,4,5,6,7" }
                )
            )
        }
    }

    fun updateRoutineItem(
        existing: RoutineItem,
        title: String,
        category: String,
        startTime: String,
        endTime: String,
        priority: String,
        soundKey: String,
        daysCsv: String = existing.daysCsv
    ) {
        viewModelScope.launch {
            repository.updateRoutineItem(
                existing.copy(
                    title = title,
                    category = category,
                    startTime = startTime,
                    endTime = endTime,
                    priority = priority,
                    soundKey = soundKey,
                    daysCsv = daysCsv.ifBlank { "1,2,3,4,5,6,7" }
                )
            )
        }
    }

    fun toggleRoutine(item: RoutineItem) {
        viewModelScope.launch {
            repository.toggleRoutine(item)
        }
    }

    fun deleteRoutine(item: RoutineItem) {
        viewModelScope.launch {
            repository.deleteRoutineItem(item)
        }
    }

    fun resetDailyRoutines() {
        viewModelScope.launch {
            repository.resetAllRoutines()
        }
    }

    // --- Study Focus Mode Timer ---
    fun selectFocusPreset(minutes: Int, label: String) {
        val current = _focusUiState.value
        if (current.isRunning) return
        val safeMins = minutes.coerceIn(1, 180)
        _focusUiState.value = current.copy(
            durationMinutes = safeMins,
            modeLabel = label,
            remainingSeconds = safeMins * 60,
            isPaused = false,
            completedBannerMinutes = null
        )
    }

    fun setFocusCourse(courseCode: String, courseName: String) {
        _focusUiState.value = _focusUiState.value.copy(
            linkedCourseCode = courseCode,
            linkedCourseName = courseName
        )
    }

    /**
     * Pre-links Focus Mode to a specific subject (or General Study when both are blank)
     * without disturbing an already-running session, then navigates to Focus Mode.
     */
    fun openFocusForSubject(courseCode: String, courseName: String) {
        if (!_focusUiState.value.isRunning) {
            setFocusCourse(courseCode.trim(), courseName.trim())
        }
        navigateTo(AppScreen.FOCUS)
    }

    fun setFocusSoundMode(mode: String) {
        val current = _focusUiState.value
        _focusUiState.value = current.copy(soundMode = mode)
        if (current.isRunning && !current.isPaused) {
            if (mode == "AMBIENT_AND_CHIME") {
                SoundPlayer.startFocusAmbientLoop(getApplication(), current.ambientSoundKey)
            } else {
                SoundPlayer.stopFocusAmbientLoop()
            }
        }
    }

    fun setFocusAmbientSoundKey(key: String) {
        val current = _focusUiState.value
        _focusUiState.value = current.copy(ambientSoundKey = key)
        if (current.isRunning && !current.isPaused && current.soundMode == "AMBIENT_AND_CHIME") {
            SoundPlayer.startFocusAmbientLoop(getApplication(), key)
        }
    }

    fun setPriorityDnd(enable: Boolean) {
        val app = getApplication<Application>()
        NotificationHelper.setPriorityDnd(app, enable)
    }

    fun dismissDndPermissionPrompt() {
        _focusUiState.value = _focusUiState.value.copy(showDndPermissionPrompt = false)
    }

    fun startFocusTimer() {
        val app = getApplication<Application>()
        val notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            _focusUiState.value = _focusUiState.value.copy(showDndPermissionPrompt = true)
            return
        }
        setPriorityDnd(true)
        val state = _focusUiState.value
        val seconds = if (state.isPaused && state.remainingSeconds > 0) {
            state.remainingSeconds
        } else {
            state.durationMinutes * 60
        }
        val endMillis = System.currentTimeMillis() + seconds * 1000L
        _focusUiState.value = state.copy(
            isRunning = true,
            isPaused = false,
            remainingSeconds = seconds,
            endEpochMillis = endMillis,
            completedBannerMinutes = null,
            showDndPermissionPrompt = false
        )
        FocusSessionPrefs.saveRunningSession(
            context = app,
            durationMinutes = state.durationMinutes,
            modeLabel = state.modeLabel,
            courseCode = state.linkedCourseCode,
            courseName = state.linkedCourseName,
            soundMode = state.soundMode,
            ambientKey = state.ambientSoundKey,
            chimeKey = state.chimeSoundKey,
            remainingSeconds = seconds,
            endEpochMillis = endMillis
        )
        val strings = stringsFor(userProfile.value.language)
        val label = state.linkedCourseName.ifBlank { strings.focusGeneralStudy }
        AlarmScheduler.scheduleFocusCompletionAlarm(
            context = app,
            triggerMillis = endMillis,
            durationMinutes = state.durationMinutes,
            courseLabel = label,
            soundMode = state.soundMode,
            soundKey = state.chimeSoundKey
        )
        if (state.soundMode == "AMBIENT_AND_CHIME") {
            SoundPlayer.startFocusAmbientLoop(app, state.ambientSoundKey)
        }
        NotificationHelper.showFocusCountdownNotification(
            context = app,
            minsLeft = seconds / 60,
            secsLeft = seconds % 60,
            courseName = label,
            isPaused = false,
            endEpochMillis = endMillis
        )
        startFocusTicker()
    }

    fun pauseFocusTimer() {
        val state = _focusUiState.value
        if (!state.isRunning || state.isPaused) return
        focusTickerJob?.cancel()
        SoundPlayer.stopFocusAmbientLoop()
        AlarmScheduler.cancelFocusCompletionAlarm(getApplication())
        setPriorityDnd(false)
        val app = getApplication<Application>()
        val strings = stringsFor(userProfile.value.language)
        val label = state.linkedCourseName.ifBlank { strings.focusGeneralStudy }
        val rem = ((state.endEpochMillis - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(1)
        _focusUiState.value = state.copy(
            isRunning = false,
            isPaused = true,
            remainingSeconds = rem,
            endEpochMillis = 0L
        )
        FocusSessionPrefs.savePausedSession(app, rem)
        NotificationHelper.showFocusCountdownNotification(
            context = app,
            minsLeft = rem / 60,
            secsLeft = rem % 60,
            courseName = label,
            isPaused = true
        )
    }

    fun stopFocusTimer() {
        focusTickerJob?.cancel()
        SoundPlayer.stopFocusAmbientLoop()
        val app = getApplication<Application>()
        AlarmScheduler.cancelFocusCompletionAlarm(app)
        setPriorityDnd(false)
        val state = _focusUiState.value
        val elapsedMinutes = com.example.data.UserExperiencePrefs.computeElapsedFocusMinutes(
            durationMinutes = state.durationMinutes,
            remainingSeconds = state.remainingSeconds,
            isRunning = state.isRunning,
            endEpochMillis = state.endEpochMillis
        )
        val stopKey = "stop_${state.endEpochMillis}_${state.durationMinutes}_$elapsedMinutes"
        if ((state.isRunning || state.isPaused) && elapsedMinutes >= 1 &&
            FocusSessionPrefs.tryClaimSessionLog(app, stopKey)
        ) {
            val strings = stringsFor(userProfile.value.language)
            val courseLabel = state.linkedCourseName.ifBlank { strings.focusGeneralStudy }
            val loggedModeLabel = com.example.data.UserExperiencePrefs.formatFocusModeLabel(
                modeLabel = state.modeLabel,
                endedEarly = true
            )
            viewModelScope.launch(kotlinx.coroutines.NonCancellable) {
                repository.logFocusSession(
                    courseCode = state.linkedCourseCode,
                    courseName = courseLabel,
                    durationMinutes = elapsedMinutes,
                    modeLabel = loggedModeLabel
                )
            }
        }
        _focusUiState.value = state.copy(
            isRunning = false,
            isPaused = false,
            remainingSeconds = state.durationMinutes * 60,
            endEpochMillis = 0L
        )
        FocusSessionPrefs.clearSession(app)
        NotificationHelper.cancelFocusCountdownNotification(app)
    }

    fun dismissFocusCompletedBanner() {
        _focusUiState.value = _focusUiState.value.copy(completedBannerMinutes = null)
    }

    private fun startFocusTicker() {
        focusTickerJob?.cancel()
        focusTickerJob = viewModelScope.launch {
            while (isActive) {
                val st = _focusUiState.value
                if (!st.isRunning || st.endEpochMillis <= 0L) break
                val remSec = ((st.endEpochMillis - System.currentTimeMillis()) / 1000L).toInt()
                if (remSec <= 0) {
                    onFocusTimerCompleted(st)
                    break
                } else if (remSec != st.remainingSeconds) {
                    _focusUiState.value = st.copy(remainingSeconds = remSec)
                }
                delay(500L)
            }
        }
    }

    private suspend fun onFocusTimerCompleted(state: FocusUiState) {
        val app = getApplication<Application>()
        val sessionKey = "run_${state.endEpochMillis}_${state.durationMinutes}"
        SoundPlayer.stopFocusAmbientLoop()
        AlarmScheduler.cancelFocusCompletionAlarm(app)
        setPriorityDnd(false)
        FocusSessionPrefs.clearSession(app)
        NotificationHelper.cancelFocusCountdownNotification(app)
        val strings = stringsFor(userProfile.value.language)
        val courseLabel = state.linkedCourseName.ifBlank { strings.focusGeneralStudy }
        if (FocusSessionPrefs.tryClaimSessionLog(app, sessionKey)) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                repository.logFocusSession(
                    courseCode = state.linkedCourseCode,
                    courseName = courseLabel,
                    durationMinutes = state.durationMinutes,
                    modeLabel = state.modeLabel
                )
            }
        }
        NotificationHelper.showNotification(
            context = app,
            notificationId = AlarmScheduler.OFFSET_FOCUS + 1,
            title = strings.notifFocusCompleteTitle,
            message = strings.notifFocusCompleteBody(state.durationMinutes, courseLabel),
            channelId = NotificationHelper.CHANNEL_FOCUS,
            subText = strings.focusModeTitle
        )
        if (state.soundMode == "VIBRATE_ONLY") {
            SoundPlayer.vibrateOnce(app, 650L)
        } else {
            SoundPlayer.playSound(app, state.chimeSoundKey)
        }
        _focusUiState.value = state.copy(
            isRunning = false,
            isPaused = false,
            remainingSeconds = state.durationMinutes * 60,
            endEpochMillis = 0L,
            completedBannerMinutes = state.durationMinutes
        )
    }

    private fun restoreFocusSessionOnLaunch() {
        val app = getApplication<Application>()
        val p = FocusSessionPrefs.loadSession(app)
        if (p.isRunning && p.endEpochMillis > 0L) {
            val remSec = ((p.endEpochMillis - System.currentTimeMillis()) / 1000L).toInt()
            if (remSec <= 0) {
                val sessionKey = "run_${p.endEpochMillis}_${p.durationMinutes}"
                FocusSessionPrefs.clearSession(app)
                NotificationHelper.cancelFocusCountdownNotification(app)
                NotificationHelper.setPriorityDnd(app, false)
                if (FocusSessionPrefs.tryClaimSessionLog(app, sessionKey)) {
                    val strings = stringsFor(userProfile.value.language)
                    val courseLabel = p.linkedCourseName.ifBlank { strings.focusGeneralStudy }
                    viewModelScope.launch(kotlinx.coroutines.NonCancellable) {
                        repository.logFocusSession(
                            courseCode = p.linkedCourseCode,
                            courseName = courseLabel,
                            durationMinutes = p.durationMinutes,
                            modeLabel = p.modeLabel
                        )
                    }
                }
                _focusUiState.value = FocusUiState(
                    durationMinutes = p.durationMinutes,
                    modeLabel = p.modeLabel,
                    linkedCourseCode = p.linkedCourseCode,
                    linkedCourseName = p.linkedCourseName,
                    soundMode = p.soundMode,
                    ambientSoundKey = p.ambientSoundKey,
                    chimeSoundKey = p.chimeSoundKey,
                    isRunning = false,
                    isPaused = false,
                    remainingSeconds = p.durationMinutes * 60,
                    endEpochMillis = 0L,
                    completedBannerMinutes = p.durationMinutes
                )
            } else {
                _focusUiState.value = FocusUiState(
                    durationMinutes = p.durationMinutes,
                    modeLabel = p.modeLabel,
                    linkedCourseCode = p.linkedCourseCode,
                    linkedCourseName = p.linkedCourseName,
                    soundMode = p.soundMode,
                    ambientSoundKey = p.ambientSoundKey,
                    chimeSoundKey = p.chimeSoundKey,
                    isRunning = true,
                    isPaused = false,
                    remainingSeconds = remSec,
                    endEpochMillis = p.endEpochMillis
                )
                startFocusTicker()
            }
        } else if (p.isPaused && p.remainingSeconds > 0) {
            _focusUiState.value = FocusUiState(
                durationMinutes = p.durationMinutes,
                modeLabel = p.modeLabel,
                linkedCourseCode = p.linkedCourseCode,
                linkedCourseName = p.linkedCourseName,
                soundMode = p.soundMode,
                ambientSoundKey = p.ambientSoundKey,
                chimeSoundKey = p.chimeSoundKey,
                isRunning = false,
                isPaused = true,
                remainingSeconds = p.remainingSeconds,
                endEpochMillis = 0L
            )
        }
    }

    fun refreshFocusStateFromPrefs() {
        val app = getApplication<Application>()
        val p = FocusSessionPrefs.loadSession(app)
        val cur = _focusUiState.value
        if (p.isRunning && p.endEpochMillis > 0L) {
            val remSec = ((p.endEpochMillis - System.currentTimeMillis()) / 1000L).toInt()
            if (remSec <= 0) {
                val sessionKey = "run_${p.endEpochMillis}_${p.durationMinutes}"
                FocusSessionPrefs.clearSession(app)
                NotificationHelper.cancelFocusCountdownNotification(app)
                NotificationHelper.setPriorityDnd(app, false)
                if (FocusSessionPrefs.tryClaimSessionLog(app, sessionKey)) {
                    val strings = stringsFor(userProfile.value.language)
                    val courseLabel = p.linkedCourseName.ifBlank { strings.focusGeneralStudy }
                    viewModelScope.launch(kotlinx.coroutines.NonCancellable) {
                        repository.logFocusSession(
                            courseCode = p.linkedCourseCode,
                            courseName = courseLabel,
                            durationMinutes = p.durationMinutes,
                            modeLabel = p.modeLabel
                        )
                    }
                }
                _focusUiState.value = cur.copy(
                    isRunning = false,
                    isPaused = false,
                    remainingSeconds = p.durationMinutes * 60,
                    endEpochMillis = 0L,
                    completedBannerMinutes = p.durationMinutes
                )
            } else if (!cur.isRunning || cur.endEpochMillis != p.endEpochMillis) {
                _focusUiState.value = cur.copy(
                    isRunning = true,
                    isPaused = false,
                    remainingSeconds = remSec,
                    endEpochMillis = p.endEpochMillis,
                    durationMinutes = p.durationMinutes,
                    modeLabel = p.modeLabel,
                    linkedCourseCode = p.linkedCourseCode,
                    linkedCourseName = p.linkedCourseName
                )
                startFocusTicker()
            }
        } else if (p.isPaused) {
            if (cur.isRunning || !cur.isPaused || cur.remainingSeconds != p.remainingSeconds) {
                focusTickerJob?.cancel()
                _focusUiState.value = cur.copy(
                    isRunning = false,
                    isPaused = true,
                    remainingSeconds = p.remainingSeconds,
                    endEpochMillis = 0L
                )
            }
        } else if (!p.isRunning && !p.isPaused && (cur.isRunning || cur.isPaused)) {
            focusTickerJob?.cancel()
            _focusUiState.value = cur.copy(
                isRunning = false,
                isPaused = false,
                remainingSeconds = cur.durationMinutes * 60,
                endEpochMillis = 0L
            )
        }
    }

    // --- Reminders & Tasks ---
    fun addReminder(
        title: String,
        description: String,
        category: String,
        dueMillis: Long,
        priority: String,
        soundKey: String,
        repeatRule: String = "NONE",
        alertMode: String = ReminderItem.ALERT_MODE_FULL_SCREEN,
        customPhotoPath: String = "",
        customAudioLabel: String = ""
    ) {
        viewModelScope.launch {
            repository.insertReminder(
                ReminderItem(
                    title = title,
                    description = description,
                    category = category,
                    dueDateTimeMillis = dueMillis,
                    priority = priority,
                    soundKey = soundKey,
                    repeatRule = repeatRule,
                    alertMode = alertMode,
                    customPhotoPath = customPhotoPath,
                    customAudioLabel = customAudioLabel
                )
            )
        }
    }

    fun updateReminder(
        existing: ReminderItem,
        title: String,
        description: String,
        category: String,
        dueMillis: Long,
        priority: String,
        soundKey: String,
        repeatRule: String = existing.repeatRule,
        alertMode: String = existing.alertMode,
        customPhotoPath: String = existing.customPhotoPath,
        customAudioLabel: String = existing.customAudioLabel
    ) {
        viewModelScope.launch {
            if (existing.customPhotoPath.isNotBlank() && existing.customPhotoPath != customPhotoPath) {
                com.example.media.ReminderMediaManager.deleteOwnedAlarmPhoto(
                    getApplication(),
                    existing.customPhotoPath
                )
            }
            repository.updateReminder(
                existing.copy(
                    title = title,
                    description = description,
                    category = category,
                    dueDateTimeMillis = dueMillis,
                    priority = priority,
                    soundKey = soundKey,
                    repeatRule = repeatRule,
                    alertMode = alertMode,
                    customPhotoPath = customPhotoPath,
                    customAudioLabel = customAudioLabel
                )
            )
        }
    }

    fun toggleReminder(item: ReminderItem) {
        viewModelScope.launch {
            repository.toggleReminder(item)
        }
    }

    fun deleteReminder(item: ReminderItem) {
        viewModelScope.launch {
            repository.deleteReminder(item)
        }
    }

    // --- Academic Notification Settings ---
    fun updateAcademicSettings(settings: AcademicNotificationSettings) {
        viewModelScope.launch {
            repository.saveAcademicSettings(settings)
        }
    }

    fun toggleAutoAcademicNotifications(enabled: Boolean) {
        viewModelScope.launch {
            repository.saveAcademicSettings(
                academicSettings.value.copy(autoAcademicNotificationsEnabled = enabled)
            )
        }
    }

    // --- Audio Playback ---
    fun getAvailableSounds(): List<SoundInfo> {
        return SoundPlayer.getAllAvailableSounds(getApplication())
    }

    fun playSoundPreview(soundKey: String) {
        if (_currentPlayingSound.value == soundKey) {
            stopSoundPreview()
            return
        }
        _currentPlayingSound.value = soundKey
        SoundPlayer.playSound(getApplication(), soundKey) {
            if (_currentPlayingSound.value == soundKey) {
                _currentPlayingSound.value = null
            }
        }
    }

    fun stopSoundPreview() {
        _currentPlayingSound.value = null
        SoundPlayer.stopSound()
    }

    fun saveCustomAudio(uri: Uri, fileName: String) {
        val soundKey = SoundPlayer.saveCustomAudio(getApplication(), uri, fileName)
        if (soundKey != null) {
            playSoundPreview(soundKey)
        }
    }

    suspend fun importCustomReminderAudio(uri: Uri): com.example.media.ImportedAudioResult? =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            val ctx = getApplication<android.app.Application>()
            val displayName = com.example.media.ReminderMediaManager.getDisplayName(ctx, uri, "Custom Audio")
            val key = SoundPlayer.saveCustomAudio(ctx, uri, displayName) ?: return@withContext null
            com.example.media.ImportedAudioResult(
                soundKey = key,
                displayName = displayName.substringBeforeLast('.').ifBlank { displayName }
            )
        }

    suspend fun saveAlarmPhotoFromPicker(uri: Uri): String? =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            com.example.media.ReminderMediaManager.saveAlarmPhoto(getApplication(), uri)
        }

    fun sendTestNotification() {
        NotificationHelper.showTestNotification(getApplication())
    }

    suspend fun exportJsonBackup(): String {
        return repository.exportDataToJson()
    }

    suspend fun restoreBackup(parsed: com.example.data.BackupJsonCodec.ParsedBackup): com.example.data.BackupJsonCodec.BackupPreview {
        return repository.importDataFromJson(parsed)
    }

    fun refreshIfmCampusVenues(force: Boolean = false) {
        if (_ifmVenuesState.value.isSyncing) return
        val profile = userProfile.value
        if (!FreeVenuesFinder.isSupportedForUniversity(profile.university)) return
        if (profile.isTimetableSuspended) {
            FreeVenuesFinder.clearCachedIfmTimetables(getApplication())
            _ifmVenuesState.value = IfmVenuesSyncState(allStreamsSuspended = true)
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val appCtx = getApplication<Application>()
            val strings = stringsFor(profile.language)
            var cached = _ifmVenuesState.value.snapshot
            if (cached == null) {
                cached = FreeVenuesFinder.loadCachedSnapshot(appCtx)
            }
            _ifmVenuesState.value = _ifmVenuesState.value.copy(
                snapshot = cached,
                isSyncing = true,
                syncError = null,
                allStreamsSuspended = false
            )
            try {
                val token = profile.accessToken.takeIf { it.isNotBlank() }
                val meta = CloudSyncClient.fetchIfmVenuesReleaseMeta(token)
                if (meta == null) {
                    _ifmVenuesState.value = IfmVenuesSyncState(
                        snapshot = cached,
                        isSyncing = false,
                        isFromOfflineCache = cached != null,
                        syncError = if (cached == null) {
                            strings.freeVenuesOfflineNeedSync
                        } else {
                            strings.freeVenuesSyncFailedUsingCache
                        }
                    )
                    return@launch
                }
                if (meta.allSuspended) {
                    FreeVenuesFinder.clearCachedIfmTimetables(appCtx)
                    _ifmVenuesState.value = IfmVenuesSyncState(
                        snapshot = null,
                        isSyncing = false,
                        allStreamsSuspended = true
                    )
                    return@launch
                }
                if (!force && cached != null && cached.releaseFingerprint == meta.fingerprint) {
                    _ifmVenuesState.value = IfmVenuesSyncState(
                        snapshot = cached,
                        isSyncing = false,
                        isFromOfflineCache = false,
                        syncError = null
                    )
                    return@launch
                }
                val sessions = CloudSyncClient.fetchTimetableSessionsForStreamsPaginated(
                    streams = meta.activeNonSuspendedStreams,
                    accessToken = token
                )
                if (sessions == null) {
                    _ifmVenuesState.value = IfmVenuesSyncState(
                        snapshot = cached,
                        isSyncing = false,
                        isFromOfflineCache = cached != null,
                        syncError = if (cached == null) {
                            strings.freeVenuesOfflineNeedSync
                        } else {
                            strings.freeVenuesSyncFailedUsingCache
                        }
                    )
                    return@launch
                }
                val fresh = IfmVenuesSnapshot(
                    schemaVersion = FreeVenuesFinder.CACHE_SCHEMA_VERSION,
                    syncedAtMillis = System.currentTimeMillis(),
                    releaseFingerprint = meta.fingerprint,
                    activeStreamCount = meta.activeNonSuspendedStreams.size,
                    venues = meta.venues,
                    sessions = sessions
                )
                FreeVenuesFinder.saveCachedSnapshot(appCtx, fresh)
                _ifmVenuesState.value = IfmVenuesSyncState(
                    snapshot = fresh,
                    isSyncing = false,
                    isFromOfflineCache = false,
                    syncError = null
                )
            } catch (_: Throwable) {
                _ifmVenuesState.value = IfmVenuesSyncState(
                    snapshot = cached,
                    isSyncing = false,
                    isFromOfflineCache = cached != null,
                    syncError = if (cached == null) {
                        strings.freeVenuesOfflineNeedSync
                    } else {
                        strings.freeVenuesSyncFailedUsingCache
                    }
                )
            }
        }
    }

    // --- Phase 2: Personal Library & Academic Notes Actions ---

    fun importLocalPdf(
        uri: Uri,
        titleOverride: String? = null,
        category: String = LibraryDocumentEntity.CATEGORY_NOTES,
        courseCode: String = "",
        onResult: (Result<LibraryDocumentEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.importLocalPdf(uri, titleOverride, category, courseCode)
            onResult(res)
        }
    }

    fun refreshAdminLibraryCatalog() {
        viewModelScope.launch {
            _isSyncingLibrary.value = true
            val res = repository.fetchAdminLibraryCatalog()
            res.onSuccess { rows ->
                _cloudLibraryCatalog.value = rows
                _libraryCatalogOffline.value = false
            }.onFailure {
                _libraryCatalogOffline.value = true
            }
            _isSyncingLibrary.value = false
        }
    }

    fun downloadAdminLibraryDoc(
        row: CloudLibraryDocumentRow,
        onResult: (Result<LibraryDocumentEntity>) -> Unit = {}
    ) {
        if (_downloadingDocIds.value.contains(row.id)) return
        viewModelScope.launch {
            _downloadingDocIds.value = _downloadingDocIds.value + row.id
            val res = repository.downloadAdminLibraryDoc(row)
            _downloadingDocIds.value = _downloadingDocIds.value - row.id
            onResult(res)
        }
    }

    fun updateLibraryReadingProgress(docId: String, page: Int) {
        viewModelScope.launch {
            repository.updateLibraryReadingProgress(docId, page)
        }
    }

    fun toggleLibraryBookmark(docId: String, bookmarked: Boolean) {
        viewModelScope.launch {
            repository.toggleLibraryBookmark(docId, bookmarked)
        }
    }

    fun updateLibraryDocumentMetadata(
        docId: String,
        title: String,
        category: String,
        courseCode: String
    ) {
        viewModelScope.launch {
            repository.updateLibraryDocumentMetadata(docId, title, category, courseCode)
        }
    }

    fun deleteLibraryDocument(doc: LibraryDocumentEntity) {
        viewModelScope.launch {
            repository.deleteLibraryDocument(doc)
        }
    }

    fun saveStudyNote(note: StudyNoteEntity, onSaved: (StudyNoteEntity) -> Unit = {}) {
        viewModelScope.launch {
            val saved = repository.saveStudyNote(note)
            onSaved(saved)
        }
    }

    fun toggleStudyNotePinned(noteId: String, pinned: Boolean) {
        viewModelScope.launch {
            repository.toggleStudyNotePinned(noteId, pinned)
        }
    }

    fun toggleStudyNoteFavorite(noteId: String, favorite: Boolean) {
        viewModelScope.launch {
            repository.toggleStudyNoteFavorite(noteId, favorite)
        }
    }

    fun markStudyNoteAccessed(noteId: String) {
        viewModelScope.launch {
            repository.markStudyNoteAccessed(noteId)
        }
    }

    fun deleteStudyNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteStudyNote(noteId)
        }
    }

    fun syncStudyNotes(onDone: (Boolean) -> Unit = {}) {
        if (_isSyncingNotes.value) return
        viewModelScope.launch {
            _isSyncingNotes.value = true
            val res = repository.syncStudyNotes()
            _isSyncingNotes.value = false
            onDone(res.isSuccess)
        }
    }

    // --- Phase 3: Personal Goals Actions ---

    fun saveGoal(goal: PersonalGoalEntity) {
        viewModelScope.launch { repository.saveGoal(goal) }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch { repository.deleteGoal(goalId) }
    }

    fun syncGoals(onDone: (Boolean) -> Unit = {}) {
        if (_isSyncingGoals.value) return
        viewModelScope.launch {
            _isSyncingGoals.value = true
            val res = repository.syncGoals()
            _isSyncingGoals.value = false
            onDone(res.isSuccess)
        }
    }

    // --- Phase 3: Habit Tracker Actions ---

    fun saveHabit(habit: HabitItemEntity) {
        viewModelScope.launch { repository.saveHabit(habit) }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch { repository.deleteHabit(habitId) }
    }

    fun toggleHabitForToday(habitId: String) {
        viewModelScope.launch { repository.toggleHabitCompletionForToday(habitId) }
    }

    fun syncHabits(onDone: (Boolean) -> Unit = {}) {
        if (_isSyncingHabits.value) return
        viewModelScope.launch {
            _isSyncingHabits.value = true
            val res = repository.syncHabitsAndLogs()
            _isSyncingHabits.value = false
            onDone(res.isSuccess)
        }
    }

    // --- Phase 3: Device-Only Diary Actions (never synced) ---

    fun saveDiaryEntry(entry: DiaryEntryEntity) {
        viewModelScope.launch { repository.saveDiaryEntry(entry) }
    }

    fun deleteDiaryEntry(entry: DiaryEntryEntity) {
        viewModelScope.launch { repository.deleteDiaryEntry(entry) }
    }

    // --- Phase 4: Smart Companion Engine & Achievements Actions ---

    fun saveSmartPreferences(prefs: SmartPreferenceEntity) {
        viewModelScope.launch { repository.saveSmartPreferences(prefs) }
    }

    fun toggleSmartNotifications(enabled: Boolean) {
        viewModelScope.launch {
            repository.saveSmartPreferences(
                smartPreferences.value.copy(smartNotificationsEnabled = enabled)
            )
        }
    }

    fun dismissSmartSuggestion(suggestionId: String) {
        viewModelScope.launch { repository.dismissSmartSuggestion(suggestionId) }
    }

    fun openSmartRoute(route: String) {
        val target = when (route.uppercase(Locale.US)) {
            "TIMETABLE" -> AppScreen.TIMETABLE
            "ASSIGNMENTS" -> AppScreen.ASSIGNMENTS
            "FOCUS" -> AppScreen.FOCUS
            "HABITS" -> AppScreen.HABITS
            "GOALS" -> AppScreen.GOALS
            "DIARY" -> AppScreen.DIARY
            "LIBRARY" -> AppScreen.LIBRARY
            "GPA_TRACKER", "MARKS" -> AppScreen.GPA_TRACKER
            "SMART_PLAN" -> AppScreen.SMART_PLAN
            else -> AppScreen.DASHBOARD
        }
        navigateTo(target)
    }

    fun refreshAchievementProgress() {
        viewModelScope.launch {
            repository.evaluateAndPersistAchievements(
                streakState = _appStreakState.value,
                focusSessions = allFocusSessions.value,
                habitLogs = allHabitLogs.value,
                goals = allGoals.value,
                notes = allStudyNotes.value,
                libraryDocs = allLibraryDocuments.value
            )
            val userKey = userProfile.value.authUserId.ifBlank { "guest" }
            _appStreakState.value = AppStreakPrefs.loadState(getApplication(), userKey)
        }
    }

    fun syncAchievements(onDone: (Boolean) -> Unit = {}) {
        if (_isSyncingAchievements.value) return
        viewModelScope.launch {
            _isSyncingAchievements.value = true
            repository.evaluateAndPersistAchievements(
                streakState = _appStreakState.value,
                focusSessions = allFocusSessions.value,
                habitLogs = allHabitLogs.value,
                goals = allGoals.value,
                notes = allStudyNotes.value,
                libraryDocs = allLibraryDocuments.value
            )
            val res = repository.syncAchievementsAndXp()
            val userKey = userProfile.value.authUserId.ifBlank { "guest" }
            _appStreakState.value = AppStreakPrefs.loadState(getApplication(), userKey)
            _isSyncingAchievements.value = false
            onDone(res.isSuccess)
        }
    }
}


