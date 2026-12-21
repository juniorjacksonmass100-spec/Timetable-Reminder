package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.SoundPlayer
import com.example.data.model.FocusSessionEntity
import com.example.data.model.TimetableItem
import com.example.i18n.AppStrings
import com.example.i18n.LocalAppStrings
import com.example.ui.AppScreen
import com.example.ui.FocusUiState
import com.example.ui.MainViewModel
import com.example.ui.components.EditorialScrimMode
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.PremiumHeroPanel
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.ScreenBackHeader
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalDevicePerformance
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.TimeThemePalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun FocusScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val perf = LocalDevicePerformance.current
    val bottomNavPadding = LocalBottomNavPadding.current
    val focusState by viewModel.focusUiState.collectAsState()
    val timetables by viewModel.allTimetables.collectAsState()
    val focusSessions by viewModel.allFocusSessions.collectAsState()
    val context = LocalContext.current

    if (focusState.showDndPermissionPrompt) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissDndPermissionPrompt() },
            shape = RoundedCornerShape(AppRadii.xl),
            containerColor = palette.surface,
            title = {
                Text(
                    text = "Enable Auto Do Not Disturb",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = "To automatically silence calls and notifications during study focus sessions, Timetable Reminder needs permission to manage Do Not Disturb. You only need to grant this once.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissDndPermissionPrompt()
                        try {
                            val intent = android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                            context.startActivity(intent)
                        } catch (_: Exception) {}
                    },
                    shape = RoundedCornerShape(AppRadii.sm),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text("Grant DND Access", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissDndPermissionPrompt() }) {
                    Text("Later", color = palette.textSecondary)
                }
            }
        )
    }

    var showCustomControls by remember { mutableStateOf(false) }
    var customMinutes by remember(focusState.durationMinutes) {
        mutableFloatStateOf(focusState.durationMinutes.coerceIn(5, 120).toFloat())
    }

    val distinctCourses = remember(timetables) {
        timetables
            .distinctBy { it.courseCode.ifBlank { it.courseName }.lowercase() }
            .sortedBy { it.courseName }
    }

    val totalSeconds = (focusState.durationMinutes.coerceAtLeast(1) * 60).toFloat()
    val rawProgress = if (totalSeconds > 0f) {
        (focusState.remainingSeconds / totalSeconds).coerceIn(0f, 1f)
    } else 1f
    val animatedRingProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = if (perf.reducedMotion) 0 else 280),
        label = "focus_ring_progress"
    )

    val minsLeft = (focusState.remainingSeconds / 60).coerceAtLeast(0)
    val secsLeft = (focusState.remainingSeconds % 60).coerceAtLeast(0)
    val timerDisplay = remember(minsLeft, secsLeft) {
        String.format(Locale.getDefault(), "%02d:%02d", minsLeft, secsLeft)
    }

    val totalCompletedSessions = focusSessions.size
    val totalFocusMinutes = remember(focusSessions) { focusSessions.sumOf { it.durationMinutes } }
    val dateFmt = remember { SimpleDateFormat("EEE, d MMM • HH:mm", Locale.getDefault()) }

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
                    title = strings.focusModeTitle,
                    subtitle = strings.focusModeSubtitle,
                    onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) }
                )
            }

            focusState.completedBannerMinutes?.let { completedMins ->
                item {
                    PremiumSurfaceCard(
                        containerColor = AppStatusColors.SuccessSoft,
                        border = BorderStroke(1.dp, AppStatusColors.Success.copy(alpha = 0.45f)),
                        contentPadding = 14.dp,
                        modifier = Modifier.testTag("focus_completed_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = AppStatusColors.Success,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = strings.focusCompletedBanner(completedMins),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.dismissFocusCompletedBanner() },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = strings.close,
                                    tint = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (isWide) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(0.95f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            FocusTimerHeroCard(
                                focusState = focusState,
                                timerDisplay = timerDisplay,
                                animatedRingProgress = animatedRingProgress,
                                palette = palette,
                                strings = strings,
                                onStart = { viewModel.startFocusTimer() },
                                onPause = { viewModel.pauseFocusTimer() },
                                onStop = { viewModel.stopFocusTimer() }
                            )
                            FocusHistoryCard(
                                focusSessions = focusSessions,
                                totalCompletedSessions = totalCompletedSessions,
                                totalFocusMinutes = totalFocusMinutes,
                                dateFmt = dateFmt,
                                palette = palette,
                                strings = strings
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1.05f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            FocusPresetsCard(
                                focusState = focusState,
                                showCustomControls = showCustomControls,
                                customMinutes = customMinutes,
                                palette = palette,
                                strings = strings,
                                onSelectPreset = { mins, label, custom ->
                                    showCustomControls = custom
                                    viewModel.selectFocusPreset(mins, label)
                                },
                                onCustomMinutesChange = { next ->
                                    customMinutes = next
                                    viewModel.selectFocusPreset(next.roundToInt(), strings.focusPresetCustom)
                                }
                            )
                            FocusCourseCard(
                                focusState = focusState,
                                distinctCourses = distinctCourses,
                                palette = palette,
                                strings = strings,
                                onSelectCourse = { code, name -> viewModel.setFocusCourse(code, name) }
                            )
                            FocusAudioCard(
                                focusState = focusState,
                                palette = palette,
                                strings = strings,
                                onSetSoundMode = { viewModel.setFocusSoundMode(it) },
                                onSetAmbientKey = {
                                    viewModel.setFocusAmbientSoundKey(it)
                                    viewModel.playSoundPreview(it)
                                }
                            )
                        }
                    }
                }
            } else {
                item {
                    FocusTimerHeroCard(
                        focusState = focusState,
                        timerDisplay = timerDisplay,
                        animatedRingProgress = animatedRingProgress,
                        palette = palette,
                        strings = strings,
                        onStart = { viewModel.startFocusTimer() },
                        onPause = { viewModel.pauseFocusTimer() },
                        onStop = { viewModel.stopFocusTimer() }
                    )
                }
                item {
                    FocusPresetsCard(
                        focusState = focusState,
                        showCustomControls = showCustomControls,
                        customMinutes = customMinutes,
                        palette = palette,
                        strings = strings,
                        onSelectPreset = { mins, label, custom ->
                            showCustomControls = custom
                            viewModel.selectFocusPreset(mins, label)
                        },
                        onCustomMinutesChange = { next ->
                            customMinutes = next
                            viewModel.selectFocusPreset(next.roundToInt(), strings.focusPresetCustom)
                        }
                    )
                }
                item {
                    FocusCourseCard(
                        focusState = focusState,
                        distinctCourses = distinctCourses,
                        palette = palette,
                        strings = strings,
                        onSelectCourse = { code, name -> viewModel.setFocusCourse(code, name) }
                    )
                }
                item {
                    FocusAudioCard(
                        focusState = focusState,
                        palette = palette,
                        strings = strings,
                        onSetSoundMode = { viewModel.setFocusSoundMode(it) },
                        onSetAmbientKey = {
                            viewModel.setFocusAmbientSoundKey(it)
                            viewModel.playSoundPreview(it)
                        }
                    )
                }
                item {
                    FocusHistoryCard(
                        focusSessions = focusSessions,
                        totalCompletedSessions = totalCompletedSessions,
                        totalFocusMinutes = totalFocusMinutes,
                        dateFmt = dateFmt,
                        palette = palette,
                        strings = strings
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusTimerHeroCard(
    focusState: FocusUiState,
    timerDisplay: String,
    animatedRingProgress: Float,
    palette: TimeThemePalette,
    strings: AppStrings,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit
) {
    val ringColor = if (focusState.isRunning) palette.editorialAccent else palette.editorialAccent.copy(alpha = 0.85f)

    PremiumHeroPanel(
        modifier = Modifier.testTag("focus_timer_hero_card"),
        backgroundImageRes = R.drawable.img_card_focus_lamp,
        scrimMode = EditorialScrimMode.CENTER_SOFT,
        contentPadding = 22.dp
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            StatusPill(
                text = focusState.linkedCourseName.ifBlank { strings.focusGeneralStudy },
                accentColor = palette.editorialAccent
            )

            Spacer(modifier = Modifier.height(18.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(220.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 15.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        color = Color.White.copy(alpha = 0.14f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedRingProgress,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = timerDisplay,
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.onEditorialPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when {
                            focusState.isRunning -> strings.focusRunningStatus
                            focusState.isPaused -> strings.focusPausedStatus
                            else -> strings.focusReadyStatus
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onEditorialSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!focusState.isRunning) {
                    GradientPrimaryButton(
                        onClick = onStart,
                        containerColor = palette.editorialAccent,
                        contentColor = palette.onEditorialAccent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("focus_start_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.onEditorialAccent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (focusState.isPaused) strings.focusResumeButton else strings.focusStartButton,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onEditorialAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Button(
                        onClick = onPause,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.editorialAccent,
                            contentColor = palette.onEditorialAccent
                        ),
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("focus_pause_button")
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = null, tint = palette.onEditorialAccent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.focusPauseButton,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onEditorialAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (focusState.isRunning || focusState.isPaused) {
                    OutlinedButton(
                        onClick = onStop,
                        shape = RoundedCornerShape(AppRadii.md),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.editorialSurfaceDeep.copy(alpha = 0.55f),
                            contentColor = palette.onEditorialPrimary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("focus_stop_button")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.focusStopButton,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusPresetsCard(
    focusState: FocusUiState,
    showCustomControls: Boolean,
    customMinutes: Float,
    palette: TimeThemePalette,
    strings: AppStrings,
    onSelectPreset: (minutes: Int, label: String, custom: Boolean) -> Unit,
    onCustomMinutesChange: (Float) -> Unit
) {
    val timerLocked = focusState.isRunning || focusState.isPaused
    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val sprintSelected = !showCustomControls && focusState.durationMinutes == 15
                val pomoSelected = !showCustomControls && focusState.durationMinutes == 25
                FilterChip(
                    selected = sprintSelected,
                    onClick = { onSelectPreset(15, strings.focusPresetSprint, false) },
                    enabled = !timerLocked,
                    shape = RoundedCornerShape(AppRadii.sm),
                    label = {
                        Text(
                            text = strings.focusPresetSprint,
                            style = MaterialTheme.typography.labelMedium,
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
                        .testTag("focus_preset_15")
                )
                FilterChip(
                    selected = pomoSelected,
                    onClick = { onSelectPreset(25, strings.focusPresetPomodoro, false) },
                    enabled = !timerLocked,
                    shape = RoundedCornerShape(AppRadii.sm),
                    label = {
                        Text(
                            text = strings.focusPresetPomodoro,
                            style = MaterialTheme.typography.labelMedium,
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
                        .testTag("focus_preset_25")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val deepSelected = !showCustomControls && focusState.durationMinutes == 50
                FilterChip(
                    selected = deepSelected,
                    onClick = { onSelectPreset(50, strings.focusPresetDeep, false) },
                    enabled = !timerLocked,
                    shape = RoundedCornerShape(AppRadii.sm),
                    label = {
                        Text(
                            text = strings.focusPresetDeep,
                            style = MaterialTheme.typography.labelMedium,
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
                        .testTag("focus_preset_50")
                )
                FilterChip(
                    selected = showCustomControls,
                    onClick = { onSelectPreset(customMinutes.roundToInt(), strings.focusPresetCustom, true) },
                    enabled = !timerLocked,
                    shape = RoundedCornerShape(AppRadii.sm),
                    label = {
                        Text(
                            text = strings.focusPresetCustom,
                            style = MaterialTheme.typography.labelMedium,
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
                        .testTag("focus_preset_custom")
                )
            }

            AnimatedVisibility(visible = showCustomControls && !timerLocked) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.focusCustomMinutesLabel(customMinutes.roundToInt()),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val next = (customMinutes.roundToInt() - 5).coerceIn(5, 120)
                                onCustomMinutesChange(next.toFloat())
                            },
                            shape = RoundedCornerShape(AppRadii.sm),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("-5", fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = customMinutes,
                            onValueChange = onCustomMinutesChange,
                            valueRange = 5f..120f,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                val next = (customMinutes.roundToInt() + 5).coerceIn(5, 120)
                                onCustomMinutesChange(next.toFloat())
                            },
                            shape = RoundedCornerShape(AppRadii.sm),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("+5", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusCourseCard(
    focusState: FocusUiState,
    distinctCourses: List<TimetableItem>,
    palette: TimeThemePalette,
    strings: AppStrings,
    onSelectCourse: (code: String, name: String) -> Unit
) {
    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = strings.focusLinkCourseLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    val generalSelected = focusState.linkedCourseCode.isBlank() && focusState.linkedCourseName.isBlank()
                    FilterChip(
                        selected = generalSelected,
                        onClick = { onSelectCourse("", "") },
                        shape = RoundedCornerShape(AppRadii.sm),
                        label = { Text(strings.focusGeneralStudy, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                items(distinctCourses, key = { it.id }) { item ->
                    val code = item.courseCode.ifBlank { item.courseName }
                    val selected = focusState.linkedCourseName == item.courseName &&
                        focusState.linkedCourseCode == code
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCourse(code, item.courseName) },
                        shape = RoundedCornerShape(AppRadii.sm),
                        label = {
                            Text(
                                text = if (item.courseCode.isNotBlank() && !item.courseCode.equals(item.courseName, true)) {
                                    "${item.courseCode} • ${item.courseName}"
                                } else item.courseName,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusAudioCard(
    focusState: FocusUiState,
    palette: TimeThemePalette,
    strings: AppStrings,
    onSetSoundMode: (String) -> Unit,
    onSetAmbientKey: (String) -> Unit
) {
    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = strings.focusSoundModeLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            val modes = listOf(
                "CHIME" to strings.focusSoundChimeOnly,
                "AMBIENT_AND_CHIME" to strings.focusSoundAmbientAndChime,
                "VIBRATE_ONLY" to strings.focusSoundVibrateOnly
            )
            modes.forEach { (modeKey, modeLabel) ->
                val isSelected = focusState.soundMode == modeKey
                Surface(
                    color = if (isSelected) palette.primary.copy(alpha = 0.14f) else palette.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(AppRadii.sm),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) palette.primary else palette.cardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(AppRadii.sm))
                        .clickable { onSetSoundMode(modeKey) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = when (modeKey) {
                                "AMBIENT_AND_CHIME" -> Icons.Rounded.MusicNote
                                "VIBRATE_ONLY" -> Icons.Rounded.Vibration
                                else -> Icons.Rounded.NotificationsActive
                            },
                            contentDescription = null,
                            tint = if (isSelected) palette.primary else palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = modeLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) palette.primary else palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = focusState.soundMode == "AMBIENT_AND_CHIME") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.focusAmbientTrackLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SoundPlayer.FOCUS_AMBIENT_KEYS) { key ->
                            val soundName = SoundPlayer.BUILT_IN_SOUNDS.find { it.key == key }?.displayName ?: key
                            val selected = focusState.ambientSoundKey == key
                            FilterChip(
                                selected = selected,
                                onClick = { onSetAmbientKey(key) },
                                shape = RoundedCornerShape(AppRadii.sm),
                                label = { Text(soundName, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusHistoryCard(
    focusSessions: List<FocusSessionEntity>,
    totalCompletedSessions: Int,
    totalFocusMinutes: Int,
    dateFmt: SimpleDateFormat,
    palette: TimeThemePalette,
    strings: AppStrings
) {
    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeaderRow(
                title = strings.focusRecentSessionsTitle,
                actionLabel = strings.focusStatsSummary(totalCompletedSessions, totalFocusMinutes),
                onActionClick = {}
            )

            if (focusSessions.isEmpty()) {
                Text(
                    text = strings.focusNoSessionsYet,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    lineHeight = 18.sp
                )
            } else {
                focusSessions.take(6).forEach { session ->
                    Surface(
                        color = palette.surfaceVariant.copy(alpha = 0.48f),
                        shape = RoundedCornerShape(AppRadii.sm),
                        border = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.55f)) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(palette.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.courseName.ifBlank { strings.focusGeneralStudy },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${session.modeLabel} • ${dateFmt.format(Date(session.completedAtMillis))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            val isEarly = com.example.data.UserExperiencePrefs.isEndedEarlyFocusLabel(session.modeLabel)
                            val pillColor = if (isEarly) AppStatusColors.Warning else AppStatusColors.Success
                            val pillLabel = if (isEarly) {
                                "${session.durationMinutes} ${strings.focusMinutesUnit} • ${if (strings.languageCode == "sw") "Mapema" else "Early"}"
                            } else {
                                "${session.durationMinutes} ${strings.focusMinutesUnit}"
                            }
                            StatusPill(
                                text = pillLabel,
                                accentColor = pillColor
                            )
                        }
                    }
                }
            }
        }
    }
}
