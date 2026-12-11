package com.mahavtaar.panchanga.feature.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mahavtaar.panchanga.domain.model.AngaSegment
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.AppPageKey
import com.mahavtaar.panchanga.domain.model.DailyHoras
import com.mahavtaar.panchanga.domain.model.PanchangaSnapshot
import com.mahavtaar.panchanga.domain.model.SwaraBoundaryEvent
import com.mahavtaar.panchanga.domain.model.SwaraNadi
import com.mahavtaar.panchanga.domain.model.SwaraYogaState
import com.mahavtaar.panchanga.domain.model.TattvaElement
import com.mahavtaar.panchanga.domain.model.TimingInterval
import com.mahavtaar.panchanga.ui.access.LocalAccessPolicy
import com.mahavtaar.panchanga.ui.components.EventStartEndDateTimeView
import com.mahavtaar.panchanga.ui.components.LiveNowClarityBanner
import com.mahavtaar.panchanga.ui.components.StatusPill
import com.mahavtaar.panchanga.ui.components.SwaraNadiBadge
import com.mahavtaar.panchanga.ui.components.TattvaBadge
import com.mahavtaar.panchanga.ui.localization.LocalAppLanguage
import com.mahavtaar.panchanga.ui.localization.LocalStrings
import com.mahavtaar.panchanga.ui.localization.VedicGlossaryCatalog
import com.mahavtaar.panchanga.ui.localization.VedicLocalizer
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors

private enum class LiveNowCategory(
    val testTag: String,
    val emoji: String
) {
    ALL("live_now_cat_all", "✦"),
    PANCHANGA("live_now_cat_panchanga", "🌙"),
    HORA_TATTVA("live_now_cat_hora_tattva", "⏳"),
    SWARA("live_now_cat_swara", "🌬️"),
    MUHURTA("live_now_cat_muhurta", "✨");

    fun label(isHi: Boolean): String = when (this) {
        ALL -> if (isHi) "सभी" else "All"
        PANCHANGA -> if (isHi) "पञ्चाङ्ग" else "Panchanga"
        HORA_TATTVA -> if (isHi) "होरा · तत्त्व" else "Hora & Tattva"
        SWARA -> if (isHi) "स्वर नाड़ी" else "Swara"
        MUHURTA -> if (isHi) "मुहूर्त" else "Muhurta"
    }
}

private data class ActiveMuhurtaBadgeItem(
    val label: String,
    val startFormatted: String,
    val endFormatted: String,
    val isAuspicious: Boolean,
    val progress: Float,
    val remainingMs: Long,
    val endMs: Long?
)

