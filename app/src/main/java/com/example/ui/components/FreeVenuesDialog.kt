package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.FreeVenuesFinder
import com.example.data.IfmVenuesSyncState
import com.example.data.VenueCategory
import com.example.i18n.AppStrings
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun FreeVenuesDialog(
    university: String,
    syncState: IfmVenuesSyncState,
    isTimetableSuspended: Boolean = false,
    suspensionMessage: String = "",
    onRefreshLive: (force: Boolean) -> Unit = {},
    initialDayOfWeek: Int? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isSw = strings.languageCode == "sw"

    val effectivelySuspended = isTimetableSuspended || syncState.allStreamsSuspended

    // Live-ticking clock (every 60s) + instant update on manual refresh
    var clockTickMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            clockTickMillis = System.currentTimeMillis()
        }
    }

    LaunchedEffect(effectivelySuspended) {
        if (!isTimetableSuspended) {
            onRefreshLive(false)
        }
    }

    val nowMinutes = remember(clockTickMillis) { FreeVenuesFinder.currentMinutesOfDay() }
    val nowHHmm = remember(nowMinutes) { FreeVenuesFinder.formatMinutes(nowMinutes) }

    val dayOptions = remember(clockTickMillis / 60_000L) {
        FreeVenuesFinder.upcomingDays(7)
    }

    var selectedDateIso by remember {
        val matched = initialDayOfWeek?.let { wanted ->
            dayOptions.firstOrNull { it.isoDayOfWeek == wanted }
        }
        mutableStateOf((matched ?: dayOptions.first()).dateIso)
    }
    val selectedDayOption = remember(dayOptions, selectedDateIso) {
        dayOptions.firstOrNull { it.dateIso == selectedDateIso } ?: dayOptions.first()
    }

    // null = live "Now" exact-minute mode (only valid for Today)
    var selectedSlot by remember {
        val startToday = selectedDayOption.isToday
        mutableStateOf<Pair<String, String>?>(
            if (startToday) null else FreeVenuesFinder.defaultPlanningSlot(isToday = false, nowMinutes = nowMinutes)
        )
    }

    var selectedCategory by remember { mutableStateOf(VenueCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showOccupied by remember { mutableStateOf(false) }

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

    val isLiveNowMode = selectedSlot == null && selectedDayOption.isToday
    val effectiveWindow = selectedSlot
        ?: FreeVenuesFinder.defaultPlanningSlot(isToday = selectedDayOption.isToday, nowMinutes = nowMinutes)

    val result = remember(
        university, syncState.snapshot, selectedDayOption,
        effectiveWindow, isLiveNowMode, nowMinutes, effectivelySuspended
    ) {
        FreeVenuesFinder.computeFreeVenues(
            university = university,
            snapshot = if (effectivelySuspended) null else syncState.snapshot,
            targetDateIso = selectedDayOption.dateIso,
            dayOfWeek = selectedDayOption.isoDayOfWeek,
            slotStartHHmm = effectiveWindow.first,
            slotEndHHmm = effectiveWindow.second,
            isLiveNow = isLiveNowMode,
            nowMinutesOverride = nowMinutes
        )
    }

    LaunchedEffect(result.hasActiveLabs) {
        if (!result.hasActiveLabs && selectedCategory == VenueCategory.LAB) {
            selectedCategory = VenueCategory.ALL
        }
    }

    val categories = remember(strings, result.hasActiveLabs) {
        buildList {
            add(VenueCategory.ALL to strings.freeVenuesCatAll)
            add(VenueCategory.ROOM to strings.freeVenuesCatRooms)
            add(VenueCategory.HALL to strings.freeVenuesCatHalls)
            add(VenueCategory.THEATRE to strings.freeVenuesCatTheatres)
            if (result.hasActiveLabs) {
                add(VenueCategory.LAB to strings.freeVenuesCatLabs)
            }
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
                v.summaryLabel.lowercase(Locale.US).contains(q)
            catOk && qOk
        }
    }

    val snapshot = syncState.snapshot
    val syncedAgoLabel = remember(snapshot?.syncedAtMillis, clockTickMillis, strings) {
        val ts = snapshot?.syncedAtMillis ?: 0L
        if (ts <= 0L) "" else formatRelativeSyncTime(ts, clockTickMillis, strings)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            border = BorderStroke(1.dp, palette.cardBorder),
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
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = palette.accentText.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.MeetingRoom,
                                contentDescription = strings.freeVenuesDialogTitle,
                                tint = palette.accentText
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
                            val badgeColor = when {
                                snapshot == null -> palette.textSecondary
                                syncState.isFromOfflineCache -> AppStatusColors.Warning
                                else -> AppStatusColors.Success
                            }
                            val badgeText = when {
                                snapshot == null -> if (syncState.isSyncing) strings.freeVenuesSyncing else strings.freeVenuesOfflineFallback
                                syncState.isFromOfflineCache -> strings.freeVenuesOfflineFallback
                                else -> strings.freeVenuesLiveSynced
                            }
                            Surface(
                                color = badgeColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = badgeText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (result.hasDatedSessionsApplied && !result.isScheduleExpired) {
                                Surface(
                                    color = AppStatusColors.WarningCoral.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = strings.freeVenuesExamScheduleActive,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AppStatusColors.WarningCoral,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (syncState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.accentText
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            clockTickMillis = System.currentTimeMillis()
                            onRefreshLive(true)
                        },
                        enabled = !syncState.isSyncing,
                        modifier = Modifier.testTag("refresh_free_venues_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = strings.settingsSyncNow,
                            tint = palette.accentText
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_free_venues_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.close,
                            tint = palette.textPrimary
                        )
                    }
                }

                // Freshness / description line
                val metaLine = when {
                    syncState.syncError != null && snapshot != null -> syncState.syncError
                    snapshot != null && syncedAgoLabel.isNotEmpty() ->
                        strings.freeVenuesSyncedStreams(syncedAgoLabel, snapshot.activeStreamCount)
                    else -> strings.freeVenuesDialogBody
                }
                Text(
                    text = metaLine,
                    fontSize = 11.sp,
                    color = if (syncState.syncError != null && snapshot != null) {
                        AppStatusColors.Warning
                    } else {
                        palette.textSecondary
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Exact-date Day Chips (next 7 calendar days)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(dayOptions, key = { it.dateIso }) { opt ->
                        val chipLabel = if (opt.isToday) {
                            strings.freeVenuesTodayLabel
                        } else {
                            "${shortDayName(opt.isoDayOfWeek, strings)} ${opt.dayOfMonth}"
                        }
                        FilterChip(
                            selected = selectedDateIso == opt.dateIso,
                            onClick = {
                                selectedDateIso = opt.dateIso
                                if (!opt.isToday && selectedSlot == null) {
                                    selectedSlot = FreeVenuesFinder.defaultPlanningSlot(
                                        isToday = false,
                                        nowMinutes = nowMinutes
                                    )
                                }
                            },
                            label = { Text(chipLabel, fontSize = 12.sp, maxLines = 1) }
                        )
                    }
                }

                // Time Options ("Now (HH:mm)" live mode + 2h planning slots)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(timeOptions, key = { it.first }) { (label, window) ->
                        val isSelected = if (window == null) isLiveNowMode else selectedSlot == window
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (window == null) {
                                    selectedDateIso = dayOptions.first().dateIso
                                    selectedSlot = null
                                    clockTickMillis = System.currentTimeMillis()
                                } else {
                                    selectedSlot = window
                                }
                            },
                            label = { Text(label, fontSize = 11.sp, maxLines = 1) }
                        )
                    }
                }

                // Category Chips (Labs shown only when active in synced allowlist)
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
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    placeholder = { Text(strings.freeVenuesSearchHint, fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(AppRadii.md),
                    colors = premiumOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_free_venues_search")
                )

                // Count Header + Occupied Toggle
                if (!effectivelySuspended && result.hasSnapshot && !result.isScheduleExpired) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.freeVenuesFreeCount(filteredFree.size),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = AppStatusColors.Success
                        )
                        if (filteredOccupied.isNotEmpty()) {
                            TextButton(
                                onClick = { showOccupied = !showOccupied },
                                modifier = Modifier.testTag("toggle_occupied_venues")
                            ) {
                                Text(
                                    text = if (showOccupied) {
                                        strings.freeVenuesHideOccupied
                                    } else {
                                        strings.freeVenuesShowOccupied(filteredOccupied.size)
                                    },
                                    fontSize = 12.sp,
                                    color = palette.accentText
                                )
                            }
                        }
                    }
                }

                // Body States
                when {
                    effectivelySuspended -> {
                        VenueStatusNoticeCard(
                            icon = Icons.Rounded.PauseCircleOutline,
                            accent = AppStatusColors.WarningCoral,
                            title = strings.timetableSuspendedTitle,
                            body = suspensionMessage.ifBlank { strings.timetableSuspendedVenueNotice },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("free_venues_suspended_notice")
                        )
                    }
                    !result.hasSnapshot && syncState.isSyncing -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = palette.accentText)
                                Text(
                                    text = strings.freeVenuesSyncing,
                                    fontSize = 13.sp,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                    !result.hasSnapshot -> {
                        VenueStatusNoticeCard(
                            icon = Icons.Rounded.CloudOff,
                            accent = palette.accentText,
                            title = strings.freeVenuesOfflineNeedSyncTitle,
                            body = syncState.syncError ?: strings.freeVenuesOfflineNeedSync,
                            actionLabel = strings.freeVenuesRetry,
                            actionTestTag = "retry_free_venues_button",
                            onAction = {
                                clockTickMillis = System.currentTimeMillis()
                                onRefreshLive(true)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("free_venues_offline_notice")
                        )
                    }
                    result.isScheduleExpired -> {
                        VenueStatusNoticeCard(
                            icon = Icons.Rounded.EventBusy,
                            accent = AppStatusColors.Warning,
                            title = strings.freeVenuesExpiredTitle,
                            body = strings.freeVenuesExpiredBody,
                            actionLabel = strings.settingsSyncNow,
                            actionTestTag = "refresh_expired_free_venues_button",
                            onAction = {
                                clockTickMillis = System.currentTimeMillis()
                                onRefreshLive(true)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("free_venues_expired_notice")
                        )
                    }
                    result.totalKnownRooms == 0 -> {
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
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredFree, key = { "free_${it.roomName}" }) { venue ->
                                val dotColor = if (venue.isTightWindow) {
                                    AppStatusColors.Warning
                                } else {
                                    AppStatusColors.Success
                                }
                                val catLabel = when (venue.category) {
                                    VenueCategory.ROOM -> strings.freeVenuesCatRooms
                                    VenueCategory.HALL -> strings.freeVenuesCatHalls
                                    VenueCategory.THEATRE -> strings.freeVenuesCatTheatres
                                    VenueCategory.LAB -> strings.freeVenuesCatLabs
                                    VenueCategory.ALL -> ""
                                }
                                val statusLine = if (isLiveNowMode) {
                                    val base = venue.freeForMinutes?.let { mins ->
                                        val dur = FreeVenuesFinder.formatDuration(mins, isSw)
                                        if (venue.isTightWindow) {
                                            strings.freeVenuesTightWindow(dur)
                                        } else {
                                            strings.freeVenuesFreeForDuration(dur, venue.freeUntil)
                                        }
                                    } ?: strings.freeVenuesFreeAllDay
                                    val nextHint = venue.nextSessionSummary?.let { " • $it" }.orEmpty()
                                    base + nextHint
                                } else {
                                    val slotBase = strings.freeVenuesSlotFree(
                                        result.slotStartHHmm,
                                        result.slotEndHHmm
                                    )
                                    val tail = if (venue.freeUntil != null) {
                                        val nextPart = strings.freeVenuesNextAt(venue.freeUntil)
                                        val summaryPart = venue.nextSessionSummary?.let { " ($it)" }.orEmpty()
                                        " • $nextPart$summaryPart"
                                    } else {
                                        " • ${strings.freeVenuesFreeAllDay}"
                                    }
                                    slotBase + tail
                                }

                                Surface(
                                    color = palette.cardBackground,
                                    shape = RoundedCornerShape(AppRadii.md),
                                    border = BorderStroke(1.dp, palette.cardBorder),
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
                                                        color = palette.accentText.copy(alpha = 0.12f),
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = catLabel,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = palette.accentText,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = statusLine,
                                                fontSize = 11.sp,
                                                color = if (venue.isTightWindow) {
                                                    AppStatusColors.Warning
                                                } else {
                                                    palette.textSecondary
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            if (showOccupied && filteredOccupied.isNotEmpty()) {
                                item(key = "occupied_header") {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = strings.freeVenuesOccupiedCount(filteredOccupied.size),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = AppStatusColors.WarningCoral
                                    )
                                }
                                items(filteredOccupied, key = { "occ_${it.roomName}" }) { venue ->
                                    Surface(
                                        color = palette.cardBackground.copy(alpha = 0.72f),
                                        shape = RoundedCornerShape(AppRadii.md),
                                        border = BorderStroke(1.dp, palette.cardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .background(AppStatusColors.WarningCoral, shape = RoundedCornerShape(50))
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = venue.roomName,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp,
                                                    color = palette.textPrimary
                                                )
                                                val detail = if (venue.summaryLabel.isNotBlank()) {
                                                    "${strings.freeVenuesBusyUntil(venue.busyUntil)} • ${venue.summaryLabel}"
                                                } else {
                                                    strings.freeVenuesBusyUntil(venue.busyUntil)
                                                }
                                                Text(
                                                    text = detail,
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

                            item(key = "honesty_footer") {
                                Text(
                                    text = strings.freeVenuesFooterNote,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    color = palette.textSecondary.copy(alpha = 0.8f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp, bottom = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VenueStatusNoticeCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionTestTag: String? = null,
    onAction: (() -> Unit)? = null
) {
    val palette = LocalTimeThemePalette.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        Surface(
            color = palette.cardBackground,
            shape = RoundedCornerShape(AppRadii.lg),
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(22.dp)
            ) {
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(AppRadii.full),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = body,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
                if (actionLabel != null && onAction != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Button(
                        onClick = onAction,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                        shape = RoundedCornerShape(AppRadii.sm),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .then(if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier)
                    ) {
                        Text(
                            text = actionLabel,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

private fun shortDayName(isoDay: Int, strings: AppStrings): String = when (isoDay) {
    1 -> strings.monShort
    2 -> strings.tueShort
    3 -> strings.wedShort
    4 -> strings.thuShort
    5 -> strings.friShort
    6 -> strings.satShort
    else -> strings.sunShort
}

private fun formatRelativeSyncTime(
    syncedAtMillis: Long,
    nowMillis: Long,
    strings: AppStrings
): String {
    val diffMins = ((nowMillis - syncedAtMillis) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMins < 1L -> strings.freeVenuesJustNow
        diffMins < 60L -> strings.freeVenuesMinutesAgo(diffMins)
        diffMins < 24L * 60L -> strings.freeVenuesHoursAgo(diffMins / 60L)
        else -> strings.freeVenuesDaysAgo(diffMins / (24L * 60L))
    }
}
