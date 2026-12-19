package com.example.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Hardware-backed Android Keystore AES-256-GCM encryption helper.
 * - Secures session tokens, database encryption key material, and local Diary media at rest.
 * - Never embeds a static passphrase in the binary; wraps random keys inside AndroidKeyStore.
 */
object AppCryptoHelper {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "studysync_master_aes_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_BYTES = 12
    private const val PREFIX_STR_V1 = "v1:"
    private val FILE_MAGIC = byteArrayOf('E'.code.toByte(), 'N'.code.toByte(), 'C'.code.toByte(), '1'.code.toByte())

    private const val DB_KEY_PREFS = "studysync_db_key_prefs"
    private const val KEY_WRAPPED_DB_KEY = "wrapped_db_key_v1"

    @Volatile
    private var robolectricTestKey: SecretKey? = null

    private fun isRobolectricRuntime(): Boolean =
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    @Synchronized
    private fun getOrCreateMasterKey(): SecretKey {
        if (isRobolectricRuntime()) {
            val existing = robolectricTestKey
            if (existing != null) return existing
            val keyBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
            return SecretKeySpec(keyBytes, "AES").also { robolectricTestKey = it }
        }

        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existingEntry = keyStore.getEntry(MASTER_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existingEntry != null) {
            return existingEntry.secretKey
        }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun encryptString(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        val encrypted = encryptBytesInternal(plaintext.toByteArray(Charsets.UTF_8), includeHeader = false)
        return PREFIX_STR_V1 + Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    fun decryptString(encoded: String): String {
        if (encoded.isBlank()) return ""
        if (!encoded.startsWith(PREFIX_STR_V1)) return ""
        return runCatching {
            val raw = Base64.decode(encoded.removePrefix(PREFIX_STR_V1), Base64.NO_WRAP)
            if (raw.size <= IV_BYTES) return@runCatching ""
            val iv = raw.copyOfRange(0, IV_BYTES)
            val cipherBytes = raw.copyOfRange(IV_BYTES, raw.size)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun isEncryptedBytes(data: ByteArray): Boolean {
        if (data.size <= FILE_MAGIC.size + IV_BYTES) return false
        for (i in FILE_MAGIC.indices) {
            if (data[i] != FILE_MAGIC[i]) return false
        }
        return true
    }

    fun encryptBytes(plain: ByteArray): ByteArray =
        encryptBytesInternal(plain, includeHeader = true)

    fun decryptBytes(data: ByteArray): ByteArray {
        if (!isEncryptedBytes(data)) return data // Legacy plaintext file compatibility
        val ivStart = FILE_MAGIC.size
        val cipherStart = ivStart + IV_BYTES
        val iv = data.copyOfRange(ivStart, cipherStart)
        val cipherBytes = data.copyOfRange(cipherStart, data.size)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherBytes)
    }

    private fun encryptBytesInternal(plain: ByteArray, includeHeader: Boolean): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plain)
        val headerSize = if (includeHeader) FILE_MAGIC.size else 0
        return ByteArray(headerSize + iv.size + encrypted.size).also { out ->
            if (includeHeader) {
                System.arraycopy(FILE_MAGIC, 0, out, 0, FILE_MAGIC.size)
            }
            System.arraycopy(iv, 0, out, headerSize, iv.size)
            System.arraycopy(encrypted, 0, out, headerSize + iv.size, encrypted.size)
        }
    }

    fun encryptFile(plainBytes: ByteArray, destFile: File) {
        val ciphertext = encryptBytes(plainBytes)
        FileOutputStream(destFile).use { out ->
            out.write(ciphertext)
            out.flush()
        }
    }

    fun readDecryptedBytes(file: File): ByteArray? {
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            val raw = file.readBytes()
            decryptBytes(raw)
        }.getOrNull()
    }

    /**
     * Generates (once per install) and Hardware-Keystore-wraps a random 32-byte key
     * for SQLCipher Room database encryption. Never uses a hardcoded passphrase.
     */
    @Synchronized
    fun getOrCreateDatabasePassphrase(context: Context): ByteArray {
        val prefs = context.applicationContext.getSharedPreferences(DB_KEY_PREFS, Context.MODE_PRIVATE)
        val existingWrapped = prefs.getString(KEY_WRAPPED_DB_KEY, "").orEmpty()
        if (existingWrapped.isNotBlank()) {
            val decoded = runCatching {
                val raw = Base64.decode(existingWrapped.removePrefix(PREFIX_STR_V1), Base64.NO_WRAP)
                val iv = raw.copyOfRange(0, IV_BYTES)
                val cipherBytes = raw.copyOfRange(IV_BYTES, raw.size)
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
                cipher.doFinal(cipherBytes)
            }.getOrNull()
            if (decoded != null && decoded.size >= 32) {
                return decoded
            }
        }
        val freshKey = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val wrapped = encryptBytesInternal(freshKey, includeHeader = false)
        val encoded = PREFIX_STR_V1 + Base64.encodeToString(wrapped, Base64.NO_WRAP)
        prefs.edit().putString(KEY_WRAPPED_DB_KEY, encoded).commit()
        return freshKey
    }
}
