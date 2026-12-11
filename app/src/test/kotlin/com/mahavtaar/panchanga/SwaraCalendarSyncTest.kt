package com.mahavtaar.panchanga

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mahavtaar.panchanga.astronomy.DrikPanchangaEngine
import com.mahavtaar.panchanga.astronomy.HoraEngine
import com.mahavtaar.panchanga.data.backup.DriveHttpExecutor
import com.mahavtaar.panchanga.data.calendar.GoogleCalendarRestClient
import com.mahavtaar.panchanga.domain.model.AccessPolicy
import com.mahavtaar.panchanga.domain.model.AlertAudioSettings
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.CityLocation
import com.mahavtaar.panchanga.domain.model.CoordinateSelection
import com.mahavtaar.panchanga.domain.model.GlobalSearchDomain
import com.mahavtaar.panchanga.domain.model.GlobalSearchResult
import com.mahavtaar.panchanga.domain.model.MonthSystem
import com.mahavtaar.panchanga.domain.model.SwaraCalendarEventBuilder
import com.mahavtaar.panchanga.domain.model.SwaraCalendarEventType
import com.mahavtaar.panchanga.domain.model.UserPreferences
import com.mahavtaar.panchanga.navigation.GlobalSearchIndexBuilder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SwaraCalendarSyncTest {

    private val engine = DrikPanchangaEngine()
    private val delhi = CityLocation(
        name = "New Delhi, IN",
        country = "IN",
        latitude = 28.6139,
        longitude = 77.2090,
        timezone = "Asia/Kolkata",
        population = 16787941
    )

    @Test
    fun swaraCalendarEventBuilder_buildsAllFiveSwaraEventsWithExactTimesAndSyncKeys() {
        val date = LocalDate.of(2026, 4, 10)
        val snap = engine.computePanchanga(
            location = delhi,
            date = date,
            monthSystem = MonthSystem.PURNIMANTA,
            coordinateSelection = CoordinateSelection.CITRA,
            includeExtendedTransits = false
        )

        val eventsEn = SwaraCalendarEventBuilder.buildEventsForSnapshots(
            snapshots = listOf(snap),
            enabledEvents = SwaraCalendarEventType.ALL_DEFAULT,
            language = AppLanguage.ENGLISH,
            reminderMinutes = 10
        )

        val types = eventsEn.map { it.eventType }.toSet()
        assertTrue(SwaraCalendarEventType.SUNRISE in types)
        assertTrue(SwaraCalendarEventType.MIDDAY in types)
        assertTrue(SwaraCalendarEventType.SUNSET in types)
        if (snap.swaraYoga.moonriseWindow?.startTimeMs != null) {
            assertTrue(SwaraCalendarEventType.MOONRISE in types)
        }
        if (snap.swaraYoga.moonsetWindow?.startTimeMs != null) {
            assertTrue(SwaraCalendarEventType.MOONSET in types)
        }

        eventsEn.forEach { ev ->
            assertTrue("End time must be strictly after start time for ${ev.eventType}", ev.endTimeMs > ev.startTimeMs)
            assertEquals("swara_${snap.dateIso}_${ev.eventType.key}", ev.syncKey)
            assertEquals(
                ev.syncKey,
                SwaraCalendarEventBuilder.extractSyncKeyFromDescription(ev.description)
            )
            assertEquals(10, ev.reminderMinutes)
        }

        // Filtering only Sunrise + Sunset produces strictly 2 events
        val filtered = SwaraCalendarEventBuilder.buildEventsForSnapshots(
            snapshots = listOf(snap),
            enabledEvents = setOf(SwaraCalendarEventType.SUNRISE, SwaraCalendarEventType.SUNSET),
            language = AppLanguage.HINDI,
            reminderMinutes = 5
        )
        assertEquals(2, filtered.size)
        assertTrue(filtered.any { it.eventType == SwaraCalendarEventType.SUNRISE && it.title.contains("सूर्योदय") })
        assertTrue(filtered.any { it.eventType == SwaraCalendarEventType.SUNSET && it.title.contains("सूर्यास्त") })
    }

    @Test
    fun googleCalendarRestClient_listsCalendarsCreatesDedicatedAndSyncsIdempotently() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val calls = mutableListOf<Pair<String, String>>()

        val fakeExecutor = object : DriveHttpExecutor {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                bodyBytes: ByteArray?
            ): Pair<Int, String> {
                calls += method to url
                return when {
                    method == "GET" && url.contains("/users/me/calendarList") -> 200 to """
                        {
                          "items": [
                            {
                              "id": "secondary_cal@group.calendar.google.com",
                              "summary": "Sadhana Calendar",
                              "backgroundColor": "#4986E7",
                              "primary": false,
                              "timeZone": "Asia/Kolkata",
                              "accessRole": "owner"
                            },
                            {
                              "id": "jain9640@gmail.com",
                              "summary": "Personal",
                              "backgroundColor": "#9FC6E7",
                              "primary": true,
                              "timeZone": "Asia/Kolkata",
                              "accessRole": "owner"
                            }
                          ]
                        }
                    """.trimIndent()

                    method == "POST" && url.endsWith("/calendars") -> 200 to """
                        {
                          "id": "swara_dedicated@group.calendar.google.com",
                          "summary": "Swara Yoga — Mahavtaar",
                          "timeZone": "Asia/Kolkata"
                        }
                    """.trimIndent()

                    method == "GET" && url.contains("/events?") -> 200 to """
                        {
                          "items": [
                            {
                              "id": "evt_existing_sunrise",
                              "status": "confirmed",
                              "extendedProperties": {
                                "private": {
                                  "mahavtaarSource": "mahavtaar_panchanga",
                                  "mahavtaarSwaraKey": "swara_2026-04-10_sunrise"
                                }
                              }
                            }
                          ]
                        }
                    """.trimIndent()

                    method == "PUT" && url.contains("/events/evt_existing_sunrise") -> 200 to """{"id":"evt_existing_sunrise"}"""
                    method == "POST" && url.contains("/events") -> 200 to """{"id":"evt_created_new"}"""
                    method == "DELETE" && url.contains("/events/") -> 204 to ""
                    else -> 404 to "unexpected: $method $url"
                }
            }
        }

        val client = GoogleCalendarRestClient(context, fakeExecutor)

        // 1. Lists writable calendars with Primary sorted first
        val calendars = client.listWritableCalendars("fake-token", "jain9640@gmail.com")
        assertEquals(2, calendars.size)
        assertTrue("Primary calendar should be sorted first", calendars.first().isPrimary)
        assertEquals("Personal", calendars.first().name)
        assertEquals("Sadhana Calendar", calendars[1].name)

        // 2. Create dedicated Swara Yoga calendar
        val createdCal = client.createDedicatedSwaraCalendar("fake-token", "Swara Yoga — Mahavtaar", "Asia/Kolkata", "jain9640@gmail.com")
        assertEquals("swara_dedicated@group.calendar.google.com", createdCal.id)
        assertFalse(createdCal.isPrimary)

        // 3. Idempotent sync: Sunrise already exists -> PUT update; Midday & Sunset are new -> POST insert
        val snap = engine.computePanchanga(
            location = delhi,
            date = LocalDate.of(2026, 4, 10),
            monthSystem = MonthSystem.PURNIMANTA,
            coordinateSelection = CoordinateSelection.CITRA,
            includeExtendedTransits = false
        )
        val specs = SwaraCalendarEventBuilder.buildEventsForSnapshots(
            snapshots = listOf(snap),
            enabledEvents = setOf(
                SwaraCalendarEventType.SUNRISE,
                SwaraCalendarEventType.MIDDAY,
                SwaraCalendarEventType.SUNSET
            ),
            language = AppLanguage.ENGLISH,
            reminderMinutes = 10
        )
        val summary = client.syncEvents(
            accessToken = "fake-token",
            calendarId = createdCal.id,
            calendarName = createdCal.name,
            events = specs,
            totalDays = 1
        )
        assertEquals(1, summary.updatedCount)
        assertEquals(2, summary.createdCount)
        assertTrue(calls.any { it.first == "PUT" && it.second.contains("evt_existing_sunrise") })

        // 4. Cleanup deletes ONLY Mahavtaar-tagged events
        val clearSummary = client.clearSyncedEvents(
            accessToken = "fake-token",
            calendarId = createdCal.id,
            calendarName = createdCal.name,
            timeMinMs = snap.sunriseMs - 10_000L,
            timeMaxMs = snap.sunsetMs + 10_000L,
            totalDays = 1
        )
        assertEquals(1, clearSummary.deletedCount)
        assertTrue(calls.any { it.first == "DELETE" && it.second.contains("evt_existing_sunrise") })
    }

    @Test
    fun googleCalendarRestClient_verifySyncedEventsConfirmsFullPartialAndEmptyStates() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snap = engine.computePanchanga(
            location = delhi,
            date = LocalDate.of(2026, 4, 10),
            monthSystem = MonthSystem.PURNIMANTA,
            coordinateSelection = CoordinateSelection.CITRA,
            includeExtendedTransits = false
        )
        val specs = SwaraCalendarEventBuilder.buildEventsForSnapshots(
            snapshots = listOf(snap),
            enabledEvents = setOf(
                SwaraCalendarEventType.SUNRISE,
                SwaraCalendarEventType.MIDDAY,
                SwaraCalendarEventType.SUNSET
            ),
            language = AppLanguage.ENGLISH,
            reminderMinutes = 10
        )
        assertEquals(3, specs.size)

        var responseJson = """{"items": []}"""
        val fakeExecutor = object : DriveHttpExecutor {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                bodyBytes: ByteArray?
            ): Pair<Int, String> = 200 to responseJson
        }
        val client = GoogleCalendarRestClient(context, fakeExecutor)

        // 1. Empty calendar -> 0 confirmed, 3 missing
        val emptyReport = client.verifySyncedEvents("token", "cal_1", "Swara Cal", specs)
        assertEquals(3, emptyReport.expectedCount)
        assertEquals(0, emptyReport.confirmedCount)
        assertEquals(3, emptyReport.missingCount)
        assertFalse(emptyReport.isFullyConfirmed)
        assertFalse(emptyReport.isPartiallyConfirmed)

        // 2. Partial calendar -> 1 confirmed (Sunrise), 2 missing
        responseJson = """
            {
              "items": [
                {
                  "id": "evt_1",
                  "status": "confirmed",
                  "summary": "☀️ Sunrise Swara · Pingala",
                  "start": { "dateTime": "2026-04-10T06:00:00+05:30" },
                  "end": { "dateTime": "2026-04-10T06:15:00+05:30" },
                  "extendedProperties": {
                    "private": {
                      "mahavtaarSource": "mahavtaar_panchanga",
                      "mahavtaarSwaraKey": "swara_2026-04-10_sunrise"
                    }
                  }
                }
              ]
            }
        """.trimIndent()
        val partialReport = client.verifySyncedEvents("token", "cal_1", "Swara Cal", specs)
        assertEquals(1, partialReport.confirmedCount)
        assertEquals(2, partialReport.missingCount)
        assertTrue(partialReport.isPartiallyConfirmed)
        assertFalse(partialReport.isFullyConfirmed)
        assertEquals(1, partialReport.confirmedByType[SwaraCalendarEventType.SUNRISE])
        assertEquals(1, partialReport.sampleConfirmedEvents.size)

        // 3. Full calendar -> 3/3 confirmed, 0 missing
        responseJson = """
            {
              "items": [
                {
                  "id": "evt_1",
                  "status": "confirmed",
                  "summary": "☀️ Sunrise Swara · Pingala",
                  "extendedProperties": { "private": { "mahavtaarSource": "mahavtaar_panchanga", "mahavtaarSwaraKey": "swara_2026-04-10_sunrise" } }
                },
                {
                  "id": "evt_2",
                  "status": "confirmed",
                  "summary": "🌤️ Midday Swara · Ida",
                  "extendedProperties": { "private": { "mahavtaarSource": "mahavtaar_panchanga", "mahavtaarSwaraKey": "swara_2026-04-10_midday" } }
                },
                {
                  "id": "evt_3",
                  "status": "confirmed",
                  "summary": "🌇 Sunset Swara · Ida",
                  "extendedProperties": { "private": { "mahavtaarSource": "mahavtaar_panchanga", "mahavtaarSwaraKey": "swara_2026-04-10_sunset" } }
                }
              ]
            }
        """.trimIndent()
        val fullReport = client.verifySyncedEvents("token", "cal_1", "Swara Cal", specs)
        assertEquals(3, fullReport.confirmedCount)
        assertEquals(0, fullReport.missingCount)
        assertTrue(fullReport.isFullyConfirmed)
        assertFalse(fullReport.isPartiallyConfirmed)
        assertEquals(3, fullReport.sampleConfirmedEvents.size)
    }

    @Test
    fun globalSearchFindsSwaraGoogleCalendarSyncInEnglishAndHindi() {
        val date = LocalDate.of(2026, 4, 10)
        val snap = engine.computePanchanga(
            delhi,
            date,
            MonthSystem.PURNIMANTA,
            CoordinateSelection.CITRA,
            false
        )
        val nowMs = snap.sunriseMs + 3_600_000L
        val dailyHoras = HoraEngine.computeDailyHoras(
            dateDisplay = snap.dateDisplay,
            sunriseMs = snap.sunriseMs,
            sunsetMs = snap.sunsetMs,
            nextSunriseMs = snap.nextSunriseMs,
            weekday = date.dayOfWeek.value % 7,
            tithiNumber = snap.tithi.firstOrNull()?.number ?: 1,
            timeZoneId = snap.timezone,
            nowMs = nowMs
        )
        val prefs = UserPreferences(selectedLocation = delhi)

        val hitsEn = GlobalSearchIndexBuilder.buildResults(
            query = "google calendar",
            domain = GlobalSearchDomain.TOOLS,
            policy = AccessPolicy.ADMIN_FULL,
            preferences = prefs,
            rules = emptyList(),
            audioSettings = AlertAudioSettings(),
            snapshot = snap,
            dailyHoras = dailyHoras,
            liveSwara = snap.swaraYoga,
            nowMs = nowMs
        )
        assertTrue(hitsEn.any { it is GlobalSearchResult.ToolResult && it.tool.id == "swara_calendar_sync" })

        val hitsHi = GlobalSearchIndexBuilder.buildResults(
            query = "गूगल कैलेंडर",
            domain = GlobalSearchDomain.TOOLS,
            policy = AccessPolicy.ADMIN_FULL,
            preferences = prefs,
            rules = emptyList(),
            audioSettings = AlertAudioSettings(),
            snapshot = snap,
            dailyHoras = dailyHoras,
            liveSwara = snap.swaraYoga,
            nowMs = nowMs
        )
        assertTrue(hitsHi.any { it is GlobalSearchResult.ToolResult && it.tool.id == "swara_calendar_sync" })
    }
}
