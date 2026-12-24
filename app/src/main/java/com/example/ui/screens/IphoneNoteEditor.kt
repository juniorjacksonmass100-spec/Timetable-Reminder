package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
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
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Full-screen distraction-free iPhone Notes style editor inheriting the active app theme.
 * Auto-saves continuously on edit and immediately on back navigation; keeps metadata,
 * course tags, photos, attachments, and links tucked cleanly in the bottom toolbar and menu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IphoneNoteEditorScreen(
    initialNote: StudyNoteEntity?,
    backLabel: String,
    defaultCategoryType: String,
    defaultNotebookName: String,
    defaultCourseCode: String,
    allNotes: List<StudyNoteEntity>,
    allDiaryEntries: List<DiaryEntryEntity>,
    allTimetables: List<TimetableItem>,
    libraryDocs: List<LibraryDocumentEntity>,
    onAutoSave: (StudyNoteEntity) -> Unit,
    onDelete: (String) -> Unit,
    onCreateNew: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current

    val stableId = remember(initialNote?.id) { initialNote?.id ?: UUID.randomUUID().toString() }
    val existedInitially = initialNote != null

    var title by remember(stableId) { mutableStateOf(initialNote?.title.orEmpty()) }
    var bodyValue by remember(stableId) { mutableStateOf(TextFieldValue(initialNote?.body.orEmpty())) }
    var categoryType by remember(stableId) {
        mutableStateOf(
            initialNote?.categoryType?.ifBlank { defaultCategoryType } ?: defaultCategoryType
        )
    }
    var notebookName by remember(stableId) {
        mutableStateOf(initialNote?.notebookName ?: defaultNotebookName)
    }
    var courseCode by remember(stableId) {
        mutableStateOf(initialNote?.courseCode ?: defaultCourseCode)
    }
    var colorTag by remember(stableId) {
        mutableStateOf(initialNote?.colorTag ?: StudyNoteEntity.COLOR_DEFAULT)
    }
    var linkedDocId by remember(stableId) { mutableStateOf(initialNote?.linkedDocId.orEmpty()) }
    var isPinned by remember(stableId) { mutableStateOf(initialNote?.isPinned ?: false) }
    var isFavorite by remember(stableId) { mutableStateOf(initialNote?.isFavorite ?: false) }
    var checklist by remember(stableId) {
        mutableStateOf(NoteChecklistCodec.decode(initialNote?.checklistJson.orEmpty()))
    }
    var tags by remember(stableId) {
        mutableStateOf(MarkdownLiteHelper.parseCsv(initialNote?.tagsCsv.orEmpty()))
    }
    var photoPaths by remember(stableId) {
        mutableStateOf(LocalMediaStore.decodeStringList(initialNote?.photoPathsJson.orEmpty()))
    }
    var attachments by remember(stableId) {
        mutableStateOf(LocalMediaStore.decodeAttachments(initialNote?.attachmentPathsJson.orEmpty()))
    }
    var linkedNoteIds by remember(stableId) {
        mutableStateOf(MarkdownLiteHelper.parseCsv(initialNote?.linkedNoteIdsCsv.orEmpty()))
    }
    var linkedDiaryIds by remember(stableId) {
        mutableStateOf(MarkdownLiteHelper.parseCsv(initialNote?.linkedDiaryEntryIdsCsv.orEmpty()))
    }
    var lastSavedMillis by remember(stableId) {
        mutableLongStateOf(initialNote?.updatedAtMillis ?: System.currentTimeMillis())
    }
    var hasPersisted by remember(stableId) { mutableStateOf(existedInitially) }

    var showFormatBar by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isAddingMedia by remember { mutableStateOf(false) }
    var mediaError by remember { mutableStateOf<String?>(null) }

    val effectiveAccent = noteAccentColor(colorTag, palette.accentText)
    val liveBodyTransformation = remember(effectiveAccent, palette.textSecondary) {
        MarkdownLiteHelper.liveVisualTransformation(effectiveAccent, palette.textSecondary)
    }

    fun hasMeaningfulContent(): Boolean {
        return title.isNotBlank() ||
            bodyValue.text.isNotBlank() ||
            checklist.any { it.text.isNotBlank() } ||
            photoPaths.isNotEmpty() ||
            attachments.isNotEmpty()
    }

    fun buildEntity(timestamp: Long): StudyNoteEntity = StudyNoteEntity(
        id = stableId,
        title = title.trim(),
        body = bodyValue.text,
        checklistJson = NoteChecklistCodec.encode(checklist.filter { it.text.isNotBlank() }),
        colorTag = colorTag,
        courseCode = courseCode.trim().uppercase(),
        linkedDocId = linkedDocId,
        isPinned = isPinned,
        isDeleted = false,
        pendingSync = true,
        updatedAtMillis = timestamp,
        categoryType = categoryType,
        notebookName = notebookName.trim(),
        tagsCsv = MarkdownLiteHelper.encodeCsv(tags),
        isFavorite = isFavorite,
        templateType = initialNote?.templateType ?: StudyNoteEntity.TEMPLATE_BLANK,
        photoPathsJson = LocalMediaStore.encodeStringList(photoPaths),
        attachmentPathsJson = LocalMediaStore.encodeAttachments(attachments),
        linkedNoteIdsCsv = MarkdownLiteHelper.encodeCsv(linkedNoteIds),
        linkedDiaryEntryIdsCsv = MarkdownLiteHelper.encodeCsv(linkedDiaryIds),
        lastAccessedAtMillis = timestamp
    )

    fun saveNowIfNeeded() {
        if (hasPersisted || hasMeaningfulContent()) {
            val now = System.currentTimeMillis()
            lastSavedMillis = now
            hasPersisted = true
            onAutoSave(buildEntity(now))
        }
    }

    // Debounced auto-save matching native iPhone Notes behavior
    val snapshotKey = listOf(
        title, bodyValue.text, checklist, colorTag, courseCode, linkedDocId,
        isPinned, isFavorite, categoryType, notebookName, tags, photoPaths,
        attachments, linkedNoteIds, linkedDiaryIds
    )
    var initializedKey by remember(stableId) { mutableStateOf(false) }
    LaunchedEffect(snapshotKey) {
        if (!initializedKey) {
            initializedKey = true
            return@LaunchedEffect
        }
        delay(650L)
        saveNowIfNeeded()
    }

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
                } else {
                    mediaError = res.errorMessage.ifBlank { "Could not attach file." }
                }
            }
        }
    }

    fun shareNote() {
        val shareText = buildString {
            if (title.isNotBlank()) appendLine(title.trim())
            if (bodyValue.text.isNotBlank()) {
                if (isNotEmpty()) appendLine()
                appendLine(bodyValue.text.trim())
            }
            val activeChecklist = checklist.filter { it.text.isNotBlank() }
            if (activeChecklist.isNotEmpty()) {
                if (isNotEmpty()) appendLine()
                activeChecklist.forEach { item ->
                    appendLine("${if (item.checked) "☑" else "☐"} ${item.text}")
                }
            }
        }.trim()
        if (shareText.isEmpty()) return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { strings.notesTitle })
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "Share Note"))
    }

    val formattedTimestamp = remember(lastSavedMillis) {
        SimpleDateFormat("d MMM yyyy 'at' HH:mm", Locale.getDefault()).format(Date(lastSavedMillis))
    }

    Dialog(
        onDismissRequest = {
            saveNowIfNeeded()
            onBack()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler {
            saveNowIfNeeded()
            onBack()
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top bar: minimalist iPhone Notes header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        saveNowIfNeeded()
                        onBack()
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("note_editor_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                        contentDescription = backLabel,
                        tint = effectiveAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = backLabel,
                        color = effectiveAccent,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.weight(1f))

                IconButton(
                    onClick = { isPinned = !isPinned },
                    modifier = Modifier.testTag("note_editor_pin")
                ) {
                    Icon(
                        imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Rounded.OutlinedFlag,
                        contentDescription = if (isPinned) strings.notesUnpin else strings.notesPin,
                        tint = if (isPinned) effectiveAccent else palette.textSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                IconButton(
                    onClick = { shareNote() },
                    modifier = Modifier.testTag("note_editor_share")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.IosShare,
                        contentDescription = "Share note",
                        tint = effectiveAccent,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.testTag("note_editor_more")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "More options",
                            tint = effectiveAccent
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = null,
                                    tint = effectiveAccent
                                )
                            },
                            text = { Text(if (isFavorite) "Remove Favourite" else "Add to Favourites") },
                            onClick = {
                                isFavorite = !isFavorite
                                showOverflowMenu = false
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                            text = { Text("Folder, Course & Tags") },
                            onClick = {
                                showOverflowMenu = false
                                showDetailsSheet = true
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null) },
                            text = { Text("Add Photo") },
                            onClick = {
                                showOverflowMenu = false
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.AttachFile, contentDescription = null) },
                            text = { Text("Attach File") },
                            onClick = {
                                showOverflowMenu = false
                                attachmentLauncher.launch(arrayOf("*/*"))
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            text = { Text("Delete Note", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                showOverflowMenu = false
                                showDeleteConfirm = true
                            }
                        )
                    }
                }
            }

            // Main scrollable canvas
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Text(
                    text = formattedTimestamp,
                    fontSize = 11.sp,
                    color = palette.textSecondary.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 2.dp, bottom = 12.dp)
                )

                // Compact metadata pills only if set
                if (courseCode.isNotBlank() || notebookName.isNotBlank() || tags.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        if (notebookName.isNotBlank()) {
                            item {
                                Surface(
                                    color = palette.surfaceVariant.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(AppRadii.full),
                                    onClick = { showDetailsSheet = true }
                                ) {
                                    Text(
                                        text = notebookName,
                                        fontSize = 11.sp,
                                        color = palette.textSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        if (courseCode.isNotBlank()) {
                            item {
                                Surface(
                                    color = effectiveAccent.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(AppRadii.full),
                                    onClick = { showDetailsSheet = true }
                                ) {
                                    Text(
                                        text = courseCode,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = effectiveAccent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        items(tags, key = { it }) { tag ->
                            Surface(
                                color = palette.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(AppRadii.full),
                                onClick = { showDetailsSheet = true }
                            ) {
                                Text(
                                    text = "#$tag",
                                    fontSize = 11.sp,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Title field (borderless, large bold like Apple Notes)
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    textStyle = TextStyle(
                        color = palette.textPrimary,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 31.sp
                    ),
                    cursorBrush = SolidColor(effectiveAccent),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    decorationBox = { inner ->
                        if (title.isEmpty()) {
                            Text(
                                text = "Title",
                                fontSize = 25.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textSecondary.copy(alpha = 0.45f)
                            )
                        }
                        inner()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("note_editor_title")
                )

                Spacer(Modifier.height(6.dp))

                // Interactive inline checklist (circle toggles like Apple Notes)
                if (checklist.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        checklist.forEachIndexed { idx, item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(
                                    onClick = {
                                        checklist = checklist.toMutableList().also {
                                            it[idx] = item.copy(checked = !item.checked)
                                        }
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (item.checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (item.checked) "Mark incomplete" else "Mark complete",
                                        tint = if (item.checked) effectiveAccent else palette.textSecondary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                BasicTextField(
                                    value = item.text,
                                    onValueChange = { updated ->
                                        checklist = checklist.toMutableList().also {
                                            it[idx] = item.copy(text = updated)
                                        }
                                    },
                                    textStyle = TextStyle(
                                        color = if (item.checked) palette.textSecondary else palette.textPrimary,
                                        fontSize = 16.sp,
                                        textDecoration = if (item.checked) TextDecoration.LineThrough else null
                                    ),
                                    cursorBrush = SolidColor(effectiveAccent),
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    decorationBox = { inner ->
                                        if (item.text.isEmpty()) {
                                            Text(
                                                "Checklist item…",
                                                color = palette.textSecondary.copy(alpha = 0.45f),
                                                fontSize = 16.sp
                                            )
                                        }
                                        inner()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        checklist = checklist.toMutableList().also { it.removeAt(idx) }
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove checklist item",
                                        tint = palette.textSecondary.copy(alpha = 0.55f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        TextButton(
                            onClick = { checklist = checklist + NoteChecklistItem(text = "") },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = effectiveAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add item", color = effectiveAccent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // Body editor with live rich formatting (hides raw **, *, __ codes while typing)
                BasicTextField(
                    value = bodyValue,
                    onValueChange = { bodyValue = it },
                    textStyle = TextStyle(
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        lineHeight = 25.sp
                    ),
                    cursorBrush = SolidColor(effectiveAccent),
                    visualTransformation = liveBodyTransformation,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    decorationBox = { inner ->
                        if (bodyValue.text.isEmpty() && checklist.isEmpty()) {
                            Text(
                                text = "Start writing…",
                                fontSize = 16.sp,
                                color = palette.textSecondary.copy(alpha = 0.45f)
                            )
                        }
                        inner()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 260.dp)
                        .padding(vertical = 4.dp)
                        .testTag("note_editor_body")
                )

                if (isAddingMedia) {
                    LinearProgressIndicator(
                        color = effectiveAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
                mediaError?.let { err ->
                    Text(err, fontSize = 12.sp, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 4.dp))
                }

                // Photos preview strip
                if (photoPaths.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
                    ) {
                        items(photoPaths, key = { it }) { path ->
                            EditorPhotoThumb(
                                path = path,
                                onRemove = {
                                    photoPaths = photoPaths.filterNot { it == path }
                                    LocalMediaStore.deleteOwnedFile(context, LocalMediaStore.DIR_NOTE_PHOTOS, path)
                                }
                            )
                        }
                    }
                }

                // Attachments strip
                if (attachments.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        attachments.forEach { ref ->
                            Surface(
                                color = palette.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(AppRadii.md),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = effectiveAccent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = ref.displayName.ifBlank { "Attachment" },
                                        fontSize = 13.sp,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            attachments = attachments.filterNot { it.path == ref.path }
                                            LocalMediaStore.deleteOwnedFile(context, LocalMediaStore.DIR_NOTE_ATTACHMENTS, ref.path)
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(28.dp))
            }

            // Expandable Aa formatting strip right above bottom toolbar
            AnimatedVisibility(
                visible = showFormatBar,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Surface(
                    color = palette.surface,
                    shadowElevation = if (!palette.isDark && palette.surface.alpha >= 0.99f) 4.dp else 0.dp,
                    border = if (palette.isDark) BorderStroke(1.dp, palette.cardBorder) else null,
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FormatActionButton("H", FontWeight.ExtraBold, FontStyle.Normal, TextDecoration.None) {
                            bodyValue = MarkdownLiteHelper.applyLinePrefix(bodyValue, "# ")
                        }
                        FormatActionButton("B", FontWeight.Black, FontStyle.Normal, TextDecoration.None) {
                            bodyValue = MarkdownLiteHelper.applyInlineFormat(bodyValue, "**", "bold")
                        }
                        FormatActionButton("I", FontWeight.Medium, FontStyle.Italic, TextDecoration.None) {
                            bodyValue = MarkdownLiteHelper.applyInlineFormat(bodyValue, "*", "italic")
                        }
                        FormatActionButton("U", FontWeight.Medium, FontStyle.Normal, TextDecoration.Underline) {
                            bodyValue = MarkdownLiteHelper.applyInlineFormat(bodyValue, "__", "underlined")
                        }
                        IconButton(onClick = { bodyValue = MarkdownLiteHelper.applyLinePrefix(bodyValue, "- ") }) {
                            Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, contentDescription = "Bullet list", tint = palette.textPrimary)
                        }
                        IconButton(onClick = { bodyValue = MarkdownLiteHelper.applyLinePrefix(bodyValue, "> ") }) {
                            Icon(Icons.Rounded.FormatQuote, contentDescription = "Quote", tint = palette.textPrimary)
                        }
                    }
                }
            }

            // Minimal bottom toolbar inspired by iPhone Notes
            Surface(
                color = palette.dockSurfaceColor,
                shadowElevation = if (!palette.isDark && palette.dockSurfaceColor.alpha >= 0.99f) 4.dp else 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            checklist = checklist + NoteChecklistItem(text = "")
                        },
                        modifier = Modifier.testTag("note_toolbar_checklist")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircleOutline,
                            contentDescription = "Add checklist item",
                            tint = effectiveAccent
                        )
                    }
                    IconButton(
                        onClick = { showFormatBar = !showFormatBar },
                        modifier = Modifier.testTag("note_toolbar_format")
                    ) {
                        Text(
                            text = "Aa",
                            fontSize = 18.sp,
                            fontWeight = if (showFormatBar) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (showFormatBar) effectiveAccent else palette.textPrimary
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showAttachMenu = true },
                            modifier = Modifier.testTag("note_toolbar_media")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Add photo or file",
                                tint = palette.textPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = showAttachMenu,
                            onDismissRequest = { showAttachMenu = false }
                        ) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, contentDescription = null) },
                                text = { Text("Choose Photo") },
                                onClick = {
                                    showAttachMenu = false
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.AttachFile, contentDescription = null) },
                                text = { Text("Attach File") },
                                onClick = {
                                    showAttachMenu = false
                                    attachmentLauncher.launch(arrayOf("*/*"))
                                }
                            )
                        }
                    }
                    IconButton(
                        onClick = { showDetailsSheet = true },
                        modifier = Modifier.testTag("note_toolbar_details")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Folder, course, and tags",
                            tint = palette.textPrimary
                        )
                    }
                    IconButton(
                        onClick = {
                            saveNowIfNeeded()
                            onCreateNew()
                        },
                        modifier = Modifier.testTag("note_toolbar_new")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "New note",
                            tint = effectiveAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }

    if (showDetailsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDetailsSheet = false },
            containerColor = palette.surface
        ) {
            NoteDetailsSheetContent(
                categoryType = categoryType,
                notebookName = notebookName,
                courseCode = courseCode,
                colorTag = colorTag,
                tags = tags,
                linkedDocId = linkedDocId,
                allNotes = allNotes,
                allTimetables = allTimetables,
                libraryDocs = libraryDocs,
                onCategoryChange = { categoryType = it },
                onNotebookChange = { notebookName = it },
                onCourseChange = { courseCode = it },
                onColorChange = { colorTag = it },
                onTagsChange = { tags = it },
                onLinkedDocChange = { linkedDocId = it },
                onClose = {
                    showDetailsSheet = false
                    saveNowIfNeeded()
                }
            )
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = palette.surface,
            title = { Text(strings.notesDeleteTitle, color = palette.textPrimary) },
            text = { Text(strings.notesDeleteBody, color = palette.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        if (hasPersisted) onDelete(stableId)
                        onBack()
                    }
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun FormatActionButton(
    label: String,
    weight: FontWeight,
    style: FontStyle,
    decoration: TextDecoration,
    onClick: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    IconButton(onClick = onClick) {
        Text(
            text = label,
            fontSize = 18.sp,
            fontWeight = weight,
            fontStyle = style,
            textDecoration = decoration,
            color = palette.textPrimary
        )
    }
}

@Composable
private fun EditorPhotoThumb(
    path: String,
    onRemove: () -> Unit
) {
    var bmp by remember(path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path) {
        bmp = withContext(Dispatchers.IO) {
            ReminderMediaManager.loadAlarmPhotoBitmap(path, maxDimension = 500)
        }
    }
    Box(
        modifier = Modifier
            .size(116.dp)
            .clip(RoundedCornerShape(14.dp))
    ) {
        val loaded = bmp
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = "Note photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Surface(
            color = Color.Black.copy(alpha = 0.55f),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(24.dp)
                .clickable(onClick = onRemove)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove photo",
                tint = Color.White,
                modifier = Modifier.padding(4.dp)
            )
        }
    }
}

@Composable
private fun NoteDetailsSheetContent(
    categoryType: String,
    notebookName: String,
    courseCode: String,
    colorTag: String,
    tags: List<String>,
    linkedDocId: String,
    allNotes: List<StudyNoteEntity>,
    allTimetables: List<TimetableItem>,
    libraryDocs: List<LibraryDocumentEntity>,
    onCategoryChange: (String) -> Unit,
    onNotebookChange: (String) -> Unit,
    onCourseChange: (String) -> Unit,
    onColorChange: (String) -> Unit,
    onTagsChange: (List<String>) -> Unit,
    onLinkedDocChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    var tagInput by remember { mutableStateOf("") }
    var notebookInput by remember(notebookName) { mutableStateOf(notebookName) }
    val moduleOptions = remember(allTimetables, allNotes) {
        NotesNotebookHelper.buildModuleOptions(allTimetables, allNotes)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Note Details",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                StudyNoteEntity.CATEGORY_ACADEMIC to "Academic",
                StudyNoteEntity.CATEGORY_PERSONAL to "Personal"
            ).forEach { (key, label) ->
                val selected = categoryType == key
                Surface(
                    color = if (selected) palette.primary else palette.surfaceVariant,
                    shape = RoundedCornerShape(AppRadii.full),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(AppRadii.full))
                        .clickable { onCategoryChange(key) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) palette.onPrimary else palette.textPrimary
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = notebookInput,
            onValueChange = {
                notebookInput = it
                onNotebookChange(it)
            },
            label = { Text("Folder name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (categoryType == StudyNoteEntity.CATEGORY_ACADEMIC && moduleOptions.isNotEmpty()) {
            Text("Course / Module", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = courseCode.isBlank(),
                        onClick = { onCourseChange("") },
                        label = { Text("None", fontSize = 12.sp) }
                    )
                }
                items(moduleOptions, key = { it.first }) { (code, _) ->
                    FilterChip(
                        selected = courseCode.equals(code, ignoreCase = true),
                        onClick = { onCourseChange(code) },
                        label = { Text(code, fontSize = 12.sp) }
                    )
                }
            }
        }

        Text("Accent Color", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StudyNoteEntity.ALL_COLOR_TAGS.forEach { tag ->
                val swatch = noteAccentColor(tag, palette.primary)
                val selected = colorTag == tag
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .clickable { onColorChange(tag) },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = tagInput,
                onValueChange = { tagInput = it },
                label = { Text("Add #tag") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = {
                    val cleaned = tagInput.trim().removePrefix("#").replace(",", "")
                    if (cleaned.isNotEmpty() && cleaned !in tags) {
                        onTagsChange(tags + cleaned)
                    }
                    tagInput = ""
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Add")
            }
        }
        if (tags.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(tags, key = { it }) { tag ->
                    InputChip(
                        selected = true,
                        onClick = { onTagsChange(tags.filterNot { it == tag }) },
                        label = { Text("#$tag", fontSize = 12.sp) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove tag", modifier = Modifier.size(14.dp)) }
                    )
                }
            }
        }

        if (libraryDocs.isNotEmpty()) {
            Text("Link Library PDF", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = linkedDocId.isBlank(),
                        onClick = { onLinkedDocChange("") },
                        label = { Text("None", fontSize = 12.sp) }
                    )
                }
                items(libraryDocs.take(10), key = { it.id }) { doc ->
                    FilterChip(
                        selected = linkedDocId == doc.id,
                        onClick = { onLinkedDocChange(doc.id) },
                        label = { Text(doc.title.take(18), fontSize = 12.sp, maxLines = 1) }
                    )
                }
            }
        }

        Button(
            onClick = onClose,
            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
            shape = RoundedCornerShape(AppRadii.md),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Done", color = palette.onPrimary, fontWeight = FontWeight.Bold)
        }
    }
}
