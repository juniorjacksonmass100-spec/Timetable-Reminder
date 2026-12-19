package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DiaryEntryEntity
import com.example.domain.HabitStatsHelper
import com.example.i18n.LocalAppStrings
import com.example.media.ReminderMediaManager
import com.example.security.DiaryLockManager
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.ScreenBackHeader
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun moodLabel(mood: String): String = when (mood.uppercase()) {
    DiaryEntryEntity.MOOD_GREAT -> "Great"
    DiaryEntryEntity.MOOD_GOOD -> "Good"
    DiaryEntryEntity.MOOD_CALM -> "Calm"
    DiaryEntryEntity.MOOD_TIRED -> "Tired"
    DiaryEntryEntity.MOOD_STRESSED -> "Stressed"
    else -> mood
}

private fun moodEmoji(mood: String): String = when (mood.uppercase()) {
    DiaryEntryEntity.MOOD_GREAT -> "😄"
    DiaryEntryEntity.MOOD_GOOD -> "🙂"
    DiaryEntryEntity.MOOD_CALM -> "😌"
    DiaryEntryEntity.MOOD_TIRED -> "😴"
    DiaryEntryEntity.MOOD_STRESSED -> "😣"
    else -> "📝"
}

/**
 * Strictly device-only Personal Diary screen.
 * Entries and photos NEVER leave this device. Protected by optional salted SHA-256 PIN
 * and/or Android system screen lock (biometric / pattern / PIN).
 */
@Composable
fun DiaryScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    val entries by viewModel.allDiaryEntries.collectAsStateWithLifecycle()

    var pinEnabled by remember { mutableStateOf(DiaryLockManager.isPinEnabled(context)) }
    var deviceLockEnabled by remember { mutableStateOf(DiaryLockManager.isDeviceLockEnabled(context)) }
    var isUnlocked by remember { mutableStateOf(!DiaryLockManager.isAnyLockEnabled(context)) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    var showLockDialog by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<DiaryEntryEntity?>(null) }
    var entryPendingDelete by remember { mutableStateOf<DiaryEntryEntity?>(null) }

    val deviceUnlockLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            isUnlocked = true
            pinError = null
        }
    }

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
                        title = strings.diaryTitle,
                        subtitle = strings.diarySubtitle,
                        onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) }
                    )
                }
                IconButton(
                    onClick = { showLockDialog = true },
                    modifier = Modifier.testTag("diary_lock_settings_button")
                ) {
                    Icon(
                        imageVector = if (pinEnabled || deviceLockEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = strings.diaryLockSettings,
                        tint = if (pinEnabled || deviceLockEnabled) AppStatusColors.Success else palette.textSecondary
                    )
                }
            }

            // Strictly device-only trust badge
            Surface(
                color = AppStatusColors.Success.copy(alpha = 0.12f),
                shape = RoundedCornerShape(AppRadii.sm),
                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = AppStatusColors.Success, modifier = Modifier.size(15.dp))
                    Text(
                        text = strings.diaryDeviceOnlyBadge,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppStatusColors.Success
                    )
                }
            }

            if (!isUnlocked) {
                // Lock gate card
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                    border = BorderStroke(1.dp, palette.cardBorder),
                    shape = RoundedCornerShape(AppRadii.xl),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.primary, modifier = Modifier.size(44.dp))
                        Text(strings.diaryUnlockTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        Text(strings.diaryUnlockBody, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        if (pinEnabled) {
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = {
                                    pinInput = it.filter(Char::isDigit).take(6)
                                    pinError = null
                                },
                                label = { Text(strings.diaryEnterPinHint) },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("diary_unlock_pin_input")
                            )
                            if (pinError != null) {
                                Text(pinError.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    if (DiaryLockManager.verifyPin(context, pinInput)) {
                                        isUnlocked = true
                                        pinInput = ""
                                        pinError = null
                                    } else {
                                        pinError = strings.diaryPinWrong
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("diary_unlock_pin_button")
                            ) {
                                Text(strings.diaryUnlockButton)
                            }
                        }
                        if (deviceLockEnabled) {
                            OutlinedButton(
                                onClick = {
                                    val intent = DiaryLockManager.createDeviceUnlockIntent(
                                        context,
                                        strings.diaryTitle,
                                        strings.diaryUnlockBody
                                    )
                                    if (intent != null) deviceUnlockLauncher.launch(intent)
                                },
                                modifier = Modifier.fillMaxWidth().testTag("diary_unlock_device_button")
                            ) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.diaryUseDeviceLockButton)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    if (entries.isEmpty()) {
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
                                    Icon(Icons.Rounded.AutoStories, contentDescription = null, tint = palette.primary.copy(alpha = 0.7f), modifier = Modifier.size(44.dp))
                                    Text(strings.diaryEmptyTitle, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                    Text(strings.diaryEmptyBody, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                }
                            }
                        }
                    } else {
                        items(entries, key = { it.id }) { entry ->
                            DiaryEntryCard(
                                entry = entry,
                                onClick = {
                                    editingEntry = entry
                                    showEditor = true
                                },
                                onDelete = { entryPendingDelete = entry }
                            )
                        }
                    }
                }
            }
        }

        if (isUnlocked) {
            ExtendedFloatingActionButton(
                onClick = {
                    editingEntry = null
                    showEditor = true
                },
                icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                text = { Text(strings.diaryNewEntry) },
                containerColor = palette.primary,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 20.dp, bottom = 20.dp)
                    .testTag("diary_add_fab")
            )
        }
    }

    if (showLockDialog) {
        DiaryLockSettingsDialog(
            pinEnabled = pinEnabled,
            deviceLockEnabled = deviceLockEnabled,
            onChanged = { newPin, newDev ->
                pinEnabled = newPin
                deviceLockEnabled = newDev
            },
            onDismiss = { showLockDialog = false }
        )
    }

    if (showEditor && isUnlocked) {
        DiaryEditorDialog(
            initial = editingEntry,
            onSave = { saved ->
                viewModel.saveDiaryEntry(saved)
                showEditor = false
                editingEntry = null
            },
            onDismiss = {
                showEditor = false
                editingEntry = null
            }
        )
    }

    val toDelete = entryPendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { entryPendingDelete = null },
            containerColor = palette.surface,
            title = { Text(strings.diaryDeleteTitle, color = palette.textPrimary) },
            text = { Text(strings.diaryDeleteBody, color = palette.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteDiaryEntry(toDelete)
                        entryPendingDelete = null
                    }
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { entryPendingDelete = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun DiaryEntryCard(
    entry: DiaryEntryEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    var thumb by remember(entry.photoPath) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(entry.photoPath) {
        if (entry.photoPath.isNotBlank()) {
            thumb = withContext(Dispatchers.IO) {
                ReminderMediaManager.loadAlarmPhotoBitmap(entry.photoPath, maxDimension = 480)
            }
        }
    }

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
        border = BorderStroke(1.dp, palette.cardBorder),
        shape = RoundedCornerShape(AppRadii.lg),
        modifier = Modifier.fillMaxWidth().testTag("diary_entry_${entry.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(moodEmoji(entry.moodTag), fontSize = 18.sp)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title.ifBlank { entry.dateKey },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${entry.dateKey} • ${moodLabel(entry.moodTag)}",
                        fontSize = 11.sp,
                        color = palette.textSecondary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = palette.textSecondary)
                }
            }
            if (entry.body.isNotBlank()) {
                Text(
                    text = entry.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val bmp = thumb
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Diary photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(AppRadii.md))
                )
            }
        }
    }
}

