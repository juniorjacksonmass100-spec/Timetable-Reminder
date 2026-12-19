package com.example.security

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.media.ReminderMediaManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

/**
 * Device-local privacy lock and owned photo helper for the strictly local Personal Diary.
 * - Never stores plaintext PINs (uses random 16-byte salt + SHA-256 + constant-time compare).
 * - Optionally delegates to Android's system screen lock / biometric credential check when available.
 * - Prefs file (`studysync_diary_lock_prefs`) and `diary_photos/` are excluded from cloud backups.
 */
object DiaryLockManager {

    const val PREFS_NAME = "studysync_diary_lock_prefs"
    private const val KEY_PIN_SALT_HEX = "pin_salt_hex"
    private const val KEY_PIN_HASH_HEX = "pin_hash_hex"
    private const val KEY_USE_DEVICE_LOCK = "use_device_lock"
    private const val PHOTOS_DIR = "diary_photos"
    private const val MAX_PHOTO_PX = 1600

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isPinEnabled(context: Context): Boolean {
        val p = prefs(context)
        return !p.getString(KEY_PIN_HASH_HEX, "").isNullOrBlank() &&
            !p.getString(KEY_PIN_SALT_HEX, "").isNullOrBlank()
    }

    fun isDeviceLockEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_USE_DEVICE_LOCK, false) && isDeviceLockAvailable(context)

    fun isAnyLockEnabled(context: Context): Boolean =
        isPinEnabled(context) || isDeviceLockEnabled(context)

    fun isDeviceLockAvailable(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return km.isDeviceSecure
    }

    @Suppress("DEPRECATION")
    fun createDeviceUnlockIntent(context: Context, title: String, description: String): Intent? {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return null
        if (!km.isDeviceSecure) return null
        return km.createConfirmDeviceCredentialIntent(title, description)
    }

    /**
     * Pure helper for hashing a PIN with a salt (used in unit tests too).
     */
    fun hashPinHex(pin: String, saltBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(saltBytes)
        digest.update(pin.toByteArray(Charsets.UTF_8))
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun isValidPinFormat(pin: String): Boolean =
        pin.length in 4..6 && pin.all { it.isDigit() }

    fun setPin(context: Context, pin: String): Boolean {
        if (!isValidPinFormat(pin)) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val hashHex = hashPinHex(pin, salt)
        prefs(context).edit()
            .putString(KEY_PIN_SALT_HEX, saltHex)
            .putString(KEY_PIN_HASH_HEX, hashHex)
            .apply()
        return true
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val p = prefs(context)
        val saltHex = p.getString(KEY_PIN_SALT_HEX, "").orEmpty()
        val storedHex = p.getString(KEY_PIN_HASH_HEX, "").orEmpty()
        if (saltHex.isBlank() || storedHex.isBlank()) return false
        val salt = runCatching { hexToBytes(saltHex) }.getOrNull() ?: return false
        val candidateHex = hashPinHex(pin, salt)
        return MessageDigest.isEqual(
            candidateHex.toByteArray(Charsets.UTF_8),
            storedHex.toByteArray(Charsets.UTF_8)
        )
    }

    fun clearPin(context: Context) {
        prefs(context).edit()
            .remove(KEY_PIN_SALT_HEX)
            .remove(KEY_PIN_HASH_HEX)
            .apply()
    }

    fun setDeviceLockEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_USE_DEVICE_LOCK, enabled)
            .apply()
    }

    private const val KEY_DIARY_THEME = "diary_paper_theme"

    fun getDiaryTheme(context: Context): String =
        prefs(context).getString(KEY_DIARY_THEME, "PARCHMENT").orEmpty().ifBlank { "PARCHMENT" }

    fun setDiaryTheme(context: Context, themeKey: String) {
        prefs(context).edit()
            .putString(KEY_DIARY_THEME, themeKey.trim().uppercase())
            .apply()
    }

    fun clearAllLockPrefs(context: Context) {
        prefs(context).edit().clear().apply()
    }

    private fun hexToBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0)
        return ByteArray(hex.length / 2) { i ->
            hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    // --- Strictly Local Diary Photos ---

    fun diaryPhotosDir(context: Context): File =
        File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }

    suspend fun saveDiaryPhotoFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val destFile = File(diaryPhotosDir(context), "diary_${UUID.randomUUID()}.jpg")
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            } ?: return@withContext null

            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext null

            val sampleSize = ReminderMediaManager.computeInSampleSize(
                boundsOpts.outWidth,
                boundsOpts.outHeight,
                MAX_PHOTO_PX
            )
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            try {
                FileOutputStream(destFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    out.flush()
                }
            } finally {
                bitmap.recycle()
            }
            destFile.absolutePath
        } catch (_: Exception) {
            runCatching { destFile.delete() }
            null
        }
    }

    fun deleteOwnedDiaryPhoto(context: Context, path: String) {
        if (path.isBlank()) return
        runCatching {
            val target = File(path).canonicalFile
            val root = diaryPhotosDir(context).canonicalFile
            if (target.path.startsWith(root.path + File.separator) && target.exists()) {
                target.delete()
            }
        }
    }
}
