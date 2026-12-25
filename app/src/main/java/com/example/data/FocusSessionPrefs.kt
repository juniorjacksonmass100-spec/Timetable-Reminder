package com.example.data

import android.content.Context
import android.content.SharedPreferences

data class PersistedFocusState(
    val durationMinutes: Int = 25,
    val modeLabel: String = "25m Pomodoro",
    val linkedCourseCode: String = "",
    val linkedCourseName: String = "",
    val soundMode: String = "CHIME",
    val ambientSoundKey: String = "sound_soft_piano",
    val chimeSoundKey: String = "sound_morning_chime",
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val remainingSeconds: Int = 25 * 60,
    val endEpochMillis: Long = 0L
)

object FocusSessionPrefs {
    private const val PREF_NAME = "studysync_focus_prefs"
    private const val KEY_DURATION_MINUTES = "duration_minutes"
    private const val KEY_MODE_LABEL = "mode_label"
    private const val KEY_COURSE_CODE = "course_code"
    private const val KEY_COURSE_NAME = "course_name"
    private const val KEY_SOUND_MODE = "sound_mode"
    private const val KEY_AMBIENT_KEY = "ambient_key"
    private const val KEY_CHIME_KEY = "chime_key"
    private const val KEY_IS_RUNNING = "is_running"
    private const val KEY_IS_PAUSED = "is_paused"
    private const val KEY_REMAINING_SECONDS = "remaining_seconds"
    private const val KEY_END_EPOCH_MILLIS = "end_epoch_millis"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun registerListener(
        context: Context,
        listener: SharedPreferences.OnSharedPreferenceChangeListener
    ) {
        getPrefs(context.applicationContext).registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(
        context: Context,
        listener: SharedPreferences.OnSharedPreferenceChangeListener
    ) {
        getPrefs(context.applicationContext).unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun saveRunningSession(
        context: Context,
        durationMinutes: Int,
        modeLabel: String,
        courseCode: String,
        courseName: String,
        soundMode: String,
        ambientKey: String,
        chimeKey: String,
        remainingSeconds: Int,
        endEpochMillis: Long
    ) {
        getPrefs(context).edit()
            .putInt(KEY_DURATION_MINUTES, durationMinutes)
            .putString(KEY_MODE_LABEL, modeLabel)
            .putString(KEY_COURSE_CODE, courseCode)
            .putString(KEY_COURSE_NAME, courseName)
            .putString(KEY_SOUND_MODE, soundMode)
            .putString(KEY_AMBIENT_KEY, ambientKey)
            .putString(KEY_CHIME_KEY, chimeKey)
            .putBoolean(KEY_IS_RUNNING, true)
            .putBoolean(KEY_IS_PAUSED, false)
            .putInt(KEY_REMAINING_SECONDS, remainingSeconds)
            .putLong(KEY_END_EPOCH_MILLIS, endEpochMillis)
            .apply()
        runCatching { com.example.widget.WidgetRefreshHelper.refreshFocusWidget(context) }
    }

    fun savePausedSession(
        context: Context,
        remainingSeconds: Int
    ) {
        getPrefs(context).edit()
            .putBoolean(KEY_IS_RUNNING, false)
            .putBoolean(KEY_IS_PAUSED, true)
            .putInt(KEY_REMAINING_SECONDS, remainingSeconds)
            .putLong(KEY_END_EPOCH_MILLIS, 0L)
            .apply()
        runCatching { com.example.widget.WidgetRefreshHelper.refreshFocusWidget(context) }
    }

    fun clearSession(context: Context) {
        getPrefs(context).edit()
            .putBoolean(KEY_IS_RUNNING, false)
            .putBoolean(KEY_IS_PAUSED, false)
            .putLong(KEY_END_EPOCH_MILLIS, 0L)
            .putInt(KEY_REMAINING_SECONDS, 0)
            .apply()
        runCatching { com.example.widget.WidgetRefreshHelper.refreshFocusWidget(context) }
    }

    fun loadSession(context: Context): PersistedFocusState {
        val p = getPrefs(context)
        return PersistedFocusState(
            durationMinutes = p.getInt(KEY_DURATION_MINUTES, 25),
            modeLabel = p.getString(KEY_MODE_LABEL, "25m Pomodoro") ?: "25m Pomodoro",
            linkedCourseCode = p.getString(KEY_COURSE_CODE, "") ?: "",
            linkedCourseName = p.getString(KEY_COURSE_NAME, "") ?: "",
            soundMode = p.getString(KEY_SOUND_MODE, "CHIME") ?: "CHIME",
            ambientSoundKey = p.getString(KEY_AMBIENT_KEY, "sound_soft_piano") ?: "sound_soft_piano",
            chimeSoundKey = p.getString(KEY_CHIME_KEY, "sound_morning_chime") ?: "sound_morning_chime",
            isRunning = p.getBoolean(KEY_IS_RUNNING, false),
            isPaused = p.getBoolean(KEY_IS_PAUSED, false),
            remainingSeconds = p.getInt(KEY_REMAINING_SECONDS, 25 * 60),
            endEpochMillis = p.getLong(KEY_END_EPOCH_MILLIS, 0L)
        )
    }

    private const val KEY_LAST_LOGGED_KEY = "last_logged_session_key"

    /**
     * Atomically claims a session key so competing paths (UI ticker, alarm receiver,
     * app resume, notification stop action) never drop or duplicate a Focus log.
     */
    @Synchronized
    fun tryClaimSessionLog(context: Context, sessionKey: String): Boolean {
        if (sessionKey.isBlank()) return true
        val p = getPrefs(context.applicationContext)
        val last = p.getString(KEY_LAST_LOGGED_KEY, "")
        if (last == sessionKey) return false
        p.edit().putString(KEY_LAST_LOGGED_KEY, sessionKey).commit()
        return true
    }
}
