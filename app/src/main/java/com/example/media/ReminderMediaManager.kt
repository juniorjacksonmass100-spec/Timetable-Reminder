package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ImportedAudioResult(
    val soundKey: String,
    val displayName: String
)

object ReminderMediaManager {
    private const val ALARM_PHOTOS_DIR = "alarm_photos"
    private const val MAX_PHOTO_DIMENSION = 1600
    private const val MAX_PHOTO_BYTES = 15L * 1024L * 1024L

    fun getDisplayName(context: Context, uri: Uri, fallback: String): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
                    } else null
                } ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * Safely decodes and saves a user-picked alarm photo (from zero-permission Android Photo Picker)
     * as a downsampled JPEG inside app-private storage so alarms always render quickly offline.
     */
    fun saveAlarmPhoto(context: Context, sourceUri: Uri): String? {
        return try {
            val photosDir = File(context.filesDir, ALARM_PHOTOS_DIR).apply { mkdirs() }
            val tempFile = File(photosDir, "tmp_${System.currentTimeMillis()}.img")
            var totalBytes = 0L
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_PHOTO_BYTES) {
                            tempFile.delete()
                            return null
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return null

            if (totalBytes == 0L) {
                tempFile.delete()
                return null
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                tempFile.delete()
                return null
            }

            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_PHOTO_DIMENSION)
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOptions)
            tempFile.delete()
            if (decoded == null) return null

            val destFile = File(photosDir, "alarm_${System.currentTimeMillis()}.jpg")
            FileOutputStream(destFile).use { out ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            decoded.recycle()
            destFile.absolutePath
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    fun loadAlarmPhotoBitmap(path: String, maxDimension: Int = 1280): Bitmap? {
        if (path.isBlank()) return null
        return try {
            val file = File(path)
            if (!file.exists() || !file.isFile) return null
            val bytes = com.example.security.AppCryptoHelper.readDecryptedBytes(file) ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    fun deleteOwnedAlarmPhoto(context: Context, path: String) {
        if (path.isBlank()) return
        try {
            val photosDir = File(context.filesDir, ALARM_PHOTOS_DIR).canonicalFile
            val target = File(path).canonicalFile
            if (target.parentFile == photosDir && target.exists()) {
                target.delete()
            }
        } catch (_: Exception) {
        }
    }

    internal fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        var halfW = width
        var halfH = height
        while (halfW > maxDim || halfH > maxDim) {
            inSampleSize *= 2
            halfW /= 2
            halfH /= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    fun formatSnoozeWakeTime(nowMillis: Long, minutes: Int): String {
        val wakeMillis = nowMillis + minutes * 60_000L
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(wakeMillis))
    }
}
