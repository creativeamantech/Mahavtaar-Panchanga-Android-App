package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.BphsKundliMilanReport
import com.mahavtaar.panchanga.domain.model.DashaSandhiWindow
import com.mahavtaar.panchanga.domain.model.KundliReport
import com.mahavtaar.panchanga.domain.model.ManglikThreeAxisAudit
import com.mahavtaar.panchanga.domain.model.NavamshaUpapadaSynastry
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * BPHS Phase 12: Complete 2-Chart Vivaha Kundli Milan Engine.
 * Combines:
 * 1. 36-Point Ashtakoota Guna Milan (with Nadi & Bhakoot classical cancellations)
 * 2. 3-Axis Manglik / Kuja Dosha (from Lagna, Moon & Venus + classical cancellations)
 * 3. D9 Navamsha & Upapada Lagna (UL) Synastry + Partner SAV support
 * 4. 10-Year Vimshottari Dasha Sandhi Synchronization check
 */
object BphsKundliMilanEngine {

    private val manglikHouses = setOf(1, 2, 4, 7, 8, 12)
    private val signLords = listOf(
        "mars", "venus", "mercury", "moon", "sun", "mercury",
        "venus", "mars", "jupiter", "saturn", "saturn", "jupiter"
    )

    fun computeFullMatch(
        groom: KundliReport,
        bride: KundliReport,
        startYear: Int = LocalDate.now().year
    ): BphsKundliMilanReport {
        val gManglik = evaluateThreeAxisManglik(groom)
        val bManglik = evaluateThreeAxisManglik(bride)

        val guna = GunaMilanEngine.compute(
            boyName = groom.input.name,
            boyNakshatra = groom.moonNakshatraNumber,
            boyPada = groom.moonPada,
            boyRasi = groom.moonSignIndex,
            boyManglik = gManglik.effectiveManglik,
            girlName = bride.input.name,
            girlNakshatra = bride.moonNakshatraNumber,
            girlPada = bride.moonPada,
            girlRasi = bride.moonSignIndex,
            girlManglik = bManglik.effectiveManglik
        )

        val manglikCompatible = when {
            gManglik.effectiveManglik == bManglik.effectiveManglik -> true
            gManglik.cancelled || bManglik.cancelled -> true
            else -> false
        }
        val manglikEn = when {
            !gManglik.anyAxis && !bManglik.anyAxis -> "Both charts are completely free of Kuja/Manglik Dosha across Lagna, Moon & Venus."
            gManglik.effectiveManglik && bManglik.effectiveManglik -> "Both charts carry Manglik strength — mutual cancellation creates dynamic compatibility."
            manglikCompatible -> "Kuja Dosha is classically mitigated by own/exalted Mars or Jupiter's protective aspect (BPHS Ch. 80–83)."
            else -> "Unmatched Manglik intensity detected across Lagna/Moon/Venus axes — Mangala Shanti / Kumbha Vivaha guidance advised."
        }
        val manglikHi = when {
            !gManglik.anyAxis && !bManglik.anyAxis -> "वर व कन्या दोनों लग्न, चन्द्र व शुक्र तीनों से पूर्णतः मांगलिक दोष मुक्त हैं।"
            gManglik.effectiveManglik && bManglik.effectiveManglik -> "दोनों कुंडलियों में मांगलिक योग होने से परस्पर दोष निरस्त होता है।"
            manglikCompatible -> "स्वगृही/उच्च मंगल अथवा गुरु की शुभ दृष्टि से मांगलिक दोष का शास्त्रीय परिहार है।"
            else -> "एक पक्ष में प्रबल मांगलिक योग है — विवाह पूर्व मंगल शान्ति अनुष्ठान अनुशंसित है।"
        }
        val manglikAudit = ManglikThreeAxisAudit(
            groomFromLagna = gManglik.fromLagna,
            groomFromMoon = gManglik.fromMoon,
            groomFromVenus = gManglik.fromVenus,
            groomCancelled = gManglik.cancelled,
            brideFromLagna = bManglik.fromLagna,
            brideFromMoon = bManglik.fromMoon,
            brideFromVenus = bManglik.fromVenus,
            brideCancelled = bManglik.cancelled,
            overallCompatible = manglikCompatible,
            summaryEn = manglikEn,
            summaryHi = manglikHi
        )

        // D9 Navamsha & Upapada Lagna (UL) Synastry + Partner SAV Support
        val gUl = groom.upapadaLagnaSignIndex
        val bUl = bride.upapadaLagnaSignIndex
        val ulDist = ((bUl - gUl + 12) % 12) + 1
        val ulBonus = when (ulDist) {
            1, 5, 7, 9 -> 92
            3, 4, 10, 11 -> 80
            2, 12 -> 64
            else -> 48 // 6/8 axis
        }

        val gD9L7 = signLords[(groom.navamshaLagnaSignIndex + 6) % 12]
        val bD9L7 = signLords[(bride.navamshaLagnaSignIndex + 6) % 12]
        val gD9Strong = groom.planets.firstOrNull { it.id == gD9L7 }?.isExaltedOrOwn == true
        val bD9Strong = bride.planets.firstOrNull { it.id == bD9L7 }?.isExaltedOrOwn == true
        val d9Score = (ulBonus + (if (gD9Strong) 6 else 0) + (if (bD9Strong) 6 else 0)).coerceAtMost(100)

        val gSavOnBride = (groom.ashtakavarga.sarvashtakavarga.getOrElse(bride.moonSignIndex) { 28 } +
            groom.ashtakavarga.sarvashtakavarga.getOrElse(bride.lagnaSignIndex) { 28 }) / 2.0
        val bSavOnGroom = (bride.ashtakavarga.sarvashtakavarga.getOrElse(groom.moonSignIndex) { 28 } +
            bride.ashtakavarga.sarvashtakavarga.getOrElse(groom.lagnaSignIndex) { 28 }) / 2.0
        val savScore = (((gSavOnBride + bSavOnGroom) / 2.0 / 34.0) * 100.0).roundToInt().coerceIn(35, 100)

        val synastry = NavamshaUpapadaSynastry(
            groomUpapadaSign = gUl,
            brideUpapadaSign = bUl,
            upapadaAxisDistance = ulDist,
            d9SeventhHarmonyScore = d9Score,
            partnerSavOnLagnaMoonScore = savScore,
            summaryEn = "Upapada (UL) axis is $ulDist-${(14 - ulDist) % 12 + 1}; D9 7th-lord harmony $d9Score% and mutual SAV support $savScore%.",
            summaryHi = "उपपद लग्न (UL) अंतर $ulDist भाव का है; नवांश सप्तम सामंजस्य $d9Score% एवं परस्पर SAV संबल $savScore% है।"
        )

        // 10-Year Vimshottari Dasha Sandhi Synchronization
        val sandhiWindows = (0 until 10).map { offset ->
            val yr = startYear + offset
            val gDash = dashaLordForYear(groom, yr)
            val bDash = dashaLordForYear(bride, yr)
            val gNext = dashaLordForYear(groom, yr + 1)
            val bNext = dashaLordForYear(bride, yr + 1)
            val gSwitch = gDash != gNext
            val bSwitch = bDash != bNext
            val overlap = gSwitch && bSwitch
            val noteEn = when {
                overlap -> "Dual Dasha Sandhi: Both partners shift Mahadasha together — practice calm communication & joint Sankalpa."
                gSwitch || bSwitch -> "Single partner Mahadasha transition — supportive partner stabilizes the year smoothly."
                else -> "Steady synchronized Dasha flow across both charts."
            }
            val noteHi = when {
                overlap -> "द्वैध दशा-सन्धि: दोनों पक्षों की महादशा एक साथ बदल रही है — धैर्य व संयुक्त शिव-पार्वती पूजन शुभकारी।"
                gSwitch || bSwitch -> "एक पक्ष में महादशा परिवर्तन — दूसरे साथी का संबल वर्ष को सहज बनाएगा।"
                else -> "दोनों कुंडलियों में स्थिर एवं संतुलित दशा प्रवाह।"
            }
            DashaSandhiWindow(
                year = yr,
                groomDashaEn = gDash,
                brideDashaEn = bDash,
                isSandhiOverlap = overlap,
                noteEn = noteEn,
                noteHi = noteHi
            )
        }

        val sandhiPenalty = if (sandhiWindows.any { it.isSandhiOverlap }) 6 else 0
        val manglikScore = if (manglikCompatible) 100 else 55
        val composite = (guna.percentage * 0.45 + manglikScore * 0.20 + d9Score * 0.20 + savScore * 0.15 - sandhiPenalty)
            .roundToInt().coerceIn(20, 100)

        val (vEn, vHi) = when {
            composite >= 80 -> "Uttama Vivaha Match ($composite/100) — Strong Ashtakoota, D9 & Upapada harmony." to
                "उत्तम विवाह मिलान ($composite/100) — अष्टकूट, नवांश व उपपद में श्रेष्ठ सामंजस्य।"
            composite >= 65 -> "Shubha Match ($composite/100) — Compatible union with balanced mutual support." to
                "शुभ मिलान ($composite/100) — पारस्परिक सहयोग एवं संतुलित दाम्पत्य योग।"
            composite >= 50 -> "Madhyama Match ($composite/100) — Proceed mindfully with classical Shanti remedies." to
                "मध्यम मिलान ($composite/100) — शास्त्रीय शान्ति उपायों के साथ विवाह विचारणीय।"
            else -> "Requires Careful Astrological Review ($composite/100) — Observe full remedial protocols." to
                "विशेष ज्योतिषीय परामर्श अपेक्षित ($composite/100) — पूर्ण शान्ति विधान अपनाएँ।"
        }

        val remEn = mutableListOf(guna.remedyEn)
        val remHi = mutableListOf(guna.remedyHi)
        if (!manglikCompatible) {
            remEn += "Perform Mangala Shanti / Hanuman Chalisa & Tuesday red lentil daana prior to ceremony."
            remHi += "विवाह पूर्व मंगल शान्ति, हनुमान चालीसा पाठ एवं मंगलवार को मसूर दान कराएँ।"
        }
        if (sandhiWindows.any { it.isSandhiOverlap }) {
            remEn += "Observe joint Mahamrityunjaya / Vishnu Sahasranama recitation during dual Dasha Sandhi year."
            remHi += "द्वैध दशा-सन्धि वर्ष में संयुक्त महामृत्युंजय अथवा विष्णु सहस्रनाम पाठ शुभकारी है।"
        }

        return BphsKundliMilanReport(
            groomName = groom.input.name,
            brideName = bride.input.name,
            gunaMilan = guna,
            manglikAudit = manglikAudit,
            d9UpapadaSynastry = synastry,
            dashaSandhiWindows = sandhiWindows,
            compositeScore = composite,
            verdictEn = vEn,
            verdictHi = vHi,
            remediesEn = remEn,
            remediesHi = remHi
        )
    }

