package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LibraryDocumentEntity
import com.example.data.model.NoteChecklistCodec
import com.example.data.model.NoteChecklistItem
import com.example.data.model.StudyNoteEntity
import com.example.i18n.LocalAppStrings
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.ScreenBackHeader
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette

private fun noteAccentColor(tag: String, fallback: Color): Color = when (tag.uppercase()) {
    StudyNoteEntity.COLOR_LAVENDER -> Color(0xFF7B61FF)
    StudyNoteEntity.COLOR_SAGE -> Color(0xFF2E9E76)
    StudyNoteEntity.COLOR_AMBER -> Color(0xFFD98A1C)
    StudyNoteEntity.COLOR_ROSE -> Color(0xFFD84B72)
    StudyNoteEntity.COLOR_SKY -> Color(0xFF2E82D6)
    else -> fallback
}

private fun noteCardSurfaceColor(tag: String, isDark: Boolean, fallback: Color): Color = when (tag.uppercase()) {
    StudyNoteEntity.COLOR_LAVENDER -> if (isDark) Color(0xFF26213B) else Color(0xFFF3F0FF)
    StudyNoteEntity.COLOR_SAGE -> if (isDark) Color(0xFF1B2D28) else Color(0xFFECF8F2)
    StudyNoteEntity.COLOR_AMBER -> if (isDark) Color(0xFF332818) else Color(0xFFFFF6E6)
    StudyNoteEntity.COLOR_ROSE -> if (isDark) Color(0xFF352029) else Color(0xFFFFF0F4)
    StudyNoteEntity.COLOR_SKY -> if (isDark) Color(0xFF1B2A3A) else Color(0xFFEDF5FF)
    else -> fallback
}

