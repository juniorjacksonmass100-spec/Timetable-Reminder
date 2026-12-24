package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.BuildConfig
import com.example.audio.SoundInfo
import com.example.data.AppReleaseCatalog
import com.example.data.BackupJsonCodec
import com.example.data.PlanEntitlementHelper
import com.example.data.PlanTier
import com.example.i18n.LocalAppStrings
import com.example.notification.AlarmScheduler
import com.example.notification.NotificationHelper
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.AnonymousFeedbackDialog
import com.example.ui.components.CascadingProgramSelector
import com.example.ui.components.ChangePasswordDialog
import com.example.ui.components.CommunityHubsSheet
import com.example.ui.components.DeveloperContactCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.ReportErrorQuickActionCard
import com.example.ui.components.ScreenBackHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TermsAndPrivacySheet
import com.example.ui.components.ThemeStyleSelectorRow
import com.example.ui.components.resolveSelectionFromProfile
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val perf = LocalDevicePerformance.current
    val bottomNavPadding = LocalBottomNavPadding.current
    val isSw = strings.languageCode == "sw"

    val academicSettings by viewModel.academicSettings.collectAsState()
    val profile by viewModel.userProfile.collectAsState()
    val programs by viewModel.allPrograms.collectAsState()
    val currentPlayingSound by viewModel.currentPlayingSound.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsState()
    val deleteAccountError by viewModel.deleteAccountError.collectAsState()

    var versionTapCount by remember { mutableIntStateOf(0) }
    var showSwitchGroupDialog by remember { mutableStateOf(false) }
    var showTermsSheet by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showCommunityHubsSheet by remember { mutableStateOf(false) }
    var pendingRestoreBackup by remember { mutableStateOf<BackupJsonCodec.ParsedBackup?>(null) }
    var isBackupBusy by remember { mutableStateOf(false) }
    var reliability by remember { mutableStateOf(AlarmScheduler.getReliabilityStatus(context)) }
    var fullScreenAlarmAllowed by remember { mutableStateOf(NotificationHelper.canUseFullScreenIntent(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        reliability = AlarmScheduler.getReliabilityStatus(context)
        fullScreenAlarmAllowed = NotificationHelper.canUseFullScreenIntent(context)
    }

    var soundListRefreshKey by remember { mutableIntStateOf(0) }
    val availableSounds = remember(soundListRefreshKey) { viewModel.getAvailableSounds() }
    var pendingSoundTarget by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(syncMessage) {
        if (syncMessage != null) {
            Toast.makeText(context, syncMessage, Toast.LENGTH_SHORT).show()
            viewModel.clearSyncMessage()
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.saveCustomAudio(uri, "custom_audio_${System.currentTimeMillis()}.mp3")
            soundListRefreshKey++
            val msg = if (isSw) "Sauti yako imehifadhiwa kwenye simu!" else "Custom audio saved to local storage!"
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val targetedAudioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val target = pendingSoundTarget
        pendingSoundTarget = null
        if (uri != null && target != null) {
            scope.launch {
                val imported = viewModel.importCustomReminderAudio(uri)
                if (imported != null) {
                    soundListRefreshKey++
                    val updated = when (target) {
                        "LECTURE" -> academicSettings.copy(lectureSoundKey = imported.soundKey)
                        "TUTORIAL" -> academicSettings.copy(tutorialSoundKey = imported.soundKey)
                        "ASSIGNMENT" -> academicSettings.copy(assignmentSoundKey = imported.soundKey)
                        "PERSONAL" -> academicSettings.copy(personalSoundKey = imported.soundKey)
                        else -> academicSettings
                    }
                    viewModel.updateAcademicSettings(updated)
                    viewModel.playSoundPreview(imported.soundKey)
                    val msg = if (isSw) "Sauti imewekwa: ${imported.displayName}" else "Sound set: ${imported.displayName}"
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, strings.remindersAudioImportFailed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isBackupBusy = true
                runCatching {
                    val json = viewModel.exportJsonBackup()
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                            out.flush()
                        } ?: error("Could not open selected destination.")
                    }
                    json.length
                }.onSuccess { bytes ->
                    val msg = if (isSw) {
                        "Faili ya nakala imehifadhiwa (${bytes} baiti)"
                    } else {
                        "Backup file saved (${bytes} bytes)"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    val msg = if (isSw) {
                        "Imeshindwa kuhifadhi nakala: ${err.message ?: "jaribu tena"}"
                    } else {
                        "Could not save backup: ${err.message ?: "please try again"}"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
                isBackupBusy = false
            }
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isBackupBusy = true
                runCatching {
                    val raw = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            input.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("Could not read selected file.")
                    }
                    BackupJsonCodec.decode(raw).getOrThrow()
                }.onSuccess { parsed ->
                    pendingRestoreBackup = parsed
                }.onFailure { err ->
                    val msg = if (isSw) {
                        "Faili si sahihi: ${err.message ?: "chagua faili ya JSON ya nakala"}"
                    } else {
                        "Invalid backup file: ${err.message ?: "choose a valid JSON backup"}"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
                isBackupBusy = false
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp + bottomNavPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ScreenBackHeader(
                    title = strings.settingsTitle,
                    subtitle = strings.settingsSubtitle,
                    onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) }
                )
            }

            // 0. APP LANGUAGE SWITCHER (English <-> Pure Kiswahili Sanifu)
            item {
                PremiumSurfaceCard(
                    modifier = Modifier.testTag("card_app_language"),
                    contentPadding = 20.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.settingsLanguageTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                    }
                    Text(
                        text = strings.settingsLanguageSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(
                            "en" to strings.languageEnglishName,
                            "sw" to strings.languageSwahiliName
                        ).forEach { (code, label) ->
                            val selected = profile.language.equals(code, ignoreCase = true)
                            val langHaptics = com.example.ui.theme.rememberAppHaptics()
                            Surface(
                                color = if (selected) palette.primary else palette.surfaceVariant.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(AppRadii.md),
                                border = if (!selected && palette.isDark) BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.45f)) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .clip(RoundedCornerShape(AppRadii.md))
                                    .clickable {
                                        langHaptics.tick()
                                        viewModel.setLanguage(code)
                                    }
                                    .testTag("lang_option_$code")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = palette.onPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) palette.onPrimary else palette.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 1. MASTER TOGGLE: AUTOMATIC ACADEMIC NOTIFICATIONS
            item {
                val active = academicSettings.autoAcademicNotificationsEnabled
                PremiumSurfaceCard(
                    containerColor = if (active) {
                        palette.primaryContainer
                    } else {
                        palette.cardBackground
                    },
                    border = if (active && palette.isDark) BorderStroke(1.dp, palette.cardBorder) else null,
                    contentPadding = 20.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.settingsAcademicNotifTitle.uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) palette.onPrimaryContainer else palette.textPrimary
                            )
                            Text(
                                text = if (active) {
                                    if (isSw) "Inapanga kengele sahihi za mihadhara na semina"
                                    else "Actively scheduling punctual alarms for lectures & tutorials"
                                } else {
                                    if (isSw) "Arifa za otomotiki za masomo zimesimamishwa"
                                    else "Automatic academic notifications are stopped"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        Switch(
                            checked = active,
                            onCheckedChange = { viewModel.toggleAutoAcademicNotifications(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onPrimary,
                                checkedTrackColor = palette.primary
                            ),
                            modifier = Modifier.testTag("toggle_auto_academic_notifications")
                        )
                    }

                    if (active) {
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.16f))
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = if (isSw) "Nyakati za Kutuma Arifa" else "Notification Timing Options",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onPrimaryContainer
                        )

                        TimingToggleRow(
                            label = strings.settingsPrevEvening,
                            subtext = if (isSw) "Pata muhtasari wa vipindi vya kesho saa 1:00 usiku"
                            else "Get tomorrow's lecture overview & preparation reminder (7:00 PM)",
                            checked = academicSettings.notifyPreviousEvening,
                            onCheckedChange = {
                                viewModel.updateAcademicSettings(academicSettings.copy(notifyPreviousEvening = it))
                            },
                            textColor = palette.onPrimaryContainer
                        )

                        TimingToggleRow(
                            label = strings.settingsDayMorning,
                            subtext = if (isSw) "Amka na orodha ya vipindi na kumbi za leo saa 1:00 asubuhi"
                            else "Wake up with today's classes and lecture room venues (7:00 AM)",
                            checked = academicSettings.notifyDayMorning,
                            onCheckedChange = {
                                viewModel.updateAcademicSettings(academicSettings.copy(notifyDayMorning = it))
                            },
                            textColor = palette.onPrimaryContainer
                        )

                        TimingToggleRow(
                            label = strings.settingsOneHourBefore,
                            subtext = if (isSw) "Andaa daftari na vifaa kabla ya kuondoka"
                            else "Pack materials and head to university",
                            checked = academicSettings.notifyOneHourBefore,
                            onCheckedChange = {
                                viewModel.updateAcademicSettings(academicSettings.copy(notifyOneHourBefore = it))
                            },
                            textColor = palette.onPrimaryContainer
                        )

                        TimingToggleRow(
                            label = strings.settingsThirtyMinBefore,
                            subtext = if (isSw) "Elekea ukumbini au darasani kwa muda"
                            else "Walk into venue / lecture hall",
                            checked = academicSettings.notifyThirtyMinBefore,
                            onCheckedChange = {
                                viewModel.updateAcademicSettings(academicSettings.copy(notifyThirtyMinBefore = it))
                            },
                            textColor = palette.onPrimaryContainer
                        )

                        TimingToggleRow(
                            label = strings.settingsAtStartTime,
                            subtext = if (isSw) "Arifa papo hapo kipindi kinapoanza"
                            else "Class is starting now prompt",
                            checked = academicSettings.notifyAtStartTime,
                            onCheckedChange = {
                                viewModel.updateAcademicSettings(academicSettings.copy(notifyAtStartTime = it))
                            },
                            textColor = palette.onPrimaryContainer
                        )

                        TimingToggleRow(
                            label = strings.settingsAfterLectureEnd,
                            subtext = if (isSw) "Uliza tathmini fupi baada ya kipindi kuisha"
                            else "Ask \"How was the lecture?\" when a session finishes",
                            checked = academicSettings.notifyAfterLectureEnd,
                            onCheckedChange = {
                                viewModel.updateAcademicSettings(academicSettings.copy(notifyAfterLectureEnd = it))
                            },
                            textColor = palette.onPrimaryContainer
                        )
                    }
                }
            }

            // 2. Real Native Notification Testing
            item {
                PremiumSurfaceCard(contentPadding = 18.dp) {
                    Text(
                        text = if (isSw) "Jaribu Arifa ya Simu" else "Real Android Notification Verification",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (isSw) {
                            "Tuma arifa halisi ya mfumo sasa hivi ili kuhakikisha sauti na skrini zinafanya kazi."
                        } else {
                            "Trigger a real Android system notification right now to verify lock-screen and shade behavior."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                    )

                    GradientPrimaryButton(
                        onClick = {
                            viewModel.sendTestNotification()
                            val msg = if (isSw) "Arifa ya majaribio imetumwa!" else "Test Notification Sent to System Shade!"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("button_test_notification")
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = palette.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.settingsTestNotification,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 2b. Notification Reliability, Exact Alarms & Android 14+ Full-Screen Intent Diagnostics
            item {
                val allOptimal = reliability.allOptimal && fullScreenAlarmAllowed
                PremiumSurfaceCard(
                    modifier = Modifier.testTag("card_notification_reliability"),
                    contentPadding = 18.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.settingsEngineTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (allOptimal) {
                                        strings.alertReliabilityAllSet
                                    } else {
                                        strings.alertReliabilitySubtitle
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            StatusPill(
                                text = if (allOptimal) {
                                    if (isSw) "KAMILI" else "OPTIMAL"
                                } else {
                                    if (isSw) "KAGUA" else "CHECK"
                                },
                                accentColor = if (allOptimal) AppStatusColors.Success else AppStatusColors.WarningCoral
                            )
                        }

                        ReliabilityStatusRow(
                            title = strings.settingsSysNotifTitle,
                            subtitle = strings.settingsSysNotifSub,
                            isGranted = reliability.notificationsEnabled,
                            activeLabel = strings.settingsActiveLabel,
                            actionLabel = strings.settingsEnableLabel,
                            onAction = {
                                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                } else {
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                }
                                try {
                                    context.startActivity(intent)
                                } catch (_: Exception) {}
                            }
                        )

                        ReliabilityStatusRow(
                            title = strings.settingsExactAlarmTitle,
                            subtitle = strings.settingsExactAlarmSub,
                            isGranted = reliability.exactAlarmsAllowed,
                            activeLabel = strings.settingsActiveLabel,
                            actionLabel = strings.settingsAllowLabel,
                            onAction = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    val intent = Intent(
                                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                    try {
                                        context.startActivity(intent)
                                    } catch (_: Exception) {}
                                }
                            }
                        )

                        ReliabilityStatusRow(
                            title = strings.settingsFullScreenAlarmTitle,
                            subtitle = if (fullScreenAlarmAllowed) {
                                strings.settingsFullScreenAlarmGranted
                            } else {
                                strings.settingsFullScreenAlarmMissing
                            },
                            isGranted = fullScreenAlarmAllowed,
                            activeLabel = strings.settingsActiveLabel,
                            actionLabel = strings.settingsAllowLabel,
                            onAction = {
                                NotificationHelper.openFullScreenIntentSettings(context)
                            }
                        )

                        ReliabilityStatusRow(
                            title = strings.settingsBatteryTitle,
                            subtitle = strings.settingsBatterySub,
                            isGranted = reliability.batteryUnrestricted,
                            activeLabel = strings.settingsActiveLabel,
                            actionLabel = strings.settingsUnrestrictLabel,
                            onAction = {
                                val optIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                val fallbackIntent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                )
                                try {
                                    context.startActivity(optIntent)
                                } catch (_: Exception) {
                                    try {
                                        context.startActivity(fallbackIntent)
                                    } catch (_: Exception) {}
                                }
                            }
                        )
                    }
                }
            }

            // 3. Audio & Sound Management Section
            item {
                PremiumSurfaceCard(contentPadding = 20.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.settingsAudioTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        FilledTonalButton(
                            onClick = { audioPickerLauncher.launch("audio/*") },
                            shape = RoundedCornerShape(AppRadii.sm),
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Text(strings.settingsUploadMp3, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Text(
                        text = strings.settingsAudioSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                    )

                    availableSounds.forEach { sound ->
                        val isPlaying = currentPlayingSound == sound.key
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(AppRadii.sm))
                                .background(
                                    if (isPlaying) palette.primary.copy(alpha = 0.15f)
                                    else palette.surfaceVariant.copy(alpha = 0.5f)
                                )
                                .border(
                                    1.dp,
                                    if (isPlaying) palette.primary.copy(alpha = 0.35f) else Color.Transparent,
                                    RoundedCornerShape(AppRadii.sm)
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (isPlaying) {
                                        viewModel.stopSoundPreview()
                                    } else {
                                        viewModel.playSoundPreview(sound.key)
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = if (isSw) "Cheza au simamisha" else "Play or stop",
                                    tint = palette.primary
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sound.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = sound.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 4. Sound Assignment Preferences
            item {
                PremiumSurfaceCard(contentPadding = 18.dp) {
                    Text(
                        text = strings.settingsSoundAssignTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = strings.settingsSoundAssignSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    )

                    SoundSelectorRow(
                        label = strings.settingsLecturesSound,
                        currentSoundKey = academicSettings.lectureSoundKey,
                        sounds = availableSounds,
                        chooseFromDeviceLabel = strings.remindersChooseDeviceAudio,
                        onSelect = { viewModel.updateAcademicSettings(academicSettings.copy(lectureSoundKey = it)) },
                        onPickFromDevice = {
                            pendingSoundTarget = "LECTURE"
                            targetedAudioPickerLauncher.launch(arrayOf("audio/*"))
                        },
                        palette = palette
                    )

                    SoundSelectorRow(
                        label = strings.settingsTutorialsSound,
                        currentSoundKey = academicSettings.tutorialSoundKey,
                        sounds = availableSounds,
                        chooseFromDeviceLabel = strings.remindersChooseDeviceAudio,
                        onSelect = { viewModel.updateAcademicSettings(academicSettings.copy(tutorialSoundKey = it)) },
                        onPickFromDevice = {
                            pendingSoundTarget = "TUTORIAL"
                            targetedAudioPickerLauncher.launch(arrayOf("audio/*"))
                        },
                        palette = palette
                    )

                    SoundSelectorRow(
                        label = strings.settingsAssignmentsSound,
                        currentSoundKey = academicSettings.assignmentSoundKey,
                        sounds = availableSounds,
                        chooseFromDeviceLabel = strings.remindersChooseDeviceAudio,
                        onSelect = { viewModel.updateAcademicSettings(academicSettings.copy(assignmentSoundKey = it)) },
                        onPickFromDevice = {
                            pendingSoundTarget = "ASSIGNMENT"
                            targetedAudioPickerLauncher.launch(arrayOf("audio/*"))
                        },
                        palette = palette
                    )

                    SoundSelectorRow(
                        label = strings.settingsPersonalSound,
                        currentSoundKey = academicSettings.personalSoundKey,
                        sounds = availableSounds,
                        chooseFromDeviceLabel = strings.remindersChooseDeviceAudio,
                        onSelect = { viewModel.updateAcademicSettings(academicSettings.copy(personalSoundKey = it)) },
                        onPickFromDevice = {
                            pendingSoundTarget = "PERSONAL"
                            targetedAudioPickerLauncher.launch(arrayOf("audio/*"))
                        },
                        palette = palette
                    )
                }
            }

            // 5. Theme Mode, Reduced Motion & Performance Profile
            item {
                PremiumSurfaceCard(contentPadding = 18.dp) {
                    Text(
                        text = strings.settingsAppearanceTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = strings.themeStyleTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = strings.themeStyleSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                    )
                    ThemeStyleSelectorRow(
                        selectedStyle = profile.themeStyle,
                        gentsLabel = strings.themeStyleGents,
                        ladiesLabel = strings.themeStyleLadies,
                        classicLabel = strings.themeStyleClassic,
                        onSelect = { viewModel.setThemeStyle(it) }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = strings.personaliseThemeModeTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple("AUTO_TIME", strings.themeAutoTime, Icons.Rounded.Schedule),
                            Triple("PERMANENT_LIGHT", strings.themeLight, Icons.Rounded.LightMode),
                            Triple("PERMANENT_DARK", strings.themeDark, Icons.Rounded.DarkMode)
                        ).forEach { (mode, label, modeIcon) ->
                            val isSelected = profile.themeMode == mode
                            val modeHaptics = com.example.ui.theme.rememberAppHaptics()
                            Surface(
                                color = if (isSelected) palette.primary else palette.surfaceVariant.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(AppRadii.sm),
                                border = if (!isSelected && palette.isDark) BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.45f)) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(AppRadii.sm))
                                    .clickable {
                                        modeHaptics.tick()
                                        viewModel.setThemeMode(mode)
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = modeIcon,
                                        contentDescription = null,
                                        tint = if (isSelected) palette.onPrimary else palette.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isSelected) palette.onPrimary else palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.personaliseReducedMotion,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = if (isSw) "Hupunguza mijongeo na chembe za mandhari ya nyuma"
                                else "Disables background atmospheric particles & transitions",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        Switch(
                            checked = profile.reducedMotion,
                            onCheckedChange = { viewModel.setReducedMotion(it) }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Subtle read-only Visual Performance Profile badge
                    val perfDesc = when {
                        perf.reducedMotion -> strings.perfModeReducedMotion
                        perf.isLowEndDevice -> strings.perfModeAutoLowEnd
                        else -> strings.perfModeFullEffects
                    }
                    val perfBadgeLabel = when {
                        perf.reducedMotion -> if (isSw) "TULIVU" else "REDUCED"
                        perf.isLowEndDevice -> if (isSw) "NYEPESI" else "LITE 60FPS"
                        else -> "GPU"
                    }
                    val perfBadgeColor = if (perf.isLowEndDevice || perf.reducedMotion) {
                        AppStatusColors.Success
                    } else {
                        palette.primary
                    }
                    Surface(
                        color = palette.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(AppRadii.sm),
                        border = if (palette.isDark) BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.35f)) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.perfModeTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = perfDesc,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                text = perfBadgeLabel,
                                accentColor = perfBadgeColor
                            )
                        }
                    }
                }
            }

            // 6. Offline Backup & Data Export / Restore (Zero-Permission SAF)
            item {
                PremiumSurfaceCard(contentPadding = 18.dp) {
                    Text(
                        text = strings.settingsBackupTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (isSw) {
                            "Hifadhi nakala halisi ya faili (.json) yenye ratiba, kazi, mipangilio na shajara yako binafsi, au rejesha faili uliyohifadhi awali."
                        } else {
                            "Save a real .json backup file (timetables, assignments, settings & personal diary) or restore a saved copy anytime."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                    )

                    GradientPrimaryButton(
                        onClick = {
                            val dateStamp = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                                .format(java.util.Date())
                            backupExportLauncher.launch("studysync_backup_$dateStamp.json")
                        },
                        enabled = !isBackupBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_backup_save_button")
                    ) {
                        if (isBackupBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isSw) "Hifadhi Faili ya Nakala (.json)" else "Save Backup File (.json)",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            backupImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        enabled = !isBackupBusy,
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_backup_restore_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileUpload,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isSw) "Rejesha Nakala (.json)" else "Restore Backup (.json)",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 6a. Campus Community Hubs (WhatsApp & Telegram)
            item(key = "campus_community_hubs_card") {
                PremiumSurfaceCard(contentPadding = 18.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSw) "Jumuiya za Vyuo (WhatsApp & Telegram)" else "Campus Community Hubs",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = if (isSw) {
                                    "Jiunge na kituo cha matangazo WhatsApp, kikundi cha kusoma Telegram, au kuwa balozi wa chuo."
                                } else {
                                    "Join your campus WhatsApp channel, Telegram study group, or volunteer as a CR ambassador."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showCommunityHubsSheet = true },
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_open_community_hubs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Forum,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isSw) "Fungua Jumuiya za Vyuo" else "Open Campus Hubs",
                            color = palette.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 6b. Plan & Access (60-day grace period tracker, billing disabled until later)
            item(key = "plan_access_card") {
                val planStatus = PlanEntitlementHelper.evaluate(profile)
                val endDateLabel = PlanEntitlementHelper.formatGraceEndDate(planStatus.graceEndsAtMillis, isSw)
                val (badgeText, badgeColor) = when {
                    planStatus.tier == PlanTier.PREMIUM -> "PREMIUM" to AppStatusColors.Success
                    !planStatus.billingEnabled && planStatus.isGraceEnded -> (if (isSw) "WAZI KWA SASA" else "OPEN ACCESS") to AppStatusColors.Success
                    planStatus.isInGracePeriod -> (if (isSw) "KAMILI" else "FULL ACCESS") to palette.primary
                    else -> (if (isSw) "BURE" else "FREE TIER") to palette.textSecondary
                }
                val summaryLine = when {
                    planStatus.tier == PlanTier.PREMIUM -> if (isSw) {
                        "Vipengele vyote vya Premium vimewashwa kwenye akaunti yako."
                    } else {
                        "All Premium features are active on your account."
                    }
                    planStatus.isInGracePeriod -> if (isSw) {
                        "Siku ${planStatus.daysRemaining} kati ya ${PlanEntitlementHelper.GRACE_PERIOD_DAYS} zimebaki katika kipindi cha bure cha majaribio (hadi $endDateLabel)."
                    } else {
                        "${planStatus.daysRemaining} of ${PlanEntitlementHelper.GRACE_PERIOD_DAYS} days remaining in your complimentary full-access grace period (until $endDateLabel)."
                    }
                    !planStatus.billingEnabled -> if (isSw) {
                        "Kipindi cha siku ${PlanEntitlementHelper.GRACE_PERIOD_DAYS} kimekamilika ($endDateLabel). Vipengele vyote vinaendelea kuwa wazi hadi malipo ya Google Play yatakapowashwa."
                    } else {
                        "Your ${PlanEntitlementHelper.GRACE_PERIOD_DAYS}-day grace period ended on $endDateLabel. All features stay open until Google Play billing is enabled."
                    }
                    else -> if (isSw) {
                        "Kipindi cha siku ${PlanEntitlementHelper.GRACE_PERIOD_DAYS} kimekamilika ($endDateLabel). Unatumia toleo la msingi la bure."
                    } else {
                        "Your ${PlanEntitlementHelper.GRACE_PERIOD_DAYS}-day grace period ended on $endDateLabel. You are on the core Free tier."
                    }
                }
                val complianceNote = if (isSw) {
                    "Hakuna kadi inayohitajika na hakuna makato ya kiotomatiki. Maboresho ya baadaye yatapitia Google Play pekee."
                } else {
                    "No card required and no automatic charges. Future optional upgrades will be handled solely through Google Play."
                }

                PremiumSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_plan_access"),
                    contentPadding = 18.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = if (isSw) "Mpango na Upatikanaji" else "Plan and Access",
                                tint = badgeColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isSw) "Mpango na Upatikanaji" else "Plan & Access",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(
                                text = badgeText,
                                accentColor = badgeColor
                            )
                        }
                        Text(
                            text = summaryLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                        if (planStatus.tier != PlanTier.PREMIUM) {
                            LinearProgressIndicator(
                                progress = { planStatus.progressFraction },
                                color = badgeColor,
                                trackColor = palette.cardBorder.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(AppRadii.full))
                            )
                        }
                        Text(
                            text = complianceNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            // 7. Academic Group, Schedule Sync & Account
            item {
                PremiumSurfaceCard(contentPadding = 18.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = strings.settingsAccountProgrammeTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        val grpText = if (profile.groupName == "ALL") strings.all
                        else strings.groupLabel(profile.groupName.removePrefix("G"))
                        val accountLabel = profile.phoneNumber.ifBlank { profile.email }.ifBlank {
                            if (isSw) "Akaunti Inayotumika" else "Active Session"
                        }
                        Text(
                            text = "${profile.university} (${profile.campus}) • ${profile.stream} • $grpText ($accountLabel)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showSwitchGroupDialog = true },
                                shape = RoundedCornerShape(AppRadii.md),
                                border = BorderStroke(1.dp, palette.cardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = strings.settingsChangeProgramme,
                                    fontSize = 12.sp,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            GradientPrimaryButton(
                                onClick = { viewModel.checkForUpdates(manual = true) },
                                enabled = !isSyncing,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (isSyncing) strings.updatesChecking else strings.updatesCheckNow,
                                    fontSize = 12.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { showTermsSheet = true },
                            shape = RoundedCornerShape(AppRadii.md),
                            border = BorderStroke(1.dp, palette.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("button_settings_privacy_policy")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PrivacyTip,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.termsTitle,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                        }

                        if (profile.isLoggedIn) {
                            OutlinedButton(
                                onClick = { showChangePasswordDialog = true },
                                shape = RoundedCornerShape(AppRadii.md),
                                border = BorderStroke(1.dp, palette.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("button_change_password")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Password,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isSw) "Badili Neno la Siri" else "Change Password",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { viewModel.signOut() },
                            shape = RoundedCornerShape(AppRadii.md),
                            border = BorderStroke(1.dp, AppStatusColors.Danger.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AppStatusColors.Danger),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("button_sign_out")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.settingsSignOut, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = {
                                viewModel.clearDeleteAccountError()
                                showDeleteAccountDialog = true
                            },
                            enabled = !isDeletingAccount,
                            shape = RoundedCornerShape(AppRadii.md),
                            colors = ButtonDefaults.buttonColors(containerColor = AppStatusColors.Danger),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("button_delete_account")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteForever,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDeletingAccount) strings.settingsDeletingAccount else strings.settingsDeleteAccount,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Developer WhatsApp Card + Subtle Version Footer (5-tap version for Admin Portal)
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showFeedbackDialog = true },
                            shape = RoundedCornerShape(AppRadii.md),
                            border = BorderStroke(1.dp, palette.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("button_anonymous_feedback")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.feedbackButtonLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val shareText = AppReleaseCatalog.buildInviteShareText(profile.stream, isSw)
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, strings.appName)
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, strings.inviteClassmatesTitle))
                            },
                            shape = RoundedCornerShape(AppRadii.md),
                            border = BorderStroke(1.dp, palette.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("button_invite_classmates")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.inviteClassmatesTitle,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    ReportErrorQuickActionCard(
                        profile = profile,
                        modifier = Modifier.fillMaxWidth()
                    )
                    DeveloperContactCard()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(AppRadii.sm))
                            .clickable(enabled = profile.role.equals("admin", ignoreCase = true)) {
                                versionTapCount++
                                if (versionTapCount >= 5) {
                                    versionTapCount = 0
                                    viewModel.openAdminPortal()
                                }
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${strings.appName} • v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }
    }

    if (showFeedbackDialog) {
        AnonymousFeedbackDialog(
            profile = profile,
            onDismiss = { showFeedbackDialog = false }
        )
    }

    if (showTermsSheet) {
        TermsAndPrivacySheet(
            showAcceptButton = false,
            onAcceptAndClose = { showTermsSheet = false },
            onDismiss = { showTermsSheet = false }
        )
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            onSubmit = { newPwd ->
                val deferred = kotlinx.coroutines.CompletableDeferred<Result<Unit>>()
                viewModel.changePassword(newPwd) { deferred.complete(it) }
                deferred.await()
            },
            onSuccessClose = {
                showChangePasswordDialog = false
                Toast.makeText(
                    context,
                    if (isSw) "Neno la siri limebadilishwa!" else "Password updated successfully!",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onDismiss = { showChangePasswordDialog = false }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isDeletingAccount) {
                    viewModel.clearDeleteAccountError()
                    showDeleteAccountDialog = false
                }
            },
            containerColor = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            title = {
                Text(
                    text = strings.settingsDeleteAccountConfirmTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.settingsDeleteAccountConfirmBody,
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 19.sp
                    )
                    if (!deleteAccountError.isNullOrBlank()) {
                        Surface(
                            color = AppStatusColors.Danger.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(AppRadii.xs),
                            border = BorderStroke(1.dp, AppStatusColors.Danger.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = deleteAccountError.orEmpty(),
                                color = AppStatusColors.Danger,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAccount {
                            showDeleteAccountDialog = false
                        }
                    },
                    enabled = !isDeletingAccount,
                    shape = RoundedCornerShape(AppRadii.sm),
                    colors = ButtonDefaults.buttonColors(containerColor = AppStatusColors.Danger),
                    modifier = Modifier.testTag("button_confirm_delete_account")
                ) {
                    if (isDeletingAccount) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isDeletingAccount) strings.settingsDeletingAccount else strings.settingsDeleteAccountAction,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.clearDeleteAccountError()
                        showDeleteAccountDialog = false
                    },
                    enabled = !isDeletingAccount
                ) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }

    if (showSwitchGroupDialog) {
        var selection by remember(profile, programs) {
            mutableStateOf(resolveSelectionFromProfile(programs, profile))
        }

        AlertDialog(
            onDismissRequest = { showSwitchGroupDialog = false },
            containerColor = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            title = {
                Text(
                    text = strings.switchProgrammeTitle,
                    style = MaterialTheme.typography.titleMedium,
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
                    },
                    shape = RoundedCornerShape(AppRadii.sm),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text(strings.applyLabel, color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSwitchGroupDialog = false }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }

    val restoreCandidate = pendingRestoreBackup
    if (restoreCandidate != null) {
        val p = restoreCandidate.preview
        AlertDialog(
            onDismissRequest = { if (!isBackupBusy) pendingRestoreBackup = null },
            containerColor = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            title = {
                Text(
                    text = if (isSw) "Rejesha Nakala?" else "Restore Backup?",
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isSw) {
                            "Faili ya nakala (v${p.version}) imepatikana. Vipengele vifuatavyo vitaunganishwa kwa usalama:"
                        } else {
                            "Backup file (v${p.version}) is valid. The following items will be safely merged:"
                        },
                        fontSize = 13.sp,
                        color = palette.textSecondary
                    )
                    Text(
                        text = if (isSw) {
                            "• Vipindi vya ratiba: ${p.timetableCount}\n• Kazi/mitihani: ${p.assignmentCount}\n• Shajara binafsi: ${p.diaryCount}\n• Mipangilio ya arifa: ${if (p.hasSettings) "Ndiyo" else "Hapana"}"
                        } else {
                            "• Timetable sessions: ${p.timetableCount}\n• Assignments/exams: ${p.assignmentCount}\n• Personal diary entries: ${p.diaryCount}\n• Notification settings: ${if (p.hasSettings) "Included" else "None"}"
                        },
                        fontSize = 13.sp,
                        color = palette.textPrimary,
                        lineHeight = 20.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBackupBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_backup_confirm_restore_button"),
                    onClick = {
                        scope.launch {
                            isBackupBusy = true
                            runCatching {
                                viewModel.restoreBackup(restoreCandidate)
                            }.onSuccess { result ->
                                pendingRestoreBackup = null
                                val msg = if (isSw) {
                                    "Imerejeshwa: vipindi ${result.timetableCount}, kazi ${result.assignmentCount}, shajara ${result.diaryCount}"
                                } else {
                                    "Restored: ${result.timetableCount} sessions, ${result.assignmentCount} assignments, ${result.diaryCount} diary entries"
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Restore failed.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            isBackupBusy = false
                        }
                    }
                ) {
                    Text(
                        text = if (isSw) "Rejesha Sasa" else "Restore Now",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingRestoreBackup = null },
                    enabled = !isBackupBusy,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }

    if (showCommunityHubsSheet) {
        CommunityHubsSheet(
            currentUniversity = profile.university,
            onDismiss = { showCommunityHubsSheet = false }
        )
    }
}

@Composable
private fun TimingToggleRow(
    label: String,
    subtext: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    textColor: Color
) {
    val palette = LocalTimeThemePalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = textColor)
            Text(text = subtext, fontSize = 11.sp, color = palette.textSecondary)
        }
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = palette.primary,
                checkmarkColor = palette.onPrimary,
                uncheckedColor = palette.textSecondary.copy(alpha = 0.7f)
            )
        )
    }
}

@Composable
private fun SoundSelectorRow(
    label: String,
    currentSoundKey: String,
    sounds: List<SoundInfo>,
    chooseFromDeviceLabel: String,
    onSelect: (String) -> Unit,
    onPickFromDevice: () -> Unit,
    palette: com.example.ui.theme.TimeThemePalette
) {
    var expanded by remember { mutableStateOf(false) }
    val currentSoundName = sounds.find { it.key == currentSoundKey }?.displayName ?: currentSoundKey

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Box {
            FilledTonalButton(
                onClick = { expanded = true },
                shape = RoundedCornerShape(AppRadii.sm),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(text = currentSoundName, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                sounds.forEach { s ->
                    DropdownMenuItem(
                        text = { Text(s.displayName, fontSize = 13.sp) },
                        onClick = {
                            onSelect(s.key)
                            expanded = false
                        }
                    )
                }
                HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.5f))
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = palette.primary)
                    },
                    text = {
                        Text(
                            text = chooseFromDeviceLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primary
                        )
                    },
                    onClick = {
                        expanded = false
                        onPickFromDevice()
                    }
                )
            }
        }
    }
}

@Composable
private fun ReliabilityStatusRow(
    title: String,
    subtitle: String,
    isGranted: Boolean,
    activeLabel: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadii.sm))
            .background(palette.surfaceVariant.copy(alpha = 0.55f))
            .then(
                if (palette.isDark) Modifier.border(1.dp, palette.cardBorder.copy(alpha = 0.25f), RoundedCornerShape(AppRadii.sm))
                else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (isGranted) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                contentDescription = null,
                tint = if (isGranted) AppStatusColors.Success else AppStatusColors.WarningCoral,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = palette.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (isGranted) {
            Text(
                text = activeLabel,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AppStatusColors.Success
            )
        } else {
            FilledTonalButton(
                onClick = onAction,
                shape = RoundedCornerShape(AppRadii.xs),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 38.dp)
            ) {
                Text(actionLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