    private data class ManglikAxis(
        val fromLagna: Boolean,
        val fromMoon: Boolean,
        val fromVenus: Boolean,
        val cancelled: Boolean
    ) {
        val anyAxis: Boolean get() = fromLagna || fromMoon || fromVenus
        val effectiveManglik: Boolean get() = anyAxis && !cancelled
    }

    private fun evaluateThreeAxisManglik(report: KundliReport): ManglikAxis {
        val mars = report.planets.first { it.id == "mars" }
        val moon = report.planets.first { it.id == "moon" }
        val venus = report.planets.first { it.id == "venus" }
        val jup = report.planets.first { it.id == "jupiter" }

        val hLagna = mars.houseD1
        val hMoon = ((mars.signIndex - moon.signIndex + 12) % 12) + 1
        val hVenus = ((mars.signIndex - venus.signIndex + 12) % 12) + 1

        val fL = hLagna in manglikHouses
        val fM = hMoon in manglikHouses
        val fV = hVenus in manglikHouses
        val jupAspectsMars = ((mars.signIndex - jup.signIndex + 12) % 12) + 1 in setOf(1, 5, 7, 9)
        val cancelled = mars.signIndex in setOf(0, 7, 9) || jupAspectsMars
        return ManglikAxis(fL, fM, fV, cancelled)
    }

    private fun dashaLordForYear(report: KundliReport, year: Int): String {
        val targetIso = "$year-06-15"
        val md = report.vimshottariDashas.firstOrNull { targetIso >= it.startDate && targetIso <= it.endDate }
            ?: report.vimshottariDashas.firstOrNull { it.isCurrent }
            ?: report.vimshottariDashas.firstOrNull()
        return md?.planetNameEn ?: "—"
    }
}
