package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.BhavaChalitShiftEntry
import com.mahavtaar.panchanga.domain.model.CoordinateSelection
import com.mahavtaar.panchanga.domain.model.DualWheelTransitLink
import com.mahavtaar.panchanga.domain.model.GocharReport
import com.mahavtaar.panchanga.domain.model.KalachakraDashaReport
import com.mahavtaar.panchanga.domain.model.KalachakraGatiNode
import com.mahavtaar.panchanga.domain.model.KalachakraGatiReport
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.KundliReport
import com.mahavtaar.panchanga.domain.model.MonthlyKakshyaDay
import com.mahavtaar.panchanga.domain.model.PrastaraPlanetGrid
import com.mahavtaar.panchanga.domain.model.SensitiveVargaPoints
import com.mahavtaar.panchanga.domain.model.ShodhanaDerivationTable
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.Time
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.floor

/**
 * BPHS Phase 11 Engine: Data computation for the Four Interactive Astrological Visual Instruments:
 * 1. Bhava Chalit (Sripati) Shift Analyzer
 * 2. Dual Natal-Transit Wheel Links (synced to global date, with Kakshya & 64D9/22D3 alerts)
 * 3. Kalachakra Deha–Jeeva & Gati Jump Analyzer (Mandooka, Simhavalokana, Markata)
 * 4. Step-by-Step Ashtakavarga Trikona & Ekadhipatya Shodhana + Lagna BAV (8th Table) + Monthly Kakshya Calendar
 */
object BphsVisualDataAndShodhanaEngine {

    private val kakshyaOrder = listOf("saturn", "jupiter", "mars", "sun", "venus", "mercury", "moon", "lagna")
    private val kakshyaNamesEn = listOf("Saturn", "Jupiter", "Mars", "Sun", "Venus", "Mercury", "Moon", "Lagna")
    private val kakshyaNamesHi = listOf("शनि", "गुरु", "मङ्गल", "सूर्य", "शुक्र", "बुध", "चन्द्र", "लग्न")

    private val rashiGunakas = intArrayOf(7, 10, 8, 4, 10, 5, 7, 8, 9, 5, 11, 12)
    private val grahaGunakas = mapOf(
        "sun" to 5, "moon" to 5, "mars" to 8, "mercury" to 5,
        "jupiter" to 10, "venus" to 7, "saturn" to 5
    )

    // Classical BPHS Ch. 66 Lagna Ashtakavarga (8th Table — exact 49 bindus total)
    private val lagnaBavOffsets: Map<String, Set<Int>> = mapOf(
        "sun" to setOf(3, 4, 6, 10, 11, 12),        // 6
        "moon" to setOf(3, 6, 10, 11, 12),          // 5
        "mars" to setOf(1, 3, 6, 10, 11),           // 5
        "mercury" to setOf(1, 2, 4, 6, 8, 10, 11),  // 7
        "jupiter" to setOf(1, 2, 4, 5, 6, 7, 9, 10, 11), // 9
        "venus" to setOf(1, 2, 3, 4, 5, 8, 9),      // 7
        "saturn" to setOf(1, 3, 4, 6, 10, 11),      // 6
        "lagna" to setOf(3, 6, 10, 11)              // 4 -> Total = 49 exact bindus!
    )

    // =========================================================================
    // 1. BHAVA CHALIT SHIFT ANALYSIS
    // =========================================================================
    fun computeChalitShifts(
        planets: List<KundliPlanetEntry>,
        chalitHouseByPlanet: Map<String, Int>
    ): List<BhavaChalitShiftEntry> = planets.map { p ->
        val chalit = chalitHouseByPlanet[p.id] ?: p.houseD1
        val shifted = chalit != p.houseD1
        val noteEn = if (shifted) {
            "Shifts from Rashi H${p.houseD1} -> Sripati Bhava H$chalit; delivers H$chalit house results in Dasha while keeping sign dignity."
        } else {
            "Unchanged in Bhava H$chalit — Rashi & Sripati Bhava results align cleanly."
        }
        val noteHi = if (shifted) {
            "राशि भाव ${p.houseD1} -> श्रीपति चलित भाव $chalit में स्थान परिवर्तन; दशा में भाव $chalit का फल प्रमुख होगा।"
        } else {
            "भाव $chalit में स्थिर — राशि व चलित दोनों का फल एकसमान है।"
        }
        BhavaChalitShiftEntry(
            planetId = p.id, nameEn = p.nameEn, nameHi = p.nameHi,
            houseD1 = p.houseD1, houseChalit = chalit, shifted = shifted,
            shiftNoteEn = noteEn, shiftNoteHi = noteHi
        )
    }

