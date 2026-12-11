package com.mahavtaar.panchanga

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.mahavtaar.panchanga.astronomy.DrikPanchangaEngine
import com.mahavtaar.panchanga.astronomy.HoraEngine
import com.mahavtaar.panchanga.core.TimeFormatters
import com.mahavtaar.panchanga.core.VedicHindiNames
import com.mahavtaar.panchanga.data.audio.VedicVoiceAudioController
import com.mahavtaar.panchanga.data.notifications.RunningNowNotificationBuilder
import com.mahavtaar.panchanga.data.notifications.VedicAlertHorizonPlanner
import com.mahavtaar.panchanga.domain.model.AgnihotraEventDeduplicator
import com.mahavtaar.panchanga.domain.model.AlertAudioSettings
import com.mahavtaar.panchanga.domain.model.AlertDeliveryMode
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.BuiltinVedicTone
import com.mahavtaar.panchanga.domain.model.CityLocation
import com.mahavtaar.panchanga.domain.model.CoordinateSelection
import com.mahavtaar.panchanga.domain.model.DailyHoras
import com.mahavtaar.panchanga.domain.model.HealthActionType
import com.mahavtaar.panchanga.domain.model.HealthCheckLevel
import com.mahavtaar.panchanga.domain.model.MonthSystem
import com.mahavtaar.panchanga.domain.model.MonthlyCalendarDay
import com.mahavtaar.panchanga.domain.model.NotificationHealthCheckItem
import com.mahavtaar.panchanga.domain.model.NotificationHealthReport
import com.mahavtaar.panchanga.domain.model.NotificationRule
import com.mahavtaar.panchanga.domain.model.PanchangaSnapshot
import com.mahavtaar.panchanga.domain.model.ScheduledAlertItem
import com.mahavtaar.panchanga.domain.model.ScheduledAlertStatus
import com.mahavtaar.panchanga.domain.model.SwaraYogaState
import com.mahavtaar.panchanga.domain.model.TuneSourceType
import com.mahavtaar.panchanga.domain.model.UserPreferences
import com.mahavtaar.panchanga.domain.model.VedicAlertEventType
import com.mahavtaar.panchanga.domain.model.VoiceRecording
import com.mahavtaar.panchanga.domain.model.VoiceSourceType
import com.mahavtaar.panchanga.domain.repository.NotificationStudioRepository
import com.mahavtaar.panchanga.domain.repository.PanchangaRepository
import com.mahavtaar.panchanga.domain.repository.UserPreferencesRepository
import com.mahavtaar.panchanga.feature.settings.NotificationHealthCheckCard
import com.mahavtaar.panchanga.notifications.LiveRunningNotificationManager
import com.mahavtaar.panchanga.notifications.PanchangaNotificationScheduler
import com.mahavtaar.panchanga.notifications.VedicAlertAlarmReceiver
import com.mahavtaar.panchanga.notifications.VedicAnnouncementService
import com.mahavtaar.panchanga.ui.localization.EnglishStrings
import com.mahavtaar.panchanga.ui.theme.MahavtaarPanchangaTheme
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotificationAuditTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val engine = DrikPanchangaEngine()
    private val bhopal = CityLocation("Bhopal, IN", "IN", 23.2599, 77.4126, "Asia/Kolkata")
    private val amPmRegex = Regex("""\b(AM|PM)\b""", RegexOption.IGNORE_CASE)

    @Before
    fun setUp() {
        AgnihotraEventDeduplicator.clear()
    }

    @Test
    fun all29EventTypesSamplePreviewsTellCorrectParticularEvents() {
        assertEquals(30, VedicAlertEventType.entries.size)
        val nowMs = Instant.parse("2026-06-21T03:00:00Z").toEpochMilli()

        VedicAlertEventType.entries.forEach { eventType ->
            val rule = eventType.defaultRule().copy(isEnabled = true)
            val item = VedicAlertHorizonPlanner.buildSampleTestItem(
                rule = rule,
                nowMs = nowMs,
                timezone = bhopal.timezone
            )
            assertTrue("${eventType.name} missing titleEn", item.titleEn.isNotBlank())
            assertTrue("${eventType.name} missing titleHi", item.titleHi.isNotBlank())
            assertTrue("${eventType.name} missing bodyEn", item.bodyEn.isNotBlank())
            assertTrue("${eventType.name} missing bodyHi", item.bodyHi.isNotBlank())
            assertTrue("${eventType.name} missing speechEn", item.speechEn.isNotBlank())
            assertTrue("${eventType.name} missing speechHi", item.speechHi.isNotBlank())

            val combinedAll = "${item.titleEn} ${item.titleHi} ${item.bodyEn} ${item.bodyHi} ${item.speechEn} ${item.speechHi}"
            assertFalse("${eventType.name} leaked forbidden Surya Swara alias", combinedAll.contains("Surya Swara", ignoreCase = true))
            assertFalse("${eventType.name} leaked forbidden Chandra Swara alias", combinedAll.contains("Chandra Swara", ignoreCase = true))
            assertFalse("${eventType.name} leaked forbidden सूर्य स्वर alias", combinedAll.contains("सूर्य स्वर"))
            assertFalse("${eventType.name} leaked forbidden चन्द्र स्वर alias", combinedAll.contains("चन्द्र स्वर"))

            assertFalse("${eventType.name} speechEn leaked AM/PM clock time: ${item.speechEn}", amPmRegex.containsMatchIn(item.speechEn))
            assertFalse("${eventType.name} speechHi leaked AM/PM clock time: ${item.speechHi}", amPmRegex.containsMatchIn(item.speechHi))
        }

        // Verify VARA_TATTVA & TITHI_TATTVA speak their true Vara/Tithi identity (never generic Sun Hora)
        val varaItem = VedicAlertHorizonPlanner.buildSampleTestItem(
            VedicAlertEventType.VARA_TATTVA.defaultRule(),
            nowMs,
            bhopal.timezone
        )
        assertTrue(varaItem.titleEn.contains("Vara", ignoreCase = true))
        assertFalse(varaItem.titleEn.contains("Sun Hora", ignoreCase = true))
        assertTrue(varaItem.speechHi.contains("वार"))

        val tithiItem = VedicAlertHorizonPlanner.buildSampleTestItem(
            VedicAlertEventType.TITHI_TATTVA.defaultRule(),
            nowMs,
            bhopal.timezone
        )
        assertTrue(tithiItem.titleEn.contains("Tithi", ignoreCase = true))
        assertFalse(tithiItem.titleEn.contains("Sun Hora", ignoreCase = true))
        assertTrue(tithiItem.speechHi.contains("तिथि"))

        // Verify Solar/Lunar events use grammatical Hindi announcements (no "आरम्भ हो गया")
        listOf(
            VedicAlertEventType.SUNRISE to "सूर्योदय हो गया है",
            VedicAlertEventType.SUNSET to "सूर्यास्त हो गया है",
            VedicAlertEventType.MOONRISE to "चन्द्रोदय हो गया है",
            VedicAlertEventType.MOONSET to "चन्द्रास्त हो गया है"
        ).forEach { (type, expectedHindiPhrase) ->
            val sample = VedicAlertHorizonPlanner.buildSampleTestItem(type.defaultRule(), nowMs, bhopal.timezone)
            assertTrue("${type.name} Hindi speech mismatch: ${sample.speechHi}", sample.speechHi.contains(expectedHindiPhrase))
            assertFalse("${type.name} ungrammatical आरम्भ हो गया", sample.speechHi.contains("आरम्भ हो गया"))
        }

        // Verify ASCII & IAST Choghadiya Hindi translations
        assertEquals("अमृत", VedicHindiNames.choghadiyaHi("Amrita"))
        assertEquals("अमृत", VedicHindiNames.choghadiyaHi("Amṛta"))
        assertEquals("शुभ", VedicHindiNames.choghadiyaHi("Shubha"))
        assertEquals("शुभ", VedicHindiNames.choghadiyaHi("Śubha"))
        assertEquals("लाभ", VedicHindiNames.choghadiyaHi("Labha"))
        assertEquals("लाभ", VedicHindiNames.choghadiyaHi("Lābha"))
        assertEquals("चर", VedicHindiNames.choghadiyaHi("Chara"))
        assertEquals("चर", VedicHindiNames.choghadiyaHi("Cara"))
        assertEquals("काल", VedicHindiNames.choghadiyaHi("Kala"))
        assertEquals("काल", VedicHindiNames.choghadiyaHi("Kāla"))
        assertEquals("उद्वेग", VedicHindiNames.choghadiyaHi("Udvega"))
        assertEquals("रोग", VedicHindiNames.choghadiyaHi("Roga"))

        // Verify distinct Ekadashi and Major Festival Devanagari names
        assertEquals("निर्जला एकादशी", VedicHindiNames.observanceHi("ekadashi-3-11", "Nirjala Ekadashi"))
        assertEquals("श्री गणेश चतुर्थी", VedicHindiNames.observanceHi("chaturthi-6-4", "Ganesha Chaturthi"))
    }

    @Test
    fun realAstronomicalHorizonPlansFairlyWithoutQuotaStarvationOrRequestCodeCollision() {
        val date = LocalDate.of(2026, 6, 25) // Nirjala Ekadashi
        val days = listOf(date.minusDays(1), date, date.plusDays(1)).map { d ->
            val snap = engine.computePanchanga(bhopal, d, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
            snap to HoraEngine.resolveForSnapshot(snap, snap.sunriseMs + 1_000L)
        }
        val todaySnap = days[1].first
        val nowMs = todaySnap.sunriseMs - 3 * 3_600_000L
        val allRules = VedicAlertEventType.entries.map { it.defaultRule().copy(isEnabled = true) }
        val settings = AlertAudioSettings(masterEnabled = true, quietHoursEnabled = false)

        val planned = VedicAlertHorizonPlanner.planHorizon(
            snapshotsWithHoras = days,
            rules = allRules,
            audioSettings = settings,
            nowMs = nowMs,
            horizonHours = 36,
            agnihotraAlertsEnabled = true,
            agnihotraReminderMinutes = setOf(20, 15, 10, 5)
        )

        assertTrue("Expected planned alerts inside 96 slots, got ${planned.size}", planned.size in 40..96)
        assertEquals(
            "Every scheduled item must have a unique PendingIntent requestCode",
            planned.size,
            planned.map { it.requestCode }.toSet().size
        )
        assertEquals(
            "Every scheduled item must have a unique ID",
            planned.size,
            planned.map { it.id }.toSet().size
        )

        val scheduledTypes = planned.map { it.eventType }.toSet()
        listOf(
            VedicAlertEventType.SUNRISE,
            VedicAlertEventType.SUNSET,
            VedicAlertEventType.ABHIJIT_MUHURTA,
            VedicAlertEventType.RAHU_KALA,
            VedicAlertEventType.SWARA_SUNRISE_NADI,
            VedicAlertEventType.AGNIHOTRA_SUNRISE,
            VedicAlertEventType.AGNIHOTRA_SUNSET,
            VedicAlertEventType.HORA_SUB_TATTVA,
            VedicAlertEventType.PLANETARY_HORA
        ).forEach { expectedType ->
            assertTrue(
                "Fair quota allocation starved $expectedType! Scheduled types: $scheduledTypes",
                expectedType in scheduledTypes
            )
        }
    }

    @Test
    fun simultaneousEventsBothDeliverDistinctBannersAndQueueSequentiallyInService(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = shadowOf(context)
        shadowApp.clearStartedServices()

        val triggerMs = System.currentTimeMillis() + 60_000L
        val eventA = ScheduledAlertItem(
            id = "VRAT_OBSERVANCE_2026-06-25_obs_ekadashi-3-11_start",
            requestCode = 21_101,
            eventType = VedicAlertEventType.VRAT_OBSERVANCE,
            triggerTimeMs = triggerMs,
            eventStartTimeMs = triggerMs,
            isAdvanceWarning = false,
            leadTimeMinutes = 0,
            titleEn = "Vrat: Nirjala Ekadashi",
            titleHi = "व्रत: निर्जला एकादशी",
            bodyEn = "Ekadashi Vrat\nTime: 25 Jun, 05:35:00 AM",
            bodyHi = "निर्जला एकादशी व्रत\nसमय: 25 जून, 05:35:00 AM",
            speechEn = "Today is Nirjala Ekadashi Vrat.",
            speechHi = "आज निर्जला एकादशी व्रत है।",
            deliveryMode = AlertDeliveryMode.TUNE_AND_VOICE,
            tuneSource = TuneSourceType.BUILTIN_VEDIC,
            tuneUriOrId = BuiltinVedicTone.TEMPLE_GHANTI.id,
            voiceSource = VoiceSourceType.BUILTIN_TTS,
            voiceRecordingId = null
        )
        val eventB = eventA.copy(
            id = "VRAT_OBSERVANCE_2026-06-25_obs_pradosham_start",
            requestCode = 21_102,
            titleEn = "Vrat: Pradosha Vrat",
            titleHi = "व्रत: प्रदोष व्रत",
            speechEn = "Today is Pradosha Vrat.",
            speechHi = "आज प्रदोष व्रत है।"
        )

        val itemsById = mutableMapOf(eventA.id to eventA, eventB.id to eventB)
        val studioRepo = mockk<NotificationStudioRepository>(relaxed = true)
        coEvery { studioRepo.getScheduledAlertById(any()) } answers { itemsById[firstArg()] }
        coEvery { studioRepo.markAlertStatus(any(), any(), any()) } answers {
            val id = firstArg<String>()
            itemsById[id]?.let { itemsById[id] = it.copy(status = secondArg()) }
        }
        coEvery { studioRepo.getAudioSettings() } returns AlertAudioSettings(
            masterEnabled = true,
            quietHoursEnabled = false,
            respectSilentAndDnd = false
        )
        coEvery { studioRepo.getAllRules() } returns emptyList()
        every { studioRepo.observeScheduledAlerts() } returns flowOf(itemsById.values.toList())

        val prefsRepo = mockk<UserPreferencesRepository>(relaxed = true)
        every { prefsRepo.preferences } returns flowOf(UserPreferences(selectedLocation = bhopal, language = AppLanguage.ENGLISH))

        val audioController = mockk<VedicVoiceAudioController>(relaxed = true)
        every { audioController.isDeviceInDndInterruptionMode() } returns false
        every { audioController.shouldSuppressForDeviceAudioState(any(), any()) } returns false

        val scheduler = mockk<PanchangaNotificationScheduler>(relaxed = true)
        every { scheduler.postLocalizedNotification(any(), any(), any(), any(), any(), any()) } just runs

        val receiver = VedicAlertAlarmReceiver().apply {
            this.preferencesRepository = prefsRepo
            this.notificationStudioRepository = studioRepo
            this.audioController = audioController
            this.notificationScheduler = scheduler
        }

        // Fire both simultaneous broadcasts back-to-back
        receiver.handleReceive(
            context,
            Intent("com.mahavtaar.panchanga.ACTION_VEDIC_ALERT").putExtra(PanchangaNotificationScheduler.EXTRA_ALERT_ID, eventA.id)
        )
        receiver.handleReceive(
            context,
            Intent("com.mahavtaar.panchanga.ACTION_VEDIC_ALERT").putExtra(PanchangaNotificationScheduler.EXTRA_ALERT_ID, eventB.id)
        )

        val startedIntents = mutableListOf<Intent>()
        repeat(30) {
            shadowOf(Looper.getMainLooper()).idle()
            while (true) {
                val next = shadowApp.nextStartedService ?: break
                startedIntents += next
            }
            if (startedIntents.size >= 2) return@repeat
            delay(25L)
        }

        // BOTH distinct banners and BOTH TTS FGS intents must have been dispatched!
        verify(exactly = 1) { scheduler.postLocalizedNotification(21_101, "Vrat: Nirjala Ekadashi", any(), any(), any(), any()) }
        verify(exactly = 1) { scheduler.postLocalizedNotification(21_102, "Vrat: Pradosha Vrat", any(), any(), any(), any()) }
        assertEquals(2, startedIntents.size)

        // Now verify VedicAnnouncementService uses transient FGS_NOTIFICATION_ID (preserving banners) and plays both sequentially
        val realScheduler = PanchangaNotificationScheduler(
            context = context,
            preferencesRepository = prefsRepo,
            panchangaRepository = mockk(relaxed = true),
            notificationStudioRepository = studioRepo,
            audioController = audioController,
            liveRunningNotificationManager = mockk(relaxed = true)
        )
        val playOrder = mutableListOf<String>()
        val inFlight = java.util.concurrent.atomic.AtomicInteger(0)
        var maxConcurrent = 0
        coEvery {
            audioController.playFullAlertSequence(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any())
        } coAnswers {
            val active = inFlight.incrementAndGet()
            if (active > maxConcurrent) maxConcurrent = active
            val spoken = arg<String>(5)
            delay(40L)
            playOrder += spoken
            inFlight.decrementAndGet()
        }

        val orderedIntents = startedIntents.sortedBy {
            it.getIntExtra(VedicAnnouncementService.EXTRA_NOTIFICATION_ID, 0)
        }
        val serviceController = Robolectric.buildService(VedicAnnouncementService::class.java).create()
        val service = serviceController.get().apply {
            this.audioController = audioController
            this.notificationStudioRepository = studioRepo
            this.preferencesRepository = prefsRepo
            this.notificationScheduler = realScheduler
        }
        service.onStartCommand(orderedIntents[0], 0, 1)
        service.onStartCommand(orderedIntents[1], 0, 2)

        repeat(40) {
            shadowOf(Looper.getMainLooper()).idle()
            if (playOrder.size == 2) return@repeat
            delay(25L)
        }
        assertEquals(1, maxConcurrent)
        assertEquals(
            listOf("Today is Nirjala Ekadashi Vrat.", "Today is Pradosha Vrat."),
            playOrder
        )
        // Individual notification IDs 21101 / 21102 must differ from transient FGS_NOTIFICATION_ID 44960
        assertFalse(VedicAnnouncementService.FGS_NOTIFICATION_ID in setOf(21_101, 21_102))
        serviceController.destroy()
    }

    @Test
    fun runningNowRespectsMasterOffForChimeAndResolvesPreSunriseTithiEndTime(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val date = LocalDate.of(2026, 6, 21)
        val yesterdaySnap = engine.computePanchanga(bhopal, date.minusDays(1), MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
        val todaySnap = engine.computePanchanga(bhopal, date, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)

        // Simulate yesterday pre-sunrise scenario where active Tithi had null endTimeMs in yesterdaySnapshot,
        // while todaySnapshot carries the actual continuation endTimeMs for that same Tithi number.
        val carriedTithi = yesterdaySnap.tithi.last().copy(endTimeMs = null)
        val matchingTodayEndMs = todaySnap.sunriseMs + 3 * 3_600_000L
        val patchedYesterday = yesterdaySnap.copy(tithi = listOf(carriedTithi))
        val patchedToday = todaySnap.copy(
            tithi = listOf(
                todaySnap.tithi.first().copy(
                    number = carriedTithi.number,
                    name = carriedTithi.name,
                    startTimeMs = yesterdaySnap.sunriseMs,
                    endTimeMs = matchingTodayEndMs
                )
            )
        )
        val preSunriseMs = patchedToday.sunriseMs - 45 * 60_000L
        val content = RunningNowNotificationBuilder.build(
            todaySnapshot = patchedToday,
            yesterdaySnapshot = patchedYesterday,
            nowMs = preSunriseMs,
            language = AppLanguage.ENGLISH
        )
        val expectedEndStr = TimeFormatters.formatLocalizedDateTimeWithSeconds(matchingTodayEndMs, bhopal.timezone, false)
        assertTrue(
            "Pre-sunrise Tithi endTime should resolve from todaySnapshot ($expectedEndStr), got: ${content.expandedBigText}",
            content.expandedBigText.contains(expectedEndStr)
        )

        // Master OFF must suppress Running Now Sub-Tattva soft chime even if previousKey differed
        val audioSettings = AlertAudioSettings(
            masterEnabled = false,
            persistentRunningNotificationEnabled = true,
            quietHoursEnabled = false
        )
        val studioRepo = object : NotificationStudioRepository {
            var lastKey = "different_previous_tattva_key"
            override fun observeRules(): Flow<List<NotificationRule>> = flowOf(emptyList())
            override suspend fun getAllRules(): List<NotificationRule> = emptyList()
            override suspend fun getRule(eventType: VedicAlertEventType): NotificationRule = eventType.defaultRule()
            override suspend fun saveRule(rule: NotificationRule) = Unit
            override suspend fun setEventEnabled(eventType: VedicAlertEventType, enabled: Boolean) = Unit
            override fun observeVoiceRecordings(): Flow<List<VoiceRecording>> = flowOf(emptyList())
            override suspend fun getVoiceRecording(id: String): VoiceRecording? = null
            override suspend fun saveVoiceRecording(recording: VoiceRecording) = Unit
            override suspend fun renameVoiceRecording(id: String, newName: String) = Unit
            override suspend fun deleteVoiceRecording(id: String) = Unit
            override fun observeAudioSettings(): Flow<AlertAudioSettings> = flowOf(audioSettings)
            override suspend fun getAudioSettings(): AlertAudioSettings = audioSettings
            override suspend fun updateAudioSettings(settings: AlertAudioSettings) = Unit
            override suspend fun getLastRunningTattvaKey(): String = lastKey
            override suspend fun setLastRunningTattvaKey(key: String) { lastKey = key }
            override fun observeScheduledAlerts(): Flow<List<ScheduledAlertItem>> = flowOf(emptyList())
            override fun observeRecentHistory(): Flow<List<ScheduledAlertItem>> = flowOf(emptyList())
            override suspend fun getScheduledAlertById(id: String): ScheduledAlertItem? = null
            override suspend fun replaceScheduledAlerts(alerts: List<ScheduledAlertItem>) = Unit
            override suspend fun markAlertStatus(id: String, status: ScheduledAlertStatus, timestampMs: Long) = Unit
            override suspend fun resetNotificationDefaults() = Unit
        }
        val prefsRepo = mockk<UserPreferencesRepository>(relaxed = true)
        every { prefsRepo.preferences } returns flowOf(UserPreferences(selectedLocation = bhopal))
        val panchangaRepo = object : PanchangaRepository {
            override suspend fun getDailyPanchanga(location: CityLocation, date: LocalDate, monthSystem: MonthSystem, ayanamsha: CoordinateSelection, includeExtendedTransits: Boolean) = todaySnap
            override suspend fun getMonthlyCalendar(location: CityLocation, year: Int, month: Int, monthSystem: MonthSystem, ayanamsha: CoordinateSelection): List<MonthlyCalendarDay> = emptyList()
            override fun computeDailyHoras(snapshot: PanchangaSnapshot, nowMs: Long): DailyHoras = HoraEngine.resolveForSnapshot(snapshot, nowMs)
            override fun computeLiveSwaraYoga(snapshot: PanchangaSnapshot, nowMs: Long): SwaraYogaState = mockk(relaxed = true)
            override suspend fun clearExpiredCache() = Unit
        }
        val audioController = mockk<VedicVoiceAudioController>(relaxed = true)

        val liveManager = LiveRunningNotificationManager(
            context = context,
            preferencesRepository = prefsRepo,
            panchangaRepository = panchangaRepo,
            notificationStudioRepository = studioRepo,
            audioController = audioController
        )
        liveManager.sync(allowChimeOnTattvaChange = true)
        coVerify(exactly = 0) { audioController.playSoftChimeIfAllowed(any()) }
    }

    @Test
    fun quietHoursSuppressionAndSchedulerHealthCheckDiagnoseAccurately(): Unit = runBlocking {
        val date = LocalDate.of(2026, 6, 21)
        val snap = engine.computePanchanga(bhopal, date, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
        val horas = HoraEngine.resolveForSnapshot(snap, snap.sunriseMs + 1_000L)

        // Quiet Hours 22:00..06:00 completely swallow Brahma Muhurta (~04:06..04:54) & Sunrise (~05:34)
        val rules = listOf(
            VedicAlertEventType.BRAHMA_MUHURTA.defaultRule().copy(isEnabled = true),
            VedicAlertEventType.ABHIJIT_MUHURTA.defaultRule().copy(isEnabled = true)
        )
        val quietAudio = AlertAudioSettings(
            masterEnabled = true,
            quietHoursEnabled = true,
            quietStartMinuteOfDay = 22 * 60,
            quietEndMinuteOfDay = 6 * 60
        )
        val suppressed = VedicAlertHorizonPlanner.findRulesSuppressedByQuietHours(
            snapshotsWithHoras = listOf(snap to horas),
            rules = rules,
            audioSettings = quietAudio,
            nowMs = snap.sunriseMs - 4 * 3_600_000L,
            horizonHours = 24
        )
        assertTrue("Expected BRAHMA_MUHURTA to be detected as Quiet Hours suppressed", VedicAlertEventType.BRAHMA_MUHURTA in suppressed)
        assertFalse("ABHIJIT_MUHURTA occurs around noon and must not be suppressed", VedicAlertEventType.ABHIJIT_MUHURTA in suppressed)

        // Full scheduler runHealthCheck verification
        val context = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val studioRepo = mockk<NotificationStudioRepository>(relaxed = true)
        coEvery { studioRepo.getAudioSettings() } returns quietAudio
        coEvery { studioRepo.getAllRules() } returns rules
        every { studioRepo.observeScheduledAlerts() } returns flowOf(emptyList())

        val prefsRepo = mockk<UserPreferencesRepository>(relaxed = true)
        every { prefsRepo.preferences } returns flowOf(UserPreferences(selectedLocation = bhopal))
        val panchangaRepo = object : PanchangaRepository {
            override suspend fun getDailyPanchanga(location: CityLocation, date: LocalDate, monthSystem: MonthSystem, ayanamsha: CoordinateSelection, includeExtendedTransits: Boolean) =
                engine.computePanchanga(location, date, monthSystem, ayanamsha, includeExtendedTransits)
            override suspend fun getMonthlyCalendar(location: CityLocation, year: Int, month: Int, monthSystem: MonthSystem, ayanamsha: CoordinateSelection): List<MonthlyCalendarDay> = emptyList()
            override fun computeDailyHoras(snapshot: PanchangaSnapshot, nowMs: Long) = HoraEngine.resolveForSnapshot(snapshot, nowMs)
            override fun computeLiveSwaraYoga(snapshot: PanchangaSnapshot, nowMs: Long) = mockk<SwaraYogaState>(relaxed = true)
            override suspend fun clearExpiredCache() = Unit
        }
        val audioController = mockk<VedicVoiceAudioController>(relaxed = true)
        coEvery { audioController.inspectTtsHealth() } returns VedicVoiceAudioController.TtsHealthStatus(
            initialized = true,
            hindiAvailable = true,
            englishAvailable = true
        )
        every { audioController.shouldSuppressForDeviceAudioState(any(), any()) } returns false

        val liveManager = mockk<LiveRunningNotificationManager>(relaxed = true)
        every { liveManager.isChannelEnabled() } returns true

        val scheduler = PanchangaNotificationScheduler(
            context = context,
            preferencesRepository = prefsRepo,
            panchangaRepository = panchangaRepo,
            notificationStudioRepository = studioRepo,
            audioController = audioController,
            liveRunningNotificationManager = liveManager
        )
        val report = scheduler.runHealthCheck()
        assertEquals(HealthCheckLevel.CRITICAL, report.overallLevel) // Empty queue while rules enabled
        assertTrue(report.ttsHindiAvailable)
        assertTrue(report.ttsEnglishAvailable)
        assertTrue(report.checks.any { it.id == "scheduled_queue" && it.actionType == HealthActionType.RESCHEDULE_ALERTS })
    }

    @Test
    fun notificationHealthCheckCardRendersReportAndTriggersActions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        @Suppress("DEPRECATION")
        shadowOf(context.packageManager).addActivityIfNotPresent(
            ComponentName(context, ComponentActivity::class.java)
        )
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()

        val report = NotificationHealthReport(
            overallLevel = HealthCheckLevel.CRITICAL,
            checks = listOf(
                NotificationHealthCheckItem(
                    id = "master_toggle",
                    titleEn = "Master Alerts Turned Off",
                    titleHi = "मास्टर अलर्ट बंद हैं",
                    detailEn = "Enable Master Alerts to resume Vedic notifications.",
                    detailHi = "अलर्ट चालू करने के लिए मास्टर चालू करें।",
                    level = HealthCheckLevel.CRITICAL,
                    actionType = HealthActionType.ENABLE_MASTER_ALERTS,
                    actionLabelEn = "Turn On Master",
                    actionLabelHi = "मास्टर चालू करें"
                ),
                NotificationHealthCheckItem(
                    id = "tts_engine",
                    titleEn = "Bilingual Voice & Vedic Tunes Ready",
                    titleHi = "द्विभाषी वॉयस व वैदिक ट्यून तैयार",
                    detailEn = "Hindi & English TTS ready.",
                    detailHi = "हिन्दी व अंग्रेज़ी TTS तैयार।",
                    level = HealthCheckLevel.PASS
                )
            ),
            scheduledCount = 0,
            distinctScheduledTypesCount = 0
        )

        var runCheckClicked = 0
        val triggeredActions = mutableListOf<HealthActionType>()

        activity.setContent {
            MahavtaarPanchangaTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    NotificationHealthCheckCard(
                        report = report,
                        isRunning = false,
                        isHindi = false,
                        strings = EnglishStrings,
                        onRunCheck = { runCheckClicked++ },
                        onAction = { triggeredActions += it }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notif_health_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(EnglishStrings.notifHealthStatusBlocked).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("notif_health_action_master_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("notif_health_run_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(HealthActionType.ENABLE_MASTER_ALERTS), triggeredActions)
        assertEquals(1, runCheckClicked)
    }

    @Test
    fun headsUpAlertBannerChannelAndNotificationAreNotSilent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val nm = context.getSystemService(NotificationManager::class.java)
        val prefsRepo = mockk<UserPreferencesRepository>(relaxed = true)
        val panchangaRepo = mockk<PanchangaRepository>(relaxed = true)
        val studioRepo = mockk<NotificationStudioRepository>(relaxed = true)
        val voiceController = mockk<VedicVoiceAudioController>(relaxed = true)
        val liveManager = mockk<LiveRunningNotificationManager>(relaxed = true)

        val scheduler = PanchangaNotificationScheduler(
            context = context,
            preferencesRepository = prefsRepo,
            panchangaRepository = panchangaRepo,
            notificationStudioRepository = studioRepo,
            audioController = voiceController,
            liveRunningNotificationManager = liveManager
        )

        scheduler.ensureChannelExists()

        val alertChannel = nm.getNotificationChannel(PanchangaNotificationScheduler.CHANNEL_ID)
        assertNotNull("Heads-up alert channel must exist", alertChannel)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, alertChannel.importance)
        assertTrue("Heads-up alert channel must enable vibration", alertChannel.shouldVibrate())
        assertNotNull("Heads-up alert channel must have a sound URI so Android pops banners", alertChannel.sound)

        val serviceChannel = nm.getNotificationChannel(PanchangaNotificationScheduler.CHANNEL_ID_SERVICE)
        assertNotNull("Background announcement service channel must exist", serviceChannel)
        assertEquals(NotificationManager.IMPORTANCE_LOW, serviceChannel.importance)

        val alertNotif = scheduler.buildAlertNotification(
            notificationId = 9001,
            title = "Sunrise Swara",
            body = "Pingala Nadi active now"
        )
        assertEquals(PanchangaNotificationScheduler.CHANNEL_ID, alertNotif.channelId)
        assertEquals(
            "Heads-up alert must never be marked silent (GROUP_ALERT_SUMMARY)",
            androidx.core.app.NotificationCompat.GROUP_ALERT_ALL,
            androidx.core.app.NotificationCompat.getGroupAlertBehavior(alertNotif)
        )
        assertEquals(
            "Heads-up alert must not suppress repeat alerts",
            0,
            alertNotif.flags and android.app.Notification.FLAG_ONLY_ALERT_ONCE
        )

        val fgNotif = scheduler.buildAnnouncementForegroundNotification("Sunrise Swara")
        assertEquals(PanchangaNotificationScheduler.CHANNEL_ID_SERVICE, fgNotif.channelId)
    }
}
