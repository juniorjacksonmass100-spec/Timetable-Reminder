package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ScheduleStateHelper
import com.example.data.model.AssignmentEntity
import com.example.data.model.ReminderItem
import com.example.data.model.TimetableItem
import com.example.i18n.AppStrings
import com.example.i18n.LocalAppStrings
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.EditorialPhotoCard
import com.example.ui.components.EditorialScrimMode
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.PremiumEmptyStateCard
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.ScreenBackHeader
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import com.example.ui.theme.TimeThemePalette
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun CalendarScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val bottomNavPadding = LocalBottomNavPadding.current
    val isSw = strings.languageCode == "sw"

    val timetables by viewModel.allTimetables.collectAsState()
    val reminders by viewModel.allReminders.collectAsState()
    val assignments by viewModel.allAssignments.collectAsState()

    var currentCalendar by remember { mutableStateOf(Calendar.getInstance()) }
    var selectedDate by remember { mutableStateOf(Calendar.getInstance()) }

    val locale = remember(isSw) {
        if (isSw) Locale.forLanguageTag("sw-TZ") else Locale.getDefault()
    }
    val monthFormatter = remember(locale) { SimpleDateFormat("MMMM yyyy", locale) }
    val selectedDateFormatter = remember(locale) { SimpleDateFormat("EEEE, d MMMM yyyy", locale) }
    val timeFormatter = remember(locale) { SimpleDateFormat("HH:mm", locale) }
    val monthFormat = remember(currentCalendar.timeInMillis, monthFormatter) {
        monthFormatter.format(currentCalendar.time)
    }

    val daysInMonth = remember(currentCalendar.get(Calendar.MONTH), currentCalendar.get(Calendar.YEAR)) {
        val cal = currentCalendar.clone() as Calendar
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val list = mutableListOf<Int?>()
        val offset = (firstDayOfWeek + 5) % 7
        repeat(offset) { list.add(null) }
        for (i in 1..maxDays) { list.add(i) }
        list
    }

    val activeTimetables = remember(timetables) {
        ScheduleStateHelper.filterUpcomingTimetables(timetables)
    }
    val weekdaysWithClasses = remember(activeTimetables) {
        activeTimetables.map { it.dayOfWeek }.toSet()
    }

    val reminderDateKeys = remember(reminders, assignments) {
        val remKeys = reminders.filter { !it.isCompleted }.map { rem ->
            val c = Calendar.getInstance().apply { timeInMillis = rem.dueDateTimeMillis }
            "${c.get(Calendar.YEAR)}-${c.get(Calendar.MONTH)}-${c.get(Calendar.DAY_OF_MONTH)}"
        }
        val asgKeys = assignments.filter { !it.isCompleted }.map { asg ->
            val c = Calendar.getInstance().apply { timeInMillis = asg.dueDateTimeMillis }
            "${c.get(Calendar.YEAR)}-${c.get(Calendar.MONTH)}-${c.get(Calendar.DAY_OF_MONTH)}"
        }
        (remKeys + asgKeys).toSet()
    }

    val selectedDayOfWeek = remember(selectedDate.timeInMillis) {
        when (selectedDate.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    val selectedDayClasses by remember(activeTimetables, selectedDayOfWeek) {
        derivedStateOf {
            activeTimetables.filter { it.dayOfWeek == selectedDayOfWeek }.sortedBy { it.startTime }
        }
    }

    val selectedDayReminders by remember(reminders, selectedDate.timeInMillis) {
        derivedStateOf {
            val targetYear = selectedDate.get(Calendar.YEAR)
            val targetMonth = selectedDate.get(Calendar.MONTH)
            val targetDay = selectedDate.get(Calendar.DAY_OF_MONTH)
            reminders.filter { rem ->
                val c = Calendar.getInstance().apply { timeInMillis = rem.dueDateTimeMillis }
                c.get(Calendar.YEAR) == targetYear &&
                    c.get(Calendar.MONTH) == targetMonth &&
                    c.get(Calendar.DAY_OF_MONTH) == targetDay
            }.sortedBy { it.dueDateTimeMillis }
        }
    }

    val selectedDayAssignments by remember(assignments, selectedDate.timeInMillis) {
        derivedStateOf {
            val targetYear = selectedDate.get(Calendar.YEAR)
            val targetMonth = selectedDate.get(Calendar.MONTH)
            val targetDay = selectedDate.get(Calendar.DAY_OF_MONTH)
            assignments.filter { asg ->
                val c = Calendar.getInstance().apply { timeInMillis = asg.dueDateTimeMillis }
                c.get(Calendar.YEAR) == targetYear &&
                    c.get(Calendar.MONTH) == targetMonth &&
                    c.get(Calendar.DAY_OF_MONTH) == targetDay
            }.sortedBy { it.dueDateTimeMillis }
        }
    }

    val selectedFormat = remember(selectedDate.timeInMillis, selectedDateFormatter) {
        selectedDateFormatter.format(selectedDate.time).replaceFirstChar { it.uppercase() }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val isWide = maxWidth >= 680.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isWide) 24.dp else 18.dp)
        ) {
            ScreenBackHeader(
                title = strings.calendarTitle,
                subtitle = strings.calendarSubtitle,
                onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) }
            )

            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Column(modifier = Modifier.weight(0.92f)) {
                        CalendarMonthCard(
                            monthFormat = monthFormat,
                            daysInMonth = daysInMonth,
                            currentCalendar = currentCalendar,
                            selectedDate = selectedDate,
                            weekdaysWithClasses = weekdaysWithClasses,
                            reminderDateKeys = reminderDateKeys,
                            isSw = isSw,
                            palette = palette,
                            strings = strings,
                            onPrevMonth = {
                                val newCal = currentCalendar.clone() as Calendar
                                newCal.add(Calendar.MONTH, -1)
                                currentCalendar = newCal
                            },
                            onNextMonth = {
                                val newCal = currentCalendar.clone() as Calendar
                                newCal.add(Calendar.MONTH, 1)
                                currentCalendar = newCal
                            },
                            onSelectDate = { selectedDate = it }
                        )
                    }

                    Column(modifier = Modifier.weight(1.08f)) {
                        Text(
                            text = selectedFormat,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        CalendarAgendaList(
                            selectedDayClasses = selectedDayClasses,
                            selectedDayAssignments = selectedDayAssignments,
                            selectedDayReminders = selectedDayReminders,
                            timeFormatter = timeFormatter,
                            bottomClearance = 24.dp + bottomNavPadding,
                            palette = palette,
                            strings = strings,
                            onOpenClass = { viewModel.openTimetableForDay(selectedDayOfWeek) },
                            onOpenAssignment = { asg ->
                                val cat = if (asg.itemCategory.equals("ASSIGNMENT", ignoreCase = true)) {
                                    "ASSIGNMENT"
                                } else {
                                    "EXAM"
                                }
                                viewModel.openAssignmentFromCalendar(asg.id, cat)
                            },
                            onOpenReminder = { rem -> viewModel.openReminderFromCalendar(rem.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(4.dp))
                CalendarMonthCard(
                    monthFormat = monthFormat,
                    daysInMonth = daysInMonth,
                    currentCalendar = currentCalendar,
                    selectedDate = selectedDate,
                    weekdaysWithClasses = weekdaysWithClasses,
                    reminderDateKeys = reminderDateKeys,
                    isSw = isSw,
                    palette = palette,
                    strings = strings,
                    onPrevMonth = {
                        val newCal = currentCalendar.clone() as Calendar
                        newCal.add(Calendar.MONTH, -1)
                        currentCalendar = newCal
                    },
                    onNextMonth = {
                        val newCal = currentCalendar.clone() as Calendar
                        newCal.add(Calendar.MONTH, 1)
                        currentCalendar = newCal
                    },
                    onSelectDate = { selectedDate = it }
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = selectedFormat,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )

                Spacer(modifier = Modifier.height(8.dp))

                CalendarAgendaList(
                    selectedDayClasses = selectedDayClasses,
                    selectedDayAssignments = selectedDayAssignments,
                    selectedDayReminders = selectedDayReminders,
                    timeFormatter = timeFormatter,
                    bottomClearance = 24.dp + bottomNavPadding,
                    palette = palette,
                    strings = strings,
                    onOpenClass = { viewModel.openTimetableForDay(selectedDayOfWeek) },
                    onOpenAssignment = { asg ->
                        val cat = if (asg.itemCategory.equals("ASSIGNMENT", ignoreCase = true)) {
                            "ASSIGNMENT"
                        } else {
                            "EXAM"
                        }
                        viewModel.openAssignmentFromCalendar(asg.id, cat)
                    },
                    onOpenReminder = { rem -> viewModel.openReminderFromCalendar(rem.id) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CalendarMonthCard(
    monthFormat: String,
    daysInMonth: List<Int?>,
    currentCalendar: Calendar,
    selectedDate: Calendar,
    weekdaysWithClasses: Set<Int>,
    reminderDateKeys: Set<String>,
    isSw: Boolean,
    palette: TimeThemePalette,
    strings: AppStrings,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (Calendar) -> Unit
) {
    EditorialPhotoCard(
        backgroundImageRes = R.drawable.img_card_notebook_pen,
        scrimMode = EditorialScrimMode.CENTER_SOFT,
        imageAlpha = 0.48f,
        shape = RoundedCornerShape(AppRadii.xl),
        contentPadding = 16.dp
    ) {
        val onCardPrimary = palette.onEditorialPrimary
        val onCardMuted = palette.onEditorialPrimary.copy(alpha = 0.72f)
        val accentGold = palette.editorialAccent

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onPrevMonth,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("calendar_prev_month")
            ) {
                Icon(
                    Icons.Rounded.ChevronLeft,
                    contentDescription = if (isSw) "Mwezi uliopita" else "Previous month",
                    tint = accentGold
                )
            }

            Text(
                text = monthFormat.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = onCardPrimary
            )

            IconButton(
                onClick = onNextMonth,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("calendar_next_month")
            ) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = if (isSw) "Mwezi ujao" else "Next month",
                    tint = accentGold
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            listOf(
                strings.monShort,
                strings.tueShort,
                strings.wedShort,
                strings.thuShort,
                strings.friShort,
                strings.satShort,
                strings.sunShort
            ).forEach { day ->
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = onCardMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(7),
            modifier = Modifier.height(220.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(daysInMonth) { dayNum ->
                if (dayNum != null) {
                    val cellCal = (currentCalendar.clone() as Calendar).apply {
                        set(Calendar.DAY_OF_MONTH, dayNum)
                    }
                    val cellDow = when (cellCal.get(Calendar.DAY_OF_WEEK)) {
                        Calendar.MONDAY -> 1
                        Calendar.TUESDAY -> 2
                        Calendar.WEDNESDAY -> 3
                        Calendar.THURSDAY -> 4
                        Calendar.FRIDAY -> 5
                        Calendar.SATURDAY -> 6
                        Calendar.SUNDAY -> 7
                        else -> 1
                    }
                    val cellKey = "${cellCal.get(Calendar.YEAR)}-${cellCal.get(Calendar.MONTH)}-$dayNum"
                    val hasEvents = weekdaysWithClasses.contains(cellDow) || reminderDateKeys.contains(cellKey)

                    val isSelected = selectedDate.get(Calendar.DAY_OF_MONTH) == dayNum &&
                        selectedDate.get(Calendar.MONTH) == currentCalendar.get(Calendar.MONTH) &&
                        selectedDate.get(Calendar.YEAR) == currentCalendar.get(Calendar.YEAR)

                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(AppRadii.sm))
                            .background(if (isSelected) accentGold else Color.Transparent)
                            .clickable { onSelectDate(cellCal) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$dayNum",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (isSelected) Color(0xFF151822) else onCardPrimary
                            )
                            if (hasEvents) {
                                Spacer(modifier = Modifier.height(1.dp))
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) Color(0xFF151822) else accentGold)
                                )
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.aspectRatio(1f))
                }
            }
        }
    }
}

@Composable
private fun CalendarAgendaList(
    selectedDayClasses: List<TimetableItem>,
    selectedDayAssignments: List<AssignmentEntity>,
    selectedDayReminders: List<ReminderItem>,
    timeFormatter: SimpleDateFormat,
    bottomClearance: androidx.compose.ui.unit.Dp,
    palette: TimeThemePalette,
    strings: AppStrings,
    onOpenClass: () -> Unit,
    onOpenAssignment: (AssignmentEntity) -> Unit,
    onOpenReminder: (ReminderItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedDayClasses.isEmpty() && selectedDayReminders.isEmpty() && selectedDayAssignments.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(bottom = bottomClearance),
            contentAlignment = Alignment.TopCenter
        ) {
            PremiumEmptyStateCard(
                icon = Icons.Rounded.EventAvailable,
                title = strings.calendarNothingScheduled,
                body = strings.calendarSubtitle
            )
        }
    } else {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(bottom = bottomClearance),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectedDayClasses.isNotEmpty()) {
                item {
                    SectionHeaderRow(
                        title = strings.calendarClassesSection,
                        actionLabel = strings.calendarTapToOpenHint,
                        onActionClick = onOpenClass
                    )
                }
                items(selectedDayClasses, key = { "cls_${it.id}" }) { item ->
                    val localizedType = when {
                        item.type.equals("Tutorial", true) || item.type.equals("Seminar", true) -> strings.typeTutorial
                        item.type.contains("Practical", true) || item.type.contains("Lab", true) -> strings.typePractical
                        item.type.contains("Self", true) -> strings.typeSelfStudy
                        else -> strings.typeLecture
                    }
                    PremiumSurfaceCard(
                        contentPadding = 14.dp,
                        onClick = onOpenClass,
                        modifier = Modifier.testTag("calendar_class_item_${item.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${item.startTime} – ${item.endTime}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.primary
                                    )
                                    StatusPill(text = localizedType, accentColor = palette.primary)
                                }
                                Text(
                                    text = item.courseName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                val metaLine = listOfNotNull(
                                    item.room.takeIf { it.isNotBlank() }?.let { strings.roomPrefix(it) },
                                    item.lecturer.takeIf { it.isNotBlank() }
                                ).joinToString(" • ")
                                if (metaLine.isNotEmpty()) {
                                    Text(
                                        text = metaLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = strings.calendarTapToOpenHint,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (selectedDayAssignments.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    SectionHeaderRow(
                        title = strings.calendarAssignmentsSection,
                        actionLabel = strings.calendarTapToOpenHint
                    )
                }
                items(selectedDayAssignments, key = { "asg_${it.id}" }) { asg ->
                    val accent = if (asg.itemCategory == "ASSIGNMENT") palette.primary else AppStatusColors.WarningCoral
                    PremiumSurfaceCard(
                        contentPadding = 14.dp,
                        onClick = { onOpenAssignment(asg) },
                        modifier = Modifier.testTag("calendar_assignment_item_${asg.id}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (asg.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Assignment,
                                contentDescription = null,
                                tint = if (asg.isCompleted) AppStatusColors.Success else accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                val catTag = when (asg.itemCategory.uppercase()) {
                                    "CAT" -> "CAT • "
                                    "UE_EXAM" -> "${strings.assignmentTypeExam} • "
                                    else -> ""
                                }
                                val modLine = listOf(asg.courseCode, asg.courseName)
                                    .filter { it.isNotBlank() }
                                    .distinct()
                                    .joinToString(" • ")
                                Text(
                                    text = "$catTag${timeFormatter.format(Date(asg.dueDateTimeMillis))} • $modLine",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                                Text(
                                    text = asg.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                val metaParts = listOfNotNull(
                                    asg.venue.takeIf { it.isNotBlank() }?.let { strings.roomPrefix(it) },
                                    asg.lecturer.takeIf { it.isNotBlank() }?.let { strings.lecturerPrefix(it) }
                                )
                                if (metaParts.isNotEmpty()) {
                                    Text(
                                        text = metaParts.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = strings.calendarTapToOpenHint,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (selectedDayReminders.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    SectionHeaderRow(
                        title = strings.calendarRemindersSection,
                        actionLabel = strings.calendarTapToOpenHint
                    )
                }
                items(selectedDayReminders, key = { "rem_${it.id}" }) { rem ->
                    PremiumSurfaceCard(
                        contentPadding = 14.dp,
                        onClick = { onOpenReminder(rem) },
                        modifier = Modifier.testTag("calendar_reminder_item_${rem.id}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (rem.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = if (rem.isCompleted) AppStatusColors.Success else AppStatusColors.WarningCoral,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = timeFormatter.format(Date(rem.dueDateTimeMillis)),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = AppStatusColors.WarningCoral
                                )
                                Text(
                                    text = rem.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                if (rem.description.isNotBlank()) {
                                    Text(
                                        text = rem.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = strings.calendarTapToOpenHint,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
