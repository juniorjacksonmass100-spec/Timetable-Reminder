package com.example.security

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PinVerifyResult(
    val success: Boolean,
    val isLockedOut: Boolean = false,
    val lockoutSecondsRemaining: Int = 0,
    val remainingAttemptsBeforeLockout: Int = DiaryLockManager.MAX_ATTEMPTS_BEFORE_LOCKOUT
)

/**
 * Device-local privacy lock and encrypted owned media helper for the strictly local Personal Diary.
 * - Uses PBKDF2WithHmacSHA256 (120,000 iterations + 16-byte salt + constant-time verify) with
 *   transparent upgrade from legacy salted SHA-256 PINs.
 * - Enforces exponential brute-force lockout after consecutive incorrect attempts.
 * - Supports modern BiometricPrompt (biometric + device credential) with fallback.
 * - Encrypts Diary photos and attachments on disk via Android Keystore AES-256-GCM.
 */
object DiaryLockManager {

    const val PREFS_NAME = "studysync_diary_lock_prefs"
    private const val KEY_PIN_SALT_HEX = "pin_salt_hex"
    private const val KEY_PIN_HASH_HEX = "pin_hash_hex"
    private const val KEY_USE_DEVICE_LOCK = "use_device_lock"
    private const val KEY_FAILED_ATTEMPTS = "pin_failed_attempts"
    private const val KEY_LOCKOUT_UNTIL_MS = "pin_lockout_until_ms"
    private const val KEY_LOCKOUT_LEVEL = "pin_lockout_level"
    private const val PHOTOS_DIR = "diary_photos"

    const val MAX_ATTEMPTS_BEFORE_LOCKOUT = 5
    private const val PBKDF2_ITERATIONS = 120_000
    private const val PBKDF2_PREFIX = "v2$120000$"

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
        val canBiometric = runCatching {
            val bm = BiometricManager.from(context)
            bm.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            ) == BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)
        if (canBiometric) return true
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return km.isDeviceSecure
    }

    fun authenticateWithBiometric(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFallbackToKeyguardOrError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onFallbackToKeyguardOrError(errString.toString())
                }
            }
        )
        val info = runCatching {
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                .build()
        }.getOrNull()

        if (info != null) {
            runCatching { prompt.authenticate(info) }
                .onFailure { onFallbackToKeyguardOrError(it.message ?: "Biometric unavailable") }
        } else {
            onFallbackToKeyguardOrError("Biometric prompt unavailable")
        }
    }

    @Suppress("DEPRECATION")
    fun createDeviceUnlockIntent(context: Context, title: String, description: String): Intent? {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return null
        if (!km.isDeviceSecure) return null
        return km.createConfirmDeviceCredentialIntent(title, description)
    }

    /**
     * Strong PBKDF2-HMAC-SHA256 key derivation for PINs.
     */
    fun hashPinHex(pin: String, saltBytes: ByteArray): String {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(pin.toCharArray(), saltBytes, PBKDF2_ITERATIONS, 256)
        val derived = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return PBKDF2_PREFIX + derived.joinToString("") { "%02x".format(it) }
    }

    private fun hashLegacySha256Hex(pin: String, saltBytes: ByteArray): String {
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
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
            .putInt(KEY_LOCKOUT_LEVEL, 0)
            .apply()
        return true
    }

    fun getLockoutSecondsRemaining(context: Context, nowMillis: Long = System.currentTimeMillis()): Int {
        val until = prefs(context).getLong(KEY_LOCKOUT_UNTIL_MS, 0L)
        if (until <= nowMillis) return 0
        return ((until - nowMillis + 999L) / 1000L).toInt().coerceAtLeast(1)
    }

    fun verifyPin(context: Context, pin: String): Boolean =
        verifyPinDetailed(context, pin).success

    fun verifyPinDetailed(
        context: Context,
        pin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): PinVerifyResult {
        val p = prefs(context)
        val existingLockSec = getLockoutSecondsRemaining(context, nowMillis)
        if (existingLockSec > 0) {
            return PinVerifyResult(
                success = false,
                isLockedOut = true,
                lockoutSecondsRemaining = existingLockSec,
                remainingAttemptsBeforeLockout = 0
            )
        }

        val saltHex = p.getString(KEY_PIN_SALT_HEX, "").orEmpty()
        val storedHex = p.getString(KEY_PIN_HASH_HEX, "").orEmpty()
        if (saltHex.isBlank() || storedHex.isBlank()) {
            return PinVerifyResult(success = false)
        }
        val salt = runCatching { hexToBytes(saltHex) }.getOrNull() ?: return PinVerifyResult(success = false)

        val isV2 = storedHex.startsWith(PBKDF2_PREFIX)
        val candidateHex = if (isV2) {
            hashPinHex(pin, salt)
        } else {
            hashLegacySha256Hex(pin, salt)
        }
        val matches = MessageDigest.isEqual(
            candidateHex.toByteArray(Charsets.UTF_8),
            storedHex.toByteArray(Charsets.UTF_8)
        )

        if (matches) {
            val editor = p.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
                .putInt(KEY_LOCKOUT_LEVEL, 0)
            // Transparently upgrade legacy SHA-256 PINs to 120k-round PBKDF2
            if (!isV2) {
                editor.putString(KEY_PIN_HASH_HEX, hashPinHex(pin, salt))
            }
            editor.apply()
            return PinVerifyResult(success = true)
        }

        val attempts = p.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
        if (attempts >= MAX_ATTEMPTS_BEFORE_LOCKOUT) {
            val level = (p.getInt(KEY_LOCKOUT_LEVEL, 0) + 1).coerceAtMost(4)
            val lockSec = when (level) {
                1 -> 30
                2 -> 60
                3 -> 120
                else -> 300
            }
            p.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putInt(KEY_LOCKOUT_LEVEL, level)
                .putLong(KEY_LOCKOUT_UNTIL_MS, nowMillis + lockSec * 1000L)
                .apply()
            return PinVerifyResult(
                success = false,
                isLockedOut = true,
                lockoutSecondsRemaining = lockSec,
                remainingAttemptsBeforeLockout = 0
            )
        } else {
            p.edit().putInt(KEY_FAILED_ATTEMPTS, attempts).apply()
            return PinVerifyResult(
                success = false,
                isLockedOut = false,
                lockoutSecondsRemaining = 0,
                remainingAttemptsBeforeLockout = MAX_ATTEMPTS_BEFORE_LOCKOUT - attempts
            )
        }
    }

    fun clearPin(context: Context) {
        prefs(context).edit()
            .remove(KEY_PIN_SALT_HEX)
            .remove(KEY_PIN_HASH_HEX)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
            .putInt(KEY_LOCKOUT_LEVEL, 0)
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

    // --- Strictly Local Encrypted Diary Photos ---

    fun diaryPhotosDir(context: Context): File =
        File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }

    suspend fun saveDiaryPhotoFromUri(context: Context, uri: Uri): String? =
        saveDiaryPhotoResult(context, uri).takeIf { it.success }?.path

    suspend fun saveDiaryPhotoResult(
        context: Context,
        uri: Uri
    ): com.example.media.MediaSaveResult =
        com.example.media.LocalMediaStore.saveLocalImageFromUri(
            context = context,
            uri = uri,
            subdirName = PHOTOS_DIR,
            prefix = "diary",
            encryptAtRest = true
        )

    fun deleteOwnedDiaryPhoto(context: Context, path: String) {
        com.example.media.LocalMediaStore.deleteOwnedFile(context, PHOTOS_DIR, path)
    }
}
