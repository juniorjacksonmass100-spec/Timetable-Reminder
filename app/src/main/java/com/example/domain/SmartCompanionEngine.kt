package com.example.domain

import com.example.data.model.AssignmentEntity
import com.example.data.model.FocusSessionEntity
import com.example.data.model.HabitItemEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.PersonalGoalEntity
import com.example.data.model.RoutineLogEntity
import com.example.data.model.TimetableItem
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

data class StudyWindow(
    val startTime: String,
    val endTime: String,
    val durationMinutes: Int
)

enum class SmartSuggestionKind {
    URGENT_ASSIGNMENT,
    NEXT_CLASS,
    STUDY_WINDOW,
    HABIT_NUDGE,
    GOAL_PROGRESS,
    EVENING_REFLECT
}

data class SmartSuggestion(
    val id: String,
    val kind: SmartSuggestionKind,
    val title: String,
    val detail: String,
    val targetRoute: String, // "TIMETABLE", "ASSIGNMENTS", "FOCUS", "HABITS", "GOALS", "DIARY", "LIBRARY"
    val priority: Int
)

data class SmartDailySnapshot(
    val nextActivityHeadline: String,
    val nextActivitySubtitle: String,
    val freeStudyWindows: List<StudyWindow>,
    val learnedPeakHour: Int?,
    val suggestions: List<SmartSuggestion>,
    val morningPlanSummary: String,
    val eveningSummary: String
)

/**
 * 100% offline, on-device deterministic learning & daily planning engine.
 * Combines timetable gaps, assignment urgency, habit logs, routine logs, and focus sessions
 * to predict next activities, discover free study windows, learn peak hours, and draft
 * concise Morning Plan / Evening Summary insights with zero cloud AI calls.
 */
object SmartCompanionEngine {

    private const val DAY_START_MIN = 8 * 60   // 08:00
    private const val DAY_END_MIN = 20 * 60    // 20:00
    private const val MIN_WINDOW_MIN = 45

    fun parseMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatMinutes(totalMin: Int): String {
        val clamped = totalMin.coerceIn(0, 23 * 60 + 59)
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }

    /**
     * Finds gaps of at least 45 minutes between today's scheduled lectures (08:00–20:00).
     */
    fun findFreeStudyWindows(
        todayClasses: List<TimetableItem>,
        currentMinutes: Int = 0
    ): List<StudyWindow> {
        val busy = todayClasses
            .filter { it.isEnabled }
            .mapNotNull { item ->
                val s = parseMinutes(item.startTime) ?: return@mapNotNull null
                val e = parseMinutes(item.endTime) ?: return@mapNotNull null
                if (e > s) s to e else null
            }
            .sortedBy { it.first }

        val merged = mutableListOf<Pair<Int, Int>>()
        for (slot in busy) {
            if (merged.isEmpty() || slot.first > merged.last().second) {
                merged.add(slot)
            } else {
                val last = merged.removeAt(merged.lastIndex)
                merged.add(last.first to maxOf(last.second, slot.second))
            }
        }

        val scanStart = maxOf(DAY_START_MIN, currentMinutes)
        if (scanStart >= DAY_END_MIN) return emptyList()

        val windows = mutableListOf<StudyWindow>()
        var cursor = scanStart
        for ((busyStart, busyEnd) in merged) {
            if (busyEnd <= cursor) continue
            if (busyStart > cursor) {
                val gapEnd = minOf(busyStart, DAY_END_MIN)
                val dur = gapEnd - cursor
                if (dur >= MIN_WINDOW_MIN) {
                    windows.add(StudyWindow(formatMinutes(cursor), formatMinutes(gapEnd), dur))
                }
            }
            cursor = maxOf(cursor, busyEnd)
            if (cursor >= DAY_END_MIN) break
        }
        if (cursor < DAY_END_MIN && (DAY_END_MIN - cursor) >= MIN_WINDOW_MIN) {
            windows.add(StudyWindow(formatMinutes(cursor), formatMinutes(DAY_END_MIN), DAY_END_MIN - cursor))
        }
        return windows.take(3)
    }

