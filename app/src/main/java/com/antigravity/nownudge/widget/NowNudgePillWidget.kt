package com.antigravity.nownudge.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

class NowNudgePillWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            WidgetUpdater.updatePillWidget(context, appWidgetManager, id)
        }
    }

    override fun onEnabled(context: Context) {
        WidgetUpdater.updateAll(context)
    }
}
