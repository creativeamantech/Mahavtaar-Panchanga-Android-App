package com.mahavtaar.panchanga.domain.model

import kotlinx.serialization.Serializable

/**
 * The five daily Swara Yoga celestial windows supported for Google / Device Calendar sync.
 */
@Serializable
enum class SwaraCalendarEventType(
    val key: String,
    val titleEn: String,
    val titleHi: String,
    val emoji: String
) {
    SUNRISE(
        key = "sunrise",
        titleEn = "Sunrise Swara",
        titleHi = "सूर्योदय स्वर",
        emoji = "☀️"
    ),
    MIDDAY(
        key = "midday",
        titleEn = "Midday Swara",
        titleHi = "मध्याह्न स्वर",
        emoji = "🌤️"
    ),
    SUNSET(
        key = "sunset",
        titleEn = "Sunset Swara",
        titleHi = "सूर्यास्त स्वर",
        emoji = "🌇"
    ),
    MOONRISE(
        key = "moonrise",
        titleEn = "Moonrise Swara",
        titleHi = "चन्द्रोदय स्वर",
        emoji = "🌙"
    ),
    MOONSET(
        key = "moonset",
        titleEn = "Moonset Swara",
        titleHi = "चन्द्रास्त स्वर",
        emoji = "🌘"
    );

    companion object {
        val ALL_DEFAULT: Set<SwaraCalendarEventType> = entries.toSet()

        fun fromKey(key: String): SwaraCalendarEventType? =
            entries.firstOrNull { it.key.equals(key.trim(), ignoreCase = true) }
    }
}

/**
 * Target backend for syncing Swara Yoga events.
 */
@Serializable
enum class SwaraCalendarSyncMode {
    /** Direct Google Calendar REST API v3 sync using Google OAuth. */
    GOOGLE_CLOUD,
    /** Android CalendarContract provider (syncs to any Google or local calendar on device). */
    DEVICE_CALENDAR
}

/**
 * A selectable writable calendar from either Google Calendar Cloud or the Android device.
 */
@Serializable
data class CalendarOption(
    val id: String,
    val name: String,
    val accountName: String = "",
    val accountType: String = "",
    val colorHex: String? = null,
    val isPrimary: Boolean = false,
    val timeZone: String = "Asia/Kolkata",
    val source: SwaraCalendarSyncMode = SwaraCalendarSyncMode.GOOGLE_CLOUD
) {
    val isGoogleAccount: Boolean
        get() = source == SwaraCalendarSyncMode.GOOGLE_CLOUD ||
            accountType.equals("com.google", ignoreCase = true)
}

/**
 * Single calendar event specification generated from a [PanchangaSnapshot] Swara window.
 */
@Serializable
data class SwaraCalendarEventSpec(
    val syncKey: String,
    val eventType: SwaraCalendarEventType,
    val dateIso: String,
    val title: String,
    val description: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val timezone: String,
    val nadi: SwaraNadi,
    val locationName: String,
    val reminderMinutes: Int? = 10
)

/**
 * Result returned after a sync or cleanup pass against a chosen calendar.
 */
@Serializable
data class SwaraCalendarSyncSummary(
    val calendarId: String,
    val calendarName: String,
    val createdCount: Int = 0,
    val updatedCount: Int = 0,
    val skippedCount: Int = 0,
    val deletedCount: Int = 0,
    val totalDays: Int = 0,
    val syncedAtMs: Long = System.currentTimeMillis()
)

/**
 * A single Swara Yoga event actually read back and confirmed present in the target calendar.
 */
@Serializable
data class VerifiedCalendarEvent(
    val eventId: String,
    val syncKey: String,
    val eventType: SwaraCalendarEventType,
    val title: String,
    val startTimeMs: Long,
    val endTimeMs: Long
)

/**
 * Live read-back verification report confirming which expected Swara Yoga events exist in
 * the selected Google Calendar or Device Calendar.
 */
