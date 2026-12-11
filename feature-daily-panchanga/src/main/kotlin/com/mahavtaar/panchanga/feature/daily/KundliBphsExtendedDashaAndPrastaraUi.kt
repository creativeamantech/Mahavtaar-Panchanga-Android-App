package com.mahavtaar.panchanga.feature.daily

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.DashaSubLevelNode
import com.mahavtaar.panchanga.domain.model.DetailedAntardashaPhala
import com.mahavtaar.panchanga.domain.model.KundliReport
import com.mahavtaar.panchanga.domain.model.SudarshanaChakraState
import com.mahavtaar.panchanga.domain.model.SudarshanaHouseTripleVerdict
import com.mahavtaar.panchanga.ui.components.ExpandableInfoCard
import com.mahavtaar.panchanga.ui.components.PanchangaCard
import com.mahavtaar.panchanga.ui.components.SectionHeader
import com.mahavtaar.panchanga.ui.components.StatusPill
import com.mahavtaar.panchanga.ui.components.TelemetryStatTile
import com.mahavtaar.panchanga.ui.localization.LocalAppLanguage
import com.mahavtaar.panchanga.ui.localization.VedicLocalizer
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors
import java.util.Locale

/**
 * Phase 5: Extended BPHS Dasha Explorer (5-Level Lazy Drill-Down + 81-Pair Ch. 52–60 Phala +
 * Ch. 48 House-Lord Phala + All 8 Conditional Dashas + All 11 Rashi/Special Dashas + Kalachakra 12-Amsa).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BphsExtendedDashaExplorerCard(
    report: KundliReport,
    expandedSubLevels: Map<String, List<DashaSubLevelNode>>,
    selectedDetailedPair: DetailedAntardashaPhala?,
    onToggleSubLevel: (DashaSubLevelNode) -> Unit,
    onInspectPair: (String, String) -> Unit
) {
    val ext = report.bphs?.extended ?: return
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    var category by remember { mutableIntStateOf(0) }
    var selectedCondId by remember(ext.conditionalDashas) {
        mutableStateOf(ext.conditionalDashas.firstOrNull { it.isEligible }?.id ?: ext.conditionalDashas.firstOrNull()?.id.orEmpty())
    }
    var selectedRashiId by remember(ext.rashiSpecialDashas) {
        mutableStateOf(ext.rashiSpecialDashas.firstOrNull()?.id.orEmpty())
    }
    var selectedKcAmsaIdx by remember(ext.kalachakraAmsaPhalas) {
        mutableIntStateOf(0)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("bphs_extended_dasha_explorer")) {
        PanchangaCard {
            SectionHeader(
                title = if (isHi) "बृहत् पाराशर पूर्ण दशा चक्र (अ. 46–65)" else "Complete BPHS Dasha Suite (Ch. 46–65)",
                subtitle = if (isHi) "5-स्तरीय सूक्ष्म/प्राण दशा · 8 सशर्त · 11 राशि/आयु · कालचक्र"
                else "5-Level Drill-Down · 8 Conditional · 11 Rashi/Ayur · Kalachakra"
            )
            Spacer(modifier = Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = category == 0,
                    onClick = { category = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 4),
                    modifier = Modifier.testTag("dasha_ext_tab_5level")
                ) { Text(if (isHi) "5-स्तर" else "5-Lvl", maxLines = 1) }
                SegmentedButton(
                    selected = category == 1,
                    onClick = { category = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 4),
                    modifier = Modifier.testTag("dasha_ext_tab_cond")
                ) { Text(if (isHi) "सशर्त (8)" else "Cond (8)", maxLines = 1) }
                SegmentedButton(
                    selected = category == 2,
                    onClick = { category = 2 },
                    shape = SegmentedButtonDefaults.itemShape(2, 4),
                    modifier = Modifier.testTag("dasha_ext_tab_rashi")
                ) { Text(if (isHi) "राशि (11)" else "Rashi (11)", maxLines = 1) }
                SegmentedButton(
                    selected = category == 3,
                    onClick = { category = 3 },
                    shape = SegmentedButtonDefaults.itemShape(3, 4),
                    modifier = Modifier.testTag("dasha_ext_tab_kc")
                ) { Text(if (isHi) "कालचक्र" else "Kalachakra", maxLines = 1) }
            }
        }

        when (category) {
            0 -> {
                // Active / Selected 81-Pair Detailed Phala (Ch. 52-60)
                val pair = selectedDetailedPair ?: ext.activeDetailedAntardashaPhala
                if (pair != null) {
                    PanchangaCard(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)) {
                        SectionHeader(
                            title = if (isHi) "अन्तर्दशा फल (${pair.mahaHi} / ${pair.antarHi})"
                            else "Antardasha Phala (${pair.mahaEn} / ${pair.antarEn})",
                            subtitle = pair.chapterCitation
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isHi) pair.contextualVerdictHi else pair.contextualVerdictEn,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = (if (isHi) "शुभ फल: " else "Benefic: ") + (if (isHi) pair.beneficEffectHi else pair.beneficEffectEn),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = (if (isHi) "चुनौती: " else "Caution: ") + (if (isHi) pair.adverseEffectHi else pair.adverseEffectEn),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = (if (isHi) "शांति उपाय: " else "Remedy: ") + (if (isHi) pair.remedyHi else pair.remedyEn),
                            style = MaterialTheme.typography.labelSmall,
                            color = vedic.auspicious
                        )
                    }
                }

                // 5-Level Lazy Drill-Down Tree (MD -> AD -> PD -> SD -> Prana)
                PanchangaCard {
                    SectionHeader(
                        title = if (isHi) "विंशोत्तरी 5-स्तरीय दशा (महा → प्राण)" else "Vimshottari 5-Level Drill-Down (MD → Prana)",
                        subtitle = if (isHi) "किसी भी दशा पर टैप कर अगले स्तर की गणना खोलें" else "Tap any period to lazily expand AD → PD → Sookshma → Prana"
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ext.rootMahadashaNodes.forEach { md ->
                        DashaTreeNodeRow(
                            node = md,
                            parentMahaId = md.planetId,
                            expandedSubLevels = expandedSubLevels,
                            onToggleSubLevel = onToggleSubLevel,
                            onInspectPair = onInspectPair,
                            isHi = isHi
                        )
                    }
                }

                // Ch. 48 House-Lord Dasha Phala
                if (ext.houseLordDashaPhalas.isNotEmpty()) {
                    var showHouseLord by remember { mutableStateOf(false) }
                    ExpandableInfoCard(
                        title = if (isHi) "भावेश दशा फल (BPHS अ. 48)" else "House-Lord Dasha Effects (BPHS Ch. 48)",
                        subtitle = if (isHi) "लग्न अनुसार प्रत्येक ग्रह स्वामी की दशा का फल" else "Lagna-specific dasha verdict for each planet's lordships",
                        expanded = showHouseLord,
                        onToggleExpand = { showHouseLord = !showHouseLord }
                    ) {
                        ext.houseLordDashaPhalas.forEachIndexed { idx, hl ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 5.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(if (isHi) hl.nameHi else hl.nameEn, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                StatusPill(
                                    hl.ownedHouses.joinToString(", ") { "H$it" },
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primaryContainer
                                )
                            }
                            Text(if (isHi) hl.effectHi else hl.effectEn, style = MaterialTheme.typography.bodySmall)
                            val note = if (isHi) hl.specialRuleNoteHi else hl.specialRuleNoteEn
                            if (note.isNotBlank()) {
                                Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }

            1 -> {
                // 8 Conditional Nakshatra Dashas with Auto-Eligibility Badges
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("conditional_dasha_chips")) {
                    items(ext.conditionalDashas, key = { it.id }) { sys ->
                        FilterChip(
                            selected = sys.id == selectedCondId,
                            onClick = { selectedCondId = sys.id },
                            label = {
                                val mark = if (sys.isEligible) "★ " else ""
                                Text("$mark${if (isHi) sys.nameHi else sys.nameEn} (${sys.totalYears}y)")
                            }
                        )
                    }
                }
                val activeCond = ext.conditionalDashas.firstOrNull { it.id == selectedCondId } ?: ext.conditionalDashas.firstOrNull()
                if (activeCond != null) {
                    PanchangaCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isHi) activeCond.nameHi else activeCond.nameEn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${activeCond.totalYears}y · ${activeCond.chapterCitation}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(
                                label = if (activeCond.isEligible) (if (isHi) "लागू (पात्र)" else "Applicable") else (if (isHi) "संदर्भ" else "Reference"),
                                textColor = if (activeCond.isEligible) vedic.auspicious else MaterialTheme.colorScheme.onSurfaceVariant,
                                containerColor = if (activeCond.isEligible) vedic.auspiciousContainer else MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isHi) activeCond.eligibilityRuleHi else activeCond.eligibilityRuleEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        activeCond.periods.forEachIndexed { idx, p ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${if (isHi) p.labelHi else p.labelEn} (${"%.1f".format(Locale.US, p.durationYears)}y)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (p.isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text("${p.startDate} – ${p.endDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (p.isCurrent) StatusPill(if (isHi) "सक्रिय" else "Active", vedic.auspicious, vedic.auspiciousContainer)
                            }
                        }
                    }
                }
            }

            2 -> {
                // 11 Rashi, Ayurdaya & Special Dashas
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("rashi_special_dasha_chips")) {
                    items(ext.rashiSpecialDashas, key = { it.id }) { sys ->
                        FilterChip(
                            selected = sys.id == selectedRashiId,
                            onClick = { selectedRashiId = sys.id },
                            label = { Text(if (isHi) sys.nameHi else sys.nameEn) }
                        )
                    }
                }
                val activeSys = ext.rashiSpecialDashas.firstOrNull { it.id == selectedRashiId } ?: ext.rashiSpecialDashas.firstOrNull()
                if (activeSys != null) {
                    PanchangaCard {
                        SectionHeader(
                            title = if (isHi) activeSys.nameHi else activeSys.nameEn,
                            subtitle = "${if (isHi) activeSys.categoryHi else activeSys.categoryEn} · ${activeSys.chapterCitation}"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        activeSys.periods.forEachIndexed { idx, p ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${if (isHi) p.labelHi else p.labelEn} (${"%.1f".format(Locale.US, p.durationYears)}y)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (p.isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text("${p.startDate} – ${p.endDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    val note = if (isHi) p.noteHi else p.noteEn
                                    if (note.isNotBlank()) {
                                        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (p.isCurrent) StatusPill(if (isHi) "सक्रिय" else "Active", vedic.auspicious, vedic.auspiciousContainer)
                            }
                        }
                    }
                }
            }

            3 -> {
                // Kalachakra Antardasha & 12-Amsa Phala (Ch. 46 & 62)
                if (ext.kalachakraAmsaPhalas.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ext.kalachakraAmsaPhalas.indices.toList(), key = { it }) { idx ->
                            val item = ext.kalachakraAmsaPhalas[idx]
                            FilterChip(
                                selected = selectedKcAmsaIdx == idx,
                                onClick = { selectedKcAmsaIdx = idx },
                                label = { Text("${idx + 1}. ${if (isHi) item.amsaNameHi else item.amsaNameEn}") }
                            )
                        }
                    }
                    val amsa = ext.kalachakraAmsaPhalas.getOrNull(selectedKcAmsaIdx) ?: ext.kalachakraAmsaPhalas.first()
                    PanchangaCard {
                        SectionHeader(
                            title = if (isHi) "कालचक्र अंश फल: ${amsa.amsaNameHi} (BPHS अ. 62)"
                            else "Kalachakra Amsa Phala: ${amsa.amsaNameEn} (BPHS Ch. 62)",
                            subtitle = if (isHi) "राशि: ${amsa.rashiNameHi}" else "Rashi: ${amsa.rashiNameEn}"
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(if (isHi) amsa.phalaHi else amsa.phalaEn, style = MaterialTheme.typography.bodySmall)
                        if (amsa.antardashas.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                if (isHi) "कालचक्र अन्तर्दशाएँ" else "Kalachakra Antardashas",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            amsa.antardashas.forEach { ad ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "${if (isHi) ad.signHi else ad.signEn} (${"%.2f".format(Locale.US, ad.years)}y)",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (ad.isActive) FontWeight.Bold else FontWeight.Normal,
                                        color = if (ad.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text("${ad.startIso} – ${ad.endIso}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashaTreeNodeRow(
    node: DashaSubLevelNode,
    parentMahaId: String,
    expandedSubLevels: Map<String, List<DashaSubLevelNode>>,
    onToggleSubLevel: (DashaSubLevelNode) -> Unit,
    onInspectPair: (String, String) -> Unit,
    isHi: Boolean
) {
    val key = "${node.level}_${node.planetId}_${node.startMs}"
    val children = expandedSubLevels[key]
    val indentDp = ((node.level - 1) * 12).dp
    val levelTag = when (node.level) {
        1 -> "MD"
        2 -> "AD"
        3 -> "PD"
        4 -> "SD"
        else -> "Prana"
    }

    Column(modifier = Modifier.fillMaxWidth().padding(start = indentDp, top = 3.dp, bottom = 3.dp)) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (node.isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, if (node.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    if (node.level == 2) onInspectPair(parentMahaId, node.planetId)
                    if (node.level < 5) onToggleSubLevel(node)
                }
                .testTag("dasha_node_${node.level}_${node.planetId}")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$levelTag · ${if (isHi) node.nameHi else node.nameEn} (${node.durationLabel})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (node.isActive) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (node.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${node.startIso} – ${node.endIso}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (node.level < 5) {
                    Text(
                        text = if (children != null) "▾" else "▸",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        children?.forEach { child ->
            DashaTreeNodeRow(
                node = child,
                parentMahaId = if (node.level == 1) node.planetId else parentMahaId,
                expandedSubLevels = expandedSubLevels,
                onToggleSubLevel = onToggleSubLevel,
                onInspectPair = onInspectPair,
                isHi = isHi
            )
        }
    }
}

/**
 * Phase 7: 8×12 Prastara Ashtakavarga Contributor Grids + Ch. 70 Planet BAV Phala & Shodhya Pinda
 * Transit Triggers + Ch. 71–72 AV Longevity & SAV Direction / Low-Bindu Remedies.
 */
