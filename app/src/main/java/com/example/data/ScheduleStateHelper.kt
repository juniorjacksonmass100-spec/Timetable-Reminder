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

    private const val THREE_DAYS_MILLIS = 3L * 24L * 3_600_000L
    private const val DEFAULT_EXAM_DURATION_MILLIS = 2L * 3_600_000L
    private val EXAM_TIME_RANGE_REGEX = Regex(
        """Time:\s*(\d{1,2}):(\d{2})\s*[–-]\s*(\d{1,2}):(\d{2})""",
        RegexOption.IGNORE_CASE
    )

    fun isExamOrTestItem(item: com.example.data.model.AssignmentEntity): Boolean =
        item.officialKey.isNotBlank() ||
            item.itemCategory.equals("CAT", ignoreCase = true) ||
            item.itemCategory.equals("UE_EXAM", ignoreCase = true)

    fun estimateExamEndMillis(item: com.example.data.model.AssignmentEntity): Long {
        val match = EXAM_TIME_RANGE_REGEX.find(item.notes)
        if (match != null) {
            val sH = match.groupValues[1].toIntOrNull()
            val sM = match.groupValues[2].toIntOrNull()
            val eH = match.groupValues[3].toIntOrNull()
            val eM = match.groupValues[4].toIntOrNull()
            if (sH != null && sM != null && eH != null && eM != null) {
                val durationMinutes = (eH * 60 + eM) - (sH * 60 + sM)
                if (durationMinutes in 15..720) {
                    return item.dueDateTimeMillis + durationMinutes * 60_000L
                }
            }
        }
        return item.dueDateTimeMillis + DEFAULT_EXAM_DURATION_MILLIS
    }

    /**
     * Returns incomplete exams/tests due within 3 days whose exam window has not
     * yet finished at [nowMillis], so the Home card hides once today's exam ends.
     */
    fun filterUrgentUpcomingExams(
        assignments: List<com.example.data.model.AssignmentEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        allowOfficialTests: Boolean = true
    ): List<com.example.data.model.AssignmentEntity> {
        val windowEnd = nowMillis + THREE_DAYS_MILLIS
        return assignments
            .filter { item ->
                if (item.isCompleted || !isExamOrTestItem(item)) return@filter false
                if (!allowOfficialTests && item.officialKey.isNotBlank()) return@filter false
                val endMillis = estimateExamEndMillis(item)
                endMillis > nowMillis && item.dueDateTimeMillis <= windowEnd
            }
            .sortedBy { it.dueDateTimeMillis }
    }

    /**
     * Returns incomplete coursework assignments due within 3 days before deadline.
     */
    fun filterUrgentUpcomingAssignments(
        assignments: List<com.example.data.model.AssignmentEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<com.example.data.model.AssignmentEntity> {
        val windowEnd = nowMillis + THREE_DAYS_MILLIS
        return assignments
            .filter { item ->
                !item.isCompleted &&
                    !isExamOrTestItem(item) &&
                    item.dueDateTimeMillis in nowMillis..windowEnd
            }
            .sortedBy { it.dueDateTimeMillis }
    }
}
