package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AcademicPrefs
import com.example.data.ScheduleStateHelper
import com.example.data.SmartPlanPrefs
import com.example.domain.*
import com.example.i18n.LocalAppStrings
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.ScreenBackHeader
import com.example.ui.components.SmartPlanGoldTokens
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.delay
import java.util.UUID

@Composable
fun SmartPlanScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val perf = LocalDevicePerformance.current
    val isSw = strings.languageCode == "sw"

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val timetables by viewModel.allTimetables.collectAsStateWithLifecycle()
    val assignments by viewModel.allAssignments.collectAsStateWithLifecycle()
    val habits by viewModel.allHabits.collectAsStateWithLifecycle()
    val habitLogs by viewModel.allHabitLogs.collectAsStateWithLifecycle()
    val goals by viewModel.allGoals.collectAsStateWithLifecycle()
    val focusSessions by viewModel.allFocusSessions.collectAsStateWithLifecycle()
    val routineLogs by viewModel.allRoutineLogs.collectAsStateWithLifecycle()
    val smartPrefs by viewModel.smartPreferences.collectAsStateWithLifecycle()

    // Reactive local config & marks refresh
    var thresholds by remember { mutableStateOf(SmartPlanPrefs.loadThresholds(context)) }
    var manualOverrides by remember { mutableStateOf(SmartPlanPrefs.loadManualOverrides(context)) }
    var objectives by remember { mutableStateOf(SmartPlanPrefs.loadObjectivesForToday(context)) }
    var showThresholdDialog by remember { mutableStateOf(false) }
    var editingOverrideSubject by remember { mutableStateOf<SubjectPerformanceProfile?>(null) }

    val semesters = remember(context, profile.stream) { AcademicPrefs.loadSemesters(context) }
    val courseworkRecords = remember(context, profile.stream) { AcademicPrefs.loadCourseworkRecords(context) }
    val estimatorSubjects = remember(context, profile.stream) { AcademicPrefs.loadEstimatorSubjects(context) }

    val todayKey = remember { HabitStatsHelper.todayDateKey() }
    val isoDay = remember { HabitStatsHelper.isoDayOfWeek(System.currentTimeMillis()) }
    val todayClasses = remember(timetables, isoDay) {
        ScheduleStateHelper.filterUpcomingTimetables(timetables)
            .filter { it.isEnabled && it.dayOfWeek == isoDay }
            .sortedBy { it.startTime }
    }

    val snapshot = remember(
        timetables,
        assignments,
        habits,
        habitLogs,
        goals,
        focusSessions,
        routineLogs,
        smartPrefs.dismissedCooldownsJson,
        isSw
    ) {
        val activeTimetables = ScheduleStateHelper.filterUpcomingTimetables(timetables)
        SmartCompanionEngine.buildSnapshot(
            allTimetables = activeTimetables,
            assignments = assignments,
            habits = habits,
            habitLogs = habitLogs,
            goals = goals,
            focusSessions = focusSessions,
            routineLogs = routineLogs,
            dismissedCooldowns = SmartCompanionEngine.decodeCooldowns(smartPrefs.dismissedCooldownsJson),
            isSwahili = isSw
        )
    }

    val analysis = remember(
        semesters,
        courseworkRecords,
        estimatorSubjects,
        assignments,
        todayClasses,
        snapshot.freeStudyWindows,
        thresholds,
        manualOverrides
    ) {
        SubjectPerformanceEngine.analyze(
            semesters = semesters,
            standaloneCoursework = courseworkRecords,
            estimatorSubjects = estimatorSubjects,
            assignments = assignments,
            todayClasses = todayClasses,
            freeStudyWindows = snapshot.freeStudyWindows,
            thresholds = thresholds,
            manualOverrides = manualOverrides
        )
    }

    // Auto-seed real daily objectives once per day when empty (derived strictly from user data)
    LaunchedEffect(analysis.profiles.size, assignments.size) {
        if (objectives.isEmpty()) {
            val seeded = buildList {
                analysis.profiles.filter { it.needsExtraRevision }.take(2).forEach { p ->
                    add(
                        SmartDailyObjective(
                            id = "auto_${p.subjectKey}",
                            title = if (isSw) {
                                "Rudia ${p.displayTitle} (${p.recommendedMinutes} dk)"
                            } else {
                                "Revise ${p.displayTitle} (${p.recommendedMinutes} min)"
                            },
                            subjectKey = p.subjectKey,
                            isCompleted = false,
                            isAutoGenerated = true
                        )
                    )
                }
                val urgentTask = assignments
                    .filter { !it.isCompleted && it.dueDateTimeMillis >= System.currentTimeMillis() - 3_600_000L }
                    .minByOrNull { it.dueDateTimeMillis }
                if (urgentTask != null) {
                    add(
                        SmartDailyObjective(
                            id = "auto_task_${urgentTask.id}",
                            title = if (isSw) "Endelea na: ${urgentTask.title}" else "Progress on: ${urgentTask.title}",
                            subjectKey = null,
                            isCompleted = false,
                            isAutoGenerated = true
                        )
                    )
                }
            }
            if (seeded.isNotEmpty()) {
                objectives = seeded
                SmartPlanPrefs.saveObjectivesForToday(context, seeded)
            }
        }
    }

    val progressSnapshot = remember(focusSessions, analysis, objectives, todayKey) {
        FocusRevisionSync.buildSnapshot(
            focusSessions = focusSessions,
            analysis = analysis,
            objectives = objectives,
            todayDateKey = todayKey
        )
    }
    val profilesByKey = remember(analysis.profiles) {
        analysis.profiles.associateBy { it.subjectKey }
    }

    // Progressive reveal sequence (lightweight, non-blocking, respects reduced motion)
    val animateReveal = !profile.reducedMotion && !perf.isLowEndDevice
    var stage by remember { mutableIntStateOf(if (animateReveal) 0 else 4) }
    LaunchedEffect(animateReveal) {
        if (!animateReveal) {
            stage = 4
            return@LaunchedEffect
        }
        stage = 1
        delay(80L)
        stage = 2
        delay(90L)
        stage = 3
        delay(90L)
        stage = 4
    }

    val peakLabel = snapshot.learnedPeakHour?.let { hr ->
        "${strings.smartPeakHourLabel}: ${HabitStatsHelper.formatHourLabel(hr)}"
    } ?: strings.smartPeakHourLearning

    val heroSubtitle = when {
        analysis.weakCount > 0 && isSw ->
            "Masomo ${analysis.weakCount} yanahitaji kipaumbele cha juu leo."
        analysis.weakCount > 0 ->
            "${analysis.weakCount} weak subject(s) prioritized in today's plan."
        analysis.needsAttentionCount > 0 && isSw ->
            "Masomo ${analysis.needsAttentionCount} yanahitaji mazoezi ya karibu."
        analysis.needsAttentionCount > 0 ->
            "${analysis.needsAttentionCount} subject(s) flagged for extra review."
        else -> snapshot.nextActivitySubtitle
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 112.dp)
        ) {
            item(key = "header") {
                ScreenBackHeader(
                    title = strings.smartPlanTitle,
                    subtitle = strings.smartPlanSubtitle,
                    onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) },
                    trailingContent = {
                        Surface(
                            color = palette.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = { viewModel.navigateTo(AppScreen.ACHIEVEMENTS) },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("smart_open_achievements")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = strings.navAchievements,
                                    tint = palette.primary
                                )
                            }
                        }
                    }
                )
            }

            // Hero Golden Petal Orb Card
            item(key = "hero_orb_card") {
                ProgressiveSection(visible = stage >= 1, animate = animateReveal) {
                    SmartPlanHeroOrbCard(
                        analysis = analysis,
                        headline = snapshot.nextActivityHeadline,
                        subtitle = heroSubtitle,
                        peakHourLabel = peakLabel,
                        isSw = isSw,
                        reducedMotion = profile.reducedMotion,
                        onOpenThresholds = { showThresholdDialog = true }
                    )
                }
            }

            // 1. Today's Study Schedule (prioritized blocks matched to open windows)
            item(key = "study_schedule_section") {
                ProgressiveSection(visible = stage >= 2, animate = animateReveal) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isSw) "Ratiba ya Leo ya Kujisomea" else "Today's Study Schedule",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        if (analysis.studyBlocks.isNotEmpty()) {
                            analysis.studyBlocks.forEach { block ->
                                val accent = statusAccentColor(block.status)
                                val blockProfile = profilesByKey[block.subjectKey]
                                val launchBlockFocus = {
                                    viewModel.openFocusForSubject(
                                        courseCode = blockProfile?.courseCode ?: block.courseCode,
                                        courseName = blockProfile?.courseName ?: block.title
                                    )
                                }
                                Surface(
                                    onClick = launchBlockFocus,
                                    color = palette.surface,
                                    shape = RoundedCornerShape(AppRadii.md),
                                    border = BorderStroke(1.dp, palette.cardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .testTag("smart_block_${block.subjectKey}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(accent.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Timer,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = block.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val timeText = if (block.startTime != null && block.endTime != null) {
                                                "${block.startTime}–${block.endTime} • "
                                            } else ""
                                            Text(
                                                text = "$timeText${block.durationMinutes} min • ${if (isSw) block.reasonSw else block.reasonEn}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = launchBlockFocus,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(strings.smartOpen)
                                        }
                                    }
                                }
                            }
                        } else if (snapshot.freeStudyWindows.isNotEmpty()) {
                            snapshot.freeStudyWindows.forEach { window ->
                                Surface(
                                    onClick = { viewModel.openFocusForSubject("", "") },
                                    color = palette.surface,
                                    shape = RoundedCornerShape(AppRadii.md),
                                    border = BorderStroke(1.dp, palette.cardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .testTag("smart_window_${window.startTime}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(AppStatusColors.Success.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Timer,
                                                contentDescription = strings.smartStudyWindowsTitle,
                                                tint = AppStatusColors.Success,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${window.startTime} – ${window.endTime}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = if (isSw) "Dakika ${window.durationMinutes} wazi" else "${window.durationMinutes} min available",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = { viewModel.openFocusForSubject("", "") },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(strings.smartOpen)
                                        }
                                    }
                                }
                            }
                        } else {
                            Surface(
                                color = palette.surface,
                                shape = RoundedCornerShape(AppRadii.md),
                                border = BorderStroke(1.dp, palette.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = strings.smartNoWindows,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Priority Subjects & Weak-Subject Recommendations
            item(key = "priority_subjects_header") {
                ProgressiveSection(visible = stage >= 2, animate = animateReveal) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isSw) "Masomo ya Kipaumbele" else "Priority Subjects",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        TextButton(
                            onClick = { viewModel.navigateTo(AppScreen.GPA_TRACKER) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(if (isSw) "Alama Zangu" else "Edit Marks")
                        }
                    }
                }
            }

            if (analysis.profiles.isEmpty()) {
                item(key = "priority_subjects_empty") {
                    Surface(
                        color = palette.surface,
                        shape = RoundedCornerShape(AppRadii.md),
                        border = BorderStroke(1.dp, SmartPlanGoldTokens.MetallicGold.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (isSw) {
                                    "Ongeza alama zako halisi kwenye kipengele cha Marks ili Smart Plan itambue masomo yanayohitaji marudio zaidi."
                                } else {
                                    "Enter your real coursework or exam marks in Marks so Smart Plan can identify weak subjects and build a weighted revision plan."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                            Button(
                                onClick = { viewModel.navigateTo(AppScreen.GPA_TRACKER) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(if (isSw) "Fungua Marks" else "Open Marks")
                            }
                        }
                    }
                }
            } else {
                items(analysis.profiles, key = { "subj_${it.subjectKey}" }) { subj ->
                    ProgressiveSection(visible = stage >= 3, animate = animateReveal) {
                        PrioritySubjectCard(
                            profile = subj,
                            isSw = isSw,
                            onAdjust = { editingOverrideSubject = subj },
                            onStartFocus = {
                                viewModel.openFocusForSubject(subj.courseCode, subj.courseName)
                            }
                        )
                    }
                }
            }

            // 3. Revision Progress & Daily Academic Objectives
            item(key = "revision_progress_card") {
                ProgressiveSection(visible = stage >= 3, animate = animateReveal) {
                    RevisionProgressObjectivesCard(
                        progressSnapshot = progressSnapshot,
                        isSw = isSw,
                        reducedMotion = profile.reducedMotion,
                        onFocusGeneralStudy = { viewModel.openFocusForSubject("", "") },
                        onFocusSubject = { code, name ->
                            viewModel.openFocusForSubject(code, name)
                        },
                        onToggleObjective = { id ->
                            val updated = objectives.map { if (it.id == id) it.copy(isCompleted = !it.isCompleted) else it }
                            objectives = updated
                            SmartPlanPrefs.saveObjectivesForToday(context, updated)
                        },
                        onDeleteObjective = { id ->
                            val updated = objectives.filterNot { it.id == id }
                            objectives = updated
                            SmartPlanPrefs.saveObjectivesForToday(context, updated)
                        },
                        onAddObjective = { title ->
                            val updated = objectives + SmartDailyObjective(
                                id = UUID.randomUUID().toString(),
                                title = title,
                                subjectKey = null,
                                isCompleted = false,
                                isAutoGenerated = false
                            )
                            objectives = updated
                            SmartPlanPrefs.saveObjectivesForToday(context, updated)
                        }
                    )
                }
            }

            // 4. Upcoming Academic Activities (Top Smart Suggestions)
            item(key = "suggestions_title") {
                ProgressiveSection(visible = stage >= 4, animate = animateReveal) {
                    Text(
                        text = if (isSw) "Shughuli Zijazo" else "Upcoming Academic Activities",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
            }

            if (snapshot.suggestions.isEmpty()) {
                item(key = "suggestions_empty") {
                    Surface(
                        color = palette.surface,
                        shape = RoundedCornerShape(AppRadii.md),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = strings.smartNoSuggestions,
                                tint = AppStatusColors.Success
                            )
                            Text(
                                text = strings.smartNoSuggestions,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(snapshot.suggestions, key = { it.id }) { suggestion ->
                    SmartSuggestionCard(
                        suggestion = suggestion,
                        openLabel = strings.smartOpen,
                        dismissLabel = strings.smartDismiss,
                        onOpen = { viewModel.openSmartRoute(suggestion.targetRoute) },
                        onDismiss = { viewModel.dismissSmartSuggestion(suggestion.id) }
                    )
                }
            }

            // 5. Morning & Evening Summaries
            item(key = "summaries") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryPreviewCard(
                        icon = Icons.Rounded.WbSunny,
                        accent = AppStatusColors.Warning,
                        title = strings.smartMorningSummaryTitle,
                        body = snapshot.morningPlanSummary
                    )
                    SummaryPreviewCard(
                        icon = Icons.Rounded.NightlightRound,
                        accent = palette.secondary,
                        title = strings.smartEveningSummaryTitle,
                        body = snapshot.eveningSummary
                    )
                }
            }

            // 6. Smart Daily Notifications Toggle
            item(key = "notifications_toggle") {
                Surface(
                    color = palette.surface,
                    shape = RoundedCornerShape(AppRadii.md),
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = strings.smartNotificationsToggle,
                            tint = palette.primary
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = strings.smartNotificationsToggle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = strings.smartNotificationsSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Switch(
                            checked = smartPrefs.smartNotificationsEnabled,
                            onCheckedChange = { viewModel.toggleSmartNotifications(it) },
                            modifier = Modifier.testTag("smart_notifications_switch")
                        )
                    }
                }
            }
        }
    }

    if (showThresholdDialog) {
        ThresholdSettingsDialog(
            initial = thresholds,
            isSw = isSw,
            onDismiss = { showThresholdDialog = false },
            onSave = { updated ->
                thresholds = updated.sanitized()
                SmartPlanPrefs.saveThresholds(context, thresholds)
                showThresholdDialog = false
            }
        )
    }

    editingOverrideSubject?.let { subj ->
        ManualOverrideDialog(
            profile = subj,
            current = manualOverrides[subj.subjectKey],
            isSw = isSw,
            onDismiss = { editingOverrideSubject = null },
            onSave = { updated ->
                val mutable = manualOverrides.toMutableMap()
                if (updated == null) {
                    mutable.remove(subj.subjectKey)
                } else {
                    mutable[subj.subjectKey] = updated
                }
                manualOverrides = mutable
                SmartPlanPrefs.saveManualOverrides(context, mutable)
                editingOverrideSubject = null
            }
        )
    }
}

@Composable
private fun ProgressiveSection(
    visible: Boolean,
    animate: Boolean,
    content: @Composable () -> Unit
) {
    if (!animate) {
        content()
    } else {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                slideInVertically(
                    initialOffsetY = { 24 },
                    animationSpec = tween(280, easing = FastOutSlowInEasing)
                )
        ) {
            content()
        }
    }
}

