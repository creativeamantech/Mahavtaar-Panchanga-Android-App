package com.mahavtaar.panchanga.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.mahavtaar.panchanga.MainActivity
import com.mahavtaar.panchanga.R
import com.mahavtaar.panchanga.core.TimeFormatters
import com.mahavtaar.panchanga.data.audio.VedicVoiceAudioController
import com.mahavtaar.panchanga.data.notifications.VedicAlertHorizonPlanner
import com.mahavtaar.panchanga.domain.model.AgnihotraEventDeduplicator
import com.mahavtaar.panchanga.domain.model.AgnihotraMantraCatalog
import com.mahavtaar.panchanga.domain.model.AgnihotraSession
import com.mahavtaar.panchanga.domain.model.AlertDeliveryMode
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.BuiltinVedicTone
import com.mahavtaar.panchanga.domain.model.HealthActionType
import com.mahavtaar.panchanga.domain.model.HealthCheckLevel
import com.mahavtaar.panchanga.domain.model.NotificationHealthCheckItem
import com.mahavtaar.panchanga.domain.model.NotificationHealthReport
import com.mahavtaar.panchanga.domain.model.NotificationRule
import com.mahavtaar.panchanga.domain.model.ScheduledAlertItem
import com.mahavtaar.panchanga.domain.model.ScheduledAlertStatus
import com.mahavtaar.panchanga.domain.model.TuneSourceType
import com.mahavtaar.panchanga.domain.model.VedicAlertEventType
import com.mahavtaar.panchanga.domain.model.VoiceRecording
import com.mahavtaar.panchanga.domain.model.VoiceSourceType
import com.mahavtaar.panchanga.domain.notifications.AlertEnginePort
import com.mahavtaar.panchanga.domain.repository.NotificationStudioRepository
import com.mahavtaar.panchanga.domain.repository.PanchangaRepository
import com.mahavtaar.panchanga.domain.repository.UserPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(FlowPreview::class)
@Singleton
class PanchangaNotificationScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferencesRepository: UserPreferencesRepository,
    private val panchangaRepository: PanchangaRepository,
    private val notificationStudioRepository: NotificationStudioRepository,
    private val audioController: VedicVoiceAudioController,
    private val liveRunningNotificationManager: LiveRunningNotificationManager
) : AlertEnginePort {

    companion object {
        const val CHANNEL_ID = "panchanga_vedic_alerts_banner_v2"
        const val CHANNEL_ID_AGNIHOTRA = "panchanga_agnihotra_exact_v1"
        const val LEGACY_CHANNEL_ID = "panchanga_vedic_alerts_managed"
        const val CHANNEL_ID_SERVICE = "panchanga_vedic_announcement_service"
        const val EXTRA_ALERT_ID = "extra_vedic_alert_id"
        const val EXTRA_OPEN_NAVTATA_FEEDBACK = "extra_open_navtara_feedback"
        private const val WORK_NAME = "mahavtaar_panchanga_daily_alerts"
        private val ALERT_VIBRATION_PATTERN = longArrayOf(0L, 180L, 90L, 180L)
    }

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val schedulerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val rescheduleMutex = Mutex()
    private val reactiveObserverStarted = AtomicBoolean(false)

    fun ensureChannelExists() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        // Clean up legacy muted channel so Android System Settings uses the fresh heads-up banner channel
        runCatching {
            if (manager.getNotificationChannel(LEGACY_CHANNEL_ID) != null) {
                manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
            }
        }
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val defaultSound = runCatching {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }.getOrNull()
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_description)
                enableVibration(true)
                vibrationPattern = ALERT_VIBRATION_PATTERN
                enableLights(true)
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                if (defaultSound != null) {
                    setSound(defaultSound, audioAttrs)
                }
            }
            manager.createNotificationChannel(channel)
        }
        if (manager.getNotificationChannel(CHANNEL_ID_AGNIHOTRA) == null) {
            // Dedicated highest-priority Agnihotra offering channel with NO OS notification ding
            // so the spoken Vedic mantras ("सूर्याय स्वाहा" / "अग्नये स्वाहा") are never muddied at 00:00:00.
            val agnihotraChannel = NotificationChannel(
                CHANNEL_ID_AGNIHOTRA,
                context.getString(R.string.notification_channel_name) + " · Agnihotra",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_description)
                setSound(null, null)
                enableVibration(true)
                vibrationPattern = ALERT_VIBRATION_PATTERN
                enableLights(true)
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(agnihotraChannel)
        }
        if (manager.getNotificationChannel(CHANNEL_ID_SERVICE) == null) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID_SERVICE,
                context.getString(R.string.notification_channel_name) + " (Audio)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_description)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(serviceChannel)
        }
    }

    fun isAlertsChannelEnabled(): Boolean {
        if (!hasNotificationPermission()) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        ensureChannelExists()
        val manager = context.getSystemService(NotificationManager::class.java) ?: return true
        val channel = manager.getNotificationChannel(CHANNEL_ID) ?: return true
        return channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun ensureDailySchedule() {
        schedulerScope.launch {
            runCatching {
                val request = PeriodicWorkRequestBuilder<PanchangaAlertWorker>(6, TimeUnit.HOURS).build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
                )
            }
        }
        startReactiveRescheduleObserverIfNeeded()
    }

    private fun startReactiveRescheduleObserverIfNeeded() {
        if (!reactiveObserverStarted.compareAndSet(false, true)) return
        schedulerScope.launch {
            combine(
                preferencesRepository.preferences,
                notificationStudioRepository.observeRules(),
                notificationStudioRepository.observeAudioSettings()
            ) { prefs, rules, audio ->
                val enabledSig = rules.filter { it.isEnabled }.joinToString("|") {
                    "${it.eventType.name}:${it.leadTimeMinutes}:${it.notifyAtStart}:${it.deliveryMode}:${it.tuneSource}:${it.tuneUriOrId}:${it.voiceSource}:${it.voiceRecordingId}:${it.customHindiTemplate.hashCode()}:${it.customEnglishTemplate.hashCode()}"
                }
                val loc = prefs.selectedLocation
                val agnihotraSig = "${prefs.agnihotraAlertsEnabled}:${prefs.agnihotraReminderMinutes.sorted().joinToString(",")}"
                val navtaraSig = "${prefs.navtaraFeedbackReminderEnabled}:${prefs.navtaraNakshatraConfigured}:${prefs.birthNakshatra}"
                "${loc.name}:${loc.latitude}:${loc.longitude}:${loc.timezone}:${prefs.monthSystem}:${prefs.ayanamsha}:${prefs.notifySunrise}:${prefs.notifySunset}:${prefs.notifyTithiChange}:${prefs.notifyVratReminders}:$agnihotraSig:$navtaraSig:${audio.masterEnabled}:${audio.manualDndEnabled}:${audio.manualDndUntilMs}:${audio.quietHoursEnabled}:${audio.quietStartMinuteOfDay}:${audio.quietEndMinuteOfDay}:${audio.respectSilentAndDnd}:$enabledSig"
            }
                .distinctUntilChanged()
                .debounce(650L)
                .catch { /* Never crash app process if Room/DataStore emits an I/O error */ }
                .collect {
                    runCatching { rescheduleAllAlerts() }
                }
        }
        schedulerScope.launch {
            combine(
                preferencesRepository.preferences,
                notificationStudioRepository.observeAudioSettings()
            ) { prefs, audio ->
                val loc = prefs.selectedLocation
                "${audio.persistentRunningNotificationEnabled}:${audio.manualDndEnabled}:${audio.manualDndUntilMs}:${audio.quietHoursEnabled}:${audio.quietStartMinuteOfDay}:${audio.quietEndMinuteOfDay}:${audio.respectSilentAndDnd}:${prefs.language.code}:${loc.name}:${loc.latitude}:${loc.longitude}:${loc.timezone}:${prefs.monthSystem}:${prefs.ayanamsha}"
            }
                .distinctUntilChanged()
                .debounce(100L)
                .catch { /* Ignore I/O errors cleanly */ }
                .collect {
                    runCatching { liveRunningNotificationManager.sync(allowChimeOnTattvaChange = false) }
                }
        }
    }

    fun rescheduleNow() {
        startReactiveRescheduleObserverIfNeeded()
        schedulerScope.launch {
            runCatching {
                val request = PeriodicWorkRequestBuilder<PanchangaAlertWorker>(6, TimeUnit.HOURS).build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
                )
            }
            runCatching { rescheduleAllAlerts() }
            runCatching { liveRunningNotificationManager.sync(allowChimeOnTattvaChange = false) }
        }
    }

    fun topUpHorizonAsyncIfNeeded() {
        schedulerScope.launch {
            runCatching {
                val nowMs = System.currentTimeMillis()
                val audio = notificationStudioRepository.getAudioSettings()
                if (!audio.masterEnabled) return@runCatching
                val upcoming = notificationStudioRepository.observeScheduledAlerts().first()
                    .filter { it.status == ScheduledAlertStatus.SCHEDULED && it.triggerTimeMs > nowMs }
                val rules = notificationStudioRepository.getAllRules()
                val highFreqEnabled = rules.any {
                    it.isEnabled && (
                        it.eventType == VedicAlertEventType.HORA_SUB_TATTVA ||
                            it.eventType == VedicAlertEventType.PLANETARY_HORA
                        )
                }
                val needsTopUp = upcoming.isEmpty() || (highFreqEnabled && upcoming.size < 24)
                if (needsTopUp) {
                    rescheduleAllAlerts()
                }
            }
        }
    }

    override fun canScheduleExactAlarms(): Boolean {
        val am = alarmManager ?: return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
    }

    override fun hasNotificationPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    }

    override suspend fun rescheduleAllAlerts(): Int = rescheduleMutex.withLock {
        val previous = runCatching {
            notificationStudioRepository.observeScheduledAlerts().first()
        }.getOrDefault(emptyList())

        previous.forEach { cancelAlarm(it) }

        val audioSettings = notificationStudioRepository.getAudioSettings()
        if (!audioSettings.masterEnabled) {
            notificationStudioRepository.replaceScheduledAlerts(emptyList())
            runCatching { com.mahavtaar.panchanga.widget.WidgetUpdateHelper.updateAllWidgets(context) }
            return@withLock 0
        }

        val prefs = preferencesRepository.preferences.first()
        val rules = notificationStudioRepository.getAllRules()
        val navtaraFeedbackActive = prefs.navtaraFeedbackReminderEnabled && prefs.navtaraNakshatraConfigured
        if (rules.none { it.isEnabled } && !prefs.agnihotraAlertsEnabled && !navtaraFeedbackActive) {
            notificationStudioRepository.replaceScheduledAlerts(emptyList())
            runCatching { com.mahavtaar.panchanga.widget.WidgetUpdateHelper.updateAllWidgets(context) }
            return@withLock 0
        }

        val zone = TimeFormatters.safeZoneId(prefs.selectedLocation.timezone)
        val initialNowMs = System.currentTimeMillis()
        val today = Instant.ofEpochMilli(initialNowMs).atZone(zone).toLocalDate()
        val yesterday = today.minusDays(1)
        val tomorrow = today.plusDays(1)

        // Compute yesterday (for pre-sunrise hours 00:00..sunrise), today, and tomorrow
        // passing snap.sunriseMs + 1_000L so HoraEngine always computes that snapshot's own 24 Horas
        val daySnapshots = listOf(yesterday, today, tomorrow).mapNotNull { targetDate ->
            runCatching {
                val snap = panchangaRepository.getDailyPanchanga(
                    location = prefs.selectedLocation,
                    date = targetDate,
                    monthSystem = prefs.monthSystem,
                    ayanamsha = prefs.ayanamsha,
                    includeExtendedTransits = false
                )
                val horas = panchangaRepository.computeDailyHoras(snap, snap.sunriseMs + 1_000L)
                snap to horas
            }.getOrNull()
        }

        val planNowMs = System.currentTimeMillis()
        val planned = VedicAlertHorizonPlanner.planHorizon(
            snapshotsWithHoras = daySnapshots,
            rules = rules,
            audioSettings = audioSettings,
            nowMs = planNowMs,
            horizonHours = 36,
            agnihotraAlertsEnabled = prefs.agnihotraAlertsEnabled,
            agnihotraReminderMinutes = prefs.agnihotraReminderMinutes,
            navtaraFeedbackEnabled = navtaraFeedbackActive,
            birthNakshatra = prefs.birthNakshatra
        )

        planned.forEach { scheduleAlarm(it) }
        notificationStudioRepository.replaceScheduledAlerts(planned)
        runCatching { com.mahavtaar.panchanga.widget.WidgetUpdateHelper.updateAllWidgets(context) }
        planned.size
    }

    override suspend fun syncRunningNowNotification() {
        liveRunningNotificationManager.sync(allowChimeOnTattvaChange = false)
    }

    override suspend fun runHealthCheck(): NotificationHealthReport {
        val nowMs = System.currentTimeMillis()
        val prefs = preferencesRepository.preferences.first()
        val audio = notificationStudioRepository.getAudioSettings()
        val rules = notificationStudioRepository.getAllRules()
        val upcoming = runCatching {
            notificationStudioRepository.observeScheduledAlerts().first()
                .filter { it.status == ScheduledAlertStatus.SCHEDULED && it.triggerTimeMs > nowMs }
        }.getOrDefault(emptyList())

        val checks = mutableListOf<NotificationHealthCheckItem>()

        // 1. POST_NOTIFICATIONS Permission
        val hasPerm = hasNotificationPermission()
        checks += if (hasPerm) {
            NotificationHealthCheckItem(
                id = "post_notifications",
                titleEn = "Notification Permission",
                titleHi = "नोटिफिकेशन अनुमति",
                detailEn = "Notification permission is granted.",
                detailHi = "नोटिफिकेशन अनुमति मिली हुई है।",
                level = HealthCheckLevel.PASS
            )
        } else {
            NotificationHealthCheckItem(
                id = "post_notifications",
                titleEn = "Notification Permission Missing",
                titleHi = "नोटिफिकेशन अनुमति बंद है",
                detailEn = "Android is blocking all banners and alerts until notification permission is allowed.",
                detailHi = "अनुमति मिलने तक Android सभी बैनर और अलर्ट रोक रहा है।",
                level = HealthCheckLevel.CRITICAL,
                actionType = HealthActionType.REQUEST_NOTIFICATION_PERMISSION,
                actionLabelEn = "Allow Alerts",
                actionLabelHi = "अनुमति दें"
            )
        }

        // 2. OS Alerts Channel Status
        val alertsChannelOk = isAlertsChannelEnabled()
        checks += if (alertsChannelOk) {
            NotificationHealthCheckItem(
                id = "alerts_channel",
                titleEn = "Panchanga Alerts Channel",
                titleHi = "पंचांग अलर्ट चैनल",
                detailEn = "System notification channel is active and visible.",
                detailHi = "सिस्टम अलर्ट चैनल सक्रिय और दृश्य है।",
                level = HealthCheckLevel.PASS
            )
        } else if (hasPerm) {
            NotificationHealthCheckItem(
                id = "alerts_channel",
                titleEn = "Alerts Channel Muted in Android Settings",
                titleHi = "Android सेटिंग्स में अलर्ट चैनल बंद है",
                detailEn = "The Panchanga Alerts notification channel is disabled at OS level.",
                detailHi = "सिस्टम सेटिंग्स में 'Panchanga Alerts' चैनल बंद किया गया है।",
                level = HealthCheckLevel.CRITICAL,
                actionType = HealthActionType.OPEN_ALERTS_CHANNEL_SETTINGS,
                actionLabelEn = "Channel Settings",
                actionLabelHi = "चैनल सेटिंग्स"
            )
        } else {
            NotificationHealthCheckItem(
                id = "alerts_channel",
                titleEn = "Panchanga Alerts Channel Blocked",
                titleHi = "पंचांग अलर्ट चैनल अवरुद्ध",
                detailEn = "Requires notification permission first.",
                detailHi = "पहले नोटिफिकेशन अनुमति आवश्यक है।",
                level = HealthCheckLevel.WARNING,
                actionType = HealthActionType.OPEN_ALERTS_CHANNEL_SETTINGS,
                actionLabelEn = "Channel Settings",
                actionLabelHi = "चैनल सेटिंग्स"
            )
        }

        // 3. Exact Alarms
        val exactOk = canScheduleExactAlarms()
        checks += if (exactOk) {
            NotificationHealthCheckItem(
                id = "exact_alarms",
                titleEn = "Exact Transition Timing",
                titleHi = "सटीक अलार्म समय",
                detailEn = "Exact AlarmManager timing is permitted for minute-accurate Tattva & Sunrise alerts.",
                detailHi = "सूर्योदय व तत्व अलर्ट ठीक समय पर बजने के लिए सटीक अलार्म चालू है।",
                level = HealthCheckLevel.PASS
            )
        } else {
            NotificationHealthCheckItem(
                id = "exact_alarms",
                titleEn = "Exact Alarms Not Granted",
                titleHi = "सटीक अलार्म अनुमति बंद है",
                detailEn = "Without Exact Alarms, Android may delay transition alerts by several minutes.",
                detailHi = "इसके बिना Android कुछ अलर्ट देरी से भेज सकता है।",
                level = HealthCheckLevel.WARNING,
                actionType = HealthActionType.OPEN_EXACT_ALARM_SETTINGS,
                actionLabelEn = "Enable Exact",
                actionLabelHi = "सक्षम करें"
            )
        }

        // 4. Master Alerts Switch
        checks += if (audio.masterEnabled) {
            NotificationHealthCheckItem(
                id = "master_toggle",
                titleEn = "Master Vedic Alerts",
                titleHi = "मास्टर वैदिक अलर्ट",
                detailEn = "${rules.count { it.isEnabled }} of ${rules.size} alert rules are currently enabled.",
                detailHi = "${rules.size} में से ${rules.count { it.isEnabled }} अलर्ट नियम अभी सक्रिय हैं।",
                level = HealthCheckLevel.PASS
            )
        } else {
            NotificationHealthCheckItem(
                id = "master_toggle",
                titleEn = "Master Alerts Turned Off",
                titleHi = "मास्टर अलर्ट बंद हैं",
                detailEn = "All scheduled alerts and chimes are paused because the master switch is OFF.",
                detailHi = "मास्टर स्विच बंद होने के कारण सभी अलर्ट व घंटी रुकी हुई हैं।",
                level = HealthCheckLevel.CRITICAL,
                actionType = HealthActionType.ENABLE_MASTER_ALERTS,
                actionLabelEn = "Turn On Master",
                actionLabelHi = "मास्टर चालू करें"
            )
        }

        // 5. In-App DND & Phone Silent/DND State
        val manualDnd = audio.isManualDndActive(nowMs)
        val deviceSuppressed = audioController.shouldSuppressForDeviceAudioState(audio, nowMs)
        if (manualDnd) {
            checks += NotificationHealthCheckItem(
                id = "manual_dnd",
                titleEn = "In-App DND Mode Active",
                titleHi = "ऐप DND मोड सक्रिय है",
                detailEn = "Banners, tunes, voice announcements, and Sub-Tattva chimes are muted by DND.",
                detailHi = "DND चालू होने से सभी बैनर, ट्यून, वॉयस और तत्व घंटी मौन हैं।",
                level = HealthCheckLevel.WARNING,
                actionType = HealthActionType.CLEAR_MANUAL_DND,
                actionLabelEn = "Turn Off DND",
                actionLabelHi = "DND बंद करें"
            )
        } else if (deviceSuppressed) {
            checks += NotificationHealthCheckItem(
                id = "device_silent_dnd",
                titleEn = "Phone Silent / OS DND Suppressing Audio",
                titleHi = "फ़ोन साइलेंट / DND से आवाज़ मौन",
                detailEn = "Banners still post, while tunes and TTS are muted to respect your phone Silent/DND state.",
                detailHi = "फ़ोन साइलेंट या DND पर होने से बैनर दिखेंगे पर ट्यून व वॉयस मौन रहेंगे।",
                level = HealthCheckLevel.WARNING
            )
        } else {
            checks += NotificationHealthCheckItem(
                id = "audio_dnd_state",
                titleEn = "DND & Device Audio",
                titleHi = "DND व डिवाइस ऑडियो",
                detailEn = "Not blocked by In-App DND, Phone Silent, or OS Do Not Disturb.",
                detailHi = "इन-ऐप DND या फ़ोन साइलेंट द्वारा कोई अवरोध नहीं है।",
                level = HealthCheckLevel.PASS
            )
        }

        // 6. Quiet Hours Suppression Analysis
        val zone = TimeFormatters.safeZoneId(prefs.selectedLocation.timezone)
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val daySnapshots = listOf(today.minusDays(1), today, today.plusDays(1)).mapNotNull { targetDate ->
            runCatching {
                val snap = panchangaRepository.getDailyPanchanga(
                    location = prefs.selectedLocation,
                    date = targetDate,
                    monthSystem = prefs.monthSystem,
                    ayanamsha = prefs.ayanamsha,
                    includeExtendedTransits = false
                )
                if (snap.sunriseMs <= 0L || snap.sunsetMs <= snap.sunriseMs) return@mapNotNull null
                val horas = panchangaRepository.computeDailyHoras(snap, snap.sunriseMs + 1_000L)
                snap to horas
            }.getOrNull()
        }
        val navtaraFeedbackActive = prefs.navtaraFeedbackReminderEnabled && prefs.navtaraNakshatraConfigured
        val quietSuppressed = if (daySnapshots.isNotEmpty()) {
            VedicAlertHorizonPlanner.findRulesSuppressedByQuietHours(
                snapshotsWithHoras = daySnapshots,
                rules = rules,
                audioSettings = audio,
                nowMs = nowMs,
                horizonHours = 36,
                agnihotraAlertsEnabled = prefs.agnihotraAlertsEnabled,
                agnihotraReminderMinutes = prefs.agnihotraReminderMinutes,
                navtaraFeedbackEnabled = navtaraFeedbackActive,
                birthNakshatra = prefs.birthNakshatra
            )
        } else {
            emptyList()
        }
        if (quietSuppressed.isNotEmpty()) {
            val namesEn = quietSuppressed.joinToString(", ") { it.titleEn }
            val namesHi = quietSuppressed.joinToString(", ") { it.titleHi }
            checks += NotificationHealthCheckItem(
                id = "quiet_hours_suppression",
                titleEn = "Enabled Rules Suppressed by Quiet Hours",
                titleHi = "शांत समय से कुछ सक्रिय नियम रुके हुए हैं",
                detailEn = "All upcoming triggers in the next 36h fell inside Quiet Hours for: $namesEn.",
                detailHi = "आगामी ३६ घंटों में इनके सभी समय शांत समय (Quiet Hours) के भीतर पड़े: $namesHi।",
                level = HealthCheckLevel.WARNING,
                actionType = HealthActionType.OPEN_QUIET_HOURS_TAB,
                actionLabelEn = "Review Quiet Hours",
                actionLabelHi = "शांत समय देखें"
            )
        }

        // 7. Scheduled Queue Health
        val distinctTypesCount = upcoming.map { it.eventType }.distinct().size
        val enabledRuleCount = rules.count { it.isEnabled } +
            (if (prefs.agnihotraAlertsEnabled) 2 else 0) +
            (if (navtaraFeedbackActive) 1 else 0)
        checks += when {
            !audio.masterEnabled -> NotificationHealthCheckItem(
                id = "scheduled_queue",
                titleEn = "36-Hour Alarm Queue",
                titleHi = "३६-घंटे अलार्म कतार",
                detailEn = "Queue is paused while Master Alerts are OFF.",
                detailHi = "मास्टर अलर्ट बंद होने से कतार विराम पर है।",
                level = HealthCheckLevel.WARNING
            )
            enabledRuleCount > 0 && upcoming.isEmpty() -> NotificationHealthCheckItem(
                id = "scheduled_queue",
                titleEn = "No Upcoming Alarms Scheduled",
                titleHi = "कोई आगामी अलार्म निर्धारित नहीं",
                detailEn = "Rules are enabled but the 36-hour queue is empty. Tap Refresh Schedule to rebuild alarms.",
                detailHi = "नियम चालू हैं पर आगामी कतार खाली है। अलार्म बनाने हेतु शेड्यूल रीफ्रेश करें।",
                level = HealthCheckLevel.CRITICAL,
                actionType = HealthActionType.RESCHEDULE_ALERTS,
                actionLabelEn = "Refresh Schedule",
                actionLabelHi = "शेड्यूल रीफ्रेश"
            )
            else -> NotificationHealthCheckItem(
                id = "scheduled_queue",
                titleEn = "36-Hour Alarm Queue Active",
                titleHi = "३६-घंटे अलार्म कतार सक्रिय",
                detailEn = "${upcoming.size} upcoming triggers across $distinctTypesCount event types.",
                detailHi = "$distinctTypesCount प्रकार के इवेंट्स के ${upcoming.size} अलार्म निर्धारित हैं।",
                level = HealthCheckLevel.PASS
            )
        }

        // 8. Persistent Running Now Status
        val runningChannelOk = liveRunningNotificationManager.isChannelEnabled()
        checks += if (audio.persistentRunningNotificationEnabled && !runningChannelOk) {
            NotificationHealthCheckItem(
                id = "running_now_status",
                titleEn = "Running Now Channel Blocked",
                titleHi = "Running Now चैनल बंद है",
                detailEn = "Running Now is enabled in app, but its system notification channel is turned off.",
                detailHi = "ऐप में Running Now चालू है पर सिस्टम सेटिंग्स में इसका चैनल बंद है।",
                level = HealthCheckLevel.CRITICAL,
                actionType = HealthActionType.OPEN_RUNNING_CHANNEL_SETTINGS,
                actionLabelEn = "Channel Settings",
                actionLabelHi = "चैनल सेटिंग्स"
            )
        } else if (audio.persistentRunningNotificationEnabled) {
            NotificationHealthCheckItem(
                id = "running_now_status",
                titleEn = "Running Now Live Status",
                titleHi = "Running Now लाइव सूचना",
                detailEn = "Pinned high-priority card active with Hora, Sub-Tattva, Nadi & Tithi boundaries.",
                detailHi = "सक्रिय होरा, उप-तत्व, नाड़ी व तिथि सहित स्थायी कार्ड चालू है।",
                level = HealthCheckLevel.PASS
            )
        } else {
            NotificationHealthCheckItem(
                id = "running_now_status",
                titleEn = "Running Now Live Status (Opt-In)",
                titleHi = "Running Now लाइव सूचना (वैकल्पिक)",
                detailEn = "Currently off; can be pinned from the switch above.",
                detailHi = "अभी बंद है; ऊपर दिए स्विच से इसे पिन किया जा सकता है।",
                level = HealthCheckLevel.PASS
            )
        }

        // 9. Offline Bilingual TTS Engine
        val ttsHealth = withTimeoutOrNull(1_500L) { audioController.inspectTtsHealth() }
        checks += when {
            ttsHealth == null || !ttsHealth.initialized -> NotificationHealthCheckItem(
                id = "tts_engine",
                titleEn = "Voice TTS Engine Warming Up / Unavailable",
                titleHi = "बोलकर सूचना (TTS) इंजन अनुपलब्ध या प्रतीक्षारत",
                detailEn = "Notification banners & Vedic tunes still work. Tap Test Alert to verify voice playback on device.",
                detailHi = "बैनर व वैदिक ट्यून काम करेंगे; बोलकर सूचना जाँचने के लिए टेस्ट अलर्ट चलाएँ।",
                level = HealthCheckLevel.WARNING,
                actionType = HealthActionType.RUN_SAMPLE_TEST_ALERT,
                actionLabelEn = "Test Alert",
                actionLabelHi = "टेस्ट अलर्ट"
            )
            !ttsHealth.hindiAvailable && !ttsHealth.englishAvailable -> NotificationHealthCheckItem(
                id = "tts_engine",
                titleEn = "TTS Language Packs Missing",
                titleHi = "TTS भाषा पैक उपलब्ध नहीं",
                detailEn = "Offline TTS initialized without Hindi/English voices installed on device.",
                detailHi = "डिवाइस पर हिन्दी/अंग्रेज़ी ऑफ़लाइन TTS आवाज़ें इंस्टॉल नहीं हैं।",
                level = HealthCheckLevel.WARNING,
                actionType = HealthActionType.RUN_SAMPLE_TEST_ALERT,
                actionLabelEn = "Test Alert",
                actionLabelHi = "टेस्ट अलर्ट"
            )
            !ttsHealth.hindiAvailable -> NotificationHealthCheckItem(
                id = "tts_engine",
                titleEn = "English TTS Ready (Hindi Voice Pack Missing)",
                titleHi = "अंग्रेज़ी TTS तैयार (हिन्दी वॉयस पैक अनुपलब्ध)",
                detailEn = "English TTS works; install Hindi (hi-IN) system TTS data for Devanagari announcements.",
                detailHi = "अंग्रेज़ी TTS तैयार है; देवनागरी बोलकर सूचना हेतु सिस्टम में हिन्दी (hi-IN) TTS पैक इंस्टॉल करें।",
                level = HealthCheckLevel.WARNING,
                actionType = HealthActionType.RUN_SAMPLE_TEST_ALERT,
                actionLabelEn = "Test Alert",
                actionLabelHi = "टेस्ट अलर्ट"
            )
            else -> NotificationHealthCheckItem(
                id = "tts_engine",
                titleEn = "Bilingual Voice & Vedic Tunes Ready",
                titleHi = "द्विभाषी वॉयस व वैदिक ट्यून तैयार",
                detailEn = "Offline Hindi & English TTS voices and synthesized Vedic chimes are ready.",
                detailHi = "ऑफ़लाइन हिन्दी व अंग्रेज़ी TTS आवाज़ें और वैदिक ध्वनियाँ तैयार हैं।",
                level = HealthCheckLevel.PASS,
                actionType = HealthActionType.RUN_SAMPLE_TEST_ALERT,
                actionLabelEn = "Test Alert",
                actionLabelHi = "टेस्ट अलर्ट"
            )
        }

        val overall = when {
            checks.any { it.level == HealthCheckLevel.CRITICAL } -> HealthCheckLevel.CRITICAL
            checks.any { it.level == HealthCheckLevel.WARNING } -> HealthCheckLevel.WARNING
            else -> HealthCheckLevel.PASS
        }

        return NotificationHealthReport(
            overallLevel = overall,
            checks = checks,
            quietSuppressedEnabledEvents = quietSuppressed,
            scheduledCount = upcoming.size,
            distinctScheduledTypesCount = distinctTypesCount,
            alertsChannelEnabled = alertsChannelOk,
            runningNowChannelEnabled = runningChannelOk,
            runningNowEnabled = audio.persistentRunningNotificationEnabled,
            ttsInitialized = ttsHealth?.initialized == true,
            ttsHindiAvailable = ttsHealth?.hindiAvailable == true,
            ttsEnglishAvailable = ttsHealth?.englishAvailable == true,
            checkedAtMs = nowMs
        )
    }

    override suspend fun fireTestAlert(rule: NotificationRule, language: AppLanguage) {
        val nowMs = System.currentTimeMillis()
        val prefs = preferencesRepository.preferences.first()
        val sample = VedicAlertHorizonPlanner.buildSampleTestItem(
            rule = rule,
            nowMs = nowMs,
            timezone = prefs.selectedLocation.timezone
        )
        val audioSettings = notificationStudioRepository.getAudioSettings()

        val title = if (language == AppLanguage.HINDI) sample.titleHi else sample.titleEn
        val body = if (language == AppLanguage.HINDI) sample.bodyHi else sample.bodyEn
        val spokenText = if (language == AppLanguage.HINDI) sample.speechHi else sample.speechEn
        val fallbackSpokenText = if (language == AppLanguage.HINDI) sample.speechEn else sample.speechHi

        postLocalizedNotification(
            notificationId = sample.requestCode,
            title = title,
            body = body,
            openNavtaraFeedback = sample.eventType == VedicAlertEventType.NAVTATA_NAKSHATRA_FEEDBACK
        )

        val recordingPath = if (sample.voiceSource == VoiceSourceType.CUSTOM_RECORDING) {
            sample.voiceRecordingId?.takeIf { it.isNotBlank() }?.let { id ->
                notificationStudioRepository.getVoiceRecording(id)?.filePath
            }
        } else {
            null
        }

        audioController.playFullAlertSequence(
            deliveryMode = sample.deliveryMode,
            tuneSource = sample.tuneSource,
            tuneUriOrId = sample.tuneUriOrId,
            voiceSource = sample.voiceSource,
            customRecordingPath = recordingPath,
            spokenText = spokenText,
            language = language,
            audioSettings = audioSettings,
            ignoreSilentCheck = true,
            fallbackText = fallbackSpokenText,
            isInAppPreview = true
        )
    }

    override fun playTunePreview(
        tuneSource: TuneSourceType,
        tuneUriOrId: String,
        onCompleted: () -> Unit
    ) {
        audioController.playTunePreview(tuneSource, tuneUriOrId, onCompleted)
    }

    override fun stopAudioPreview() {
        audioController.stopAllPlayback()
    }

    override fun speakSampleVoice(
        text: String,
        language: AppLanguage,
        speechRate: Float,
        pitch: Float,
        onCompleted: () -> Unit
    ) {
        schedulerScope.launch {
            runCatching {
                audioController.speakBlocking(
                    text = text,
                    language = language,
                    speechRate = speechRate,
                    pitch = pitch,
                    isInAppPreview = true
                )
            }
            onCompleted()
        }
    }

    override fun startVoiceRecording(displayName: String): Result<String> =
        audioController.startVoiceRecording(displayName)

    override fun stopVoiceRecording(): Result<VoiceRecording> =
        audioController.stopVoiceRecording()

    override fun cancelVoiceRecording() {
        audioController.cancelVoiceRecording()
    }

    override fun playVoiceRecording(filePath: String, onCompleted: () -> Unit) {
        audioController.playVoiceRecording(filePath, onCompleted)
    }

    override fun deleteVoiceRecordingFile(filePath: String) {
        audioController.deleteVoiceFile(filePath)
    }

    override fun warmUpAgnihotraVoice() {
        schedulerScope.launch {
            runCatching {
                val nowMs = System.currentTimeMillis()
                val audioSettings = notificationStudioRepository.getAudioSettings()
                if (audioSettings.masterEnabled && !audioSettings.isManualDndActive(nowMs)) {
                    // Hold a clean quiet corridor during the final 25s before 00:00:00 so no stray
                    // Swara/Nadi/Sub-Tattva audio can start speaking right before Agnihotra mantras.
                    audioController.activateCriticalAgnihotraGuard(durationMs = 35_000L, nowMs = nowMs)
                    audioController.preemptNormalPlayback()
                }
                audioController.warmUpTts(AppLanguage.HINDI)
            }
        }
    }

    /**
     * Checks whether an enabled, unsuppressed, and not-yet-delivered exact Agnihotra sunrise/sunset
     * offering is imminent or currently due around [nowMs] (`[-120s, +45s]`).
     *
     * Returns the exact Agnihotra epoch millis (`> 0L`) when found, or `0L` otherwise.
     * Used by [VedicAlertAlarmReceiver] as a runtime defense-in-depth guard so batched/inexact
     * Android alarms can NEVER announce Nadi/Swara/Hora before Agnihotra mantras.
     */
    suspend fun findImminentUnclaimedAgnihotraTimeMs(nowMs: Long = System.currentTimeMillis()): Long {
        return findImminentUnclaimedAgnihotraCandidate(nowMs)?.eventTimeMs ?: 0L
    }

    /**
     * If an unclaimed exact Agnihotra offering is due right now (`nowMs >= exactTimeMs - 1.5s`),
     * immediately fires it so Agnihotra mantras never wait behind an inexact AlarmManager wakeup.
     */
    suspend fun triggerImminentAgnihotraIfDue(nowMs: Long = System.currentTimeMillis()): Boolean {
        val candidate = findImminentUnclaimedAgnihotraCandidate(nowMs) ?: return false
        val (session, dateIso, eventTimeMs, timezone) = candidate
        if (nowMs < eventTimeMs - 1_500L) return false
        return triggerAgnihotraOfferingIfUnclaimed(
            session = session,
            eventDateIso = dateIso,
            eventTimeMs = eventTimeMs,
            timezone = timezone
        )
    }

    /**
     * Defers a non-Agnihotra alert cleanly to [deferredTriggerMs] (after Agnihotra finishes),
     * updating both Room and AlarmManager so it announces smoothly right after the mantras.
     */
    suspend fun deferAlertTo(item: ScheduledAlertItem, deferredTriggerMs: Long) {
        val safeTriggerMs = maxOf(deferredTriggerMs, System.currentTimeMillis() + 5_000L)
        val updated = item.copy(
            triggerTimeMs = safeTriggerMs,
            status = ScheduledAlertStatus.SCHEDULED,
            updatedAtMs = System.currentTimeMillis()
        )
        cancelAlarm(item)
        runCatching { notificationStudioRepository.upsertScheduledAlert(updated) }
        scheduleAlarm(updated)
    }

    private data class AgnihotraCandidate(
        val session: AgnihotraSession,
        val dateIso: String,
        val eventTimeMs: Long,
        val timezone: String
    )

    private suspend fun findImminentUnclaimedAgnihotraCandidate(nowMs: Long): AgnihotraCandidate? {
        val audioSettings = runCatching { notificationStudioRepository.getAudioSettings() }.getOrNull() ?: return null
        if (!audioSettings.masterEnabled || audioSettings.isManualDndActive(nowMs)) return null
        if (audioSettings.respectSilentAndDnd && audioController.isDeviceInDndInterruptionMode()) return null

        val prefs = runCatching { preferencesRepository.preferences.first() }.getOrNull() ?: return null
        val rules = runCatching { notificationStudioRepository.getAllRules() }.getOrDefault(emptyList())
        val enableSunrise = prefs.agnihotraAlertsEnabled ||
            rules.any { it.eventType == VedicAlertEventType.AGNIHOTRA_SUNRISE && it.isEnabled }
        val enableSunset = prefs.agnihotraAlertsEnabled ||
            rules.any { it.eventType == VedicAlertEventType.AGNIHOTRA_SUNSET && it.isEnabled }
        if (!enableSunrise && !enableSunset) return null

        val tz = prefs.selectedLocation.timezone
        val zone = TimeFormatters.safeZoneId(tz)

        fun isWithinBlockingWindow(eventTimeMs: Long): Boolean =
            eventTimeMs > 0L &&
                nowMs in (eventTimeMs - VedicAlertHorizonPlanner.AGNIHOTRA_PROTECTED_BEFORE_MS)..(eventTimeMs + 45_000L)

        fun isQuietAt(eventTimeMs: Long): Boolean {
            val zdt = Instant.ofEpochMilli(eventTimeMs).atZone(zone)
            val minOfDay = zdt.hour * 60 + zdt.minute
            return audioSettings.isWithinQuietHours(minOfDay) || audioSettings.isManualDndActive(eventTimeMs)
        }

        // Fast path 1: check already-scheduled exact Agnihotra alerts in Room
        val scheduled = runCatching { notificationStudioRepository.observeScheduledAlerts().first() }.getOrDefault(emptyList())
        val imminentScheduled = scheduled
            .filter {
                !it.isAdvanceWarning &&
                    it.status == ScheduledAlertStatus.SCHEDULED &&
                    (it.eventType == VedicAlertEventType.AGNIHOTRA_SUNRISE ||
                        it.eventType == VedicAlertEventType.AGNIHOTRA_SUNSET) &&
                    isWithinBlockingWindow(it.triggerTimeMs) &&
                    !isQuietAt(it.triggerTimeMs) &&
                    !AgnihotraEventDeduplicator.isClaimed(it.id, nowMs)
            }
            .minByOrNull { it.triggerTimeMs }

        if (imminentScheduled != null) {
            val session = if (imminentScheduled.eventType == VedicAlertEventType.AGNIHOTRA_SUNRISE) {
                AgnihotraSession.SUNRISE
            } else {
                AgnihotraSession.SUNSET
            }
            val dateIso = Instant.ofEpochMilli(imminentScheduled.triggerTimeMs).atZone(zone).toLocalDate().toString()
            return AgnihotraCandidate(session, dateIso, imminentScheduled.triggerTimeMs, tz)
        }

        // Fast path 2: fallback to today's snapshot (protects against near-sunrise reschedule gaps)
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val todaySnap = runCatching {
            panchangaRepository.getDailyPanchanga(
                location = prefs.selectedLocation,
                date = today,
                monthSystem = prefs.monthSystem,
                ayanamsha = prefs.ayanamsha,
                includeExtendedTransits = false
            )
        }.getOrNull() ?: return null

        val checks = buildList {
            if (enableSunrise) add(AgnihotraSession.SUNRISE to todaySnap.sunriseMs)
            if (enableSunset) add(AgnihotraSession.SUNSET to todaySnap.sunsetMs)
        }
        for ((session, eventTimeMs) in checks) {
            if (!isWithinBlockingWindow(eventTimeMs) || isQuietAt(eventTimeMs)) continue
            val canonicalId = AgnihotraMantraCatalog.canonicalEventKey(session, todaySnap.dateIso, 0)
            if (AgnihotraEventDeduplicator.isClaimed(canonicalId, nowMs)) continue
            val existing = runCatching { notificationStudioRepository.getScheduledAlertById(canonicalId) }.getOrNull()
            if (existing?.status == ScheduledAlertStatus.DELIVERED) continue
            return AgnihotraCandidate(session, todaySnap.dateIso, eventTimeMs, todaySnap.timezone)
        }
        return null
    }

    override suspend fun triggerAgnihotraOfferingIfUnclaimed(
        session: AgnihotraSession,
        eventDateIso: String,
        eventTimeMs: Long,
        timezone: String
    ): Boolean {
        val prefs = preferencesRepository.preferences.first()
        if (!prefs.agnihotraAlertsEnabled) return false

        val audioSettings = notificationStudioRepository.getAudioSettings()
        if (!audioSettings.masterEnabled) return false

        val nowMs = System.currentTimeMillis()
        if (audioSettings.isManualDndActive(nowMs)) return false

        val zone = TimeFormatters.safeZoneId(timezone)
        val localNow = Instant.ofEpochMilli(nowMs).atZone(zone)
        val minuteOfDay = localNow.hour * 60 + localNow.minute
        if (audioSettings.isWithinQuietHours(minuteOfDay)) return false
        if (audioSettings.respectSilentAndDnd && audioController.isDeviceInDndInterruptionMode()) return false

        val canonicalId = AgnihotraMantraCatalog.canonicalEventKey(session, eventDateIso, 0)
        val scheduledItem = runCatching {
            notificationStudioRepository.getScheduledAlertById(canonicalId)
        }.getOrNull()
        if (scheduledItem?.status == ScheduledAlertStatus.DELIVERED) return false

        if (!AgnihotraEventDeduplicator.tryClaim(canonicalId, nowMs)) return false

        runCatching {
            if (scheduledItem != null) {
                notificationStudioRepository.markAlertStatus(canonicalId, ScheduledAlertStatus.DELIVERED, nowMs)
            }
        }

        // Reserve exclusive audio priority immediately before posting notification or speaking
        audioController.activateCriticalAgnihotraGuard(60_000L, nowMs)
        audioController.preemptNormalPlayback()

        val isHindi = prefs.language == AppLanguage.HINDI
        val title = if (session == AgnihotraSession.SUNRISE) {
            if (isHindi) "प्रातः अग्निहोत्र (सूर्योदय)" else "Morning Agnihotra (Sunrise)"
        } else {
            if (isHindi) "सायंकाल अग्निहोत्र (सूर्यास्त)" else "Evening Agnihotra (Sunset)"
        }
        val bannerHi = AgnihotraMantraCatalog.offeringBannerHi(session)
        val timeStr = TimeFormatters.formatLocalizedDateTimeWithSeconds(eventTimeMs, timezone, isHindi)
        val body = if (isHindi) "$bannerHi\nसमय: $timeStr" else "$bannerHi\nTime: $timeStr"
        val notificationId = scheduledItem?.requestCode ?: (70_000 + kotlin.math.abs(canonicalId.hashCode()) % 10_000)

        postLocalizedNotification(
            notificationId = notificationId,
            title = title,
            body = body,
            isAgnihotraExact = true
        )

        if (!audioController.shouldSuppressForDeviceAudioState(audioSettings, nowMs)) {
            audioController.playFullAlertSequence(
                deliveryMode = AlertDeliveryMode.VOICE_ONLY,
                tuneSource = TuneSourceType.BUILTIN_VEDIC,
                tuneUriOrId = BuiltinVedicTone.SHANKH_RESONANCE.id,
                voiceSource = VoiceSourceType.BUILTIN_TTS,
                customRecordingPath = null,
                spokenText = AgnihotraMantraCatalog.encodedMantraSpeech(session),
                language = AppLanguage.HINDI,
                audioSettings = audioSettings,
                ignoreSilentCheck = false,
                fallbackText = null,
                isInAppPreview = false,
                isCriticalPriority = true
            )
        } else {
            audioController.clearCriticalAgnihotraGuard()
        }
        return true
    }

    fun buildAlertNotification(
        notificationId: Int,
        title: String,
        body: String,
        openNavtaraFeedback: Boolean = false,
        isAgnihotraExact: Boolean = false,
        suppressOsSound: Boolean = false
    ): Notification {
        ensureChannelExists()
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (openNavtaraFeedback) {
                putExtra(EXTRA_OPEN_NAVTATA_FEEDBACK, true)
            }
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val channelId = if (isAgnihotraExact) CHANNEL_ID_AGNIHOTRA else CHANNEL_ID
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(com.mahavtaar.panchanga.ui.R.drawable.ic_notification_panchanga)
            .setColor(0xFFC25E00.toInt())
            .setSubText(context.getString(R.string.app_name))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (isAgnihotraExact) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (isAgnihotraExact) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
        if (suppressOsSound) {
            builder.setSilent(true)
        } else {
            builder
                .setDefaults(NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
                .setVibrate(ALERT_VIBRATION_PATTERN)
        }
        return builder.build()
    }

    fun buildAnnouncementForegroundNotification(
        activeTitle: String,
        language: AppLanguage = AppLanguage.ENGLISH
    ): Notification {
        ensureChannelExists()
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            VedicAnnouncementService.FGS_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val statusTitle = if (language == AppLanguage.HINDI) {
            "वैदिक सूचना प्रसारण सक्रिय"
        } else {
            "Speaking Vedic Alert"
        }
        return NotificationCompat.Builder(context, CHANNEL_ID_SERVICE)
            .setSmallIcon(com.mahavtaar.panchanga.ui.R.drawable.ic_notification_panchanga)
            .setContentTitle(statusTitle)
            .setContentText(activeTitle)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(contentIntent)
            .build()
    }

    fun postLocalizedNotification(
        notificationId: Int,
        title: String,
        body: String,
        openNavtaraFeedback: Boolean = false,
        isAgnihotraExact: Boolean = false,
        suppressOsSound: Boolean = false
    ) {
        if (!hasNotificationPermission()) return
        val notification = buildAlertNotification(
            notificationId = notificationId,
            title = title,
            body = body,
            openNavtaraFeedback = openNavtaraFeedback,
            isAgnihotraExact = isAgnihotraExact,
            suppressOsSound = suppressOsSound
        )
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    private fun scheduleAlarm(item: ScheduledAlertItem) {
        val am = alarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(item.id, item.requestCode)
        val isExactAgnihotraOffering = !item.isAdvanceWarning &&
            (item.eventType == VedicAlertEventType.AGNIHOTRA_SUNRISE ||
                item.eventType == VedicAlertEventType.AGNIHOTRA_SUNSET)
        runCatching {
            if (canScheduleExactAlarms()) {
                if (isExactAgnihotraOffering) {
                    // Reserve AlarmManager.setAlarmClock exclusively for exact 00:00:00 Agnihotra
                    // sunrise/sunset mantras so Android wakes the device from deep Doze at the
                    // exact millisecond without competition from routine Swara/Hora/Sub-Tattva alarms.
                    val showIntent = PendingIntent.getActivity(
                        context,
                        item.requestCode,
                        Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    runCatching {
                        am.setAlarmClock(
                            AlarmManager.AlarmClockInfo(item.triggerTimeMs, showIntent),
                            pendingIntent
                        )
                    }.onFailure {
                        am.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            item.triggerTimeMs,
                            pendingIntent
                        )
                    }
                } else {
                    am.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        item.triggerTimeMs,
                        pendingIntent
                    )
                }
            } else {
                am.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    item.triggerTimeMs,
                    pendingIntent
                )
            }
        }
    }

    private fun cancelAlarm(item: ScheduledAlertItem) {
        val am = alarmManager ?: return
        val intent = Intent(context, VedicAlertAlarmReceiver::class.java).apply {
            action = "com.mahavtaar.panchanga.ACTION_VEDIC_ALERT"
            data = Uri.parse("mahavtaar://vedic-alert/${item.id}")
            putExtra(EXTRA_ALERT_ID, item.id)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            item.requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            runCatching { am.cancel(pi) }
            runCatching { pi.cancel() }
        }
    }

    private fun buildAlarmPendingIntent(alertId: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, VedicAlertAlarmReceiver::class.java).apply {
            action = "com.mahavtaar.panchanga.ACTION_VEDIC_ALERT"
            data = Uri.parse("mahavtaar://vedic-alert/$alertId")
            putExtra(EXTRA_ALERT_ID, alertId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
