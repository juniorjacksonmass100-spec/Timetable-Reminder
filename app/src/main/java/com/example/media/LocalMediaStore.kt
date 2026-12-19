package com.example.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class LocalAttachmentRef(
    val path: String,
    val displayName: String,
    val mimeType: String = "application/octet-stream"
)

data class MediaSaveResult(
    val success: Boolean,
    val path: String = "",
    val displayName: String = "",
    val mimeType: String = "",
    val errorMessage: String = ""
)

/**
 * Shared strictly device-local media store for Diary and Notes.
 * - Uses ImageDecoder on API 28+ (fixes HEIC/WebP, EXIF rotation, and double-stream OEM bugs).
 * - Falls back cleanly to a single-pass copy + BitmapFactory + ExifInterface on older devices.
 * - Stores files under `filesDir/<subdir>/` so no broad storage permissions are ever needed.
 */
object LocalMediaStore {

    const val DIR_DIARY_PHOTOS = "diary_photos"
    const val DIR_NOTE_PHOTOS = "note_photos"
    const val DIR_DIARY_ATTACHMENTS = "diary_attachments"
    const val DIR_NOTE_ATTACHMENTS = "note_attachments"

    private const val MAX_PHOTO_PX = 1600
    private const val MAX_ATTACHMENT_BYTES = 25L * 1024L * 1024L // 25 MB

    fun subdir(context: Context, name: String): File =
        File(context.filesDir, name).apply { mkdirs() }

    suspend fun saveLocalImageFromUri(
        context: Context,
        uri: Uri,
        subdirName: String,
        prefix: String = "img",
        encryptAtRest: Boolean = false
    ): MediaSaveResult = withContext(Dispatchers.IO) {
        val dir = subdir(context, subdirName)
        val destFile = File(dir, "${prefix}_${UUID.randomUUID()}.jpg")
        val tempRaw = File(context.cacheDir, "raw_${UUID.randomUUID()}.tmp")

        try {
            // Single-pass copy into cache first so flaky OEM/cloud ContentProviders are only read once
            val copiedBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempRaw).use { output ->
                    val count = input.copyTo(output)
                    output.flush()
                    count
                }
            } ?: return@withContext MediaSaveResult(
                success = false,
                errorMessage = "Could not open the selected image. Try picking a file stored on your device."
            )

            if (copiedBytes <= 0L || !tempRaw.exists()) {
                return@withContext MediaSaveResult(
                    success = false,
                    errorMessage = "The selected image appears to be empty."
                )
            }

            val bitmap = decodeDownscaledBitmap(tempRaw)
                ?: return@withContext MediaSaveResult(
                    success = false,
                    errorMessage = "Unsupported image format. Please choose a JPG, PNG, or WebP photo."
                )

