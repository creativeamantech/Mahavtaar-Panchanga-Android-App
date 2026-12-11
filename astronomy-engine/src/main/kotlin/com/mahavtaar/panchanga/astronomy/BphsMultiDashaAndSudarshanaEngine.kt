package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.ActiveFiveLevelDashaChain
import com.mahavtaar.panchanga.domain.model.AshtakavargaTable
import com.mahavtaar.panchanga.domain.model.ClassicalDashaPeriod
import com.mahavtaar.panchanga.domain.model.ClassicalDashaSubPeriod
import com.mahavtaar.panchanga.domain.model.CompoundFriendship
import com.mahavtaar.panchanga.domain.model.CoordinateSelection
import com.mahavtaar.panchanga.domain.model.DashaPhalaSummary
import com.mahavtaar.panchanga.domain.model.GrahaRashmiEntry
import com.mahavtaar.panchanga.domain.model.KakshyaGocharEntry
import com.mahavtaar.panchanga.domain.model.KalachakraDashaReport
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.PanchadhaMaitriEntry
import com.mahavtaar.panchanga.domain.model.PlanetAvasthaEntry
import com.mahavtaar.panchanga.domain.model.ShadbalaEntry
import com.mahavtaar.panchanga.domain.model.SubDashaNode
import com.mahavtaar.panchanga.domain.model.SudarshanaChakraState
import com.mahavtaar.panchanga.domain.model.VimshopakaBalaEntry
import io.github.cosinekitty.astronomy.Time
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/**
 * Phase 2 BPHS Timing, Progression & Transit Engine (Ch. 46–65, 70, 73–74):
 * - 5-Level Vimshottari Dasha (Maha -> Antar -> Pratyantar -> Sookshma -> Prana)
 * - Yogini Dasha (36y), Ashtottari Dasha (108y + eligibility), Kalachakra Dasha (Savya/Apasavya + Deha/Jeeva)
 * - Sthira & Shoola Dashas
 * - BPHS Ch. 47–63 Dasha & Antardasha Phala + Remedies
 * - BPHS Ch. 74 Sudarshana Chakra (Lagna + Moon + Sun concentric progression)
 * - BPHS Ch. 73 Graha Rashmi (Planetary Rays)
 * - BPHS Ch. 66–70 Kakshya-Enhanced Gochar
 */
object BphsMultiDashaAndSudarshanaEngine {

    private const val MS_PER_YEAR = 365.2425 * 86_400_000.0
    private val dateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy")
    private val dateTimeFmt = DateTimeFormatter.ofPattern("dd MMM HH:mm")

