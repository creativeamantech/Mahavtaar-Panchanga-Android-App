package com.mahavtaar.panchanga.feature.swara

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mahavtaar.panchanga.data.calendar.CalendarAuthState
import com.mahavtaar.panchanga.data.calendar.CalendarOAuthConsentBlockedException
import com.mahavtaar.panchanga.data.calendar.CalendarUnauthorizedException
import com.mahavtaar.panchanga.data.calendar.DeviceCalendarProviderClient
import com.mahavtaar.panchanga.data.calendar.GoogleCalendarRestClient
import com.mahavtaar.panchanga.data.session.PanchangaSessionHolder
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.CalendarOption
import com.mahavtaar.panchanga.domain.model.PanchangaSnapshot
import com.mahavtaar.panchanga.domain.model.SwaraCalendarEventBuilder
import com.mahavtaar.panchanga.domain.model.SwaraCalendarEventType
import com.mahavtaar.panchanga.domain.model.SwaraCalendarSyncMode
import com.mahavtaar.panchanga.domain.model.SwaraCalendarSyncSummary
import com.mahavtaar.panchanga.domain.model.SwaraCalendarVerificationReport
import com.mahavtaar.panchanga.domain.model.SwaraCsvExporter
import com.mahavtaar.panchanga.domain.model.SwaraCsvRangePreset
import com.mahavtaar.panchanga.domain.model.UserPreferences
import com.mahavtaar.panchanga.domain.repository.CloudAccountRepository
import com.mahavtaar.panchanga.domain.repository.UserPreferencesRepository
import com.mahavtaar.panchanga.domain.usecase.GetDailyPanchangaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class SwaraCalendarSyncUiState(
    val syncMode: SwaraCalendarSyncMode = SwaraCalendarSyncMode.GOOGLE_CLOUD,
    val accountEmail: String? = null,
    val availableCalendars: List<CalendarOption> = emptyList(),
    val selectedCalendarId: String? = null,
    val selectedCalendarName: String? = null,
    val enabledEvents: Set<SwaraCalendarEventType> = SwaraCalendarEventType.ALL_DEFAULT,
    val reminderMinutes: Int = UserPreferences.DEFAULT_SWARA_CALENDAR_REMINDER_MINUTES,
    val preset: SwaraCsvRangePreset = SwaraCsvRangePreset.WEEK_7,
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate = LocalDate.now().plusDays(6),
    val locationName: String = "",
    val timezone: String = "Asia/Kolkata",
    val hasDevicePermission: Boolean = false,
    val isGoogleConnected: Boolean = false,
    val isLoadingCalendars: Boolean = false,
    val isCreatingCalendar: Boolean = false,
    val isSyncing: Boolean = false,
    val isVerifying: Boolean = false,
    val isClearing: Boolean = false,
    val pendingResolution: PendingIntent? = null,
    val lastSummary: SwaraCalendarSyncSummary? = null,
    val verificationReport: SwaraCalendarVerificationReport? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val suggestDeviceFallback: Boolean = false
) {
    val totalSelectedDays: Int
        get() = (ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1)
            .coerceIn(1, SwaraCsvExporter.MAX_RANGE_DAYS)

    val selectedCalendar: CalendarOption?
        get() = availableCalendars.firstOrNull { it.id == selectedCalendarId }

    val isBusy: Boolean
        get() = isLoadingCalendars || isCreatingCalendar || isSyncing || isVerifying || isClearing
}

private sealed interface PendingGoogleCalendarAction {
    data object LoadCalendars : PendingGoogleCalendarAction
    data class CreateDedicatedCalendar(val name: String) : PendingGoogleCalendarAction
    data class SyncEvents(val language: AppLanguage) : PendingGoogleCalendarAction
    data class VerifyEvents(val language: AppLanguage) : PendingGoogleCalendarAction
    data object ClearEvents : PendingGoogleCalendarAction
}