@Serializable
data class SwaraCalendarVerificationReport(
    val calendarId: String,
    val calendarName: String,
    val expectedCount: Int,
    val confirmedCount: Int,
    val missingCount: Int,
    val confirmedByType: Map<SwaraCalendarEventType, Int> = emptyMap(),
    val sampleConfirmedEvents: List<VerifiedCalendarEvent> = emptyList(),
    val checkedAtMs: Long = System.currentTimeMillis()
) {
    val isFullyConfirmed: Boolean
        get() = expectedCount > 0 && confirmedCount >= expectedCount && missingCount == 0

    val isPartiallyConfirmed: Boolean
        get() = confirmedCount in 1 until expectedCount
}

/**
 * Pure, deterministic builder translating daily [PanchangaSnapshot] Swara Yoga windows
 * (Sunrise, Midday, Sunset, Moonrise, Moonset) into calendar event specs with exact
 * astronomical timestamps, Nadi polarity, and idempotent sync keys.
 */
object SwaraCalendarEventBuilder {

    const val SOURCE_TAG: String = "mahavtaar_panchanga"
    const val PRIVATE_PROP_SOURCE: String = "mahavtaarSource"
    const val PRIVATE_PROP_KEY: String = "mahavtaarSwaraKey"
    const val PRIVATE_PROP_EVENT_TYPE: String = "mahavtaarSwaraEvent"
    const val DESCRIPTION_MARKER_PREFIX: String = "[MahavtaarSwaraKey:"
    const val DESCRIPTION_MARKER_SUFFIX: String = "]"
    const val DEFAULT_FALLBACK_DURATION_MS: Long = 15 * 60 * 1000L

    fun buildSyncKey(dateIso: String, eventType: SwaraCalendarEventType): String =
        "swara_${dateIso}_${eventType.key}"

    fun buildDescriptionMarker(syncKey: String): String =
        "$DESCRIPTION_MARKER_PREFIX$syncKey$DESCRIPTION_MARKER_SUFFIX"

    fun extractSyncKeyFromDescription(description: String?): String? {
        if (description.isNullOrBlank()) return null
        val start = description.indexOf(DESCRIPTION_MARKER_PREFIX)
        if (start < 0) return null
        val valueStart = start + DESCRIPTION_MARKER_PREFIX.length
        val end = description.indexOf(DESCRIPTION_MARKER_SUFFIX, valueStart)
        if (end <= valueStart) return null
        return description.substring(valueStart, end).trim().takeIf { it.isNotEmpty() }
    }

    /**
     * Google Calendar API v3 event colorId mapped by Swara Nadi polarity:
     * - Ida (Moon / Left): "9" (Blueberry)
     * - Pingala (Sun / Right): "6" (Tangerine)
     * - Sushumna (Balanced / Central): "3" (Grape)
     */
    fun googleCalendarColorId(nadi: SwaraNadi): String = when (nadi) {
        SwaraNadi.IDA -> "9"
        SwaraNadi.PINGALA -> "6"
        SwaraNadi.SUSHUMNA -> "3"
    }