@Composable
private fun DiaryEditorDialog(
    initial: DiaryEntryEntity?,
    onSave: (DiaryEntryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var body by remember(initial?.id) { mutableStateOf(initial?.body.orEmpty()) }
    var mood by remember(initial?.id) { mutableStateOf(initial?.moodTag ?: DiaryEntryEntity.MOOD_CALM) }
    var photoPath by remember(initial?.id) { mutableStateOf(initial?.photoPath.orEmpty()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = DiaryLockManager.saveDiaryPhotoFromUri(context, uri)
                if (saved != null) photoPath = saved
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 620.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (initial == null) strings.diaryNewEntry else strings.diaryEditEntry,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close)
                    }
                }
                Text(strings.diaryMoodLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(DiaryEntryEntity.ALL_MOODS) { m ->
                        FilterChip(
                            selected = mood == m,
                            onClick = { mood = m },
                            label = { Text("${moodEmoji(m)} ${moodLabel(m)}", fontSize = 12.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.diaryTitleHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("diary_editor_title_input")
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(strings.diaryBodyHint) },
                    minLines = 5,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth().testTag("diary_editor_body_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.diaryAddPhoto)
                    }
                    if (photoPath.isNotBlank()) {
                        TextButton(
                            onClick = {
                                DiaryLockManager.deleteOwnedDiaryPhoto(context, photoPath)
                                photoPath = ""
                            }
                        ) {
                            Text(strings.diaryRemovePhoto, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = body.isNotBlank() || title.isNotBlank() || photoPath.isNotBlank(),
                        onClick = {
                            val base = initial ?: DiaryEntryEntity(dateKey = HabitStatsHelper.todayDateKey())
                            onSave(
                                base.copy(
                                    title = title.trim(),
                                    body = body.trim(),
                                    moodTag = mood,
                                    photoPath = photoPath,
                                    updatedAtMillis = System.currentTimeMillis()
                                )
                            )
                        },
                        modifier = Modifier.testTag("diary_editor_save_button")
                    ) {
                        Text(strings.save)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryLockSettingsDialog(
    pinEnabled: Boolean,
    deviceLockEnabled: Boolean,
    onChanged: (Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    val deviceLockAvailable = remember { DiaryLockManager.isDeviceLockAvailable(context) }
    var newPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text(strings.diaryLockSettings, fontWeight = FontWeight.Bold, color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        newPin = it.filter(Char::isDigit).take(6)
                        errorMsg = null
                    },
                    label = { Text(strings.diaryEnterPinHint) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("diary_set_pin_input")
                )
                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (DiaryLockManager.setPin(context, newPin)) {
                                newPin = ""
                                onChanged(true, deviceLockEnabled)
                            } else {
                                errorMsg = strings.diaryPinInvalid
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(strings.diarySetPin)
                    }
                    if (pinEnabled) {
                        OutlinedButton(
                            onClick = {
                                DiaryLockManager.clearPin(context)
                                onChanged(false, deviceLockEnabled)
                            }
                        ) {
                            Text(strings.diaryRemovePin)
                        }
                    }
                }
                HorizontalDivider(color = palette.cardBorder)
                if (deviceLockAvailable) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.diaryUseDeviceLock, fontSize = 13.sp, color = palette.textPrimary, modifier = Modifier.weight(1f))
                        Switch(
                            checked = deviceLockEnabled,
                            onCheckedChange = { enabled ->
                                DiaryLockManager.setDeviceLockEnabled(context, enabled)
                                onChanged(pinEnabled, enabled)
                            }
                        )
                    }
                } else {
                    Text(strings.diaryNoDeviceLockNote, fontSize = 12.sp, color = palette.textSecondary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )
}
