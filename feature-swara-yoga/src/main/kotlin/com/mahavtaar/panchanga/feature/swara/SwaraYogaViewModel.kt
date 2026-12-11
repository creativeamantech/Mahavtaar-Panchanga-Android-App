package com.mahavtaar.panchanga.feature.swara

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mahavtaar.panchanga.data.session.PanchangaSessionHolder
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.DailyHoras
import com.mahavtaar.panchanga.domain.model.NakshatraSwaraAlignmentResult
import com.mahavtaar.panchanga.domain.model.PanchangaSnapshot
import com.mahavtaar.panchanga.domain.model.SwaraCsvExporter
import com.mahavtaar.panchanga.domain.model.SwaraCsvRangePreset
import com.mahavtaar.panchanga.domain.model.SwaraCsvRow
import com.mahavtaar.panchanga.domain.model.SwaraYogaState
import com.mahavtaar.panchanga.domain.model.UserPreferences
import com.mahavtaar.panchanga.domain.repository.AstrologyRepository
import com.mahavtaar.panchanga.domain.repository.UserPreferencesRepository
import com.mahavtaar.panchanga.domain.usecase.GetDailyPanchangaUseCase
import com.mahavtaar.panchanga.domain.usecase.GetLiveHoraUseCase
import com.mahavtaar.panchanga.domain.usecase.GetLiveSwaraYogaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

enum class SwaraCycleFilter { ALL, SHUKLA, KRISHNA }

sealed interface SwaraContentState {
    data object Loading : SwaraContentState
    data class Success(
        val snapshot: PanchangaSnapshot,
        val swaraState: SwaraYogaState,
        val dailyHoras: DailyHoras,
        val liveAlignment: NakshatraSwaraAlignmentResult,
        val nowMs: Long = System.currentTimeMillis()
    ) : SwaraContentState
    data class Error(val message: String) : SwaraContentState
}

data class SwaraSimulatorState(
    val isShukla: Boolean = true,
    val tithiNumber: Int = 1,
    val nakshatraNumber: Int = 1,
    val pada: Int = 1,
    val result: NakshatraSwaraAlignmentResult? = null
)

data class SwaraCsvTableState(
    val preset: SwaraCsvRangePreset = SwaraCsvRangePreset.WEEK_7,
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate = LocalDate.now().plusDays(6),
    val rows: List<SwaraCsvRow> = emptyList(),
    val isGenerating: Boolean = false,
    val errorMessage: String? = null
)

data class SwaraUiControlsState(
    val selectedDate: LocalDate = LocalDate.now(),
    val timezoneId: String = "Asia/Kolkata",
    val selectedTab: Int = 0,
    val cycleFilter: SwaraCycleFilter = SwaraCycleFilter.ALL,
    val simulator: SwaraSimulatorState = SwaraSimulatorState(),
    val csvTable: SwaraCsvTableState = SwaraCsvTableState()
)

