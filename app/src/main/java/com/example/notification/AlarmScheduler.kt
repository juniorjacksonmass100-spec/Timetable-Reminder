package com.example.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.data.AppDatabase
import com.example.data.model.AcademicNotificationSettings
import com.example.data.model.AssignmentEntity
import com.example.data.model.ReminderItem
import com.example.data.model.RoutineItem
import com.example.data.model.TimetableItem
import com.example.i18n.AppStrings
import com.example.i18n.LanguagePrefs
import com.example.i18n.stringsFor
import com.example.receiver.RoutineAlarmReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Calendar

data class NotificationReliabilityStatus(
    val notificationsEnabled: Boolean,
    val exactAlarmsAllowed: Boolean,
    val batteryUnrestricted: Boolean
) {
    val allOptimal: Boolean
        get() = notificationsEnabled && exactAlarmsAllowed && batteryUnrestricted
}

data class DailyBriefingSummary(
    val dayOfWeek: Int,
    val sessionCount: Int,
    val firstSession: TimetableItem
)

object AlarmScheduler {
    private const val TAG = "AlarmScheduler"
    private const val PREFS_ALARMS = "studysync_scheduled_alarms"
    private const val KEY_ACTIVE_REQUEST_CODES = "active_request_codes"
    private const val MIN_RESCHEDULE_BUFFER_MS = 60_000L

    private const val OFFSET_PREV_EVENING = 100000
    private const val OFFSET_DAY_MORNING = 200000
    private const val OFFSET_ONE_HOUR = 300000
    private const val OFFSET_THIRTY_MIN = 400000
    private const val OFFSET_START_TIME = 500000
    private const val OFFSET_ROUTINE = 600000
    private const val OFFSET_REMINDER = 700000
    private const val OFFSET_POST_LECTURE = 800000
    const val OFFSET_FOCUS = 900000
    internal const val OFFSET_ASSIGNMENT_3D = 1_100_000
    internal const val OFFSET_ASSIGNMENT_1D = 1_200_000
    internal const val OFFSET_ASSIGNMENT_6H = 1_300_000
    internal const val OFFSET_ASSIGNMENT_1H = 1_400_000
    internal const val OFFSET_ASSIGNMENT_DUE = 1_500_000
    internal const val OFFSET_ASSIGNMENT_7D = 1_600_000
    internal const val OFFSET_ASSIGNMENT_2H = 1_700_000

    private val rescheduleMutex = Mutex()

