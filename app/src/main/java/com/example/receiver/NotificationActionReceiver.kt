package com.example.receiver

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.audio.SoundPlayer
import com.example.data.AppDatabase
import com.example.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        val assignmentId = intent.getLongExtra(EXTRA_ASSIGNMENT_ID, -1L)
        val snoozeMinutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 5)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        when (intent.action) {
            ACTION_DISMISS -> {
                if (notificationId != -1) {
                    manager.cancel(notificationId)
                }
            }
            ACTION_STOP_ALARM -> {
                SoundPlayer.stopAlarmLoop(context.applicationContext)
                if (notificationId != -1) {
                    manager.cancel(notificationId)
                }
            }
            ACTION_SNOOZE_ALARM -> {
                SoundPlayer.stopAlarmLoop(context.applicationContext)
                if (notificationId != -1) {
                    manager.cancel(notificationId)
                }
                if (reminderId > 0L) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val appContext = context.applicationContext
                            val repo = Repository(AppDatabase.getInstance(appContext).appDao(), appContext)
                            repo.snoozeReminder(reminderId, snoozeMinutes)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
            ACTION_COMPLETE_REMINDER -> {
                SoundPlayer.stopAlarmLoop(context.applicationContext)
                if (notificationId != -1) {
                    manager.cancel(notificationId)
                }
                if (reminderId > 0L) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val appContext = context.applicationContext
                            val repo = Repository(AppDatabase.getInstance(appContext).appDao(), appContext)
                            repo.completeOrAdvanceReminder(reminderId)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
            ACTION_COMPLETE_ASSIGNMENT -> {
                if (notificationId != -1) {
                    manager.cancel(notificationId)
                }
                if (assignmentId > 0L) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val appContext = context.applicationContext
                            val repo = Repository(AppDatabase.getInstance(appContext).appDao(), appContext)
                            repo.markAssignmentCompleted(assignmentId)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
            ACTION_FOCUS_PAUSE -> {
                val appContext = context.applicationContext
                val p = com.example.data.FocusSessionPrefs.loadSession(appContext)
                if (p.isRunning && p.endEpochMillis > 0L) {
                    val rem = ((p.endEpochMillis - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(1)
                    com.example.data.FocusSessionPrefs.savePausedSession(appContext, rem)
                    SoundPlayer.stopFocusAmbientLoop()
                    com.example.notification.AlarmScheduler.cancelFocusCompletionAlarm(appContext)
                    com.example.notification.NotificationHelper.setPriorityDnd(appContext, false)
                    val strings = com.example.i18n.stringsFor(com.example.i18n.LanguagePrefs.getLanguage(appContext))
                    val label = p.linkedCourseName.ifBlank { strings.focusGeneralStudy }
                    com.example.notification.NotificationHelper.showFocusCountdownNotification(
                        context = appContext,
                        minsLeft = rem / 60,
                        secsLeft = rem % 60,
                        courseName = label,
                        isPaused = true
                    )
                }
            }
            ACTION_FOCUS_RESUME -> {
                val appContext = context.applicationContext
                val p = com.example.data.FocusSessionPrefs.loadSession(appContext)
                if (p.isPaused) {
                    val rem = if (p.remainingSeconds > 0) p.remainingSeconds else p.durationMinutes * 60
                    val endMillis = System.currentTimeMillis() + rem * 1000L
                    com.example.data.FocusSessionPrefs.saveRunningSession(
                        context = appContext,
                        durationMinutes = p.durationMinutes,
                        modeLabel = p.modeLabel,
                        courseCode = p.linkedCourseCode,
                        courseName = p.linkedCourseName,
                        soundMode = p.soundMode,
                        ambientKey = p.ambientSoundKey,
                        chimeKey = p.chimeSoundKey,
                        remainingSeconds = rem,
                        endEpochMillis = endMillis
                    )
                    if (manager.isNotificationPolicyAccessGranted) {
                        com.example.notification.NotificationHelper.setPriorityDnd(appContext, true)
                    }
                    val strings = com.example.i18n.stringsFor(com.example.i18n.LanguagePrefs.getLanguage(appContext))
                    val label = p.linkedCourseName.ifBlank { strings.focusGeneralStudy }
                    com.example.notification.AlarmScheduler.scheduleFocusCompletionAlarm(
                        context = appContext,
                        triggerMillis = endMillis,
                        durationMinutes = p.durationMinutes,
                        courseLabel = label,
                        soundMode = p.soundMode,
                        soundKey = p.chimeSoundKey
                    )
                    if (p.soundMode == "AMBIENT_AND_CHIME") {
                        SoundPlayer.startFocusAmbientLoop(appContext, p.ambientSoundKey)
                    }
                    com.example.notification.NotificationHelper.showFocusCountdownNotification(
                        context = appContext,
                        minsLeft = rem / 60,
                        secsLeft = rem % 60,
                        courseName = label,
                        isPaused = false,
                        endEpochMillis = endMillis
                    )
                }
            }
            ACTION_FOCUS_STOP -> {
                val appContext = context.applicationContext
                val p = com.example.data.FocusSessionPrefs.loadSession(appContext)
                val elapsedMinutes = com.example.data.UserExperiencePrefs.computeElapsedFocusMinutes(
                    durationMinutes = p.durationMinutes,
                    remainingSeconds = p.remainingSeconds,
                    isRunning = p.isRunning,
                    endEpochMillis = p.endEpochMillis
                )
                val stopKey = "stop_${p.endEpochMillis}_${p.durationMinutes}_$elapsedMinutes"
                com.example.data.FocusSessionPrefs.clearSession(appContext)
                SoundPlayer.stopFocusAmbientLoop()
                com.example.notification.AlarmScheduler.cancelFocusCompletionAlarm(appContext)
                com.example.notification.NotificationHelper.setPriorityDnd(appContext, false)
                com.example.notification.NotificationHelper.cancelFocusCountdownNotification(appContext)
                if ((p.isRunning || p.isPaused) && elapsedMinutes >= 1 &&
                    com.example.data.FocusSessionPrefs.tryClaimSessionLog(appContext, stopKey)
                ) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val repo = com.example.data.Repository(
                                com.example.data.AppDatabase.getInstance(appContext).appDao(),
                                appContext
                            )
                            val language = repo.userProfile.firstOrNull()?.language ?: "en"
                            val strings = com.example.i18n.stringsFor(language)
                            val label = p.linkedCourseName.ifBlank { strings.focusGeneralStudy }
                            val modeLabel = com.example.data.UserExperiencePrefs.formatFocusModeLabel(
                                modeLabel = p.modeLabel,
                                endedEarly = true
                            )
                            repo.logFocusSession(
                                courseCode = p.linkedCourseCode,
                                courseName = label,
                                durationMinutes = elapsedMinutes,
                                modeLabel = modeLabel
                            )
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_DISMISS = "com.example.studysync.ACTION_DISMISS"
        const val ACTION_STOP_ALARM = "com.example.studysync.ACTION_STOP_ALARM"
        const val ACTION_SNOOZE_ALARM = "com.example.studysync.ACTION_SNOOZE_ALARM"
        const val ACTION_COMPLETE_REMINDER = "com.example.studysync.ACTION_COMPLETE_REMINDER"
        const val ACTION_COMPLETE_ASSIGNMENT = "com.example.studysync.ACTION_COMPLETE_ASSIGNMENT"
        const val ACTION_FOCUS_PAUSE = "com.example.studysync.ACTION_FOCUS_PAUSE"
        const val ACTION_FOCUS_RESUME = "com.example.studysync.ACTION_FOCUS_RESUME"
        const val ACTION_FOCUS_STOP = "com.example.studysync.ACTION_FOCUS_STOP"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_ASSIGNMENT_ID = "assignment_id"
        const val EXTRA_SNOOZE_MINUTES = "snooze_minutes"
    }
}
