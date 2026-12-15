package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.example.data.FreeVenuesFinder
import com.example.data.model.TimetableItem
import com.example.i18n.LocalAppStrings
import com.example.parser.OfflineTimetableParser
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.FreeVenuesDialog
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.PremiumEmptyStateCard
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.ScreenBackHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val context = LocalContext.current
    val bottomNavPadding = LocalBottomNavPadding.current

    val timetables by viewModel.allTimetables.collectAsState()
    val programs by viewModel.allPrograms.collectAsState()
    val profile by viewModel.userProfile.collectAsState()
    val ifmCampusTimetables by viewModel.ifmCampusTimetables.collectAsState()
    val isSyncingIfmVenues by viewModel.isSyncingIfmVenues.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()
    val isIfmUser = remember(profile.university) {
        FreeVenuesFinder.isSupportedForUniversity(profile.university)
    }

    LaunchedEffect(syncMessage) {
        if (syncMessage != null) {
            Toast.makeText(context, syncMessage, Toast.LENGTH_SHORT).show()
            viewModel.clearSyncMessage()
        }
    }

    var selectedDay by remember {
        val today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        val initialDay = when (today) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
        mutableIntStateOf(initialDay)
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showFreeVenuesDialog by remember { mutableStateOf(false) }
    var itemToEdit by remember { mutableStateOf<TimetableItem?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<TimetableItem?>(null) }

    val days = remember(strings) {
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

    val currentDayClasses by remember(timetables, selectedDay) {
        derivedStateOf {
            timetables
                .filter { it.dayOfWeek == selectedDay }
                .sortedBy { it.startTime }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val isWide = maxWidth >= 680.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 960.dp)
                    .padding(horizontal = 20.dp)
            ) {
                ScreenBackHeader(
                    title = strings.timetableTitle,
                    subtitle = strings.timetableSubtitle,
                    onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) },
                    trailingContent = if (isIfmUser) {
                        {
                            Surface(
                                color = palette.cardBackground,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, palette.cardStrokeBrush),
                                modifier = Modifier.size(48.dp)
                            ) {
                                IconButton(
                                    onClick = { showFreeVenuesDialog = true },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("timetable_free_venues_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MeetingRoom,
                                        contentDescription = strings.freeVenuesTitle,
                                        tint = palette.primary
                                    )
                                }
                            }
                        }
                    } else null
                )

                // Action Toolbar: Restore Official Stream Schedule + Offline Import
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = { viewModel.restoreOfficialTimetable() },
                        enabled = !isSyncing,
                        shape = RoundedCornerShape(AppRadii.md),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.primaryContainer,
                            contentColor = palette.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("button_restore_official")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = palette.onPrimaryContainer
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSyncing) strings.timetableRestoring else strings.timetableRestoreOfficial,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { showImportDialog = true },
                        shape = RoundedCornerShape(AppRadii.md),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("button_import_timetable")
                    ) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.timetableImportBtn,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                if (profile.isTimetableSuspended) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                        border = BorderStroke(1.dp, AppStatusColors.WarningCoral.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("timetable_suspended_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AppStatusColors.WarningCoral.copy(alpha = 0.08f))
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = strings.timetableSuspendedTitle,
                                tint = AppStatusColors.WarningCoral,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = strings.timetableSuspendedTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AppStatusColors.WarningCoral
                                )
                                Text(
                                    text = profile.timetableSuspensionMessage.ifBlank { strings.timetableSuspendedDefaultBody },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                }

                // Days Strip Selector
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(days, key = { it.first }) { (dayNum, dayName) ->
                        val isSelected = selectedDay == dayNum
                        val classesCount = remember(timetables, dayNum) { timetables.count { it.dayOfWeek == dayNum } }
                        Surface(
                            color = if (isSelected) palette.primary else palette.cardBackground,
                            shape = RoundedCornerShape(AppRadii.md),
                            border = if (isSelected) null else BorderStroke(1.dp, palette.cardStrokeBrush),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 68.dp, minHeight = 52.dp)
                                .clip(RoundedCornerShape(AppRadii.md))
                                .clickable { selectedDay = dayNum }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = dayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else palette.textPrimary
                                )
                                Text(
                                    text = strings.timetableClassCount(classesCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = if (isSelected) Color.White.copy(alpha = 0.88f) else palette.textSecondary
                                )
                            }
                        }
                    }
                }

                // Timetable Items List
                if (currentDayClasses.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = bottomNavPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        PremiumEmptyStateCard(
                            icon = Icons.Default.CalendarToday,
                            title = strings.timetableNoClassesDay,
                            body = strings.timetableEmptyTip,
                            ctaLabel = strings.timetableAddClass,
                            onCtaClick = {
                                itemToEdit = null
                                showAddDialog = true
                            },
                            modifier = Modifier.widthIn(max = 460.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 92.dp + bottomNavPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (isWide) {
                            val pairs = currentDayClasses.chunked(2)
                            items(pairs, key = { row -> row.joinToString("_") { it.id.toString() } }) { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    rowItems.forEach { item ->
                                        TimetableClassCard(
                                            item = item,
                                            onEdit = {
                                                itemToEdit = item
                                                showAddDialog = true
                                            },
                                            onDelete = { pendingDeleteItem = item },
                                            onFocus = {
                                                viewModel.setFocusCourse(item.courseCode, item.courseName)
                                                viewModel.navigateTo(AppScreen.FOCUS)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            items(currentDayClasses, key = { it.id }) { item ->
                                TimetableClassCard(
                                    item = item,
                                    onEdit = {
                                        itemToEdit = item
                                        showAddDialog = true
                                    },
                                    onDelete = { pendingDeleteItem = item },
                                    onFocus = {
                                        viewModel.setFocusCourse(item.courseCode, item.courseName)
                                        viewModel.navigateTo(AppScreen.FOCUS)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                itemToEdit = null
                showAddDialog = true
            },
            containerColor = palette.primary,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 20.dp + bottomNavPadding)
                .testTag("fab_add_class")
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.timetableAddClass)
        }
    }

    // Delete Confirmation Dialog
    pendingDeleteItem?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            shape = RoundedCornerShape(AppRadii.xl),
            containerColor = palette.surface,
            title = {
                Text(
                    text = strings.timetableDeleteConfirmTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = strings.timetableDeleteConfirmBody(target.courseName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTimetableItem(target)
                        pendingDeleteItem = null
                    },
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = ButtonDefaults.buttonColors(containerColor = AppStatusColors.Danger)
                ) {
                    Text(strings.delete, color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }

    if (showAddDialog) {
        AddEditClassDialog(
            initialItem = itemToEdit,
            initialDay = selectedDay,
            onDismiss = { showAddDialog = false },
            onSave = { savedItem ->
                if (itemToEdit == null) {
                    viewModel.addTimetableItem(savedItem)
                } else {
                    viewModel.updateTimetableItem(savedItem)
                }
                showAddDialog = false
            }
        )
    }

    if (showImportDialog) {
        ImportTimetableDialog(
            viewModel = viewModel,
            isSw = isSw,
            onDismiss = { showImportDialog = false }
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
            initialDayOfWeek = selectedDay,
            onDismiss = { showFreeVenuesDialog = false }
        )
    }
}

@Composable
private fun TimetableClassCard(
    item: TimetableItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current

    val localizedType = when {
        item.type.equals("Tutorial", true) || item.type.equals("Seminar", true) -> strings.typeTutorial
        item.type.contains("Practical", true) || item.type.contains("Lab", true) -> strings.typePractical
        item.type.contains("Self", true) -> strings.typeSelfStudy
        else -> strings.typeLecture
    }
    val typeAccent = if (
        item.type.equals("Tutorial", ignoreCase = true) ||
        item.type.equals("Seminar", ignoreCase = true)
    ) AppStatusColors.Info else palette.primary

    PremiumSurfaceCard(
        modifier = modifier,
        shape = RoundedCornerShape(AppRadii.lg),
        contentPadding = 18.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            StatusPill(
                text = localizedType.uppercase(),
                accentColor = typeAccent,
                filled = true
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = strings.edit,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = strings.delete,
                        tint = AppStatusColors.WarningCoral,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = item.courseName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )
        if (item.courseCode.isNotBlank() && !item.courseCode.equals(item.courseName, ignoreCase = true)) {
            Text(
                text = item.courseCode,
                style = MaterialTheme.typography.labelMedium,
                color = palette.primary
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = palette.primary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${item.startTime} – ${item.endTime}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
            }

            if (item.room.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Place, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = item.room,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                }
            }
        }

        if (item.lecturer.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = strings.lecturerPrefix(item.lecturer),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onFocus,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.primary),
            border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(AppRadii.md),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .testTag("timetable_focus_button")
        ) {
            Icon(
                imageVector = Icons.Default.Bolt,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "Focus on this subject", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AddEditClassDialog(
    initialItem: TimetableItem?,
    initialDay: Int,
    onDismiss: () -> Unit,
    onSave: (TimetableItem) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"

    var courseName by remember { mutableStateOf(initialItem?.courseName ?: "") }
    var courseCode by remember { mutableStateOf(initialItem?.courseCode ?: "") }
    var type by remember { mutableStateOf(initialItem?.type ?: "Lecture") }
    var startTime by remember { mutableStateOf(initialItem?.startTime ?: "09:00") }
    var endTime by remember { mutableStateOf(initialItem?.endTime ?: "11:00") }
    var room by remember { mutableStateOf(initialItem?.room ?: "") }
    var lecturer by remember { mutableStateOf(initialItem?.lecturer ?: "") }
    var dayOfWeek by remember { mutableIntStateOf(initialItem?.dayOfWeek ?: initialDay) }

    val dayChoices = listOf(
        1 to strings.monShort,
        2 to strings.tueShort,
        3 to strings.wedShort,
        4 to strings.thuShort,
        5 to strings.friShort,
        6 to strings.satShort,
        7 to strings.sunShort
    )

    val typeChoices = listOf(
        "Lecture" to strings.typeLecture,
        "Tutorial" to strings.typeTutorial,
        "Practical Lab" to strings.typePractical,
        "Self Study" to strings.typeSelfStudy
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(AppRadii.xl),
        containerColor = palette.surface,
        title = {
            Text(
                text = if (initialItem == null) strings.timetableAddDialogTitle else strings.timetableEditDialogTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = courseName,
                    onValueChange = { courseName = it },
                    label = { Text(strings.timetableCourseNameLabel) },
                    singleLine = true,
                    colors = premiumOutlinedFieldColors(),
                    shape = RoundedCornerShape(AppRadii.md),
                    modifier = Modifier.fillMaxWidth().testTag("input_course_name")
                )
                OutlinedTextField(
                    value = courseCode,
                    onValueChange = { courseCode = it },
                    label = { Text(strings.timetableCourseCodeLabel) },
                    singleLine = true,
                    colors = premiumOutlinedFieldColors(),
                    shape = RoundedCornerShape(AppRadii.md),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = strings.timetableSessionTypeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(typeChoices) { (rawType, label) ->
                        FilterChip(
                            selected = type.equals(rawType, ignoreCase = true),
                            onClick = { type = rawType },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(dayChoices) { (dayNum, label) ->
                        FilterChip(
                            selected = dayOfWeek == dayNum,
                            onClick = { dayOfWeek = dayNum },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text(if (isSw) "Kuanza (HH:mm)" else "Start (HH:mm)") },
                        singleLine = true,
                        colors = premiumOutlinedFieldColors(),
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text(if (isSw) "Kumaliza (HH:mm)" else "End (HH:mm)") },
                        singleLine = true,
                        colors = premiumOutlinedFieldColors(),
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text(strings.timetableVenueLabel) },
                    singleLine = true,
                    colors = premiumOutlinedFieldColors(),
                    shape = RoundedCornerShape(AppRadii.md),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lecturer,
                    onValueChange = { lecturer = it },
                    label = { Text(strings.timetableLecturerLabel) },
                    singleLine = true,
                    colors = premiumOutlinedFieldColors(),
                    shape = RoundedCornerShape(AppRadii.md),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (courseName.isNotBlank()) {
                        val fallbackVenue = if (isSw) "Itatangazwa" else "TBA"
                        val fallbackLecturer = if (isSw) "Mhadhiri" else "Instructor"
                        val newItem = initialItem?.copy(
                            dayOfWeek = dayOfWeek,
                            startTime = startTime.trim(),
                            endTime = endTime.trim(),
                            type = type,
                            courseCode = courseCode.trim(),
                            courseName = courseName.trim(),
                            room = room.trim().ifEmpty { fallbackVenue },
                            lecturer = lecturer.trim().ifEmpty { fallbackLecturer }
                        ) ?: TimetableItem(
                            dayOfWeek = dayOfWeek,
                            startTime = startTime.trim(),
                            endTime = endTime.trim(),
                            type = type,
                            courseCode = courseCode.trim(),
                            courseName = courseName.trim(),
                            room = room.trim().ifEmpty { fallbackVenue },
                            lecturer = lecturer.trim().ifEmpty { fallbackLecturer }
                        )
                        onSave(newItem)
                    }
                },
                shape = RoundedCornerShape(AppRadii.md),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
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
}

@Composable
private fun ImportTimetableDialog(
    viewModel: MainViewModel,
    isSw: Boolean,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    var timetableText by remember { mutableStateOf(OfflineTimetableParser.getUniversityDraftText()) }
    var parsedEntries by remember {
        mutableStateOf(OfflineTimetableParser.parseText(OfflineTimetableParser.getUniversityDraftText()))
    }
    var isPreviewMode by remember { mutableStateOf(true) }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            timetableText = OfflineTimetableParser.getUniversityDraftText()
            parsedEntries = OfflineTimetableParser.parseText(timetableText)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(AppRadii.xl),
        containerColor = palette.surface,
        title = {
            Text(
                text = if (isSw) "Ingiza Ratiba ya Nje ya Mtandao" else "Offline Timetable Import",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { docPickerLauncher.launch("*/*") },
                        shape = RoundedCornerShape(AppRadii.sm),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isSw) "Chagua Faili" else "Pick File (PDF/IMG)", fontSize = 11.sp, maxLines = 1)
                    }
                    Button(
                        onClick = {
                            timetableText = OfflineTimetableParser.getUniversityDraftText()
                            parsedEntries = OfflineTimetableParser.parseText(timetableText)
                            isPreviewMode = true
                        },
                        shape = RoundedCornerShape(AppRadii.sm),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isSw) "Pakia Rasimu" else "Load Draft", fontSize = 11.sp, maxLines = 1, color = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isPreviewMode) {
                    Text(
                        text = if (isSw) "Vipindi vilivyopatikana (${parsedEntries.size}):" else "Extracted Sessions (${parsedEntries.size}):",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(parsedEntries) { entry ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = palette.surfaceVariant),
                                shape = RoundedCornerShape(AppRadii.sm),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${entry.dayName} • ${entry.startTime}-${entry.endTime}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = palette.primary
                                        )
                                        Text(
                                            text = "${entry.courseName} (${entry.type})",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = "${strings.roomPrefix(entry.room)} • ${entry.lecturer}",
                                            fontSize = 11.sp,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = timetableText,
                        onValueChange = {
                            timetableText = it
                            parsedEntries = OfflineTimetableParser.parseText(it)
                        },
                        label = { Text(if (isSw) "Bandika maandishi ya ratiba" else "Paste Timetable Text") },
                        colors = premiumOutlinedFieldColors(),
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    viewModel.importParsedTimetable(parsedEntries)
                    onDismiss()
                },
                shape = RoundedCornerShape(AppRadii.md),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                modifier = Modifier.testTag("button_confirm_timetable_import")
            ) {
                Text(
                    text = if (isSw) "Hifadhi (${parsedEntries.size})" else "Save Locally (${parsedEntries.size})",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = palette.textSecondary)
            }
        }
    )
}
