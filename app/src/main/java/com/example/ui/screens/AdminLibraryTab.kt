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
import com.example.ui.components.ConfirmDeleteDialog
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

    var uniMenuExpanded by remember { mutableStateOf(false) }
    var courseMenuExpanded by remember { mutableStateOf(false) }
    var yearMenuExpanded by remember { mutableStateOf(false) }
    var moduleMenuExpanded by remember { mutableStateOf(false) }

    val catalogEntries = remember(context) {
        runCatching { UniversityTimetablesCatalog.getAllEntries(context) }.getOrDefault(emptyList())
    }

    val universityOptions = remember(programs) {
        val codes = programs
            .map { UniversityTimetablesCatalog.getUniversityAbbreviation(it.university) }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        listOf("ALL" to "ALL — All Universities") + codes.map { code ->
            val full = UniversityTimetablesCatalog.getUniversityFullName(code)
            code to if (full.isNotBlank() && !full.equals(code, ignoreCase = true)) "$code — $full" else code
        }
    }

    val courseOptions = remember(programs, university) {
        val matchingPrograms = if (university == "ALL") programs else programs.filter {
            UniversityTimetablesCatalog.getUniversityAbbreviation(it.university).equals(university, ignoreCase = true)
        }
        val map = linkedMapOf<String, String>()
        matchingPrograms.sortedBy { it.course.uppercase() }.forEach { prog ->
            val code = prog.course.trim().uppercase()
            if (code.isNotBlank() && !map.containsKey(code)) {
                val label = if (prog.courseName.isNotBlank() && !prog.courseName.equals(code, ignoreCase = true)) {
                    "$code — ${prog.courseName}"
                } else code
                map[code] = label
            }
        }
        listOf("ALL" to "ALL — All Courses") + map.entries.map { it.key to it.value }
    }

    val yearOptions = remember(programs, university, course) {
        val matching = programs.filter { prog ->
            val uniMatch = university == "ALL" ||
                UniversityTimetablesCatalog.getUniversityAbbreviation(prog.university).equals(university, ignoreCase = true)
            val courseMatch = course == "ALL" || prog.course.trim().equals(course, ignoreCase = true)
            uniMatch && courseMatch
        }
        val years = matching.map { it.yearLevel }.filter { it in 1..6 }.distinct().sorted()
            .ifEmpty { (1..6).toList() }
        listOf(0 to "ALL — All Years") + years.map { it to "Year $it" }
    }

    val moduleOptions = remember(programs, catalogEntries, items, university, course, yearLevel) {
        val matchingStreams = programs.filter { prog ->
            val uniMatch = university == "ALL" ||
                UniversityTimetablesCatalog.getUniversityAbbreviation(prog.university).equals(university, ignoreCase = true)
            val courseMatch = course == "ALL" || prog.course.trim().equals(course, ignoreCase = true)
            val yearMatch = yearLevel == 0 || prog.yearLevel == yearLevel
            uniMatch && courseMatch && yearMatch
        }.map { it.stream.trim().uppercase() }.toSet()

        val nameByCode = linkedMapOf<String, String>()
        catalogEntries.forEach { entry ->
            val streamMatches = (university == "ALL" && course == "ALL" && yearLevel == 0) ||
                matchingStreams.contains(entry.stream.trim().uppercase())
            if (!streamMatches) return@forEach
            val code = LibraryOrganizationHelper.normalizeModuleCode(entry.courseCode)
            if (code.isBlank()) return@forEach
            val cleanedName = entry.courseName.trim().replace(Regex("""^\[[^\]]+\]\s*"""), "").trim()
            if (!nameByCode.containsKey(code)) {
                nameByCode[code] = if (cleanedName.isNotBlank() && !cleanedName.equals(code, ignoreCase = true)) {
                    cleanedName
                } else ""
            }
        }
        items.forEach { doc ->
            val uniMatch = university == "ALL" || doc.university.equals("ALL", true) || doc.university.equals(university, true)
            val courseMatch = course == "ALL" || doc.course.equals("ALL", true) || doc.course.equals(course, true)
            if (uniMatch && courseMatch) {
                val code = LibraryOrganizationHelper.normalizeModuleCode(doc.courseCode)
                if (code.isNotBlank() && !nameByCode.containsKey(code)) {
                    nameByCode[code] = ""
                }
            }
        }
        val sorted = nameByCode.entries.sortedBy { it.key }.map { (code, name) ->
            code to LibraryOrganizationHelper.formatModuleLabel(code, if (name.isNotBlank()) mapOf(code to name) else emptyMap())
        }
        listOf("ALL" to "ALL — General / Any Module") + sorted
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
                    // Cascading dropdown pickers for University, Course, Year, and Module
                    ExposedDropdownMenuBox(
                        expanded = uniMenuExpanded,
                        onExpandedChange = { uniMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = universityOptions.firstOrNull { it.first == university }?.second ?: university,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("University") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = uniMenuExpanded) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                                .testTag("admin_library_university_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = uniMenuExpanded,
                            onDismissRequest = { uniMenuExpanded = false }
                        ) {
                            universityOptions.forEach { (code, label) ->
                                DropdownMenuItem(
                                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    onClick = {
                                        university = code
                                        course = "ALL"
                                        yearLevel = 0
                                        courseCode = "ALL"
                                        uniMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExposedDropdownMenuBox(
                            expanded = courseMenuExpanded,
                            onExpandedChange = { courseMenuExpanded = it },
                            modifier = Modifier.weight(1.3f)
                        ) {
                            OutlinedTextField(
                                value = if (course == "ALL") "ALL" else course,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Course") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = courseMenuExpanded) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor()
                                    .testTag("admin_library_course_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = courseMenuExpanded,
                                onDismissRequest = { courseMenuExpanded = false }
                            ) {
                                courseOptions.forEach { (code, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                        onClick = {
                                            course = code
                                            yearLevel = 0
                                            courseCode = "ALL"
                                            courseMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        ExposedDropdownMenuBox(
                            expanded = yearMenuExpanded,
                            onExpandedChange = { yearMenuExpanded = it },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = if (yearLevel == 0) "ALL" else "Year $yearLevel",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Year") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = yearMenuExpanded) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor()
                                    .testTag("admin_library_year_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = yearMenuExpanded,
                                onDismissRequest = { yearMenuExpanded = false }
                            ) {
                                yearOptions.forEach { (yr, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            yearLevel = yr
                                            courseCode = "ALL"
                                            yearMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (!useCustomModuleCode) {
                        ExposedDropdownMenuBox(
                            expanded = moduleMenuExpanded,
                            onExpandedChange = { moduleMenuExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = moduleOptions.firstOrNull { it.first == courseCode }?.second ?: courseCode,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Module / Subject") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = moduleMenuExpanded) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor()
                                    .testTag("admin_library_module_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = moduleMenuExpanded,
                                onDismissRequest = { moduleMenuExpanded = false }
                            ) {
                                moduleOptions.forEach { (code, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                        onClick = {
                                            courseCode = code
                                            moduleMenuExpanded = false
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "+ Enter custom module code...",
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.primary
                                        )
                                    },
                                    onClick = {
                                        useCustomModuleCode = true
                                        moduleMenuExpanded = false
                                    }
                                )
                            }
                        }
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
                                Text("List")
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
                            Text(
                                text = "${doc.category} • ${doc.university}/${doc.course} • ${LibraryPdfManager.formatFileSize(doc.fileSizeBytes)}",
                                fontSize = 11.sp,
                                color = palette.textSecondary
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
