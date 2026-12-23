package com.antigravity.nownudge.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.antigravity.nownudge.R
import com.antigravity.nownudge.data.NudgeItem
import com.antigravity.nownudge.data.NudgeStore
import com.antigravity.nownudge.data.NudgeType
import com.antigravity.nownudge.engine.NudgeActionExecutor
import com.antigravity.nownudge.ui.ClipboardScanActivity
import com.antigravity.nownudge.ui.MainActivity

object WidgetUpdater {

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val cardIds = manager.getAppWidgetIds(ComponentName(context, NowNudgeCardWidget::class.java))
        for (id in cardIds) {
            updateCardWidget(context, manager, id)
        }
        val pillIds = manager.getAppWidgetIds(ComponentName(context, NowNudgePillWidget::class.java))
        for (id in pillIds) {
            updatePillWidget(context, manager, id)
        }
    }

    fun updateCardWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val store = NudgeStore(context)
        val nudges = store.getNudges()
        val activeIndex = store.getActiveIndex()
        val active = nudges.getOrNull(activeIndex)
        val personal = store.getPersonalData()

        val views = RemoteViews(context.packageName, R.layout.widget_now_nudge_card)

        // Open main app on root header tap
        views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context, 100))

        // Clipboard scan button
        views.setOnClickPendingIntent(R.id.widget_btn_scan, scanClipboardPendingIntent(context, 101))

        if (active != null) {
            views.setTextViewText(
                R.id.widget_meta,
                "${active.source} • ${store.formatRelativeTime(active.timestamp)}"
            )
            views.setImageViewResource(R.id.widget_nudge_icon, active.type.iconRes)
            views.setTextViewText(R.id.widget_nudge_title, active.title)
            views.setTextViewText(R.id.widget_nudge_subtitle, active.subtitle)
            views.setTextViewText(R.id.widget_action_btn, active.type.primaryActionLabel)
            views.setOnClickPendingIntent(R.id.widget_action_btn, actionForNudge(context, active, 120))
            views.setOnClickPendingIntent(R.id.widget_suggestion_card, actionForNudge(context, active, 121))
            views.setViewVisibility(R.id.widget_chip_dismiss, View.VISIBLE)
            views.setOnClickPendingIntent(
                R.id.widget_chip_dismiss,
                broadcastPendingIntent(context, NudgeActionReceiver.ACTION_DISMISS, 130)
            )
        } else {
            views.setTextViewText(R.id.widget_meta, "En dispositivo • Listo")
            views.setImageViewResource(R.id.widget_nudge_icon, R.drawable.ic_sparkle_ai)
            views.setTextViewText(R.id.widget_nudge_title, context.getString(R.string.nudge_empty_title))
            views.setTextViewText(R.id.widget_nudge_subtitle, context.getString(R.string.nudge_empty_subtitle))
            views.setTextViewText(R.id.widget_action_btn, "Analizar")
            views.setOnClickPendingIntent(R.id.widget_action_btn, scanClipboardPendingIntent(context, 122))
            views.setOnClickPendingIntent(R.id.widget_suggestion_card, scanClipboardPendingIntent(context, 123))
            views.setViewVisibility(R.id.widget_chip_dismiss, View.GONE)
        }

        // Prev/Next navigation when multiple suggestions exist
        if (nudges.size > 1) {
            views.setViewVisibility(R.id.widget_counter, View.VISIBLE)
            views.setViewVisibility(R.id.widget_btn_prev, View.VISIBLE)
            views.setViewVisibility(R.id.widget_btn_next, View.VISIBLE)
            views.setTextViewText(R.id.widget_counter, "${activeIndex + 1}/${nudges.size}")
            views.setOnClickPendingIntent(
                R.id.widget_btn_prev,
                broadcastPendingIntent(context, NudgeActionReceiver.ACTION_PREV, 140)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_next,
                broadcastPendingIntent(context, NudgeActionReceiver.ACTION_NEXT, 141)
            )
        } else {
            views.setViewVisibility(R.id.widget_counter, View.GONE)
            views.setViewVisibility(R.id.widget_btn_prev, View.GONE)
            views.setViewVisibility(R.id.widget_btn_next, View.GONE)
        }

        // Quick personal data chips
        views.setTextViewText(R.id.widget_chip_name, personal.shortName())
        views.setOnClickPendingIntent(
            R.id.widget_chip_name,
            copyPersonalPendingIntent(context, "name", personal.fullName, 150)
        )
        views.setOnClickPendingIntent(
            R.id.widget_chip_phone,
            copyPersonalPendingIntent(context, "phone", personal.phone, 151)
        )
        views.setOnClickPendingIntent(
            R.id.widget_chip_email,
            copyPersonalPendingIntent(context, "email", personal.email, 152)
        )

        manager.updateAppWidget(widgetId, views)
    }

    fun updatePillWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val store = NudgeStore(context)
        val active = store.getActiveNudge()

        val views = RemoteViews(context.packageName, R.layout.widget_now_nudge_pill)
        views.setOnClickPendingIntent(R.id.pill_root, openAppPendingIntent(context, 200))

        if (active != null) {
            views.setImageViewResource(R.id.pill_icon, active.type.iconRes)
            views.setTextViewText(R.id.pill_title, active.title)
            views.setTextViewText(R.id.pill_subtitle, "${active.source} • ${active.subtitle}")
            views.setTextViewText(R.id.pill_action_btn, active.type.primaryActionLabel)
            views.setOnClickPendingIntent(R.id.pill_action_btn, actionForNudge(context, active, 210))
        } else {
            views.setImageViewResource(R.id.pill_icon, R.drawable.ic_sparkle_mono)
            views.setTextViewText(R.id.pill_title, "Now Nudge")
            views.setTextViewText(R.id.pill_subtitle, "Toca para analizar portapapeles")
            views.setTextViewText(R.id.pill_action_btn, "Escanear")
            views.setOnClickPendingIntent(R.id.pill_action_btn, scanClipboardPendingIntent(context, 211))
        }

        manager.updateAppWidget(widgetId, views)
    }

    private fun actionForNudge(context: Context, item: NudgeItem, requestCode: Int): PendingIntent {
        if (item.type == NudgeType.CODE || item.type == NudgeType.PERSONAL_INFO) {
            val intent = Intent(context, NudgeActionReceiver::class.java).apply {
                action = NudgeActionReceiver.ACTION_COPY_TEXT
                putExtra(NudgeActionReceiver.EXTRA_LABEL, item.title)
                putExtra(NudgeActionReceiver.EXTRA_VALUE, item.value)
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val intent = NudgeActionExecutor.buildPrimaryIntent(context, item)
            ?: Intent(context, MainActivity::class.java)
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scanClipboardPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, ClipboardScanActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun broadcastPendingIntent(context: Context, actionName: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, NudgeActionReceiver::class.java).apply {
            action = actionName
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun copyPersonalPendingIntent(
        context: Context,
        key: String,
        value: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, NudgeActionReceiver::class.java).apply {
            action = NudgeActionReceiver.ACTION_COPY_DATA
            putExtra(NudgeActionReceiver.EXTRA_DATA_KEY, key)
            putExtra(NudgeActionReceiver.EXTRA_VALUE, value)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
