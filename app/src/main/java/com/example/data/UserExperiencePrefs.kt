package com.example.data

import android.content.Context
import java.util.Calendar
import java.util.Locale

/**
 * Lightweight local preferences for onboarding personalization (nickname & animated
 * post-signup wizard state) and weekly progress check-in cadence. Stored outside Room
 * so encrypted database upgrades stay schema-stable.
 */
object UserExperiencePrefs {
    private const val PREFS_NAME = "studysync_user_experience_prefs"
    private const val KEY_NICKNAME = "user_nickname"
    private const val KEY_WIZARD_PENDING = "onboarding_wizard_pending"
    private const val KEY_WIZARD_DONE = "onboarding_wizard_done"
    private const val KEY_WEEKLY_REVIEW_SHOWN_KEY = "weekly_review_shown_week_key"
    private const val KEY_WEEKLY_NOTIF_SENT_KEY = "weekly_notif_sent_week_key"
    private const val KEY_FOCUS_INTENTION = "onboarding_focus_intention"
    private const val KEY_HAPTICS_ENABLED = "ios_style_haptics_enabled"
    private const val KEY_HAPTIC_STRENGTH = "ios_style_haptic_strength"

    enum class HapticStrength(
        val labelEn: String,
        val labelSw: String,
        val tickScale: Float,
        val clickScale: Float,
        val confirmPrimaryScale: Float,
        val confirmSecondaryScale: Float
    ) {
        LIGHT("Light", "Laini", 0.38f, 0.44f, 0.34f, 0.48f),
        NORMAL("Normal", "Wastani", 0.62f, 0.70f, 0.52f, 0.74f),
        CRISP("Crisp", "Thabiti", 0.86f, 0.94f, 0.76f, 0.96f);

        companion object {
            fun fromStored(raw: String?): HapticStrength =
                entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NORMAL
        }
    }

    const val ENDED_EARLY_SUFFIX = " • Ended early"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getNickname(context: Context): String =
        prefs(context).getString(KEY_NICKNAME, "").orEmpty().trim()

    fun setNickname(context: Context, nickname: String) {
        prefs(context).edit().putString(KEY_NICKNAME, nickname.trim()).apply()
    }

    fun getFocusIntention(context: Context): String =
        prefs(context).getString(KEY_FOCUS_INTENTION, "").orEmpty().trim()

    fun setFocusIntention(context: Context, intention: String) {
        prefs(context).edit().putString(KEY_FOCUS_INTENTION, intention.trim()).apply()
    }

