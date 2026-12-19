package com.example.data

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

enum class StreakMilestoneStage {
    SPARK,      // Day 1
    FLAME,      // Days 2..6
    SCHOLAR,    // Days 7..13
    CHAMPION    // Days 14+
}

enum class StreakDayStatus {
    VISITED,
    FROZEN,
    TODAY_VISITED,
    MISSED,
    FUTURE
}

data class StreakWeekDayStatus(
    val dayOfWeek: Int, // 1 = Mon .. 7 = Sun
    val dateStr: String,
    val status: StreakDayStatus
)

data class AppStreakState(
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val totalVisitDays: Int = 0,
    val freezeCount: Int = 0,
    val maxFreezes: Int = AppStreakPrefs.MAX_FREEZE_DAYS,
    val lastVisitDate: String = "",
    val visitedDates: Set<String> = emptySet(),
    val frozenDates: Set<String> = emptySet(),
    val lastCelebratedDate: String = "",
    val pendingSync: Boolean = false
) {
    val stage: StreakMilestoneStage
        get() = when {
            currentStreak >= 14 -> StreakMilestoneStage.CHAMPION
            currentStreak >= 7 -> StreakMilestoneStage.SCHOLAR
            currentStreak >= 2 -> StreakMilestoneStage.FLAME
            else -> StreakMilestoneStage.SPARK
        }

    fun daysUntilNextFreeze(): Int {
        if (freezeCount >= maxFreezes) return 0
        val mod = currentStreak % AppStreakPrefs.DAYS_PER_FREEZE_EARN
        return if (mod == 0) AppStreakPrefs.DAYS_PER_FREEZE_EARN else AppStreakPrefs.DAYS_PER_FREEZE_EARN - mod
    }
}

data class StreakVisitOutcome(
    val state: AppStreakState,
    val isFirstVisitToday: Boolean,
    val wasStreakReset: Boolean,
    val previousStreakBeforeReset: Int,
    val freezesConsumedToday: Int,
    val freezeEarnedToday: Boolean,
    val shouldShowCelebrationDialog: Boolean
)

object AppStreakPrefs {
    const val MAX_FREEZE_DAYS = 2
    const val DAYS_PER_FREEZE_EARN = 7
    private const val MAX_STORED_HISTORY_DAYS = 35
    private const val PREF_NAME = "studysync_app_streak_prefs"

    private const val KEY_CURRENT_STREAK = "current_streak"
    private const val KEY_BEST_STREAK = "best_streak"
    private const val KEY_TOTAL_VISIT_DAYS = "total_visit_days"
    private const val KEY_FREEZE_COUNT = "freeze_count"
    private const val KEY_LAST_VISIT_DATE = "last_visit_date"
    private const val KEY_VISITED_DATES_CSV = "visited_dates_csv"
    private const val KEY_FROZEN_DATES_CSV = "frozen_dates_csv"
    private const val KEY_LAST_CELEBRATED_DATE = "last_celebrated_date"
    private const val KEY_PENDING_SYNC = "pending_sync"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    private fun scopePrefix(userId: String): String {
        val clean = userId.trim().ifBlank { "guest" }
        return "${clean}_"
    }