@HiltViewModel
class SwaraCalendarSyncViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val cloudAccountRepository: CloudAccountRepository,
    private val sessionHolder: PanchangaSessionHolder,
    private val getDailyPanchanga: GetDailyPanchangaUseCase,
    private val googleCalendarClient: GoogleCalendarRestClient,
    private val deviceCalendarClient: DeviceCalendarProviderClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SwaraCalendarSyncUiState(
            hasDevicePermission = deviceCalendarClient.hasCalendarPermissions()
        )
    )
    val uiState: StateFlow<SwaraCalendarSyncUiState> = _uiState.asStateFlow()

    private var latestPreferences: UserPreferences = UserPreferences()
    private var latestBaseDate: LocalDate = LocalDate.now()

    /** In-memory OAuth access token only — never written to disk or logs. */
    private var inMemoryGoogleAccessToken: String? = null
    private var pendingGoogleAction: PendingGoogleCalendarAction? = null

    init {
        viewModelScope.launch {
            combine(
                preferencesRepository.preferences,
                cloudAccountRepository.currentUser,
                sessionHolder.selectedDate
            ) { prefs, user, baseDate -> Triple(prefs, user, baseDate) }
                .collect { (prefs, user, baseDate) ->
                    latestPreferences = prefs
                    latestBaseDate = baseDate
                    _uiState.update { cur ->
                        val updatedEnd = if (cur.preset != SwaraCsvRangePreset.CUSTOM) {
                            baseDate.plusDays((cur.preset.dayCount - 1).coerceAtLeast(0).toLong())
                        } else {
                            cur.endDate
                        }
                        val updatedStart = if (cur.preset != SwaraCsvRangePreset.CUSTOM) baseDate else cur.startDate
                        cur.copy(
                            syncMode = prefs.swaraCalendarSyncMode,
                            accountEmail = user?.email?.takeIf { it.isNotBlank() },
                            selectedCalendarId = prefs.swaraCalendarId ?: cur.selectedCalendarId,
                            selectedCalendarName = prefs.swaraCalendarName ?: cur.selectedCalendarName,
                            enabledEvents = prefs.swaraCalendarEvents,
                            reminderMinutes = prefs.swaraCalendarReminderMinutes,
                            startDate = updatedStart,
                            endDate = updatedEnd,
                            locationName = prefs.selectedLocation.name,
                            timezone = prefs.selectedLocation.timezone.ifBlank { "Asia/Kolkata" },
                            hasDevicePermission = deviceCalendarClient.hasCalendarPermissions()
                        )
                    }
                }
        }
    }

    fun setSyncMode(mode: SwaraCalendarSyncMode) {
        if (_uiState.value.syncMode == mode) return
        viewModelScope.launch {
            preferencesRepository.setSwaraCalendarSyncMode(mode)
            preferencesRepository.setSwaraCalendarSelection(null, null)
            _uiState.update {
                it.copy(
                    syncMode = mode,
                    availableCalendars = emptyList(),
                    selectedCalendarId = null,
                    selectedCalendarName = null,
                    verificationReport = null,
                    errorMessage = null,
                    statusMessage = null,
                    suggestDeviceFallback = false,
                    hasDevicePermission = deviceCalendarClient.hasCalendarPermissions()
                )
            }
            if (mode == SwaraCalendarSyncMode.DEVICE_CALENDAR && deviceCalendarClient.hasCalendarPermissions()) {
                loadDeviceCalendarsInternal()
            }
        }
    }

    fun refreshDevicePermissionState() {
        val granted = deviceCalendarClient.hasCalendarPermissions()
        _uiState.update { it.copy(hasDevicePermission = granted) }
        if (granted && _uiState.value.syncMode == SwaraCalendarSyncMode.DEVICE_CALENDAR) {
            viewModelScope.launch { loadDeviceCalendarsInternal() }
        }
    }

    fun onDeviceCalendarPermissionResult(granted: Boolean) {
        _uiState.update {
            it.copy(
                hasDevicePermission = granted,
                errorMessage = if (granted) null else "Calendar permission is required to read and sync your device calendars."
            )
        }
        if (granted) {
            viewModelScope.launch { loadDeviceCalendarsInternal() }
        }
    }

    fun connectAndLoadCalendars(activity: Activity?) {
        val mode = _uiState.value.syncMode
        if (mode == SwaraCalendarSyncMode.DEVICE_CALENDAR) {
            viewModelScope.launch { loadDeviceCalendarsInternal() }
        } else {
            runWithGoogleToken(activity, PendingGoogleCalendarAction.LoadCalendars) { token ->
                loadGoogleCalendarsWithToken(token)
            }
        }
    }

    fun createDedicatedSwaraCalendar(activity: Activity?, customName: String = "Swara Yoga — Mahavtaar") {
        if (_uiState.value.syncMode != SwaraCalendarSyncMode.GOOGLE_CLOUD) return
        val cleanName = customName.trim().ifBlank { "Swara Yoga — Mahavtaar" }
        runWithGoogleToken(activity, PendingGoogleCalendarAction.CreateDedicatedCalendar(cleanName)) { token ->
            createDedicatedCalendarWithToken(token, cleanName)
        }
    }

    fun selectCalendar(option: CalendarOption) {
        viewModelScope.launch {
            preferencesRepository.setSwaraCalendarSelection(option.id, option.name)
            _uiState.update {
                it.copy(
                    selectedCalendarId = option.id,
                    selectedCalendarName = option.name,
                    verificationReport = null,
                    errorMessage = null
                )
            }
        }
    }

    fun toggleEventType(type: SwaraCalendarEventType) {
        val current = _uiState.value.enabledEvents
        val updated = if (type in current) {
            if (current.size <= 1) current else current - type
        } else {
            current + type
        }
        _uiState.update { it.copy(verificationReport = null) }
        viewModelScope.launch {
            preferencesRepository.setSwaraCalendarEvents(updated)
        }
    }

    fun setReminderMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setSwaraCalendarReminderMinutes(minutes)
        }
    }

    fun selectPreset(preset: SwaraCsvRangePreset) {
        val base = latestBaseDate
        val (start, end) = if (preset == SwaraCsvRangePreset.CUSTOM) {
            _uiState.value.startDate to _uiState.value.endDate
        } else {
            base to base.plusDays((preset.dayCount - 1).coerceAtLeast(0).toLong())
        }
        _uiState.update {
            it.copy(
                preset = preset,
                startDate = start,
                endDate = end,
                verificationReport = null,
                errorMessage = null
            )
        }
    }

    fun setCustomDates(start: LocalDate, end: LocalDate) {
        val orderedStart = if (end.isBefore(start)) end else start
        val orderedEnd = if (end.isBefore(start)) start else end
        val clampedEnd = if (ChronoUnit.DAYS.between(orderedStart, orderedEnd) >= SwaraCsvExporter.MAX_RANGE_DAYS) {
            orderedStart.plusDays((SwaraCsvExporter.MAX_RANGE_DAYS - 1).toLong())
        } else {
            orderedEnd
        }
        _uiState.update {
            it.copy(
                preset = SwaraCsvRangePreset.CUSTOM,
                startDate = orderedStart,
                endDate = clampedEnd,
                verificationReport = null,
                errorMessage = null
            )
        }
    }

    fun syncNow(activity: Activity?, language: AppLanguage) {
        val state = _uiState.value
        if (state.enabledEvents.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Select at least one Swara event to sync.") }
            return
        }
        if (state.selectedCalendarId.isNullOrBlank()) {
            _uiState.update { it.copy(errorMessage = "Please choose a calendar first.") }
            return
        }
        if (state.syncMode == SwaraCalendarSyncMode.DEVICE_CALENDAR) {
            viewModelScope.launch { syncToDeviceCalendarInternal(language) }
        } else {
            runWithGoogleToken(activity, PendingGoogleCalendarAction.SyncEvents(language)) { token ->
                syncToGoogleCalendarWithToken(token, language)
            }
        }
    }

    fun verifySyncedEvents(activity: Activity?, language: AppLanguage) {
        val state = _uiState.value
        if (state.enabledEvents.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Select at least one Swara event to check.") }
            return
        }
        if (state.selectedCalendarId.isNullOrBlank()) {
            _uiState.update { it.copy(errorMessage = "Please choose a calendar first.") }
            return
        }
        if (state.syncMode == SwaraCalendarSyncMode.DEVICE_CALENDAR) {
            viewModelScope.launch { verifyDeviceCalendarInternal(language) }
        } else {
            runWithGoogleToken(activity, PendingGoogleCalendarAction.VerifyEvents(language)) { token ->
                verifyGoogleCalendarWithToken(token, language)
            }
        }
    }

    fun clearSyncedEventsInRange(activity: Activity?) {
        val state = _uiState.value
        if (state.selectedCalendarId.isNullOrBlank()) {
            _uiState.update { it.copy(errorMessage = "Please choose a calendar first.") }
            return
        }
        if (state.syncMode == SwaraCalendarSyncMode.DEVICE_CALENDAR) {
            viewModelScope.launch { clearDeviceEventsInternal() }
        } else {
            runWithGoogleToken(activity, PendingGoogleCalendarAction.ClearEvents) { token ->
                clearGoogleEventsWithToken(token)
            }
        }
    }

    fun consumePendingResolution() {
        _uiState.update { it.copy(pendingResolution = null) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun onGoogleAuthResolutionResult(intent: Intent?, resultCode: Int) {
        val action = pendingGoogleAction
        pendingGoogleAction = null
        viewModelScope.launch {
            runCatching {
                googleCalendarClient.extractTokenOrThrow(intent, resultCode)
            }.onSuccess { token ->
                inMemoryGoogleAccessToken = token
                _uiState.update {
                    it.copy(
                        isGoogleConnected = true,
                        errorMessage = null,
                        suggestDeviceFallback = false
                    )
                }
                when (action) {
                    is PendingGoogleCalendarAction.LoadCalendars, null -> loadGoogleCalendarsWithToken(token)
                    is PendingGoogleCalendarAction.CreateDedicatedCalendar -> createDedicatedCalendarWithToken(token, action.name)
                    is PendingGoogleCalendarAction.SyncEvents -> syncToGoogleCalendarWithToken(token, action.language)
                    is PendingGoogleCalendarAction.VerifyEvents -> verifyGoogleCalendarWithToken(token, action.language)
                    is PendingGoogleCalendarAction.ClearEvents -> clearGoogleEventsWithToken(token)
                }
            }.onFailure { err ->
                inMemoryGoogleAccessToken = null
                _uiState.update {
                    it.copy(
                        isLoadingCalendars = false,
                        isCreatingCalendar = false,
                        isSyncing = false,
                        isVerifying = false,
                        isClearing = false,
                        errorMessage = err.message ?: "Google Calendar authorization failed.",
                        suggestDeviceFallback = err is CalendarOAuthConsentBlockedException
                    )
                }
            }
        }
    }

    private fun runWithGoogleToken(
        activity: Activity?,
        action: PendingGoogleCalendarAction,
        block: suspend (String) -> Unit
    ) {
        viewModelScope.launch {
            val cached = inMemoryGoogleAccessToken
            if (!cached.isNullOrBlank()) {
                try {
                    block(cached)
                    return@launch
                } catch (_: CalendarUnauthorizedException) {
                    inMemoryGoogleAccessToken = null
                } catch (err: Throwable) {
                    handleFailure(err)
                    return@launch
                }
            }

            _uiState.update {
                it.copy(
                    isLoadingCalendars = action is PendingGoogleCalendarAction.LoadCalendars,
                    isCreatingCalendar = action is PendingGoogleCalendarAction.CreateDedicatedCalendar,
                    isSyncing = action is PendingGoogleCalendarAction.SyncEvents,
                    isVerifying = action is PendingGoogleCalendarAction.VerifyEvents,
                    isClearing = action is PendingGoogleCalendarAction.ClearEvents,
                    errorMessage = null,
                    statusMessage = null
                )
            }

            runCatching {
                googleCalendarClient.authorizeForCalendar(
                    activity = activity,
                    accountEmail = _uiState.value.accountEmail
                )
            }.onSuccess { authState ->
                when (authState) {
                    is CalendarAuthState.NeedsResolution -> {
                        pendingGoogleAction = action
                        _uiState.update {
                            it.copy(
                                isLoadingCalendars = false,
                                isCreatingCalendar = false,
                                isSyncing = false,
                                isVerifying = false,
                                isClearing = false,
                                pendingResolution = authState.pendingIntent
                            )
                        }
                    }
                    is CalendarAuthState.Authorized -> {
                        inMemoryGoogleAccessToken = authState.accessToken
                        _uiState.update { it.copy(isGoogleConnected = true, suggestDeviceFallback = false) }
                        runCatching { block(authState.accessToken) }
                            .onFailure { err -> handleFailure(err) }
                    }
                }
            }.onFailure { err ->
                handleFailure(err)
            }
        }
    }

    private suspend fun loadGoogleCalendarsWithToken(token: String) {
        _uiState.update { it.copy(isLoadingCalendars = true, errorMessage = null) }
        val list = googleCalendarClient.listWritableCalendars(
            accessToken = token,
            accountEmail = _uiState.value.accountEmail.orEmpty()
        )
        applyLoadedCalendars(list, isGoogle = true)
    }

    private suspend fun createDedicatedCalendarWithToken(token: String, name: String) {
        _uiState.update { it.copy(isCreatingCalendar = true, errorMessage = null) }
        val tz = latestPreferences.selectedLocation.timezone.ifBlank { "Asia/Kolkata" }
        val created = googleCalendarClient.createDedicatedSwaraCalendar(
            accessToken = token,
            summary = name,
            timeZone = tz,
            accountEmail = _uiState.value.accountEmail.orEmpty()
        )
        val refreshed = runCatching {
            googleCalendarClient.listWritableCalendars(token, _uiState.value.accountEmail.orEmpty())
        }.getOrElse { listOf(created) + _uiState.value.availableCalendars }
        val merged = if (refreshed.any { it.id == created.id }) refreshed else listOf(created) + refreshed
        preferencesRepository.setSwaraCalendarSelection(created.id, created.name)
        _uiState.update {
            it.copy(
                availableCalendars = merged,
                selectedCalendarId = created.id,
                selectedCalendarName = created.name,
                isCreatingCalendar = false,
                statusMessage = "Created & selected '${created.name}' calendar."
            )
        }
    }

    private suspend fun loadDeviceCalendarsInternal() {
        _uiState.update { it.copy(isLoadingCalendars = true, errorMessage = null) }
        runCatching {
            deviceCalendarClient.listWritableCalendars()
        }.onSuccess { list ->
            applyLoadedCalendars(list, isGoogle = false)
        }.onFailure { err ->
            handleFailure(err)
        }
    }

    private suspend fun applyLoadedCalendars(list: List<CalendarOption>, isGoogle: Boolean) {
        val currentId = _uiState.value.selectedCalendarId
        val matched = list.firstOrNull { it.id == currentId }
            ?: list.firstOrNull { it.isPrimary }
            ?: list.firstOrNull()
        if (matched != null) {
            preferencesRepository.setSwaraCalendarSelection(matched.id, matched.name)
        }
        _uiState.update {
            it.copy(
                availableCalendars = list,
                selectedCalendarId = matched?.id,
                selectedCalendarName = matched?.name,
                isGoogleConnected = if (isGoogle) true else it.isGoogleConnected,
                isLoadingCalendars = false,
                errorMessage = if (list.isEmpty()) {
                    if (isGoogle) "No writable Google Calendars found on this account."
                    else "No writable calendars found on this device. Add a Google account in Android Settings."
                } else null
            )
        }
    }

    private suspend fun syncToGoogleCalendarWithToken(token: String, language: AppLanguage) {
        val state = _uiState.value
        val calId = state.selectedCalendarId ?: return
        val calName = state.selectedCalendar?.name ?: state.selectedCalendarName ?: calId
        _uiState.update { it.copy(isSyncing = true, errorMessage = null, statusMessage = null) }
        val (snapshots, events) = computeSnapshotsAndEvents(language)
        val summary = googleCalendarClient.syncEvents(
            accessToken = token,
            calendarId = calId,
            calendarName = calName,
            events = events,
            totalDays = snapshots.size
        )
        // Immediately read back from Google Calendar to confirm events were genuinely added
        val report = runCatching {
            googleCalendarClient.verifySyncedEvents(
                accessToken = token,
                calendarId = calId,
                calendarName = calName,
                expectedEvents = events
            )
        }.getOrNull()

        _uiState.update {
            it.copy(
                isSyncing = false,
                lastSummary = summary,
                verificationReport = report,
                statusMessage = formatSyncResultMessage(summary, report, language)
            )
        }
    }

    private suspend fun syncToDeviceCalendarInternal(language: AppLanguage) {
        val state = _uiState.value
        val calId = state.selectedCalendarId ?: return
        val calName = state.selectedCalendar?.name ?: state.selectedCalendarName ?: calId
        _uiState.update { it.copy(isSyncing = true, errorMessage = null, statusMessage = null) }
        runCatching {
            val (snapshots, events) = computeSnapshotsAndEvents(language)
            val summary = deviceCalendarClient.syncEvents(
                calendarId = calId,
                calendarName = calName,
                events = events,
                totalDays = snapshots.size
            )
            // Immediately read back from Android CalendarProvider to confirm events exist
            val report = runCatching {
                deviceCalendarClient.verifySyncedEvents(
                    calendarId = calId,
                    calendarName = calName,
                    expectedEvents = events
                )
            }.getOrNull()
            summary to report
        }.onSuccess { (summary, report) ->
            _uiState.update {
                it.copy(
                    isSyncing = false,
                    lastSummary = summary,
                    verificationReport = report,
                    statusMessage = formatSyncResultMessage(summary, report, language)
                )
            }
        }.onFailure { err ->
            handleFailure(err)
        }
    }

    private suspend fun verifyGoogleCalendarWithToken(token: String, language: AppLanguage) {
        val state = _uiState.value
        val calId = state.selectedCalendarId ?: return
        val calName = state.selectedCalendar?.name ?: state.selectedCalendarName ?: calId
        _uiState.update { it.copy(isVerifying = true, errorMessage = null, statusMessage = null) }
        val (_, events) = computeSnapshotsAndEvents(language)
        val report = googleCalendarClient.verifySyncedEvents(
            accessToken = token,
            calendarId = calId,
            calendarName = calName,
            expectedEvents = events
        )
        _uiState.update {
            it.copy(
                isVerifying = false,
                verificationReport = report,
                statusMessage = formatVerificationMessage(report, language)
            )
        }
    }

    private suspend fun verifyDeviceCalendarInternal(language: AppLanguage) {
        val state = _uiState.value
        val calId = state.selectedCalendarId ?: return
        val calName = state.selectedCalendar?.name ?: state.selectedCalendarName ?: calId
        _uiState.update { it.copy(isVerifying = true, errorMessage = null, statusMessage = null) }
        runCatching {
            val (_, events) = computeSnapshotsAndEvents(language)
            deviceCalendarClient.verifySyncedEvents(
                calendarId = calId,
                calendarName = calName,
                expectedEvents = events
            )
        }.onSuccess { report ->
            _uiState.update {
                it.copy(
                    isVerifying = false,
                    verificationReport = report,
                    statusMessage = formatVerificationMessage(report, language)
                )
            }
        }.onFailure { err ->
            handleFailure(err)
        }
    }

    private suspend fun clearGoogleEventsWithToken(token: String) {
        val state = _uiState.value
        val calId = state.selectedCalendarId ?: return
        val calName = state.selectedCalendar?.name ?: state.selectedCalendarName ?: calId
        _uiState.update { it.copy(isClearing = true, errorMessage = null, statusMessage = null) }
        val (minMs, maxMs, days) = selectedRangeBoundsMs()
        val summary = googleCalendarClient.clearSyncedEvents(
            accessToken = token,
            calendarId = calId,
            calendarName = calName,
            timeMinMs = minMs,
            timeMaxMs = maxMs,
            totalDays = days
        )
        _uiState.update {
            it.copy(
                isClearing = false,
                lastSummary = summary,
                verificationReport = null,
                statusMessage = "Removed ${summary.deletedCount} synced Swara events from ${summary.calendarName}."
            )
        }
    }

    private suspend fun clearDeviceEventsInternal() {
        val state = _uiState.value
        val calId = state.selectedCalendarId ?: return
        val calName = state.selectedCalendar?.name ?: state.selectedCalendarName ?: calId
        _uiState.update { it.copy(isClearing = true, errorMessage = null, statusMessage = null) }
        runCatching {
            val (minMs, maxMs, days) = selectedRangeBoundsMs()
            deviceCalendarClient.clearSyncedEvents(
                calendarId = calId,
                calendarName = calName,
                timeMinMs = minMs,
                timeMaxMs = maxMs,
                totalDays = days
            )
        }.onSuccess { summary ->
            _uiState.update {
                it.copy(
                    isClearing = false,
                    lastSummary = summary,
                    verificationReport = null,
                    statusMessage = "Removed ${summary.deletedCount} synced Swara events from ${summary.calendarName}."
                )
            }
        }.onFailure { err ->
            handleFailure(err)
        }
    }

    private suspend fun computeSnapshotsAndEvents(
        language: AppLanguage
    ): Pair<List<PanchangaSnapshot>, List<com.mahavtaar.panchanga.domain.model.SwaraCalendarEventSpec>> {
        val prefs = latestPreferences
        val state = _uiState.value
        val totalDays = state.totalSelectedDays
        val start = state.startDate
        val reminder = state.reminderMinutes.takeIf { it >= 0 }
        return withContext(Dispatchers.Default) {
            val snapshots = buildList(totalDays) {
                for (offset in 0 until totalDays) {
                    val d = start.plusDays(offset.toLong())
                    add(
                        getDailyPanchanga(
                            location = prefs.selectedLocation,
                            date = d,
                            monthSystem = prefs.monthSystem,
                            ayanamsha = prefs.ayanamsha,
                            includeExtendedTransits = false
                        )
                    )
                }
            }
            val events = SwaraCalendarEventBuilder.buildEventsForSnapshots(
                snapshots = snapshots,
                enabledEvents = state.enabledEvents,
                language = language,
                reminderMinutes = reminder
            )
            snapshots to events
        }
    }

    private fun selectedRangeBoundsMs(): Triple<Long, Long, Int> {
        val state = _uiState.value
        val zone = runCatching { ZoneId.of(latestPreferences.selectedLocation.timezone) }
            .getOrElse { ZoneId.of("Asia/Kolkata") }
        val minMs = state.startDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val maxMs = state.endDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return Triple(minMs, maxMs, state.totalSelectedDays)
    }

    private fun formatSyncResultMessage(
        summary: SwaraCalendarSyncSummary,
        report: SwaraCalendarVerificationReport?,
        language: AppLanguage
    ): String {
        val total = summary.createdCount + summary.updatedCount
        return if (report != null) {
            if (report.isFullyConfirmed) {
                if (language == AppLanguage.HINDI) {
                    "पुष्टिकृत: '${summary.calendarName}' में ${report.confirmedCount}/${report.expectedCount} स्वर इवेंट सफलतापूर्वक जुड़े हैं (${summary.createdCount} नए, ${summary.updatedCount} अपडेट)।"
                } else {
                    "Confirmed: ${report.confirmedCount}/${report.expectedCount} Swara events verified in '${summary.calendarName}' (${summary.createdCount} added, ${summary.updatedCount} updated)."
                }
            } else {
                if (language == AppLanguage.HINDI) {
                    "सिंक पूरा हुआ, पर '${summary.calendarName}' में ${report.confirmedCount}/${report.expectedCount} इवेंट मिले (${report.missingCount} अनुपस्थित)।"
                } else {
                    "Sync finished: ${report.confirmedCount}/${report.expectedCount} events found in '${summary.calendarName}' (${report.missingCount} missing)."
                }
            }
        } else if (language == AppLanguage.HINDI) {
            "'${summary.calendarName}' में $total स्वर इवेंट सिंक हुए (${summary.createdCount} नए, ${summary.updatedCount} अपडेट · ${summary.totalDays} दिन)।"
        } else {
            "Synced $total Swara events to '${summary.calendarName}' (${summary.createdCount} added, ${summary.updatedCount} updated · ${summary.totalDays} days)."
        }
    }

    private fun formatVerificationMessage(
        report: SwaraCalendarVerificationReport,
        language: AppLanguage
    ): String {
        return when {
            report.isFullyConfirmed -> if (language == AppLanguage.HINDI) {
                "पुष्टिकृत: '${report.calendarName}' में सभी ${report.confirmedCount}/${report.expectedCount} स्वर इवेंट मौजूद हैं।"
            } else {
                "Confirmed: All ${report.confirmedCount}/${report.expectedCount} Swara events are present in '${report.calendarName}'."
            }
            report.isPartiallyConfirmed -> if (language == AppLanguage.HINDI) {
                "'${report.calendarName}' में ${report.confirmedCount}/${report.expectedCount} स्वर इवेंट मिले (${report.missingCount} जुड़ना बाकी हैं)।"
            } else {
                "Found ${report.confirmedCount}/${report.expectedCount} Swara events in '${report.calendarName}' (${report.missingCount} not added yet)."
            }
            else -> if (language == AppLanguage.HINDI) {
                "'${report.calendarName}' में इस तिथि सीमा के लिए कोई स्वर इवेंट नहीं मिला (0/${report.expectedCount})।"
            } else {
                "Not added yet: 0/${report.expectedCount} Swara events found in '${report.calendarName}' for this date range."
            }
        }
    }

    private fun handleFailure(err: Throwable) {
        _uiState.update {
            it.copy(
                isLoadingCalendars = false,
                isCreatingCalendar = false,
                isSyncing = false,
                isVerifying = false,
                isClearing = false,
                errorMessage = err.message ?: "Calendar sync failed. Please try again.",
                suggestDeviceFallback = err is CalendarOAuthConsentBlockedException
            )
        }
    }
}
