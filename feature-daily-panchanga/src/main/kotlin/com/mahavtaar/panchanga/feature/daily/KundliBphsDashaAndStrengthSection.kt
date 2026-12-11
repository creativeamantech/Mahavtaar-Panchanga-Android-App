package com.mahavtaar.panchanga.feature.daily

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.ClassicalDashaPeriod
import com.mahavtaar.panchanga.domain.model.KundliReport
import com.mahavtaar.panchanga.ui.components.AtmosphericHeroCard
import com.mahavtaar.panchanga.ui.components.ExpandableInfoCard
import com.mahavtaar.panchanga.ui.components.PanchangaCard
import com.mahavtaar.panchanga.ui.components.SectionHeader
import com.mahavtaar.panchanga.ui.components.StatusPill
import com.mahavtaar.panchanga.ui.components.TelemetryStatTile
import com.mahavtaar.panchanga.ui.localization.LocalAppLanguage
import com.mahavtaar.panchanga.ui.localization.VedicLocalizer
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors

/**
 * BPHS Phase 2 Multi-Dasha Switcher:
 * 5-Level Vimshottari (with Sookshma/Prana + Active BPHS Dasha Phala), Yogini (36y),
 * Ashtottari (108y + eligibility badge), Kalachakra (Savya/Apasavya + Deha/Jeeva), Sthira & Shoola.
 */
