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
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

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
    val ifmCampusTimetables by viewModel.ifmCampusTimetables.collectAsState()
    val isSyncingIfmVenues by viewModel.isSyncingIfmVenues.collectAsState()
    val isIfmUser = remember(profile.university) {
        FreeVenuesFinder.isSupportedForUniversity(profile.university)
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

    val todayTimetables by remember(timetables, currentDayOfWeek) {
        derivedStateOf {
            timetables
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
    val pendingTasksCount by remember(reminders, assignments) {
        derivedStateOf { reminders.count { !it.isCompleted } + assignments.count { !it.isCompleted } }
    }
    val doneCount by remember(todayTimetables, completedTodayIds) {
        derivedStateOf { todayTimetables.count { it.id in completedTodayIds } }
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

        LazyColumn(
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
                            .border(2.dp, palette.ctaBrush, CircleShape)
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
                                    tint = palette.primary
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
                            accentColor = palette.primary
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
            val graceStatus = com.example.data.PlanEntitlementHelper.evaluate(profile)
            if (graceStatus.billingEnabled && graceStatus.showEndingSoonNotice) {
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

            // 4. Greeting Banner
            item(key = "greeting") {
                PremiumSurfaceCard(
                    shape = RoundedCornerShape(AppRadii.lg),
                    contentPadding = 16.dp
                ) {
                    Text(
                        text = greetingMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                        lineHeight = 22.sp
                    )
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
                                OverviewStatCard(strings.statLectures, "$lecturesCount", Icons.AutoMirrored.Filled.MenuBook, Modifier.weight(1f))
                                OverviewStatCard(strings.statTutLab, "$tutorialsCount", Icons.Default.School, Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OverviewStatCard(strings.statTasks, "$pendingTasksCount", Icons.AutoMirrored.Filled.Assignment, Modifier.weight(1f))
                                OverviewStatCard(strings.statDone, "$doneCount", Icons.Default.CheckCircle, Modifier.weight(1f))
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
                        OverviewStatCard(strings.statLectures, "$lecturesCount", Icons.AutoMirrored.Filled.MenuBook, Modifier.weight(1f))
                        OverviewStatCard(strings.statTutLab, "$tutorialsCount", Icons.Default.School, Modifier.weight(1f))
                        OverviewStatCard(strings.statTasks, "$pendingTasksCount", Icons.AutoMirrored.Filled.Assignment, Modifier.weight(1f))
                        OverviewStatCard(strings.statDone, "$doneCount", Icons.Default.CheckCircle, Modifier.weight(1f))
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

            // 8. Official Test Countdown Banner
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
                SectionHeaderRow(
                    title = strings.todaysTimelineTitle,
                    actionLabel = strings.viewFullWeek,
                    onActionClick = { viewModel.navigateTo(AppScreen.TIMETABLE) }
                )
            }

            if (todayTimetables.isEmpty()) {
                item(key = "empty_timeline") {
                    PremiumEmptyStateCard(
                        icon = Icons.Default.EventAvailable,
                        title = strings.cardNoClassesToday,
                        body = strings.emptyTimelineBody
                    )
                }
            } else if (isWide) {
                val pairs = todayTimetables.chunked(2)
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
                items(todayTimetables, key = { it.id }) { item ->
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
            programs = programs,
            localTimetables = timetables,
            cloudIfmTimetables = ifmCampusTimetables,
            isSyncing = isSyncingIfmVenues,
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
                        accentColor = if (heroState.isLiveNow) AppStatusColors.Success else palette.primary,
                        filled = true
                    )
                    Text(
                        text = localizedSessionType(currentNext.type, strings),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryContainer
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = currentNext.courseName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.onPrimaryContainer
                )
                if (currentNext.courseCode.isNotBlank() && !currentNext.courseCode.equals(currentNext.courseName, ignoreCase = true)) {
                    Text(
                        text = currentNext.courseCode,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onPrimaryContainer.copy(alpha = 0.8f)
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
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${currentNext.startTime} – ${currentNext.endTime}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onPrimaryContainer
                        )
                    }

                    if (currentNext.room.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Place,
                                contentDescription = null,
                                tint = palette.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = currentNext.room,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onPrimaryContainer
                            )
                        }
                    }
                }

                if (currentNext.lecturer.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = strings.lecturerPrefix(currentNext.lecturer),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onPrimaryContainer.copy(alpha = 0.82f)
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
                            filled = true
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = strings.wellDoneToday(displayName),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.onPrimaryContainer
                        )
                        Text(
                            text = strings.allDoneBody(heroState.completedTodayCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onPrimaryContainer.copy(alpha = 0.86f),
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
                        color = palette.cardBackground.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(AppRadii.sm),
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
                            color = palette.onPrimaryContainer,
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
                            accentColor = palette.primary,
                            filled = true
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = strings.freeDayHeadline,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.onPrimaryContainer
                        )
                        Text(
                            text = strings.freeDaySubBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onPrimaryContainer.copy(alpha = 0.84f),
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
                        color = palette.cardBackground.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(AppRadii.sm),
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
                            color = palette.onPrimaryContainer,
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
    val accentColor = if (focusState.isRunning) AppStatusColors.Success else palette.primary

    Card(
        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
        shape = RoundedCornerShape(AppRadii.lg),
        border = BorderStroke(
            width = 1.2.dp,
            color = accentColor.copy(alpha = if (isActive) 0.55f else 0.30f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadii.lg))
            .clickable(onClick = onClick)
            .testTag("dashboard_study_focus_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.14f),
                            palette.cardBackground,
                            palette.secondary.copy(alpha = 0.10f)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(58.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.5.dp, accentColor.copy(alpha = 0.45f), CircleShape)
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
                            modifier = Modifier.size(26.dp)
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
                            color = palette.textPrimary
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
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                    color = accentColor,
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = ctaText,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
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

    Card(
        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
        shape = RoundedCornerShape(AppRadii.lg),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.36f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(AppRadii.lg))
            .clickable(onClick = onClick)
            .testTag("dashboard_official_test_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.12f),
                            palette.cardBackground
                        )
                    )
                )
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
                        accentColor = palette.primary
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
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    Card(
        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
        shape = RoundedCornerShape(AppRadii.lg),
        border = BorderStroke(1.dp, palette.cardStrokeBrush),
        modifier = modifier.heightIn(min = 98.dp)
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
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = count,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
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
    val doneGreen = AppStatusColors.Success
    val typeColor = if (
        item.type.equals("Tutorial", ignoreCase = true) ||
        item.type.equals("Seminar", ignoreCase = true)
    ) AppStatusColors.Info else palette.primary

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSessionCompleted) {
                palette.cardBackground.copy(alpha = 0.85f)
            } else {
                palette.cardBackground
            }
        ),
        border = if (isSessionCompleted) {
            BorderStroke(1.dp, doneGreen.copy(alpha = 0.45f))
        } else {
            BorderStroke(1.dp, palette.cardStrokeBrush)
        },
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
