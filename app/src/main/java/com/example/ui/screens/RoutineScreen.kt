package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ScheduleStateHelper
import com.example.data.model.RoutineItem
import com.example.i18n.AppStrings
import com.example.i18n.LocalAppStrings
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.PremiumEmptyStateCard
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.ScreenBackHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val bottomNavPadding = LocalBottomNavPadding.current
    val routines by viewModel.allRoutines.collectAsState()
    val timetables by viewModel.allTimetables.collectAsState()

    var filterTodayOnly by remember { mutableStateOf(true) }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<RoutineItem?>(null) }
    var routinePendingDelete by remember { mutableStateOf<RoutineItem?>(null) }

    val todayIso = remember {
        ScheduleStateHelper.calendarDayToIsoDay(Calendar.getInstance().get(Calendar.DAY_OF_WEEK))
    }

    val todayRoutines = remember(routines, todayIso) {
        routines.filter { it.isActiveOnDay(todayIso) }.sortedBy { it.startTime }
    }
    val displayedRoutines = remember(routines, todayRoutines, filterTodayOnly) {
        if (filterTodayOnly) todayRoutines else routines.sortedBy { it.startTime }
    }
    val todayCompletedCount = remember(todayRoutines) { todayRoutines.count { it.isCompleted } }

    fun checkHasOverlap(routine: RoutineItem): Boolean {
        val activeDays = routine.enabledDaysSet()
        return timetables.any { timetable ->
            timetable.dayOfWeek in activeDays &&
                routine.startTime < timetable.endTime &&
                routine.endTime > timetable.startTime
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingRoutine = null
                    showAddEditDialog = true
                },
                containerColor = palette.primary,
                contentColor = Color.White,
                shape = RoundedCornerShape(AppRadii.md),
                modifier = Modifier
                    .padding(bottom = bottomNavPadding)
                    .testTag("fab_add_routine")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.routineAddButton)
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            val isWide = maxWidth >= 680.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isWide) 24.dp else 18.dp)
            ) {
                ScreenBackHeader(
                    title = strings.routineTitle,
                    subtitle = strings.routineSubtitle,
                    onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) },
                    trailingContent = if (routines.isNotEmpty()) {
                        {
                            TextButton(onClick = { viewModel.resetDailyRoutines() }) {
                                Text(
                                    text = strings.routineResetToday,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.primary
                                )
                            }
                        }
                    } else null
                )

                if (routines.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = filterTodayOnly,
                            onClick = { filterTodayOnly = true },
                            shape = RoundedCornerShape(AppRadii.sm),
                            label = {
                                Text(
                                    text = "${strings.routineFilterToday} (${todayRoutines.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (filterTodayOnly) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = !filterTodayOnly,
                            onClick = { filterTodayOnly = false },
                            shape = RoundedCornerShape(AppRadii.sm),
                            label = {
                                Text(
                                    text = "${strings.routineFilterAll} (${routines.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (!filterTodayOnly) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        )
                    }

                    if (todayRoutines.isNotEmpty()) {
                        val progress = todayCompletedCount.toFloat() / todayRoutines.size.toFloat()
                        PremiumSurfaceCard(
                            containerColor = palette.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.25f)),
                            contentPadding = 14.dp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = strings.routineCompletedTodayBanner(todayCompletedCount, todayRoutines.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(AppRadii.full)),
                                color = palette.primary,
                                trackColor = palette.primary.copy(alpha = 0.18f)
                            )
                        }
                    }
                }

                if (displayedRoutines.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = 16.dp + bottomNavPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        PremiumEmptyStateCard(
                            icon = Icons.Rounded.AlarmAdd,
                            title = strings.routineEmptyTitle,
                            body = strings.routineEmptyBody,
                            ctaLabel = strings.routineAddButton,
                            ctaTestTag = "btn_empty_add_routine",
                            onCtaClick = {
                                editingRoutine = null
                                showAddEditDialog = true
                            },
                            modifier = Modifier
                                .widthIn(max = 460.dp)
                                .testTag("routine_empty_state")
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 92.dp + bottomNavPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isWide) {
                            val pairs = displayedRoutines.chunked(2)
                            items(pairs) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { item ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            RoutineCard(
                                                item = item,
                                                hasOverlap = checkHasOverlap(item),
                                                onToggle = { viewModel.toggleRoutine(item) },
                                                onEdit = {
                                                    editingRoutine = item
                                                    showAddEditDialog = true
                                                },
                                                onDelete = { routinePendingDelete = item },
                                                onPlaySound = { viewModel.playSoundPreview(item.soundKey) }
                                            )
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            items(displayedRoutines, key = { it.id }) { item ->
                                RoutineCard(
                                    item = item,
                                    hasOverlap = checkHasOverlap(item),
                                    onToggle = { viewModel.toggleRoutine(item) },
                                    onEdit = {
                                        editingRoutine = item
                                        showAddEditDialog = true
                                    },
                                    onDelete = { routinePendingDelete = item },
                                    onPlaySound = { viewModel.playSoundPreview(item.soundKey) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddEditDialog) {
        AddEditRoutineDialog(
            viewModel = viewModel,
            existing = editingRoutine,
            onDismiss = {
                showAddEditDialog = false
                editingRoutine = null
            },
            onSave = { title, cat, start, end, priority, sound, daysCsv ->
                val target = editingRoutine
                if (target == null) {
                    viewModel.addRoutineItem(title, cat, start, end, priority, sound, daysCsv)
                } else {
                    viewModel.updateRoutineItem(target, title, cat, start, end, priority, sound, daysCsv)
                }
                showAddEditDialog = false
                editingRoutine = null
            }
        )
    }

    val pendingDelete = routinePendingDelete
    if (pendingDelete != null) {
        ConfirmDeleteDialog(
            title = strings.routineDeleteTitle,
            body = strings.routineDeleteBody(pendingDelete.title),
            confirmTestTag = "routine_delete_confirm_button",
            onConfirm = {
                viewModel.deleteRoutine(pendingDelete)
                routinePendingDelete = null
            },
            onDismiss = { routinePendingDelete = null }
        )
    }
}

@Composable
private fun RoutineCard(
    item: RoutineItem,
    hasOverlap: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPlaySound: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val priorityColor = when (item.priority) {
        "HIGH" -> AppStatusColors.WarningCoral
        "LOW" -> AppStatusColors.Success
        else -> AppStatusColors.Warning
    }
    val daysSummary = remember(item.daysCsv, strings.languageCode) {
        formatRoutineDaysSummary(item.enabledDaysSet(), strings)
    }

    PremiumSurfaceCard(
        containerColor = if (item.isCompleted) palette.cardBackground.copy(alpha = 0.62f) else palette.cardBackground,
        contentPadding = 16.dp,
        onClick = onToggle
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = item.isCompleted,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = palette.primary,
                    uncheckedColor = palette.cardBorder
                )
            )

            Spacer(modifier = Modifier.width(6.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (item.isCompleted) FontWeight.Normal else FontWeight.Bold,
                        color = if (item.isCompleted) palette.textSecondary else palette.textPrimary,
                        textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(
                        text = when (item.priority) {
                            "HIGH" -> strings.priorityHigh
                            "LOW" -> strings.priorityLow
                            else -> strings.priorityMedium
                        },
                        accentColor = priorityColor
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${item.startTime} – ${item.endTime}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "• ${localizedRoutineCategory(item.category, strings)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(text = daysSummary, accentColor = palette.primary)
            }

            IconButton(onClick = onPlaySound, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.VolumeUp, contentDescription = strings.routineSoundLabel, tint = palette.primary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = strings.edit, tint = palette.textSecondary, modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = strings.delete, tint = palette.textSecondary.copy(alpha = 0.7f), modifier = Modifier.size(17.dp))
            }
        }

        if (hasOverlap) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = AppStatusColors.Danger.copy(alpha = 0.14f),
                shape = RoundedCornerShape(AppRadii.xs),
                border = BorderStroke(1.dp, AppStatusColors.Danger.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = AppStatusColors.Danger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.routineOverlapWarning,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppStatusColors.Danger,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditRoutineDialog(
    viewModel: MainViewModel,
    existing: RoutineItem?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.category ?: "Study Session") }
    var startTime by remember(existing) { mutableStateOf(existing?.startTime ?: "18:00") }
    var endTime by remember(existing) { mutableStateOf(existing?.endTime ?: "19:00") }
    var priority by remember(existing) { mutableStateOf(existing?.priority ?: "MEDIUM") }
    var soundKey by remember(existing) { mutableStateOf(existing?.soundKey ?: "sound_soft_piano") }
    var selectedDays by remember(existing) {
        mutableStateOf(existing?.enabledDaysSet() ?: setOf(1, 2, 3, 4, 5, 6, 7))
    }

    var showSoundMenu by remember { mutableStateOf(false) }
    var pickingStartTime by remember { mutableStateOf(false) }
    var pickingEndTime by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var soundListRefreshKey by remember { mutableIntStateOf(0) }
    val availableSounds = remember(soundListRefreshKey) { viewModel.getAvailableSounds() }
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val imported = viewModel.importCustomReminderAudio(uri)
                if (imported != null) {
                    soundListRefreshKey++
                    soundKey = imported.soundKey
                    viewModel.playSoundPreview(imported.soundKey)
                } else {
                    Toast.makeText(context, strings.remindersAudioImportFailed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val scrollState = rememberScrollState()

    val dayLabels = remember(strings) {
        listOf(
            1 to strings.monShort,
            2 to strings.tueShort,
            3 to strings.wedShort,
            4 to strings.thuShort,
            5 to strings.friShort,
            6 to strings.satShort,
            7 to strings.sunShort
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(AppRadii.xl),
        containerColor = palette.surface,
        title = {
            Text(
                text = if (existing == null) strings.routineDialogAddTitle else strings.routineDialogEditTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.routineNameLabel) },
                    placeholder = {
                        Text(if (isSw) "mf. Muda wa kujisomea jioni" else "e.g. Evening Study Revision")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_routine_title")
                )

                Text("${strings.remindersCategoryLabel}:", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Study Session", "Devotion", "Health", "Rest")) { cat ->
                        FilterChip(
                            selected = category.equals(cat, ignoreCase = true),
                            onClick = { category = cat },
                            shape = RoundedCornerShape(AppRadii.sm),
                            label = { Text(localizedRoutineCategory(cat, strings), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { pickingStartTime = true },
                        shape = RoundedCornerShape(AppRadii.sm),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(strings.routineStartTimeLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            Text(startTime, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.primary)
                        }
                    }
                    OutlinedButton(
                        onClick = { pickingEndTime = true },
                        shape = RoundedCornerShape(AppRadii.sm),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(strings.routineEndTimeLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            Text(endTime, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.primary)
                        }
                    }
                }

                Text("${strings.routineActiveDaysLabel}:", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedDays == setOf(1, 2, 3, 4, 5, 6, 7),
                        onClick = { selectedDays = setOf(1, 2, 3, 4, 5, 6, 7) },
                        shape = RoundedCornerShape(AppRadii.sm),
                        label = { Text(strings.everyDay, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = selectedDays == setOf(1, 2, 3, 4, 5),
                        onClick = { selectedDays = setOf(1, 2, 3, 4, 5) },
                        shape = RoundedCornerShape(AppRadii.sm),
                        label = { Text(strings.weekdaysOnly, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f)
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(dayLabels) { (iso, lbl) ->
                        val isDayOn = iso in selectedDays
                        FilterChip(
                            selected = isDayOn,
                            onClick = {
                                val next = selectedDays.toMutableSet()
                                if (isDayOn) {
                                    if (next.size > 1) next.remove(iso)
                                } else {
                                    next.add(iso)
                                }
                                selectedDays = next
                            },
                            shape = RoundedCornerShape(AppRadii.sm),
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }

                Text("${strings.remindersPriorityLabel}:", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("HIGH", "MEDIUM", "LOW").forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            shape = RoundedCornerShape(AppRadii.sm),
                            label = {
                                Text(
                                    when (p) {
                                        "HIGH" -> strings.priorityHigh
                                        "LOW" -> strings.priorityLow
                                        else -> strings.priorityMedium
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        color = palette.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(AppRadii.sm),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(AppRadii.sm))
                            .clickable { showSoundMenu = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.routineSoundLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                Text(
                                    text = availableSounds.find { it.key == soundKey }?.displayName ?: strings.routineSoundLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                            }
                            IconButton(
                                onClick = { viewModel.playSoundPreview(soundKey) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = strings.routineSoundLabel, tint = palette.primary)
                            }
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = strings.routineSoundLabel, tint = palette.textSecondary)
                        }
                    }

                    DropdownMenu(
                        expanded = showSoundMenu,
                        onDismissRequest = { showSoundMenu = false },
                        modifier = Modifier.background(palette.surface)
                    ) {
                        availableSounds.forEach { sound ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = sound.displayName,
                                        fontWeight = if (sound.key == soundKey) FontWeight.Bold else FontWeight.Normal,
                                        color = if (sound.key == soundKey) palette.primary else palette.textPrimary
                                    )
                                },
                                onClick = {
                                    soundKey = sound.key
                                    showSoundMenu = false
                                    viewModel.playSoundPreview(sound.key)
                                }
                            )
                        }
                        HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.5f))
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = palette.primary)
                            },
                            text = {
                                Text(
                                    text = strings.remindersChooseDeviceAudio,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.primary
                                )
                            },
                            onClick = {
                                showSoundMenu = false
                                audioPickerLauncher.launch(arrayOf("audio/*"))
                            }
                        )
                    }
                }

                OutlinedButton(
                    onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_routine_pick_device_audio")
                ) {
                    Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.remindersChooseDeviceAudio, style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        confirmButton = {
            GradientPrimaryButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            title.trim(),
                            category.trim().ifBlank { "Study Session" },
                            startTime.trim(),
                            endTime.trim(),
                            priority,
                            soundKey,
                            selectedDays.sorted().joinToString(",")
                        )
                    }
                }
            ) {
                Text(strings.save, color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = palette.textSecondary)
            }
        }
    )

    if (pickingStartTime || pickingEndTime) {
        val currentHm = (if (pickingStartTime) startTime else endTime).split(":")
        val initHour = currentHm.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 18
        val initMin = currentHm.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val tpState = rememberTimePickerState(
            initialHour = initHour,
            initialMinute = initMin,
            is24Hour = true
        )

        AlertDialog(
            onDismissRequest = {
                pickingStartTime = false
                pickingEndTime = false
            },
            shape = RoundedCornerShape(AppRadii.xl),
            containerColor = palette.surface,
            title = {
                Text(
                    text = if (pickingStartTime) strings.routineStartTimeLabel else strings.routineEndTimeLabel,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            },
            text = {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    TimePicker(state = tpState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val formatted = String.format(Locale.US, "%02d:%02d", tpState.hour, tpState.minute)
                        if (pickingStartTime) startTime = formatted else endTime = formatted
                        pickingStartTime = false
                        pickingEndTime = false
                    },
                    shape = RoundedCornerShape(AppRadii.sm),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text(strings.ok, color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pickingStartTime = false
                        pickingEndTime = false
                    }
                ) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }
}

private fun formatRoutineDaysSummary(days: Set<Int>, strings: AppStrings): String {
    if (days == setOf(1, 2, 3, 4, 5, 6, 7)) return strings.everyDay
    if (days == setOf(1, 2, 3, 4, 5)) return strings.weekdaysOnly
    val shortMap = mapOf(
        1 to strings.monShort,
        2 to strings.tueShort,
        3 to strings.wedShort,
        4 to strings.thuShort,
        5 to strings.friShort,
        6 to strings.satShort,
        7 to strings.sunShort
    )
    return days.sorted().mapNotNull { shortMap[it] }.joinToString(" • ")
}

private fun localizedRoutineCategory(cat: String, strings: AppStrings): String {
    return when {
        cat.equals("Devotion", true) -> strings.catDevotion
        cat.contains("Study", true) -> strings.catStudy
        cat.equals("Health", true) || cat.equals("Exercise", true) -> strings.catHealth
        cat.equals("Rest", true) || cat.equals("Sleep", true) -> strings.catRest
        cat.equals("Personal", true) -> strings.catPersonal
        else -> cat
    }
}
