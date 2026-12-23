package com.antigravity.nownudge.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.antigravity.nownudge.NowNudgeApp
import com.antigravity.nownudge.R
import com.antigravity.nownudge.data.NudgeStore
import com.antigravity.nownudge.engine.NudgeActionExecutor
import com.antigravity.nownudge.ui.ClipboardScanActivity
import com.antigravity.nownudge.ui.MainActivity
import kotlin.math.abs

class FloatingNudgeService : Service() {

    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var isExpanded = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundSafely()

        if (rootView == null) {
            attachOverlay()
        }
        refreshContent()
        return START_STICKY
    }

    private fun startForegroundSafely() {
        val openIntent = PendingIntent.getActivity(
            this,
            300,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            301,
            Intent(this, FloatingNudgeService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, NowNudgeApp.FLOATING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sparkle_mono)
            .setContentTitle(getString(R.string.fgs_notif_title))
            .setContentText(getString(R.string.fgs_notif_text))
            .setContentIntent(openIntent)
            .addAction(R.drawable.ic_close, "Ocultar", stopIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun attachOverlay() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val view = LayoutInflater.from(this).inflate(R.layout.overlay_floating_pill, null)
        rootView = view

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 32
            y = 260
        }
        params = lp

        val pillRow = view.findViewById<View>(R.id.floating_pill_row)
        val expandedPanel = view.findViewById<View>(R.id.floating_expanded_panel)

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        pillRow.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x
                    startY = lp.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                        lp.x = startX + dx
                        lp.y = startY + dy
                        wm.updateViewLayout(view, lp)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        isExpanded = !isExpanded
                        expandedPanel.visibility = if (isExpanded) View.VISIBLE else View.GONE
                    }
                    true
                }
                else -> false
            }
        }

        view.findViewById<View>(R.id.float_btn_scan).setOnClickListener {
            startActivity(
                Intent(this, ClipboardScanActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
            )
            collapse()
        }

        view.findViewById<View>(R.id.float_btn_app).setOnClickListener {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            )
            collapse()
        }

        view.findViewById<View>(R.id.float_btn_close).setOnClickListener {
            stopSelf()
        }

        view.findViewById<View>(R.id.float_chip_name).setOnClickListener {
            val d = NudgeStore(this).getPersonalData()
            NudgeActionExecutor.copyToClipboard(this, "Nombre", d.fullName)
            collapse()
        }
        view.findViewById<View>(R.id.float_chip_phone).setOnClickListener {
            val d = NudgeStore(this).getPersonalData()
            NudgeActionExecutor.copyToClipboard(this, "Teléfono", d.phone)
            collapse()
        }
        view.findViewById<View>(R.id.float_chip_email).setOnClickListener {
            val d = NudgeStore(this).getPersonalData()
            NudgeActionExecutor.copyToClipboard(this, "Correo", d.email)
            collapse()
        }

        wm.addView(view, lp)
        NudgeStore(this).setFloatingRunning(true)
    }

    private fun refreshContent() {
        val view = rootView ?: return
        val store = NudgeStore(this)
        val active = store.getActiveNudge()
        val badge = view.findViewById<ImageView>(R.id.floating_badge)
        val title = view.findViewById<TextView>(R.id.floating_title)
        val subtitle = view.findViewById<TextView>(R.id.floating_subtitle)
        val actionBtn = view.findViewById<TextView>(R.id.floating_action_btn)

        if (active != null) {
            badge.setImageResource(active.type.iconRes)
            title.text = active.title
            subtitle.text = active.source
            actionBtn.text = active.type.primaryActionLabel
            actionBtn.visibility = View.VISIBLE
            actionBtn.setOnClickListener {
                NudgeActionExecutor.executePrimary(this, active)
                collapse()
            }
        } else {
            badge.setImageResource(R.drawable.ic_sparkle_mono)
            title.text = "Now Nudge"
            subtitle.text = "Toca para sugerencias"
            actionBtn.visibility = View.GONE
        }
    }

    private fun collapse() {
        isExpanded = false
        rootView?.findViewById<View>(R.id.floating_expanded_panel)?.visibility = View.GONE
    }

    override fun onDestroy() {
        super.onDestroy()
        rootView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        rootView = null
        NudgeStore(this).setFloatingRunning(false)
    }

    companion object {
        const val ACTION_STOP = "com.antigravity.nownudge.FLOATING_STOP"
        const val ACTION_REFRESH = "com.antigravity.nownudge.FLOATING_REFRESH"
        private const val NOTIF_ID = 4201
    }
}
