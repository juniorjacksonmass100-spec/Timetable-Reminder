package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.FreeVenuesFinder
import com.example.data.ScheduleStateHelper
import com.example.data.VenueCategory
import com.example.data.model.ProgramEntity
import com.example.data.model.TimetableItem
import androidx.compose.foundation.BorderStroke
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import java.util.Calendar
import java.util.Locale

@Composable
fun FreeVenuesDialog(
    university: String,
    programs: List<ProgramEntity>,
    localTimetables: List<TimetableItem>,
    cloudIfmTimetables: List<TimetableItem> = emptyList(),
    isSyncing: Boolean = false,
    isTimetableSuspended: Boolean = false,
    suspensionMessage: String = "",
    onRefreshLive: (force: Boolean) -> Unit = {},
    initialDayOfWeek: Int = ScheduleStateHelper.calendarDayToIsoDay(Calendar.getInstance().get(Calendar.DAY_OF_WEEK)),
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"
    val context = LocalContext.current

    LaunchedEffect(isTimetableSuspended) {
        if (!isTimetableSuspended) {
            onRefreshLive(false)
        }
    }

    val nowMinutes = remember { FreeVenuesFinder.currentMinutesOfDay() }
    val nowHHmm = remember(nowMinutes) { FreeVenuesFinder.formatMinutes(nowMinutes) }

    var selectedDay by remember { mutableIntStateOf(initialDayOfWeek.coerceIn(1, 7)) }
    // null window pair = "Now" exact-minute live mode
    var selectedSlot by remember { mutableStateOf<Pair<String, String>?>(null) }
    var selectedCategory by remember { mutableStateOf(VenueCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showOccupied by remember { mutableStateOf(false) }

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

    val timeOptions = remember(nowHHmm, strings.freeVenuesNowChip) {
        listOf<Pair<String, Pair<String, String>?>>(
            "${strings.freeVenuesNowChip} ($nowHHmm)" to null,
            "08:00-10:00" to ("08:00" to "10:00"),
            "10:00-12:00" to ("10:00" to "12:00"),
            "12:00-14:00" to ("12:00" to "14:00"),
            "14:00-16:00" to ("14:00" to "16:00"),
            "16:00-18:00" to ("16:00" to "18:00"),
            "18:00-20:00" to ("18:00" to "20:00")
        )
    }

    val categories = remember(strings) {
        listOf(
            VenueCategory.ALL to strings.freeVenuesCatAll,
            VenueCategory.ROOM to strings.freeVenuesCatRooms,
            VenueCategory.HALL to strings.freeVenuesCatHalls,
            VenueCategory.THEATRE to strings.freeVenuesCatTheatres,
            VenueCategory.LAB to strings.freeVenuesCatLabs
        )
    }

    val isLiveNowMode = selectedSlot == null
    val effectiveWindow = selectedSlot ?: FreeVenuesFinder.defaultTimeWindow()

    val result = remember(
        university, programs, localTimetables, cloudIfmTimetables,
        selectedDay, selectedSlot, nowMinutes, isTimetableSuspended
    ) {
        if (isTimetableSuspended) {
            com.example.data.FreeVenuesResult(
                university = university,
                dayOfWeek = selectedDay,
                slotStartHHmm = effectiveWindow.first,
                slotEndHHmm = effectiveWindow.second,
                isLiveNow = isLiveNowMode,
                nowHHmm = nowHHmm,
                isCloudBacked = false,
                totalKnownRooms = 0,
                freeVenues = emptyList(),
                occupiedVenues = emptyList(),
                hasTestScheduleApplied = false
            )
        } else {
            FreeVenuesFinder.findFreeVenues(
                context = context,
                programs = programs,
                localTimetables = localTimetables,
                cloudIfmTimetables = cloudIfmTimetables,
                university = university,
                dayOfWeek = selectedDay,
                slotStartHHmm = effectiveWindow.first,
                slotEndHHmm = effectiveWindow.second,
                isLiveNow = isLiveNowMode,
                nowMinutesOverride = nowMinutes
            )
        }
    }

    val filteredFree = remember(result.freeVenues, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase(Locale.US)
        result.freeVenues.filter { v ->
            val catOk = selectedCategory == VenueCategory.ALL || v.category == selectedCategory
            val qOk = q.isEmpty() ||
                v.roomName.lowercase(Locale.US).contains(q) ||
                v.nextSessionSummary.orEmpty().lowercase(Locale.US).contains(q)
            catOk && qOk
        }
    }

    val filteredOccupied = remember(result.occupiedVenues, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase(Locale.US)
        result.occupiedVenues.filter { v ->
            val catOk = selectedCategory == VenueCategory.ALL || v.category == selectedCategory
            val qOk = q.isEmpty() ||
                v.roomName.lowercase(Locale.US).contains(q) ||
                v.courseLabel.lowercase(Locale.US).contains(q) ||
                v.stream.lowercase(Locale.US).contains(q)
            catOk && qOk
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            border = BorderStroke(1.dp, palette.cardStrokeBrush),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 640.dp)
                .fillMaxHeight(0.88f)
                .testTag("free_venues_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = palette.primary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.MeetingRoom,
                                contentDescription = strings.freeVenuesDialogTitle,
                                tint = palette.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.freeVenuesDialogTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = if (result.isCloudBacked) Color(0xFF00B894).copy(alpha = 0.15f)
                                else palette.textSecondary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (result.isCloudBacked) strings.freeVenuesLiveSynced else strings.freeVenuesOfflineFallback,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (result.isCloudBacked) Color(0xFF00B894) else palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (result.hasTestScheduleApplied) {
                                Surface(
                                    color = Color(0xFFE17055).copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = strings.freeVenuesTestWeekActive,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFE17055),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.primary
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { onRefreshLive(true) },
                        enabled = !isSyncing,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_free_venues_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = strings.settingsSyncNow,
                            tint = palette.primary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_free_venues_dialog")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = strings.close, tint = palette.textPrimary)
                    }
                }

                Text(
                    text = strings.freeVenuesDialogBody,
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Day Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(days, key = { it.first }) { (dayNum, label) ->
                        FilterChip(
                            selected = selectedDay == dayNum,
                            onClick = { selectedDay = dayNum },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                // Time Options ("Now (HH:mm)" live exact mode + 2h planning slots)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(timeOptions) { (label, window) ->
                        FilterChip(
                            selected = selectedSlot == window,
                            onClick = { selectedSlot = window },
                            label = { Text(label, fontSize = 11.sp, maxLines = 1) }
                        )
                    }
                }

                // IFM Category Chips (All / Rooms / Halls / Theatres / Labs)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories, key = { it.first.name }) { (cat, label) ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(label, fontSize = 11.sp, maxLines = 1) }
                        )
                    }
                }

                // Search Room Field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    placeholder = { Text(strings.freeVenuesSearchHint, fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_free_venues_search")
                )

                // Count Header + Occupied Toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.freeVenuesFreeCount(filteredFree.size),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color(0xFF00B894)
                    )
                    if (filteredOccupied.isNotEmpty()) {
                        TextButton(
                            onClick = { showOccupied = !showOccupied },
                            modifier = Modifier.testTag("toggle_occupied_venues")
                        ) {
                            Text(
                                text = if (showOccupied) strings.freeVenuesHideOccupied else strings.freeVenuesShowOccupied(filteredOccupied.size),
                                fontSize = 12.sp,
                                color = palette.primary
                            )
                        }
                    }
                }

                if (isTimetableSuspended) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("free_venues_suspended_notice")
                    ) {
                        Surface(
                            color = Color(0xFFE17055).copy(alpha = 0.12f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(22.dp)
                            ) {
                                Text(text = "⏸️", fontSize = 32.sp)
                                Text(
                                    text = strings.timetableSuspendedTitle,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = suspensionMessage.ifBlank { strings.timetableSuspendedVenueNotice },
                                    fontSize = 12.sp,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                } else if (result.totalKnownRooms == 0) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Text(
                            text = strings.freeVenuesNoData,
                            fontSize = 13.sp,
                            color = palette.textSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredFree, key = { "free_${it.roomName}" }) { venue ->
                            val dotColor = if (venue.isTightWindow) Color(0xFFF39C12) else Color(0xFF00B894)
                            val catLabel = when (venue.category) {
                                VenueCategory.ROOM -> strings.freeVenuesCatRooms
                                VenueCategory.HALL -> strings.freeVenuesCatHalls
                                VenueCategory.THEATRE -> strings.freeVenuesCatTheatres
                                VenueCategory.LAB -> strings.freeVenuesCatLabs
                                VenueCategory.ALL -> ""
                            }
                            val durationText = venue.freeForMinutes?.let { mins ->
                                val dur = FreeVenuesFinder.formatDuration(mins, isSw)
                                if (venue.isTightWindow) {
                                    strings.freeVenuesTightWindow(dur)
                                } else {
                                    strings.freeVenuesFreeForDuration(dur, venue.freeUntil)
                                }
                            } ?: (venue.freeUntil?.let { strings.freeVenuesFreeUntil(it) } ?: strings.freeVenuesFreeAllDay)

                            Surface(
                                color = palette.cardBackground,
                                shape = RoundedCornerShape(AppRadii.md),
                                border = BorderStroke(1.dp, palette.cardStrokeBrush),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(dotColor, shape = RoundedCornerShape(50))
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = venue.roomName,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = palette.textPrimary
                                            )
                                            if (catLabel.isNotBlank()) {
                                                Surface(
                                                    color = palette.primary.copy(alpha = 0.12f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = catLabel,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = palette.primary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        val nextHint = venue.nextSessionSummary?.let { " • $it" }.orEmpty()
                                        Text(
                                            text = durationText + nextHint,
                                            fontSize = 11.sp,
                                            color = if (venue.isTightWindow) Color(0xFFE67E22) else palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (showOccupied && filteredOccupied.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = strings.freeVenuesOccupiedCount(filteredOccupied.size),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color(0xFFE17055)
                                )
                            }
                            items(filteredOccupied, key = { "occ_${it.roomName}_${it.stream}" }) { venue ->
                                Surface(
                                    color = palette.cardBackground.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .background(Color(0xFFE17055), shape = RoundedCornerShape(50))
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = venue.roomName,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = "${strings.freeVenuesBusyUntil(venue.busyUntil)} • ${venue.courseLabel} (${venue.stream})",
                                                fontSize = 11.sp,
                                                color = palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
