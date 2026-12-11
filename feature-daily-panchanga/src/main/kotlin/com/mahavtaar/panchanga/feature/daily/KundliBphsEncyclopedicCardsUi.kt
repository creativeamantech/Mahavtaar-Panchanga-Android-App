package com.mahavtaar.panchanga.feature.daily

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.KundliReport
import com.mahavtaar.panchanga.ui.components.PanchangaCard
import com.mahavtaar.panchanga.ui.components.SectionHeader
import com.mahavtaar.panchanga.ui.localization.VedicLocalizer
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors

/**
 * Phases 9 & 10 Encyclopedic UI Cards:
 * - Ch. 1–4 Chart Swarupa, Lagna & 108 Nakshatra-Pada, 108 Planet-in-House & Yogini/Chara Phala
 * - Ch. 6–7 Vaisheshikamsa Ladder, Graha Yuddha, 64th Navamsha & 22nd Drekkana (+ Drekkana Limbs)
 * - Ch. 32 Devata Guidance (Ishta/Palana/Guru/Dharma), Ch. 9–10 Balarishta/Arishta Bhanga, Ch. 80–83 D30 Stri Jataka & Ch. 78 Steps
 */

@Composable
fun BphsVaisheshikamsaAndSensitiveCard(
    report: KundliReport,
    lang: AppLanguage
) {
    val enc = report.bphs?.extended?.encyclopedic ?: return
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current

    PanchangaCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = if (isHi) "वैशेषिकांश, ग्रह युद्ध व 64वाँ नवांश / 22वाँ द्रेष्काण" else "Vaisheshikamsa, Graha Yuddha & 64D9 / 22D3"
        )
        Spacer(modifier = Modifier.height(6.dp))

        // Graha Yuddha (Planetary War)
        if (enc.grahaYuddhaEvents.isNotEmpty()) {
            enc.grahaYuddhaEvents.forEach { war ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = vedic.caution.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (isHi) "ग्रह युद्ध (अ. 3): ${war.planetAHi} बनाम ${war.planetBHi} — विजयी: ${war.victorHi}"
                            else "Graha Yuddha (Ch. 3): ${war.planetAEn} vs ${war.planetBEn} — Victor: ${war.victorEn}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = vedic.caution
                        )
                        Text(text = if (isHi) war.effectHi else war.effectEn, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            Text(
                text = if (isHi) "ग्रह युद्ध (BPHS अ. 3): कुंडली में कोई दो तारा-ग्रह 1° के भीतर युद्धरत नहीं हैं।"
                else "Graha Yuddha (Ch. 3): No planetary war (<1° orb among Mars–Saturn) in this chart.",
                style = MaterialTheme.typography.bodySmall,
                color = vedic.auspicious
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (isHi) "षोडशवर्ग वैशेषिकांश बल (अ. 6–7)" else "Shodashavarga Vaisheshikamsa Ladder (Ch. 6–7)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(6.dp))
        enc.vaisheshikamsas.forEach { v ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${if (isHi) v.nameHi else v.nameEn} · ${if (isHi) v.titleHi else v.titleEn}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (v.shodashavargaCount >= 4) vedic.auspicious else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isHi) v.effectHi else v.effectEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "D10:${v.dashavargaCount} · D16:${v.shodashavargaCount}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // 64th Navamsha & 22nd Drekkana
        enc.sensitiveVargaPoints?.let { sp ->
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isHi) "22वाँ (खर) द्रेष्काण एवं 64वाँ नवांश" else "22nd Drekkana (Khara) & 64th Navamsha",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isHi) "• 22वाँ द्रेष्काण (लग्न): ${VedicLocalizer.rasiNameByZeroIndex(sp.kharaDrekkana22SignFromLagna, lang)} (स्वामी: ${sp.kharaDrekkana22LordHi})\n• 64वाँ नवांश (लग्न): ${VedicLocalizer.rasiNameByZeroIndex(sp.navamsha64SignFromLagna, lang)} (स्वामी: ${sp.navamsha64LordHi})"
                else "• 22nd Drekkana (Lagna): ${VedicLocalizer.rasiNameByZeroIndex(sp.kharaDrekkana22SignFromLagna, lang)} (Lord: ${sp.kharaDrekkana22LordEn})\n• 64th Navamsha (Lagna): ${VedicLocalizer.rasiNameByZeroIndex(sp.navamsha64SignFromLagna, lang)} (Lord: ${sp.navamsha64LordEn})",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isHi) sp.drekkanaLimbMapHi else sp.drekkanaLimbMapEn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (sp.hasActiveTransitHit) vedic.inauspicious.copy(alpha = 0.13f) else vedic.auspicious.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isHi) sp.liveTransitAlertHi else sp.liveTransitAlertEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (sp.hasActiveTransitHit) vedic.inauspicious else vedic.auspicious,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }
    }
}

