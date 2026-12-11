package com.mahavtaar.panchanga.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.mahavtaar.panchanga.core.TimeFormatters
import com.mahavtaar.panchanga.data.audio.VedicVoiceAudioController
import com.mahavtaar.panchanga.domain.model.AgnihotraEventDeduplicator
import com.mahavtaar.panchanga.domain.model.AlertDeliveryMode
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.ScheduledAlertStatus
import com.mahavtaar.panchanga.domain.model.VedicAlertEventType
import com.mahavtaar.panchanga.domain.model.VoiceSourceType
import com.mahavtaar.panchanga.domain.repository.NotificationStudioRepository
import com.mahavtaar.panchanga.domain.repository.UserPreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import javax.inject.Inject

/**
 * Receives scheduled exact Vedic transition alarms, acquires a CPU wake lock so screen-off
 * devices never delay delivery, posts the bilingual Hindi/English notification banner, and
 * launches [VedicAnnouncementService] so custom tune + TTS voice playback completes uninterrupted.
 */
@AndroidEntryPoint
class VedicAlertAlarmReceiver : BroadcastReceiver() {

    companion object {
        private val receiverExceptionHandler = CoroutineExceptionHandler { _, _ -> }
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + receiverExceptionHandler)
        private val recentDeliveries = java.util.concurrent.ConcurrentHashMap<String, Long>()
    }

    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var notificationStudioRepository: NotificationStudioRepository

    @Inject
    lateinit var audioController: VedicVoiceAudioController

    @Inject
    lateinit var notificationScheduler: PanchangaNotificationScheduler

    override fun onReceive(context: Context, intent: Intent) {
        handleReceive(context, intent)
    }

    internal fun handleReceive(context: Context, intent: Intent) {
        val alertId = intent.getStringExtra(PanchangaNotificationScheduler.EXTRA_ALERT_ID) ?: return
        val pendingResult = runCatching { goAsync() }.getOrNull()

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = runCatching {
            powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "mahavtaar:vedic_alert_wakelock"
            )?.apply {
                setReferenceCounted(false)
                acquire(15_000L)
            }
        }.getOrNull()

        receiverScope.launch {
            try {
                val item = notificationStudioRepository.getScheduledAlertById(alertId) ?: return@launch
                if (item.status == ScheduledAlertStatus.DELIVERED) return@launch

                val nowMs = System.currentTimeMillis()
                val isAgnihotra = item.eventType == VedicAlertEventType.AGNIHOTRA_SUNRISE ||
                    item.eventType == VedicAlertEventType.AGNIHOTRA_SUNSET
                val isExactAgnihotraOffering = isAgnihotra && !item.isAdvanceWarning

                // Immediately preempt any competing Swara/Hora/Sub-Tattva audio the instant an exact
                // Agnihotra sunrise/sunset alarm wakes up so there is zero delay at 00:00:00.
                if (isExactAgnihotraOffering) {
                    audioController.activateCriticalAgnihotraGuard(60_000L, nowMs)
                    audioController.preemptNormalPlayback()
                } else if (!isAgnihotra) {
                    // Defense-in-depth #1: If a stale/batched alarm wakes up prematurely for an alert
                    // that was deferred after Agnihotra (triggerTimeMs > nominal trigger + 15s),
                    // re-arm it for its true deferred time instead of letting Nadi/Swara speak early.
                    val nominalTriggerMs = if (item.isAdvanceWarning && item.leadTimeMinutes > 0) {
                        item.eventStartTimeMs - item.leadTimeMinutes * 60_000L
                    } else {
                        item.eventStartTimeMs
                    }
                    val isAgnihotraDeferredAlert = item.triggerTimeMs > nominalTriggerMs + 15_000L
                    if (isAgnihotraDeferredAlert && item.triggerTimeMs > nowMs + 15_000L) {
                        notificationScheduler.deferAlertTo(item, item.triggerTimeMs)
                        return@launch
                    }

                    // Defense-in-depth #2: If an unclaimed exact Agnihotra offering is imminent or due
                    // right now (e.g. Android inexact alarm batching woke Swara/Nadi/Hora first!),
                    // ALWAYS defer this Nadi/Swara/Hora alert to +90s AFTER Agnihotra — and if Agnihotra
                    // is due right now, fire Agnihotra FIRST immediately!
                    val imminentAgniMs = notificationScheduler.findImminentUnclaimedAgnihotraTimeMs(nowMs)
                    if (imminentAgniMs > 0L) {
                        val deferredMs = maxOf(
                            imminentAgniMs + com.mahavtaar.panchanga.data.notifications.VedicAlertHorizonPlanner.AGNIHOTRA_COLLISION_DEFER_MS,
                            nowMs + 60_000L
                        )
                        notificationScheduler.deferAlertTo(item, deferredMs)
                        if (nowMs >= imminentAgniMs - 1_500L) {
                            receiverScope.launch {
                                runCatching { notificationScheduler.triggerImminentAgnihotraIfDue(nowMs) }
                            }
                        }
                        return@launch
                    }
                }

                // Deduplicate strictly by unique alert instance ID so two distinct events occurring at the exact
                // same second (e.g. Ekadashi + Major Festival or Sunrise + Vara Tattva) are BOTH delivered.
                if (recentDeliveries.size > 64) {
                    recentDeliveries.entries.removeIf { (_, ts) -> (nowMs - ts) > 120_000L }
                }
                val prevDeliveredAt = recentDeliveries.put(item.id, nowMs)
                if (prevDeliveredAt != null && (nowMs - prevDeliveredAt) < 45_000L) {
                    notificationStudioRepository.markAlertStatus(alertId, ScheduledAlertStatus.DELIVERED, nowMs)
                    return@launch
                }
                if (isAgnihotra && !AgnihotraEventDeduplicator.tryClaim(item.id, nowMs)) {
                    notificationStudioRepository.markAlertStatus(alertId, ScheduledAlertStatus.DELIVERED, nowMs)
                    return@launch
                }

                val audioSettings = notificationStudioRepository.getAudioSettings()

                if (!audioSettings.masterEnabled) {
                    if (isExactAgnihotraOffering) audioController.clearCriticalAgnihotraGuard()
                    notificationStudioRepository.markAlertStatus(alertId, ScheduledAlertStatus.SUPPRESSED_QUIET, nowMs)
                    return@launch
                }

                if (audioSettings.isManualDndActive(nowMs)) {
                    if (isExactAgnihotraOffering) audioController.clearCriticalAgnihotraGuard()
                    notificationStudioRepository.markAlertStatus(alertId, ScheduledAlertStatus.SUPPRESSED_DND, nowMs)
                    return@launch
                }

                val prefs = preferencesRepository.preferences.first()
                val zone = TimeFormatters.safeZoneId(prefs.selectedLocation.timezone)
                val localNow = Instant.ofEpochMilli(nowMs).atZone(zone)
                val minuteOfDay = localNow.hour * 60 + localNow.minute

                if (audioSettings.isWithinQuietHours(minuteOfDay)) {
                    if (isExactAgnihotraOffering) audioController.clearCriticalAgnihotraGuard()
                    notificationStudioRepository.markAlertStatus(alertId, ScheduledAlertStatus.SUPPRESSED_QUIET, nowMs)
                    return@launch
                }

                if (audioSettings.respectSilentAndDnd && audioController.isDeviceInDndInterruptionMode()) {
                    if (isExactAgnihotraOffering) audioController.clearCriticalAgnihotraGuard()
                    notificationStudioRepository.markAlertStatus(alertId, ScheduledAlertStatus.SUPPRESSED_DND, nowMs)
                    return@launch
                }

                val isHindi = prefs.language == AppLanguage.HINDI
                val title = if (isHindi) item.titleHi else item.titleEn
                val body = if (isHindi) item.bodyHi else item.bodyEn
                val speech = if (isAgnihotra) item.speechHi else if (isHindi) item.speechHi else item.speechEn
                val fallbackSpeech = if (isAgnihotra) "" else if (isHindi) item.speechEn else item.speechHi
                val speechLanguage = if (isAgnihotra) AppLanguage.HINDI else prefs.language
                val suppressedByDeviceAudio = audioController.shouldSuppressForDeviceAudioState(audioSettings, nowMs)
                val recordingPath = if (item.voiceSource == VoiceSourceType.CUSTOM_RECORDING) {
                    item.voiceRecordingId?.takeIf { it.isNotBlank() }?.let { recId ->
                        notificationStudioRepository.getVoiceRecording(recId)?.filePath
                    }
                } else {
                    null
                }

                // For exact Agnihotra offering, launch the audio ForegroundService FIRST (before Room DB writes
                // or widget updates) so mantras begin right at 00:00:00 with zero overhead.
                var startedForeground = false
                val shouldPlayAudio = !suppressedByDeviceAudio && item.deliveryMode != AlertDeliveryMode.SILENT_BANNER
                val serviceIntent = if (shouldPlayAudio) {
                    VedicAnnouncementService.createIntent(
                        context = context.applicationContext,
                        notificationId = item.requestCode,
                        title = title,
                        body = body,
                        speech = speech,
                        fallbackSpeech = fallbackSpeech,
                        language = speechLanguage,
                        deliveryMode = item.deliveryMode,
                        tuneSource = item.tuneSource,
                        tuneUriOrId = item.tuneUriOrId,
                        voiceSource = item.voiceSource,
                        recordingPath = recordingPath,
                        isHighPriority = isExactAgnihotraOffering
                    )
                } else {
                    null
                }

                if (isExactAgnihotraOffering && serviceIntent != null) {
                    startedForeground = runCatching {
                        ContextCompat.startForegroundService(context.applicationContext, serviceIntent)
                    }.isSuccess
                }

                // Post visual notification banner (uses dedicated silent-OS-ding high-priority channel for
                // exact Agnihotra; suppresses OS ding on any non-Agnihotra banner arriving during active Agnihotra).
                val suppressBannerDing = !isExactAgnihotraOffering && audioController.isCriticalPlaybackOrGuardActive(nowMs)
                notificationScheduler.postLocalizedNotification(
                    notificationId = item.requestCode,
                    title = title,
                    body = body,
                    openNavtaraFeedback = item.eventType == VedicAlertEventType.NAVTATA_NAKSHATRA_FEEDBACK,
                    isAgnihotraExact = isExactAgnihotraOffering,
                    suppressOsSound = suppressBannerDing
                )

                if (suppressedByDeviceAudio) {
                    if (isExactAgnihotraOffering) audioController.clearCriticalAgnihotraGuard()
                    notificationStudioRepository.markAlertStatus(alertId, ScheduledAlertStatus.SUPPRESSED_DND, nowMs)
                    notificationScheduler.topUpHorizonAsyncIfNeeded()
                    return@launch
                }

                notificationStudioRepository.markAlertStatus(alertId, ScheduledAlertStatus.DELIVERED, nowMs)
                notificationScheduler.topUpHorizonAsyncIfNeeded()

                if (!isExactAgnihotraOffering && serviceIntent != null) {
                    startedForeground = runCatching {
                        ContextCompat.startForegroundService(context.applicationContext, serviceIntent)
                    }.isSuccess
                }

                // Refresh Home Screen live widgets asynchronously so they NEVER delay exact-time Agnihotra audio
                receiverScope.launch {
                    runCatching {
                        com.mahavtaar.panchanga.widget.WidgetUpdateHelper.updateAllWidgets(context.applicationContext)
                    }
                }

                if (shouldPlayAudio && !startedForeground) {
                    // Fallback if FGS is blocked on an edge OEM device without exact alarm exemption
                    withTimeoutOrNull(if (isAgnihotra) 24_000L else 8_000L) {
                        audioController.playFullAlertSequence(
                            deliveryMode = item.deliveryMode,
                            tuneSource = item.tuneSource,
                            tuneUriOrId = item.tuneUriOrId,
                            voiceSource = item.voiceSource,
                            customRecordingPath = recordingPath,
                            spokenText = speech,
                            language = speechLanguage,
                            audioSettings = audioSettings,
                            ignoreSilentCheck = false,
                            fallbackText = fallbackSpeech,
                            isInAppPreview = false,
                            isCriticalPriority = isExactAgnihotraOffering
                        )
                    }
                }
            } finally {
                runCatching { pendingResult?.finish() }
                runCatching {
                    if (wakeLock?.isHeld == true) {
                        wakeLock.release()
                    }
                }
            }
        }
    }
}
