package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DiaryEntryEntity
import com.example.data.model.LibraryDocumentEntity
import com.example.data.model.NoteChecklistCodec
import com.example.data.model.NoteChecklistItem
import com.example.data.model.StudyNoteEntity
import com.example.data.model.TimetableItem
import com.example.domain.MarkdownLiteHelper
import com.example.i18n.LocalAppStrings
import com.example.media.LocalAttachmentRef
import com.example.media.LocalMediaStore
import com.example.media.ReminderMediaManager
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class NoteContentFilter(val label: String) {
    ALL("All"),
    TEXT("Text"),
    CHECKLIST("Checklist"),
    WITH_PDF("With PDF"),
    WITH_MEDIA("With Media")
}

internal fun noteAccentColor(tag: String, fallback: Color): Color = when (tag.uppercase()) {
    StudyNoteEntity.COLOR_LAVENDER -> Color(0xFF7B61FF)
    StudyNoteEntity.COLOR_SAGE -> Color(0xFF2E9E76)
    StudyNoteEntity.COLOR_AMBER -> Color(0xFFD98A1C)
    StudyNoteEntity.COLOR_ROSE -> Color(0xFFD84B72)
    StudyNoteEntity.COLOR_SKY -> Color(0xFF2E82D6)
    else -> fallback
}

internal fun noteCardSurfaceColor(tag: String, isDark: Boolean, fallback: Color): Color = when (tag.uppercase()) {
    StudyNoteEntity.COLOR_LAVENDER -> if (isDark) Color(0xFF26213B) else Color(0xFFF3F0FF)
    StudyNoteEntity.COLOR_SAGE -> if (isDark) Color(0xFF1B2D28) else Color(0xFFECF8F2)
    StudyNoteEntity.COLOR_AMBER -> if (isDark) Color(0xFF332818) else Color(0xFFFFF6E6)
    StudyNoteEntity.COLOR_ROSE -> if (isDark) Color(0xFF352029) else Color(0xFFFFF0F4)
    StudyNoteEntity.COLOR_SKY -> if (isDark) Color(0xFF1B2A3A) else Color(0xFFEDF5FF)
    else -> fallback
}

object NoteTemplateHelper {
    fun label(template: String): String = when (template) {
        StudyNoteEntity.TEMPLATE_LECTURE -> "Lecture"
        StudyNoteEntity.TEMPLATE_CORNELL -> "Cornell"
        StudyNoteEntity.TEMPLATE_EXAM -> "Exam Prep"
        StudyNoteEntity.TEMPLATE_CHECKLIST -> "Checklist"
        else -> "Blank"
    }

    fun scaffoldBody(template: String): String = when (template) {
        StudyNoteEntity.TEMPLATE_LECTURE ->
            "# Lecture Summary\n- **Date / Topic:** \n- **Key Concepts:** \n\n# Important Formulas & Definitions\n- `formula` \n\n# Follow-up Questions\n- "
        StudyNoteEntity.TEMPLATE_CORNELL ->
            "# Key Cues / Questions\n- What is the main idea?\n- How does this connect to last lecture?\n\n# Detailed Notes\n- \n\n# Summary\n> Write a 2-sentence takeaway here."
        StudyNoteEntity.TEMPLATE_EXAM ->
            "# Exam Focus Sheet\n- **High-yield topics:** \n- **Common mistakes to avoid:** \n- **Key definitions:** \n\n# Practice Strategy\n- "
        StudyNoteEntity.TEMPLATE_CHECKLIST ->
            "# Action Plan\nQuick overview of tasks to complete."
        else -> ""
    }

    fun scaffoldChecklist(template: String): List<NoteChecklistItem> = when (template) {
        StudyNoteEntity.TEMPLATE_CHECKLIST -> listOf(
            NoteChecklistItem(text = "Review lecture slides"),
            NoteChecklistItem(text = "Summarize key points"),
            NoteChecklistItem(text = "Attempt 3 practice questions")
        )
        StudyNoteEntity.TEMPLATE_EXAM -> listOf(
            NoteChecklistItem(text = "Revise past paper"),
            NoteChecklistItem(text = "Memorize core formulas")
        )
        else -> emptyList()
    }
}

