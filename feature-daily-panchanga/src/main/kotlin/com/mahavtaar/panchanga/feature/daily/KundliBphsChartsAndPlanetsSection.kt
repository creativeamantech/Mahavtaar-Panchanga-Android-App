package com.mahavtaar.panchanga.feature.daily

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.BphsCalculationConfig
import com.mahavtaar.panchanga.domain.model.BphsCharaKarakaScheme
import com.mahavtaar.panchanga.domain.model.BphsGulikaMode
import com.mahavtaar.panchanga.domain.model.BphsHouseSystem
import com.mahavtaar.panchanga.domain.model.CompoundFriendship
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.KundliReport
import com.mahavtaar.panchanga.domain.model.SudarshanaChakraState
import com.mahavtaar.panchanga.ui.components.ExpandableInfoCard
import com.mahavtaar.panchanga.ui.components.InspectorBottomSheetFrame
import com.mahavtaar.panchanga.ui.components.PanchangaCard
import com.mahavtaar.panchanga.ui.components.SectionHeader
import com.mahavtaar.panchanga.ui.components.StatusPill
import com.mahavtaar.panchanga.ui.localization.LocalAppLanguage
import com.mahavtaar.panchanga.ui.localization.VedicLocalizer
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * BPHS Calculation Settings Dialog (Sripati vs Whole Sign, Gulika Start vs End, 7 vs 8 Chara Karakas).
 */
