package com.example.media

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

sealed class PdfImportResult {
    data class Success(
        val filePath: String,
        val displayTitle: String,
        val sizeBytes: Long
    ) : PdfImportResult()

    data class Failure(val reason: Reason) : PdfImportResult()

    enum class Reason {
        TOO_LARGE,
        INVALID_PDF,
        READ_ERROR
    }
}

/**
 * Zero-permission manager for importing, validating, storing, formatting, and safely sharing
 * study PDFs inside the app-private `filesDir/library_pdfs/` directory.
 */
object LibraryPdfManager {

    const val MAX_PDF_BYTES = 50L * 1024L * 1024L // 50 MB limit
    const val MAX_SUBMISSION_PDF_BYTES = 10L * 1024L * 1024L // 10 MB limit for student submissions
    private const val DIR_NAME = "library_pdfs"
    private val PDF_MAGIC = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2D) // "%PDF-"

    fun libraryDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    /**
     * Checks whether the first 5 bytes of a stream match the standard `%PDF-` signature.
     */
    fun hasPdfHeader(prefix: ByteArray, readCount: Int): Boolean {
        if (readCount < PDF_MAGIC.size) return false
        for (i in PDF_MAGIC.indices) {
            if (prefix[i] != PDF_MAGIC[i]) return false
        }
        return true
    }

    /**
     * Human-readable file size formatter (e.g., "420 KB", "2.4 MB").
     */
    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = bytes / 1024.0
        return when {
            kb < 1024.0 -> String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
            else -> String.format(Locale.US, "%.1f MB", kb / 1024.0)
        }
    }

    /**
     * Strips `.pdf` extension and sanitizes a filename into a clean document title.
     */
    fun cleanTitleFromFilename(rawName: String?): String {
        val base = rawName
            ?.trim()
            ?.removeSuffix(".pdf")
            ?.removeSuffix(".PDF")
            ?.replace('_', ' ')
            ?.trim()
            .orEmpty()
        return base.ifBlank { "Untitled Document" }
    }

    fun resolveDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    /**
     * Copies a user-picked PDF into app-private storage with size limit and `%PDF-` magic-byte validation.
     */
    suspend fun importPdfFromUri(context: Context, uri: Uri): PdfImportResult = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri)
        val cleanTitle = cleanTitleFromFilename(displayName)
        val destFile = File(libraryDir(context), "pdf_${UUID.randomUUID()}.pdf")
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return@withContext PdfImportResult.Failure(PdfImportResult.Reason.READ_ERROR)

            var totalBytes = 0L
            input.use { stream ->
                val header = ByteArray(PDF_MAGIC.size)
                var headerRead = 0
                while (headerRead < PDF_MAGIC.size) {
                    val n = stream.read(header, headerRead, PDF_MAGIC.size - headerRead)
                    if (n <= 0) break
                    headerRead += n
                }
                if (!hasPdfHeader(header, headerRead)) {
                    return@withContext PdfImportResult.Failure(PdfImportResult.Reason.INVALID_PDF)
                }

                FileOutputStream(destFile).use { out ->
                    out.write(header, 0, headerRead)
                    totalBytes += headerRead
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_PDF_BYTES) {
                            runCatching { out.close() }
                            runCatching { destFile.delete() }
                            return@withContext PdfImportResult.Failure(PdfImportResult.Reason.TOO_LARGE)
                        }
                        out.write(buffer, 0, read)
                    }
                    out.flush()
                }
            }
            PdfImportResult.Success(
                filePath = destFile.absolutePath,
                displayTitle = cleanTitle,
                sizeBytes = totalBytes
            )
        } catch (_: Exception) {
            runCatching { destFile.delete() }
            PdfImportResult.Failure(PdfImportResult.Reason.READ_ERROR)
        }
    }

    /**
     * Reads a PDF file safely into bytes for admin upload (enforces `MAX_PDF_BYTES`).
     */
    suspend fun readPdfBytesSafely(context: Context, uri: Uri): PdfImportResult = withContext(Dispatchers.IO) {
        importPdfFromUri(context, uri)
    }

    /**
     * Creates a destination file inside `library_pdfs/` for downloading an admin-curated PDF.
     */
    fun createCloudDownloadFile(context: Context, docId: String): File {
        val safeId = docId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(libraryDir(context), "cloud_$safeId.pdf")
    }

    /**
     * Deletes a PDF file only if it lives inside the app-private `library_pdfs/` directory.
     */
    fun deleteOwnedPdfFile(context: Context, path: String) {
        if (path.isBlank()) return
        runCatching {
            val target = File(path).canonicalFile
            val root = libraryDir(context).canonicalFile
            if (target.path.startsWith(root.path + File.separator) && target.exists()) {
                target.delete()
            }
        }
    }

    /**
     * Opens an owned PDF file safely via `FileProvider` in an external viewer app.
     * Returns `false` if the file is missing or no PDF viewer app is installed.
     */
    fun openPdfExternally(context: Context, filePath: String): Boolean {
        if (filePath.isBlank()) return false
        val file = File(filePath)
        if (!file.exists()) return false
        return try {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }
}