    /**
     * Learns the user's most productive hour-of-day from focus, habit, and routine completions.
     */
    fun learnPeakProductivityHour(
        focusSessions: List<FocusSessionEntity>,
        habitLogs: List<HabitLogEntity>,
        routineLogs: List<RoutineLogEntity>
    ): Int? {
        val buckets = mutableMapOf<Int, Int>()
        val cal = Calendar.getInstance()
        focusSessions.forEach { fs ->
            cal.timeInMillis = fs.completedAtMillis
            val h = cal.get(Calendar.HOUR_OF_DAY)
            buckets[h] = (buckets[h] ?: 0) + 2 // weight deep-work sessions higher
        }
        habitLogs.filter { !it.isDeleted }.forEach { hl ->
            val h = hl.hourOfDay.coerceIn(0, 23)
            buckets[h] = (buckets[h] ?: 0) + 1
        }
        routineLogs.forEach { rl ->
            cal.timeInMillis = rl.completedAtMillis
            val h = cal.get(Calendar.HOUR_OF_DAY)
            buckets[h] = (buckets[h] ?: 0) + 1
        }
        val totalSignals = buckets.values.sum()
        if (totalSignals < 3) return null
        return buckets.maxByOrNull { it.value }?.key
    }

    fun isQuietHour(hour: Int, quietStart: Int = 22, quietEnd: Int = 6): Boolean {
        return if (quietStart > quietEnd) {
            hour >= quietStart || hour < quietEnd
        } else {
            hour in quietStart until quietEnd
        }
    }

