package com.mahavtaar.panchanga.data.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.mahavtaar.panchanga.domain.model.CalendarOption
import com.mahavtaar.panchanga.domain.model.SwaraCalendarEventBuilder
import com.mahavtaar.panchanga.domain.model.SwaraCalendarEventSpec
import com.mahavtaar.panchanga.domain.model.SwaraCalendarEventType
import com.mahavtaar.panchanga.domain.model.SwaraCalendarSyncMode
import com.mahavtaar.panchanga.domain.model.SwaraCalendarSyncSummary
import com.mahavtaar.panchanga.domain.model.SwaraCalendarVerificationReport
import com.mahavtaar.panchanga.domain.model.VerifiedCalendarEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Android native [CalendarContract] client for syncing Swara Yoga events directly into any
 * writable calendar configured on the user's device (including all synced Google Calendars
 * under `com.google` accounts).
 *
 * Security & Integrity guarantees:
 * - All queries use parameterized `?` selection args (no string interpolation in SQL filters).
 * - Only events tagged with `[MahavtaarSwaraKey:...]` are updated or deleted; personal events
 *   in the user's chosen calendar are never modified.
 */
@Singleton
class DeviceCalendarProviderClient @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    fun hasCalendarPermissions(): Boolean {
        val read = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        val write = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        return read && write
    }

    suspend fun listWritableCalendars(): List<CalendarOption> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermissions()) return@withContext emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_TIME_ZONE
        )
        val selection = "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${CalendarContract.Calendars.DELETED} = ?"
        val selectionArgs = arrayOf(
            CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString(),
            "0"
        )
        val calendars = mutableListOf<CalendarOption>()
        context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            null
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
            val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
            val acctNameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
            val acctTypeIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_TYPE)
            val colorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_COLOR)
            val primaryIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.IS_PRIMARY)
            val tzIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_TIME_ZONE)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                val name = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: "Calendar #$id"
                val acctName = cursor.getString(acctNameIdx).orEmpty()
                val acctType = cursor.getString(acctTypeIdx).orEmpty()
                val colorInt = cursor.getInt(colorIdx)
                val colorHex = String.format("#%06X", 0xFFFFFF and colorInt)
                val isPrimary = cursor.getInt(primaryIdx) == 1
                val tz = cursor.getString(tzIdx)?.takeIf { it.isNotBlank() } ?: "Asia/Kolkata"

                calendars += CalendarOption(
                    id = id.toString(),
                    name = name,
                    accountName = acctName,
                    accountType = acctType,
                    colorHex = colorHex,
                    isPrimary = isPrimary,
                    timeZone = tz,
                    source = SwaraCalendarSyncMode.DEVICE_CALENDAR
                )
            }
        }
        calendars.sortedWith(
            compareByDescending<CalendarOption> { it.isGoogleAccount }
                .thenByDescending { it.isPrimary }
                .thenBy { it.name.lowercase() }
        )
    }

    suspend fun syncEvents(
        calendarId: String,
        calendarName: String,
        events: List<SwaraCalendarEventSpec>,
        totalDays: Int
    ): SwaraCalendarSyncSummary = withContext(Dispatchers.IO) {
        if (!hasCalendarPermissions()) {
            throw SecurityException("Calendar read/write permissions are required")
        }
        val calIdLong = calendarId.toLongOrNull()
            ?: throw IllegalArgumentException("Invalid device calendar ID")
        if (events.isEmpty()) {
            return@withContext SwaraCalendarSyncSummary(
                calendarId = calendarId,
                calendarName = calendarName,
                totalDays = totalDays
            )
        }
        val oneDayMs = 24L * 60L * 60L * 1000L
        val minMs = events.minOf { it.startTimeMs } - oneDayMs
        val maxMs = events.maxOf { it.endTimeMs } + oneDayMs
        val existingByKey = queryManagedEvents(calIdLong, minMs, maxMs)

        var created = 0
        var updated = 0

        for (spec in events) {
            val values = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calIdLong)
                put(CalendarContract.Events.TITLE, spec.title)
                put(CalendarContract.Events.DESCRIPTION, spec.description)
                put(CalendarContract.Events.EVENT_LOCATION, spec.locationName)
                put(CalendarContract.Events.DTSTART, spec.startTimeMs)
                put(CalendarContract.Events.DTEND, spec.endTimeMs)
                put(CalendarContract.Events.EVENT_TIMEZONE, spec.timezone)
                put(CalendarContract.Events.HAS_ALARM, if ((spec.reminderMinutes ?: -1) >= 0) 1 else 0)
            }
            val existingId = existingByKey[spec.syncKey]
            val targetEventId: Long = if (existingId != null) {
                val updateUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingId)
                context.contentResolver.update(updateUri, values, null, null)
                updated++
                existingId
            } else {
                val insertedUri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                    ?: continue
                created++
                ContentUris.parseId(insertedUri)
            }
            replaceReminderForEvent(targetEventId, spec.reminderMinutes)
        }

        SwaraCalendarSyncSummary(
            calendarId = calendarId,
            calendarName = calendarName,
            createdCount = created,
            updatedCount = updated,
            totalDays = totalDays,
            syncedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun clearSyncedEvents(
        calendarId: String,
        calendarName: String,
        timeMinMs: Long,
        timeMaxMs: Long,
        totalDays: Int
    ): SwaraCalendarSyncSummary = withContext(Dispatchers.IO) {
        if (!hasCalendarPermissions()) {
            throw SecurityException("Calendar read/write permissions are required")
        }
        val calIdLong = calendarId.toLongOrNull()
            ?: throw IllegalArgumentException("Invalid device calendar ID")
        val oneDayMs = 24L * 60L * 60L * 1000L
        val existing = queryManagedEvents(calIdLong, timeMinMs - oneDayMs, timeMaxMs + oneDayMs)
        var deleted = 0
        for (eventId in existing.values.distinct()) {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            val rows = context.contentResolver.delete(uri, null, null)
            if (rows > 0) deleted += rows
        }
        SwaraCalendarSyncSummary(
            calendarId = calendarId,
            calendarName = calendarName,
            deletedCount = deleted,
            totalDays = totalDays,
            syncedAtMs = System.currentTimeMillis()
        )
    }

    /**
     * Queries the Android CalendarProvider directly to verify which of [expectedEvents] are
     * genuinely stored in [calendarId] right now.
     */
    suspend fun verifySyncedEvents(
        calendarId: String,
        calendarName: String,
        expectedEvents: List<SwaraCalendarEventSpec>
    ): SwaraCalendarVerificationReport = withContext(Dispatchers.IO) {
        if (!hasCalendarPermissions()) {
            throw SecurityException("Calendar read/write permissions are required")
        }
        val calIdLong = calendarId.toLongOrNull()
            ?: throw IllegalArgumentException("Invalid device calendar ID")
        if (expectedEvents.isEmpty()) {
            return@withContext SwaraCalendarVerificationReport(
                calendarId = calendarId,
                calendarName = calendarName,
                expectedCount = 0,
                confirmedCount = 0,
                missingCount = 0,
                checkedAtMs = System.currentTimeMillis()
            )
        }
        val oneDayMs = 24L * 60L * 60L * 1000L
        val minMs = expectedEvents.minOf { it.startTimeMs } - oneDayMs
        val maxMs = expectedEvents.maxOf { it.endTimeMs } + oneDayMs
        val storedByKey = queryManagedEventDetails(calIdLong, minMs, maxMs)

        val confirmedByType = LinkedHashMap<SwaraCalendarEventType, Int>()
        val confirmedList = mutableListOf<VerifiedCalendarEvent>()

        for (spec in expectedEvents) {
            val stored = storedByKey[spec.syncKey] ?: continue
            confirmedByType[spec.eventType] = (confirmedByType[spec.eventType] ?: 0) + 1
            confirmedList += VerifiedCalendarEvent(
                eventId = stored.id.toString(),
                syncKey = spec.syncKey,
                eventType = spec.eventType,
                title = stored.title.ifBlank { spec.title },
                startTimeMs = if (stored.startMs > 0L) stored.startMs else spec.startTimeMs,
                endTimeMs = if (stored.endMs > 0L) stored.endMs else spec.endTimeMs
            )
        }

        val confirmedCount = confirmedList.size
        val missingCount = (expectedEvents.size - confirmedCount).coerceAtLeast(0)

        SwaraCalendarVerificationReport(
            calendarId = calendarId,
            calendarName = calendarName,
            expectedCount = expectedEvents.size,
            confirmedCount = confirmedCount,
            missingCount = missingCount,
            confirmedByType = confirmedByType,
            sampleConfirmedEvents = confirmedList.sortedBy { it.startTimeMs }.take(10),
            checkedAtMs = System.currentTimeMillis()
        )
    }

    private data class StoredDeviceEvent(
        val id: Long,
        val title: String,
        val startMs: Long,
        val endMs: Long
    )

    private fun queryManagedEvents(
        calendarId: Long,
        minMs: Long,
        maxMs: Long
    ): Map<String, Long> = queryManagedEventDetails(calendarId, minMs, maxMs).mapValues { it.value.id }

    private fun queryManagedEventDetails(
        calendarId: Long,
        minMs: Long,
        maxMs: Long
    ): Map<String, StoredDeviceEvent> {
        val projection = arrayOf(
            CalendarContract.Events._ID,
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.DTEND,
            CalendarContract.Events.DESCRIPTION
        )
        val selection = "${CalendarContract.Events.CALENDAR_ID} = ? AND " +
            "${CalendarContract.Events.DTSTART} >= ? AND " +
            "${CalendarContract.Events.DTSTART} <= ? AND " +
            "${CalendarContract.Events.DELETED} = ? AND " +
            "${CalendarContract.Events.DESCRIPTION} LIKE ?"
        val selectionArgs = arrayOf(
            calendarId.toString(),
            minMs.toString(),
            maxMs.toString(),
            "0",
            "%${SwaraCalendarEventBuilder.DESCRIPTION_MARKER_PREFIX}%"
        )
        val map = LinkedHashMap<String, StoredDeviceEvent>()
        context.contentResolver.query(
            CalendarContract.Events.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            null
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events._ID)
            val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.TITLE)
            val startIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTSTART)
            val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTEND)
            val descIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.DESCRIPTION)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                val title = cursor.getString(titleIdx).orEmpty()
                val startMs = cursor.getLong(startIdx)
                val endMs = cursor.getLong(endIdx)
                val desc = cursor.getString(descIdx)
                val key = SwaraCalendarEventBuilder.extractSyncKeyFromDescription(desc)
                if (!key.isNullOrBlank()) {
                    map[key] = StoredDeviceEvent(id, title, startMs, endMs)
                }
            }
        }
        return map
    }

    private fun replaceReminderForEvent(eventId: Long, reminderMinutes: Int?) {
        context.contentResolver.delete(
            CalendarContract.Reminders.CONTENT_URI,
            "${CalendarContract.Reminders.EVENT_ID} = ?",
            arrayOf(eventId.toString())
        )
        if (reminderMinutes != null && reminderMinutes >= 0) {
            val reminderValues = ContentValues().apply {
                put(CalendarContract.Reminders.EVENT_ID, eventId)
                put(CalendarContract.Reminders.MINUTES, reminderMinutes.coerceIn(0, 120))
                put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
            }
            context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, reminderValues)
        }
    }
}
