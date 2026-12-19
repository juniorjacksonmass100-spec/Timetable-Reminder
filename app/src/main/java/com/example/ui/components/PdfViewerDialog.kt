package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.LibraryDocumentEntity
import com.example.i18n.LocalAppStrings
import com.example.media.LibraryPdfManager
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LocalTimeThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_RENDER_WIDTH_PX = 1440

/**
 * Full-screen built-in PDF viewer powered by Android's `PdfRenderer`.
 * - Renders one scaled page at a time under a single mutex to avoid crashes and OOM.
 * - Supports pinch-to-zoom, zoom buttons, prev/next, jump-to-page, and last-page memory.
 * - Gracefully handles password-protected/corrupt PDFs with a 1-tap external viewer fallback.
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

    var rendererHolder by remember(document.localFilePath) {
        mutableStateOf<Pair<ParcelFileDescriptor, PdfRenderer>?>(null)
    }
    val renderMutex = remember(document.localFilePath) { Mutex() }

    var pageCount by remember(document.localFilePath) { mutableIntStateOf(0) }
    var currentPage by remember(document.id) { mutableIntStateOf(document.lastOpenedPage.coerceAtLeast(0)) }
    var pageBitmap by remember(document.localFilePath) { mutableStateOf<Bitmap?>(null) }
    var isOpening by remember(document.localFilePath) { mutableStateOf(true) }
    var isRendering by remember(document.localFilePath) { mutableStateOf(false) }
    var openError by remember(document.localFilePath) { mutableStateOf(false) }
    var externalError by remember { mutableStateOf<String?>(null) }

    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpPageInput by remember { mutableStateOf("") }

    var zoomScale by remember(document.localFilePath, currentPage) { mutableFloatStateOf(1f) }
    var panX by remember(document.localFilePath, currentPage) { mutableFloatStateOf(0f) }
    var panY by remember(document.localFilePath, currentPage) { mutableFloatStateOf(0f) }

    DisposableEffect(document.localFilePath) {
        onDispose {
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
            currentPage = currentPage.coerceIn(0, (opened.second.pageCount - 1).coerceAtLeast(0))
            isOpening = false
        }
    }

    LaunchedEffect(rendererHolder, currentPage) {
        val holder = rendererHolder ?: return@LaunchedEffect
        if (pageCount <= 0) return@LaunchedEffect
        val safePage = currentPage.coerceIn(0, pageCount - 1)
        isRendering = true
        val rendered = withContext(Dispatchers.IO) {
            renderMutex.withLock {
                runCatching {
                    val page = holder.second.openPage(safePage)
                    try {
                        val scale = (MAX_RENDER_WIDTH_PX.toFloat() / page.width.coerceAtLeast(1)).coerceIn(1f, 2.5f)
                        val targetW = (page.width * scale).toInt().coerceIn(1, MAX_RENDER_WIDTH_PX)
                        val targetH = (page.height * scale).toInt().coerceIn(1, 2400)
                        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(AndroidColor.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    } finally {
                        page.close()
                    }
                }.getOrNull()
            }
        }
        if (rendered != null) {
            pageBitmap = rendered
            onPageChanged(safePage)
        } else {
            openError = true
        }
        isRendering = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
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
                            .padding(horizontal = 8.dp, vertical = 6.dp),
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
                            if (pageCount > 0) {
                                Text(
                                    text = strings.libraryPageLabel(currentPage + 1, pageCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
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
                        else -> {
                            val bmp = pageBitmap
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(currentPage) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val newScale = (zoomScale * zoom).coerceIn(1f, 3.5f)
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
                                if (bmp != null) {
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

                // Bottom Page Controls
                if (!openError && pageCount > 0) {
                    Surface(
                        color = palette.surface,
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { if (currentPage > 0) currentPage -= 1 },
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
                                    color = palette.textPrimary
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        zoomScale = if (zoomScale > 1.2f) 1f else 1.75f
                                        panX = 0f
                                        panY = 0f
                                    },
                                    modifier = Modifier.testTag("pdf_zoom_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = if (zoomScale > 1.2f) Icons.Rounded.ZoomOut else Icons.Rounded.ZoomIn,
                                        contentDescription = "Toggle zoom"
                                    )
                                }
                                IconButton(
                                    onClick = { if (currentPage < pageCount - 1) currentPage += 1 },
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
                            currentPage = (target - 1).coerceIn(0, pageCount - 1)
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
