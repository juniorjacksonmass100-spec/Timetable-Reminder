package com.example.data

import com.example.data.model.TimetableItem

/**
 * Finds the most recently ended enabled class within a 0–120 minute post-lecture window
 * that has not been rated or dismissed today.
 */
object LectureCheckInHelper {
    const val CHECK_IN_WINDOW_MINUTES = 120

    fun parseMinutesOfDay(hhMm: String): Int? {
        val parts = hhMm.trim().split(":")
        if (parts.size < 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    fun sessionKey(dateKey: String, item: TimetableItem): String =
        "${dateKey}_${item.courseCode}_${item.endTime}"

    fun findRecentlyEndedLecture(
        todaySessions: List<TimetableItem>,
        nowMinutesOfDay: Int,
        dismissedKeys: Set<String>,
        dateKey: String
    ): TimetableItem? {
        return todaySessions
            .filter { it.isEnabled }
            .mapNotNull { item ->
                val endMin = parseMinutesOfDay(item.endTime) ?: return@mapNotNull null
                val elapsed = nowMinutesOfDay - endMin
                if (elapsed in 0..CHECK_IN_WINDOW_MINUTES && sessionKey(dateKey, item) !in dismissedKeys) {
                    item to endMin
                } else {
                    null
                }
            }
            .maxByOrNull { it.second }
            ?.first
    }
}