@Composable
fun BphsSwarupaPlanetHouseAndPadaCard(
    report: KundliReport,
    lang: AppLanguage
) {
    val enc = report.bphs?.extended?.encyclopedic ?: return
    val isHi = lang == AppLanguage.HINDI
    var showAllPlanetHouses by remember { mutableStateOf(false) }

    PanchangaCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = if (isHi) "अध्याय 1–4 स्वरूप, लग्न-चरण व ग्रह-भाव फल" else "Ch. 1–4 Chart Swarupa, Lagna-Pada & 108 Planet-House"
        )
        Spacer(modifier = Modifier.height(6.dp))

        enc.chartSwarupa?.let { sw ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = if (isHi) "लग्नेश अवतार (अ. 2): ${sw.lagnaAvatarHi}" else "Lagna Lord Avatar (Ch. 2): ${sw.lagnaAvatarEn}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isHi) "आत्मकारक अवतार: ${sw.atmakarakaAvatarHi}" else "Atmakaraka Avatar: ${sw.atmakarakaAvatarEn}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = if (isHi) "लग्न राशि स्वरूप (अ. 4): ${sw.lagnaRashiNatureHi}" else "Lagna Rashi Swarupa (Ch. 4): ${sw.lagnaRashiNatureEn}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    sw.traits.forEach { t ->
                        Text(
                            text = "• ${if (isHi) t.labelHi else t.labelEn}: ${if (isHi) t.valueHi else t.valueEn}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        enc.lagnaAndPadaProfile?.let { lp ->
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (isHi) "लग्न एवं नक्षत्र-चरण व्यक्तित्व" else "Lagna & 108 Nakshatra-Pada Profile",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(text = if (isHi) lp.lagnaSummaryHi else lp.lagnaSummaryEn, style = MaterialTheme.typography.bodySmall)
            Text(
                text = if (isHi) "प्रमुख सामर्थ्य: ${lp.lagnaStrengthsHi}" else "Key Strengths: ${lp.lagnaStrengthsEn}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(text = if (isHi) lp.padaCharacterHi else lp.padaCharacterEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        enc.yoginiAndCharaPhala?.let { yc ->
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isHi) "योगिनी (64 जोड़ी) एवं चर राशि दशा फल" else "Active Yogini (64-Pair) & Chara Rashi Dasha Phala",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(text = if (isHi) yc.yoginiEffectHi else yc.yoginiEffectEn, style = MaterialTheme.typography.bodySmall)
            Text(text = if (isHi) yc.charaEffectHi else yc.charaEffectEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { showAllPlanetHouses = !showAllPlanetHouses }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isHi) "नवग्रह भाव-फल (108 शास्त्रीय नियम — ${enc.planetInHousePhalas.size})"
                else "Planet-in-House Classical Readings (9 Planets)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                imageVector = if (showAllPlanetHouses) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
        AnimatedVisibility(visible = showAllPlanetHouses) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                enc.planetInHousePhalas.forEach { ph ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${if (isHi) ph.headlineHi else ph.headlineEn} · ${VedicLocalizer.rasiShortByZeroIndex(ph.signIndex, lang)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(text = if (isHi) ph.effectHi else ph.effectEn, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BphsDevataBalarishtaAndD30Card(
    report: KundliReport,
    lang: AppLanguage
) {
    val enc = report.bphs?.extended?.encyclopedic ?: return
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Ch. 32 Ishta, Palana, Guru & Dharma Devata Card
        if (enc.devataGuidance.isNotEmpty()) {
            PanchangaCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = if (isHi) "इष्ट, पालन, गुरु व धर्म देवता (BPHS अ. 32–33)" else "Ishta, Palana, Guru & Dharma Devata (Ch. 32–33)"
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    enc.devataGuidance.forEach { d ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "${if (isHi) d.roleHi else d.roleEn}: ${if (isHi) d.deityHi else d.deityEn}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isHi) d.basisHi else d.basisEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = d.mantraDevanagari,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = vedic.auspicious
                                )
                                Text(text = if (isHi) d.benefitHi else d.benefitEn, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        // 2. Ch. 9–10 Balarishta & Arishta Bhanga Matrix
        enc.balarishtaAudit?.let { bal ->
            PanchangaCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = if (isHi) "बालारिष्ट एवं अरिष्ट-भंग रक्षा परीक्षण (अ. 9–10)" else "Balarishta & Arishta Bhanga Audit (Ch. 9–10)"
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isHi) bal.summaryHi else bal.summaryEn,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (bal.netProtected) vedic.auspicious else vedic.caution
                )
                Spacer(modifier = Modifier.height(6.dp))
                bal.items.filter { it.isTriggered }.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (item.isBhanga) vedic.auspicious.copy(alpha = 0.12f) else vedic.caution.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = "${if (isHi) item.titleHi else item.titleEn} (${item.chapterCitation})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (item.isBhanga) vedic.auspicious else vedic.caution
                            )
                            Text(text = if (isHi) item.detailHi else item.detailEn, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isHi) bal.educationalNoteHi else bal.educationalNoteEn,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 3. Ch. 80–83 D30 Stri Jataka & Ch. 78 Full Nashta Jataka Reconstruction Steps
        enc.striJatakaD30?.let { d30 ->
            PanchangaCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = if (isHi) "त्रिंशांश (D30) एवं स्त्री जातक संश्लेषण (अ. 80–83)" else "Trimsamsha (D30) & Stri Jataka Synthesis (Ch. 80–83)"
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isHi) "लग्न D30 स्वामी: ${d30.lagnaD30LordHi} · चन्द्र D30 स्वामी: ${d30.moonD30LordHi}"
                    else "Lagna D30 Lord: ${d30.lagnaD30LordEn} · Moon D30 Lord: ${d30.moonD30LordEn}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = if (isHi) d30.trimsamshaThemeHi else d30.trimsamshaThemeEn, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(3.dp))
                Text(text = if (isHi) d30.seventhAndEighthNoteHi else d30.seventhAndEighthNoteEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = if (isHi) d30.empoweringGuidanceHi else d30.empoweringGuidanceEn, style = MaterialTheme.typography.labelSmall, color = vedic.auspicious)

                enc.nashtaJatakaFullSteps?.let { nj ->
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isHi) "अध्याय 78 नष्ट जातक — अयन, ऋतु, मास व तिथि व्युत्पत्ति" else "Ch. 78 Nashta Jataka — Ayana, Ritu, Masa & Tithi Derivation",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isHi) "${nj.ayanaHi} · ${nj.rituHi} · ${nj.masaHi} · ${nj.pakshaHi} · तिथि ${nj.tithiNumber} · नक्षत्र #${nj.nakshatraNumber}"
                        else "${nj.ayanaEn} · ${nj.rituEn} · ${nj.masaEn} · ${nj.pakshaEn} · Tithi ${nj.tithiNumber} · Nakshatra #${nj.nakshatraNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isHi) nj.methodNoteHi else nj.methodNoteEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