    // =========================================================================
    // 2. DUAL NATAL-TRANSIT WHEEL LINKS (SYNCED TO GLOBAL DATE)
    // =========================================================================
    fun computeDualWheelTransits(
        natalPlanets: List<KundliPlanetEntry>,
        lagnaSignIndex: Int,
        moonSignIndex: Int,
        gochar: GocharReport?,
        prastaraGrids: List<PrastaraPlanetGrid>,
        sensitivePoints: SensitiveVargaPoints?
    ): List<DualWheelTransitLink> {
        val transits = gochar?.transits.orEmpty()
        return transits.map { tr ->
            val degInSign = tr.transitDegreeInSign.coerceIn(0.0, 29.999)
            val kakshyaIdx = floor(degInSign / 3.75).toInt().coerceIn(0, 7)
            val kakshyaId = kakshyaOrder[kakshyaIdx]
            val grid = prastaraGrids.firstOrNull { it.planetId == tr.planetId }
            val hasBindu = grid?.rows?.firstOrNull { it.contributorId == kakshyaId }
                ?.bindusBySign?.getOrNull(tr.transitSignIndex) == 1

            val aspectOffsets = when (tr.planetId) {
                "mars" -> setOf(1, 4, 7, 8)
                "jupiter" -> setOf(1, 5, 7, 9)
                "saturn" -> setOf(1, 3, 7, 10)
                else -> setOf(1, 7)
            }
            val aspectedNatal = natalPlanets.filter { np ->
                val rel = ((np.signIndex - tr.transitSignIndex + 12) % 12) + 1
                rel in aspectOffsets
            }.map { it.nameEn }

            DualWheelTransitLink(
                transitPlanetId = tr.planetId,
                transitNameEn = tr.nameEn,
                transitNameHi = tr.nameHi,
                transitSignIndex = tr.transitSignIndex,
                transitDegInSign = degInSign,
                houseFromLagna = ((tr.transitSignIndex - lagnaSignIndex + 12) % 12) + 1,
                houseFromMoon = ((tr.transitSignIndex - moonSignIndex + 12) % 12) + 1,
                kakshyaLordEn = kakshyaNamesEn[kakshyaIdx],
                kakshyaLordHi = kakshyaNamesHi[kakshyaIdx],
                kakshyaHasBindu = hasBindu,
                hits64Navamsha = sensitivePoints?.let { tr.transitSignIndex == it.navamsha64SignFromLagna } ?: false,
                hits22Drekkana = sensitivePoints?.let { tr.transitSignIndex == it.kharaDrekkana22SignFromLagna } ?: false,
                aspectedNatalPlanetsEn = aspectedNatal
            )
        }
    }