    fun decodeCooldowns(json: String): Map<String, Long> {
        if (json.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            val map = mutableMapOf<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optLong(k, 0L)
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun encodeCooldowns(map: Map<String, Long>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    fun buildSnapshot(
        allTimetables: List<TimetableItem>,
        assignments: List<AssignmentEntity>,
        habits: List<HabitItemEntity>,
        habitLogs: List<HabitLogEntity>,
        goals: List<PersonalGoalEntity>,
        focusSessions: List<FocusSessionEntity>,
        routineLogs: List<RoutineLogEntity>,
        dismissedCooldowns: Map<String, Long> = emptyMap(),
        isSwahili: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): SmartDailySnapshot {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isoDay = HabitStatsHelper.isoDayOfWeek(nowMillis)
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val todayKey = HabitStatsHelper.todayDateKey(nowMillis)

        val todayClasses = allTimetables
            .filter { it.isEnabled && it.dayOfWeek == isoDay }
            .sortedBy { parseMinutes(it.startTime) ?: 0 }

        val windows = findFreeStudyWindows(todayClasses, nowMinutes)
        val peakHour = learnPeakProductivityHour(focusSessions, habitLogs, routineLogs)

        val upcomingClass = todayClasses.firstOrNull { item ->
            val endMin = parseMinutes(item.endTime) ?: return@firstOrNull false
            endMin > nowMinutes
        }

        val urgentAssignments = assignments
            .filter { !it.isCompleted && it.dueDateTimeMillis >= nowMillis - 3_600_000L }
            .sortedBy { it.dueDateTimeMillis }
        val dueSoon = urgentAssignments.firstOrNull { it.dueDateTimeMillis - nowMillis <= 48L * 3_600_000L }

        val completedTodayHabitIds = habitLogs
            .filter { !it.isDeleted && it.dateKey == todayKey }
            .map { it.habitId }
            .toSet()
        val pendingHabits = habits.filter { !it.isDeleted && !it.isArchived && it.isScheduledOn(isoDay) && it.id !in completedTodayHabitIds }
        val activeGoals = goals.filter { !it.isDeleted && !it.isCompleted }

        val focusMinutesToday = focusSessions
            .filter { HabitStatsHelper.todayDateKey(it.completedAtMillis) == todayKey }
            .sumOf { it.durationMinutes }

        // Predicted next activity headline
        val nextHeadline: String
        val nextSub: String
        when {
            upcomingClass != null -> {
                nextHeadline = "${upcomingClass.startTime} · ${upcomingClass.courseName}"
                nextSub = if (isSwahili) {
                    "${upcomingClass.type} • ${upcomingClass.room}"
                } else {
                    "${upcomingClass.type} • ${upcomingClass.room}"
                }
            }
            dueSoon != null -> {
                nextHeadline = dueSoon.title
                nextSub = if (isSwahili) "Kazi ya karibu • ${dueSoon.courseName}" else "Upcoming deadline • ${dueSoon.courseName}"
            }
            pendingHabits.isNotEmpty() -> {
                val h = pendingHabits.first()
                nextHeadline = h.title
                nextSub = if (isSwahili) "Tabia ya leo • ${h.preferredTime}" else "Today's habit • ${h.preferredTime}"
            }
            else -> {
                nextHeadline = if (isSwahili) "Uko huru kwa sasa" else "Clear schedule ahead"
                nextSub = if (isSwahili) "Muda mzuri wa kujisomea au kupumzika" else "Great time to review notes or recharge"
            }
        }

        // Candidate suggestion cards ranked by priority
        val candidates = mutableListOf<SmartSuggestion>()

        if (dueSoon != null) {
            candidates.add(
                SmartSuggestion(
                    id = "urgent_assignment_${dueSoon.id}",
                    kind = SmartSuggestionKind.URGENT_ASSIGNMENT,
                    title = if (isSwahili) "Kazi inakaribia" else "Upcoming deadline",
                    detail = if (isSwahili) "${dueSoon.title} (${dueSoon.courseName}) — anza mapema."
                    else "${dueSoon.title} (${dueSoon.courseName}) is due within 48h.",
                    targetRoute = "ASSIGNMENTS",
                    priority = 100
                )
            )
        }

        if (windows.isNotEmpty()) {
            val w = windows.first()
            candidates.add(
                SmartSuggestion(
                    id = "study_window_${w.startTime}",
                    kind = SmartSuggestionKind.STUDY_WINDOW,
                    title = if (isSwahili) "Dirisha la kujisomea: ${w.startTime}–${w.endTime}" else "Free study window: ${w.startTime}–${w.endTime}",
                    detail = if (isSwahili) "Una dakika ${w.durationMinutes} wazi. Anza kipindi cha Focus."
                    else "${w.durationMinutes} min open between classes. Perfect for a Focus block.",
                    targetRoute = "FOCUS",
                    priority = 90
                )
            )
        }

        if (pendingHabits.isNotEmpty()) {
            val h = pendingHabits.first()
            val stats = HabitStatsHelper.computeStats(h, habitLogs, nowMillis)
            val bestHint = stats.learnedBestHour?.let { HabitStatsHelper.formatHourLabel(it) } ?: h.preferredTime
            candidates.add(
                SmartSuggestion(
                    id = "habit_nudge_${h.id}",
                    kind = SmartSuggestionKind.HABIT_NUDGE,
                    title = if (isSwahili) "Endeleza tabia: ${h.title}" else "Keep going: ${h.title}",
                    detail = if (isSwahili) "Huikamilisha zaidi karibu na $bestHint."
                    else "You usually nail this around $bestHint.",
                    targetRoute = "HABITS",
                    priority = 80
                )
            )
        }

        if (activeGoals.isNotEmpty()) {
            val g = activeGoals.minByOrNull { it.progressFraction() } ?: activeGoals.first()
            val pct = (g.progressFraction() * 100f).toInt()
            candidates.add(
                SmartSuggestion(
                    id = "goal_progress_${g.id}",
                    kind = SmartSuggestionKind.GOAL_PROGRESS,
                    title = if (isSwahili) "Lengo: ${g.title}" else "Goal check-in: ${g.title}",
                    detail = if (isSwahili) "Umefika $pct% — kamilisha hatua moja leo."
                    else "Currently at $pct% — complete one step today.",
                    targetRoute = "GOALS",
                    priority = 70
                )
            )
        }

        val suggestions = candidates
            .filter { cand ->
                val until = dismissedCooldowns[cand.id] ?: 0L
                nowMillis >= until
            }
            .sortedByDescending { it.priority }
            .take(3)

        val morningPlan = if (isSwahili) {
            "Leo una vipindi ${todayClasses.size}, kazi ${urgentAssignments.size} zinazosubiri, na tabia ${pendingHabits.size} za kukamilisha."
        } else {
            "Today: ${todayClasses.size} class(es), ${urgentAssignments.size} upcoming task(s), and ${pendingHabits.size} habit(s) left."
        }

        val eveningSummary = if (isSwahili) {
            "Muhtasari wa leo: dakika $focusMinutesToday za Focus, tabia ${completedTodayHabitIds.size} zimekamilika."
        } else {
            "Today's recap: $focusMinutesToday min of focus and ${completedTodayHabitIds.size} habit(s) completed."
        }

        return SmartDailySnapshot(
            nextActivityHeadline = nextHeadline,
            nextActivitySubtitle = nextSub,
            freeStudyWindows = windows,
            learnedPeakHour = peakHour,
            suggestions = suggestions,
            morningPlanSummary = morningPlan,
            eveningSummary = eveningSummary
        )
    }
}
