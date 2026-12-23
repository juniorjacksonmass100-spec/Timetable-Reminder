package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.MenuBook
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cloud.CloudLibraryDocumentRow
import com.example.cloud.CloudLibrarySubmissionRow
import com.example.cloud.LibrarySubmissionsCloudSync
import com.example.data.UniversityTimetablesCatalog
import com.example.data.model.LibraryDocumentEntity
import com.example.data.model.TimetableItem
import com.example.i18n.LocalAppStrings
import com.example.media.LibraryPdfManager
import com.example.media.ReminderMediaManager
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.CatalogLookupHelper
import com.example.ui.components.LocalBottomNavPadding
import com.example.ui.components.PdfViewerDialog
import com.example.ui.components.ScreenBackHeader
import com.example.ui.components.SearchablePickerDialog
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.launch

/**
 * Pure helper to derive normalized course module labels from the student's timetable,
 * saved local documents, and shared cloud library catalog.
 */
object LibraryOrganizationHelper {
    const val ALL_MODULES = "ALL"

    fun normalizeModuleCode(raw: String): String =
        raw.trim().uppercase().replace(Regex("\\s+"), " ")

    fun extractModuleCodes(
        timetables: List<TimetableItem>,
        localDocs: List<LibraryDocumentEntity>,
        cloudDocs: List<CloudLibraryDocumentRow>
    ): List<String> {
        val ordered = linkedSetOf<String>()
        timetables
            .map { normalizeModuleCode(it.courseCode.ifBlank { it.courseName }) }
            .filter { it.isNotBlank() }
            .sorted()
            .forEach { ordered.add(it) }
        localDocs
            .map { normalizeModuleCode(it.courseCode) }
            .filter { it.isNotBlank() }
            .sorted()
            .forEach { ordered.add(it) }
        cloudDocs
            .map { normalizeModuleCode(it.courseCode) }
            .filter { it.isNotBlank() }
            .sorted()
            .forEach { ordered.add(it) }
        return ordered.toList()
    }

    private val BRACKETED_DATE_PREFIX = Regex("""^\[[^\]]+\]\s*""")

    /**
     * Builds a lookup map from normalized course code -> clean subject name
     * using the student's enrolled timetable rows. Codes without a distinct name are omitted.
     */
    fun buildSubjectNameMap(timetables: List<TimetableItem>): Map<String, String> {
        val map = linkedMapOf<String, String>()
        timetables.forEach { item ->
            val code = normalizeModuleCode(item.courseCode)
            if (code.isBlank() || map.containsKey(code)) return@forEach
            val cleanedName = item.courseName
                .trim()
                .replace(BRACKETED_DATE_PREFIX, "")
                .trim()
            if (cleanedName.isNotBlank() && !cleanedName.equals(code, ignoreCase = true)) {
                map[code] = cleanedName
            }
        }
        return map
    }

    /**
     * Formats a module label as `"CODE • Subject Name"` when a name exists in the database,
     * falling back to code-only (`"CODE"`) when no subject name data is available.
     */
    fun formatModuleLabel(rawCode: String, subjectNameByCode: Map<String, String>): String {
        val code = normalizeModuleCode(rawCode)
        if (code.isBlank()) return ""
        val name = subjectNameByCode[code]?.trim().orEmpty()
        return if (name.isNotBlank() && !name.equals(code, ignoreCase = true)) {
            "$code • $name"
        } else {
            code
        }
    }

    fun filterModuleDocs(
        localDocs: List<LibraryDocumentEntity>,
        selectedModule: String,
        selectedCategory: String,
        query: String
    ): List<LibraryDocumentEntity> {
        val normMod = normalizeModuleCode(selectedModule)
        val q = query.trim().lowercase()
        return localDocs.filter { doc ->
            val hasModule = normalizeModuleCode(doc.courseCode).isNotBlank()
            val modOk = hasModule && (normMod == ALL_MODULES || normalizeModuleCode(doc.courseCode) == normMod)
            val catOk = selectedCategory == "ALL" || doc.category.equals(selectedCategory, ignoreCase = true)
            val qOk = q.isEmpty() ||
                doc.title.lowercase().contains(q) ||
                doc.courseCode.lowercase().contains(q) ||
                doc.description.lowercase().contains(q)
            modOk && catOk && qOk
        }
    }

    fun filterPersonalDocs(
        localDocs: List<LibraryDocumentEntity>,
        selectedCategory: String,
        query: String
    ): List<LibraryDocumentEntity> {
        val q = query.trim().lowercase()
        return localDocs.filter { doc ->
            val isPersonal = normalizeModuleCode(doc.courseCode).isBlank() &&
                doc.source == LibraryDocumentEntity.SOURCE_LOCAL
            val catOk = selectedCategory == "ALL" || doc.category.equals(selectedCategory, ignoreCase = true)
            val qOk = q.isEmpty() ||
                doc.title.lowercase().contains(q) ||
                doc.description.lowercase().contains(q)
            isPersonal && catOk && qOk
        }
    }

    fun sortLocalDocs(
        docs: List<LibraryDocumentEntity>,
        sort: LibrarySortOption
    ): List<LibraryDocumentEntity> = when (sort) {
        LibrarySortOption.NEWEST -> docs.sortedByDescending { it.createdAtMillis }
        LibrarySortOption.OLDEST -> docs.sortedBy { it.createdAtMillis }
        LibrarySortOption.TITLE_AZ -> docs.sortedBy { it.title.lowercase() }
        LibrarySortOption.COURSE -> docs.sortedWith(compareBy({ it.courseCode.lowercase() }, { it.title.lowercase() }))
        LibrarySortOption.SIZE_DESC -> docs.sortedByDescending { it.fileSizeBytes }
    }

