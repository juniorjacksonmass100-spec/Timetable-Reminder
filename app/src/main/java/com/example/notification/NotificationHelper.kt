package com.example.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.ReminderAlarmActivity
import com.example.i18n.LanguagePrefs
import com.example.i18n.stringsFor
import com.example.receiver.NotificationActionReceiver

object NotificationHelper {

    const val CHANNEL_ACADEMIC = "studysync_academic_channel"
    const val CHANNEL_ACADEMIC_SILENT = "studysync_academic_silent_channel"
    const val CHANNEL_ROUTINE = "studysync_routine_channel"
    const val CHANNEL_REMINDERS = "studysync_reminders_channel"
    const val CHANNEL_ANNOUNCEMENTS = "studysync_announcements_channel"
    const val CHANNEL_FOCUS = "studysync_focus_channel"
    const val CHANNEL_SMART_PLAN = "studysync_smart_plan_channel"
    const val CHANNEL_ADMIN_ALERTS = "studysync_admin_alerts_channel"

    const val EXTRA_CHECKIN_COURSE_CODE = "extra_checkin_course_code"
    const val EXTRA_CHECKIN_COURSE_NAME = "extra_checkin_course_name"
    const val EXTRA_CHECKIN_SESSION_TYPE = "extra_checkin_session_type"
    const val EXTRA_OPEN_NEWS = "extra_open_news"
    const val EXTRA_OPEN_ASSIGNMENTS = "extra_open_assignments"
    const val EXTRA_OPEN_REMINDERS = "extra_open_reminders"
    const val EXTRA_OPEN_SMART_PLAN = "extra_open_smart_plan"
    const val EXTRA_OPEN_ADMIN_RESETS = "extra_open_admin_resets"
    const val EXTRA_OPEN_ADMIN_SUBMISSIONS = "extra_open_admin_submissions"
    const val EXTRA_ASSIGNMENT_ID = "extra_assignment_id"

    private const val NOTIFICATION_ID_ADMIN_RESETS = 9410
    private const val NOTIFICATION_ID_ADMIN_SUBMISSIONS = 9411
    private const val ADMIN_ALERT_PREFS = "studysync_admin_alert_prefs"
    private const val KEY_LAST_RESET_ALERT_MS = "last_reset_alert_millis"
    private const val KEY_LAST_SUBMISSION_ALERT_MS = "last_submission_alert_millis"

