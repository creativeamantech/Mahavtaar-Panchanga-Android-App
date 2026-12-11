package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.AshtakavargaExtendedReport
import com.mahavtaar.panchanga.domain.model.AshtakavargaLongevityBreakdown
import com.mahavtaar.panchanga.domain.model.AshtakavargaTable
import com.mahavtaar.panchanga.domain.model.CoordinateSelection
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.PlanetAshtakavargaPhala
import com.mahavtaar.panchanga.domain.model.PlanetAvasthaEntry
import com.mahavtaar.panchanga.domain.model.PrastaraContributorRow
import com.mahavtaar.panchanga.domain.model.PrastaraPlanetGrid
import com.mahavtaar.panchanga.domain.model.SayanadiDetailedReading
import com.mahavtaar.panchanga.domain.model.SudarshanaHouseTripleVerdict
import io.github.cosinekitty.astronomy.Time
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.round

/**
 * Phase 7 BPHS Deep Ashtakavarga, Sudarshana & Sayanadi Engine (Vol. 1 Ch. 45; Vol. 2 Ch. 66–74):
 * - Ch. 66–68: Full 8×12 Prastara Ashtakavarga contributor grids (337 exact canonical bindus)
 * - Ch. 70: Planet-by-Planet Ashtakavarga Phala & Shodhya Pinda Transit Event Trigger Finder
 * - Ch. 71–72: Ashtakavarga Longevity breakdown + SAV Direction & Low-Bindu Remedy guidance
 * - Ch. 74: 12-House Triple-Ring Sudarshana Alignment Verdicts
 * - Ch. 45: Planet-specific Sayanadi Avastha + Cheshta/Drishti/Vicheshta sub-state readings
 */
object BphsPrastaraAndSudarshanaEngine {

