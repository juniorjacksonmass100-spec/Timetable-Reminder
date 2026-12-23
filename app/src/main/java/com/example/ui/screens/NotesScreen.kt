package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.NoteChecklistCodec
import com.example.data.model.StudyNoteEntity
import com.example.i18n.LocalAppStrings
import com.example.media.LocalMediaStore
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal enum class NoteDateBucket(val title: String) {
    PINNED("Pinned"),
    TODAY("Today"),
    PREVIOUS_7_DAYS("Previous 7 Days"),
    EARLIER("Earlier")
}

internal enum class NoteFolderKind {
    ALL, PINNED, FAVOURITES, ACADEMIC, PERSONAL, CUSTOM_NOTEBOOK, COURSE
}

@Immutable
internal data class NoteFolderItem(
    val id: String,
    val title: String,
    val kind: NoteFolderKind,
    val count: Int,
    val icon: ImageVector,
    val defaultCategory: String = StudyNoteEntity.CATEGORY_ACADEMIC,
    val defaultNotebook: String = "",
    val defaultCourse: String = ""
)

internal fun groupNotesByDateBucket(
    notes: List<StudyNoteEntity>,
    nowMillis: Long = System.currentTimeMillis()
): List<Pair<NoteDateBucket, List<StudyNoteEntity>>> {
    val startOfToday = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val sevenDaysAgo = startOfToday - 6L * 86_400_000L

    val pinned = mutableListOf<StudyNoteEntity>()
    val today = mutableListOf<StudyNoteEntity>()
    val prev7 = mutableListOf<StudyNoteEntity>()
    val earlier = mutableListOf<StudyNoteEntity>()

    notes.sortedByDescending { it.updatedAtMillis }.forEach { note ->
        when {
            note.isPinned -> pinned.add(note)
            note.updatedAtMillis >= startOfToday -> today.add(note)
            note.updatedAtMillis >= sevenDaysAgo -> prev7.add(note)
            else -> earlier.add(note)
        }
    }

    return buildList {
        if (pinned.isNotEmpty()) add(NoteDateBucket.PINNED to pinned)
        if (today.isNotEmpty()) add(NoteDateBucket.TODAY to today)
        if (prev7.isNotEmpty()) add(NoteDateBucket.PREVIOUS_7_DAYS to prev7)
        if (earlier.isNotEmpty()) add(NoteDateBucket.EARLIER to earlier)
    }
}

internal fun notesInFolder(notes: List<StudyNoteEntity>, folder: NoteFolderItem): List<StudyNoteEntity> {
    return when (folder.kind) {
        NoteFolderKind.ALL -> notes
        NoteFolderKind.PINNED -> notes.filter { it.isPinned }
        NoteFolderKind.FAVOURITES -> notes.filter { it.isFavorite }
        NoteFolderKind.ACADEMIC -> notes.filter { it.categoryType.equals(StudyNoteEntity.CATEGORY_ACADEMIC, ignoreCase = true) }
        NoteFolderKind.PERSONAL -> notes.filter { it.categoryType.equals(StudyNoteEntity.CATEGORY_PERSONAL, ignoreCase = true) }
        NoteFolderKind.CUSTOM_NOTEBOOK -> notes.filter { it.notebookName.equals(folder.title, ignoreCase = true) }
        NoteFolderKind.COURSE -> notes.filter { it.courseCode.equals(folder.defaultCourse, ignoreCase = true) }
    }
}