    fun getReliabilityStatus(context: Context): NotificationReliabilityStatus {
        val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val exactAlarmsAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager?.canScheduleExactAlarms() == true
        } else {
            true
        }
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryUnrestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
        } else {
            true
        }
        return NotificationReliabilityStatus(
            notificationsEnabled = notificationsEnabled,
            exactAlarmsAllowed = exactAlarmsAllowed,
            batteryUnrestricted = batteryUnrestricted
        )
    }

    internal fun parseTimeToMinutes(timeStr: String): Int? {
        val parts = timeStr.trim().split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    internal fun shouldMuteForOngoingLecture(
        items: List<TimetableItem>,
        dayOfWeek: Int,
        currentMinutesOfDay: Int,
        upcomingCourseCode: String? = null,
        upcomingStartTime: String? = null
    ): Boolean {
        return items.any { session ->
            if (!session.isEnabled || session.dayOfWeek != dayOfWeek) return@any false
            val isSameUpcomingSession = upcomingCourseCode != null &&
                upcomingStartTime != null &&
                session.courseCode == upcomingCourseCode &&
                session.startTime == upcomingStartTime
            if (isSameUpcomingSession) return@any false

            val startMin = parseTimeToMinutes(session.startTime) ?: return@any false
            val endMin = parseTimeToMinutes(session.endTime) ?: return@any false
            currentMinutesOfDay in startMin until endMin
        }
    }

    internal fun isAnotherLectureInProgressNow(
        items: List<TimetableItem>,
        calendar: Calendar = Calendar.getInstance(),
        upcomingCourseCode: String? = null,
        upcomingStartTime: String? = null
    ): Boolean {
        val appDayOfWeek = calendarDayToIso(calendar.get(Calendar.DAY_OF_WEEK))
        val currentMinutes = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        return shouldMuteForOngoingLecture(
            items = items,
            dayOfWeek = appDayOfWeek,
            currentMinutesOfDay = currentMinutes,
            upcomingCourseCode = upcomingCourseCode,
            upcomingStartTime = upcomingStartTime
        )
    }

    internal fun buildCoalescedDailySummaries(items: List<TimetableItem>): List<DailyBriefingSummary> {
        return items
            .filter { it.isEnabled }
            .distinctBy { "${it.dayOfWeek}|${it.startTime}|${it.endTime}|${it.courseCode}" }
            .groupBy { it.dayOfWeek }
            .toSortedMap()
            .mapNotNull { (dayOfWeek, dayClasses) ->
                val sorted = dayClasses.sortedBy { it.startTime }
                val first = sorted.firstOrNull() ?: return@mapNotNull null
                DailyBriefingSummary(
                    dayOfWeek = dayOfWeek,
                    sessionCount = sorted.size,
                    firstSession = first
                )
            }
    }

    suspend fun rescheduleAll(context: Context) = withContext(Dispatchers.IO) {
        rescheduleMutex.withLock {
            val db = AppDatabase.getInstance(context)
            val dao = db.appDao()

            val strings = stringsFor(LanguagePrefs.getLanguage(context))
            val settings = dao.getAcademicSettingsSync() ?: AcademicNotificationSettings()
            val timetableItems = dao.getAllTimetableItemsSync()
            val reminders = dao.getAllRemindersSync()
            val assignments = dao.getAllAssignmentsSync()
            val routines = dao.getAllRoutineItemsSync()

            cancelAllTrackedAlarms(context)
            cancelAllAcademicAlarms(context, timetableItems)
            cancelAllReminderAlarms(context, reminders)
            cancelAllAssignmentAlarms(context, assignments)
            cancelAllRoutineAlarms(context, routines)

            val newlyScheduledCodes = mutableSetOf<Int>()

            if (settings.autoAcademicNotificationsEnabled) {
                val uniqueEnabledItems = timetableItems
                    .filter { it.isEnabled }
                    .distinctBy { "${it.dayOfWeek}|${it.startTime}|${it.endTime}|${it.courseCode}" }

                uniqueEnabledItems.forEach { item ->
                    scheduleTimetablePerSessionAlarms(
                        context, item, uniqueEnabledItems, settings, strings, newlyScheduledCodes
                    )
                }

                buildCoalescedDailySummaries(uniqueEnabledItems).forEach { summary ->
                    scheduleCoalescedDailyBriefings(
                        context, summary, settings, strings, newlyScheduledCodes
                    )
                }
            }

            reminders.forEach { reminder ->
                scheduleReminderAlarm(context, reminder)?.let { newlyScheduledCodes.add(it) }
            }

            assignments.forEach { assignment ->
                newlyScheduledCodes.addAll(scheduleAssignmentAlarms(context, assignment))
            }

            routines.forEach { routine ->
                scheduleRoutineAlarm(context, routine)?.let { newlyScheduledCodes.add(it) }
            }

            saveTrackedRequestCodes(context, newlyScheduledCodes)
        }
    }

    private fun scheduleCoalescedDailyBriefings(
        context: Context,
        summary: DailyBriefingSummary,
        settings: AcademicNotificationSettings,
        strings: AppStrings,
        scheduledCodes: MutableSet<Int>
    ) {
        val now = System.currentTimeMillis()
        val first = summary.firstSession
        val soundKey = settings.lectureSoundKey

        if (settings.notifyPreviousEvening) {
            val (prevHour, prevMin) = parseTime(settings.previousEveningTime)
            val cal = getNextOccurrence(summary.dayOfWeek, prevHour, prevMin)
            cal.add(Calendar.DAY_OF_YEAR, -1)
            cal.set(Calendar.HOUR_OF_DAY, prevHour)
            cal.set(Calendar.MINUTE, prevMin)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)

            if (cal.timeInMillis <= now + MIN_RESCHEDULE_BUFFER_MS) {
                cal.add(Calendar.WEEK_OF_YEAR, 1)
            }

            val dayLabel = shortDayName(summary.dayOfWeek, strings)
            val title = if (summary.sessionCount == 1) {
                strings.notifTomorrowSingleTitle(dayLabel, first.courseName)
            } else {
                strings.notifTomorrowMultiTitle(dayLabel, summary.sessionCount)
            }
            val message = if (summary.sessionCount == 1) {
                strings.notifTomorrowSingleBody(first.startTime, first.room)
            } else {
                strings.notifTomorrowMultiBody(first.courseName, first.startTime, first.room)
            }

            val reqCode = OFFSET_PREV_EVENING + summary.dayOfWeek
            scheduleExact(
                context = context,
                triggerMillis = cal.timeInMillis,
                requestCode = reqCode,
                title = title,
                message = message,
                channelId = NotificationHelper.CHANNEL_ACADEMIC,
                soundKey = soundKey,
                useAlarmClockPriority = false
            )
            scheduledCodes.add(reqCode)
        }

        if (settings.notifyDayMorning) {
            val (mornHour, mornMin) = parseTime(settings.dayMorningTime)
            val cal = getNextOccurrence(summary.dayOfWeek, mornHour, mornMin)
            if (cal.timeInMillis <= now + MIN_RESCHEDULE_BUFFER_MS) {
                cal.add(Calendar.WEEK_OF_YEAR, 1)
            }

            val title = strings.notifMorningTitle(summary.sessionCount)
            val message = strings.notifMorningBody(
                first.courseName,
                first.startTime,
                first.room,
                summary.sessionCount
            )

            val reqCode = OFFSET_DAY_MORNING + summary.dayOfWeek
            scheduleExact(
                context = context,
                triggerMillis = cal.timeInMillis,
                requestCode = reqCode,
                title = title,
                message = message,
                channelId = NotificationHelper.CHANNEL_ACADEMIC,
                soundKey = soundKey,
                useAlarmClockPriority = false
            )
            scheduledCodes.add(reqCode)
        }
    }

    private fun scheduleTimetablePerSessionAlarms(
        context: Context,
        item: TimetableItem,
        allEnabledItems: List<TimetableItem>,
        settings: AcademicNotificationSettings,
        strings: AppStrings,
        scheduledCodes: MutableSet<Int>
    ) {
        val now = System.currentTimeMillis()
        val soundKey = if (
            item.type.equals("Tutorial", ignoreCase = true) ||
            item.type.equals("Seminar", ignoreCase = true)
        ) {
            settings.tutorialSoundKey
        } else {
            settings.lectureSoundKey
        }

        val (startHour, startMinute) = parseTime(item.startTime)
        val (endHour, endMinute) = parseTime(item.endTime)
        val startMinutesOfDay = startHour * 60 + startMinute
        val isSw = strings.languageCode == "sw"
        val roomClause = item.room.takeIf { it.isNotBlank() }?.let {
            if (isSw) " katika ukumbi $it" else " in Room $it"
        }.orEmpty()
        val lecturerClause = item.lecturer.takeIf { it.isNotBlank() }?.let {
            if (isSw) " na $it" else " with $it"
        }.orEmpty()
        val typeLabel = localizeType(item.type, strings)

        if (settings.notifyOneHourBefore) {
            val cal = getNextOccurrence(item.dayOfWeek, startHour, startMinute)
            cal.add(Calendar.HOUR_OF_DAY, -1)
            if (cal.timeInMillis <= now + MIN_RESCHEDULE_BUFFER_MS) {
                cal.add(Calendar.WEEK_OF_YEAR, 1)
            }
            val triggerMinutes = (startMinutesOfDay - 60 + 1440) % 1440
            val triggerDay = if (startMinutesOfDay >= 60) item.dayOfWeek else ((item.dayOfWeek - 2 + 7) % 7) + 1
            val preMuted = shouldMuteForOngoingLecture(
                items = allEnabledItems,
                dayOfWeek = triggerDay,
                currentMinutesOfDay = triggerMinutes,
                upcomingCourseCode = item.courseCode,
                upcomingStartTime = item.startTime
            )

            val reqCode = item.id.toInt() + OFFSET_ONE_HOUR
            scheduleExact(
                context = context,
                triggerMillis = cal.timeInMillis,
                requestCode = reqCode,
                title = strings.notifOneHourTitle(item.courseName),
                message = strings.notifOneHourBody(typeLabel, item.startTime, roomClause),
                channelId = NotificationHelper.CHANNEL_ACADEMIC,
                soundKey = soundKey,
                isPreClassReminder = true,
                targetCourseCode = item.courseCode,
                targetStartTime = item.startTime,
                useAlarmClockPriority = !preMuted
            )
            scheduledCodes.add(reqCode)
        }

        if (settings.notifyThirtyMinBefore) {
            val cal = getNextOccurrence(item.dayOfWeek, startHour, startMinute)
            cal.add(Calendar.MINUTE, -30)
            if (cal.timeInMillis <= now + MIN_RESCHEDULE_BUFFER_MS) {
                cal.add(Calendar.WEEK_OF_YEAR, 1)
            }
            val triggerMinutes = (startMinutesOfDay - 30 + 1440) % 1440
            val triggerDay = if (startMinutesOfDay >= 30) item.dayOfWeek else ((item.dayOfWeek - 2 + 7) % 7) + 1
            val preMuted = shouldMuteForOngoingLecture(
                items = allEnabledItems,
                dayOfWeek = triggerDay,
                currentMinutesOfDay = triggerMinutes,
                upcomingCourseCode = item.courseCode,
                upcomingStartTime = item.startTime
            )

            val reqCode = item.id.toInt() + OFFSET_THIRTY_MIN
            scheduleExact(
                context = context,
                triggerMillis = cal.timeInMillis,
                requestCode = reqCode,
                title = strings.notifThirtyMinTitle(item.courseName),
                message = if (item.room.isNotBlank()) {
                    strings.notifThirtyMinBodyWithRoom(item.room)
                } else {
                    strings.notifThirtyMinBodyNoRoom(item.courseName)
                },
                channelId = NotificationHelper.CHANNEL_ACADEMIC,
                soundKey = soundKey,
                isPreClassReminder = true,
                targetCourseCode = item.courseCode,
                targetStartTime = item.startTime,
                useAlarmClockPriority = !preMuted
            )
            scheduledCodes.add(reqCode)
        }

        if (settings.notifyAtStartTime) {
            val cal = getNextOccurrence(item.dayOfWeek, startHour, startMinute)
            if (cal.timeInMillis <= now + MIN_RESCHEDULE_BUFFER_MS) {
                cal.add(Calendar.WEEK_OF_YEAR, 1)
            }

            val reqCode = item.id.toInt() + OFFSET_START_TIME
            scheduleExact(
                context = context,
                triggerMillis = cal.timeInMillis,
                requestCode = reqCode,
                title = strings.notifStartNowTitle(item.courseName),
                message = "$typeLabel$lecturerClause$roomClause.",
                channelId = NotificationHelper.CHANNEL_ACADEMIC,
                soundKey = soundKey,
                useAlarmClockPriority = true
            )
            scheduledCodes.add(reqCode)
        }

        if (settings.notifyAfterLectureEnd) {
            val cal = getNextOccurrence(item.dayOfWeek, endHour, endMinute)
            if (cal.timeInMillis <= now + MIN_RESCHEDULE_BUFFER_MS) {
                cal.add(Calendar.WEEK_OF_YEAR, 1)
            }

            val reqCode = item.id.toInt() + OFFSET_POST_LECTURE
            scheduleExact(
                context = context,
                triggerMillis = cal.timeInMillis,
                requestCode = reqCode,
                title = strings.notifPostLectureTitle(item.courseName),
                message = strings.notifPostLectureBody(typeLabel, item.endTime),
                channelId = NotificationHelper.CHANNEL_ACADEMIC,
                soundKey = soundKey,
                checkInCourseCode = item.courseCode,
                checkInCourseName = item.courseName,
                checkInSessionType = item.type,
                useAlarmClockPriority = false
            )
            scheduledCodes.add(reqCode)
        }
    }

    fun scheduleRoutineAlarm(context: Context, routine: RoutineItem): Int? {
        val (hour, minute) = parseTime(routine.startTime)
        val enabledDays = routine.enabledDaysSet()
        val now = System.currentTimeMillis()
        var chosenCal: Calendar? = null
        for (offset in 0..7) {
            val candidate = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val isoDay = calendarDayToIso(candidate.get(Calendar.DAY_OF_WEEK))
            if (isoDay in enabledDays && candidate.timeInMillis > now + MIN_RESCHEDULE_BUFFER_MS) {
                chosenCal = candidate
                break
            }
        }
        val cal = chosenCal ?: return null

        val reqCode = routine.id.toInt() + OFFSET_ROUTINE
        scheduleExact(
            context = context,
            triggerMillis = cal.timeInMillis,
            requestCode = reqCode,
            title = routine.title,
            message = "${routine.category} (${routine.startTime} – ${routine.endTime})",
            channelId = NotificationHelper.CHANNEL_ROUTINE,
            soundKey = routine.soundKey,
            useAlarmClockPriority = true
        )
        return reqCode
    }

    fun scheduleFocusCompletionAlarm(
        context: Context,
        triggerMillis: Long,
        durationMinutes: Int,
        courseLabel: String,
        soundMode: String,
        soundKey: String
    ) {
        val strings = stringsFor(LanguagePrefs.getLanguage(context))
        scheduleExact(
            context = context,
            triggerMillis = triggerMillis,
            requestCode = OFFSET_FOCUS + 1,
            title = strings.notifFocusCompleteTitle,
            message = strings.notifFocusCompleteBody(durationMinutes, courseLabel),
            channelId = NotificationHelper.CHANNEL_FOCUS,
            soundKey = soundKey,
            isFocusComplete = true,
            focusSoundMode = soundMode,
            useAlarmClockPriority = true
        )
    }

    fun cancelFocusCompletionAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelRequestCode(context, alarmManager, OFFSET_FOCUS + 1)
    }

    fun cancelTimetableItemAlarms(context: Context, item: TimetableItem) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        listOf(
            OFFSET_PREV_EVENING,
            OFFSET_DAY_MORNING,
            OFFSET_ONE_HOUR,
            OFFSET_THIRTY_MIN,
            OFFSET_START_TIME,
            OFFSET_POST_LECTURE
        ).forEach { offset ->
            cancelRequestCode(context, alarmManager, item.id.toInt() + offset)
        }
    }

    fun cancelAllAcademicAlarms(context: Context, items: List<TimetableItem>) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        items.forEach { cancelTimetableItemAlarms(context, it) }
        for (day in 1..7) {
            cancelRequestCode(context, alarmManager, OFFSET_PREV_EVENING + day)
            cancelRequestCode(context, alarmManager, OFFSET_DAY_MORNING + day)
        }
    }

    private fun cancelAllTrackedAlarms(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val prefs = context.getSharedPreferences(PREFS_ALARMS, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_ACTIVE_REQUEST_CODES, emptySet()).orEmpty()
        existing.mapNotNull { it.toIntOrNull() }.forEach { reqCode ->
            cancelRequestCode(context, alarmManager, reqCode)
        }
    }

    fun cancelAllAlarmsForAccountWipe(context: Context) {
        cancelAllTrackedAlarms(context)
        cancelFocusCompletionAlarm(context)
        saveTrackedRequestCodes(context, emptySet())
    }

    private fun saveTrackedRequestCodes(context: Context, codes: Set<Int>) {
        context.getSharedPreferences(PREFS_ALARMS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ACTIVE_REQUEST_CODES, codes.map { it.toString() }.toSet())
            .apply()
    }

    private fun cancelAllReminderAlarms(context: Context, items: List<ReminderItem>) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        items.forEach { cancelRequestCode(context, alarmManager, it.id.toInt() + OFFSET_REMINDER) }
    }

    private fun cancelAllAssignmentAlarms(context: Context, items: List<AssignmentEntity>) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val offsets = listOf(
            OFFSET_ASSIGNMENT_7D,
            OFFSET_ASSIGNMENT_3D,
            OFFSET_ASSIGNMENT_1D,
            OFFSET_ASSIGNMENT_6H,
            OFFSET_ASSIGNMENT_2H,
            OFFSET_ASSIGNMENT_1H,
            OFFSET_ASSIGNMENT_DUE
        )
        items.forEach { item ->
            offsets.forEach { offset ->
                cancelRequestCode(context, alarmManager, item.id.toInt() + offset)
            }
        }
    }

    private fun cancelAllRoutineAlarms(context: Context, items: List<RoutineItem>) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        items.forEach { cancelRequestCode(context, alarmManager, it.id.toInt() + OFFSET_ROUTINE) }
    }

    private fun cancelRequestCode(context: Context, alarmManager: AlarmManager, requestCode: Int) {
        val intent = Intent(context, RoutineAlarmReceiver::class.java).apply {
            action = RoutineAlarmReceiver.ACTION_ALARM_TRIGGER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    internal data class AssignmentStageTrigger(
        val offset: Int,
        val triggerMillis: Long
    )

    internal fun computeAssignmentReminderTriggers(
        assignment: AssignmentEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AssignmentStageTrigger> {
        if (assignment.isCompleted || assignment.id <= 0L) return emptyList()
        val due = assignment.dueDateTimeMillis
        val stages = buildList {
            if (assignment.notifySevenDaysBefore) add(OFFSET_ASSIGNMENT_7D to (due - 7L * 86_400_000L))
            if (assignment.notifyThreeDaysBefore) add(OFFSET_ASSIGNMENT_3D to (due - 3L * 86_400_000L))
            if (assignment.notifyOneDayBefore) add(OFFSET_ASSIGNMENT_1D to (due - 86_400_000L))
            if (assignment.notifySixHoursBefore) add(OFFSET_ASSIGNMENT_6H to (due - 6L * 3_600_000L))
            if (assignment.notifyTwoHoursBefore) add(OFFSET_ASSIGNMENT_2H to (due - 2L * 3_600_000L))
            if (assignment.notifyOneHourBefore) add(OFFSET_ASSIGNMENT_1H to (due - 3_600_000L))
            if (assignment.notifyAtDueTime) add(OFFSET_ASSIGNMENT_DUE to due)
        }
        return stages
            .filter { (_, triggerAt) -> triggerAt > nowMillis + 15_000L }
            .map { (offset, triggerAt) -> AssignmentStageTrigger(offset, triggerAt) }
    }

    fun scheduleAssignmentAlarms(
        context: Context,
        assignment: AssignmentEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Int> {
        val triggers = computeAssignmentReminderTriggers(assignment, nowMillis)
        if (triggers.isEmpty()) return emptyList()
        val strings = stringsFor(LanguagePrefs.getLanguage(context))
        val courseLabel = assignment.courseCode.ifBlank { assignment.courseName }
        val lecturerPart = assignment.lecturer.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
        val venuePart = assignment.venue.takeIf { it.isNotBlank() }?.let { " • ${strings.roomPrefix(it)}" }.orEmpty()
        val notifTitle = when (assignment.itemCategory.uppercase()) {
            "CAT" -> strings.notifCatTitle(courseLabel, assignment.title)
            "UE_EXAM" -> strings.notifExamTitle(courseLabel, assignment.title)
            else -> strings.notifAssignmentTitle(courseLabel, assignment.title)
        }
        val codes = mutableListOf<Int>()
        for (stage in triggers) {
            val stageText = when (stage.offset) {
                OFFSET_ASSIGNMENT_7D -> strings.notifAssignmentStage7d
                OFFSET_ASSIGNMENT_3D -> strings.notifAssignmentStage3d
                OFFSET_ASSIGNMENT_1D -> strings.notifAssignmentStage1d
                OFFSET_ASSIGNMENT_6H -> strings.notifAssignmentStage6h
                OFFSET_ASSIGNMENT_2H -> strings.notifAssignmentStage2h
                OFFSET_ASSIGNMENT_1H -> strings.notifAssignmentStage1h
                else -> strings.notifAssignmentStageDue
            }
            val reqCode = assignment.id.toInt() + stage.offset
            scheduleExact(
                context = context,
                triggerMillis = stage.triggerMillis,
                requestCode = reqCode,
                title = notifTitle,
                message = "$stageText (${assignment.courseName}$venuePart$lecturerPart)",
                channelId = NotificationHelper.CHANNEL_REMINDERS,
                soundKey = assignment.soundKey.ifBlank { "sound_cute_notification" },
                isAssignmentReminder = true,
                assignmentId = assignment.id,
                useAlarmClockPriority = stage.offset == OFFSET_ASSIGNMENT_2H ||
                    stage.offset == OFFSET_ASSIGNMENT_1H ||
                    stage.offset == OFFSET_ASSIGNMENT_DUE
            )
            codes.add(reqCode)
        }
        return codes
    }

    fun scheduleReminderAlarm(context: Context, reminder: ReminderItem): Int? {
        if (reminder.dueDateTimeMillis <= System.currentTimeMillis() || reminder.isCompleted) return null

        val strings = stringsFor(LanguagePrefs.getLanguage(context))
        val requestCode = reminder.id.toInt() + OFFSET_REMINDER
        scheduleExact(
            context = context,
            triggerMillis = reminder.dueDateTimeMillis,
            requestCode = requestCode,
            title = reminder.title,
            message = reminder.description.ifEmpty { strings.notifReminderDueBody(reminder.category) },
            channelId = NotificationHelper.CHANNEL_REMINDERS,
            soundKey = reminder.soundKey,
            isCustomReminder = true,
            reminderId = reminder.id,
            reminderCategory = reminder.category,
            reminderPriority = reminder.priority,
            reminderAlertMode = reminder.alertMode,
            reminderCustomPhotoPath = reminder.customPhotoPath,
            useAlarmClockPriority = reminder.isFullScreenAlert
        )
        return requestCode
    }

    private fun localizeType(rawType: String, strings: AppStrings): String = when {
        rawType.equals("Lecture", true) -> strings.typeLecture
        rawType.equals("Tutorial", true) -> strings.typeTutorial
        rawType.contains("Practical", true) -> strings.typePractical
        rawType.contains("Self", true) -> strings.typeSelfStudy
        else -> rawType
    }

    private fun shortDayName(dayOfWeek: Int, strings: AppStrings): String = when (dayOfWeek) {
        1 -> strings.monShort
        2 -> strings.tueShort
        3 -> strings.wedShort
        4 -> strings.thuShort
        5 -> strings.friShort
        6 -> strings.satShort
        7 -> strings.sunShort
        else -> strings.monShort
    }

    private fun calendarDayToIso(calDay: Int): Int = when (calDay) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        Calendar.SUNDAY -> 7
        else -> 1
    }

    private fun scheduleExact(
        context: Context,
        triggerMillis: Long,
        requestCode: Int,
        title: String,
        message: String,
        channelId: String,
        soundKey: String,
        checkInCourseCode: String? = null,
        checkInCourseName: String? = null,
        checkInSessionType: String? = null,
        isPreClassReminder: Boolean = false,
        targetCourseCode: String? = null,
        targetStartTime: String? = null,
        isCustomReminder: Boolean = false,
        reminderId: Long = -1L,
        reminderCategory: String = "",
        reminderPriority: String = "HIGH",
        reminderAlertMode: String = ReminderItem.ALERT_MODE_FULL_SCREEN,
        reminderCustomPhotoPath: String = "",
        isAssignmentReminder: Boolean = false,
        assignmentId: Long = -1L,
        isFocusComplete: Boolean = false,
        focusSoundMode: String = "CHIME",
        useAlarmClockPriority: Boolean = true
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, RoutineAlarmReceiver::class.java).apply {
            action = RoutineAlarmReceiver.ACTION_ALARM_TRIGGER
            putExtra(RoutineAlarmReceiver.EXTRA_TITLE, title)
            putExtra(RoutineAlarmReceiver.EXTRA_MESSAGE, message)
            putExtra(RoutineAlarmReceiver.EXTRA_CHANNEL_ID, channelId)
            putExtra(RoutineAlarmReceiver.EXTRA_SOUND_KEY, soundKey)
            putExtra(RoutineAlarmReceiver.EXTRA_NOTIFICATION_ID, requestCode)
            putExtra(RoutineAlarmReceiver.EXTRA_IS_PRE_CLASS_REMINDER, isPreClassReminder)
            putExtra(RoutineAlarmReceiver.EXTRA_IS_CUSTOM_REMINDER, isCustomReminder)
            putExtra(RoutineAlarmReceiver.EXTRA_REMINDER_ID, reminderId)
            putExtra(RoutineAlarmReceiver.EXTRA_REMINDER_CATEGORY, reminderCategory)
            putExtra(RoutineAlarmReceiver.EXTRA_REMINDER_PRIORITY, reminderPriority)
            putExtra(RoutineAlarmReceiver.EXTRA_REMINDER_ALERT_MODE, reminderAlertMode)
            putExtra(RoutineAlarmReceiver.EXTRA_REMINDER_CUSTOM_PHOTO_PATH, reminderCustomPhotoPath)
            putExtra(RoutineAlarmReceiver.EXTRA_IS_ASSIGNMENT_REMINDER, isAssignmentReminder)
            putExtra(RoutineAlarmReceiver.EXTRA_ASSIGNMENT_ID, assignmentId)
            putExtra(RoutineAlarmReceiver.EXTRA_IS_FOCUS_COMPLETE, isFocusComplete)
            putExtra(RoutineAlarmReceiver.EXTRA_FOCUS_SOUND_MODE, focusSoundMode)
            if (isPreClassReminder) {
                putExtra(RoutineAlarmReceiver.EXTRA_TARGET_COURSE_CODE, targetCourseCode.orEmpty())
                putExtra(RoutineAlarmReceiver.EXTRA_TARGET_START_TIME, targetStartTime.orEmpty())
            }
            if (!checkInCourseName.isNullOrBlank()) {
                putExtra(NotificationHelper.EXTRA_CHECKIN_COURSE_CODE, checkInCourseCode.orEmpty())
                putExtra(NotificationHelper.EXTRA_CHECKIN_COURSE_NAME, checkInCourseName)
                putExtra(NotificationHelper.EXTRA_CHECKIN_SESSION_TYPE, checkInSessionType ?: "Lecture")
            }
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        try {
            if (canExact) {
                if (useAlarmClockPriority) {
                    alarmManager.setAlarmClock(
                        AlarmManager.AlarmClockInfo(triggerMillis, showIntent),
                        pendingIntent
                    )
                } else {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerMillis,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Exact alarm fallback to setAndAllowWhileIdle (${e.javaClass.simpleName})", e)
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            } catch (fallbackErr: Exception) {
                Log.e(TAG, "AlarmManager limit reached while scheduling fallback alarm", fallbackErr)
            }
        }
    }

    private fun parseTime(timeStr: String): Pair<Int, Int> {
        val parts = timeStr.trim().split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 9
        val min = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return Pair(hour, min)
    }

    private fun getNextOccurrence(dayOfWeek: Int, hour: Int, minute: Int): Calendar {
        val targetDay = when (dayOfWeek) {
            1 -> Calendar.MONDAY
            2 -> Calendar.TUESDAY
            3 -> Calendar.WEDNESDAY
            4 -> Calendar.THURSDAY
            5 -> Calendar.FRIDAY
            6 -> Calendar.SATURDAY
            7 -> Calendar.SUNDAY
            else -> Calendar.MONDAY
        }

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        while (cal.get(Calendar.DAY_OF_WEEK) != targetDay) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        return cal
    }
}
