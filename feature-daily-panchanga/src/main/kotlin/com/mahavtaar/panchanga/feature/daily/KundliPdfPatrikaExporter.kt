package com.mahavtaar.panchanga.feature.daily

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.KundliReport
import com.mahavtaar.panchanga.ui.localization.VedicLocalizer
import java.util.Locale

/**
 * Book-Grade 8-Page Vector Bilingual BPHS Janam Patrika PDF Generator.
 * Zero storage permissions — writes directly to a SAF [Uri] via ActivityResultContracts.CreateDocument.
 * Renders vector North Indian Diamond charts (D1, D9, Bhava Chalit, D10), vector Shadbala bar graphs,
 * step-by-step Ashtakavarga Shodhana tables, 120-year Vimshottari & 81-pair Dasha, Ch. 24 Bhavesha,
 * Yogas, Devatas, Balarishta/D30, and Ch. 84–96 Shanti Vidhi checklist.
 */
object KundliPdfPatrikaExporter {
    private const val PAGE_W = 595 // A4 @ 72 dpi
    private const val PAGE_H = 842
    private const val MARGIN = 32f
    private const val TOTAL_PAGES = 8

    fun exportToUri(context: Context, uri: Uri, report: KundliReport, lang: AppLanguage): Result<Unit> = runCatching {
        val pdf = PdfDocument()
        try {
            val isHi = lang == AppLanguage.HINDI
            val bphs = report.bphs
            val enc = bphs?.extended?.encyclopedic

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(138, 46, 12)
                textSize = 16.5f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(32, 54, 104)
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(138, 46, 12)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(34, 34, 34)
                textSize = 8.6f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(24, 24, 24)
                textSize = 8.6f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(102, 102, 102)
                textSize = 7.8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(198, 174, 146)
                strokeWidth = 1f
                style = Paint.Style.STROKE
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(165, 118, 72)
                strokeWidth = 1.2f
                style = Paint.Style.STROKE
            }

            // =========================================================================
            // PAGE 1: Cover Metadata, Vector D1 & D9 Charts, Ch. 1–4 Swarupa & Lagna-Pada
            // =========================================================================
            val p1 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
            var y = drawPageFrame(p1.canvas, 1, isHi, report.input.name, mutedPaint, linePaint, borderPaint)
            y = drawSectionHeading(
                p1.canvas,
                y,
                if (isHi) "बृहत् पाराशर जन्म पत्रिका (संपूर्ण 8-पृष्ठ संस्करण)" else "Brihat Parashara Janam Patrika (8-Page Vector Edition)",
                titlePaint
            )
            val inp = report.input
            y = drawWrapped(
                p1.canvas,
                y,
                "${if (isHi) "जातक" else "Native"}: ${inp.name}  |  " +
                    "${"%02d/%02d/%04d  %02d:%02d:%02d".format(Locale.US, inp.day, inp.month, inp.year, inp.hour, inp.minute, inp.second)}  |  " +
                    "${inp.location.name} (${"%.4f°, %.4f°".format(Locale.US, inp.location.latitude, inp.location.longitude)} · ${inp.location.timezone})",
                boldBodyPaint
            )
            y = drawWrapped(
                p1.canvas,
                y,
                "${if (isHi) "लग्न" else "Lagna"}: ${VedicLocalizer.rasiNameByZeroIndex(report.lagnaSignIndex, lang)} ${report.lagnaDms}  |  " +
                    "${if (isHi) "चन्द्र राशि" else "Moon"}: ${VedicLocalizer.rasiNameByZeroIndex(report.moonSignIndex, lang)}  |  " +
                    "${if (isHi) "नक्षत्र" else "Nakshatra"}: ${VedicLocalizer.nakshatraNameByNumber(report.moonNakshatraNumber, lang)} (Pada ${report.moonPada})  |  " +
                    "Ayanamsha: ${"%.2f°".format(Locale.US, report.ayanamshaDeg)}",
                bodyPaint
            )
            y += 6f

            // Side-by-side Vector North Indian Charts: D1 Lagna & D9 Navamsha
            val chartSize = 236f
            val gap = (PAGE_W - MARGIN * 2 - chartSize * 2)
            val d1PlanetsBySign = report.planets.groupBy { it.signIndex }.mapValues { (_, list) ->
                list.map { (if (isHi) it.shortHi else it.shortEn) + if (it.isRetrograde) "*" else "" }
            }
            val d9PlanetsBySign = report.planets.groupBy { it.signD9 }.mapValues { (_, list) ->
                list.map { if (isHi) it.shortHi else it.shortEn }
            }
            drawNorthIndianVectorChart(
                canvas = p1.canvas,
                left = MARGIN,
                top = y,
                size = chartSize,
                lagnaSignIndex = report.lagnaSignIndex,
                planetsBySign = d1PlanetsBySign,
                title = if (isHi) "लग्न कुण्डली (D1)" else "Lagna Rashi (D1)"
            )
            drawNorthIndianVectorChart(
                canvas = p1.canvas,
                left = MARGIN + chartSize + gap,
                top = y,
                size = chartSize,
                lagnaSignIndex = report.navamshaLagnaSignIndex,
                planetsBySign = d9PlanetsBySign,
                title = if (isHi) "नवांश कुण्डली (D9)" else "Navamsha (D9)"
            )
            y += chartSize + 18f

            enc?.chartSwarupa?.let { sw ->
                y = drawSectionHeading(p1.canvas, y, if (isHi) "1. अध्याय 1–4 कुण्डली स्वरूप एवं अवतार" else "1. Ch. 1–4 Chart Swarupa & Vishnu Avatar", headerPaint)
                y = drawWrapped(
                    p1.canvas,
                    y,
                    if (isHi) "लग्नेश अवतार: ${sw.lagnaAvatarHi}  |  आत्मकारक अवतार: ${sw.atmakarakaAvatarHi}"
                    else "Lagna Lord Avatar: ${sw.lagnaAvatarEn}  |  Atmakaraka Avatar: ${sw.atmakarakaAvatarEn}",
                    boldBodyPaint
                )
                y = drawWrapped(p1.canvas, y, if (isHi) sw.lagnaRashiNatureHi else sw.lagnaRashiNatureEn, bodyPaint)
                sw.traits.take(4).forEach { t ->
                    y = drawWrapped(p1.canvas, y, "• ${if (isHi) t.labelHi else t.labelEn}: ${if (isHi) t.valueHi else t.valueEn}", bodyPaint)
                }
            }
            enc?.lagnaAndPadaProfile?.let { lp ->
                y += 6f
                y = drawSectionHeading(p1.canvas, y, if (isHi) "2. लग्न एवं 108 नक्षत्र-चरण व्यक्तित्व" else "2. Lagna & 108 Nakshatra-Pada Profile", headerPaint)
                y = drawWrapped(p1.canvas, y, if (isHi) lp.lagnaSummaryHi else lp.lagnaSummaryEn, bodyPaint)
                y = drawWrapped(p1.canvas, y, if (isHi) lp.padaCharacterHi else lp.padaCharacterEn, bodyPaint)
            }
            pdf.finishPage(p1)

            // =========================================================================
            // PAGE 2: Planetary Longitude Table, Vector Bhava Chalit & D10 Charts, Special Lagnas
            // =========================================================================
            val p2 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 2).create())
            y = drawPageFrame(p2.canvas, 2, isHi, report.input.name, mutedPaint, linePaint, borderPaint)
            y = drawSectionHeading(p2.canvas, y, if (isHi) "3. नवग्रह स्पष्टांश, भाव चलित व अवस्था सारणी" else "3. Planetary Longitudes, Chalit Shifts, Nakshatra & Avastha", headerPaint)
            report.planets.forEach { pl ->
                val chHouse = bphs?.chalitHouseByPlanet?.get(pl.id) ?: pl.houseD1
                val chTag = if (chHouse != pl.houseD1) " -> Ch:H$chHouse" else ""
                val retro = if (pl.isRetrograde) " (R)" else ""
                val comb = if (pl.isCombust) " [C]" else ""
                val func = bphs?.functionalNature?.firstOrNull { it.planetId == pl.id }?.let { " · ${if (isHi) it.roleHi else it.roleEn}" }.orEmpty()
                val line = "${if (isHi) pl.nameHi else pl.nameEn}$retro$comb: " +
                    "${VedicLocalizer.rasiShortByZeroIndex(pl.signIndex, lang)} ${pl.dmsLabel} · H${pl.houseD1}$chTag · " +
                    "D9:${VedicLocalizer.rasiShortByZeroIndex(pl.signD9, lang)} · " +
                    "${VedicLocalizer.nakshatraNameByNumber(pl.nakshatraNumber, lang)} P${pl.pada} · " +
                    "${if (isHi) pl.dignityHi else pl.dignityEn}$func"
                y = drawWrapped(p2.canvas, y, line, bodyPaint)
            }
            y += 6f

            // Side-by-side Vector Bhava Chalit (Sripati) & D10 Dashamsha
            val chalitPlanetsBySign = report.planets.groupBy { p ->
                val chH = bphs?.chalitHouseByPlanet?.get(p.id) ?: p.houseD1
                (report.lagnaSignIndex + chH - 1) % 12
            }.mapValues { (_, list) ->
                list.map { p ->
                    val shifted = (bphs?.chalitHouseByPlanet?.get(p.id) ?: p.houseD1) != p.houseD1
                    (if (isHi) p.shortHi else p.shortEn) + if (shifted) "!" else ""
                }
            }
            val d10 = report.vargas.firstOrNull { it.code == "D10" }
            val d10Lagna = d10?.lagnaSignIndex ?: report.lagnaSignIndex
            val d10PlanetsBySign = report.planets.groupBy { p -> d10?.planetSigns?.get(p.id) ?: p.signIndex }
                .mapValues { (_, list) -> list.map { if (isHi) it.shortHi else it.shortEn } }

            drawNorthIndianVectorChart(
                canvas = p2.canvas,
                left = MARGIN,
                top = y,
                size = chartSize,
                lagnaSignIndex = report.lagnaSignIndex,
                planetsBySign = chalitPlanetsBySign,
                title = if (isHi) "श्रीपति भाव चलित (! = बदला)" else "Sripati Bhava Chalit (! = Shifted)"
            )
            drawNorthIndianVectorChart(
                canvas = p2.canvas,
                left = MARGIN + chartSize + gap,
                top = y,
                size = chartSize,
                lagnaSignIndex = d10Lagna,
                planetsBySign = d10PlanetsBySign,
                title = if (isHi) "दशांश कर्म कुण्डली (D10)" else "Dashamsha Career (D10)"
            )
            y += chartSize + 18f

            bphs?.specialLagnas?.take(7)?.let { sls ->
                y = drawSectionHeading(p2.canvas, y, if (isHi) "4. सप्त विशेष लग्न एवं उपग्रह (BPHS अ. 3–5, 25)" else "4. 7 Special Lagnas & Key Upagrahas (BPHS Ch. 3–5, 25)", headerPaint)
                val slLine = sls.joinToString("  |  ") { sl ->
                    "${if (isHi) sl.shortHi else sl.shortEn}: ${VedicLocalizer.rasiShortByZeroIndex(sl.signIndex, lang)} ${sl.dmsLabel}"
                }
                y = drawWrapped(p2.canvas, y, slLine, bodyPaint)
                val upLine = bphs.upagrahas.take(8).joinToString("  |  ") { u ->
                    "${if (isHi) u.nameHi else u.nameEn}: ${VedicLocalizer.rasiShortByZeroIndex(u.signIndex, lang)}(H${u.houseD1})"
                }
                y = drawWrapped(p2.canvas, y, upLine, mutedPaint)
            }
            pdf.finishPage(p2)

            // =========================================================================
            // PAGE 3: Vector Shadbala Bar Graph, Vaisheshikamsa Ladder, Graha Yuddha & 64D9/22D3
            // =========================================================================
            val p3 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 3).create())
            y = drawPageFrame(p3.canvas, 3, isHi, report.input.name, mutedPaint, linePaint, borderPaint)
            y = drawSectionHeading(p3.canvas, y, if (isHi) "5. षड्बल तुलनात्मक ग्राफ (BPHS अ. 27)" else "5. Shadbala Strength Vector Graph (Rupas Earned vs Required)", headerPaint)
            y = drawShadbalaBarGraph(p3.canvas, y, report, isHi)
            y += 10f

            y = drawSectionHeading(p3.canvas, y, if (isHi) "6. षोडशवर्ग वैशेषिकांश बल (अ. 6–7)" else "6. Shodashavarga Vaisheshikamsa Ladder (BPHS Ch. 6–7)", headerPaint)
            enc?.vaisheshikamsas?.forEach { v ->
                y = drawWrapped(
                    p3.canvas,
                    y,
                    "• ${if (isHi) v.nameHi else v.nameEn} — ${if (isHi) v.titleHi else v.titleEn} (D10:${v.dashavargaCount}, D16:${v.shodashavargaCount}): ${if (isHi) v.effectHi else v.effectEn}",
                    bodyPaint
                )
            }
            y += 8f

            y = drawSectionHeading(p3.canvas, y, if (isHi) "7. ग्रह युद्ध, 22वाँ (खर) द्रेष्काण एवं 64वाँ नवांश" else "7. Graha Yuddha, 22nd Drekkana (Khara) & 64th Navamsha", headerPaint)
            if (enc?.grahaYuddhaEvents.isNullOrEmpty()) {
                y = drawWrapped(
                    p3.canvas,
                    y,
                    if (isHi) "ग्रह युद्ध: कोई दो तारा-ग्रह 1° के भीतर युद्धरत नहीं हैं।" else "Graha Yuddha: No planetary war (<1° orb) detected.",
                    bodyPaint
                )
            } else {
                enc?.grahaYuddhaEvents?.forEach { w ->
                    y = drawWrapped(
                        p3.canvas,
                        y,
                        "• ${if (isHi) w.planetAHi else w.planetAEn} vs ${if (isHi) w.planetBHi else w.planetBEn} (Victor: ${if (isHi) w.victorHi else w.victorEn}) — ${if (isHi) w.effectHi else w.effectEn}",
                        boldBodyPaint
                    )
                }
            }
            enc?.sensitiveVargaPoints?.let { sp ->
                y = drawWrapped(
                    p3.canvas,
                    y,
                    if (isHi) "22वाँ द्रेष्काण: ${VedicLocalizer.rasiNameByZeroIndex(sp.kharaDrekkana22SignFromLagna, lang)} (${sp.kharaDrekkana22LordHi})  |  64वाँ नवांश: ${VedicLocalizer.rasiNameByZeroIndex(sp.navamsha64SignFromLagna, lang)} (${sp.navamsha64LordHi})"
                    else "22nd Drekkana: ${VedicLocalizer.rasiNameByZeroIndex(sp.kharaDrekkana22SignFromLagna, lang)} (${sp.kharaDrekkana22LordEn})  |  64th Navamsha: ${VedicLocalizer.rasiNameByZeroIndex(sp.navamsha64SignFromLagna, lang)} (${sp.navamsha64LordEn})",
                    boldBodyPaint
                )
                y = drawWrapped(p3.canvas, y, if (isHi) sp.drekkanaLimbMapHi else sp.drekkanaLimbMapEn, bodyPaint)
                y = drawWrapped(p3.canvas, y, if (isHi) sp.liveTransitAlertHi else sp.liveTransitAlertEn, mutedPaint)
            }
            pdf.finishPage(p3)

            // =========================================================================
            // PAGE 4: SAV 337 Bindus, Step-by-Step Shodhana (7 Planets + 8th Lagna BAV), Shodhya Pinda
            // =========================================================================
            val p4 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 4).create())
            y = drawPageFrame(p4.canvas, 4, isHi, report.input.name, mutedPaint, linePaint, borderPaint)
            y = drawSectionHeading(
                p4.canvas,
                y,
                if (isHi) "8. सर्वाष्टकवर्ग (SAV — कुल ${report.ashtakavarga.totalSav} बिन्दु) एवं शोधन तालिका"
                else "8. Sarvashtakavarga (${report.ashtakavarga.totalSav} Bindus) & Step-by-Step Shodhana",
                headerPaint
            )
            val savStr = report.ashtakavarga.sarvashtakavarga.mapIndexed { idx, b ->
                "${VedicLocalizer.rasiShortByZeroIndex(idx, lang)}:$b"
            }.joinToString("  |  ")
            y = drawWrapped(p4.canvas, y, savStr, boldBodyPaint)
            y += 6f

            val signHeaders = (0..11).joinToString(" ") { "%3s".format(VedicLocalizer.rasiShortByZeroIndex(it, AppLanguage.ENGLISH).take(3)) }
            val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(34, 34, 34)
                textSize = 7.4f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            }
            val monoBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(32, 54, 104)
                textSize = 7.4f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            p4.canvas.drawText("%-11s %s  %s".format("Entity", signHeaders, "Pinda"), MARGIN, y, monoBoldPaint)
            y += 12f
            enc?.shodhanaTables?.forEach { tbl ->
                val rawRow = tbl.rawBindus.joinToString(" ") { "%3d".format(it) }
                val triRow = tbl.afterTrikona.joinToString(" ") { "%3d".format(it) }
                val ekaRow = tbl.afterEkadhipatya.joinToString(" ") { "%3d".format(it) }
                p4.canvas.drawText("%-11s %s  S=%d".format(tbl.nameEn.take(10) + " Raw", rawRow, tbl.shodhyaPinda), MARGIN, y, monoPaint)
                y += 10f
                p4.canvas.drawText("%-11s %s".format("  -> Trik", triRow), MARGIN, y, mutedPaint)
                y += 10f
                p4.canvas.drawText("%-11s %s  R:%d G:%d".format("  -> Ekad", ekaRow, tbl.rashiPinda, tbl.grahaPinda), MARGIN, y, monoBoldPaint)
                y += 13f
            }

            bphs?.extended?.planetAshtakavargaPhalas?.take(7)?.let { pindas ->
                y += 6f
                y = drawSectionHeading(p4.canvas, y, if (isHi) "9. शोध्य पिण्ड एवं संवेदनशील गोचर नक्षत्र (अ. 70)" else "9. Shodhya Pinda Trigger Nakshatras & Rashis (Ch. 70)", headerPaint)
                pindas.forEach { pf ->
                    if (y < PAGE_H - 45f) {
                        y = drawWrapped(
                            p4.canvas,
                            y,
                            "• ${if (isHi) pf.nameHi else pf.nameEn}: Pinda ${pf.shodhyaPinda} · ${if (isHi) pf.triggerNakshatraHi else pf.triggerNakshatraEn} / ${if (isHi) pf.triggerRashiHi else pf.triggerRashiEn}",
                            bodyPaint
                        )
                    }
                }
            }
            pdf.finishPage(p4)

            // =========================================================================
            // PAGE 5: 120-Year Vimshottari Timeline, Active 81-Pair Phala, Conditional & Kalachakra Gati
            // =========================================================================
            val p5 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 5).create())
            y = drawPageFrame(p5.canvas, 5, isHi, report.input.name, mutedPaint, linePaint, borderPaint)
            y = drawSectionHeading(p5.canvas, y, if (isHi) "10. 120-वर्षीय विंशोत्तरी महादशा एवं सक्रिय 81-युग्म फल (अ. 46–60)" else "10. 120-Year Vimshottari Timeline & Active 81-Pair Phala (Ch. 46–60)", headerPaint)
            y = drawWrapped(p5.canvas, y, if (isHi) report.currentMahadashaLabelHi else report.currentMahadashaLabelEn, boldBodyPaint)
            bphs?.activeFiveLevelDasha?.let { fl ->
                y = drawWrapped(
                    p5.canvas,
                    y,
                    "5-Level (${fl.targetDateIso}): ${fl.mahadashaEn} > ${fl.antardashaEn} > ${fl.pratyantardashaEn} > ${fl.sookshmaEn} > ${fl.pranaEn}",
                    bodyPaint
                )
            }
            y += 4f
            report.vimshottariDashas.forEach { md ->
                val activeTag = if (md.isCurrent) "  [ACTIVE]" else ""
                y = drawWrapped(
                    p5.canvas,
                    y,
                    "• ${if (isHi) md.planetNameHi else md.planetNameEn} (${md.durationYears}y): ${md.startDate} -> ${md.endDate}$activeTag",
                    if (md.isCurrent) boldBodyPaint else bodyPaint
                )
            }
            bphs?.extended?.activeDetailedAntardashaPhala?.let { dp ->
                y += 6f
                y = drawSectionHeading(p5.canvas, y, "${dp.mahaEn} / ${dp.antarEn} (${dp.chapterCitation})", subHeaderPaint)
                y = drawWrapped(p5.canvas, y, if (isHi) dp.contextualVerdictHi else dp.contextualVerdictEn, bodyPaint)
                y = drawWrapped(p5.canvas, y, if (isHi) dp.beneficEffectHi else dp.beneficEffectEn, bodyPaint)
                y = drawWrapped(p5.canvas, y, (if (isHi) "शांति: " else "Remedy: ") + (if (isHi) dp.remedyHi else dp.remedyEn), mutedPaint)
            }
            enc?.kalachakraGati?.let { kg ->
                y += 6f
                y = drawSectionHeading(p5.canvas, y, if (isHi) "11. कालचक्र देह–जीव एवं गति (अ. 49) व योगिनी/चर फल" else "11. Kalachakra Deha–Jeeva Gati & Yogini/Chara Phala", headerPaint)
                y = drawWrapped(
                    p5.canvas,
                    y,
                    "${if (isHi) kg.directionLabelHi else kg.directionLabelEn} · Deha: ${VedicLocalizer.rasiShortByZeroIndex(kg.dehaSignIndex, lang)} · Jeeva: ${VedicLocalizer.rasiShortByZeroIndex(kg.jeevaSignIndex, lang)}",
                    boldBodyPaint
                )
                val stepLine = kg.steps.joinToString(" -> ") { "${VedicLocalizer.rasiShortByZeroIndex(it.signIndex, lang)}(${it.years}y)" }
                y = drawWrapped(p5.canvas, y, stepLine, bodyPaint)
            }
            enc?.yoginiAndCharaPhala?.let { yc ->
                y = drawWrapped(p5.canvas, y, if (isHi) yc.yoginiEffectHi else yc.yoginiEffectEn, bodyPaint)
                y = drawWrapped(p5.canvas, y, if (isHi) yc.charaEffectHi else yc.charaEffectEn, mutedPaint)
            }
            pdf.finishPage(p5)

            // =========================================================================
            // PAGE 6: Complete Ch. 24 Bhavesha (12 Houses) & 9 Planet-in-House Readings
            // =========================================================================
            val p6 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 6).create())
            y = drawPageFrame(p6.canvas, 6, isHi, report.input.name, mutedPaint, linePaint, borderPaint)
            y = drawSectionHeading(p6.canvas, y, if (isHi) "12. अध्याय 24 भावेश फल विचार (द्वादश भाव)" else "12. BPHS Ch. 24 Bhavesha (12 House Lords) Classical Readings", headerPaint)
            bphs?.bhavaPhalas?.forEach { bh ->
                if (y < PAGE_H - 180f) {
                    y = drawWrapped(
                        p6.canvas,
                        y,
                        "H${bh.houseNumber} (${VedicLocalizer.rasiShortByZeroIndex(bh.signIndex, lang)}, Lord ${if (isHi) bh.lordNameHi else bh.lordNameEn} in H${bh.lordPlacedHouse}, SAV ${bh.savBindus}): ${if (isHi) bh.bhaveshaPhalaHi else bh.bhaveshaPhalaEn}",
                        bodyPaint
                    )
                }
            }
            y += 6f
            y = drawSectionHeading(p6.canvas, y, if (isHi) "13. नवग्रह भाव-फल सारांश (108 नियम)" else "13. Planet-in-House Classical Synthesis (9 Planets)", headerPaint)
            enc?.planetInHousePhalas?.forEach { ph ->
                if (y < PAGE_H - 42f) {
                    y = drawWrapped(
                        p6.canvas,
                        y,
                        "• ${if (isHi) ph.headlineHi else ph.headlineEn}: ${if (isHi) ph.effectHi else ph.effectEn}",
                        bodyPaint
                    )
                }
            }
            pdf.finishPage(p6)

            // =========================================================================
            // PAGE 7: Key Active Classical Yogas & Ch. 32 Devata Guidance
            // =========================================================================
            val p7 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 7).create())
            y = drawPageFrame(p7.canvas, 7, isHi, report.input.name, mutedPaint, linePaint, borderPaint)
            y = drawSectionHeading(p7.canvas, y, if (isHi) "14. प्रमुख सक्रिय पाराशरी योग (BPHS)" else "14. Active Classical Parashari Yogas", headerPaint)
            report.yogas.filter { it.isPresent && !it.isMitigated }.take(15).forEach { yg ->
                if (y < PAGE_H - 250f) {
                    y = drawWrapped(
                        p7.canvas,
                        y,
                        "• ${if (isHi) yg.nameHi else yg.nameEn} [${yg.category}]: ${if (isHi) yg.descriptionHi else yg.descriptionEn}",
                        bodyPaint
                    )
                }
            }
            y += 8f
            y = drawSectionHeading(p7.canvas, y, if (isHi) "15. इष्ट, पालन, गुरु व धर्म देवता मार्गदर्शन (BPHS अ. 32–33)" else "15. Ishta, Palana, Guru & Dharma Devata Guidance (Ch. 32–33)", headerPaint)
            enc?.devataGuidance?.forEach { d ->
                if (y < PAGE_H - 45f) {
                    y = drawWrapped(
                        p7.canvas,
                        y,
                        "• ${if (isHi) d.roleHi else d.roleEn}: ${if (isHi) d.deityHi else d.deityEn} (${if (isHi) d.basisHi else d.basisEn})",
                        boldBodyPaint
                    )
                    y = drawWrapped(p7.canvas, y, "   Mantra: ${d.mantraDevanagari} — ${if (isHi) d.benefitHi else d.benefitEn}", bodyPaint)
                }
            }
            pdf.finishPage(p7)

            // =========================================================================
            // PAGE 8: Balarishta/Arishta Bhanga, D30 Stri Jataka, Ayurdaya, Shanti Vidhi & Audit
            // =========================================================================
            val p8 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 8).create())
            y = drawPageFrame(p8.canvas, 8, isHi, report.input.name, mutedPaint, linePaint, borderPaint)
            y = drawSectionHeading(p8.canvas, y, if (isHi) "16. बालारिष्ट / अरिष्ट-भंग, त्रिंशांश (D30) एवं आयुर्दाय संदर्भ" else "16. Balarishta/Arishta Bhanga, D30 Stri Jataka & Ayurdaya", headerPaint)
            enc?.balarishtaAudit?.let { bal ->
                y = drawWrapped(p8.canvas, y, if (isHi) bal.summaryHi else bal.summaryEn, boldBodyPaint)
                y = drawWrapped(p8.canvas, y, if (isHi) bal.educationalNoteHi else bal.educationalNoteEn, mutedPaint)
            }
            enc?.striJatakaD30?.let { d30 ->
                y = drawWrapped(
                    p8.canvas,
                    y,
                    "D30 Lagna: ${if (isHi) d30.lagnaD30LordHi else d30.lagnaD30LordEn} · Moon: ${if (isHi) d30.moonD30LordHi else d30.moonD30LordEn} — ${if (isHi) d30.trimsamshaThemeHi else d30.trimsamshaThemeEn}",
                    bodyPaint
                )
            }
            bphs?.ayurdaya?.let { ay ->
                y = drawWrapped(
                    p8.canvas,
                    y,
                    "${if (isHi) ay.longevityClassHi else ay.longevityClassEn} · Pindayu ${ay.pindayuYears}y · Nisargayu ${ay.nisargayuYears}y · Amsayu ${ay.amsayuYears}y",
                    boldBodyPaint
                )
                y = drawWrapped(p8.canvas, y, if (isHi) ay.educationalDisclaimerHi else ay.educationalDisclaimerEn, mutedPaint)
            }
            y += 8f

            y = drawSectionHeading(p8.canvas, y, if (isHi) "17. व्यक्तिगत पाराशरी शांति विधान व मंत्र चेकलिस्ट (अ. 84–96)" else "17. Personalized BPHS Shanti Vidhi & Mantra Checklist (Ch. 84–96)", headerPaint)
            bphs?.shantiRemedies?.take(6)?.forEach { rem ->
                if (y < PAGE_H - 110f) {
                    y = drawWrapped(
                        p8.canvas,
                        y,
                        "[ ] ${if (isHi) rem.targetHi else rem.targetEn} (${rem.japaCount} Japa): ${rem.mantraDevanagari} — ${if (isHi) rem.charityHi else rem.charityEn}",
                        bodyPaint
                    )
                }
            }
            bphs?.extended?.shantiVidhiProtocols?.filter { it.isTriggered }?.take(3)?.forEach { vidhi ->
                if (y < PAGE_H - 80f) {
                    y = drawWrapped(
                        p8.canvas,
                        y,
                        "[ ] ${if (isHi) vidhi.titleHi else vidhi.titleEn} (${vidhi.chapterCitation}): ${if (isHi) vidhi.idolSpecHi else vidhi.idolSpecEn}, ${vidhi.homaAhutiCount} Ahuti",
                        bodyPaint
                    )
                }
            }
            y += 8f
            report.audit?.let { au ->
                y = drawSectionHeading(p8.canvas, y, if (isHi) "18. गणना प्रमाणन (Audit)" else "18. Calculation Verification Audit", subHeaderPaint)
                y = drawWrapped(
                    p8.canvas,
                    y,
                    "Engine: ${au.engineVersion}  |  Ayanamsha: ${au.ayanamshaModel}  |  JD(UT): ${"%.5f".format(Locale.US, au.julianDay)}  |  Hash: ${au.chartHash}",
                    mutedPaint
                )
            }
            pdf.finishPage(p8)

            val out = context.contentResolver.openOutputStream(uri)
                ?: error("Unable to open PDF output stream")
            out.use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
    }

    private fun drawNorthIndianVectorChart(
        canvas: Canvas,
        left: Float,
        top: Float,
        size: Float,
        lagnaSignIndex: Int,
        planetsBySign: Map<Int, List<String>>,
        title: String
    ) {
        val right = left + size
        val bottom = top + size
        val midX = left + size / 2f
        val midY = top + size / 2f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(252, 248, 240)
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(156, 86, 36)
            strokeWidth = 1.25f
            style = Paint.Style.STROKE
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(122, 46, 12)
            textSize = 9.2f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val signNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(138, 102, 70)
            textSize = 7.4f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val planetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(26, 48, 96)
            textSize = 7.8f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        canvas.drawRect(RectF(left, top, right, bottom), bgPaint)
        canvas.drawRect(RectF(left, top, right, bottom), strokePaint)
        // Diagonals
        canvas.drawLine(left, top, right, bottom, strokePaint)
        canvas.drawLine(right, top, left, bottom, strokePaint)
        // Inner diamond
        val diamond = Path().apply {
            moveTo(midX, top)
            lineTo(right, midY)
            lineTo(midX, bottom)
            lineTo(left, midY)
            close()
        }
        canvas.drawPath(diamond, strokePaint)

        // 12 House centroids (relative 0..1)
        val centroids = listOf(
            0.50f to 0.25f, // H1
            0.25f to 0.11f, // H2
            0.11f to 0.25f, // H3
            0.25f to 0.50f, // H4
            0.11f to 0.75f, // H5
            0.25f to 0.89f, // H6
            0.50f to 0.75f, // H7
            0.75f to 0.89f, // H8
            0.89f to 0.75f, // H9
            0.75f to 0.50f, // H10
            0.89f to 0.25f, // H11
            0.75f to 0.11f  // H12
        )
        centroids.forEachIndexed { hIdx, (rx, ry) ->
            val signIdx = (lagnaSignIndex + hIdx) % 12
            val cx = left + size * rx
            val cy = top + size * ry
            canvas.drawText("${signIdx + 1}", cx, cy - 4f, signNumPaint)
            val occ = planetsBySign[signIdx].orEmpty()
            if (occ.isNotEmpty()) {
                val row1 = occ.take(3).joinToString(" ")
                canvas.drawText(row1, cx, cy + 7f, planetPaint)
                if (occ.size > 3) {
                    canvas.drawText(occ.drop(3).take(3).joinToString(" "), cx, cy + 16f, planetPaint)
                }
            }
        }
        canvas.drawText(title, midX, bottom + 11f, titlePaint)
    }

    private fun drawShadbalaBarGraph(
        canvas: Canvas,
        startY: Float,
        report: KundliReport,
        isHi: Boolean
    ): Float {
        var y = startY + 2f
        val barLeft = MARGIN + 78f
        val maxBarW = PAGE_W - MARGIN * 2 - 140f
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 34, 34)
            textSize = 8.4f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(55, 55, 55)
            textSize = 8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(235, 232, 226)
            style = Paint.Style.FILL
        }
        val strongPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 126, 108)
            style = Paint.Style.FILL
        }
        val weakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(204, 120, 32)
            style = Paint.Style.FILL
        }
        val reqLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(160, 38, 38)
            strokeWidth = 1.4f
        }

        report.shadbala.sortedBy { it.rank }.forEach { sb ->
            val name = "#${sb.rank} ${if (isHi) sb.nameHi else sb.nameEn}"
            canvas.drawText(name, MARGIN, y + 9f, labelPaint)
            canvas.drawRoundRect(RectF(barLeft, y, barLeft + maxBarW, y + 11f), 4f, 4f, trackPaint)
            val fillRatio = (sb.totalRupas / 10.0).toFloat().coerceIn(0.05f, 1f)
            canvas.drawRoundRect(
                RectF(barLeft, y, barLeft + maxBarW * fillRatio, y + 11f),
                4f,
                4f,
                if (sb.isStrong) strongPaint else weakPaint
            )
            val reqX = barLeft + maxBarW * (sb.requiredRupas / 10.0).toFloat().coerceIn(0.1f, 1f)
            canvas.drawLine(reqX, y - 2f, reqX, y + 13f, reqLinePaint)
            canvas.drawText(
                "${"%.2f".format(Locale.US, sb.totalRupas)}/${"%.1f".format(Locale.US, sb.requiredRupas)}R",
                barLeft + maxBarW + 6f,
                y + 9f,
                valPaint
            )
            y += 17f
        }
        return y
    }

    private fun drawPageFrame(
        canvas: Canvas,
        pageNo: Int,
        isHi: Boolean,
        nativeName: String,
        mutedPaint: Paint,
        linePaint: Paint,
        borderPaint: Paint
    ): Float {
        canvas.drawColor(Color.WHITE)
        canvas.drawRect(RectF(16f, 16f, PAGE_W - 16f, PAGE_H - 16f), borderPaint)
        canvas.drawText(
            if (isHi) "बृहत् पाराशर होरा शास्त्र — $nativeName" else "Brihat Parashara Hora Shastra — $nativeName",
            MARGIN,
            30f,
            mutedPaint
        )
        canvas.drawText("Page $pageNo / $TOTAL_PAGES", PAGE_W - MARGIN - 54f, 30f, mutedPaint)
        canvas.drawLine(MARGIN, 36f, PAGE_W - MARGIN, 36f, linePaint)
        canvas.drawLine(MARGIN, PAGE_H - 32f, PAGE_W - MARGIN, PAGE_H - 32f, linePaint)
        canvas.drawText("Offline BPHS Vedic Jyotish Janam Patrika · Educational Classical Reference", MARGIN, PAGE_H - 21f, mutedPaint)
        return 52f
    }

    private fun drawSectionHeading(canvas: Canvas, startY: Float, heading: String, paint: Paint): Float {
        canvas.drawText(heading, MARGIN, startY, paint)
        return startY + paint.textSize + 6f
    }

    private fun drawWrapped(canvas: Canvas, startY: Float, text: String, paint: Paint): Float {
        val maxWidth = PAGE_W - MARGIN * 2
        val words = text.split(" ")
        var line = StringBuilder()
        var y = startY
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                canvas.drawText(line.toString(), MARGIN, y, paint)
                y += paint.textSize + 3.6f
                line = StringBuilder(word)
            } else {
                line = StringBuilder(candidate)
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line.toString(), MARGIN, y, paint)
            y += paint.textSize + 4.4f
        }
        return y
    }
}
