package com.antigravity.nownudge.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.antigravity.nownudge.R
import com.antigravity.nownudge.data.NudgeItem
import com.antigravity.nownudge.data.NudgeStore
import com.antigravity.nownudge.data.NudgeType
import com.antigravity.nownudge.data.PersonalData
import com.antigravity.nownudge.engine.NudgeActionExecutor
import com.antigravity.nownudge.engine.NudgeAnalyzer
import com.antigravity.nownudge.service.FloatingNudgeService
import com.antigravity.nownudge.service.NudgeNotificationListener
import com.antigravity.nownudge.widget.NowNudgeCardWidget
import com.antigravity.nownudge.widget.NowNudgePillWidget
import com.antigravity.nownudge.widget.WidgetUpdater

class MainActivity : AppCompatActivity() {

    private lateinit var store: NudgeStore

    private lateinit var tabHomeContent: View
    private lateinit var tabDataContent: View
    private lateinit var tabSettingsContent: View

    private lateinit var navHome: TextView
    private lateinit var navData: TextView
    private lateinit var navSettings: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        store = NudgeStore(this)

        tabHomeContent = findViewById(R.id.tab_home_content)
        tabDataContent = findViewById(R.id.tab_data_content)
        tabSettingsContent = findViewById(R.id.tab_settings_content)

        navHome = findViewById(R.id.nav_home)
        navData = findViewById(R.id.nav_data)
        navSettings = findViewById(R.id.nav_settings)

        navHome.setOnClickListener { switchTab(TAB_HOME) }
        navData.setOnClickListener { switchTab(TAB_DATA) }
        navSettings.setOnClickListener { switchTab(TAB_SETTINGS) }

        setupHomeActions()
        setupPersonalDataForm()
        setupSettingsActions()

