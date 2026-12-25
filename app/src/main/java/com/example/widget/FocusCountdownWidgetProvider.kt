package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.FocusSessionPrefs

class FocusCountdownWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val state = FocusSessionPrefs.loadSession(context)
        val now = System.currentTimeMillis()
        val isActivelyRunning = state.isRunning && state.endEpochMillis > now

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(WidgetRefreshHelper.EXTRA_OPEN_FOCUS, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            4102,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val courseLabel = listOf(state.linkedCourseCode.trim(), state.linkedCourseName.trim())
            .firstOrNull { it.isNotEmpty() }
            ?: state.modeLabel.ifBlank { "${state.durationMinutes}m Focus" }

        appWidgetIds.forEach { appWidgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_focus_countdown)
            views.setOnClickPendingIntent(R.id.widget_focus_root, pendingIntent)

            when {
                isActivelyRunning -> {
                    val remainingMs = (state.endEpochMillis - now).coerceAtLeast(0L)
                    val base = SystemClock.elapsedRealtime() + remainingMs
                    views.setTextViewText(R.id.widget_focus_badge, "FOCUSING")
                    views.setTextViewText(R.id.widget_focus_course, courseLabel)
                    views.setTextViewText(R.id.widget_focus_hint, "Tap to open Focus")
                    views.setViewVisibility(R.id.widget_focus_chronometer, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_focus_static_time, View.GONE)
                    views.setChronometer(R.id.widget_focus_chronometer, base, null, true)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        views.setChronometerCountDown(R.id.widget_focus_chronometer, true)
                    }
                }
                state.isPaused && state.remainingSeconds > 0 -> {
                    views.setTextViewText(R.id.widget_focus_badge, "PAUSED")
                    views.setTextViewText(
                        R.id.widget_focus_static_time,
                        NextClassSnapshotStore.formatMmSs(state.remainingSeconds)
                    )
                    views.setTextViewText(R.id.widget_focus_course, courseLabel)
                    views.setTextViewText(R.id.widget_focus_hint, "Tap to resume")
                    views.setViewVisibility(R.id.widget_focus_chronometer, View.GONE)
                    views.setViewVisibility(R.id.widget_focus_static_time, View.VISIBLE)
                    views.setChronometer(R.id.widget_focus_chronometer, SystemClock.elapsedRealtime(), null, false)
                }
                else -> {
                    views.setTextViewText(R.id.widget_focus_badge, "FOCUS READY")
                    views.setTextViewText(
                        R.id.widget_focus_static_time,
                        NextClassSnapshotStore.formatMmSs(state.durationMinutes * 60)
                    )
                    views.setTextViewText(R.id.widget_focus_course, courseLabel)
                    views.setTextViewText(R.id.widget_focus_hint, "Tap to start session")
                    views.setViewVisibility(R.id.widget_focus_chronometer, View.GONE)
                    views.setViewVisibility(R.id.widget_focus_static_time, View.VISIBLE)
                    views.setChronometer(R.id.widget_focus_chronometer, SystemClock.elapsedRealtime(), null, false)
                }
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
