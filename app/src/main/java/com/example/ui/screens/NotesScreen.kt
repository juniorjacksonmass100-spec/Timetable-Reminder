package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.NoteChecklistCodec
import com.example.data.model.StudyNoteEntity
import com.example.domain.MarkdownLiteHelper
import com.example.i18n.LocalAppStrings
import com.example.media.LocalMediaStore
import com.example.media.ReminderMediaManager
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.ScreenBackHeader
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun NotesScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val bottomNavPadding = LocalBottomNavPadding.current

    val notes by viewModel.allStudyNotes.collectAsStateWithLifecycle()
    val diaryEntries by viewModel.allDiaryEntries.collectAsStateWithLifecycle()
    val timetables by viewModel.allTimetables.collectAsStateWithLifecycle()
    val libraryDocs by viewModel.allLibraryDocuments.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingNotes.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") } // ALL, ACADEMIC, PERSONAL
    var favoritesOnly by remember { mutableStateOf(false) }
    var selectedNotebook by remember { mutableStateOf("ALL") }
    var selectedCourseFilter by remember { mutableStateOf("ALL") }
    var selectedTag by remember { mutableStateOf("ALL") }
    var contentFilter by remember { mutableStateOf(NoteContentFilter.ALL) }
    var isGridView by remember { mutableStateOf(false) }
    var showAdvancedFilters by remember { mutableStateOf(false) }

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
    val notebookNames = remember(notes, selectedCategory) {
        notes.filter {
            selectedCategory == "ALL" || it.categoryType.equals(selectedCategory, ignoreCase = true)
        }
            .map { it.notebookName.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }
    val allTags = remember(notes) { NotesNotebookHelper.buildAllTags(notes) }

    val recentlyAccessed = remember(notes) {
        notes.sortedByDescending { maxOf(it.lastAccessedAtMillis, it.updatedAtMillis) }.take(5)
    }

    val filteredNotes = remember(
        notes, searchQuery, selectedCategory, favoritesOnly,
        selectedNotebook, selectedCourseFilter, selectedTag, contentFilter
    ) {
        val q = searchQuery.trim().lowercase()
        notes.filter { note ->
            val catOk = selectedCategory == "ALL" || note.categoryType.equals(selectedCategory, ignoreCase = true)
            val favOk = !favoritesOnly || note.isFavorite
            val nbOk = selectedNotebook == "ALL" || note.notebookName.equals(selectedNotebook, ignoreCase = true)
            val courseOk = selectedCourseFilter == "ALL" || note.courseCode.equals(selectedCourseFilter, ignoreCase = true)
            val tagList = MarkdownLiteHelper.parseCsv(note.tagsCsv).map { it.lowercase() }
            val tagOk = selectedTag == "ALL" || selectedTag.lowercase() in tagList
            val checklist = NoteChecklistCodec.decode(note.checklistJson)
            val hasMedia = LocalMediaStore.decodeStringList(note.photoPathsJson).isNotEmpty() ||
                LocalMediaStore.decodeAttachments(note.attachmentPathsJson).isNotEmpty()
            val typeOk = when (contentFilter) {
                NoteContentFilter.ALL -> true
                NoteContentFilter.TEXT -> note.body.isNotBlank() && checklist.isEmpty()
                NoteContentFilter.CHECKLIST -> checklist.isNotEmpty()
                NoteContentFilter.WITH_PDF -> note.linkedDocId.isNotBlank()
                NoteContentFilter.WITH_MEDIA -> hasMedia
            }
            val qOk = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.body.lowercase().contains(q) ||
                note.courseCode.lowercase().contains(q) ||
                note.notebookName.lowercase().contains(q) ||
                note.tagsCsv.lowercase().contains(q) ||
                note.checklistJson.lowercase().contains(q)
            catOk && favOk && nbOk && courseOk && tagOk && typeOk && qOk
        }
    }

    val pinnedNotes = remember(filteredNotes) { filteredNotes.filter { it.isPinned } }
    val regularNotes = remember(filteredNotes) { filteredNotes.filter { !it.isPinned } }
    val libraryById = remember(libraryDocs) { libraryDocs.associateBy { it.id } }

    val activeExtraFilterCount = (if (selectedNotebook != "ALL") 1 else 0) +
        (if (selectedCourseFilter != "ALL") 1 else 0) +
        (if (selectedTag != "ALL") 1 else 0) +
        (if (contentFilter != NoteContentFilter.ALL) 1 else 0)

    val showRecentRail = searchQuery.isBlank() &&
        selectedCategory == "ALL" &&
        !favoritesOnly &&
        activeExtraFilterCount == 0 &&
        recentlyAccessed.size >= 2

    fun openNote(note: StudyNoteEntity) {
        viewModel.markStudyNoteAccessed(note.id)
        editingNote = note
        showEditor = true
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
                .widthIn(max = 760.dp)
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
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier.testTag("notes_layout_toggle")
                ) {
                    Icon(
                        imageVector = if (isGridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                        contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                        tint = palette.textPrimary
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
                placeholder = { Text("Search notes, notebooks, #tags, modules...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.close)
                            }
                        }
                        IconButton(
                            onClick = { showAdvancedFilters = !showAdvancedFilters },
                            modifier = Modifier.testTag("notes_filters_toggle")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (activeExtraFilterCount > 0) {
                                        Badge { Text("$activeExtraFilterCount") }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Filter notes",
                                    tint = if (showAdvancedFilters || activeExtraFilterCount > 0) palette.primary else palette.textSecondary
                                )
                            }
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

            // Primary category + favourites row
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == "ALL" && !favoritesOnly,
                        onClick = {
                            selectedCategory = "ALL"
                            favoritesOnly = false
                        },
                        label = { Text(strings.libraryCatAll, fontSize = 12.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedCategory == StudyNoteEntity.CATEGORY_ACADEMIC,
                        onClick = {
                            selectedCategory = if (selectedCategory == StudyNoteEntity.CATEGORY_ACADEMIC) "ALL" else StudyNoteEntity.CATEGORY_ACADEMIC
                            selectedNotebook = "ALL"
                        },
                        leadingIcon = { Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Academic", fontSize = 12.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedCategory == StudyNoteEntity.CATEGORY_PERSONAL,
                        onClick = {
                            selectedCategory = if (selectedCategory == StudyNoteEntity.CATEGORY_PERSONAL) "ALL" else StudyNoteEntity.CATEGORY_PERSONAL
                            selectedNotebook = "ALL"
                            selectedCourseFilter = "ALL"
                        },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Personal", fontSize = 12.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        leadingIcon = {
                            Icon(
                                imageVector = if (favoritesOnly) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = null,
                                tint = if (favoritesOnly) Color(0xFFD99536) else palette.textSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Favourites", fontSize = 12.sp) }
                    )
                }
            }

            // Expandable smart filter panel (Notebook, Module, Tag, Content Type)
            if (showAdvancedFilters) {
                Surface(
                    color = palette.cardBackground,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    shape = RoundedCornerShape(AppRadii.md),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Smart Filters",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (activeExtraFilterCount > 0) {
                                TextButton(onClick = {
                                    selectedNotebook = "ALL"
                                    selectedCourseFilter = "ALL"
                                    selectedTag = "ALL"
                                    contentFilter = NoteContentFilter.ALL
                                }) {
                                    Text("Clear", fontSize = 11.sp)
                                }
                            }
                        }

                        // Content type
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(NoteContentFilter.entries, key = { it.name }) { type ->
                                FilterChip(
                                    selected = contentFilter == type,
                                    onClick = { contentFilter = type },
                                    label = { Text(type.label, fontSize = 11.sp) }
                                )
                            }
                        }

                        if (notebookNames.isNotEmpty()) {
                            Text("Notebooks", fontSize = 11.sp, color = palette.textSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedNotebook == "ALL",
                                        onClick = { selectedNotebook = "ALL" },
                                        label = { Text("All", fontSize = 11.sp) }
                                    )
                                }
                                items(notebookNames, key = { it }) { nb ->
                                    FilterChip(
                                        selected = selectedNotebook == nb,
                                        onClick = { selectedNotebook = if (selectedNotebook == nb) "ALL" else nb },
                                        label = { Text(nb, fontSize = 11.sp) }
                                    )
                                }
                            }
                        }

                        if (courseCodes.isNotEmpty() && selectedCategory != StudyNoteEntity.CATEGORY_PERSONAL) {
                            Text("Modules", fontSize = 11.sp, color = palette.textSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedCourseFilter == "ALL",
                                        onClick = { selectedCourseFilter = "ALL" },
                                        label = { Text("All", fontSize = 11.sp) }
                                    )
                                }
                                items(courseCodes, key = { it }) { code ->
                                    FilterChip(
                                        selected = selectedCourseFilter == code,
                                        onClick = { selectedCourseFilter = if (selectedCourseFilter == code) "ALL" else code },
                                        label = { Text(code, fontSize = 11.sp) }
                                    )
                                }
                            }
                        }

                        if (allTags.isNotEmpty()) {
                            Text("Tags", fontSize = 11.sp, color = palette.textSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedTag == "ALL",
                                        onClick = { selectedTag = "ALL" },
                                        label = { Text("All", fontSize = 11.sp) }
                                    )
                                }
                                items(allTags, key = { it }) { tag ->
                                    FilterChip(
                                        selected = selectedTag == tag,
                                        onClick = { selectedTag = if (selectedTag == tag) "ALL" else tag },
                                        label = { Text("#$tag", fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (syncBanner != null) {
                Surface(
                    color = palette.primary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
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
                contentPadding = PaddingValues(top = 4.dp, bottom = 112.dp + bottomNavPadding)
            ) {
                // Recently Edited / Accessed horizontal rail
                if (showRecentRail) {
                    item(key = "recent_rail") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Recently Opened",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textSecondary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(recentlyAccessed, key = { "recent_${it.id}" }) { note ->
                                    RecentNoteChipCard(
                                        note = note,
                                        onClick = { openNote(note) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredNotes.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                            border = BorderStroke(1.dp, palette.cardBorder),
                            shape = RoundedCornerShape(AppRadii.xl),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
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
                        if (isGridView) {
                            items(pinnedNotes.chunked(2), key = { row -> "p_${row.joinToString("_") { it.id }}" }) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { note ->
                                        NoteGridCard(
                                            note = note,
                                            linkedDocTitle = libraryById[note.linkedDocId]?.title,
                                            onClick = { openNote(note) },
                                            onTogglePin = { viewModel.toggleStudyNotePinned(note.id, !note.isPinned) },
                                            onToggleFavorite = { viewModel.toggleStudyNoteFavorite(note.id, !note.isFavorite) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            items(pinnedNotes, key = { it.id }) { note ->
                                NoteCard(
                                    note = note,
                                    linkedDocTitle = libraryById[note.linkedDocId]?.title,
                                    onClick = { openNote(note) },
                                    onTogglePin = { viewModel.toggleStudyNotePinned(note.id, !note.isPinned) },
                                    onToggleFavorite = { viewModel.toggleStudyNoteFavorite(note.id, !note.isFavorite) },
                                    onDelete = { notePendingDelete = note }
                                )
                            }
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
                        if (isGridView) {
                            items(regularNotes.chunked(2), key = { row -> "r_${row.joinToString("_") { it.id }}" }) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { note ->
                                        NoteGridCard(
                                            note = note,
                                            linkedDocTitle = libraryById[note.linkedDocId]?.title,
                                            onClick = { openNote(note) },
                                            onTogglePin = { viewModel.toggleStudyNotePinned(note.id, !note.isPinned) },
                                            onToggleFavorite = { viewModel.toggleStudyNoteFavorite(note.id, !note.isFavorite) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            items(regularNotes, key = { it.id }) { note ->
                                NoteCard(
                                    note = note,
                                    linkedDocTitle = libraryById[note.linkedDocId]?.title,
                                    onClick = { openNote(note) },
                                    onTogglePin = { viewModel.toggleStudyNotePinned(note.id, !note.isPinned) },
                                    onToggleFavorite = { viewModel.toggleStudyNoteFavorite(note.id, !note.isFavorite) },
                                    onDelete = { notePendingDelete = note }
                                )
                            }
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
            allNotes = notes,
            allDiaryEntries = diaryEntries,
            allTimetables = timetables,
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
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val accent = noteAccentColor(note.colorTag, palette.primary)
    val cardBg = noteCardSurfaceColor(note.colorTag, palette.isDark, palette.cardBackground)
    val checklist = remember(note.checklistJson) { NoteChecklistCodec.decode(note.checklistJson) }
    val doneCount = checklist.count { it.checked }
    val photos = remember(note.photoPathsJson) { LocalMediaStore.decodeStringList(note.photoPathsJson) }
    val attachments = remember(note.attachmentPathsJson) { LocalMediaStore.decodeAttachments(note.attachmentPathsJson) }
    val tags = remember(note.tagsCsv) { MarkdownLiteHelper.parseCsv(note.tagsCsv) }
    val linkedNoteCount = remember(note.linkedNoteIdsCsv) { MarkdownLiteHelper.parseCsv(note.linkedNoteIdsCsv).size }
    val linkedDiaryCount = remember(note.linkedDiaryEntryIdsCsv) { MarkdownLiteHelper.parseCsv(note.linkedDiaryEntryIdsCsv).size }
    val bodyAnnotated = remember(note.body, accent, palette.textSecondary) {
        MarkdownLiteHelper.toAnnotatedString(note.body, accent, palette.textSecondary)
    }

    var firstPhoto by remember(photos.firstOrNull()) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(photos.firstOrNull()) {
        val p = photos.firstOrNull()
        firstPhoto = if (p != null) {
            withContext(Dispatchers.IO) { ReminderMediaManager.loadAlarmPhotoBitmap(p, maxDimension = 300) }
        } else null
    }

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
                .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = note.title.ifBlank { strings.notesNewNote },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        append(if (note.categoryType == StudyNoteEntity.CATEGORY_PERSONAL) "Personal" else "Academic")
                        if (note.notebookName.isNotBlank()) append(" • ${note.notebookName}")
                    }
                    Text(
                        text = meta,
                        fontSize = 10.sp,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (note.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (note.isFavorite) "Remove favourite" else "Add favourite",
                        tint = if (note.isFavorite) Color(0xFFD99536) else palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = if (note.isPinned) Icons.Rounded.PushPin else Icons.Rounded.OutlinedFlag,
                        contentDescription = if (note.isPinned) strings.notesUnpin else strings.notesPin,
                        tint = if (note.isPinned) accent else palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = strings.delete,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (note.body.isNotBlank()) {
                        Text(
                            text = bodyAnnotated,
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
                }
                val thumb = firstPhoto
                if (thumb != null) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(AppRadii.sm))
                    ) {
                        Image(
                            bitmap = thumb.asImageBitmap(),
                            contentDescription = "Note photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (photos.size > 1) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(3.dp)
                            ) {
                                Text(
                                    "+${photos.size - 1}",
                                    fontSize = 9.sp,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (tags.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(bottom = 5.dp)
                ) {
                    items(tags.take(4), key = { it }) { tag ->
                        Surface(
                            color = accent.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(AppRadii.xs)
                        ) {
                            Text(
                                text = "#$tag",
                                fontSize = 10.sp,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = 6.dp)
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
                if (attachments.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(13.dp), tint = palette.textSecondary)
                        Text("${attachments.size}", fontSize = 10.sp, color = palette.textSecondary)
                    }
                }
                if (linkedNoteCount > 0 || linkedDiaryCount > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(13.dp), tint = palette.textSecondary)
                        Text("${linkedNoteCount + linkedDiaryCount}", fontSize = 10.sp, color = palette.textSecondary)
                    }
                }
                if (!linkedDocTitle.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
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