@Composable
internal fun BphsCalculationSettingsDialog(
    config: BphsCalculationConfig,
    onUpdate: (BphsCalculationConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val isHi = LocalAppLanguage.current == AppLanguage.HINDI
    var localConfig by remember(config) { mutableStateOf(config) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { androidx.compose.material3.Icon(Icons.Rounded.Tune, contentDescription = null) },
        title = {
            Text(
                if (isHi) "बृहत् पाराशर गणना सेटिंग्स" else "BPHS Calculation Settings",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().testTag("bphs_settings_dialog"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isHi) "भाव पद्धति (House Cusp System)" else "House Cusp System",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = localConfig.houseSystem == BphsHouseSystem.SRIPATI,
                        onClick = { localConfig = localConfig.copy(houseSystem = BphsHouseSystem.SRIPATI) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("bphs_house_sripati")
                    ) { Text(if (isHi) "श्रीपति चलित" else "Sripati Chalit") }
                    SegmentedButton(
                        selected = localConfig.houseSystem == BphsHouseSystem.WHOLE_SIGN,
                        onClick = { localConfig = localConfig.copy(houseSystem = BphsHouseSystem.WHOLE_SIGN) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("bphs_house_whole")
                    ) { Text(if (isHi) "संपूर्ण राशि" else "Whole Sign") }
                }

                Text(
                    text = if (isHi) "गुलिक / मान्दि समय (Gulika Timing)" else "Gulika / Mandi Timing",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = localConfig.gulikaMode == BphsGulikaMode.SATURN_SEGMENT_START,
                        onClick = { localConfig = localConfig.copy(gulikaMode = BphsGulikaMode.SATURN_SEGMENT_START) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("bphs_gulika_start")
                    ) { Text(if (isHi) "शनि खंड आरंभ" else "Saturn Start") }
                    SegmentedButton(
                        selected = localConfig.gulikaMode == BphsGulikaMode.SATURN_SEGMENT_END,
                        onClick = { localConfig = localConfig.copy(gulikaMode = BphsGulikaMode.SATURN_SEGMENT_END) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("bphs_gulika_end")
                    ) { Text(if (isHi) "शनि खंड अंत" else "Saturn End") }
                }

                Text(
                    text = if (isHi) "जैमिनी चर कारक (Chara Karakas)" else "Jaimini Chara Karakas",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = localConfig.charaKarakaScheme == BphsCharaKarakaScheme.SEVEN_PLANETS,
                        onClick = { localConfig = localConfig.copy(charaKarakaScheme = BphsCharaKarakaScheme.SEVEN_PLANETS) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("bphs_karaka_7")
                    ) { Text(if (isHi) "7 ग्रह (पाराशर)" else "7 Planets") }
                    SegmentedButton(
                        selected = localConfig.charaKarakaScheme == BphsCharaKarakaScheme.EIGHT_PLANETS_WITH_RAHU,
                        onClick = { localConfig = localConfig.copy(charaKarakaScheme = BphsCharaKarakaScheme.EIGHT_PLANETS_WITH_RAHU) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("bphs_karaka_8")
                    ) { Text(if (isHi) "8 ग्रह (राहु सहित)" else "8 (+Rahu)") }
                }

                Text(
                    text = if (isHi) "डिफ़ॉल्ट: आर. संथानम बृहत् पाराशर होरा शास्त्र मानक (श्रीपति, शनि खंड आरंभ, 7 चर कारक)।"
                    else "Defaults follow strict R. Santhanam BPHS standards (Sripati Chalit, Saturn segment start, 7 Chara Karakas).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onUpdate(localConfig)
                    onDismiss()
                },
                modifier = Modifier.testTag("bphs_settings_apply")
            ) { Text(if (isHi) "लागू करें" else "Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isHi) "रद्द करें" else "Cancel") }
        }
    )
}

/**
 * BPHS Ch. 74: 3-Ring Concentric Sudarshana Chakra Canvas (Inner: Lagna, Middle: Chandra, Outer: Surya)
 * synced to the global selected date.
 */
@Composable
internal fun SudarshanaChakraCard(
    report: KundliReport,
    sudarshana: SudarshanaChakraState
) {
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val onSurfaceArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val highlightFill = vedic.auspicious.copy(alpha = 0.28f)

    PanchangaCard {
        SectionHeader(
            title = if (isHi) "सुदर्शन चक्र (BPHS अ. 74)" else "Sudarshana Chakra (BPHS Ch. 74)",
            subtitle = if (isHi) "वर्ष ${sudarshana.runningYear} · मास ${sudarshana.runningMonth} · दिन ${sudarshana.runningDay}"
            else "Year ${sudarshana.runningYear} · Month ${sudarshana.runningMonth} · Day ${sudarshana.runningDay}"
        )
        Spacer(modifier = Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(6.dp)
                .testTag("sudarshana_chakra_canvas")
        ) {
            val radius = min(size.width, size.height) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val rOuter = radius * 0.98f
            val rMid = radius * 0.72f
            val rInner = radius * 0.48f
            val rCore = radius * 0.24f

            val activeIdx = (sudarshana.runningYear - 1) % 12
            val startDeg = -105f + activeIdx * 30f
            drawArc(
                color = highlightFill,
                startAngle = startDeg,
                sweepAngle = 30f,
                useCenter = true,
                topLeft = Offset(center.x - rOuter, center.y - rOuter),
                size = Size(rOuter * 2f, rOuter * 2f)
            )

            // Concentric rings
            drawCircle(color = tertiaryColor, radius = rOuter, center = center, style = Stroke(width = 2.4f))
            drawCircle(color = secondaryColor, radius = rMid, center = center, style = Stroke(width = 2.0f))
            drawCircle(color = primaryColor, radius = rInner, center = center, style = Stroke(width = 2.0f))
            drawCircle(color = outlineColor, radius = rCore, center = center, style = Stroke(width = 1.5f))

            val paint = android.graphics.Paint().apply {
                isAntiAlias = true
                textAlign = android.graphics.Paint.Align.CENTER
                color = onSurfaceArgb
                textSize = radius * 0.095f
            }

            for (i in 0 until 12) {
                val boundaryRad = ((-105.0 + i * 30.0) * PI / 180.0).toFloat()
                drawLine(
                    color = outlineColor,
                    start = Offset(center.x + rCore * cos(boundaryRad), center.y + rCore * sin(boundaryRad)),
                    end = Offset(center.x + rOuter * cos(boundaryRad), center.y + rOuter * sin(boundaryRad)),
                    strokeWidth = 1.4f
                )

                val midRad = ((-90.0 + i * 30.0) * PI / 180.0).toFloat()
                val lagnaS = (sudarshana.lagnaSignIndex + i) % 12
                val moonS = (sudarshana.moonSignIndex + i) % 12
                val sunS = (sudarshana.sunSignIndex + i) % 12

                fun drawRingLabel(r: Float, signIdx: Int) {
                    val x = center.x + r * cos(midRad)
                    val y = center.y + r * sin(midRad) + paint.textSize * 0.35f
                    val txt = "${signIdx + 1}"
                    val occ = report.planets.filter { it.signIndex == signIdx }.take(2).joinToString("") { if (isHi) it.shortHi else it.shortEn }
                    drawContext.canvas.nativeCanvas.drawText(if (occ.isNotEmpty()) "$txt·$occ" else txt, x, y, paint)
                }

                drawRingLabel((rCore + rInner) / 2f, lagnaS)
                drawRingLabel((rInner + rMid) / 2f, moonS)
                drawRingLabel((rMid + rOuter) / 2f, sunS)
            }

            paint.textSize = radius * 0.11f
            paint.isFakeBoldText = true
            drawContext.canvas.nativeCanvas.drawText(if (isHi) "सुदर्शन" else "H${activeIdx + 1}", center.x, center.y + paint.textSize * 0.35f, paint)
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            StatusPill(if (isHi) "भीतरी: लग्न" else "Inner: Lagna", primaryColor, primaryColor.copy(alpha = 0.12f))
            StatusPill(if (isHi) "मध्य: चन्द्र" else "Mid: Moon", secondaryColor, secondaryColor.copy(alpha = 0.12f))
            StatusPill(if (isHi) "बाहरी: सूर्य" else "Outer: Sun", tertiaryColor, tertiaryColor.copy(alpha = 0.12f))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isHi) sudarshana.verdictHi else sudarshana.verdictEn,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Sripati Bhava Chalit cusps + 7 Special Lagnas + Nisheka Lagna cards inside Charts tab.
 */
@Composable
internal fun BhavaChalitAndSpecialLagnasCards(report: KundliReport) {
    val bphs = report.bphs ?: return
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    var chalitExpanded by remember { mutableStateOf(false) }
    var specialExpanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ExpandableInfoCard(
            title = if (isHi) "श्रीपति भाव चलित (Bhava Chalit Cusps)" else "Sripati Bhava Chalit Cusps",
            subtitle = if (bphs.config.houseSystem == BphsHouseSystem.SRIPATI) {
                if (isHi) "मध्य-बिन्दु एवं संधि सहित सटीक चलित भाव" else "Exact Bhava Madhya & Sandhi cusps (BPHS Ch. 4)"
            } else {
                if (isHi) "संपूर्ण राशि भाव पद्धति सक्रिय" else "Whole-Sign House System active"
            },
            expanded = chalitExpanded,
            onToggleExpand = { chalitExpanded = !chalitExpanded }
        ) {
            bphs.sripatiCusps.forEachIndexed { idx, c ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
                val occ = c.chalitPlanetIds.mapNotNull { id ->
                    report.planets.firstOrNull { it.id == id }?.let { if (isHi) it.shortHi else it.shortEn }
                }.joinToString(", ")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "H${c.houseNumber} · ${VedicLocalizer.rasiShortByZeroIndex(c.signIndex, lang)} ${c.dmsLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (occ.isNotEmpty()) {
                            Text(
                                text = (if (isHi) "चलित ग्रह: " else "Chalit Planets: ") + occ,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Text(
                        text = "${"%.1f".format(c.bhavaStartLon)}°–${"%.1f".format(c.bhavaEndLon)}°",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        ExpandableInfoCard(
            title = if (isHi) "7 विशेष लग्न एवं निषेक लग्न (BPHS अ. 3–5)" else "7 Special Lagnas & Nisheka Lagna",
            subtitle = if (isHi) "भाव, होरा, घटिका, वर्णद, प्राणपद, श्री एवं इन्दु लग्न" else "Bhava, Hora, Ghatika, Varnada, Pranapada, Sri & Indu",
            expanded = specialExpanded,
            onToggleExpand = { specialExpanded = !specialExpanded }
        ) {
            bphs.specialLagnas.forEachIndexed { idx, sl ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 5.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${if (isHi) sl.nameHi else sl.nameEn} (${if (isHi) sl.shortHi else sl.shortEn})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(if (isHi) sl.purposeHi else sl.purposeEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(
                        label = "${VedicLocalizer.rasiShortByZeroIndex(sl.signIndex, lang)} ${sl.dmsLabel} (H${sl.houseFromLagna})",
                        textColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                }
            }
            bphs.nishekaLagna?.let { n ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
                Text(
                    text = if (isHi) "निषेक (आधान) लग्न: ${VedicLocalizer.rasiNameByZeroIndex(n.nishekaSignIndex, lang)} ${n.nishekaDms}"
                    else "Nisheka (Conception) Lagna: ${VedicLocalizer.rasiNameByZeroIndex(n.nishekaSignIndex, lang)} ${n.nishekaDms}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(if (isHi) n.noteHi else n.noteEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Enhanced BPHS Planets section: clickable planets with Functional Nature + Chalit badge +
 * Classical Dossier Bottom Sheet, Panchadha Maitri 7x7, 5-System Avasthas, and 11 Upagrahas.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KundliBphsPlanetsSection(report: KundliReport) {
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    val bphs = report.bphs
    var inspectedPlanet by remember { mutableStateOf<KundliPlanetEntry?>(null) }
    var showMaitri by remember { mutableStateOf(false) }
    var showAvasthas by remember { mutableStateOf(false) }
    var showUpagrahas by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (isHi) "किसी भी ग्रह पर टैप कर उसका संपूर्ण पाराशरी परिचय, अवस्था व बल देखें"
            else "Tap any planet for its complete BPHS Classical Dossier, 5 Avasthas & strength",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        report.planets.forEach { p ->
            val func = bphs?.functionalNature?.firstOrNull { it.planetId == p.id }
            val chalitH = bphs?.chalitHouseByPlanet?.get(p.id)
            val av = bphs?.planetaryAvasthas?.firstOrNull { it.planetId == p.id }
            PanchangaCard(
                modifier = Modifier
                    .clickable { inspectedPlanet = p }
                    .testTag("planet_dossier_card_${p.id}")
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${p.symbol} ${if (isHi) p.nameHi else p.nameEn}" +
                                (if (p.isRetrograde) (if (isHi) " (वक्री)" else " (R)") else "") +
                                (if (p.isCombust) (if (isHi) " · अस्त" else " · Combust") else ""),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val chalitTxt = if (chalitH != null && chalitH != p.houseD1) " · Chalit H$chalitH" else ""
                        Text(
                            "${VedicLocalizer.rasiNameByZeroIndex(p.signIndex, lang)} · ${p.dmsLabel} · H${p.houseD1}$chalitTxt (D9: H${p.houseD9})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${VedicLocalizer.nakshatraNameByNumber(p.nakshatraNumber, lang)} (${if (isHi) "पाद" else "Pada"} ${p.pada})" +
                                (av?.let { " · ${if (isHi) it.baladiHi else it.baladiEn}" } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    StatusPill(
                        label = if (isHi) p.dignityHi else p.dignityEn,
                        textColor = if (p.isExaltedOrOwn) vedic.auspicious else MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = if (p.isExaltedOrOwn) vedic.auspiciousContainer else MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                if (func != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val roleColor = when {
                            func.isYogakaraka -> vedic.auspicious
                            func.isFunctionalBenefic -> MaterialTheme.colorScheme.primary
                            func.isMaraka -> vedic.caution
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        StatusPill(if (isHi) func.roleHi else func.roleEn, roleColor, roleColor.copy(alpha = 0.12f))
                        if (func.isBadhaka) {
                            StatusPill(if (isHi) "बाधक" else "Badhaka", vedic.caution, vedic.cautionContainer)
                        }
                    }
                }
            }
        }

        if (bphs != null) {
            // 5-System Avasthas Summary
            ExpandableInfoCard(
                title = if (isHi) "पञ्चविध ग्रह अवस्थाएँ (BPHS अ. 45)" else "5-System Planetary Avasthas (BPHS Ch. 45)",
                subtitle = if (isHi) "बालादि, जाग्रतादि, दीप्तादि, लज्जितादि एवं 12 शयनादि" else "Baladi, Jagradadi, Deeptadi, Lajjitadi & 12 Sayanadi",
                expanded = showAvasthas,
                onToggleExpand = { showAvasthas = !showAvasthas }
            ) {
                bphs.planetaryAvasthas.forEachIndexed { idx, av ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
                    Text("${if (isHi) av.nameHi else av.nameEn} · ${if (isHi) av.sayanadiHi else av.sayanadiEn} (${if (isHi) av.sayanadiActivityHi else av.sayanadiActivityEn})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (isHi) "${av.baladiHi} (${av.baladiStrengthPct}%) · ${av.jagradadiHi} · ${av.deeptadiHi} · ${av.lajjitadiHi}"
                        else "${av.baladiEn} (${av.baladiStrengthPct}%) · ${av.jagradadiEn} · ${av.deeptadiEn} · ${av.lajjitadiEn}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(if (isHi) av.sayanadiEffectHi else av.sayanadiEffectEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Panchadha Maitri 7x7 Matrix
            ExpandableInfoCard(
                title = if (isHi) "पञ्चधा मैत्री चक्र (BPHS अ. 3)" else "Panchadha Maitri 7×7 Matrix (BPHS Ch. 3)",
                subtitle = if (isHi) "नैसर्गिक एवं तात्कालिक मैत्री का संयुक्त परिणाम" else "Compound Natural + Temporal Planetary Relationships",
                expanded = showMaitri,
                onToggleExpand = { showMaitri = !showMaitri }
            ) {
                val ids = listOf("sun", "moon", "mars", "mercury", "jupiter", "venus", "saturn")
                ids.forEachIndexed { idx, src ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 5.dp))
                    val pName = report.planets.firstOrNull { it.id == src }?.let { if (isHi) it.nameHi else it.nameEn } ?: src
                    val rels = bphs.panchadhaMaitri.filter { it.planetId == src }
                    val friends = rels.filter { it.compound == CompoundFriendship.ADHI_MITRA || it.compound == CompoundFriendship.MITRA }
                        .mapNotNull { r -> report.planets.firstOrNull { it.id == r.targetPlanetId }?.let { if (isHi) it.shortHi else it.shortEn } }
                    val enemies = rels.filter { it.compound == CompoundFriendship.SHATRU || it.compound == CompoundFriendship.ADHI_SHATRU }
                        .mapNotNull { r -> report.planets.firstOrNull { it.id == r.targetPlanetId }?.let { if (isHi) it.shortHi else it.shortEn } }
                    Text(pName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (isHi) "मित्र: ${friends.joinToString(", ").ifBlank { "—" }}  |  शत्रु: ${enemies.joinToString(", ").ifBlank { "—" }}"
                        else "Friends: ${friends.joinToString(", ").ifBlank { "—" }}  |  Enemies: ${enemies.joinToString(", ").ifBlank { "—" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 11 Upagrahas & Aprakasha Grahas
            ExpandableInfoCard(
                title = if (isHi) "11 उपग्रह एवं अप्रकाश ग्रह (BPHS अ. 3 व 25)" else "11 Upagrahas & Aprakasha Grahas",
                subtitle = if (isHi) "धूम से उपकेतु, गुलिक, मान्दि, काल, मृत्यु, अर्धप्रहर, यमघण्टक" else "Dhooma..Upaketu, Gulika, Mandi, Kala, Mrityu, Ardhaprahara, Yamaghantaka",
                expanded = showUpagrahas,
                onToggleExpand = { showUpagrahas = !showUpagrahas }
            ) {
                bphs.upagrahas.forEachIndexed { idx, up ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${if (isHi) up.nameHi else up.nameEn} (${if (isHi) up.groupHi else up.groupEn})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text(if (isHi) up.effectHi else up.effectEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            label = "${VedicLocalizer.rasiShortByZeroIndex(up.signIndex, lang)} ${up.dmsLabel} · H${up.houseD1}",
                            textColor = MaterialTheme.colorScheme.secondary,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    }
                }
            }

            BphsSayanadiDetailedCard(report)
            BphsVaisheshikamsaAndSensitiveCard(report = report, lang = lang)
            BphsSwarupaPlanetHouseAndPadaCard(report = report, lang = lang)
        }
    }

    // Tappable Planet Classical Dossier Bottom Sheet
    inspectedPlanet?.let { p ->
        val profile = bphs?.planetaryProfiles?.firstOrNull { it.planetId == p.id }
        val av = bphs?.planetaryAvasthas?.firstOrNull { it.planetId == p.id }
        val vimp = bphs?.vimshopakaBala?.firstOrNull { it.planetId == p.id }
        val sb = report.shadbala.firstOrNull { it.planetId == p.id }
        val rashmi = bphs?.grahaRashmi?.firstOrNull { it.planetId == p.id }

        InspectorBottomSheetFrame(
            title = "${p.symbol} ${if (isHi) p.nameHi else p.nameEn}",
            subtitle = "${VedicLocalizer.rasiNameByZeroIndex(p.signIndex, lang)} · ${p.dmsLabel} · H${p.houseD1}",
            icon = Icons.Rounded.AutoAwesome,
            accentColor = MaterialTheme.colorScheme.primary,
            statusLabel = if (isHi) p.dignityHi else p.dignityEn,
            sheetTestTag = "planet_dossier_sheet",
            onDismiss = { inspectedPlanet = null }
        ) {
            profile?.let { pr ->
                Text(if (isHi) "शास्त्रीय परिचय (BPHS अ. 3)" else "Classical Profile (BPHS Ch. 3)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    if (isHi) "पद: ${pr.cabinetRoleHi} · देवता: ${pr.deityHi}\nतत्त्व: ${pr.tattvaHi} · गुण: ${pr.gunaHi} · वर्ण: ${pr.casteHi}\nधातु/मूल/जीव: ${pr.dhatuMoolaJeevaHi} · रस: ${pr.tasteHi}"
                    else "Role: ${pr.cabinetRoleEn} · Deity: ${pr.deityEn}\nElement: ${pr.tattvaEn} · Guna: ${pr.gunaEn} · Varna: ${pr.casteEn}\nClass: ${pr.dhatuMoolaJeevaEn} · Taste: ${pr.tasteEn}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            av?.let {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(if (isHi) "पञ्चविध अवस्था (BPHS अ. 45)" else "5-System Avasthas (BPHS Ch. 45)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    if (isHi) "बालादि: ${it.baladiHi} (${it.baladiStrengthPct}%)\nजाग्रतादि: ${it.jagradadiHi}\nदीप्तादि: ${it.deeptadiHi}\nलज्जितादि: ${it.lajjitadiHi}\nशयनादि: ${it.sayanadiHi} (${it.sayanadiActivityHi}) — ${it.sayanadiEffectHi}"
                    else "Baladi: ${it.baladiEn} (${it.baladiStrengthPct}%)\nJagradadi: ${it.jagradadiEn}\nDeeptadi: ${it.deeptadiEn}\nLajjitadi: ${it.lajjitadiEn}\nSayanadi: ${it.sayanadiEn} (${it.sayanadiActivityEn}) — ${it.sayanadiEffectEn}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (sb != null || vimp != null || rashmi != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(if (isHi) "बल एवं रश्मि सारांश" else "Strength & Rashmi Summary", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                sb?.let {
                    Text(
                        if (isHi) "षड्बल: ${it.totalRupas}/${it.requiredRupas} रूप (क्रम #${it.rank}) · इष्ट: ${it.ishtaPhala} · कष्ट: ${it.kashtaPhala}"
                        else "Shadbala: ${it.totalRupas}/${it.requiredRupas} Rupas (Rank #${it.rank}) · Ishta: ${it.ishtaPhala} · Kashta: ${it.kashtaPhala}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                vimp?.let {
                    Text(
                        if (isHi) "विंशोपक (षोडशवर्ग): ${it.shodashavarga}/20 · ${it.vargaDignityTitleHi} · D60: #${it.shashtyamshaNumber} ${it.shashtyamshaDeityHi}"
                        else "Vimshopaka (D16): ${it.shodashavarga}/20 · ${it.vargaDignityTitleEn} · D60: #${it.shashtyamshaNumber} ${it.shashtyamshaDeityEn}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                rashmi?.let {
                    Text(
                        if (isHi) "ग्रह रश्मि (BPHS अ. 73): ${it.earnedRays} / ${it.maxRays} किरणें"
                        else "Graha Rashmi (BPHS Ch. 73): ${it.earnedRays} / ${it.maxRays} rays",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
