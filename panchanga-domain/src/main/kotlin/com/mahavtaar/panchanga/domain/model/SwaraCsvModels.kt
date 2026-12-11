package com.mahavtaar.panchanga.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class SwaraCsvRangePreset(val dayCount: Int) {
    TODAY(1),
    WEEK_7(7),
    PAKSHA_15(15),
    MONTH_30(30),
    CUSTOM(0)
}

@Serializable
data class SwaraCsvRow(
    val dateIso: String,
    val weekday: String,
    val paksha: String,
    val tithiName: String,
    val locationName: String,
    val timezone: String,
    val sunriseTime: String,
    val sunriseWindow: String,
    val sunriseNadi: SwaraNadi,
    val middayTime: String,
    val middayWindow: String,
    val middayNadi: SwaraNadi,
    val sunsetTime: String,
    val sunsetWindow: String,
    val sunsetNadi: SwaraNadi,
    val moonriseTime: String?,
    val moonriseWindow: String?,
    val moonriseNadi: SwaraNadi?,
    val moonsetTime: String?,
    val moonsetWindow: String?,
    val moonsetNadi: SwaraNadi?
)

/**
 * Pure RFC-4180 CSV builder for multi-day Swara Yoga schedules covering
 * Sunrise, Midday, Sunset, Moonrise, and Moonset times, windows, and Nadis.
 */
object SwaraCsvExporter {

    const val MAX_RANGE_DAYS: Int = 90

    val CSV_HEADERS: List<String> = listOf(
        "Date",
        "Weekday",
        "Paksha",
        "Tithi",
        "Location",
        "Timezone",
        "Sunrise Time",
        "Sunrise Window",
        "Sunrise Nadi",
        "Midday Time",
        "Midday Window",
        "Midday Nadi",
        "Sunset Time",
        "Sunset Window",
        "Sunset Nadi",
        "Moonrise Time",
        "Moonrise Window",
        "Moonrise Nadi",
        "Moonset Time",
        "Moonset Window",
        "Moonset Nadi"
    )

    fun rowFromSnapshot(snapshot: PanchangaSnapshot): SwaraCsvRow {
        val swara = snapshot.swaraYoga
        val cleanMoonrise = sanitizeTime(snapshot.moonrise ?: swara.moonriseWindow?.start)
        val cleanMoonset = sanitizeTime(snapshot.moonset ?: swara.moonsetWindow?.end)

        val sunriseWin = swara.sunriseWindow.windowFormatted.ifBlank {
            joinWindow(swara.sunriseWindow.start, swara.sunriseWindow.end)
        }
        val middayWin = swara.middayWindow.windowFormatted.ifBlank {
            joinWindow(swara.middayWindow.start, swara.middayWindow.end)
        }
        val middayStart = sanitizeTime(swara.middayWindow.start) ?: middayWin
        val sunsetWin = swara.sunsetWindow.windowFormatted.ifBlank {
            joinWindow(swara.sunsetWindow.start, swara.sunsetWindow.end)
        }
        val moonriseWin = if (cleanMoonrise != null) {
            swara.moonriseWindow?.windowFormatted?.takeIf { it.isNotBlank() }
                ?: swara.moonriseWindow?.let { joinWindow(it.start, it.end) }
                ?: cleanMoonrise
        } else {
            null
        }
        val moonsetWin = if (cleanMoonset != null) {
            swara.moonsetWindow?.windowFormatted?.takeIf { it.isNotBlank() }
                ?: swara.moonsetWindow?.let { joinWindow(it.start, it.end) }
                ?: cleanMoonset
        } else {
            null
        }

        return SwaraCsvRow(
            dateIso = snapshot.dateIso,
            weekday = snapshot.vaara,
            paksha = snapshot.paksha,
            tithiName = snapshot.tithi.firstOrNull()?.name ?: swara.tithiName,
            locationName = snapshot.city,
            timezone = snapshot.timezone,
            sunriseTime = snapshot.sunrise,
            sunriseWindow = sunriseWin,
            sunriseNadi = swara.sunriseSwara,
            middayTime = middayStart,
            middayWindow = middayWin,
            middayNadi = swara.middayWindow.nadi,
            sunsetTime = snapshot.sunset,
            sunsetWindow = sunsetWin,
            sunsetNadi = swara.sunsetSwara,
            moonriseTime = cleanMoonrise,
            moonriseWindow = moonriseWin,
            moonriseNadi = if (cleanMoonrise != null) swara.moonriseSwara else null,
            moonsetTime = cleanMoonset,
            moonsetWindow = moonsetWin,
            moonsetNadi = if (cleanMoonset != null) swara.moonsetSwara else null
        )
    }