@HiltViewModel
class SwaraYogaViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val sessionHolder: PanchangaSessionHolder,
    private val getDailyPanchanga: GetDailyPanchangaUseCase,
    private val getLiveSwara: GetLiveSwaraYogaUseCase,
    private val getLiveHora: GetLiveHoraUseCase,
    private val astrologyRepository: AstrologyRepository
) : ViewModel() {

    private val _content = MutableStateFlow<SwaraContentState>(SwaraContentState.Loading)
    val content: StateFlow<SwaraContentState> = _content.asStateFlow()

    private val _uiControls = MutableStateFlow(SwaraUiControlsState())
    val uiControls: StateFlow<SwaraUiControlsState> = _uiControls.asStateFlow()

    private var latestSnapshot: PanchangaSnapshot? = null
    private var latestPreferences: UserPreferences = UserPreferences()
    private var latestBaseDate: LocalDate = LocalDate.now()
    private var lastComputeKey: String? = null
    private var lastCsvComputeKey: String? = null
    private var csvJob: Job? = null

    init {
        evaluateSimulator(isShukla = true, tithiNumber = 1, nakshatraNumber = 1, pada = 1)
        viewModelScope.launch {
            combine(preferencesRepository.preferences, sessionHolder.selectedDate) { p, d -> p to d }
                .collect { (prefs, date) ->
                    latestPreferences = prefs
                    latestBaseDate = date
                    _uiControls.update {
                        it.copy(
                            selectedDate = date,
                            timezoneId = prefs.selectedLocation.timezone
                        )
                    }
                    val key = "${prefs.selectedLocation.name}|${prefs.selectedLocation.latitude}|${prefs.selectedLocation.longitude}|${prefs.selectedLocation.timezone}|${prefs.monthSystem.apiKey}|${prefs.ayanamsha.apiKey}|$date"
                    if (key != lastComputeKey || latestSnapshot == null) {
                        lastComputeKey = key
                        val currentPreset = _uiControls.value.csvTable.preset
                        if (currentPreset != SwaraCsvRangePreset.CUSTOM) {
                            val end = date.plusDays((currentPreset.dayCount - 1).coerceAtLeast(0).toLong())
                            _uiControls.update {
                                it.copy(csvTable = it.csvTable.copy(startDate = date, endDate = end))
                            }
                        }
                        load(prefs, date)
                        if (_uiControls.value.csvTable.rows.isNotEmpty() || _uiControls.value.selectedTab == 1) {
                            generateCsvTable(force = true)
                        }
                    }
                }
        }
        viewModelScope.launch {
            flow {
                while (true) {
                    emit(System.currentTimeMillis())
                    delay(1_000L)
                }
            }.collect { now ->
                val snap = latestSnapshot ?: return@collect
                emitSuccess(snap, now)
            }
        }
    }

    private suspend fun load(prefs: UserPreferences, date: LocalDate) {
        _content.value = SwaraContentState.Loading
        runCatching {
            getDailyPanchanga(prefs.selectedLocation, date, prefs.monthSystem, prefs.ayanamsha, includeExtendedTransits = false)
        }.onSuccess { snap ->
            latestSnapshot = snap
            val now = System.currentTimeMillis()
            emitSuccess(snap, now)
            val moon = snap.planets.firstOrNull { it.id.equals("moon", true) }
            val tNum = snap.tithi.firstOrNull()?.number ?: 1
            val isShukla = !snap.paksha.contains("K", ignoreCase = true) || snap.paksha.contains("Śukla", true) || snap.paksha.contains("Shukla", true)
            evaluateSimulator(
                isShukla = isShukla,
                tithiNumber = ((tNum - 1) % 15) + 1,
                nakshatraNumber = moon?.nakshatraNumber ?: (snap.nakshatra.firstOrNull()?.number ?: 1),
                pada = moon?.pada ?: 1
            )
        }.onFailure { err ->
            _content.value = SwaraContentState.Error(err.message ?: "Unable to compute Swara Yoga")
        }
    }

    private fun emitSuccess(snap: PanchangaSnapshot, nowMs: Long) {
        val swara = getLiveSwara(snap, nowMs)
        val horas = getLiveHora(snap, nowMs)
        val moon = snap.planets.firstOrNull { it.id.equals("moon", true) }
        val activeTithiNum = snap.tithi.firstOrNull { nowMs in (it.startTimeMs ?: Long.MIN_VALUE)..(it.endTimeMs ?: Long.MAX_VALUE) }?.number
            ?: snap.tithi.firstOrNull()?.number ?: 1
        val activeNakNum = snap.nakshatra.firstOrNull { nowMs in (it.startTimeMs ?: Long.MIN_VALUE)..(it.endTimeMs ?: Long.MAX_VALUE) }?.number
            ?: moon?.nakshatraNumber ?: 1
        val alignment = astrologyRepository.evaluateNakshatraSwaraAlignment(
            paksha = snap.paksha,
            tithiNumber = ((activeTithiNum - 1) % 15) + 1,
            nakshatraNumber = activeNakNum.coerceIn(1, 27),
            pada = moon?.pada ?: 1
        )
        _content.value = SwaraContentState.Success(snap, swara, horas, alignment, nowMs)
    }

    fun selectTab(tab: Int) {
        val clamped = tab.coerceIn(0, 4)
        _uiControls.update { it.copy(selectedTab = clamped) }
    }

    fun ensureCsvTableLoaded() {
        val csv = _uiControls.value.csvTable
        if (csv.rows.isEmpty() && !csv.isGenerating) {
            generateCsvTable(force = false)
        }
    }

    fun selectCsvPreset(preset: SwaraCsvRangePreset) {
        val base = latestBaseDate
        val (start, end) = if (preset == SwaraCsvRangePreset.CUSTOM) {
            _uiControls.value.csvTable.startDate to _uiControls.value.csvTable.endDate
        } else {
            base to base.plusDays((preset.dayCount - 1).coerceAtLeast(0).toLong())
        }
        _uiControls.update {
            it.copy(
                csvTable = it.csvTable.copy(
                    preset = preset,
                    startDate = start,
                    endDate = end,
                    errorMessage = null
                )
            )
        }
        generateCsvTable(force = true)
    }

    fun setCsvCustomDates(start: LocalDate, end: LocalDate) {
        val orderedStart = if (end.isBefore(start)) end else start
        val orderedEnd = if (end.isBefore(start)) start else end
        val clampedEnd = if (ChronoUnit.DAYS.between(orderedStart, orderedEnd) >= SwaraCsvExporter.MAX_RANGE_DAYS) {
            orderedStart.plusDays((SwaraCsvExporter.MAX_RANGE_DAYS - 1).toLong())
        } else {
            orderedEnd
        }
        _uiControls.update {
            it.copy(
                csvTable = it.csvTable.copy(
                    preset = SwaraCsvRangePreset.CUSTOM,
                    startDate = orderedStart,
                    endDate = clampedEnd,
                    errorMessage = null
                )
            )
        }
        generateCsvTable(force = true)
    }

    fun generateCsvTable(force: Boolean = true) {
        val prefs = latestPreferences
        val csvState = _uiControls.value.csvTable
        val start = csvState.startDate
        val end = csvState.endDate
        val computeKey = "${prefs.selectedLocation.name}|${prefs.selectedLocation.latitude}|${prefs.selectedLocation.longitude}|${prefs.selectedLocation.timezone}|${prefs.monthSystem.apiKey}|${prefs.ayanamsha.apiKey}|$start|$end"
        if (!force && computeKey == lastCsvComputeKey && csvState.rows.isNotEmpty()) return

        csvJob?.cancel()
        csvJob = viewModelScope.launch {
            _uiControls.update {
                it.copy(csvTable = it.csvTable.copy(isGenerating = true, errorMessage = null))
            }
            val result = runCatching {
                withContext(Dispatchers.Default) {
                    val totalDays = (ChronoUnit.DAYS.between(start, end).toInt() + 1)
                        .coerceIn(1, SwaraCsvExporter.MAX_RANGE_DAYS)
                    buildList(totalDays) {
                        for (offset in 0 until totalDays) {
                            val d = start.plusDays(offset.toLong())
                            val snap = getDailyPanchanga(
                                location = prefs.selectedLocation,
                                date = d,
                                monthSystem = prefs.monthSystem,
                                ayanamsha = prefs.ayanamsha,
                                includeExtendedTransits = false
                            )
                            add(SwaraCsvExporter.rowFromSnapshot(snap))
                        }
                    }
                }
            }
            result.onSuccess { rows ->
                lastCsvComputeKey = computeKey
                _uiControls.update {
                    it.copy(
                        csvTable = it.csvTable.copy(
                            rows = rows,
                            isGenerating = false,
                            errorMessage = null
                        )
                    )
                }
            }.onFailure { err ->
                _uiControls.update {
                    it.copy(
                        csvTable = it.csvTable.copy(
                            isGenerating = false,
                            errorMessage = err.message ?: "Unable to generate Swara CSV table"
                        )
                    )
                }
            }
        }
    }

    fun buildCsvString(language: AppLanguage): String =
        SwaraCsvExporter.toCsv(_uiControls.value.csvTable.rows, language = language, includeUtf8Bom = true)

    fun suggestedCsvFileName(): String {
        val csv = _uiControls.value.csvTable
        return SwaraCsvExporter.suggestedFileName(
            locationName = latestPreferences.selectedLocation.name,
            startDateIso = csv.startDate.toString(),
            endDateIso = csv.endDate.toString()
        )
    }

    fun selectCycleFilter(filter: SwaraCycleFilter) = _uiControls.update { it.copy(cycleFilter = filter) }

    fun evaluateSimulator(
        isShukla: Boolean = _uiControls.value.simulator.isShukla,
        tithiNumber: Int = _uiControls.value.simulator.tithiNumber,
        nakshatraNumber: Int = _uiControls.value.simulator.nakshatraNumber,
        pada: Int = _uiControls.value.simulator.pada
    ) {
        val tClamped = tithiNumber.coerceIn(1, 15)
        val nClamped = nakshatraNumber.coerceIn(1, 27)
        val pClamped = pada.coerceIn(1, 4)
        val result = astrologyRepository.evaluateNakshatraSwaraAlignment(
            paksha = if (isShukla) "Shukla" else "Krishna",
            tithiNumber = tClamped,
            nakshatraNumber = nClamped,
            pada = pClamped
        )
        _uiControls.update {
            it.copy(
                simulator = SwaraSimulatorState(
                    isShukla = isShukla,
                    tithiNumber = tClamped,
                    nakshatraNumber = nClamped,
                    pada = pClamped,
                    result = result
                )
            )
        }
    }

    fun onPreviousDay() = sessionHolder.shiftDays(-1)
    fun onNextDay() = sessionHolder.shiftDays(1)
    fun onSelectToday() = sessionHolder.selectToday(latestPreferences.selectedLocation.timezone)
    fun onSelectDate(date: LocalDate) = sessionHolder.selectDate(date)

    fun toggleLanguage() {
        val next = latestPreferences.language.toggled()
        viewModelScope.launch { preferencesRepository.setLanguage(next) }
    }

    fun retry() {
        val snap = latestSnapshot
        if (snap != null) {
            emitSuccess(snap, System.currentTimeMillis())
        } else {
            lastComputeKey = null
            viewModelScope.launch { load(latestPreferences, sessionHolder.selectedDate.value) }
        }
    }
}
