package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.HabitItemEntity
import com.example.domain.HabitStatsHelper
import com.example.i18n.LocalAppStrings
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.ScreenBackHeader
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette

private val DAY_LABELS = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")

@Composable
fun HabitsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val bottomNavPadding = LocalBottomNavPadding.current

    val habits by viewModel.allHabits.collectAsStateWithLifecycle()
    val habitLogs by viewModel.allHabitLogs.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingHabits.collectAsStateWithLifecycle()

    val todayKey = remember { HabitStatsHelper.todayDateKey() }
    var editingHabit by remember { mutableStateOf<HabitItemEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var habitPendingDelete by remember { mutableStateOf<HabitItemEntity?>(null) }
    var syncBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.syncHabits()
    }

    val logsByHabit = remember(habitLogs) { habitLogs.groupBy { it.habitId } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    ScreenBackHeader(
                        title = strings.habitsTitle,
                        subtitle = strings.habitsSubtitle,
                        onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) }
                    )
                }
                IconButton(
                    onClick = {
                        viewModel.syncHabits { ok ->
                            syncBanner = if (ok) strings.habitsSyncDone else strings.goalsOfflineNote
                        }
                    },
                    enabled = !isSyncing,
                    modifier = Modifier.testTag("habits_sync_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Sync, contentDescription = strings.habitsSyncDone, tint = palette.primary)
                    }
                }
            }

            if (syncBanner != null) {
                Surface(
                    color = palette.primary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(syncBanner.orEmpty(), fontSize = 12.sp, color = palette.textPrimary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { syncBanner = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.close, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 112.dp + bottomNavPadding)
            ) {
                if (habits.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                            border = BorderStroke(1.dp, palette.cardBorder),
                            shape = RoundedCornerShape(AppRadii.xl),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.TrackChanges, contentDescription = null, tint = palette.primary.copy(alpha = 0.7f), modifier = Modifier.size(44.dp))
                                Text(strings.habitsEmptyTitle, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                Text(strings.habitsEmptyBody, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                        }
                    }
                } else {
                    items(habits, key = { it.id }) { habit ->
                        val hLogs = logsByHabit[habit.id].orEmpty()
                        val doneToday = hLogs.any { !it.isDeleted && it.dateKey == todayKey }
                        val stats = remember(habit, hLogs) { HabitStatsHelper.computeStats(habit, hLogs) }

                        Card(
                            onClick = {
                                editingHabit = habit
                                showEditor = true
                            },
                            colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                            border = BorderStroke(
                                1.dp,
                                if (doneToday) AppStatusColors.Success.copy(alpha = 0.55f) else palette.cardBorder
                            ),
                            shape = RoundedCornerShape(AppRadii.lg),
                            modifier = Modifier.fillMaxWidth().testTag("habit_card_${habit.id}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { viewModel.toggleHabitForToday(habit.id) },
                                        modifier = Modifier.testTag("habit_toggle_${habit.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (doneToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = "Toggle habit for today",
                                            tint = if (doneToday) AppStatusColors.Success else palette.primary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = habit.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                append(habit.category)
                                                append(" • ${habit.preferredTime}")
                                                stats.learnedBestHour?.let { hr ->
                                                    append(" • ${strings.habitsBestHourLearned(HabitStatsHelper.formatHourLabel(hr))}")
                                                }
                                            },
                                            fontSize = 11.sp,
                                            color = palette.textSecondary
                                        )
                                    }
                                    IconButton(onClick = { habitPendingDelete = habit }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = palette.textSecondary)
                                    }
                                }

                                // 7-day completion dots + streak summary
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        stats.last7DaysPattern.forEach { done ->
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (done) AppStatusColors.Success
                                                        else palette.primary.copy(alpha = 0.14f)
                                                    )
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${strings.habitsStreakLabel(stats.currentStreakDays)} • ${strings.habitsLast7Label(stats.last7DaysCompleted)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (stats.currentStreakDays > 0) AppStatusColors.Success else palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                editingHabit = null
                showEditor = true
            },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(strings.habitsNew) },
            containerColor = palette.primary,
            contentColor = Color.White,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 16.dp + bottomNavPadding)
                .testTag("habits_add_fab")
        )
    }

    if (showEditor) {
        HabitEditorDialog(
            initial = editingHabit,
            onSave = { saved ->
                viewModel.saveHabit(saved)
                showEditor = false
                editingHabit = null
            },
            onDismiss = {
                showEditor = false
                editingHabit = null
            }
        )
    }

    val toDelete = habitPendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { habitPendingDelete = null },
            containerColor = palette.surface,
            title = { Text(strings.habitsDeleteTitle, color = palette.textPrimary) },
            text = { Text(strings.habitsDeleteBody, color = palette.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteHabit(toDelete.id)
                        habitPendingDelete = null
                    }
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { habitPendingDelete = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun HabitEditorDialog(
    initial: HabitItemEntity?,
    onSave: (HabitItemEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current

    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: HabitItemEntity.CATEGORY_STUDY) }
    var preferredTime by remember(initial?.id) { mutableStateOf(initial?.preferredTime ?: "07:00") }
    var selectedDays by remember(initial?.id) {
        mutableStateOf(initial?.scheduledDaysSet() ?: setOf(1, 2, 3, 4, 5, 6, 7))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = {
            Text(
                text = if (initial == null) strings.habitsNew else strings.habitsEdit,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.habitsTitleHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("habit_editor_title_input")
                )
                OutlinedTextField(
                    value = preferredTime,
                    onValueChange = { preferredTime = it.take(5) },
                    label = { Text(strings.habitsPreferredTimeLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(strings.habitsCategoryLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(HabitItemEntity.ALL_CATEGORIES) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, fontSize = 11.sp) }
                        )
                    }
                }
                Text(strings.habitsDaysLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DAY_LABELS.forEach { (dayNum, label) ->
                        val active = dayNum in selectedDays
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedDays = if (active && selectedDays.size > 1) {
                                    selectedDays - dayNum
                                } else {
                                    selectedDays + dayNum
                                }
                            },
                            label = { Text(label, fontSize = 11.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    val base = initial ?: HabitItemEntity(title = title.trim())
                    onSave(
                        base.copy(
                            title = title.trim(),
                            category = category,
                            preferredTime = preferredTime.trim().ifBlank { "07:00" },
                            daysCsv = selectedDays.sorted().joinToString(","),
                            targetPerWeek = selectedDays.size,
                            pendingSync = true,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                },
                modifier = Modifier.testTag("habit_editor_save_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