/**
 * Flagship Modern Categorized & Animated "अभी क्या चल रहा है" (Running Right Now) Live Banner.
 * Features pulsing live beacon animation, category filter pills with smooth AnimatedContent
 * transitions, layered Bento tiles with animated progress bars, real-time countdowns for
 * Panchanga / Hora & 5-Sub-Tattva / Swara Nadi / Muhurta & Choghadiya, and Widget Studio.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RunningNowLiveWidgetCard(
    snapshot: PanchangaSnapshot,
    dailyHoras: DailyHoras,
    liveSwara: SwaraYogaState,
    nowMs: Long,
    liveClockText: String,
    onOpenDailyPanchanga: () -> Unit,
    onOpenHora: () -> Unit,
    onOpenSwaraYoga: () -> Unit,
    onOpenTattva: () -> Unit,
    onOpenTodaySchedule: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val strings = LocalStrings.current
    val vedic = LocalVedicColors.current
    val policy = LocalAccessPolicy.current
    var showWidgetStudioSheet by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(LiveNowCategory.ALL) }

    val activeTithi = remember(snapshot.tithi, nowMs) { resolveRunningAnga(snapshot.tithi, nowMs) }
    val sunriseTithi = snapshot.tithi.firstOrNull()
    val activeNak = remember(snapshot.nakshatra, nowMs) { resolveRunningAnga(snapshot.nakshatra, nowMs) }
    val activeYoga = remember(snapshot.yoga, nowMs) { resolveRunningAnga(snapshot.yoga, nowMs) }
    val activeKarana = remember(snapshot.karana, nowMs) { resolveRunningAnga(snapshot.karana, nowMs) }

    val activeHora = dailyHoras.activeHora ?: dailyHoras.horas.firstOrNull()
    val activeTattva = dailyHoras.activeTattva ?: activeHora?.tattvas?.firstOrNull()

    fun inWindow(interval: TimingInterval?): Boolean {
        val s = interval?.startTimeMs ?: return false
        val e = interval.endTimeMs ?: return false
        return nowMs in s..e
    }

    fun progressOf(startMs: Long?, endMs: Long?): Float {
        if (startMs == null || endMs == null || endMs <= startMs) return 0.5f
        return ((nowMs - startMs).toFloat() / (endMs - startMs).toFloat()).coerceIn(0.03f, 1f)
    }

    val tz = snapshot.timezone
    val activeMuhurtas = remember(snapshot, nowMs, lang) {
        buildList {
            fun addIfActive(iv: TimingInterval?, title: String, auspicious: Boolean) {
                if (iv != null && inWindow(iv)) {
                    val rem = ((iv.endTimeMs ?: nowMs) - nowMs).coerceAtLeast(0L)
                    val sText = iv.startTimeMs?.let { VedicLocalizer.formatDateTimeWithSeconds(it, tz, lang) } ?: iv.start
                    val eText = iv.endTimeMs?.let { VedicLocalizer.formatDateTimeWithSeconds(it, tz, lang) } ?: iv.end
                    add(ActiveMuhurtaBadgeItem(title, sText, eText, auspicious, progressOf(iv.startTimeMs, iv.endTimeMs), rem, iv.endTimeMs))
                }
            }
            addIfActive(snapshot.rahuKala, VedicLocalizer.muhurtaOrPeriodName("Rāhu Kāla", lang), false)
            addIfActive(snapshot.yamaganda, VedicLocalizer.muhurtaOrPeriodName("Yamagaṇḍa", lang), false)
            addIfActive(snapshot.gulikaKala, VedicLocalizer.muhurtaOrPeriodName("Gulika Kāla", lang), false)
            snapshot.durmuhurta.forEach { addIfActive(it, VedicLocalizer.muhurtaOrPeriodName("Durmuhūrta", lang), false) }
            snapshot.varjyam.forEach { addIfActive(it, VedicLocalizer.muhurtaOrPeriodName("Varjyam", lang), false) }
            addIfActive(snapshot.abhijitMuhurta, VedicLocalizer.muhurtaOrPeriodName("Abhijit Muhūrta", lang), true)
            addIfActive(snapshot.brahmaMuhurta, VedicLocalizer.muhurtaOrPeriodName("Brahma Muhūrta", lang), true)
            snapshot.amritaKala.forEach { addIfActive(it, VedicLocalizer.muhurtaOrPeriodName("Amṛta Kāla", lang), true) }
            addIfActive(snapshot.vijayaMuhurta, if (isHi) "विजय मुहूर्त" else "Vijaya Muhūrta", true)
            addIfActive(snapshot.godhuliMuhurta, if (isHi) "गोधूलि मुहूर्त" else "Godhūli Muhūrta", true)
        }
    }

    val activeChog = remember(snapshot, nowMs) {
        (snapshot.gauriChoghadiyaDay + snapshot.gauriChoghadiyaNight).firstOrNull { inWindow(it) }
    }

    val activeTithiSwaraEvent: Pair<String, SwaraBoundaryEvent>? = remember(snapshot.tithi, nowMs, lang) {
        var found: Pair<String, SwaraBoundaryEvent>? = null
        for (seg in snapshot.tithi) {
            val info = seg.swaraInfo ?: continue
            val tName = VedicLocalizer.tithiName(seg.number, seg.name, lang)
            val sEv = info.startEvent
            if (sEv != null && nowMs in sEv.startTimeMs..sEv.endTimeMs) {
                found = tName to sEv; break
            }
            val eEv = info.endEvent
            if (eEv != null && nowMs in eEv.startTimeMs..eEv.endTimeMs) {
                found = tName to eEv; break
            }
        }
        found
    }

    val activeNakshatraSwaraEvent: Pair<String, SwaraBoundaryEvent>? = remember(snapshot.nakshatra, nowMs, lang) {
        var found: Pair<String, SwaraBoundaryEvent>? = null
        for (seg in snapshot.nakshatra) {
            val info = seg.swaraInfo ?: continue
            val nName = VedicLocalizer.nakshatraName(seg.number, seg.name, lang)
            val sEv = info.startEvent
            if (sEv != null && nowMs in sEv.startTimeMs..sEv.endTimeMs) {
                found = nName to sEv; break
            }
            val eEv = info.endEvent
            if (eEv != null && nowMs in eEv.startTimeMs..eEv.endTimeMs) {
                found = nName to eEv; break
            }
        }
        found
    }

    val activeCelestialWindowInfo = remember(liveSwara, isHi) {
        when (liveSwara.activeCelestialWindow) {
            "sunrise" -> (if (isHi) "सूर्योदय स्वर काल" else "Sunrise Swara Window") to liveSwara.sunriseWindow
            "midday" -> (if (isHi) "मध्याह्न स्वर काल" else "Midday Swara Window") to liveSwara.middayWindow
            "sunset" -> (if (isHi) "सूर्यास्त स्वर काल" else "Sunset Swara Window") to liveSwara.sunsetWindow
            "moonrise" -> liveSwara.moonriseWindow?.let { (if (isHi) "चन्द्रोदय स्वर काल" else "Moonrise Swara Window") to it }
            "moonset" -> liveSwara.moonsetWindow?.let { (if (isHi) "चन्द्रास्त स्वर काल" else "Moonset Swara Window") to it }
            else -> null
        }
    }

    val surfaceBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.20f),
            MaterialTheme.colorScheme.surface
        )
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("running_now_live_widget_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(surfaceBrush)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row: Animated Pulsing LIVE Beacon + Title + Live Clock + Widget Studio Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    PulsingLiveBeacon(color = vedic.auspicious)
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isHi) "अभी क्या चल रहा है" else "Running Right Now",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.ExtraBold
                            )
                            StatusPill(
                                label = "LIVE",
                                textColor = vedic.auspicious,
                                containerColor = vedic.auspiciousContainer
                            )
                        }
                        Text(
                            text = "📍 ${snapshot.city}  ·  $liveClockText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FilledTonalButton(
                    onClick = { showWidgetStudioSheet = true },
                    modifier = Modifier.testTag("open_home_widget_studio_button"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = if (isHi) "होम स्क्रीन विजेट जोड़ें" else "Add Home Widget",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isHi) "विजेट स्टूडियो" else "Widgets",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Derived live labels shared across banner headline & categorized views
            val tithiName = activeTithi?.let { VedicLocalizer.tithiName(it.number, it.name, lang) } ?: "—"
            val tithiStartText = activeTithi?.let { VedicLocalizer.formatAngaStart(it, snapshot.sunriseMs, tz, lang) } ?: "—"
            val tithiEndText = activeTithi?.let { VedicLocalizer.formatAngaEnd(it, snapshot.nextSunriseMs, tz, lang) } ?: strings.fullDay
            val nakName = activeNak?.let { VedicLocalizer.nakshatraName(it.number, it.name, lang) } ?: "—"
            val nakStartText = activeNak?.let { VedicLocalizer.formatAngaStart(it, snapshot.sunriseMs, tz, lang) } ?: "—"
            val nakEndText = activeNak?.let { VedicLocalizer.formatAngaEnd(it, snapshot.nextSunriseMs, tz, lang) } ?: strings.fullDay
            val yogaName = activeYoga?.let { VedicLocalizer.yogaName(it.number, it.name, lang) } ?: "—"
            val karanaName = activeKarana?.let { VedicLocalizer.karanaName(it.name, lang) } ?: "—"
            val srTithiName = sunriseTithi?.let { VedicLocalizer.tithiName(it.number, it.name, lang) } ?: tithiName

            val horaRuler = activeHora?.let { VedicLocalizer.horaRulerName(it.ruler, lang) } ?: "—"
            val horaRem = activeHora?.let { (it.endTimeMs - nowMs).coerceAtLeast(0L) } ?: 0L
            val horaRemLabel = activeHora?.let { VedicGlossaryCatalog.formatLiveCountdown(horaRem, lang) }
            val tattvaLabel = activeTattva?.let { VedicLocalizer.tattvaName(it.element, lang) } ?: "—"
            val tattvaRem = activeTattva?.let { (it.endTimeMs - nowMs).coerceAtLeast(0L) } ?: 0L
            val tattvaRemLabel = activeTattva?.let { VedicGlossaryCatalog.formatLiveCountdown(tattvaRem, lang) }

            val flowingNadi = activeHora?.nadi ?: liveSwara.currentActiveSwara
            val nadiShortLabel = when (flowingNadi) {
                SwaraNadi.IDA -> if (isHi) "इड़ा (वाम)" else "Ida (Left)"
                SwaraNadi.PINGALA -> if (isHi) "पिङ्गला (दक्षिण)" else "Pingala (Right)"
                SwaraNadi.SUSHUMNA -> if (isHi) "सुषुम्ना (मध्य)" else "Sushumna"
            }
            val nadiFullLabel = when (flowingNadi) {
                SwaraNadi.IDA -> if (isHi) "🌙 इड़ा (वाम / चन्द्र नाड़ी)" else "🌙 Ida (Left / Lunar Nadi)"
                SwaraNadi.PINGALA -> if (isHi) "☀️ पिङ्गला (दक्षिण / सूर्य नाड़ी)" else "☀️ Pingala (Right / Solar Nadi)"
                SwaraNadi.SUSHUMNA -> if (isHi) "✨ सुषुम्ना (मध्य नाड़ी)" else "✨ Sushumna (Center Nadi)"
            }
            val nadiAccent = if (flowingNadi == SwaraNadi.IDA) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
            val headlineMuhurta = activeMuhurtas.firstOrNull { !it.isAuspicious } ?: activeMuhurtas.firstOrNull()
            val hasInauspiciousMuhurta = activeMuhurtas.any { !it.isAuspicious }

            // Dynamic Categorized Modern Animated Live Now Clarity Banner
            val bannerAccent: Color
            val bannerContainer: Color
            val bannerSentence: String
            val bannerCategoryTag: String
            val bannerTrailing: String?

            when (selectedCategory) {
                LiveNowCategory.PANCHANGA -> {
                    bannerAccent = MaterialTheme.colorScheme.primary
                    bannerContainer = MaterialTheme.colorScheme.primaryContainer
                    bannerCategoryTag = if (isHi) "पञ्चाङ्ग" else "Panchanga"
                    bannerSentence = if (isHi) {
                        "तिथि: $tithiName · नक्षत्र: $nakName ($yogaName योग)"
                    } else {
                        "Tithi: $tithiName · Nakshatra: $nakName ($yogaName Yoga)"
                    }
                    bannerTrailing = null
                }
                LiveNowCategory.HORA_TATTVA -> {
                    bannerAccent = activeTattva?.let { elementAccentColor(it.element) } ?: MaterialTheme.colorScheme.primary
                    bannerContainer = MaterialTheme.colorScheme.secondaryContainer
                    bannerCategoryTag = if (isHi) "होरा · तत्त्व" else "Hora & Tattva"
                    bannerSentence = if (isHi) {
                        "$horaRuler होरा में $tattvaLabel उप-तत्त्व सक्रिय है"
                    } else {
                        "$tattvaLabel Sub-Tattva active inside $horaRuler Hora"
                    }
                    bannerTrailing = tattvaRemLabel ?: horaRemLabel
                }
                LiveNowCategory.SWARA -> {
                    bannerAccent = nadiAccent
                    bannerContainer = if (flowingNadi == SwaraNadi.IDA) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                    bannerCategoryTag = if (isHi) "स्वर योग" else "Swara Yoga"
                    bannerSentence = VedicLocalizer.simpleNowNadiSentence(flowingNadi, lang)
                    bannerTrailing = nadiShortLabel
                }
                LiveNowCategory.ALL, LiveNowCategory.MUHURTA -> {
                    if (headlineMuhurta != null) {
                        bannerAccent = if (headlineMuhurta.isAuspicious) vedic.auspicious else vedic.inauspicious
                        bannerContainer = if (headlineMuhurta.isAuspicious) vedic.auspiciousContainer else vedic.inauspiciousContainer
                        bannerCategoryTag = if (headlineMuhurta.isAuspicious) {
                            if (isHi) "शुभ मुहूर्त" else "Auspicious"
                        } else {
                            if (isHi) "सावधानी काल" else "Caution Window"
                        }
                        bannerSentence = VedicLocalizer.simpleNowIntervalSentence(
                            title = headlineMuhurta.label,
                            isCaution = !headlineMuhurta.isAuspicious,
                            endMs = headlineMuhurta.endMs,
                            nowMs = nowMs,
                            lang = lang
                        )
                        bannerTrailing = VedicGlossaryCatalog.formatLiveCountdown(headlineMuhurta.remainingMs, lang)
                    } else {
                        bannerAccent = vedic.auspicious
                        bannerContainer = vedic.auspiciousContainer
                        bannerCategoryTag = if (isHi) "शुभ समय" else "Clear Window"
                        bannerSentence = VedicLocalizer.simpleNowClearWindowSentence(lang)
                        bannerTrailing = tattvaRemLabel
                    }
                }
            }

            LiveNowClarityBanner(
                sentence = bannerSentence,
                accentColor = bannerAccent,
                containerColor = bannerContainer,
                categoryLabel = bannerCategoryTag,
                trailingText = bannerTrailing
            )

            // Modern Animated Category Filter Pill Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("live_now_category_bar"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiveNowCategory.entries.forEach { category ->
                    val isSelected = selectedCategory == category
                    val categoryCountBadge = when (category) {
                        LiveNowCategory.MUHURTA -> activeMuhurtas.size.takeIf { it > 0 }?.toString()
                        LiveNowCategory.SWARA -> {
                            val activeSwaraCount = listOfNotNull(
                                activeCelestialWindowInfo,
                                activeTithiSwaraEvent,
                                activeNakshatraSwaraEvent
                            ).size
                            activeSwaraCount.takeIf { it > 0 }?.toString()
                        }
                        else -> null
                    }
                    val showCautionDot = category == LiveNowCategory.MUHURTA && hasInauspiciousMuhurta
                    LiveNowCategoryChip(
                        category = category,
                        label = category.label(isHi),
                        selected = isSelected,
                        badgeCount = categoryCountBadge,
                        showCautionDot = showCautionDot,
                        cautionColor = vedic.inauspicious,
                        onClick = { selectedCategory = category }
                    )
                }
            }

            // Smoothly Animated Categorized Live Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
            ) {
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 8 }) togetherWith
                            (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 12 })
                    },
                    label = "live_now_category_content"
                ) { activeCat ->
                    when (activeCat) {
                        LiveNowCategory.ALL -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                // 2x2 Categorized Overview Bento Grid
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LiveCategoryOverviewTile(
                                        categoryLabel = if (isHi) "🌙 पञ्चाङ्ग" else "🌙 PANCHANGA",
                                        primaryValue = tithiName,
                                        secondaryValue = nakName,
                                        trailingBadge = null,
                                        accent = MaterialTheme.colorScheme.primary,
                                        progress = progressOf(activeTithi?.startTimeMs, activeTithi?.endTimeMs),
                                        onClick = { selectedCategory = LiveNowCategory.PANCHANGA },
                                        modifier = Modifier.weight(1f)
                                    )
                                    LiveCategoryOverviewTile(
                                        categoryLabel = if (isHi) "⏳ होरा · तत्त्व" else "⏳ HORA · TATTVA",
                                        primaryValue = horaRuler,
                                        secondaryValue = tattvaLabel,
                                        trailingBadge = tattvaRemLabel,
                                        accent = activeTattva?.let { elementAccentColor(it.element) } ?: MaterialTheme.colorScheme.secondary,
                                        progress = progressOf(activeTattva?.startTimeMs, activeTattva?.endTimeMs),
                                        onClick = { selectedCategory = LiveNowCategory.HORA_TATTVA },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LiveCategoryOverviewTile(
                                        categoryLabel = if (isHi) "🌬️ स्वर नाड़ी" else "🌬️ SWARA NADI",
                                        primaryValue = nadiShortLabel,
                                        secondaryValue = activeCelestialWindowInfo?.first
                                            ?: (if (isHi) "सक्रिय श्वास प्रवाह" else "Active Breath Flow"),
                                        trailingBadge = activeHora?.let {
                                            if (it.isDay) (if (isHi) "दिन" else "Day") else (if (isHi) "रात्रि" else "Night")
                                        },
                                        accent = nadiAccent,
                                        progress = progressOf(activeHora?.startTimeMs, activeHora?.endTimeMs),
                                        onClick = { selectedCategory = LiveNowCategory.SWARA },
                                        modifier = Modifier.weight(1f)
                                    )
                                    val muhurtaTitle = headlineMuhurta?.label
                                        ?: (if (isHi) "शुभ / मुक्त समय" else "Clear Window")
                                    val chogLabel = activeChog?.let {
                                        VedicLocalizer.muhurtaOrPeriodName(it.name ?: "", lang)
                                    } ?: (if (isHi) "कोई अशुभ काल नहीं" else "No Rahu Kala")
                                    val muhurtaAccent = when {
                                        headlineMuhurta == null -> vedic.auspicious
                                        headlineMuhurta.isAuspicious -> vedic.auspicious
                                        else -> vedic.inauspicious
                                    }
                                    val muhurtaProgress = headlineMuhurta?.progress
                                        ?: progressOf(activeChog?.startTimeMs, activeChog?.endTimeMs)
                                    val muhurtaBadge = headlineMuhurta?.let {
                                        VedicGlossaryCatalog.formatLiveCountdown(it.remainingMs, lang)
                                    } ?: activeChog?.endTimeMs?.let {
                                        VedicGlossaryCatalog.formatLiveCountdown((it - nowMs).coerceAtLeast(0L), lang)
                                    }
                                    LiveCategoryOverviewTile(
                                        categoryLabel = if (isHi) "✨ मुहूर्त · चौघड़िया" else "✨ MUHURTA",
                                        primaryValue = muhurtaTitle,
                                        secondaryValue = chogLabel,
                                        trailingBadge = muhurtaBadge,
                                        accent = muhurtaAccent,
                                        progress = muhurtaProgress,
                                        onClick = { selectedCategory = LiveNowCategory.MUHURTA },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        LiveNowCategory.PANCHANGA -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LiveBentoTile(
                                        label = if (isHi) "🌙 सक्रिय तिथि" else "🌙 ACTIVE TITHI",
                                        value = tithiName,
                                        startText = tithiStartText,
                                        endText = tithiEndText,
                                        accent = MaterialTheme.colorScheme.primary,
                                        progress = progressOf(activeTithi?.startTimeMs, activeTithi?.endTimeMs),
                                        nadiBadge = activeTithi?.swaraInfo?.startNadi,
                                        onClick = { if (policy.canAccessPage(AppPageKey.DAILY_PANCHANGA)) onOpenDailyPanchanga() },
                                        modifier = Modifier.weight(1f)
                                    )
                                    LiveBentoTile(
                                        label = if (isHi) "✦ सक्रिय नक्षत्र" else "✦ NAKSHATRA",
                                        value = nakName,
                                        startText = nakStartText,
                                        endText = nakEndText,
                                        accent = MaterialTheme.colorScheme.tertiary,
                                        progress = progressOf(activeNak?.startTimeMs, activeNak?.endTimeMs),
                                        nadiBadge = activeNak?.swaraInfo?.startNadi,
                                        onClick = { if (policy.canAccessPage(AppPageKey.DAILY_PANCHANGA)) onOpenDailyPanchanga() },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { if (policy.canAccessPage(AppPageKey.DAILY_PANCHANGA)) onOpenDailyPanchanga() },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isHi) "☀ सूर्योदय तिथि: $srTithiName" else "☀ Sunrise Tithi: $srTithiName",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "$yogaName · $karanaName",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        LiveNowCategory.HORA_TATTVA -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (activeHora != null) {
                                    val dayNight = if (activeHora.isDay) (if (isHi) "दिन" else "Day") else (if (isHi) "रात्रि" else "Night")
                                    LiveBentoTile(
                                        label = if (isHi) "⏳ होरा ($dayNight)" else "⏳ HORA ($dayNight)",
                                        value = horaRuler,
                                        startText = VedicLocalizer.formatDateTimeWithSeconds(activeHora.startTimeMs, tz, lang),
                                        endText = VedicLocalizer.formatDateTimeWithSeconds(activeHora.endTimeMs, tz, lang),
                                        badgeText = horaRemLabel,
                                        accent = MaterialTheme.colorScheme.primary,
                                        progress = progressOf(activeHora.startTimeMs, activeHora.endTimeMs),
                                        nadiBadge = activeHora.nadi,
                                        onClick = { if (policy.canAccessPage(AppPageKey.HORA)) onOpenHora() },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (activeTattva != null) {
                                    LiveBentoTile(
                                        label = if (isHi) "🌿 उप-तत्त्व" else "🌿 SUB-TATTVA",
                                        value = tattvaLabel,
                                        startText = VedicLocalizer.formatDateTimeWithSeconds(activeTattva.startTimeMs, tz, lang),
                                        endText = VedicLocalizer.formatDateTimeWithSeconds(activeTattva.endTimeMs, tz, lang),
                                        badgeText = tattvaRemLabel,
                                        accent = elementAccentColor(activeTattva.element),
                                        progress = progressOf(activeTattva.startTimeMs, activeTattva.endTimeMs),
                                        tattvaBadge = activeTattva.element,
                                        onClick = { if (policy.canAccessPage(AppPageKey.TATTVA)) onOpenTattva() },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        LiveNowCategory.SWARA -> {
                            SwaraBreathingLiveCard(
                                nadi = flowingNadi,
                                nadiFullLabel = nadiFullLabel,
                                nadiAccent = nadiAccent,
                                activeTattvaElement = activeTattva?.element,
                                activeCelestialWindowInfo = activeCelestialWindowInfo,
                                activeTithiSwaraEvent = activeTithiSwaraEvent,
                                activeNakshatraSwaraEvent = activeNakshatraSwaraEvent,
                                tz = tz,
                                lang = lang,
                                onClick = { if (policy.canAccessPage(AppPageKey.SWARA_YOGA)) onOpenSwaraYoga() }
                            )
                        }

                        LiveNowCategory.MUHURTA -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (activeMuhurtas.isEmpty()) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                        color = vedic.auspiciousContainer.copy(alpha = 0.65f),
                                        border = BorderStroke(1.dp, vedic.auspicious.copy(alpha = 0.30f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            PulsingLiveBeacon(color = vedic.auspicious)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (isHi) "राहु / अशुभ काल मुक्त समय" else "Clear Auspicious Window",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = vedic.auspicious,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = if (isHi) {
                                                        "अभी कोई राहु काल, यमगण्ड या दुर्मुहूर्त सक्रिय नहीं है।"
                                                    } else {
                                                        "No Rahu Kala, Yamaganda, or Durmuhurta is active right now."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    activeMuhurtas.forEach { m ->
                                        val mAccent = if (m.isAuspicious) vedic.auspicious else vedic.inauspicious
                                        val mContainer = if (m.isAuspicious) vedic.auspiciousContainer else vedic.inauspiciousContainer
                                        LiveWindowProgressCard(
                                            title = "${if (m.isAuspicious) "✨" else "⚠"} ${m.label}",
                                            statusLabel = if (m.isAuspicious) {
                                                if (isHi) "शुभ" else "Auspicious"
                                            } else {
                                                if (isHi) "सावधानी" else "Caution"
                                            },
                                            startText = m.startFormatted,
                                            endText = m.endFormatted,
                                            countdownText = VedicGlossaryCatalog.formatLiveCountdown(m.remainingMs, lang),
                                            progress = m.progress,
                                            accent = mAccent,
                                            container = mContainer
                                        )
                                    }
                                }

                                if (activeChog != null) {
                                    val chogName = VedicLocalizer.muhurtaOrPeriodName(activeChog.name ?: "", lang)
                                    val chogRem = ((activeChog.endTimeMs ?: nowMs) - nowMs).coerceAtLeast(0L)
                                    val chogStart = activeChog.startTimeMs?.let { VedicLocalizer.formatDateTimeWithSeconds(it, tz, lang) } ?: activeChog.start
                                    val chogEnd = activeChog.endTimeMs?.let { VedicLocalizer.formatDateTimeWithSeconds(it, tz, lang) } ?: activeChog.end
                                    LiveWindowProgressCard(
                                        title = "${if (isHi) "चौघड़िया" else "Choghadiya"}: $chogName",
                                        statusLabel = if (activeChog.isAuspicious) {
                                            if (isHi) "शुभ" else "Auspicious"
                                        } else {
                                            if (isHi) "मध्यम/अशुभ" else "Caution"
                                        },
                                        startText = chogStart,
                                        endText = chogEnd,
                                        countdownText = VedicGlossaryCatalog.formatLiveCountdown(chogRem, lang),
                                        progress = progressOf(activeChog.startTimeMs, activeChog.endTimeMs),
                                        accent = if (activeChog.isAuspicious) vedic.auspicious else vedic.caution,
                                        container = if (activeChog.isAuspicious) vedic.auspiciousContainer else vedic.cautionContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (policy.canAccessPage(AppPageKey.TODAY_SCHEDULE)) {
                    OutlinedButton(
                        onClick = onOpenTodaySchedule,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isHi) "आज की समय-सारणी" else "Day Timeline",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (policy.canAccessPage(AppPageKey.TATTVA)) {
                    OutlinedButton(
                        onClick = onOpenTattva,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Spa, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isHi) "तत्त्व समय खोज" else "Tattva Search",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showWidgetStudioSheet) {
        HomeScreenWidgetsStudioModal(
            snapshot = snapshot,
            dailyHoras = dailyHoras,
            liveSwara = liveSwara,
            nowMs = nowMs,
            liveClockText = liveClockText,
            onDismiss = { showWidgetStudioSheet = false }
        )
    }
}

@Composable
private fun LiveNowCategoryChip(
    category: LiveNowCategory,
    label: String,
    selected: Boolean,
    badgeCount: String?,
    showCautionDot: Boolean,
    cautionColor: Color,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(durationMillis = 200),
        label = "live_cat_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 200),
        label = "live_cat_fg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        },
        animationSpec = tween(durationMillis = 200),
        label = "live_cat_border"
    )

    Surface(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(category.testTag),
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = category.emoji,
                style = MaterialTheme.typography.labelMedium
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1
            )
            if (!badgeCount.isNullOrBlank()) {
                val badgeBg = if (showCautionDot && !selected) {
                    cautionColor
                } else if (selected) {
                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                } else {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                }
                val badgeFg = if (showCautionDot && !selected) {
                    Color.White
                } else if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.primary
                }
                Surface(
                    shape = CircleShape,
                    color = badgeBg
                ) {
                    Text(
                        text = badgeCount,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveCategoryOverviewTile(
    categoryLabel: String,
    primaryValue: String,
    secondaryValue: String,
    trailingBadge: String?,
    accent: Color,
    progress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.04f, 1f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "overview_tile_progress"
    )
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(15.dp),
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = categoryLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!trailingBadge.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = trailingBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = secondaryValue,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = accent,
                trackColor = accent.copy(alpha = 0.16f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwaraBreathingLiveCard(
    nadi: SwaraNadi,
    nadiFullLabel: String,
    nadiAccent: Color,
    activeTattvaElement: TattvaElement?,
    activeCelestialWindowInfo: Pair<String, com.mahavtaar.panchanga.domain.model.SwaraWindow>?,
    activeTithiSwaraEvent: Pair<String, SwaraBoundaryEvent>?,
    activeNakshatraSwaraEvent: Pair<String, SwaraBoundaryEvent>?,
    tz: String,
    lang: AppLanguage,
    onClick: () -> Unit
) {
    val isHi = lang == AppLanguage.HINDI
    val breathTransition = rememberInfiniteTransition(label = "swara_breath_wave")
    val breathScale by breathTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "swara_breath_scale"
    )
    val breathAlpha by breathTransition.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "swara_breath_alpha"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = nadiAccent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, nadiAccent.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .scale(breathScale)
                            .clip(CircleShape)
                            .background(nadiAccent.copy(alpha = breathAlpha))
                    )
                    Surface(
                        shape = CircleShape,
                        color = nadiAccent.copy(alpha = 0.22f),
                        border = BorderStroke(1.2.dp, nadiAccent),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = when (nadi) {
                                    SwaraNadi.IDA -> "🌙"
                                    SwaraNadi.PINGALA -> "☀"
                                    SwaraNadi.SUSHUMNA -> "✦"
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isHi) "प्रवहमान स्वर नाड़ी" else "FLOWING SWARA NADI",
                        style = MaterialTheme.typography.labelSmall,
                        color = nadiAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = nadiFullLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = VedicLocalizer.simpleNowNadiSentence(nadi, lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SwaraNadiBadge(nadi = nadi)
                        activeTattvaElement?.let { TattvaBadge(element = it) }
                    }
                }

                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = if (isHi) "स्वर योग खोलें" else "Open Swara Yoga",
                    tint = nadiAccent,
                    modifier = Modifier.size(18.dp)
                )
            }

            activeCelestialWindowInfo?.let { (winTitle, win) ->
                val sText = win.startTimeMs?.let { VedicLocalizer.formatDateTimeWithSeconds(it, tz, lang) } ?: win.windowFormatted
                val eText = win.endTimeMs?.let { VedicLocalizer.formatDateTimeWithSeconds(it, tz, lang) } ?: ""
                SwaraBoundaryActiveBanner(winTitle, win.nadi, sText, eText, lang)
            }
            activeTithiSwaraEvent?.let { (tName, ev) ->
                val typeLabel = if (ev.type == "start") {
                    if (isHi) "तिथि आरंभ स्वर काल ($tName)" else "Tithi Start Swara ($tName)"
                } else {
                    if (isHi) "तिथि समापन स्वर काल ($tName)" else "Tithi End Swara ($tName)"
                }
                SwaraBoundaryActiveBanner(
                    title = typeLabel,
                    nadi = ev.nadi,
                    startText = VedicLocalizer.formatDateTimeWithSeconds(ev.startTimeMs, tz, lang),
                    endText = VedicLocalizer.formatDateTimeWithSeconds(ev.endTimeMs, tz, lang),
                    lang = lang
                )
            }
            activeNakshatraSwaraEvent?.let { (nName, ev) ->
                val typeLabel = if (ev.type == "start") {
                    if (isHi) "नक्षत्र आरंभ स्वर काल ($nName)" else "Nakshatra Start Swara ($nName)"
                } else {
                    if (isHi) "नक्षत्र समापन स्वर काल ($nName)" else "Nakshatra End Swara ($nName)"
                }
                SwaraBoundaryActiveBanner(
                    title = typeLabel,
                    nadi = ev.nadi,
                    startText = VedicLocalizer.formatDateTimeWithSeconds(ev.startTimeMs, tz, lang),
                    endText = VedicLocalizer.formatDateTimeWithSeconds(ev.endTimeMs, tz, lang),
                    lang = lang
                )
            }
        }
    }
}

@Composable
private fun LiveWindowProgressCard(
    title: String,
    statusLabel: String,
    startText: String,
    endText: String,
    countdownText: String,
    progress: Float,
    accent: Color,
    container: Color
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.03f, 1f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "window_progress"
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = container.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                StatusPill(
                    label = "$statusLabel · $countdownText",
                    textColor = accent,
                    containerColor = accent.copy(alpha = 0.14f)
                )
            }
            EventStartEndDateTimeView(
                startText = startText,
                endText = endText,
                accentColor = accent,
                compact = true
            )
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = accent,
                trackColor = accent.copy(alpha = 0.18f)
            )
        }
    }
}

@Composable
internal fun PulsingLiveBeacon(color: Color, modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "live_beacon")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beacon_scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beacon_alpha"
    )

    Box(
        modifier = modifier.size(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(color.copy(alpha = pulseAlpha))
        )
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
private fun LiveBentoTile(
    label: String,
    value: String,
    startText: String,
    endText: String,
    accent: Color,
    progress: Float,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    nadiBadge: SwaraNadi? = null,
    tattvaBadge: TattvaElement? = null,
    onClick: (() -> Unit)? = null
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.03f, 1f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "bento_progress"
    )

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(15.dp),
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!badgeText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (nadiBadge != null) {
                SwaraNadiBadge(nadi = nadiBadge)
            }
            if (tattvaBadge != null) {
                TattvaBadge(element = tattvaBadge, showElementWord = false)
            }
            EventStartEndDateTimeView(
                startText = startText,
                endText = endText,
                accentColor = accent,
                compact = true
            )
            Spacer(modifier = Modifier.height(2.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = accent,
                trackColor = accent.copy(alpha = 0.18f)
            )
        }
    }
}

@Composable
private fun SwaraBoundaryActiveBanner(
    title: String,
    nadi: SwaraNadi,
    startText: String,
    endText: String,
    lang: AppLanguage
) {
    val isIda = nadi == SwaraNadi.IDA
    val accent = if (isIda) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val container = if (isIda) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                if (endText.isNotBlank()) {
                    EventStartEndDateTimeView(startText = startText, endText = endText, accentColor = accent, compact = true)
                } else {
                    Text(
                        text = startText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            SwaraNadiBadge(nadi = nadi)
        }
    }
}

@Composable
private fun elementAccentColor(element: TattvaElement): Color {
    val vedic = LocalVedicColors.current
    return when (element) {
        TattvaElement.PRITHVI -> MaterialTheme.colorScheme.primary
        TattvaElement.JALA -> MaterialTheme.colorScheme.tertiary
        TattvaElement.TEJAS -> vedic.inauspicious
        TattvaElement.VAYU -> vedic.auspicious
        TattvaElement.AKASH -> MaterialTheme.colorScheme.secondary
    }
}

internal fun resolveRunningAnga(segments: List<AngaSegment>, nowMs: Long): AngaSegment? {
    if (segments.isEmpty()) return null
    return segments.firstOrNull { seg ->
        val s = seg.startTimeMs ?: Long.MIN_VALUE
        val e = seg.endTimeMs ?: Long.MAX_VALUE
        nowMs in s..e
    } ?: segments.first()
}
