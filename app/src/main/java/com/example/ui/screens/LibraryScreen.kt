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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cloud.CloudLibraryDocumentRow
import com.example.data.model.LibraryDocumentEntity
import com.example.i18n.LocalAppStrings
import com.example.media.LibraryPdfManager
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.components.PdfViewerDialog
import com.example.ui.components.ScreenBackHeader
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette

@Composable
fun LibraryScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    val localDocs by viewModel.allLibraryDocuments.collectAsStateWithLifecycle()
    val cloudCatalog by viewModel.cloudLibraryCatalog.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingLibrary.collectAsStateWithLifecycle()
    val downloadingIds by viewModel.downloadingDocIds.collectAsStateWithLifecycle()
    val catalogOffline by viewModel.libraryCatalogOffline.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = My PDFs, 1 = Admin Uploads
    var selectedCategory by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var activeViewerDoc by remember { mutableStateOf<LibraryDocumentEntity?>(null) }
    var docPendingDelete by remember { mutableStateOf<LibraryDocumentEntity?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    // Pending import details dialog state
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingTitle by remember { mutableStateOf("") }
    var pendingCourseCode by remember { mutableStateOf("") }
    var pendingCategory by remember { mutableStateOf(LibraryDocumentEntity.CATEGORY_NOTES) }
    var isImporting by remember { mutableStateOf(false) }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
            pendingTitle = LibraryPdfManager.cleanTitleFromFilename(
                LibraryPdfManager.resolveDisplayName(context, uri)
            )
            pendingCourseCode = ""
            pendingCategory = LibraryDocumentEntity.CATEGORY_NOTES
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshAdminLibraryCatalog()
    }

    val filteredLocal = remember(localDocs, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        localDocs.filter { doc ->
            val catOk = selectedCategory == "ALL" || doc.category.equals(selectedCategory, ignoreCase = true)
            val qOk = q.isEmpty() ||
                doc.title.lowercase().contains(q) ||
                doc.courseCode.lowercase().contains(q) ||
                doc.description.lowercase().contains(q)
            catOk && qOk
        }
    }

    val localById = remember(localDocs) { localDocs.associateBy { it.id } }

    val filteredCloud = remember(cloudCatalog, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        cloudCatalog.filter { row ->
            val catOk = selectedCategory == "ALL" || row.category.equals(selectedCategory, ignoreCase = true)
            val qOk = q.isEmpty() ||
                row.title.lowercase().contains(q) ||
                row.courseCode.lowercase().contains(q) ||
                row.description.lowercase().contains(q)
            catOk && qOk
        }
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
            ScreenBackHeader(
                title = strings.libraryTitle,
                subtitle = strings.librarySubtitle,
                onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) }
            )

            // Segmented tabs: My PDFs | Admin Uploads
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = {
                        Text(
                            "${strings.libraryTabMyPdfs} (${localDocs.size})",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.primary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("library_tab_local")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        viewModel.refreshAdminLibraryCatalog()
                    },
                    label = {
                        Text(
                            "${strings.libraryTabAdminUploads} (${cloudCatalog.size})",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.primary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("library_tab_admin")
                )
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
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
                shape = RoundedCornerShape(AppRadii.md),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .testTag("library_search_input")
            )

            // Category filter chips
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val cats = listOf("ALL") + LibraryDocumentEntity.ALL_CATEGORIES
                items(cats, key = { it }) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(categoryLabel(cat), fontSize = 12.sp) },
                        modifier = Modifier.testTag("library_cat_${cat.lowercase()}")
                    )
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

            if (selectedTab == 1 && catalogOffline) {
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
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                if (selectedTab == 0) {
                    if (filteredLocal.isEmpty()) {
                        item {
                            LibraryEmptyStateCard(
                                title = strings.libraryEmptyLocalTitle,
                                body = strings.libraryEmptyLocalBody,
                                buttonLabel = strings.libraryImportPdf,
                                onAction = { pdfPickerLauncher.launch(arrayOf("application/pdf")) }
                            )
                        }
                    } else {
                        items(filteredLocal, key = { it.id }) { doc ->
                            LocalLibraryDocCard(
                                doc = doc,
                                categoryText = categoryLabel(doc.category),
                                onOpen = { activeViewerDoc = doc },
                                onToggleBookmark = {
                                    viewModel.toggleLibraryBookmark(doc.id, !doc.isBookmarked)
                                },
                                onDelete = { docPendingDelete = doc }
                            )
                        }
                    }
                } else {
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

        // Import PDF FAB
        ExtendedFloatingActionButton(
            onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
            icon = {
                if (isImporting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null)
                }
            },
            text = { Text(strings.libraryImportPdf) },
            containerColor = palette.primary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 20.dp)
                .testTag("library_import_pdf_fab")
        )
    }

    // Import metadata dialog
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
                        onValueChange = { pendingCourseCode = it.uppercase().take(16) },
                        label = { Text(strings.libraryCourseCodeLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("library_import_course_input")
                    )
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
                        viewModel.importLocalPdf(
                            uri = importUri,
                            titleOverride = pendingTitle,
                            category = pendingCategory,
                            courseCode = pendingCourseCode
                        ) { res ->
                            isImporting = false
                            pendingImportUri = null
                            res.onSuccess {
                                selectedTab = 0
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
}

@Composable
private fun LocalLibraryDocCard(
    doc: LibraryDocumentEntity,
    categoryText: String,
    onOpen: () -> Unit,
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                    if (doc.courseCode.isNotBlank()) {
                        Text("• ${doc.courseCode}", fontSize = 11.sp, color = palette.textSecondary)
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
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = strings.delete,
                    tint = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun CloudLibraryDocCard(
    row: CloudLibraryDocumentRow,
    categoryText: String,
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
                        if (row.courseCode.isNotBlank()) append(" • ${row.courseCode}")
                        if (row.fileSizeBytes > 0) append(" • ${LibraryPdfManager.formatFileSize(row.fileSizeBytes)}")
                        if (isSavedOffline) append(" • ${strings.librarySavedOffline}")
                    },
                    fontSize = 11.sp,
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
                        imageVector = if (isSavedOffline) Icons.Rounded.MenuBook else Icons.Rounded.Download,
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
                imageVector = Icons.Rounded.LibraryBooks,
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
                Button(onClick = onAction) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(buttonLabel)
                }
            }
        }
    }
}
