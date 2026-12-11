package com.mahavtaar.panchanga.data.calendar

import android.accounts.Account
import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.mahavtaar.panchanga.data.backup.DriveHttpExecutor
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
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

sealed interface CalendarAuthState {
    data class Authorized(val accessToken: String) : CalendarAuthState
    data class NeedsResolution(val pendingIntent: PendingIntent) : CalendarAuthState
}

class CalendarUnauthorizedException(message: String) : IllegalStateException(message)

class CalendarOAuthConsentBlockedException(message: String) : IllegalStateException(message)

@Serializable
private data class GoogleCalendarListResponse(
    val items: List<GoogleCalendarListEntryDto> = emptyList()
)

@Serializable
private data class GoogleCalendarListEntryDto(
    val id: String = "",
    val summary: String? = null,
    val summaryOverride: String? = null,
    val backgroundColor: String? = null,
    val primary: Boolean = false,
    val timeZone: String? = null,
    val accessRole: String? = null
)

@Serializable
private data class GoogleCreateCalendarRequest(
    val summary: String,
    val description: String,
    val timeZone: String
)

@Serializable
private data class GoogleCalendarEventsListResponse(
    val items: List<GoogleCalendarEventItemDto> = emptyList()
)

@Serializable
private data class GoogleCalendarEventItemDto(
    val id: String = "",
    val status: String? = null,
    val summary: String? = null,
    val start: GoogleEventDateTimeDto? = null,
    val end: GoogleEventDateTimeDto? = null,
    val extendedProperties: GoogleExtendedPropertiesDto? = null
)

@Serializable
private data class GoogleExtendedPropertiesDto(
    @SerialName("private")
    val privateProps: Map<String, String>? = null
)

@Serializable
private data class GoogleEventDateTimeDto(
    val dateTime: String = "",
    val timeZone: String? = null
)

@Serializable
private data class GoogleReminderOverrideDto(
    val method: String = "popup",
    val minutes: Int
)

@Serializable
private data class GoogleEventRemindersDto(
    val useDefault: Boolean = false,
    val overrides: List<GoogleReminderOverrideDto> = emptyList()
)

@Serializable
private data class GoogleUpsertEventRequest(
    val summary: String,
    val description: String,
    val location: String? = null,
    val colorId: String? = null,
    val start: GoogleEventDateTimeDto,
    val end: GoogleEventDateTimeDto,
    val reminders: GoogleEventRemindersDto,
    val extendedProperties: GoogleExtendedPropertiesDto
)

/**
 * Direct Google Calendar REST API v3 client backed by Play Services [AuthorizationClient].
 *
 * Security & Idempotency guarantees:
 * - Access tokens are never persisted to disk or logged; they remain strictly in memory.
 * - Endpoints are restricted to hardcoded `https://www.googleapis.com/calendar/v3/...` URLs.
 * - All path segments and query parameters are strictly percent-encoded.
 * - Synced events carry deterministic `extendedProperties.private` markers so re-syncing updates
 *   existing events in-place without duplicates, and cleanup only removes Mahavtaar-created events.
 */
