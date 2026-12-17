package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ScheduleStateHelper
import com.example.data.model.RoutineItem
import com.example.data.model.RoutineLogEntity
import com.example.i18n.LocalAppStrings
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.DailyStreakBannerCard
import com.example.ui.components.EditorialScrimMode
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.PremiumHeroPanel
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.ScreenBackHeader
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.components.StreakDetailsDialog
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.TimeThemePalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ProgressScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val bottomNavPadding = LocalBottomNavPadding.current

    val timetables by viewModel.allTimetables.collectAsState()
    val assignments by viewModel.allAssignments.collectAsState()
    val reminders by viewModel.allReminders.collectAsState()
    val routines by viewModel.allRoutines.collectAsState()
    val routineLogs by viewModel.allRoutineLogs.collectAsState()
    val focusSessions by viewModel.allFocusSessions.collectAsState()
    val checkIns by viewModel.allLectureCheckIns.collectAsState()
    val profile by viewModel.userProfile.collectAsState()
    val appStreakState by viewModel.appStreakState.collectAsState()
    val latestStreakOutcome by viewModel.latestStreakOutcome.collectAsState()
    var showStreakDetailsDialog by remember { mutableStateOf(false) }

    val completedAssignments = assignments.count { it.isCompleted }
    val totalAssignments = assignments.size
    val assignmentPercentage = if (totalAssignments > 0) (completedAssignments * 100 / totalAssignments) else 0

    val completedTasks = reminders.count { it.isCompleted }
    val totalTasks = reminders.size
    val taskPercentage = if (totalTasks > 0) (completedTasks * 100 / totalTasks) else 0

    val completedRoutines = routines.count { it.isCompleted }
    val totalRoutines = routines.size
    val routinePercentage = if (totalRoutines > 0) (completedRoutines * 100 / totalRoutines) else 0

    val routineStats = remember(routines, routineLogs) {
        computeRoutineConsistencyStats(routines, routineLogs)
    }
    val totalFocusMinutes = remember(focusSessions) { focusSessions.sumOf { it.durationMinutes } }
    val focusTargetMinutes = 120
    val focusProgressPct = ((totalFocusMinutes * 100) / focusTargetMinutes).coerceIn(0, 100)

    val distinctCoursesCount = remember(timetables) {
        timetables.distinctBy { it.courseCode.ifBlank { it.courseName }.lowercase() }.size
    }

    val activeMetrics = buildList {
        if (totalAssignments > 0) add(assignmentPercentage)
        if (totalTasks > 0) add(taskPercentage)
        if (totalRoutines > 0) add(routineStats.sevenDayConsistencyPct)
        if (focusSessions.isNotEmpty()) add(focusProgressPct)
    }
    val overallReadinessPct = if (activeMetrics.isEmpty()) 0 else activeMetrics.sum() / activeMetrics.size

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val isWide = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isWide) 24.dp else 18.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp + bottomNavPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ScreenBackHeader(
                    title = strings.progressTitle,
                    subtitle = strings.progressSubtitle,
                    onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) }
                )
            }

            // Overall Readiness Hero
            item {
                PremiumHeroPanel(
                    backgroundImageRes = R.drawable.img_card_notebook_pen,
                    scrimMode = EditorialScrimMode.LEFT_TO_RIGHT,
                    contentPadding = 20.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                                .background(palette.editorialSurfaceDeep.copy(alpha = 0.74f))
                                .border(3.dp, palette.editorialAccent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$overallReadinessPct%",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.onEditorialPrimary
                            )
                        }

                        Spacer(modifier = Modifier.width(18.dp))

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.progressSemesterReadiness,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.onEditorialPrimary
                            )
                            Text(
                                text = strings.progressReadinessDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onEditorialSecondary,
                                lineHeight = 18.sp
                            )
                            if (timetables.isNotEmpty()) {
                                StatusPill(
                                    text = strings.progressCoursesSummary(distinctCoursesCount, timetables.size),
                                    accentColor = palette.editorialAccent
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeaderRow(title = strings.progressBreakdownTitle)
            }

            if (isWide) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            MetricProgressCard(
                                title = strings.progressAssignmentsCompleted,
                                current = completedAssignments,
                                total = totalAssignments,
                                percentage = assignmentPercentage,
                                emptyLabel = strings.progressNoItemsYet,
                                icon = Icons.Rounded.EditNote,
                                palette = palette
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            MetricProgressCard(
                                title = strings.progressRemindersCompleted,
                                current = completedTasks,
                                total = totalTasks,
                                percentage = taskPercentage,
                                emptyLabel = strings.progressNoItemsYet,
                                icon = Icons.AutoMirrored.Rounded.Assignment,
                                palette = palette
                            )
                        }
                    }
                }
            } else {
                item {
                    MetricProgressCard(
                        title = strings.progressAssignmentsCompleted,
                        current = completedAssignments,
                        total = totalAssignments,
                        percentage = assignmentPercentage,
                        emptyLabel = strings.progressNoItemsYet,
                        icon = Icons.Rounded.EditNote,
                        palette = palette
                    )
                }

                item {
                    MetricProgressCard(
                        title = strings.progressRemindersCompleted,
                        current = completedTasks,
                        total = totalTasks,
                        percentage = taskPercentage,
                        emptyLabel = strings.progressNoItemsYet,
                        icon = Icons.AutoMirrored.Rounded.Assignment,
                        palette = palette
                    )
                }
            }

            // Daily App Visit Streak Card
            item {
                DailyStreakBannerCard(
                    streakState = appStreakState,
                    latestOutcome = latestStreakOutcome,
                    reducedMotion = profile.reducedMotion,
                    onClick = { showStreakDetailsDialog = true }
                )
            }

            if (isWide) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            RoutineConsistencyCard(
                                totalRoutines = totalRoutines,
                                completedRoutines = completedRoutines,
                                routinePercentage = routinePercentage,
                                routineStats = routineStats,
                                palette = palette,
                                strings = strings
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            FocusStudyStatsCard(
                                sessionsCount = focusSessions.size,
                                totalFocusMinutes = totalFocusMinutes,
                                focusProgressPct = focusProgressPct,
                                palette = palette,
                                strings = strings
                            )
                        }
                    }
                }
            } else {
                item {
                    RoutineConsistencyCard(
                        totalRoutines = totalRoutines,
                        completedRoutines = completedRoutines,
                        routinePercentage = routinePercentage,
                        routineStats = routineStats,
                        palette = palette,
                        strings = strings
                    )
                }
                item {
                    FocusStudyStatsCard(
                        sessionsCount = focusSessions.size,
                        totalFocusMinutes = totalFocusMinutes,
                        focusProgressPct = focusProgressPct,
                        palette = palette,
                        strings = strings
                    )
                }
            }

            // Post-Lecture Check-Ins & Reflections
            item {
                PremiumSurfaceCard(contentPadding = 18.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.progressCheckInsTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            StatusPill(text = "${checkIns.size}", accentColor = palette.primary)
                        }

                        if (checkIns.isEmpty()) {
                            Text(
                                text = strings.progressNoCheckInsYet,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                lineHeight = 18.sp
                            )
                        } else {
                            val greatCount = checkIns.count { it.rating == "Great" }
                            val okayCount = checkIns.count { it.rating == "Okay" }
                            val toughCount = checkIns.count { it.rating == "Tough" }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RatingSummaryChip(
                                    text = "$greatCount ${strings.checkInRateGreat}",
                                    backgroundColor = palette.primary.copy(alpha = 0.14f),
                                    textColor = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                RatingSummaryChip(
                                    text = "$okayCount ${strings.checkInRateOkay}",
                                    backgroundColor = palette.surfaceVariant.copy(alpha = 0.6f),
                                    textColor = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                RatingSummaryChip(
                                    text = "$toughCount ${strings.checkInRateTough}",
                                    backgroundColor = AppStatusColors.Danger.copy(alpha = 0.14f),
                                    textColor = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            checkIns.take(4).forEach { entry ->
                                val badge = when (entry.rating) {
                                    "Great" -> strings.checkInRateGreat
                                    "Okay" -> strings.checkInRateOkay
                                    else -> strings.checkInRateTough
                                }
                                Surface(
                                    color = palette.surfaceVariant.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(AppRadii.sm),
                                    border = BorderStroke(1.dp, palette.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = entry.courseName,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.primary
                                            )
                                        }
                                        if (entry.note.isNotBlank()) {
                                            Text(
                                                text = entry.note,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Motivational Quote Card
            item {
                PremiumSurfaceCard(contentPadding = 20.dp) {
                    Text(
                        text = strings.progressWisdomTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.progressWisdomQuote,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                        lineHeight = 22.sp
                    )
                }
            }
        }
    }

    if (showStreakDetailsDialog) {
        StreakDetailsDialog(
            streakState = appStreakState,
            reducedMotion = profile.reducedMotion,
            onDismiss = { showStreakDetailsDialog = false }
        )
    }
}

@Composable
private fun RoutineConsistencyCard(
    totalRoutines: Int,
    completedRoutines: Int,
    routinePercentage: Int,
    routineStats: RoutineConsistencyStats,
    palette: TimeThemePalette,
    strings: com.example.i18n.AppStrings
) {
    PremiumSurfaceCard(contentPadding = 18.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.progressRoutineConsistency,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
                Text(
                    text = if (totalRoutines == 0) strings.progressNoItemsYet else "$completedRoutines / $totalRoutines ($routinePercentage%)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
            }

            LinearProgressIndicator(
                progress = { (routinePercentage / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(AppRadii.full)),
                color = palette.primary,
                trackColor = palette.primary.copy(alpha = 0.18f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = palette.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = strings.progressRoutineStreakLabel(routineStats.currentStreakDays),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
                Surface(
                    color = palette.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = strings.progressSevenDayRateLabel(routineStats.sevenDayConsistencyPct),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusStudyStatsCard(
    sessionsCount: Int,
    totalFocusMinutes: Int,
    focusProgressPct: Int,
    palette: TimeThemePalette,
    strings: com.example.i18n.AppStrings
) {
    PremiumSurfaceCard(contentPadding = 18.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Rounded.CenterFocusStrong,
                        contentDescription = null,
                        tint = AppStatusColors.Success,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.progressFocusStudyTime,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
                Text(
                    text = if (sessionsCount == 0) {
                        strings.progressNoItemsYet
                    } else {
                        strings.progressFocusTotalsLabel(sessionsCount, totalFocusMinutes)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppStatusColors.Success
                )
            }

            LinearProgressIndicator(
                progress = { (focusProgressPct / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(AppRadii.full)),
                color = AppStatusColors.Success,
                trackColor = AppStatusColors.Success.copy(alpha = 0.18f)
            )
        }
    }
}

private data class RoutineConsistencyStats(
    val currentStreakDays: Int,
    val sevenDayConsistencyPct: Int
)

private fun computeRoutineConsistencyStats(
    routines: List<RoutineItem>,
    logs: List<RoutineLogEntity>
): RoutineConsistencyStats {
    if (routines.isEmpty()) return RoutineConsistencyStats(0, 0)
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val logsByDate = logs.groupBy { it.dateKey }

    var streak = 0
    val cal = Calendar.getInstance()
    val todayKey = fmt.format(cal.time)
    if (logsByDate[todayKey].isNullOrEmpty()) {
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    for (i in 0 until 365) {
        val key = fmt.format(cal.time)
        if (!logsByDate[key].isNullOrEmpty()) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        } else {
            break
        }
    }

    var scheduledTotal = 0
    var completedTotal = 0
    val scanCal = Calendar.getInstance()
    for (offset in 0 until 7) {
        val dateKey = fmt.format(scanCal.time)
        val isoDay = ScheduleStateHelper.calendarDayToIsoDay(scanCal.get(Calendar.DAY_OF_WEEK))
        val activeForDay = routines.filter { it.isActiveOnDay(isoDay) }
        val completedSyncIds = logsByDate[dateKey]?.map { it.routineSyncId }?.toSet().orEmpty()
        scheduledTotal += activeForDay.size
        completedTotal += activeForDay.count { it.syncId in completedSyncIds }
        scanCal.add(Calendar.DAY_OF_YEAR, -1)
    }
    val pct = if (scheduledTotal > 0) ((completedTotal * 100) / scheduledTotal).coerceIn(0, 100) else 0
    return RoutineConsistencyStats(currentStreakDays = streak, sevenDayConsistencyPct = pct)
}

@Composable
private fun RatingSummaryChip(
    text: String,
    backgroundColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(AppRadii.sm),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun MetricProgressCard(
    title: String,
    current: Int,
    total: Int,
    percentage: Int,
    emptyLabel: String,
    icon: ImageVector,
    palette: TimeThemePalette
) {
    PremiumSurfaceCard(contentPadding = 18.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }
            Text(
                text = if (total == 0) emptyLabel else "$current / $total ($percentage%)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (total == 0) palette.textSecondary else palette.primary
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        LinearProgressIndicator(
            progress = { (percentage / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(AppRadii.full)),
            color = palette.primary,
            trackColor = palette.primary.copy(alpha = 0.18f)
        )
    }
}
