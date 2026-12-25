package com.example.widget

import android.content.Context
import com.example.data.model.TimetableItem
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

data class WidgetClassSlot(
    val dayOfWeek: Int, // 1 = Monday .. 7 = Sunday
    val startTime: String, // "HH:mm"
    val endTime: String,   // "HH:mm"
    val courseCode: String,
    val courseName: String,
    val room: String
)

data class NextClassResult(
    val badge: String,      // e.g. "NOW", "NEXT TODAY", "TOMORROW", "MON"
    val title: String,      // courseCode or courseName
    val subtitle: String,   // full courseName or status hint
    val timeAndRoom: String // e.g. "10:00 – 12:00 • Hall A"
)

object NextClassSnapshotStore {
    private const val PREFS = "studysync_widget_next_class"
    private const val KEY_SLOTS_JSON = "slots_json"

    fun saveFromEntities(context: Context, entities: List<TimetableItem>) {
        val arr = JSONArray()
        entities.filter { it.isEnabled }.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("d", e.dayOfWeek)
                    put("s", e.startTime)
                    put("e", e.endTime)
                    put("c", e.courseCode)
                    put("n", e.courseName)
                    put("r", e.room)
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SLOTS_JSON, arr.toString())
            .apply()
    }

    fun loadSlots(context: Context): List<WidgetClassSlot> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SLOTS_JSON, null)
            ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        WidgetClassSlot(
                            dayOfWeek = o.optInt("d", 1),
                            startTime = o.optString("s"),
                            endTime = o.optString("e"),
                            courseCode = o.optString("c"),
                            courseName = o.optString("n"),
                            room = o.optString("r")
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun parseMinutesOfDay(hhMm: String): Int? {
        val parts = hhMm.trim().split(":")
        if (parts.size < 2) return null
        val h = parts[0].trim().toIntOrNull() ?: return null
        val m = parts[1].trim().take(2).toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun resolveNextClass(
        slots: List<WidgetClassSlot>,
        isoDayOfWeek: Int, // 1 = Monday .. 7 = Sunday
        currentMinuteOfDay: Int
    ): NextClassResult {
        if (slots.isEmpty()) {
            return NextClassResult(
                badge = "TIMETABLE",
                title = "No classes saved",
                subtitle = "Open the app to sync your timetable",
                timeAndRoom = "Tap to open"
            )
        }

        // 1. Check today for ongoing or upcoming class
        val todayCandidates = slots
            .filter { it.dayOfWeek == isoDayOfWeek }
            .mapNotNull { slot ->
                val start = parseMinutesOfDay(slot.startTime) ?: return@mapNotNull null
                val end = parseMinutesOfDay(slot.endTime) ?: (start + 60)
                if (end > currentMinuteOfDay) Triple(slot, start, end) else null
            }
            .sortedBy { it.second }

        if (todayCandidates.isNotEmpty()) {
            val (slot, start, end) = todayCandidates.first()
            val isOngoing = currentMinuteOfDay in start until end
            return formatSlotResult(
                slot = slot,
                badge = if (isOngoing) "IN PROGRESS" else "NEXT TODAY"
            )
        }

        // 2. Otherwise search next 7 days
        for (offset in 1..7) {
            val targetDay = ((isoDayOfWeek - 1 + offset) % 7) + 1
            val nextDaySlot = slots
                .filter { it.dayOfWeek == targetDay }
                .minByOrNull { parseMinutesOfDay(it.startTime) ?: Int.MAX_VALUE }
            if (nextDaySlot != null) {
                val badge = if (offset == 1) "TOMORROW" else shortDayName(targetDay)
                return formatSlotResult(slot = nextDaySlot, badge = badge)
            }
        }

        return NextClassResult(
            badge = "ALL CLEAR",
            title = "No upcoming classes",
            subtitle = "Enjoy your free time",
            timeAndRoom = "Tap to view timetable"
        )
    }

    fun resolveCurrentNextClass(context: Context, nowMillis: Long = System.currentTimeMillis()): NextClassResult {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isoDay = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return resolveNextClass(loadSlots(context), isoDay, minuteOfDay)
    }

    fun formatMmSs(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    private fun formatSlotResult(slot: WidgetClassSlot, badge: String): NextClassResult {
        val code = slot.courseCode.trim()
        val name = slot.courseName.trim()
        val title = when {
            code.isNotEmpty() -> code
            name.isNotEmpty() -> name
            else -> "Class"
        }
        val subtitle = when {
            name.isNotEmpty() && !name.equals(title, ignoreCase = true) -> name
            else -> "Scheduled session"
        }
        val roomPart = slot.room.trim().takeIf { it.isNotEmpty() }?.let { " • $it" }.orEmpty()
        val timePart = listOf(slot.startTime.trim(), slot.endTime.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" – ")
            .ifEmpty { "Upcoming" }
        return NextClassResult(
            badge = badge,
            title = title,
            subtitle = subtitle,
            timeAndRoom = "$timePart$roomPart"
        )
    }

    private fun shortDayName(isoDay: Int): String = when (isoDay) {
        1 -> "MONDAY"
        2 -> "TUESDAY"
        3 -> "WEDNESDAY"
        4 -> "THURSDAY"
        5 -> "FRIDAY"
        6 -> "SATURDAY"
        else -> "SUNDAY"
    }
}