object NotesNotebookHelper {
    val defaultPersonalNotebooks = listOf("Ideas", "Projects", "Finance", "Health", "Reading")

    fun buildModuleOptions(
        timetables: List<TimetableItem>,
        notes: List<StudyNoteEntity>
    ): List<Pair<String, String>> {
        val subjectMap = LibraryOrganizationHelper.buildSubjectNameMap(timetables)
        val codes = linkedSetOf<String>()
        subjectMap.keys.forEach { if (it.isNotBlank()) codes.add(it.uppercase()) }
        notes.forEach { note ->
            val code = note.courseCode.trim().uppercase()
            if (code.isNotEmpty()) codes.add(code)
        }
        return codes.sorted().map { code ->
            val name = subjectMap[code].orEmpty()
            code to if (name.isNotBlank()) "$code • $name" else code
        }
    }

    fun buildNotebookNames(
        categoryType: String,
        notes: List<StudyNoteEntity>
    ): List<String> {
        val out = linkedSetOf<String>()
        if (categoryType == StudyNoteEntity.CATEGORY_PERSONAL) {
            out.addAll(defaultPersonalNotebooks)
        } else {
            out.add("Lectures")
            out.add("Lab & Tutorials")
            out.add("Assignments")
            out.add("Exam Revision")
        }
        notes.filter { it.categoryType.equals(categoryType, ignoreCase = true) }
            .map { it.notebookName.trim() }
            .filter { it.isNotEmpty() }
            .forEach { out.add(it) }
        return out.toList()
    }

    fun buildAllTags(notes: List<StudyNoteEntity>): List<String> {
        return notes.flatMap { MarkdownLiteHelper.parseCsv(it.tagsCsv) }
            .map { it.lowercase() }
            .distinct()
            .sorted()
    }

    fun displayNotebookLabel(note: StudyNoteEntity): String {
        val nb = note.notebookName.trim()
        return when {
            nb.isNotEmpty() -> nb
            note.categoryType == StudyNoteEntity.CATEGORY_PERSONAL -> "Personal"
            note.courseCode.isNotBlank() -> note.courseCode.uppercase()
            else -> "General"
        }
    }

    fun formatRelativeTime(millis: Long): String {
        if (millis <= 0L) return ""
        val diff = System.currentTimeMillis() - millis
        val mins = diff / 60_000L
        val hours = diff / 3_600_000L
        val days = diff / 86_400_000L
        return when {
            mins < 1 -> "Just now"
            mins < 60 -> "${mins}m ago"
            hours < 24 -> "${hours}h ago"
            days < 7 -> "${days}d ago"
            else -> SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(millis))
        }
    }
}