    fun todayDateStr(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date(nowMillis))
    }

    internal fun parseEpochDay(dateStr: String): Long? {
        val parts = dateStr.trim().split("-")
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }
        return TimeUnit.MILLISECONDS.toDays(cal.timeInMillis)
    }

    internal fun formatEpochDay(epochDay: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            timeInMillis = TimeUnit.DAYS.toMillis(epochDay) + TimeUnit.HOURS.toMillis(12)
        }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    private fun parseDateSet(csv: String?): Set<String> {
        if (csv.isNullOrBlank()) return emptySet()
        return csv.split(",")
            .map { it.trim() }
            .filter { parseEpochDay(it) != null }
            .toSet()
    }

    private fun pruneDateHistory(dates: Set<String>): Set<String> {
        return dates
            .mapNotNull { str -> parseEpochDay(str)?.let { day -> day to str } }
            .sortedBy { it.first }
            .takeLast(MAX_STORED_HISTORY_DAYS)
            .map { it.second }
            .toSet()
    }

    fun loadState(context: Context, userId: String): AppStreakState {
        val p = getPrefs(context)
        val prefix = scopePrefix(userId)
        return AppStreakState(
            currentStreak = p.getInt(prefix + KEY_CURRENT_STREAK, 0).coerceAtLeast(0),
            bestStreak = p.getInt(prefix + KEY_BEST_STREAK, 0).coerceAtLeast(0),
            totalVisitDays = p.getInt(prefix + KEY_TOTAL_VISIT_DAYS, 0).coerceAtLeast(0),
            freezeCount = p.getInt(prefix + KEY_FREEZE_COUNT, 0).coerceIn(0, MAX_FREEZE_DAYS),
            lastVisitDate = p.getString(prefix + KEY_LAST_VISIT_DATE, "").orEmpty().trim(),
            visitedDates = parseDateSet(p.getString(prefix + KEY_VISITED_DATES_CSV, "")),
            frozenDates = parseDateSet(p.getString(prefix + KEY_FROZEN_DATES_CSV, "")),
            lastCelebratedDate = p.getString(prefix + KEY_LAST_CELEBRATED_DATE, "").orEmpty().trim(),
            pendingSync = p.getBoolean(prefix + KEY_PENDING_SYNC, false)
        )
    }

    fun saveState(context: Context, userId: String, state: AppStreakState) {
        val p = getPrefs(context)
        val prefix = scopePrefix(userId)
        val prunedVisited = pruneDateHistory(state.visitedDates).sorted().joinToString(",")
        val prunedFrozen = pruneDateHistory(state.frozenDates).sorted().joinToString(",")
        p.edit()
            .putInt(prefix + KEY_CURRENT_STREAK, state.currentStreak.coerceAtLeast(0))
            .putInt(prefix + KEY_BEST_STREAK, state.bestStreak.coerceAtLeast(0))
            .putInt(prefix + KEY_TOTAL_VISIT_DAYS, state.totalVisitDays.coerceAtLeast(0))
            .putInt(prefix + KEY_FREEZE_COUNT, state.freezeCount.coerceIn(0, MAX_FREEZE_DAYS))
            .putString(prefix + KEY_LAST_VISIT_DATE, state.lastVisitDate)
            .putString(prefix + KEY_VISITED_DATES_CSV, prunedVisited)
            .putString(prefix + KEY_FROZEN_DATES_CSV, prunedFrozen)
            .putString(prefix + KEY_LAST_CELEBRATED_DATE, state.lastCelebratedDate)
            .putBoolean(prefix + KEY_PENDING_SYNC, state.pendingSync)
            .apply()
    }

    fun markCelebratedToday(context: Context, userId: String, dateStr: String = todayDateStr()): AppStreakState {
        val current = loadState(context, userId)
        if (current.lastCelebratedDate == dateStr) return current
        val updated = current.copy(lastCelebratedDate = dateStr)
        saveState(context, userId, updated)
        return updated
    }

    fun markSynced(context: Context, userId: String): AppStreakState {
        val current = loadState(context, userId)
        if (!current.pendingSync) return current
        val updated = current.copy(pendingSync = false)
        saveState(context, userId, updated)
        return updated
    }

    /**
     * Merges remote cloud streak snapshot (from Supabase profiles) into local storage.
     * Supports restoring streak history on reinstall/new device while preserving newer offline visits.
     */
    fun mergeCloudState(
        context: Context,
        userId: String,
        cloudCurrentStreak: Int,
        cloudBestStreak: Int,
        cloudTotalVisitDays: Int,
        cloudFreezeCount: Int,
        cloudLastVisitDate: String,
        cloudVisitedDatesCsv: String,
        cloudFrozenDatesCsv: String
    ): AppStreakState {
        val local = loadState(context, userId)
        val cloudLastDay = parseEpochDay(cloudLastVisitDate)
        val localLastDay = parseEpochDay(local.lastVisitDate)

        if (cloudLastDay == null && cloudCurrentStreak <= 0 && cloudBestStreak <= 0 && cloudTotalVisitDays <= 0) {
            return local
        }

        val mergedVisited = pruneDateHistory(local.visitedDates + parseDateSet(cloudVisitedDatesCsv))
        val mergedFrozen = pruneDateHistory(local.frozenDates + parseDateSet(cloudFrozenDatesCsv))
        val mergedBest = maxOf(local.bestStreak, cloudBestStreak)
        val mergedTotal = maxOf(local.totalVisitDays, cloudTotalVisitDays, mergedVisited.size)

        val useCloudHead = when {
            localLastDay == null && cloudLastDay != null -> true
            localLastDay != null && cloudLastDay != null && cloudLastDay > localLastDay -> true
            localLastDay != null && cloudLastDay != null && cloudLastDay == localLastDay ->
                cloudCurrentStreak > local.currentStreak
            else -> false
        }

        val merged = if (useCloudHead) {
            local.copy(
                currentStreak = cloudCurrentStreak.coerceAtLeast(0),
                bestStreak = mergedBest,
                totalVisitDays = mergedTotal,
                freezeCount = cloudFreezeCount.coerceIn(0, MAX_FREEZE_DAYS),
                lastVisitDate = cloudLastVisitDate.trim(),
                visitedDates = mergedVisited,
                frozenDates = mergedFrozen,
                pendingSync = local.pendingSync || localLastDay != cloudLastDay
            )
        } else {
            local.copy(
                bestStreak = mergedBest,
                totalVisitDays = mergedTotal,
                visitedDates = mergedVisited,
                frozenDates = mergedFrozen,
                pendingSync = local.pendingSync || (localLastDay != cloudLastDay)
            )
        }
        saveState(context, userId, merged)
        return merged
    }

    /**
     * Records a user visit on [dateStr] (yyyy-MM-dd) and applies consecutive-day,
     * 2-day max Streak Freeze protection, and soft-reset rules.
     */
    fun recordVisitForDate(
        context: Context,
        userId: String,
        dateStr: String = todayDateStr()
    ): StreakVisitOutcome {
        val current = loadState(context, userId)
        val todayDay = parseEpochDay(dateStr) ?: return StreakVisitOutcome(
            state = current,
            isFirstVisitToday = false,
            wasStreakReset = false,
            previousStreakBeforeReset = 0,
            freezesConsumedToday = 0,
            freezeEarnedToday = false,
            shouldShowCelebrationDialog = false
        )
        val lastDay = parseEpochDay(current.lastVisitDate)

        // First ever recorded visit for this account on this device (and no cloud history yet)
        if (lastDay == null) {
            val updated = current.copy(
                currentStreak = 1,
                bestStreak = maxOf(1, current.bestStreak),
                totalVisitDays = maxOf(1, current.totalVisitDays),
                freezeCount = current.freezeCount.coerceIn(0, MAX_FREEZE_DAYS),
                lastVisitDate = dateStr,
                visitedDates = pruneDateHistory(current.visitedDates + dateStr),
                pendingSync = true
            )
            saveState(context, userId, updated)
            return StreakVisitOutcome(
                state = updated,
                isFirstVisitToday = true,
                wasStreakReset = false,
                previousStreakBeforeReset = 0,
                freezesConsumedToday = 0,
                freezeEarnedToday = false,
                shouldShowCelebrationDialog = current.lastCelebratedDate != dateStr
            )
        }

        val dayDiff = (todayDay - lastDay).toInt()

        // Same day revisit (or clock moved slightly backward)
        if (dayDiff <= 0) {
            val fixedVisited = if (dateStr !in current.visitedDates && dayDiff == 0) {
                current.copy(visitedDates = pruneDateHistory(current.visitedDates + dateStr)).also {
                    saveState(context, userId, it)
                }
            } else {
                current
            }
            return StreakVisitOutcome(
                state = fixedVisited,
                isFirstVisitToday = false,
                wasStreakReset = false,
                previousStreakBeforeReset = 0,
                freezesConsumedToday = 0,
                freezeEarnedToday = false,
                shouldShowCelebrationDialog = false
            )
        }

        // Consecutive next day
        if (dayDiff == 1) {
            val nextStreak = current.currentStreak + 1
            val hitMilestone = nextStreak > 0 && nextStreak % DAYS_PER_FREEZE_EARN == 0
            val earnedFreeze = hitMilestone && current.freezeCount < MAX_FREEZE_DAYS
            val nextFreezes = if (earnedFreeze) {
                (current.freezeCount + 1).coerceAtMost(MAX_FREEZE_DAYS)
            } else {
                current.freezeCount
            }
            val updated = current.copy(
                currentStreak = nextStreak,
                bestStreak = maxOf(current.bestStreak, nextStreak),
                totalVisitDays = current.totalVisitDays + 1,
                freezeCount = nextFreezes,
                lastVisitDate = dateStr,
                visitedDates = pruneDateHistory(current.visitedDates + dateStr),
                pendingSync = true
            )
            saveState(context, userId, updated)
            return StreakVisitOutcome(
                state = updated,
                isFirstVisitToday = true,
                wasStreakReset = false,
                previousStreakBeforeReset = 0,
                freezesConsumedToday = 0,
                freezeEarnedToday = earnedFreeze,
                shouldShowCelebrationDialog = current.lastCelebratedDate != dateStr
            )
        }

        // Missed one or more calendar days (dayDiff >= 2)
        val missedDays = dayDiff - 1
        return if (missedDays <= current.freezeCount) {
            // Saved by Streak Freeze (up to 2 missed days protected!)
            val newlyFrozen = (1..missedDays).map { offset ->
                formatEpochDay(lastDay + offset)
            }.toSet()
            val afterConsumeFreezes = (current.freezeCount - missedDays).coerceAtLeast(0)
            val nextStreak = current.currentStreak + 1
            val hitMilestone = nextStreak > 0 && nextStreak % DAYS_PER_FREEZE_EARN == 0
            val earnedFreeze = hitMilestone && afterConsumeFreezes < MAX_FREEZE_DAYS
            val finalFreezes = if (earnedFreeze) {
                (afterConsumeFreezes + 1).coerceAtMost(MAX_FREEZE_DAYS)
            } else {
                afterConsumeFreezes
            }
            val updated = current.copy(
                currentStreak = nextStreak,
                bestStreak = maxOf(current.bestStreak, nextStreak),
                totalVisitDays = current.totalVisitDays + 1,
                freezeCount = finalFreezes,
                lastVisitDate = dateStr,
                visitedDates = pruneDateHistory(current.visitedDates + dateStr),
                frozenDates = pruneDateHistory(current.frozenDates + newlyFrozen),
                pendingSync = true
            )
            saveState(context, userId, updated)
            StreakVisitOutcome(
                state = updated,
                isFirstVisitToday = true,
                wasStreakReset = false,
                previousStreakBeforeReset = 0,
                freezesConsumedToday = missedDays,
                freezeEarnedToday = earnedFreeze,
                shouldShowCelebrationDialog = current.lastCelebratedDate != dateStr
            )
        } else {
            // Missed more days than available freezes -> soft fresh start at Day 1
            val previous = current.currentStreak
            val updated = current.copy(
                currentStreak = 1,
                bestStreak = maxOf(current.bestStreak, 1),
                totalVisitDays = current.totalVisitDays + 1,
                freezeCount = 0,
                lastVisitDate = dateStr,
                visitedDates = pruneDateHistory(current.visitedDates + dateStr),
                pendingSync = true
            )
            saveState(context, userId, updated)
            StreakVisitOutcome(
                state = updated,
                isFirstVisitToday = true,
                wasStreakReset = previous > 0,
                previousStreakBeforeReset = previous,
                freezesConsumedToday = 0,
                freezeEarnedToday = false,
                shouldShowCelebrationDialog = current.lastCelebratedDate != dateStr
            )
        }
    }

    /**
     * Builds Mon..Sun (1..7) visual check-in statuses for the week containing [todayDateStr].
     */
    fun buildCurrentWeekDays(
        state: AppStreakState,
        todayStr: String = todayDateStr()
    ): List<StreakWeekDayStatus> {
        val todayDay = parseEpochDay(todayStr) ?: return emptyList()
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            timeInMillis = TimeUnit.DAYS.toMillis(todayDay) + TimeUnit.HOURS.toMillis(12)
        }
        val isoDow = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
        val mondayEpochDay = todayDay - (isoDow - 1)
        return (0 until 7).map { offset ->
            val dow = offset + 1
            val dayEpoch = mondayEpochDay + offset
            val dayStr = formatEpochDay(dayEpoch)
            val status = when {
                dayStr == todayStr && dayStr in state.visitedDates -> StreakDayStatus.TODAY_VISITED
                dayStr == todayStr -> StreakDayStatus.FUTURE
                dayEpoch > todayDay -> StreakDayStatus.FUTURE
                dayStr in state.visitedDates -> StreakDayStatus.VISITED
                dayStr in state.frozenDates -> StreakDayStatus.FROZEN
                else -> StreakDayStatus.MISSED
            }
            StreakWeekDayStatus(
                dayOfWeek = dow,
                dateStr = dayStr,
                status = status
            )
        }
    }

    /**
     * Grants a bonus streak freeze from Achievement rewards if below `MAX_FREEZE_DAYS`.
     * Returns true if a freeze was actually added.
     */
    fun grantBonusFreeze(context: Context, userId: String): Boolean {
        val current = loadState(context, userId)
        if (current.freezeCount >= MAX_FREEZE_DAYS) return false
        saveState(
            context = context,
            userId = userId,
            state = current.copy(
                freezeCount = (current.freezeCount + 1).coerceAtMost(MAX_FREEZE_DAYS),
                pendingSync = true
            )
        )
        return true
    }
}

