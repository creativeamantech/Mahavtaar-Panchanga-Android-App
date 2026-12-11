package com.mahavtaar.panchanga.feature.daily

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mahavtaar.panchanga.core.TimeFormatters
import com.mahavtaar.panchanga.data.session.PanchangaSessionHolder
import com.mahavtaar.panchanga.domain.model.AgnihotraCardState
import com.mahavtaar.panchanga.domain.model.AgnihotraCountdownCalculator
import com.mahavtaar.panchanga.domain.model.AgnihotraEventDeduplicator
import com.mahavtaar.panchanga.domain.model.AgnihotraMantraCatalog
import com.mahavtaar.panchanga.domain.model.AgnihotraPhase
import com.mahavtaar.panchanga.domain.model.AgnihotraSession
import com.mahavtaar.panchanga.domain.model.AlertAudioSettings
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.CityLocation
import com.mahavtaar.panchanga.domain.model.PanchangaSnapshot
import com.mahavtaar.panchanga.domain.model.UserPreferences
import com.mahavtaar.panchanga.domain.notifications.AlertEnginePort
import com.mahavtaar.panchanga.domain.repository.NotificationStudioRepository
import com.mahavtaar.panchanga.domain.repository.PanchangaRepository
import com.mahavtaar.panchanga.domain.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class AgnihotraUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val location: CityLocation = UserPreferences().selectedLocation,
    val selectedDate: LocalDate = LocalDate.now(),
    val isViewingToday: Boolean = true,
    val currentDateIso: String = "",
    val formattedDate: String = "",
    val use24HourFormat: Boolean = false,
    val sunriseCard: AgnihotraCardState? = null,
    val sunsetCard: AgnihotraCardState? = null,
    val alertsEnabled: Boolean = true,
    val selectedReminderMinutes: Set<Int> = UserPreferences.DEFAULT_AGNIHOTRA_REMINDER_MINUTES,
    val keepScreenOn: Boolean = true,
    val canScheduleExactAlarms: Boolean = true,
    val hasNotificationPermission: Boolean = true,
    val audioMasterEnabled: Boolean = true,
    val isQuietHoursOrDndActive: Boolean = false,
    val previewingSession: AgnihotraSession? = null,
    val speakingKnowledgeId: String? = null
)

