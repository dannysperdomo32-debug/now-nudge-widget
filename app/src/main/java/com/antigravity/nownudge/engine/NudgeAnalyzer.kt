package com.antigravity.nownudge.engine

import com.antigravity.nownudge.data.NudgeItem
import com.antigravity.nownudge.data.NudgeType
import com.antigravity.nownudge.data.PersonalData
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.regex.Pattern

object NudgeAnalyzer {

    private val EMAIL_REGEX = Pattern.compile("[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}")
    private val URL_REGEX = Pattern.compile("https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+", Pattern.CASE_INSENSITIVE)
    private val PHONE_REGEX = Pattern.compile("(\\+?\\d{1,3}[\\s\\-.]?)?(\\(?\\d{3}\\)?[\\s\\-.]?\\d{3}[\\s\\-.]?\\d{4}|3\\d{2}[\\s\\-.]?\\d{3}[\\s\\-.]?\\d{4})")
    private val OTP_CONTEXT_REGEX = Pattern.compile(
        "(?:c[oó]digo|code|otp|pin|clave|verificaci[oó]n|token|gu[ií]a|referencia|pedido|reserva|ticket)[:\\s#\\-]*([A-Z0-9]{4,10})",
        Pattern.CASE_INSENSITIVE
    )
    private val ADDRESS_REGEX = Pattern.compile(
        "(?:(?:calle|cll|cl\\.?|carrera|cra\\.?|cr\\.?|avenida|av\\.?|transversal|tv\\.?|diagonal|dg\\.?|autopista|kr\\.?)\\s+\\d+[a-zA-Z]?\\s*(?:#|no\\.?|n°|nro\\.?)?\\s*\\d+[a-zA-Z]?[\\s\\-]*\\d*(?:[\\s,]*(?:apto|apt|apartamento|oficina|of|piso|local|int|casa|torre|bloque)\\s*[\\w\\-]+)?)",
        Pattern.CASE_INSENSITIVE
    )
    private val TIME_REGEX = Pattern.compile(
        "\\b(?:a\\s+las?\\s+)?(\\d{1,2})(?::(\\d{2}))?\\s*(a\\.?\\s*m\\.?|p\\.?\\s*m\\.?|hrs|h)?\\b",
        Pattern.CASE_INSENSITIVE
    )
    private val NUMERIC_DATE_REGEX = Pattern.compile("\\b(\\d{1,2})[/\\-](\\d{1,2})(?:[/\\-](\\d{2,4}))?\\b")
    private val TEXT_DATE_REGEX = Pattern.compile(
        "\\b(\\d{1,2})\\s+de\\s+(enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|octubre|noviembre|diciembre)(?:\\s+de\\s+(\\d{4}))?\\b",
        Pattern.CASE_INSENSITIVE
    )

    private val MONTHS = mapOf(
        "enero" to Calendar.JANUARY,
        "febrero" to Calendar.FEBRUARY,
        "marzo" to Calendar.MARCH,
        "abril" to Calendar.APRIL,
        "mayo" to Calendar.MAY,
        "junio" to Calendar.JUNE,
        "julio" to Calendar.JULY,
        "agosto" to Calendar.AUGUST,
        "septiembre" to Calendar.SEPTEMBER,
        "setiembre" to Calendar.SEPTEMBER,
        "octubre" to Calendar.OCTOBER,
        "noviembre" to Calendar.NOVEMBER,
        "diciembre" to Calendar.DECEMBER
    )

    private val WEEKDAYS = mapOf(
        "lunes" to Calendar.MONDAY,
        "martes" to Calendar.TUESDAY,
        "miercoles" to Calendar.WEDNESDAY,
        "jueves" to Calendar.THURSDAY,
        "viernes" to Calendar.FRIDAY,
        "sabado" to Calendar.SATURDAY,
        "domingo" to Calendar.SUNDAY
    )