    // =========================================================================
    // 3. KALACHAKRA DEHA–JEEVA & GATI JUMP VISUALIZER (BPHS CH. 46 & 49)
    // =========================================================================
    private val rashiNamesEn = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces"
    )

    private fun resolveSignIndexFromLabel(label: String, fallback: Int): Int {
        val idx = rashiNamesEn.indexOfFirst { label.contains(it, ignoreCase = true) }
        return if (idx in 0..11) idx else fallback
    }

    fun computeKalachakraGati(kalachakra: KalachakraDashaReport): KalachakraGatiReport {
        val periods = kalachakra.periods
        val dehaSign = kalachakra.dehaSignIndex
        val jeevaSign = kalachakra.jeevaSignIndex
        val isSavya = !kalachakra.groupNameEn.contains("Apasavya", ignoreCase = true)

        val steps = periods.mapIndexed { idx, p ->
            val curSign = resolveSignIndexFromLabel(p.labelEn, (dehaSign + idx) % 12)
            val prevSign = periods.getOrNull(idx - 1)?.let { resolveSignIndexFromLabel(it.labelEn, (dehaSign + idx - 1) % 12) }
            val (gType, lEn, lHi, eEn, eHi) = if (prevSign == null) {
                GatiSpec(
                    "NORMAL", "Deha Origin", "देह आरम्भ",
                    "Opening Kalachakra Mahadasha setting physical & foundational tone.",
                    "कालचक्र का प्रथम भाव जो देह व प्रारम्भिक जीवन की दिशा तय करता है।"
                )
            } else {
                val fwd = (curSign - prevSign + 12) % 12
                val bwd = (prevSign - curSign + 12) % 12
                val isExpectedSequential = (isSavya && fwd == 1) || (!isSavya && bwd == 1)
                when {
                    isExpectedSequential -> GatiSpec(
                        "NORMAL", "Sequential Flow", "क्रमिक गति",
                        "Smooth zodiacal progression supporting steady growth.",
                        "सहज क्रमिक राशि गति—स्थिर एवं संतुलित प्रगति।"
                    )
                    (fwd == 4 || fwd == 8 || bwd == 4 || bwd == 8) -> GatiSpec(
                        "SIMHAVALOKANA", "Simhavalokana (Lion's Glance)", "सिंहावलोकन गति",
                        "Trinal leap (Ch. 49): commanding breakthrough, retrospective wisdom and decisive status shift; watch sudden pride/health strain.",
                        "त्रिकोण छलाँग (अध्याय 49): निर्णायक जीवन-मोड़, व्यापक प्रभाव व अचानक पद/स्थान परिवर्तन।"
                    )
                    (fwd == 2 || bwd == 2 || fwd == 10 || bwd == 10) -> GatiSpec(
                        "MANDOOKA", "Mandooka (Frog Leap)", "मण्डूक गति",
                        "Skips a sign (Ch. 49): sudden leaps in career, residence or family matters; stay adaptable and calm.",
                        "एक राशि लाँघकर छलाँग (अध्याय 49): करियर, निवास या परिवार में तीव्र परिवर्तन; धैर्य व अनुकूलन रखें।"
                    )
                    else -> GatiSpec(
                        "MARKATA", "Markata (Monkey Reversal)", "मर्कट गति",
                        "Abrupt directional turn (Ch. 49): tests emotional steadiness and financial prudence before settling into new strength.",
                        "आकस्मिक दिशा परिवर्तन (अध्याय 49): धैर्य व आर्थिक विवेक की परीक्षा के बाद नई स्थिरता।"
                    )
                }
            }
            KalachakraGatiNode(
                stepIndex = idx + 1,
                signIndex = curSign,
                years = p.durationYears.toInt(),
                gatiType = gType,
                gatiLabelEn = lEn,
                gatiLabelHi = lHi,
                gatiEffectEn = eEn,
                gatiEffectHi = eHi,
                isCurrent = p.isCurrent
            )
        }

        return KalachakraGatiReport(
            dehaSignIndex = dehaSign,
            jeevaSignIndex = jeevaSign,
            directionLabelEn = if (isSavya) "Savya (Clockwise Cycle)" else "Apasavya (Anti-Clockwise Cycle)",
            directionLabelHi = if (isSavya) "सव्य (दक्षिणावर्त चक्र)" else "अपसव्य (वामावर्त चक्र)",
            dehaGuidanceEn = "Deha Rashi represents bodily vitality and material comfort; benefic transits here refresh energy.",
            dehaGuidanceHi = "देह राशि शारीरिक स्वास्थ्य व भौतिक सुख का केंद्र है; यहाँ शुभ गोचर ऊर्जा बढ़ाते हैं।",
            jeevaGuidanceEn = "Jeeva Rashi governs life-force, mind and inner purpose; guard it during malefic transits.",
            jeevaGuidanceHi = "जीव राशि प्राण-शक्ति व मानसिक संकल्प का केंद्र है; क्रूर गोचर में शांति-जप लाभकारी।",
            steps = steps
        )
    }

    // =========================================================================
    // 4. STEP-BY-STEP TRIKONA & EKADHIPATYA SHODHANA + LAGNA BAV (8TH TABLE)
    // =========================================================================
    fun computeAllShodhanaTables(
        planets: List<KundliPlanetEntry>,
        lagnaSignIndex: Int,
        prastaraGrids: List<PrastaraPlanetGrid>
    ): List<ShodhanaDerivationTable> {
        val occupiedSigns = planets.filter { it.id in grahaGunakas.keys }.map { it.signIndex }.toSet()
        val planetsBySign = planets.filter { it.id in grahaGunakas.keys }.groupBy { it.signIndex }

        fun deriveTable(id: String, nameEn: String, nameHi: String, raw: IntArray): ShodhanaDerivationTable {
            // Step A: Trikona Shodhana (subtract min of each elemental trine {0,4,8}, {1,5,9}, {2,6,10}, {3,7,11})
            val tri = raw.copyOf()
            for (base in 0..3) {
                val idxs = intArrayOf(base, base + 4, base + 8)
                val mn = minOf(tri[idxs[0]], tri[idxs[1]], tri[idxs[2]])
                idxs.forEach { tri[it] -= mn }
            }

            // Step B: Ekadhipatya Shodhana (dual-sign lords: Mars 0/7, Venus 1/6, Merc 2/5, Jup 8/11, Sat 9/10)
            val eka = tri.copyOf()
            val dualPairs = listOf(0 to 7, 1 to 6, 2 to 5, 8 to 11, 9 to 10)
            for ((s1, s2) in dualPairs) {
                val v1 = eka[s1]
                val v2 = eka[s2]
                if (v1 == 0 || v2 == 0) continue
                val occ1 = s1 in occupiedSigns
                val occ2 = s2 in occupiedSigns
                when {
                    occ1 && occ2 -> { /* both occupied -> no reduction */ }
                    !occ1 && !occ2 -> {
                        if (v1 == v2) {
                            eka[s1] = 0; eka[s2] = 0
                        } else {
                            val mn = minOf(v1, v2)
                            eka[s1] = mn; eka[s2] = mn
                        }
                    }
                    occ1 && !occ2 -> {
                        if (v2 <= v1) eka[s2] = 0 else eka[s2] = v1
                    }
                    !occ1 && occ2 -> {
                        if (v1 <= v2) eka[s1] = 0 else eka[s1] = v2
                    }
                }
            }

            // Step C: Rashi Pinda & Graha Pinda -> Shodhya Pinda
            var rPinda = 0
            var gPinda = 0
            for (s in 0..11) {
                rPinda += eka[s] * rashiGunakas[s]
                planetsBySign[s].orEmpty().forEach { pl ->
                    gPinda += eka[s] * (grahaGunakas[pl.id] ?: 0)
                }
            }
            return ShodhanaDerivationTable(
                entityId = id, nameEn = nameEn, nameHi = nameHi,
                rawBindus = raw.toList(),
                afterTrikona = tri.toList(),
                afterEkadhipatya = eka.toList(),
                rashiPinda = rPinda,
                grahaPinda = gPinda,
                shodhyaPinda = rPinda + gPinda
            )
        }

        val tables = mutableListOf<ShodhanaDerivationTable>()
        prastaraGrids.forEach { grid ->
            val raw = IntArray(12) { s -> grid.rows.sumOf { it.bindusBySign.getOrElse(s) { 0 } } }
            tables += deriveTable(grid.planetId, grid.nameEn, grid.nameHi, raw)
        }

        // 8th Table: Lagna BAV (49 exact bindus)
        val refSignMap = planets.associate { it.id to it.signIndex } + ("lagna" to lagnaSignIndex)
        val lagnaRaw = IntArray(12)
        lagnaBavOffsets.forEach { (contrib, offsets) ->
            val baseSign = refSignMap[contrib] ?: lagnaSignIndex
            offsets.forEach { h ->
                lagnaRaw[(baseSign + h - 1) % 12]++
            }
        }
        tables += deriveTable("lagna", "Lagna (8th BAV)", "लग्न (अष्टम BAV)", lagnaRaw)
        return tables
    }

    // =========================================================================
    // 5. MONTHLY KAKSHYA TRANSIT CALENDAR (BPHS CH. 66–72)
    // =========================================================================
    fun computeMonthlyKakshyaCalendar(
        report: KundliReport,
        year: Int,
        month: Int
    ): List<MonthlyKakshyaDay> {
        val safeMonth = month.coerceIn(1, 12)
        val firstDay = LocalDate.of(year.coerceIn(1900, 2100), safeMonth, 1)
        val length = firstDay.lengthOfMonth()
        val moonGrid = report.bphs?.extended?.prastaraGrids?.firstOrNull { it.planetId == "moon" }
        val sav = report.ashtakavarga.sarvashtakavarga
        val ayan = report.input.ayanamsha

        return (1..length).map { d ->
            val date = LocalDate.of(firstDay.year, safeMonth, d)
            val noonMs = date.atTime(6, 30).toInstant(ZoneOffset.UTC).toEpochMilli() // ~12:00 IST
            val moonLon = AyanamshaAndSolvers.getBodySiderealLongitude("moon", Time.fromMillisecondsSince1970(noonMs), ayan)
            val moonSign = floor(moonLon / 30.0).toInt() % 12
            val deg = moonLon % 30.0
            val kIdx = floor(deg / 3.75).toInt().coerceIn(0, 7)
            val kId = kakshyaOrder[kIdx]
            val hasBindu = moonGrid?.rows?.firstOrNull { it.contributorId == kId }?.bindusBySign?.getOrNull(moonSign) == 1
            val savScore = sav.getOrElse(moonSign) { 28 }
            val tier = when {
                hasBindu && savScore >= 28 -> "AUSPICIOUS"
                !hasBindu && savScore < 26 -> "CAUTION"
                else -> "MODERATE"
            }
            MonthlyKakshyaDay(
                dateIso = date.toString(),
                dayOfMonth = d,
                moonSignIndex = moonSign,
                savBindus = savScore,
                kakshyaLordEn = kakshyaNamesEn[kIdx],
                kakshyaLordHi = kakshyaNamesHi[kIdx],
                hasKakshyaBindu = hasBindu,
                tier = tier
            )
        }
    }

    private data class GatiSpec(val type: String, val lEn: String, val lHi: String, val eEn: String, val eHi: String)
}
