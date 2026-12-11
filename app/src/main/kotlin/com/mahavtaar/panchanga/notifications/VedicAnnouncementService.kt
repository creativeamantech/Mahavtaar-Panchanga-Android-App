package com.mahavtaar.panchanga.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import com.mahavtaar.panchanga.core.TimeFormatters
import com.mahavtaar.panchanga.data.audio.VedicVoiceAudioController
import com.mahavtaar.panchanga.domain.model.AlertDeliveryMode
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.TuneSourceType
import com.mahavtaar.panchanga.domain.model.VoiceSourceType
import com.mahavtaar.panchanga.domain.repository.NotificationStudioRepository
import com.mahavtaar.panchanga.domain.repository.UserPreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

/**
 * Short-lived mediaPlayback Foreground Service that keeps the app process awake and exempt
 * from Android background process freezing while sequential Vedic tune + TTS voice alerts play.
 */
@AndroidEntryPoint
class VedicAnnouncementService : Service() {

    companion object {
        const val FGS_NOTIFICATION_ID = 44_960
        const val EXTRA_NOTIFICATION_ID = "extra_notif_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_SPEECH = "extra_speech"
        const val EXTRA_FALLBACK_SPEECH = "extra_fallback_speech"
        const val EXTRA_LANGUAGE = "extra_language"
        const val EXTRA_DELIVERY_MODE = "extra_delivery_mode"
        const val EXTRA_TUNE_SOURCE = "extra_tune_source"
        const val EXTRA_TUNE_URI = "extra_tune_uri"
        const val EXTRA_VOICE_SOURCE = "extra_voice_source"
        const val EXTRA_RECORDING_PATH = "extra_recording_path"
        const val EXTRA_IS_HIGH_PRIORITY = "extra_is_high_priority"

        fun createIntent(
            context: Context,
            notificationId: Int,
            title: String,
            body: String,
            speech: String,
            fallbackSpeech: String,
            language: AppLanguage,
            deliveryMode: AlertDeliveryMode,
            tuneSource: TuneSourceType,
            tuneUriOrId: String,
            voiceSource: VoiceSourceType,
            recordingPath: String?,
            isHighPriority: Boolean = false
        ): Intent = Intent(context, VedicAnnouncementService::class.java).apply {
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_SPEECH, speech)
            putExtra(EXTRA_FALLBACK_SPEECH, fallbackSpeech)
            putExtra(EXTRA_LANGUAGE, language.name)
            putExtra(EXTRA_DELIVERY_MODE, deliveryMode.name)
            putExtra(EXTRA_TUNE_SOURCE, tuneSource.name)
            putExtra(EXTRA_TUNE_URI, tuneUriOrId)
            putExtra(EXTRA_VOICE_SOURCE, voiceSource.name)
            putExtra(EXTRA_IS_HIGH_PRIORITY, isHighPriority)
            if (!recordingPath.isNullOrBlank()) {
                putExtra(EXTRA_RECORDING_PATH, recordingPath)
            }
        }
    }

    @Inject
    lateinit var audioController: VedicVoiceAudioController

    @Inject
    lateinit var notificationStudioRepository: NotificationStudioRepository

    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var notificationScheduler: PanchangaNotificationScheduler

    private data class AnnouncementRequest(
        val speech: String,
        val fallbackSpeech: String,
        val language: AppLanguage,
        val deliveryMode: AlertDeliveryMode,
        val tuneSource: TuneSourceType,
        val tuneUriOrId: String,
        val voiceSource: VoiceSourceType,
        val recordingPath: String?,
        val isHighPriority: Boolean = false,
        val hasRetriedAfterPreemption: Boolean = false
    )

    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + exceptionHandler)
    private val activeTasks = AtomicInteger(0)
    private val playbackMutex = Mutex()
    private val lifecycleLock = Any()
    private val pendingQueue = ArrayDeque<AnnouncementRequest>()

    @Volatile
    private var latestStartId: Int = 0

    @Volatile
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Mahavtaar Panchanga" }
        val request = AnnouncementRequest(
            speech = intent?.getStringExtra(EXTRA_SPEECH).orEmpty(),
            fallbackSpeech = intent?.getStringExtra(EXTRA_FALLBACK_SPEECH).orEmpty(),
            language = intent?.getStringExtra(EXTRA_LANGUAGE)?.let {
                runCatching { AppLanguage.valueOf(it) }.getOrNull()
            } ?: AppLanguage.ENGLISH,
            deliveryMode = intent?.getStringExtra(EXTRA_DELIVERY_MODE)?.let {
                runCatching { AlertDeliveryMode.valueOf(it) }.getOrNull()
            } ?: AlertDeliveryMode.TUNE_AND_VOICE,
            tuneSource = intent?.getStringExtra(EXTRA_TUNE_SOURCE)?.let {
                runCatching { TuneSourceType.valueOf(it) }.getOrNull()
            } ?: TuneSourceType.BUILTIN_VEDIC,
            tuneUriOrId = intent?.getStringExtra(EXTRA_TUNE_URI).orEmpty(),
            voiceSource = intent?.getStringExtra(EXTRA_VOICE_SOURCE)?.let {
                runCatching { VoiceSourceType.valueOf(it) }.getOrNull()
            } ?: VoiceSourceType.BUILTIN_TTS,
            recordingPath = intent?.getStringExtra(EXTRA_RECORDING_PATH),
            isHighPriority = intent?.getBooleanExtra(EXTRA_IS_HIGH_PRIORITY, false) ?: false
        )

        // Use a dedicated transient FGS notification ID so individual alert banners posted by
        // VedicAlertAlarmReceiver for simultaneous events are never overwritten or detached.
        val statusNotification = notificationScheduler.buildAnnouncementForegroundNotification(title, request.language)
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, FGS_NOTIFICATION_ID, statusNotification, fgType)
        }

        synchronized(lifecycleLock) {
            latestStartId = startId
            if (request.isHighPriority) {
                // Exact Agnihotra mantras jump ahead of all queued Swara/Hora/Panchanga announcements
                pendingQueue.addFirst(request)
                audioController.activateCriticalAgnihotraGuard(60_000L)
                audioController.preemptNormalPlayback()
            } else {
                pendingQueue.addLast(request)
            }
            activeTasks.incrementAndGet()
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            val wl = wakeLock ?: runCatching {
                pm?.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "mahavtaar:vedic_announcement_service"
                )?.apply {
                    setReferenceCounted(false)
                }
            }.getOrNull().also { wakeLock = it }
            runCatching { wl?.acquire(120_000L) }
        }

        launchQueueDrain()
        return START_NOT_STICKY
    }

    private fun launchQueueDrain() {
        serviceScope.launch {
            try {
                // Wait outside playbackMutex if only non-critical items remain while critical
                // Agnihotra playback/guard is active, so an incoming Agnihotra request acquires
                // playbackMutex with zero wait time.
                var waitedMs = 0L
                while (waitedMs < 60_000L) {
                    val hasUrgent = synchronized(lifecycleLock) {
                        pendingQueue.any { it.isHighPriority }
                    }
                    if (hasUrgent || !audioController.isCriticalPlaybackOrGuardActive()) break
                    delay(200L)
                    waitedMs += 200L
                }

                var reenqueueAfterPreemption: AnnouncementRequest? = null

                playbackMutex.withLock {
                    val nextReq = synchronized(lifecycleLock) {
                        val highIdx = pendingQueue.indexOfFirst { it.isHighPriority }
                        if (highIdx >= 0) pendingQueue.removeAt(highIdx) else pendingQueue.removeFirstOrNull()
                    } ?: return@withLock

                    // If a non-critical alert was dequeued right as Agnihotra guard activated,
                    // put it back so Agnihotra runs first and this Nadi/Swara alert speaks cleanly after.
                    if (!nextReq.isHighPriority && audioController.isCriticalPlaybackOrGuardActive()) {
                        if (!nextReq.hasRetriedAfterPreemption) {
                            reenqueueAfterPreemption = nextReq.copy(hasRetriedAfterPreemption = true)
                        }
                        return@withLock
                    }

                    val audioSettings = notificationStudioRepository.getAudioSettings()
                    val prefs = preferencesRepository.preferences.first()
                    val zone = TimeFormatters.safeZoneId(prefs.selectedLocation.timezone)
                    val nowMs = System.currentTimeMillis()
                    val localNow = Instant.ofEpochMilli(nowMs).atZone(zone)
                    val minuteOfDay = localNow.hour * 60 + localNow.minute

                    // Re-check right after async DataStore/Room reads before grabbing audio
                    if (!nextReq.isHighPriority && audioController.isCriticalPlaybackOrGuardActive(nowMs)) {
                        if (!nextReq.hasRetriedAfterPreemption) {
                            reenqueueAfterPreemption = nextReq.copy(hasRetriedAfterPreemption = true)
                        }
                        return@withLock
                    }

                    if (audioSettings.masterEnabled &&
                        !audioSettings.isManualDndActive(nowMs) &&
                        !audioSettings.isWithinQuietHours(minuteOfDay)
                    ) {
                        audioController.playFullAlertSequence(
                            deliveryMode = nextReq.deliveryMode,
                            tuneSource = nextReq.tuneSource,
                            tuneUriOrId = nextReq.tuneUriOrId,
                            voiceSource = nextReq.voiceSource,
                            customRecordingPath = nextReq.recordingPath,
                            spokenText = nextReq.speech,
                            language = nextReq.language,
                            audioSettings = audioSettings,
                            ignoreSilentCheck = false,
                            fallbackText = nextReq.fallbackSpeech,
                            isInAppPreview = false,
                            isCriticalPriority = nextReq.isHighPriority
                        )

                        // If Agnihotra arrived mid-speech and preempted this Nadi/Swara announcement,
                        // replay it once cleanly AFTER the Agnihotra mantras finish.
                        if (!nextReq.isHighPriority &&
                            !nextReq.hasRetriedAfterPreemption &&
                            audioController.isCriticalPlaybackOrGuardActive()
                        ) {
                            reenqueueAfterPreemption = nextReq.copy(hasRetriedAfterPreemption = true)
                        }
                    }
                }

                val retryReq = reenqueueAfterPreemption
                if (retryReq != null) {
                    synchronized(lifecycleLock) {
                        pendingQueue.addLast(retryReq)
                        activeTasks.incrementAndGet()
                    }
                    launchQueueDrain()
                }
            } finally {
                synchronized(lifecycleLock) {
                    val remaining = activeTasks.decrementAndGet()
                    if (remaining <= 0) {
                        runCatching {
                            if (wakeLock?.isHeld == true) {
                                wakeLock?.release()
                            }
                        }
                        runCatching {
                            ServiceCompat.stopForeground(
                                this@VedicAnnouncementService,
                                ServiceCompat.STOP_FOREGROUND_REMOVE
                            )
                        }
                        stopSelf(latestStartId)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        serviceScope.cancel()
        super.onDestroy()
    }
}
