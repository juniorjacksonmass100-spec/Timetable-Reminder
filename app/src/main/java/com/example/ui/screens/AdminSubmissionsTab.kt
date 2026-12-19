package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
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
import com.example.cloud.CloudLibrarySubmissionRow
import com.example.cloud.LibrarySubmissionsCloudSync
import com.example.data.UniversityTimetablesCatalog
import com.example.data.model.LibraryDocumentEntity
import com.example.data.model.ProgramEntity
import com.example.media.LibraryPdfManager
import com.example.ui.components.CatalogLookupHelper
import com.example.ui.components.PdfViewerDialog
import com.example.ui.components.SearchablePickerField
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

/**
 * Admin console queue to review student-submitted PDFs (10 MB max), preview them,
 * tag them with searchable full-name University/Course/Year/Module pickers, and
 * either Approve (publishes to shared Library & clears staging copy) or Reject (deletes staging copy).
 */
@Composable
fun AdminSubmissionsTab(
    adminToken: String,
    programs: List<ProgramEntity>,
    onPendingCountChanged: (Int) -> Unit,
    onStatusMessage: (String) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<CloudLibrarySubmissionRow>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableStateOf(CloudLibrarySubmissionRow.STATUS_PENDING) }
    var isBusyId by remember { mutableStateOf<String?>(null) }

    var previewDoc by remember { mutableStateOf<LibraryDocumentEntity?>(null) }
    var previewTempPath by remember { mutableStateOf<String?>(null) }
    var approvingRow by remember { mutableStateOf<CloudLibrarySubmissionRow?>(null) }
    var rejectingRow by remember { mutableStateOf<CloudLibrarySubmissionRow?>(null) }

    val catalogEntries = remember(context) {
        runCatching { UniversityTimetablesCatalog.getAllEntries(context) }.getOrDefault(emptyList())
    }
    val subjectNameByCode = remember(catalogEntries) {
        CatalogLookupHelper.buildAllSubjectNameMap(catalogEntries)
    }

    fun loadSubmissions() {
        if (adminToken.isBlank()) return
        scope.launch {
            isLoading = true
            loadError = null
            LibrarySubmissionsCloudSync.adminFetchSubmissions(adminToken)
                .onSuccess { rows ->
                    items = rows
                    onPendingCountChanged(rows.count { it.status == CloudLibrarySubmissionRow.STATUS_PENDING })
                }
                .onFailure { err ->
                    loadError = err.message ?: "Could not load submissions."
                }
            isLoading = false
        }
    }

    LaunchedEffect(adminToken) {
        loadSubmissions()
    }

    val filtered = remember(items, statusFilter) {
        if (statusFilter == "ALL") items
        else items.filter { it.status.equals(statusFilter, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val chips = listOf(
                    CloudLibrarySubmissionRow.STATUS_PENDING to "Pending (${items.count { it.status == CloudLibrarySubmissionRow.STATUS_PENDING }})",
                    CloudLibrarySubmissionRow.STATUS_APPROVED to "Approved",
                    CloudLibrarySubmissionRow.STATUS_REJECTED to "Rejected",
                    "ALL" to "All (${items.size})"
                )
                items(chips, key = { it.first }) { (key, label) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(label, fontSize = 11.sp) }
                    )
                }
            }
            IconButton(onClick = { loadSubmissions() }, enabled = !isLoading) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh submissions", tint = palette.primary)
            }
        }

        if (loadError != null) {
            Text(loadError.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        } else if (isLoading && items.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.primary)
            }
        } else if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Inbox, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(36.dp))
                    Text("No submissions here yet.", color = palette.textSecondary, fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(filtered, key = { it.id }) { sub ->
                    val (badgeLabel, badgeColor) = when (sub.status) {
                        CloudLibrarySubmissionRow.STATUS_APPROVED -> "APPROVED" to AppStatusColors.Success
                        CloudLibrarySubmissionRow.STATUS_REJECTED -> "REJECTED" to MaterialTheme.colorScheme.error
                        else -> "PENDING" to AppStatusColors.Warning
                    }
                    val modLabel = LibraryOrganizationHelper.formatModuleLabel(sub.courseCode, subjectNameByCode)
                    val busy = isBusyId == sub.id

                    Card(
                        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        shape = RoundedCornerShape(AppRadii.lg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = sub.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = palette.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = badgeColor.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(AppRadii.xs)
                                ) {
                                    Text(
                                        text = badgeLabel,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Text(
                                text = listOfNotNull(
                                    "By ${sub.submitterName.ifBlank { "Student" }}",
                                    sub.category,
                                    LibraryPdfManager.formatFileSize(sub.fileSizeBytes)
                                ).joinToString(" • "),
                                fontSize = 11.sp,
                                color = palette.textSecondary
                            )

                            val targetLabel = listOfNotNull(
                                sub.university.takeIf { it.isNotBlank() },
                                sub.course.takeIf { it.isNotBlank() },
                                sub.yearLevel.takeIf { it > 0 }?.let { "Year $it" },
                                modLabel.takeIf { it.isNotBlank() }
                            ).joinToString(" / ")
                            if (targetLabel.isNotBlank()) {
                                Text(
                                    text = "Suggested: $targetLabel",
                                    fontSize = 11.sp,
                                    color = palette.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            if (sub.description.isNotBlank()) {
                                Text(sub.description, fontSize = 12.sp, color = palette.textPrimary)
                            }
                            if (sub.adminNote.isNotBlank()) {
                                Text("Note: ${sub.adminNote}", fontSize = 11.sp, color = badgeColor)
                            }

                            if (sub.status == CloudLibrarySubmissionRow.STATUS_PENDING) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        enabled = !busy,
                                        onClick = {
                                            scope.launch {
                                                isBusyId = sub.id
                                                val tempFile = File(context.cacheDir, "sub_preview_${UUID.randomUUID()}.pdf")
                                                LibrarySubmissionsCloudSync.adminDownloadSubmissionPdf(
                                                    adminToken = adminToken,
                                                    storagePath = sub.storagePath,
                                                    destFile = tempFile
                                                ).onSuccess { file ->
                                                    previewTempPath = file.absolutePath
                                                    previewDoc = LibraryDocumentEntity(
                                                        id = sub.id,
                                                        title = sub.title,
                                                        category = sub.category,
                                                        courseCode = sub.courseCode,
                                                        localFilePath = file.absolutePath,
                                                        fileSizeBytes = file.length()
                                                    )
                                                }.onFailure { err ->
                                                    onStatusMessage(err.message ?: "Preview failed.")
                                                }
                                                isBusyId = null
                                            }
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        if (busy) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Preview", fontSize = 12.sp)
                                        }
                                    }
                                    Button(
                                        enabled = !busy,
                                        onClick = { approvingRow = sub },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Approve", fontSize = 12.sp)
                                    }
                                    IconButton(
                                        enabled = !busy,
                                        onClick = { rejectingRow = sub }
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Reject submission",
                                            tint = MaterialTheme.colorScheme.error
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

    val pDoc = previewDoc
    if (pDoc != null) {
        PdfViewerDialog(
            document = pDoc,
            onPageChanged = {},
            onDismiss = {
                previewDoc = null
                previewTempPath?.let { path -> runCatching { File(path).delete() } }
                previewTempPath = null
            }
        )
    }

    val approveTarget = approvingRow
    if (approveTarget != null) {
        ApproveSubmissionDialog(
            submission = approveTarget,
            programs = programs,
            onConfirm = { finalTitle, finalDesc, finalCat, finalUni, finalCourse, finalYear, finalCode, note ->
                approvingRow = null
                scope.launch {
                    isBusyId = approveTarget.id
                    LibrarySubmissionsCloudSync.adminApproveSubmission(
                        adminToken = adminToken,
                        tempCacheDir = context.cacheDir,
                        submission = approveTarget,
                        finalTitle = finalTitle,
                        finalDescription = finalDesc,
                        finalCategory = finalCat,
                        finalUniversity = finalUni,
                        finalCourse = finalCourse,
                        finalYearLevel = finalYear,
                        finalCourseCode = finalCode,
                        adminNote = note
                    ).onSuccess {
                        onStatusMessage("Published '${finalTitle.ifBlank { approveTarget.title }}' to Library!")
                        loadSubmissions()
                    }.onFailure { err ->
                        onStatusMessage(err.message ?: "Approval failed.")
                    }
                    isBusyId = null
                }
            },
            onDismiss = { approvingRow = null }
        )
    }

    val rejectTarget = rejectingRow
    if (rejectTarget != null) {
        var reason by remember(rejectTarget.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectingRow = null },
            containerColor = palette.surface,
            title = { Text("Reject Submission?", fontWeight = FontWeight.Bold, color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This deletes the staged PDF from Supabase Storage so it doesn't take up space.",
                        fontSize = 12.sp,
                        color = palette.textSecondary
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(200) },
                        label = { Text("Reason for student (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        rejectingRow = null
                        scope.launch {
                            isBusyId = rejectTarget.id
                            LibrarySubmissionsCloudSync.adminRejectSubmission(
                                adminToken = adminToken,
                                submission = rejectTarget,
                                adminNote = reason
                            ).onSuccess {
                                onStatusMessage("Rejected '${rejectTarget.title}' and freed storage.")
                                loadSubmissions()
                            }.onFailure { err ->
                                onStatusMessage(err.message ?: "Reject failed.")
                            }
                            isBusyId = null
                        }
                    }
                ) {
                    Text("Reject & Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingRow = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ApproveSubmissionDialog(
    submission: CloudLibrarySubmissionRow,
    programs: List<ProgramEntity>,
    onConfirm: (
        title: String,
        desc: String,
        cat: String,
        uni: String,
        course: String,
        year: Int,
        code: String,
        note: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val catalogEntries = remember(context) {
        runCatching { UniversityTimetablesCatalog.getAllEntries(context) }.getOrDefault(emptyList())
    }

    var title by remember(submission.id) { mutableStateOf(submission.title) }
    var desc by remember(submission.id) { mutableStateOf(submission.description) }
    var category by remember(submission.id) { mutableStateOf(submission.category) }
    var university by remember(submission.id) { mutableStateOf(submission.university.ifBlank { "ALL" }) }
    var course by remember(submission.id) { mutableStateOf(submission.course.ifBlank { "ALL" }) }
    var yearLevel by remember(submission.id) { mutableIntStateOf(submission.yearLevel) }
    var courseCode by remember(submission.id) {
        mutableStateOf(LibraryOrganizationHelper.normalizeModuleCode(submission.courseCode).ifBlank { "ALL" })
    }
    var adminNote by remember(submission.id) { mutableStateOf("") }

    val uniOptions = remember(programs) { CatalogLookupHelper.buildUniversityOptions(programs) }
    val courseOptions = remember(programs, university) { CatalogLookupHelper.buildCourseOptions(programs, university) }
    val yearOptions = remember(programs, university, course) { CatalogLookupHelper.buildYearOptions(programs, university, course) }
    val moduleOptions = remember(programs, catalogEntries, university, course, yearLevel, submission.courseCode) {
        CatalogLookupHelper.buildModuleOptions(
            programs = programs,
            catalogEntries = catalogEntries,
            extraCodes = listOf(submission.courseCode),
            selectedUniversity = university,
            selectedCourse = course,
            selectedYear = yearLevel
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(AppRadii.xl),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 580.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Assign & Publish PDF", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                SearchablePickerField(
                    label = "University",
                    selectedValue = university,
                    options = uniOptions,
                    onSelected = {
                        university = it.value
                        course = "ALL"
                        yearLevel = 0
                        courseCode = "ALL"
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchablePickerField(
                        label = "Course",
                        selectedValue = course,
                        options = courseOptions,
                        onSelected = {
                            course = it.value
                            yearLevel = 0
                            courseCode = "ALL"
                        },
                        modifier = Modifier.weight(1.3f)
                    )
                    SearchablePickerField(
                        label = "Year",
                        selectedValue = yearLevel.toString(),
                        options = yearOptions,
                        onSelected = {
                            yearLevel = it.value.toIntOrNull() ?: 0
                            courseCode = "ALL"
                        },
                        modifier = Modifier.weight(0.9f)
                    )
                }
                SearchablePickerField(
                    label = "Module / Subject",
                    selectedValue = courseCode,
                    options = moduleOptions,
                    onSelected = { courseCode = it.value }
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LibraryDocumentEntity.ALL_CATEGORIES) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat, fontSize = 11.sp) })
                    }
                }
                OutlinedTextField(
                    value = adminNote,
                    onValueChange = { adminNote = it.take(200) },
                    label = { Text("Thank-you note to student (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = title.isNotBlank(),
                        onClick = {
                            onConfirm(
                                title,
                                desc,
                                category,
                                university,
                                course,
                                yearLevel,
                                if (courseCode == "ALL") "" else courseCode,
                                adminNote
                            )
                        },
                        modifier = Modifier.testTag("admin_approve_submission_confirm")
                    ) {
                        Text("Publish to Library")
                    }
                }
            }
        }
    }
}