    fun analyze(rawText: String, source: String, personalData: PersonalData): List<NudgeItem> {
        val text = rawText.trim()
        if (text.length < 3) return emptyList()

        val results = mutableListOf<NudgeItem>()
        val normalized = normalize(text)

        // 1. Personal Data Intelligence (matches Samsung Now Nudge proactive reply suggestions)
        detectPersonalInfoRequests(normalized, personalData, source, results)

        // 2. OTP / Verification / Tracking Codes
        val otpMatcher = OTP_CONTEXT_REGEX.matcher(text)
        if (otpMatcher.find()) {
            val code = otpMatcher.group(1)?.trim().orEmpty()
            if (code.length in 4..10 && code.any { it.isDigit() }) {
                results.add(
                    NudgeItem(
                        id = newId("code", code),
                        type = NudgeType.CODE,
                        title = "Código: $code",
                        subtitle = "Toca para copiar al instante",
                        value = code,
                        source = source
                    )
                )
            }
        }

        // 3. Calendar dates / times in Spanish
        detectCalendarEvent(text, normalized, source)?.let { results.add(it) }

        // 4. Addresses / Locations
        val addrMatcher = ADDRESS_REGEX.matcher(text)
        if (addrMatcher.find()) {
            val address = addrMatcher.group().trim().replace(Regex("\\s+"), " ")
            results.add(
                NudgeItem(
                    id = newId("maps", address),
                    type = NudgeType.MAPS,
                    title = address,
                    subtitle = "Abrir dirección en Maps",
                    value = address,
                    source = source
                )
            )
        } else if (containsPlaceHint(normalized)) {
            val snippet = text.take(64).trim()
            results.add(
                NudgeItem(
                    id = newId("maps_hint", snippet),
                    type = NudgeType.MAPS,
                    title = "Buscar lugar en Maps",
                    subtitle = snippet,
                    value = snippet,
                    source = source
                )
            )
        }

        // 5. Email addresses
        val emailMatcher = EMAIL_REGEX.matcher(text)
        if (emailMatcher.find()) {
            val email = emailMatcher.group().trim()
            results.add(
                NudgeItem(
                    id = newId("email", email),
                    type = NudgeType.EMAIL,
                    title = email,
                    subtitle = "Enviar correo o copiar dirección",
                    value = email,
                    source = source
                )
            )
        }

        // 6. URLs / Links
        val urlMatcher = URL_REGEX.matcher(text)
        if (urlMatcher.find()) {
            val url = urlMatcher.group().trim().trimEnd('.', ',', ';', ')')
            results.add(
                NudgeItem(
                    id = newId("url", url),
                    type = NudgeType.LINK,
                    title = url.removePrefix("https://").removePrefix("http://").take(44),
                    subtitle = "Abrir enlace en el navegador",
                    value = url,
                    source = source
                )
            )
        }

        // 7. Phone numbers (skip if it's purely the detected code)
        val phoneMatcher = PHONE_REGEX.matcher(text)
        if (phoneMatcher.find()) {
            val phoneRaw = phoneMatcher.group().trim()
            val digits = phoneRaw.filter { it.isDigit() }
            val isDuplicateCode = results.any { it.type == NudgeType.CODE && it.value == digits }
            if (digits.length in 7..15 && !isDuplicateCode) {
                results.add(
                    NudgeItem(
                        id = newId("phone", digits),
                        type = NudgeType.PHONE,
                        title = phoneRaw,
                        subtitle = "Llamar o escribir por WhatsApp",
                        value = phoneRaw,
                        source = source
                    )
                )
            }
        }

        // Fallback: if nothing structured matched and it's short numeric code
        if (results.isEmpty() && text.matches(Regex("^\\d{4,8}$"))) {
            results.add(
                NudgeItem(
                    id = newId("raw_code", text),
                    type = NudgeType.CODE,
                    title = "Código: $text",
                    subtitle = "Copiar número rápido",
                    value = text,
                    source = source
                )
            )
        }

        return results.distinctBy { "${it.type}:${it.value.lowercase(Locale.ROOT)}" }
    }