@Composable
internal fun BphsMultiDashaPanel(
    report: KundliReport,
    vimshottariContent: @Composable () -> Unit
) {
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    val bphs = report.bphs
    var selectedSystem by remember { mutableIntStateOf(0) }
    val systems = if (isHi) {
        listOf("विंशोत्तरी (5-स्तर)", "योगिनी (36व.)", "अष्टोत्तरी (108व.)", "कालचक्र", "स्थिर / शूल")
    } else {
        listOf("Vimshottari (5-Lvl)", "Yogini (36y)", "Ashtottari (108y)", "Kalachakra", "Sthira / Shoola")
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("dasha_system_switcher")) {
            items(systems.indices.toList(), key = { it }) { idx ->
                FilterChip(
                    selected = selectedSystem == idx,
                    onClick = { selectedSystem = idx },
                    label = { Text(systems[idx]) },
                    modifier = Modifier.testTag("dasha_system_chip_$idx")
                )
            }
        }

        // Active BPHS Dasha Phala & Remedy Card (Ch. 47–63)
        bphs?.activeDashaPhala?.let { phala ->
            val accent = if (phala.isFavorable) vedic.auspicious else vedic.caution
            AtmosphericHeroCard(accentBorder = accent.copy(alpha = 0.55f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isHi) "दशा फल एवं उपाय (${phala.chapterCitation})" else "Active Dasha Phala (${phala.chapterCitation})",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(if (isHi) phala.overallToneHi else phala.overallToneEn, accent, accent.copy(alpha = 0.14f))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(if (isHi) phala.mahaEffectHi else phala.mahaEffectEn, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(4.dp))
                Text(if (isHi) phala.antarEffectHi else phala.antarEffectEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = (if (isHi) "उपाय: " else "Remedy: ") + (if (isHi) phala.remedyHi else phala.remedyEn),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        when (selectedSystem) {
            0 -> {
                // 5-Level Active Vimshottari Chain (Maha -> Antar -> Pratyantar -> Sookshma -> Prana)
                bphs?.activeFiveLevelDasha?.let { chain ->
                    var showSubNodes by remember { mutableStateOf(false) }
                    ExpandableInfoCard(
                        title = if (isHi) "पंच-स्तरीय विंशोत्तरी दशा (${chain.targetDateIso})" else "5-Level Vimshottari Chain (${chain.targetDateIso})",
                        subtitle = if (isHi) {
                            "${chain.mahadashaHi} → ${chain.antardashaHi} → ${chain.pratyantardashaHi} → ${chain.sookshmaHi} → ${chain.pranaHi}"
                        } else {
                            "${chain.mahadashaEn} → ${chain.antardashaEn} → ${chain.pratyantardashaEn} → ${chain.sookshmaEn} → ${chain.pranaEn}"
                        },
                        expanded = showSubNodes,
                        onToggleExpand = { showSubNodes = !showSubNodes },
                        accentColor = MaterialTheme.colorScheme.primary
                    ) {
                        DashaLevelRow(if (isHi) "1. महादशा" else "1. Mahadasha", if (isHi) chain.mahadashaHi else chain.mahadashaEn, chain.mahadashaRange)
                        DashaLevelRow(if (isHi) "2. अन्तर्दशा" else "2. Antardasha", if (isHi) chain.antardashaHi else chain.antardashaEn, chain.antardashaRange)
                        DashaLevelRow(if (isHi) "3. प्रत्यन्तर" else "3. Pratyantardasha", if (isHi) chain.pratyantardashaHi else chain.pratyantardashaEn, chain.pratyantardashaRange)
                        DashaLevelRow(if (isHi) "4. सूक्ष्मदशा" else "4. Sookshmadasha", if (isHi) chain.sookshmaHi else chain.sookshmaEn, chain.sookshmaRange)
                        DashaLevelRow(if (isHi) "5. प्राणदशा" else "5. Pranadasha", if (isHi) chain.pranaHi else chain.pranaEn, chain.pranaRange)

                        if (chain.sookshmaSiblings.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
                            Text(if (isHi) "सूक्ष्मदशा क्रम" else "Sookshma Timeline", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            chain.sookshmaSiblings.forEach { n ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "${if (n.isCurrent) "● " else ""}${if (isHi) n.planetNameHi else n.planetNameEn} (${n.durationLabel})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (n.isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        color = if (n.isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text("${n.startLabel} – ${n.endLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (chain.pranaSiblings.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
                            Text(if (isHi) "प्राणदशा क्रम" else "Prana Timeline", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            chain.pranaSiblings.forEach { n ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "${if (n.isCurrent) "● " else ""}${if (isHi) n.planetNameHi else n.planetNameEn} (${n.durationLabel})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (n.isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        color = if (n.isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text("${n.startLabel} – ${n.endLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                vimshottariContent()
            }
            1 -> {
                ClassicalDashaTimelineList(
                    title = if (isHi) "योगिनी दशा (36 वर्ष चक्र · BPHS अ. 46)" else "Yogini Dasha (36-Year Cycle · BPHS Ch. 46)",
                    periods = bphs?.yoginiDashas.orEmpty()
                )
            }
            2 -> {
                if (bphs != null) {
                    val accent = if (bphs.ashtottariEligible) vedic.auspicious else MaterialTheme.colorScheme.onSurfaceVariant
                    PanchangaCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (isHi) "अष्टोत्तरी पात्रता" else "Ashtottari Applicability", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            StatusPill(
                                if (bphs.ashtottariEligible) (if (isHi) "प्रभावी" else "Applicable") else (if (isHi) "संदर्भ" else "Reference"),
                                accent,
                                accent.copy(alpha = 0.14f)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(if (isHi) bphs.ashtottariReasonHi else bphs.ashtottariReasonEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    ClassicalDashaTimelineList(
                        title = if (isHi) "अष्टोत्तरी दशा (108 वर्ष)" else "Ashtottari Dasha (108 Years)",
                        periods = bphs.ashtottariDashas
                    )
                }
            }
            3 -> {
                bphs?.kalachakraDasha?.let { kc ->
                    PanchangaCard {
                        SectionHeader(
                            title = if (isHi) "कालचक्र दशा (BPHS अ. 46 व 49)" else "Kalachakra Dasha (BPHS Ch. 46 & 49)",
                            subtitle = if (isHi) kc.groupNameHi else kc.groupNameEn
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TelemetryStatTile(if (isHi) "देह राशि" else "Deha Sign", VedicLocalizer.rasiShortByZeroIndex(kc.dehaSignIndex, lang), Modifier.weight(1f))
                            TelemetryStatTile(if (isHi) "जीव राशि" else "Jeeva Sign", VedicLocalizer.rasiShortByZeroIndex(kc.jeevaSignIndex, lang), Modifier.weight(1f))
                            TelemetryStatTile(if (isHi) "परमायु" else "Paramayush", "${kc.paramayushYears}y", Modifier.weight(1f))
                        }
                    }
                    ClassicalDashaTimelineList(
                        title = if (isHi) "कालचक्र राशि क्रम" else "Kalachakra Sign Sequence",
                        periods = kc.periods
                    )
                }
            }
            4 -> {
                if (bphs != null) {
                    ClassicalDashaTimelineList(
                        title = if (isHi) "स्थिर दशा (चर 7 · स्थिर 8 · द्विस्वभाव 9)" else "Sthira Dasha (Mov 7y · Fix 8y · Dual 9y)",
                        periods = bphs.sthiraDashas
                    )
                    ClassicalDashaTimelineList(
                        title = if (isHi) "शूल दशा (प्रत्येक 9 वर्ष)" else "Shoola Dasha (9 Years per Sign)",
                        periods = bphs.shoolaDashas
                    )
                }
            }
        }
    }
}

@Composable
private fun DashaLevelRow(level: String, planet: String, range: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("$level: $planet", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        Text(range, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ClassicalDashaTimelineList(title: String, periods: List<ClassicalDashaPeriod>) {
    val isHi = LocalAppLanguage.current == AppLanguage.HINDI
    var expandedId by remember(title) { mutableStateOf(periods.firstOrNull { it.isCurrent }?.id) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        periods.forEach { p ->
            val isOpen = expandedId == p.id
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (p.isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(if (p.isCurrent) 1.5.dp else 1.dp, if (p.isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { if (p.subPeriods.isNotEmpty()) expandedId = if (isOpen) null else p.id }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${if (isHi) p.labelHi else p.labelEn} (${p.durationYears}y)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${p.startDate} – ${p.endDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val note = if (isHi) p.noteHi else p.noteEn
                            if (note.isNotBlank()) {
                                Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                        if (p.isCurrent) {
                            StatusPill(if (isHi) "सक्रिय" else "Active", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                        }
                    }
                    if (isOpen && p.subPeriods.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        p.subPeriods.forEach { sub ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "↳ ${if (isHi) sub.labelHi else sub.labelEn} (${sub.durationLabel})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (sub.isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (sub.isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text("${sub.startDate} – ${sub.endDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 4-Scheme Vimshopaka Bala + Varga Visheshamsa + D60 Shashtyamsha Deity card (used in Vargas & Shadbala tabs).
 */
@Composable
internal fun VimshopakaAndD60DeityCard(report: KundliReport) {
    val bphs = report.bphs ?: return
    val isHi = LocalAppLanguage.current == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    var expanded by remember { mutableStateOf(false) }

    ExpandableInfoCard(
        title = if (isHi) "चतुर्विध विंशोपक बल एवं D60 षष्ट्यांश देवता" else "4-Scheme Vimshopaka Bala & D60 Deities",
        subtitle = if (isHi) "षड्वर्ग, सप्तवर्ग, दशवर्ग, षोडशवर्ग एवं वैशेषिकांश (BPHS अ. 6–7)" else "Shad/Sapta/Dasha/Shodasha Varga + D60 Karma Deities",
        expanded = expanded,
        onToggleExpand = { expanded = !expanded }
    ) {
        bphs.vimshopakaBala.forEachIndexed { idx, v ->
            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${if (isHi) v.nameHi else v.nameEn} · ${if (isHi) v.vargaDignityTitleHi else v.vargaDignityTitleEn}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "D6: ${v.shadvarga} · D7: ${v.saptavarga} · D10: ${v.dashavarga} · D16: ${v.shodashavarga} / 20",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val d60Accent = if (v.shashtyamshaIsBenefic) vedic.auspicious else vedic.caution
                StatusPill("D60 #${v.shashtyamshaNumber} ${v.shashtyamshaDeityEn}", d60Accent, d60Accent.copy(alpha = 0.14f))
            }
        }
    }
}

/**
 * Detailed 6-part Shadbala sub-components + Graha Rashmi + Argala & Sphuta Drishti cards.
 */
@Composable
internal fun BphsStrengthExtrasCards(report: KundliReport) {
    val bphs = report.bphs ?: return
    val isHi = LocalAppLanguage.current == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    var showDetailSb by remember { mutableStateOf(false) }
    var showRashmi by remember { mutableStateOf(false) }
    var showArgala by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        VimshopakaAndD60DeityCard(report)

        ExpandableInfoCard(
            title = if (isHi) "षड्बल सूक्ष्म उप-अंग विवरण (BPHS अ. 27)" else "Exact Shadbala Sub-Components (BPHS Ch. 27)",
            subtitle = if (isHi) "उच्च, सप्तवर्गज, ओजयुग्म, केन्द्रादि, द्रेष्काण, नतोन्नत, पक्ष, अयन व युद्ध बल" else "5-part Sthana + 6-part Kala (incl. Ayana & Graha Yuddha)",
            expanded = showDetailSb,
            onToggleExpand = { showDetailSb = !showDetailSb }
        ) {
            bphs.detailedShadbala.forEachIndexed { idx, d ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
                val name = report.planets.firstOrNull { it.id == d.planetId }?.let { if (isHi) it.nameHi else it.nameEn } ?: d.planetId
                Text("$name — ${d.totalRupas}/${d.requiredRupas} Rupas (${"%.0f".format(d.ratioToRequired * 100)}%)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    "Sthana ${d.sthanaTotal} (Uch ${d.uchchaBala}, Sapta ${d.saptavargajaBala}, Oj ${d.ojayugmaBala}, Ken ${d.kendradiBala}, Drk ${d.drekkanaBala})",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Kala ${d.kalaTotal} (Nat ${d.natonnataBala}, Pak ${d.pakshaBala}, Tri ${d.tribhagaBala}, VMDH ${d.varshaMasaDinaHoraBala}, Ayana ${d.ayanaBala}, Yud ${d.yuddhaBala})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        ExpandableInfoCard(
            title = if (isHi) "ग्रह रश्मि (BPHS अ. 73) · कुल ${"%.1f".format(bphs.totalGrahaRashmi)}" else "Graha Rashmi (BPHS Ch. 73) · Total ${"%.1f".format(bphs.totalGrahaRashmi)}",
            subtitle = if (isHi) "ग्रहों की शुभ किरणों का योग (समृद्धि एवं यश सूचक)" else "Planetary luminous rays indicating prosperity & stature",
            expanded = showRashmi,
            onToggleExpand = { showRashmi = !showRashmi }
        ) {
            bphs.grahaRashmi.forEach { r ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (isHi) r.nameHi else r.nameEn, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text("${r.earnedRays} / ${r.maxRays}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        ExpandableInfoCard(
            title = if (isHi) "अर्गला एवं विरोधार्गला चक्र (BPHS अ. 31)" else "Argala & Virodhargala Matrix (BPHS Ch. 31)",
            subtitle = if (isHi) "2, 4, 11 भावों से हस्तक्षेप एवं 12, 10, 3 से अवरोध" else "Decisive planetary intervention & obstruction across 12 houses",
            expanded = showArgala,
            onToggleExpand = { showArgala = !showArgala }
        ) {
            bphs.argalas.forEachIndexed { idx, a ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
                val accent = if (a.isUnobstructedBenefic) vedic.auspicious else MaterialTheme.colorScheme.onSurfaceVariant
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("H${a.houseNumber}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(
                        if (isHi) a.netStatusHi else a.netStatusEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = accent,
                        modifier = Modifier.weight(1f).padding(start = 10.dp)
                    )
                }
            }
        }
    }
}

/**
 * Ashtakavarga Extended Card: Lagna BAV, Per-Planet Pinda Sadhana (Rashi/Graha/Shodhya Pinda),
 * and Ch. 72 Life-Phase SAV verdict.
 */
@Composable
internal fun AshtakavargaExtendedPindaCard(report: KundliReport) {
    val extAv = report.bphs?.ashtakavargaExtended ?: return
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    var showPinda by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PanchangaCard {
            SectionHeader(
                title = if (isHi) "जीवन-काल अष्टकवर्ग (BPHS अ. 72)" else "Life-Phase SAV Analysis (BPHS Ch. 72)",
                subtitle = if (isHi) extAv.strongestLifePhaseHi else extAv.strongestLifePhaseEn
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TelemetryStatTile(if (isHi) "प्रथम भाग" else "1st Phase", "${extAv.firstLifePartSav}", Modifier.weight(1f))
                TelemetryStatTile(if (isHi) "मध्य भाग" else "2nd Phase", "${extAv.secondLifePartSav}", Modifier.weight(1f))
                TelemetryStatTile(if (isHi) "उत्तरार्ध" else "3rd Phase", "${extAv.thirdLifePartSav}", Modifier.weight(1f))
            }
        }

        ExpandableInfoCard(
            title = if (isHi) "पिण्ड साधन (राशि, ग्रह व शोध्य पिण्ड · BPHS अ. 69)" else "Pinda Sadhana (Rashi, Graha & Shodhya Pinda)",
            subtitle = if (isHi) "लग्न भिन्नाष्टकवर्ग (${extAv.lagnaBhinnashtakavarga.sum()} बिन्दु) सहित" else "Includes Lagna BAV (${extAv.lagnaBhinnashtakavarga.sum()} bindus)",
            expanded = showPinda,
            onToggleExpand = { showPinda = !showPinda }
        ) {
            extAv.planetPindas.forEachIndexed { idx, p ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 5.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${if (isHi) p.nameHi else p.nameEn} (${p.totalBindus} bindus)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            if (isHi) "राशि पिण्ड: ${p.rashiPinda} · ग्रह पिण्ड: ${p.grahaPinda}"
                            else "Rashi Pinda: ${p.rashiPinda} · Graha Pinda: ${p.grahaPinda}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill("Shodhya: ${p.shodhyaPinda}", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                }
            }
        }
    }
}

/**
 * Kakshya-Enhanced Gochar Card (BPHS Ch. 66–70) synced to selected transit date.
 */
@Composable
internal fun BphsKakshyaGocharCard(report: KundliReport) {
    val entries = report.bphs?.kakshyaGochar.orEmpty()
    if (entries.isEmpty()) return
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    var expanded by remember { mutableStateOf(true) }

    ExpandableInfoCard(
        title = if (isHi) "कक्ष्या-आधारित अष्टकवर्ग गोचर (BPHS अ. 66–70)" else "Kakshya-Enhanced Ashtakavarga Gochar",
        subtitle = if (isHi) "प्रत्येक 3°45' कक्ष्या स्वामी व बिन्दु-पुष्टि सहित सटीक गोचर" else "3°45' Kakshya lord & Bindu verification per transiting planet",
        expanded = expanded,
        onToggleExpand = { expanded = !expanded }
    ) {
        entries.forEachIndexed { idx, k ->
            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
            val accent = if (k.kakshyaHasBindu && k.bavBindusInSign >= 4) vedic.auspicious else if (k.kakshyaHasBindu) MaterialTheme.colorScheme.primary else vedic.caution
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${if (isHi) k.nameHi else k.nameEn} → ${VedicLocalizer.rasiShortByZeroIndex(k.transitSignIndex, lang)} (${"%.1f".format(k.degreeInSign)}°)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isHi) "कक्ष्या #${k.kakshyaIndex} (${k.kakshyaLordHi}) · BAV ${k.bavBindusInSign}/8 · SAV ${k.savBindusInSign}"
                        else "Kakshya #${k.kakshyaIndex} (${k.kakshyaLordEn}) · BAV ${k.bavBindusInSign}/8 · SAV ${k.savBindusInSign}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    Text(if (isHi) k.verdictHi else k.verdictEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill(
                    if (k.kakshyaHasBindu) (if (isHi) "बिन्दु ✓" else "Bindu ✓") else (if (isHi) "रिक्त" else "0 Bindu"),
                    accent,
                    accent.copy(alpha = 0.14f)
                )
            }
        }
    }
}