            try {
                if (encryptAtRest) {
                    val baos = java.io.ByteArrayOutputStream()
                    val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 86, baos)
                    if (!ok) {
                        runCatching { destFile.delete() }
                        return@withContext MediaSaveResult(
                            success = false,
                            errorMessage = "Could not compress image for local saving."
                        )
                    }
                    com.example.security.AppCryptoHelper.encryptFile(baos.toByteArray(), destFile)
                } else {
                    FileOutputStream(destFile).use { out ->
                        val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
                        out.flush()
                        if (!ok) {
                            runCatching { destFile.delete() }
                            return@withContext MediaSaveResult(
                                success = false,
                                errorMessage = "Could not compress image for local saving."
                            )
                        }
                    }
                }
            } finally {
                bitmap.recycle()
            }

            MediaSaveResult(
                success = true,
                path = destFile.absolutePath,
                displayName = resolveDisplayName(context, uri, destFile.name),
                mimeType = "image/jpeg"
            )
        } catch (oom: OutOfMemoryError) {
            runCatching { destFile.delete() }
            MediaSaveResult(
                success = false,
                errorMessage = "Image is too large to process right now. Try a smaller photo."
            )
        } catch (e: Exception) {
            runCatching { destFile.delete() }
            MediaSaveResult(
                success = false,
                errorMessage = e.localizedMessage?.take(120)?.ifBlank { null }
                    ?: "Could not save photo from gallery."
            )
        } finally {
            runCatching { tempRaw.delete() }
        }
    }

    private fun decodeDownscaledBitmap(file: File): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val source = ImageDecoder.createSource(file)
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val maxSide = maxOf(w, h)
                    if (maxSide > MAX_PHOTO_PX) {
                        val scale = MAX_PHOTO_PX.toFloat() / maxSide.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            }
        }

        // Legacy fallback: bounds check + inSampleSize + manual EXIF rotation
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = ReminderMediaManager.computeInSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                MAX_PHOTO_PX
            )
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val rotationDegrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        return if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            if (rotated !== raw) raw.recycle()
            rotated
        } else {
            raw
        }
    }

    suspend fun saveLocalAttachmentFromUri(
        context: Context,
        uri: Uri,
        subdirName: String,
        encryptAtRest: Boolean = false
    ): MediaSaveResult = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri, "attachment")
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            ?.ifBlank { null } ?: "application/octet-stream"
        val ext = displayName.substringAfterLast('.', "")
            .filter { it.isLetterOrDigit() }
            .take(8)
            .lowercase()
            .let { if (it.isNotEmpty()) ".$it" else "" }

        val dir = subdir(context, subdirName)
        val destFile = File(dir, "att_${UUID.randomUUID()}$ext")

        try {
            val baos = if (encryptAtRest) java.io.ByteArrayOutputStream() else null
            var total = 0L
            val opened = context.contentResolver.openInputStream(uri)?.use { input ->
                val targetOut = baos ?: FileOutputStream(destFile)
                targetOut.use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_ATTACHMENT_BYTES) {
                            throw IllegalStateException("File exceeds 25 MB local attachment limit.")
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
                true
            } ?: false

            if (!opened || total <= 0L) {
                runCatching { destFile.delete() }
                return@withContext MediaSaveResult(
                    success = false,
                    errorMessage = "Could not read the selected file."
                )
            }

            if (encryptAtRest && baos != null) {
                com.example.security.AppCryptoHelper.encryptFile(baos.toByteArray(), destFile)
            }

            MediaSaveResult(
                success = true,
                path = destFile.absolutePath,
                displayName = displayName,
                mimeType = mime
            )
        } catch (e: Exception) {
            runCatching { destFile.delete() }
            MediaSaveResult(
                success = false,
                errorMessage = e.message ?: "Could not save attachment locally."
            )
        }
    }

    fun openAttachmentExternally(context: Context, ref: LocalAttachmentRef): Boolean {
        val file = File(ref.path)
        if (!file.exists()) return false
        return runCatching {
            val rawHeader = ByteArray(4)
            val isEncrypted = file.inputStream().use { it.read(rawHeader) == 4 } &&
                com.example.security.AppCryptoHelper.isEncryptedBytes(rawHeader + ByteArray(16))

            val fileToShare = if (isEncrypted) {
                val plainBytes = com.example.security.AppCryptoHelper.readDecryptedBytes(file) ?: return false
                val previewDir = File(context.cacheDir, "dec_preview").apply { mkdirs() }
                // Prune older decrypted preview files first
                previewDir.listFiles()?.forEach { old ->
                    if (System.currentTimeMillis() - old.lastModified() > 15 * 60_000L) {
                        runCatching { old.delete() }
                    }
                }
                val safeName = ref.displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { file.name }
                File(previewDir, safeName).also { temp ->
                    FileOutputStream(temp).use { out ->
                        out.write(plainBytes)
                        out.flush()
                    }
                }
            } else {
                file
            }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                fileToShare
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, ref.mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun deleteOwnedFile(context: Context, subdirName: String, path: String) {
        if (path.isBlank()) return
        runCatching {
            val target = File(path).canonicalFile
            val root = subdir(context, subdirName).canonicalFile
            if (target.path.startsWith(root.path + File.separator) && target.exists()) {
                target.delete()
            }
        }
    }

    fun resolveDisplayName(context: Context, uri: Uri, fallback: String): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx)?.trim()?.takeIf { it.isNotEmpty() } else null
                    } else null
                }
        }.getOrNull() ?: fallback
    }

    // --- JSON helpers for multi-photo & attachment lists stored in Room ---

    fun decodeStringList(json: String, legacySingle: String = ""): List<String> {
        val out = linkedSetOf<String>()
        if (legacySingle.isNotBlank()) out.add(legacySingle)
        if (json.isNotBlank() && json.trim() != "[]") {
            runCatching {
                val arr = JSONArray(json)
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "").trim()
                    if (v.isNotEmpty()) out.add(v)
                }
            }
        }
        return out.toList()
    }

    fun encodeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeAttachments(json: String): List<LocalAttachmentRef> {
        if (json.isBlank() || json.trim() == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val path = obj.optString("path", "").trim()
                    if (path.isNotEmpty()) {
                        add(
                            LocalAttachmentRef(
                                path = path,
                                displayName = obj.optString("name", File(path).name),
                                mimeType = obj.optString("mime", "application/octet-stream")
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeAttachments(items: List<LocalAttachmentRef>): String {
        val arr = JSONArray()
        items.filter { it.path.isNotBlank() }.distinctBy { it.path }.forEach { ref ->
            arr.put(
                JSONObject().apply {
                    put("path", ref.path)
                    put("name", ref.displayName)
                    put("mime", ref.mimeType)
                }
            )
        }
        return arr.toString()
    }
}
