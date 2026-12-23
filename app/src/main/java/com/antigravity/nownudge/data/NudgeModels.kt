package com.antigravity.nownudge.data

import com.antigravity.nownudge.R
import org.json.JSONObject

enum class NudgeType(val label: String, val iconRes: Int, val primaryActionLabel: String) {
    CALENDAR("Calendario", R.drawable.ic_calendar, "Agendar"),
    MAPS("Ubicación", R.drawable.ic_maps, "Maps"),
    PHONE("Teléfono", R.drawable.ic_phone, "Llamar"),
    EMAIL("Correo", R.drawable.ic_email, "Enviar"),
    LINK("Enlace", R.drawable.ic_link, "Abrir"),
    CODE("Código", R.drawable.ic_code, "Copiar"),
    PERSONAL_INFO("Tu dato", R.drawable.ic_person, "Copiar");

    companion object {
        fun fromName(value: String): NudgeType {
            return entries.firstOrNull { it.name == value } ?: LINK
        }
    }
}

data class NudgeItem(
    val id: String,
    val type: NudgeType,
    val title: String,
    val subtitle: String,
    val value: String,
    val source: String,
    val timestamp: Long = System.currentTimeMillis(),
    val eventStartMillis: Long = 0L,
    val eventEndMillis: Long = 0L
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type.name)
        put("title", title)
        put("subtitle", subtitle)
        put("value", value)
        put("source", source)
        put("timestamp", timestamp)
        put("eventStartMillis", eventStartMillis)
        put("eventEndMillis", eventEndMillis)
    }

    companion object {
        fun fromJson(obj: JSONObject): NudgeItem = NudgeItem(
            id = obj.optString("id", System.nanoTime().toString()),
            type = NudgeType.fromName(obj.optString("type", NudgeType.CODE.name)),
            title = obj.optString("title", "Sugerencia"),
            subtitle = obj.optString("subtitle", ""),
            value = obj.optString("value", ""),
            source = obj.optString("source", "Local"),
            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
            eventStartMillis = obj.optLong("eventStartMillis", 0L),
            eventEndMillis = obj.optLong("eventEndMillis", 0L)
        )
    }
}

data class PersonalData(
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val idDoc: String = ""
) {
    fun shortName(): String {
        val trimmed = fullName.trim()
        if (trimmed.isEmpty()) return "Mi nombre"
        return trimmed.substringBefore(" ").take(12)
    }

    fun hasAny(): Boolean {
        return fullName.isNotBlank() || phone.isNotBlank() || email.isNotBlank() ||
            address.isNotBlank() || idDoc.isNotBlank()
    }
}
