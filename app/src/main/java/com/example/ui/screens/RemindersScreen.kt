package com.example.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ReminderItem
import com.example.i18n.AppStrings
import com.example.i18n.LocalAppStrings
import com.example.media.ReminderMediaManager
import com.example.notification.NotificationHelper
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.PremiumEmptyStateCard
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.ScreenBackHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val bottomNavPadding = LocalBottomNavPadding.current
    val isSw = strings.languageCode == "sw"
    val reminders by viewModel.allReminders.collectAsState()
    val pendingFocusId by viewModel.pendingReminderFocusId.collectAsState()

    var activeTab by remember { mutableStateOf("UPCOMING") }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<ReminderItem?>(null) }
    var reminderPendingDelete by remember { mutableStateOf<ReminderItem?>(null) }

    LaunchedEffect(pendingFocusId, reminders) {
        val targetId = pendingFocusId ?: return@LaunchedEffect
        val target = reminders.firstOrNull { it.id == targetId }
        if (target != null) {
            viewModel.consumePendingReminderFocusId()
            activeTab = if (target.isCompleted) "COMPLETED" else "UPCOMING"
            editingReminder = target
            showAddEditDialog = true
        }
    }

    val filteredReminders = remember(reminders, activeTab) {
        when (activeTab) {
            "UPCOMING" -> reminders.filter { !it.isCompleted }.sortedBy { it.dueDateTimeMillis }
            "COMPLETED" -> reminders.filter { it.isCompleted }.sortedByDescending { it.dueDateTimeMillis }
            else -> reminders.sortedBy { it.dueDateTimeMillis }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingReminder = null
                    showAddEditDialog = true
                },
                containerColor = palette.primary,
                contentColor = Color.White,
                shape = RoundedCornerShape(AppRadii.md),
                modifier = Modifier
                    .padding(bottom = bottomNavPadding)
                    .testTag("fab_add_reminder")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.remindersAddButton)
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
                    title = strings.remindersTitle,
                    subtitle = strings.remindersSubtitle,
                    onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "UPCOMING" to strings.remindersPendingSection,
                        "COMPLETED" to strings.remindersCompletedSection,
                        "ALL" to strings.all
                    ).forEach { (tabKey, tabLabel) ->
                        val isSelected = activeTab == tabKey
                        FilterChip(
                            selected = isSelected,
                            onClick = { activeTab = tabKey },
                            shape = RoundedCornerShape(AppRadii.sm),
                            label = {
                                Text(
                                    text = tabLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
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
                }

                if (filteredReminders.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = 16.dp + bottomNavPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        PremiumEmptyStateCard(
                            icon = Icons.Rounded.NotificationsActive,
                            title = if (activeTab == "UPCOMING") strings.remindersEmptyTitle else {
                                if (isSw) "Hakuna vikumbusho katika sehemu hii" else "No reminders in this tab"
                            },
                            body = strings.remindersEmptyBody,
                            ctaLabel = strings.remindersAddButton,
                            ctaTestTag = "btn_empty_add_reminder",
                            onCtaClick = {
                                editingReminder = null
                                showAddEditDialog = true
                            },
                            modifier = Modifier
                                .widthIn(max = 460.dp)
                                .testTag("reminders_empty_state")
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 92.dp + bottomNavPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isWide) {
                            val pairs = filteredReminders.chunked(2)
                            items(pairs) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { reminder ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            ReminderCard(
                                                item = reminder,
                                                onToggle = { viewModel.toggleReminder(reminder) },
                                                onEdit = {
                                                    editingReminder = reminder
                                                    showAddEditDialog = true
                                                },
                                                onDelete = { reminderPendingDelete = reminder },
                                                onPlaySound = { viewModel.playSoundPreview(reminder.soundKey) }
                                            )
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            items(filteredReminders, key = { it.id }) { reminder ->
                                ReminderCard(
                                    item = reminder,
                                    onToggle = { viewModel.toggleReminder(reminder) },
                                    onEdit = {
                                        editingReminder = reminder
                                        showAddEditDialog = true
                                    },
                                    onDelete = { reminderPendingDelete = reminder },
                                    onPlaySound = { viewModel.playSoundPreview(reminder.soundKey) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddEditDialog) {
        AddEditReminderDialog(
            viewModel = viewModel,
            existing = editingReminder,
            onDismiss = {
                showAddEditDialog = false
                editingReminder = null
            },
            onSave = { title, desc, cat, dueMillis, priority, sound, repeatRule, alertMode, customPhotoPath, customAudioLabel ->
                val target = editingReminder
                if (target == null) {
                    viewModel.addReminder(
                        title, desc, cat, dueMillis, priority, sound, repeatRule,
                        alertMode, customPhotoPath, customAudioLabel
                    )
                } else {
                    viewModel.updateReminder(
                        target, title, desc, cat, dueMillis, priority, sound, repeatRule,
                        alertMode, customPhotoPath, customAudioLabel
                    )
                }
                viewModel.stopSoundPreview()
                showAddEditDialog = false
                editingReminder = null
            }
        )
    }

    val pendingDelete = reminderPendingDelete
    if (pendingDelete != null) {
        ConfirmDeleteDialog(
            title = strings.reminderDeleteTitle,
            body = strings.reminderDeleteBody(pendingDelete.title),
            confirmTestTag = "reminder_delete_confirm_button",
            onConfirm = {
                viewModel.deleteReminder(pendingDelete)
                reminderPendingDelete = null
            },
            onDismiss = { reminderPendingDelete = null }
        )
    }
}

@Composable
private fun ReminderCard(
    item: ReminderItem,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPlaySound: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val locale = remember(isSw) { if (isSw) Locale("sw") else Locale.getDefault() }
    val dateStr = remember(item.dueDateTimeMillis, locale) {
        SimpleDateFormat("EEE, d MMM • HH:mm", locale).format(Date(item.dueDateTimeMillis))
    }

    val priorityColor = when (item.priority) {
        "HIGH" -> AppStatusColors.WarningCoral
        "MEDIUM" -> AppStatusColors.Warning
        else -> AppStatusColors.Success
    }

    PremiumSurfaceCard(
        containerColor = if (item.isCompleted) palette.cardBackground.copy(alpha = if (palette.isDark) 0.50f else 0.62f) else palette.cardBackground,
        elevationOverride = 0.dp,
        contentPadding = 16.dp,
        onClick = onToggle
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = item.isCompleted,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = palette.primary,
                    uncheckedColor = palette.textSecondary.copy(alpha = 0.55f)
                )
            )

            Spacer(modifier = Modifier.width(6.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                        text = localizedPriority(item.priority, strings),
                        accentColor = priorityColor
                    )
                }

                if (item.description.isNotEmpty()) {
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    StatusPill(
                        text = localizedReminderCategory(item.category, strings),
                        accentColor = palette.primary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(
                        text = if (item.isFullScreenAlert) strings.remindersFullAlarmBadge else strings.remindersPopUpBadge,
                        accentColor = if (item.isFullScreenAlert) AppStatusColors.Success else palette.primary
                    )
                    if (!item.repeatRule.equals("NONE", ignoreCase = true)) {
                        StatusPill(
                            text = localizedRepeatRule(item.repeatRule, strings),
                            accentColor = palette.primary
                        )
                    }
                    if (item.customPhotoPath.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = strings.remindersAlarmPhotoLabel,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            IconButton(onClick = onPlaySound) {
                Icon(
                    imageVector = Icons.Rounded.VolumeUp,
                    contentDescription = strings.remindersSoundLabel,
                    tint = palette.primary,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = strings.edit,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = strings.delete,
                    tint = palette.textSecondary.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditReminderDialog(
    viewModel: MainViewModel,
    existing: ReminderItem?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, String, String, String, String, String, String) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val locale = remember(isSw) { if (isSw) Locale("sw") else Locale.getDefault() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playingSound by viewModel.currentPlayingSound.collectAsState()

    val initialDueMillis = remember(existing) {
        existing?.dueDateTimeMillis?.takeIf { it > System.currentTimeMillis() - 60_000L }
            ?: (System.currentTimeMillis() + 3600_000L)
    }

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.category ?: "Assignment") }
    var priority by remember(existing) { mutableStateOf(existing?.priority ?: "HIGH") }
    var repeatRule by remember(existing) { mutableStateOf(existing?.repeatRule ?: "NONE") }
    var alertMode by remember(existing) {
        mutableStateOf(existing?.alertMode ?: ReminderItem.ALERT_MODE_FULL_SCREEN)
    }
    var selectedSound by remember(existing) { mutableStateOf(existing?.soundKey ?: "sound_cute_notification") }
    var customAudioLabel by remember(existing) { mutableStateOf(existing?.customAudioLabel ?: "") }
    var customPhotoPath by remember(existing) { mutableStateOf(existing?.customPhotoPath ?: "") }
    var dueDateMillis by remember(existing) { mutableLongStateOf(initialDueMillis) }

    var showSoundMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var soundListRefreshKey by remember { mutableIntStateOf(0) }

    val availableSounds = remember(soundListRefreshKey) { viewModel.getAvailableSounds() }
    val canFullScreen = remember(alertMode) { NotificationHelper.canUseFullScreenIntent(context) }

    val photoPreviewBitmap by produceState<Bitmap?>(initialValue = null, key1 = customPhotoPath) {
        value = if (customPhotoPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                ReminderMediaManager.loadAlarmPhotoBitmap(customPhotoPath, maxDimension = 360)
            }
        } else {
            null
        }
    }

    var confirmRemovePhoto by remember { mutableStateOf(false) }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val imported = viewModel.importCustomReminderAudio(uri)
                if (imported != null) {
                    soundListRefreshKey++
                    selectedSound = imported.soundKey
                    customAudioLabel = imported.displayName
                    viewModel.playSoundPreview(imported.soundKey)
                } else {
                    Toast.makeText(context, strings.remindersAudioImportFailed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = viewModel.saveAlarmPhotoFromPicker(uri)
                if (savedPath != null) {
                    customPhotoPath = savedPath
                } else {
                    Toast.makeText(context, strings.remindersPhotoFailed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopSoundPreview()
        }
    }

    val scrollState = rememberScrollState()

    val dateDisplay = remember(dueDateMillis, locale) {
        SimpleDateFormat("EEE, d MMM yyyy", locale).format(Date(dueDateMillis))
    }
    val timeDisplay = remember(dueDateMillis, locale) {
        SimpleDateFormat("HH:mm", locale).format(Date(dueDateMillis))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(AppRadii.xl),
        containerColor = palette.surface,
        title = {
            Text(
                text = if (existing == null) strings.remindersDialogAddTitle else strings.remindersDialogEditTitle,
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
                    label = { Text(strings.remindersTitleField) },
                    placeholder = {
                        Text(if (isSw) "mf. Wasilisha kazi ya darasa" else "e.g. Submit Land Survey Lab Report")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_reminder_title")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(strings.remindersNotesField) },
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("${strings.remindersCategoryLabel}:", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Assignment", "Exam", "Meeting", "Personal")) { cat ->
                        FilterChip(
                            selected = category.equals(cat, ignoreCase = true),
                            onClick = { category = cat },
                            shape = RoundedCornerShape(AppRadii.sm),
                            label = { Text(localizedReminderCategory(cat, strings), style = MaterialTheme.typography.labelSmall) }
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
                            label = { Text(localizedPriority(p, strings), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text("${strings.remindersDateTimeLabel}:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        AssistChip(
                            onClick = { dueDateMillis = System.currentTimeMillis() + 30 * 60_000L },
                            shape = RoundedCornerShape(AppRadii.sm),
                            label = { Text(strings.remindersQuick30m, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { dueDateMillis = System.currentTimeMillis() + 60 * 60_000L },
                            shape = RoundedCornerShape(AppRadii.sm),
                            label = { Text(strings.remindersQuick1h, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    add(Calendar.DAY_OF_YEAR, 1)
                                    set(Calendar.HOUR_OF_DAY, 8)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                dueDateMillis = cal.timeInMillis
                            },
                            shape = RoundedCornerShape(AppRadii.sm),
                            label = { Text(strings.remindersQuickTomorrow8, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    timeInMillis = dueDateMillis
                                    add(Calendar.DAY_OF_YEAR, 7)
                                }
                                dueDateMillis = cal.timeInMillis
                            },
                            shape = RoundedCornerShape(AppRadii.sm),
                            label = { Text(strings.remindersQuickNextWeek, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(AppRadii.sm),
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_reminder_pick_date")
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = strings.remindersPickDate, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(dateDisplay, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = RoundedCornerShape(AppRadii.sm),
                        modifier = Modifier
                            .weight(0.9f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_reminder_pick_time")
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = strings.remindersPickTime, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(timeDisplay, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }

                Text("${strings.remindersRepeatLabel}:", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("NONE", "DAILY", "WEEKLY").forEach { rule ->
                        FilterChip(
                            selected = repeatRule == rule,
                            onClick = { repeatRule = rule },
                            shape = RoundedCornerShape(AppRadii.sm),
                            label = { Text(localizedRepeatRule(rule, strings), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text("${strings.remindersAlertModeLabel}:", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        ReminderItem.ALERT_MODE_FULL_SCREEN to strings.remindersAlertFullScreen,
                        ReminderItem.ALERT_MODE_POP_UP to strings.remindersAlertPopUp
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = alertMode == mode,
                            onClick = { alertMode = mode },
                            shape = RoundedCornerShape(AppRadii.sm),
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chip_alert_mode_${mode.lowercase()}")
                        )
                    }
                }

                if (alertMode == ReminderItem.ALERT_MODE_FULL_SCREEN && !canFullScreen) {
                    Surface(
                        color = AppStatusColors.Warning.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(AppRadii.sm),
                        border = BorderStroke(1.dp, AppStatusColors.Warning.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = strings.remindersFullScreenPermissionNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary
                            )
                            TextButton(
                                onClick = { NotificationHelper.openFullScreenIntentSettings(context) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("btn_enable_fullscreen_intent")
                            ) {
                                Text(strings.remindersEnableFullScreen, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    val soundDisplayLabel = availableSounds.find { it.key == selectedSound }?.displayName
                        ?: customAudioLabel.ifBlank { strings.remindersSoundLabel }
                    val isPlayingSelected = playingSound == selectedSound
                    Surface(
                        color = palette.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(AppRadii.sm),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(AppRadii.sm))
                            .clickable { showSoundMenu = true }
                            .testTag("btn_reminder_sound_selector")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.remindersSoundLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                Text(
                                    text = soundDisplayLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { viewModel.playSoundPreview(selectedSound) },
                                modifier = Modifier.testTag("btn_preview_reminder_sound")
                            ) {
                                Icon(
                                    imageVector = if (isPlayingSelected) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlayingSelected) strings.remindersStopPreview else strings.remindersSoundLabel,
                                    tint = palette.primary
                                )
                            }
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = strings.remindersSoundLabel, tint = palette.textSecondary)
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
                                        fontWeight = if (sound.key == selectedSound) FontWeight.Bold else FontWeight.Normal,
                                        color = if (sound.key == selectedSound) palette.primary else palette.textPrimary
                                    )
                                },
                                onClick = {
                                    selectedSound = sound.key
                                    customAudioLabel = if (sound.customFilePath != null) sound.displayName else ""
                                    showSoundMenu = false
                                    viewModel.playSoundPreview(sound.key)
                                }
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_pick_device_audio")
                ) {
                    Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.remindersChooseDeviceAudio, style = MaterialTheme.typography.labelMedium)
                }

                if (alertMode == ReminderItem.ALERT_MODE_FULL_SCREEN) {
                    Text(
                        text = strings.remindersAlarmPhotoLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    if (photoPreviewBitmap != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(AppRadii.sm))
                        ) {
                            Image(
                                bitmap = photoPreviewBitmap!!.asImageBitmap(),
                                contentDescription = strings.remindersAlarmPhotoLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            TextButton(
                                onClick = { confirmRemovePhoto = true },
                                colors = ButtonDefaults.textButtonColors(
                                    containerColor = Color.Black.copy(alpha = 0.58f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .testTag("btn_remove_alarm_photo")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.remindersRemovePhoto, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(AppRadii.sm),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_pick_alarm_photo")
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.remindersChooseAlarmPhoto, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            GradientPrimaryButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            title.trim(),
                            description.trim(),
                            category.trim().ifBlank { "Personal" },
                            dueDateMillis,
                            priority,
                            selectedSound,
                            repeatRule,
                            alertMode,
                            customPhotoPath,
                            customAudioLabel
                        )
                    }
                }
            ) {
                Text(strings.save, color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                viewModel.stopSoundPreview()
                onDismiss()
            }) {
                Text(strings.cancel, color = palette.textSecondary)
            }
        }
    )

    if (showDatePicker) {
        val localCal = remember(dueDateMillis) {
            Calendar.getInstance().apply { timeInMillis = dueDateMillis }
        }
        val utcInitMillis = remember(localCal) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(localCal.get(Calendar.YEAR), localCal.get(Calendar.MONTH), localCal.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = utcInitMillis)

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedUtc = datePickerState.selectedDateMillis
                        if (pickedUtc != null) {
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = pickedUtc
                            }
                            val merged = Calendar.getInstance().apply {
                                timeInMillis = dueDateMillis
                                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            dueDateMillis = merged.timeInMillis
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(strings.ok, color = palette.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = remember(dueDateMillis) {
            Calendar.getInstance().apply { timeInMillis = dueDateMillis }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = true
        )

        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            shape = RoundedCornerShape(AppRadii.xl),
            containerColor = palette.surface,
            title = {
                Text(strings.remindersPickTime, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            },
            text = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = Calendar.getInstance().apply {
                            timeInMillis = dueDateMillis
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        dueDateMillis = updated.timeInMillis
                        showTimePicker = false
                    },
                    shape = RoundedCornerShape(AppRadii.sm),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text(strings.ok, color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }

    if (confirmRemovePhoto) {
        ConfirmDeleteDialog(
            title = strings.photoRemoveConfirmTitle,
            body = strings.photoRemoveConfirmBody,
            confirmLabel = strings.remindersRemovePhoto,
            onConfirm = {
                customPhotoPath = ""
                confirmRemovePhoto = false
            },
            onDismiss = { confirmRemovePhoto = false }
        )
    }
}

private fun localizedPriority(priority: String, strings: AppStrings): String {
    return when (priority.uppercase()) {
        "HIGH" -> strings.priorityHigh
        "MEDIUM" -> strings.priorityMedium
        "LOW" -> strings.priorityLow
        else -> priority
    }
}

private fun localizedReminderCategory(cat: String, strings: AppStrings): String {
    return when {
        cat.equals("Assignment", true) -> strings.catAssignment
        cat.equals("Exam", true) -> strings.catExam
        cat.equals("Meeting", true) -> strings.catMeeting
        cat.equals("Personal", true) || cat.equals("Task", true) -> strings.catPersonal
        cat.equals("Practical", true) -> strings.typePractical
        else -> cat
    }
}

private fun localizedRepeatRule(rule: String, strings: AppStrings): String {
    return when (rule.uppercase()) {
        "DAILY" -> strings.repeatDaily
        "WEEKLY" -> strings.repeatWeekly
        else -> strings.repeatNone
    }
}