    fun toCsv(
        rows: List<SwaraCsvRow>,
        language: AppLanguage = AppLanguage.ENGLISH,
        includeUtf8Bom: Boolean = true
    ): String {
        val sb = StringBuilder()
        if (includeUtf8Bom) {
            sb.append('\uFEFF')
        }
        sb.append(CSV_HEADERS.joinToString(",") { escapeCell(it) })
        sb.append("\r\n")

        rows.forEach { row ->
            val cells = listOf(
                row.dateIso,
                row.weekday,
                row.paksha,
                row.tithiName,
                row.locationName,
                row.timezone,
                row.sunriseTime,
                row.sunriseWindow,
                formatNadi(row.sunriseNadi, language),
                row.middayTime,
                row.middayWindow,
                formatNadi(row.middayNadi, language),
                row.sunsetTime,
                row.sunsetWindow,
                formatNadi(row.sunsetNadi, language),
                row.moonriseTime.orEmpty(),
                row.moonriseWindow.orEmpty(),
                row.moonriseNadi?.let { formatNadi(it, language) }.orEmpty(),
                row.moonsetTime.orEmpty(),
                row.moonsetWindow.orEmpty(),
                row.moonsetNadi?.let { formatNadi(it, language) }.orEmpty()
            )
            sb.append(cells.joinToString(",") { escapeCell(it) })
            sb.append("\r\n")
        }
        return sb.toString()
    }

    fun suggestedFileName(
        locationName: String,
        startDateIso: String,
        endDateIso: String
    ): String {
        val safeCity = locationName
            .substringBefore(",")
            .trim()
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "location" }
        return if (startDateIso == endDateIso) {
            "swara_yoga_${safeCity}_$startDateIso.csv"
        } else {
            "swara_yoga_${safeCity}_${startDateIso}_to_$endDateIso.csv"
        }
    }

    fun formatNadi(nadi: SwaraNadi, language: AppLanguage): String = when (language) {
        AppLanguage.HINDI -> when (nadi) {
            SwaraNadi.IDA -> "इड़ा (बायाँ)"
            SwaraNadi.PINGALA -> "पिंगला (दायाँ)"
            SwaraNadi.SUSHUMNA -> "सुषुम्णा (मध्य)"
        }
        AppLanguage.ENGLISH -> when (nadi) {
            SwaraNadi.IDA -> "Ida (Left)"
            SwaraNadi.PINGALA -> "Pingala (Right)"
            SwaraNadi.SUSHUMNA -> "Sushumna (Both)"
        }
    }

    internal fun escapeCell(value: String): String {
        val needsQuoting = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuoting) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun sanitizeTime(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "—" || trimmed == "-" || trimmed.equals("N/A", ignoreCase = true) || trimmed.equals("No Moonrise", ignoreCase = true) || trimmed.equals("No Moonset", ignoreCase = true)) {
            return null
        }
        return trimmed
    }

    private fun joinWindow(start: String, end: String): String {
        val s = sanitizeTime(start)
        val e = sanitizeTime(end)
        return when {
            s != null && e != null -> "$s – $e"
            s != null -> s
            e != null -> e
            else -> ""
        }
    }
}
