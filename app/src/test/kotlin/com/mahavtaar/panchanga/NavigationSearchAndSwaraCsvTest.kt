package com.mahavtaar.panchanga

import com.mahavtaar.panchanga.astronomy.DrikPanchangaEngine
import com.mahavtaar.panchanga.astronomy.HoraEngine
import com.mahavtaar.panchanga.domain.model.AccessPolicy
import com.mahavtaar.panchanga.domain.model.AccessStatus
import com.mahavtaar.panchanga.domain.model.AlertAudioSettings
import com.mahavtaar.panchanga.domain.model.AppFeatureKey
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.AppPageKey
import com.mahavtaar.panchanga.domain.model.AppToolCatalog
import com.mahavtaar.panchanga.domain.model.CityLocation
import com.mahavtaar.panchanga.domain.model.CoordinateSelection
import com.mahavtaar.panchanga.domain.model.GlobalSearchDomain
import com.mahavtaar.panchanga.domain.model.GlobalSearchResult
import com.mahavtaar.panchanga.domain.model.MonthSystem
import com.mahavtaar.panchanga.domain.model.NotificationRule
import com.mahavtaar.panchanga.domain.model.SwaraCsvExporter
import com.mahavtaar.panchanga.domain.model.SwaraCsvRow
import com.mahavtaar.panchanga.domain.model.SwaraNadi
import com.mahavtaar.panchanga.domain.model.UserPreferences
import com.mahavtaar.panchanga.domain.model.UserRole
import com.mahavtaar.panchanga.domain.model.VedicAlertEventType
import com.mahavtaar.panchanga.navigation.GlobalSearchIndexBuilder
import com.mahavtaar.panchanga.navigation.HomeRoute
import com.mahavtaar.panchanga.navigation.HoraRoute
import com.mahavtaar.panchanga.navigation.MoreRoute
import com.mahavtaar.panchanga.navigation.PanchangaRoute
import com.mahavtaar.panchanga.navigation.visibleTopLevelTabs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NavigationSearchAndSwaraCsvTest {

    private val delhi = CityLocation(
        name = "New Delhi, India",
        country = "India",
        latitude = 28.6139,
        longitude = 77.2090,
        timezone = "Asia/Kolkata",
        population = 32_000_000L
    )

    private val engine = DrikPanchangaEngine()

    @Test
    fun swaraCsvExporter_producesValid21ColumnMultiDayScheduleWithAllFiveCelestialWindows() {
        val startDate = LocalDate.of(2026, 4, 10)
        val rows = (0 until 7).map { offset ->
            val snap = engine.computePanchanga(
                delhi,
                startDate.plusDays(offset.toLong()),
                MonthSystem.PURNIMANTA,
                CoordinateSelection.CITRA,
                false
            )
            SwaraCsvExporter.rowFromSnapshot(snap)
        }

        assertEquals(7, rows.size)
        rows.forEach { row ->
            assertTrue("Date ISO present", row.dateIso.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
            assertTrue("Sunrise time present", row.sunriseTime.isNotBlank())
            assertTrue("Midday time present", row.middayTime.isNotBlank())
            assertTrue("Sunset time present", row.sunsetTime.isNotBlank())
            assertTrue("Sunrise window present", row.sunriseWindow.isNotBlank())
            assertTrue("Midday window present", row.middayWindow.isNotBlank())
            assertTrue("Sunset window present", row.sunsetWindow.isNotBlank())
            if (row.moonriseTime == null) {
                assertNull(row.moonriseNadi)
            } else {
                assertNotNull(row.moonriseNadi)
            }
            if (row.moonsetTime == null) {
                assertNull(row.moonsetNadi)
            } else {
                assertNotNull(row.moonsetNadi)
            }
        }

        val csvEn = SwaraCsvExporter.toCsv(rows, language = AppLanguage.ENGLISH, includeUtf8Bom = true)
        assertTrue("Starts with UTF-8 BOM for Excel", csvEn.startsWith("\uFEFF"))
        val lines = csvEn.removePrefix("\uFEFF").split("\r\n").filter { it.isNotBlank() }
        assertEquals("1 header + 7 data rows", 8, lines.size)

        val headers = parseCsvLine(lines.first())
        assertEquals(21, headers.size)
        assertEquals(SwaraCsvExporter.CSV_HEADERS, headers)

        lines.drop(1).forEach { line ->
            val cols = parseCsvLine(line)
            assertEquals("Every row must have 21 RFC-4180 columns", 21, cols.size)
            assertEquals("New Delhi, India", cols[4])
            assertTrue("Sunrise Nadi formatted", cols[8].contains("Ida") || cols[8].contains("Pingala") || cols[8].contains("Sushumna"))
            assertTrue("Midday Nadi formatted", cols[11].contains("Ida") || cols[11].contains("Pingala") || cols[11].contains("Sushumna"))
            assertTrue("Sunset Nadi formatted", cols[14].contains("Ida") || cols[14].contains("Pingala") || cols[14].contains("Sushumna"))
        }

        val csvHi = SwaraCsvExporter.toCsv(rows, language = AppLanguage.HINDI, includeUtf8Bom = false)
        assertFalse(csvHi.startsWith("\uFEFF"))
        assertTrue(csvHi.contains("इड़ा") || csvHi.contains("पिंगला"))
    }

    @Test
    fun swaraCsvExporter_escapesQuotesAndHandlesMissingMoonriseMoonsetSafely() {
        val row = SwaraCsvRow(
            dateIso = "2026-04-12",
            weekday = "Sunday",
            paksha = "Krishna",
            tithiName = "Dashami",
            locationName = "Varanasi, \"Kashi\"",
            timezone = "Asia/Kolkata",
            sunriseTime = "05:45:10",
            sunriseWindow = "05:45 – 06:45",
            sunriseNadi = SwaraNadi.PINGALA,
            middayTime = "12:04:00",
            middayWindow = "12:04 – 13:04",
            middayNadi = SwaraNadi.IDA,
            sunsetTime = "18:22:30",
            sunsetWindow = "18:22 – 19:22",
            sunsetNadi = SwaraNadi.IDA,
            moonriseTime = null,
            moonriseWindow = null,
            moonriseNadi = null,
            moonsetTime = null,
            moonsetWindow = null,
            moonsetNadi = null
        )

        val csv = SwaraCsvExporter.toCsv(listOf(row), AppLanguage.ENGLISH, includeUtf8Bom = false)
        val dataLine = csv.split("\r\n")[1]
        val cols = parseCsvLine(dataLine)
        assertEquals(21, cols.size)
        assertEquals("Varanasi, \"Kashi\"", cols[4])
        assertEquals("", cols[15])
        assertEquals("", cols[16])
        assertEquals("", cols[17])
        assertEquals("", cols[18])
        assertEquals("", cols[19])
        assertEquals("", cols[20])
        assertFalse(dataLine.contains("null", ignoreCase = true))

        assertEquals(
            "swara_yoga_new_delhi_2026-04-10_to_2026-04-16.csv",
            SwaraCsvExporter.suggestedFileName("New Delhi, India", "2026-04-10", "2026-04-16")
        )
        assertEquals(
            "swara_yoga_varanasi_2026-04-12.csv",
            SwaraCsvExporter.suggestedFileName("Varanasi, UP", "2026-04-12", "2026-04-12")
        )
    }

    @Test
    fun visibleTopLevelTabs_returnsFourCleanTabsForAdminAndCapsAtFourForRestrictedUsers() {
        val adminTabs = visibleTopLevelTabs(AccessPolicy.ADMIN_FULL)
        assertEquals(4, adminTabs.size)
        assertEquals(listOf("nav_tab_home", "nav_tab_panchanga", "nav_tab_hora", "nav_tab_more"), adminTabs.map { it.testTag })
        assertEquals(listOf(HomeRoute, PanchangaRoute, HoraRoute, MoreRoute), adminTabs.map { it.route })

        val restrictedWithSecondary = AccessPolicy(
            userId = "u1",
            email = "u1@example.com",
            role = UserRole.USER,
            status = AccessStatus.ACTIVE,
            allowedPages = setOf(
                AppPageKey.HOME,
                AppPageKey.DAILY_PANCHANGA,
                AppPageKey.HORA,
                AppPageKey.CALENDAR,
                AppPageKey.AGNIHOTRA,
                AppPageKey.SWARA_YOGA
            ),
            allowedFeatures = setOf(AppFeatureKey.NOTIFICATIONS_STUDIO)
        )
        val restrictedTabs = visibleTopLevelTabs(restrictedWithSecondary)
        assertEquals(4, restrictedTabs.size)
        assertEquals("nav_tab_more", restrictedTabs.last().testTag)
        assertFalse("Calendar stays out of bottom bar when 4-tab cap applies", restrictedTabs.any { it.testTag == "nav_tab_calendar" })

        // Note: AccessPolicy grants AGNIHOTRA whenever HOME/DAILY_PANCHANGA/TODAY_SCHEDULE is enabled.
        // A truly minimal policy with only EVENTS_TIMELINE has no secondary Explore pages, so it shows Settings directly.
        val minimalPolicy = AccessPolicy(
            userId = "u2",
            email = "u2@example.com",
            role = UserRole.USER,
            status = AccessStatus.ACTIVE,
            allowedPages = setOf(AppPageKey.EVENTS_TIMELINE, AppPageKey.SETTINGS),
            allowedFeatures = emptySet()
        )
        val minimalTabs = visibleTopLevelTabs(minimalPolicy)
        assertEquals(2, minimalTabs.size)
        assertEquals("nav_tab_events", minimalTabs.first().testTag)
        assertEquals("nav_tab_settings", minimalTabs.last().testTag)
    }

    @Test
    fun globalSearchIndex_findsToolsTimingsAlertsSettingsInEnglishAndHindiAndRespectsRbac() {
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
        val rules = VedicAlertEventType.entries.map { NotificationRule(eventType = it, isEnabled = it.defaultEnabled) }
        val prefs = UserPreferences(selectedLocation = delhi)
        val audio = AlertAudioSettings()

        // 1. Swara CSV tool search
        val swaraCsvHits = GlobalSearchIndexBuilder.buildResults(
            query = "swara csv",
            domain = GlobalSearchDomain.ALL,
            policy = AccessPolicy.ADMIN_FULL,
            preferences = prefs,
            rules = rules,
            audioSettings = audio,
            snapshot = snap,
            dailyHoras = dailyHoras,
            liveSwara = snap.swaraYoga,
            nowMs = nowMs
        )
        assertTrue(
            "Swara CSV table tool should match 'swara csv'",
            swaraCsvHits.any { it is GlobalSearchResult.ToolResult && it.tool.id == "swara_csv" }
        )

        // 2. Bilingual Hindi search for Rahu Kala -> finds live timing + alert
        val rahuHitsHi = GlobalSearchIndexBuilder.buildResults(
            query = "राहु",
            domain = GlobalSearchDomain.ALL,
            policy = AccessPolicy.ADMIN_FULL,
            preferences = prefs,
            rules = rules,
            audioSettings = audio,
            snapshot = snap,
            dailyHoras = dailyHoras,
            liveSwara = snap.swaraYoga,
            nowMs = nowMs
        )
        assertTrue(
            "Hindi query 'राहु' must match today's Rahu Kala timing",
            rahuHitsHi.any { it is GlobalSearchResult.LiveTimingResult && it.id == "rahu_kala" }
        )
        assertTrue(
            "Hindi query 'राहु' must match Rahu Kala alert rule",
            rahuHitsHi.any { it is GlobalSearchResult.AlertRuleResult && it.rule.eventType == VedicAlertEventType.RAHU_KALA }
        )

        // 3. Domain filter: SETTINGS only
        val settingHits = GlobalSearchIndexBuilder.buildResults(
            query = "theme",
            domain = GlobalSearchDomain.SETTINGS,
            policy = AccessPolicy.ADMIN_FULL,
            preferences = prefs,
            rules = rules,
            audioSettings = audio,
            snapshot = snap,
            dailyHoras = dailyHoras,
            liveSwara = snap.swaraYoga,
            nowMs = nowMs
        )
        assertTrue(settingHits.isNotEmpty())
        assertTrue(settingHits.all { it is GlobalSearchResult.SettingActionResult })

        // 4. RBAC restriction: user with only EVENTS_TIMELINE + SETTINGS has no SWARA_YOGA, AGNIHOTRA, KUNDLI, or NOTIFICATIONS_STUDIO
        val limitedPolicy = AccessPolicy(
            userId = "u3",
            email = "u3@example.com",
            role = UserRole.USER,
            status = AccessStatus.ACTIVE,
            allowedPages = setOf(AppPageKey.EVENTS_TIMELINE, AppPageKey.SETTINGS),
            allowedFeatures = emptySet()
        )
        val visibleForLimited = AppToolCatalog.visibleTools(limitedPolicy)
        assertFalse(visibleForLimited.any { it.id == "swara_csv" || it.id == "agnihotra" || it.id == "notif_studio" || it.id == "kundli" })

        val restrictedSearch = GlobalSearchIndexBuilder.buildResults(
            query = "swara csv",
            domain = GlobalSearchDomain.ALL,
            policy = limitedPolicy,
            preferences = prefs,
            rules = rules,
            audioSettings = audio,
            snapshot = snap,
            dailyHoras = dailyHoras,
            liveSwara = snap.swaraYoga,
            nowMs = nowMs
        )
        assertTrue(
            "Restricted user must not see Swara CSV tool or alerts",
            restrictedSearch.none { it is GlobalSearchResult.ToolResult || it is GlobalSearchResult.AlertRuleResult }
        )
    }

    @Test
    fun appToolCatalog_includesAllCoreCategoriesAndEveryEntryHasBilingualMetadata() {
        val all = AppToolCatalog.visibleTools(AccessPolicy.ADMIN_FULL)
        assertTrue("Catalog has rich tool coverage", all.size >= 18)
        assertTrue(all.any { it.id == "swara_csv" })
        assertTrue(all.any { it.id == "agnihotra" })
        assertTrue(all.any { it.id == "calendar" })
        assertTrue(all.any { it.id == "notif_studio" })
        all.forEach { tool ->
            assertTrue("English title non-blank for ${tool.id}", tool.titleEn.isNotBlank())
            assertTrue("Hindi title non-blank for ${tool.id}", tool.titleHi.isNotBlank())
            assertTrue("Keywords non-blank for ${tool.id}", tool.keywords.isNotBlank())
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < line.length && line[i + 1] == '"') {
                            current.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        current.append(c)
                    }
                }
                c == '"' -> inQuotes = true
                c == ',' -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        result.add(current.toString())
        return result
    }
}