@Composable
private fun SmartSuggestionCard(
    suggestion: SmartSuggestion,
    openLabel: String,
    dismissLabel: String,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val icon = when (suggestion.kind) {
        SmartSuggestionKind.URGENT_ASSIGNMENT -> Icons.Rounded.PriorityHigh
        SmartSuggestionKind.NEXT_CLASS -> Icons.Rounded.School
        SmartSuggestionKind.STUDY_WINDOW -> Icons.Rounded.Timer
        SmartSuggestionKind.HABIT_NUDGE -> Icons.Rounded.TrackChanges
        SmartSuggestionKind.GOAL_PROGRESS -> Icons.Rounded.Flag
        SmartSuggestionKind.EVENING_REFLECT -> Icons.Rounded.Book
    }
    val accent = when (suggestion.kind) {
        SmartSuggestionKind.URGENT_ASSIGNMENT -> AppStatusColors.Warning
        SmartSuggestionKind.STUDY_WINDOW -> AppStatusColors.Success
        SmartSuggestionKind.GOAL_PROGRESS -> palette.secondary
        else -> palette.primary
    }

    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_suggestion_${suggestion.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = suggestion.title,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = suggestion.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = suggestion.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("smart_dismiss_${suggestion.id}")
                ) {
                    Text(dismissLabel, color = palette.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onOpen,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("smart_open_${suggestion.id}")
                ) {
                    Text(openLabel)
                }
            }
        }
    }
}

@Composable
private fun SummaryPreviewCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: androidx.compose.ui.graphics.Color,
    title: String,
    body: String
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(AppRadii.md),
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}
