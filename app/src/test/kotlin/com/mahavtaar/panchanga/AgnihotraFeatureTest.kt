package com.mahavtaar.panchanga

import android.app.Activity
import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.test.core.app.ApplicationProvider
import com.mahavtaar.panchanga.astronomy.DrikPanchangaEngine
import com.mahavtaar.panchanga.astronomy.HoraEngine
import com.mahavtaar.panchanga.data.audio.VedicVoiceAudioController
import com.mahavtaar.panchanga.data.notifications.VedicAlertHorizonPlanner
import com.mahavtaar.panchanga.data.session.PanchangaSessionHolder
import com.mahavtaar.panchanga.domain.model.AgnihotraCountdownCalculator
import com.mahavtaar.panchanga.domain.model.AgnihotraEventDeduplicator
import com.mahavtaar.panchanga.domain.model.AgnihotraMantraCatalog
import com.mahavtaar.panchanga.domain.model.AgnihotraPhase
import com.mahavtaar.panchanga.domain.model.AgnihotraSession
import com.mahavtaar.panchanga.domain.model.AlertAudioSettings
import com.mahavtaar.panchanga.domain.model.AlertDeliveryMode
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.CityLocation
import com.mahavtaar.panchanga.domain.model.CoordinateSelection
import com.mahavtaar.panchanga.domain.model.DailyHoras
import com.mahavtaar.panchanga.domain.model.MonthSystem
import com.mahavtaar.panchanga.domain.model.MonthlyCalendarDay
import com.mahavtaar.panchanga.domain.model.PanchangaSnapshot
import com.mahavtaar.panchanga.domain.model.ScheduledAlertItem
import com.mahavtaar.panchanga.domain.model.ScheduledAlertStatus
import com.mahavtaar.panchanga.domain.model.SwaraYogaState
import com.mahavtaar.panchanga.domain.model.UserPreferences
import com.mahavtaar.panchanga.domain.model.VedicAlertEventType
import com.mahavtaar.panchanga.domain.notifications.AlertEnginePort
import com.mahavtaar.panchanga.domain.repository.NotificationStudioRepository
import com.mahavtaar.panchanga.domain.repository.PanchangaRepository
import com.mahavtaar.panchanga.domain.repository.UserPreferencesRepository
import com.mahavtaar.panchanga.feature.daily.AgnihotraKeepScreenOnEffect
import com.mahavtaar.panchanga.feature.daily.AgnihotraViewModel
import com.mahavtaar.panchanga.notifications.LiveRunningNotificationManager
import com.mahavtaar.panchanga.notifications.PanchangaNotificationScheduler
import com.mahavtaar.panchanga.notifications.VedicAlertAlarmReceiver
import com.mahavtaar.panchanga.notifications.VedicAnnouncementService
import com.mahavtaar.panchanga.notifications.VedicBootReceiver
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AgnihotraFeatureTest {

    private val engine = DrikPanchangaEngine()
    private val bhopal = CityLocation("Bhopal, IN", "IN", 23.2599, 77.4126, "Asia/Kolkata")
    private val newYork = CityLocation("New York, US", "US", 40.7128, -74.0060, "America/New_York")

    @Before
    fun setUp() {
        AgnihotraEventDeduplicator.clear()
    }

    // 1. Sunrise & Sunset astronomical calculation accuracy
    @Test
    fun sunriseAndSunsetCalculationMatchesAstronomicalExpectationsAcrossLocations() {
        val date = LocalDate.of(2026, 6, 21)
        val bhopalSnap = engine.computePanchanga(bhopal, date, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
        val nySnap = engine.computePanchanga(newYork, date, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)

        val bhopalZone = ZoneId.of("Asia/Kolkata")
        val bhopalRise = Instant.ofEpochMilli(bhopalSnap.sunriseMs).atZone(bhopalZone)
        val bhopalSet = Instant.ofEpochMilli(bhopalSnap.sunsetMs).atZone(bhopalZone)
        // June solstice sunrise in Bhopal is ~05:34 IST, sunset ~19:10 IST
        assertEquals(5, bhopalRise.hour)
        assertTrue("Bhopal sunrise minute=${bhopalRise.minute}", bhopalRise.minute in 25..45)
        assertEquals(19, bhopalSet.hour)
        assertTrue("Bhopal sunset minute=${bhopalSet.minute}", bhopalSet.minute in 0..25)
        assertTrue(bhopalSnap.sunsetMs > bhopalSnap.sunriseMs)
        assertTrue(bhopalSnap.nextSunriseMs > bhopalSnap.sunsetMs)

        val nyZone = ZoneId.of("America/New_York")
        val nyRise = Instant.ofEpochMilli(nySnap.sunriseMs).atZone(nyZone)
        val nySet = Instant.ofEpochMilli(nySnap.sunsetMs).atZone(nyZone)
        // June solstice sunrise in New York (EDT) is ~05:25, sunset ~20:30
        assertEquals(5, nyRise.hour)
        assertTrue("NY sunrise minute=${nyRise.minute}", nyRise.minute in 15..35)
        assertEquals(20, nySet.hour)
        assertTrue("NY sunset minute=${nySet.minute}", nySet.minute in 20..40)
        assertNotEquals(bhopalSnap.sunriseMs, nySnap.sunriseMs)
    }

    // 2. Countdown accuracy (targetTimestamp - currentTimestamp), active offering window & tomorrow rollover
    @Test
    fun countdownUsesTargetMinusCurrentDisplaysOfferingBrieflyThenRollsToTomorrow() {
        val today = LocalDate.of(2026, 6, 21)
        val todaySnap = engine.computePanchanga(bhopal, today, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
        val tomorrowSnap = engine.computePanchanga(bhopal, today.plusDays(1), MonthSystem.AMANTA, CoordinateSelection.CITRA, false)

        // 01:02:03 before sunrise
        val beforeSunriseMs = todaySnap.sunriseMs - (1 * 3600L + 2 * 60L + 3L) * 1_000L
        val (riseBefore, setBefore) = AgnihotraCountdownCalculator.evaluateCards(todaySnap, tomorrowSnap, beforeSunriseMs)
        assertEquals("01:02:03", riseBefore.countdownHms)
        assertEquals(AgnihotraPhase.UPCOMING, riseBefore.phase)
        assertTrue(riseBefore.isNextUp)
        assertFalse(setBefore.isNextUp)

        // Exact 00:00:00 at sunrise -> morning offering status banner active
        val (riseExact, _) = AgnihotraCountdownCalculator.evaluateCards(todaySnap, tomorrowSnap, todaySnap.sunriseMs)
        assertEquals("00:00:00", riseExact.countdownHms)
        assertEquals(AgnihotraPhase.OFFERING_ACTIVE, riseExact.phase)
        assertEquals("सुबह अग्निहोत्र का समय – आहुति दें", riseExact.offeringBannerHi)
        assertTrue(riseExact.isNextUp)

        // After 3-minute offering window -> sunrise card rolls to tomorrow while sunset becomes Next
        val afterWindowMs = todaySnap.sunriseMs + AgnihotraMantraCatalog.OFFERING_ACTIVE_WINDOW_MS + 5_000L
        val (riseRolled, setNext) = AgnihotraCountdownCalculator.evaluateCards(todaySnap, tomorrowSnap, afterWindowMs)
        assertEquals(AgnihotraPhase.ROLLED_TO_TOMORROW, riseRolled.phase)
        assertEquals(tomorrowSnap.sunriseMs, riseRolled.activeTargetTimeMs)
        assertEquals(
            AgnihotraCountdownCalculator.formatCountdownHms(tomorrowSnap.sunriseMs - afterWindowMs),
            riseRolled.countdownHms
        )
        assertFalse(riseRolled.isNextUp)
        assertTrue(setNext.isNextUp)

        // Exact 00:00:00 at sunset -> evening offering status banner active
        val (_, setExact) = AgnihotraCountdownCalculator.evaluateCards(todaySnap, tomorrowSnap, todaySnap.sunsetMs)
        assertEquals("00:00:00", setExact.countdownHms)
        assertEquals(AgnihotraPhase.OFFERING_ACTIVE, setExact.phase)
        assertEquals("सायंकाल अग्निहोत्र का समय – आहुति दें", setExact.offeringBannerHi)
        assertTrue(setExact.isNextUp)

        // After sunset offering window -> sunset rolls to tomorrow's sunset
        val afterSunsetWindowMs = todaySnap.sunsetMs + AgnihotraMantraCatalog.OFFERING_ACTIVE_WINDOW_MS + 10_000L
        val (_, setRolled) = AgnihotraCountdownCalculator.evaluateCards(todaySnap, tomorrowSnap, afterSunsetWindowMs)
        assertEquals(AgnihotraPhase.ROLLED_TO_TOMORROW, setRolled.phase)
        assertEquals(tomorrowSnap.sunsetMs, setRolled.activeTargetTimeMs)
    }

    // 3. Verified mantra sequences and dynamic pre-Agnihotra reminder TTS text
    @Test
    fun mantraSequencesAndPreReminderAnnouncementsMatchVerifiedTextsExactly() {
        assertEquals(
            listOf(
                "सूर्याय स्वाहा।",
                "सूर्याय इदं न मम॥",
                "प्रजापतये स्वाहा।",
                "प्रजापतये इदं न मम॥"
            ),
            AgnihotraMantraCatalog.orderedMantras(AgnihotraSession.SUNRISE)
        )
        assertEquals(
            listOf(
                "अग्नये स्वाहा।",
                "अग्नये इदं न मम॥",
                "प्रजापतये स्वाहा।",
                "प्रजापतये इदं न मम॥"
            ),
            AgnihotraMantraCatalog.orderedMantras(AgnihotraSession.SUNSET)
        )

        // Encoded sequential speech preserves exact order with offering divider and no extra mantras
        val sunriseEncoded = AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNRISE)
        assertEquals(
            "सूर्याय स्वाहा।\nसूर्याय इदं न मम॥\n---\nप्रजापतये स्वाहा।\nप्रजापतये इदं न मम॥",
            sunriseEncoded
        )
        val sunsetEncoded = AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNSET)
        assertEquals(
            "अग्नये स्वाहा।\nअग्नये इदं न मम॥\n---\nप्रजापतये स्वाहा।\nप्रजापतये इदं न मम॥",
            sunsetEncoded
        )
        assertTrue(AgnihotraMantraCatalog.isAgnihotraMantraSequence(sunriseEncoded))
        assertTrue(AgnihotraMantraCatalog.isAgnihotraMantraSequence(sunsetEncoded))
        assertEquals(2_000L, AgnihotraMantraCatalog.MANTRA_LINE_PAUSE_MS)
        assertEquals("सूर्याय स्वा-हा।", AgnihotraMantraCatalog.formatForSanskritTts("सूर्याय स्वाहा।"))
        assertEquals("सूर्याय इदं न मम॥", AgnihotraMantraCatalog.formatForSanskritTts("सूर्याय इदं न मम॥"))

        // Dynamic pre-reminder announcements for 20, 15, 10, 5 minutes
        listOf(20, 15, 10, 5).forEach { min ->
            assertEquals(
                "अग्निहोत्र में $min मिनट शेष हैं। अग्निहोत्र का समय होने वाला है। कृपया आहुति की तैयारी करें।",
                AgnihotraMantraCatalog.preReminderSpeechHi(min)
            )
            // Must not contain any additional preparatory mantras
            assertFalse(AgnihotraMantraCatalog.preReminderSpeechHi(min).contains("स्वाहा"))
        }
    }

    // 4. Multi-select pre-reminder timing (20, 15, 10, 5m) for both sunrise & sunset + Quiet Hours respect
    @Test
    fun horizonPlannerSchedulesMultiSelectRemindersAndExactEventsRespectingQuietHours() {
        val date = LocalDate.of(2026, 6, 21)
        val snap = engine.computePanchanga(bhopal, date, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
        val horas = HoraEngine.resolveForSnapshot(snap, snap.sunriseMs + 1_000L)

        val settingsNoQuiet = AlertAudioSettings(masterEnabled = true, quietHoursEnabled = false)
        val planned = VedicAlertHorizonPlanner.planHorizon(
            snapshotsWithHoras = listOf(snap to horas),
            rules = emptyList(),
            audioSettings = settingsNoQuiet,
            nowMs = snap.sunriseMs - 60L * 60_000L,
            horizonHours = 24,
            agnihotraAlertsEnabled = true,
            agnihotraReminderMinutes = setOf(20, 15, 10, 5)
        )

        val sunriseItems = planned.filter { it.eventType == VedicAlertEventType.AGNIHOTRA_SUNRISE }
        val sunsetItems = planned.filter { it.eventType == VedicAlertEventType.AGNIHOTRA_SUNSET }

        // 4 pre-reminders + 1 exact offering = 5 alerts for sunrise AND 5 alerts for sunset
        assertEquals(5, sunriseItems.size)
        assertEquals(5, sunsetItems.size)

        listOf(20, 15, 10, 5).forEach { min ->
            val risePre = sunriseItems.firstOrNull { it.isAdvanceWarning && it.leadTimeMinutes == min }
            assertNotNull("Missing sunrise ${min}m reminder", risePre)
            assertEquals(snap.sunriseMs - min * 60_000L, risePre!!.triggerTimeMs)
            assertEquals(AgnihotraMantraCatalog.preReminderSpeechHi(min), risePre.speechHi)

            val setPre = sunsetItems.firstOrNull { it.isAdvanceWarning && it.leadTimeMinutes == min }
            assertNotNull("Missing sunset ${min}m reminder", setPre)
            assertEquals(snap.sunsetMs - min * 60_000L, setPre!!.triggerTimeMs)
            assertEquals(AgnihotraMantraCatalog.preReminderSpeechHi(min), setPre.speechHi)
        }

        val riseExact = sunriseItems.first { !it.isAdvanceWarning }
        assertEquals(snap.sunriseMs, riseExact.triggerTimeMs)
        assertEquals(AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNRISE), riseExact.speechHi)

        val setExact = sunsetItems.first { !it.isAdvanceWarning }
        assertEquals(snap.sunsetMs, setExact.triggerTimeMs)
        assertEquals(AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNSET), setExact.speechHi)

        // Quiet Hours active during sunrise (04:00 to 07:00) suppresses sunrise alerts while preserving sunset
        val settingsQuietMorning = AlertAudioSettings(
            masterEnabled = true,
            quietHoursEnabled = true,
            quietStartMinuteOfDay = 4 * 60,
            quietEndMinuteOfDay = 7 * 60
        )
        val plannedWithQuiet = VedicAlertHorizonPlanner.planHorizon(
            snapshotsWithHoras = listOf(snap to horas),
            rules = emptyList(),
            audioSettings = settingsQuietMorning,
            nowMs = snap.sunriseMs - 60L * 60_000L,
            horizonHours = 24,
            agnihotraAlertsEnabled = true,
            agnihotraReminderMinutes = setOf(20, 15, 10, 5)
        )
        assertTrue(plannedWithQuiet.none { it.eventType == VedicAlertEventType.AGNIHOTRA_SUNRISE })
        assertEquals(5, plannedWithQuiet.count { it.eventType == VedicAlertEventType.AGNIHOTRA_SUNSET })
    }

    // 5. Notification delivery, Hindi TTS handoff, and strict duplicate prevention (Receiver + Foreground)
    @Test
    fun alarmReceiverPostsNotificationForcesHindiTtsAndPreventsDuplicates() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = shadowOf(context)
        shadowApp.clearStartedServices()

        val date = LocalDate.of(2026, 6, 21)
        val snap = engine.computePanchanga(bhopal, date, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
        val canonicalId = AgnihotraMantraCatalog.canonicalEventKey(AgnihotraSession.SUNRISE, snap.dateIso, 0)
        val item = ScheduledAlertItem(
            id = canonicalId,
            requestCode = 77_001,
            eventType = VedicAlertEventType.AGNIHOTRA_SUNRISE,
            triggerTimeMs = snap.sunriseMs,
            eventStartTimeMs = snap.sunriseMs,
            isAdvanceWarning = false,
            leadTimeMinutes = 0,
            titleEn = "Morning Agnihotra (Sunrise)",
            titleHi = "प्रातः अग्निहोत्र (सूर्योदय)",
            bodyEn = "${AgnihotraMantraCatalog.SUNRISE_OFFERING_BANNER_HI}\nTime: 05:34:00 AM",
            bodyHi = "${AgnihotraMantraCatalog.SUNRISE_OFFERING_BANNER_HI}\nसमय: 05:34:00 AM",
            speechEn = AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNRISE),
            speechHi = AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNRISE),
            deliveryMode = AlertDeliveryMode.VOICE_ONLY,
            tuneSource = com.mahavtaar.panchanga.domain.model.TuneSourceType.BUILTIN_VEDIC,
            tuneUriOrId = com.mahavtaar.panchanga.domain.model.BuiltinVedicTone.SHANKH_RESONANCE.id,
            voiceSource = com.mahavtaar.panchanga.domain.model.VoiceSourceType.BUILTIN_TTS,
            voiceRecordingId = null,
            status = ScheduledAlertStatus.SCHEDULED
        )

        var currentItem = item
        val studioRepo = mockk<NotificationStudioRepository>(relaxed = true)
        coEvery { studioRepo.getScheduledAlertById(canonicalId) } answers { currentItem }
        coEvery { studioRepo.markAlertStatus(canonicalId, any(), any()) } answers {
            currentItem = currentItem.copy(status = secondArg())
        }
        coEvery { studioRepo.getAudioSettings() } returns AlertAudioSettings(
            masterEnabled = true,
            quietHoursEnabled = false,
            respectSilentAndDnd = false
        )

        val prefsRepo = mockk<UserPreferencesRepository>(relaxed = true)
        // App UI is set to ENGLISH, yet Agnihotra mantras MUST still speak in HINDI locale!
        every { prefsRepo.preferences } returns flowOf(
            UserPreferences(selectedLocation = bhopal, language = AppLanguage.ENGLISH)
        )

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

        val intent = Intent("com.mahavtaar.panchanga.ACTION_VEDIC_ALERT").apply {
            putExtra(PanchangaNotificationScheduler.EXTRA_ALERT_ID, canonicalId)
        }

        // First delivery fires notification + VedicAnnouncementService with Hindi TTS
        receiver.handleReceive(context, intent)
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idle()
            if (shadowApp.peekNextStartedService() != null) return@repeat
            delay(25L)
        }

        verify(exactly = 1) {
            scheduler.postLocalizedNotification(
                notificationId = 77_001,
                title = "Morning Agnihotra (Sunrise)",
                body = any(),
                openNavtaraFeedback = false,
                isAgnihotraExact = true,
                suppressOsSound = false
            )
        }
        val startedIntent = shadowApp.nextStartedService
        assertNotNull("Expected VedicAnnouncementService to be started", startedIntent)
        assertEquals(VedicAnnouncementService::class.java.name, startedIntent!!.component?.className)
        assertEquals(
            AppLanguage.HINDI.name,
            startedIntent.getStringExtra(VedicAnnouncementService.EXTRA_LANGUAGE)
        )
        assertEquals(
            AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNRISE),
            startedIntent.getStringExtra(VedicAnnouncementService.EXTRA_SPEECH)
        )

        // Second duplicate broadcast MUST be ignored (no duplicate notification or TTS)
        receiver.handleReceive(context, intent)
        delay(150L)
        shadowOf(Looper.getMainLooper()).idle()
        verify(exactly = 1) {
            scheduler.postLocalizedNotification(any(), any(), any(), any(), any(), any())
        }
        assertEquals(null, shadowApp.nextStartedService)

        // Foreground deduplication check: already claimed by background receiver -> returns false!
        assertFalse(AgnihotraEventDeduplicator.tryClaim(canonicalId))
    }

    // 6. Boot / Timezone / Date / Exact Alarm Permission receiver re-arms schedule
    @Test
    fun bootReceiverReschedulesOnBootTimezoneDateAndExactAlarmPermissionChanges() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scheduler = mockk<PanchangaNotificationScheduler>(relaxed = true)
        val liveManager = mockk<LiveRunningNotificationManager>(relaxed = true)

        val receiver = VedicBootReceiver().apply {
            notificationScheduler = scheduler
            liveRunningNotificationManager = liveManager
        }

        val actions = listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        )
        actions.forEach { action ->
            receiver.handleReceive(context, Intent(action))
        }
        shadowOf(Looper.getMainLooper()).idle()

        verify(exactly = actions.size) { scheduler.ensureDailySchedule() }
        verify(exactly = actions.size) { scheduler.rescheduleNow() }
    }

    // 7. ViewModel handles location change, timezone change, midnight transition, foreground resume & reminders persistence
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun viewModelRecalculatesOnLocationTimezoneMidnightAndPersistsSettings() = runBlocking {
        val date1 = LocalDate.of(2026, 6, 21)
        val bhopalSnap1 = engine.computePanchanga(bhopal, date1, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)

        val prefsFlow = MutableStateFlow(
            UserPreferences(
                selectedLocation = bhopal,
                agnihotraAlertsEnabled = true,
                agnihotraReminderMinutes = setOf(15, 5),
                agnihotraKeepScreenOn = true
            )
        )
        val prefsRepo = mockk<UserPreferencesRepository>(relaxed = true)
        every { prefsRepo.preferences } returns prefsFlow
        coEvery { prefsRepo.setAgnihotraReminderMinutes(any()) } answers {
            prefsFlow.value = prefsFlow.value.copy(agnihotraReminderMinutes = firstArg())
        }
        coEvery { prefsRepo.setAgnihotraKeepScreenOn(any()) } answers {
            prefsFlow.value = prefsFlow.value.copy(agnihotraKeepScreenOn = firstArg())
        }

        val studioRepo = mockk<NotificationStudioRepository>(relaxed = true)
        every { studioRepo.observeAudioSettings() } returns flowOf(AlertAudioSettings(quietHoursEnabled = false))

        val alertEngine = mockk<AlertEnginePort>(relaxed = true)
        every { alertEngine.canScheduleExactAlarms() } returns true
        every { alertEngine.hasNotificationPermission() } returns true

        val realPanchangaRepo = object : PanchangaRepository {
            override suspend fun getDailyPanchanga(
                location: CityLocation,
                date: LocalDate,
                monthSystem: MonthSystem,
                ayanamsha: CoordinateSelection,
                includeExtendedTransits: Boolean
            ): PanchangaSnapshot = engine.computePanchanga(location, date, monthSystem, ayanamsha, includeExtendedTransits)

            override suspend fun getMonthlyCalendar(
                location: CityLocation,
                year: Int,
                month: Int,
                monthSystem: MonthSystem,
                ayanamsha: CoordinateSelection
            ): List<MonthlyCalendarDay> = emptyList()

            override fun computeDailyHoras(snapshot: PanchangaSnapshot, nowMs: Long): DailyHoras =
                HoraEngine.resolveForSnapshot(snapshot, nowMs)

            override fun computeLiveSwaraYoga(snapshot: PanchangaSnapshot, nowMs: Long): SwaraYogaState =
                mockk(relaxed = true)

            override suspend fun clearExpiredCache() = Unit
        }

        var fakeNowMs = bhopalSnap1.sunriseMs - 30L * 60_000L
        val sessionHolder = PanchangaSessionHolder()
        val vm = AgnihotraViewModel(
            panchangaRepository = realPanchangaRepo,
            preferencesRepository = prefsRepo,
            notificationStudioRepository = studioRepo,
            alertEnginePort = alertEngine,
            sessionHolder = sessionHolder
        ).apply {
            clockMs = { fakeNowMs }
        }

        try {
            // Wait for initial load aligned to fakeNowMs (init runs eagerly on Main.immediate before clockMs override)
            repeat(40) {
                shadowOf(Looper.getMainLooper()).idle()
                vm.handleTick(fakeNowMs)
                shadowOf(Looper.getMainLooper()).idle()
                val state = vm.uiState.value
                if (!state.isLoading &&
                    state.currentDateIso == date1.toString() &&
                    state.sunriseCard?.todayEventTimeMs == bhopalSnap1.sunriseMs
                ) {
                    return@repeat
                }
                delay(25L)
            }
            val initialState = vm.uiState.value
            assertFalse(initialState.isLoading)
            assertEquals("Bhopal, IN", initialState.location.name)
            assertEquals("00:30:00", initialState.sunriseCard!!.countdownHms)

            // Simulate background/foreground jump by 10 minutes -> recalculates strictly from target - now
            fakeNowMs += 10L * 60_000L
            vm.onForegroundResumed()
            shadowOf(Looper.getMainLooper()).idle()
            delay(40L)
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals("00:20:00", vm.uiState.value.sunriseCard!!.countdownHms)

            // Toggle 20-minute reminder ON alongside 15 & 5 -> persists & reschedules
            vm.toggleReminderMinutes(20)
            repeat(20) {
                shadowOf(Looper.getMainLooper()).idle()
                if (vm.uiState.value.selectedReminderMinutes == setOf(20, 15, 5)) return@repeat
                delay(25L)
            }
            assertEquals(setOf(20, 15, 5), vm.uiState.value.selectedReminderMinutes)
            coVerify(atLeast = 1) { alertEngine.rescheduleAllAlerts() }

            // Change location & timezone (Bhopal Asia/Kolkata -> New York America/New_York)
            val nySnap = engine.computePanchanga(newYork, date1, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
            fakeNowMs = nySnap.sunriseMs - 45L * 60_000L
            prefsFlow.value = prefsFlow.value.copy(selectedLocation = newYork)
            repeat(30) {
                shadowOf(Looper.getMainLooper()).idle()
                if (vm.uiState.value.location.name == "New York, US" && vm.uiState.value.sunriseCard?.todayEventTimeMs == nySnap.sunriseMs) {
                    return@repeat
                }
                delay(25L)
            }
            assertEquals("New York, US", vm.uiState.value.location.name)
            assertEquals(nySnap.sunriseMs, vm.uiState.value.sunriseCard!!.todayEventTimeMs)
            assertEquals("00:45:00", vm.uiState.value.sunriseCard!!.countdownHms)

            // Midnight transition to next day in New York timezone
            val date2 = date1.plusDays(1)
            val nySnapDay2 = engine.computePanchanga(newYork, date2, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
            fakeNowMs = date2.atTime(1, 0).atZone(ZoneId.of("America/New_York")).toInstant().toEpochMilli()
            vm.handleTick(fakeNowMs)
            repeat(30) {
                shadowOf(Looper.getMainLooper()).idle()
                if (vm.uiState.value.currentDateIso == date2.toString() && vm.uiState.value.sunriseCard?.todayEventTimeMs == nySnapDay2.sunriseMs) {
                    return@repeat
                }
                delay(25L)
            }
            assertEquals(date2.toString(), vm.uiState.value.currentDateIso)
            assertEquals(nySnapDay2.sunriseMs, vm.uiState.value.sunriseCard!!.todayEventTimeMs)

            // User manually switches to another date via global session -> updates timings & clears isViewingToday
            val winterDate = LocalDate.of(2026, 12, 21)
            val nyWinterSnap = engine.computePanchanga(newYork, winterDate, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
            vm.onSelectDate(winterDate)
            repeat(30) {
                shadowOf(Looper.getMainLooper()).idle()
                if (vm.uiState.value.currentDateIso == winterDate.toString() &&
                    vm.uiState.value.sunriseCard?.todayEventTimeMs == nyWinterSnap.sunriseMs
                ) {
                    return@repeat
                }
                delay(25L)
            }
            assertEquals(winterDate, sessionHolder.selectedDate.value)
            assertEquals(winterDate.toString(), vm.uiState.value.currentDateIso)
            assertFalse(vm.uiState.value.isViewingToday)
            assertEquals(nyWinterSnap.sunriseMs, vm.uiState.value.sunriseCard!!.todayEventTimeMs)
            assertEquals(nyWinterSnap.sunsetMs, vm.uiState.value.sunsetCard!!.todayEventTimeMs)
        } finally {
            vm.viewModelScope.cancel()
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    // 8. Screen-awake flag activation, toggle-off, and guaranteed restoration on exit
    @Test
    fun keepScreenOnEffectSetsAndRestoresWindowFlagCleanly() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val keepScreenOn = mutableStateOf(true)
        val showScreen = mutableStateOf(true)

        activity.setContent {
            if (showScreen.value) {
                AgnihotraKeepScreenOnEffect(keepScreenOn = keepScreenOn.value)
            }
        }
        shadowOf(Looper.getMainLooper()).idle()

        fun hasKeepScreenOnFlag(): Boolean {
            val flags = activity.window.attributes.flags
            return (flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
        }

        // Active with toggle ON -> FLAG_KEEP_SCREEN_ON must be set
        assertTrue("Expected FLAG_KEEP_SCREEN_ON when active and enabled", hasKeepScreenOnFlag())

        // User toggles OFF -> FLAG_KEEP_SCREEN_ON must be cleared immediately
        keepScreenOn.value = false
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse("Expected FLAG_KEEP_SCREEN_ON cleared when toggled off", hasKeepScreenOnFlag())

        // User toggles back ON -> set again
        keepScreenOn.value = true
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Expected FLAG_KEEP_SCREEN_ON re-enabled", hasKeepScreenOnFlag())

        // User exits Agnihotra page -> normal timeout unconditionally restored
        showScreen.value = false
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse("Expected FLAG_KEEP_SCREEN_ON cleared when exiting page", hasKeepScreenOnFlag())

        controller.destroy()
    }

    // 9. Foreground Agnihotra scheduler trigger speaks Hindi sequential mantras once and respects DND/dedup
    @Test
    fun foregroundSchedulerTriggerDeliversOnceAndRespectsManualDnd() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = mockk<UserPreferencesRepository>(relaxed = true)
        every { prefsRepo.preferences } returns flowOf(
            UserPreferences(selectedLocation = bhopal, language = AppLanguage.ENGLISH, agnihotraAlertsEnabled = true)
        )
        val panchangaRepo = mockk<PanchangaRepository>(relaxed = true)
        val studioRepo = mockk<NotificationStudioRepository>(relaxed = true)
        var audioSettings = AlertAudioSettings(
            masterEnabled = true,
            quietHoursEnabled = false,
            manualDndEnabled = false,
            respectSilentAndDnd = false
        )
        coEvery { studioRepo.getAudioSettings() } answers { audioSettings }
        coEvery { studioRepo.getScheduledAlertById(any()) } returns null

        val audioController = mockk<VedicVoiceAudioController>(relaxed = true)
        every { audioController.isDeviceInDndInterruptionMode() } returns false
        every { audioController.shouldSuppressForDeviceAudioState(any(), any()) } returns false
        coEvery {
            audioController.playFullAlertSequence(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()
            )
        } just runs

        val liveManager = mockk<LiveRunningNotificationManager>(relaxed = true)
        val scheduler = PanchangaNotificationScheduler(
            context = context,
            preferencesRepository = prefsRepo,
            panchangaRepository = panchangaRepo,
            notificationStudioRepository = studioRepo,
            audioController = audioController,
            liveRunningNotificationManager = liveManager
        )

        val eventMs = System.currentTimeMillis()
        // First trigger succeeds and plays verified sunset mantras in Hindi
        val firstClaimed = scheduler.triggerAgnihotraOfferingIfUnclaimed(
            session = AgnihotraSession.SUNSET,
            eventDateIso = "2026-06-21",
            eventTimeMs = eventMs,
            timezone = bhopal.timezone
        )
        assertTrue(firstClaimed)
        coVerify(exactly = 1) {
            audioController.playFullAlertSequence(
                deliveryMode = AlertDeliveryMode.VOICE_ONLY,
                tuneSource = any(),
                tuneUriOrId = any(),
                voiceSource = any(),
                customRecordingPath = null,
                spokenText = AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNSET),
                language = AppLanguage.HINDI,
                audioSettings = any(),
                ignoreSilentCheck = false,
                fallbackText = null,
                isInAppPreview = false,
                isCriticalPriority = true
            )
        }

        // Duplicate call for same sunset event MUST be blocked
        val duplicateClaimed = scheduler.triggerAgnihotraOfferingIfUnclaimed(
            session = AgnihotraSession.SUNSET,
            eventDateIso = "2026-06-21",
            eventTimeMs = eventMs,
            timezone = bhopal.timezone
        )
        assertFalse(duplicateClaimed)

        // Manual DND active blocks even a fresh sunrise event
        audioSettings = audioSettings.copy(manualDndEnabled = true)
        val blockedByDnd = scheduler.triggerAgnihotraOfferingIfUnclaimed(
            session = AgnihotraSession.SUNRISE,
            eventDateIso = "2026-06-22",
            eventTimeMs = eventMs,
            timezone = bhopal.timezone
        )
        assertFalse(blockedByDnd)
    }
}