@Composable
internal fun RecentNoteChipCard(
    note: StudyNoteEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val accent = noteAccentColor(note.colorTag, palette.primary)
    val cardBg = noteCardSurfaceColor(note.colorTag, palette.isDark, palette.cardBackground)
    val ts = maxOf(note.lastAccessedAtMillis, note.updatedAtMillis)
    val timeLabel = remember(ts) { NotesNotebookHelper.formatRelativeTime(ts) }

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(AppRadii.md),
        modifier = modifier
            .width(172.dp)
            .testTag("recent_note_${note.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        color = accent.copy(alpha = 0.85f),
                        size = Size(size.width, 3.5.dp.toPx())
                    )
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = NotesNotebookHelper.displayNotebookLabel(note),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (note.isFavorite) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Favourite",
                        tint = Color(0xFFD99536),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Text(
                text = note.title.ifBlank { "Untitled note" },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (timeLabel.isNotEmpty()) {
                Text(
                    text = timeLabel,
                    fontSize = 10.sp,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
internal fun NoteGridCard(
    note: StudyNoteEntity,
    linkedDocTitle: String?,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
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
    val previewAnnotated = remember(note.body, accent, palette.textSecondary) {
        MarkdownLiteHelper.toAnnotatedString(note.body, accent, palette.textSecondary)
    }

    var thumb by remember(photos.firstOrNull()) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(photos.firstOrNull()) {
        val p = photos.firstOrNull()
        thumb = if (p != null) {
            withContext(Dispatchers.IO) { ReminderMediaManager.loadAlarmPhotoBitmap(p, maxDimension = 360) }
        } else null
    }

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(
            width = if (note.colorTag != StudyNoteEntity.COLOR_DEFAULT) 1.2.dp else 1.dp,
            color = if (note.colorTag != StudyNoteEntity.COLOR_DEFAULT) accent.copy(alpha = 0.42f) else palette.cardBorder
        ),
        shape = RoundedCornerShape(AppRadii.lg),
        modifier = modifier
            .fillMaxWidth()
            .testTag("note_grid_card_${note.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val img = thumb
            if (img != null) {
                Image(
                    bitmap = img.asImageBitmap(),
                    contentDescription = "Note cover photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = NotesNotebookHelper.displayNotebookLabel(note),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(30.dp)
                    ) {
                        Icon(
                            imageVector = if (note.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (note.isFavorite) "Remove favourite" else "Add favourite",
                            tint = if (note.isFavorite) Color(0xFFD99536) else palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(30.dp)
                    ) {
                        Icon(
                            imageVector = if (note.isPinned) Icons.Rounded.PushPin else Icons.Rounded.OutlinedFlag,
                            contentDescription = if (note.isPinned) strings.notesUnpin else strings.notesPin,
                            tint = if (note.isPinned) accent else palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = note.title.ifBlank { strings.notesNewNote },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (note.body.isNotBlank()) {
                    Text(
                        text = previewAnnotated,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (checklist.isNotEmpty()) {
                    Surface(
                        color = (if (doneCount == checklist.size) AppStatusColors.Success else accent).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(AppRadii.xs)
                    ) {
                        Text(
                            text = "$doneCount/${checklist.size} checked",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (doneCount == checklist.size) AppStatusColors.Success else accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (tags.isNotEmpty()) {
                    Text(
                        text = tags.take(2).joinToString(" ") { "#$it" },
                        fontSize = 10.sp,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (photos.size > 1 || (photos.isNotEmpty() && img == null)) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(13.dp), tint = palette.textSecondary)
                        Text("${photos.size}", fontSize = 10.sp, color = palette.textSecondary)
                    }
                    if (attachments.isNotEmpty()) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(13.dp), tint = palette.textSecondary)
                        Text("${attachments.size}", fontSize = 10.sp, color = palette.textSecondary)
                    }
                    if (!linkedDocTitle.isNullOrBlank()) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(13.dp), tint = palette.textSecondary)
                    }
                    if (note.pendingSync) {
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Rounded.CloudQueue, contentDescription = strings.notesPendingSyncBadge, modifier = Modifier.size(13.dp), tint = AppStatusColors.Warning)
                    }
                }
            }
        }
    }
}

@Composable
internal fun NoteEditorDialog(
    initial: StudyNoteEntity?,
    allNotes: List<StudyNoteEntity>,
    allDiaryEntries: List<DiaryEntryEntity>,
    allTimetables: List<TimetableItem>,
    libraryDocs: List<LibraryDocumentEntity>,
    onSave: (StudyNoteEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current

    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var body by remember(initial?.id) { mutableStateOf(initial?.body.orEmpty()) }
    var categoryType by remember(initial?.id) {
        mutableStateOf(initial?.categoryType?.ifBlank { StudyNoteEntity.CATEGORY_ACADEMIC } ?: StudyNoteEntity.CATEGORY_ACADEMIC)
    }
    var notebookName by remember(initial?.id) { mutableStateOf(initial?.notebookName.orEmpty()) }
    var customNotebookInput by remember { mutableStateOf("") }
    var showNewNotebookRow by remember { mutableStateOf(false) }

    var courseCode by remember(initial?.id) { mutableStateOf(initial?.courseCode.orEmpty()) }
    var templateType by remember(initial?.id) {
        mutableStateOf(initial?.templateType?.ifBlank { StudyNoteEntity.TEMPLATE_BLANK } ?: StudyNoteEntity.TEMPLATE_BLANK)
    }
    var colorTag by remember(initial?.id) { mutableStateOf(initial?.colorTag ?: StudyNoteEntity.COLOR_DEFAULT) }
    var linkedDocId by remember(initial?.id) { mutableStateOf(initial?.linkedDocId.orEmpty()) }
    var isPinned by remember(initial?.id) { mutableStateOf(initial?.isPinned ?: false) }
    var isFavorite by remember(initial?.id) { mutableStateOf(initial?.isFavorite ?: false) }

    var checklist by remember(initial?.id) {
        mutableStateOf(NoteChecklistCodec.decode(initial?.checklistJson.orEmpty()))
    }
    var newChecklistText by remember { mutableStateOf("") }

    var tags by remember(initial?.id) {
        mutableStateOf(MarkdownLiteHelper.parseCsv(initial?.tagsCsv.orEmpty()))
    }
    var newTagInput by remember { mutableStateOf("") }

    var photoPaths by remember(initial?.id) {
        mutableStateOf(LocalMediaStore.decodeStringList(initial?.photoPathsJson.orEmpty()))
    }
    var attachments by remember(initial?.id) {
        mutableStateOf(LocalMediaStore.decodeAttachments(initial?.attachmentPathsJson.orEmpty()))
    }
    var linkedNoteIds by remember(initial?.id) {
        mutableStateOf(MarkdownLiteHelper.parseCsv(initial?.linkedNoteIdsCsv.orEmpty()).toSet())
    }
    var linkedDiaryIds by remember(initial?.id) {
        mutableStateOf(MarkdownLiteHelper.parseCsv(initial?.linkedDiaryEntryIdsCsv.orEmpty()).toSet())
    }

    val newlyAddedPhotoPaths = remember(initial?.id) { mutableStateListOf<String>() }
    val newlyAddedAttachmentPaths = remember(initial?.id) { mutableStateListOf<String>() }
    var isAddingMedia by remember { mutableStateOf(false) }
    var mediaError by remember { mutableStateOf<String?>(null) }
    var showLinksSection by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }

    val moduleOptions = remember(allTimetables, allNotes) {
        NotesNotebookHelper.buildModuleOptions(allTimetables, allNotes)
    }
    val notebookSuggestions = remember(categoryType, allNotes) {
        NotesNotebookHelper.buildNotebookNames(categoryType, allNotes)
    }
    val otherNotes = remember(allNotes, initial?.id) {
        allNotes.filter { it.id != initial?.id }.take(14)
    }
    val recentDiary = remember(allDiaryEntries) {
        allDiaryEntries.take(12)
    }
    val wordCount = remember(body) { MarkdownLiteHelper.countWords(body) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isAddingMedia = true
            mediaError = null
            scope.launch {
                val res = LocalMediaStore.saveLocalImageFromUri(
                    context = context,
                    uri = uri,
                    subdirName = LocalMediaStore.DIR_NOTE_PHOTOS,
                    prefix = "note"
                )
                isAddingMedia = false
                if (res.success && res.path.isNotBlank()) {
                    photoPaths = photoPaths + res.path
                    newlyAddedPhotoPaths.add(res.path)
                } else {
                    mediaError = res.errorMessage.ifBlank { "Could not add photo." }
                }
            }
        }
    }

    val attachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            isAddingMedia = true
            mediaError = null
            scope.launch {
                val res = LocalMediaStore.saveLocalAttachmentFromUri(
                    context = context,
                    uri = uri,
                    subdirName = LocalMediaStore.DIR_NOTE_ATTACHMENTS
                )
                isAddingMedia = false
                if (res.success && res.path.isNotBlank()) {
                    attachments = attachments + LocalAttachmentRef(
                        path = res.path,
                        displayName = res.displayName,
                        mimeType = res.mimeType
                    )
                    newlyAddedAttachmentPaths.add(res.path)
                } else {
                    mediaError = res.errorMessage.ifBlank { "Could not attach file." }
                }
            }
        }
    }

    fun cleanupAndDismiss() {
        newlyAddedPhotoPaths.forEach { LocalMediaStore.deleteOwnedFile(context, LocalMediaStore.DIR_NOTE_PHOTOS, it) }
        newlyAddedAttachmentPaths.forEach { LocalMediaStore.deleteOwnedFile(context, LocalMediaStore.DIR_NOTE_ATTACHMENTS, it) }
        onDismiss()
    }

    Dialog(
        onDismissRequest = { cleanupAndDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .widthIn(max = 660.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (initial == null) strings.notesNewNote else strings.notesEditNote,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "$wordCount words",
                            fontSize = 11.sp,
                            color = palette.textSecondary
                        )
                    }
                    IconButton(
                        onClick = { isFavorite = !isFavorite },
                        modifier = Modifier.testTag("note_editor_favorite_toggle")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (isFavorite) "Remove favourite" else "Add favourite",
                            tint = if (isFavorite) Color(0xFFD99536) else palette.textSecondary
                        )
                    }
                    IconButton(
                        onClick = { isPinned = !isPinned },
                        modifier = Modifier.testTag("note_editor_pin_toggle")
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Rounded.OutlinedFlag,
                            contentDescription = if (isPinned) strings.notesUnpin else strings.notesPin,
                            tint = if (isPinned) palette.primary else palette.textSecondary
                        )
                    }
                    IconButton(onClick = { cleanupAndDismiss() }) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close)
                    }
                }

                // Category -> Notebook selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        StudyNoteEntity.CATEGORY_ACADEMIC to "Academic",
                        StudyNoteEntity.CATEGORY_PERSONAL to "Personal"
                    ).forEach { (cat, label) ->
                        FilterChip(
                            selected = categoryType == cat,
                            onClick = { categoryType = cat },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (cat == StudyNoteEntity.CATEGORY_ACADEMIC) Icons.Rounded.School else Icons.Rounded.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("note_editor_category_${cat.lowercase()}")
                        )
                    }
                }

                // Notebook chips + custom notebook creator
                Text("Notebook", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(notebookSuggestions, key = { it }) { nb ->
                        FilterChip(
                            selected = notebookName.equals(nb, ignoreCase = true),
                            onClick = {
                                notebookName = if (notebookName.equals(nb, ignoreCase = true)) "" else nb
                            },
                            label = { Text(nb, fontSize = 12.sp) }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { showNewNotebookRow = !showNewNotebookRow },
                            leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("New", fontSize = 12.sp) }
                        )
                    }
                }
                if (showNewNotebookRow) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customNotebookInput,
                            onValueChange = { customNotebookInput = it.take(28) },
                            placeholder = { Text("e.g. Research Papers", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("note_editor_new_notebook_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                val trimmed = customNotebookInput.trim()
                                if (trimmed.isNotEmpty()) {
                                    notebookName = trimmed
                                    customNotebookInput = ""
                                    showNewNotebookRow = false
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Use") }
                    }
                }

                // Module picker for Academic notes
                if (categoryType == StudyNoteEntity.CATEGORY_ACADEMIC) {
                    if (moduleOptions.isNotEmpty()) {
                        Text("Module", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(moduleOptions, key = { it.first }) { (code, label) ->
                                FilterChip(
                                    selected = courseCode.equals(code, ignoreCase = true),
                                    onClick = {
                                        courseCode = if (courseCode.equals(code, ignoreCase = true)) "" else code
                                    },
                                    label = { Text(label, maxLines = 1, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = courseCode,
                        onValueChange = { courseCode = it.uppercase().take(16) },
                        label = { Text(strings.notesCourseCodeLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_editor_course_input")
                    )
                }

                // Reusable templates row (for new or empty notes)
                if (initial == null || (body.isBlank() && checklist.isEmpty())) {
                    Text("Template", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(StudyNoteEntity.ALL_TEMPLATES, key = { it }) { tpl ->
                            FilterChip(
                                selected = templateType == tpl,
                                onClick = {
                                    templateType = tpl
                                    if (body.isBlank()) {
                                        body = NoteTemplateHelper.scaffoldBody(tpl)
                                    }
                                    if (checklist.isEmpty()) {
                                        checklist = NoteTemplateHelper.scaffoldChecklist(tpl)
                                    }
                                },
                                label = { Text(NoteTemplateHelper.label(tpl), fontSize = 12.sp) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.notesTitleHint) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_editor_title_input")
                )

                // Markdown toolbar + Preview toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        MarkdownToolbarRow(
                            tint = palette.primary,
                            borderColor = palette.cardBorder,
                            chipBg = palette.surfaceVariant.copy(alpha = 0.5f),
                            onInsertSnippet = { snippet ->
                                body = MarkdownLiteHelper.appendSnippet(body, snippet)
                            }
                        )
                    }
                    FilterChip(
                        selected = showPreview,
                        onClick = { showPreview = !showPreview },
                        label = { Text(if (showPreview) "Edit" else "Preview", fontSize = 11.sp) }
                    )
                }

                if (showPreview) {
                    val annotated = remember(body, palette.primary, palette.textSecondary) {
                        MarkdownLiteHelper.toAnnotatedString(
                            body.ifBlank { "_Nothing to preview yet._" },
                            palette.primary,
                            palette.textSecondary
                        )
                    }
                    Surface(
                        color = palette.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        shape = RoundedCornerShape(AppRadii.md),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp)
                    ) {
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text(strings.notesBodyHint) },
                        minLines = 4,
                        maxLines = 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_editor_body_input")
                    )
                }

                // Local Media section (Photos & File Attachments — strictly device-local)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isAddingMedia,
                        shape = RoundedCornerShape(AppRadii.sm),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("note_editor_add_photo_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add photo", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { attachmentLauncher.launch(arrayOf("*/*")) },
                        enabled = !isAddingMedia,
                        shape = RoundedCornerShape(AppRadii.sm),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("note_editor_add_attachment_button")
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Attach file", fontSize = 12.sp)
                    }
                }

                if (isAddingMedia) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Saving to device...", fontSize = 12.sp, color = palette.textSecondary)
                    }
                }
                if (mediaError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(AppRadii.xs),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = mediaError.orEmpty(),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                if (photoPaths.isNotEmpty()) {
                    LocalPhotoThumbnailStrip(
                        paths = photoPaths,
                        borderColor = palette.cardBorder,
                        onRemove = { path ->
                            photoPaths = photoPaths.filterNot { it == path }
                            if (newlyAddedPhotoPaths.remove(path)) {
                                LocalMediaStore.deleteOwnedFile(context, LocalMediaStore.DIR_NOTE_PHOTOS, path)
                            }
                        }
                    )
                }
                if (attachments.isNotEmpty()) {
                    LocalAttachmentsRow(
                        attachments = attachments,
                        containerColor = palette.surfaceVariant.copy(alpha = 0.4f),
                        borderColor = palette.cardBorder,
                        textColor = palette.textPrimary,
                        accentColor = palette.primary,
                        onRemove = { ref ->
                            attachments = attachments.filterNot { it.path == ref.path }
                            if (newlyAddedAttachmentPaths.remove(ref.path)) {
                                LocalMediaStore.deleteOwnedFile(context, LocalMediaStore.DIR_NOTE_ATTACHMENTS, ref.path)
                            }
                        }
                    )
                }
                if (photoPaths.isNotEmpty() || attachments.isNotEmpty()) {
                    Text(
                        text = "Photos & attachments stay on this device only.",
                        fontSize = 11.sp,
                        color = palette.textSecondary
                    )
                }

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
                        modifier = Modifier
                            .weight(1f)
                            .testTag("note_editor_checklist_input")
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

                // Tags
                Text("Tags", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                if (tags.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(tags, key = { it }) { tag ->
                            InputChip(
                                selected = true,
                                onClick = { tags = tags.filterNot { it == tag } },
                                label = { Text("#$tag", fontSize = 11.sp) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove tag", modifier = Modifier.size(14.dp)) }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newTagInput,
                        onValueChange = { newTagInput = it.replace("#", "").replace(" ", "-").take(20) },
                        placeholder = { Text("Add tag (e.g. exam, formula)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("note_editor_tag_input")
                    )
                    IconButton(
                        onClick = {
                            val cleaned = newTagInput.trim().lowercase()
                            if (cleaned.isNotEmpty() && cleaned !in tags) {
                                tags = tags + cleaned
                                newTagInput = ""
                            }
                        },
                        modifier = Modifier.testTag("note_editor_add_tag_button")
                    ) {
                        Icon(Icons.Rounded.AddCircle, contentDescription = "Add tag", tint = palette.primary)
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

                // Expandable Links section (PDFs, related Notes, local Diary entries)
                val totalLinks = (if (linkedDocId.isNotBlank()) 1 else 0) + linkedNoteIds.size + linkedDiaryIds.size
                Surface(
                    color = palette.surfaceVariant.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(AppRadii.sm),
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AppRadii.sm))
                        .clickable { showLinksSection = !showLinksSection }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (totalLinks > 0) "Linked items ($totalLinks)" else "Link PDF, note, or diary entry",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showLinksSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = palette.textSecondary
                        )
                    }
                }

                if (showLinksSection) {
                    if (libraryDocs.isNotEmpty()) {
                        Text(strings.notesLinkedDocLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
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
                    if (otherNotes.isNotEmpty()) {
                        Text("Related notes", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(otherNotes, key = { it.id }) { other ->
                                val selected = other.id in linkedNoteIds
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        linkedNoteIds = if (selected) linkedNoteIds - other.id else linkedNoteIds + other.id
                                    },
                                    label = { Text(other.title.ifBlank { "Untitled" }, maxLines = 1, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                    if (recentDiary.isNotEmpty()) {
                        Text("Diary entries (device-local link)", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(recentDiary, key = { it.id }) { entry ->
                                val selected = entry.id in linkedDiaryIds
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        linkedDiaryIds = if (selected) linkedDiaryIds - entry.id else linkedDiaryIds + entry.id
                                    },
                                    label = {
                                        Text(
                                            entry.title.ifBlank { entry.dateKey },
                                            maxLines = 1,
                                            fontSize = 11.sp
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { cleanupAndDismiss() }) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = !isAddingMedia && (
                            title.isNotBlank() || body.isNotBlank() || checklist.isNotEmpty() || photoPaths.isNotEmpty() || attachments.isNotEmpty()
                        ),
                        onClick = {
                            val base = initial ?: StudyNoteEntity()
                            val now = System.currentTimeMillis()
                            onSave(
                                base.copy(
                                    title = title.trim(),
                                    body = body.trim(),
                                    checklistJson = NoteChecklistCodec.encode(checklist),
                                    colorTag = colorTag,
                                    categoryType = categoryType,
                                    notebookName = notebookName.trim(),
                                    courseCode = if (categoryType == StudyNoteEntity.CATEGORY_ACADEMIC) courseCode.trim().uppercase() else "",
                                    tagsCsv = MarkdownLiteHelper.encodeCsv(tags),
                                    templateType = templateType,
                                    linkedDocId = linkedDocId,
                                    linkedNoteIdsCsv = MarkdownLiteHelper.encodeCsv(linkedNoteIds.toList()),
                                    linkedDiaryEntryIdsCsv = MarkdownLiteHelper.encodeCsv(linkedDiaryIds.toList()),
                                    photoPathsJson = LocalMediaStore.encodeStringList(photoPaths),
                                    attachmentPathsJson = LocalMediaStore.encodeAttachments(attachments),
                                    isPinned = isPinned,
                                    isFavorite = isFavorite,
                                    pendingSync = true,
                                    updatedAtMillis = now,
                                    lastAccessedAtMillis = now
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
