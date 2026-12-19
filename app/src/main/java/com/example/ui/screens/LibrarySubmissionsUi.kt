package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.clip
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
import com.example.data.model.UserProfile
import com.example.media.LibraryPdfManager
import com.example.ui.components.CatalogLookupHelper
import com.example.ui.components.SearchablePickerField
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun SubmitLibraryPdfDialog(
    doc: LibraryDocumentEntity,
    profile: UserProfile,
    programs: List<ProgramEntity>,
    onSubmitted: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val catalogEntries = remember(context) {
        runCatching { UniversityTimetablesCatalog.getAllEntries(context) }.getOrDefault(emptyList())
    }
    val initialUni = remember(profile.university) {
        val abbr = UniversityTimetablesCatalog.getUniversityAbbreviation(profile.university)
        if (abbr.isNotBlank()) abbr else "ALL"
    }
    val initialCourse = remember(profile.stream, programs) {
        programs.firstOrNull { it.stream.equals(profile.stream, true) }?.course?.trim()?.uppercase()
            ?: "ALL"
    }
    val initialYear = remember(profile.stream, programs) {
        programs.firstOrNull { it.stream.equals(profile.stream, true) }?.yearLevel ?: 0
    }

    var title by remember(doc.id) { mutableStateOf(doc.title) }
    var description by remember(doc.id) { mutableStateOf(doc.description) }
    var category by remember(doc.id) { mutableStateOf(doc.category) }
    var university by remember(doc.id) { mutableStateOf(initialUni) }
    var course by remember(doc.id) { mutableStateOf(initialCourse) }
    var yearLevel by remember(doc.id) { mutableIntStateOf(initialYear) }
    var courseCode by remember(doc.id) {
        mutableStateOf(LibraryOrganizationHelper.normalizeModuleCode(doc.courseCode).ifBlank { "ALL" })
    }
    var copyrightConfirmed by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fileSize = remember(doc.localFilePath, doc.fileSizeBytes) {
        val f = File(doc.localFilePath)
        if (f.exists()) f.length() else doc.fileSizeBytes
    }
    val isTooLarge = fileSize > LibraryPdfManager.MAX_SUBMISSION_PDF_BYTES

    val uniOptions = remember(programs) { CatalogLookupHelper.buildUniversityOptions(programs) }
    val courseOptions = remember(programs, university) {
        CatalogLookupHelper.buildCourseOptions(programs, university)
    }
    val yearOptions = remember(programs, university, course) {
        CatalogLookupHelper.buildYearOptions(programs, university, course)
    }
    val moduleOptions = remember(programs, catalogEntries, university, course, yearLevel, doc.courseCode) {
        CatalogLookupHelper.buildModuleOptions(
            programs = programs,
            catalogEntries = catalogEntries,
            extraCodes = listOf(doc.courseCode),
            selectedUniversity = university,
            selectedCourse = course,
            selectedYear = yearLevel
        )
    }

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = palette.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Submit to Shared Library",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(enabled = !isSubmitting, onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Text(
                    text = "Admin reviews submissions before publishing. Your personal copy stays offline on this device. Max 10 MB PDF.",
                    fontSize = 11.sp,
                    color = palette.textSecondary
                )

                Surface(
                    color = (if (isTooLarge) MaterialTheme.colorScheme.error else palette.primary).copy(alpha = 0.1f),
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isTooLarge) Icons.Rounded.ErrorOutline else Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            tint = if (isTooLarge) MaterialTheme.colorScheme.error else palette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isTooLarge) {
                                "File is ${LibraryPdfManager.formatFileSize(fileSize)} — exceeds the 10 MB submission limit."
                            } else {
                                "Size: ${LibraryPdfManager.formatFileSize(fileSize)} (ready to submit)"
                            },
                            fontSize = 12.sp,
                            color = if (isTooLarge) MaterialTheme.colorScheme.error else palette.textPrimary
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Document Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("submit_pdf_title_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Short description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SearchablePickerField(
                    label = "University",
                    selectedValue = university,
                    options = uniOptions,
                    onSelected = { opt ->
                        university = opt.value
                        course = "ALL"
                        yearLevel = 0
                        courseCode = "ALL"
                    },
                    testTag = "submit_pdf_university_picker"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchablePickerField(
                        label = "Course / Programme",
                        selectedValue = course,
                        options = courseOptions,
                        onSelected = { opt ->
                            course = opt.value
                            yearLevel = 0
                            courseCode = "ALL"
                        },
                        testTag = "submit_pdf_course_picker",
                        modifier = Modifier.weight(1.35f)
                    )
                    SearchablePickerField(
                        label = "Year",
                        selectedValue = yearLevel.toString(),
                        options = yearOptions,
                        onSelected = { opt ->
                            yearLevel = opt.value.toIntOrNull() ?: 0
                            courseCode = "ALL"
                        },
                        testTag = "submit_pdf_year_picker",
                        modifier = Modifier.weight(0.85f)
                    )
                }

                SearchablePickerField(
                    label = "Module / Subject",
                    selectedValue = courseCode,
                    options = moduleOptions,
                    onSelected = { opt -> courseCode = opt.value },
                    testTag = "submit_pdf_module_picker"
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LibraryDocumentEntity.ALL_CATEGORIES) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, fontSize = 11.sp) }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AppRadii.sm))
                        .clickable { copyrightConfirmed = !copyrightConfirmed }
                        .padding(vertical = 2.dp)
                ) {
                    Checkbox(
                        checked = copyrightConfirmed,
                        onCheckedChange = { copyrightConfirmed = it },
                        modifier = Modifier.testTag("submit_pdf_copyright_checkbox")
                    )
                    Text(
                        text = "I own this document or have permission to share it with students.",
                        fontSize = 12.sp,
                        color = palette.textPrimary
                    )
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(enabled = !isSubmitting, onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = !isSubmitting && !isTooLarge && profile.isLoggedIn &&
                            title.isNotBlank() && copyrightConfirmed,
                        onClick = {
                            val localFile = File(doc.localFilePath)
                            if (!localFile.exists()) {
                                errorMsg = "Local PDF file could not be found."
                                return@Button
                            }
                            scope.launch {
                                isSubmitting = true
                                errorMsg = null
                                LibrarySubmissionsCloudSync.submitLibraryPdf(
                                    accessToken = profile.accessToken,
                                    userId = profile.authUserId,
                                    submitterName = profile.name.ifBlank { profile.email },
                                    localFile = localFile,
                                    title = title,
                                    description = description,
                                    category = category,
                                    university = university,
                                    course = course,
                                    yearLevel = yearLevel,
                                    courseCode = if (courseCode == "ALL") "" else courseCode,
                                    copyrightConfirmed = copyrightConfirmed
                                ).onSuccess {
                                    onSubmitted("Submitted for admin review! You can track status under My Submissions.")
                                }.onFailure { err ->
                                    errorMsg = err.message ?: "Could not submit PDF."
                                }
                                isSubmitting = false
                            }
                        },
                        modifier = Modifier.testTag("submit_pdf_confirm_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (isSubmitting) "Submitting..." else "Submit for Review")
                    }
                }
            }
        }
    }
}

