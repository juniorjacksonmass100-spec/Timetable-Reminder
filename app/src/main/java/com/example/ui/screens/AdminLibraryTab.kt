package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.cloud.CloudLibraryDocumentRow
import com.example.cloud.WorkspaceCloudSync
import com.example.data.UniversityTimetablesCatalog
import com.example.data.model.LibraryDocumentEntity
import com.example.data.model.ProgramEntity
import com.example.media.LibraryPdfManager
import com.example.media.PdfImportResult
import com.example.ui.components.CatalogLookupHelper
import com.example.ui.components.CatalogPickerOption
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.SearchablePickerField
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.launch
import java.io.File

/**
 * Admin portal tab for uploading, tagging, listing, and removing shared study PDFs.
 * Stores binaries in Supabase Storage bucket `library-pdfs` and metadata in `public.library_documents`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminLibraryTab(
    adminToken: String,
    programs: List<ProgramEntity> = emptyList(),
    onStatusMessage: (String) -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<CloudLibraryDocumentRow>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var isUploading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedName by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(LibraryDocumentEntity.CATEGORY_NOTES) }
    var university by remember { mutableStateOf("ALL") }
    var course by remember { mutableStateOf("ALL") }
    var yearLevel by remember { mutableIntStateOf(0) }
    var courseCode by remember { mutableStateOf("ALL") }
    var useCustomModuleCode by remember { mutableStateOf(false) }
    var customModuleCode by remember { mutableStateOf("") }
    var docPendingDelete by remember { mutableStateOf<CloudLibraryDocumentRow?>(null) }

    val catalogEntries = remember(context) {
        runCatching { UniversityTimetablesCatalog.getAllEntries(context) }.getOrDefault(emptyList())
    }
    val allSubjectNames = remember(catalogEntries) {
        CatalogLookupHelper.buildAllSubjectNameMap(catalogEntries)
    }

    val universityOptions = remember(programs) {
        CatalogLookupHelper.buildUniversityOptions(programs)
    }

    val courseOptions = remember(programs, university) {
        CatalogLookupHelper.buildCourseOptions(programs, university)
    }

    val yearOptions = remember(programs, university, course) {
        CatalogLookupHelper.buildYearOptions(programs, university, course)
    }

    val moduleOptions = remember(programs, catalogEntries, items, university, course, yearLevel) {
        CatalogLookupHelper.buildModuleOptions(
            programs = programs,
            catalogEntries = catalogEntries,
            extraCodes = items.map { it.courseCode },
            selectedUniversity = university,
            selectedCourse = course,
            selectedYear = yearLevel
        )
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            val clean = LibraryPdfManager.cleanTitleFromFilename(
                LibraryPdfManager.resolveDisplayName(context, uri)
            )
            pickedName = clean
            if (title.isBlank()) title = clean
        }
    }

    fun loadDocs() {
        if (adminToken.isBlank()) return
        scope.launch {
            isLoading = true
            loadError = null
            WorkspaceCloudSync.fetchLibraryCatalog(accessToken = adminToken, includeInactive = true)
                .onSuccess { items = it }
                .onFailure { loadError = it.message ?: "Could not load library catalog." }
            isLoading = false
        }
    }

    LaunchedEffect(adminToken) {
        loadDocs()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                border = BorderStroke(1.dp, palette.cardBorder),
                shape = RoundedCornerShape(AppRadii.lg),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Upload Shared Study PDF",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Only upload materials you own or have permission to share.",
                        fontSize = 11.sp,
                        color = AppStatusColors.Warning
                    )
                    OutlinedButton(
                        onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth().testTag("admin_library_pick_pdf")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (pickedName.isNotBlank()) "Selected: $pickedName" else "Choose PDF (max 50 MB)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Short description (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    // Searchable full-name pickers for University, Course, Year, and Module
                    SearchablePickerField(
                        label = "University",
                        selectedValue = university,
                        options = universityOptions,
                        searchPlaceholder = "Search university code or name...",
                        onSelected = { opt ->
                            university = opt.value
                            course = "ALL"
                            yearLevel = 0
                            courseCode = "ALL"
                        },
                        testTag = "admin_library_university_dropdown"
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchablePickerField(
                            label = "Course / Programme",
                            selectedValue = course,
                            options = courseOptions,
                            searchPlaceholder = "Search course code or name...",
                            onSelected = { opt ->
                                course = opt.value
                                yearLevel = 0
                                courseCode = "ALL"
                            },
                            testTag = "admin_library_course_dropdown",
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
                            testTag = "admin_library_year_dropdown",
                            modifier = Modifier.weight(0.85f)
                        )
                    }

                    if (!useCustomModuleCode) {
                        SearchablePickerField(
                            label = "Module / Subject",
                            selectedValue = courseCode,
                            options = moduleOptions,
                            searchPlaceholder = "Search module code or subject name...",
                            customActionLabel = "Enter custom module code...",
                            onCustomAction = { useCustomModuleCode = true },
                            onSelected = { opt -> courseCode = opt.value },
                            testTag = "admin_library_module_dropdown"
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = customModuleCode,
                                onValueChange = { customModuleCode = it.uppercase().take(20) },
                                label = { Text("Custom Module Code") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                useCustomModuleCode = false
                                customModuleCode = ""
                            }) {
                                Text("Search")
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LibraryDocumentEntity.ALL_CATEGORIES) { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat, fontSize = 11.sp) }
                            )
                        }
                    }
                    Button(
                        enabled = !isUploading && pickedUri != null && title.isNotBlank(),
                        onClick = {
                            val uri = pickedUri ?: return@Button
                            scope.launch {
                                isUploading = true
                                val importRes = LibraryPdfManager.readPdfBytesSafely(context, uri)
                                when (importRes) {
                                    is PdfImportResult.Failure -> {
                                        onStatusMessage("Invalid or oversized PDF (${importRes.reason.name}).")
                                    }
                                    is PdfImportResult.Success -> {
                                        val tmpFile = File(importRes.filePath)
                                        val effectiveModuleCode = if (useCustomModuleCode) {
                                            customModuleCode.trim().uppercase()
                                        } else {
                                            if (courseCode == "ALL") "" else courseCode
                                        }
                                        val uploadRes = WorkspaceCloudSync.adminUploadLibraryPdf(
                                            adminToken = adminToken,
                                            localFile = tmpFile,
                                            title = title,
                                            description = description,
                                            category = category,
                                            university = university.ifBlank { "ALL" },
                                            campus = "ALL",
                                            course = course.ifBlank { "ALL" },
                                            yearLevel = yearLevel,
                                            courseCode = effectiveModuleCode
                                        )
                                        LibraryPdfManager.deleteOwnedPdfFile(context, importRes.filePath)
                                        uploadRes.onSuccess {
                                            onStatusMessage("PDF uploaded to Library.")
                                            pickedUri = null
                                            pickedName = ""
                                            title = ""
                                            description = ""
                                            courseCode = "ALL"
                                            customModuleCode = ""
                                            useCustomModuleCode = false
                                            loadDocs()
                                        }.onFailure { err ->
                                            onStatusMessage(err.message ?: "Upload failed.")
                                        }
                                    }
                                }
                                isUploading = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("admin_library_upload_button")
                    ) {
                        if (isUploading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (isUploading) "Uploading..." else "Publish PDF")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Uploaded PDFs (${items.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = palette.textPrimary
                )
                IconButton(onClick = { loadDocs() }, enabled = !isLoading) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh library", tint = palette.primary)
                }
            }
        }

        if (loadError != null) {
            item {
                Text(loadError.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
        } else if (isLoading && items.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.primary)
                }
            }
        } else {
            items(items, key = { it.id }) { doc ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
                    border = BorderStroke(1.dp, palette.cardBorder),
                    shape = RoundedCornerShape(AppRadii.md),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = palette.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(doc.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val modLabel = LibraryOrganizationHelper.formatModuleLabel(doc.courseCode, allSubjectNames)
                            Text(
                                text = listOfNotNull(
                                    doc.category,
                                    "${doc.university}/${doc.course}",
                                    modLabel.takeIf { it.isNotBlank() },
                                    LibraryPdfManager.formatFileSize(doc.fileSizeBytes)
                                ).joinToString(" • "),
                                fontSize = 11.sp,
                                color = palette.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { docPendingDelete = doc }
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete PDF", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    val pendingDelete = docPendingDelete
    if (pendingDelete != null) {
        ConfirmDeleteDialog(
            title = "Delete Shared PDF?",
            body = "Remove \"${pendingDelete.title}\" from the shared student library catalog?",
            confirmTestTag = "admin_library_delete_confirm_button",
            onConfirm = {
                docPendingDelete = null
                scope.launch {
                    WorkspaceCloudSync.adminDeleteLibraryDocument(adminToken, pendingDelete.id, pendingDelete.storagePath)
                        .onSuccess {
                            onStatusMessage("Removed '${pendingDelete.title}'.")
                            loadDocs()
                        }
                        .onFailure { onStatusMessage(it.message ?: "Delete failed.") }
                }
            },
            onDismiss = { docPendingDelete = null }
        )
    }
}