@Singleton
class GoogleCalendarRestClient @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val httpExecutor: DriveHttpExecutor
) {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    companion object {
        val CALENDAR_SCOPES = listOf(
            Scope("https://www.googleapis.com/auth/calendar")
        )
        private const val BASE_URL = "https://www.googleapis.com/calendar/v3"
        private const val GOOGLE_ACCOUNT_TYPE = "com.google"
        private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L
    }

    suspend fun authorizeForCalendar(
        activity: Activity? = null,
        accountEmail: String? = null
    ): CalendarAuthState = withContext(Dispatchers.IO) {
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(CALENDAR_SCOPES)
        accountEmail?.trim()?.takeIf { it.contains("@") }?.let { email ->
            builder.setAccount(Account(email, GOOGLE_ACCOUNT_TYPE))
        }
        val request = builder.build()
        val client = if (activity != null) {
            Identity.getAuthorizationClient(activity)
        } else {
            Identity.getAuthorizationClient(context)
        }
        val result = try {
            client.authorize(request).await()
        } catch (e: ApiException) {
            throw mapApiException(e)
        }
        if (result.hasResolution()) {
            val pi = result.pendingIntent
                ?: throw IllegalStateException("Google Calendar authorization requires user confirmation")
            CalendarAuthState.NeedsResolution(pi)
        } else {
            val token = result.accessToken?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Google Calendar access token unavailable")
            CalendarAuthState.Authorized(token)
        }
    }

    fun extractTokenOrThrow(intent: Intent?, resultCode: Int = Activity.RESULT_OK): String {
        if (intent == null) {
            if (resultCode == Activity.RESULT_CANCELED) {
                throw CalendarOAuthConsentBlockedException(
                    "Google Calendar authorization was cancelled or blocked. You can retry or switch to Device Calendar sync."
                )
            }
            throw IllegalStateException("Google Calendar authorization cancelled")
        }
        val res = try {
            Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(intent)
        } catch (e: ApiException) {
            throw mapApiException(e)
        }
        return res.accessToken?.takeIf { it.isNotBlank() }
            ?: throw CalendarOAuthConsentBlockedException(
                "Google Calendar did not return an access token. You can retry or switch to Device Calendar sync."
            )
    }

    private fun mapApiException(e: ApiException): Throwable {
        val raw = e.localizedMessage.orEmpty()
        val isConsentBlock = e.statusCode == 10 ||
            e.statusCode == 16 ||
            raw.contains("403", ignoreCase = true) ||
            raw.contains("access_denied", ignoreCase = true) ||
            raw.contains("verification", ignoreCase = true)
        return if (isConsentBlock) {
            CalendarOAuthConsentBlockedException(
                "Google Calendar OAuth was blocked (${e.statusCode}). You can also switch to Device Calendar mode to sync via your phone's Google Calendar app."
            )
        } else {
            IllegalStateException("Google Calendar authorization failed (${e.statusCode}): ${raw.ifBlank { "Please try again" }}")
        }
    }

    /**
     * Lists all writable Google Calendars (owner / writer) for the authorized Google account.
     */
    suspend fun listWritableCalendars(
        accessToken: String,
        accountEmail: String = ""
    ): List<CalendarOption> = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/users/me/calendarList?minAccessRole=writer&showDeleted=false&showHidden=false"
        val (code, body) = httpExecutor.execute(
            method = "GET",
            url = url,
            headers = authHeaders(accessToken)
        )
        checkHttpStatus(code, body, "list calendars")
        val parsed = json.decodeFromString<GoogleCalendarListResponse>(body)
        parsed.items
            .filter { it.id.isNotBlank() }
            .map { item ->
                CalendarOption(
                    id = item.id,
                    name = item.summaryOverride?.takeIf { it.isNotBlank() }
                        ?: item.summary?.takeIf { it.isNotBlank() }
                        ?: item.id,
                    accountName = accountEmail.ifBlank { if (item.primary) item.id else "" },
                    accountType = GOOGLE_ACCOUNT_TYPE,
                    colorHex = item.backgroundColor,
                    isPrimary = item.primary,
                    timeZone = item.timeZone?.takeIf { it.isNotBlank() } ?: "Asia/Kolkata",
                    source = SwaraCalendarSyncMode.GOOGLE_CLOUD
                )
            }
            .sortedWith(
                compareByDescending<CalendarOption> { it.isPrimary }
                    .thenBy { it.name.lowercase() }
            )
    }

    /**
     * Creates a dedicated secondary Google Calendar (e.g. "Swara Yoga — Mahavtaar") so users
     * can keep Swara events cleanly separated from their primary calendar if desired.
     */
    suspend fun createDedicatedSwaraCalendar(
        accessToken: String,
        summary: String = "Swara Yoga — Mahavtaar",
        timeZone: String = "Asia/Kolkata",
        accountEmail: String = ""
    ): CalendarOption = withContext(Dispatchers.IO) {
        val payload = json.encodeToString(
            GoogleCreateCalendarRequest.serializer(),
            GoogleCreateCalendarRequest(
                summary = summary.trim().ifBlank { "Swara Yoga — Mahavtaar" },
                description = "Daily Swara Yoga celestial windows (Sunrise, Midday, Sunset, Moonrise, Moonset) synced from Mahavtaar Panchanga.",
                timeZone = timeZone.ifBlank { "Asia/Kolkata" }
            )
        ).toByteArray(StandardCharsets.UTF_8)

        val (code, body) = httpExecutor.execute(
            method = "POST",
            url = "$BASE_URL/calendars",
            headers = authHeaders(accessToken) + ("Content-Type" to "application/json; charset=UTF-8"),
            bodyBytes = payload
        )
        checkHttpStatus(code, body, "create calendar")
        val created = json.decodeFromString<GoogleCalendarListEntryDto>(body)
        if (created.id.isBlank()) {
            throw IllegalStateException("Google Calendar returned an empty calendar ID")
        }
        CalendarOption(
            id = created.id,
            name = created.summary?.takeIf { it.isNotBlank() } ?: summary,
            accountName = accountEmail,
            accountType = GOOGLE_ACCOUNT_TYPE,
            colorHex = "#E67C73",
            isPrimary = false,
            timeZone = created.timeZone?.takeIf { it.isNotBlank() } ?: timeZone,
            source = SwaraCalendarSyncMode.GOOGLE_CLOUD
        )
    }

    /**
     * Idempotently syncs [events] into the chosen Google Calendar [calendarId].
     * Existing Mahavtaar events matching `mahavtaarSwaraKey` are updated via PUT; new ones are
     * inserted via POST. Non-Mahavtaar events in the calendar are never touched.
     */
    suspend fun syncEvents(
        accessToken: String,
        calendarId: String,
        calendarName: String,
        events: List<SwaraCalendarEventSpec>,
        totalDays: Int
    ): SwaraCalendarSyncSummary = withContext(Dispatchers.IO) {
        if (events.isEmpty()) {
            return@withContext SwaraCalendarSyncSummary(
                calendarId = calendarId,
                calendarName = calendarName,
                totalDays = totalDays
            )
        }
        val encodedCalId = encodePathSegment(calendarId)
        val minMs = events.minOf { it.startTimeMs } - ONE_DAY_MS
        val maxMs = events.maxOf { it.endTimeMs } + ONE_DAY_MS
        val existingByKey = fetchExistingManagedEventIds(accessToken, encodedCalId, minMs, maxMs)

        var created = 0
        var updated = 0

        for (spec in events) {
            val existingEventId = existingByKey[spec.syncKey]
            val bodyBytes = json.encodeToString(
                GoogleUpsertEventRequest.serializer(),
                spec.toGoogleRequest()
            ).toByteArray(StandardCharsets.UTF_8)

            val headers = authHeaders(accessToken) + ("Content-Type" to "application/json; charset=UTF-8")
            if (existingEventId != null) {
                val encodedEventId = encodePathSegment(existingEventId)
                val (code, respBody) = httpExecutor.execute(
                    method = "PUT",
                    url = "$BASE_URL/calendars/$encodedCalId/events/$encodedEventId",
                    headers = headers,
                    bodyBytes = bodyBytes
                )
                if (code == 404 || code == 410) {
                    val (postCode, postBody) = httpExecutor.execute(
                        method = "POST",
                        url = "$BASE_URL/calendars/$encodedCalId/events",
                        headers = headers,
                        bodyBytes = bodyBytes
                    )
                    checkHttpStatus(postCode, postBody, "insert event ${spec.syncKey}")
                    created++
                } else {
                    checkHttpStatus(code, respBody, "update event ${spec.syncKey}")
                    updated++
                }
            } else {
                val (code, respBody) = httpExecutor.execute(
                    method = "POST",
                    url = "$BASE_URL/calendars/$encodedCalId/events",
                    headers = headers,
                    bodyBytes = bodyBytes
                )
                checkHttpStatus(code, respBody, "insert event ${spec.syncKey}")
                created++
            }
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

    /**
     * Deletes ONLY Mahavtaar Swara Yoga events in `[timeMinMs, timeMaxMs]` from [calendarId].
     */
    suspend fun clearSyncedEvents(
        accessToken: String,
        calendarId: String,
        calendarName: String,
        timeMinMs: Long,
        timeMaxMs: Long,
        totalDays: Int
    ): SwaraCalendarSyncSummary = withContext(Dispatchers.IO) {
        val encodedCalId = encodePathSegment(calendarId)
        val existingByKey = fetchExistingManagedEventIds(
            accessToken = accessToken,
            encodedCalId = encodedCalId,
            timeMinMs = timeMinMs - ONE_DAY_MS,
            timeMaxMs = timeMaxMs + ONE_DAY_MS
        )
        var deleted = 0
        for (eventId in existingByKey.values.distinct()) {
            val encodedEventId = encodePathSegment(eventId)
            val (code, body) = httpExecutor.execute(
                method = "DELETE",
                url = "$BASE_URL/calendars/$encodedCalId/events/$encodedEventId",
                headers = authHeaders(accessToken)
            )
            if (code in 200..299 || code == 404 || code == 410) {
                deleted++
            } else {
                checkHttpStatus(code, body, "delete event")
            }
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
     * Queries Google Calendar directly to verify which of [expectedEvents] are genuinely stored
     * in [calendarId] right now, returning per-type counts and sample confirmed events read back
     * from Google Calendar.
     */
    suspend fun verifySyncedEvents(
        accessToken: String,
        calendarId: String,
        calendarName: String,
        expectedEvents: List<SwaraCalendarEventSpec>
    ): SwaraCalendarVerificationReport = withContext(Dispatchers.IO) {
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
        val encodedCalId = encodePathSegment(calendarId)
        val minMs = expectedEvents.minOf { it.startTimeMs } - ONE_DAY_MS
        val maxMs = expectedEvents.maxOf { it.endTimeMs } + ONE_DAY_MS
        val remoteByKey = fetchExistingManagedEvents(accessToken, encodedCalId, minMs, maxMs)

        val confirmedByType = LinkedHashMap<SwaraCalendarEventType, Int>()
        val confirmedList = mutableListOf<VerifiedCalendarEvent>()

        for (spec in expectedEvents) {
            val remote = remoteByKey[spec.syncKey] ?: continue
            confirmedByType[spec.eventType] = (confirmedByType[spec.eventType] ?: 0) + 1
            val parsedStartMs = parseIsoDateTimeToMs(remote.start?.dateTime) ?: spec.startTimeMs
            val parsedEndMs = parseIsoDateTimeToMs(remote.end?.dateTime) ?: spec.endTimeMs
            confirmedList += VerifiedCalendarEvent(
                eventId = remote.id,
                syncKey = spec.syncKey,
                eventType = spec.eventType,
                title = remote.summary?.takeIf { it.isNotBlank() } ?: spec.title,
                startTimeMs = parsedStartMs,
                endTimeMs = parsedEndMs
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

    private suspend fun fetchExistingManagedEventIds(
        accessToken: String,
        encodedCalId: String,
        timeMinMs: Long,
        timeMaxMs: Long
    ): Map<String, String> = fetchExistingManagedEvents(
        accessToken = accessToken,
        encodedCalId = encodedCalId,
        timeMinMs = timeMinMs,
        timeMaxMs = timeMaxMs
    ).mapValues { it.value.id }

    private suspend fun fetchExistingManagedEvents(
        accessToken: String,
        encodedCalId: String,
        timeMinMs: Long,
        timeMaxMs: Long
    ): Map<String, GoogleCalendarEventItemDto> {
        val propFilter = encodeQuery("${SwaraCalendarEventBuilder.PRIVATE_PROP_SOURCE}=${SwaraCalendarEventBuilder.SOURCE_TAG}")
        val timeMin = encodeQuery(Instant.ofEpochMilli(timeMinMs).toString())
        val timeMax = encodeQuery(Instant.ofEpochMilli(timeMaxMs).toString())
        val url = "$BASE_URL/calendars/$encodedCalId/events" +
            "?privateExtendedProperty=$propFilter" +
            "&timeMin=$timeMin&timeMax=$timeMax&singleEvents=true&maxResults=2500"
        val (code, body) = httpExecutor.execute(
            method = "GET",
            url = url,
            headers = authHeaders(accessToken)
        )
        checkHttpStatus(code, body, "list synced events")
        val parsed = json.decodeFromString<GoogleCalendarEventsListResponse>(body)
        val map = LinkedHashMap<String, GoogleCalendarEventItemDto>()
        parsed.items.forEach { item ->
            if (item.id.isBlank() || item.status.equals("cancelled", ignoreCase = true)) return@forEach
            val key = item.extendedProperties?.privateProps?.get(SwaraCalendarEventBuilder.PRIVATE_PROP_KEY)
            if (!key.isNullOrBlank()) {
                map[key] = item
            }
        }
        return map
    }

    private fun parseIsoDateTimeToMs(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        return runCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }
            .recoverCatching { Instant.parse(raw).toEpochMilli() }
            .getOrNull()
    }

    private fun SwaraCalendarEventSpec.toGoogleRequest(): GoogleUpsertEventRequest {
        val zone = runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.of("Asia/Kolkata") }
        val startIso = Instant.ofEpochMilli(startTimeMs).atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        val endIso = Instant.ofEpochMilli(endTimeMs).atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        val rem = reminderMinutes
        val overrides = if (rem != null && rem >= 0) {
            listOf(GoogleReminderOverrideDto(method = "popup", minutes = rem.coerceIn(0, 120)))
        } else {
            emptyList()
        }
        return GoogleUpsertEventRequest(
            summary = title,
            description = description,
            location = locationName.takeIf { it.isNotBlank() },
            colorId = SwaraCalendarEventBuilder.googleCalendarColorId(nadi),
            start = GoogleEventDateTimeDto(dateTime = startIso, timeZone = zone.id),
            end = GoogleEventDateTimeDto(dateTime = endIso, timeZone = zone.id),
            reminders = GoogleEventRemindersDto(useDefault = false, overrides = overrides),
            extendedProperties = GoogleExtendedPropertiesDto(
                privateProps = mapOf(
                    SwaraCalendarEventBuilder.PRIVATE_PROP_SOURCE to SwaraCalendarEventBuilder.SOURCE_TAG,
                    SwaraCalendarEventBuilder.PRIVATE_PROP_KEY to syncKey,
                    SwaraCalendarEventBuilder.PRIVATE_PROP_EVENT_TYPE to eventType.key
                )
            )
        )
    }

    private fun authHeaders(accessToken: String): Map<String, String> =
        mapOf("Authorization" to "Bearer $accessToken")

    private fun checkHttpStatus(code: Int, body: String, operation: String) {
        if (code == 401 || code == 403) {
            throw CalendarUnauthorizedException("Google Calendar permission expired or denied while trying to $operation ($code)")
        }
        if (code !in 200..299) {
            throw IllegalStateException("Google Calendar failed to $operation ($code): ${body.take(180)}")
        }
    }

    private fun encodePathSegment(raw: String): String =
        URLEncoder.encode(raw, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private fun encodeQuery(raw: String): String =
        URLEncoder.encode(raw, StandardCharsets.UTF_8.name())
}
