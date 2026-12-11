package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.AyurdayaReport
import com.mahavtaar.panchanga.domain.model.ClassicalDashaPeriod
import com.mahavtaar.panchanga.domain.model.ConditionalDashaSystem
import com.mahavtaar.panchanga.domain.model.DashaSubLevelNode
import com.mahavtaar.panchanga.domain.model.KalachakraAmsaPhalaEntry
import com.mahavtaar.panchanga.domain.model.KalachakraAntardashaEntry
import com.mahavtaar.panchanga.domain.model.KalachakraDashaReport
import com.mahavtaar.panchanga.domain.model.KundliHouseEntry
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.RashiSpecialDashaSystem
import com.mahavtaar.panchanga.domain.model.SpecialLagnaEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.floor
import kotlin.math.round

/**
 * Phase 5 BPHS Complete Dasha Universe (Vol. 1 Ch. 5; Vol. 2 Ch. 46, 49, 51, 61–65):
 * - All 8 Remaining Conditional Nakshatra Dashas with automatic BPHS Ch. 46 eligibility
 * - All 11 Remaining Rashi, Ayurdaya & Special Dashas (Varnada, Kendradi, Brahma, Mandooka,
 *   Yogardha, Drig, Trikona, Panchaswara, Naisargika, Pinda/Amsa/AV, Tara/Sandhya/Pachaka)
 * - Kalachakra Antardashas & 12-Amsa Rashi Phala (Ch. 49, 64–65)
 * - Lazy arbitrary 5-level Vimshottari drill-down (Mahadasha -> Antardasha -> PD -> SD -> Prana)
 */
object BphsExtendedDashaEngine {

