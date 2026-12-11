package com.mahavtaar.panchanga

import android.app.Application
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.mahavtaar.panchanga.astronomy.DrikPanchangaEngine
import com.mahavtaar.panchanga.astronomy.HoraEngine
import com.mahavtaar.panchanga.astronomy.NavtaraEngine
import com.mahavtaar.panchanga.data.audio.VedicVoiceAudioController
import com.mahavtaar.panchanga.data.notifications.VedicAlertHorizonPlanner
import com.mahavtaar.panchanga.data.session.PanchangaSessionHolder
import com.mahavtaar.panchanga.domain.model.AccessPolicy
import com.mahavtaar.panchanga.domain.model.AgnihotraEventDeduplicator
import com.mahavtaar.panchanga.domain.model.AgnihotraMantraCatalog
import com.mahavtaar.panchanga.domain.model.AgnihotraSession
import com.mahavtaar.panchanga.domain.model.AlertAudioSettings
import com.mahavtaar.panchanga.domain.model.AlertDeliveryMode
import com.mahavtaar.panchanga.domain.model.AppFeatureKey
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.AppPageKey
import com.mahavtaar.panchanga.domain.model.BuiltinVedicTone
import com.mahavtaar.panchanga.domain.model.CityLocation
import com.mahavtaar.panchanga.domain.model.CoordinateSelection
import com.mahavtaar.panchanga.domain.model.MonthSystem
import com.mahavtaar.panchanga.domain.model.NavtaraDailyFeedback
import com.mahavtaar.panchanga.domain.model.NavtaraFeedbackPromptResolver
import com.mahavtaar.panchanga.domain.model.NavtaraFeedbackRating
import com.mahavtaar.panchanga.domain.model.ScheduledAlertItem
import com.mahavtaar.panchanga.domain.model.ScheduledAlertStatus
import com.mahavtaar.panchanga.domain.model.TuneSourceType
import com.mahavtaar.panchanga.domain.model.UserPreferences
import com.mahavtaar.panchanga.domain.model.VedicAlertEventType
import com.mahavtaar.panchanga.domain.model.VoiceSourceType
import com.mahavtaar.panchanga.domain.notifications.AlertEnginePort
import com.mahavtaar.panchanga.domain.repository.NotificationStudioRepository
import com.mahavtaar.panchanga.domain.repository.PanchangaRepository
import com.mahavtaar.panchanga.domain.repository.UserPreferencesRepository
import com.mahavtaar.panchanga.feature.daily.AgnihotraViewModel
import com.mahavtaar.panchanga.feature.swara.SwaraTabType
import com.mahavtaar.panchanga.feature.swara.resolveSwaraVisibility
import com.mahavtaar.panchanga.navigation.HoraRoute
import com.mahavtaar.panchanga.navigation.NavtaraRoute
import com.mahavtaar.panchanga.navigation.SettingsRoute
import com.mahavtaar.panchanga.navigation.SwaraYogaRoute
import com.mahavtaar.panchanga.navigation.visibleTopLevelTabs
import com.mahavtaar.panchanga.notifications.PanchangaNotificationScheduler
import com.mahavtaar.panchanga.notifications.VedicAlertAlarmReceiver
import com.mahavtaar.panchanga.notifications.VedicAnnouncementService
import androidx.lifecycle.viewModelScope
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AgnihotraPriorityPureModeAndNavtaraFeedbackTest {

    private val engine = DrikPanchangaEngine()
    private val bhopal = CityLocation("Bhopal, IN", "IN", 23.2599, 77.4126, "Asia/Kolkata")

    @Before
    fun setUp() {
        AgnihotraEventDeduplicator.clear()
    }

    @Test
    fun agnihotraExactOfferingGetsTopPriorityAndDefersCollidingSwaraAndHoraAlerts() {
        val date = LocalDate.of(2026, 6, 21)
        val snap = engine.computePanchanga(bhopal, date, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
        val horas = HoraEngine.resolveForSnapshot(snap, snap.sunriseMs + 1_000L)

        // Enable all competing rules (Sunrise, Sunset, Swara Sunrise/Sunset, Hora, Sub-Tattva, Agnihotra)
        val allRules = VedicAlertEventType.entries.map { it.defaultRule().copy(isEnabled = true) }
        val settings = AlertAudioSettings(masterEnabled = true, quietHoursEnabled = false)

        val planned = VedicAlertHorizonPlanner.planHorizon(
            snapshotsWithHoras = listOf(snap to horas),
            rules = allRules,
            audioSettings = settings,
            nowMs = snap.sunriseMs - 3 * 3_600_000L,
            horizonHours = 24,
            agnihotraAlertsEnabled = true,
            agnihotraReminderMinutes = setOf(10, 5)
        )

        val exactSunriseAgni = planned.firstOrNull {
            it.eventType == VedicAlertEventType.AGNIHOTRA_SUNRISE && !it.isAdvanceWarning
        }
        val exactSunsetAgni = planned.firstOrNull {
            it.eventType == VedicAlertEventType.AGNIHOTRA_SUNSET && !it.isAdvanceWarning
        }
        assertNotNull("Exact Agnihotra sunrise must be scheduled", exactSunriseAgni)
        assertNotNull("Exact Agnihotra sunset must be scheduled", exactSunsetAgni)
        assertEquals(snap.sunriseMs, exactSunriseAgni!!.triggerTimeMs)
        assertEquals(snap.sunsetMs, exactSunsetAgni!!.triggerTimeMs)

        // No non-Agnihotra alert may fire inside [-120s, +75s] of exact sunrise or sunset Agnihotra
        val collidingAtSunrise = planned.filter { item ->
            item.eventType != VedicAlertEventType.AGNIHOTRA_SUNRISE &&
                item.eventType != VedicAlertEventType.AGNIHOTRA_SUNSET &&
                item.triggerTimeMs in (snap.sunriseMs - 120_000L)..(snap.sunriseMs + 75_000L)
        }
        assertTrue(
            "Expected zero non-Agnihotra alerts colliding with exact Sunrise Agnihotra, found: ${collidingAtSunrise.map { it.eventType }}",
            collidingAtSunrise.isEmpty()
        )

        val collidingAtSunset = planned.filter { item ->
            item.eventType != VedicAlertEventType.AGNIHOTRA_SUNRISE &&
                item.eventType != VedicAlertEventType.AGNIHOTRA_SUNSET &&
                item.triggerTimeMs in (snap.sunsetMs - 120_000L)..(snap.sunsetMs + 75_000L)
        }
        assertTrue(
            "Expected zero non-Agnihotra alerts colliding with exact Sunset Agnihotra, found: ${collidingAtSunset.map { it.eventType }}",
            collidingAtSunset.isEmpty()
        )

        // Deferred sunrise Swara alert must fire at sunriseMs + 90s while keeping true astronomical eventStartTimeMs
        val swaraSunrise = planned.firstOrNull {
            it.eventType == VedicAlertEventType.SWARA_SUNRISE_NADI && !it.isAdvanceWarning
        }
        assertNotNull("Swara Sunrise alert should still be delivered after Agnihotra", swaraSunrise)
        assertEquals(snap.sunriseMs + 90_000L, swaraSunrise!!.triggerTimeMs)
        assertEquals(snap.sunriseMs, swaraSunrise.eventStartTimeMs)

        // 5-minute Swara Sunrise advance warning must also defer cleanly after Agnihotra 5-min pre-reminder
        val agniPre5 = planned.firstOrNull {
            it.eventType == VedicAlertEventType.AGNIHOTRA_SUNRISE && it.isAdvanceWarning && it.leadTimeMinutes == 5
        }
        val swaraPre5 = planned.firstOrNull {
            it.eventType == VedicAlertEventType.SWARA_SUNRISE_NADI && it.isAdvanceWarning && it.leadTimeMinutes == 5
        }
        assertNotNull("Agnihotra 5-min reminder must be scheduled", agniPre5)
        assertNotNull("Swara Sunrise 5-min reminder must be scheduled", swaraPre5)
        assertTrue(
            "Swara 5-min reminder (${swaraPre5!!.triggerTimeMs}) must speak AFTER Agnihotra 5-min reminder (${agniPre5!!.triggerTimeMs})",
            swaraPre5.triggerTimeMs >= agniPre5.triggerTimeMs + 30_000L
        )
    }

    @Test
    fun runtimeAlarmReceiverDefersSwaraAndNadiWhenExactAgnihotraIsImminentOrPremature(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = shadowOf(context)
        shadowApp.clearStartedServices()

        val nowMs = System.currentTimeMillis()
        val exactAgniMs = nowMs // Agnihotra is due RIGHT NOW at 00:00:00

        // Case 1: Batched Swara Nadi alarm fires right when unclaimed Agnihotra is due
        val swaraId = "SWARA_SUNRISE_NADI_runtime_block"
        val swaraItem = ScheduledAlertItem(
            id = swaraId,
            requestCode = 44_110,
            eventType = VedicAlertEventType.SWARA_SUNRISE_NADI,
            triggerTimeMs = nowMs,
            eventStartTimeMs = nowMs,
            isAdvanceWarning = false,
            leadTimeMinutes = 0,
            titleEn = "Sunrise · Ida Nadi",
            titleHi = "सूर्योदय · इड़ा नाड़ी",
            bodyEn = "Ida Nadi",
            bodyHi = "इड़ा नाड़ी",
            speechEn = "Sunrise Ida Nadi has started.",
            speechHi = "सूर्योदय की इड़ा नाड़ी शुरू हो गई है।",
            deliveryMode = AlertDeliveryMode.TUNE_AND_VOICE,
            tuneSource = TuneSourceType.BUILTIN_VEDIC,
            tuneUriOrId = BuiltinVedicTone.SHANKH_RESONANCE.id,
            voiceSource = VoiceSourceType.BUILTIN_TTS,
            voiceRecordingId = null,
            status = ScheduledAlertStatus.SCHEDULED
        )

        val studioRepo = mockk<NotificationStudioRepository>(relaxed = true)
        coEvery { studioRepo.getScheduledAlertById(swaraId) } returns swaraItem
        val prefsRepo = mockk<UserPreferencesRepository>(relaxed = true)
        every { prefsRepo.preferences } returns flowOf(UserPreferences(selectedLocation = bhopal, language = AppLanguage.HINDI))
        val audioController = mockk<VedicVoiceAudioController>(relaxed = true)

        val scheduler = mockk<PanchangaNotificationScheduler>(relaxed = true)
        coEvery { scheduler.findImminentUnclaimedAgnihotraTimeMs(any()) } returns exactAgniMs
        coEvery { scheduler.deferAlertTo(any(), any()) } just runs
        coEvery { scheduler.triggerImminentAgnihotraIfDue(any()) } returns true

        val receiver = VedicAlertAlarmReceiver().apply {
            this.preferencesRepository = prefsRepo
            this.notificationStudioRepository = studioRepo
            this.audioController = audioController
            this.notificationScheduler = scheduler
        }

        receiver.handleReceive(
            context,
            Intent("com.mahavtaar.panchanga.ACTION_VEDIC_ALERT")
                .putExtra(PanchangaNotificationScheduler.EXTRA_ALERT_ID, swaraId)
        )
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idle()
            delay(20L)
        }

        // Swara/Nadi MUST NOT post banner or launch audio service before Agnihotra
        verify(exactly = 0) { scheduler.postLocalizedNotification(any(), any(), any(), any(), any(), any()) }
        assertNull("Swara/Nadi must NOT start VedicAnnouncementService ahead of imminent Agnihotra", shadowApp.nextStartedService)
        coVerify(exactly = 1) {
            scheduler.deferAlertTo(
                swaraItem,
                match { it >= exactAgniMs + VedicAlertHorizonPlanner.AGNIHOTRA_COLLISION_DEFER_MS }
            )
        }
        coVerify(atLeast = 1) { scheduler.triggerImminentAgnihotraIfDue(any()) }

        // Case 2: Premature/stale wakeup of a deferred Swara alarm (eventStartTimeMs is now, deferred triggerTimeMs is +90s)
        val deferredId = "SWARA_SUNRISE_NADI_premature_wakeup"
        val deferredTriggerMs = System.currentTimeMillis() + 90_000L
        val deferredSwara = swaraItem.copy(
            id = deferredId,
            eventStartTimeMs = nowMs,
            triggerTimeMs = deferredTriggerMs
        )
        coEvery { studioRepo.getScheduledAlertById(deferredId) } returns deferredSwara
        coEvery { scheduler.findImminentUnclaimedAgnihotraTimeMs(any()) } returns 0L

        receiver.handleReceive(
            context,
            Intent("com.mahavtaar.panchanga.ACTION_VEDIC_ALERT")
                .putExtra(PanchangaNotificationScheduler.EXTRA_ALERT_ID, deferredId)
        )
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idle()
            delay(20L)
        }

        verify(exactly = 0) { scheduler.postLocalizedNotification(any(), any(), any(), any(), any(), any()) }
        assertNull("Premature Swara wakeup must NOT speak early", shadowApp.nextStartedService)
        coVerify(exactly = 1) { scheduler.deferAlertTo(deferredSwara, deferredTriggerMs) }
    }

    @Test
    fun exactAgnihotraChannelHasZeroOsSoundDingAndAlarmCategory() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val scheduler = PanchangaNotificationScheduler(
            context = context,
            preferencesRepository = mockk(relaxed = true),
            panchangaRepository = mockk(relaxed = true),
            notificationStudioRepository = mockk(relaxed = true),
            audioController = mockk(relaxed = true),
            liveRunningNotificationManager = mockk(relaxed = true)
        )
        scheduler.ensureChannelExists()
        val nm = context.getSystemService(android.app.NotificationManager::class.java)
        val agniChannel = nm.getNotificationChannel(PanchangaNotificationScheduler.CHANNEL_ID_AGNIHOTRA)
        assertNotNull("Dedicated Agnihotra channel must exist", agniChannel)
        assertEquals(android.app.NotificationManager.IMPORTANCE_HIGH, agniChannel!!.importance)
        assertNull("Agnihotra channel must have null OS sound so no ding interrupts spoken mantras", agniChannel.sound)

        val notif = scheduler.buildAlertNotification(
            notificationId = 88_001,
            title = "प्रातः अग्निहोत्र (सूर्योदय)",
            body = AgnihotraMantraCatalog.SUNRISE_OFFERING_BANNER_HI,
            isAgnihotraExact = true
        )
        assertEquals(PanchangaNotificationScheduler.CHANNEL_ID_AGNIHOTRA, notif.channelId)
        assertEquals(android.app.Notification.CATEGORY_ALARM, notif.category)
    }

    @Test
    fun exactAgnihotraAlarmReceiverPreemptsNormalAudioAndSetsHighPriorityIntent() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = shadowOf(context)
        shadowApp.clearStartedServices()

        val date = LocalDate.of(2026, 6, 23)
        val snap = engine.computePanchanga(bhopal, date, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
        val canonicalId = AgnihotraMantraCatalog.canonicalEventKey(AgnihotraSession.SUNRISE, snap.dateIso, 0)
        val item = ScheduledAlertItem(
            id = canonicalId,
            requestCode = 44_001,
            eventType = VedicAlertEventType.AGNIHOTRA_SUNRISE,
            triggerTimeMs = snap.sunriseMs,
            eventStartTimeMs = snap.sunriseMs,
            isAdvanceWarning = false,
            leadTimeMinutes = 0,
            titleEn = "Morning Agnihotra Time – Offer Now",
            titleHi = "सुबह अग्निहोत्र का समय – आहुति दें",
            bodyEn = AgnihotraMantraCatalog.SUNRISE_OFFERING_BANNER_HI,
            bodyHi = AgnihotraMantraCatalog.SUNRISE_OFFERING_BANNER_HI,
            speechEn = AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNRISE),
            speechHi = AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNRISE),
            deliveryMode = AlertDeliveryMode.VOICE_ONLY,
            tuneSource = TuneSourceType.BUILTIN_VEDIC,
            tuneUriOrId = BuiltinVedicTone.TEMPLE_GHANTI.id,
            voiceSource = VoiceSourceType.BUILTIN_TTS,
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

        receiver.handleReceive(context, intent)
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idle()
            if (shadowApp.peekNextStartedService() != null) return@repeat
            delay(25L)
        }

        verify(atLeast = 1) { audioController.activateCriticalAgnihotraGuard(any(), any()) }
        verify(atLeast = 1) { audioController.preemptNormalPlayback() }
        verify(exactly = 1) {
            scheduler.postLocalizedNotification(
                notificationId = 44_001,
                title = any(),
                body = any(),
                openNavtaraFeedback = false,
                isAgnihotraExact = true,
                suppressOsSound = false
            )
        }
        val serviceIntent: Intent? = shadowApp.nextStartedService
        assertNotNull("Expected VedicAnnouncementService to be started", serviceIntent)
        assertTrue(
            "Exact Agnihotra offering must set EXTRA_IS_HIGH_PRIORITY = true to preempt other speech",
            serviceIntent!!.getBooleanExtra(VedicAnnouncementService.EXTRA_IS_HIGH_PRIORITY, false)
        )
    }

    @Test
    fun lateCollidingSwaraAlertSilencesBannerDingWhenAgnihotraGuardIsActive() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = shadowOf(context)
        shadowApp.clearStartedServices()

        val alertId = "SWARA_SUNRISE_NADI_2026-06-24_start"
        val swaraItem = ScheduledAlertItem(
            id = alertId,
            requestCode = 44_099,
            eventType = VedicAlertEventType.SWARA_SUNRISE_NADI,
            triggerTimeMs = System.currentTimeMillis(),
            eventStartTimeMs = System.currentTimeMillis(),
            isAdvanceWarning = false,
            leadTimeMinutes = 0,
            titleEn = "Sunrise Swara · Ida Nadi",
            titleHi = "सूर्योदय स्वर · इड़ा नाड़ी",
            bodyEn = "Ida Nadi active",
            bodyHi = "इड़ा नाड़ी सक्रिय",
            speechEn = "Ida Nadi is active.",
            speechHi = "इड़ा नाड़ी सक्रिय है।",
            deliveryMode = AlertDeliveryMode.TUNE_AND_VOICE,
            tuneSource = TuneSourceType.BUILTIN_VEDIC,
            tuneUriOrId = BuiltinVedicTone.TEMPLE_GHANTI.id,
            voiceSource = VoiceSourceType.BUILTIN_TTS,
            voiceRecordingId = null,
            status = ScheduledAlertStatus.SCHEDULED
        )

        val studioRepo = mockk<NotificationStudioRepository>(relaxed = true)
        coEvery { studioRepo.getScheduledAlertById(alertId) } returns swaraItem
        coEvery { studioRepo.getAudioSettings() } returns AlertAudioSettings(
            masterEnabled = true,
            quietHoursEnabled = false,
            respectSilentAndDnd = false
        )

        val prefsRepo = mockk<UserPreferencesRepository>(relaxed = true)
        every { prefsRepo.preferences } returns flowOf(
            UserPreferences(selectedLocation = bhopal, language = AppLanguage.HINDI)
        )

        val audioController = mockk<VedicVoiceAudioController>(relaxed = true)
        every { audioController.isDeviceInDndInterruptionMode() } returns false
        every { audioController.shouldSuppressForDeviceAudioState(any(), any()) } returns false
        every { audioController.isCriticalPlaybackOrGuardActive(any()) } returns true

        val scheduler = mockk<PanchangaNotificationScheduler>(relaxed = true)
        every { scheduler.postLocalizedNotification(any(), any(), any(), any(), any(), any()) } just runs

        val receiver = VedicAlertAlarmReceiver().apply {
            this.preferencesRepository = prefsRepo
            this.notificationStudioRepository = studioRepo
            this.audioController = audioController
            this.notificationScheduler = scheduler
        }

        receiver.handleReceive(
            context,
            Intent("com.mahavtaar.panchanga.ACTION_VEDIC_ALERT")
                .putExtra(PanchangaNotificationScheduler.EXTRA_ALERT_ID, alertId)
        )
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idle()
            if (shadowApp.peekNextStartedService() != null) return@repeat
            delay(25L)
        }

        verify(exactly = 1) {
            scheduler.postLocalizedNotification(
                notificationId = 44_099,
                title = any(),
                body = any(),
                openNavtaraFeedback = false,
                isAgnihotraExact = false,
                suppressOsSound = true
            )
        }
    }

    @Test
    fun audioControllerCriticalGuardActivatesAndClearsCleanly() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val controller = VedicVoiceAudioController(context)
        assertFalse(controller.isCriticalPlaybackOrGuardActive())

        val now = 1_700_000_000_000L
        controller.activateCriticalAgnihotraGuard(durationMs = 45_000L, nowMs = now)
        assertTrue(controller.isCriticalPlaybackOrGuardActive(now + 10_000L))
        assertFalse(controller.isCriticalPlaybackOrGuardActive(now + 50_000L))

        controller.activateCriticalAgnihotraGuard(durationMs = 45_000L, nowMs = now)
        controller.clearCriticalAgnihotraGuard()
        assertFalse(controller.isCriticalPlaybackOrGuardActive(now + 1_000L))
    }

    @Test
    fun nearSunriseRescheduleStillDefersCollidingNadiAndHoraAlertsAfterAgnihotra() {
        val date = LocalDate.of(2026, 6, 21)
        val snap = engine.computePanchanga(bhopal, date, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
        val horas = HoraEngine.resolveForSnapshot(snap, snap.sunriseMs + 1_000L)
        val rules = VedicAlertEventType.entries.map { it.defaultRule().copy(isEnabled = true) }
        val settings = AlertAudioSettings(masterEnabled = true, quietHoursEnabled = false)

        // Rescheduling 1 second before sunrise skips exact Agnihotra in planAgnihotraForSnapshot (+2s filter),
        // yet snapshot-derived deconfliction must STILL protect the [-120s, +75s] sunrise corridor!
        val planned = VedicAlertHorizonPlanner.planHorizon(
            snapshotsWithHoras = listOf(snap to horas),
            rules = rules,
            audioSettings = settings,
            nowMs = snap.sunriseMs - 1_000L,
            horizonHours = 24,
            agnihotraAlertsEnabled = true,
            agnihotraReminderMinutes = setOf(10, 5)
        )

        val collidingAfterSunrise = planned.filter { item ->
            item.eventType != VedicAlertEventType.AGNIHOTRA_SUNRISE &&
                item.eventType != VedicAlertEventType.AGNIHOTRA_SUNSET &&
                item.triggerTimeMs in snap.sunriseMs..(snap.sunriseMs + 75_000L)
        }
        assertTrue(
            "Expected zero non-Agnihotra alerts inside [0s, +75s] of sunrise even on near-sunrise reschedule, found: ${collidingAfterSunrise.map { it.eventType }}",
            collidingAfterSunrise.isEmpty()
        )
    }

    @Test
    fun announcementServiceSpeaksExactAgnihotraFirstAndDefersNadiAfterIt(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val spokenOrder = java.util.Collections.synchronizedList(mutableListOf<String>())
        var criticalGuardActive = true

        val studioRepo = mockk<NotificationStudioRepository>(relaxed = true)
        coEvery { studioRepo.getAudioSettings() } returns AlertAudioSettings(
            masterEnabled = true,
            quietHoursEnabled = false,
            respectSilentAndDnd = false
        )
        val prefsRepo = mockk<UserPreferencesRepository>(relaxed = true)
        every { prefsRepo.preferences } returns flowOf(
            UserPreferences(selectedLocation = bhopal, language = AppLanguage.HINDI)
        )
        val scheduler = mockk<PanchangaNotificationScheduler>(relaxed = true)
        every { scheduler.buildAnnouncementForegroundNotification(any(), any()) } returns
            android.app.Notification.Builder(context, PanchangaNotificationScheduler.CHANNEL_ID_SERVICE).build()

        val audioController = mockk<VedicVoiceAudioController>(relaxed = true)
        every { audioController.isCriticalPlaybackOrGuardActive(any()) } answers { criticalGuardActive }
        every { audioController.activateCriticalAgnihotraGuard(any(), any()) } answers { criticalGuardActive = true }
        coEvery {
            audioController.playFullAlertSequence(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()
            )
        } coAnswers {
            val spoken = arg<String>(5)
            val isCritical = arg<Boolean>(11)
            spokenOrder.add(if (isCritical) "AGNIHOTRA:$spoken" else "NADI:$spoken")
            if (isCritical) {
                delay(50L)
                criticalGuardActive = false
            }
        }

        val controller = org.robolectric.Robolectric.buildService(VedicAnnouncementService::class.java).create()
        val service = controller.get().apply {
            this.audioController = audioController
            this.notificationStudioRepository = studioRepo
            this.preferencesRepository = prefsRepo
            this.notificationScheduler = scheduler
        }

        // 1. Nadi/Swara arrives first while Agnihotra guard is active
        val nadiIntent = VedicAnnouncementService.createIntent(
            context = context,
            notificationId = 50_001,
            title = "सूर्योदय · इड़ा नाड़ी",
            body = "इड़ा नाड़ी",
            speech = "सूर्योदय की इड़ा नाड़ी शुरू हो गई है।",
            fallbackSpeech = "",
            language = AppLanguage.HINDI,
            deliveryMode = AlertDeliveryMode.TUNE_AND_VOICE,
            tuneSource = TuneSourceType.BUILTIN_VEDIC,
            tuneUriOrId = BuiltinVedicTone.SHANKH_RESONANCE.id,
            voiceSource = VoiceSourceType.BUILTIN_TTS,
            recordingPath = null,
            isHighPriority = false
        )
        // 2. Exact Agnihotra arrives immediately after
        val agniIntent = VedicAnnouncementService.createIntent(
            context = context,
            notificationId = 50_002,
            title = "प्रातः अग्निहोत्र (सूर्योदय)",
            body = AgnihotraMantraCatalog.SUNRISE_OFFERING_BANNER_HI,
            speech = AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNRISE),
            fallbackSpeech = "",
            language = AppLanguage.HINDI,
            deliveryMode = AlertDeliveryMode.VOICE_ONLY,
            tuneSource = TuneSourceType.BUILTIN_VEDIC,
            tuneUriOrId = BuiltinVedicTone.SHANKH_RESONANCE.id,
            voiceSource = VoiceSourceType.BUILTIN_TTS,
            recordingPath = null,
            isHighPriority = true
        )

        service.onStartCommand(nadiIntent, 0, 1)
        service.onStartCommand(agniIntent, 0, 2)

        repeat(40) {
            shadowOf(Looper.getMainLooper()).idle()
            if (spokenOrder.size >= 2) return@repeat
            delay(40L)
        }

        assertEquals("Both Agnihotra and deferred Nadi must play", 2, spokenOrder.size)
        assertTrue(
            "Agnihotra mantra MUST speak FIRST, got order: $spokenOrder",
            spokenOrder[0].startsWith("AGNIHOTRA:")
        )
        assertTrue(
            "Nadi notification MUST speak SECOND (after Agnihotra finishes), got order: $spokenOrder",
            spokenOrder[1].startsWith("NADI:")
        )
        controller.destroy()
        Unit
    }

    @Test
    fun verifiedVedicAgnihotraMantrasMatchAuthenticSunriseAndSunsetTexts() {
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
    }

    @Test
    fun pureSwaraHoraNavtaraPresetStripsAllKnowledgeDetailsAndExposesDirectTabs() {
        val pure = AccessPolicy.PURE_SWARA_HORA_NAVTATA
        assertTrue(AccessPolicy.isPureSwaraHoraNavtaraPreset(pure.allowedPages, pure.allowedFeatures))

        // Allowed pages: Swara, Hora, Navtara only (plus implicit Settings/Locations/About)
        assertTrue(pure.canAccessPage(AppPageKey.SWARA_YOGA))
        assertTrue(pure.canAccessPage(AppPageKey.HORA))
        assertTrue(pure.canAccessPage(AppPageKey.NAVTATA))
        assertFalse(pure.canAccessPage(AppPageKey.HOME))
        assertFalse(pure.canAccessPage(AppPageKey.DAILY_PANCHANGA))

        // Knowledge/detail flags must be OFF for pure mode and ON for admin
        assertFalse(pure.hasFeature(AppFeatureKey.HORA_GUIDANCE_DETAILS))
        assertFalse(pure.hasFeature(AppFeatureKey.SWARA_KNOWLEDGE_DETAILS))
        assertFalse(pure.hasFeature(AppFeatureKey.NAVTATA_KNOWLEDGE_DETAILS))
        assertTrue(pure.hasFeature(AppFeatureKey.TATTVA_NADI_DETAILS))
        assertTrue(pure.hasFeature(AppFeatureKey.NAVTATA_JOURNAL_SAVE))

        assertTrue(AccessPolicy.ADMIN_FULL.hasFeature(AppFeatureKey.HORA_GUIDANCE_DETAILS))
        assertTrue(AccessPolicy.ADMIN_FULL.hasFeature(AppFeatureKey.SWARA_KNOWLEDGE_DETAILS))
        assertTrue(AccessPolicy.ADMIN_FULL.hasFeature(AppFeatureKey.NAVTATA_KNOWLEDGE_DETAILS))

        // Swara visibility config must enforce Pure Nadi Only mode (Sunrise, Sunset, Tithi, Nakshatra ONLY)
        val swaraVis = resolveSwaraVisibility(pure)
        assertTrue(swaraVis.isPureNadiOnlyMode)
        assertEquals(listOf(SwaraTabType.LIVE), swaraVis.visibleTabs)
        assertTrue(swaraVis.showBoundarySwaras)
        assertFalse(swaraVis.showSolarMidday)
        assertFalse(swaraVis.includeLunarWindows)
        assertFalse(swaraVis.showHeroTattvaAndDetails)
        assertFalse(swaraVis.showSlokaCard)
        assertFalse(swaraVis.showCalendarSync)
        assertFalse(swaraVis.showGuidanceWorks)
        assertFalse(swaraVis.showTithiRulesTable)
        assertFalse(swaraVis.showTattvaExplorer)
        assertFalse(swaraVis.showNakshatraAlignment)

        // Direct 4-tab bottom navigation: Swara, Hora, Navtara, Settings
        val tabs = visibleTopLevelTabs(pure)
        assertEquals(4, tabs.size)
        assertTrue(tabs[0].route is SwaraYogaRoute)
        assertEquals(HoraRoute, tabs[1].route)
        assertTrue(tabs[2].route is NavtaraRoute)
        assertEquals(SettingsRoute, tabs[3].route)
    }

    @Test
    fun navtaraEndOfNakshatraFeedbackSchedulesAlertAndResolvesInAppDemandPrompt() {
        val date = LocalDate.of(2026, 6, 21)
        val snap = engine.computePanchanga(bhopal, date, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
        val horas = HoraEngine.resolveForSnapshot(snap, snap.sunriseMs + 1_000L)
        val uttaraBhadrapadaNumber = 26

        val endingSeg = snap.nakshatra.firstOrNull { it.endTimeMs != null }
        assertNotNull("Test date should have a Nakshatra with endTimeMs", endingSeg)
        val endMs = endingSeg!!.endTimeMs!!

        // 1. Horizon planner schedules NAVTATA_NAKSHATRA_FEEDBACK at exact Nakshatra endTimeMs
        val planned = VedicAlertHorizonPlanner.planHorizon(
            snapshotsWithHoras = listOf(snap to horas),
            rules = listOf(VedicAlertEventType.NAVTATA_NAKSHATRA_FEEDBACK.defaultRule().copy(isEnabled = true)),
            audioSettings = AlertAudioSettings(masterEnabled = true, quietHoursEnabled = false),
            nowMs = endMs - 3_600_000L,
            horizonHours = 24,
            navtaraFeedbackEnabled = true,
            birthNakshatra = uttaraBhadrapadaNumber
        )

        val feedbackAlerts = planned.filter { it.eventType == VedicAlertEventType.NAVTATA_NAKSHATRA_FEEDBACK }
        assertTrue("Expected at least one end-of-Nakshatra feedback alert", feedbackAlerts.isNotEmpty())
        val matchingAlert = feedbackAlerts.firstOrNull { it.triggerTimeMs == endMs }
        assertNotNull("Expected feedback alert scheduled at exact Nakshatra endTimeMs", matchingAlert)
        assertTrue(matchingAlert!!.bodyHi.contains("फीडबैक") || matchingAlert.titleHi.contains("फीडबैक"))
        assertTrue(matchingAlert.bodyEn.contains("feedback", ignoreCase = true))

        // 2. In-app prompt resolver demands feedback right after Nakshatra finishes
        val prompt = NavtaraFeedbackPromptResolver.resolvePendingPrompt(
            snapshots = listOf(snap),
            birthNakshatra = uttaraBhadrapadaNumber,
            feedbacksByDate = emptyMap(),
            lastDismissedKey = "",
            nowMs = endMs + 5 * 60_000L,
            computeTara = NavtaraEngine::calculate
        )
        assertNotNull("Expected pending end-of-Nakshatra feedback prompt", prompt)
        assertEquals(endingSeg.number, prompt!!.nakshatraNumber)
        assertFalse(prompt.isEndingSoon)

        // 3. Once dismissed for this cycle key, prompt is suppressed
        val afterDismiss = NavtaraFeedbackPromptResolver.resolvePendingPrompt(
            snapshots = listOf(snap),
            birthNakshatra = uttaraBhadrapadaNumber,
            feedbacksByDate = emptyMap(),
            lastDismissedKey = prompt.windowKey,
            nowMs = endMs + 5 * 60_000L,
            computeTara = NavtaraEngine::calculate
        )
        assertNull("Dismissed cycle key must not re-prompt", afterDismiss)

        // 4. Once feedback is saved for that date, prompt is suppressed
        val savedFeedback = NavtaraDailyFeedback(
            profileId = 1L,
            dateIso = prompt.dateIso,
            rating = NavtaraFeedbackRating.AUSPICIOUS,
            note = "Very peaceful day",
            updatedAtMs = endMs + 6 * 60_000L
        )
        val afterSaved = NavtaraFeedbackPromptResolver.resolvePendingPrompt(
            snapshots = listOf(snap),
            birthNakshatra = uttaraBhadrapadaNumber,
            feedbacksByDate = mapOf(prompt.dateIso to savedFeedback),
            lastDismissedKey = "",
            nowMs = endMs + 10 * 60_000L,
            computeTara = NavtaraEngine::calculate
        )
        assertNull("Saved feedback date must not re-prompt", afterSaved)
    }

    @Test
    fun agnihotraViewModelPreWarmsTtsAndTriggersImmediatelyAtZeroCountdown() = runBlocking {
        val date = LocalDate.of(2026, 6, 25)
        val snap = engine.computePanchanga(bhopal, date, MonthSystem.AMANTA, CoordinateSelection.CITRA, false)
        val nextSnap = engine.computePanchanga(bhopal, date.plusDays(1), MonthSystem.AMANTA, CoordinateSelection.CITRA, false)

        val prefsFlow = MutableStateFlow(
            UserPreferences(selectedLocation = bhopal, language = AppLanguage.HINDI, agnihotraAlertsEnabled = true)
        )
        val prefsRepo = mockk<UserPreferencesRepository>(relaxed = true)
        every { prefsRepo.preferences } returns prefsFlow

        val studioRepo = mockk<NotificationStudioRepository>(relaxed = true)
        every { studioRepo.observeAudioSettings() } returns flowOf(
            AlertAudioSettings(masterEnabled = true, quietHoursEnabled = false)
        )

        val panchangaRepo = mockk<PanchangaRepository>(relaxed = true)
        coEvery { panchangaRepo.getDailyPanchanga(any(), date, any(), any(), any()) } returns snap
        coEvery { panchangaRepo.getDailyPanchanga(any(), date.plusDays(1), any(), any(), any()) } returns nextSnap

        val alertEngine = mockk<AlertEnginePort>(relaxed = true)
        every { alertEngine.canScheduleExactAlarms() } returns true
        every { alertEngine.hasNotificationPermission() } returns true
        coEvery { alertEngine.triggerAgnihotraOfferingIfUnclaimed(any(), any(), any(), any()) } returns true

        var fakeNowMs = snap.sunriseMs - 15_000L
        val vm = AgnihotraViewModel(
            panchangaRepository = panchangaRepo,
            preferencesRepository = prefsRepo,
            notificationStudioRepository = studioRepo,
            alertEnginePort = alertEngine,
            sessionHolder = PanchangaSessionHolder()
        ).apply {
            clockMs = { fakeNowMs }
        }

        try {
            // 1. At T - 15s (within final 25s window) -> pre-warms Hindi TTS once, does NOT trigger offering yet
            repeat(30) {
                shadowOf(Looper.getMainLooper()).idle()
                vm.handleTick(fakeNowMs)
                shadowOf(Looper.getMainLooper()).idle()
                if (!vm.uiState.value.isLoading && vm.uiState.value.sunriseCard?.todayEventTimeMs == snap.sunriseMs) {
                    return@repeat
                }
                delay(20L)
            }
            verify(exactly = 1) { alertEngine.warmUpAgnihotraVoice() }
            coVerify(exactly = 0) { alertEngine.triggerAgnihotraOfferingIfUnclaimed(any(), any(), any(), any()) }

            // 2. At exact T = 00:00:00 (0ms elapsed) -> triggers Agnihotra offering IMMEDIATELY with zero delay
            fakeNowMs = snap.sunriseMs
            vm.handleTick(fakeNowMs)
            repeat(20) {
                shadowOf(Looper.getMainLooper()).idle()
                delay(20L)
            }
            coVerify(atLeast = 1) {
                alertEngine.triggerAgnihotraOfferingIfUnclaimed(
                    session = AgnihotraSession.SUNRISE,
                    eventDateIso = snap.dateIso,
                    eventTimeMs = snap.sunriseMs,
                    timezone = bhopal.timezone
                )
            }
        } finally {
            vm.viewModelScope.cancel()
        }
    }
}