    private fun detectPersonalInfoRequests(
        normalized: String,
        data: PersonalData,
        source: String,
        out: MutableList<NudgeItem>
    ) {
        val asksSomething = normalized.contains("?") ||
            normalized.contains("tu ") ||
            normalized.contains("me pasas") ||
            normalized.contains("pasame") ||
            normalized.contains("enviame") ||
            normalized.contains("mandame") ||
            normalized.contains("cual es") ||
            normalized.contains("comparteme") ||
            normalized.contains("dame")

        if (!asksSomething) return

        if ((normalized.contains("correo") || normalized.contains("email") || normalized.contains("e-mail") || normalized.contains("mail"))
            && data.email.isNotBlank()
        ) {
            out.add(
                NudgeItem(
                    id = newId("p_email", data.email),
                    type = NudgeType.PERSONAL_INFO,
                    title = "Compartir tu correo",
                    subtitle = data.email,
                    value = data.email,
                    source = source
                )
            )
        }

        if ((normalized.contains("numero") || normalized.contains("telefono") || normalized.contains("celular") ||
                normalized.contains("whatsapp") || normalized.contains("cel"))
            && data.phone.isNotBlank()
        ) {
            out.add(
                NudgeItem(
                    id = newId("p_phone", data.phone),
                    type = NudgeType.PERSONAL_INFO,
                    title = "Compartir tu teléfono",
                    subtitle = data.phone,
                    value = data.phone,
                    source = source
                )
            )
        }

        if ((normalized.contains("direccion") || normalized.contains("donde vives") || normalized.contains("ubicacion"))
            && data.address.isNotBlank()
        ) {
            out.add(
                NudgeItem(
                    id = newId("p_addr", data.address),
                    type = NudgeType.PERSONAL_INFO,
                    title = "Compartir tu dirección",
                    subtitle = data.address,
                    value = data.address,
                    source = source
                )
            )
        }

        if ((normalized.contains("cedula") || normalized.contains("documento") || normalized.contains("identificacion") || normalized.contains("dni"))
            && data.idDoc.isNotBlank()
        ) {
            out.add(
                NudgeItem(
                    id = newId("p_id", data.idDoc),
                    type = NudgeType.PERSONAL_INFO,
                    title = "Compartir tu documento",
                    subtitle = data.idDoc,
                    value = data.idDoc,
                    source = source
                )
            )
        }

        if ((normalized.contains("nombre completo") || normalized.contains("tu nombre")) && data.fullName.isNotBlank()) {
            out.add(
                NudgeItem(
                    id = newId("p_name", data.fullName),
                    type = NudgeType.PERSONAL_INFO,
                    title = "Compartir tu nombre",
                    subtitle = data.fullName,
                    value = data.fullName,
                    source = source
                )
            )
        }
    }

    private fun detectCalendarEvent(text: String, normalized: String, source: String): NudgeItem? {
        val cal = Calendar.getInstance()
        var foundDate = false
        var foundTime = false

        when {
            normalized.contains("pasado manana") -> {
                cal.add(Calendar.DAY_OF_YEAR, 2)
                foundDate = true
            }
            normalized.contains("manana") -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                foundDate = true
            }
            normalized.contains("hoy") -> {
                foundDate = true
            }
        }

        if (!foundDate) {
            val textDateMatcher = TEXT_DATE_REGEX.matcher(normalized)
            if (textDateMatcher.find()) {
                val day = textDateMatcher.group(1)?.toIntOrNull()
                val monthKey = textDateMatcher.group(2)
                val year = textDateMatcher.group(3)?.toIntOrNull()
                val month = MONTHS[monthKey]
                if (day != null && day in 1..31 && month != null) {
                    cal.set(Calendar.MONTH, month)
                    cal.set(Calendar.DAY_OF_MONTH, day)
                    if (year != null) {
                        cal.set(Calendar.YEAR, year)
                    } else if (cal.timeInMillis < System.currentTimeMillis() - 86_400_000L) {
                        cal.add(Calendar.YEAR, 1)
                    }
                    foundDate = true
                }
            }
        }

        if (!foundDate) {
            val numDateMatcher = NUMERIC_DATE_REGEX.matcher(text)
            if (numDateMatcher.find()) {
                val day = numDateMatcher.group(1)?.toIntOrNull()
                val month = numDateMatcher.group(2)?.toIntOrNull()
                val rawYear = numDateMatcher.group(3)?.toIntOrNull()
                if (day != null && day in 1..31 && month != null && month in 1..12) {
                    cal.set(Calendar.MONTH, month - 1)
                    cal.set(Calendar.DAY_OF_MONTH, day)
                    if (rawYear != null) {
                        cal.set(Calendar.YEAR, if (rawYear < 100) 2000 + rawYear else rawYear)
                    }
                    foundDate = true
                }
            }
        }

