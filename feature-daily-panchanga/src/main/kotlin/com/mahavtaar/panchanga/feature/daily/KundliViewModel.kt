package com.mahavtaar.panchanga.feature.daily

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mahavtaar.panchanga.core.TimeFormatters
import com.mahavtaar.panchanga.data.session.PanchangaSessionHolder
import com.mahavtaar.panchanga.domain.model.BirthCircumstanceFlags
import com.mahavtaar.panchanga.domain.model.BphsCalculationConfig
import com.mahavtaar.panchanga.domain.model.BphsGlossaryEntry
import com.mahavtaar.panchanga.domain.model.BphsKundliMilanReport
import com.mahavtaar.panchanga.domain.model.BtrRectificationSnapshot
import com.mahavtaar.panchanga.domain.model.CityLocation
import com.mahavtaar.panchanga.domain.model.DashaSubLevelNode
import com.mahavtaar.panchanga.domain.model.DetailedAntardashaPhala
import com.mahavtaar.panchanga.domain.model.GocharReport
import com.mahavtaar.panchanga.domain.model.GunaMilanReport
import com.mahavtaar.panchanga.domain.model.KundliBirthInput
import com.mahavtaar.panchanga.domain.model.KundliJsonExporter
import com.mahavtaar.panchanga.domain.model.KundliReport
import com.mahavtaar.panchanga.domain.model.MonthlyKakshyaDay
import com.mahavtaar.panchanga.domain.model.NashtaJatakaResult
import com.mahavtaar.panchanga.domain.model.SavedKundliChart
import com.mahavtaar.panchanga.domain.model.ShantiVidhiProtocol
import com.mahavtaar.panchanga.domain.model.SudarshanaChakraState
import com.mahavtaar.panchanga.domain.model.SudarshanaHouseTripleVerdict
import com.mahavtaar.panchanga.domain.model.UserPreferences
import com.mahavtaar.panchanga.domain.repository.AstrologyRepository
import com.mahavtaar.panchanga.domain.repository.LocationRepository
import com.mahavtaar.panchanga.domain.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject

enum class KundliTab {
    CHARTS,
    PLANETS,
    DASHA,
    VARGAS,
    SHADBALA,
    ASHTAKAVARGA,
    KP,
    JAIMINI,
    YOGAS,
    GOCHAR,
    REMEDIES_CLASSICAL,
    AUDIT_EXPORT,
    GUNA_MILAN
}

data class KundliUiState(
    val preferences: UserPreferences = UserPreferences(),
    val input: KundliBirthInput = KundliBirthInput(),
    val bphsConfig: BphsCalculationConfig = BphsCalculationConfig(),
    val showBphsSettings: Boolean = false,
    val nashtaJatakaResult: NashtaJatakaResult? = null,
    val savedCharts: List<SavedKundliChart> = emptyList(),
    val savedLocations: List<CityLocation> = emptyList(),
    val citySearchQuery: String = "",
    val cityResults: List<CityLocation> = emptyList(),
    val chartStyle: KundliChartStyle = KundliChartStyle.NORTH_INDIAN,
    val selectedTab: KundliTab = KundliTab.CHARTS,
    val selectedVargaCode: String = "D9",
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val report: KundliReport? = null,
    val selectedTransitDate: LocalDate = LocalDate.now(),
    val customGocharReport: GocharReport? = null,
    // Guna Milan inputs
    val boyName: String = "Var",
    val boyNakshatra: Int = 1,
    val boyPada: Int = 1,
    val boyRasi: Int = 0,
    val boyManglik: Boolean = false,
    val girlName: String = "Kanya",
    val girlNakshatra: Int = 4,
    val girlPada: Int = 2,
    val girlRasi: Int = 1,
    val girlManglik: Boolean = false,
    val gunaMilanReport: GunaMilanReport? = null,
    // Phase 5-8 interactive extensions
    val expandedSubLevels: Map<String, List<DashaSubLevelNode>> = emptyMap(),
    val selectedDetailedPair: DetailedAntardashaPhala? = null,
    val sudarshanaTargetDate: LocalDate? = null,
    val sudarshanaOverride: SudarshanaChakraState? = null,
    val sudarshanaVerdictsOverride: List<SudarshanaHouseTripleVerdict>? = null,
    val sudarshanaSelectedHouse: Int = 1,
    val showBtrStudio: Boolean = false,
    val btrOffsetSeconds: Int = 0,
    val btrLifeEventYear: Int? = null,
    val btrSnapshot: BtrRectificationSnapshot? = null,
    val birthCircumstances: BirthCircumstanceFlags = BirthCircumstanceFlags(),
    val shantiVidhiProtocolsOverride: List<ShantiVidhiProtocol> = emptyList(),
    // Phase 9-12 Encyclopedic extensions (Glossary, 2-Chart Milan Studio, Monthly Kakshya Calendar)
    val showBphsGlossary: Boolean = false,
    val glossaryEntries: List<BphsGlossaryEntry> = emptyList(),
    val showKundliMilanStudio: Boolean = false,
    val milanGroomChartId: Long? = null,
    val milanBrideChartId: Long? = null,
    val isComputingMilan: Boolean = false,
    val bphsMilanReport: BphsKundliMilanReport? = null,
    val kakshyaCalendarYear: Int = LocalDate.now().year,
    val kakshyaCalendarMonth: Int = LocalDate.now().monthValue,
    val monthlyKakshyaCalendar: List<MonthlyKakshyaDay> = emptyList()
)