    fun buildEventsForSnapshots(
        snapshots: List<PanchangaSnapshot>,
        enabledEvents: Set<SwaraCalendarEventType> = SwaraCalendarEventType.ALL_DEFAULT,
        language: AppLanguage = AppLanguage.ENGLISH,
        reminderMinutes: Int? = 10
    ): List<SwaraCalendarEventSpec> {
        if (snapshots.isEmpty() || enabledEvents.isEmpty()) return emptyList()
        val orderedTypes = SwaraCalendarEventType.entries.filter { it in enabledEvents }
        val result = mutableListOf<SwaraCalendarEventSpec>()

        snapshots.forEach { snapshot ->
            val swara = snapshot.swaraYoga
            val tithiName = snapshot.tithi.firstOrNull()?.name ?: swara.tithiName

            orderedTypes.forEach { eventType ->
                val window: SwaraWindow? = when (eventType) {
                    SwaraCalendarEventType.SUNRISE -> swara.sunriseWindow
                    SwaraCalendarEventType.MIDDAY -> swara.middayWindow
                    SwaraCalendarEventType.SUNSET -> swara.sunsetWindow
                    SwaraCalendarEventType.MOONRISE -> swara.moonriseWindow
                    SwaraCalendarEventType.MOONSET -> swara.moonsetWindow
                }

                val fallbackStartMs: Long? = when (eventType) {
                    SwaraCalendarEventType.SUNRISE -> snapshot.sunriseMs.takeIf { it > 0L }
                    SwaraCalendarEventType.MIDDAY -> if (snapshot.sunriseMs > 0L && snapshot.sunsetMs > snapshot.sunriseMs) {
                        snapshot.sunriseMs + (snapshot.sunsetMs - snapshot.sunriseMs) / 2L
                    } else null
                    SwaraCalendarEventType.SUNSET -> snapshot.sunsetMs.takeIf { it > 0L }
                    SwaraCalendarEventType.MOONRISE -> null
                    SwaraCalendarEventType.MOONSET -> null
                }

                val startMs = window?.startTimeMs?.takeIf { it > 0L } ?: fallbackStartMs ?: return@forEach
                val rawEndMs = window?.endTimeMs?.takeIf { it > startMs }
                val endMs = rawEndMs ?: (startMs + DEFAULT_FALLBACK_DURATION_MS)

                val nadi = window?.nadi ?: when (eventType) {
                    SwaraCalendarEventType.SUNRISE -> swara.sunriseSwara
                    SwaraCalendarEventType.MIDDAY -> swara.middayWindow.nadi
                    SwaraCalendarEventType.SUNSET -> swara.sunsetSwara
                    SwaraCalendarEventType.MOONRISE -> swara.moonriseSwara
                    SwaraCalendarEventType.MOONSET -> swara.moonsetSwara
                }

                val syncKey = buildSyncKey(snapshot.dateIso, eventType)
                val nadiLabel = SwaraCsvExporter.formatNadi(nadi, language)
                val eventLabel = if (language == AppLanguage.HINDI) eventType.titleHi else eventType.titleEn
                val title = "${eventType.emoji} $eventLabel · $nadiLabel"

                val windowDisplay = window?.windowFormatted?.takeIf { it.isNotBlank() }
                    ?: listOfNotNull(window?.start?.takeIf { it.isNotBlank() }, window?.end?.takeIf { it.isNotBlank() })
                        .joinToString(" – ")

                val description = buildString {
                    if (language == AppLanguage.HINDI) {
                        append("स्वर योग: ").append(eventType.titleHi).append('\n')
                        append("नाड़ी: ").append(nadiLabel).append('\n')
                        if (windowDisplay.isNotBlank()) {
                            append("अवधि: ").append(windowDisplay).append('\n')
                        }
                        append("तिथि / पक्ष: ").append(tithiName).append(" (").append(snapshot.paksha).append(")\n")
                        append("स्थान: ").append(snapshot.city).append(" (").append(snapshot.timezone).append(")\n")
                        if (!window?.ruleDescription.isNullOrBlank()) {
                            append("नियम: ").append(window?.ruleDescription).append('\n')
                        }
                        append("\nमहावतार पंचांग द्वारा सिंक किया गया\n")
                    } else {
                        append("Swara Yoga: ").append(eventType.titleEn).append('\n')
                        append("Nadi: ").append(nadiLabel).append('\n')
                        if (windowDisplay.isNotBlank()) {
                            append("Window: ").append(windowDisplay).append('\n')
                        }
                        append("Tithi / Paksha: ").append(tithiName).append(" (").append(snapshot.paksha).append(")\n")
                        append("Location: ").append(snapshot.city).append(" (").append(snapshot.timezone).append(")\n")
                        if (!window?.ruleDescription.isNullOrBlank()) {
                            append("Rule: ").append(window?.ruleDescription).append('\n')
                        }
                        append("\nSynced by Mahavtaar Panchanga\n")
                    }
                    append(buildDescriptionMarker(syncKey))
                }

                result += SwaraCalendarEventSpec(
                    syncKey = syncKey,
                    eventType = eventType,
                    dateIso = snapshot.dateIso,
                    title = title,
                    description = description,
                    startTimeMs = startMs,
                    endTimeMs = endMs,
                    timezone = snapshot.timezone.ifBlank { "Asia/Kolkata" },
                    nadi = nadi,
                    locationName = snapshot.city,
                    reminderMinutes = reminderMinutes
                )
            }
        }
        return result.sortedBy { it.startTimeMs }
    }
}
