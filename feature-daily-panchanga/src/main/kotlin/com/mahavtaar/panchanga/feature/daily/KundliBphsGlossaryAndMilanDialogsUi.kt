package com.mahavtaar.panchanga.feature.daily

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.BphsGlossaryEntry
import com.mahavtaar.panchanga.domain.model.BphsKundliMilanReport
import com.mahavtaar.panchanga.domain.model.KundliReport
import com.mahavtaar.panchanga.domain.model.SavedKundliChart
import com.mahavtaar.panchanga.ui.localization.VedicLocalizer
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors

/**
 * Phase 9 & Phase 12 Full-Screen Modals:
 * 1. Searchable Bilingual BPHS Glossary Dialog (Ch. 1–97 + Native Chart Swarupa)
 * 2. 2-Chart Vivaha Kundli Milan Studio (Saved Profiles -> 36-Guna + 3-Axis Manglik + D9/Upapada + 10Y Dasha Sandhi)
 */

@Composable
fun BphsGlossaryDialog(
    entries: List<BphsGlossaryEntry>,
    report: KundliReport?,
    lang: AppLanguage,
    onDismiss: () -> Unit
) {
    val isHi = lang == AppLanguage.HINDI
    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("ALL") }

    val filtered = remember(entries, query, selectedCat) {
        entries.filter { e ->
            val catOk = selectedCat == "ALL" || e.category == selectedCat
            val q = query.trim()
            val qOk = q.isEmpty() ||
                e.termEn.contains(q, ignoreCase = true) ||
                e.termHi.contains(q, ignoreCase = true) ||
                e.sanskritDevanagari.contains(q, ignoreCase = true) ||
                e.summaryEn.contains(q, ignoreCase = true) ||
                e.summaryHi.contains(q, ignoreCase = true)
            catOk && qOk
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.95f).heightIn(max = 720.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = if (isHi) "बृहत् पाराशर शास्त्र कोष (Glossary)" else "BPHS Classical Glossary",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(if (isHi) "शब्द खोजें (जैसे वैशेषिकांश, अर्गला, देह)..." else "Search terms (Vaisheshikamsa, Argala, Deha)...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bphs_glossary_search_input")
                )
                Spacer(modifier = Modifier.height(8.dp))

                val cats = listOf(
                    "ALL" to (if (isHi) "सभी" else "All"),
                    "AVATARS_GRAHAS" to (if (isHi) "अवतार व ग्रह" else "Avatars & Grahas"),
                    "RASHI_SWARUPA" to (if (isHi) "राशि स्वरूप" else "Rashi Swarupa"),
                    "VARGAS_SHADBALA" to (if (isHi) "वर्ग व बल" else "Vargas & Bala"),
                    "DASHAS_YOGAS" to (if (isHi) "दशा व योग" else "Dashas & Yogas")
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    cats.forEach { (key, label) ->
                        FilterChip(
                            selected = selectedCat == key,
                            onClick = { selectedCat = key },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    report?.bphs?.extended?.encyclopedic?.chartSwarupa?.let { sw ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (isHi) "आपकी कुण्डली का सार-स्वरूप (${report.input.name})" else "Your Chart's Swarupa (${report.input.name})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isHi) "अवतार: ${sw.lagnaAvatarHi} · लग्न: ${sw.lagnaRashiNatureHi}"
                                    else "Avatar: ${sw.lagnaAvatarEn} · Lagna: ${sw.lagnaRashiNatureEn}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    filtered.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${if (isHi) item.termHi else item.termEn} (${item.sanskritDevanagari})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = item.chapterCitation,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(text = if (isHi) item.summaryHi else item.summaryEn, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BphsKundliMilanStudioDialog(
    savedCharts: List<SavedKundliChart>,
    selectedGroomId: Long?,
    selectedBrideId: Long?,
    isComputing: Boolean,
    milanReport: BphsKundliMilanReport?,
    lang: AppLanguage,
    onSelectGroom: (Long) -> Unit,
    onSelectBride: (Long) -> Unit,
    onRunMatch: () -> Unit,
    onDismiss: () -> Unit
) {
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.96f).heightIn(max = 760.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Celebration, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = if (isHi) "BPHS 2-कुण्डली विवाह मिलान स्टूडियो" else "BPHS 2-Chart Kundli Milan Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (savedCharts.size < 2) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = vedic.caution.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isHi) "2-कुण्डली सटीक मिलान (अष्टकूट + 3-अक्ष मांगलिक + D9/उपपद + दशा सन्धि) हेतु कृपया कुण्डली स्क्रीन पर कम से कम 2 प्रोफ़ाइल सेव करें। अभी आप डेमो तुलना भी चला सकते हैं।"
                                else "Save at least 2 profiles in Kundli to compare any two family charts with full Ashtakoota, 3-Axis Manglik, D9/Upapada & Dasha Sandhi. You can still run a sample comparison against your current chart below.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (savedCharts.isNotEmpty()) {
                        Text(
                            text = if (isHi) "प्रथम कुण्डली (वर / Partner A):" else "Profile A (Groom / Partner 1):",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            savedCharts.forEach { c ->
                                FilterChip(
                                    selected = c.id == selectedGroomId,
                                    onClick = { onSelectGroom(c.id) },
                                    label = { Text("${c.input.name} (${VedicLocalizer.rasiShortByZeroIndex(c.moonSignIndex, lang)})") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        Text(
                            text = if (isHi) "द्वितीय कुण्डली (कन्या / Partner B):" else "Profile B (Bride / Partner 2):",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            savedCharts.forEach { c ->
                                FilterChip(
                                    selected = c.id == selectedBrideId,
                                    onClick = { onSelectBride(c.id) },
                                    label = { Text("${c.input.name} (${VedicLocalizer.rasiShortByZeroIndex(c.moonSignIndex, lang)})") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onRunMatch,
                        enabled = !isComputing,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("run_bphs_milan_button")
                    ) {
                        if (isComputing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(if (isHi) "पूर्ण BPHS विवाह मिलान गणना करें" else "Compute Full BPHS Vivaha Compatibility")
                    }

                    milanReport?.let { rep ->
                        // Radial Composite & 36-Guna Score Card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                val arcColor = when {
                                    rep.compositeScore >= 75 -> vedic.auspicious
                                    rep.compositeScore >= 55 -> vedic.caution
                                    else -> vedic.inauspicious
                                }
                                val track = MaterialTheme.colorScheme.outlineVariant
                                Box(modifier = Modifier.size(86.dp), contentAlignment = Alignment.Center) {
                                    Canvas(modifier = Modifier.size(84.dp)) {
                                        drawArc(
                                            color = track,
                                            startAngle = -90f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            style = Stroke(width = 10f, cap = StrokeCap.Round)
                                        )
                                        drawArc(
                                            color = arcColor,
                                            startAngle = -90f,
                                            sweepAngle = (rep.compositeScore / 100f) * 360f,
                                            useCenter = false,
                                            style = Stroke(width = 10f, cap = StrokeCap.Round)
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${rep.compositeScore}%",
                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Bold,
                                            color = arcColor
                                        )
                                        Text(
                                            text = "${rep.gunaMilan.totalScore}/36",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "${rep.groomName} × ${rep.brideName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isHi) rep.verdictHi else rep.verdictEn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = arcColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // 8 Kootas compact grid
                        Text(
                            text = if (isHi) "1. अष्टकूट गुण मिलान (${rep.gunaMilan.totalScore}/36)" else "1. Ashtakoota Guna Breakdown (${rep.gunaMilan.totalScore}/36)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        rep.gunaMilan.kootas.forEach { k ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${if (isHi) k.nameHi else k.nameEn}${if (k.isCancelled) " (Cancelled)" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${k.obtainedScore} / ${k.maxScore}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (k.isDosha) vedic.inauspicious else vedic.auspicious,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        // 3-Axis Manglik
                        val mg = rep.manglikAudit
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = if (mg.overallCompatible) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (mg.overallCompatible) vedic.auspicious else vedic.caution,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isHi) "2. त्रि-अक्ष मांगलिक परीक्षण (लग्न / चन्द्र / शुक्र)" else "2. 3-Axis Manglik Audit (Lagna / Moon / Venus)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(text = if (isHi) mg.summaryHi else mg.summaryEn, style = MaterialTheme.typography.bodySmall)

                        // D9 & Upapada Synastry + SAV
                        val syn = rep.d9UpapadaSynastry
                        Text(
                            text = if (isHi) "3. नवांश (D9), उपपद लग्न (UL) व परस्पर SAV संबल" else "3. D9 Navamsha, Upapada (UL) & Partner SAV Support",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(text = if (isHi) syn.summaryHi else syn.summaryEn, style = MaterialTheme.typography.bodySmall)

                        // 10-Year Dasha Sandhi Timeline
                        Text(
                            text = if (isHi) "4. आगामी 10-वर्षीय दशा सन्धि समन्वय" else "4. 10-Year Vimshottari Dasha Sandhi Synchronization",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        rep.dashaSandhiWindows.forEach { w ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${w.year}: ${w.groomDashaEn} × ${w.brideDashaEn}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = if (w.isSandhiOverlap) FontWeight.Bold else FontWeight.Normal,
                                    color = if (w.isSandhiOverlap) vedic.caution else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (w.isSandhiOverlap) (if (isHi) "द्वैध सन्धि" else "Dual Sandhi") else "✓",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (w.isSandhiOverlap) vedic.caution else vedic.auspicious
                                )
                            }
                        }

                        // Remedies
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = if (isHi) "5. अनुशंसित विवाह शान्ति उपाय" else "5. Recommended Vivaha Shanti Remedies",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        (if (isHi) rep.remediesHi else rep.remediesEn).forEach { r ->
                            Text(text = "• $r", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
