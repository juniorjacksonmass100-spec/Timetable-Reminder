package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.data.model.LibraryDocumentEntity
import com.example.i18n.LocalAppStrings
import com.example.media.LibraryPdfManager
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppStatusColors
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_RENDER_WIDTH_PX = 1440
private const val MIN_ZOOM_SCALE = 1f
private const val MAX_ZOOM_SCALE = 3.5f
private const val ZOOM_STEP = 0.35f

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Full-screen WPS-style built-in PDF viewer powered by Android's `PdfRenderer`.
 * - Security policy: Applies `FLAG_SECURE` ONLY for admin-uploaded PDFs (`SOURCE_ADMIN`)
 *   to block screenshots and screen recording. User-uploaded PDFs (`SOURCE_LOCAL`) allow screenshots.
 * - Supports Mobile Continuous Vertical Reading View (default) and Single-Page View toggle.
 * - Supports pinch-to-zoom, pan gestures, explicit Zoom Out / Reset / Zoom In controls,
 *   page jump, and last-page reading memory.
 */
@Composable
fun PdfViewerDialog(
    document: LibraryDocumentEntity,
    onPageChanged: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val isProtectedAdminPdf = document.source == LibraryDocumentEntity.SOURCE_ADMIN

    var rendererHolder by remember(document.localFilePath) {
        mutableStateOf<Pair<ParcelFileDescriptor, PdfRenderer>?>(null)
    }
    val renderMutex = remember(document.localFilePath) { Mutex() }

    // Bounded bitmap cache so continuous vertical scrolling stays silky without OOM
    val pageCache = remember(document.localFilePath) {
        object : LruCache<Int, Bitmap>(6) {}
    }

    var pageCount by remember(document.localFilePath) { mutableIntStateOf(0) }
    var currentPage by remember(document.id) { mutableIntStateOf(document.lastOpenedPage.coerceAtLeast(0)) }
    var singlePageBitmap by remember(document.localFilePath) { mutableStateOf<Bitmap?>(null) }
    var cacheRevision by remember(document.localFilePath) { mutableIntStateOf(0) }

    var isOpening by remember(document.localFilePath) { mutableStateOf(true) }
    var isRendering by remember(document.localFilePath) { mutableStateOf(false) }
    var openError by remember(document.localFilePath) { mutableStateOf(false) }
    var externalError by remember { mutableStateOf<String?>(null) }

    var isMobileScrollMode by remember(document.id) { mutableStateOf(true) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpPageInput by remember { mutableStateOf("") }

    var zoomScale by remember(document.localFilePath) { mutableFloatStateOf(1f) }
    var panX by remember(document.localFilePath) { mutableFloatStateOf(0f) }
    var panY by remember(document.localFilePath) { mutableFloatStateOf(0f) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    DisposableEffect(document.localFilePath) {
        onDispose {
            runCatching { pageCache.evictAll() }
            runCatching { rendererHolder?.second?.close() }
            runCatching { rendererHolder?.first?.close() }
            rendererHolder = null
        }
    }

    LaunchedEffect(document.localFilePath) {
        isOpening = true
        openError = false
        val opened = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(document.localFilePath)
                if (!file.exists()) error("Missing file")
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                try {
                    val renderer = PdfRenderer(pfd)
                    Pair(pfd, renderer)
                } catch (t: Throwable) {
                    runCatching { pfd.close() }
                    throw t
                }
            }.getOrNull()
        }
        if (opened == null || opened.second.pageCount <= 0) {
            runCatching { opened?.second?.close() }
            runCatching { opened?.first?.close() }
            openError = true
            isOpening = false
        } else {
            rendererHolder = opened
            pageCount = opened.second.pageCount
            val initialSafe = currentPage.coerceIn(0, (opened.second.pageCount - 1).coerceAtLeast(0))
            currentPage = initialSafe
            isOpening = false
            if (initialSafe > 0) {
                runCatching { listState.scrollToItem(initialSafe) }
            }
        }
    }

    suspend fun renderPageIfNeeded(pageIndex: Int): Bitmap? {
        val holder = rendererHolder ?: return null
        if (pageCount <= 0 || pageIndex !in 0 until pageCount) return null
        pageCache.get(pageIndex)?.takeIf { !it.isRecycled }?.let { return it }

        return withContext(Dispatchers.IO) {
            renderMutex.withLock {
                pageCache.get(pageIndex)?.takeIf { !it.isRecycled }?.let { return@withLock it }
                runCatching {
                    val page = holder.second.openPage(pageIndex)
                    try {
                        val scale = (MAX_RENDER_WIDTH_PX.toFloat() / page.width.coerceAtLeast(1)).coerceIn(1f, 2.5f)
                        val targetW = (page.width * scale).toInt().coerceIn(1, MAX_RENDER_WIDTH_PX)
                        val targetH = (page.height * scale).toInt().coerceIn(1, 2400)
                        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(AndroidColor.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        pageCache.put(pageIndex, bitmap)
                        bitmap
                    } finally {
                        page.close()
                    }
                }.getOrNull()
            }
        }
    }

    // Track current visible page in mobile continuous scroll mode
    LaunchedEffect(listState, isMobileScrollMode, pageCount) {
        if (!isMobileScrollMode || pageCount <= 0) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }
            .collect { idx ->
                val clamped = idx.coerceIn(0, pageCount - 1)
                if (clamped != currentPage) {
                    currentPage = clamped
                    onPageChanged(clamped)
                }
            }
    }

    // Render single page when in single-page mode
    LaunchedEffect(rendererHolder, currentPage, isMobileScrollMode) {
        if (isMobileScrollMode || rendererHolder == null || pageCount <= 0) return@LaunchedEffect
        isRendering = true
        val bmp = renderPageIfNeeded(currentPage)
        if (bmp != null) {
            singlePageBitmap = bmp
            onPageChanged(currentPage)
        } else {
            openError = true
        }
        isRendering = false
    }

    fun resetZoom() {
        zoomScale = 1f
        panX = 0f
        panY = 0f
    }

    fun adjustZoom(delta: Float) {
        val next = (zoomScale + delta).coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
        zoomScale = next
        if (next <= 1.01f) {
            panX = 0f
            panY = 0f
        }
    }

    fun jumpToPage(target: Int) {
        if (pageCount <= 0) return
        val clamped = target.coerceIn(0, pageCount - 1)
        currentPage = clamped
        onPageChanged(clamped)
        if (isMobileScrollMode) {
            scope.launch { listState.animateScrollToItem(clamped) }
        } else {
            resetZoom()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        // Apply screenshot protection ONLY on admin-uploaded documents (`SOURCE_ADMIN`).
        // Keep the screen awake while actively reading any PDF document.
        val view = LocalView.current
        DisposableEffect(isProtectedAdminPdf, view) {
            val dialogWindow = (view.parent as? DialogWindowProvider)?.window
            val activityWindow = context.findActivity()?.window
            view.keepScreenOn = true
            dialogWindow?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activityWindow?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (isProtectedAdminPdf) {
                dialogWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                activityWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            onDispose {
                view.keepScreenOn = false
                dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                if (isProtectedAdminPdf) {
                    dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("pdf_viewer_dialog"),
            color = palette.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Bar
                Surface(
                    color = palette.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("pdf_viewer_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.close,
                                tint = palette.textPrimary
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = document.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (pageCount > 0) {
                                    Text(
                                        text = strings.libraryPageLabel(currentPage + 1, pageCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                                if (isProtectedAdminPdf) {
                                    Surface(
                                        color = AppStatusColors.Warning.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(AppRadii.full),
                                        modifier = Modifier.testTag("pdf_protected_badge")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Shield,
                                                contentDescription = "Protected document",
                                                tint = AppStatusColors.Warning,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = "Protected",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = AppStatusColors.Warning
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Mobile Reading View (Continuous) vs Single-Page View toggle
                        IconButton(
                            onClick = {
                                val nextMode = !isMobileScrollMode
                                isMobileScrollMode = nextMode
                                resetZoom()
                                if (nextMode && pageCount > 0) {
                                    scope.launch { listState.scrollToItem(currentPage.coerceIn(0, pageCount - 1)) }
                                }
                            },
                            modifier = Modifier.testTag("pdf_view_mode_toggle")
                        ) {
                            Icon(
                                imageVector = if (isMobileScrollMode) Icons.Rounded.ViewStream else Icons.Rounded.Description,
                                contentDescription = if (isMobileScrollMode) "Switch to single page view" else "Switch to mobile scroll view",
                                tint = palette.primary
                            )
                        }

                        // Allow external open only on user-owned local PDFs to preserve screenshot protection on admin files
                        if (!isProtectedAdminPdf) {
                            IconButton(
                                onClick = {
                                    val opened = LibraryPdfManager.openPdfExternally(context, document.localFilePath)
                                    externalError = if (!opened) strings.libraryNoExternalApp else null
                                },
                                modifier = Modifier.testTag("pdf_viewer_open_external_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = strings.libraryOpenExternal,
                                    tint = palette.primary
                                )
                            }
                        }
                    }
                }

                if (externalError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(AppRadii.sm)
                    ) {
                        Text(
                            text = externalError.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Content area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(if (palette.isDark) Color(0xFF101318) else Color(0xFFE7EBEF)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isOpening -> {
                            CircularProgressIndicator(color = palette.primary)
                        }
                        openError -> {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = palette.surface),
                                shape = RoundedCornerShape(AppRadii.lg),
                                modifier = Modifier
                                    .padding(24.dp)
                                    .widthIn(max = 420.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = strings.libraryPdfErrorTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = strings.libraryPdfErrorBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    if (!isProtectedAdminPdf) {
                                        Button(
                                            onClick = {
                                                val ok = LibraryPdfManager.openPdfExternally(context, document.localFilePath)
                                                externalError = if (!ok) strings.libraryNoExternalApp else null
                                            },
                                            modifier = Modifier.testTag("pdf_error_open_external_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(strings.libraryOpenExternal)
                                        }
                                    }
                                }
                            }
                        }
                        isMobileScrollMode -> {
                            // WPS-style continuous vertical mobile reading view with pinch-to-zoom & pan
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(document.localFilePath) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val newScale = (zoomScale * zoom).coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
                                            zoomScale = newScale
                                            if (newScale > 1.01f) {
                                                panX = (panX + pan.x).coerceIn(-600f * newScale, 600f * newScale)
                                                panY = (panY + pan.y).coerceIn(-500f * newScale, 500f * newScale)
                                            } else {
                                                panX = 0f
                                                panY = 0f
                                            }
                                        }
                                    }
                            ) {
                                LazyColumn(
                                    state = listState,
                                    userScrollEnabled = zoomScale <= 1.08f,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = zoomScale
                                            scaleY = zoomScale
                                            translationX = panX
                                            translationY = panY
                                        }
                                ) {
                                    items(pageCount, key = { "page_$it" }) { pageIdx ->
                                        var rendered by remember(pageIdx, cacheRevision) {
                                            mutableStateOf(pageCache.get(pageIdx)?.takeIf { !it.isRecycled })
                                        }
                                        LaunchedEffect(pageIdx, rendererHolder) {
                                            if (rendered == null || rendered?.isRecycled == true) {
                                                val bmp = renderPageIfNeeded(pageIdx)
                                                if (bmp != null) {
                                                    rendered = bmp
                                                    cacheRevision += 1
                                                }
                                            }
                                        }
                                        Surface(
                                            color = Color.White,
                                            shape = RoundedCornerShape(6.dp),
                                            shadowElevation = 2.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            val bmp = rendered
                                            if (bmp != null && !bmp.isRecycled) {
                                                Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = strings.libraryPageLabel(pageIdx + 1, pageCount),
                                                    contentScale = ContentScale.FillWidth,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(360.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    CircularProgressIndicator(
                                                        color = palette.primary,
                                                        modifier = Modifier.size(24.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            val bmp = singlePageBitmap
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(currentPage) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val newScale = (zoomScale * zoom).coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
                                            zoomScale = newScale
                                            if (newScale > 1.01f) {
                                                panX = (panX + pan.x).coerceIn(-600f * newScale, 600f * newScale)
                                                panY = (panY + pan.y).coerceIn(-800f * newScale, 800f * newScale)
                                            } else {
                                                panX = 0f
                                                panY = 0f
                                            }
                                        }
                                    }
                                    .verticalScroll(rememberScrollState(), enabled = zoomScale <= 1.05f),
                                contentAlignment = Alignment.Center
                            ) {
                                if (bmp != null && !bmp.isRecycled) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = strings.libraryPageLabel(currentPage + 1, pageCount),
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 12.dp)
                                            .graphicsLayer {
                                                scaleX = zoomScale
                                                scaleY = zoomScale
                                                translationX = panX
                                                translationY = panY
                                            }
                                    )
                                }
                            }
                            if (isRendering) {
                                CircularProgressIndicator(
                                    color = palette.primary,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(16.dp)
                                        .size(24.dp),
                                    strokeWidth = 2.5.dp
                                )
                            }
                        }
                    }
                }

                // Bottom Controls: Prev / Page Jump / Zoom Out / Reset % / Zoom In / Next
                if (!openError && pageCount > 0) {
                    Surface(
                        color = palette.surface,
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { jumpToPage(currentPage - 1) },
                                enabled = currentPage > 0,
                                modifier = Modifier.testTag("pdf_prev_page_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Previous page"
                                )
                            }

                            TextButton(
                                onClick = {
                                    jumpPageInput = (currentPage + 1).toString()
                                    showJumpDialog = true
                                },
                                modifier = Modifier.testTag("pdf_jump_page_button")
                            ) {
                                Text(
                                    text = "${currentPage + 1} / $pageCount",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = palette.textPrimary
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { adjustZoom(-ZOOM_STEP) },
                                    enabled = zoomScale > MIN_ZOOM_SCALE + 0.01f,
                                    modifier = Modifier.testTag("pdf_zoom_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ZoomOut,
                                        contentDescription = "Zoom out"
                                    )
                                }
                                TextButton(
                                    onClick = { resetZoom() },
                                    contentPadding = PaddingValues(horizontal = 4.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("pdf_zoom_reset_button")
                                ) {
                                    Text(
                                        text = "${(zoomScale * 100).toInt()}%",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.primary
                                    )
                                }
                                IconButton(
                                    onClick = { adjustZoom(ZOOM_STEP) },
                                    enabled = zoomScale < MAX_ZOOM_SCALE - 0.01f,
                                    modifier = Modifier.testTag("pdf_zoom_in_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ZoomIn,
                                        contentDescription = "Zoom in"
                                    )
                                }
                            }

                            IconButton(
                                onClick = { jumpToPage(currentPage + 1) },
                                enabled = currentPage < pageCount - 1,
                                modifier = Modifier.testTag("pdf_next_page_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Next page"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showJumpDialog && pageCount > 0) {
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            containerColor = palette.surface,
            title = { Text(strings.libraryJumpToPage, color = palette.textPrimary) },
            text = {
                OutlinedTextField(
                    value = jumpPageInput,
                    onValueChange = { raw -> jumpPageInput = raw.filter { it.isDigit() }.take(4) },
                    label = { Text("1 - $pageCount") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = jumpPageInput.toIntOrNull()
                        if (target != null) {
                            jumpToPage(target - 1)
                        }
                        showJumpDialog = false
                    }
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}
