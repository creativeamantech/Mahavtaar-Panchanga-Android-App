package com.mahavtaar.panchanga.feature.daily

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.KundliReport
import com.mahavtaar.panchanga.domain.model.NashtaJatakaResult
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
 * Interactive 12-House Bhava Phala Explorer (BPHS Ch. 11–25) embedded inside Yogas & Bhava Phala tab.
 */
@Composable
internal fun BphsInteractiveBhavaPhalaCard(report: KundliReport) {
    val bhavas = report.bphs?.bhavaPhalas.orEmpty()
    if (bhavas.isEmpty()) return
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    var selectedHouse by remember { mutableIntStateOf(1) }
    val active = bhavas.firstOrNull { it.houseNumber == selectedHouse } ?: bhavas.first()

    PanchangaCard {
        SectionHeader(
            title = if (isHi) "द्वादश भाव फल विचार (BPHS अ. 11–25)" else "12-House Bhava Phala (BPHS Ch. 11–25)",
            subtitle = active.chapterCitation
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("bhava_phala_house_row")) {
            items((1..12).toList(), key = { it }) { h ->
                FilterChip(
                    selected = selectedHouse == h,
                    onClick = { selectedHouse = h },
                    label = { Text("H$h") },
                    modifier = Modifier.testTag("bhava_phala_h$h")
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "H${active.houseNumber} · ${VedicLocalizer.rasiNameByZeroIndex(active.signIndex, lang)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            StatusPill(
                if (isHi) active.overallStrengthHi else active.overallStrengthEn,
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.primaryContainer
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TelemetryStatTile(if (isHi) "भावेश" else "Lord", "${if (isHi) active.lordNameHi else active.lordNameEn} (H${active.lordPlacedHouse})", Modifier.weight(1f))
            TelemetryStatTile(if (isHi) "भाव बल" else "Bhava Bala", "${"%.2f".format(active.bhavaBalaRupas)}R", Modifier.weight(1f))
            TelemetryStatTile("SAV", "${active.savBindus}", Modifier.weight(0.8f))
            TelemetryStatTile(if (isHi) "आरूढ़" else "Arudha", VedicLocalizer.rasiShortByZeroIndex(active.arudhaSignIndex, lang), Modifier.weight(0.9f))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(if (isHi) active.bhaveshaPhalaHi else active.bhaveshaPhalaEn, style = MaterialTheme.typography.bodySmall)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = (if (isHi) "अर्गला: " else "Argala: ") + (if (isHi) active.argalaStatusHi else active.argalaStatusEn),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (active.upagrahaOccupants.isNotEmpty()) {
            Text(
                text = (if (isHi) "उपग्रह उपस्थिति: " else "Upagraha Occupants: ") + active.upagrahaOccupants.joinToString(", "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

/**
 * Dedicated Classical BPHS Diagnostics, Remedies, Ayurdaya, Stri Jataka, Temperament & Nashta Jataka Tab.
 */
@Composable
internal fun KundliClassicalRemediesSection(
    report: KundliReport,
    nashtaJatakaResult: NashtaJatakaResult?,
    birthCircumstances: com.mahavtaar.panchanga.domain.model.BirthCircumstanceFlags = com.mahavtaar.panchanga.domain.model.BirthCircumstanceFlags(),
    shantiVidhiProtocols: List<com.mahavtaar.panchanga.domain.model.ShantiVidhiProtocol> = emptyList(),
    onUpdateCircumstances: (com.mahavtaar.panchanga.domain.model.BirthCircumstanceFlags) -> Unit = {},
    onRunInteractiveNashtaJataka: (Int, Int, Int) -> Unit = { _, _, _ -> },
    onRunNashtaJataka: () -> Unit = {}
) {
    val bphs = report.bphs ?: return
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current

    var showDoshaAudit by remember { mutableStateOf(true) }
    var showShanti by remember { mutableStateOf(true) }
    var showAyurdaya by remember { mutableStateOf(false) }
    var showShapa by remember { mutableStateOf(false) }
    var showStriJataka by remember { mutableStateOf(bphs.striJataka?.isFemaleChart == true) }
    var showTemperament by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("kundli_classical_remedies_section")) {

        // 1. Birth Dosha & 3-Gandanta Audit (BPHS Ch. 9–10, 85–96)
        val activeDoshaCount = bphs.birthDoshas.count { it.isPresent && !it.isMitigated }
        ExpandableInfoCard(
            title = if (isHi) "जन्म दोष एवं त्रिविध गण्डान्त परीक्षण (BPHS अ. 9–10, 85–96)" else "Birth Dosha & 3-Gandanta Audit",
            subtitle = if (activeDoshaCount == 0) {
                if (isHi) "कोई अनिरस्त जन्म दोष नहीं · शुभ जन्म संरक्षण" else "No unmitigated birth dosha detected"
            } else {
                if (isHi) "$activeDoshaCount शांति योग्य जन्म दोष चिह्नित" else "$activeDoshaCount birth condition(s) flagged with Shanti"
            },
            expanded = showDoshaAudit,
            onToggleExpand = { showDoshaAudit = !showDoshaAudit },
            accentColor = if (activeDoshaCount == 0) vedic.auspicious else vedic.caution
        ) {
            bphs.birthDoshas.forEachIndexed { idx, d ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
                val accent = when {
                    !d.isPresent -> vedic.auspicious
                    d.isMitigated -> MaterialTheme.colorScheme.primary
                    else -> vedic.caution
                }
                val badge = when {
                    !d.isPresent -> if (isHi) "मुक्त" else "Clear"
                    d.isMitigated -> if (isHi) "परिहार युक्त" else "Mitigated"
                    else -> if (isHi) "शांति योग्य" else "Present"
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isHi) d.titleHi else d.titleEn, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    StatusPill(badge, accent, accent.copy(alpha = 0.14f))
                }
                Text(if (isHi) d.detailHi else d.detailEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (d.isPresent) {
                    Text(
                        text = (if (isHi) "शांति उपाय (${d.chapterCitation}): " else "Shanti (${d.chapterCitation}): ") + (if (isHi) d.remedyHi else d.remedyEn),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 2. Personalized BPHS Shanti Vidhi Remedies (Ch. 84–96)
        ExpandableInfoCard(
            title = if (isHi) "व्यक्तिगत वैदिक शांति विधान (मंत्र, जप एवं दान)" else "Personalized BPHS Shanti Vidhi (Mantras & Dana)",
            subtitle = if (isHi) "दशा स्वामी, कमजोर ग्रह एवं जन्म दोषों के आधार पर" else "Tailored to active Antardasha, weak planets & birth doshas",
            expanded = showShanti,
            onToggleExpand = { showShanti = !showShanti },
            accentColor = MaterialTheme.colorScheme.primary
        ) {
            bphs.shantiRemedies.forEachIndexed { idx, r ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isHi) r.targetHi else r.targetEn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                    StatusPill("${r.japaCount} ${if (isHi) "जप" else "Japa"}", vedic.auspicious, vedic.auspiciousContainer)
                }
                Text(if (isHi) r.reasonHi else r.reasonEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                Text(r.mantraDevanagari, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(r.mantraTranslit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isHi) "आराध्य: ${r.deityHi} · दान: ${r.charityHi} (${r.chapterCitation})"
                    else "Deity: ${r.deityEn} · Charity: ${r.charityEn} (${r.chapterCitation})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        // 3. Ayurdaya & Maraka Classical Study (Ch. 43–44) with Respectful Educational Framing
        bphs.ayurdaya?.let { ay ->
            ExpandableInfoCard(
                title = if (isHi) "आयुर्दाय एवं मारक अध्ययन (BPHS अ. 43–44)" else "Ayurdaya & Maraka Study (BPHS Ch. 43–44)",
                subtitle = if (isHi) ay.longevityClassHi else ay.longevityClassEn,
                expanded = showAyurdaya,
                onToggleExpand = { showAyurdaya = !showAyurdaya }
            ) {
                AtmosphericHeroCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) {
                    Text(
                        text = if (isHi) ay.educationalDisclaimerHi else ay.educationalDisclaimerEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TelemetryStatTile(if (isHi) "पिण्डायु" else "Pindayu", "${ay.pindayuYears}y", Modifier.weight(1f))
                    TelemetryStatTile(if (isHi) "निसर्गायु" else "Nisargayu", "${ay.nisargayuYears}y", Modifier.weight(1f))
                    TelemetryStatTile(if (isHi) "अंशायु" else "Amsayu", "${ay.amsayuYears}y", Modifier.weight(1f))
                    TelemetryStatTile("AV Ref", "${ay.ashtakavargaYears}y", Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(if (isHi) ay.marakaNoteHi else ay.marakaNoteEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // 4. Shapa (Previous-Birth Karmic Patterns — Ch. 83)
        ExpandableInfoCard(
            title = if (isHi) "पूर्वजन्म शाप विचार एवं शांति (BPHS अ. 83)" else "Shapa Karmic Patterns & Remedies (BPHS Ch. 83)",
            subtitle = if (isHi) "सर्प, पितृ, मातृ, भ्रातृ, मातुल एवं कलत्र शाप परीक्षण" else "Sarpa, Pitri, Matri, Bhratri, Matula & Kalatra audit",
            expanded = showShapa,
            onToggleExpand = { showShapa = !showShapa }
        ) {
            bphs.shapas.forEachIndexed { idx, s ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
                val accent = if (s.isPresent) vedic.caution else vedic.auspicious
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isHi) s.nameHi else s.nameEn, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    StatusPill(
                        if (s.isPresent) (if (isHi) "संकेत" else "Indicated") else (if (isHi) "मुक्त" else "Clear"),
                        accent,
                        accent.copy(alpha = 0.14f)
                    )
                }
                Text(if (isHi) s.reasonHi else s.reasonEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (s.isPresent) {
                    Text((if (isHi) "शांति: " else "Remedy: ") + (if (isHi) s.remedyHi else s.remedyEn), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // 5. Stri Jataka (Female Horoscopy — Ch. 80)
        bphs.striJataka?.let { sj ->
            ExpandableInfoCard(
                title = if (isHi) "स्त्री जातक एवं त्रिशांश फल (BPHS अ. 80)" else "Stri Jataka & Trimshamsha Analysis (BPHS Ch. 80)",
                subtitle = if (isHi) "लग्न D30: ${sj.lagnaTrimsamshaLordHi} · चन्द्र D30: ${sj.moonTrimsamshaLordHi}"
                else "Lagna D30: ${sj.lagnaTrimsamshaLordEn} · Moon D30: ${sj.moonTrimsamshaLordEn}",
                expanded = showStriJataka,
                onToggleExpand = { showStriJataka = !showStriJataka }
            ) {
                Text(if (isHi) sj.trimsamshaSummaryHi else sj.trimsamshaSummaryEn, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(4.dp))
                Text(if (isHi) sj.seventhEighthHarmonyHi else sj.seventhEighthHarmonyEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))
                val notes = if (isHi) sj.notableCombinationsHi else sj.notableCombinationsEn
                notes.forEach { line ->
                    Text("• $line", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // 6. Pancha Tattva & Triguna Temperament + Karakamsha / Upapada Phala (Ch. 76–77, 33)
        bphs.temperament?.let { temp ->
            ExpandableInfoCard(
                title = if (isHi) "पञ्चतत्त्व, त्रिगुण एवं कारकांश फल (BPHS अ. 33, 76–77)" else "Temperament, Triguna & Karakamsha Phala",
                subtitle = if (isHi) "${temp.dominantElementHi} · ${temp.dominantGunaHi}" else "${temp.dominantElementEn} · ${temp.dominantGunaEn}",
                expanded = showTemperament,
                onToggleExpand = { showTemperament = !showTemperament }
            ) {
                Text(if (isHi) temp.temperamentSummaryHi else temp.temperamentSummaryEn, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(6.dp))
                Text(if (isHi) temp.karakamshaPhalaHi else temp.karakamshaPhalaEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(if (isHi) temp.upapadaPhalaHi else temp.upapadaPhalaEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
        }

        // 7. Phase 8: Harana Ayurdaya, Samudrika Shastra, Shanti Vidhi Protocols & Interactive Nashta Jataka Wizard
        BphsHaranaSamudrikaAndShantiVidhiCards(
            report = report,
            birthCircumstances = birthCircumstances,
            shantiVidhiProtocols = shantiVidhiProtocols,
            nashtaJatakaResult = nashtaJatakaResult,
            onUpdateCircumstances = onUpdateCircumstances,
            onRunInteractiveNashtaJataka = onRunInteractiveNashtaJataka
        )

        // 8. Phase 10: Ch. 32 Devata Guidance, Ch. 9–10 Balarishta / Arishta Bhanga, Ch. 80–83 D30 Stri Jataka & Ch. 78 Steps
        BphsDevataBalarishtaAndD30Card(report = report, lang = lang)
    }
}
