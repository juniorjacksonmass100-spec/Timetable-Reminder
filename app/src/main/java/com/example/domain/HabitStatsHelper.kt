package com.example.domain

import com.example.data.model.HabitItemEntity
import com.example.data.model.HabitLogEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class HabitStats(
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val last7DaysCompleted: Int,
    val last7DaysPattern: List<Boolean>, // oldest -> today (size 7)
    val learnedBestHour: Int? // most common completion hour (0..23), null if < 2 logs
)

/**
 * Pure domain helper calculating habit streaks, 7-day history dots,
 * and learned best hour-of-day (reused by Phase 4's On-Device Smart Companion Engine).
 */
object HabitStatsHelper {

    fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(nowMillis)

    fun isoDayOfWeek(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
    }

    fun hourOfDay(nowMillis: Long = System.currentTimeMillis()): Int =
        Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)

    fun formatHourLabel(hour: Int): String {
        val safe = hour.coerceIn(0, 23)
        return String.format(Locale.US, "%02d:00", safe)
    }

    fun computeStats(
        habit: HabitItemEntity,
        allLogsForHabit: List<HabitLogEntity>,
        todayMillis: Long = System.currentTimeMillis()
    ): HabitStats {
        val activeLogs = allLogsForHabit.filter { !it.isDeleted && it.habitId == habit.id }
        val completedDates = activeLogs.map { it.dateKey }.toSet()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        // Last 7 days pattern (oldest to today)
        val last7 = mutableListOf<Boolean>()
        for (offset in 6 downTo 0) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = todayMillis
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            last7.add(sdf.format(cal.time) in completedDates)
        }

        // Current consecutive-day streak ending today or yesterday
        val todayKey = sdf.format(todayMillis)
        var currentStreak = 0
        val cursor = Calendar.getInstance().apply { timeInMillis = todayMillis }
        if (todayKey !in completedDates) {
            cursor.add(Calendar.DAY_OF_YEAR, -1)
        }
        for (i in 0 until 365) {
            val key = sdf.format(cursor.time)
            if (key in completedDates) {
                currentStreak++
                cursor.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }

        // Best consecutive-day streak across all logged dates
        var bestStreak = currentStreak
        if (completedDates.isNotEmpty()) {
            val sortedDates = completedDates.sorted()
            var run = 1
            for (i in 1 until sortedDates.size) {
                val prev = runCatching { sdf.parse(sortedDates[i - 1])?.time }.getOrNull()
                val curr = runCatching { sdf.parse(sortedDates[i])?.time }.getOrNull()
                if (prev != null && curr != null) {
                    val diffDays = Math.round((curr - prev).toDouble() / 86_400_000.0)
                    if (diffDays == 1L) {
                        run++
                    } else if (diffDays > 1L) {
                        run = 1
                    }
                    if (run > bestStreak) bestStreak = run
                }
            }
            if (1 > bestStreak) bestStreak = 1
        }

        val learnedHour = if (activeLogs.size >= 2) {
            activeLogs.groupingBy { it.hourOfDay.coerceIn(0, 23) }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
        } else {
            null
        }

        return HabitStats(
            currentStreakDays = currentStreak,
            bestStreakDays = bestStreak,
            last7DaysCompleted = last7.count { it },
            last7DaysPattern = last7,
            learnedBestHour = learnedHour
        )
    }
}
