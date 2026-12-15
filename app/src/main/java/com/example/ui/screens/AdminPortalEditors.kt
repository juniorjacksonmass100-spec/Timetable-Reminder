package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSyncClient
import com.example.cloud.CloudTimetableRow
import com.example.data.CatalogTimetableEntry
import androidx.compose.foundation.BorderStroke
import com.example.data.model.ProgramEntity
import com.example.ui.components.premiumOutlinedFieldColors
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.launch

private enum class BulkEditMode(val label: String) {
    MODULE("Module Name / Code"),
    ROOM("Room / Venue"),
    LECTURER("Lecturer")
}

private fun dayShortLabel(day: Int): String = when (day) {
    1 -> "Mon"
    2 -> "Tue"
    3 -> "Wed"
    4 -> "Thu"
    5 -> "Fri"
    6 -> "Sat"
    7 -> "Sun"
    else -> "Day $day"
}

@Composable
fun AdminBulkEditTab(
    programs: List<ProgramEntity>,
    adminToken: String,
    isBusy: Boolean,
    onBusyChange: (Boolean) -> Unit,
    onStatusMessage: (String) -> Unit,
    onSyncTriggered: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val scope = rememberCoroutineScope()

    var scopeUni by remember { mutableStateOf("ALL") }
    var scopeCourse by remember { mutableStateOf("ALL") }
    var scopeYear by remember { mutableStateOf<Int?>(null) }
    var scopeStream by remember { mutableStateOf("ALL") }

    val universities = remember(programs) {
        listOf("ALL") + programs.map { it.university }.distinct().sorted()
    }
    val courses = remember(programs, scopeUni) {
        listOf("ALL") + programs
            .filter { scopeUni == "ALL" || it.university == scopeUni }
            .map { it.course }
            .distinct()
            .sorted()
    }
    val years = remember(programs, scopeUni, scopeCourse) {
        programs
            .filter {
                (scopeUni == "ALL" || it.university == scopeUni) &&
                    (scopeCourse == "ALL" || it.course == scopeCourse)
            }
            .map { it.yearLevel }
            .distinct()
            .sorted()
    }
    val streams = remember(programs, scopeUni, scopeCourse, scopeYear) {
        listOf("ALL") + programs
            .filter {
                (scopeUni == "ALL" || it.university == scopeUni) &&
                    (scopeCourse == "ALL" || it.course == scopeCourse) &&
                    (scopeYear == null || it.yearLevel == scopeYear)
            }
            .map { it.stream }
            .distinct()
            .sorted()
    }

    val targetStreams = remember(programs, scopeUni, scopeCourse, scopeYear, scopeStream) {
        programs.filter {
            (scopeUni == "ALL" || it.university == scopeUni) &&
                (scopeCourse == "ALL" || it.course == scopeCourse) &&
                (scopeYear == null || it.yearLevel == scopeYear) &&
                (scopeStream == "ALL" || it.stream == scopeStream)
        }.map { it.stream }.distinct()
    }

    var loadedRows by remember { mutableStateOf<List<CloudTimetableRow>>(emptyList()) }
    var editMode by remember { mutableStateOf(BulkEditMode.ROOM) }
    var matchQuery by remember { mutableStateOf("") }

    var newCourseCode by remember { mutableStateOf("") }
    var newCourseName by remember { mutableStateOf("") }
    var newRoom by remember { mutableStateOf("") }
    var newLecturer by remember { mutableStateOf("") }

    fun refreshScopeRows() {
        if (adminToken.isBlank() || targetStreams.isEmpty()) {
            loadedRows = emptyList()
            return
        }
        scope.launch {
            onBusyChange(true)
            loadedRows = CloudSyncClient.adminFetchTimetableRowsByStreams(targetStreams, adminToken)
            onBusyChange(false)
        }
    }

    LaunchedEffect(adminToken, targetStreams) {
        refreshScopeRows()
    }

    val discoveredSuggestions = remember(loadedRows, editMode) {
        when (editMode) {
            BulkEditMode.MODULE -> loadedRows
                .map {
                    val display = if (it.courseCode.isNotBlank()) "${it.courseCode} — ${it.courseName}" else it.courseName
                    display to it.courseCode.ifBlank { it.courseName }
                }
                .distinctBy { it.second }
                .take(18)
            BulkEditMode.ROOM -> loadedRows
                .map { it.room.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .sorted()
                .map { it to it }
                .take(18)
            BulkEditMode.LECTURER -> loadedRows
                .map { it.lecturer.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .sorted()
                .map { it to it }
                .take(18)
        }
    }

    val matchedRows = remember(loadedRows, matchQuery, editMode) {
        val q = matchQuery.trim().lowercase()
        if (q.isEmpty()) {
            loadedRows
        } else {
            loadedRows.filter { row ->
                when (editMode) {
                    BulkEditMode.MODULE -> row.courseCode.lowercase().contains(q) ||
                        row.courseName.lowercase().contains(q)
                    BulkEditMode.ROOM -> row.room.lowercase().contains(q) ||
                        row.courseCode.lowercase().contains(q) ||
                        row.courseName.lowercase().contains(q)
                    BulkEditMode.LECTURER -> row.lecturer.lowercase().contains(q) ||
                        row.courseCode.lowercase().contains(q) ||
                        row.courseName.lowercase().contains(q)
                }
            }
        }
    }

    val affectedStreams = remember(matchedRows) {
        matchedRows.map { it.stream }.distinct()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                shape = RoundedCornerShape(AppRadii.md),
                border = BorderStroke(1.dp, palette.cardStrokeBrush),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Smart Scope Selector",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = palette.textPrimary
                        )
                    }
                    Text(
                        text = "Filter by University, Course, Year, or Stream, then rename modules, rooms/venues, or lecturers in one live sync.",
                        fontSize = 11.sp,
                        color = palette.textSecondary
                    )

                    Text("University:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(universities) { u ->
                            FilterChip(
                                selected = scopeUni == u,
                                onClick = {
                                    scopeUni = u
                                    scopeCourse = "ALL"
                                    scopeYear = null
                                    scopeStream = "ALL"
                                },
                                label = { Text(u, fontSize = 11.sp) }
                            )
                        }
                    }

                    Text("Course:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(courses) { c ->
                            FilterChip(
                                selected = scopeCourse == c,
                                onClick = {
                                    scopeCourse = c
                                    scopeYear = null
                                    scopeStream = "ALL"
                                },
                                label = { Text(c, fontSize = 11.sp) }
                            )
                        }
                    }

                    Text("Year of Study:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = scopeYear == null,
                                onClick = {
                                    scopeYear = null
                                    scopeStream = "ALL"
                                },
                                label = { Text("ALL", fontSize = 11.sp) }
                            )
                        }
                        items(years) { yr ->
                            FilterChip(
                                selected = scopeYear == yr,
                                onClick = {
                                    scopeYear = yr
                                    scopeStream = "ALL"
                                },
                                label = { Text("Year $yr", fontSize = 11.sp) }
                            )
                        }
                    }

                    Text("Stream:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(streams) { st ->
                            FilterChip(
                                selected = scopeStream == st,
                                onClick = { scopeStream = st },
                                label = { Text(st, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                shape = RoundedCornerShape(AppRadii.md),
                border = BorderStroke(1.dp, palette.cardStrokeBrush),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "What to Rename / Update",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = palette.textPrimary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BulkEditMode.entries) { mode ->
                            FilterChip(
                                selected = editMode == mode,
                                onClick = {
                                    editMode = mode
                                    matchQuery = ""
                                },
                                label = { Text(mode.label, fontSize = 11.sp) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = matchQuery,
                        onValueChange = { matchQuery = it },
                        label = {
                            Text(
                                when (editMode) {
                                    BulkEditMode.MODULE -> "Find Module Name or Code"
                                    BulkEditMode.ROOM -> "Find Room / Venue or Module"
                                    BulkEditMode.LECTURER -> "Find Lecturer or Module"
                                }
                            )
                        },
                        placeholder = { Text("Leave blank for all ${loadedRows.size} rows, or tap a chip below") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (discoveredSuggestions.isNotEmpty()) {
                        Text(
                            text = "Quick Select Existing:",
                            fontSize = 11.sp,
                            color = palette.textSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(discoveredSuggestions) { (display, queryToken) ->
                                AssistChip(
                                    onClick = { matchQuery = queryToken },
                                    label = {
                                        Text(
                                            text = display,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.25f))

                    when (editMode) {
                        BulkEditMode.MODULE -> {
                            OutlinedTextField(
                                value = newCourseCode,
                                onValueChange = { newCourseCode = it },
                                label = { Text("New Module Code (optional)") },
                                placeholder = { Text("e.g. CEU 07301") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newCourseName,
                                onValueChange = { newCourseName = it },
                                label = { Text("New Module Name (optional)") },
                                placeholder = { Text("e.g. Engineering Material Science") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        BulkEditMode.ROOM -> {
                            OutlinedTextField(
                                value = newRoom,
                                onValueChange = { newRoom = it },
                                label = { Text("New Room / Venue") },
                                placeholder = { Text("e.g. Civil Block Rm 204 / Workshop B") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        BulkEditMode.LECTURER -> {
                            OutlinedTextField(
                                value = newLecturer,
                                onValueChange = { newLecturer = it },
                                label = { Text("New Lecturer Name") },
                                placeholder = { Text("e.g. Eng. Mwamba") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Surface(
                        color = palette.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val streamPreview = affectedStreams.take(4).joinToString(", ") +
                            if (affectedStreams.size > 4) " +${affectedStreams.size - 4} more" else ""
                        Text(
                            text = "Matched ${matchedRows.size} session(s) across ${affectedStreams.size} stream(s)" +
                                if (streamPreview.isNotBlank()) " ($streamPreview)" else "",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                onBusyChange(true)
                                val summaryText = when (editMode) {
                                    BulkEditMode.MODULE -> "Module updated: ${newCourseName.ifBlank { newCourseCode }}"
                                    BulkEditMode.ROOM -> "Room/Venue updated to ${newRoom.trim()}"
                                    BulkEditMode.LECTURER -> "Lecturer updated to ${newLecturer.trim()}"
                                }
                                val res = CloudSyncClient.adminBulkUpdateTimetableRows(
                                    accessToken = adminToken,
                                    rowIds = matchedRows.map { it.id },
                                    affectedStreams = affectedStreams,
                                    newCourseCode = if (editMode == BulkEditMode.MODULE) newCourseCode.takeIf { it.isNotBlank() } else null,
                                    newCourseName = if (editMode == BulkEditMode.MODULE) newCourseName.takeIf { it.isNotBlank() } else null,
                                    newRoom = if (editMode == BulkEditMode.ROOM) newRoom.takeIf { it.isNotBlank() } else null,
                                    newLecturer = if (editMode == BulkEditMode.LECTURER) newLecturer.takeIf { it.isNotBlank() } else null,
                                    summary = summaryText
                                )
                                res.onSuccess { count ->
                                    onStatusMessage("Updated $count session(s) live across ${affectedStreams.size} stream(s)! Online users sync instantly and keep changes offline.")
                                    refreshScopeRows()
                                    onSyncTriggered()
                                }.onFailure { err ->
                                    onStatusMessage(err.message ?: "Bulk update failed.")
                                }
                                onBusyChange(false)
                            }
                        },
                        enabled = !isBusy && matchedRows.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apply & Sync Live to All Users", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (matchedRows.isNotEmpty()) {
            item {
                Text(
                    text = "Preview (${matchedRows.take(12).size} of ${matchedRows.size} matched)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }
            items(matchedRows.take(12), key = { it.id }) { row ->
                Surface(
                    color = palette.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "${row.stream} (${row.groupName}) • ${dayShortLabel(row.dayOfWeek)} ${row.startTime}-${row.endTime}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.primary
                        )
                        Text(
                            text = if (row.courseCode.isNotBlank()) "${row.courseName} (${row.courseCode})" else row.courseName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Venue: ${row.room} • Lecturer: ${row.lecturer}",
                            fontSize = 11.sp,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EditTimetableRowDialog(
    row: CloudTimetableRow,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (CatalogTimetableEntry) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    var courseCode by remember(row) { mutableStateOf(row.courseCode) }
    var courseName by remember(row) { mutableStateOf(row.courseName) }
    var room by remember(row) { mutableStateOf(row.room) }
    var lecturer by remember(row) { mutableStateOf(row.lecturer) }
    var groupName by remember(row) { mutableStateOf(row.groupName) }
    var dayOfWeek by remember(row) { mutableIntStateOf(row.dayOfWeek.coerceIn(1, 7)) }
    var startTime by remember(row) { mutableStateOf(row.startTime) }
    var endTime by remember(row) { mutableStateOf(row.endTime) }
    var type by remember(row) { mutableStateOf(row.type) }

    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = RoundedCornerShape(AppRadii.xl),
        title = {
            Text(
                text = "Edit Session (${row.stream})",
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = courseCode,
                    onValueChange = { courseCode = it },
                    label = { Text("Module Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = courseName,
                    onValueChange = { courseName = it },
                    label = { Text("Module / Course Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room / Venue") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lecturer,
                    onValueChange = { lecturer = it },
                    label = { Text("Lecturer") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Day of Week:", fontSize = 11.sp, color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items((1..7).toList()) { d ->
                        FilterChip(
                            selected = dayOfWeek == d,
                            onClick = { dayOfWeek = d },
                            label = { Text(dayShortLabel(d), fontSize = 11.sp) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("Start") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("End") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text("Group") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = type,
                        onValueChange = { type = it },
                        label = { Text("Type") },
                        singleLine = true,
                        modifier = Modifier.weight(1.5f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        CatalogTimetableEntry(
                            stream = row.stream,
                            groupName = groupName.trim().ifBlank { "ALL" },
                            dayOfWeek = dayOfWeek,
                            startTime = startTime.trim(),
                            endTime = endTime.trim(),
                            type = type.trim().ifBlank { "Lecture" },
                            courseCode = courseCode.trim(),
                            courseName = courseName.trim(),
                            room = room.trim().ifBlank { "TBA" },
                            lecturer = lecturer.trim().ifBlank { "TBA" },
                            colorHex = row.colorHex
                        )
                    )
                },
                enabled = !isBusy && courseName.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
            ) {
                Text("Save & Sync Live", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}
