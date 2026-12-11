package com.mahavtaar.panchanga.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mahavtaar.panchanga.core.TimeFormatters
import com.mahavtaar.panchanga.core.VedicHindiNames
import com.mahavtaar.panchanga.data.session.PanchangaSessionHolder
import com.mahavtaar.panchanga.domain.model.AccessPolicy
import com.mahavtaar.panchanga.domain.model.AlertAudioSettings
import com.mahavtaar.panchanga.domain.model.AppFeatureKey
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.AppPageKey
import com.mahavtaar.panchanga.domain.model.AppToolCatalog
import com.mahavtaar.panchanga.domain.model.AppToolDefinition
import com.mahavtaar.panchanga.domain.model.DailyHoras
import com.mahavtaar.panchanga.domain.model.GlobalSearchDomain
import com.mahavtaar.panchanga.domain.model.GlobalSearchMatcher
import com.mahavtaar.panchanga.domain.model.GlobalSearchResult
import com.mahavtaar.panchanga.domain.model.NotificationRule
import com.mahavtaar.panchanga.domain.model.PanchangaSnapshot
import com.mahavtaar.panchanga.domain.model.SwaraNadi
import com.mahavtaar.panchanga.domain.model.SwaraYogaState
import com.mahavtaar.panchanga.domain.model.TimingInterval
import com.mahavtaar.panchanga.domain.model.UserPreferences
import com.mahavtaar.panchanga.domain.model.VedicAlertEventType
import com.mahavtaar.panchanga.domain.notifications.AlertEnginePort
import com.mahavtaar.panchanga.domain.repository.NotificationStudioRepository
import com.mahavtaar.panchanga.domain.repository.PanchangaRepository
import com.mahavtaar.panchanga.domain.repository.UserPreferencesRepository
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
import javax.inject.Inject

data class GlobalSearchUiState(
    val query: String = "",
    val selectedDomain: GlobalSearchDomain = GlobalSearchDomain.ALL,
    val preferences: UserPreferences = UserPreferences(),
    val rules: List<NotificationRule> = emptyList(),
    val audioSettings: AlertAudioSettings = AlertAudioSettings(),
    val snapshot: PanchangaSnapshot? = null,
    val dailyHoras: DailyHoras? = null,
    val liveSwara: SwaraYogaState? = null,
    val recentToolIds: List<String> = emptyList(),
    val nowMs: Long = System.currentTimeMillis()
)

