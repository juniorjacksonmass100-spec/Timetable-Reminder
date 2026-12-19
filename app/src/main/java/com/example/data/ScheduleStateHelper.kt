package com.example.data

import com.example.data.model.TimetableItem
import java.util.Calendar

sealed class HeroScheduleState {
    data class UpcomingOrActive(
        val item: TimetableItem,
        val isLiveNow: Boolean
    ) : HeroScheduleState()

    data class AllDoneForToday(
        val completedTodayCount: Int,
        val nextScheduledDayName: String?,
        val nextDayFirstClass: TimetableItem?
    ) : HeroScheduleState()

    data class NoClassesToday(
        val nextScheduledDayName: String?,
        val nextDayFirstClass: TimetableItem?
    ) : HeroScheduleState()
}

object ScheduleStateHelper {

    fun calendarDayToIsoDay(calendarDayOfWeek: Int): Int {
        return when (calendarDayOfWeek) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    fun dayOfWeekToName(dayOfWeek: Int, lang: String = "en"): String {
        val strings = com.example.i18n.stringsFor(lang)
        return when (dayOfWeek) {
            1 -> strings.monday
            2 -> strings.tuesday
            3 -> strings.wednesday
            4 -> strings.thursday
            5 -> strings.friday
            6 -> strings.saturday
            7 -> strings.sunday
            else -> strings.monday
        }
    }

    private val BRACKETED_EXAM_DATE_REGEX = Regex(
        """\[[A-Za-z]{3,9}\s+(\d{1,2})(?:st|nd|rd|th)?\s+([A-Za-z]{3,9})\]""",
        RegexOption.IGNORE_CASE
    )

    private fun parseMonthToken(token: String): Int? = when (token.lowercase().take(3)) {
        "jan" -> Calendar.JANUARY
        "feb" -> Calendar.FEBRUARY
        "mar" -> Calendar.MARCH
        "apr" -> Calendar.APRIL
        "may" -> Calendar.MAY
        "jun" -> Calendar.JUNE
        "jul" -> Calendar.JULY
        "aug" -> Calendar.AUGUST
        "sep" -> Calendar.SEPTEMBER
        "oct" -> Calendar.OCTOBER
        "nov" -> Calendar.NOVEMBER
        "dec" -> Calendar.DECEMBER
        else -> null
    }

    /**
     * Parses a bracketed date label such as `[Sat 12th Dec]` from an exam/test title
     * relative to [referenceCal], handling Dec/Jan year rollover safely.
     */
    fun parseBracketedExamDate(
        courseName: String,
        referenceCal: Calendar = Calendar.getInstance()
    ): Calendar? {
        val match = BRACKETED_EXAM_DATE_REGEX.find(courseName) ?: return null
        val day = match.groupValues[1].toIntOrNull() ?: return null
        val month = parseMonthToken(match.groupValues[2]) ?: return null
        if (day !in 1..31) return null

        val refYear = referenceCal.get(Calendar.YEAR)
        val refMonth = referenceCal.get(Calendar.MONTH)
        val year = when {
            (month - refMonth) > 6 -> refYear - 1
            (refMonth - month) > 6 -> refYear + 1
            else -> refYear
        }
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, day.coerceAtMost(maxDay))
        }
    }

    /**
     * Returns true when [item] is a dated exam/test session (type Test/Exam/Midterm)
     * whose bracketed date has strictly passed before today's local date.
     */
    fun isExpiredExamSession(
        item: TimetableItem,
        todayCal: Calendar = Calendar.getInstance()
    ): Boolean {
        val t = item.type.trim().lowercase()
        val isExamType = t == "test" || t == "exam" || t == "midterm"
        if (!isExamType) return false

        val examDate = parseBracketedExamDate(item.courseName, todayCal) ?: return false
        val todayStart = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, todayCal.get(Calendar.YEAR))
            set(Calendar.MONTH, todayCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, todayCal.get(Calendar.DAY_OF_MONTH))
        }
        return examDate.before(todayStart)
    }

    fun filterUpcomingTimetables(
        allTimetables: List<TimetableItem>,
        todayCal: Calendar = Calendar.getInstance()
    ): List<TimetableItem> = allTimetables.filterNot { isExpiredExamSession(it, todayCal) }

    /**
     * Computes the Home hero card state for the current day and HH:mm clock string.
     * Crucially: once every class scheduled for [currentDayOfWeek] has ended
     * (`endTime <= currentTimeStr`), this returns [HeroScheduleState.AllDoneForToday]
     * and NEVER loops back to an earlier class from today.
     */
    fun computeHeroState(
        allTimetables: List<TimetableItem>,
        currentDayOfWeek: Int,
        currentTimeStr: String,
        lang: String = "en"
    ): HeroScheduleState {
        val strings = com.example.i18n.stringsFor(lang)
        val enabled = filterUpcomingTimetables(allTimetables).filter { it.isEnabled }
        val todayClasses = enabled
            .filter { it.dayOfWeek == currentDayOfWeek }
            .sortedBy { it.startTime }

        val activeOrUpcoming = todayClasses.firstOrNull { it.endTime > currentTimeStr }
        if (activeOrUpcoming != null) {
            val isLive = activeOrUpcoming.startTime <= currentTimeStr && currentTimeStr < activeOrUpcoming.endTime
            return HeroScheduleState.UpcomingOrActive(
                item = activeOrUpcoming,
                isLiveNow = isLive
            )
        }

        // Look ahead to the next scheduled academic day (days 1..6 ahead, skipping today)
        var nextDayName: String? = null
        var nextClass: TimetableItem? = null
        for (offset in 1..6) {
            val candidateDay = ((currentDayOfWeek - 1 + offset) % 7) + 1
            val dayClasses = enabled
                .filter { it.dayOfWeek == candidateDay }
                .sortedBy { it.startTime }
            if (dayClasses.isNotEmpty()) {
                nextDayName = if (offset == 1) strings.tomorrow else dayOfWeekToName(candidateDay, lang)
                nextClass = dayClasses.first()
                break
            }
        }

        return if (todayClasses.isNotEmpty()) {
            HeroScheduleState.AllDoneForToday(
                completedTodayCount = todayClasses.size,
                nextScheduledDayName = nextDayName,
                nextDayFirstClass = nextClass
            )
        } else {
            HeroScheduleState.NoClassesToday(
                nextScheduledDayName = nextDayName,
                nextDayFirstClass = nextClass
            )
        }
    }
}