    private const val YEAR_MS = 365.24219 * 86_400_000.0
    private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val dateTimeFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    private val pEn = mapOf(
        "sun" to "Sun", "moon" to "Moon", "mars" to "Mars", "mercury" to "Mercury",
        "jupiter" to "Jupiter", "venus" to "Venus", "saturn" to "Saturn", "rahu" to "Rahu", "ketu" to "Ketu"
    )
    private val pHi = mapOf(
        "sun" to "सूर्य", "moon" to "चन्द्र", "mars" to "मङ्गल", "mercury" to "बुध",
        "jupiter" to "बृहस्पति", "venus" to "शुक्र", "saturn" to "शनि", "rahu" to "राहु", "ketu" to "केतु"
    )
    private val signEn = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces"
    )
    private val signHi = listOf(
        "मेष", "वृषभ", "मिथुन", "कर्क", "सिंह", "कन्या",
        "तुला", "वृश्चिक", "धनु", "मकर", "कुम्भ", "मीन"
    )
    private val signLordIds = BphsCoreMathEngine.signLordIds
    private val vimshOrder = listOf(
        "ketu" to 7.0, "venus" to 20.0, "sun" to 6.0, "moon" to 10.0,
        "mars" to 7.0, "rahu" to 18.0, "jupiter" to 16.0, "saturn" to 19.0, "mercury" to 17.0
    )

    private fun fmtD(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().format(dateFmt)
    private fun fmtDt(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).format(dateTimeFmt)
    private fun formatCompactDuration(ms: Long): String {
        val totalHours = (ms / 3_600_000.0).coerceAtLeast(0.1)
        return when {
            totalHours >= 24.0 * 365.0 -> "${"%.1f".format(totalHours / (24.0 * 365.24))}y"
            totalHours >= 24.0 * 30.0 -> "${"%.1f".format(totalHours / (24.0 * 30.43))}m"
            totalHours >= 24.0 -> "${"%.1f".format(totalHours / 24.0)}d"
            else -> "${"%.1f".format(totalHours)}h"
        }
    }

    /**
     * BPHS Ch. 46: Evaluates eligibility & full timelines for all 8 remaining conditional
     * Nakshatra Dashas (Shodashottari through Shat-Trimsha Sama).
     */
    fun computeConditionalDashas(
        siderealLagnaLon: Double,
        lagnaSignIndex: Int,
        d9LagnaSignIndex: Int,
        d12LagnaSignIndex: Int,
        moonLongitude: Double,
        sunLongitude: Double,
        isDayBirth: Boolean,
        planets: List<KundliPlanetEntry>,
        housesD1: List<KundliHouseEntry>,
        birthTimestampMs: Long,
        targetMs: Long
    ): List<ConditionalDashaSystem> {
        val pMap = planets.associateBy { it.id }
        val sunMoonDiff = AyanamshaAndSolvers.normalizeDegrees(moonLongitude - sunLongitude)
        val isShukla = sunMoonDiff < 180.0
        val lagnaDegInSign = AyanamshaAndSolvers.normalizeDegrees(siderealLagnaLon) % 30.0
        val isOddLagna = (lagnaSignIndex % 2) == 0 // 0=Aries(odd), 1=Taurus(even)
        val isSunHora = (isOddLagna && lagnaDegInSign < 15.0) || (!isOddLagna && lagnaDegInSign >= 15.0)
        val isMoonHora = !isSunHora

        val lagnaLord = signLordIds[lagnaSignIndex]
        val seventhLord = signLordIds[(lagnaSignIndex + 6) % 12]
        val tenthLord = signLordIds[(lagnaSignIndex + 9) % 12]
        val lagnaLordHouse = pMap[lagnaLord]?.houseD1 ?: 1
        val seventhLordHouse = pMap[seventhLord]?.houseD1 ?: 7
        val tenthLordHouse = pMap[tenthLord]?.houseD1 ?: 10
        val sunHouse = pMap["sun"]?.houseD1 ?: 1

        val nakExact = AyanamshaAndSolvers.normalizeDegrees(moonLongitude) / (360.0 / 27.0)
        val nak0 = floor(nakExact).toInt().coerceIn(0, 26) // 0=Ashwini..26=Revati
        val remFrac = (1.0 - (nakExact - nak0)).coerceIn(0.0, 1.0)

        fun buildNakshatraCycle(
            prefix: String,
            seq: List<Pair<String, Double>>,
            startNak0: Int,
            reverseCount: Boolean = false
        ): List<ClassicalDashaPeriod> {
            val dist = if (!reverseCount) {
                (nak0 - startNak0 + 27) % 27
            } else {
                (startNak0 - nak0 + 27) % 27
            }
            val startIdx = dist % seq.size
            var cursor = birthTimestampMs
            val out = mutableListOf<ClassicalDashaPeriod>()
            for (i in seq.indices) {
                val (pid, yrs) = seq[(startIdx + i) % seq.size]
                val spanYrs = if (i == 0) yrs * remFrac else yrs
                val endMs = cursor + (spanYrs * YEAR_MS).toLong()
                out += ClassicalDashaPeriod(
                    id = "${prefix}_${i}_$pid",
                    labelEn = pEn[pid] ?: pid,
                    labelHi = pHi[pid] ?: pid,
                    lordPlanetId = pid,
                    startDate = fmtD(cursor),
                    endDate = fmtD(endMs),
                    durationYears = round(spanYrs * 100.0) / 100.0,
                    isCurrent = targetMs in cursor until endMs
                )
                cursor = endMs
            }
            return out
        }

        // 1. Shodashottari (116y) - Start Pushya (7)
        val shodaEligible = ((!isShukla && isDayBirth) || (isShukla && !isDayBirth)) && isMoonHora
        val shoda = ConditionalDashaSystem(
            id = "shodashottari",
            nameEn = "Shodashottari Dasha", nameHi = "षोडशोत्तरी दशा",
            totalYears = 116, isEligible = shodaEligible,
            eligibilityRuleEn = "Krishna Paksha day birth OR Shukla Paksha night birth with Lagna in Moon's Hora.",
            eligibilityRuleHi = "कृष्ण पक्ष में दिन का जन्म या शुक्ल पक्ष में रात्रि जन्म तथा चन्द्र होरा में लग्न।",
            chapterCitation = "BPHS Ch. 46",
            periods = buildNakshatraCycle(
                "shodashottari",
                listOf("sun" to 11.0, "mars" to 12.0, "jupiter" to 13.0, "saturn" to 14.0, "ketu" to 15.0, "moon" to 16.0, "mercury" to 17.0, "venus" to 18.0),
                startNak0 = 7
            )
        )

        // 2. Dwadashottari (112y) - Start Revati (26), reverse count
        val dwadaEligible = d9LagnaSignIndex == 1 || d9LagnaSignIndex == 6 // Taurus / Libra
        val dwada = ConditionalDashaSystem(
            id = "dwadashottari",
            nameEn = "Dwadashottari Dasha", nameHi = "द्वादशोत्तरी दशा",
            totalYears = 112, isEligible = dwadaEligible,
            eligibilityRuleEn = "Ascendant falls in Venus's Navamsha (Taurus or Libra D9 Lagna).",
            eligibilityRuleHi = "लग्न शुक्र के नवांश (वृषभ या तुला नवांश लग्न) में हो।",
            chapterCitation = "BPHS Ch. 46",
            periods = buildNakshatraCycle(
                "dwadashottari",
                listOf("sun" to 7.0, "jupiter" to 9.0, "ketu" to 11.0, "mercury" to 13.0, "rahu" to 15.0, "mars" to 17.0, "saturn" to 19.0, "moon" to 21.0),
                startNak0 = 26, reverseCount = true
            )
        )

        // 3. Panchottari (105y) - Start Anuradha (16)
        val panchaEligible = lagnaSignIndex == 3 && d12LagnaSignIndex == 3 // Cancer D1 & Cancer D12
        val pancha = ConditionalDashaSystem(
            id = "panchottari",
            nameEn = "Panchottari Dasha", nameHi = "पञ्चोत्तरी दशा",
            totalYears = 105, isEligible = panchaEligible,
            eligibilityRuleEn = "Cancer Ascendant AND Cancer Dwadashamsha (D12) Lagna.",
            eligibilityRuleHi = "कर्क लग्न तथा कर्क द्वादशांश (D12) लग्न होने पर।",
            chapterCitation = "BPHS Ch. 46",
            periods = buildNakshatraCycle(
                "panchottari",
                listOf("sun" to 12.0, "mercury" to 13.0, "saturn" to 14.0, "mars" to 15.0, "venus" to 16.0, "moon" to 17.0, "jupiter" to 18.0),
                startNak0 = 16
            )
        )

        // 4. Shatabdhika (100y) - Start Revati (26)
        val shatabEligible = lagnaSignIndex == d9LagnaSignIndex // Vargottama Lagna
        val shatab = ConditionalDashaSystem(
            id = "shatabdhika",
            nameEn = "Shatabdhika Dasha", nameHi = "शताब्दिका दशा",
            totalYears = 100, isEligible = shatabEligible,
            eligibilityRuleEn = "Vargottama Lagna (same sign in Rashi D1 and Navamsha D9).",
            eligibilityRuleHi = "वर्गोत्तम लग्न (राशि D1 और नवांश D9 में एक ही लग्न राशि)।",
            chapterCitation = "BPHS Ch. 46",
            periods = buildNakshatraCycle(
                "shatabdhika",
                listOf("sun" to 5.0, "moon" to 5.0, "venus" to 10.0, "mercury" to 10.0, "jupiter" to 20.0, "mars" to 20.0, "saturn" to 30.0),
                startNak0 = 26
            )
        )

        // 5. Chaturashiti-Sama (84y) - Start Swati (14)
        val chaturaEligible = tenthLordHouse == 10
        val chatura = ConditionalDashaSystem(
            id = "chaturashiti_sama",
            nameEn = "Chaturashiti-Sama Dasha", nameHi = "चतुरशीति-समा दशा",
            totalYears = 84, isEligible = chaturaEligible,
            eligibilityRuleEn = "10th house lord is placed in the 10th house itself.",
            eligibilityRuleHi = "दशमेश स्वयं दशम भाव में स्थित हो।",
            chapterCitation = "BPHS Ch. 46",
            periods = buildNakshatraCycle(
                "chaturashiti_sama",
                listOf("sun" to 12.0, "moon" to 12.0, "mars" to 12.0, "mercury" to 12.0, "jupiter" to 12.0, "venus" to 12.0, "saturn" to 12.0),
                startNak0 = 14
            )
        )

        // 6. Dwisaptati-Sama (72y) - Start Moola (18)
        val dwisapEligible = lagnaLordHouse == 7 || seventhLordHouse == 1
        val dwisap = ConditionalDashaSystem(
            id = "dwisaptati_sama",
            nameEn = "Dwisaptati-Sama Dasha", nameHi = "द्विसप्तति-समा दशा",
            totalYears = 72, isEligible = dwisapEligible,
            eligibilityRuleEn = "Lagna lord in 7th house OR 7th lord in Lagna.",
            eligibilityRuleHi = "लग्नेश सप्तम भाव में हो या सप्तमेश लग्न में स्थित हो।",
            chapterCitation = "BPHS Ch. 46",
            periods = buildNakshatraCycle(
                "dwisaptati_sama",
                listOf("sun" to 9.0, "moon" to 9.0, "mars" to 9.0, "mercury" to 9.0, "jupiter" to 9.0, "venus" to 9.0, "saturn" to 9.0, "rahu" to 9.0),
                startNak0 = 18
            )
        )

        // 7. Shashtihayani (60y) - Start Ashwini (0)
        val shashtiEligible = sunHouse == 1
        val shashti = ConditionalDashaSystem(
            id = "shashtihayani",
            nameEn = "Shashtihayani Dasha", nameHi = "षष्टिहायनी दशा",
            totalYears = 60, isEligible = shashtiEligible,
            eligibilityRuleEn = "Sun is posited in the Ascendant (1st house).",
            eligibilityRuleHi = "सूर्य लग्न (प्रथम भाव) में स्थित हो।",
            chapterCitation = "BPHS Ch. 46",
            periods = buildNakshatraCycle(
                "shashtihayani",
                listOf("jupiter" to 10.0, "sun" to 10.0, "mars" to 10.0, "moon" to 6.0, "mercury" to 6.0, "venus" to 6.0, "saturn" to 6.0, "rahu" to 6.0),
                startNak0 = 0
            )
        )

        // 8. Shat-Trimsha Sama (36y) - Start Shravana (21)
        val shatTrimEligible = (isDayBirth && isSunHora) || (!isDayBirth && isMoonHora)
        val shatTrim = ConditionalDashaSystem(
            id = "shat_trimsha_sama",
            nameEn = "Shat-Trimsha Sama Dasha", nameHi = "षट्त्रिंशा-समा दशा",
            totalYears = 36, isEligible = shatTrimEligible,
            eligibilityRuleEn = "Day birth in Sun's Hora OR Night birth in Moon's Hora.",
            eligibilityRuleHi = "दिन का जन्म सूर्य होरा में या रात्रि का जन्म चन्द्र होरा में।",
            chapterCitation = "BPHS Ch. 46",
            periods = buildNakshatraCycle(
                "shat_trimsha_sama",
                listOf("moon" to 1.0, "sun" to 2.0, "jupiter" to 3.0, "mars" to 4.0, "mercury" to 5.0, "saturn" to 6.0, "venus" to 7.0, "rahu" to 8.0),
                startNak0 = 21
            )
        )

        return listOf(shoda, dwada, pancha, shatab, chatura, dwisap, shashti, shatTrim)
    }

    /**
     * BPHS Ch. 5 & Ch. 46: Computes the 11 remaining classical Rashi, Ayurdaya & Special Dashas:
     * Varnada, Kendradi Rashi, Brahma Graha, Mandooka, Yogardha, Drig, Trikona,
     * Panchaswara, Naisargika, Pinda/Amsa/Ashtakavarga Ayurdaya, and Tara/Sandhya/Pachaka.
     */
    fun computeRashiAndSpecialDashas(
        lagnaSignIndex: Int,
        planets: List<KundliPlanetEntry>,
        specialLagnas: List<SpecialLagnaEntry>,
        ayurdaya: AyurdayaReport?,
        birthTimestampMs: Long,
        targetMs: Long
    ): List<RashiSpecialDashaSystem> {
        val pMap = planets.associateBy { it.id }
        val signCounts = IntArray(12).also { arr -> planets.forEach { arr[it.signIndex]++ } }

        fun charaYearsForSign(signIdx: Int): Double {
            val lordId = signLordIds[signIdx]
            val lordSign = pMap[lordId]?.signIndex ?: signIdx
            val forward = signIdx in setOf(0, 1, 2, 6, 7, 8)
            val dist = if (forward) (lordSign - signIdx + 12) % 12 else (signIdx - lordSign + 12) % 12
            val base = if (dist == 0) 12 else dist
            val exaltBonus = if (pMap[lordId]?.isExaltedOrOwn == true) 1 else 0
            return (base + exaltBonus).coerceIn(1, 12).toDouble()
        }

        fun sthiraYearsForSign(signIdx: Int): Double = when (signIdx % 3) {
            0 -> 7.0 // Movable
            1 -> 8.0 // Fixed
            else -> 9.0 // Dual
        }

        fun buildSignSequence(id: String, signs: List<Int>, yearsFn: (Int) -> Double): List<ClassicalDashaPeriod> {
            var cur = birthTimestampMs
            return signs.map { s ->
                val yrs = yearsFn(s).coerceAtLeast(1.0)
                val end = cur + (yrs * YEAR_MS).toLong()
                ClassicalDashaPeriod(
                    id = "${id}_sign_${s + 1}",
                    labelEn = signEn[s],
                    labelHi = signHi[s],
                    lordPlanetId = "sign_${s + 1}",
                    startDate = fmtD(cur),
                    endDate = fmtD(end),
                    durationYears = round(yrs * 100.0) / 100.0,
                    isCurrent = targetMs in cur until end
                ).also { cur = end }
            }
        }

        val strongStart = if (signCounts[(lagnaSignIndex + 6) % 12] > signCounts[lagnaSignIndex]) {
            (lagnaSignIndex + 6) % 12
        } else lagnaSignIndex

        // 1. Varnada Dasha (Ch. 5)
        val varnadaSign = specialLagnas.firstOrNull { it.id == "varnada_lagna" }?.signIndex ?: lagnaSignIndex
        val varnadaSeq = (0 until 12).map { (varnadaSign + it) % 12 }
        val varnada = RashiSpecialDashaSystem(
            id = "varnada", nameEn = "Varnada Dasha", nameHi = "वर्णद दशा",
            categoryEn = "Special Lagna", categoryHi = "विशेष लग्न", chapterCitation = "BPHS Ch. 5",
            periods = buildSignSequence("varnada", varnadaSeq) { charaYearsForSign(it) }
        )

        // 2. Kendradi Rashi Dasha (Ch. 46)
        val kendradiOrder = listOf(0, 3, 6, 9, 1, 4, 7, 10, 2, 5, 8, 11).map { (strongStart + it) % 12 }
        val kendradi = RashiSpecialDashaSystem(
            id = "kendradi", nameEn = "Kendradi Rashi Dasha", nameHi = "केन्द्रादि राशि दशा",
            categoryEn = "Rashi", categoryHi = "राशि दशा", chapterCitation = "BPHS Ch. 46",
            periods = buildSignSequence("kendradi", kendradiOrder) { charaYearsForSign(it) }
        )

        // 3. Brahma Graha Dasha (Ch. 46)
        val candidateLords = listOf(5, 7, 11).map { signLordIds[(strongStart + it) % 12] }
        val brahmaPlanet = candidateLords.maxByOrNull { id -> pMap[id]?.degreeInSign ?: 0.0 } ?: "jupiter"
        val brahmaSign = pMap[brahmaPlanet]?.signIndex ?: strongStart
        val brahmaSeq = (0 until 12).map { (brahmaSign + it) % 12 }
        val brahma = RashiSpecialDashaSystem(
            id = "brahma", nameEn = "Brahma Graha Dasha", nameHi = "ब्रह्म ग्रह दशा",
            categoryEn = "Longevity Rashi", categoryHi = "आयु राशि दशा", chapterCitation = "BPHS Ch. 46",
            periods = buildSignSequence("brahma", brahmaSeq) { charaYearsForSign(it) }
        )

        // 4. Mandooka Dasha (Frog Leap - 3rd sign jumps)
        val mandookaSigns = mutableListOf<Int>()
        var mCur = strongStart
        repeat(12) {
            mandookaSigns += mCur
            mCur = (mCur + 2) % 12
            if (mCur in mandookaSigns) mCur = (mCur + 1) % 12
        }
        val mandooka = RashiSpecialDashaSystem(
            id = "mandooka", nameEn = "Mandooka Dasha", nameHi = "मण्डूक दशा",
            categoryEn = "Rashi", categoryHi = "राशि दशा", chapterCitation = "BPHS Ch. 46",
            periods = buildSignSequence("mandooka", mandookaSigns) { sthiraYearsForSign(it) }
        )

        // 5. Yogardha Dasha (Half sum of Chara + Sthira)
        val yogardhaSeq = (0 until 12).map { (strongStart + it) % 12 }
        val yogardha = RashiSpecialDashaSystem(
            id = "yogardha", nameEn = "Yogardha Dasha", nameHi = "योगार्ध दशा",
            categoryEn = "Longevity Rashi", categoryHi = "आयु राशि दशा", chapterCitation = "BPHS Ch. 46",
            periods = buildSignSequence("yogardha", yogardhaSeq) { (charaYearsForSign(it) + sthiraYearsForSign(it)) / 2.0 }
        )

        // 6. Drig Dasha (Spiritual/Dharma timing from 9th house & aspected signs)
        val ninthSign = (lagnaSignIndex + 8) % 12
        val drigSeq = mutableListOf(ninthSign)
        for (offset in listOf(3, 6, 9, 1, 4, 7, 10, 2, 5, 8, 11)) {
            val s = (ninthSign + offset) % 12
            if (s !in drigSeq) drigSeq += s
        }
        val drig = RashiSpecialDashaSystem(
            id = "drig", nameEn = "Drig Dasha", nameHi = "दृग् दशा",
            categoryEn = "Spiritual Rashi", categoryHi = "आध्यात्मिक राशि", chapterCitation = "BPHS Ch. 46",
            periods = buildSignSequence("drig", drigSeq) { charaYearsForSign(it) }
        )

        // 7. Trikona Dasha (Strongest of 1, 5, 9)
        val triStart = listOf(lagnaSignIndex, (lagnaSignIndex + 4) % 12, (lagnaSignIndex + 8) % 12)
            .maxByOrNull { signCounts[it] } ?: lagnaSignIndex
        val triSeq = (0 until 12).map { (triStart + it) % 12 }
        val trikona = RashiSpecialDashaSystem(
            id = "trikona", nameEn = "Trikona Dasha", nameHi = "त्रिकोण दशा",
            categoryEn = "Rashi", categoryHi = "राशि दशा", chapterCitation = "BPHS Ch. 46",
            periods = buildSignSequence("trikona", triSeq) { charaYearsForSign(it) }
        )

        // 8. Panchaswara Dasha (5 Swara vowel periods of 12 years each = 60 yrs × 2 cycles)
        val swaras = listOf(
            "a" to ("A-Swara (Bala)" to "अ-स्वर (बाल)"),
            "i" to ("I-Swara (Kumara)" to "इ-स्वर (कुमार)"),
            "u" to ("U-Swara (Yuva)" to "उ-स्वर (युवा)"),
            "e" to ("E-Swara (Vriddha)" to "ए-स्वर (वृद्ध)"),
            "o" to ("O-Swara (Mrityu/Shanta)" to "ओ-स्वर (शान्त)")
        )
        var sCur = birthTimestampMs
        val swaraOffset = (pMap["moon"]?.nakshatraNumber ?: 1) % 5
        val panchaswaraPeriods = (0 until 10).map { i ->
            val (sid, labels) = swaras[(swaraOffset + i) % 5]
            val end = sCur + (12.0 * YEAR_MS).toLong()
            ClassicalDashaPeriod(
                id = "panchaswara_${i}_$sid",
                labelEn = labels.first,
                labelHi = labels.second,
                lordPlanetId = sid,
                startDate = fmtD(sCur),
                endDate = fmtD(end),
                durationYears = 12.0,
                isCurrent = targetMs in sCur until end
            ).also { sCur = end }
        }
        val panchaswara = RashiSpecialDashaSystem(
            id = "panchaswara", nameEn = "Panchaswara Dasha", nameHi = "पञ्चस्वर दशा",
            categoryEn = "Special", categoryHi = "विशेष दशा", chapterCitation = "BPHS Ch. 46",
            periods = panchaswaraPeriods
        )

        // 9. Naisargika Dasha (Natural lifespan planetary periods = 120 yrs)
        val naisOrder = listOf(
            "moon" to 1.0, "mars" to 2.0, "mercury" to 9.0, "venus" to 20.0,
            "jupiter" to 18.0, "sun" to 20.0, "saturn" to 50.0
        )
        var nCur = birthTimestampMs
        val naisPeriods = naisOrder.map { (pid, yrs) ->
            val end = nCur + (yrs * YEAR_MS).toLong()
            ClassicalDashaPeriod(
                id = "naisargika_$pid",
                labelEn = pEn[pid] ?: pid,
                labelHi = pHi[pid] ?: pid,
                lordPlanetId = pid,
                startDate = fmtD(nCur),
                endDate = fmtD(end),
                durationYears = yrs,
                isCurrent = targetMs in nCur until end
            ).also { nCur = end }
        }
        val naisargika = RashiSpecialDashaSystem(
            id = "naisargika", nameEn = "Naisargika Dasha", nameHi = "नैसर्गिक दशा",
            categoryEn = "Ayurdaya", categoryHi = "आयुर्दाय दशा", chapterCitation = "BPHS Ch. 46",
            periods = naisPeriods
        )

        // 10. Pinda / Amsa / Ashtakavarga Ayurdaya Dasha (Proportional to Ayurdaya span)
        val totalSpan = ayurdaya?.pindayuYears?.coerceIn(36.0, 120.0) ?: 78.0
        val pindaWeights = listOf("sun" to 19.0, "moon" to 25.0, "mars" to 15.0, "mercury" to 12.0, "jupiter" to 15.0, "venus" to 21.0, "saturn" to 20.0)
        val wSum = pindaWeights.sumOf { it.second }
        var pCur = birthTimestampMs
        val pindaPeriods = pindaWeights.map { (pid, w) ->
            val yrs = round((totalSpan * (w / wSum)) * 100.0) / 100.0
            val end = pCur + (yrs * YEAR_MS).toLong()
            ClassicalDashaPeriod(
                id = "pinda_ayurdaya_$pid",
                labelEn = pEn[pid] ?: pid,
                labelHi = pHi[pid] ?: pid,
                lordPlanetId = pid,
                startDate = fmtD(pCur),
                endDate = fmtD(end),
                durationYears = yrs,
                isCurrent = targetMs in pCur until end
            ).also { pCur = end }
        }
        val pindaDasha = RashiSpecialDashaSystem(
            id = "pinda_ayurdaya", nameEn = "Pinda / Amsa Ayurdaya Dasha", nameHi = "पिण्ड / अंश आयुर्दाय दशा",
            categoryEn = "Ayurdaya", categoryHi = "आयुर्दाय दशा", chapterCitation = "BPHS Ch. 46 & 71",
            periods = pindaPeriods
        )

        // 11. Tara / Sandhya / Pachaka Dasha (120-year Tara progression from Janma Nakshatra)
        val taraLabels = listOf(
            "Janma" to "जन्म तारा", "Sampat" to "सम्पत् तारा", "Vipat" to "विपत् तारा",
            "Kshema" to "क्षेम तारा", "Pratyak" to "प्रत्यक् तारा", "Sadhana" to "साधना तारा",
            "Naidhana" to "नैधन तारा", "Mitra" to "मित्र तारा", "Ati-Mitra" to "अति-मित्र तारा"
        )
        var tCur = birthTimestampMs
        val taraPeriods = taraLabels.mapIndexed { idx, (en, hi) ->
            val yrs = vimshOrder[idx].second
            val end = tCur + (yrs * YEAR_MS).toLong()
            ClassicalDashaPeriod(
                id = "tara_sandhya_${idx}_${vimshOrder[idx].first}",
                labelEn = "$en (${pEn[vimshOrder[idx].first]})",
                labelHi = "$hi (${pHi[vimshOrder[idx].first]})",
                lordPlanetId = vimshOrder[idx].first,
                startDate = fmtD(tCur),
                endDate = fmtD(end),
                durationYears = yrs,
                isCurrent = targetMs in tCur until end
            ).also { tCur = end }
        }
        val taraDasha = RashiSpecialDashaSystem(
            id = "tara_sandhya", nameEn = "Tara / Sandhya / Pachaka Dasha", nameHi = "तारा / सन्ध्या / पाचक दशा",
            categoryEn = "Special", categoryHi = "विशेष दशा", chapterCitation = "BPHS Ch. 46",
            periods = taraPeriods
        )

        return listOf(varnada, kendradi, brahma, mandooka, yogardha, drig, trikona, panchaswara, naisargika, pindaDasha, taraDasha)
    }

    /**
     * BPHS Ch. 49, 64 & 65: Computes proportional Kalachakra Antardashas and exact classical
     * 12-Amsa Rashi Phala for each period in the native's Kalachakra Dasha.
     */
    fun computeKalachakraAntardashaAndPhala(
        report: KalachakraDashaReport?,
        targetMs: Long
    ): List<KalachakraAmsaPhalaEntry> {
        if (report == null || report.periods.isEmpty()) return emptyList()
        val totalCycleYears = report.paramayushYears.toDouble().coerceAtLeast(83.0)
        fun signIdxFromPeriod(p: ClassicalDashaPeriod): Int {
            val byLabel = signEn.indexOfFirst { p.labelEn.contains(it, ignoreCase = true) }
            if (byLabel in 0..11) return byLabel
            return (p.lordPlanetId.removePrefix("sign_").toIntOrNull()?.minus(1) ?: 0).coerceIn(0, 11)
        }
        fun parseIsoMs(iso: String, fallback: Long): Long = runCatching {
            LocalDate.parse(iso.take(10)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrDefault(fallback)

        val amsaIdx = report.dehaSignIndex.coerceIn(0, 11)
        val rashiPhalaEn = listOf(
            "Aries Amsa/Rashi: Vitality surge, initiative, bold undertakings; watch head/bilious heat.",
            "Taurus: Steady wealth accumulation, agrarian/property gains, pleasant family comforts.",
            "Gemini: Intellectual mastery, writing, trade alliances, travels and eloquent counsel.",
            "Cancer: Domestic peace, maternal grace, emotional fulfillment, aquatic or land gains.",
            "Leo: Leadership authority, governmental recognition, courage and ancestral honor.",
            "Virgo: Analytical precision, scholastic/medical success, resolution of debts and rivals.",
            "Libra: Partnerships, commerce, artistic refinement, marriage harmony and justice.",
            "Scorpio: Deep research, resilience in crises, hidden gains; guard against impulsive friction.",
            "Sagittarius: Dharma, pilgrimage, higher wisdom, mentors and righteous fortune.",
            "Capricorn: Disciplined karma, steady career climb, organizational responsibility.",
            "Aquarius: Social networks, philanthropic gains, unconventional innovation and fulfillment.",
            "Pisces: Spiritual elevation, distant journeys, charity, serene intuition and moksha."
        )
        val rashiPhalaHi = listOf(
            "मेष राशि दशा: पराक्रम, नवीन उद्यम व नेतृत्व में वृद्धि; पित्त व क्रोध से सावधानी रखें।",
            "वृषभ राशि दशा: स्थिर धन संचय, भूमि-सुख, कुटुम्ब में आनंद व भौतिक समृद्धि।",
            "मिथुन राशि दशा: विद्या, लेखन, व्यापार, बुद्धिबल व यात्रा से विशेष लाभ।",
            "कर्क राशि दशा: गृह-सुख, मातृ-कृपा, मानसिक शांति व स्थायी संपत्ति की प्राप्ति।",
            "सिंह राशि दशा: राजकीय सम्मान, अधिकार, तेजस्विता व उच्च पद-प्रतिष्ठा।",
            "कन्या राशि दशा: सूक्ष्म बुद्धि, शिक्षा-चिकित्सा में सफलता व शत्रु-ऋण पर विजय।",
            "तुला राशि दशा: व्यापारिक साझेदारी, दांपत्य सौहार्द, कला व न्यायप्रिय उन्नति।",
            "वृश्चिक राशि दशा: गूढ़ शोध, धैर्य से संकट निवारण व गुप्त लाभ; उतावलेपन से बचें।",
            "धनु राशि दशा: धर्म, तीर्थयात्रा, गुरु-कृपा, उच्च ज्ञान व भाग्योदय।",
            "मकर राशि दशा: कर्मठ परिश्रम, करियर में स्थायी उत्थान व उत्तरदायित्व प्राप्ति।",
            "कुम्भ राशि दशा: जन-संपर्क, सामाजिक लाभ, नवाचार व मनोकामना पूर्ति।",
            "मीन राशि दशा: आध्यात्मिक उन्नति, दूर देश की यात्रा, दान-पुण्य व मोक्ष-चिन्तन।"
        )

        return report.periods.map { md ->
            val rIdx = signIdxFromPeriod(md)
            val mdStartMs = parseIsoMs(md.startDate, targetMs)
            val mdEndMs = parseIsoMs(md.endDate, mdStartMs + (md.durationYears * YEAR_MS).toLong())
            val mdDurationMs = (mdEndMs - mdStartMs).coerceAtLeast(86_400_000L)
            var adCursor = mdStartMs
            val ads = report.periods.map { sub ->
                val subIdx = signIdxFromPeriod(sub)
                val adSpanMs = (mdDurationMs * (sub.durationYears / totalCycleYears)).toLong().coerceAtLeast(86_400_000L)
                val adEnd = (adCursor + adSpanMs).coerceAtMost(mdEndMs)
                KalachakraAntardashaEntry(
                    signIndex = subIdx, signEn = signEn[subIdx], signHi = signHi[subIdx],
                    years = round((adSpanMs / YEAR_MS) * 100.0) / 100.0,
                    startIso = fmtD(adCursor), endIso = fmtD(adEnd),
                    isActive = targetMs in adCursor until adEnd
                ).also { adCursor = adEnd }
            }
            KalachakraAmsaPhalaEntry(
                amsaSignIndex = amsaIdx, amsaNameEn = signEn[amsaIdx], amsaNameHi = signHi[amsaIdx],
                rashiSignIndex = rIdx, rashiNameEn = signEn[rIdx], rashiNameHi = signHi[rIdx],
                phalaEn = rashiPhalaEn[rIdx], phalaHi = rashiPhalaHi[rIdx],
                antardashas = ads
            )
        }
    }

    /** Builds the 9 root Mahadasha nodes for lazy interactive 5-level drill-down. */
    fun buildRootMahadashaNodes(
        moonLongitude: Double,
        birthTimestampMs: Long,
        targetTimestampMs: Long
    ): List<DashaSubLevelNode> {
        val nakExact = AyanamshaAndSolvers.normalizeDegrees(moonLongitude) / (360.0 / 27.0)
        val nakIdx = floor(nakExact).toInt().coerceIn(0, 26)
        val remFrac = (1.0 - (nakExact - nakIdx)).coerceIn(0.0, 1.0)
        val startOrderIdx = nakIdx % 9
        var cur = birthTimestampMs
        return (0 until 9).map { i ->
            val (pid, yrs) = vimshOrder[(startOrderIdx + i) % 9]
            val spanMs = ((if (i == 0) yrs * remFrac else yrs) * YEAR_MS).toLong()
            val end = cur + spanMs
            val (phEn, phHi) = subLevelClassicalNote(level = 1, pid = pid)
            DashaSubLevelNode(
                level = 1, planetId = pid, nameEn = pEn[pid] ?: pid, nameHi = pHi[pid] ?: pid,
                startMs = cur, endMs = end, startIso = fmtD(cur), endIso = fmtD(end),
                durationLabel = formatCompactDuration(spanMs),
                isActive = targetTimestampMs in cur until end,
                phalaEn = phEn, phalaHi = phHi
            ).also { cur = end }
        }
    }

    /**
     * BPHS Ch. 51, 61–63: Lazily expands ANY Vimshottari level (1->2, 2->3, 3->4, 4->5)
     * into its exact 9 proportional sub-periods with Ch. 61–63 sub-level readings.
     */
    fun expandVimshottariSubLevel(
        parent: DashaSubLevelNode,
        targetTimestampMs: Long
    ): List<DashaSubLevelNode> {
        val nextLevel = (parent.level + 1).coerceAtMost(5)
        if (parent.level >= 5) return emptyList()
        val startIdx = vimshOrder.indexOfFirst { it.first == parent.planetId }.takeIf { it >= 0 } ?: 0
        val parentSpanMs = (parent.endMs - parent.startMs).coerceAtLeast(1L)
        var cur = parent.startMs
        return (0 until 9).map { i ->
            val (pid, yrs) = vimshOrder[(startIdx + i) % 9]
            val spanMs = (parentSpanMs * (yrs / 120.0)).toLong().coerceAtLeast(60_000L)
            val end = if (i == 8) parent.endMs else (cur + spanMs).coerceAtMost(parent.endMs)
            val useTime = nextLevel >= 4
            val (phEn, phHi) = subLevelClassicalNote(level = nextLevel, pid = pid)
            DashaSubLevelNode(
                level = nextLevel, planetId = pid, nameEn = pEn[pid] ?: pid, nameHi = pHi[pid] ?: pid,
                startMs = cur, endMs = end,
                startIso = if (useTime) fmtDt(cur) else fmtD(cur),
                endIso = if (useTime) fmtDt(end) else fmtD(end),
                durationLabel = formatCompactDuration(end - cur),
                isActive = targetTimestampMs in cur until end,
                phalaEn = phEn, phalaHi = phHi
            ).also { cur = end }
        }
    }

    /** BPHS Ch. 61–63 Pratyantardasha / Sookshma / Prana planetary themes. */
    private fun subLevelClassicalNote(level: Int, pid: String): Pair<String, String> {
        val lvEn = when (level) {
            1 -> "Mahadasha (Ch. 47)"; 2 -> "Antardasha (Ch. 52-60)"; 3 -> "Pratyantara (Ch. 61)"
            4 -> "Sookshma (Ch. 62)"; else -> "Prana (Ch. 63)"
        }
        val lvHi = when (level) {
            1 -> "महादशा (अ. 47)"; 2 -> "अन्तर्दशा (अ. 52-60)"; 3 -> "प्रत्यन्तर (अ. 61)"
            4 -> "सूक्ष्म दशा (अ. 62)"; else -> "प्राण दशा (अ. 63)"
        }
        return when (pid) {
            "sun" -> "$lvEn: Authority, government favor, vitality & paternal focus; avoid ego friction." to
                "$lvHi: तेज, राजकीय सहयोग, आत्मबल व पिता पक्ष पर प्रभाव; अहं-टकराव से बचें।"
            "moon" -> "$lvEn: Emotional clarity, domestic harmony, liquids/travel & maternal blessings." to
                "$lvHi: मन की प्रसन्नता, गृह-सुख, यात्रा व मातृ-आशीर्वाद की प्राप्ति।"
            "mars" -> "$lvEn: Decisive energy, land/property initiative & courage; guard against haste." to
                "$lvHi: पराक्रम, भूमि-संपत्ति प्रयास व साहस; आवेश व जल्दबाजी से सावधानी।"
            "rahu" -> "$lvEn: Unconventional breakthroughs, foreign links & ambition; stay grounded." to
                "$lvHi: असाधारण अवसर, विदेश संपर्क व महत्वाकांक्षा; भ्रम से बचकर विवेक रखें।"
            "jupiter" -> "$lvEn: Wisdom, dharma, financial growth, mentors & auspicious ceremonies." to
                "$lvHi: ज्ञान, धर्म, आर्थिक वृद्धि, गुरु-कृपा व मांगलिक कार्य सिद्धि।"
            "saturn" -> "$lvEn: Disciplined karma, steady endurance, service & long-term foundations." to
                "$lvHi: कर्मठ अनुशासन, धैर्य, सेवा व दीर्घकालिक आधार का निर्माण।"
            "mercury" -> "$lvEn: Intellect, commerce, communication, learning & diplomatic gains." to
                "$lvHi: बुद्धि-चातुर्य, व्यापार, संवाद, शिक्षा व कूटनीतिक लाभ।"
            "ketu" -> "$lvEn: Spiritual detachment, inner insight, research & letting go of clutter." to
                "$lvHi: आध्यात्मिक वैराग्य, अंतर्दृष्टि, शोध व अनावश्यक मोह से मुक्ति।"
            else -> "$lvEn: Harmony, creativity, comforts, relationships & refined prosperity." to
                "$lvHi: सौन्दर्य, कला, सुख-सुविधा, मधुर संबंध व समृद्धि की प्राप्ति।"
        }
    }
}
