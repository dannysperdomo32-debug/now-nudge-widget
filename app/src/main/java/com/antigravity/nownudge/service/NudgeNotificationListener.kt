package com.antigravity.nownudge.service

import android.app.Notification
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.antigravity.nownudge.data.NudgeStore
import com.antigravity.nownudge.engine.NudgeAnalyzer
import com.antigravity.nownudge.widget.WidgetUpdater

class NudgeNotificationListener : NotificationListenerService() {

    private val sourceLabels = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WhatsApp Bus.",
        "org.telegram.messenger" to "Telegram",
        "com.google.android.apps.messaging" to "Mensajes",
        "com.samsung.android.messaging" to "Mensajes",
        "com.google.android.gm" to "Gmail",
        "com.instagram.android" to "Instagram",
        "com.facebook.orca" to "Messenger",
        "com.microsoft.office.outlook" to "Outlook"
    )

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        val sourceName = sourceLabels[pkg] ?: return

        val extras = sbn.notification?.extras ?: return
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: return

        if (text.isBlank()) return

        val store = NudgeStore(this)
        val detected = NudgeAnalyzer.analyze(text, sourceName, store.getPersonalData())
        if (detected.isNotEmpty()) {
            store.addNudges(detected)
            WidgetUpdater.updateAll(this)
            if (store.isFloatingRunning()) {
                val updateIntent = Intent(this, FloatingNudgeService::class.java).apply {
                    action = FloatingNudgeService.ACTION_REFRESH
                }
                try {
                    startService(updateIntent)
                } catch (_: Exception) {
                }
            }
        }
    }
}
