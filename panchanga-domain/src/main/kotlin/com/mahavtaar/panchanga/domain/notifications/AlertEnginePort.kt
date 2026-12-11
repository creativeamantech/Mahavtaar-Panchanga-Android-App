package com.mahavtaar.panchanga.domain.notifications

import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.NotificationRule
import com.mahavtaar.panchanga.domain.model.TuneSourceType
import com.mahavtaar.panchanga.domain.model.VoiceRecording

/**
 * Abstraction exposed to feature modules so Notification Studio UI can trigger
 * alarm horizon rescheduling, live tune/voice previews, voice recording, and test alerts
 * without depending directly on the :app module.
 */
interface AlertEnginePort {
    fun canScheduleExactAlarms(): Boolean
    fun hasNotificationPermission(): Boolean
    suspend fun rescheduleAllAlerts(): Int
    suspend fun syncRunningNowNotification()
    suspend fun fireTestAlert(rule: NotificationRule, language: AppLanguage)

    fun playTunePreview(tuneSource: TuneSourceType, tuneUriOrId: String, onCompleted: () -> Unit = {})
    fun stopAudioPreview()
    fun speakSampleVoice(text: String, language: AppLanguage, speechRate: Float, pitch: Float, onCompleted: () -> Unit = {})

    fun startVoiceRecording(displayName: String): Result<String>
    fun stopVoiceRecording(): Result<VoiceRecording>
    fun cancelVoiceRecording()
    fun playVoiceRecording(filePath: String, onCompleted: () -> Unit = {})
    fun deleteVoiceRecordingFile(filePath: String)

    /**
     * Pre-warms the offline Hindi TTS engine shortly before exact 00:00:00 Agnihotra sunrise/sunset
     * so mantras speak with near-zero cold-start latency right at the exact second.
     */
    fun warmUpAgnihotraVoice() {}

    /**
     * Foreground exact-time Agnihotra offering trigger used if the Agnihotra screen hits 00:00:00
     * before or without an exact AlarmManager broadcast. Deduplicates against [VedicAlertAlarmReceiver]
     * via [com.mahavtaar.panchanga.domain.model.AgnihotraEventDeduplicator] and respects Quiet Hours & DND.
     */
    suspend fun triggerAgnihotraOfferingIfUnclaimed(
        session: com.mahavtaar.panchanga.domain.model.AgnihotraSession,
        eventDateIso: String,
        eventTimeMs: Long,
        timezone: String
    ): Boolean = false

    suspend fun runHealthCheck(): com.mahavtaar.panchanga.domain.model.NotificationHealthReport =
        com.mahavtaar.panchanga.domain.model.NotificationHealthReport()
}

