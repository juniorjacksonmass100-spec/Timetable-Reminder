package com.example.security

import android.content.Context

/**
 * Hardware-Keystore-encrypted storage for Supabase session tokens (`access_token` and
 * `refresh_token`). Keeps sensitive bearer tokens out of plaintext SQLite tables.
 */
object EncryptedTokenStore {

    private const val PREFS_NAME = "studysync_secure_tokens"
    private const val KEY_ACCESS_TOKEN = "enc_access_token_v1"
    private const val KEY_REFRESH_TOKEN = "enc_refresh_token_v1"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun saveTokens(context: Context, accessToken: String, refreshToken: String) {
        val editor = prefs(context).edit()
        if (accessToken.isBlank()) {
            editor.remove(KEY_ACCESS_TOKEN)
        } else {
            editor.putString(KEY_ACCESS_TOKEN, AppCryptoHelper.encryptString(accessToken))
        }
        if (refreshToken.isBlank()) {
            editor.remove(KEY_REFRESH_TOKEN)
        } else {
            editor.putString(KEY_REFRESH_TOKEN, AppCryptoHelper.encryptString(refreshToken))
        }
        editor.apply()
    }

    @Synchronized
    fun getAccessToken(context: Context): String {
        val encrypted = prefs(context).getString(KEY_ACCESS_TOKEN, "").orEmpty()
        return AppCryptoHelper.decryptString(encrypted)
    }

    @Synchronized
    fun getRefreshToken(context: Context): String {
        val encrypted = prefs(context).getString(KEY_REFRESH_TOKEN, "").orEmpty()
        return AppCryptoHelper.decryptString(encrypted)
    }

    @Synchronized
    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }
}
