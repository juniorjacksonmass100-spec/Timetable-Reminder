package com.example.ui

import android.content.Context

/**
 * Tiny synchronous cache of whether a signed-in session exists on this device.
 * Room remains the source of truth; this avoids any frame-0 flash on cold start.
 */
object SessionPrefs {
    private const val PREFS_NAME = "studysync_session_prefs"
    private const val KEY_IS_LOGGED_IN = "is_logged_in"

    fun isLoggedIn(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_IS_LOGGED_IN, false)
    }

    fun setLoggedIn(context: Context, loggedIn: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_IS_LOGGED_IN, false) != loggedIn) {
            prefs.edit().putBoolean(KEY_IS_LOGGED_IN, loggedIn).apply()
        }
    }
}