    private val vimOrder = listOf("ketu", "venus", "sun", "moon", "mars", "rahu", "jupiter", "saturn", "mercury")
    private val vimYears = mapOf(
        "ketu" to 7.0, "venus" to 20.0, "sun" to 6.0, "moon" to 10.0,
        "mars" to 7.0, "rahu" to 18.0, "jupiter" to 16.0, "saturn" to 19.0, "mercury" to 17.0
    )
    private val pEn = mapOf(
        "sun" to "Sun", "moon" to "Moon", "mars" to "Mars", "mercury" to "Mercury",
        "jupiter" to "Jupiter", "venus" to "Venus", "saturn" to "Saturn", "rahu" to "Rahu", "ketu" to "Ketu", "lagna" to "Lagna"
    )
    private val pHi = mapOf(
        "sun" to "सूर्य", "moon" to "चन्द्र", "mars" to "मङ्गल", "mercury" to "बुध",
        "jupiter" to "बृहस्पति", "venus" to "शुक्र", "saturn" to "शनि", "rahu" to "राहु", "ketu" to "केतु", "lagna" to "लग्न"
    )
    private val signEn = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces"
    )
    private val signHi = listOf(
        "मेष", "वृषभ", "मिथुन", "कर्क", "सिंह", "कन्या",
        "तुला", "वृश्चिक", "धनु", "मकर", "कुम्भ", "मीन"
    )

    // BPHS Ch. 66 BAV rules (reused for exact Kakshya contributor check!)
    private val bavRules: Map<String, Map<String, IntArray>> = mapOf(
        "sun" to mapOf(
            "sun" to intArrayOf(1, 2, 4, 7, 8, 9, 10, 11), "moon" to intArrayOf(3, 6, 10, 11),
            "mars" to intArrayOf(1, 2, 4, 7, 8, 9, 10, 11), "mercury" to intArrayOf(3, 5, 6, 9, 10, 11, 12),
            "jupiter" to intArrayOf(5, 6, 9, 11), "venus" to intArrayOf(6, 7, 12),
            "saturn" to intArrayOf(1, 2, 4, 7, 8, 9, 10, 11), "lagna" to intArrayOf(3, 4, 6, 10, 11, 12)
        ),
        "moon" to mapOf(
            "sun" to intArrayOf(3, 6, 7, 8, 10, 11), "moon" to intArrayOf(1, 3, 6, 7, 10, 11),
            "mars" to intArrayOf(2, 3, 5, 6, 9, 10, 11), "mercury" to intArrayOf(1, 3, 4, 5, 7, 8, 10, 11),
            "jupiter" to intArrayOf(1, 4, 7, 8, 10, 11, 12), "venus" to intArrayOf(3, 4, 5, 7, 9, 10, 11),
            "saturn" to intArrayOf(3, 5, 6, 11), "lagna" to intArrayOf(3, 6, 10, 11)
        ),
        "mars" to mapOf(
            "sun" to intArrayOf(3, 5, 6, 10, 11), "moon" to intArrayOf(3, 6, 11),
            "mars" to intArrayOf(1, 2, 4, 7, 8, 10, 11), "mercury" to intArrayOf(3, 5, 6, 11),
            "jupiter" to intArrayOf(6, 10, 11, 12), "venus" to intArrayOf(6, 8, 11, 12),
            "saturn" to intArrayOf(1, 4, 7, 8, 9, 10, 11), "lagna" to intArrayOf(1, 3, 6, 10, 11)
        ),
        "mercury" to mapOf(
            "sun" to intArrayOf(5, 6, 9, 11, 12), "moon" to intArrayOf(2, 4, 6, 8, 10, 11),
            "mars" to intArrayOf(1, 2, 4, 7, 8, 9, 10, 11), "mercury" to intArrayOf(1, 3, 5, 6, 9, 10, 11, 12),
            "jupiter" to intArrayOf(6, 8, 11, 12), "venus" to intArrayOf(1, 2, 3, 4, 5, 8, 9, 11),
            "saturn" to intArrayOf(1, 2, 4, 7, 8, 9, 10, 11), "lagna" to intArrayOf(1, 2, 4, 6, 8, 10, 11)
        ),
        "jupiter" to mapOf(
            "sun" to intArrayOf(1, 2, 3, 4, 7, 8, 9, 10, 11), "moon" to intArrayOf(2, 5, 7, 9, 11),
            "mars" to intArrayOf(1, 2, 4, 7, 8, 10, 11), "mercury" to intArrayOf(1, 2, 4, 5, 6, 9, 10, 11),
            "jupiter" to intArrayOf(1, 2, 3, 4, 7, 8, 10, 11), "venus" to intArrayOf(2, 5, 6, 9, 10, 11),
            "saturn" to intArrayOf(3, 5, 6, 12), "lagna" to intArrayOf(1, 2, 4, 5, 6, 7, 9, 10, 11)
        ),
        "venus" to mapOf(
            "sun" to intArrayOf(8, 11, 12), "moon" to intArrayOf(1, 2, 3, 4, 5, 8, 9, 11, 12),
            "mars" to intArrayOf(3, 5, 6, 9, 11, 12), "mercury" to intArrayOf(3, 5, 6, 9, 11),
            "jupiter" to intArrayOf(5, 8, 9, 10, 11), "venus" to intArrayOf(1, 2, 3, 4, 5, 8, 9, 10, 11),
            "saturn" to intArrayOf(3, 4, 5, 8, 9, 10, 11), "lagna" to intArrayOf(1, 2, 3, 4, 5, 8, 9, 11)
        ),
        "saturn" to mapOf(
            "sun" to intArrayOf(1, 2, 4, 7, 8, 10, 11), "moon" to intArrayOf(3, 6, 11),
            "mars" to intArrayOf(3, 5, 6, 10, 11, 12), "mercury" to intArrayOf(6, 8, 9, 10, 11, 12),
            "jupiter" to intArrayOf(5, 6, 11, 12), "venus" to intArrayOf(6, 11, 12),
            "saturn" to intArrayOf(3, 5, 6, 11), "lagna" to intArrayOf(1, 3, 4, 6, 10, 11)
        )
    )

    /**
     * BPHS Ch. 46 & 61–63: Exact 5-Level Vimshottari Dasha chain (Maha -> Antar -> Pratyantar -> Sookshma -> Prana)
     * for any target date, including sibling Sookshma & Prana nodes for interactive drill-down.
     */
    fun computeActiveFiveLevelVimshottari(
        moonLongitude: Double,
        birthTimestampMs: Long,
        targetDate: LocalDate
    ): ActiveFiveLevelDashaChain {
        val targetMs = targetDate.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
            .coerceAtLeast(birthTimestampMs + 1000L)
        val nakSpan = 360.0 / 27.0
        val exactNak = AyanamshaAndSolvers.normalizeDegrees(moonLongitude) / nakSpan
        val nakIdx = floor(exactNak).toInt().coerceIn(0, 26)
        val remFrac = (1.0 - (exactNak - nakIdx)).coerceIn(0.0, 1.0)
        val startOrder = nakIdx % 9

        // Find active Mahadasha (supports > 120 years via cycling if needed)
        var mahaId = vimOrder[startOrder]
        var mahaStart = birthTimestampMs
        var mahaEnd = birthTimestampMs
        var mahaFullStart = birthTimestampMs
        var mahaFullDurMs = 0L

        var cursor = birthTimestampMs
        for (i in 0 until 18) {
            val lord = vimOrder[(startOrder + i) % 9]
            val fullY = vimYears.getValue(lord)
            val durMs = ((if (i == 0) fullY * remFrac else fullY) * MS_PER_YEAR).toLong()
            val end = cursor + durMs
            if (targetMs in cursor until end || i == 17) {
                mahaId = lord
                mahaStart = cursor
                mahaEnd = end
                mahaFullDurMs = (fullY * MS_PER_YEAR).toLong()
                mahaFullStart = if (i == 0) end - mahaFullDurMs else cursor
                break
            }
            cursor = end
        }

        fun resolveSubLevel(
            parentLord: String,
            parentStart: Long,
            parentDurMs: Long,
            level: Int
        ): Pair<SubDashaNode, List<SubDashaNode>> {
            val idx0 = vimOrder.indexOf(parentLord)
            var c = parentStart
            val nodes = mutableListOf<SubDashaNode>()
            for (k in 0 until 9) {
                val lord = vimOrder[(idx0 + k) % 9]
                val dMs = ((parentDurMs.toDouble() * vimYears.getValue(lord)) / 120.0).toLong().coerceAtLeast(60_000L)
                val e = c + dMs
                val durLabel = formatDurationCompact(dMs)
                val fmtStart = if (level >= 5) fmtDt(c) else fmtD(c)
                val fmtEnd = if (level >= 5) fmtDt(e) else fmtD(e)
                nodes += SubDashaNode(
                    level = level, planetId = lord,
                    planetNameEn = pEn[lord] ?: lord, planetNameHi = pHi[lord] ?: lord,
                    startMs = c, endMs = e, startLabel = fmtStart, endLabel = fmtEnd,
                    durationLabel = durLabel, isCurrent = targetMs in c until e
                )
                c = e
            }
            val active = nodes.firstOrNull { it.isCurrent } ?: nodes.last()
            return active to nodes
        }

        val (antar, _) = resolveSubLevel(mahaId, mahaFullStart, mahaFullDurMs, 2)
        val (prat, _) = resolveSubLevel(antar.planetId, antar.startMs, antar.endMs - antar.startMs, 3)
        val (sookshma, sookshmaSiblings) = resolveSubLevel(prat.planetId, prat.startMs, prat.endMs - prat.startMs, 4)
        val (prana, pranaSiblings) = resolveSubLevel(sookshma.planetId, sookshma.startMs, sookshma.endMs - sookshma.startMs, 5)

        return ActiveFiveLevelDashaChain(
            targetDateIso = targetDate.toString(),
            mahadashaId = mahaId, mahadashaEn = pEn[mahaId] ?: mahaId, mahadashaHi = pHi[mahaId] ?: mahaId,
            mahadashaRange = "${fmtD(mahaStart)} – ${fmtD(mahaEnd)}",
            antardashaId = antar.planetId, antardashaEn = antar.planetNameEn, antardashaHi = antar.planetNameHi,
            antardashaRange = "${antar.startLabel} – ${antar.endLabel}",
            pratyantardashaId = prat.planetId, pratyantardashaEn = prat.planetNameEn, pratyantardashaHi = prat.planetNameHi,
            pratyantardashaRange = "${prat.startLabel} – ${prat.endLabel}",
            sookshmaId = sookshma.planetId, sookshmaEn = sookshma.planetNameEn, sookshmaHi = sookshma.planetNameHi,
            sookshmaRange = "${sookshma.startLabel} – ${sookshma.endLabel}",
            pranaId = prana.planetId, pranaEn = prana.planetNameEn, pranaHi = prana.planetNameHi,
            pranaRange = "${prana.startLabel} – ${prana.endLabel}",
            sookshmaSiblings = sookshmaSiblings,
            pranaSiblings = pranaSiblings
        )
    }

    /** BPHS Ch. 46: Yogini Dasha (36-year cycle, 3 full cycles = 108 years). */
    fun computeYoginiDasha(
        moonLongitude: Double,
        birthTimestampMs: Long,
        targetMs: Long
    ): List<ClassicalDashaPeriod> {
        data class YoginiSpec(val id: String, val en: String, val hi: String, val lord: String, val years: Double)
        val specs = listOf(
            YoginiSpec("mangala", "Mangala (Moon)", "मङ्गला (चन्द्र)", "moon", 1.0),
            YoginiSpec("pingala", "Pingala (Sun)", "पिङ्गला (सूर्य)", "sun", 2.0),
            YoginiSpec("dhanya", "Dhanya (Jupiter)", "धान्या (गुरु)", "jupiter", 3.0),
            YoginiSpec("bhramari", "Bhramari (Mars)", "भ्रामरी (मङ्गल)", "mars", 4.0),
            YoginiSpec("bhadrika", "Bhadrika (Mercury)", "भद्रिका (बुध)", "mercury", 5.0),
            YoginiSpec("ulka", "Ulka (Saturn)", "उल्का (शनि)", "saturn", 6.0),
            YoginiSpec("siddha", "Siddha (Venus)", "सिद्धा (शुक्र)", "venus", 7.0),
            YoginiSpec("sankata", "Sankata (Rahu)", "संकटा (राहु)", "rahu", 8.0)
        )
        val nakSpan = 360.0 / 27.0
        val exactNak = AyanamshaAndSolvers.normalizeDegrees(moonLongitude) / nakSpan
        val nakNum = floor(exactNak).toInt().coerceIn(0, 26) + 1 // 1..27
        val remFrac = (1.0 - (exactNak - (nakNum - 1))).coerceIn(0.0, 1.0)
        val startIdx = ((nakNum + 3 - 1) % 8 + 8) % 8

        val out = mutableListOf<ClassicalDashaPeriod>()
        var cursor = birthTimestampMs
        for (i in 0 until 24) { // 3 cycles = 108 years
            val sp = specs[(startIdx + i) % 8]
            val yrs = if (i == 0) sp.years * remFrac else sp.years
            val end = cursor + (yrs * MS_PER_YEAR).toLong()
            val fullStart = if (i == 0) end - (sp.years * MS_PER_YEAR).toLong() else cursor
            var subC = fullStart
            val subs = mutableListOf<ClassicalDashaSubPeriod>()
            val baseIdx = specs.indexOf(sp)
            for (j in 0 until 8) {
                val subSp = specs[(baseIdx + j) % 8]
                val sDur = ((sp.years * subSp.years / 36.0) * MS_PER_YEAR).toLong()
                val sEnd = subC + sDur
                if (sEnd > birthTimestampMs) {
                    val cStart = maxOf(subC, birthTimestampMs)
                    subs += ClassicalDashaSubPeriod(
                        id = "${sp.id}_${subSp.id}_$i", labelEn = subSp.en, labelHi = subSp.hi,
                        startDate = fmtD(cStart), endDate = fmtD(sEnd),
                        durationLabel = formatDurationCompact(sEnd - cStart),
                        isCurrent = targetMs in cStart until sEnd
                    )
                }
                subC = sEnd
            }
            out += ClassicalDashaPeriod(
                id = "${sp.id}_$i", labelEn = sp.en, labelHi = sp.hi, lordPlanetId = sp.lord,
                startDate = fmtD(cursor), endDate = fmtD(end),
                durationYears = round(yrs * 100.0) / 100.0,
                isCurrent = targetMs in cursor until end, subPeriods = subs
            )
            cursor = end
        }
        return out
    }

    /** BPHS Ch. 46: Ashtottari Dasha (108-year cycle + classical applicability rule). */
    fun computeAshtottariDasha(
        moonLongitude: Double,
        sunLongitude: Double,
        planets: List<KundliPlanetEntry>,
        lagnaSignIndex: Int,
        isDayBirth: Boolean,
        birthTimestampMs: Long,
        targetMs: Long
    ): Triple<Boolean, Pair<String, String>, List<ClassicalDashaPeriod>> {
        val isShukla = AyanamshaAndSolvers.normalizeDegrees(moonLongitude - sunLongitude) < 180.0
        val pakshaMatch = (!isShukla && isDayBirth) || (isShukla && !isDayBirth)
        val lagnaLord = planets.firstOrNull { it.id == BphsCoreMathEngine.signLordIds[lagnaSignIndex] }
        val rahu = planets.first { it.id == "rahu" }
        val rahuFromLagnaLord = if (lagnaLord != null) ((rahu.signIndex - lagnaLord.signIndex + 12) % 12) + 1 else 0
        val rahuMatch = rahuFromLagnaLord in setOf(1, 4, 5, 7, 9, 10) && rahu.houseD1 != 1
        val eligible = pakshaMatch || rahuMatch

        val reasonEn = when {
            pakshaMatch && rahuMatch -> "Applicable (BPHS Ch. 46): Paksha/Day-Night condition & Rahu in Kendra/Trikona from Lagna Lord."
            pakshaMatch -> "Applicable (BPHS Ch. 46): ${if (isShukla) "Shukla Paksha Night" else "Krishna Paksha Day"} birth."
            rahuMatch -> "Applicable (BPHS Ch. 46): Rahu in House $rahuFromLagnaLord (Kendra/Trikona) from Lagna Lord."
            else -> "Conditional (Reference): Standard Vimshottari is primary; shown for comparative study."
        }
        val reasonHi = when {
            pakshaMatch && rahuMatch -> "प्रभावी (BPHS अ. 46): पक्ष/दिन-रात्रि नियम एवं लग्नेश से केन्द्र/त्रिकोण में राहु।"
            pakshaMatch -> "प्रभावी (BPHS अ. 46): ${if (isShukla) "शुक्ल पक्ष रात्रि" else "कृष्ण पक्ष दिन"} जन्म।"
            rahuMatch -> "प्रभावी (BPHS अ. 46): लग्नेश से ${rahuFromLagnaLord}वें (केन्द्र/त्रिकोण) में राहु।"
            else -> "संदर्भ हेतु: इस कुण्डली में विंशोत्तरी मुख्य दशा है; तुलनात्मक अध्ययन हेतु अष्टोत्तरी।"
        }

        val order = listOf("sun" to 6.0, "moon" to 15.0, "mars" to 8.0, "mercury" to 17.0, "saturn" to 10.0, "jupiter" to 19.0, "rahu" to 12.0, "venus" to 21.0)
        // Map 27 nakshatras starting from Ardra (index 5, 0-based) into 8 groups of 3-4 nakshatras
        val nakSpan = 360.0 / 27.0
        val exactNak = AyanamshaAndSolvers.normalizeDegrees(moonLongitude) / nakSpan
        val nak0 = floor(exactNak).toInt().coerceIn(0, 26)
        val offsetFromArdra = (nak0 - 5 + 27) % 27
        // Group sizes across 27 stars (Ardra..Mrigashira): 4,3,4,3,3,4,3,3 = 27
        val groupSizes = intArrayOf(4, 3, 4, 3, 3, 4, 3, 3)
        var acc = 0; var grpIdx = 0; var posInGrp = 0
        for (g in groupSizes.indices) {
            if (offsetFromArdra < acc + groupSizes[g]) {
                grpIdx = g; posInGrp = offsetFromArdra - acc; break
            }
            acc += groupSizes[g]
        }
        val fracInNak = exactNak - nak0
        val remFrac = (1.0 - (posInGrp + fracInNak) / groupSizes[grpIdx]).coerceIn(0.0, 1.0)

        val out = mutableListOf<ClassicalDashaPeriod>()
        var cursor = birthTimestampMs
        for (i in 0 until 8) {
            val (lord, fullY) = order[(grpIdx + i) % 8]
            val yrs = if (i == 0) fullY * remFrac else fullY
            val end = cursor + (yrs * MS_PER_YEAR).toLong()
            val fullStart = if (i == 0) end - (fullY * MS_PER_YEAR).toLong() else cursor
            var subC = fullStart
            val subs = mutableListOf<ClassicalDashaSubPeriod>()
            val baseIdx = order.indexOfFirst { it.first == lord }
            for (j in 0 until 8) {
                val (sLord, sY) = order[(baseIdx + j) % 8]
                val sEnd = subC + ((fullY * sY / 108.0) * MS_PER_YEAR).toLong()
                if (sEnd > birthTimestampMs) {
                    val cStart = maxOf(subC, birthTimestampMs)
                    subs += ClassicalDashaSubPeriod(
                        id = "ash_${lord}_${sLord}", labelEn = pEn[sLord] ?: sLord, labelHi = pHi[sLord] ?: sLord,
                        startDate = fmtD(cStart), endDate = fmtD(sEnd),
                        durationLabel = formatDurationCompact(sEnd - cStart),
                        isCurrent = targetMs in cStart until sEnd
                    )
                }
                subC = sEnd
            }
            out += ClassicalDashaPeriod(
                id = "ash_$lord", labelEn = pEn[lord] ?: lord, labelHi = pHi[lord] ?: lord,
                lordPlanetId = lord, startDate = fmtD(cursor), endDate = fmtD(end),
                durationYears = round(yrs * 100.0) / 100.0, isCurrent = targetMs in cursor until end,
                subPeriods = subs
            )
            cursor = end
        }
        return Triple(eligible, reasonEn to reasonHi, out)
    }

    /** BPHS Ch. 46 & 49: Kalachakra Dasha (Savya / Apasavya, Deha & Jeeva signs, Gati jumps). */
    fun computeKalachakraDasha(
        moonLongitude: Double,
        birthTimestampMs: Long,
        targetMs: Long
    ): KalachakraDashaReport {
        val kcYears = intArrayOf(7, 16, 9, 21, 5, 9, 16, 7, 10, 4, 4, 10) // Aries..Pisces
        val nakSpan = 360.0 / 27.0
        val exactNak = AyanamshaAndSolvers.normalizeDegrees(moonLongitude) / nakSpan
        val nak0 = floor(exactNak).toInt().coerceIn(0, 26)
        val exactPada = (exactNak - nak0) * 4.0
        val pada0 = floor(exactPada).toInt().coerceIn(0, 3)
        val remFrac = (1.0 - (exactPada - pada0)).coerceIn(0.0, 1.0)

        // Savya Nakshatras: groups of 3 alternating (0..2 Savya, 3..5 Apasavya, 6..8 Savya, ...)
        val isSavya = ((nak0 / 3) % 2) == 0
        val savyaPadas = listOf(
            listOf(0, 1, 2, 3, 4, 5, 6, 7, 8),
            listOf(9, 10, 11, 7, 6, 5, 3, 4, 2),
            listOf(1, 0, 11, 10, 9, 8, 0, 1, 2),
            listOf(3, 4, 5, 6, 7, 8, 9, 10, 11)
        )
        val apasavyaPadas = listOf(
            listOf(7, 6, 5, 3, 4, 2, 1, 0, 11),
            listOf(10, 9, 8, 0, 1, 2, 3, 4, 5),
            listOf(6, 7, 8, 9, 10, 11, 7, 6, 5),
            listOf(3, 4, 2, 1, 0, 11, 10, 9, 8)
        )
        val seq = if (isSavya) savyaPadas[pada0] else apasavyaPadas[pada0]
        val deha = if (isSavya) seq.first() else seq.last()
        val jeeva = if (isSavya) seq.last() else seq.first()
        val paramayush = seq.sumOf { kcYears[it] }

        val elapsedYears = paramayush * (1.0 - remFrac)
        var skipAcc = 0.0
        var startPos = 0
        var firstDur = kcYears[seq[0]].toDouble()
        for (idx in seq.indices) {
            val y = kcYears[seq[idx]].toDouble()
            if (elapsedYears < skipAcc + y) {
                startPos = idx
                firstDur = (skipAcc + y) - elapsedYears
                break
            }
            skipAcc += y
        }

        val out = mutableListOf<ClassicalDashaPeriod>()
        var cursor = birthTimestampMs
        for (offset in seq.indices) {
            val idx = (startPos + offset) % seq.size
            val s = seq[idx]
            val prevS = seq[(idx - 1 + seq.size) % seq.size]
            val yrs = if (offset == 0) firstDur else kcYears[s].toDouble()
            val end = cursor + (yrs * MS_PER_YEAR).toLong()
            val gati = when {
                offset == 0 -> "" to ""
                abs(s - prevS) == 2 || abs(s - prevS) == 10 -> "Manduki Gati (Frog Jump)" to "मण्डूकी गति"
                (prevS == 4 && s == 3) || (prevS == 3 && s == 4) -> "Markati Gati (Monkey Jump)" to "मर्कटी गति"
                (prevS == 11 && s == 7) || (prevS == 8 && s == 0) -> "Simhavalokana Gati (Lion's Gaze)" to "सिंहावलोकन गति"
                else -> "" to ""
            }
            // Proportional Antardashas within sign period
            var subC = cursor
            val subs = seq.map { subS ->
                val subDur = ((yrs * kcYears[subS] / paramayush.toDouble()) * MS_PER_YEAR).toLong()
                val subEnd = subC + subDur
                val item = ClassicalDashaSubPeriod(
                    id = "kc_${s}_$subS", labelEn = signEn[subS], labelHi = signHi[subS],
                    startDate = fmtD(subC), endDate = fmtD(subEnd),
                    durationLabel = formatDurationCompact(subDur),
                    isCurrent = targetMs in subC until subEnd
                )
                subC = subEnd
                item
            }
            out += ClassicalDashaPeriod(
                id = "kc_${idx}_$s", labelEn = "${signEn[s]} (${kcYears[s]}y)", labelHi = "${signHi[s]} (${kcYears[s]} वर्ष)",
                startDate = fmtD(cursor), endDate = fmtD(end),
                durationYears = round(yrs * 100.0) / 100.0, isCurrent = targetMs in cursor until end,
                noteEn = gati.first, noteHi = gati.second, subPeriods = subs
            )
            cursor = end
        }
        return KalachakraDashaReport(
            groupNameEn = if (isSavya) "Savya Chakra (Pada ${pada0 + 1})" else "Apasavya Chakra (Pada ${pada0 + 1})",
            groupNameHi = if (isSavya) "सव्य चक्र (पाद ${pada0 + 1})" else "अपसव्य चक्र (पाद ${pada0 + 1})",
            dehaSignIndex = deha, jeevaSignIndex = jeeva, paramayushYears = paramayush, periods = out
        )
    }

    /** BPHS Ch. 46: Sthira Dasha (7y Movable, 8y Fixed, 9y Dual) & Shoola Dasha (9y each). */
    fun computeSthiraAndShoolaDashas(
        lagnaSignIndex: Int,
        planets: List<KundliPlanetEntry>,
        birthTimestampMs: Long,
        targetMs: Long
    ): Pair<List<ClassicalDashaPeriod>, List<ClassicalDashaPeriod>> {
        val h1Count = planets.count { it.signIndex == lagnaSignIndex }
        val h7Sign = (lagnaSignIndex + 6) % 12
        val h7Count = planets.count { it.signIndex == h7Sign }
        val startSign = if (h7Count > h1Count) h7Sign else lagnaSignIndex

        fun buildSignCycle(prefix: String, fixedNine: Boolean): List<ClassicalDashaPeriod> {
            val out = mutableListOf<ClassicalDashaPeriod>()
            var cursor = birthTimestampMs
            for (i in 0 until 12) {
                val s = (startSign + i) % 12
                val yrs = if (fixedNine) 9.0 else when (s % 3) { 0 -> 7.0; 1 -> 8.0; else -> 9.0 }
                val end = cursor + (yrs * MS_PER_YEAR).toLong()
                out += ClassicalDashaPeriod(
                    id = "${prefix}_$s", labelEn = signEn[s], labelHi = signHi[s],
                    startDate = fmtD(cursor), endDate = fmtD(end),
                    durationYears = yrs, isCurrent = targetMs in cursor until end
                )
                cursor = end
            }
            return out
        }
        return buildSignCycle("sthira", false) to buildSignCycle("shoola", true)
    }

    /** BPHS Ch. 47–63: Contextual Mahadasha & Antardasha Phala synthesized from Shadbala, Vimshopaka, Avastha & Maitri. */
    fun evaluateDashaPhala(
        mahaId: String,
        antarId: String,
        planets: List<KundliPlanetEntry>,
        shadbala: List<ShadbalaEntry>,
        vimshopaka: List<VimshopakaBalaEntry>,
        avasthas: List<PlanetAvasthaEntry>,
        maitri: List<PanchadhaMaitriEntry>,
        lagnaSignIndex: Int
    ): DashaPhalaSummary {
        val mp = planets.firstOrNull { it.id == mahaId }
        val ap = planets.firstOrNull { it.id == antarId }
        val mStrong = (shadbala.firstOrNull { it.planetId == mahaId }?.isStrong ?: true) || (mp?.isExaltedOrOwn == true)
        val aStrong = (shadbala.firstOrNull { it.planetId == antarId }?.isStrong ?: true) || (ap?.isExaltedOrOwn == true)
        val mVim = vimshopaka.firstOrNull { it.planetId == mahaId }?.shodashavarga ?: 12.0
        val aAvastha = avasthas.firstOrNull { it.planetId == antarId }
        val mAvastha = avasthas.firstOrNull { it.planetId == mahaId }

        val rel = if (mahaId in BphsCoreMathEngine.sevenPlanets && antarId in BphsCoreMathEngine.sevenPlanets) {
            BphsCoreMathEngine.compoundRelation(maitri, mahaId, antarId)
        } else CompoundFriendship.SAMA

        val distAdFromMd = if (mp != null && ap != null) ((ap.signIndex - mp.signIndex + 12) % 12) + 1 else 1
        val goodAxis = distAdFromMd in setOf(1, 3, 4, 5, 7, 9, 10, 11)
        val goodRel = rel == CompoundFriendship.ADHI_MITRA || rel == CompoundFriendship.MITRA || mahaId == antarId
        val favorable = (mStrong && aStrong && goodAxis) || (goodRel && goodAxis)

        val chapterNum = when (mahaId) {
            "sun" -> "BPHS Ch. 47 & 52"; "moon" -> "BPHS Ch. 47 & 53"; "mars" -> "BPHS Ch. 47 & 54"
            "rahu" -> "BPHS Ch. 47 & 55"; "jupiter" -> "BPHS Ch. 47 & 56"; "saturn" -> "BPHS Ch. 47 & 57"
            "mercury" -> "BPHS Ch. 47 & 58"; "ketu" -> "BPHS Ch. 47 & 59"; else -> "BPHS Ch. 47 & 60"
        }

        val mEn = pEn[mahaId] ?: mahaId; val mHi = pHi[mahaId] ?: mahaId
        val aEn = pEn[antarId] ?: antarId; val aHi = pHi[antarId] ?: antarId

        val mEffEn = buildString {
            append("$mEn Mahadasha (House ${mp?.houseD1 ?: 1}, Vimshopaka ${"%.1f".format(mVim)}/20, ${mAvastha?.sayanadiEn ?: ""}): ")
            if (mStrong) append("Strong foundational support for career, learning, status, and fulfillment of its house significations.")
            else append("Calls for disciplined effort, health care, and steady patience as results unfold gradually.")
        }
        val mEffHi = buildString {
            append("$mHi महादशा (भाव ${mp?.houseD1 ?: 1}, विंशोपक ${"%.1f".format(mVim)}/20, ${mAvastha?.sayanadiHi ?: ""}): ")
            if (mStrong) append("ग्रह बलवान होने से कर्म, सम्मान, ज्ञान एवं सम्बन्धित भावों के शुभ फल की प्रबल संभावना।")
            else append("धैर्य, स्वास्थ्य संयम एवं नियमित साधना से धीरे-धीरे सकारात्मक परिणाम प्राप्त होंगे।")
        }

        val aEffEn = buildString {
            append("$aEn Antardasha (${distAdFromMd}th from MD, ${rel.labelEn}, ${aAvastha?.deeptadiEn ?: ""}): ")
            when {
                goodAxis && goodRel -> append("Harmonious sub-period unlocking progress, support from seniors, and auspicious milestones.")
                goodAxis -> append("Constructive momentum with mixed tests; steady focus yields gains.")
                else -> append("6/8/12 axis from Mahadasha lord advises cautious decisions, avoiding disputes, and practicing remedies.")
            }
        }
        val aEffHi = buildString {
            append("$aHi अन्तर्दशा (महादशानाथ से ${distAdFromMd}वें, ${rel.labelHi}, ${aAvastha?.deeptadiHi ?: ""}): ")
            when {
                goodAxis && goodRel -> append("अनुकूल अन्तर्दशा — उन्नति, सहयोग एवं शुभ अवसरों का समय।")
                goodAxis -> append("मिश्रित व प्रगतिशील समय; अनुशासन से सफलता मिलेगी।")
                else -> append("षडाष्टक/द्विर्द्वादश स्थिति होने से बड़े जोखिम व विवाद से बचें तथा शांति उपाय करें।")
            }
        }

        val (remEn, remHi) = dashaRemedyForPlanet(antarId)
        return DashaPhalaSummary(
            mahadashaPlanetId = mahaId, antardashaPlanetId = antarId,
            overallToneEn = if (favorable) "Favorable & Productive" else "Mixed / Remedial Focus",
            overallToneHi = if (favorable) "शुभ एवं फलदायी" else "मिश्रित / उपाय अनुकूल",
            isFavorable = favorable,
            mahaEffectEn = mEffEn, mahaEffectHi = mEffHi,
            antarEffectEn = aEffEn, antarEffectHi = aEffHi,
            remedyEn = remEn, remedyHi = remHi, chapterCitation = chapterNum
        )
    }

    private fun dashaRemedyForPlanet(id: String): Pair<String, String> = when (id) {
        "sun" -> "Offer Arghya at sunrise, recite Aditya Hridaya Stotra, donate wheat/copper on Sundays." to "सूर्योदय पर अर्घ्य, आदित्य हृदय स्तोत्र पाठ व रविवार गेहूँ/तांबा दान।"
        "moon" -> "Chant Shiva Panchakshara / Som mantra, offer milk/white rice on Mondays." to "ॐ नमः शिवाय जप, सोमवार दूध व अक्षत दान।"
        "mars" -> "Recite Hanuman Chalisa or Mangal Stotra, donate red lentils on Tuesdays." to "हनुमान चालीसा/मंगल स्तोत्र पाठ एवं मंगलवार मसूर दान।"
        "mercury" -> "Recite Vishnu Sahasranama, feed green fodder to cows on Wednesdays." to "विष्णु सहस्रनाम पाठ एवं बुधवार गौ-सेवा व हरी मूंग दान।"
        "jupiter" -> "Chant Brihaspati / Guru Gayatri mantra, honor teachers & donate yellow sweets on Thursdays." to "गुरु गायत्री जप, गुरुजन सम्मान एवं गुरुवार पीली वस्तु दान।"
        "venus" -> "Recite Shri Suktam / Durga Saptashati, donate white sweets/rice on Fridays." to "श्री सूक्त पाठ एवं शुक्रवार श्वेत मिष्ठान्न/चावल दान।"
        "saturn" -> "Recite Maha Mrityunjaya & Shani Stotra, serve elders and donate sesame/oil on Saturdays." to "महामृत्युञ्जय व शनि स्तोत्र पाठ, शनिवार तिल/तेल दान एवं सेवा।"
        "rahu" -> "Recite Durga Chalisa / Maha Mrityunjaya, donate black gram or blankets to the needy." to "दुर्गा चालीसा/महामृत्युञ्जय जप एवं जरूरतमंदों को कम्बल/उड़द दान।"
        else -> "Recite Ganesha Atharvashirsha, feed dogs/cows and practice daily meditation." to "गणेश अथर्वशीर्ष पाठ, ध्यान एवं जीव-दया सेवा।"
    }

    /** BPHS Ch. 74: Sudarshana Chakra 3-Ring Progression (Lagna, Moon, Sun) synced to targetDate. */
    fun computeSudarshanaChakra(
        birthDate: LocalDate,
        targetDate: LocalDate,
        lagnaSignIndex: Int,
        moonSignIndex: Int,
        sunSignIndex: Int
    ): SudarshanaChakraState {
        val totalDays = ChronoUnit.DAYS.between(birthDate, targetDate).coerceAtLeast(0L)
        val runningYear = (totalDays / 365L).toInt() + 1
        val dayInYear = (totalDays % 365L).toInt()
        val runningMonth = (dayInYear / 30).coerceIn(0, 11) + 1
        val runningDay = (dayInYear % 30) + 1

        val yrOffset = (runningYear - 1) % 12
        val yrLagnaSign = (lagnaSignIndex + yrOffset) % 12
        val yrMoonSign = (moonSignIndex + yrOffset) % 12
        val yrSunSign = (sunSignIndex + yrOffset) % 12
        val monthHouse = ((yrOffset + runningMonth - 1) % 12) + 1
        val dayHouse = ((monthHouse - 1 + (runningDay - 1) / 2) % 12) + 1

        val verdictEn = "Year $runningYear activates ${signEn[yrLagnaSign]} (Lagna ring), ${signEn[yrMoonSign]} (Moon ring), and ${signEn[yrSunSign]} (Sun ring); Month $runningMonth focuses House $monthHouse & Day $runningDay highlights House $dayHouse."
        val verdictHi = "वर्ष $runningYear में लग्न चक्र से ${signHi[yrLagnaSign]}, चन्द्र चक्र से ${signHi[yrMoonSign]} व सूर्य चक्र से ${signHi[yrSunSign]} सक्रिय हैं; मास $runningMonth में ${monthHouse}वाँ भाव व दिन $runningDay में ${dayHouse}वाँ भाव प्रभावी है।"

        return SudarshanaChakraState(
            targetDateIso = targetDate.toString(),
            runningYear = runningYear, runningMonth = runningMonth, runningDay = runningDay,
            lagnaSignIndex = lagnaSignIndex, moonSignIndex = moonSignIndex, sunSignIndex = sunSignIndex,
            activeYearSignFromLagna = yrLagnaSign, activeYearSignFromMoon = yrMoonSign, activeYearSignFromSun = yrSunSign,
            activeMonthHouse = monthHouse, activeDayHouse = dayHouse,
            verdictEn = verdictEn, verdictHi = verdictHi
        )
    }

    /** BPHS Ch. 73: Graha Rashmi (Planetary Rays earned based on distance from debilitation point). */
    fun computeGrahaRashmi(planets: List<KundliPlanetEntry>): Pair<List<GrahaRashmiEntry>, Double> {
        val maxRays = mapOf("sun" to 10, "moon" to 9, "mars" to 5, "mercury" to 5, "jupiter" to 7, "venus" to 8, "saturn" to 5)
        val exaltDeg = mapOf("sun" to 10.0, "moon" to 33.0, "mars" to 298.0, "mercury" to 165.0, "jupiter" to 95.0, "venus" to 357.0, "saturn" to 200.0)
        val entries = planets.filter { it.id in maxRays }.map { p ->
            val maxR = maxRays.getValue(p.id)
            val deb = (exaltDeg.getValue(p.id) + 180.0) % 360.0
            var dist = abs(p.longitude - deb)
            if (dist > 180.0) dist = 360.0 - dist
            val earned = round((maxR * (dist / 180.0)) * 100.0) / 100.0
            GrahaRashmiEntry(p.id, p.nameEn, p.nameHi, maxR, earned)
        }
        return entries to round(entries.sumOf { it.earnedRays } * 100.0) / 100.0
    }

    /** BPHS Ch. 66–70: Kakshya-Enhanced Gochar (BAV + SAV + exact 3°45' Kakshya contributor check). */
    fun computeKakshyaGochar(
        natalPlanets: List<KundliPlanetEntry>,
        lagnaSignIndex: Int,
        ashtakavarga: AshtakavargaTable,
        targetDate: LocalDate,
        ayanamsha: CoordinateSelection
    ): List<KakshyaGocharEntry> {
        val kakshyaOrder = listOf("saturn", "jupiter", "mars", "sun", "venus", "mercury", "moon", "lagna")
        val natalPos = mutableMapOf("lagna" to lagnaSignIndex)
        natalPlanets.forEach { natalPos[it.id] = it.signIndex }

        val ms = targetDate.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val t = Time.fromMillisecondsSince1970(ms)

        return BphsCoreMathEngine.sevenPlanets.map { id ->
            val lon = AyanamshaAndSolvers.getBodySiderealLongitude(id, t, ayanamsha)
            val sign = floor(lon / 30.0).toInt().coerceIn(0, 11)
            val deg = lon - sign * 30.0
            val kakIdx = floor(deg / 3.75).toInt().coerceIn(0, 7)
            val kakLord = kakshyaOrder[kakIdx]
            val bavBindus = ashtakavarga.bhinnashtakavarga[id]?.getOrNull(sign) ?: 4
            val savBindus = ashtakavarga.sarvashtakavarga.getOrNull(sign) ?: 28

            // Check whether `kakLord` actually contributed a Bindu to `id`'s BAV in `sign`
            val baseSign = natalPos[kakLord] ?: 0
            val houseFromKak = ((sign - baseSign + 12) % 12) + 1
            val kakContributes = houseFromKak in (bavRules[id]?.get(kakLord) ?: intArrayOf())

            val vEn = when {
                bavBindus >= 5 && kakContributes -> "Strong transit ($bavBindus BAV, active Bindu in ${pEn[kakLord]} Kakshya)"
                bavBindus >= 4 && kakContributes -> "Supportive transit ($bavBindus BAV, Bindu present in ${pEn[kakLord]} Kakshya)"
                bavBindus <= 2 -> "Sensitive transit ($bavBindus BAV) — stay mindful & patient"
                else -> "Moderate transit ($bavBindus BAV, ${if (kakContributes) "Bindu active" else "no Bindu"} in ${pEn[kakLord]} Kakshya)"
            }
            val vHi = when {
                bavBindus >= 5 && kakContributes -> "अति शुभ गोचर ($bavBindus अष्टकवर्ग बिन्दु, ${pHi[kakLord]} कक्ष्या में बिन्दु सक्रिय)"
                bavBindus >= 4 && kakContributes -> "सहायक गोचर ($bavBindus बिन्दु, ${pHi[kakLord]} कक्ष्या में शुभ बिन्दु)"
                bavBindus <= 2 -> "संवेदनशील गोचर ($bavBindus बिन्दु) — धैर्य एवं संयम रखें"
                else -> "मध्यम गोचर ($bavBindus बिन्दु, ${pHi[kakLord]} कक्ष्या में ${if (kakContributes) "बिन्दु उपस्थित" else "बिन्दु अनुपस्थित"})"
            }

            KakshyaGocharEntry(
                planetId = id, nameEn = pEn[id] ?: id, nameHi = pHi[id] ?: id,
                transitSignIndex = sign, degreeInSign = round(deg * 100.0) / 100.0,
                bavBindusInSign = bavBindus, savBindusInSign = savBindus,
                kakshyaIndex = kakIdx + 1, kakshyaLordId = kakLord,
                kakshyaLordEn = pEn[kakLord] ?: kakLord, kakshyaLordHi = pHi[kakLord] ?: kakLord,
                kakshyaHasBindu = kakContributes, verdictEn = vEn, verdictHi = vHi
            )
        }
    }

    private fun fmtD(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().format(dateFmt)
    private fun fmtDt(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).format(dateTimeFmt)
    private fun formatDurationCompact(ms: Long): String {
        val totalMin = (ms / 60_000L).coerceAtLeast(1L)
        val days = totalMin / 1440L
        val hrs = (totalMin % 1440L) / 60L
        val mins = totalMin % 60L
        return when {
            days >= 365L -> "${"%.1f".format(days / 365.2425)}y"
            days >= 30L -> "${"%.1f".format(days / 30.436875)}m"
            days >= 1L -> "${days}d ${hrs}h"
            else -> "${hrs}h ${mins}m"
        }
    }
}