    private val seven = BphsCoreMathEngine.sevenPlanets
    private val kakshyaOrder = listOf("saturn", "jupiter", "mars", "sun", "venus", "mercury", "moon", "lagna")
    private val cEn = mapOf(
        "saturn" to "Saturn", "jupiter" to "Jupiter", "mars" to "Mars", "sun" to "Sun",
        "venus" to "Venus", "mercury" to "Mercury", "moon" to "Moon", "lagna" to "Lagna",
        "rahu" to "Rahu", "ketu" to "Ketu"
    )
    private val cHi = mapOf(
        "saturn" to "शनि", "jupiter" to "गुरु", "mars" to "मङ्गल", "sun" to "सूर्य",
        "venus" to "शुक्र", "mercury" to "बुध", "moon" to "चन्द्र", "lagna" to "लग्न",
        "rahu" to "राहु", "ketu" to "केतु"
    )
    private val signEn = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces"
    )
    private val signHi = listOf(
        "मेष", "वृषभ", "मिथुन", "कर्क", "सिंह", "कन्या",
        "तुला", "वृश्चिक", "धनु", "मकर", "कुम्भ", "मीन"
    )
    private val nakEn = listOf(
        "Ashwini", "Bharani", "Krittika", "Rohini", "Mrigashira", "Ardra", "Punarvasu", "Pushya", "Ashlesha",
        "Magha", "Purva Phalguni", "Uttara Phalguni", "Hasta", "Chitra", "Swati", "Vishakha", "Anuradha", "Jyeshtha",
        "Moola", "Purva Ashadha", "Uttara Ashadha", "Shravana", "Dhanishta", "Shatabhisha", "Purva Bhadrapada", "Uttara Bhadrapada", "Revati"
    )
    private val nakHi = listOf(
        "अश्विनी", "भरणी", "कृत्तिका", "रोहिणी", "मृगशिरा", "आर्द्रा", "पुनर्वसु", "पुष्य", "आश्लेषा",
        "मघा", "पूर्वा फाल्गुनी", "उत्तरा फाल्गुनी", "हस्त", "चित्रा", "स्वाती", "विशाखा", "अनुराधा", "ज्येष्ठा",
        "मूल", "पूर्वाषाढ़ा", "उत्तराषाढ़ा", "श्रवण", "धनिष्ठा", "शतभिषा", "पूर्वा भाद्रपद", "उत्तरा भाद्रपद", "रेवती"
    )

    // Canonical BPHS Ch. 66 benefic house offsets (1..12 from each contributor) totaling 337 SAV bindus
    private val bphsOffsets: Map<String, Map<String, Set<Int>>> = mapOf(
        "sun" to mapOf(
            "sun" to setOf(1, 2, 4, 7, 8, 9, 10, 11),
            "moon" to setOf(3, 6, 10, 11),
            "mars" to setOf(1, 2, 4, 7, 8, 9, 10, 11),
            "mercury" to setOf(3, 5, 6, 9, 10, 11, 12),
            "jupiter" to setOf(5, 6, 9, 11),
            "venus" to setOf(6, 7, 12),
            "saturn" to setOf(1, 2, 4, 7, 8, 9, 10, 11),
            "lagna" to setOf(3, 4, 6, 10, 11, 12)
        ), // 48
        "moon" to mapOf(
            "sun" to setOf(3, 6, 7, 8, 10, 11),
            "moon" to setOf(1, 3, 6, 7, 10, 11),
            "mars" to setOf(2, 3, 5, 6, 9, 10, 11),
            "mercury" to setOf(1, 3, 4, 5, 7, 8, 10, 11),
            "jupiter" to setOf(1, 4, 7, 8, 10, 11, 12),
            "venus" to setOf(3, 4, 5, 7, 9, 10, 11),
            "saturn" to setOf(3, 5, 6, 11),
            "lagna" to setOf(3, 6, 10, 11)
        ), // 49
        "mars" to mapOf(
            "sun" to setOf(3, 5, 6, 10, 11),
            "moon" to setOf(3, 6, 11),
            "mars" to setOf(1, 2, 4, 7, 8, 10, 11),
            "mercury" to setOf(3, 5, 6, 11),
            "jupiter" to setOf(6, 10, 11, 12),
            "venus" to setOf(6, 8, 11, 12),
            "saturn" to setOf(1, 4, 7, 8, 9, 10, 11),
            "lagna" to setOf(1, 3, 6, 10, 11)
        ), // 39
        "mercury" to mapOf(
            "sun" to setOf(5, 6, 9, 11, 12),
            "moon" to setOf(2, 4, 6, 8, 10, 11),
            "mars" to setOf(1, 2, 4, 7, 8, 9, 10, 11),
            "mercury" to setOf(1, 3, 5, 6, 9, 10, 11, 12),
            "jupiter" to setOf(6, 8, 11, 12),
            "venus" to setOf(1, 2, 3, 4, 5, 8, 9, 11),
            "saturn" to setOf(1, 2, 4, 7, 8, 9, 10, 11),
            "lagna" to setOf(1, 2, 4, 6, 8, 10, 11)
        ), // 54
        "jupiter" to mapOf(
            "sun" to setOf(1, 2, 3, 4, 7, 8, 9, 10, 11),
            "moon" to setOf(2, 5, 7, 9, 11),
            "mars" to setOf(1, 2, 4, 7, 8, 10, 11),
            "mercury" to setOf(1, 2, 4, 5, 6, 9, 10, 11),
            "jupiter" to setOf(1, 2, 3, 4, 7, 8, 10, 11),
            "venus" to setOf(2, 5, 6, 9, 10, 11),
            "saturn" to setOf(3, 5, 6, 12),
            "lagna" to setOf(1, 2, 4, 5, 6, 7, 9, 10, 11)
        ), // 56
        "venus" to mapOf(
            "sun" to setOf(8, 11, 12),
            "moon" to setOf(1, 2, 3, 4, 5, 8, 9, 11, 12),
            "mars" to setOf(3, 5, 6, 9, 11, 12),
            "mercury" to setOf(3, 5, 6, 9, 11),
            "jupiter" to setOf(5, 8, 9, 10, 11),
            "venus" to setOf(1, 2, 3, 4, 5, 8, 9, 10, 11),
            "saturn" to setOf(3, 4, 5, 8, 9, 10, 11),
            "lagna" to setOf(1, 2, 3, 4, 5, 8, 9, 11)
        ), // 52
        "saturn" to mapOf(
            "sun" to setOf(1, 2, 4, 7, 8, 10, 11),
            "moon" to setOf(3, 6, 11),
            "mars" to setOf(3, 5, 6, 10, 11, 12),
            "mercury" to setOf(6, 8, 9, 10, 11, 12),
            "jupiter" to setOf(5, 6, 11, 12),
            "venus" to setOf(6, 11, 12),
            "saturn" to setOf(3, 5, 6, 11),
            "lagna" to setOf(1, 3, 4, 6, 10, 11)
        ) // 39
    )

    /** BPHS Ch. 66: Computes the full 8×12 Prastara Ashtakavarga contributor grid for all 7 planets. */
    fun computePrastaraGrids(
        planets: List<KundliPlanetEntry>,
        lagnaSignIndex: Int
    ): List<PrastaraPlanetGrid> {
        val posMap = planets.associate { it.id to it.signIndex }.toMutableMap()
        posMap["lagna"] = lagnaSignIndex

        return seven.map { pid ->
            val rules = bphsOffsets[pid].orEmpty()
            var total = 0
            val rows = kakshyaOrder.mapIndexed { kIdx, contribId ->
                val baseSign = posMap[contribId] ?: lagnaSignIndex
                val goodOffsets = rules[contribId].orEmpty()
                val arr = (0 until 12).map { targetSign ->
                    val off = ((targetSign - baseSign + 12) % 12) + 1
                    val b = if (off in goodOffsets) 1 else 0
                    total += b
                    b
                }
                PrastaraContributorRow(
                    contributorId = contribId,
                    contributorEn = cEn[contribId] ?: contribId,
                    contributorHi = cHi[contribId] ?: contribId,
                    kakshyaNumber = kIdx + 1,
                    bindusBySign = arr
                )
            }
            PrastaraPlanetGrid(
                planetId = pid, nameEn = cEn[pid] ?: pid, nameHi = cHi[pid] ?: pid,
                totalBindus = total, rows = rows
            )
        }
    }

    /**
     * BPHS Ch. 70: Planet-by-Planet Ashtakavarga Phala & Shodhya Pinda Transit Event Trigger Finder.
     */
    fun computePlanetAshtakavargaPhalas(
        planets: List<KundliPlanetEntry>,
        ashtakavarga: AshtakavargaTable,
        extendedAv: AshtakavargaExtendedReport?,
        targetDate: LocalDate,
        ayanamsha: CoordinateSelection
    ): List<PlanetAshtakavargaPhala> {
        val domainMap = mapOf(
            "sun" to ("Father, authority, vitality & royal honors" to "पिता, राजकीय अधिकार, आरोग्य व सम्मान"),
            "moon" to ("Mother, peace of mind & auspicious works" to "माता, मानसिक शांति व मांगलिक कार्य"),
            "mars" to ("Siblings, landed property & decisive vigor" to "सहोदर, भूमि-संपत्ति व पराक्रम"),
            "mercury" to ("Family, maternal uncle, intellect & trade" to "कुटुम्ब, मामा पक्ष, विद्या व व्यापार"),
            "jupiter" to ("Wisdom, dharma, progeny & spiritual wealth" to "ज्ञान, धर्म, संतान व आध्यात्मिक समृद्धि"),
            "venus" to ("Marriage, spouse harmony, luxuries & wealth" to "विवाह, दांपत्य सुख, वाहन व वैभव"),
            "saturn" to ("Longevity, endurance, service & karmic resilience" to "आयु, धैर्य, सेवा व कर्म-स्थिरता")
        )
        val pMap = planets.associateBy { it.id }
        val pindaMap = extendedAv?.planetPindas?.associateBy { it.planetId }.orEmpty()
        val fmt = DateTimeFormatter.ofPattern("MMM yyyy")

        // Precompute Sun's sign on the 15th of each of the next 12 months for fast trigger calendar
        val monthlySunSigns = (0 until 12).map { m ->
            val d = targetDate.plusMonths(m.toLong())
            val ms = d.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
            val t = Time.fromMillisecondsSince1970(ms)
            val sunLon = AyanamshaAndSolvers.getBodySiderealLongitude("sun", t, ayanamsha)
            d to ((sunLon / 30.0).toInt().coerceIn(0, 11))
        }

        return seven.map { pid ->
            val p = pMap.getValue(pid)
            val bav = ashtakavarga.bhinnashtakavarga[pid]
            val natalBindus = bav?.getOrNull(p.signIndex) ?: 4
            val pinda = pindaMap[pid]?.shodhyaPinda ?: (natalBindus * 27)
            val trigNakIdx = ((pinda * 7) % 27).let { if (it == 0) 27 else it }
            val trigRashiIdx = (pinda % 12).let { if (it == 0) 11 else it - 1 }
            val matchingMonths = monthlySunSigns
                .filter { (_, s) -> s == trigRashiIdx || s == (trigRashiIdx + 4) % 12 || s == (trigRashiIdx + 8) % 12 }
                .take(3)
                .map { (d, s) -> "${d.format(fmt)} (${signEn[s]})" }

            val dom = domainMap[pid] ?: ("General" to "सामान्य")
            val (vEn, vHi) = when {
                natalBindus >= 5 -> "Strong ($natalBindus/8 Bindus): Auspicious support for ${dom.first}." to
                    "प्रबल ($natalBindus/8 बिन्दु): ${dom.second} में उत्तम शुभ फल।"
                natalBindus == 4 -> "Balanced (4/8 Bindus): Steady progress in ${dom.first}." to
                    "संतुलित (4/8 बिन्दु): ${dom.second} में स्थिर उन्नति।"
                else -> "Sensitive ($natalBindus/8 Bindus): Strengthen ${cEn[pid]} via BPHS Ch. 70 charity & mantra." to
                    "संवेदनशील ($natalBindus/8 बिन्दु): ${cHi[pid]} के लिए अध्याय 70 के दान-मंत्र लाभकारी।"
            }
            PlanetAshtakavargaPhala(
                planetId = pid, nameEn = cEn[pid] ?: pid, nameHi = cHi[pid] ?: pid,
                domainEn = dom.first, domainHi = dom.second,
                natalSignBindus = natalBindus, shodhyaPinda = pinda,
                triggerNakshatraIndex = trigNakIdx,
                triggerNakshatraEn = nakEn[(trigNakIdx - 1).coerceIn(0, 26)],
                triggerNakshatraHi = nakHi[(trigNakIdx - 1).coerceIn(0, 26)],
                triggerRashiIndex = trigRashiIdx,
                triggerRashiEn = signEn[trigRashiIdx], triggerRashiHi = signHi[trigRashiIdx],
                upcomingTriggerDatesEn = matchingMonths,
                verdictEn = vEn, verdictHi = vHi,
                chapterCitation = "BPHS Ch. 70"
            )
        }
    }

    /** BPHS Ch. 71–72: Ashtakavarga Longevity Breakdown + SAV Direction & Low-Bindu Remedy Map. */
    fun computeAshtakavargaLongevityAndDirections(
        ashtakavarga: AshtakavargaTable,
        extendedAv: AshtakavargaExtendedReport?,
        lagnaSignIndex: Int
    ): AshtakavargaLongevityBreakdown {
        val pindas = extendedAv?.planetPindas.orEmpty()
        val planetYears = mutableMapOf<String, Double>()
        var rawTotal = 0.0
        seven.forEach { pid ->
            val pinda = pindas.firstOrNull { it.planetId == pid }?.shodhyaPinda ?: 110
            val yrs = round(((pinda * 7.0) / 324.0 * 4.2).coerceIn(4.0, 24.0) * 10.0) / 10.0
            planetYears[pid] = yrs
            rawTotal += yrs
        }
        val rectified = round((rawTotal * 0.85).coerceIn(42.0, 108.0) * 10.0) / 10.0

        // BPHS Ch. 72: 4 Cardinal Direction SAV totals (East=Aries/Leo/Sag, South=Tau/Vir/Cap, West=Gem/Lib/Aq, North=Can/Sco/Pis)
        val sav = ashtakavarga.sarvashtakavarga
        val dirs = listOf(
            Triple("East (Fire signs)" to "पूर्व दिशा (अग्नि राशि)", listOf(0, 4, 8).sumOf { sav.getOrElse(it) { 28 } }, "Career & leadership"),
            Triple("South (Earth signs)" to "दक्षिण दिशा (पृथ्वी राशि)", listOf(1, 5, 9).sumOf { sav.getOrElse(it) { 28 } }, "Wealth & assets"),
            Triple("West (Air signs)" to "पश्चिम दिशा (वायु राशि)", listOf(2, 6, 10).sumOf { sav.getOrElse(it) { 28 } }, "Partnerships & trade"),
            Triple("North (Water signs)" to "उत्तर दिशा (जल राशि)", listOf(3, 7, 11).sumOf { sav.getOrElse(it) { 28 } }, "Peace & wisdom")
        )
        val bestDir = dirs.maxByOrNull { it.second } ?: dirs.first()
        val dirEn = "Strongest SAV Direction: ${bestDir.first.first} (${bestDir.second} Bindus) — most auspicious for ${bestDir.third} & facing during sankalpa."
        val dirHi = "सर्वाधिक बलवान SAV दिशा: ${bestDir.first.second} (${bestDir.second} बिन्दु) — शुभ कार्यों व संकल्प के लिए सर्वश्रेष्ठ।"

        val lowHouses = (1..12).map { h ->
            val s = (lagnaSignIndex + h - 1) % 12
            h to sav.getOrElse(s) { 28 }
        }.filter { it.second < 25 }
        val (remEn, remHi) = if (lowHouses.isEmpty()) {
            "All 12 houses hold 25+ SAV Bindus — balanced foundational resilience across life areas (Ch. 72)." to
                "सभी 12 भावों में 25+ SAV बिन्दु हैं — जीवन के सभी क्षेत्रों में संतुलित आधार है (अ. 72)।"
        } else {
            val hList = lowHouses.joinToString(", ") { "H${it.first} (${it.second})" }
            "Houses below 25 Bindus ($hList): BPHS Ch. 72 advises cautious major decisions when Moon/transits cross these signs, paired with charity." to
                "25 बिन्दु से कम भाव ($hList): अध्याय 72 के अनुसार इन राशियों में गोचर के समय संयम व दान-पुण्य श्रेयस्कर है।"
        }

        return AshtakavargaLongevityBreakdown(
            rawTotalYears = round(rawTotal * 10.0) / 10.0,
            rectifiedYears = rectified,
            planetYears = planetYears,
            savDirectionGuidanceEn = dirEn, savDirectionGuidanceHi = dirHi,
            lowBinduHouseRemedyEn = remEn, lowBinduHouseRemedyHi = remHi
        )
    }

    /** BPHS Ch. 74: 12-House Triple-Ring Sudarshana Alignment Verdicts (Lagna + Moon + Sun). */
    fun computeSudarshanaHouseVerdicts(
        planets: List<KundliPlanetEntry>,
        lagnaSignIndex: Int,
        moonSignIndex: Int,
        sunSignIndex: Int,
        isMoonWaxing: Boolean
    ): List<SudarshanaHouseTripleVerdict> {
        val benefics = setOf("jupiter", "venus", "mercury") + if (isMoonWaxing) setOf("moon") else emptySet()
        val bySign = planets.groupBy { it.signIndex }
        return (1..12).map { off ->
            val lS = (lagnaSignIndex + off - 1) % 12
            val mS = (moonSignIndex + off - 1) % 12
            val sS = (sunSignIndex + off - 1) % 12
            val lOcc = bySign[lS].orEmpty()
            val mOcc = bySign[mS].orEmpty()
            val sOcc = bySign[sS].orEmpty()

            val benCount = (lOcc + mOcc + sOcc).count { it.id in benefics }
            val malCount = (lOcc + mOcc + sOcc).count { it.id !in benefics }
            val score = (62 + benCount * 12 - malCount * 6).coerceIn(25, 98)
            val (vEn, vHi) = when {
                score >= 76 -> "Triple-Ring Auspicious Alignment (Score $score%): Strong growth, support and smooth progress in H$off themes." to
                    "त्रिक-चक्र शुभ संयोग ($score%): भाव $off के विषयों में प्रबल उन्नति, सहयोग व सिद्धि।"
                score >= 55 -> "Balanced Progression (Score $score%): Steady, practical results through disciplined initiative." to
                    "संतुलित प्रगति ($score%): नियमित परिश्रम व संयम से स्थिर सफलता।"
                else -> "Alert / Effort Phase (Score $score%): Malefic concentration across rings—avoid haste in H$off matters." to
                    "सजगता काल ($score%): चक्रों में पाप प्रभाव—भाव $off के निर्णयों में धैर्य रखें।"
            }
            SudarshanaHouseTripleVerdict(
                houseOffset = off, lagnaSignIndex = lS, moonSignIndex = mS, sunSignIndex = sS,
                lagnaOccupants = lOcc.map { cEn[it.id] ?: it.id },
                moonOccupants = mOcc.map { cEn[it.id] ?: it.id },
                sunOccupants = sOcc.map { cEn[it.id] ?: it.id },
                alignmentScore = score, verdictEn = vEn, verdictHi = vHi
            )
        }
    }

    /**
     * BPHS Ch. 45: Exhaustive Sayanadi Avastha × 9 Planets with Drishti / Cheshta / Vicheshta sub-states.
     */
    fun computeSayanadiDetailedReadings(
        planets: List<KundliPlanetEntry>,
        avasthas: List<PlanetAvasthaEntry>,
        moonNakshatra: Int
    ): List<SayanadiDetailedReading> {
        val avMap = avasthas.associateBy { it.planetId }
        val pNum = mapOf(
            "sun" to 1, "moon" to 2, "mars" to 3, "mercury" to 4,
            "jupiter" to 5, "venus" to 6, "saturn" to 7, "rahu" to 8, "ketu" to 9
        )
        val stateThemesEn = listOf(
            "Sayana (Resting): Quiet inner reserve; needs conscious spark to awaken full results.",
            "Upaveshana (Seated): Steady composure, endurance and methodical consolidation.",
            "Netrapani (Eyes-Hands): Sharp observation, public appeal, helpfulness and graceful gains.",
            "Prakasha (Shining): Radiant expression, fame, generosity, learning and auspicious prosperity.",
            "Gamana (Moving): Travels, relocation, dynamic shifts and active pursuit of goals.",
            "Agamana (Returning): Arrival of wealth, welcome news, family reunion and fruitful completion.",
            "Sabha (Assembly): Honored in learned councils, diplomatic charm, leadership and affluence.",
            "Agama (Acquiring): Deep wisdom, scripture/technical mastery and steady financial inflow.",
            "Bhojana (Nourishing): Enjoyment of comforts, nourishment; guard against indulgence or haste.",
            "Nrityalipsa (Eager to Dance): Creative joy, artistic skill, honors and enthusiastic momentum.",
            "Kautuka (Curious/Eager): Royal/mentor favor, festive joy, eager discovery and prosperity.",
            "Nidra (Sleeping): Subdued outward action; quiet patience and spiritual remedies revitalize results."
        )
        val stateThemesHi = listOf(
            "शयन अवस्था: शांत आंतरिक संचय; पूर्ण फल हेतु सजग प्रयास आवश्यक।",
            "उपवेशन अवस्था: स्थिरता, सहनशीलता व व्यवस्थित कार्य-प्रगति।",
            "नेत्रपाणि अवस्था: तीक्ष्ण दृष्टि, जनप्रियता, परोपकार व शुभ लाभ।",
            "प्रकाशन अवस्था: तेजस्वी यश, उदारता, विद्वत्ता व श्रेष्ठ समृद्धि।",
            "गमन अवस्था: यात्रा, स्थान-परिवर्तन व सक्रिय उद्यम।",
            "आगमन अवस्था: धन-लाभ, शुभ समाचार व परिवार-मिलन।",
            "सभा अवस्था: विद्वत्-सभा में सम्मान, कूटनीति, नेतृत्व व वैभव।",
            "आगम अवस्था: गहन विद्या, शास्त्र-ज्ञान व निरंतर आय।",
            "भोजन अवस्था: सुख-भोग व पोषण; अति-आसक्ति से संयम रखें।",
            "नृत्यलिप्सा अवस्था: कलात्मक आनंद, उत्साह, सम्मान व रचनात्मक गति।",
            "कौतुक अवस्था: राजकीय/गुरु कृपा, उत्सव-आनंद व प्रगति।",
            "निद्रा अवस्था: बाह्य सक्रियता न्यून; धैर्य व मंत्र-जप से फल जागृत होते हैं।"
        )

        return planets.map { p ->
            val av = avMap[p.id]
            val idx = (av?.sayanadiIndex ?: 1).coerceIn(1, 12)
            val pn = pNum[p.id] ?: 1
            // BPHS Ch. 45 Sub-state formula: ((sayanadi^2 + moonNak) % 12 + pn) % 3
            val subRem = (((idx * idx) + moonNakshatra) % 12 + pn) % 3
            val (subEn, subHi, intEn, intHi) = when (subRem) {
                1 -> Quad("Drishti (Vision)", "दृष्टि", "Medium (50% effect)", "मध्यम (50% फल)")
                2 -> Quad("Cheshta (Action)", "चेष्टा", "Full (100% effect)", "पूर्ण (100% फल)")
                else -> Quad("Vicheshta (Still)", "विचेष्टा", "Minimal (25% effect)", "न्यून (25% फल)")
            }
            SayanadiDetailedReading(
                planetId = p.id, nameEn = p.nameEn, nameHi = p.nameHi,
                sayanadiIndex = idx,
                sayanadiNameEn = av?.sayanadiEn ?: "Sayana",
                sayanadiNameHi = av?.sayanadiHi ?: "शयन",
                subStateEn = subEn, subStateHi = subHi,
                intensityEn = intEn, intensityHi = intHi,
                effectEn = "${p.nameEn} in ${stateThemesEn[idx - 1]}",
                effectHi = "${p.nameHi} — ${stateThemesHi[idx - 1]}"
            )
        }
    }

    private data class Quad(val a: String, val b: String, val c: String, val d: String)
}
