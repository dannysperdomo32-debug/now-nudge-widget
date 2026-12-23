package com.antigravity.nownudge.data

import android.content.Context
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NudgeStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savePersonalData(data: PersonalData) {
        prefs.edit()
            .putString(KEY_NAME, data.fullName.trim())
            .putString(KEY_PHONE, data.phone.trim())
            .putString(KEY_EMAIL, data.email.trim())
            .putString(KEY_ADDRESS, data.address.trim())
            .putString(KEY_ID_DOC, data.idDoc.trim())
            .apply()
    }

    fun getPersonalData(): PersonalData = PersonalData(
        fullName = prefs.getString(KEY_NAME, "") ?: "",
        phone = prefs.getString(KEY_PHONE, "") ?: "",
        email = prefs.getString(KEY_EMAIL, "") ?: "",
        address = prefs.getString(KEY_ADDRESS, "") ?: "",
        idDoc = prefs.getString(KEY_ID_DOC, "") ?: ""
    )

    fun getNudges(): List<NudgeItem> {
        val raw = prefs.getString(KEY_NUDGES, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    add(NudgeItem.fromJson(arr.getJSONObject(i)))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addNudges(newItems: List<NudgeItem>) {
        if (newItems.isEmpty()) return
        val existing = getNudges().toMutableList()
        val deduped = mutableListOf<NudgeItem>()
        deduped.addAll(newItems)
        for (item in existing) {
            val duplicate = deduped.any {
                it.type == item.type && it.value.equals(item.value, ignoreCase = true)
            }
            if (!duplicate) {
                deduped.add(item)
            }
        }
        saveNudges(deduped.take(MAX_HISTORY))
        setActiveIndex(0)
    }

    fun removeNudgeAt(index: Int) {
        val list = getNudges().toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            saveNudges(list)
            val newIndex = getActiveIndex().coerceAtMost((list.size - 1).coerceAtLeast(0))
            setActiveIndex(newIndex)
        }
    }

    fun clearNudges() {
        saveNudges(emptyList())
        setActiveIndex(0)
    }

    fun getActiveIndex(): Int {
        val list = getNudges()
        if (list.isEmpty()) return 0
        return prefs.getInt(KEY_ACTIVE_INDEX, 0).coerceIn(0, list.lastIndex)
    }

    fun setActiveIndex(index: Int) {
        val list = getNudges()
        val safe = if (list.isEmpty()) 0 else ((index % list.size) + list.size) % list.size
        prefs.edit().putInt(KEY_ACTIVE_INDEX, safe).apply()
    }

    fun getActiveNudge(): NudgeItem? {
        val list = getNudges()
        if (list.isEmpty()) return null
        return list[getActiveIndex()]
    }

    fun isFloatingRunning(): Boolean = prefs.getBoolean(KEY_FLOATING_RUNNING, false)

    fun setFloatingRunning(running: Boolean) {
        prefs.edit().putBoolean(KEY_FLOATING_RUNNING, running).apply()
    }

    fun formatRelativeTime(timestamp: Long): String {
        val diffMin = ((System.currentTimeMillis() - timestamp) / 60_000L).coerceAtLeast(0)
        return when {
            diffMin < 1 -> "Ahora"
            diffMin < 60 -> "Hace $diffMin min"
            diffMin < 24 * 60 -> "Hace ${diffMin / 60} h"
            else -> SimpleDateFormat("dd MMM, HH:mm", Locale("es", "CO")).format(Date(timestamp))
        }
    }

    private fun saveNudges(items: List<NudgeItem>) {
        val arr = JSONArray()
        items.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_NUDGES, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "now_nudge_prefs"
        private const val KEY_NAME = "personal_name"
        private const val KEY_PHONE = "personal_phone"
        private const val KEY_EMAIL = "personal_email"
        private const val KEY_ADDRESS = "personal_address"
        private const val KEY_ID_DOC = "personal_id_doc"
        private const val KEY_NUDGES = "nudges_json"
        private const val KEY_ACTIVE_INDEX = "active_index"
        private const val KEY_FLOATING_RUNNING = "floating_running"
        private const val MAX_HISTORY = 20
    }
}
