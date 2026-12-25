package com.example.data

import android.content.Context

/**
 * Lightweight zero-migration store for the selected gallery theme ID and
 * Liquid Glass vs. Solid surface finish preference.
 */
object ThemeExperiencePrefs {
    private const val PREFS_NAME = "studysync_theme_experience_prefs"
    private const val KEY_THEME_ID = "selected_theme_id"
    private const val KEY_GLASS_MODE = "surface_glass_mode"

    fun getSelectedThemeId(context: Context): String =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_THEME_ID, "BLACK_GOLD")
            .orEmpty()
            .trim()
            .ifEmpty { "BLACK_GOLD" }

    fun setSelectedThemeId(context: Context, themeId: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_ID, themeId.trim().uppercase())
            .apply()
    }

    fun isGlassModeEnabled(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_GLASS_MODE, false)

    fun setGlassModeEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_GLASS_MODE, enabled)
            .apply()
    }
}