@HiltViewModel
class GlobalSearchViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val panchangaRepository: PanchangaRepository,
    private val notificationStudioRepository: NotificationStudioRepository,
    private val alertEngine: AlertEnginePort,
    private val sessionHolder: PanchangaSessionHolder
) : ViewModel() {

    private val _uiState = MutableStateFlow(GlobalSearchUiState())
    val uiState: StateFlow<GlobalSearchUiState> = _uiState.asStateFlow()

    private var lastSnapKey: String? = null

    init {
        viewModelScope.launch {
            combine(
                preferencesRepository.preferences,
                notificationStudioRepository.observeRules(),
                notificationStudioRepository.observeAudioSettings(),
                sessionHolder.selectedDate
            ) { prefs, rules, audio, date ->
                Triple(prefs, rules to audio, date)
            }.collect { (prefs, notifPair, date) ->
                val (rules, audio) = notifPair
                _uiState.update {
                    it.copy(
                        preferences = prefs,
                        rules = rules,
                        audioSettings = audio,
                        nowMs = System.currentTimeMillis()
                    )
                }
                val snapKey = "${prefs.selectedLocation.name}|${prefs.selectedLocation.latitude}|${prefs.selectedLocation.longitude}|${prefs.selectedLocation.timezone}|${prefs.monthSystem.apiKey}|${prefs.ayanamsha.apiKey}|$date"
                if (snapKey != lastSnapKey || _uiState.value.snapshot == null) {
                    lastSnapKey = snapKey
                    refreshLiveSnapshot(prefs, date)
                }
            }
        }
    }

    private fun refreshLiveSnapshot(prefs: UserPreferences, date: LocalDate) {
        viewModelScope.launch {
            val computed = runCatching {
                withContext(Dispatchers.Default) {
                    val snap = panchangaRepository.getDailyPanchanga(
                        location = prefs.selectedLocation,
                        date = date,
                        monthSystem = prefs.monthSystem,
                        ayanamsha = prefs.ayanamsha,
                        includeExtendedTransits = false
                    )
                    val now = System.currentTimeMillis()
                    val horas = panchangaRepository.computeDailyHoras(snap, now)
                    val swara = panchangaRepository.computeLiveSwaraYoga(snap, now)
                    Triple(snap, horas, swara)
                }
            }.getOrNull() ?: return@launch

            _uiState.update {
                it.copy(
                    snapshot = computed.first,
                    dailyHoras = computed.second,
                    liveSwara = computed.third,
                    nowMs = System.currentTimeMillis()
                )
            }
        }
    }

    fun onOpened() {
        val current = _uiState.value
        val now = System.currentTimeMillis()
        val snap = current.snapshot
        if (snap != null) {
            _uiState.update {
                it.copy(
                    dailyHoras = panchangaRepository.computeDailyHoras(snap, now),
                    liveSwara = panchangaRepository.computeLiveSwaraYoga(snap, now),
                    nowMs = now
                )
            }
        }
    }

    fun setQuery(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun selectDomain(domain: GlobalSearchDomain) {
        _uiState.update { it.copy(selectedDomain = domain) }
    }

    fun recordRecent(toolId: String) {
        _uiState.update { state ->
            val updated = (listOf(toolId) + state.recentToolIds.filterNot { it == toolId }).take(5)
            state.copy(recentToolIds = updated)
        }
    }

    fun togglePinTool(toolId: String) {
        val current = _uiState.value.preferences.pinnedHomeModules
        val updated = if (toolId in current) {
            current.filterNot { it == toolId }
        } else {
            (current + toolId).distinct().take(AppToolCatalog.MAX_PINNED_TOOLS)
        }
        viewModelScope.launch {
            preferencesRepository.setPinnedHomeModules(updated)
        }
    }

    fun toggleAlertRule(eventType: VedicAlertEventType, enabled: Boolean) {
        viewModelScope.launch {
            notificationStudioRepository.setEventEnabled(eventType, enabled)
            when (eventType) {
                VedicAlertEventType.SUNRISE -> preferencesRepository.updateNotificationSettings(notifySunrise = enabled)
                VedicAlertEventType.SUNSET -> preferencesRepository.updateNotificationSettings(notifySunset = enabled)
                VedicAlertEventType.TITHI_CHANGE -> preferencesRepository.updateNotificationSettings(notifyTithiChange = enabled)
                VedicAlertEventType.NAKSHATRA_CHANGE -> preferencesRepository.updateNotificationSettings(notifyNakshatraChange = enabled)
                VedicAlertEventType.VRAT_OBSERVANCE -> preferencesRepository.updateNotificationSettings(notifyVratReminders = enabled)
                else -> Unit
            }
            runCatching { alertEngine.rescheduleAllAlerts() }
        }
    }
}

/**
 * Pure search result builder usable both in Compose and in fast JVM unit tests.
 */
object GlobalSearchIndexBuilder {

    fun buildResults(
        query: String,
        domain: GlobalSearchDomain,
        policy: AccessPolicy,
        preferences: UserPreferences,
        rules: List<NotificationRule>,
        audioSettings: AlertAudioSettings,
        snapshot: PanchangaSnapshot?,
        dailyHoras: DailyHoras?,
        liveSwara: SwaraYogaState?,
        nowMs: Long
    ): List<GlobalSearchResult> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()

        val pinnedSet = preferences.pinnedHomeModules.toSet()
        val out = mutableListOf<GlobalSearchResult>()

        // 1. Tools
        if (domain == GlobalSearchDomain.ALL || domain == GlobalSearchDomain.TOOLS) {
            AppToolCatalog.visibleTools(policy).forEach { tool ->
                val score = GlobalSearchMatcher.scoreMatch(
                    query = q,
                    primaryEn = tool.titleEn,
                    primaryHi = tool.titleHi,
                    secondaryEn = tool.subtitleEn,
                    secondaryHi = tool.subtitleHi,
                    keywords = "${tool.keywords} ${tool.category.titleEn} ${tool.category.titleHi}"
                )
                if (score > 0) {
                    out += GlobalSearchResult.ToolResult(
                        tool = tool,
                        isPinned = tool.id in pinnedSet,
                        score = score + if (tool.id in pinnedSet) 6 else 0
                    )
                }
            }
        }

        // 2. Today's Live Timings & Panchanga
        if ((domain == GlobalSearchDomain.ALL || domain == GlobalSearchDomain.TIMINGS) && snapshot != null) {
            buildLiveTimings(snapshot, dailyHoras, liveSwara, policy, nowMs).forEach { candidate ->
                val score = GlobalSearchMatcher.scoreMatch(
                    query = q,
                    primaryEn = candidate.titleEn,
                    primaryHi = candidate.titleHi,
                    secondaryEn = candidate.detailEn,
                    secondaryHi = candidate.detailHi,
                    keywords = candidate.keywords
                )
                if (score > 0) {
                    out += candidate.copy(score = score + if (candidate.isActiveNow) 12 else 0)
                }
            }
        }

        // 3. All 29 Notification Alert Rules
        if ((domain == GlobalSearchDomain.ALL || domain == GlobalSearchDomain.ALERTS) &&
            policy.hasFeature(AppFeatureKey.NOTIFICATIONS_STUDIO)
        ) {
            val effectiveRules = rules.ifEmpty { VedicAlertEventType.entries.map { it.defaultRule() } }
            effectiveRules.forEach { rule ->
                val type = rule.eventType
                val score = GlobalSearchMatcher.scoreMatch(
                    query = q,
                    primaryEn = type.titleEn,
                    primaryHi = type.titleHi,
                    secondaryEn = type.descriptionEn,
                    secondaryHi = type.descriptionHi,
                    keywords = "alert notification alarm reminder अलर्ट सूचना ${type.name.replace('_', ' ')} ${type.category.name.replace('_', ' ')}"
                )
                if (score > 0) {
                    out += GlobalSearchResult.AlertRuleResult(
                        rule = rule,
                        score = score + if (rule.isEnabled) 4 else 0
                    )
                }
            }
        }

        // 4. Settings & Quick Actions
        if (domain == GlobalSearchDomain.ALL || domain == GlobalSearchDomain.SETTINGS) {
            buildSettingsIndex(preferences, audioSettings, policy).forEach { setting ->
                val score = GlobalSearchMatcher.scoreMatch(
                    query = q,
                    primaryEn = setting.titleEn,
                    primaryHi = setting.titleHi,
                    secondaryEn = setting.currentValueEn,
                    secondaryHi = setting.currentValueHi,
                    keywords = setting.keywords
                )
                if (score > 0) {
                    out += setting.copy(score = score)
                }
            }
        }

        return out.sortedWith(compareByDescending<GlobalSearchResult> { it.score }.thenBy { it.stableKey })
    }

    private fun buildLiveTimings(
        snap: PanchangaSnapshot,
        dailyHoras: DailyHoras?,
        liveSwara: SwaraYogaState?,
        policy: AccessPolicy,
        nowMs: Long
    ): List<GlobalSearchResult.LiveTimingResult> {
        val list = mutableListOf<GlobalSearchResult.LiveTimingResult>()
        val canPanchanga = policy.canAccessPage(AppPageKey.DAILY_PANCHANGA)
        val canSchedule = policy.canAccessPage(AppPageKey.TODAY_SCHEDULE)
        val canSwara = policy.canAccessPage(AppPageKey.SWARA_YOGA)
        val canHora = policy.canAccessPage(AppPageKey.HORA)
        val canAgnihotra = policy.canAccessPage(AppPageKey.AGNIHOTRA)
        val timingTarget = if (canSchedule) "schedule" else if (canPanchanga) "panchanga" else "home"

        fun addInterval(
            id: String,
            titleEn: String,
            titleHi: String,
            interval: TimingInterval?,
            detailEn: String,
            detailHi: String,
            targetToolId: String,
            keywords: String
        ) {
            if (interval == null || interval.start.isBlank() || interval.start == "—") return
            val range = if (interval.end.isNotBlank() && interval.end != "—") "${interval.start} – ${interval.end}" else interval.start
            val s = interval.startTimeMs
            val e = interval.endTimeMs
            val isNow = s != null && e != null && nowMs in s..e
            list += GlobalSearchResult.LiveTimingResult(
                id = id,
                titleEn = titleEn,
                titleHi = titleHi,
                timeRangeEn = range,
                timeRangeHi = range,
                detailEn = detailEn,
                detailHi = detailHi,
                isActiveNow = isNow,
                targetToolId = targetToolId,
                keywords = keywords,
                score = 0
            )
        }

        addInterval("rahu_kala", "Rahu Kala", "राहु काल", snap.rahuKala, "Inauspicious period today", "आज का अशुभ राहु काल", timingTarget, "rahu kala kalam inauspicious avoid राहु काल")
        addInterval("abhijit", "Abhijit Muhurta", "अभिजित मुहूर्त", snap.abhijitMuhurta, "Auspicious midday Muhurta", "दोपहर का शुभ अभिजित मुहूर्त", timingTarget, "abhijit muhurta shubh auspicious अभिजित मुहूर्त शुभ")
        addInterval("brahma", "Brahma Muhurta", "ब्रह्म मुहूर्त", snap.brahmaMuhurta, "Sacred pre-dawn meditation window", "प्रातः ब्रह्म मुहूर्त साधना काल", timingTarget, "brahma muhurta dawn meditation ब्रह्म मुहूर्त")
        addInterval("yamaganda", "Yamaganda Kala", "यमगण्ड काल", snap.yamaganda, "Caution period today", "आज का यमगण्ड काल", timingTarget, "yamaganda yama caution यमगण्ड")
        addInterval("gulika", "Gulika Kala", "गुलिक काल", snap.gulikaKala, "Gulika period today", "आज का गुलिक काल", timingTarget, "gulika kala गुलिक काल")
        addInterval("durmuhurta", "Durmuhurta", "दुर्मुहूर्त", snap.durmuhurta.firstOrNull(), "Caution window today", "आज का दुर्मुहूर्त", timingTarget, "durmuhurta inauspicious दुर्मुहूर्त")

        // Sunrise & Sunset
        list += GlobalSearchResult.LiveTimingResult(
            id = "sunrise_today",
            titleEn = "Sunrise · ${snap.city}",
            titleHi = "सूर्योदय · ${snap.city}",
            timeRangeEn = snap.sunrise,
            timeRangeHi = snap.sunrise,
            detailEn = "Morning Agnihotra & Swara window",
            detailHi = "प्रातः अग्निहोत्र व सूर्योदय काल",
            isActiveNow = false,
            targetToolId = if (canAgnihotra) "agnihotra" else timingTarget,
            keywords = "sunrise suryoday morning sun agnihotra सूर्योदय सुबह",
            score = 0
        )
        list += GlobalSearchResult.LiveTimingResult(
            id = "sunset_today",
            titleEn = "Sunset · ${snap.city}",
            titleHi = "सूर्यास्त · ${snap.city}",
            timeRangeEn = snap.sunset,
            timeRangeHi = snap.sunset,
            detailEn = "Evening Agnihotra & Sandhya",
            detailHi = "सायंकाल अग्निहोत्र व संध्या",
            isActiveNow = false,
            targetToolId = if (canAgnihotra) "agnihotra" else timingTarget,
            keywords = "sunset suryast evening sun agnihotra सूर्यास्त शाम",
            score = 0
        )

        // Active Choghadiya
        val activeChog = (snap.gauriChoghadiyaDay + snap.gauriChoghadiyaNight).firstOrNull { ch ->
            val s = ch.startTimeMs
            val e = ch.endTimeMs
            s != null && e != null && nowMs in s..e
        }
        if (activeChog != null) {
            val chNameEn = activeChog.name ?: "Choghadiya"
            val chNameHi = VedicHindiNames.choghadiyaHi(chNameEn)
            val chRange = if (activeChog.end.isNotBlank() && activeChog.end != "—") {
                "${activeChog.start} – ${activeChog.end}"
            } else {
                activeChog.start
            }
            list += GlobalSearchResult.LiveTimingResult(
                id = "active_choghadiya",
                titleEn = "Active Choghadiya: $chNameEn",
                titleHi = "वर्तमान चौघड़िया: $chNameHi",
                timeRangeEn = chRange,
                timeRangeHi = chRange,
                detailEn = if (activeChog.isAuspicious) "Auspicious period now" else "Caution period now",
                detailHi = if (activeChog.isAuspicious) "अभी शुभ चौघड़िया चल रहा है" else "अभी अशुभ चौघड़िया",
                isActiveNow = true,
                targetToolId = timingTarget,
                keywords = "choghadiya amrit shubh labh char rog kaal udveg चौघड़िया अमृत शुभ लाभ",
                score = 0
            )
        }

        // Active Hora & Sub-Tattva
        val activeHora = dailyHoras?.activeHora
        if (activeHora != null && canHora) {
            val activeTattva = dailyHoras.activeTattva
            list += GlobalSearchResult.LiveTimingResult(
                id = "active_hora",
                titleEn = "Live Hora: ${activeHora.ruler} Hora",
                titleHi = "वर्तमान होरा: ${activeHora.ruler}",
                timeRangeEn = "${activeHora.startTime} – ${activeHora.endTime}",
                timeRangeHi = "${activeHora.startTime} – ${activeHora.endTime}",
                detailEn = activeTattva?.let { "Sub-Tattva: ${it.name} (${it.startTime}–${it.endTime})" } ?: "Planetary Hora",
                detailHi = activeTattva?.let { "उप-तत्व: ${it.sanskrit} (${it.startTime}–${it.endTime})" } ?: "ग्रह होरा",
                isActiveNow = true,
                targetToolId = "hora",
                keywords = "hora live current tattva sub-tattva होरा तत्व अभी ${activeHora.ruler}",
                score = 0
            )
        }

        // Active Swara Nadi
        if (liveSwara != null && canSwara) {
            val nadiEn = when (liveSwara.currentActiveSwara) {
                SwaraNadi.IDA -> "Ida Nadi (Left)"
                SwaraNadi.PINGALA -> "Pingala Nadi (Right)"
                SwaraNadi.SUSHUMNA -> "Sushumna Nadi (Both)"
            }
            val nadiHi = when (liveSwara.currentActiveSwara) {
                SwaraNadi.IDA -> "इड़ा नाड़ी (बायाँ)"
                SwaraNadi.PINGALA -> "पिंगला नाड़ी (दायाँ)"
                SwaraNadi.SUSHUMNA -> "सुषुम्णा नाड़ी (मध्य)"
            }
            list += GlobalSearchResult.LiveTimingResult(
                id = "active_swara",
                titleEn = "Live Swara: $nadiEn",
                titleHi = "वर्तमान स्वर: $nadiHi",
                timeRangeEn = liveSwara.sunriseWindow.windowFormatted,
                timeRangeHi = liveSwara.sunriseWindow.windowFormatted,
                detailEn = "Sunrise: ${liveSwara.sunriseSwara.name} · Sunset: ${liveSwara.sunsetSwara.name}",
                detailHi = "सूर्योदय व सूर्यास्त स्वर चक्र",
                isActiveNow = true,
                targetToolId = "swara",
                keywords = "swara nadi ida pingala sushumna live breath स्वर नाड़ी इड़ा पिंगला",
                score = 0
            )
        }

        // Active Tithi & Nakshatra
        val activeTithi = snap.tithi.firstOrNull { seg ->
            nowMs in (seg.startTimeMs ?: Long.MIN_VALUE)..(seg.endTimeMs ?: Long.MAX_VALUE)
        } ?: snap.tithi.firstOrNull()
        if (activeTithi != null && canPanchanga) {
            val tithiHi = VedicHindiNames.tithiHi(activeTithi.number, activeTithi.name)
            val ends = activeTithi.ends?.takeIf { it.isNotBlank() } ?: "All Day"
            list += GlobalSearchResult.LiveTimingResult(
                id = "today_tithi",
                titleEn = "Tithi: ${activeTithi.name}",
                titleHi = "तिथि: $tithiHi",
                timeRangeEn = "Until $ends",
                timeRangeHi = "$ends तक",
                detailEn = "${snap.paksha} · ${snap.masa}",
                detailHi = "${snap.paksha} · ${snap.masa}",
                isActiveNow = true,
                targetToolId = "panchanga",
                keywords = "tithi paksha masa panchanga ekadashi purnima amavasya तिथि पक्ष मास",
                score = 0
            )
        }

        val activeNak = snap.nakshatra.firstOrNull { seg ->
            nowMs in (seg.startTimeMs ?: Long.MIN_VALUE)..(seg.endTimeMs ?: Long.MAX_VALUE)
        } ?: snap.nakshatra.firstOrNull()
        if (activeNak != null && canPanchanga) {
            val nakHi = VedicHindiNames.nakshatraHi(activeNak.number, activeNak.name)
            val ends = activeNak.ends?.takeIf { it.isNotBlank() } ?: "All Day"
            list += GlobalSearchResult.LiveTimingResult(
                id = "today_nakshatra",
                titleEn = "Nakshatra: ${activeNak.name}",
                titleHi = "नक्षत्र: $nakHi",
                timeRangeEn = "Until $ends",
                timeRangeHi = "$ends तक",
                detailEn = "Lunar mansion today",
                detailHi = "आज का चन्द्र नक्षत्र",
                isActiveNow = true,
                targetToolId = "panchanga",
                keywords = "nakshatra star lunar mansion नक्षत्र तारा",
                score = 0
            )
        }

        // Today's Vrats / Festivals
        snap.observances.forEach { obs ->
            val obsHi = VedicHindiNames.observanceHi(obs.id, obs.title)
            list += GlobalSearchResult.LiveTimingResult(
                id = "obs_${obs.id}",
                titleEn = obs.title,
                titleHi = obsHi,
                timeRangeEn = "Today · ${snap.dateIso}",
                timeRangeHi = "आज · ${snap.dateIso}",
                detailEn = obs.subtitle.ifBlank { obs.deity },
                detailHi = obs.subtitle.ifBlank { obs.deity },
                isActiveNow = true,
                targetToolId = if (policy.canAccessPage(AppPageKey.ANNUAL_FESTIVALS)) "festivals" else "panchanga",
                keywords = "vrat festival ekadashi pradosh purnima amavasya chaturthi व्रत पर्व त्योहार एकादशी ${obs.category} ${obs.deity}",
                score = 0
            )
        }

        return list
    }

    private fun buildSettingsIndex(
        prefs: UserPreferences,
        audio: AlertAudioSettings,
        policy: AccessPolicy
    ): List<GlobalSearchResult.SettingActionResult> = buildList {
        if (policy.canAccessPage(AppPageKey.LOCATIONS)) {
            add(
                GlobalSearchResult.SettingActionResult(
                    id = "set_location",
                    titleEn = "Change City / GPS Location",
                    titleHi = "शहर या GPS स्थान बदलें",
                    currentValueEn = "${prefs.selectedLocation.name} (${prefs.selectedLocation.timezone})",
                    currentValueHi = "${prefs.selectedLocation.name} (${prefs.selectedLocation.timezone})",
                    targetToolId = "locations",
                    keywords = "city location gps timezone latitude longitude coordinates स्थान शहर जीपीएस",
                    score = 0
                )
            )
        }
        if (policy.hasFeature(AppFeatureKey.NOTIFICATIONS_STUDIO)) {
            val quietLabelEn = if (audio.quietHoursEnabled) {
                "Quiet Hours ON (${formatMinute(audio.quietStartMinuteOfDay)}–${formatMinute(audio.quietEndMinuteOfDay)})"
            } else {
                "Quiet Hours OFF"
            }
            val quietLabelHi = if (audio.quietHoursEnabled) {
                "क्वाइट आवर्स चालू (${formatMinute(audio.quietStartMinuteOfDay)}–${formatMinute(audio.quietEndMinuteOfDay)})"
            } else {
                "क्वाइट आवर्स बंद"
            }
            add(
                GlobalSearchResult.SettingActionResult(
                    id = "set_quiet_hours",
                    titleEn = "Quiet Hours, DND & Voice Studio",
                    titleHi = "क्वाइट आवर्स, DND व वॉयस स्टूडियो",
                    currentValueEn = quietLabelEn,
                    currentValueHi = quietLabelHi,
                    targetToolId = "notif_studio",
                    keywords = "quiet hours dnd do not disturb silent mute voice tts chime health check क्वाइट साइलेंट म्यूट",
                    score = 0
                )
            )
            add(
                GlobalSearchResult.SettingActionResult(
                    id = "set_notif_health",
                    titleEn = "Notification Health Check",
                    titleHi = "नोटिफिकेशन हेल्थ चेक",
                    currentValueEn = if (audio.masterEnabled) "Master Alerts ON" else "Master Alerts OFF",
                    currentValueHi = if (audio.masterEnabled) "मास्टर अलर्ट चालू" else "मास्टर अलर्ट बंद",
                    targetToolId = "notif_studio",
                    keywords = "health check diagnostics permission exact alarm channel test alert हेल्थ चेक जांच अलर्ट",
                    score = 0
                )
            )
        }
        if (policy.canAccessPage(AppPageKey.SETTINGS)) {
            add(
                GlobalSearchResult.SettingActionResult(
                    id = "set_ayanamsha",
                    titleEn = "Ayanamsha & Month System",
                    titleHi = "अयनांश व मास पद्धति",
                    currentValueEn = "${prefs.ayanamsha.name} · ${prefs.monthSystem.name}",
                    currentValueHi = "${prefs.ayanamsha.name} · ${prefs.monthSystem.name}",
                    targetToolId = "settings",
                    keywords = "ayanamsha lahiri citra raman kp amanta purnimanta month system अयनांश अमांत पूर्णिमांत",
                    score = 0
                )
            )
            add(
                GlobalSearchResult.SettingActionResult(
                    id = "set_theme_lang",
                    titleEn = "Theme, Language & Clock Format",
                    titleHi = "थीम, भाषा व समय प्रारूप",
                    currentValueEn = "${prefs.language.nativeLabel} · ${prefs.themeMode.name}",
                    currentValueHi = "${prefs.language.nativeLabel} · ${prefs.themeMode.name}",
                    targetToolId = "settings",
                    keywords = "theme dark light parchment night language hindi english 24 hour clock थीम भाषा हिन्दी अंग्रेज़ी",
                    score = 0
                )
            )
            add(
                GlobalSearchResult.SettingActionResult(
                    id = "set_widget_glass",
                    titleEn = "Home Widget Frosted Glass & Opacity",
                    titleHi = "होम विजेट ग्लास व पारदर्शिता",
                    currentValueEn = "${prefs.widgetGlassStyle.name} · ${(prefs.widgetOpacity * 100).toInt()}%",
                    currentValueHi = "${prefs.widgetGlassStyle.name} · ${(prefs.widgetOpacity * 100).toInt()}%",
                    targetToolId = "settings",
                    keywords = "widget glass opacity transparency frosted home screen विजेट ग्लास पारदर्शिता",
                    score = 0
                )
            )
        }
        add(
            GlobalSearchResult.SettingActionResult(
                id = "set_drive_sync",
                titleEn = "Google Drive Auto-Sync & Backup",
                titleHi = "गूगल ड्राइव ऑटो-सिंक व बैकअप",
                currentValueEn = "Personal Google Drive cloud backup & restore",
                currentValueHi = "व्यक्तिगत गूगल ड्राइव क्लाउड बैकअप व रीस्टोर",
                targetToolId = "profile",
                keywords = "google drive sync backup restore cloud account privacy गूगल ड्राइव सिंक बैकअप रीस्टोर",
                score = 0
            )
        )
    }

    private fun formatMinute(minOfDay: Int): String {
        val h = (minOfDay / 60).coerceIn(0, 23)
        val m = (minOfDay % 60).coerceIn(0, 59)
        return String.format("%02d:%02d", h, m)
    }
}
