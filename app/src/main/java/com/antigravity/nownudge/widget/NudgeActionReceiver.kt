package com.antigravity.nownudge.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.antigravity.nownudge.data.NudgeStore
import com.antigravity.nownudge.engine.NudgeActionExecutor
import com.antigravity.nownudge.ui.MainActivity

class NudgeActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = NudgeStore(context)
        when (intent.action) {
            ACTION_PREV -> {
                store.setActiveIndex(store.getActiveIndex() - 1)
                WidgetUpdater.updateAll(context)
            }
            ACTION_NEXT -> {
                store.setActiveIndex(store.getActiveIndex() + 1)
                WidgetUpdater.updateAll(context)
            }
            ACTION_DISMISS -> {
                store.removeNudgeAt(store.getActiveIndex())
                WidgetUpdater.updateAll(context)
            }
            ACTION_COPY_TEXT -> {
                val label = intent.getStringExtra(EXTRA_LABEL) ?: "Now Nudge"
                val value = intent.getStringExtra(EXTRA_VALUE).orEmpty()
                NudgeActionExecutor.copyToClipboard(context, label, value)
            }
            ACTION_COPY_DATA -> {
                val key = intent.getStringExtra(EXTRA_DATA_KEY).orEmpty()
                val personal = store.getPersonalData()
                val (label, value) = when (key) {
                    "name" -> "Nombre" to personal.fullName
                    "phone" -> "Teléfono" to personal.phone
                    "email" -> "Correo" to personal.email
                    "address" -> "Dirección" to personal.address
                    "id" -> "Documento" to personal.idDoc
                    else -> "Dato" to intent.getStringExtra(EXTRA_VALUE).orEmpty()
                }
                if (value.isBlank()) {
                    val openData = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_DATA)
                    }
                    context.startActivity(openData)
                } else {
                    NudgeActionExecutor.copyToClipboard(context, label, value)
                }
            }
            ACTION_REFRESH_ALL -> WidgetUpdater.updateAll(context)
        }
    }

    companion object {
        const val ACTION_PREV = "com.antigravity.nownudge.ACTION_PREV"
        const val ACTION_NEXT = "com.antigravity.nownudge.ACTION_NEXT"
        const val ACTION_DISMISS = "com.antigravity.nownudge.ACTION_DISMISS"
        const val ACTION_COPY_TEXT = "com.antigravity.nownudge.ACTION_COPY_TEXT"
        const val ACTION_COPY_DATA = "com.antigravity.nownudge.ACTION_COPY_DATA"
        const val ACTION_REFRESH_ALL = "com.antigravity.nownudge.ACTION_REFRESH_ALL"
        const val EXTRA_LABEL = "extra_label"
        const val EXTRA_VALUE = "extra_value"
        const val EXTRA_DATA_KEY = "extra_data_key"
    }
}