        if (!foundDate) {
            for ((name, dayConst) in WEEKDAYS) {
                if (Regex("\\b$name\\b").containsMatchIn(normalized)) {
                    val today = cal.get(Calendar.DAY_OF_WEEK)
                    var diff = (dayConst - today + 7) % 7
                    if (diff == 0) diff = 7
                    cal.add(Calendar.DAY_OF_YEAR, diff)
                    foundDate = true
                    break
                }
            }
        }

        val timeMatcher = TIME_REGEX.matcher(text)
        while (timeMatcher.find()) {
            val match = timeMatcher.group().orEmpty().lowercase(Locale.ROOT)
            val rawHour = timeMatcher.group(1)?.toIntOrNull() ?: continue
            val rawMin = timeMatcher.group(2)?.toIntOrNull() ?: 0
            val suffix = timeMatcher.group(3)?.replace(".", "")?.replace(" ", "")?.lowercase(Locale.ROOT).orEmpty()

            val hasTimeCue = suffix.isNotEmpty() || match.contains(":") || match.contains("a la")
            if (!hasTimeCue || rawHour !in 0..23 || rawMin !in 0..59) continue

            var hour = rawHour
            if (suffix == "pm" && hour in 1..11) hour += 12
            if (suffix == "am" && hour == 12) hour = 0
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, rawMin)
            cal.set(Calendar.SECOND, 0)
            foundTime = true
            break
        }

        if (!foundDate && !foundTime) return null

        val hasEventIntent = foundDate || foundTime && (
            normalized.contains("reunion") || normalized.contains("cita") ||
                normalized.contains("cena") || normalized.contains("almuerzo") ||
                normalized.contains("cafe") || normalized.contains("vemos") ||
                normalized.contains("llamada") || normalized.contains("clase") ||
                normalized.contains("vuelo") || normalized.contains("examen")
            )
        if (!hasEventIntent) return null

        if (!foundTime) {
            cal.set(Calendar.HOUR_OF_DAY, 10)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
        }

        val startMillis = cal.timeInMillis
        val endMillis = startMillis + 60 * 60 * 1000L
        val fmt = SimpleDateFormat(if (foundTime) "EEE d MMM • h:mm a" else "EEE d MMM", Locale("es", "CO"))
        val title = inferEventTitle(text, normalized)

        return NudgeItem(
            id = newId("cal", "$title-$startMillis"),
            type = NudgeType.CALENDAR,
            title = title,
            subtitle = "Agendar: ${fmt.format(cal.time)}",
            value = text.take(120),
            source = source,
            eventStartMillis = startMillis,
            eventEndMillis = endMillis
        )
    }

    private fun inferEventTitle(text: String, normalized: String): String {
        return when {
            normalized.contains("reunion") -> "Reunión"
            normalized.contains("cita medica") || normalized.contains("doctor") -> "Cita médica"
            normalized.contains("cita") -> "Cita"
            normalized.contains("cena") -> "Cena"
            normalized.contains("almuerzo") -> "Almuerzo"
            normalized.contains("desayuno") -> "Desayuno"
            normalized.contains("cafe") -> "Café"
            normalized.contains("vuelo") || normalized.contains("aeropuerto") -> "Vuelo"
            normalized.contains("llamada") -> "Llamada"
            normalized.contains("clase") -> "Clase"
            normalized.contains("cumple") -> "Cumpleaños"
            normalized.contains("examen") -> "Examen"
            normalized.contains("entrega") -> "Entrega"
            else -> text.take(32).trim().replaceFirstChar { it.uppercase() }
        }
    }

    private fun containsPlaceHint(normalized: String): Boolean {
        val hints = listOf("centro comercial", "aeropuerto", "parque ", "restaurante ", "hotel ", "hospital ", "clinica ", "estacion ")
        return hints.any { normalized.contains(it) }
    }

    private fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase(Locale.ROOT)
    }

    private fun newId(prefix: String, value: String): String {
        return "${prefix}_${value.hashCode()}"
    }
}
