package com.antigravity.nownudge.ui

import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.antigravity.nownudge.data.NudgeStore
import com.antigravity.nownudge.engine.NudgeAnalyzer
import com.antigravity.nownudge.service.FloatingNudgeService
import com.antigravity.nownudge.widget.WidgetUpdater

class ClipboardScanActivity : AppCompatActivity() {

    private var scanned = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus || scanned) return
        scanned = true

        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clipText = clipboard.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(this)
            ?.toString()
            ?.trim()
            .orEmpty()

        if (clipText.isBlank()) {
            Toast.makeText(this, "Tu portapapeles está vacío", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val store = NudgeStore(this)
        val detected = NudgeAnalyzer.analyze(clipText, "Portapapeles", store.getPersonalData())
        if (detected.isNotEmpty()) {
            store.addNudges(detected)
            WidgetUpdater.updateAll(this)
            if (store.isFloatingRunning()) {
                try {
                    startService(Intent(this, FloatingNudgeService::class.java).apply {
                        action = FloatingNudgeService.ACTION_REFRESH
                    })
                } catch (_: Exception) {
                }
            }
        }

        startActivity(
            Intent(this, QuickNudgeActivity::class.java).apply {
                putExtra(QuickNudgeActivity.EXTRA_TEXT, clipText)
                putExtra(QuickNudgeActivity.EXTRA_SOURCE, "Portapapeles")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        finish()
    }
}