    fun canUseFullScreenIntent(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            return manager.canUseFullScreenIntent()
        }
        return true
    }

    fun openFullScreenIntentSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
        val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(fallback)
    }

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val academicChannel = NotificationChannel(
                CHANNEL_ACADEMIC,
                "Academic Lectures & Tutorials",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Automatic reminders for university lectures, tutorials, class prep, and post-lecture check-ins."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 150, 250)
            }

            val academicSilentChannel = NotificationChannel(
                CHANNEL_ACADEMIC_SILENT,
                "Muted Class Alerts (During Ongoing Lecture)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Silent reminders for upcoming classes delivered without sound or vibration when another lecture is already in progress."
                setSound(null, null)
                enableVibration(false)
            }

            val routineChannel = NotificationChannel(
                CHANNEL_ROUTINE,
                "Daily Routine & Habits",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Daily wake up, devotion, exercise, and study session prompts."
                enableVibration(true)
            }

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                "Tasks, Assignments & Custom Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Due date alarms for custom reminders, assignments, exams, and personal tasks."
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }

            val announcementChannel = NotificationChannel(
                CHANNEL_ANNOUNCEMENTS,
                "Campus News & Urgent Notices",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Live announcements, room updates, and campus alerts from administrators."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 120, 300)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }

            val focusChannel = NotificationChannel(
                CHANNEL_FOCUS,
                "Study Focus Mode",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Completion alerts for timed study focus sessions."
                enableVibration(true)
            }

            val smartPlanChannel = NotificationChannel(
                CHANNEL_SMART_PLAN,
                "Smart Daily Plan & Summaries",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Gentle morning plan and evening summary generated locally on your device."
                enableVibration(false)
            }

            val adminAlertsChannel = NotificationChannel(
                CHANNEL_ADMIN_ALERTS,
                "Admin Password Reset Requests",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for administrators when a student submits a password reset request."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 120, 250)
            }

            manager.createNotificationChannel(academicChannel)
            manager.createNotificationChannel(academicSilentChannel)
            manager.createNotificationChannel(routineChannel)
            manager.createNotificationChannel(reminderChannel)
            manager.createNotificationChannel(announcementChannel)
            manager.createNotificationChannel(focusChannel)
            manager.createNotificationChannel(smartPlanChannel)
            manager.createNotificationChannel(adminAlertsChannel)
        }
    }

    fun showNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        channelId: String = CHANNEL_ACADEMIC,
        subText: String? = null,
        soundKey: String? = null,
        checkInCourseCode: String? = null,
        checkInCourseName: String? = null,
        checkInSessionType: String? = null,
        silent: Boolean = false,
        openNewsSheet: Boolean = false,
        openAssignmentsScreen: Boolean = false,
        openRemindersScreen: Boolean = false,
        assignmentId: Long = -1L
    ) {
        createNotificationChannels(context)
        val strings = stringsFor(LanguagePrefs.getLanguage(context))

        val effectiveChannelId = if (silent && channelId == CHANNEL_ACADEMIC) {
            CHANNEL_ACADEMIC_SILENT
        } else {
            channelId
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!checkInCourseName.isNullOrBlank()) {
                putExtra(EXTRA_CHECKIN_COURSE_CODE, checkInCourseCode.orEmpty())
                putExtra(EXTRA_CHECKIN_COURSE_NAME, checkInCourseName)
                putExtra(EXTRA_CHECKIN_SESSION_TYPE, checkInSessionType ?: "Lecture")
            }
            if (openNewsSheet) {
                putExtra(EXTRA_OPEN_NEWS, true)
            }
            if (openAssignmentsScreen || assignmentId > 0L) {
                putExtra(EXTRA_OPEN_ASSIGNMENTS, true)
            }
            if (openRemindersScreen) {
                putExtra(EXTRA_OPEN_REMINDERS, true)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_DISMISS
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 1,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, effectiveChannelId)
            .setSmallIcon(R.drawable.ic_notif_studysync)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(if (silent) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_MAX)
            .setCategory(
                when {
                    channelId == CHANNEL_ANNOUNCEMENTS -> NotificationCompat.CATEGORY_MESSAGE
                    silent -> NotificationCompat.CATEGORY_REMINDER
                    else -> NotificationCompat.CATEGORY_ALARM
                }
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSilent(silent)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (!checkInCourseName.isNullOrBlank()) {
            builder.addAction(R.drawable.ic_notif_studysync, strings.notifActionRateClass, pendingIntent)
        }
        if (assignmentId > 0L) {
            val completeAssignmentIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_COMPLETE_ASSIGNMENT
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(NotificationActionReceiver.EXTRA_ASSIGNMENT_ID, assignmentId)
            }
            val completeAssignmentPendingIntent = PendingIntent.getBroadcast(
                context,
                notificationId * 10 + 4,
                completeAssignmentIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(R.drawable.ic_notif_studysync, strings.notifActionMarkDone, completeAssignmentPendingIntent)
        }
        builder.addAction(R.drawable.ic_notif_studysync, strings.notifActionDismiss, dismissPendingIntent)

        val resolvedSubText = subText ?: if (silent) strings.notifMutedSubText else null
        if (!resolvedSubText.isNullOrEmpty()) {
            builder.setSubText(resolvedSubText)
        }

        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(notificationId, builder.build())
        } catch (e: Exception) {
            android.util.Log.e("NotificationHelper", "Failed to show notification $notificationId", e)
        }
    }

    /**
     * Full-screen ringing alarm notification used ONLY for Custom Reminders.
     */
    fun showFullScreenReminderAlarmNotification(
        context: Context,
        notificationId: Int,
        reminderId: Long,
        title: String,
        message: String,
        category: String,
        priority: String,
        soundKey: String,
        customPhotoPath: String = "",
        reducedMotion: Boolean = false
    ): Intent {
        createNotificationChannels(context)
        val strings = stringsFor(LanguagePrefs.getLanguage(context))

        val alarmActivityIntent = Intent(context, ReminderAlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(ReminderAlarmActivity.EXTRA_REMINDER_ID, reminderId)
            putExtra(ReminderAlarmActivity.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(ReminderAlarmActivity.EXTRA_TITLE, title)
            putExtra(ReminderAlarmActivity.EXTRA_MESSAGE, message)
            putExtra(ReminderAlarmActivity.EXTRA_CATEGORY, category)
            putExtra(ReminderAlarmActivity.EXTRA_PRIORITY, priority)
            putExtra(ReminderAlarmActivity.EXTRA_SOUND_KEY, soundKey)
            putExtra(ReminderAlarmActivity.EXTRA_CUSTOM_PHOTO_PATH, customPhotoPath)
            putExtra(ReminderAlarmActivity.EXTRA_REDUCED_MOTION, reducedMotion)
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            alarmActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_STOP_ALARM
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(NotificationActionReceiver.EXTRA_REMINDER_ID, reminderId)
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_SNOOZE_ALARM
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(NotificationActionReceiver.EXTRA_REMINDER_ID, reminderId)
            putExtra(NotificationActionReceiver.EXTRA_SNOOZE_MINUTES, 5)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 3,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val canUseFullScreen = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            manager.canUseFullScreenIntent()

        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notif_studysync)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setDeleteIntent(stopPendingIntent)
            .addAction(R.drawable.ic_notif_studysync, strings.notifActionStopAlarm, stopPendingIntent)
            .addAction(R.drawable.ic_notif_studysync, strings.notifActionSnooze5m, snoozePendingIntent)

        if (canUseFullScreen) {
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }

        try {
            manager.notify(notificationId, builder.build())
        } catch (e: Exception) {
            android.util.Log.e("NotificationHelper", "Failed to show reminder alarm $notificationId", e)
        }

        return alarmActivityIntent
    }

    /**
     * Heads-up pop-up notification used when a student selects Pop-up mode for a reminder
     * (and as a graceful fallback if full-screen intent permission is disabled).
     */
    fun showPopUpReminderNotification(
        context: Context,
        notificationId: Int,
        reminderId: Long,
        title: String,
        message: String,
        category: String
    ) {
        createNotificationChannels(context)
        val strings = stringsFor(LanguagePrefs.getLanguage(context))

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_REMINDERS, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_SNOOZE_ALARM
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(NotificationActionReceiver.EXTRA_REMINDER_ID, reminderId)
            putExtra(NotificationActionReceiver.EXTRA_SNOOZE_MINUTES, 5)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 3,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_STOP_ALARM
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(NotificationActionReceiver.EXTRA_REMINDER_ID, reminderId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 2,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notif_studysync)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setSubText(category.ifBlank { strings.remindersTitle })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(R.drawable.ic_notif_studysync, strings.notifActionSnooze5m, snoozePendingIntent)
            .addAction(R.drawable.ic_notif_studysync, strings.notifActionDismiss, dismissPendingIntent)

        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(notificationId, builder.build())
        } catch (e: Exception) {
            android.util.Log.e("NotificationHelper", "Failed to show popup reminder $notificationId", e)
        }
    }

    fun showTestNotification(context: Context) {
        val strings = stringsFor(LanguagePrefs.getLanguage(context))
        showNotification(
            context = context,
            notificationId = 9999,
            title = strings.notifTestTitle,
            message = strings.notifTestBody,
            channelId = CHANNEL_ACADEMIC,
            subText = strings.appName
        )
    }

    const val NOTIFICATION_ID_FOCUS = 7788

    fun setPriorityDnd(context: Context, enable: Boolean) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            if (manager.isNotificationPolicyAccessGranted) {
                if (enable) {
                    manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                } else {
                    manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                }
            }
        } catch (_: Exception) {}
    }

    fun showFocusCountdownNotification(
        context: Context,
        minsLeft: Int,
        secsLeft: Int,
        courseName: String,
        isPaused: Boolean,
        endEpochMillis: Long = 0L
    ) {
        createNotificationChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val timeStr = String.format(java.util.Locale.getDefault(), "%02d:%02d", minsLeft, secsLeft)

        val mainIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingMain = PendingIntent.getActivity(
            context,
            7001,
            mainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseResumeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = if (isPaused) NotificationActionReceiver.ACTION_FOCUS_RESUME else NotificationActionReceiver.ACTION_FOCUS_PAUSE
        }
        val pendingPauseResume = PendingIntent.getBroadcast(
            context,
            7002,
            pauseResumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_FOCUS_STOP
        }
        val pendingStop = PendingIntent.getBroadcast(
            context,
            7003,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_FOCUS)
            .setSmallIcon(R.drawable.ic_notif_studysync)
            .setContentIntent(pendingMain)
            .setDeleteIntent(pendingStop)
            .setOngoing(!isPaused)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setSubText("Study Focus Mode")

        if (isPaused) {
            builder.setContentTitle("Focus Paused ($timeStr)")
                .setContentText("Remaining: $timeStr • Tap Resume or open app")
                .setUsesChronometer(false)
                .setShowWhen(false)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .addAction(0, "Resume", pendingPauseResume)
                .addAction(0, "Stop", pendingStop)
        } else {
            val safeEnd = if (endEpochMillis > System.currentTimeMillis()) {
                endEpochMillis
            } else {
                System.currentTimeMillis() + (minsLeft * 60 + secsLeft) * 1000L
            }
            builder.setContentTitle("Focusing: $courseName")
                .setContentText("Focus session in progress • Tap to open")
                .setWhen(safeEnd)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .addAction(0, "Pause", pendingPauseResume)
                .addAction(0, "Stop", pendingStop)
        }

        try {
            manager.notify(NOTIFICATION_ID_FOCUS, builder.build())
        } catch (e: Exception) {
            android.util.Log.e("NotificationHelper", "Failed to show focus countdown", e)
        }
    }

    fun cancelFocusCountdownNotification(context: Context) {
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(NOTIFICATION_ID_FOCUS)
        } catch (_: Exception) {}
    }

    fun showSmartDailyNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        createNotificationChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_SMART_PLAN, true)
        }
        val pi = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_SMART_PLAN)
            .setSmallIcon(R.drawable.ic_notif_studysync)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(notificationId, notification)
        } catch (_: Exception) {
        }
    }

    /**
     * Checks whether a newer pending reset timestamp arrived and notifies the admin once.
     */
    fun notifyAdminIfNewResetRequest(
        context: Context,
        pendingCount: Int,
        latestCreatedAtMillis: Long,
        latestRequesterLabel: String
    ) {
        if (pendingCount <= 0 || latestCreatedAtMillis <= 0L) return
        val prefs = context.getSharedPreferences(ADMIN_ALERT_PREFS, Context.MODE_PRIVATE)
        val lastSeen = prefs.getLong(KEY_LAST_RESET_ALERT_MS, 0L)
        if (latestCreatedAtMillis <= lastSeen) return
        prefs.edit().putLong(KEY_LAST_RESET_ALERT_MS, latestCreatedAtMillis).apply()

        createNotificationChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ADMIN_RESETS, true)
        }
        val pi = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_ADMIN_RESETS,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (pendingCount == 1) {
            "Password reset request"
        } else {
            "$pendingCount pending password resets"
        }
        val body = "Latest: $latestRequesterLabel. Tap to open Admin Console → Resets."
        val notification = NotificationCompat.Builder(context, CHANNEL_ADMIN_ALERTS)
            .setSmallIcon(R.drawable.ic_notif_studysync)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(NOTIFICATION_ID_ADMIN_RESETS, notification)
        } catch (_: Exception) {
        }
    }

    /**
     * Checks whether a newer pending student PDF submission arrived and notifies the admin once.
     */
    fun notifyAdminIfNewLibrarySubmission(
        context: Context,
        pendingCount: Int,
        latestCreatedAtMillis: Long,
        latestTitle: String,
        submitterLabel: String
    ) {
        if (pendingCount <= 0 || latestCreatedAtMillis <= 0L) return
        val prefs = context.getSharedPreferences(ADMIN_ALERT_PREFS, Context.MODE_PRIVATE)
        val lastSeen = prefs.getLong(KEY_LAST_SUBMISSION_ALERT_MS, 0L)
        if (latestCreatedAtMillis <= lastSeen) return
        prefs.edit().putLong(KEY_LAST_SUBMISSION_ALERT_MS, latestCreatedAtMillis).apply()

        createNotificationChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ADMIN_SUBMISSIONS, true)
        }
        val pi = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_ADMIN_SUBMISSIONS,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (pendingCount == 1) {
            "New library PDF submitted"
        } else {
            "$pendingCount PDFs awaiting review"
        }
        val body = "\"$latestTitle\" by $submitterLabel. Tap to review in Admin Console."
        val notification = NotificationCompat.Builder(context, CHANNEL_ADMIN_ALERTS)
            .setSmallIcon(R.drawable.ic_notif_studysync)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(NOTIFICATION_ID_ADMIN_SUBMISSIONS, notification)
        } catch (_: Exception) {
        }
    }
}

