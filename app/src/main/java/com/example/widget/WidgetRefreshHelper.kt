package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

object WidgetRefreshHelper {
    const val EXTRA_OPEN_FOCUS = "extra_open_focus_widget"

    fun refreshNextClassWidget(context: Context) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(app, NextClassWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val intent = Intent(app, NextClassWidgetProvider::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        }
        app.sendBroadcast(intent)
    }

    fun refreshFocusWidget(context: Context) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(app, FocusCountdownWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val intent = Intent(app, FocusCountdownWidgetProvider::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        }
        app.sendBroadcast(intent)
    }

    fun refreshAll(context: Context) {
        refreshNextClassWidget(context)
        refreshFocusWidget(context)
    }
}