@Composable
internal fun BphsPrastaraAndPindaCard(report: KundliReport) {
    val ext = report.bphs?.extended ?: return
    if (ext.prastaraGrids.isEmpty() && ext.planetAshtakavargaPhalas.isEmpty()) return
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    var subTab by remember { mutableIntStateOf(0) }
    var selectedGridId by remember(ext.prastaraGrids) { mutableStateOf(ext.prastaraGrids.firstOrNull()?.planetId ?: "sun") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("bphs_prastara_pinda_section")) {
        PanchangaCard {
            SectionHeader(
                title = if (isHi) "प्रस्तार अष्टकवर्ग, पिण्ड गोचर व आयु (अ. 66–72)" else "Prastara 8×12, Pinda Triggers & AV Remedies (Ch. 66–72)",
                subtitle = if (isHi) "कुल 337 शुद्ध बिन्दु · नक्षत्र/राशि गोचर · दिशा मार्गदर्शन"
                else "Exact 337-bindu contributor tables · transit triggers · directions"
            )
            Spacer(modifier = Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(selected = subTab == 0, onClick = { subTab = 0 }, shape = SegmentedButtonDefaults.itemShape(0, 3), modifier = Modifier.testTag("prastara_tab_grid")) {
                    Text(if (isHi) "प्रस्तार 8×12" else "Prastara", maxLines = 1)
                }
                SegmentedButton(selected = subTab == 1, onClick = { subTab = 1 }, shape = SegmentedButtonDefaults.itemShape(1, 3), modifier = Modifier.testTag("prastara_tab_triggers")) {
                    Text(if (isHi) "पिण्ड गोचर" else "Pinda Triggers", maxLines = 1)
                }
                SegmentedButton(selected = subTab == 2, onClick = { subTab = 2 }, shape = SegmentedButtonDefaults.itemShape(2, 3), modifier = Modifier.testTag("prastara_tab_remedies")) {
                    Text(if (isHi) "आयु व दिशा" else "AV Longevity", maxLines = 1)
                }
            }
        }

        when (subTab) {
            0 -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ext.prastaraGrids, key = { it.planetId }) { g ->
                        FilterChip(
                            selected = g.planetId == selectedGridId,
                            onClick = { selectedGridId = g.planetId },
                            label = { Text("${if (isHi) g.nameHi else g.nameEn} (${g.totalBindus})") }
                        )
                    }
                }
                val grid = ext.prastaraGrids.firstOrNull { it.planetId == selectedGridId } ?: ext.prastaraGrids.firstOrNull()
                if (grid != null) {
                    PanchangaCard {
                        SectionHeader(
                            title = "${if (isHi) grid.nameHi else grid.nameEn} — ${grid.totalBindus} ${if (isHi) "बिन्दु" else "Bindus"}",
                            subtitle = if (isHi) "8 कक्ष्या दाता × 12 राशियाँ (1 = शुभ बिन्दु)" else "8 Kakshya contributors × 12 signs (1 = auspicious bindu)"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (isHi) "दाता" else "Donor", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(68.dp))
                                for (s in 0 until 12) {
                                    Text(
                                        text = "${s + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.width(26.dp)
                                    )
                                }
                                Text("Σ", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
                            grid.rows.forEach { r ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                                    Text(
                                        text = "${r.kakshyaNumber}. ${if (isHi) r.contributorHi.take(5) else r.contributorEn.take(5)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.width(68.dp)
                                    )
                                    r.bindusBySign.forEach { b ->
                                        Text(
                                            text = if (b == 1) "●" else "·",
                                            style = MaterialTheme.typography.labelSmall,
                                            textAlign = TextAlign.Center,
                                            color = if (b == 1) vedic.auspicious else MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.width(26.dp)
                                        )
                                    }
                                    Text(
                                        text = "${r.bindusBySign.sum()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(28.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                ext.planetAshtakavargaPhalas.forEach { ph ->
                    PanchangaCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${if (isHi) ph.nameHi else ph.nameEn} · ${if (isHi) ph.domainHi else ph.domainEn}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(ph.chapterCitation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill("Pinda ${ph.shodhyaPinda}", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(if (isHi) ph.verdictHi else ph.verdictEn, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isHi) "संवेदनशील गोचर नक्षत्र: ${ph.triggerNakshatraHi} · राशि: ${ph.triggerRashiHi}"
                            else "Sensitive Trigger Nakshatra: ${ph.triggerNakshatraEn} · Sign: ${ph.triggerRashiEn}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (ph.upcomingTriggerDatesEn.isNotEmpty()) {
                            Text(
                                text = (if (isHi) "आगामी गोचर तिथियाँ: " else "Upcoming Triggers: ") + ph.upcomingTriggerDatesEn.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            2 -> {
                ext.ashtakavargaLongevity?.let { avLon ->
                    PanchangaCard {
                        SectionHeader(
                            title = if (isHi) "अष्टकवर्ग आयु व दिशा निर्णय (BPHS अ. 71–72)" else "Ashtakavarga Longevity & SAV Guidance (Ch. 71–72)",
                            subtitle = avLon.chapterCitation
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TelemetryStatTile(if (isHi) "शुद्ध अष्टकवर्ग आयु" else "Rectified AV Ref", "${"%.1f".format(Locale.US, avLon.rectifiedYears)}y", Modifier.weight(1f))
                            TelemetryStatTile(if (isHi) "मूल योग" else "Raw Sum", "${"%.1f".format(Locale.US, avLon.rawTotalYears)}y", Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isHi) avLon.savDirectionGuidanceHi else avLon.savDirectionGuidanceEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isHi) avLon.lowBinduHouseRemedyHi else avLon.lowBinduHouseRemedyEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Phase 7: Interactive Sudarshana Chakra Year/Month/Day Steppers & Ch. 74 12-House Triple-Ring Verdicts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BphsInteractiveSudarshanaControls(
    sudarshana: SudarshanaChakraState,
    verdicts: List<SudarshanaHouseTripleVerdict>,
    selectedHouse: Int,
    dateLabel: String,
    onStep: (years: Int, months: Int, days: Int) -> Unit,
    onResetDate: () -> Unit,
    onSelectHouse: (Int) -> Unit
) {
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    val activeVerdict = verdicts.firstOrNull { it.houseOffset == selectedHouse } ?: verdicts.firstOrNull()

    PanchangaCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (isHi) "सुदर्शन काल-यात्रा एवं त्रि-चक्र फल (अ. 74)" else "Sudarshana Time-Stepper & Triple-Ring Verdict",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "$dateLabel · ${if (isHi) "वर्ष ${sudarshana.runningYear} / मास ${sudarshana.runningMonth} / दिन ${sudarshana.runningDay}" else "Y${sudarshana.runningYear} · M${sudarshana.runningMonth} · D${sudarshana.runningDay}"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onResetDate, modifier = Modifier.testTag("sudarshana_reset_btn")) {
                Text(if (isHi) "आज" else "Reset")
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(onClick = { onStep(-1, 0, 0) }, modifier = Modifier.testTag("sud_minus_1y")) { Text("-1Y") }
            OutlinedButton(onClick = { onStep(1, 0, 0) }, modifier = Modifier.testTag("sud_plus_1y")) { Text("+1Y") }
            OutlinedButton(onClick = { onStep(0, -1, 0) }, modifier = Modifier.testTag("sud_minus_1m")) { Text("-1M") }
            OutlinedButton(onClick = { onStep(0, 1, 0) }, modifier = Modifier.testTag("sud_plus_1m")) { Text("+1M") }
            OutlinedButton(onClick = { onStep(0, 0, -1) }, modifier = Modifier.testTag("sud_minus_1d")) { Text("-1D") }
            OutlinedButton(onClick = { onStep(0, 0, 1) }, modifier = Modifier.testTag("sud_plus_1d")) { Text("+1D") }
        }

        if (verdicts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items((1..12).toList(), key = { it }) { h ->
                    FilterChip(
                        selected = selectedHouse == h,
                        onClick = { onSelectHouse(h) },
                        label = { Text("H$h") },
                        modifier = Modifier.testTag("sudarshana_house_chip_$h")
                    )
                }
            }
            if (activeVerdict != null) {
                Spacer(modifier = Modifier.height(6.dp))
                val scoreColor = if (activeVerdict.alignmentScore >= 60) vedic.auspicious else MaterialTheme.colorScheme.secondary
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "H${activeVerdict.houseOffset} · L:${VedicLocalizer.rasiShortByZeroIndex(activeVerdict.lagnaSignIndex, lang)} · M:${VedicLocalizer.rasiShortByZeroIndex(activeVerdict.moonSignIndex, lang)} · S:${VedicLocalizer.rasiShortByZeroIndex(activeVerdict.sunSignIndex, lang)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    StatusPill("${activeVerdict.alignmentScore}%", scoreColor, scoreColor.copy(alpha = 0.14f))
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(if (isHi) activeVerdict.verdictHi else activeVerdict.verdictEn, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
