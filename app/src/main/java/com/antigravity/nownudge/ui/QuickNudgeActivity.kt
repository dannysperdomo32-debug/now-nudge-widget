package com.antigravity.nownudge.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.antigravity.nownudge.R
import com.antigravity.nownudge.data.NudgeItem
import com.antigravity.nownudge.data.NudgeStore
import com.antigravity.nownudge.data.NudgeType
import com.antigravity.nownudge.engine.NudgeActionExecutor
import com.antigravity.nownudge.engine.NudgeAnalyzer
import com.antigravity.nownudge.service.FloatingNudgeService
import com.antigravity.nownudge.widget.WidgetUpdater

class QuickNudgeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quick_nudge)

        findViewById<View>(R.id.sheet_scrim).setOnClickListener { finish() }
        findViewById<View>(R.id.sheet_close).setOnClickListener { finish() }

        val (text, source) = extractTextAndSource(intent)
        val sourceTextView = findViewById<TextView>(R.id.sheet_source_text)
        val sourceLabel = findViewById<TextView>(R.id.sheet_source)
        val container = findViewById<LinearLayout>(R.id.sheet_suggestions_container)

        sourceLabel.text = "Origen: $source • Procesamiento 100% local"
        sourceTextView.text = if (text.isBlank()) "No se recibió texto para analizar." else text

        val store = NudgeStore(this)
        val detected = if (text.isNotBlank()) {
            NudgeAnalyzer.analyze(text, source, store.getPersonalData())
        } else {
            emptyList()
        }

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

            detected.forEach { item ->
                container.addView(createNudgeCard(container, item))
            }
        } else if (text.isNotBlank()) {
            val emptyView = TextView(this).apply {
                this.text = "No se detectaron fechas, direcciones, teléfonos ni códigos.\nPuedes copiar o compartir este texto rápidamente:"
                setTextColor(ContextCompat.getColor(this@QuickNudgeActivity, R.color.text_secondary))
                textSize = 13f
                setPadding(16, 12, 16, 20)
            }
            container.addView(emptyView)

            val fallback = NudgeItem(
                id = "copy_raw",
                type = NudgeType.CODE,
                title = "Copiar texto",
                subtitle = text.take(60),
                value = text,
                source = source
            )
            container.addView(createNudgeCard(container, fallback))
        }

        populatePersonalChips(store)
    }

    private fun extractTextAndSource(intent: Intent?): Pair<String, String> {
        if (intent == null) return "" to "Local"
        return when (intent.action) {
            Intent.ACTION_PROCESS_TEXT -> {
                val txt = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty()
                txt.trim() to "Texto seleccionado"
            }
            Intent.ACTION_SEND -> {
                val txt = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                txt.trim() to "Compartido"
            }
            else -> {
                val txt = intent.getStringExtra(EXTRA_TEXT).orEmpty()
                val src = intent.getStringExtra(EXTRA_SOURCE) ?: "Portapapeles"
                txt.trim() to src
            }
        }
    }

    private fun createNudgeCard(parent: ViewGroup, item: NudgeItem): View {
        val view = LayoutInflater.from(this).inflate(R.layout.item_nudge, parent, false)
        view.findViewById<ImageView>(R.id.item_icon).setImageResource(item.type.iconRes)
        view.findViewById<TextView>(R.id.item_title).text = item.title
        view.findViewById<TextView>(R.id.item_subtitle).text = item.subtitle
        view.findViewById<TextView>(R.id.item_meta).text = item.type.label

        val primaryBtn = view.findViewById<TextView>(R.id.item_primary_btn)
        primaryBtn.text = item.type.primaryActionLabel
        primaryBtn.setOnClickListener {
            NudgeActionExecutor.executePrimary(this, item)
            finish()
        }

        val secondaryBtn = view.findViewById<TextView>(R.id.item_secondary_btn)
        when (item.type) {
            NudgeType.PHONE -> {
                secondaryBtn.visibility = View.VISIBLE
                secondaryBtn.text = "WhatsApp"
                secondaryBtn.setOnClickListener {
                    NudgeActionExecutor.openWhatsApp(this, item.value)
                    finish()
                }
            }
            NudgeType.MAPS, NudgeType.EMAIL, NudgeType.LINK -> {
                secondaryBtn.visibility = View.VISIBLE
                secondaryBtn.text = "Copiar"
                secondaryBtn.setOnClickListener {
                    NudgeActionExecutor.copyToClipboard(this, item.title, item.value)
                }
            }
            else -> secondaryBtn.visibility = View.GONE
        }

        return view
    }

    private fun populatePersonalChips(store: NudgeStore) {
        val personal = store.getPersonalData()
        val chipsRow = findViewById<LinearLayout>(R.id.sheet_personal_chips)
        val entries = listOf(
            "Mi nombre" to personal.fullName,
            "Mi teléfono" to personal.phone,
            "Mi correo" to personal.email,
            "Mi dirección" to personal.address,
            "Mi documento" to personal.idDoc
        ).filter { it.second.isNotBlank() }

        if (entries.isEmpty()) {
            findViewById<View>(R.id.sheet_personal_scroll).visibility = View.GONE
            return
        }

        val dp = resources.displayMetrics.density
        entries.forEach { (label, value) ->
            val chip = TextView(this).apply {
                text = label
                textSize = 12f
                setTextColor(ContextCompat.getColor(this@QuickNudgeActivity, R.color.widget_chip_text))
                setBackgroundResource(R.drawable.bg_widget_chip)
                setPadding((14 * dp).toInt(), (8 * dp).toInt(), (14 * dp).toInt(), (8 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = (8 * dp).toInt()
                }
                setOnClickListener {
                    NudgeActionExecutor.copyToClipboard(this@QuickNudgeActivity, label, value)
                }
            }
            chipsRow.addView(chip)
        }
    }

    companion object {
        const val EXTRA_TEXT = "extra_text"
        const val EXTRA_SOURCE = "extra_source"
    }
}