@HiltViewModel
class AgnihotraViewModel @Inject constructor(
    private val panchangaRepository: PanchangaRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val notificationStudioRepository: NotificationStudioRepository,
    private val alertEnginePort: AlertEnginePort,
    private val sessionHolder: PanchangaSessionHolder
) : ViewModel() {

    /** Injectable clock hook for deterministic unit testing. */
    @androidx.annotation.VisibleForTesting
    var clockMs: () -> Long = { System.currentTimeMillis() }

    private val _uiState = MutableStateFlow(AgnihotraUiState())
    val uiState: StateFlow<AgnihotraUiState> = _uiState.asStateFlow()

    private var latestPreferences: UserPreferences = UserPreferences()
    private var latestAudioSettings: AlertAudioSettings = AlertAudioSettings()
    private var todaySnapshot: PanchangaSnapshot? = null
    private var tomorrowSnapshot: PanchangaSnapshot? = null
    private var loadedSignature: String? = null
    private var loadJob: Job? = null
    private val warmedUpSessionKeys = mutableSetOf<String>()

    init {
        observePreferencesAndAudio()
        startLiveCountdownTicker()
    }

    private fun resolveTargetDate(nowMs: Long, timezone: String): Pair<LocalDate, Boolean> {
        val zone = TimeFormatters.safeZoneId(timezone)
        val todayInZone = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return if (sessionHolder.isPinnedToToday.value) {
            todayInZone to true
        } else {
            val picked = sessionHolder.selectedDate.value
            picked to (picked == todayInZone)
        }
    }

    private fun observePreferencesAndAudio() {
        viewModelScope.launch {
            combine(
                preferencesRepository.preferences,
                notificationStudioRepository.observeAudioSettings(),
                sessionHolder.selectedDate,
                sessionHolder.isPinnedToToday
            ) { prefs, audio, _, _ -> prefs to audio }.collect { (prefs, audio) ->
                latestPreferences = prefs
                latestAudioSettings = audio
                val nowMs = clockMs()
                val (targetDate, isViewingToday) = resolveTargetDate(nowMs, prefs.selectedLocation.timezone)
                val signature = buildSnapshotSignature(prefs, targetDate)

                _uiState.update { cur ->
                    cur.copy(
                        location = prefs.selectedLocation,
                        selectedDate = targetDate,
                        isViewingToday = isViewingToday,
                        use24HourFormat = prefs.use24HourFormat,
                        alertsEnabled = prefs.agnihotraAlertsEnabled,
                        selectedReminderMinutes = prefs.agnihotraReminderMinutes,
                        keepScreenOn = prefs.agnihotraKeepScreenOn,
                        canScheduleExactAlarms = alertEnginePort.canScheduleExactAlarms(),
                        hasNotificationPermission = alertEnginePort.hasNotificationPermission(),
                        audioMasterEnabled = audio.masterEnabled,
                        isQuietHoursOrDndActive = isQuietOrDndNow(audio, nowMs, prefs.selectedLocation.timezone)
                    )
                }

                if (signature != loadedSignature || todaySnapshot == null) {
                    reloadSnapshots(prefs, targetDate, signature)
                } else {
                    recomputeFromTimestamp(nowMs)
                }
            }
        }
    }

    private fun startLiveCountdownTicker() {
        viewModelScope.launch {
            while (isActive) {
                val nowMs = clockMs()
                handleTick(nowMs)
                // Align next tick cleanly to the next whole second boundary
                val delayMs = (1_000L - (nowMs % 1_000L)).coerceIn(150L, 1_000L)
                delay(delayMs)
            }
        }
    }

    @androidx.annotation.VisibleForTesting
    fun handleTick(nowMs: Long) {
        val prefs = latestPreferences
        val (targetDate, _) = resolveTargetDate(nowMs, prefs.selectedLocation.timezone)
        val expectedSignature = buildSnapshotSignature(prefs, targetDate)

        if (expectedSignature != loadedSignature && loadJob?.isActive != true) {
            // Midnight rollover, date change, location change, or timezone change detected
            reloadSnapshots(prefs, targetDate, expectedSignature)
            return
        }

        recomputeFromTimestamp(nowMs)
    }

    private fun reloadSnapshots(prefs: UserPreferences, targetDate: LocalDate, signature: String) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val isFirstLoad = todaySnapshot == null
            if (isFirstLoad) {
                _uiState.update { it.copy(isLoading = true, error = null) }
            }
            try {
                val (todaySnap, tomorrowSnap) = withContext(Dispatchers.Default) {
                    val t0 = panchangaRepository.getDailyPanchanga(
                        location = prefs.selectedLocation,
                        date = targetDate,
                        monthSystem = prefs.monthSystem,
                        ayanamsha = prefs.ayanamsha,
                        includeExtendedTransits = false
                    )
                    val t1 = runCatching {
                        panchangaRepository.getDailyPanchanga(
                            location = prefs.selectedLocation,
                            date = targetDate.plusDays(1),
                            monthSystem = prefs.monthSystem,
                            ayanamsha = prefs.ayanamsha,
                            includeExtendedTransits = false
                        )
                    }.getOrNull()
                    t0 to t1
                }
                todaySnapshot = todaySnap
                tomorrowSnapshot = tomorrowSnap
                loadedSignature = signature
                recomputeFromTimestamp(clockMs())
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "Unable to calculate sunrise & sunset timings"
                    )
                }
            }
        }
    }

    private fun recomputeFromTimestamp(nowMs: Long) {
        val snap = todaySnapshot ?: return
        val prefs = latestPreferences
        val tz = prefs.selectedLocation.timezone
        val (targetDate, isViewingToday) = resolveTargetDate(nowMs, tz)

        val (sunriseCard, sunsetCard) = if (isViewingToday) {
            AgnihotraCountdownCalculator.evaluateCards(
                todaySnapshot = snap,
                tomorrowSnapshot = tomorrowSnapshot,
                nowMs = nowMs
            )
        } else {
            val sunriseRemaining = AgnihotraCountdownCalculator.computeRemainingMs(snap.sunriseMs, nowMs)
            val sunsetRemaining = AgnihotraCountdownCalculator.computeRemainingMs(snap.sunsetMs, nowMs)
            val rise = AgnihotraCardState(
                session = AgnihotraSession.SUNRISE,
                todayEventTimeMs = snap.sunriseMs,
                activeTargetTimeMs = snap.sunriseMs,
                remainingMs = sunriseRemaining,
                countdownHms = AgnihotraCountdownCalculator.formatCountdownHms(sunriseRemaining),
                phase = AgnihotraPhase.UPCOMING,
                isNextUp = false,
                targetDateIso = snap.dateIso,
                todayDateIso = snap.dateIso,
                offeringBannerHi = AgnihotraMantraCatalog.offeringBannerHi(AgnihotraSession.SUNRISE),
                firstOffering = AgnihotraMantraCatalog.firstOffering(AgnihotraSession.SUNRISE),
                secondOffering = AgnihotraMantraCatalog.secondOffering(AgnihotraSession.SUNRISE)
            )
            val set = AgnihotraCardState(
                session = AgnihotraSession.SUNSET,
                todayEventTimeMs = snap.sunsetMs,
                activeTargetTimeMs = snap.sunsetMs,
                remainingMs = sunsetRemaining,
                countdownHms = AgnihotraCountdownCalculator.formatCountdownHms(sunsetRemaining),
                phase = AgnihotraPhase.UPCOMING,
                isNextUp = false,
                targetDateIso = snap.dateIso,
                todayDateIso = snap.dateIso,
                offeringBannerHi = AgnihotraMantraCatalog.offeringBannerHi(AgnihotraSession.SUNSET),
                firstOffering = AgnihotraMantraCatalog.firstOffering(AgnihotraSession.SUNSET),
                secondOffering = AgnihotraMantraCatalog.secondOffering(AgnihotraSession.SUNSET)
            )
            rise to set
        }

        _uiState.update { cur ->
            cur.copy(
                isLoading = false,
                error = null,
                location = prefs.selectedLocation,
                selectedDate = targetDate,
                isViewingToday = isViewingToday,
                currentDateIso = targetDate.toString(),
                formattedDate = formatHeaderDate(targetDate, prefs.language),
                sunriseCard = sunriseCard,
                sunsetCard = sunsetCard,
                canScheduleExactAlarms = alertEnginePort.canScheduleExactAlarms(),
                hasNotificationPermission = alertEnginePort.hasNotificationPermission(),
                audioMasterEnabled = latestAudioSettings.masterEnabled,
                isQuietHoursOrDndActive = isQuietOrDndNow(latestAudioSettings, nowMs, tz)
            )
        }

        // Foreground exact-time safeguard runs strictly when viewing live today
        if (isViewingToday) {
            maybeTriggerForegroundOffering(sunriseCard, nowMs, tz)
            maybeTriggerForegroundOffering(sunsetCard, nowMs, tz)
        }
    }

    fun onPreviousDay() {
        val current = _uiState.value.selectedDate
        sessionHolder.selectDate(current.minusDays(1))
    }

    fun onNextDay() {
        val current = _uiState.value.selectedDate
        sessionHolder.selectDate(current.plusDays(1))
    }

    fun onSelectToday() {
        sessionHolder.selectToday(latestPreferences.selectedLocation.timezone)
    }

    fun onSelectDate(date: LocalDate) {
        val zone = TimeFormatters.safeZoneId(latestPreferences.selectedLocation.timezone)
        val today = Instant.ofEpochMilli(clockMs()).atZone(zone).toLocalDate()
        if (date == today) {
            sessionHolder.selectToday(latestPreferences.selectedLocation.timezone)
        } else {
            sessionHolder.selectDate(date)
        }
    }

    private fun maybeTriggerForegroundOffering(
        card: AgnihotraCardState,
        nowMs: Long,
        timezone: String
    ) {
        if (!latestPreferences.agnihotraAlertsEnabled) return

        // Pre-warm offline Hindi TTS in the final 25 seconds before 00:00:00 so cold-start
        // engine binding never delays the exact sunrise/sunset mantra recitation.
        val remainingMs = card.todayEventTimeMs - nowMs
        if (card.phase == AgnihotraPhase.UPCOMING && remainingMs in 1L..25_000L) {
            val warmKey = "${card.session.name}_${card.todayDateIso}"
            if (warmedUpSessionKeys.add(warmKey)) {
                alertEnginePort.warmUpAgnihotraVoice()
            }
            return
        }

        if (card.phase != AgnihotraPhase.OFFERING_ACTIVE) return
        val elapsedSinceExactMs = nowMs - card.todayEventTimeMs
        // Fire immediately right at 00:00:00 (0ms delay) when Agnihotra screen is open;
        // AgnihotraEventDeduplicator ensures VedicAlertAlarmReceiver never double-speaks.
        if (elapsedSinceExactMs !in 0L..45_000L) return

        val canonicalKey = AgnihotraMantraCatalog.canonicalEventKey(
            session = card.session,
            eventDateIso = card.todayDateIso,
            offsetMinutes = 0
        )
        if (AgnihotraEventDeduplicator.isClaimed(canonicalKey, nowMs)) return

        viewModelScope.launch {
            alertEnginePort.triggerAgnihotraOfferingIfUnclaimed(
                session = card.session,
                eventDateIso = card.todayDateIso,
                eventTimeMs = card.todayEventTimeMs,
                timezone = timezone
            )
        }
    }

    fun onForegroundResumed() {
        refreshPermissionStatus()
        handleTick(clockMs())
    }

    fun onSystemTimeOrTimezoneChanged() {
        loadedSignature = null
        handleTick(clockMs())
        viewModelScope.launch {
            runCatching { alertEnginePort.rescheduleAllAlerts() }
        }
    }

    fun refreshPermissionStatus() {
        val nowMs = clockMs()
        _uiState.update { cur ->
            cur.copy(
                canScheduleExactAlarms = alertEnginePort.canScheduleExactAlarms(),
                hasNotificationPermission = alertEnginePort.hasNotificationPermission(),
                isQuietHoursOrDndActive = isQuietOrDndNow(
                    latestAudioSettings,
                    nowMs,
                    latestPreferences.selectedLocation.timezone
                )
            )
        }
    }

    fun setAgnihotraAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAgnihotraAlertsEnabled(enabled)
            runCatching { alertEnginePort.rescheduleAllAlerts() }
        }
    }

    fun toggleReminderMinutes(minutes: Int) {
        if (minutes !in AgnihotraMantraCatalog.ALLOWED_REMINDER_MINUTES) return
        val current = _uiState.value.selectedReminderMinutes
        val updated = if (minutes in current) current - minutes else current + minutes
        viewModelScope.launch {
            preferencesRepository.setAgnihotraReminderMinutes(updated)
            runCatching { alertEnginePort.rescheduleAllAlerts() }
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAgnihotraKeepScreenOn(enabled)
        }
    }

    fun toggleMantraPreview(session: AgnihotraSession) {
        if (_uiState.value.previewingSession == session) {
            stopVoicePreview()
            return
        }
        alertEnginePort.stopAudioPreview()
        _uiState.update { it.copy(previewingSession = session, speakingKnowledgeId = null) }
        alertEnginePort.speakSampleVoice(
            text = AgnihotraMantraCatalog.encodedMantraSpeech(session),
            language = AppLanguage.HINDI,
            speechRate = latestAudioSettings.ttsSpeechRate,
            pitch = latestAudioSettings.ttsPitch
        ) {
            _uiState.update { cur ->
                if (cur.previewingSession == session) cur.copy(previewingSession = null) else cur
            }
        }
    }

    fun toggleKnowledgeSpeech(sectionId: String, spokenText: String, language: AppLanguage) {
        if (_uiState.value.speakingKnowledgeId == sectionId) {
            stopVoicePreview()
            return
        }
        alertEnginePort.stopAudioPreview()
        _uiState.update { it.copy(previewingSession = null, speakingKnowledgeId = sectionId) }
        alertEnginePort.speakSampleVoice(
            text = spokenText,
            language = language,
            speechRate = latestAudioSettings.ttsSpeechRate,
            pitch = latestAudioSettings.ttsPitch
        ) {
            _uiState.update { cur ->
                if (cur.speakingKnowledgeId == sectionId) cur.copy(speakingKnowledgeId = null) else cur
            }
        }
    }

    fun stopVoicePreview() {
        alertEnginePort.stopAudioPreview()
        _uiState.update { it.copy(previewingSession = null, speakingKnowledgeId = null) }
    }

    override fun onCleared() {
        alertEnginePort.stopAudioPreview()
        super.onCleared()
    }

    private fun buildSnapshotSignature(prefs: UserPreferences, date: LocalDate): String {
        val loc = prefs.selectedLocation
        return "${date}|${loc.name}|${loc.latitude}|${loc.longitude}|${loc.timezone}|${prefs.monthSystem}|${prefs.ayanamsha}"
    }

    private fun isQuietOrDndNow(audio: AlertAudioSettings, nowMs: Long, timezone: String): Boolean {
        if (audio.isManualDndActive(nowMs)) return true
        val zone = TimeFormatters.safeZoneId(timezone)
        val localNow = Instant.ofEpochMilli(nowMs).atZone(zone)
        val minOfDay = localNow.hour * 60 + localNow.minute
        return audio.isWithinQuietHours(minOfDay)
    }

    private fun formatHeaderDate(date: LocalDate, language: AppLanguage): String {
        return if (language == AppLanguage.HINDI) {
            val formatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.forLanguageTag("hi-IN"))
            date.format(formatter)
        } else {
            val formatter = DateTimeFormatter.ofPattern("EEEE, d MMM yyyy", Locale.US)
            date.format(formatter)
        }
    }
}
