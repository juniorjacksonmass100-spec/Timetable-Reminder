package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.audio.SoundPlayer
import com.example.data.AppDatabase
import com.example.i18n.LanguagePrefs
import com.example.i18n.stringsFor
import com.example.notification.AlarmScheduler
import com.example.notification.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class RoutineAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val strings = stringsFor(LanguagePrefs.getLanguage(context))
        val title = intent.getStringExtra(EXTRA_TITLE) ?: strings.appName
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: ""
        val channelId = intent.getStringExtra(EXTRA_CHANNEL_ID) ?: NotificationHelper.CHANNEL_ACADEMIC
        val soundKey = intent.getStringExtra(EXTRA_SOUND_KEY)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, (System.currentTimeMillis() % 100000).toInt())

        if (isDuplicateTrigger(context, notificationId)) {
            return
        }

        val isFocusComplete = intent.getBooleanExtra(EXTRA_IS_FOCUS_COMPLETE, false)
        val focusSoundMode = intent.getStringExtra(EXTRA_FOCUS_SOUND_MODE) ?: "CHIME"
        val isCustomReminder = intent.getBooleanExtra(EXTRA_IS_CUSTOM_REMINDER, false)
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        val reminderCategory = intent.getStringExtra(EXTRA_REMINDER_CATEGORY) ?: ""
        val reminderPriority = intent.getStringExtra(EXTRA_REMINDER_PRIORITY) ?: "HIGH"
        val reminderAlertMode = intent.getStringExtra(EXTRA_REMINDER_ALERT_MODE)
            ?: com.example.data.model.ReminderItem.ALERT_MODE_FULL_SCREEN
        val reminderCustomPhotoPath = intent.getStringExtra(EXTRA_REMINDER_CUSTOM_PHOTO_PATH) ?: ""
        val isAssignmentReminder = intent.getBooleanExtra(EXTRA_IS_ASSIGNMENT_REMINDER, false)
        val assignmentId = intent.getLongExtra(EXTRA_ASSIGNMENT_ID, -1L)

        val checkInCode = intent.getStringExtra(NotificationHelper.EXTRA_CHECKIN_COURSE_CODE)
        val checkInName = intent.getStringExtra(NotificationHelper.EXTRA_CHECKIN_COURSE_NAME)
        val checkInType = intent.getStringExtra(NotificationHelper.EXTRA_CHECKIN_SESSION_TYPE)
        val isPreClassReminder = intent.getBooleanExtra(EXTRA_IS_PRE_CLASS_REMINDER, false)
        val targetCourseCode = intent.getStringExtra(EXTRA_TARGET_COURSE_CODE)
        val targetStartTime = intent.getStringExtra(EXTRA_TARGET_START_TIME)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext

                if (isFocusComplete) {
                    val p = com.example.data.FocusSessionPrefs.loadSession(appContext)
                    val sessionKey = "run_${p.endEpochMillis}_${p.durationMinutes}"
                    com.example.data.FocusSessionPrefs.clearSession(appContext)
                    SoundPlayer.stopFocusAmbientLoop()
                    NotificationHelper.setPriorityDnd(appContext, false)
                    NotificationHelper.cancelFocusCountdownNotification(appContext)
                    if (p.isRunning && com.example.data.FocusSessionPrefs.tryClaimSessionLog(appContext, sessionKey)) {
                        val repo = com.example.data.Repository(AppDatabase.getInstance(appContext).appDao(), appContext)
                        val courseLabel = p.linkedCourseName.ifBlank { strings.focusGeneralStudy }
                        repo.logFocusSession(
                            courseCode = p.linkedCourseCode,
                            courseName = courseLabel,
                            durationMinutes = p.durationMinutes,
                            modeLabel = p.modeLabel
                        )
                    }
                    NotificationHelper.showNotification(
                        context = appContext,
                        notificationId = notificationId,
                        title = title,
                        message = message,
                        channelId = NotificationHelper.CHANNEL_FOCUS,
                        subText = strings.focusModeTitle,
                        soundKey = soundKey
                    )
                    if (focusSoundMode == "VIBRATE_ONLY") {
                        SoundPlayer.vibrateOnce(appContext, 650L)
                    } else {
                        SoundPlayer.playSound(appContext, soundKey ?: "sound_morning_chime")
                    }
                    return@launch
                }

                if (isCustomReminder && reminderId > 0L) {
                    val effectiveSound = soundKey?.ifBlank { "sound_classic_alarm" } ?: "sound_classic_alarm"
                    val resolvedMessage = message.ifBlank { strings.notifReminderDueBody(reminderCategory) }
                    val isPopUpMode = reminderAlertMode.equals(
                        com.example.data.model.ReminderItem.ALERT_MODE_POP_UP,
                        ignoreCase = true
                    )
                    if (isPopUpMode) {
                        SoundPlayer.playSound(appContext, effectiveSound)
                        NotificationHelper.showPopUpReminderNotification(
                            context = appContext,
                            notificationId = notificationId,
                            reminderId = reminderId,
                            title = title,
                            message = resolvedMessage,
                            category = reminderCategory
                        )
                    } else {
                        val reducedMotion = AppDatabase.getInstance(appContext).appDao()
                            .getUserProfileSync()?.reducedMotion == true
                        SoundPlayer.startAlarmLoop(appContext, effectiveSound)
                        val fullScreenIntent = NotificationHelper.showFullScreenReminderAlarmNotification(
                            context = appContext,
                            notificationId = notificationId,
                            reminderId = reminderId,
                            title = title,
                            message = resolvedMessage,
                            category = reminderCategory,
                            priority = reminderPriority,
                            soundKey = effectiveSound,
                            customPhotoPath = reminderCustomPhotoPath,
                            reducedMotion = reducedMotion
                        )
                        if (NotificationHelper.canUseFullScreenIntent(appContext)) {
                            try {
                                appContext.startActivity(fullScreenIntent)
                            } catch (_: Exception) {
                                // Full-screen intent on the high-priority notification handles lockscreen/background display
                            }
                        }
                    }
                    return@launch
                }

                if (isAssignmentReminder && assignmentId > 0L) {
                    val assignment = AppDatabase.getInstance(appContext).appDao().getAssignmentById(assignmentId)
                    if (assignment == null || assignment.isCompleted) {
                        return@launch
                    }
                    NotificationHelper.showNotification(
                        context = appContext,
                        notificationId = notificationId,
                        title = title,
                        message = message,
                        channelId = NotificationHelper.CHANNEL_REMINDERS,
                        subText = strings.navAssignments,
                        soundKey = soundKey,
                        openAssignmentsScreen = true,
                        assignmentId = assignmentId
                    )
                    if (!soundKey.isNullOrEmpty()) {
                        SoundPlayer.playSound(appContext, soundKey)
                    }
                    AlarmScheduler.rescheduleAll(appContext)
                    return@launch
                }

                val muteSilently = if (isPreClassReminder) {
                    val items = AppDatabase.getInstance(appContext).appDao().getAllTimetableItemsSync()
                    AlarmScheduler.isAnotherLectureInProgressNow(
                        items = items,
                        upcomingCourseCode = targetCourseCode?.takeIf { it.isNotBlank() },
                        upcomingStartTime = targetStartTime?.takeIf { it.isNotBlank() }
                    )
                } else {
                    false
                }

                NotificationHelper.showNotification(
                    context = appContext,
                    notificationId = notificationId,
                    title = title,
                    message = message,
                    channelId = channelId,
                    soundKey = soundKey,
                    checkInCourseCode = checkInCode,
                    checkInCourseName = checkInName,
                    checkInSessionType = checkInType,
                    silent = muteSilently
                )

                if (!muteSilently && !soundKey.isNullOrEmpty()) {
                    SoundPlayer.playSound(appContext, soundKey)
                }

                AlarmScheduler.rescheduleAll(appContext)
            } catch (t: Throwable) {
                android.util.Log.e("RoutineAlarmReceiver", "Error handling triggered alarm", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun isDuplicateTrigger(context: Context, notificationId: Int): Boolean {
        val now = System.currentTimeMillis()
        val prefs = context.getSharedPreferences(PREFS_DEDUP, Context.MODE_PRIVATE)
        val key = "last_$notificationId"
        val lastFired = prefs.getLong(key, 0L)
        if (lastFired > 0L && (now - lastFired) in 0L..DEDUP_WINDOW_MS) {
            return true
        }
        val editor = prefs.edit().putLong(key, now)
        prefs.all.forEach { (k, v) ->
            if (k != key && v is Long && (now - v) > 3_600_000L) {
                editor.remove(k)
            }
        }
        editor.apply()
        return false
    }

    companion object {
        private const val PREFS_DEDUP = "studysync_alarm_dedup"
        private const val DEDUP_WINDOW_MS = 90_000L

        const val ACTION_ALARM_TRIGGER = "com.example.studysync.ALARM_TRIGGER"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_MESSAGE = "extra_message"
        const val EXTRA_CHANNEL_ID = "extra_channel_id"
        const val EXTRA_SOUND_KEY = "extra_sound_key"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_IS_PRE_CLASS_REMINDER = "extra_is_pre_class_reminder"
        const val EXTRA_TARGET_COURSE_CODE = "extra_target_course_code"
        const val EXTRA_TARGET_START_TIME = "extra_target_start_time"
        const val EXTRA_IS_CUSTOM_REMINDER = "extra_is_custom_reminder"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_REMINDER_CATEGORY = "extra_reminder_category"
        const val EXTRA_REMINDER_PRIORITY = "extra_reminder_priority"
        const val EXTRA_REMINDER_ALERT_MODE = "extra_reminder_alert_mode"
        const val EXTRA_REMINDER_CUSTOM_PHOTO_PATH = "extra_reminder_custom_photo_path"
        const val EXTRA_IS_ASSIGNMENT_REMINDER = "extra_is_assignment_reminder"
        const val EXTRA_ASSIGNMENT_ID = "extra_assignment_id"
        const val EXTRA_IS_FOCUS_COMPLETE = "extra_is_focus_complete"
        const val EXTRA_FOCUS_SOUND_MODE = "extra_focus_sound_mode"
    }
}
