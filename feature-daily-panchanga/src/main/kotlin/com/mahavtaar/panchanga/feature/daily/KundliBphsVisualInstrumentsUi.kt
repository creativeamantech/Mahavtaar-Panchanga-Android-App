package com.mahavtaar.panchanga.feature.daily

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.KundliReport
import com.mahavtaar.panchanga.domain.model.MonthlyKakshyaDay
import com.mahavtaar.panchanga.ui.components.PanchangaCard
import com.mahavtaar.panchanga.ui.components.SectionHeader
import com.mahavtaar.panchanga.ui.localization.VedicLocalizer
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Phase 11 Interactive Astrological Visual Instruments:
 * 1. Bhava Chalit (Sripati) Visual Chart with Shift Badges + Interactive Dual Natal-Transit Wheel
 * 2. Kalachakra Deha–Jeeva & Gati Jump Visualizer (Mandooka, Simhavalokana, Markata)
 * 3. Step-by-Step Ashtakavarga Trikona & Ekadhipatya Shodhana Table (7 Planets + Lagna 8th BAV) + Monthly Kakshya Calendar
 */

@Composable
fun BphsChalitAndDualWheelCard(
    report: KundliReport,
    chartStyle: KundliChartStyle,
    transitDate: LocalDate,
    lang: AppLanguage
) {
    val enc = report.bphs?.extended?.encyclopedic ?: return
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    var visualMode by remember { mutableIntStateOf(0) } // 0=Bhava Chalit, 1=Dual Natal-Transit Wheel
    var selectedTransitPlanetId by remember { mutableStateOf(enc.dualWheelTransits.firstOrNull()?.transitPlanetId ?: "saturn") }

    PanchangaCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = if (isHi) "भाव चलित एवं द्वैध गोचर चक्र (BPHS)" else "Bhava Chalit & Dual Natal-Transit Wheel",
            subtitle = if (isHi) "श्रीपति भाव चलित परिवर्तन तथा चयनित तिथि ($transitDate) का सजीव गोचर चक्र।"
            else "Sripati Bhava Chalit cusp shifts and live concentric Gochar wheel synced to $transitDate."
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = visualMode == 0,
                onClick = { visualMode = 0 },
                label = { Text(if (isHi) "भाव चलित (श्रीपति)" else "Bhava Chalit") },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("visual_mode_chalit")
            )
            FilterChip(
                selected = visualMode == 1,
                onClick = { visualMode = 1 },
                label = { Text(if (isHi) "द्वैध गोचर चक्र" else "Dual Transit Wheel") },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("visual_mode_dual_wheel")
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (visualMode == 0) {
            // Map each planet to its Sripati Bhava Chalit house sign (relative to Lagna)
            val chalitSignOverride = report.planets.associate { p ->
                val chHouse = enc.chalitShifts.firstOrNull { it.planetId == p.id }?.houseChalit ?: p.houseD1
                p.id to ((report.lagnaSignIndex + chHouse - 1) % 12)
            }
            KundliChartCanvas(
                lagnaSignIndex = report.lagnaSignIndex,
                planets = report.planets,
                planetSignsOverride = chalitSignOverride,
                chartStyle = chartStyle,
                centerTitle = if (isHi) "चलित" else "Chalit"
            )
            Spacer(modifier = Modifier.height(10.dp))
            val shiftedList = enc.chalitShifts.filter { it.shifted }
            if (shiftedList.isEmpty()) {
                Text(
                    text = if (isHi) "सभी 9 ग्रह राशि (D1) व श्रीपति भाव चलित में एक ही भाव में स्थित हैं।"
                    else "All 9 planets remain in the same house between Rashi (D1) and Sripati Bhava Chalit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = vedic.auspicious
                )
            } else {
                Text(
                    text = if (isHi) "भाव परिवर्तन करने वाले ग्रह (${shiftedList.size}):" else "Planets Shifting Houses (${shiftedList.size}):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = vedic.caution
                )
                Spacer(modifier = Modifier.height(4.dp))
                shiftedList.forEach { sh ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = vedic.caution.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "${if (isHi) sh.nameHi else sh.nameEn}: H${sh.houseD1} -> H${sh.houseChalit}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = vedic.caution
                            )
                            Text(
                                text = if (isHi) sh.shiftNoteHi else sh.shiftNoteEn,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        } else {
            // Interactive Concentric Dual Natal-Transit Wheel Canvas
            val primaryColor = MaterialTheme.colorScheme.primary
            val onSurface = MaterialTheme.colorScheme.onSurface
            val outline = MaterialTheme.colorScheme.outlineVariant
            val auspicious = vedic.auspicious
            val caution = vedic.caution
            val inauspicious = vedic.inauspicious
            val selectedTransit = enc.dualWheelTransits.firstOrNull { it.transitPlanetId == selectedTransitPlanetId }
                ?: enc.dualWheelTransits.firstOrNull()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outerR = size.minDimension * 0.46f
                    val midR = size.minDimension * 0.31f
                    val innerR = size.minDimension * 0.15f

                    drawCircle(color = primaryColor.copy(alpha = 0.06f), radius = outerR, center = Offset(cx, cy))
                    drawCircle(color = outline, radius = outerR, center = Offset(cx, cy), style = Stroke(width = 2.2f))
                    drawCircle(color = primaryColor.copy(alpha = 0.7f), radius = midR, center = Offset(cx, cy), style = Stroke(width = 2.2f))
                    drawCircle(color = outline, radius = innerR, center = Offset(cx, cy), style = Stroke(width = 1.6f))

                    // 12 radial zodiac spokes anchored at Lagna on top (-90 deg)
                    for (i in 0 until 12) {
                        val angle = (-90.0 + i * 30.0) * PI / 180.0
                        val x1 = cx + (innerR * cos(angle)).toFloat()
                        val y1 = cy + (innerR * sin(angle)).toFloat()
                        val x2 = cx + (outerR * cos(angle)).toFloat()
                        val y2 = cy + (outerR * sin(angle)).toFloat()
                        drawLine(color = outline.copy(alpha = 0.65f), start = Offset(x1, y1), end = Offset(x2, y2), strokeWidth = 1.2f)

                        // Sign number / short label near mid circle
                        val midAng = (-75.0 + i * 30.0) * PI / 180.0
                        val signIdx = (report.lagnaSignIndex + i) % 12
                        val tx = cx + ((innerR + midR) * 0.45f * cos(midAng)).toFloat()
                        val ty = cy + ((innerR + midR) * 0.45f * sin(midAng)).toFloat()
                        drawContext.canvas.nativeCanvas.drawText(
                            "${signIdx + 1}",
                            tx - 8f,
                            ty + 5f,
                            android.graphics.Paint().apply {
                                color = onSurface.copy(alpha = 0.65f).toArgb()
                                textSize = size.minDimension * 0.028f
                                isAntiAlias = true
                            }
                        )
                    }

                    // Plot Natal planets in inner ring
                    report.planets.groupBy { it.signIndex }.forEach { (signIdx, list) ->
                        val hOffset = (signIdx - report.lagnaSignIndex + 12) % 12
                        list.forEachIndexed { idx, p ->
                            val ang = (-82.0 + hOffset * 30.0 + idx * 6.5) * PI / 180.0
                            val px = cx + (midR * 0.80f * cos(ang)).toFloat()
                            val py = cy + (midR * 0.80f * sin(ang)).toFloat()
                            drawCircle(color = primaryColor, radius = 5f, center = Offset(px, py))
                            drawContext.canvas.nativeCanvas.drawText(
                                p.id.take(2).replaceFirstChar { it.uppercase() },
                                px - 10f,
                                py - 7f,
                                android.graphics.Paint().apply {
                                    color = primaryColor.toArgb()
                                    textSize = size.minDimension * 0.029f
                                    isFakeBoldText = true
                                    isAntiAlias = true
                                }
                            )
                        }
                    }

                    // Plot Live Transit planets in outer ring
                    enc.dualWheelTransits.groupBy { it.transitSignIndex }.forEach { (signIdx, list) ->
                        val hOffset = (signIdx - report.lagnaSignIndex + 12) % 12
                        list.forEachIndexed { idx, tr ->
                            val ang = (-82.0 + hOffset * 30.0 + idx * 6.5) * PI / 180.0
                            val tx = cx + ((midR + outerR) * 0.50f * cos(ang)).toFloat()
                            val ty = cy + ((midR + outerR) * 0.50f * sin(ang)).toFloat()
                            val dotColor = when {
                                tr.hits64Navamsha || tr.hits22Drekkana -> inauspicious
                                tr.kakshyaHasBindu -> auspicious
                                else -> caution
                            }
                            val isSel = tr.transitPlanetId == selectedTransit?.transitPlanetId
                            drawCircle(color = dotColor, radius = if (isSel) 8f else 5.5f, center = Offset(tx, ty))
                            drawContext.canvas.nativeCanvas.drawText(
                                tr.transitPlanetId.take(2).replaceFirstChar { it.uppercase() },
                                tx - 10f,
                                ty - 8f,
                                android.graphics.Paint().apply {
                                    color = dotColor.toArgb()
                                    textSize = size.minDimension * 0.03f
                                    isFakeBoldText = isSel
                                    isAntiAlias = true
                                }
                            )
                            // Draw aspect line to natal planets for selected transit planet
                            if (isSel) {
                                report.planets.filter { it.nameEn in tr.aspectedNatalPlanetsEn }.forEach { np ->
                                    val npOff = (np.signIndex - report.lagnaSignIndex + 12) % 12
                                    val nAng = (-75.0 + npOff * 30.0) * PI / 180.0
                                    val nx = cx + (midR * 0.78f * cos(nAng)).toFloat()
                                    val ny = cy + (midR * 0.78f * sin(nAng)).toFloat()
                                    drawLine(
                                        color = dotColor.copy(alpha = 0.55f),
                                        start = Offset(tx, ty),
                                        end = Offset(nx, ny),
                                        strokeWidth = 2.2f,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }

                    // Center label
                    drawContext.canvas.nativeCanvas.drawText(
                        if (isHi) "लग्न / गोचर" else "Natal / Gochar",
                        cx - size.minDimension * 0.085f,
                        cy + 5f,
                        android.graphics.Paint().apply {
                            color = onSurface.toArgb()
                            textSize = size.minDimension * 0.027f
                            isFakeBoldText = true
                            isAntiAlias = true
                        }
                    )
                }
            }

            // Selectable transit planet chips
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                enc.dualWheelTransits.forEach { tr ->
                    FilterChip(
                        selected = tr.transitPlanetId == selectedTransit?.transitPlanetId,
                        onClick = { selectedTransitPlanetId = tr.transitPlanetId },
                        label = { Text(if (isHi) tr.transitNameHi else tr.transitNameEn) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            selectedTransit?.let { tr ->
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${if (isHi) tr.transitNameHi else tr.transitNameEn} · ${VedicLocalizer.rasiNameByZeroIndex(tr.transitSignIndex, lang)} (H${tr.houseFromLagna} Lagna · H${tr.houseFromMoon} Moon)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isHi) "कक्ष्या स्वामी: ${tr.kakshyaLordHi} (${if (tr.kakshyaHasBindu) "बिन्दु प्राप्त — शुभ" else "शून्य बिन्दु — मध्यम"})"
                            else "Kakshya Lord: ${tr.kakshyaLordEn} (${if (tr.kakshyaHasBindu) "Bindu Present — Auspicious" else "No Bindu — Moderate"})",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (tr.kakshyaHasBindu) vedic.auspicious else vedic.caution
                        )
                        if (tr.aspectedNatalPlanetsEn.isNotEmpty()) {
                            Text(
                                text = (if (isHi) "दृष्टि संपर्क (जन्म ग्रह): " else "Aspects Natal Planets: ") + tr.aspectedNatalPlanetsEn.joinToString(", "),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (tr.hits64Navamsha || tr.hits22Drekkana) {
                            Text(
                                text = if (isHi) "संवेदनशील बिंदु: 64वें नवांश / 22वें द्रेष्काण राशि पर गोचर सक्रिय!"
                                else "Sensitive Checkpoint: Transiting your 64th Navamsha / 22nd Drekkana sign!",
                                style = MaterialTheme.typography.labelMedium,
                                color = vedic.inauspicious,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BphsKalachakraGatiVisualizerCard(
    report: KundliReport,
    lang: AppLanguage
) {
    val gati = report.bphs?.extended?.encyclopedic?.kalachakraGati ?: return
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    var selectedStepIdx by remember(gati) {
        mutableIntStateOf(gati.steps.indexOfFirst { it.isCurrent }.coerceAtLeast(0))
    }

    PanchangaCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = if (isHi) "कालचक्र देह–जीव एवं गति दृश्य (अ. 49)" else "Kalachakra Deha–Jeeva & Gati Jump Visualizer",
            subtitle = "${if (isHi) gati.directionLabelHi else gati.directionLabelEn} · " +
                "${if (isHi) "देह" else "Deha"}: ${VedicLocalizer.rasiShortByZeroIndex(gati.dehaSignIndex, lang)} · " +
                "${if (isHi) "जीव" else "Jeeva"}: ${VedicLocalizer.rasiShortByZeroIndex(gati.jeevaSignIndex, lang)}"
        )
        Spacer(modifier = Modifier.height(8.dp))

        val primaryColor = MaterialTheme.colorScheme.primary
        val outline = MaterialTheme.colorScheme.outlineVariant
        val onSurface = MaterialTheme.colorScheme.onSurface
        val auspicious = vedic.auspicious
        val caution = vedic.caution
        val inauspicious = vedic.inauspicious

        Box(modifier = Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(220.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val ringR = size.minDimension * 0.40f
                drawCircle(color = outline.copy(alpha = 0.5f), radius = ringR, center = Offset(cx, cy), style = Stroke(1.8f))

                fun signPoint(signIdx: Int): Offset {
                    val ang = (-90.0 + signIdx * 30.0) * PI / 180.0
                    return Offset(cx + (ringR * cos(ang)).toFloat(), cy + (ringR * sin(ang)).toFloat())
                }

                // Draw Gati transition arcs
                for (i in 1 until gati.steps.size) {
                    val prev = signPoint(gati.steps[i - 1].signIndex)
                    val cur = signPoint(gati.steps[i].signIndex)
                    val step = gati.steps[i]
                    val arcColor = when (step.gatiType) {
                        "SIMHAVALOKANA" -> primaryColor
                        "MANDOOKA" -> caution
                        "MARKATA" -> inauspicious
                        else -> outline
                    }
                    val strokeW = if (i == selectedStepIdx) 4.5f else if (step.gatiType != "NORMAL") 2.6f else 1.2f
                    val path = Path().apply {
                        moveTo(prev.x, prev.y)
                        quadraticTo(cx, cy, cur.x, cur.y)
                    }
                    drawPath(path = path, color = arcColor.copy(alpha = if (i == selectedStepIdx) 0.95f else 0.45f), style = Stroke(width = strokeW, cap = StrokeCap.Round))
                }

                // Draw 12 zodiac nodes
                for (s in 0..11) {
                    val pt = signPoint(s)
                    val isDeha = s == gati.dehaSignIndex
                    val isJeeva = s == gati.jeevaSignIndex
                    val isSel = gati.steps.getOrNull(selectedStepIdx)?.signIndex == s
                    val nodeColor = when {
                        isDeha -> caution
                        isJeeva -> auspicious
                        isSel -> primaryColor
                        else -> outline
                    }
                    drawCircle(color = nodeColor.copy(alpha = if (isDeha || isJeeva || isSel) 0.95f else 0.35f), radius = if (isDeha || isJeeva || isSel) 11f else 7f, center = pt)
                    drawContext.canvas.nativeCanvas.drawText(
                        "${s + 1}",
                        pt.x - 6f,
                        pt.y + 4f,
                        android.graphics.Paint().apply {
                            color = if (isDeha || isJeeva || isSel) android.graphics.Color.WHITE else onSurface.toArgb()
                            textSize = 20f
                            isFakeBoldText = true
                            isAntiAlias = true
                        }
                    )
                }
            }
        }

        // Tappable Gati step pills
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            gati.steps.forEachIndexed { idx, step ->
                val jumpTag = when (step.gatiType) {
                    "SIMHAVALOKANA" -> "⚡"
                    "MANDOOKA" -> "↷"
                    "MARKATA" -> "↺"
                    else -> ""
                }
                FilterChip(
                    selected = idx == selectedStepIdx,
                    onClick = { selectedStepIdx = idx },
                    label = {
                        Text("${step.stepIndex}. ${VedicLocalizer.rasiShortByZeroIndex(step.signIndex, lang)} (${step.years}y)$jumpTag")
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        gati.steps.getOrNull(selectedStepIdx)?.let { st ->
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "${VedicLocalizer.rasiNameByZeroIndex(st.signIndex, lang)} · ${if (isHi) st.gatiLabelHi else st.gatiLabelEn}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(text = if (isHi) st.gatiEffectHi else st.gatiEffectEn, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isHi) "• देह: ${gati.dehaGuidanceHi}\n• जीव: ${gati.jeevaGuidanceHi}"
            else "• Deha: ${gati.dehaGuidanceEn}\n• Jeeva: ${gati.jeevaGuidanceEn}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun BphsShodhanaAndKakshyaCalendarCard(
    report: KundliReport,
    monthlyCalendar: List<MonthlyKakshyaDay>,
    calendarYear: Int,
    calendarMonth: Int,
    onStepCalendarMonth: (Int) -> Unit,
    lang: AppLanguage
) {
    val enc = report.bphs?.extended?.encyclopedic ?: return
    if (enc.shodhanaTables.isEmpty()) return
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    var selectedEntity by remember { mutableStateOf(enc.shodhanaTables.first().entityId) }
    val activeTable = enc.shodhanaTables.firstOrNull { it.entityId == selectedEntity } ?: enc.shodhanaTables.first()

    PanchangaCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = if (isHi) "त्रिकोण-एकाधिपत्य शोधन एवं लग्न अष्टकवर्ग" else "Trikona & Ekadhipatya Shodhana + Lagna BAV",
            subtitle = if (isHi) "सप्तग्रह व अष्टम लग्न BAV (49 बिन्दु) का चरणबद्ध शोधन और शोध्य पिण्ड व्युत्पत्ति।"
            else "Step-by-step Raw -> Trikona -> Ekadhipatya reduction & Shodhya Pinda across 7 planets + 8th Lagna BAV (49 bindus)."
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            enc.shodhanaTables.forEach { tbl ->
                FilterChip(
                    selected = tbl.entityId == activeTable.entityId,
                    onClick = { selectedEntity = tbl.entityId },
                    label = { Text(if (isHi) tbl.nameHi else tbl.nameEn) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        // Compact scrollable 12-sign derivation table
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ShodhanaRow(
                label = if (isHi) "राशि" else "Sign",
                values = (0..11).map { VedicLocalizer.rasiShortByZeroIndex(it, lang).take(3) },
                isHeader = true
            )
            ShodhanaRow(
                label = if (isHi) "मूल BAV" else "Raw BAV",
                values = activeTable.rawBindus.map { "$it" }
            )
            ShodhanaRow(
                label = if (isHi) "त्रिकोण" else "Trikona",
                values = activeTable.afterTrikona.map { "$it" }
            )
            ShodhanaRow(
                label = if (isHi) "एकाधि." else "Ekadhip.",
                values = activeTable.afterEkadhipatya.map { "$it" },
                highlightColor = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "${if (isHi) "राशि पिण्ड" else "Rashi Pinda"}: ${activeTable.rashiPinda}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
            )
            Text(
                text = "${if (isHi) "ग्रह पिण्ड" else "Graha Pinda"}: ${activeTable.grahaPinda}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
            )
            Text(
                text = "${if (isHi) "शोध्य पिण्ड" else "Shodhya"}: ${activeTable.shodhyaPinda}",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Monthly Kakshya Transit Calendar
        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = if (isHi) "मासिक कक्ष्या गोचर पञ्चाङ्ग ($calendarMonth/$calendarYear)"
                    else "Monthly Kakshya Calendar ($calendarMonth/$calendarYear)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onStepCalendarMonth(-1) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("‹") }
                OutlinedButton(
                    onClick = { onStepCalendarMonth(1) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("›") }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        if (monthlyCalendar.isNotEmpty()) {
            val rows = monthlyCalendar.chunked(7)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                rows.forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        week.forEach { day ->
                            val bg = when (day.tier) {
                                "AUSPICIOUS" -> vedic.auspicious.copy(alpha = 0.16f)
                                "CAUTION" -> vedic.inauspicious.copy(alpha = 0.14f)
                                else -> vedic.caution.copy(alpha = 0.14f)
                            }
                            val fg = when (day.tier) {
                                "AUSPICIOUS" -> vedic.auspicious
                                "CAUTION" -> vedic.inauspicious
                                else -> vedic.caution
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bg)
                                    .padding(vertical = 5.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${day.dayOfMonth}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = fg
                                )
                                Text(
                                    text = "${day.savBindus}${if (day.hasKakshyaBindu) "●" else "○"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        repeat(7 - week.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isHi) "● = चन्द्र कक्ष्या बिन्दु प्राप्त | संख्या = SAV बिन्दु (हरा: उत्तम, पीला: मध्यम, लाल: सावधानी)"
                else "● = Moon Kakshya Bindu Present | Number = SAV Score (Teal: Auspicious, Amber: Moderate, Rose: Caution)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ShodhanaRow(
    label: String,
    values: List<String>,
    isHeader: Boolean = false,
    highlightColor: Color? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isHeader || highlightColor != null) FontWeight.Bold else FontWeight.Medium,
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(64.dp)
        )
        values.forEach { v ->
            Text(
                text = v,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = if (isHeader || highlightColor != null) FontWeight.Bold else FontWeight.Normal,
                color = highlightColor ?: if (isHeader) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(30.dp)
            )
        }
    }
}