private enum class NotesStage { FOLDERS, LIST }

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

    var stage by remember { mutableStateOf(NotesStage.FOLDERS) }
    var activeFolder by remember {
        mutableStateOf(
            NoteFolderItem("all", "All Notes", NoteFolderKind.ALL, 0, Icons.Rounded.Folder)
        )
    }
    var customFolders by remember { mutableStateOf(listOf<String>()) }
    var searchQuery by remember { mutableStateOf("") }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var syncNotice by remember { mutableStateOf<String?>(null) }

    // Full-screen editor state
    var showEditor by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<StudyNoteEntity?>(null) }
    var notePendingDelete by remember { mutableStateOf<StudyNoteEntity?>(null) }

    LaunchedEffect(Unit) {
        viewModel.syncStudyNotes()
    }

    val notesBackHaptics = com.example.ui.theme.rememberAppHaptics()
    BackHandler(enabled = stage == NotesStage.LIST && !showEditor) {
        notesBackHaptics.back()
        searchQuery = ""
        stage = NotesStage.FOLDERS
    }

    val primaryFolders = remember(notes) {
        listOf(
            NoteFolderItem("all", "All Notes", NoteFolderKind.ALL, notes.size, Icons.Rounded.FolderCopy),
            NoteFolderItem("pinned", "Pinned", NoteFolderKind.PINNED, notes.count { it.isPinned }, Icons.Rounded.PushPin),
            NoteFolderItem("favourites", "Favourites", NoteFolderKind.FAVOURITES, notes.count { it.isFavorite }, Icons.Rounded.Star)
        )
    }

    val categoryFolders = remember(notes) {
        listOf(
            NoteFolderItem(
                id = "academic",
                title = "Academic",
                kind = NoteFolderKind.ACADEMIC,
                count = notes.count { it.categoryType.equals(StudyNoteEntity.CATEGORY_ACADEMIC, true) },
                icon = Icons.Rounded.School,
                defaultCategory = StudyNoteEntity.CATEGORY_ACADEMIC
            ),
            NoteFolderItem(
                id = "personal",
                title = "Personal",
                kind = NoteFolderKind.PERSONAL,
                count = notes.count { it.categoryType.equals(StudyNoteEntity.CATEGORY_PERSONAL, true) },
                icon = Icons.Rounded.Person,
                defaultCategory = StudyNoteEntity.CATEGORY_PERSONAL
            )
        )
    }

    val notebookFolders = remember(notes, customFolders) {
        val discovered = notes.map { it.notebookName.trim() }
            .filter { it.isNotEmpty() }
        (discovered + customFolders)
            .distinctBy { it.lowercase() }
            .sorted()
            .map { nb ->
                NoteFolderItem(
                    id = "nb_${nb.lowercase()}",
                    title = nb,
                    kind = NoteFolderKind.CUSTOM_NOTEBOOK,
                    count = notes.count { it.notebookName.equals(nb, ignoreCase = true) },
                    icon = Icons.Rounded.FolderOpen,
                    defaultNotebook = nb
                )
            }
    }

    val courseFolders = remember(notes) {
        notes.map { it.courseCode.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
            .map { code ->
                NoteFolderItem(
                    id = "course_$code",
                    title = code,
                    kind = NoteFolderKind.COURSE,
                    count = notes.count { it.courseCode.equals(code, ignoreCase = true) },
                    icon = Icons.Rounded.MenuBook,
                    defaultCategory = StudyNoteEntity.CATEGORY_ACADEMIC,
                    defaultCourse = code
                )
            }
    }

    val displayedNotes = remember(notes, stage, activeFolder, searchQuery) {
        val base = if (stage == NotesStage.LIST) notesInFolder(notes, activeFolder) else notes
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) base
        else base.filter { n ->
            n.title.lowercase().contains(q) ||
                n.body.lowercase().contains(q) ||
                n.courseCode.lowercase().contains(q) ||
                n.notebookName.lowercase().contains(q) ||
                n.tagsCsv.lowercase().contains(q) ||
                n.checklistJson.lowercase().contains(q)
        }
    }

    val groupedNotes = remember(displayedNotes) {
        groupNotesByDateBucket(displayedNotes)
    }

    fun openFolder(folder: NoteFolderItem) {
        activeFolder = folder
        searchQuery = ""
        stage = NotesStage.LIST
    }

    fun openEditorFor(note: StudyNoteEntity?) {
        if (note != null) viewModel.markStudyNoteAccessed(note.id)
        editingNote = note
        showEditor = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AnimatedContent(
            targetState = stage,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "notes_stage",
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
        ) { currentStage ->
            when (currentStage) {
                NotesStage.FOLDERS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp)
                    ) {
                        // Top action bar: subtle back to Home + sync
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { viewModel.navigateTo(AppScreen.DASHBOARD) },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                                    contentDescription = "Home",
                                    tint = palette.accentText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("Home", color = palette.accentText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    viewModel.syncStudyNotes { ok ->
                                        syncNotice = if (ok) strings.notesSyncDone else strings.notesPendingSyncBadge
                                    }
                                },
                                enabled = !isSyncing,
                                modifier = Modifier.testTag("notes_sync_button")
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.accentText)
                                } else {
                                    Icon(Icons.Rounded.Sync, contentDescription = strings.notesSyncLabel, tint = palette.accentText)
                                }
                            }
                        }

                        Text(
                            text = "Folders",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                        )

                        IphoneNotesSearchBar(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Search all notes",
                            modifier = Modifier.testTag("notes_search_input")
                        )

                        syncNotice?.let { notice ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 8.dp)
                            ) {
                                Text(notice, fontSize = 12.sp, color = palette.accentText, modifier = Modifier.weight(1f))
                                IconButton(onClick = { syncNotice = null }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = strings.close, modifier = Modifier.size(15.dp), tint = palette.textSecondary)
                                }
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            contentPadding = PaddingValues(top = 16.dp, bottom = 110.dp + bottomNavPadding)
                        ) {
                            if (searchQuery.isNotBlank()) {
                                if (groupedNotes.isEmpty()) {
                                    item {
                                        NotesMinimalEmpty(
                                            icon = Icons.Rounded.SearchOff,
                                            title = "No matching notes",
                                            body = "Try another keyword, folder, or tag."
                                        )
                                    }
                                } else {
                                    groupedNotes.forEach { (bucket, bucketNotes) ->
                                        item(key = "search_${bucket.name}") {
                                            NotesGroupedCardSection(
                                                header = bucket.title,
                                                notes = bucketNotes,
                                                onOpenNote = { openEditorFor(it) },
                                                onTogglePin = { viewModel.toggleStudyNotePinned(it.id, !it.isPinned) },
                                                onToggleFavorite = { viewModel.toggleStudyNoteFavorite(it.id, !it.isFavorite) },
                                                onDelete = { notePendingDelete = it }
                                            )
                                        }
                                    }
                                }
                            } else {
                                item(key = "smart_folders") {
                                    FolderGroupCard(
                                        folders = primaryFolders,
                                        onSelectFolder = { openFolder(it) }
                                    )
                                }
                                item(key = "category_folders") {
                                    FolderGroupCard(
                                        header = "Collections",
                                        folders = categoryFolders,
                                        onSelectFolder = { openFolder(it) }
                                    )
                                }
                                if (notebookFolders.isNotEmpty()) {
                                    item(key = "notebook_folders") {
                                        FolderGroupCard(
                                            header = "My Folders",
                                            folders = notebookFolders,
                                            onSelectFolder = { openFolder(it) }
                                        )
                                    }
                                }
                                if (courseFolders.isNotEmpty()) {
                                    item(key = "course_folders") {
                                        FolderGroupCard(
                                            header = "Courses",
                                            folders = courseFolders,
                                            onSelectFolder = { openFolder(it) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                NotesStage.LIST -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    searchQuery = ""
                                    stage = NotesStage.FOLDERS
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("notes_back_to_folders")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                                    contentDescription = "Folders",
                                    tint = palette.accentText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("Folders", color = palette.accentText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "${displayedNotes.size} ${if (displayedNotes.size == 1) "note" else "notes"}",
                                fontSize = 13.sp,
                                color = palette.textSecondary
                            )
                        }

                        Text(
                            text = activeFolder.title,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                        )

                        IphoneNotesSearchBar(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Search",
                            modifier = Modifier.testTag("notes_list_search_input")
                        )

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                            contentPadding = PaddingValues(top = 16.dp, bottom = 110.dp + bottomNavPadding)
                        ) {
                            if (groupedNotes.isEmpty()) {
                                item {
                                    NotesMinimalEmpty(
                                        icon = Icons.Rounded.EditNote,
                                        title = strings.notesEmptyTitle,
                                        body = "Tap the compose icon below to write your first note here."
                                    )
                                }
                            } else {
                                groupedNotes.forEach { (bucket, bucketNotes) ->
                                    item(key = "bucket_${bucket.name}") {
                                        NotesGroupedCardSection(
                                            header = bucket.title,
                                            notes = bucketNotes,
                                            onOpenNote = { openEditorFor(it) },
                                            onTogglePin = { viewModel.toggleStudyNotePinned(it.id, !it.isPinned) },
                                            onToggleFavorite = { viewModel.toggleStudyNoteFavorite(it.id, !it.isFavorite) },
                                            onDelete = { notePendingDelete = it }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom floating actions above dock: New Folder (Folders stage) + Compose icon
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 14.dp + bottomNavPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (stage == NotesStage.FOLDERS) {
                Surface(
                    color = palette.cardBackground,
                    shape = CircleShape,
                    shadowElevation = if (palette.isDark || palette.isGlassMode || palette.cardBackground.alpha < 0.99f) 0.dp else 4.dp,
                    border = if (palette.isDark && !palette.isGlassMode) BorderStroke(1.dp, palette.cardStrokeBrush) else null,
                    modifier = Modifier.size(50.dp)
                ) {
                    IconButton(
                        onClick = { showNewFolderDialog = true },
                        modifier = Modifier.testTag("notes_new_folder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = "New Folder",
                            tint = palette.accentText
                        )
                    }
                }
            } else {
                Spacer(Modifier.size(50.dp))
            }

            Surface(
                color = palette.primary,
                shape = CircleShape,
                shadowElevation = if (palette.isDark) 0.dp else 5.dp,
                modifier = Modifier.size(54.dp)
            ) {
                IconButton(
                    onClick = { openEditorFor(null) },
                    modifier = Modifier.testTag("notes_add_fab")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = strings.notesNewNote,
                        tint = palette.onPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }

    if (showEditor) {
        IphoneNoteEditorScreen(
            initialNote = editingNote,
            backLabel = if (stage == NotesStage.LIST) activeFolder.title else "Notes",
            defaultCategoryType = activeFolder.defaultCategory,
            defaultNotebookName = activeFolder.defaultNotebook,
            defaultCourseCode = activeFolder.defaultCourse,
            allNotes = notes,
            allDiaryEntries = diaryEntries,
            allTimetables = timetables,
            libraryDocs = libraryDocs,
            onAutoSave = { saved -> viewModel.saveStudyNote(saved) },
            onDelete = { id -> viewModel.deleteStudyNote(id) },
            onCreateNew = { editingNote = null },
            onBack = {
                showEditor = false
                editingNote = null
            }
        )
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = palette.surface,
            title = { Text("New Folder", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    placeholder = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newFolderName.trim()
                        if (trimmed.isNotEmpty() && customFolders.none { it.equals(trimmed, true) }) {
                            customFolders = customFolders + trimmed
                        }
                        newFolderName = ""
                        showNewFolderDialog = false
                    }
                ) {
                    Text("Create", color = palette.accentText, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }

    notePendingDelete?.let { toDelete ->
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
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun IphoneNotesSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    Surface(
        color = palette.surfaceVariant.copy(alpha = if (palette.isDark) 0.55f else 0.78f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = palette.textPrimary, fontSize = 15.sp),
                cursorBrush = SolidColor(palette.accentText),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(placeholder, color = palette.textSecondary, fontSize = 15.sp)
                    }
                    inner()
                },
                modifier = Modifier.weight(1f)
            )
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Cancel, contentDescription = "Clear search", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun FolderGroupCard(
    folders: List<NoteFolderItem>,
    onSelectFolder: (NoteFolderItem) -> Unit,
    header: String? = null
) {
    val palette = LocalTimeThemePalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!header.isNullOrBlank()) {
            Text(
                text = header,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
        Surface(
            color = palette.cardBackground,
            shape = RoundedCornerShape(18.dp),
            shadowElevation = if (palette.isDark || palette.isGlassMode || palette.cardBackground.alpha < 0.99f) 0.dp else 2.dp,
            border = if (palette.isDark && !palette.isGlassMode) BorderStroke(1.dp, palette.cardStrokeBrush) else null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                folders.forEachIndexed { idx, folder ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { onSelectFolder(folder) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("notes_folder_${folder.id}")
                    ) {
                        Icon(
                            imageVector = folder.icon,
                            contentDescription = null,
                            tint = palette.accentText,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = folder.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${folder.count}",
                            fontSize = 15.sp,
                            color = palette.textSecondary
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.textSecondary.copy(alpha = 0.6f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (idx < folders.lastIndex) {
                        HorizontalDivider(
                            color = palette.textSecondary.copy(alpha = 0.14f),
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(start = 52.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesGroupedCardSection(
    header: String,
    notes: List<StudyNoteEntity>,
    onOpenNote: (StudyNoteEntity) -> Unit,
    onTogglePin: (StudyNoteEntity) -> Unit,
    onToggleFavorite: (StudyNoteEntity) -> Unit,
    onDelete: (StudyNoteEntity) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = header,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            modifier = Modifier.padding(start = 6.dp)
        )
        Surface(
            color = palette.cardBackground,
            shape = RoundedCornerShape(18.dp),
            shadowElevation = if (palette.isDark || palette.isGlassMode || palette.cardBackground.alpha < 0.99f) 0.dp else 2.dp,
            border = if (palette.isDark && !palette.isGlassMode) BorderStroke(1.dp, palette.cardStrokeBrush) else null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                notes.forEachIndexed { idx, note ->
                    IphoneNoteRow(
                        note = note,
                        onClick = { onOpenNote(note) },
                        onTogglePin = { onTogglePin(note) },
                        onToggleFavorite = { onToggleFavorite(note) },
                        onDelete = { onDelete(note) }
                    )
                    if (idx < notes.lastIndex) {
                        HorizontalDivider(
                            color = palette.textSecondary.copy(alpha = 0.14f),
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(start = 18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IphoneNoteRow(
    note: StudyNoteEntity,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    var showMenu by remember { mutableStateOf(false) }

    val dateLabel = remember(note.updatedAtMillis) {
        val diff = System.currentTimeMillis() - note.updatedAtMillis
        if (diff < 86_400_000L) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(note.updatedAtMillis))
        } else {
            SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(note.updatedAtMillis))
        }
    }

    val snippet = remember(note.body, note.checklistJson) {
        val cleanBody = note.body
            .replace(Regex("[*_#>`]"), "")
            .replace("\n", " ")
            .trim()
        if (cleanBody.isNotEmpty()) cleanBody
        else {
            val firstItem = NoteChecklistCodec.decode(note.checklistJson).firstOrNull()?.text.orEmpty()
            if (firstItem.isNotBlank()) "☐ $firstItem" else "No additional text"
        }
    }
    val hasPhotos = remember(note.photoPathsJson) {
        LocalMediaStore.decodeStringList(note.photoPathsJson).isNotEmpty()
    }
    val hasChecklist = remember(note.checklistJson) {
        NoteChecklistCodec.decode(note.checklistJson).isNotEmpty()
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            .testTag("note_card_${note.id}")
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = note.title.ifBlank { "New Note" },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (note.isPinned) {
                    Icon(Icons.Rounded.PushPin, contentDescription = "Pinned", tint = palette.accentText, modifier = Modifier.size(13.dp))
                }
                if (note.isFavorite) {
                    Icon(Icons.Rounded.Star, contentDescription = "Favourite", tint = palette.accentText, modifier = Modifier.size(13.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = dateLabel, fontSize = 13.sp, color = palette.textSecondary)
                Text(
                    text = snippet,
                    fontSize = 13.sp,
                    color = palette.textSecondary.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            if (note.notebookName.isNotBlank() || note.courseCode.isNotBlank() || hasPhotos || hasChecklist || note.linkedDocId.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    if (note.notebookName.isNotBlank() || note.courseCode.isNotBlank()) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = palette.textSecondary.copy(alpha = 0.7f), modifier = Modifier.size(12.dp))
                        Text(
                            text = note.notebookName.ifBlank { note.courseCode },
                            fontSize = 11.sp,
                            color = palette.textSecondary.copy(alpha = 0.8f),
                            maxLines = 1
                        )
                    }
                    if (hasChecklist) {
                        Icon(Icons.Rounded.CheckCircleOutline, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(12.dp))
                    }
                    if (hasPhotos) {
                        Icon(Icons.Rounded.Image, contentDescription = null, tint = palette.textSecondary.copy(alpha = 0.7f), modifier = Modifier.size(12.dp))
                    }
                    if (note.linkedDocId.isNotBlank()) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = palette.textSecondary.copy(alpha = 0.7f), modifier = Modifier.size(12.dp))
                    }
                }
            }
        }

        Box {
            IconButton(onClick = { showMenu = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Note options",
                    tint = palette.textSecondary.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                    text = { Text(if (note.isPinned) "Unpin" else "Pin") },
                    onClick = {
                        showMenu = false
                        onTogglePin()
                    }
                )
                DropdownMenuItem(
                    leadingIcon = { Icon(if (note.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, contentDescription = null) },
                    text = { Text(if (note.isFavorite) "Remove Favourite" else "Favourite") },
                    onClick = {
                        showMenu = false
                        onToggleFavorite()
                    }
                )
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        showMenu = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun NotesMinimalEmpty(
    icon: ImageVector,
    title: String,
    body: String
) {
    val palette = LocalTimeThemePalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp)
    ) {
        Icon(icon, contentDescription = null, tint = palette.accentText.copy(alpha = 0.7f), modifier = Modifier.size(44.dp))
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
        Text(body, fontSize = 13.sp, color = palette.textSecondary)
    }
}