@Composable
fun MySubmissionsCard(
    submissions: List<CloudLibrarySubmissionRow>,
    isLoading: Boolean,
    subjectNameByCode: Map<String, String>,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    var expanded by remember { mutableStateOf(false) }

    val pendingCount = submissions.count { it.status == CloudLibrarySubmissionRow.STATUS_PENDING }

    Card(
        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
        border = BorderStroke(1.dp, palette.cardBorder),
        shape = RoundedCornerShape(AppRadii.lg),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Outbox, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "My Submissions (${submissions.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = palette.textPrimary
                    )
                    if (pendingCount > 0) {
                        Text(
                            text = "$pendingCount awaiting admin review",
                            fontSize = 11.sp,
                            color = AppStatusColors.Warning
                        )
                    }
                }
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh submissions", modifier = Modifier.size(18.dp))
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = palette.textSecondary
                )
            }

            if (expanded) {
                HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.6f))
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    submissions.forEach { sub ->
                        val (badgeText, badgeColor) = when (sub.status) {
                            CloudLibrarySubmissionRow.STATUS_APPROVED -> "Approved" to AppStatusColors.Success
                            CloudLibrarySubmissionRow.STATUS_REJECTED -> "Rejected" to MaterialTheme.colorScheme.error
                            else -> "Pending" to AppStatusColors.Warning
                        }
                        Surface(
                            color = palette.surfaceVariant.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(AppRadii.sm),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = sub.title,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = badgeColor.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(AppRadii.xs)
                                    ) {
                                        Text(
                                            text = badgeText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                val modLabel = LibraryOrganizationHelper.formatModuleLabel(sub.courseCode, subjectNameByCode)
                                Text(
                                    text = listOfNotNull(
                                        sub.category,
                                        modLabel.takeIf { it.isNotBlank() },
                                        LibraryPdfManager.formatFileSize(sub.fileSizeBytes)
                                    ).joinToString(" • "),
                                    fontSize = 11.sp,
                                    color = palette.textSecondary
                                )
                                if (sub.adminNote.isNotBlank()) {
                                    Text(
                                        text = "Admin note: ${sub.adminNote}",
                                        fontSize = 11.sp,
                                        color = badgeColor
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