    fun sortCloudDocs(
        docs: List<CloudLibraryDocumentRow>,
        sort: LibrarySortOption
    ): List<CloudLibraryDocumentRow> = when (sort) {
        LibrarySortOption.NEWEST -> docs.sortedByDescending { it.createdAtIso }
        LibrarySortOption.OLDEST -> docs.sortedBy { it.createdAtIso }
        LibrarySortOption.TITLE_AZ -> docs.sortedBy { it.title.lowercase() }
        LibrarySortOption.COURSE -> docs.sortedWith(compareBy({ it.courseCode.lowercase() }, { it.title.lowercase() }))
        LibrarySortOption.SIZE_DESC -> docs.sortedByDescending { it.fileSizeBytes }
    }
}

enum class LibrarySortOption(val labelEn: String, val labelSw: String) {
    NEWEST("Newest", "Mpya Zaidi"),
    OLDEST("Oldest", "Za Zamani"),
    TITLE_AZ("Title (A–Z)", "Kichwa (A–Z)"),
    COURSE("Course", "Somo"),
    SIZE_DESC("File Size", "Ukubwa wa Faili")
}

@Composable
fun LibraryScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val bottomNavPadding = LocalBottomNavPadding.current

    val scope = rememberCoroutineScope()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val programs by viewModel.allPrograms.collectAsStateWithLifecycle()
    val timetables by viewModel.allTimetables.collectAsStateWithLifecycle()
    val localDocs by viewModel.allLibraryDocuments.collectAsStateWithLifecycle()
    val cloudCatalog by viewModel.cloudLibraryCatalog.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingLibrary.collectAsStateWithLifecycle()
    val downloadingIds by viewModel.downloadingDocIds.collectAsStateWithLifecycle()
    val catalogOffline by viewModel.libraryCatalogOffline.collectAsStateWithLifecycle()

    val catalogEntries = remember(context) {
        runCatching { UniversityTimetablesCatalog.getAllEntries(context) }.getOrDefault(emptyList())
    }

    // iPhone Notes-style 3-stage flow: Folders (null) -> Grouped Document List -> Full-Screen PdfViewerDialog
    var activeFolderKey by remember { mutableStateOf<String?>(null) }
    // 0 = Course Modules, 1 = Personal Library, 2 = Admin Catalog (shared downloads), 3 = Bookmarks, 4 = All Local
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedModule by remember { mutableStateOf(LibraryOrganizationHelper.ALL_MODULES) }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var sortOption by remember { mutableStateOf(LibrarySortOption.NEWEST) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showModulePickerDialog by remember { mutableStateOf(false) }
    val libHaptics = com.example.ui.theme.rememberAppHaptics()

    BackHandler(enabled = activeFolderKey != null) {
        libHaptics.back()
        activeFolderKey = null
        searchQuery = ""
        selectedCategory = "ALL"
        selectedModule = LibraryOrganizationHelper.ALL_MODULES
    }

    var activeViewerDoc by remember { mutableStateOf<LibraryDocumentEntity?>(null) }
    var docPendingDelete by remember { mutableStateOf<LibraryDocumentEntity?>(null) }
    var docPendingEdit by remember { mutableStateOf<LibraryDocumentEntity?>(null) }
    var docPendingSubmit by remember { mutableStateOf<LibraryDocumentEntity?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    var mySubmissions by remember { mutableStateOf<List<CloudLibrarySubmissionRow>>(emptyList()) }
    var isLoadingSubmissions by remember { mutableStateOf(false) }

    fun refreshMySubmissions() {
        if (!profile.isLoggedIn || profile.accessToken.isBlank() || profile.authUserId.isBlank()) return
        scope.launch {
            isLoadingSubmissions = true
            LibrarySubmissionsCloudSync.fetchMySubmissions(profile.accessToken, profile.authUserId)
                .onSuccess { mySubmissions = it }
            isLoadingSubmissions = false
        }
    }

    // Pending import metadata dialog state
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingTitle by remember { mutableStateOf("") }
    var pendingCategory by remember { mutableStateOf(LibraryDocumentEntity.CATEGORY_NOTES) }
    var pendingCourseCode by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }

    val subjectNameByCode = remember(timetables, catalogEntries) {
        val fromCatalog = CatalogLookupHelper.buildAllSubjectNameMap(catalogEntries)
        val fromUser = LibraryOrganizationHelper.buildSubjectNameMap(timetables)
        fromCatalog + fromUser
    }
    val moduleCodes = remember(timetables, localDocs, cloudCatalog) {
        LibraryOrganizationHelper.extractModuleCodes(timetables, localDocs, cloudCatalog)
    }
    val searchableModuleOptions = remember(programs, catalogEntries, moduleCodes) {
        CatalogLookupHelper.buildModuleOptions(
            programs = programs,
            catalogEntries = catalogEntries,
            extraCodes = moduleCodes,
            selectedUniversity = "ALL",
            selectedCourse = "ALL",
            selectedYear = 0,
            allLabel = strings.libraryAllModules
        )
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val rawName = ReminderMediaManager.getDisplayName(context, uri, "Study Document.pdf")
            pendingTitle = rawName.substringBeforeLast('.').ifBlank { "Study Document" }
            pendingCategory = LibraryDocumentEntity.CATEGORY_NOTES
            pendingCourseCode = when {
                selectedTab == 0 && selectedModule != LibraryOrganizationHelper.ALL_MODULES -> selectedModule
                else -> ""
            }
            pendingImportUri = uri
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshAdminLibraryCatalog()
    }

    LaunchedEffect(profile.isLoggedIn, profile.authUserId) {
        if (profile.isLoggedIn && profile.authUserId.isNotBlank()) {
            refreshMySubmissions()
        }
    }

    val localById = remember(localDocs) { localDocs.associateBy { it.id } }

    val moduleDocsCount = remember(localDocs) {
        localDocs.count { LibraryOrganizationHelper.normalizeModuleCode(it.courseCode).isNotBlank() }
    }
    val personalDocsCount = remember(localDocs) {
        localDocs.count {
            LibraryOrganizationHelper.normalizeModuleCode(it.courseCode).isBlank() &&
                it.source == LibraryDocumentEntity.SOURCE_LOCAL
        }
    }

    val filteredModuleDocs = remember(localDocs, selectedModule, selectedCategory, searchQuery, sortOption) {
        LibraryOrganizationHelper.sortLocalDocs(
            LibraryOrganizationHelper.filterModuleDocs(localDocs, selectedModule, selectedCategory, searchQuery),
            sortOption
        )
    }

    val filteredPersonalDocs = remember(localDocs, selectedCategory, searchQuery, sortOption) {
        LibraryOrganizationHelper.sortLocalDocs(
            LibraryOrganizationHelper.filterPersonalDocs(localDocs, selectedCategory, searchQuery),
            sortOption
        )
    }

    val filteredCloud = remember(cloudCatalog, selectedModule, selectedCategory, searchQuery, sortOption) {
        val normMod = LibraryOrganizationHelper.normalizeModuleCode(selectedModule)
        val q = searchQuery.trim().lowercase()
        LibraryOrganizationHelper.sortCloudDocs(
            cloudCatalog.filter { row ->
                val modOk = normMod == LibraryOrganizationHelper.ALL_MODULES ||
                    LibraryOrganizationHelper.normalizeModuleCode(row.courseCode) == normMod
                val catOk = selectedCategory == "ALL" || row.category.equals(selectedCategory, ignoreCase = true)
                val qOk = q.isEmpty() ||
                    row.title.lowercase().contains(q) ||
                    row.courseCode.lowercase().contains(q) ||
                    row.description.lowercase().contains(q)
                modOk && catOk && qOk
            },
            sortOption
        )
    }

    fun categoryLabel(cat: String): String = when (cat.uppercase()) {
        "ALL" -> strings.libraryCatAll
        LibraryDocumentEntity.CATEGORY_EXAM -> strings.libraryCatExam
        LibraryDocumentEntity.CATEGORY_ASSIGNMENT -> strings.libraryCatAssignment
        LibraryDocumentEntity.CATEGORY_NOTES -> strings.libraryCatNotes
        LibraryDocumentEntity.CATEGORY_GUIDE -> strings.libraryCatGuide
        LibraryDocumentEntity.CATEGORY_BOOK -> strings.libraryCatBook
        else -> cat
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
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 18.dp)
        ) {
            val folderTitle = when {
                activeFolderKey == null -> strings.libraryTitle
                activeFolderKey == "ALL" -> if (profile.language.equals("sw", true)) "Nyaraka Zote" else "All Documents"
                activeFolderKey == "MODULES" -> strings.libraryTabModules
                activeFolderKey == "PERSONAL" -> strings.libraryTabPersonal
                activeFolderKey == "BOOKMARKS" -> if (profile.language.equals("sw", true)) "Zilizohifadhiwa" else "Bookmarks"
                activeFolderKey == "CLOUD" -> strings.librarySharedCatalogLabel
                activeFolderKey?.startsWith("COURSE:") == true -> activeFolderKey!!.removePrefix("COURSE:")
                else -> strings.libraryTitle
            }
            ScreenBackHeader(
                title = folderTitle,
                subtitle = if (activeFolderKey == null) strings.librarySubtitle else {
                    val code = activeFolderKey?.removePrefix("COURSE:").orEmpty()
                    if (activeFolderKey?.startsWith("COURSE:") == true) {
                        subjectNameByCode[code] ?: strings.librarySubtitle
                    } else strings.librarySubtitle
                },
                onBack = {
                    if (activeFolderKey != null) {
                        activeFolderKey = null
                        searchQuery = ""
                        selectedCategory = "ALL"
                        selectedModule = LibraryOrganizationHelper.ALL_MODULES
                    } else {
                        viewModel.navigateTo(AppScreen.DASHBOARD)
                    }
                },
                trailingContent = {
                    Surface(
                        color = if (selectedTab == 2 && activeFolderKey != null) palette.primary else palette.surface,
                        shape = RoundedCornerShape(AppRadii.full),
                        border = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.6f)) else null
                    ) {
                        IconButton(
                            onClick = {
                                activeFolderKey = "CLOUD"
                                selectedTab = 2
                                viewModel.refreshAdminLibraryCatalog()
                            },
                            modifier = Modifier.testTag("library_tab_admin")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDownload,
                                contentDescription = strings.librarySharedCatalogLabel,
                                tint = if (selectedTab == 2 && activeFolderKey != null) palette.onPrimary else palette.primary
                            )
                        }
                    }
                }
            )

            // Search bar (typing jumps straight to results across all documents)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    if (it.isNotBlank() && activeFolderKey == null) {
                        activeFolderKey = "ALL"
                        selectedTab = 4
                    }
                },
                placeholder = { Text(strings.librarySearchHint, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.close)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(AppRadii.full),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .testTag("library_search_input")
            )

            if (activeFolderKey == null) {
                val isSwLang = profile.language.equals("sw", ignoreCase = true)
                val bookmarkCount = remember(localDocs) { localDocs.count { it.isBookmarked } }
                val folderBorder = if (palette.isDark) BorderStroke(0.5.dp, palette.cardBorder.copy(alpha = 0.55f)) else null
                val courseFolders = remember(localDocs, moduleCodes) {
                    val counts = localDocs
                        .map { LibraryOrganizationHelper.normalizeModuleCode(it.courseCode) }
                        .filter { it.isNotBlank() }
                        .groupingBy { it }
                        .eachCount()
                    moduleCodes.map { code -> code to (counts[code] ?: 0) }
                        .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 112.dp + bottomNavPadding)
                ) {
                    item(key = "lib_smart_folders") {
                        Text(
                            text = if (isSwLang) "Maktaba" else "Collections",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
                        )
                        Surface(
                            color = palette.cardBackground,
                            shape = RoundedCornerShape(AppRadii.lg),
                            border = folderBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                LibraryFolderRow(
                                    icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                                    title = if (isSwLang) "Nyaraka Zote" else "All Documents",
                                    count = localDocs.size,
                                    tint = palette.primary,
                                    testTag = "library_folder_all",
                                    onClick = {
                                        selectedTab = 4
                                        selectedModule = LibraryOrganizationHelper.ALL_MODULES
                                        activeFolderKey = "ALL"
                                    }
                                )
                                HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.14f), modifier = Modifier.padding(start = 58.dp))
                                LibraryFolderRow(
                                    icon = Icons.Rounded.School,
                                    title = strings.libraryTabModules,
                                    count = moduleDocsCount,
                                    tint = palette.primary,
                                    testTag = "library_tab_modules",
                                    onClick = {
                                        selectedTab = 0
                                        selectedModule = LibraryOrganizationHelper.ALL_MODULES
                                        activeFolderKey = "MODULES"
                                    }
                                )
                                HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.14f), modifier = Modifier.padding(start = 58.dp))
                                LibraryFolderRow(
                                    icon = Icons.Rounded.Folder,
                                    title = strings.libraryTabPersonal,
                                    count = personalDocsCount,
                                    tint = palette.accentText,
                                    testTag = "library_tab_personal",
                                    onClick = {
                                        selectedTab = 1
                                        selectedModule = LibraryOrganizationHelper.ALL_MODULES
                                        activeFolderKey = "PERSONAL"
                                    }
                                )
                                HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.14f), modifier = Modifier.padding(start = 58.dp))
                                LibraryFolderRow(
                                    icon = Icons.Rounded.Bookmark,
                                    title = if (isSwLang) "Zilizohifadhiwa" else "Bookmarks",
                                    count = bookmarkCount,
                                    tint = AppStatusColors.Warning,
                                    testTag = "library_folder_bookmarks",
                                    onClick = {
                                        selectedTab = 3
                                        selectedModule = LibraryOrganizationHelper.ALL_MODULES
                                        activeFolderKey = "BOOKMARKS"
                                    }
                                )
                                HorizontalDivider(color = palette.textSecondary.copy(alpha = 0.14f), modifier = Modifier.padding(start = 58.dp))
                                LibraryFolderRow(
                                    icon = Icons.Rounded.CloudDownload,
                                    title = strings.librarySharedCatalogLabel,
                                    count = cloudCatalog.size,
                                    tint = palette.primary,
                                    testTag = "library_folder_cloud",
                                    onClick = {
                                        selectedTab = 2
                                        selectedModule = LibraryOrganizationHelper.ALL_MODULES
                                        activeFolderKey = "CLOUD"
                                        viewModel.refreshAdminLibraryCatalog()
                                    }
                                )
                            }
                        }
                    }

                    if (courseFolders.isNotEmpty()) {
                        item(key = "lib_course_folders") {
                            Text(
                                text = if (isSwLang) "Folda za Masomo" else "Courses",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
                            )
                            Surface(
                                color = palette.cardBackground,
                                shape = RoundedCornerShape(AppRadii.lg),
                                border = folderBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    courseFolders.forEachIndexed { idx, (code, count) ->
                                        LibraryFolderRow(
                                            icon = Icons.Rounded.FolderOpen,
                                            title = LibraryOrganizationHelper.formatModuleLabel(code, subjectNameByCode),
                                            count = count,
                                            tint = palette.primary,
                                            testTag = "library_course_folder_${code.lowercase().replace(" ", "_")}",
                                            onClick = {
                                                selectedTab = 0
                                                selectedModule = code
                                                activeFolderKey = "COURSE:$code"
                                            }
                                        )
                                        if (idx < courseFolders.lastIndex) {
                                            HorizontalDivider(
                                                color = palette.textSecondary.copy(alpha = 0.14f),
                                                modifier = Modifier.padding(start = 58.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {

            if (selectedTab == 2) {
                Surface(
                    color = palette.primaryContainer,
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CloudQueue, contentDescription = null, tint = palette.onPrimaryContainer, modifier = Modifier.size(16.dp))
                        Text(
                            text = "${strings.librarySharedCatalogLabel} (${cloudCatalog.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { activeFolderKey = null }) {
                            Text(strings.back, fontSize = 12.sp, color = palette.onPrimaryContainer)
                        }
                    }
                }
            }

            // Course Module filter chips + searchable full-name module browser
            if (selectedTab == 0 || selectedTab == 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(
                        onClick = { showModulePickerDialog = true },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                text = if (selectedModule == LibraryOrganizationHelper.ALL_MODULES) "Modules" else selectedModule,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("library_browse_modules_button")
                    )
                    if (moduleCodes.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val chips = listOf(LibraryOrganizationHelper.ALL_MODULES) + moduleCodes
                            items(chips, key = { "mod_$it" }) { mod ->
                                val isAll = mod == LibraryOrganizationHelper.ALL_MODULES
                                val chipLabel = if (isAll) {
                                    strings.libraryAllModules
                                } else {
                                    LibraryOrganizationHelper.formatModuleLabel(mod, subjectNameByCode)
                                }
                                FilterChip(
                                    selected = selectedModule == mod,
                                    onClick = { selectedModule = mod },
                                    label = {
                                        Text(
                                            text = chipLabel,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (selectedModule == mod) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier.widthIn(max = 240.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.primaryContainer,
                                        selectedLabelColor = palette.primary
                                    ),
                                    modifier = Modifier.testTag("library_module_${mod.lowercase().replace(" ", "_")}")
                                )
                            }
                        }
                    }
                }
            }

            // Category filter chips + Sort By dropdown
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Box {
                    AssistChip(
                        onClick = {
                            libHaptics.tick()
                            showSortMenu = true
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            val isSwSort = profile.language.equals("sw", ignoreCase = true)
                            Text(
                                text = if (isSwSort) sortOption.labelSw else sortOption.labelEn,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("library_sort_button")
                    )
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        modifier = Modifier.background(palette.surface)
                    ) {
                        val isSwSort = profile.language.equals("sw", ignoreCase = true)
                        LibrarySortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isSwSort) option.labelSw else option.labelEn,
                                        fontWeight = if (option == sortOption) FontWeight.Bold else FontWeight.Normal,
                                        color = if (option == sortOption) palette.primary else palette.textPrimary
                                    )
                                },
                                leadingIcon = {
                                    if (option == sortOption) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = palette.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    libHaptics.tick()
                                    sortOption = option
                                    showSortMenu = false
                                },
                                modifier = Modifier.testTag("library_sort_${option.name.lowercase()}")
                            )
                        }
                    }
                }
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val cats = listOf("ALL") + LibraryDocumentEntity.ALL_CATEGORIES
                    items(cats, key = { it }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                libHaptics.tick()
                                selectedCategory = cat
                            },
                            label = { Text(categoryLabel(cat), fontSize = 12.sp) },
                            modifier = Modifier.testTag("library_cat_${cat.lowercase()}")
                        )
                    }
                }
            }

            if (statusBanner != null) {
                Surface(
                    color = palette.primary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusBanner.orEmpty(),
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { statusBanner = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.close, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (selectedTab == 2 && catalogOffline) {
                Surface(
                    color = AppStatusColors.Warning.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(AppRadii.sm),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = AppStatusColors.Warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.libraryOfflineCatalogNote,
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 112.dp + bottomNavPadding)
            ) {
                when (selectedTab) {
                    0 -> {
                        if (filteredModuleDocs.isEmpty()) {
                            item {
                                LibraryEmptyStateCard(
                                    title = strings.libraryEmptyModuleTitle,
                                    body = strings.libraryEmptyModuleBody,
                                    buttonLabel = strings.libraryImportPdf,
                                    onAction = { pdfPickerLauncher.launch(arrayOf("application/pdf")) }
                                )
                            }
                            if (filteredCloud.isNotEmpty()) {
                                item {
                                    TextButton(
                                        onClick = {
                                            selectedTab = 2
                                            viewModel.refreshAdminLibraryCatalog()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("${strings.librarySharedCatalogLabel} (${filteredCloud.size})")
                                    }
                                }
                            }
                        } else {
                            items(filteredModuleDocs, key = { it.id }) { doc ->
                                LocalLibraryDocCard(
                                    doc = doc,
                                    categoryText = categoryLabel(doc.category),
                                    moduleLabel = LibraryOrganizationHelper.formatModuleLabel(doc.courseCode, subjectNameByCode),
                                    canSubmitToCloud = profile.isLoggedIn && doc.source == LibraryDocumentEntity.SOURCE_LOCAL,
                                    onOpen = { activeViewerDoc = doc },
                                    onSubmit = { docPendingSubmit = doc },
                                    onEditMove = { docPendingEdit = doc },
                                    onToggleBookmark = {
                                        viewModel.toggleLibraryBookmark(doc.id, !doc.isBookmarked)
                                    },
                                    onDelete = { docPendingDelete = doc }
                                )
                            }
                        }
                    }

                    1 -> {
                        if (mySubmissions.isNotEmpty()) {
                            item(key = "my_submissions_personal") {
                                MySubmissionsCard(
                                    submissions = mySubmissions,
                                    isLoading = isLoadingSubmissions,
                                    subjectNameByCode = subjectNameByCode,
                                    onRefresh = { refreshMySubmissions() }
                                )
                            }
                        }
                        if (filteredPersonalDocs.isEmpty()) {
                            item {
                                LibraryEmptyStateCard(
                                    title = strings.libraryEmptyLocalTitle,
                                    body = strings.libraryEmptyLocalBody,
                                    buttonLabel = strings.libraryImportPdf,
                                    onAction = { pdfPickerLauncher.launch(arrayOf("application/pdf")) }
                                )
                            }
                        } else {
                            items(filteredPersonalDocs, key = { it.id }) { doc ->
                                LocalLibraryDocCard(
                                    doc = doc,
                                    categoryText = categoryLabel(doc.category),
                                    moduleLabel = LibraryOrganizationHelper.formatModuleLabel(doc.courseCode, subjectNameByCode),
                                    canSubmitToCloud = profile.isLoggedIn && doc.source == LibraryDocumentEntity.SOURCE_LOCAL,
                                    onOpen = { activeViewerDoc = doc },
                                    onSubmit = { docPendingSubmit = doc },
                                    onEditMove = { docPendingEdit = doc },
                                    onToggleBookmark = {
                                        viewModel.toggleLibraryBookmark(doc.id, !doc.isBookmarked)
                                    },
                                    onDelete = { docPendingDelete = doc }
                                )
                            }
                        }
                    }

                    3, 4 -> {
                        val q = searchQuery.trim().lowercase()
                        val docs = LibraryOrganizationHelper.sortLocalDocs(
                            localDocs.filter { doc ->
                                val folderOk = if (selectedTab == 3) doc.isBookmarked else true
                                val catOk = selectedCategory == "ALL" || doc.category.equals(selectedCategory, ignoreCase = true)
                                val qOk = q.isEmpty() ||
                                    doc.title.lowercase().contains(q) ||
                                    doc.courseCode.lowercase().contains(q) ||
                                    doc.description.lowercase().contains(q)
                                folderOk && catOk && qOk
                            },
                            sortOption
                        )
                        if (docs.isEmpty()) {
                            item {
                                LibraryEmptyStateCard(
                                    title = if (selectedTab == 3) "No bookmarked documents" else strings.libraryEmptyLocalTitle,
                                    body = strings.libraryEmptyLocalBody,
                                    buttonLabel = strings.libraryImportPdf,
                                    onAction = { pdfPickerLauncher.launch(arrayOf("application/pdf")) }
                                )
                            }
                        } else {
                            items(docs, key = { it.id }) { doc ->
                                LocalLibraryDocCard(
                                    doc = doc,
                                    categoryText = categoryLabel(doc.category),
                                    moduleLabel = LibraryOrganizationHelper.formatModuleLabel(doc.courseCode, subjectNameByCode),
                                    canSubmitToCloud = profile.isLoggedIn && doc.source == LibraryDocumentEntity.SOURCE_LOCAL,
                                    onOpen = { activeViewerDoc = doc },
                                    onSubmit = { docPendingSubmit = doc },
                                    onEditMove = { docPendingEdit = doc },
                                    onToggleBookmark = {
                                        viewModel.toggleLibraryBookmark(doc.id, !doc.isBookmarked)
                                    },
                                    onDelete = { docPendingDelete = doc }
                                )
                            }
                        }
                    }

                    else -> {
                        if (mySubmissions.isNotEmpty() || profile.isLoggedIn) {
                            item(key = "my_submissions_cloud") {
                                MySubmissionsCard(
                                    submissions = mySubmissions,
                                    isLoading = isLoadingSubmissions,
                                    subjectNameByCode = subjectNameByCode,
                                    onRefresh = { refreshMySubmissions() }
                                )
                            }
                        }
                        if (isSyncing && filteredCloud.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = palette.primary)
                                }
                            }
                        } else if (filteredCloud.isEmpty()) {
                            item {
                                LibraryEmptyStateCard(
                                    title = strings.libraryEmptyAdminTitle,
                                    body = strings.libraryEmptyAdminBody,
                                    buttonLabel = null,
                                    onAction = null
                                )
                            }
                        } else {
                            items(filteredCloud, key = { it.id }) { row ->
                                val saved = localById[row.id]
                                val isSaved = saved?.isDownloadedLocally == true
                                val isDownloading = downloadingIds.contains(row.id)
                                CloudLibraryDocCard(
                                    row = row,
                                    categoryText = categoryLabel(row.category),
                                    moduleLabel = LibraryOrganizationHelper.formatModuleLabel(row.courseCode, subjectNameByCode),
                                    isSavedOffline = isSaved,
                                    isDownloading = isDownloading,
                                    onDownloadOrOpen = {
                                        if (saved != null && isSaved) {
                                            activeViewerDoc = saved
                                        } else {
                                            viewModel.downloadAdminLibraryDoc(row) { res ->
                                                res.onSuccess { doc ->
                                                    activeViewerDoc = doc
                                                }.onFailure { err ->
                                                    statusBanner = err.message ?: "Download failed."
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            }
        }

        // Import PDF FAB lifted cleanly above the floating bottom pill bar
        ExtendedFloatingActionButton(
            onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
            icon = {
                if (isImporting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.onPrimary)
                } else {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null)
                }
            },
            text = { Text(strings.libraryImportPdf) },
            containerColor = palette.primary,
            contentColor = palette.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 16.dp + bottomNavPadding)
                .testTag("library_import_pdf_fab")
        )
    }

    // Import metadata dialog with quick module chips
    val importUri = pendingImportUri
    if (importUri != null) {
        AlertDialog(
            onDismissRequest = { if (!isImporting) pendingImportUri = null },
            containerColor = palette.surface,
            title = { Text(strings.libraryImportDetailsTitle, fontWeight = FontWeight.Bold, color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pendingTitle,
                        onValueChange = { pendingTitle = it },
                        label = { Text(strings.libraryDocTitleLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("library_import_title_input")
                    )
                    OutlinedTextField(
                        value = pendingCourseCode,
                        onValueChange = { pendingCourseCode = it.uppercase().take(24) },
                        label = { Text(strings.libraryCourseCodeLabel) },
                        supportingText = { Text(strings.libraryCourseModuleHint, fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("library_import_course_input")
                    )
                    if (moduleCodes.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(moduleCodes, key = { "pick_$it" }) { code ->
                                FilterChip(
                                    selected = LibraryOrganizationHelper.normalizeModuleCode(pendingCourseCode) == code,
                                    onClick = { pendingCourseCode = if (pendingCourseCode == code) "" else code },
                                    label = {
                                        Text(
                                            text = LibraryOrganizationHelper.formatModuleLabel(code, subjectNameByCode),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 200.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        text = strings.libraryCategoryLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LibraryDocumentEntity.ALL_CATEGORIES) { cat ->
                            FilterChip(
                                selected = pendingCategory == cat,
                                onClick = { pendingCategory = cat },
                                label = { Text(categoryLabel(cat), fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isImporting && pendingTitle.isNotBlank(),
                    onClick = {
                        isImporting = true
                        val savedCourse = pendingCourseCode.trim()
                        viewModel.importLocalPdf(
                            uri = importUri,
                            titleOverride = pendingTitle,
                            category = pendingCategory,
                            courseCode = savedCourse
                        ) { res ->
                            isImporting = false
                            pendingImportUri = null
                            res.onSuccess {
                                selectedTab = if (savedCourse.isNotBlank()) 0 else 1
                                statusBanner = null
                            }.onFailure { err ->
                                statusBanner = err.message ?: "Failed to import PDF."
                            }
                        }
                    },
                    modifier = Modifier.testTag("library_import_confirm_button")
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isImporting,
                    onClick = { pendingImportUri = null }
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Edit / Move metadata dialog
    val editingDoc = docPendingEdit
    if (editingDoc != null) {
        var editTitle by remember(editingDoc.id) { mutableStateOf(editingDoc.title) }
        var editCourse by remember(editingDoc.id) { mutableStateOf(editingDoc.courseCode) }
        var editCategory by remember(editingDoc.id) { mutableStateOf(editingDoc.category) }

        AlertDialog(
            onDismissRequest = { docPendingEdit = null },
            containerColor = palette.surface,
            title = { Text(strings.libraryEditMoveTitle, fontWeight = FontWeight.Bold, color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text(strings.libraryDocTitleLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("library_edit_title_input")
                    )
                    OutlinedTextField(
                        value = editCourse,
                        onValueChange = { editCourse = it.uppercase().take(24) },
                        label = { Text(strings.libraryCourseCodeLabel) },
                        supportingText = { Text(strings.libraryCourseModuleHint, fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("library_edit_course_input")
                    )
                    if (moduleCodes.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(moduleCodes, key = { "edit_pick_$it" }) { code ->
                                FilterChip(
                                    selected = LibraryOrganizationHelper.normalizeModuleCode(editCourse) == code,
                                    onClick = { editCourse = code },
                                    label = {
                                        Text(
                                            text = LibraryOrganizationHelper.formatModuleLabel(code, subjectNameByCode),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 200.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                    if (editCourse.isNotBlank() && editingDoc.source == LibraryDocumentEntity.SOURCE_LOCAL) {
                        TextButton(onClick = { editCourse = "" }) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.libraryMoveToPersonal, fontSize = 12.sp)
                        }
                    }
                    Text(
                        text = strings.libraryCategoryLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LibraryDocumentEntity.ALL_CATEGORIES) { cat ->
                            FilterChip(
                                selected = editCategory == cat,
                                onClick = { editCategory = cat },
                                label = { Text(categoryLabel(cat), fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = editTitle.isNotBlank(),
                    onClick = {
                        viewModel.updateLibraryDocumentMetadata(
                            docId = editingDoc.id,
                            title = editTitle,
                            category = editCategory,
                            courseCode = editCourse
                        )
                        docPendingEdit = null
                    },
                    modifier = Modifier.testTag("library_edit_save_button")
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { docPendingEdit = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Delete confirm dialog
    val toDelete = docPendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { docPendingDelete = null },
            containerColor = palette.surface,
            title = { Text(strings.libraryDeleteTitle, color = palette.textPrimary) },
            text = { Text(strings.libraryDeleteBody, color = palette.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteLibraryDocument(toDelete)
                        docPendingDelete = null
                    },
                    modifier = Modifier.testTag("library_delete_confirm_button")
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { docPendingDelete = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Built-in PDF viewer
    val viewing = activeViewerDoc
    if (viewing != null) {
        PdfViewerDialog(
            document = viewing,
            onPageChanged = { page -> viewModel.updateLibraryReadingProgress(viewing.id, page) },
            onDismiss = { activeViewerDoc = null }
        )
    }

    // Searchable full-name module picker dialog (student Library)
    if (showModulePickerDialog) {
        SearchablePickerDialog(
            title = "Search Courses & Modules",
            searchPlaceholder = "Type module code or subject name...",
            options = searchableModuleOptions,
            selectedValue = selectedModule,
            onSelected = { opt ->
                selectedModule = opt.value
                showModulePickerDialog = false
            },
            onDismiss = { showModulePickerDialog = false }
        )
    }

    // Optional hybrid submit-for-review dialog
    val submitDoc = docPendingSubmit
    if (submitDoc != null) {
        SubmitLibraryPdfDialog(
            doc = submitDoc,
            profile = profile,
            programs = programs,
            onSubmitted = { msg ->
                docPendingSubmit = null
                statusBanner = msg
                refreshMySubmissions()
            },
            onDismiss = { docPendingSubmit = null }
        )
    }
}

@Composable
private fun LocalLibraryDocCard(
    doc: LibraryDocumentEntity,
    categoryText: String,
    moduleLabel: String,
    canSubmitToCloud: Boolean,
    onOpen: () -> Unit,
    onSubmit: () -> Unit,
    onEditMove: () -> Unit,
    onToggleBookmark: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    Card(
        onClick = onOpen,
        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
        border = BorderStroke(1.dp, palette.cardBorder),
        shape = RoundedCornerShape(AppRadii.lg),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_doc_card_${doc.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = palette.primary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(AppRadii.md),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            tint = palette.primary
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = categoryText,
                            fontSize = 11.sp,
                            color = palette.primary,
                            fontWeight = FontWeight.Medium
                        )
                        if (moduleLabel.isNotBlank()) {
                            Text(
                                text = "• $moduleLabel",
                                fontSize = 11.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        Text(
                            text = "• ${LibraryPdfManager.formatFileSize(doc.fileSizeBytes)}",
                            fontSize = 11.sp,
                            color = palette.textSecondary
                        )
                    }
                    if (doc.lastOpenedPage > 0) {
                        Text(
                            text = strings.libraryResumePage(doc.lastOpenedPage + 1),
                            fontSize = 11.sp,
                            color = AppStatusColors.Success,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                IconButton(onClick = onToggleBookmark) {
                    Icon(
                        imageVector = if (doc.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (doc.isBookmarked) "Remove bookmark" else "Bookmark",
                        tint = if (doc.isBookmarked) palette.primary else palette.textSecondary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canSubmitToCloud) {
                    TextButton(
                        onClick = onSubmit,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("library_submit_doc_${doc.id}")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Submit", fontSize = 12.sp)
                    }
                }
                TextButton(
                    onClick = onEditMove,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("library_edit_doc_${doc.id}")
                ) {
                    Icon(Icons.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.libraryEditMoveAction, fontSize = 12.sp)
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
        }
    }
}

@Composable
private fun CloudLibraryDocCard(
    row: CloudLibraryDocumentRow,
    categoryText: String,
    moduleLabel: String,
    isSavedOffline: Boolean,
    isDownloading: Boolean,
    onDownloadOrOpen: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    Card(
        onClick = onDownloadOrOpen,
        colors = CardDefaults.cardColors(containerColor = palette.cardBackground),
        border = BorderStroke(1.dp, palette.cardBorder),
        shape = RoundedCornerShape(AppRadii.lg),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_cloud_card_${row.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = (if (isSavedOffline) AppStatusColors.Success else palette.secondary).copy(alpha = 0.14f),
                shape = RoundedCornerShape(AppRadii.md),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isSavedOffline) Icons.Rounded.OfflinePin else Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        tint = if (isSavedOffline) AppStatusColors.Success else palette.secondary
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (row.description.isNotBlank()) {
                    Text(
                        text = row.description,
                        fontSize = 12.sp,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = buildString {
                        append(categoryText)
                        if (moduleLabel.isNotBlank()) append(" • $moduleLabel")
                        if (row.fileSizeBytes > 0) append(" • ${LibraryPdfManager.formatFileSize(row.fileSizeBytes)}")
                        if (isSavedOffline) append(" • ${strings.librarySavedOffline}")
                    },
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isSavedOffline) AppStatusColors.Success else palette.textSecondary
                )
            }
            if (isDownloading) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .size(22.dp),
                    strokeWidth = 2.dp,
                    color = palette.primary
                )
            } else {
                IconButton(onClick = onDownloadOrOpen) {
                    Icon(
                        imageVector = if (isSavedOffline) Icons.AutoMirrored.Rounded.MenuBook else Icons.Rounded.Download,
                        contentDescription = if (isSavedOffline) strings.librarySavedOffline else strings.libraryDownload,
                        tint = if (isSavedOffline) AppStatusColors.Success else palette.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryEmptyStateCard(
    title: String,
    body: String,
    buttonLabel: String?,
    onAction: (() -> Unit)?
) {
    val palette = LocalTimeThemePalette.current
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
                imageVector = Icons.AutoMirrored.Rounded.LibraryBooks,
                contentDescription = null,
                tint = palette.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            if (buttonLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(buttonLabel)
                }
            }
        }
    }
}

@Composable
private fun LibraryFolderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    count: Int,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalTimeThemePalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
            .testTag(testTag)
    ) {
        Surface(
            color = tint.copy(alpha = 0.14f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "$count",
            color = palette.textSecondary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(end = 4.dp)
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

