package com.example.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.AppDatabase
import com.example.data.model.SmartPreferenceEntity
import com.example.domain.HabitStatsHelper
import com.example.domain.SmartCompanionEngine
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Lightweight periodic WorkManager job that delivers at most 1 Morning Plan and
 * 1 Evening Summary notification per day, strictly generated on-device and
 * respecting user toggles and quiet hours.
 */
class SmartDailyWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getInstance(applicationContext)
        val dao = db.appDao()
        val profile = dao.getUserProfileSync() ?: return Result.success()
        if (!profile.isLoggedIn) return Result.success()

        val prefs = dao.getSmartPreferencesSync() ?: SmartPreferenceEntity()
        if (!prefs.smartNotificationsEnabled) return Result.success()

        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        if (SmartCompanionEngine.isQuietHour(hour, prefs.quietStartHour, prefs.quietEndHour)) {
            return Result.success()
        }

        val todayKey = HabitStatsHelper.todayDateKey(now)
        val isSw = profile.language == "sw"

        val shouldSendMorning = hour in prefs.morningPlanHour until (prefs.morningPlanHour + 2) &&
            prefs.lastMorningNotifDate != todayKey
        val shouldSendEvening = hour in prefs.eveningSummaryHour until (prefs.eveningSummaryHour + 2) &&
            prefs.lastEveningNotifDate != todayKey

        if (!shouldSendMorning && !shouldSendEvening) return Result.success()

        val snapshot = SmartCompanionEngine.buildSnapshot(
            allTimetables = dao.getAllTimetableItemsSync(),
            assignments = dao.getAllAssignmentsSync(),
            habits = dao.getAllHabitsIncludingDeletedSync(),
            habitLogs = dao.getAllHabitLogsIncludingDeletedSync(),
            goals = dao.getAllGoalsIncludingDeletedSync(),
            focusSessions = dao.getAllFocusSessions().first(),
            routineLogs = dao.getAllRoutineLogs().first(),
            dismissedCooldowns = SmartCompanionEngine.decodeCooldowns(prefs.dismissedCooldownsJson),
            isSwahili = isSw,
            nowMillis = now
        )

        if (shouldSendMorning) {
            NotificationHelper.showSmartDailyNotification(
                context = applicationContext,
                notificationId = NOTIF_ID_MORNING,
                title = if (isSw) "Mpango wako wa leo" else "Your smart plan for today",
                body = snapshot.morningPlanSummary
            )
            dao.saveSmartPreferences(prefs.copy(lastMorningNotifDate = todayKey))
        } else if (shouldSendEvening) {
            NotificationHelper.showSmartDailyNotification(
                context = applicationContext,
                notificationId = NOTIF_ID_EVENING,
                title = if (isSw) "Muhtasari wa siku yako" else "Your daily wrap-up",
                body = snapshot.eveningSummary
            )
            dao.saveSmartPreferences(prefs.copy(lastEveningNotifDate = todayKey))
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "studysync_smart_daily_worker"
        private const val NOTIF_ID_MORNING = 9401
        private const val NOTIF_ID_EVENING = 9402

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<SmartDailyWorker>(1, TimeUnit.HOURS).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
