package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.BuildConfig
import com.example.R
import com.example.data.AppReleaseCatalog
import com.example.data.FreeVenuesFinder
import com.example.data.HeroScheduleState
import com.example.data.ScheduleStateHelper
import com.example.data.model.AssignmentEntity
import com.example.data.model.TimetableItem
import com.example.i18n.AppStrings
import com.example.i18n.LocalAppStrings
import com.example.ui.AppScreen
import com.example.ui.FocusUiState
import com.example.ui.MainViewModel
import com.example.ui.components.AppUpdatesDialog
import com.example.ui.components.CampusNewsBottomSheet
import com.example.ui.components.CascadingProgramSelector
import com.example.ui.components.CompactStreakBar
import com.example.ui.components.DeveloperContactCard
import com.example.ui.components.EditorialPhotoCard
import com.example.ui.components.EditorialScrimMode
import com.example.ui.components.EndOfDayCompanion
import com.example.ui.components.FreeVenuesDialog
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.NewsTickerBanner
import com.example.ui.components.PremiumEmptyStateCard
import com.example.ui.components.PremiumHeroPanel
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.ReportErrorDialog
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusUpdatesCategoryDialog
import com.example.ui.components.StreakDetailsDialog
import com.example.ui.components.rememberStatusUpdatesState
import com.example.ui.components.resolveSelectionFromProfile
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.TimeThemeEngine
import com.example.ui.theme.resolveDefaultAvatarRes
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