        val initialTab = intent.getIntExtra(EXTRA_OPEN_TAB, TAB_HOME)
        switchTab(initialTab)
    }

    override fun onResume() {
        super.onResume()
        refreshHeroAndHistory()
        refreshPermissionStatuses()
        WidgetUpdater.updateAll(this)
    }

    private fun switchTab(tab: Int) {
        tabHomeContent.visibility = if (tab == TAB_HOME) View.VISIBLE else View.GONE
        tabDataContent.visibility = if (tab == TAB_DATA) View.VISIBLE else View.GONE
        tabSettingsContent.visibility = if (tab == TAB_SETTINGS) View.VISIBLE else View.GONE

        styleNavTab(navHome, tab == TAB_HOME)
        styleNavTab(navData, tab == TAB_DATA)
        styleNavTab(navSettings, tab == TAB_SETTINGS)
    }

    private fun styleNavTab(view: TextView, active: Boolean) {
        if (active) {
            view.setBackgroundResource(R.drawable.bg_nav_active)
            view.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
        } else {
            view.background = null
            view.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        }
    }

    private fun setupHomeActions() {
        val input = findViewById<EditText>(R.id.input_analyze_text)

        findViewById<View>(R.id.btn_pin_header).setOnClickListener {
            requestPinWidget(NowNudgeCardWidget::class.java, "Tarjeta Now Nudge")
        }

        findViewById<View>(R.id.btn_scan_clipboard).setOnClickListener {
            startActivity(Intent(this, ClipboardScanActivity::class.java))
        }

        findViewById<View>(R.id.btn_toggle_float_quick).setOnClickListener {
            toggleFloatingPill()
        }

        findViewById<View>(R.id.sample_calendar).setOnClickListener {
            input.setText("Reunión de proyecto mañana a las 3:30 pm")
        }
        findViewById<View>(R.id.sample_maps).setOnClickListener {
            input.setText("Te espero en Cra 15 # 93-40, Oficina 502")
        }
        findViewById<View>(R.id.sample_personal).setOnClickListener {
            input.setText("¿Me pasas tu correo y tu número de teléfono?")
        }
        findViewById<View>(R.id.sample_code).setOnClickListener {
            input.setText("Tu código de verificación es 482910")
        }

        findViewById<View>(R.id.btn_analyze_input).setOnClickListener {
            val text = input.text?.toString()?.trim().orEmpty()
            if (text.isBlank()) {
                Toast.makeText(this, "Escribe o pega un mensaje primero", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val detected = NudgeAnalyzer.analyze(text, "Prueba local", store.getPersonalData())
            if (detected.isEmpty()) {
                Toast.makeText(this, "No se detectaron fechas, lugares, códigos ni datos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            store.addNudges(detected)
            WidgetUpdater.updateAll(this)
            refreshFloatingIfRunning()
            refreshHeroAndHistory()
            Toast.makeText(this, "${detected.size} sugerencia(s) enviadas al widget", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btn_clear_history).setOnClickListener {
            store.clearNudges()
            WidgetUpdater.updateAll(this)
            refreshFloatingIfRunning()
            refreshHeroAndHistory()
        }
    }

    private fun setupPersonalDataForm() {
        val current = store.getPersonalData()
        val nameField = findViewById<EditText>(R.id.field_name)
        val phoneField = findViewById<EditText>(R.id.field_phone)
        val emailField = findViewById<EditText>(R.id.field_email)
        val addressField = findViewById<EditText>(R.id.field_address)
        val idField = findViewById<EditText>(R.id.field_id_doc)

        nameField.setText(current.fullName)
        phoneField.setText(current.phone)
        emailField.setText(current.email)
        addressField.setText(current.address)
        idField.setText(current.idDoc)

        findViewById<View>(R.id.btn_save_personal).setOnClickListener {
            val updated = PersonalData(
                fullName = nameField.text.toString(),
                phone = phoneField.text.toString(),
                email = emailField.text.toString(),
                address = addressField.text.toString(),
                idDoc = idField.text.toString()
            )
            store.savePersonalData(updated)
            WidgetUpdater.updateAll(this)
            Toast.makeText(this, "Datos guardados solo en tu dispositivo", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupSettingsActions() {
        findViewById<View>(R.id.btn_pin_card).setOnClickListener {
            requestPinWidget(NowNudgeCardWidget::class.java, "Tarjeta Now Nudge 4×2")
        }
        findViewById<View>(R.id.btn_pin_pill).setOnClickListener {
            requestPinWidget(NowNudgePillWidget::class.java, "Píldora Now Nudge 4×1")
        }
        findViewById<View>(R.id.btn_open_notif_settings).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "Abre Ajustes → Acceso a notificaciones", Toast.LENGTH_LONG).show()
            }
        }
        findViewById<View>(R.id.btn_toggle_overlay).setOnClickListener {
            toggleFloatingPill()
        }
    }

    private fun toggleFloatingPill() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            Toast.makeText(this, "Permite mostrar sobre otras apps para activar la píldora", Toast.LENGTH_LONG).show()
            return
        }

        if (store.isFloatingRunning()) {
            stopService(Intent(this, FloatingNudgeService::class.java))
            store.setFloatingRunning(false)
            Toast.makeText(this, "Píldora flotante desactivada", Toast.LENGTH_SHORT).show()
        } else {
            val svcIntent = Intent(this, FloatingNudgeService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(svcIntent)
            } else {
                startService(svcIntent)
            }
            store.setFloatingRunning(true)
            Toast.makeText(this, "Píldora flotante activada", Toast.LENGTH_SHORT).show()
        }
        refreshPermissionStatuses()
    }

    private fun requestPinWidget(providerClass: Class<*>, label: String) {
        val manager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, providerClass)
        if (manager.isRequestPinAppWidgetSupported) {
            val requested = manager.requestPinAppWidget(provider, null, null)
            if (requested) {
                Toast.makeText(this, "Confirma para añadir $label", Toast.LENGTH_SHORT).show()
                return
            }
        }
        Toast.makeText(
            this,
            "Mantén presionada tu pantalla de inicio → Widgets → Now Nudge",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun refreshHeroAndHistory() {
        val nudges = store.getNudges()
        val active = store.getActiveNudge()

        val heroIcon = findViewById<ImageView>(R.id.hero_nudge_icon)
        val heroTitle = findViewById<TextView>(R.id.hero_nudge_title)
        val heroSubtitle = findViewById<TextView>(R.id.hero_nudge_subtitle)
        val heroAction = findViewById<TextView>(R.id.hero_action_btn)
        val heroStatus = findViewById<TextView>(R.id.hero_status_badge)

        if (active != null) {
            heroIcon.setImageResource(active.type.iconRes)
            heroTitle.text = active.title
            heroSubtitle.text = active.subtitle
            heroAction.text = active.type.primaryActionLabel
            heroStatus.text = active.source
            heroAction.setOnClickListener { NudgeActionExecutor.executePrimary(this, active) }
        } else {
            heroIcon.setImageResource(R.drawable.ic_sparkle_ai)
            heroTitle.text = getString(R.string.nudge_empty_title)
            heroSubtitle.text = getString(R.string.nudge_empty_subtitle)
            heroAction.text = "Analizar"
            heroStatus.text = "Local"
            heroAction.setOnClickListener { startActivity(Intent(this, ClipboardScanActivity::class.java)) }
        }

        val container = findViewById<LinearLayout>(R.id.history_container)
        val emptyText = findViewById<View>(R.id.empty_history_text)
        container.removeAllViews()

        if (nudges.isEmpty()) {
            emptyText.visibility = View.VISIBLE
            return
        }

        emptyText.visibility = View.GONE
        nudges.forEach { item ->
            container.addView(inflateHistoryCard(container, item))
        }
    }

    private fun inflateHistoryCard(parent: LinearLayout, item: NudgeItem): View {
        val view = LayoutInflater.from(this).inflate(R.layout.item_nudge, parent, false)
        view.findViewById<ImageView>(R.id.item_icon).setImageResource(item.type.iconRes)
        view.findViewById<TextView>(R.id.item_title).text = item.title
        view.findViewById<TextView>(R.id.item_subtitle).text = item.subtitle
        view.findViewById<TextView>(R.id.item_meta).text =
            "${item.type.label} • ${item.source} • ${store.formatRelativeTime(item.timestamp)}"

        val primary = view.findViewById<TextView>(R.id.item_primary_btn)
        primary.text = item.type.primaryActionLabel
        primary.setOnClickListener { NudgeActionExecutor.executePrimary(this, item) }

        val secondary = view.findViewById<TextView>(R.id.item_secondary_btn)
        when (item.type) {
            NudgeType.PHONE -> {
                secondary.visibility = View.VISIBLE
                secondary.text = "WhatsApp"
                secondary.setOnClickListener { NudgeActionExecutor.openWhatsApp(this, item.value) }
            }
            NudgeType.MAPS, NudgeType.EMAIL, NudgeType.LINK -> {
                secondary.visibility = View.VISIBLE
                secondary.text = "Copiar"
                secondary.setOnClickListener { NudgeActionExecutor.copyToClipboard(this, item.title, item.value) }
            }
            else -> secondary.visibility = View.GONE
        }
        return view
    }

    private fun refreshPermissionStatuses() {
        val notifEnabled = isNotificationListenerEnabled()
        val notifText = findViewById<TextView>(R.id.status_notif_listener)
        val notifBtn = findViewById<TextView>(R.id.btn_open_notif_settings)
        if (notifEnabled) {
            notifText.text = "Activo • Detectando en el dispositivo"
            notifText.setTextColor(ContextCompat.getColor(this, R.color.status_ok))
            notifBtn.text = "Ajustes"
        } else {
            notifText.text = "Desactivado (opcional)"
            notifText.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            notifBtn.text = "Activar"
        }

        val overlayRunning = store.isFloatingRunning() && Settings.canDrawOverlays(this)
        val overlayStatus = findViewById<TextView>(R.id.status_overlay)
        val overlayBtn = findViewById<TextView>(R.id.btn_toggle_overlay)
        val quickFloatBtn = findViewById<TextView>(R.id.btn_toggle_float_quick)

        if (overlayRunning) {
            overlayStatus.text = "Encendida sobre otras apps"
            overlayStatus.setTextColor(ContextCompat.getColor(this, R.color.status_ok))
            overlayBtn.text = "Apagar"
            quickFloatBtn.text = "Ocultar"
        } else {
            overlayStatus.text = if (Settings.canDrawOverlays(this)) "Apagada" else "Requiere permiso de superposición"
            overlayStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            overlayBtn.text = "Encender"
            quickFloatBtn.text = "Píldora"
        }
    }

    private fun refreshFloatingIfRunning() {
        if (store.isFloatingRunning()) {
            try {
                startService(Intent(this, FloatingNudgeService::class.java).apply {
                    action = FloatingNudgeService.ACTION_REFRESH
                })
            } catch (_: Exception) {
            }
        }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?: return false
        val expected = ComponentName(this, NudgeNotificationListener::class.java).flattenToString()
        return enabled.contains(expected)
    }

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val TAB_HOME = 0
        const val TAB_DATA = 1
        const val TAB_SETTINGS = 2
    }
}