    fun isHapticsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HAPTICS_ENABLED, false)

    fun setHapticsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
    }

    fun getHapticStrength(context: Context): HapticStrength =
        HapticStrength.fromStored(prefs(context).getString(KEY_HAPTIC_STRENGTH, HapticStrength.NORMAL.name))

    fun setHapticStrength(context: Context, strength: HapticStrength) {
        prefs(context).edit().putString(KEY_HAPTIC_STRENGTH, strength.name).apply()
    }

    /**
     * Resolves the friendly name shown in greetings, preferring the saved nickname,
     * falling back to the first word of the profile full name.
     */
    fun resolveGreetingName(nickname: String, fullName: String, fallback: String): String {
        val nick = nickname.trim()
        if (nick.isNotEmpty()) return nick
        val first = fullName.trim().substringBefore(" ").trim()
        return first.ifEmpty { fallback }
    }

    fun isWizardPending(context: Context): Boolean {
        val p = prefs(context)
        return p.getBoolean(KEY_WIZARD_PENDING, false) && !p.getBoolean(KEY_WIZARD_DONE, false)
    }

    fun markWizardPendingForNewSignup(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_WIZARD_PENDING, true)
            .putBoolean(KEY_WIZARD_DONE, false)
            .apply()
    }

    fun markWizardCompleted(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_WIZARD_PENDING, false)
            .putBoolean(KEY_WIZARD_DONE, true)
            .apply()
    }

    /**
     * Sunday-anchored week key so Sunday and the following Monday share the SAME key.
     * Example: Sunday Dec 20 and Monday Dec 21 both map to "2026-W52".
     * That ensures opening on Sunday prevents a duplicate prompt on Monday, while
     * skipping Sunday lets Monday catch up automatically.
     */
    fun sundayAnchoredWeekKey(cal: Calendar = Calendar.getInstance()): String {
        val copy = (cal.clone() as Calendar).apply {
            firstDayOfWeek = Calendar.SUNDAY
            minimalDaysInFirstWeek = 1
        }
        val year = copy.get(Calendar.YEAR)
        val week = copy.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%04d-W%02d", year, week)
    }

    /**
     * Pure predicate deciding whether the weekly progress check-in popup should appear.
     * Triggers on Sunday (any hour) or Monday (only if not yet shown for this Sunday-anchored week).
     */
    fun shouldShowWeeklyCheckIn(cal: Calendar, lastShownWeekKey: String): Boolean {
        val day = cal.get(Calendar.DAY_OF_WEEK)
        if (day != Calendar.SUNDAY && day != Calendar.MONDAY) return false
        return lastShownWeekKey.trim() != sundayAnchoredWeekKey(cal)
    }

    fun shouldShowWeeklyCheckInNow(context: Context, cal: Calendar = Calendar.getInstance()): Boolean {
        val last = prefs(context).getString(KEY_WEEKLY_REVIEW_SHOWN_KEY, "").orEmpty()
        return shouldShowWeeklyCheckIn(cal, last)
    }

    fun markWeeklyCheckInShown(context: Context, cal: Calendar = Calendar.getInstance()) {
        prefs(context).edit()
            .putString(KEY_WEEKLY_REVIEW_SHOWN_KEY, sundayAnchoredWeekKey(cal))
            .apply()
    }

    /**
     * Pure predicate deciding whether the Sunday 9:00 AM notification should fire.
     */
    fun shouldSendWeeklyNotification(cal: Calendar, lastSentWeekKey: String): Boolean {
        val day = cal.get(Calendar.DAY_OF_WEEK)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        if (day != Calendar.SUNDAY || hour < 9) return false
        return lastSentWeekKey.trim() != sundayAnchoredWeekKey(cal)
    }

    fun getLastWeeklyNotifKey(context: Context): String =
        prefs(context).getString(KEY_WEEKLY_NOTIF_SENT_KEY, "").orEmpty()

    fun markWeeklyNotifSent(context: Context, cal: Calendar = Calendar.getInstance()) {
        prefs(context).edit()
            .putString(KEY_WEEKLY_NOTIF_SENT_KEY, sundayAnchoredWeekKey(cal))
            .apply()
    }

    /**
     * Computes whole elapsed minutes for a focus session; returns 0 if under 60 seconds.
     */
    fun computeElapsedFocusMinutes(
        durationMinutes: Int,
        remainingSeconds: Int,
        isRunning: Boolean,
        endEpochMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val totalSec = (durationMinutes.coerceAtLeast(1)) * 60
        val effectiveRemainingSec = if (isRunning && endEpochMillis > 0L) {
            ((endEpochMillis - nowMillis) / 1000L).toInt().coerceIn(0, totalSec)
        } else {
            remainingSeconds.coerceIn(0, totalSec)
        }
        val elapsedSec = (totalSec - effectiveRemainingSec).coerceAtLeast(0)
        if (elapsedSec < 60) return 0
        return (elapsedSec / 60).coerceIn(1, durationMinutes.coerceAtLeast(1))
    }

    fun formatFocusModeLabel(modeLabel: String, endedEarly: Boolean): String {
        val clean = modeLabel.removeSuffix(ENDED_EARLY_SUFFIX).trim()
        return if (endedEarly) "$clean$ENDED_EARLY_SUFFIX" else clean
    }

    fun isEndedEarlyFocusLabel(modeLabel: String): Boolean =
        modeLabel.endsWith(ENDED_EARLY_SUFFIX, ignoreCase = true)
}
