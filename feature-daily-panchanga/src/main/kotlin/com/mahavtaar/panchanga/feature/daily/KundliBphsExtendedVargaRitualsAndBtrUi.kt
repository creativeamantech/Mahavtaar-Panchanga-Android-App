package com.mahavtaar.panchanga.feature.daily

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.BirthCircumstanceFlags
import com.mahavtaar.panchanga.domain.model.BtrRectificationSnapshot
import com.mahavtaar.panchanga.domain.model.KundliReport
import com.mahavtaar.panchanga.domain.model.NashtaJatakaResult
import com.mahavtaar.panchanga.domain.model.ShantiVidhiProtocol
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
 * Phase 6: Selected Varga Domain Reading (D1–D60) + Pushkara Navamsha + Ch. 8 Rashi Drishti Matrix.
 */
@Composable
internal fun BphsVargaDomainAndRashiDrishtiCard(
    report: KundliReport,
    selectedVargaCode: String
) {
    val ext = report.bphs?.extended ?: return
    val isHi = LocalAppLanguage.current == AppLanguage.HINDI
    val reading = ext.vargaDomainReadings.firstOrNull { it.code == selectedVargaCode }
        ?: ext.vargaDomainReadings.firstOrNull()
    var showRashiDrishti by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (reading != null) {
            PanchangaCard {
                SectionHeader(
                    title = "${reading.code} · ${if (isHi) reading.titleHi else reading.titleEn}",
                    subtitle = "${if (isHi) reading.domainHi else reading.domainEn} (${reading.chapterCitation})"
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(if (isHi) reading.verdictHi else reading.verdictEn, style = MaterialTheme.typography.bodySmall)
                val highlights = if (isHi) reading.highlightsHi else reading.highlightsEn
                if (highlights.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    highlights.forEach { h ->
                        Text("• $h", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (reading.pushkaraPlanetsEn.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    StatusPill(
                        label = (if (isHi) "पुष्कर नवांश ग्रह: " else "Pushkara Navamsha: ") + reading.pushkaraPlanetsEn.joinToString(", "),
                        textColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                }
            }
        }

        if (ext.rashiDrishtiMatrix.isNotEmpty()) {
            ExpandableInfoCard(
                title = if (isHi) "राशि दृष्टि चक्र (BPHS अ. 8)" else "Rashi Drishti Sign-Aspect Matrix (BPHS Ch. 8)",
                subtitle = if (isHi) "चर, स्थिर एवं द्विस्वभाव राशियों की परस्पर दृष्टि" else "Movable, Fixed & Dual sign mutual aspect rules",
                expanded = showRashiDrishti,
                onToggleExpand = { showRashiDrishti = !showRashiDrishti }
            ) {
                ext.rashiDrishtiMatrix.forEachIndexed { idx, r ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (isHi) r.signHi else r.signEn, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "→ ${if (isHi) r.aspectedSignsLabelHi else r.aspectedSignsLabelEn}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (r.occupants.isNotEmpty()) {
                        Text(
                            text = (if (isHi) "स्थित ग्रह: " else "Occupants: ") + r.occupants.joinToString(", "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Phase 6: Ch. 12–23 Special House Combinations + Ch. 25 Upagrahas × 12 Houses + Ch. 29–33 Arudha/Upapada/Karakamsha 1–12.
 */
@Composable
internal fun BphsDeepHouseUpagrahaKarakamshaCard(report: KundliReport) {
    val ext = report.bphs?.extended ?: return
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    var showSpecialHouses by remember { mutableStateOf(false) }
    var showUpagrahaPhala by remember { mutableStateOf(false) }
    var showArudhaKarakamsha by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (ext.specialHouseCombinations.isNotEmpty()) {
            ExpandableInfoCard(
                title = if (isHi) "विशेष भाव योग (BPHS अ. 12–23)" else "Special House Combinations (BPHS Ch. 12–23)",
                subtitle = if (isHi) "संतान, सहोदर, विवाह, अरिष्ट, राजयोग एवं मोक्ष योग" else "Progeny, siblings, spouse, wealth, career & moksha combinations",
                expanded = showSpecialHouses,
                onToggleExpand = { showSpecialHouses = !showSpecialHouses }
            ) {
                ext.specialHouseCombinations.forEachIndexed { idx, c ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 5.dp))
                    val accent = if (c.isAuspicious) vedic.auspicious else vedic.caution
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("H${c.houseNumber} · ${if (isHi) c.titleHi else c.titleEn}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusPill(c.chapterCitation, accent, accent.copy(alpha = 0.14f))
                    }
                    Text(if (isHi) c.detailHi else c.detailEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (ext.upagrahaHousePhalas.isNotEmpty()) {
            ExpandableInfoCard(
                title = if (isHi) "11 उपग्रह भाव फल (BPHS अ. 25)" else "11 Upagrahas × 12 Houses Phala (BPHS Ch. 25)",
                subtitle = if (isHi) "धूम से यमघण्टक तक प्रत्येक उपग्रह का भाव-विशिष्ट फल" else "House-specific classical results for Dhooma through Yamaghantaka",
                expanded = showUpagrahaPhala,
                onToggleExpand = { showUpagrahaPhala = !showUpagrahaPhala }
            ) {
                ext.upagrahaHousePhalas.forEachIndexed { idx, u ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
                    Text("${if (isHi) u.nameHi else u.nameEn} (H${u.houseNumber})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(if (isHi) u.effectHi else u.effectEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (ext.arudhaUpapadaPhala != null || ext.karakamshaHousePhalas.isNotEmpty()) {
            ExpandableInfoCard(
                title = if (isHi) "आरूढ़, उपपद एवं कारकांश 1–12 फल (अ. 29–33)" else "Arudha, Upapada & Karakamsha 1–12 Phala (Ch. 29–33)",
                subtitle = if (isHi) "जैमिनी पद, वित्त, जीवनसाथी एवं आध्यात्मिक उन्नति" else "AL finances, Upapada spouse harmony & 12-house Karakamsha",
                expanded = showArudhaKarakamsha,
                onToggleExpand = { showArudhaKarakamsha = !showArudhaKarakamsha }
            ) {
                ext.arudhaUpapadaPhala?.let { au ->
                    Text(if (isHi) "आरूढ़ लग्न (${VedicLocalizer.rasiShortByZeroIndex(au.arudhaLagnaSignIndex, lang)})" else "Arudha Lagna (${VedicLocalizer.rasiShortByZeroIndex(au.arudhaLagnaSignIndex, lang)})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(if (isHi) au.arudhaFinanceHi else au.arudhaFinanceEn, style = MaterialTheme.typography.bodySmall)
                    Text(if (isHi) au.eleventhTwelfthFromAlHi else au.eleventhTwelfthFromAlEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(if (isHi) "उपपद लग्न (${VedicLocalizer.rasiShortByZeroIndex(au.upapadaSignIndex, lang)})" else "Upapada Lagna (${VedicLocalizer.rasiShortByZeroIndex(au.upapadaSignIndex, lang)})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    Text(if (isHi) au.upapadaSpouseHi else au.upapadaSpouseEn, style = MaterialTheme.typography.bodySmall)
                    Text(if (isHi) au.secondFromUpapadaHi else au.secondFromUpapadaEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (ext.karakamshaHousePhalas.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                    Text(if (isHi) "कारकांश से द्वादश भाव फल" else "12 Houses from Karakamsha (Ch. 33)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    ext.karakamshaHousePhalas.forEach { k ->
                        Text(
                            text = "KL+${k.offsetFromKarakamsha} (${VedicLocalizer.rasiShortByZeroIndex(k.signIndex, lang)}): ${if (isHi) k.effectHi else k.effectEn}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Phase 7: Ch. 45 Planet-Specific Sayanadi Avastha + Cheshta/Drishti/Vicheshta Sub-States.
 */
@Composable
internal fun BphsSayanadiDetailedCard(report: KundliReport) {
    val readings = report.bphs?.extended?.sayanadiDetailedReadings.orEmpty()
    if (readings.isEmpty()) return
    val isHi = LocalAppLanguage.current == AppLanguage.HINDI
    var expanded by remember { mutableStateOf(false) }

    ExpandableInfoCard(
        title = if (isHi) "विस्तृत शयनादि अवस्था एवं चेष्टा फल (BPHS अ. 45)" else "Detailed Sayanadi & Cheshta/Drishti Sub-States (Ch. 45)",
        subtitle = if (isHi) "नवग्रहों के ग्रह-विशिष्ट शयनादि एवं तीव्रता फल" else "Planet-specific Sayanadi verses & Cheshta/Drishti/Vicheshta intensity",
        expanded = expanded,
        onToggleExpand = { expanded = !expanded }
    ) {
        readings.forEachIndexed { idx, s ->
            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 5.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${if (isHi) s.nameHi else s.nameEn} · ${if (isHi) s.sayanadiNameHi else s.sayanadiNameEn}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                StatusPill(
                    "${if (isHi) s.subStateHi else s.subStateEn} · ${if (isHi) s.intensityHi else s.intensityEn}",
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.primaryContainer
                )
            }
            Text(if (isHi) s.effectHi else s.effectEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Phase 8: Harana Ayurdaya & Visha Kanya + Samudrika Shastra (Ch. 81–82) +
 * Birth Circumstance Shanti Vidhi Protocols (Ch. 84–96) + Interactive Nashta Jataka Wizard (Ch. 78).
 */
@Composable
internal fun BphsHaranaSamudrikaAndShantiVidhiCards(
    report: KundliReport,
    birthCircumstances: BirthCircumstanceFlags,
    shantiVidhiProtocols: List<ShantiVidhiProtocol>,
    nashtaJatakaResult: NashtaJatakaResult?,
    onUpdateCircumstances: (BirthCircumstanceFlags) -> Unit,
    onRunInteractiveNashtaJataka: (dirIdx: Int, aksharaIdx: Int, limbIdx: Int) -> Unit
) {
    val ext = report.bphs?.extended ?: return
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    var showHarana by remember { mutableStateOf(false) }
    var showSamudrika by remember { mutableStateOf(false) }
    var showVidhi by remember { mutableStateOf(true) }
    var dirIdx by remember { mutableIntStateOf(0) }
    var aksharaIdx by remember { mutableIntStateOf(0) }
    var limbIdx by remember { mutableIntStateOf(0) }

    val directions = if (isHi) listOf("पूर्व", "आग्नेय", "दक्षिण", "नैऋत्य", "पश्चिम", "वायव्य", "उत्तर", "ईशान")
    else listOf("East", "SE", "South", "SW", "West", "NW", "North", "NE")
    val aksharas = listOf("अ-आ (A)", "क-वर्ग (Ka)", "च-वर्ग (Cha)", "ट-वर्ग (Ta)", "त-वर्ग (Tha)", "प-वर्ग (Pa)", "य-व (Ya)", "श-ह (Sha)")
    val limbs = if (isHi) listOf("मस्तक", "मुख", "हृदय", "उदर", "बाहु", "चरण")
    else listOf("Head", "Face", "Chest", "Abdomen", "Arm/Hand", "Foot")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Ch. 43-44 Harana Ayurdaya, Maraka Stars, Sarpa Drekkana & Ch. 80 Visha Kanya
        ext.haranaAyurdaya?.let { har ->
            ExpandableInfoCard(
                title = if (isHi) "हरण आयुर्दाय, सर्प द्रेष्काण एवं विषकन्या परीक्षण (अ. 43–44, 80)"
                else "Harana Deductions, Sarpa Drekkana & Visha Kanya Audit",
                subtitle = har.chapterCitation,
                expanded = showHarana,
                onToggleExpand = { showHarana = !showHarana }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TelemetryStatTile(if (isHi) "चक्रपात" else "Chakrapata", "-${"%.1f".format(Locale.US, har.chakrapataDeductionYears)}y", Modifier.weight(1f))
                    TelemetryStatTile(if (isHi) "अस्तंगत" else "Astangata", "-${"%.1f".format(Locale.US, har.astangataDeductionYears)}y", Modifier.weight(1f))
                    TelemetryStatTile(if (isHi) "शत्रुक्षेत्र" else "Shatru", "-${"%.1f".format(Locale.US, har.shatrukshetraDeductionYears)}y", Modifier.weight(1f))
                    TelemetryStatTile(if (isHi) "लग्न योग" else "Lagna", "+${"%.1f".format(Locale.US, har.lagnaContributionYears)}y", Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(if (isHi) har.marakaNakshatraGroupHi else har.marakaNakshatraGroupEn, style = MaterialTheme.typography.bodySmall)
                Text(if (isHi) har.prenatalAbodeHi else har.prenatalAbodeEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (isHi) har.postLifeAscentHi else har.postLifeAscentEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                if (har.sarpaDrekkanaPlanets.isNotEmpty()) {
                    Text(
                        text = (if (isHi) "सर्प द्रेष्काण ग्रह: " else "Sarpa Drekkana Planets: ") + har.sarpaDrekkanaPlanets.joinToString(", "),
                        style = MaterialTheme.typography.labelSmall,
                        color = vedic.caution
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isHi) har.vishaKanyaNoteHi else har.vishaKanyaNoteEn,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (har.vishaKanyaPresent && !har.vishaKanyaMitigated) vedic.caution else vedic.auspicious
                )
            }
        }

        // 2. Ch. 84-96 Step-by-Step Shanti Vidhi Protocols + Birth Circumstance Toggles
        val protocols = shantiVidhiProtocols.ifEmpty { ext.shantiVidhiProtocols }
        ExpandableInfoCard(
            title = if (isHi) "विस्तृत शांति विधान, हवन एवं दान विधि (BPHS अ. 84–96)" else "Step-by-Step Shanti Vidhi Ritual Protocols (Ch. 84–96)",
            subtitle = if (isHi) "प्रतिमा, समिधा, आहुति संख्या एवं वैकल्पिक जन्म परिस्थिति सेटिंग" else "Idol specs, Samidha wood, Homa Ahuti counts & birth toggles",
            expanded = showVidhi,
            onToggleExpand = { showVidhi = !showVidhi },
            accentColor = MaterialTheme.colorScheme.primary
        ) {
            Text(
                text = if (isHi) "वैकल्पिक जन्म परिस्थिति जाँच (अ. 92–95):" else "Optional Birth Circumstance Toggles (Ch. 92–95):",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            CircumstanceToggleRow(
                label = if (isHi) "तीन पुत्रों के बाद कन्या (त्रिकप्रसव)" else "Daughter after 3 sons (Trika Prasava)",
                checked = birthCircumstances.daughterAfterThreeSons,
                onCheckedChange = { onUpdateCircumstances(birthCircumstances.copy(daughterAfterThreeSons = it)) }
            )
            CircumstanceToggleRow(
                label = if (isHi) "तीन कन्याओं के बाद पुत्र" else "Son after 3 daughters",
                checked = birthCircumstances.sonAfterThreeDaughters,
                onCheckedChange = { onUpdateCircumstances(birthCircumstances.copy(sonAfterThreeDaughters = it)) }
            )
            CircumstanceToggleRow(
                label = if (isHi) "यमज या असामान्य प्रसव (अ. 94)" else "Twins or unusual delivery (Ch. 94)",
                checked = birthCircumstances.twinOrUnusualDelivery,
                onCheckedChange = { onUpdateCircumstances(birthCircumstances.copy(twinOrUnusualDelivery = it)) }
            )
            CircumstanceToggleRow(
                label = if (isHi) "माता-पिता/भाई के समान नक्षत्र (एकनक्षत्र)" else "Same Nakshatra as parent/sibling (Eka-Nakshatra)",
                checked = birthCircumstances.sameNakshatraAsParentOrSibling,
                onCheckedChange = { onUpdateCircumstances(birthCircumstances.copy(sameNakshatraAsParentOrSibling = it)) }
            )

            protocols.forEachIndexed { idx, p ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                val accent = if (p.isTriggered) vedic.caution else vedic.auspicious
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isHi) p.titleHi else p.titleEn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    StatusPill(
                        if (p.isTriggered) (if (isHi) "सक्रिय विधि" else "Recommended") else (if (isHi) "संदर्भ" else "Reference"),
                        accent,
                        accent.copy(alpha = 0.14f)
                    )
                }
                Text(if (isHi) p.triggerReasonHi else p.triggerReasonEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isHi) "प्रतिमा: ${p.idolSpecHi} · समिधा: ${p.samidhaWoodHi} · आहुति: ${p.homaAhutiCount}"
                    else "Idol: ${p.idolSpecEn} · Samidha: ${p.samidhaWoodEn} · Ahuti: ${p.homaAhutiCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = (if (isHi) "दान: " else "Dana: ") + (if (isHi) p.daanaItemsHi else p.daanaItemsEn) + " · " + (if (isHi) p.muhurtaTimingHi else p.muhurtaTimingEn),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                val steps = if (isHi) p.stepsHi else p.stepsEn
                steps.forEachIndexed { sIdx, step ->
                    Text("${sIdx + 1}. $step", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }

        // 3. Ch. 81–82 Anga-Lakshanam & Moleology Reference Guide (Samudrika)
        if (ext.samudrikaTraits.isNotEmpty()) {
            ExpandableInfoCard(
                title = if (isHi) "सामुद्रिक अंग-लक्षण एवं तिल-चिह्न शास्त्र (BPHS अ. 81–82)" else "Anga-Lakshanam & Moleology Guide (BPHS Ch. 81–82)",
                subtitle = if (isHi) "शरीर के लक्षण, तिल एवं जन्म-चिह्नों का शास्त्रीय संदर्भ" else "Classical physiognomy & birthmark reference study",
                expanded = showSamudrika,
                onToggleExpand = { showSamudrika = !showSamudrika }
            ) {
                ext.samudrikaTraits.forEachIndexed { idx, t ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 5.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${if (isHi) t.bodyPartHi else t.bodyPartEn} (${if (isHi) t.categoryHi else t.categoryEn})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(t.chapterCitation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(if (isHi) t.indicationHi else t.indicationEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // 4. Interactive Ch. 78 Nashta Jataka Wizard (Direction + First Letter + Limb Cue)
        PanchangaCard {
            SectionHeader(
                title = if (isHi) "संवादात्मक नष्ट जातक विज़ार्ड (BPHS अ. 78)" else "Interactive Nashta Jataka Wizard (BPHS Ch. 78)",
                subtitle = if (isHi) "प्रश्न दिशा, प्रथम अक्षर एवं अंग-स्पर्श संकेत चुनें" else "Choose Querent Direction, Akshara & Body Cue to refine lost chart"
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(if (isHi) "प्रश्नकर्ता दिशा:" else "Querent Direction:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(directions.indices.toList(), key = { it }) { i ->
                    FilterChip(selected = dirIdx == i, onClick = { dirIdx = i }, label = { Text(directions[i]) })
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(if (isHi) "प्रथम अक्षर वर्ग:" else "First Letter (Akshara):", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(aksharas.indices.toList(), key = { it }) { i ->
                    FilterChip(selected = aksharaIdx == i, onClick = { aksharaIdx = i }, label = { Text(aksharas[i]) })
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(if (isHi) "अंग स्पर्श संकेत:" else "Limb Touch Cue:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(limbs.indices.toList(), key = { it }) { i ->
                    FilterChip(selected = limbIdx == i, onClick = { limbIdx = i }, label = { Text(limbs[i]) })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { onRunInteractiveNashtaJataka(dirIdx, aksharaIdx, limbIdx) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("interactive_nashta_jataka_btn")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isHi) "अज्ञात जन्म कुंडली की गणना करें" else "Compute Refined Lost Birth Chart")
            }
            nashtaJatakaResult?.let { nj ->
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TelemetryStatTile(if (isHi) "अनुमानित लग्न" else "Inferred Lagna", VedicLocalizer.rasiShortByZeroIndex(nj.inferredJanmaLagnaSignIndex, lang), Modifier.weight(1f))
                    TelemetryStatTile(if (isHi) "अनुमानित राशि" else "Inferred Moon", VedicLocalizer.rasiShortByZeroIndex(nj.inferredMoonSignIndex, lang), Modifier.weight(1f))
                    TelemetryStatTile(if (isHi) "ऋतु" else "Season", if (isHi) nj.inferredBirthSeasonHi else nj.inferredBirthSeasonEn, Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(if (isHi) nj.explanationHi else nj.explanationEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CircumstanceToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Phase 8: Birth Time Rectification (BTR) Studio Dialog — live ±min/±sec stepper, Pranapada trine
 * alignment badge (BPHS Ch. 3), D9/D10/D60 cusp proximity, and Life-Event Year Dasha checker.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BtrRectificationStudioDialog(
    offsetSeconds: Int,
    lifeEventYear: Int?,
    snapshot: BtrRectificationSnapshot?,
    onStepOffset: (deltaSeconds: Int) -> Unit,
    onLifeEventYearChange: (Int?) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    var yearStr by remember(lifeEventYear) { mutableStateOf(lifeEventYear?.toString().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
        title = { Text(if (isHi) "जन्म समय शुद्धि स्टूडियो (BTR)" else "Birth Time Rectification Studio") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).testTag("btr_studio_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isHi) "प्राणपद संरेखण (BPHS अ. 3), D9/D10/D60 संधि व जीवन घटना दशा सत्यापन"
                    else "Pranapada trine check (BPHS Ch. 3), D9/D10/D60 cusp proximity & life-event Dasha",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(-300 to "-5m", -60 to "-1m", -15 to "-15s", 15 to "+15s", 60 to "+1m", 300 to "+5m").forEach { (sec, label) ->
                        OutlinedButton(onClick = { onStepOffset(sec) }, modifier = Modifier.testTag("btr_step_$sec")) {
                            Text(label)
                        }
                    }
                }

                if (snapshot != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(snapshot.adjustedTimeLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${if (isHi) "लग्न" else "Lagna"}: ${VedicLocalizer.rasiShortByZeroIndex(snapshot.lagnaSignIndex, lang)} ${snapshot.lagnaDms} (Δ ${offsetSeconds}s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        StatusPill(
                            label = if (snapshot.pranapadaTrineAligned) (if (isHi) "प्राणपद सिद्ध" else "Pranapada Aligned") else (if (isHi) "असंरेखित" else "Shift Time"),
                            textColor = if (snapshot.pranapadaTrineAligned) vedic.auspicious else vedic.caution,
                            containerColor = if (snapshot.pranapadaTrineAligned) vedic.auspiciousContainer else vedic.cautionContainer
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TelemetryStatTile("D9", VedicLocalizer.rasiShortByZeroIndex(snapshot.d9LagnaSignIndex, lang), Modifier.weight(1f))
                        TelemetryStatTile("D10", VedicLocalizer.rasiShortByZeroIndex(snapshot.d10LagnaSignIndex, lang), Modifier.weight(1f))
                        TelemetryStatTile("D60", VedicLocalizer.rasiShortByZeroIndex(snapshot.d60LagnaSignIndex, lang), Modifier.weight(1f))
                    }

                    Text(
                        text = if (isHi) "अगली संधि दूरी — D9: ${"%.1f".format(Locale.US, snapshot.minsToNextD9Cusp)} मि. · D60: ${"%.1f".format(Locale.US, snapshot.minsToNextD60Cusp)} मि."
                        else "Time to next cusp — D9: ${"%.1f".format(Locale.US, snapshot.minsToNextD9Cusp)} min · D60: ${"%.1f".format(Locale.US, snapshot.minsToNextD60Cusp)} min",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = yearStr,
                    onValueChange = { v ->
                        yearStr = v.filter { it.isDigit() }.take(4)
                        val yr = yearStr.toIntOrNull()
                        onLifeEventYearChange(if (yr != null && yr in 1900..2100) yr else null)
                    },
                    label = { Text(if (isHi) "जीवन घटना वर्ष (उदा. 2020) — दशा जाँच" else "Life Event Year (e.g. 2020) — Check Dasha") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("btr_life_event_year")
                )

                snapshot?.let { snap ->
                    val evDasha = if (isHi) snap.lifeEventDashaHi else snap.lifeEventDashaEn
                    if (evDasha.isNotBlank()) {
                        Text(evDasha, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onApply, modifier = Modifier.testTag("btr_apply_button")) {
                Text(if (isHi) "समय लागू करें" else "Apply Time")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isHi) "बंद करें" else "Close") }
        }
    )
}