@HiltViewModel
class KundliViewModel @Inject constructor(
    private val astrologyRepository: AstrologyRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val locationRepository: LocationRepository,
    private val sessionHolder: PanchangaSessionHolder
) : ViewModel() {

    private val _uiState = MutableStateFlow(KundliUiState(selectedTransitDate = sessionHolder.selectedDate.value))
    val uiState: StateFlow<KundliUiState> = _uiState.asStateFlow()
    private var initializedLocation = false

    init {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                val prevConfig = _uiState.value.bphsConfig
                val prevAyanamsha = _uiState.value.input.ayanamsha
                _uiState.update { cur ->
                    val nextInput = if (!initializedLocation) {
                        initializedLocation = true
                        cur.input.copy(location = prefs.selectedLocation, ayanamsha = prefs.ayanamsha)
                    } else {
                        cur.input.copy(ayanamsha = prefs.ayanamsha)
                    }
                    cur.copy(preferences = prefs, input = nextInput, bphsConfig = prefs.bphsConfig)
                }
                if (_uiState.value.report == null) {
                    computeKundli()
                    recomputeGunaMilan()
                } else if (prevConfig != prefs.bphsConfig || prevAyanamsha != prefs.ayanamsha) {
                    computeKundli()
                }
            }
        }
        viewModelScope.launch {
            sessionHolder.selectedDate.collect { date ->
                val rep = _uiState.value.report
                if (rep != null) {
                    val ayanamsha = _uiState.value.input.ayanamsha
                    val gochar = astrologyRepository.computeGocharForDate(
                        natalMoonSignIndex = rep.moonSignIndex,
                        natalLagnaSignIndex = rep.lagnaSignIndex,
                        transitDate = date,
                        ayanamsha = ayanamsha
                    )
                    val refreshedReport = runCatching {
                        astrologyRepository.computeDateDependentBphs(rep, date)
                    }.getOrDefault(rep)
                    val kakshyaCal = runCatching {
                        astrologyRepository.computeMonthlyKakshyaCalendar(refreshedReport, date.year, date.monthValue)
                    }.getOrDefault(emptyList())
                    _uiState.update {
                        it.copy(
                            selectedTransitDate = date,
                            customGocharReport = gochar,
                            report = refreshedReport,
                            kakshyaCalendarYear = date.year,
                            kakshyaCalendarMonth = date.monthValue,
                            monthlyKakshyaCalendar = kakshyaCal
                        )
                    }
                } else {
                    _uiState.update { it.copy(selectedTransitDate = date) }
                }
            }
        }
        viewModelScope.launch {
            astrologyRepository.observeSavedKundliCharts().collect { charts ->
                _uiState.update { cur ->
                    val gId = cur.milanGroomChartId?.takeIf { id -> charts.any { it.id == id } } ?: charts.firstOrNull()?.id
                    val bId = cur.milanBrideChartId?.takeIf { id -> charts.any { it.id == id } }
                        ?: charts.drop(1).firstOrNull()?.id ?: charts.firstOrNull()?.id
                    cur.copy(savedCharts = charts, milanGroomChartId = gId, milanBrideChartId = bId)
                }
            }
        }
        viewModelScope.launch {
            locationRepository.observeSavedLocations().collect { saved ->
                val popular = runCatching { locationRepository.getPopularCities() }.getOrDefault(emptyList())
                _uiState.update { cur ->
                    val merged = if (cur.citySearchQuery.isBlank()) {
                        mergeDeduplicatedCities(saved, popular)
                    } else {
                        cur.cityResults
                    }
                    cur.copy(savedLocations = saved, cityResults = merged)
                }
            }
        }
        viewModelScope.launch {
            val popular = runCatching { locationRepository.getPopularCities() }.getOrDefault(emptyList())
            _uiState.update { cur ->
                cur.copy(cityResults = mergeDeduplicatedCities(cur.savedLocations, popular))
            }
        }
    }

    private fun mergeDeduplicatedCities(primary: List<CityLocation>, secondary: List<CityLocation>): List<CityLocation> {
        val seen = HashSet<String>()
        val result = ArrayList<CityLocation>(primary.size + secondary.size)
        for (c in primary + secondary) {
            val key = c.name.trim().lowercase()
            if (seen.add(key)) {
                result.add(c)
            }
        }
        return result
    }

    fun setInitialTab(tab: KundliTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectTab(tab: KundliTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun setChartStyle(style: KundliChartStyle) {
        _uiState.update { it.copy(chartStyle = style) }
    }

    fun selectVarga(code: String) {
        _uiState.update { it.copy(selectedVargaCode = code) }
    }

    fun setShowBphsSettings(show: Boolean) {
        _uiState.update { it.copy(showBphsSettings = show) }
    }

    fun updateBphsConfig(config: BphsCalculationConfig) {
        _uiState.update { it.copy(bphsConfig = config) }
        viewModelScope.launch {
            preferencesRepository.setBphsConfig(config)
        }
        computeKundli()
    }

    fun runNashtaJataka() {
        val s = _uiState.value
        val result = astrologyRepository.computeNashtaJataka(
            location = s.input.location,
            ayanamsha = s.input.ayanamsha,
            queryTimestampMs = System.currentTimeMillis()
        )
        _uiState.update { it.copy(nashtaJatakaResult = result) }
    }

    fun runInteractiveNashtaJataka(directionIndex: Int, aksharaIndex: Int, limbIndex: Int) {
        val s = _uiState.value
        val result = astrologyRepository.computeInteractiveNashtaJataka(
            location = s.input.location,
            ayanamsha = s.input.ayanamsha,
            queryTimestampMs = System.currentTimeMillis(),
            directionIndex = directionIndex,
            aksharaIndex = aksharaIndex,
            limbIndex = limbIndex
        )
        _uiState.update { it.copy(nashtaJatakaResult = result) }
    }

    fun toggleVimshottariSubLevel(parent: DashaSubLevelNode) {
        val key = "${parent.level}_${parent.planetId}_${parent.startMs}"
        val curMap = _uiState.value.expandedSubLevels
        if (curMap.containsKey(key)) {
            _uiState.update { it.copy(expandedSubLevels = curMap - key) }
        } else {
            val targetMs = _uiState.value.selectedTransitDate
                .atTime(12, 0)
                .atZone(TimeFormatters.safeZoneId(_uiState.value.input.location.timezone))
                .toInstant()
                .toEpochMilli()
            val children = astrologyRepository.expandVimshottariSubLevel(parent, targetMs)
            _uiState.update { it.copy(expandedSubLevels = curMap + (key to children)) }
        }
    }

    fun inspectDetailedDashaPair(mahaId: String, antarId: String) {
        val rep = _uiState.value.report ?: return
        val detail = astrologyRepository.evaluateDetailedDashaPair(rep, mahaId, antarId)
        _uiState.update { it.copy(selectedDetailedPair = detail) }
    }

    fun stepSudarshana(years: Int, months: Int, days: Int) {
        val rep = _uiState.value.report ?: return
        val base = _uiState.value.sudarshanaTargetDate ?: _uiState.value.selectedTransitDate
        val next = base.plusYears(years.toLong()).plusMonths(months.toLong()).plusDays(days.toLong())
        val (state, verdicts) = astrologyRepository.computeSudarshanaForDate(rep, next)
        _uiState.update {
            it.copy(
                sudarshanaTargetDate = next,
                sudarshanaOverride = state,
                sudarshanaVerdictsOverride = verdicts
            )
        }
    }

    fun resetSudarshanaDate() {
        _uiState.update {
            it.copy(
                sudarshanaTargetDate = null,
                sudarshanaOverride = null,
                sudarshanaVerdictsOverride = null
            )
        }
    }

    fun selectSudarshanaHouse(houseOffset: Int) {
        _uiState.update { it.copy(sudarshanaSelectedHouse = houseOffset.coerceIn(1, 12)) }
    }

    fun setShowBtrStudio(show: Boolean) {
        if (show) {
            val s = _uiState.value
            val snap = astrologyRepository.computeBtrSnapshot(s.input, s.btrOffsetSeconds, s.btrLifeEventYear)
            _uiState.update { it.copy(showBtrStudio = true, btrSnapshot = snap) }
        } else {
            _uiState.update { it.copy(showBtrStudio = false) }
        }
    }

    fun stepBtrOffset(deltaSeconds: Int) {
        val s = _uiState.value
        val nextOffset = (s.btrOffsetSeconds + deltaSeconds).coerceIn(-7200, 7200)
        val snap = astrologyRepository.computeBtrSnapshot(s.input, nextOffset, s.btrLifeEventYear)
        _uiState.update { it.copy(btrOffsetSeconds = nextOffset, btrSnapshot = snap) }
    }

    fun setBtrLifeEventYear(year: Int?) {
        val s = _uiState.value
        val snap = astrologyRepository.computeBtrSnapshot(s.input, s.btrOffsetSeconds, year)
        _uiState.update { it.copy(btrLifeEventYear = year, btrSnapshot = snap) }
    }

    fun applyBtrTime() {
        val s = _uiState.value
        val deltaSec = s.btrOffsetSeconds
        _uiState.update { it.copy(showBtrStudio = false, btrOffsetSeconds = 0, btrSnapshot = null) }
        if (deltaSec != 0) {
            val cur = s.input
            val maxDay = LocalDate.of(cur.year.coerceIn(1900, 2100), cur.month.coerceIn(1, 12), 1).lengthOfMonth()
            val dt = LocalDateTime.of(
                cur.year.coerceIn(1900, 2100),
                cur.month.coerceIn(1, 12),
                cur.day.coerceIn(1, maxDay),
                cur.hour.coerceIn(0, 23),
                cur.minute.coerceIn(0, 59),
                cur.second.coerceIn(0, 59)
            ).plusSeconds(deltaSec.toLong())
            _uiState.update {
                it.copy(
                    input = cur.copy(
                        year = dt.year,
                        month = dt.monthValue,
                        day = dt.dayOfMonth,
                        hour = dt.hour,
                        minute = dt.minute,
                        second = dt.second
                    ),
                    statusMessage = "Rectified birth time by ${if (deltaSec > 0) "+" else ""}${deltaSec}s"
                )
            }
            computeKundli()
        }
    }

    fun updateBirthCircumstances(flags: BirthCircumstanceFlags) {
        val rep = _uiState.value.report
        val updatedProtocols = if (rep != null) {
            astrologyRepository.computeShantiVidhiWithCircumstances(rep, flags)
        } else emptyList()
        _uiState.update {
            it.copy(
                birthCircumstances = flags,
                shantiVidhiProtocolsOverride = updatedProtocols
            )
        }
    }

    fun setDefaultKundliChart(chartId: Long?) {
        viewModelScope.launch {
            preferencesRepository.setDefaultKundliChartId(chartId)
            _uiState.update {
                it.copy(statusMessage = if (chartId != null) "Default chart linked to Daily Panchanga" else "Default Panchanga chart cleared")
            }
        }
    }

    fun setShowBphsGlossary(show: Boolean) {
        if (show && _uiState.value.glossaryEntries.isEmpty()) {
            val entries = astrologyRepository.getBphsGlossary()
            _uiState.update { it.copy(showBphsGlossary = true, glossaryEntries = entries) }
        } else {
            _uiState.update { it.copy(showBphsGlossary = show) }
        }
    }

    fun setShowKundliMilanStudio(show: Boolean) {
        _uiState.update { it.copy(showKundliMilanStudio = show) }
    }

    fun selectMilanGroom(chartId: Long) {
        _uiState.update { it.copy(milanGroomChartId = chartId) }
    }

    fun selectMilanBride(chartId: Long) {
        _uiState.update { it.copy(milanBrideChartId = chartId) }
    }

    fun computeBphsKundliMilan() {
        val s = _uiState.value
        val groomInput = s.savedCharts.firstOrNull { it.id == s.milanGroomChartId }?.input ?: s.input
        val brideInput = s.savedCharts.firstOrNull { it.id == s.milanBrideChartId }?.input
            ?: s.input.copy(
                name = if (s.girlName.isNotBlank()) s.girlName else "Partner B",
                year = (s.input.year + 2).coerceAtMost(2020),
                month = ((s.input.month + 3) % 12) + 1,
                day = ((s.input.day + 9) % 27) + 1
            )
        viewModelScope.launch {
            _uiState.update { it.copy(isComputingMilan = true) }
            runCatching {
                astrologyRepository.computeBphsKundliMilan(
                    groomInput = groomInput,
                    brideInput = brideInput,
                    bphsConfig = s.bphsConfig
                )
            }.onSuccess { milan ->
                _uiState.update { it.copy(isComputingMilan = false, bphsMilanReport = milan) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isComputingMilan = false, statusMessage = err.message ?: "Kundli Milan computation failed")
                }
            }
        }
    }

    fun stepKakshyaCalendarMonth(deltaMonths: Int) {
        val s = _uiState.value
        val rep = s.report ?: return
        val nextDate = LocalDate.of(s.kakshyaCalendarYear, s.kakshyaCalendarMonth, 1).plusMonths(deltaMonths.toLong())
        viewModelScope.launch {
            val days = runCatching {
                astrologyRepository.computeMonthlyKakshyaCalendar(rep, nextDate.year, nextDate.monthValue)
            }.getOrDefault(emptyList())
            _uiState.update {
                it.copy(
                    kakshyaCalendarYear = nextDate.year,
                    kakshyaCalendarMonth = nextDate.monthValue,
                    monthlyKakshyaCalendar = days
                )
            }
        }
    }

    fun updateBirthInput(transform: (KundliBirthInput) -> KundliBirthInput) {
        _uiState.update { it.copy(input = transform(it.input)) }
    }

    fun searchCities(query: String) {
        _uiState.update { it.copy(citySearchQuery = query) }
        viewModelScope.launch {
            val q = query.trim()
            val savedMatches = if (q.isBlank()) {
                _uiState.value.savedLocations
            } else {
                _uiState.value.savedLocations.filter {
                    it.name.contains(q, ignoreCase = true) || it.country.contains(q, ignoreCase = true)
                }
            }
            val catalogMatches = runCatching {
                if (q.isBlank()) locationRepository.getPopularCities()
                else locationRepository.searchCities(q, limit = 30)
            }.getOrDefault(emptyList())
            _uiState.update { it.copy(cityResults = mergeDeduplicatedCities(savedMatches, catalogMatches)) }
        }
    }

    fun selectBirthCity(city: CityLocation) {
        _uiState.update { it.copy(input = it.input.copy(location = city)) }
        viewModelScope.launch {
            runCatching { locationRepository.saveLocation(city) }
        }
        computeKundli()
    }

    fun rectifyMinutes(deltaMinutes: Int) {
        val cur = _uiState.value.input
        val dt = LocalDateTime.of(
            cur.year.coerceIn(1900, 2100),
            cur.month.coerceIn(1, 12),
            cur.day.coerceIn(1, 28).coerceAtMost(LocalDate.of(cur.year.coerceIn(1900, 2100), cur.month.coerceIn(1, 12), 1).lengthOfMonth()),
            cur.hour.coerceIn(0, 23),
            cur.minute.coerceIn(0, 59)
        ).plusMinutes(deltaMinutes.toLong())
        _uiState.update {
            it.copy(
                input = cur.copy(
                    year = dt.year,
                    month = dt.monthValue,
                    day = dt.dayOfMonth,
                    hour = dt.hour,
                    minute = dt.minute
                )
            )
        }
        computeKundli()
    }

    fun setBirthNow() {
        val cur = _uiState.value.input
        val zone = TimeFormatters.safeZoneId(cur.location.timezone)
        val zdt = Instant.now().atZone(zone)
        _uiState.update {
            it.copy(
                input = cur.copy(
                    year = zdt.year,
                    month = zdt.monthValue,
                    day = zdt.dayOfMonth,
                    hour = zdt.hour,
                    minute = zdt.minute
                )
            )
        }
        computeKundli()
    }

    fun saveCurrentProfile() {
        val currentState = _uiState.value
        val input = currentState.input
        viewModelScope.launch {
            runCatching {
                val rep = currentState.report ?: astrologyRepository.computeKundli(input)
                val nowMs = System.currentTimeMillis()
                val existing = currentState.savedCharts.firstOrNull {
                    it.input.name.equals(input.name, ignoreCase = true) &&
                        it.input.year == input.year &&
                        it.input.month == input.month &&
                        it.input.day == input.day &&
                        it.input.hour == input.hour &&
                        it.input.minute == input.minute
                }
                val chart = SavedKundliChart(
                    id = existing?.id ?: 0L,
                    input = input,
                    lagnaSignIndex = rep.lagnaSignIndex,
                    moonSignIndex = rep.moonSignIndex,
                    moonNakshatraNumber = rep.moonNakshatraNumber,
                    createdAtMs = existing?.createdAtMs ?: nowMs,
                    updatedAtMs = nowMs
                )
                astrologyRepository.saveKundliChart(chart)
            }.onSuccess {
                _uiState.update { it.copy(statusMessage = "Saved chart: ${input.name}") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = err.message ?: "Save failed") }
            }
        }
    }

    fun loadSavedChart(chart: SavedKundliChart) {
        _uiState.update { it.copy(input = chart.input) }
        computeKundli()
    }

    fun deleteSavedChart(chartId: Long) {
        viewModelScope.launch {
            astrologyRepository.deleteKundliChart(chartId)
        }
    }

    fun importKundliJson(raw: String) {
        KundliJsonExporter.decodeBirthInput(raw)
            .onSuccess { importedInput ->
                _uiState.update {
                    it.copy(
                        input = importedInput,
                        statusMessage = "Imported chart: ${importedInput.name}"
                    )
                }
                computeKundli()
            }
            .onFailure { err ->
                _uiState.update {
                    it.copy(statusMessage = "Invalid JSON: ${err.message.orEmpty()}")
                }
            }
    }

    fun setStatusMessage(msg: String) = _uiState.update { it.copy(statusMessage = msg) }
    fun clearStatusMessage() = _uiState.update { it.copy(statusMessage = null) }

    fun computeKundli() {
        val currentState = _uiState.value
        val currentInput = currentState.input
        val currentConfig = currentState.bphsConfig
        val currentDate = currentState.selectedTransitDate
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                astrologyRepository.computeKundli(
                    input = currentInput,
                    bphsConfig = currentConfig,
                    targetDate = currentDate
                )
            }.onSuccess { rep ->
                val gochar = astrologyRepository.computeGocharForDate(
                    natalMoonSignIndex = rep.moonSignIndex,
                    natalLagnaSignIndex = rep.lagnaSignIndex,
                    transitDate = _uiState.value.selectedTransitDate,
                    ayanamsha = currentInput.ayanamsha
                )
                val refreshedProtocols = astrologyRepository.computeShantiVidhiWithCircumstances(rep, _uiState.value.birthCircumstances)
                val calDate = _uiState.value.selectedTransitDate
                val kakshyaCal = runCatching {
                    astrologyRepository.computeMonthlyKakshyaCalendar(rep, calDate.year, calDate.monthValue)
                }.getOrDefault(emptyList())
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        report = rep,
                        customGocharReport = gochar,
                        expandedSubLevels = emptyMap(),
                        selectedDetailedPair = null,
                        sudarshanaTargetDate = null,
                        sudarshanaOverride = null,
                        sudarshanaVerdictsOverride = null,
                        shantiVidhiProtocolsOverride = refreshedProtocols,
                        kakshyaCalendarYear = calDate.year,
                        kakshyaCalendarMonth = calDate.monthValue,
                        monthlyKakshyaCalendar = kakshyaCal
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Kundli calculation failed") }
            }
        }
    }

    fun updateGocharDate(date: LocalDate) {
        sessionHolder.selectDate(date)
    }

    fun onPreviousDay() = sessionHolder.shiftDays(-1)
    fun onNextDay() = sessionHolder.shiftDays(1)
    fun onSelectToday() = sessionHolder.selectToday(_uiState.value.preferences.selectedLocation.timezone)
    fun onSelectDate(date: LocalDate) = sessionHolder.selectDate(date)

    fun resetGocharToday() {
        onSelectToday()
    }

    fun updateGunaMilan(
        boyName: String = _uiState.value.boyName,
        boyNakshatra: Int = _uiState.value.boyNakshatra,
        boyPada: Int = _uiState.value.boyPada,
        boyRasi: Int = _uiState.value.boyRasi,
        boyManglik: Boolean = _uiState.value.boyManglik,
        girlName: String = _uiState.value.girlName,
        girlNakshatra: Int = _uiState.value.girlNakshatra,
        girlPada: Int = _uiState.value.girlPada,
        girlRasi: Int = _uiState.value.girlRasi,
        girlManglik: Boolean = _uiState.value.girlManglik
    ) {
        _uiState.update {
            it.copy(
                boyName = boyName,
                boyNakshatra = boyNakshatra,
                boyPada = boyPada,
                boyRasi = boyRasi,
                boyManglik = boyManglik,
                girlName = girlName,
                girlNakshatra = girlNakshatra,
                girlPada = girlPada,
                girlRasi = girlRasi,
                girlManglik = girlManglik
            )
        }
        recomputeGunaMilan()
    }

    private fun recomputeGunaMilan() {
        val s = _uiState.value
        val result = astrologyRepository.computeGunaMilan(
            boyName = s.boyName,
            boyNakshatra = s.boyNakshatra,
            boyPada = s.boyPada,
            boyRasi = s.boyRasi,
            boyManglik = s.boyManglik,
            girlName = s.girlName,
            girlNakshatra = s.girlNakshatra,
            girlPada = s.girlPada,
            girlRasi = s.girlRasi,
            girlManglik = s.girlManglik
        )
        _uiState.update { it.copy(gunaMilanReport = result) }
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val current = preferencesRepository.preferences.first().language
            preferencesRepository.setLanguage(current.toggled())
        }
    }
}