private enum class DashboardTimelineFilter {
    ALL,
    LECTURES,
    TUT_LAB,
    DONE
}

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val context = LocalContext.current
    val bottomNavPadding = LocalBottomNavPadding.current

    val profile by viewModel.userProfile.collectAsState()
    val programs by viewModel.allPrograms.collectAsState()
    val timetables by viewModel.allTimetables.collectAsState()
    val reminders by viewModel.allReminders.collectAsState()
    val assignments by viewModel.allAssignments.collectAsState()
    val completedTodayIds by viewModel.todayCompletedSessionIds.collectAsState()
    val announcements by viewModel.activeAnnouncements.collectAsState()
    val category by viewModel.currentCategory.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()
    val appReleases by viewModel.appReleases.collectAsState()
    val latestUpdateCandidate by viewModel.latestUpdateCandidate.collectAsState()
    val availableUpdate by viewModel.availableUpdate.collectAsState()
    val focusState by viewModel.focusUiState.collectAsState()
    val appStreakState by viewModel.appStreakState.collectAsState()
    val latestStreakOutcome by viewModel.latestStreakOutcome.collectAsState()
    val openNewsSheetRequested by viewModel.openNewsSheetRequested.collectAsState()
    val ifmVenuesState by viewModel.ifmVenuesState.collectAsState()
    val habits by viewModel.allHabits.collectAsState()
    val habitLogs by viewModel.allHabitLogs.collectAsState()
    val goals by viewModel.allGoals.collectAsState()
    val notes by viewModel.allStudyNotes.collectAsState()
    val libraryDocs by viewModel.allLibraryDocuments.collectAsState()
    val focusSessions by viewModel.allFocusSessions.collectAsState()
    val routineLogs by viewModel.allRoutineLogs.collectAsState()
    val storedAchievements by viewModel.allAchievements.collectAsState()
    val xpEvents by viewModel.allXpEvents.collectAsState()
    val smartPrefs by viewModel.smartPreferences.collectAsState()
    val isIfmUser = remember(profile.university) {
        FreeVenuesFinder.isSupportedForUniversity(profile.university)
    }
    val activeTimetables = remember(timetables, category) {
        ScheduleStateHelper.filterUpcomingTimetables(timetables)
    }
    val smartSnapshot = remember(
        activeTimetables,
        assignments,
        habits,
        habitLogs,
        goals,
        focusSessions,
        routineLogs,
        smartPrefs.dismissedCooldownsJson,
        isSw
    ) {
        com.example.domain.SmartCompanionEngine.buildSnapshot(
            allTimetables = activeTimetables,
            assignments = assignments,
            habits = habits,
            habitLogs = habitLogs,
            goals = goals,
            focusSessions = focusSessions,
            routineLogs = routineLogs,
            dismissedCooldowns = com.example.domain.SmartCompanionEngine.decodeCooldowns(smartPrefs.dismissedCooldownsJson),
            isSwahili = isSw
        )
    }
    val achievementOverview = remember(
        appStreakState,
        focusSessions,
        habitLogs,
        goals,
        notes,
        libraryDocs,
        storedAchievements,
        xpEvents
    ) {
        val bonusXp = xpEvents.filter { it.sourceType != "BADGE" }.sumOf { it.xpAmount }
        com.example.domain.AchievementEngine.evaluate(
            streak = appStreakState,
            focusSessions = focusSessions,
            habitLogs = habitLogs,
            goals = goals,
            notes = notes,
            libraryDocs = libraryDocs,
            storedStates = storedAchievements.associateBy { it.badgeId },
            bonusXpEventsTotal = bonusXp
        )
    }

    var showQuickActionsMenu by remember { mutableStateOf(false) }
    var showSwitchGroupDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showNewsSheet by remember { mutableStateOf(false) }
    var showAppUpdatesDialog by remember { mutableStateOf(false) }
    var showStatusUpdatesDialog by remember { mutableStateOf(false) }
    var showStreakDetailsDialog by remember { mutableStateOf(false) }
    var showReportErrorDialog by remember { mutableStateOf(false) }
    var showFreeVenuesDialog by remember { mutableStateOf(false) }
    var assignmentQuickAddTarget by remember { mutableStateOf<TimetableItem?>(null) }
    var timelineFilter by remember { mutableStateOf(DashboardTimelineFilter.ALL) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val hasAppUpdateAvailable = remember(appReleases, latestUpdateCandidate, availableUpdate) {
        val newestRemoteCode = maxOf(
            latestUpdateCandidate?.latestAppVersion ?: 0,
            availableUpdate?.latestAppVersion ?: 0,
            appReleases.firstOrNull()?.versionCode ?: 0
        )
        newestRemoteCode > BuildConfig.VERSION_CODE
    }

    LaunchedEffect(openNewsSheetRequested) {
        if (openNewsSheetRequested) {
            showNewsSheet = true
            viewModel.markAllAnnouncementsRead()
            viewModel.consumeOpenNewsSheet()
        }
    }

    LaunchedEffect(syncMessage) {
        if (syncMessage != null) {
            Toast.makeText(context, syncMessage, Toast.LENGTH_SHORT).show()
            viewModel.clearSyncMessage()
        }
    }

    val currentDayOfWeek = remember(category) {
        ScheduleStateHelper.calendarDayToIsoDay(Calendar.getInstance().get(Calendar.DAY_OF_WEEK))
    }

    val todayTimetables by remember(activeTimetables, currentDayOfWeek) {
        derivedStateOf {
            activeTimetables
                .filter { it.dayOfWeek == currentDayOfWeek && it.isEnabled }
                .sortedBy { it.startTime }
        }
    }

    val lecturesCount by remember(todayTimetables) {
        derivedStateOf {
            todayTimetables.count {
                it.type.equals("Lecture", ignoreCase = true) ||
                    it.type.equals("Theory", ignoreCase = true)
            }
        }
    }
    val tutorialsCount by remember(todayTimetables) {
        derivedStateOf {
            todayTimetables.count {
                it.type.equals("Tutorial", ignoreCase = true) ||
                    it.type.equals("Seminar", ignoreCase = true) ||
                    it.type.contains("Practical", ignoreCase = true)
            }
        }
    }
    val pendingAssignmentsCount by remember(assignments) {
        derivedStateOf { assignments.count { !it.isCompleted } }
    }
    val doneCount by remember(todayTimetables, completedTodayIds) {
        derivedStateOf { todayTimetables.count { it.id in completedTodayIds } }
    }
    val filteredTodayTimetables by remember(todayTimetables, timelineFilter, completedTodayIds) {
        derivedStateOf {
            when (timelineFilter) {
                DashboardTimelineFilter.ALL -> todayTimetables
                DashboardTimelineFilter.LECTURES -> todayTimetables.filter {
                    it.type.equals("Lecture", ignoreCase = true) ||
                        it.type.equals("Theory", ignoreCase = true)
                }
                DashboardTimelineFilter.TUT_LAB -> todayTimetables.filter {
                    it.type.equals("Tutorial", ignoreCase = true) ||
                        it.type.equals("Seminar", ignoreCase = true) ||
                        it.type.contains("Practical", ignoreCase = true)
                }
                DashboardTimelineFilter.DONE -> todayTimetables.filter { it.id in completedTodayIds }
            }
        }
    }
    val upcomingOfficialTests by remember(assignments, category, profile.isTimetableSuspended, profile.officialTestsEnabled) {
        derivedStateOf {
            if (profile.isTimetableSuspended || !profile.officialTestsEnabled) {
                emptyList()
            } else {
                val cutoff = System.currentTimeMillis() - 2L * 3_600_000L
                assignments
                    .filter { it.officialKey.isNotBlank() && !it.isCompleted && it.dueDateTimeMillis >= cutoff }
                    .sortedBy { it.dueDateTimeMillis }
            }
        }
    }
    val nextOfficialTest = upcomingOfficialTests.firstOrNull()

    val displayLocale = remember(strings.languageCode) {
        if (isSw) Locale("sw") else Locale.getDefault()
    }
    val timeFmt = remember(displayLocale) { SimpleDateFormat("h:mm a", displayLocale) }
    val dateFmt = remember(displayLocale) { SimpleDateFormat("EEE, d MMM yyyy", displayLocale) }
    val hhmmFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }

    val now = remember(category) { Date() }
    val currentTimeStr = remember(now) { hhmmFmt.format(now) }
    val timeFormat = remember(now, timeFmt) { timeFmt.format(now) }
    val dateFormat = remember(now, dateFmt) { dateFmt.format(now) }

    val statusUpdatesState = rememberStatusUpdatesState(
        announcements = announcements,
        todayClasses = todayTimetables,
        currentTimeStr = currentTimeStr,
        universityLabel = profile.university,
        onMarkAnnouncementRead = { announcementId ->
            viewModel.markAnnouncementRead(announcementId)
        }
    )

    val heroState by remember(timetables, currentDayOfWeek, currentTimeStr) {
        derivedStateOf {
            ScheduleStateHelper.computeHeroState(
                allTimetables = timetables,
                currentDayOfWeek = currentDayOfWeek,
                currentTimeStr = currentTimeStr
            )
        }
    }

    val displayName = profile.name.ifBlank { strings.studentDefault }
    val groupSummary = if (profile.groupName == "ALL") {
        strings.all
    } else {
        strings.groupLabel(profile.groupName.removePrefix("G"))
    }
    val greetingMessage = remember(category, displayName, strings.languageCode) {
        TimeThemeEngine.getRandomGreeting(category, displayName, strings.languageCode)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 680.dp
        val graceStatus = com.example.data.PlanEntitlementHelper.evaluate(profile)
        val showGraceNotice = graceStatus.billingEnabled && graceStatus.showEndingSoonNotice
        val timelineHeaderIndex = 4 +
            (if (showGraceNotice) 1 else 0) +
            (if (profile.isTimetableSuspended) 1 else 0) +
            1 + // greeting
            (if (isWide) 1 else 2) + // overview / next_up
            1 + // study_focus_card
            (if (nextOfficialTest != null) 1 else 0)

        val jumpToTimeline: (DashboardTimelineFilter) -> Unit = { filter ->
            timelineFilter = filter
            coroutineScope.launch {
                listState.animateScrollToItem(index = timelineHeaderIndex)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 28.dp + bottomNavPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Editorial Welcome Header with Quick Actions Menu + Sign Out
            item(key = "header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(2.dp, palette.accentText, CircleShape)
                            .clickable { viewModel.navigateTo(AppScreen.PERSONALISATION) }
                            .testTag("dashboard_profile_avatar"),
                        contentAlignment = Alignment.Center
                    ) {
                        val avatarPath = profile.avatarUri
                        val avatarFile = remember(avatarPath) { avatarPath?.let { File(it) } }
                        if (avatarFile != null && avatarFile.exists()) {
                            AsyncImage(
                                model = remember(avatarFile.absolutePath) {
                                    ImageRequest.Builder(context)
                                        .data(avatarFile)
                                        .size(200, 200)
                                        .build()
                                },
                                contentDescription = strings.navPersonalise,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Image(
                                painter = painterResource(id = resolveDefaultAvatarRes(profile.themeStyle)),
                                contentDescription = strings.navPersonalise,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = strings.helloUser(displayName, ""),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${profile.stream} • $groupSummary • $dateFormat • $timeFormat",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box {
                        Surface(
                            color = palette.cardBackground,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, palette.cardStrokeBrush),
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = { showQuickActionsMenu = true },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("dashboard_more_actions_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = strings.quickActionsMenuDesc,
                                    tint = palette.accentText
                                )
                            }
                        }
                        if (statusUpdatesState.unreadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 4.dp, end = 4.dp)
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(AppStatusColors.Success)
                            )
                        }

                        DropdownMenu(
                            expanded = showQuickActionsMenu,
                            onDismissRequest = { showQuickActionsMenu = false },
                            modifier = Modifier
                                .background(palette.surface)
                                .widthIn(min = 228.dp)
                        ) {
                            QuickMenuItem(
                                icon = Icons.Default.Campaign,
                                label = strings.navStatusUpdates,
                                badge = if (statusUpdatesState.unreadCount > 0) "${statusUpdatesState.unreadCount}" else null,
                                textColor = palette.textPrimary,
                                badgeColor = AppStatusColors.Success,
                                onClick = {
                                    showQuickActionsMenu = false
                                    showStatusUpdatesDialog = true
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.CenterFocusStrong,
                                label = strings.navFocus,
                                badge = if (focusState.isRunning || focusState.isPaused) "LIVE" else null,
                                textColor = palette.textPrimary,
                                badgeColor = palette.primary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.FOCUS)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.CalendarMonth,
                                label = strings.navTimetable,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.TIMETABLE)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.AutoMirrored.Filled.Assignment,
                                label = strings.navAssignments,
                                badge = if (pendingAssignmentsCount > 0) "$pendingAssignmentsCount" else null,
                                textColor = palette.textPrimary,
                                badgeColor = palette.primary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.ASSIGNMENTS)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.Notifications,
                                label = strings.navReminders,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.REMINDERS)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.Alarm,
                                label = strings.navRoutine,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.ROUTINE)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.DateRange,
                                label = strings.navCalendar,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.CALENDAR)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.MenuBook,
                                label = strings.navLibrary,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.LIBRARY)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.EditNote,
                                label = strings.navNotes,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.NOTES)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.Flag,
                                label = strings.navGoals,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.GOALS)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.TrackChanges,
                                label = strings.navHabits,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.HABITS)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.Lock,
                                label = strings.navDiary,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.DIARY)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.AutoAwesome,
                                label = strings.navSmartPlan,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.SMART_PLAN)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.EmojiEvents,
                                label = strings.navAchievements,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.ACHIEVEMENTS)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.AutoMirrored.Filled.TrendingUp,
                                label = strings.navProgress,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.PROGRESS)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.Palette,
                                label = strings.navPersonalise,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.PERSONALISATION)
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.Settings,
                                label = strings.navSettings,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    viewModel.navigateTo(AppScreen.SETTINGS)
                                }
                            )
                            HorizontalDivider(color = palette.cardBorder)
                            if (isIfmUser) {
                                QuickMenuItem(
                                    icon = Icons.Default.AccountBalance,
                                    label = strings.freeVenuesTitle,
                                    badge = strings.comingSoonBadge,
                                    textColor = palette.textPrimary,
                                    badgeColor = AppStatusColors.Success,
                                    onClick = {
                                        showQuickActionsMenu = false
                                        showFreeVenuesDialog = true
                                    }
                                )
                            }
                            QuickMenuItem(
                                icon = Icons.Default.Share,
                                label = strings.inviteClassmatesTitle,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    val shareText = AppReleaseCatalog.buildInviteShareText(profile.stream, isSw)
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, strings.appName)
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, strings.inviteClassmatesTitle))
                                }
                            )
                            QuickMenuItem(
                                icon = Icons.Default.BugReport,
                                label = strings.reportErrorCardLabel,
                                textColor = palette.textPrimary,
                                onClick = {
                                    showQuickActionsMenu = false
                                    showReportErrorDialog = true
                                }
                            )
                            QuickMenuItem(
                                icon = if (hasAppUpdateAvailable) Icons.Default.SystemUpdate else Icons.Default.CheckCircle,
                                label = strings.navAppUpdates,
                                badge = if (hasAppUpdateAvailable) strings.appUpdatesBadgeUpdate else null,
                                textColor = palette.textPrimary,
                                badgeColor = AppStatusColors.Success,
                                onClick = {
                                    showQuickActionsMenu = false
                                    showAppUpdatesDialog = true
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        color = palette.cardBackground,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, palette.cardStrokeBrush),
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = { showSignOutDialog = true },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("dashboard_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = strings.signOutTitle,
                                tint = AppStatusColors.Danger
                            )
                        }
                    }
                }
            }

            // 2. Slim News & Live Schedule Ticker Banner
            item(key = "news_ticker") {
                NewsTickerBanner(
                    announcements = announcements,
                    todayClasses = todayTimetables,
                    currentTimeStr = currentTimeStr,
                    reducedMotion = profile.reducedMotion,
                    onClick = {
                        showNewsSheet = true
                        viewModel.markAllAnnouncementsRead()
                    }
                )
            }

            // 2b. Compact Daily App Visit Streak Bar
            item(key = "daily_app_streak") {
                CompactStreakBar(
                    streakState = appStreakState,
                    latestOutcome = latestStreakOutcome,
                    reducedMotion = profile.reducedMotion,
                    onClick = { showStreakDetailsDialog = true }
                )
            }

            // 3. Quick Stream & Group Switcher + Timetable Access Bar
            item(key = "stream_switcher") {
                PremiumSurfaceCard(
                    shape = RoundedCornerShape(AppRadii.lg),
                    contentPadding = 16.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${profile.university} • ${profile.campus} • ${strings.yearLabel(profile.yearLevel)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Text(
                                text = "${profile.stream} • $groupSummary",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                        }
                        StatusPill(
                            text = profile.stream,
                            accentColor = palette.accentText
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { showSwitchGroupDialog = true },
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(AppRadii.md),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("dashboard_change_stream_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSyncing) strings.syncingText else strings.changeStreamBtn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        GradientPrimaryButton(
                            onClick = { viewModel.navigateTo(AppScreen.TIMETABLE) },
                            shape = RoundedCornerShape(AppRadii.md),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("dashboard_open_timetable_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.viewTimetableBtn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 3a. Quiet 7-day grace-period reminder (strictly hidden while billing is disabled)
            if (showGraceNotice) {
                item(key = "grace_ending_soon_notice") {
                    val isSwLang = profile.language.equals("sw", ignoreCase = true)
                    val endDateLabel = com.example.data.PlanEntitlementHelper.formatGraceEndDate(
                        graceStatus.graceEndsAtMillis,
                        isSwLang
                    )
                    Surface(
                        onClick = { viewModel.navigateTo(AppScreen.SETTINGS) },
                        color = palette.cardBackground,
                        shape = RoundedCornerShape(AppRadii.md),
                        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_grace_ending_notice")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = if (isSwLang) "Taarifa ya muda wa majaribio" else "Grace period notice",
                                tint = palette.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isSwLang) {
                                    "Muda wako wa majaribio kamili unaisha baada ya siku ${graceStatus.daysRemaining} ($endDateLabel). Hakuna malipo ya kiotomatiki."
                                } else {
                                    "Your full-access grace period ends in ${graceStatus.daysRemaining} day${if (graceStatus.daysRemaining == 1) "" else "s"} ($endDateLabel). No auto-charge."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // 3b. Remote Suspension / Technical Issue Notice Card
            if (profile.isTimetableSuspended) {
                item(key = "timetable_suspended_banner") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                        shape = RoundedCornerShape(AppRadii.lg),
                        border = BorderStroke(1.dp, AppStatusColors.WarningCoral.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_timetable_suspended_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AppStatusColors.WarningCoral.copy(alpha = 0.09f))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = strings.timetableSuspendedTitle,
                                    tint = AppStatusColors.WarningCoral,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = strings.timetableSuspendedTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AppStatusColors.WarningCoral
                                )
                            }
                            Text(
                                text = profile.timetableSuspensionMessage.ifBlank { strings.timetableSuspendedDefaultBody },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = strings.timetableSuspendedHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            // 4. Primary Smart Plan Hero Card (replaces Greeting Banner while keeping a subtle greeting tag)
            item(key = "smart_plan_hero") {
                val topHint = smartSnapshot.suggestions.firstOrNull()
                val nextWindow = smartSnapshot.freeStudyWindows.firstOrNull()
                EditorialPhotoCard(
                    backgroundImageRes = R.drawable.img_card_study_desk,
                    scrimMode = EditorialScrimMode.LEFT_TO_RIGHT,
                    shape = RoundedCornerShape(AppRadii.lg),
                    contentPadding = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.navigateTo(AppScreen.SMART_PLAN) }
                        .testTag("dashboard_smart_plan_hero")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = strings.navSmartPlan,
                                tint = palette.editorialAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${TimeThemeEngine.getCategoryLabel(category, strings.languageCode).uppercase()} · ${strings.navSmartPlan.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = palette.editorialAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            onClick = { viewModel.navigateTo(AppScreen.ACHIEVEMENTS) },
                            color = Color.Black.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, palette.editorialAccent.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(AppRadii.full),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dashboard_xp_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = strings.navAchievements,
                                    tint = palette.editorialAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${achievementOverview.totalXp} XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = greetingMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onEditorialPrimary.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = topHint?.title ?: smartSnapshot.nextActivityHeadline,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.onEditorialPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = topHint?.detail ?: smartSnapshot.nextActivitySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onEditorialPrimary.copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (nextWindow != null) {
                            Surface(
                                onClick = { viewModel.navigateTo(AppScreen.FOCUS) },
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                shape = RoundedCornerShape(AppRadii.full),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("dashboard_smart_window_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Timer,
                                        contentDescription = strings.smartStudyWindowsTitle,
                                        tint = palette.editorialAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${nextWindow.startTime}–${nextWindow.endTime} · ${nextWindow.durationMinutes}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Surface(
                            onClick = {
                                if (topHint != null) viewModel.openSmartRoute(topHint.targetRoute)
                                else viewModel.navigateTo(AppScreen.SMART_PLAN)
                            },
                            color = palette.editorialAccent,
                            shape = RoundedCornerShape(AppRadii.full),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dashboard_smart_plan_cta")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (topHint != null) strings.smartOpen else strings.navSmartPlan,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1A140B)
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowForward,
                                    contentDescription = strings.navSmartPlan,
                                    tint = Color(0xFF1A140B),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 5 & 6. Today's Overview Grid + Smart Hero Panel (side-by-side bento on tablets, stacked on phones)
            if (isWide) {
                item(key = "wide_hero_bento") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        DashboardHeroPanel(
                            heroState = heroState,
                            displayName = displayName,
                            reducedMotion = profile.reducedMotion,
                            modifier = Modifier.weight(1.2f)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionHeaderRow(title = strings.todaysOverviewTitle)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OverviewStatCard(
                                    title = strings.statLectures,
                                    count = "$lecturesCount",
                                    icon = Icons.AutoMirrored.Filled.MenuBook,
                                    isSelected = timelineFilter == DashboardTimelineFilter.LECTURES,
                                    testTag = "overview_stat_lectures",
                                    onClick = { jumpToTimeline(DashboardTimelineFilter.LECTURES) },
                                    modifier = Modifier.weight(1f)
                                )
                                OverviewStatCard(
                                    title = strings.statTutLab,
                                    count = "$tutorialsCount",
                                    icon = Icons.Default.School,
                                    isSelected = timelineFilter == DashboardTimelineFilter.TUT_LAB,
                                    testTag = "overview_stat_tut_lab",
                                    onClick = { jumpToTimeline(DashboardTimelineFilter.TUT_LAB) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OverviewStatCard(
                                    title = strings.statTasks,
                                    count = "$pendingAssignmentsCount",
                                    icon = Icons.AutoMirrored.Filled.Assignment,
                                    isSelected = false,
                                    testTag = "overview_stat_tasks",
                                    onClick = { viewModel.navigateTo(AppScreen.ASSIGNMENTS) },
                                    modifier = Modifier.weight(1f)
                                )
                                OverviewStatCard(
                                    title = strings.statDone,
                                    count = "$doneCount",
                                    icon = Icons.Default.CheckCircle,
                                    isSelected = timelineFilter == DashboardTimelineFilter.DONE,
                                    testTag = "overview_stat_done",
                                    onClick = { jumpToTimeline(DashboardTimelineFilter.DONE) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            } else {
                item(key = "overview") {
                    SectionHeaderRow(title = strings.todaysOverviewTitle)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OverviewStatCard(
                            title = strings.statLectures,
                            count = "$lecturesCount",
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            isSelected = timelineFilter == DashboardTimelineFilter.LECTURES,
                            testTag = "overview_stat_lectures",
                            onClick = { jumpToTimeline(DashboardTimelineFilter.LECTURES) },
                            modifier = Modifier.weight(1f)
                        )
                        OverviewStatCard(
                            title = strings.statTutLab,
                            count = "$tutorialsCount",
                            icon = Icons.Default.School,
                            isSelected = timelineFilter == DashboardTimelineFilter.TUT_LAB,
                            testTag = "overview_stat_tut_lab",
                            onClick = { jumpToTimeline(DashboardTimelineFilter.TUT_LAB) },
                            modifier = Modifier.weight(1f)
                        )
                        OverviewStatCard(
                            title = strings.statTasks,
                            count = "$pendingAssignmentsCount",
                            icon = Icons.AutoMirrored.Filled.Assignment,
                            isSelected = false,
                            testTag = "overview_stat_tasks",
                            onClick = { viewModel.navigateTo(AppScreen.ASSIGNMENTS) },
                            modifier = Modifier.weight(1f)
                        )
                        OverviewStatCard(
                            title = strings.statDone,
                            count = "$doneCount",
                            icon = Icons.Default.CheckCircle,
                            isSelected = timelineFilter == DashboardTimelineFilter.DONE,
                            testTag = "overview_stat_done",
                            onClick = { jumpToTimeline(DashboardTimelineFilter.DONE) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "next_up") {
                    DashboardHeroPanel(
                        heroState = heroState,
                        displayName = displayName,
                        reducedMotion = profile.reducedMotion
                    )
                }
            }

            // 7. Study Focus Mode Card
            item(key = "study_focus_card") {
                StudyFocusDashboardCard(
                    focusState = focusState,
                    reducedMotion = profile.reducedMotion,
                    onClick = { viewModel.navigateTo(AppScreen.FOCUS) }
                )
            }

            // 8. Scheduled Test Countdown Banner
            if (nextOfficialTest != null) {
                item(key = "official_test_banner") {
                    NextOfficialTestBanner(
                        test = nextOfficialTest,
                        totalRemaining = upcomingOfficialTests.size,
                        isSw = isSw,
                        onClick = { viewModel.openAssignmentsWithFilter("EXAM") }
                    )
                }
            }

            // 9. Today's Academic Timeline Header
            item(key = "timeline_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeaderRow(
                        title = strings.todaysTimelineTitle,
                        actionLabel = strings.viewFullWeek,
                        onActionClick = { viewModel.navigateTo(AppScreen.TIMETABLE) }
                    )
                    if (timelineFilter != DashboardTimelineFilter.ALL) {
                        val activeLabel = when (timelineFilter) {
                            DashboardTimelineFilter.LECTURES -> strings.statLectures
                            DashboardTimelineFilter.TUT_LAB -> strings.statTutLab
                            DashboardTimelineFilter.DONE -> strings.statDone
                            DashboardTimelineFilter.ALL -> strings.all
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = { timelineFilter = DashboardTimelineFilter.ALL },
                                color = palette.primaryContainer,
                                shape = RoundedCornerShape(AppRadii.full),
                                border = BorderStroke(1.dp, palette.accentText.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("timeline_clear_filter_pill")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = if (isSw) "Inaonyesha: $activeLabel" else "Showing: $activeLabel",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.onPrimaryContainer
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = if (isSw) "Ondoa kichujio" else "Clear filter",
                                        tint = palette.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (todayTimetables.isEmpty()) {
                item(key = "empty_timeline") {
                    PremiumEmptyStateCard(
                        icon = Icons.Default.EventAvailable,
                        title = strings.cardNoClassesToday,
                        body = strings.emptyTimelineBody
                    )
                }
            } else if (filteredTodayTimetables.isEmpty()) {
                item(key = "empty_filtered_timeline") {
                    val emptyTitle = when (timelineFilter) {
                        DashboardTimelineFilter.LECTURES -> if (isSw) "Hakuna mihadhara leo" else "No lectures today"
                        DashboardTimelineFilter.TUT_LAB -> if (isSw) "Hakuna semina au maabara leo" else "No tutorials or labs today"
                        DashboardTimelineFilter.DONE -> if (isSw) "Hakuna kipindi kilichokamilika bado" else "No completed sessions yet"
                        DashboardTimelineFilter.ALL -> strings.cardNoClassesToday
                    }
                    val emptyBody = if (isSw) {
                        "Gusa hapa chini kuona vipindi vyako vyote vya leo."
                    } else {
                        "Tap below to return to all of today's scheduled sessions."
                    }
                    PremiumEmptyStateCard(
                        icon = Icons.Default.FilterListOff,
                        title = emptyTitle,
                        body = emptyBody,
                        ctaLabel = if (isSw) "Onyesha zote" else "Show all sessions",
                        ctaTestTag = "timeline_show_all_button",
                        onCtaClick = { timelineFilter = DashboardTimelineFilter.ALL }
                    )
                }
            } else if (isWide) {
                val pairs = filteredTodayTimetables.chunked(2)
                items(pairs, key = { row -> row.joinToString("_") { it.id.toString() } }) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        rowItems.forEach { item ->
                            val pendingForCourse = remember(assignments, item.courseCode, item.courseName) {
                                assignments.count { asg ->
                                    !asg.isCompleted && (
                                        (item.courseCode.isNotBlank() && asg.courseCode.equals(item.courseCode, ignoreCase = true)) ||
                                            asg.courseName.equals(item.courseName, ignoreCase = true)
                                        )
                                }
                            }
                            ClassTimelineCard(
                                item = item,
                                isEnded = item.endTime <= currentTimeStr,
                                isSessionCompleted = item.id in completedTodayIds,
                                pendingCourseAssignmentsCount = pendingForCourse,
                                onToggleDone = { viewModel.toggleSessionCompleted(item) },
                                onQuickAddAssignment = { assignmentQuickAddTarget = item },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(filteredTodayTimetables, key = { it.id }) { item ->
                    val pendingForCourse = remember(assignments, item.courseCode, item.courseName) {
                        assignments.count { asg ->
                            !asg.isCompleted && (
                                (item.courseCode.isNotBlank() && asg.courseCode.equals(item.courseCode, ignoreCase = true)) ||
                                    asg.courseName.equals(item.courseName, ignoreCase = true)
                                )
                        }
                    }
                    ClassTimelineCard(
                        item = item,
                        isEnded = item.endTime <= currentTimeStr,
                        isSessionCompleted = item.id in completedTodayIds,
                        pendingCourseAssignmentsCount = pendingForCourse,
                        onToggleDone = { viewModel.toggleSessionCompleted(item) },
                        onQuickAddAssignment = { assignmentQuickAddTarget = item }
                    )
                }
            }

            // 10. One-Tap WhatsApp Developer Contact Footer
            item(key = "developer_footer") {
                DeveloperContactCard()
            }
        }
    }

    if (showSwitchGroupDialog) {
        var selection by remember(profile, programs) {
            mutableStateOf(resolveSelectionFromProfile(programs, profile))
        }

        AlertDialog(
            onDismissRequest = { showSwitchGroupDialog = false },
            shape = RoundedCornerShape(AppRadii.xl),
            containerColor = palette.surface,
            title = {
                Text(
                    strings.switchProgrammeTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            },
            text = {
                Box(modifier = Modifier.heightIn(max = 420.dp)) {
                    CascadingProgramSelector(
                        programs = programs,
                        selection = selection,
                        onSelectionChange = { selection = it }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.switchProgramSelection(
                            university = selection.university,
                            campus = selection.campus,
                            course = selection.course,
                            yearLevel = selection.yearLevel,
                            newStream = selection.stream,
                            newGroup = selection.groupName
                        )
                        showSwitchGroupDialog = false
                        viewModel.navigateTo(AppScreen.TIMETABLE)
                    },
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text(strings.switchAndView, color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showSwitchGroupDialog = false }) {
                        Text(strings.cancel, color = palette.textSecondary)
                    }
                    TextButton(
                        onClick = {
                            viewModel.switchProgramSelection(
                                university = selection.university,
                                campus = selection.campus,
                                course = selection.course,
                                yearLevel = selection.yearLevel,
                                newStream = selection.stream,
                                newGroup = selection.groupName
                            )
                            showSwitchGroupDialog = false
                        }
                    ) {
                        Text(strings.applyLabel, color = palette.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        )
    }

    if (showStreakDetailsDialog) {
        StreakDetailsDialog(
            streakState = appStreakState,
            reducedMotion = profile.reducedMotion,
            onDismiss = { showStreakDetailsDialog = false }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            shape = RoundedCornerShape(AppRadii.xl),
            containerColor = palette.surface,
            title = {
                Text(
                    strings.signOutTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            },
            text = {
                val accountLabel = profile.phoneNumber.ifBlank { profile.email }.ifBlank { strings.studentDefault }
                Text(
                    text = strings.signOutConfirmBody(accountLabel),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        viewModel.signOut()
                    },
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = ButtonDefaults.buttonColors(containerColor = AppStatusColors.Danger)
                ) {
                    Text(strings.signOutTitle, color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }

    if (showNewsSheet) {
        CampusNewsBottomSheet(
            announcements = announcements,
            todayClasses = todayTimetables,
            currentTimeStr = currentTimeStr,
            streamName = profile.stream,
            onDismiss = { showNewsSheet = false }
        )
    }

    if (showAppUpdatesDialog) {
        AppUpdatesDialog(
            releases = appReleases,
            availableUpdate = latestUpdateCandidate ?: availableUpdate,
            isChecking = isSyncing,
            onCheckNow = { viewModel.checkForUpdates(manual = true) },
            onDismiss = { showAppUpdatesDialog = false }
        )
    }

    if (showStatusUpdatesDialog) {
        StatusUpdatesCategoryDialog(
            state = statusUpdatesState,
            hasAppUpdateAvailable = hasAppUpdateAvailable,
            reducedMotion = profile.reducedMotion,
            onMarkAllAnnouncementsRead = { viewModel.markAllAnnouncementsRead() },
            onOpenNewsSheet = {
                showNewsSheet = true
                viewModel.markAllAnnouncementsRead()
            },
            onOpenAppUpdates = { showAppUpdatesDialog = true },
            onOpenTimetable = { viewModel.navigateTo(AppScreen.TIMETABLE) },
            onDismiss = { showStatusUpdatesDialog = false }
        )
    }

    if (showReportErrorDialog) {
        ReportErrorDialog(
            profile = profile,
            onDismiss = { showReportErrorDialog = false }
        )
    }

    if (showFreeVenuesDialog && isIfmUser) {
        FreeVenuesDialog(
            university = profile.university,
            syncState = ifmVenuesState,
            isTimetableSuspended = profile.isTimetableSuspended,
            suspensionMessage = profile.timetableSuspensionMessage,
            onRefreshLive = { force -> viewModel.refreshIfmCampusVenues(force) },
            initialDayOfWeek = currentDayOfWeek,
            onDismiss = { showFreeVenuesDialog = false }
        )
    }

    assignmentQuickAddTarget?.let { target ->
        AddEditAssignmentDialog(
            viewModel = viewModel,
            timetables = timetables,
            initialCourseCode = target.courseCode,
            initialCourseName = target.courseName,
            initialLecturer = target.lecturer,
            onDismiss = { assignmentQuickAddTarget = null },
            onSave = { title, courseCode, courseName, lecturer, dueMillis, notes, n3d, n1d, n6h, n1h, nDue, sound, itemCategory, venue, n7d, n2h ->
                viewModel.addAssignment(
                    title = title,
                    courseCode = courseCode,
                    courseName = courseName,
                    lecturer = lecturer,
                    dueDateTimeMillis = dueMillis,
                    notes = notes,
                    notifyThreeDaysBefore = n3d,
                    notifyOneDayBefore = n1d,
                    notifySixHoursBefore = n6h,
                    notifyOneHourBefore = n1h,
                    notifyAtDueTime = nDue,
                    soundKey = sound,
                    itemCategory = itemCategory,
                    venue = venue,
                    notifySevenDaysBefore = n7d,
                    notifyTwoHoursBefore = n2h
                )
                assignmentQuickAddTarget = null
            }
        )
    }
}

@Composable
private fun DashboardHeroPanel(
    heroState: HeroScheduleState,
    displayName: String,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current

    PremiumHeroPanel(
        modifier = modifier.testTag("card_next_up"),
        backgroundImageRes = R.drawable.img_card_lecture_hall,
        scrimMode = EditorialScrimMode.LEFT_TO_RIGHT,
        contentPadding = 20.dp
    ) {
        when (heroState) {
            is HeroScheduleState.UpcomingOrActive -> {
                val currentNext = heroState.item
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StatusPill(
                        text = if (heroState.isLiveNow) strings.cardLiveNow else strings.cardNextUp,
                        accentColor = if (heroState.isLiveNow) AppStatusColors.Success else palette.editorialAccent,
                        filled = true,
                        contentColor = if (heroState.isLiveNow) Color.White else palette.onEditorialAccent
                    )
                    Text(
                        text = localizedSessionType(currentNext.type, strings),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.editorialAccent
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = currentNext.courseName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.onEditorialPrimary
                )
                if (currentNext.courseCode.isNotBlank() && !currentNext.courseCode.equals(currentNext.courseName, ignoreCase = true)) {
                    Text(
                        text = currentNext.courseCode,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onEditorialSecondary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = palette.editorialAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${currentNext.startTime} – ${currentNext.endTime}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onEditorialPrimary
                        )
                    }

                    if (currentNext.room.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Place,
                                contentDescription = null,
                                tint = palette.editorialAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = currentNext.room,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onEditorialPrimary
                            )
                        }
                    }
                }

                if (currentNext.lecturer.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = strings.lecturerPrefix(currentNext.lecturer),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onEditorialSecondary
                    )
                }
            }

            is HeroScheduleState.AllDoneForToday -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(
                            text = strings.cardAllDoneToday,
                            accentColor = AppStatusColors.Success,
                            filled = true,
                            contentColor = Color.White
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = strings.wellDoneToday(displayName),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.onEditorialPrimary
                        )
                        Text(
                            text = strings.allDoneBody(heroState.completedTodayCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onEditorialSecondary,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    EndOfDayCompanion(
                        reducedMotion = reducedMotion,
                        size = 86.dp
                    )
                }

                heroState.nextDayFirstClass?.let { nextUp ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = palette.editorialSurfaceDeep.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(AppRadii.sm),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.nextScheduledLine(
                                localizedDayName(heroState.nextScheduledDayName.orEmpty(), strings),
                                nextUp.startTime,
                                nextUp.courseName
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onEditorialPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            is HeroScheduleState.NoClassesToday -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(
                            text = strings.freeDayBadge,
                            accentColor = palette.editorialAccent,
                            filled = true,
                            contentColor = palette.onEditorialAccent
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = strings.freeDayHeadline,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.onEditorialPrimary
                        )
                        Text(
                            text = strings.freeDaySubBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onEditorialSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    EndOfDayCompanion(
                        reducedMotion = reducedMotion,
                        size = 76.dp
                    )
                }
                heroState.nextDayFirstClass?.let { nextUp ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = palette.editorialSurfaceDeep.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(AppRadii.sm),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.upNextLine(
                                localizedDayName(heroState.nextScheduledDayName.orEmpty(), strings),
                                nextUp.startTime,
                                nextUp.courseName
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onEditorialPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickMenuItem(
    icon: ImageVector,
    label: String,
    textColor: Color,
    badge: String? = null,
    badgeColor: Color = AppStatusColors.Success,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = textColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = textColor,
                    modifier = Modifier.weight(1f)
                )
                if (badge != null) {
                    StatusPill(text = badge, accentColor = badgeColor)
                }
            }
        },
        onClick = onClick
    )
}

@Composable
private fun StudyFocusDashboardCard(
    focusState: FocusUiState,
    reducedMotion: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val perf = LocalDevicePerformance.current
    val isActive = focusState.isRunning || focusState.isPaused
    val shouldAnimatePulse = !reducedMotion && perf.allowDecorativeInfiniteAnim && (focusState.isRunning || !isActive)

    val minsLeft = (focusState.remainingSeconds / 60).coerceAtLeast(0)
    val secsLeft = (focusState.remainingSeconds % 60).coerceAtLeast(0)
    val formattedRemaining = remember(minsLeft, secsLeft) {
        String.format(Locale.getDefault(), "%02d:%02d", minsLeft, secsLeft)
    }

    val pulseScale = if (shouldAnimatePulse) {
        val pulseTransition = rememberInfiniteTransition(label = "focus_card_pulse")
        val anim by pulseTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "focus_emblem_scale"
        )
        anim
    } else {
        1f
    }

    val subtitleText = when {
        focusState.isRunning -> strings.studyFocusCardRunningSub(formattedRemaining)
        focusState.isPaused -> strings.studyFocusCardPausedSub(formattedRemaining)
        else -> strings.studyFocusCardIdleSub
    }
    val ctaText = when {
        focusState.isRunning -> strings.studyFocusOpenMode
        focusState.isPaused -> strings.studyFocusResumeNow
        else -> strings.studyFocusStartNow
    }
    val accentColor = if (focusState.isRunning) AppStatusColors.Success else palette.editorialAccent
    val ctaContentColor = if (focusState.isRunning) Color.White else palette.onEditorialAccent

    EditorialPhotoCard(
        backgroundImageRes = R.drawable.img_card_focus_lamp,
        scrimMode = EditorialScrimMode.LEFT_TO_RIGHT,
        shape = RoundedCornerShape(AppRadii.lg),
        borderColor = if (isActive) accentColor.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f),
        onClick = onClick,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_study_focus_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(54.dp)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.editorialSurfaceDeep.copy(alpha = 0.68f))
                    .border(1.2.dp, accentColor.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            ) {
                if (isActive) {
                    Text(
                        text = formattedRemaining,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.CenterFocusStrong,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(25.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.studyFocusCardTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.onEditorialPrimary
                    )
                    if (focusState.linkedCourseName.isNotBlank() && isActive) {
                        StatusPill(
                            text = focusState.linkedCourseCode.ifBlank { focusState.linkedCourseName },
                            accentColor = accentColor
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onEditorialSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Surface(
                color = accentColor,
                shape = RoundedCornerShape(AppRadii.sm),
                modifier = Modifier.heightIn(min = 38.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = ctaText,
                        color = ctaContentColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun NextOfficialTestBanner(
    test: AssignmentEntity,
    totalRemaining: Int,
    isSw: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val locale = remember(isSw) { if (isSw) Locale.forLanguageTag("sw-TZ") else Locale.getDefault() }
    val dateStr = remember(test.dueDateTimeMillis, locale) {
        SimpleDateFormat("EEE d MMM • HH:mm", locale).format(Date(test.dueDateTimeMillis))
    }
    val nowMillis = System.currentTimeMillis()
    val diff = test.dueDateTimeMillis - nowMillis
    val countdownLabel = remember(diff, strings) {
        when {
            diff < 0 -> strings.countdownToday
            diff < 3_600_000L -> strings.countdownUnderHour
            diff < 86_400_000L -> strings.countdownHoursLeft((diff / 3_600_000L).toInt().coerceAtLeast(1))
            else -> {
                val days = (diff / 86_400_000L).toInt()
                val remHours = ((diff % 86_400_000L) / 3_600_000L).toInt()
                if (days == 1 && remHours == 0) strings.countdownTomorrow
                else strings.countdownDaysHours(days, remHours)
            }
        }
    }
    val venueTokens = remember(test.venue) {
        test.venue.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }
    val compactVenue = remember(venueTokens, strings) {
        when {
            venueTokens.isEmpty() -> ""
            venueTokens.size == 1 -> venueTokens.first()
            else -> strings.officialVenuesMore(venueTokens.first(), venueTokens.size - 1)
        }
    }
    val accent = AppStatusColors.WarningCoral

    val perf = LocalDevicePerformance.current
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
        shape = RoundedCornerShape(AppRadii.lg),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (!palette.isDark && !perf.isLowEndDevice) 1.5.dp else 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("dashboard_official_test_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(
                        text = "${strings.officialBadge} • ${strings.nextOfficialTestTitle}",
                        accentColor = accent
                    )
                    StatusPill(
                        text = countdownLabel,
                        accentColor = palette.accentText
                    )
                }

                Text(
                    text = listOf(test.courseCode, test.courseName)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(" • "),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val subParts = buildList {
                    add(dateStr)
                    if (compactVenue.isNotBlank()) add(compactVenue)
                    if (totalRemaining > 1) add("$totalRemaining ${strings.assignmentsFilterExams}")
                }
                Text(
                    text = subParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = strings.tapForTestsAndVenues,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun OverviewStatCard(
    title: String,
    count: String,
    icon: ImageVector,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val perf = LocalDevicePerformance.current
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) palette.primaryContainer else palette.cardBackground
        ),
        shape = RoundedCornerShape(AppRadii.lg),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) palette.accentText else palette.cardBorder
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (!palette.isDark && !perf.isLowEndDevice && !isSelected) 1.5.dp else 0.dp
        ),
        modifier = modifier
            .heightIn(min = 98.dp)
            .testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = palette.accentText,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = count,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) palette.onPrimaryContainer.copy(alpha = 0.85f) else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ClassTimelineCard(
    item: TimetableItem,
    isEnded: Boolean,
    isSessionCompleted: Boolean,
    pendingCourseAssignmentsCount: Int,
    onToggleDone: () -> Unit,
    onQuickAddAssignment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val perf = LocalDevicePerformance.current
    val doneGreen = AppStatusColors.Success
    val typeColor = if (
        item.type.equals("Tutorial", ignoreCase = true) ||
        item.type.equals("Seminar", ignoreCase = true)
    ) AppStatusColors.Info else palette.accentText

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSessionCompleted) {
                palette.cardBackground.copy(alpha = 0.88f)
            } else {
                palette.cardBackground
            }
        ),
        border = if (isSessionCompleted) {
            BorderStroke(1.dp, doneGreen.copy(alpha = 0.45f))
        } else {
            BorderStroke(1.dp, palette.cardBorder)
        },
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (!palette.isDark && !perf.isLowEndDevice) 1.5.dp else 0.dp
        ),
        shape = RoundedCornerShape(AppRadii.lg),
        modifier = modifier
            .fillMaxWidth()
            .testTag("timeline_class_card_${item.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(AppRadii.sm))
                        .background(
                            if (isSessionCompleted) doneGreen.copy(alpha = 0.14f)
                            else palette.primary.copy(alpha = 0.14f)
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = item.startTime,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isSessionCompleted) doneGreen else palette.primary
                    )
                    Text(
                        text = item.endTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.courseName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        StatusPill(
                            text = localizedSessionType(item.type, strings),
                            accentColor = typeColor,
                            filled = true
                        )
                        if (isSessionCompleted) {
                            StatusPill(
                                text = strings.sessionCompletedBadge,
                                accentColor = doneGreen
                            )
                        }
                    }
                    val metaLine = listOfNotNull(
                        item.room.takeIf { it.isNotBlank() }?.let { strings.roomPrefix(it) },
                        item.lecturer.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (metaLine.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }

                IconButton(
                    onClick = onToggleDone,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("session_done_toggle_${item.id}")
                ) {
                    Icon(
                        imageVector = if (isSessionCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = strings.sessionDoneToggle,
                        tint = if (isSessionCompleted) doneGreen else palette.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            if (isEnded) {
                HorizontalDivider(color = palette.cardBorder)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onQuickAddAssignment)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("finished_class_assignment_toggle_${item.id}")
                ) {
                    Text(
                        text = if (pendingCourseAssignmentsCount > 0) {
                            strings.finishedPendingAssignmentsPrompt(pendingCourseAssignmentsCount)
                        } else {
                            strings.finishedAddAssignmentPrompt
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = palette.primary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(AppRadii.xs)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = strings.assignmentsAddButton,
                                tint = palette.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = strings.add,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun localizedSessionType(type: String, strings: AppStrings): String {
    return when {
        type.equals("Lecture", ignoreCase = true) || type.equals("Theory", ignoreCase = true) -> strings.typeLecture
        type.equals("Tutorial", ignoreCase = true) || type.equals("Seminar", ignoreCase = true) -> strings.typeTutorial
        type.contains("Practical", ignoreCase = true) -> strings.typePractical
        type.equals("Self Study", ignoreCase = true) -> strings.typeSelfStudy
        else -> type
    }
}

private fun localizedDayName(dayName: String, strings: AppStrings): String {
    return when (dayName.lowercase()) {
        "today" -> strings.today
        "tomorrow" -> strings.tomorrow
        "monday" -> strings.monday
        "tuesday" -> strings.tuesday
        "wednesday" -> strings.wednesday
        "thursday" -> strings.thursday
        "friday" -> strings.friday
        "saturday" -> strings.saturday
        "sunday" -> strings.sunday
        else -> dayName
    }
}