@Composable
fun NotesScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val bottomNavPadding = LocalBottomNavPadding.current

    val notes by viewModel.allStudyNotes.collectAsStateWithLifecycle()
    val libraryDocs by viewModel.allLibraryDocuments.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingNotes.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCourseFilter by remember { mutableStateOf("ALL") }
    var editingNote by remember { mutableStateOf<StudyNoteEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var notePendingDelete by remember { mutableStateOf<StudyNoteEntity?>(null) }
    var syncBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.syncStudyNotes()
    }

    val courseCodes = remember(notes) {
        notes.map { it.courseCode.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }

    val filteredNotes = remember(notes, searchQuery, selectedCourseFilter) {
        val q = searchQuery.trim().lowercase()
        notes.filter { note ->
            val courseOk = selectedCourseFilter == "ALL" ||
                note.courseCode.equals(selectedCourseFilter, ignoreCase = true)
            val qOk = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.body.lowercase().contains(q) ||
                note.courseCode.lowercase().contains(q) ||
                note.checklistJson.lowercase().contains(q)
            courseOk && qOk
        }
    }

    val pinnedNotes = remember(filteredNotes) { filteredNotes.filter { it.isPinned } }
    val regularNotes = remember(filteredNotes) { filteredNotes.filter { !it.isPinned } }
    val libraryById = remember(libraryDocs) { libraryDocs.associateBy { it.id } }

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
                        title = strings.notesTitle,
                        subtitle = strings.notesSubtitle,
                        onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) }
                    )
                }
                IconButton(
                    onClick = {
                        viewModel.syncStudyNotes { ok ->
                            syncBanner = if (ok) strings.notesSyncDone else strings.notesPendingSyncBadge
                        }
                    },
                    enabled = !isSyncing,
                    modifier = Modifier.testTag("notes_sync_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = strings.notesSyncLabel,
                            tint = palette.primary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.notesSearchHint, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.close)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(AppRadii.md),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .testTag("notes_search_input")
            )

            if (courseCodes.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedCourseFilter == "ALL",
                            onClick = { selectedCourseFilter = "ALL" },
                            label = { Text(strings.libraryCatAll, fontSize = 12.sp) }
                        )
                    }
                    items(courseCodes, key = { it }) { code ->
                        FilterChip(
                            selected = selectedCourseFilter == code,
                            onClick = { selectedCourseFilter = code },
                            label = { Text(code, fontSize = 12.sp) }
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(10.dp))
            }

            if (syncBanner != null) {
                Surface(
                    color = palette.primary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(syncBanner.orEmpty(), fontSize = 12.sp, color = palette.textPrimary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { syncBanner = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.close, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 112.dp + bottomNavPadding)
            ) {
                if (filteredNotes.isEmpty()) {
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
                                Icon(
                                    imageVector = Icons.Rounded.EditNote,
                                    contentDescription = null,
                                    tint = palette.primary.copy(alpha = 0.7f),
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(strings.notesEmptyTitle, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                Text(strings.notesEmptyBody, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                        }
                    }
                } else {
                    if (pinnedNotes.isNotEmpty()) {
                        item {
                            Text(
                                text = strings.notesPinnedSection,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(pinnedNotes, key = { it.id }) { note ->
                            NoteCard(
                                note = note,
                                linkedDocTitle = libraryById[note.linkedDocId]?.title,
                                onClick = {
                                    editingNote = note
                                    showEditor = true
                                },
                                onTogglePin = { viewModel.toggleStudyNotePinned(note.id, !note.isPinned) },
                                onDelete = { notePendingDelete = note }
                            )
                        }
                    }
                    if (regularNotes.isNotEmpty()) {
                        if (pinnedNotes.isNotEmpty()) {
                            item {
                                Text(
                                    text = strings.notesOthersSection,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }
                        items(regularNotes, key = { it.id }) { note ->
                            NoteCard(
                                note = note,
                                linkedDocTitle = libraryById[note.linkedDocId]?.title,
                                onClick = {
                                    editingNote = note
                                    showEditor = true
                                },
                                onTogglePin = { viewModel.toggleStudyNotePinned(note.id, !note.isPinned) },
                                onDelete = { notePendingDelete = note }
                            )
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                editingNote = null
                showEditor = true
            },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(strings.notesNewNote) },
            containerColor = palette.primary,
            contentColor = Color.White,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 16.dp + bottomNavPadding)
                .testTag("notes_add_fab")
        )
    }

    if (showEditor) {
        NoteEditorDialog(
            initial = editingNote,
            libraryDocs = libraryDocs,
            onSave = { saved ->
                viewModel.saveStudyNote(saved)
                showEditor = false
                editingNote = null
            },
            onDismiss = {
                showEditor = false
                editingNote = null
            }
        )
    }

    val toDelete = notePendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { notePendingDelete = null },
            containerColor = palette.surface,
            title = { Text(strings.notesDeleteTitle, color = palette.textPrimary) },
            text = { Text(strings.notesDeleteBody, color = palette.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteStudyNote(toDelete.id)
                        notePendingDelete = null
                    },
                    modifier = Modifier.testTag("notes_delete_confirm_button")
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { notePendingDelete = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun NoteCard(
    note: StudyNoteEntity,
    linkedDocTitle: String?,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val accent = noteAccentColor(note.colorTag, palette.primary)
    val cardBg = noteCardSurfaceColor(note.colorTag, palette.isDark, palette.cardBackground)
    val checklist = remember(note.checklistJson) { NoteChecklistCodec.decode(note.checklistJson) }
    val doneCount = checklist.count { it.checked }

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(
            width = if (note.colorTag != StudyNoteEntity.COLOR_DEFAULT) 1.25.dp else 1.dp,
            color = if (note.colorTag != StudyNoteEntity.COLOR_DEFAULT) accent.copy(alpha = 0.42f) else palette.cardBorder
        ),
        shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 18.dp, bottomEnd = 18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("note_card_${note.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        color = accent.copy(alpha = if (note.colorTag != StudyNoteEntity.COLOR_DEFAULT) 0.9f else 0.55f),
                        size = Size(5.dp.toPx(), size.height)
                    )
                }
                .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = note.title.ifBlank { strings.notesNewNote },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = if (note.isPinned) Icons.Rounded.PushPin else Icons.Rounded.OutlinedFlag,
                        contentDescription = if (note.isPinned) strings.notesUnpin else strings.notesPin,
                        tint = if (note.isPinned) accent else palette.textSecondary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = strings.delete,
                        tint = palette.textSecondary
                    )
                }
            }
            if (note.body.isNotBlank()) {
                Text(
                    text = note.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
            }
            if (checklist.isNotEmpty()) {
                checklist.take(3).forEach { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(vertical = 1.dp)
                    ) {
                        Icon(
                            imageVector = if (item.checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                            contentDescription = null,
                            tint = if (item.checked) AppStatusColors.Success else palette.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = item.text,
                            fontSize = 12.sp,
                            color = palette.textPrimary,
                            textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (checklist.size > 3) {
                    Text(
                        text = "$doneCount/${checklist.size} checked",
                        fontSize = 11.sp,
                        color = palette.textSecondary
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (checklist.isNotEmpty()) {
                    Surface(
                        color = (if (doneCount == checklist.size) AppStatusColors.Success else accent).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(AppRadii.xs)
                    ) {
                        Text(
                            text = "$doneCount/${checklist.size} done",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (doneCount == checklist.size) AppStatusColors.Success else accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (note.courseCode.isNotBlank()) {
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(AppRadii.xs)
                    ) {
                        Text(
                            text = note.courseCode,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (!linkedDocTitle.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(13.dp), tint = palette.textSecondary)
                        Text(linkedDocTitle, fontSize = 11.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (note.pendingSync) {
                    Text(
                        text = strings.notesPendingSyncBadge,
                        fontSize = 10.sp,
                        color = AppStatusColors.Warning,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteEditorDialog(
    initial: StudyNoteEntity?,
    libraryDocs: List<LibraryDocumentEntity>,
    onSave: (StudyNoteEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current

    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var body by remember(initial?.id) { mutableStateOf(initial?.body.orEmpty()) }
    var courseCode by remember(initial?.id) { mutableStateOf(initial?.courseCode.orEmpty()) }
    var colorTag by remember(initial?.id) { mutableStateOf(initial?.colorTag ?: StudyNoteEntity.COLOR_DEFAULT) }
    var linkedDocId by remember(initial?.id) { mutableStateOf(initial?.linkedDocId.orEmpty()) }
    var isPinned by remember(initial?.id) { mutableStateOf(initial?.isPinned ?: false) }
    var checklist by remember(initial?.id) {
        mutableStateOf(NoteChecklistCodec.decode(initial?.checklistJson.orEmpty()))
    }
    var newChecklistText by remember { mutableStateOf("") }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initial == null) strings.notesNewNote else strings.notesEditNote,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { isPinned = !isPinned }) {
                        Icon(
                            imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Rounded.OutlinedFlag,
                            contentDescription = if (isPinned) strings.notesUnpin else strings.notesPin,
                            tint = if (isPinned) palette.primary else palette.textSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close)
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.notesTitleHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("note_editor_title_input")
                )

                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(strings.notesBodyHint) },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth().testTag("note_editor_body_input")
                )

                OutlinedTextField(
                    value = courseCode,
                    onValueChange = { courseCode = it.uppercase().take(16) },
                    label = { Text(strings.notesCourseCodeLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("note_editor_course_input")
                )

                // Checklist builder
                Text(strings.notesChecklistLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                checklist.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.checked,
                            onCheckedChange = { checked ->
                                checklist = checklist.toMutableList().also {
                                    it[idx] = item.copy(checked = checked)
                                }
                            }
                        )
                        Text(
                            text = item.text,
                            modifier = Modifier.weight(1f),
                            color = palette.textPrimary,
                            textDecoration = if (item.checked) TextDecoration.LineThrough else null
                        )
                        IconButton(onClick = { checklist = checklist.toMutableList().also { it.removeAt(idx) } }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newChecklistText,
                        onValueChange = { newChecklistText = it },
                        placeholder = { Text(strings.notesAddChecklistItem, fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("note_editor_checklist_input")
                    )
                    IconButton(
                        onClick = {
                            val trimmed = newChecklistText.trim()
                            if (trimmed.isNotEmpty()) {
                                checklist = checklist + NoteChecklistItem(text = trimmed)
                                newChecklistText = ""
                            }
                        },
                        modifier = Modifier.testTag("note_editor_add_checklist_button")
                    ) {
                        Icon(Icons.Rounded.AddCircle, contentDescription = strings.notesAddChecklistItem, tint = palette.primary)
                    }
                }

                // Color tag picker
                Text(strings.notesColorLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudyNoteEntity.ALL_COLOR_TAGS.forEach { tag ->
                        val c = noteAccentColor(tag, palette.primary)
                        val selected = colorTag == tag
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) palette.textPrimary else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorTag = tag }
                                .testTag("note_color_${tag.lowercase()}")
                        )
                    }
                }

                // Optional Library PDF link
                if (libraryDocs.isNotEmpty()) {
                    Text(strings.notesLinkedDocLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = linkedDocId.isBlank(),
                                onClick = { linkedDocId = "" },
                                label = { Text(strings.notesNoLinkedDoc, fontSize = 11.sp) }
                            )
                        }
                        items(libraryDocs.take(12), key = { it.id }) { doc ->
                            FilterChip(
                                selected = linkedDocId == doc.id,
                                onClick = { linkedDocId = doc.id },
                                label = { Text(doc.title, maxLines = 1, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = title.isNotBlank() || body.isNotBlank() || checklist.isNotEmpty(),
                        onClick = {
                            val base = initial ?: StudyNoteEntity()
                            onSave(
                                base.copy(
                                    title = title.trim(),
                                    body = body.trim(),
                                    checklistJson = NoteChecklistCodec.encode(checklist),
                                    colorTag = colorTag,
                                    courseCode = courseCode.trim().uppercase(),
                                    linkedDocId = linkedDocId,
                                    isPinned = isPinned,
                                    pendingSync = true,
                                    updatedAtMillis = System.currentTimeMillis()
                                )
                            )
                        },
                        modifier = Modifier.testTag("note_editor_save_button")
                    ) {
                        Text(strings.save)
                    }
                }
            }
        }
    }
}
