package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ScheduleStateHelper
import com.example.domain.HabitStatsHelper
import com.example.domain.SmartCompanionEngine
import com.example.domain.SmartSuggestion
import com.example.domain.SmartSuggestionKind
import com.example.i18n.LocalAppStrings
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.ScreenBackHeader
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette

@Composable
fun SmartPlanScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"

    val timetables by viewModel.allTimetables.collectAsStateWithLifecycle()
    val assignments by viewModel.allAssignments.collectAsStateWithLifecycle()
    val habits by viewModel.allHabits.collectAsStateWithLifecycle()
    val habitLogs by viewModel.allHabitLogs.collectAsStateWithLifecycle()
    val goals by viewModel.allGoals.collectAsStateWithLifecycle()
    val focusSessions by viewModel.allFocusSessions.collectAsStateWithLifecycle()
    val routineLogs by viewModel.allRoutineLogs.collectAsStateWithLifecycle()
    val smartPrefs by viewModel.smartPreferences.collectAsStateWithLifecycle()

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
            contentPadding = PaddingValues(bottom = 110.dp)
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

            // 1. Predicted Next Activity + Learned Peak Hour Hero Card
            item(key = "next_activity") {
                Surface(
                    color = palette.surface,
                    shape = RoundedCornerShape(AppRadii.lg),
                    border = null,
                    shadowElevation = if (!palette.isDark && palette.surface.alpha >= 0.99f) 1.dp else 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(palette.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = strings.smartNextActivityLabel,
                                    tint = palette.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = strings.smartNextActivityLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary
                            )
                        }

                        Text(
                            text = snapshot.nextActivityHeadline,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = snapshot.nextActivitySubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )

                        HorizontalDivider(color = palette.cardBorder)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = strings.smartPeakHourLabel,
                                tint = AppStatusColors.Success,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = snapshot.learnedPeakHour?.let { hr ->
                                    "${strings.smartPeakHourLabel}: ${HabitStatsHelper.formatHourLabel(hr)}"
                                } ?: strings.smartPeakHourLearning,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (snapshot.learnedPeakHour != null) palette.textPrimary else palette.textSecondary
                            )
                        }
                    }
                }
            }

            // 2. Free Study Windows
            item(key = "study_windows_title") {
                Text(
                    text = strings.smartStudyWindowsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }

            if (snapshot.freeStudyWindows.isEmpty()) {
                item(key = "study_windows_empty") {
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
            } else {
                items(snapshot.freeStudyWindows, key = { "win_${it.startTime}_${it.endTime}" }) { window ->
                    Surface(
                        onClick = { viewModel.navigateTo(AppScreen.FOCUS) },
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
                                onClick = { viewModel.navigateTo(AppScreen.FOCUS) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("smart_focus_btn_${window.startTime}")
                            ) {
                                Text(text = strings.smartOpen)
                            }
                        }
                    }
                }
            }

            // 3. Top Ranked Smart Suggestions
            item(key = "suggestions_title") {
                Text(
                    text = strings.smartSuggestionsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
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

            // 4. Morning Plan & Evening Summary Previews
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

            // 5. Smart Daily Notifications Toggle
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
