package com.antigravity.nownudge.engine

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import com.antigravity.nownudge.data.NudgeItem
import com.antigravity.nownudge.data.NudgeType

object NudgeActionExecutor {

    fun buildPrimaryIntent(context: Context, item: NudgeItem): Intent? {
        return when (item.type) {
            NudgeType.CALENDAR -> {
                Intent(Intent.ACTION_INSERT).apply {
                    data = CalendarContract.Events.CONTENT_URI
                    putExtra(CalendarContract.Events.TITLE, item.title)
                    putExtra(CalendarContract.Events.DESCRIPTION, item.value)
                    if (item.eventStartMillis > 0L) {
                        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, item.eventStartMillis)
                        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, item.eventEndMillis)
                    }
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            NudgeType.MAPS -> {
                val query = Uri.encode(item.value)
                Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$query")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            NudgeType.PHONE -> {
                val cleaned = item.value.replace(Regex("[^+\\d]"), "")
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            NudgeType.EMAIL -> {
                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${item.value}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            NudgeType.LINK -> {
                val url = if (item.value.startsWith("http", ignoreCase = true)) {
                    item.value
                } else {
                    "https://${item.value}"
                }
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            NudgeType.CODE, NudgeType.PERSONAL_INFO -> null
        }
    }

    fun executePrimary(context: Context, item: NudgeItem) {
        if (item.type == NudgeType.CODE || item.type == NudgeType.PERSONAL_INFO) {
            copyToClipboard(context, item.title, item.value)
            return
        }
        val intent = buildPrimaryIntent(context, item)
        if (intent != null) {
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
                copyToClipboard(context, item.title, item.value)
                Toast.makeText(context, "Copiado: no se encontró una app compatible", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun openWhatsApp(context: Context, phone: String) {
        val digits = phone.filter { it.isDigit() }
        val normalized = if (digits.length == 10 && digits.startsWith("3")) "57$digits" else digits
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$normalized")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            copyToClipboard(context, "Teléfono", phone)
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        if (text.isBlank()) {
            Toast.makeText(context, "Configura este dato en la pestaña Datos", Toast.LENGTH_SHORT).show()
            return
        }
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Copiado: ${text.take(36)}", Toast.LENGTH_SHORT).show()
    }
}
