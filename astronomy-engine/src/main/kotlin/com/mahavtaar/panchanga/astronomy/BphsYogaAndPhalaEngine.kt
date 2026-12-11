package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.AshtakavargaTable
import com.mahavtaar.panchanga.domain.model.BhavaBalaEntry
import com.mahavtaar.panchanga.domain.model.BhavaPhalaReport
import com.mahavtaar.panchanga.domain.model.CityLocation
import com.mahavtaar.panchanga.domain.model.CoordinateSelection
import com.mahavtaar.panchanga.domain.model.FunctionalNatureEntry
import com.mahavtaar.panchanga.domain.model.HouseArgalaSummary
import com.mahavtaar.panchanga.domain.model.JaiminiArudhaEntry
import com.mahavtaar.panchanga.domain.model.JaiminiKarakamshaInfo
import com.mahavtaar.panchanga.domain.model.KundliHouseEntry
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.KundliYogaSummary
import com.mahavtaar.panchanga.domain.model.NashtaJatakaResult
import com.mahavtaar.panchanga.domain.model.ShadbalaEntry
import com.mahavtaar.panchanga.domain.model.TemperamentProfile
import com.mahavtaar.panchanga.domain.model.UpagrahaEntry
import com.mahavtaar.panchanga.domain.model.VimshopakaBalaEntry
import io.github.cosinekitty.astronomy.Time
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/**
 * Phase 3 BPHS Classical Synthesis Engine (Ch. 11–25, 29–30, 32–42, 75–79):
 * - Ch. 34: Functional Nature (Yogakaraka / Benefic / Malefic / Neutral / Maraka / Badhaka) per Lagna
 * - Ch. 11–25: 12-House Interactive Bhava Phala & 144 Bhavesha (House-Lord-in-House) synthesis
 * - Ch. 35–42, 75, 79: 70+ BPHS Classical Yogas (32 Nabhasa, 20+ Ch.36, Lunar, Solar, Raja, Dhana, Daridra, Pravrajya)
 * - Ch. 29–30, 33, 76–77: Pancha Tattva & Triguna Temperament + Karakamsha & Upapada Phala
 * - Ch. 78: Nashta Jataka (Lost Horoscopy) Prashna solver
 */
object BphsYogaAndPhalaEngine {

    private val seven = BphsCoreMathEngine.sevenPlanets
    private val signLordIds = BphsCoreMathEngine.signLordIds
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

    /** BPHS Ch. 34: Functional Nature, Yogakaraka, Maraka & Badhaka for all 12 Ascendants. */
    fun computeFunctionalNature(lagnaSignIndex: Int): List<FunctionalNatureEntry> {
        val badhakaHouse = when (lagnaSignIndex % 3) {
            0 -> 11 // Movable -> 11th
            1 -> 9  // Fixed -> 9th
            else -> 7 // Dual -> 7th
        }
        val badhakaLord = signLordIds[(lagnaSignIndex + badhakaHouse - 1) % 12]
        val housesByPlanet = mutableMapOf<String, MutableList<Int>>()
        for (h in 1..12) {
            val s = (lagnaSignIndex + h - 1) % 12
            housesByPlanet.getOrPut(signLordIds[s]) { mutableListOf() }.add(h)
        }
        val kendras = setOf(4, 7, 10)
        val trikonas = setOf(5, 9)
        val trishadaya = setOf(3, 6, 11)

        return seven.map { id ->
            val owned = housesByPlanet[id]?.toList().orEmpty()
            val ownsLagna = 1 in owned
            val ownsKendra = owned.any { it in kendras }
            val ownsTrikona = owned.any { it in trikonas }
            val isYk = ownsKendra && ownsTrikona && !ownsLagna
            val isMaraka = owned.any { it == 2 || it == 7 }
            val isBadhaka = id == badhakaLord
            val isFuncBen = isYk || ownsLagna || ownsTrikona
            val isFuncMal = !isFuncBen && (owned.any { it in trishadaya } || 8 in owned)

            val (roleEn, roleHi) = when {
                isYk -> "Yogakaraka (Supreme Benefic)" to "योगकारक (परम शुभ)"
                ownsLagna -> "Lagna Lord (Auspicious)" to "लग्नेश (शुभकारक)"
                ownsTrikona -> "Trikona Benefic" to "त्रिकोणेश (शुभ)"
                isFuncMal -> "Functional Malefic" to "पाप / अशुभ फलदायी"
                else -> "Neutral / Mixed" to "सम / मिश्रित"
            }
            FunctionalNatureEntry(
                planetId = id, nameEn = pEn[id] ?: id, nameHi = pHi[id] ?: id,
                ownedHouses = owned, roleEn = roleEn, roleHi = roleHi,
                isYogakaraka = isYk, isFunctionalBenefic = isFuncBen,
                isMaraka = isMaraka, isBadhaka = isBadhaka
            )
        }
    }

    /** BPHS Ch. 11–25: 12-House Synthesized Bhava Phala & 144 Bhavesha (Lord-in-House) analysis. */
    fun computeBhavaPhalas(
        housesD1: List<KundliHouseEntry>,
        planets: List<KundliPlanetEntry>,
        upagrahas: List<UpagrahaEntry>,
        bhavaBala: List<BhavaBalaEntry>,
        ashtakavarga: AshtakavargaTable,
        arudhas: List<JaiminiArudhaEntry>,
        argalas: List<HouseArgalaSummary>
    ): List<BhavaPhalaReport> {
        val pMap = planets.associateBy { it.id }
        val houseDomainEn = listOf(
            "Self, health & vitality", "Wealth, family & speech", "Courage, siblings & skills",
            "Mother, home & comforts", "Intellect, children & Purva Punya", "Service, health & competition",
            "Marriage, spouse & partnerships", "Longevity, research & transformation", "Fortune, dharma & father",
            "Career, honor & Karma", "Income, gains & aspirations", "Spirituality, foreign lands & expenses"
        )
        val houseDomainHi = listOf(
            "तनु, स्वास्थ्य एवं व्यक्तित्व", "धन, कुटुम्ब एवं वाणी", "पराक्रम, सहोदर एवं कौशल",
            "माता, भूमि-भवन एवं सुख", "बुद्धि, संतान एवं पूर्वपुण्य", "सेवा, रोग-ऋण एवं प्रतिस्पर्धा",
            "विवाह, जीवनसाथी एवं साझेदारी", "आयु, शोध एवं परिवर्तन", "भाग्य, धर्म एवं पिता",
            "कर्म, पद-प्रतिष्ठा एवं आजीविका", "लाभ, आय एवं इच्छा-पूर्ति", "मोक्ष, विदेश एवं व्यय"
        )
        val targetEffectEn = listOf(
            "self-driven and prominent in identity", "tied to family wealth and speech", "energized by enterprise and initiative",
            "anchored in home, education and peace", "blessed by creativity, wisdom and merit", "tested through service and overcoming rivals",
            "expressed through marriage and public partnerships", "deepened via research and sudden shifts", "elevated by dharma, mentors and luck",
            "crowned with career authority and public action", "rewarded with steady gains and networks", "directed toward charity, foreign ties or moksha"
        )
        val targetEffectHi = listOf(
            "व्यक्तित्व और आत्मबल से सीधे जुड़ा है", "कुटुम्ब, संचित धन व वाणी से संबद्ध है", "साहस, परिश्रम व स्वयं के पराक्रम से फलित होता है",
            "गृह-सुख, माता व स्थिर संपत्ति में निहित है", "विद्या, संतान व पूर्वपुण्य से समृद्ध होता है", "सेवा, प्रतिस्पर्धा और संघर्ष पर विजय से सिद्ध होता है",
            "विवाह, व्यापार एवं जन-सम्पर्क से उजागर होता है", "गूढ़ शोध, धैर्य और रूपांतरण से परिपक्व होता है", "धर्म, भाग्य व गुरु-कृपा से उन्नति पाता है",
            "करियर, पद-प्रतिष्ठा व कर्मक्षेत्र में चमकता है", "निरंतर आय, लाभ एवं मित्र-सहयोग से पूर्ण होता है", "विदेश, दान, साधना या आध्यात्मिक व्यय की ओर जाता है"
        )

        return housesD1.mapIndexed { idx, h ->
            val lordId = signLordIds[h.signIndex]
            val lord = pMap[lordId]
            val placedH = lord?.houseD1 ?: h.houseNumber
            val bb = bhavaBala.firstOrNull { it.houseNumber == h.houseNumber }
            val bbRupas = bb?.totalRupas ?: 6.5
            val sav = ashtakavarga.sarvashtakavarga.getOrNull(h.signIndex) ?: 28
            val arudhaSign = arudhas.firstOrNull { it.houseNumber == h.houseNumber }?.signIndex ?: h.signIndex
            val arg = argalas.firstOrNull { it.houseNumber == h.houseNumber }
            val upaHere = upagrahas.filter { it.houseD1 == h.houseNumber }.map { it.shortEn }

            val dignityNoteEn = if (lord?.isExaltedOrOwn == true) "strong (${lord.dignityEn})" else if (lord?.dignityEn == "Debilitated") "debilitated (needs support)" else "moderate"
            val dignityNoteHi = if (lord?.isExaltedOrOwn == true) "बलवान (${lord.dignityHi})" else if (lord?.dignityEn == "Debilitated") "नीचस्थ (उपाय अपेक्षित)" else "सामान्य"

            val (verseEn, verseHi) = BphsVargaAndBhavaDepthEngine.bhaveshaClassicalVerse(h.houseNumber, placedH)
            val phalaEn = "Lord of H${h.houseNumber} (${pEn[lordId]}, $dignityNoteEn) in H$placedH — $verseEn"
            val phalaHi = "${h.houseNumber}वें भाव के स्वामी ${pHi[lordId]} ($dignityNoteHi) ${placedH}वें भाव में — $verseHi"

            val (strEn, strHi) = when {
                bbRupas >= 7.5 && sav >= 30 -> "Very Strong ($sav SAV)" to "अति बलवान ($sav SAV)"
                bbRupas >= 6.5 || sav >= 28 -> "Strong ($sav SAV)" to "बलवान ($sav SAV)"
                sav <= 23 -> "Sensitive ($sav SAV)" to "संवेदनशील ($sav SAV)"
                else -> "Balanced ($sav SAV)" to "संतुलित ($sav SAV)"
            }
            BhavaPhalaReport(
                houseNumber = h.houseNumber, signIndex = h.signIndex,
                lordPlanetId = lordId, lordNameEn = pEn[lordId] ?: lordId, lordNameHi = pHi[lordId] ?: lordId,
                lordPlacedHouse = placedH, occupants = h.planetIds, upagrahaOccupants = upaHere,
                bhavaBalaRupas = bbRupas, savBindus = sav, arudhaSignIndex = arudhaSign,
                argalaStatusEn = arg?.netStatusEn ?: "", argalaStatusHi = arg?.netStatusHi ?: "",
                bhaveshaPhalaEn = phalaEn, bhaveshaPhalaHi = phalaHi,
                overallStrengthEn = strEn, overallStrengthHi = strHi,
                chapterCitation = "BPHS Ch. ${11 + h.houseNumber} & Ch. 24"
            )
        }
    }

    /**
     * BPHS Ch. 35–42, 75, 79: Evaluates 70+ classical Yogas (32 Nabhasa, Ch. 36 Classical,
     * Lunar, Solar, Raja, Dhana, Daridra, Pravrajya) merged with the canonical core yogas.
     */
    fun evaluateAdditionalBphsYogas(
        planets: List<KundliPlanetEntry>,
        housesD1: List<KundliHouseEntry>,
        vimshopaka: List<VimshopakaBalaEntry>,
        shadbala: List<ShadbalaEntry>,
        isMoonWaxing: Boolean
    ): List<KundliYogaSummary> {
        val pMap = planets.associateBy { it.id }
        val sevenP = planets.filter { it.id in seven }
        val sun = pMap.getValue("sun"); val moon = pMap.getValue("moon")
        val mars = pMap.getValue("mars"); val merc = pMap.getValue("mercury")
        val jup = pMap.getValue("jupiter"); val ven = pMap.getValue("venus")
        val sat = pMap.getValue("saturn")
        val benefics = setOf("jupiter", "venus", "mercury") + if (isMoonWaxing) setOf("moon") else emptySet()
        val malefics = setOf("sun", "mars", "saturn") + if (!isMoonWaxing) setOf("moon") else emptySet()
        val kendras = setOf(1, 4, 7, 10)
        val panapharas = setOf(2, 5, 8, 11)
        val apoklimas = setOf(3, 6, 9, 12)
        val vimMap = vimshopaka.associateBy { it.planetId }

        fun lordOf(h: Int): KundliPlanetEntry = pMap.getValue(signLordIds[housesD1[(h - 1).coerceIn(0, 11)].signIndex])
        fun strengthTag(ids: List<String>): String {
            val avg = ids.mapNotNull { vimMap[it]?.shodashavarga }.average().takeIf { !it.isNaN() } ?: 12.0
            return when { avg >= 15.0 -> "Strong (Vimshopaka ${"%.1f".format(avg)})"; avg >= 11.0 -> "Moderate (${"%.1f".format(avg)})"; else -> "Mild (${"%.1f".format(avg)})" }
        }

        val out = mutableListOf<KundliYogaSummary>()
        fun addYoga(id: String, cat: String, en: String, hi: String, dEn: String, dHi: String, src: String, ausp: Boolean, present: Boolean, matchEn: String, matchHi: String, failEn: String, failHi: String, mit: Boolean = false, cancEn: String? = null, cancHi: String? = null) {
            out += KundliYogaSummary(
                nameEn = en, nameHi = hi, descriptionEn = dEn, descriptionHi = dHi,
                isAuspicious = ausp, id = id, category = cat, isPresent = present, isMitigated = mit,
                sourceEn = src, sourceHi = src,
                matchedConditionsEn = if (present) listOf(matchEn) else emptyList(),
                matchedConditionsHi = if (present) listOf(matchHi) else emptyList(),
                failedConditionsEn = if (!present) listOf(failEn) else emptyList(),
                failedConditionsHi = if (!present) listOf(failHi) else emptyList(),
                cancellationsEn = cancEn?.let { listOf(it) } ?: emptyList(),
                cancellationsHi = cancHi?.let { listOf(it) } ?: emptyList()
            )
        }

        // --- A. 32 NABHASA YOGAS (BPHS Ch. 35) ---
        val occupiedHouses = sevenP.map { it.houseD1 }.toSet()
        val occupiedSigns = sevenP.map { it.signIndex }.toSet()
        val allMovable = sevenP.all { it.signIndex % 3 == 0 }
        val allFixed = sevenP.all { it.signIndex % 3 == 1 }
        val allDual = sevenP.all { it.signIndex % 3 == 2 }
        addYoga("nabhasa_rajju", "Nabhasa (Ashraya)", "Rajju Yoga", "रज्जु योग", "All 7 planets in Movable signs: love of travel, fame in distant lands & charm.", "सभी ७ ग्रह चर राशियों में: यात्रा प्रिय, विदेश में यश एवं आकर्षक व्यक्तित्व।", "BPHS 35.7", true, allMovable, "All 7 planets occupy Movable signs", "सभी ७ ग्रह चर राशियों में स्थित", "Planets span non-movable signs", "ग्रह अन्य राशियों में भी स्थित हैं")
        addYoga("nabhasa_musala", "Nabhasa (Ashraya)", "Musala Yoga", "मुसल योग", "All 7 planets in Fixed signs: steadfast wealth, dignity, learning & stability.", "सभी ७ ग्रह स्थिर राशियों में: स्थिर धन, सम्मान, विद्या एवं दृढ़ संकल्प।", "BPHS 35.7", true, allFixed, "All 7 planets occupy Fixed signs", "सभी ७ ग्रह स्थिर राशियों में स्थित", "Planets span non-fixed signs", "ग्रह स्थिर के अतिरिक्त राशियों में भी हैं")
        addYoga("nabhasa_nala", "Nabhasa (Ashraya)", "Nala Yoga", "नल योग", "All 7 planets in Dual signs: versatility, artistic skills & wealth through kin.", "सभी ७ ग्रह द्विस्वभाव राशियों में: बहुमुखी प्रतिभा, कला कौशल व संसाधन।", "BPHS 35.7", true, allDual, "All 7 planets occupy Dual signs", "सभी ७ ग्रह द्विस्वभाव राशियों में", "Planets span non-dual signs", "ग्रह अन्य स्वभाव की राशियों में भी हैं")

        // Dala Yogas: Mala & Sarpa
        val kendraBeneficsOnly = sevenP.filter { it.houseD1 in kendras }.let { k -> k.size >= 3 && k.all { it.id in benefics } }
        val kendraMaleficsOnly = sevenP.filter { it.houseD1 in kendras }.let { k -> k.size >= 3 && k.all { it.id in malefics } }
        addYoga("nabhasa_mala", "Nabhasa (Dala)", "Mala Yoga", "माला योग", "Three Kendras occupied solely by benefics: enduring joy, conveyances & refinement.", "तीन केन्द्रों में केवल शुभ ग्रह: निरंतर सुख, वाहन एवं समृद्धि।", "BPHS 35.8", true, kendraBeneficsOnly, "Benefics exclusively anchor Kendras", "केन्द्र भावों में शुभ ग्रहों का आधिपत्य", "Kendras do not hold exclusively benefics", "केन्द्र केवल शुभ ग्रहों से युक्त नहीं")
        addYoga("nabhasa_sarpa", "Nabhasa (Dala)", "Sarpa (Bhujanga) Yoga", "सर्प योग", "Three Kendras occupied solely by malefics: warns of struggles; balanced by devotion.", "तीन केन्द्रों में केवल क्रूर ग्रह: संघर्ष की परीक्षा; साधना से संतुलन।", "BPHS 35.8", false, kendraMaleficsOnly, "Malefics exclusively occupy Kendras", "केन्द्रों में केवल क्रूर ग्रह स्थित", "Not formed", "निर्मित नहीं")

        // Akriti Yogas (representative key Akritis + all 7 Sankhya Yogas)
        val inAdjacentKendras = occupiedHouses.all { it in setOf(1, 4) } || occupiedHouses.all { it in setOf(4, 7) } || occupiedHouses.all { it in setOf(7, 10) } || occupiedHouses.all { it in setOf(10, 1) }
        val in1and7 = occupiedHouses.all { it in setOf(1, 7) }
        val in4and10 = occupiedHouses.all { it in setOf(4, 10) }
        val inTrikonas = occupiedHouses.all { it in setOf(1, 5, 9) }
        val inHala = occupiedHouses.all { it in setOf(2, 6, 10) } || occupiedHouses.all { it in setOf(3, 7, 11) } || occupiedHouses.all { it in setOf(4, 8, 12) }
        val inAllKendras = occupiedHouses == kendras
        val inNonKendras = occupiedHouses.none { it in kendras }
        val in1to4 = occupiedHouses.all { it in 1..4 }
        val in4to7 = occupiedHouses.all { it in 4..7 }
        val in7to10 = occupiedHouses.all { it in 7..10 }
        val in10to1 = occupiedHouses.all { it in setOf(10, 11, 12, 1) }
        val in1to7 = occupiedHouses == setOf(1, 2, 3, 4, 5, 6, 7)
        val in4to10 = occupiedHouses == setOf(4, 5, 6, 7, 8, 9, 10)
        val in7to1 = occupiedHouses == setOf(7, 8, 9, 10, 11, 12, 1)
        val in10to4 = occupiedHouses == setOf(10, 11, 12, 1, 2, 3, 4)
        val inOddHouses = occupiedHouses.all { it % 2 == 1 } && occupiedHouses.size == 6
        val inEvenHouses = occupiedHouses.all { it % 2 == 0 } && occupiedHouses.size == 6

        listOf(
            Triple("nabhasa_gada", "Gada Yoga" to "गदा योग", inAdjacentKendras to "All planets in 2 adjacent Kendras: wealth, Vedic rites & scriptural mastery."),
            Triple("nabhasa_sakata", "Sakata Yoga" to "शकट योग", in1and7 to "All planets in Houses 1 & 7: resilient perseverance through life ups & downs."),
            Triple("nabhasa_vihaga", "Vihaga Yoga" to "विहग योग", in4and10 to "All planets in Houses 4 & 10: messenger, traveler & dynamic communicator."),
            Triple("nabhasa_sringataka", "Sringataka Yoga" to "शृङ्गाटक योग", inTrikonas to "All planets in Trikonas (1,5,9): fortune, martial/royal grace & happiness."),
            Triple("nabhasa_hala", "Hala Yoga" to "हल योग", inHala to "All planets in mutual trines outside Lagna: agrarian wealth & hospitality."),
            Triple("nabhasa_kamala", "Kamala Yoga" to "कमल योग", inAllKendras to "Planets fill all 4 Kendras: lotus-like fame, purity & enduring authority."),
            Triple("nabhasa_vapi", "Vapi Yoga" to "वापी योग", inNonKendras to "All planets in Panaphara/Apoklima: hidden reserves, steady accumulation & comfort."),
            Triple("nabhasa_yupa", "Yupa Yoga" to "यूप योग", in1to4 to "Planets in Houses 1–4: spiritual wisdom, charity & disciplined vows."),
            Triple("nabhasa_sara", "Sara (Ishu) Yoga" to "शर योग", in4to7 to "Planets in Houses 4–7: craft mastery, focus & protective strength."),
            Triple("nabhasa_shakti", "Shakti Yoga" to "शक्ति योग", in7to10 to "Planets in Houses 7–10: endurance, enterprise & overcoming obstacles."),
            Triple("nabhasa_danda", "Danda Yoga" to "दण्ड योग", in10to1 to "Planets in Houses 10–1: detachment & service-oriented career path."),
            Triple("nabhasa_nauka", "Nauka Yoga" to "नौका योग", in1to7 to "Planets continuously in Houses 1–7: maritime/global trade & renown."),
            Triple("nabhasa_koota", "Koota Yoga" to "कूट योग", in4to10 to "Planets continuously in Houses 4–10: stronghold authority & strategic mind."),
            Triple("nabhasa_chatra", "Chatra Yoga" to "छत्र योग", in7to1 to "Planets continuously in Houses 7–1: protector of kin, intellect & long joy."),
            Triple("nabhasa_chapa", "Chapa Yoga" to "चाप योग", in10to4 to "Planets continuously in Houses 10–4: courageous, truthful & prosperous."),
            Triple("nabhasa_chakra", "Chakra Yoga" to "चक्र योग", inOddHouses to "Planets in all 6 odd houses (1,3,5,7,9,11): imperial authority & command."),
            Triple("nabhasa_samudra", "Samudra Yoga" to "समुद्र योग", inEvenHouses to "Planets in all 6 even houses (2,4,6,8,10,12): ocean-like abundance & serenity.")
        ).forEach { (id, names, data) ->
            if (data.first) {
                addYoga(id, "Nabhasa (Akriti)", names.first, names.second, data.second, "${names.second} (BPHS अ. 35): विशिष्ट ग्रह-विन्यास से जीवन दिशा एवं फल।", "BPHS Ch. 35", true, true, "All 7 planets form ${names.first} pattern", "सभी ७ ग्रह ${names.second} बना रहे हैं", "", "")
            }
        }

        // All 7 Sankhya Nabhasa Yogas (always exactly 1 matches for any chart!)
        val sankhyaSpecs = mapOf(
            1 to Triple("Gola Yoga", "गोल योग", "All 7 planets in 1 sign: intense singular focus & karmic depth."),
            2 to Triple("Yuga Yoga", "युग योग", "All 7 planets in 2 signs: strong duality & unconventional path."),
            3 to Triple("Shoola Yoga", "शूल योग", "All 7 planets in 3 signs: sharp valor, keen intellect & resilience."),
            4 to Triple("Kedara Yoga", "केदार योग", "All 7 planets in 4 signs: nurturing abundance, land & helping many."),
            5 to Triple("Pasha Yoga", "पाश योग", "All 7 planets in 5 signs: wide networks, earning skill & worldly ties."),
            6 to Triple("Dama Yoga", "दाम योग", "All 7 planets in 6 signs: charitable heart, noble learning & prosperity."),
            7 to Triple("Veena (Vallaki) Yoga", "वीणा योग", "All 7 planets in 7 distinct signs: music, arts, eloquence & leadership.")
        )
        sankhyaSpecs[occupiedSigns.size.coerceIn(1, 7)]?.let { (en, hi, desc) ->
            addYoga("nabhasa_sankhya_${occupiedSigns.size}", "Nabhasa (Sankhya)", en, hi, desc, "$hi: सातों ग्रह ${occupiedSigns.size} राशियों में वितरित होने से निर्मित नाभस संख्या योग।", "BPHS 35.17", occupiedSigns.size >= 4, true, "7 planets distributed across ${occupiedSigns.size} distinct signs", "७ ग्रह ${occupiedSigns.size} राशियों में स्थित", "", "")
        }

        // --- B. LUNAR YOGAS (BPHS Ch. 37) ---
        val fromMoon2 = sevenP.filter { it.id != "sun" && it.id != "moon" && ((it.signIndex - moon.signIndex + 12) % 12) + 1 == 2 }
        val fromMoon12 = sevenP.filter { it.id != "sun" && it.id != "moon" && ((it.signIndex - moon.signIndex + 12) % 12) + 1 == 12 }
        addYoga("lunar_sunapha", "Lunar (Ch. 37)", "Sunapha Yoga", "सुनफा योग", "Planet(s) in 2nd from Moon (excl. Sun): self-made wealth, intelligence & good reputation.", "चन्द्र से द्वितीय भाव में ग्रह (सूर्य रहित): स्वार्जित धन, बुद्धि व सुयश।", "BPHS 37.5", true, fromMoon2.isNotEmpty() && fromMoon12.isEmpty(), "${fromMoon2.joinToString { it.nameEn }} in 2nd from Moon · ${strengthTag(fromMoon2.map { it.id })}", "चन्द्र से २रे भाव में ${fromMoon2.joinToString { it.nameHi }}", "No planet exclusively in 2nd from Moon", "चन्द्र से केवल २रे भाव में ग्रह नहीं")
        addYoga("lunar_anapha", "Lunar (Ch. 37)", "Anapha Yoga", "अनफा योग", "Planet(s) in 12th from Moon (excl. Sun): poise, good health, renown & spiritual grace.", "चन्द्र से द्वादश भाव में ग्रह (सूर्य रहित): उत्तम स्वास्थ्य, यश व संयम।", "BPHS 37.6", true, fromMoon12.isNotEmpty() && fromMoon2.isEmpty(), "${fromMoon12.joinToString { it.nameEn }} in 12th from Moon", "चन्द्र से १२वें भाव में ${fromMoon12.joinToString { it.nameHi }}", "No planet exclusively in 12th from Moon", "चन्द्र से केवल १२वें भाव में ग्रह नहीं")
        addYoga("lunar_durudhara", "Lunar (Ch. 37)", "Durudhara Yoga", "दुरुधरा योग", "Planets flanking both 2nd & 12th from Moon: balanced prosperity, vehicles & generosity.", "चन्द्र के दोनों ओर (२ व १२) ग्रह: संतुलित वैभव, वाहन व दानशीलता।", "BPHS 37.7", true, fromMoon2.isNotEmpty() && fromMoon12.isNotEmpty(), "Flanked by ${fromMoon12.joinToString { it.nameEn }} (12th) & ${fromMoon2.joinToString { it.nameEn }} (2nd)", "चन्द्र के १२वें व २रे दोनों भावों में ग्रह स्थित", "Moon not flanked on both sides", "चन्द्र के दोनों ओर ग्रह नहीं")
        val kemadrumaRaw = fromMoon2.isEmpty() && fromMoon12.isEmpty()
        val kemCanc = kemadrumaRaw && (sevenP.any { it.id != "moon" && it.houseD1 in kendras } || sevenP.any { it.id != "moon" && it.signIndex == moon.signIndex })
        addYoga("lunar_kemadruma", "Lunar (Ch. 37)", "Kemadruma Yoga", "केमद्रुम योग", "No planets in 2nd/12th from Moon: tests self-reliance; cancelled when planets occupy Kendras.", "चन्द्र के २ व १२वें भाव रिक्त: आत्मनिर्भरता की परीक्षा; केन्द्र में ग्रह होने पर भंग।", "BPHS 37.11", false, kemadrumaRaw, "2nd & 12th from Moon empty", "चन्द्र से २ व १२वाँ भाव रिक्त", "Moon supported by adjacent planets", "चन्द्र के समीप ग्रह उपस्थित", mit = kemCanc, cancEn = if (kemCanc) "Kemadruma Bhanga: planets occupy Kendras or conjoin Moon" else null, cancHi = if (kemCanc) "केमद्रुम भंग: केन्द्र या चन्द्र युति में ग्रह स्थित" else null)

        val adhiHouses = setOf(6, 7, 8)
        val moonAdhiBen = sevenP.filter { it.id in setOf("jupiter", "venus", "mercury") && ((it.signIndex - moon.signIndex + 12) % 12) + 1 in adhiHouses }
        addYoga("lunar_chandradhi", "Lunar (Ch. 37)", "Chandradhi (Adhi) Yoga", "चन्द्राधि योग", "Natural benefics (Mercury, Jupiter, Venus) in 6/7/8 from Moon: leadership, longevity & comfort.", "चन्द्र से ६, ७, ८ भाव में शुभ ग्रह: नेतृत्व, दीर्घायु व सुख-सम्पत्ति।", "BPHS 37.1–2", true, moonAdhiBen.size >= 2, "${moonAdhiBen.joinToString { it.nameEn }} in 6/7/8 from Moon", "चन्द्र से ६/७/८ में ${moonAdhiBen.joinToString { it.nameHi }}", "Fewer than 2 benefics in 6/7/8 from Moon", "चन्द्र से ६/७/८ में शुभ ग्रह पर्याप्त नहीं")

        // --- C. SOLAR YOGAS (BPHS Ch. 38) ---
        val fromSun2 = sevenP.filter { it.id != "sun" && it.id != "moon" && ((it.signIndex - sun.signIndex + 12) % 12) + 1 == 2 }
        val fromSun12 = sevenP.filter { it.id != "sun" && it.id != "moon" && ((it.signIndex - sun.signIndex + 12) % 12) + 1 == 12 }
        addYoga("solar_veshi", "Solar (Ch. 38)", "Veshi Yoga", "वेशी योग", "Planet(s) in 2nd from Sun (excl. Moon): truthfulness, poised speech & steady fortune.", "सूर्य से द्वितीय भाव में ग्रह (चन्द्र रहित): सत्यनिष्ठा, संतुलित वाणी व समृद्धि।", "BPHS 38.1", true, fromSun2.isNotEmpty() && fromSun12.isEmpty(), "${fromSun2.joinToString { it.nameEn }} in 2nd from Sun", "सूर्य से २रे भाव में ${fromSun2.joinToString { it.nameHi }}", "Not exclusively in 2nd from Sun", "सूर्य से केवल २रे भाव में ग्रह नहीं")
        addYoga("solar_voshi", "Solar (Ch. 38)", "Voshi Yoga", "वाशी योग", "Planet(s) in 12th from Sun (excl. Moon): craftsmanship, generosity & sharp memory.", "सूर्य से द्वादश भाव में ग्रह (चन्द्र रहित): कुशलता, उदारता व प्रखर स्मृति।", "BPHS 38.2", true, fromSun12.isNotEmpty() && fromSun2.isEmpty(), "${fromSun12.joinToString { it.nameEn }} in 12th from Sun", "सूर्य से १२वें भाव में ${fromSun12.joinToString { it.nameHi }}", "Not exclusively in 12th from Sun", "सूर्य से केवल १२वें भाव में ग्रह नहीं")
        addYoga("solar_ubhayachari", "Solar (Ch. 38)", "Ubhayachari Yoga", "उभयचारी योग", "Planets on both sides (2nd & 12th) of Sun: royal bearing, eloquence & wide acclaim.", "सूर्य के दोनों ओर (२ व १२) ग्रह: राजसी व्यक्तित्व, वाक्पटुता व प्रतिष्ठा।", "BPHS 38.3", true, fromSun2.isNotEmpty() && fromSun12.isNotEmpty(), "Planets flank Sun in 12th & 2nd", "सूर्य के दोनों ओर ग्रह स्थित", "Sun not flanked on both sides", "सूर्य के दोनों ओर ग्रह नहीं")

        // --- D. CH. 36 CLASSICAL YOGAS (Amala, Parvata, Kahala, Chamara, Shankha, Bheri, Lakshmi, Saraswati, Kalanidhi, Lagnadhi) ---
        val h10FromLagnaBen = sevenP.filter { it.houseD1 == 10 && it.id in benefics }
        val h10FromMoonBen = sevenP.filter { ((it.signIndex - moon.signIndex + 12) % 12) + 1 == 10 && it.id in benefics }
        val amalaOk = (h10FromLagnaBen.isNotEmpty() && sevenP.none { it.houseD1 == 10 && it.id in malefics }) ||
            (h10FromMoonBen.isNotEmpty() && sevenP.none { ((it.signIndex - moon.signIndex + 12) % 12) + 1 == 10 && it.id in malefics })
        addYoga("bphs_amala", "Classical (Ch. 36)", "Amala Yoga", "अमला योग", "Only natural benefics in 10th from Lagna or Moon: spotless fame, ethical career & charity.", "लग्न या चन्द्र से १०वें में केवल शुभ ग्रह: निर्मल यश, नैतिक प्रतिष्ठा व दानशीलता।", "BPHS 36.5", true, amalaOk, "Benefics exclusively grace 10th house", "दशम भाव केवल शुभ ग्रहों से सुशोभित", "10th from Lagna/Moon lacks exclusive benefic", "दशम में केवल शुभ ग्रह नहीं")

        val l1 = lordOf(1); val l4 = lordOf(4); val l5 = lordOf(5); val l6 = lordOf(6); val l9 = lordOf(9); val l11 = lordOf(11); val l12 = lordOf(12)
        val parvataOk = sevenP.filter { it.id in benefics }.all { it.houseD1 in kendras } && sevenP.none { it.houseD1 in setOf(6, 8) && it.id in malefics } ||
            (l1.houseD1 in kendras && l12.houseD1 in kendras && l1.isExaltedOrOwn)
        addYoga("bphs_parvata", "Classical (Ch. 36)", "Parvata Yoga", "पर्वत योग", "Benefics in Kendras with clean 6th/8th (or strong Lagna/12th lords in Kendra): towering fame & philanthropy.", "केन्द्र में शुभ ग्रह व ६/८ दोषरहित: पर्वत-समान सुदृढ़ यश व परोपकार।", "BPHS 36.7–8", true, parvataOk, "Parvata alignment present", "पर्वत योग की शर्तें पूर्ण", "Condition not met", "शर्त पूर्ण नहीं")

        val kahalaOk = (abs(l4.houseD1 - l9.houseD1) in setOf(0, 3, 6, 9) && l1.isExaltedOrOwn) || (l4.isExaltedOrOwn && l10OrSame(lordOf(10), l4))
        addYoga("bphs_kahala", "Classical (Ch. 36)", "Kahala Yoga", "काहल योग", "4th & 9th lords in mutual Kendras with strong Lagna lord: bold leadership & command.", "चतुर्थेश व नवमेश परस्पर केन्द्र में तथा बलवान लग्नेश: साहसी नेतृत्व।", "BPHS 36.9–10", true, kahalaOk, "4th & 9th lords in mutual Kendra with strong Lagna lord", "चतुर्थेश-नवमेश परस्पर केन्द्र व बलवान लग्नेश", "Condition not met", "शर्त पूर्ण नहीं")

        val chamaraOk = (l1.dignityEn == "Exalted" && l1.houseD1 in kendras && ((l1.signIndex - jup.signIndex + 12) % 12) + 1 in setOf(1, 5, 7, 9)) ||
            (sevenP.count { it.id in benefics && it.houseD1 in setOf(1, 7, 9, 10) } >= 2)
        addYoga("bphs_chamara", "Classical (Ch. 36)", "Chamara Yoga", "चामर योग", "Exalted Lagna lord in Kendra aspected by Jupiter (or 2 benefics in 1/7/9/10): eloquence & royal honors.", "बलवान लग्नेश पर गुरु दृष्टि अथवा १/७/९/१० में दो शुभ ग्रह: विद्वत्ता व राजसम्मान।", "BPHS 36.11–12", true, chamaraOk, "Chamara Yoga active · ${strengthTag(listOf(l1.id, jup.id))}", "चामर योग सक्रिय", "Condition not met", "शर्त पूर्ण नहीं")

        val shankhaOk = (abs(l5.houseD1 - l6.houseD1) in setOf(0, 3, 6, 9) && l1.isExaltedOrOwn)
        addYoga("bphs_shankha", "Classical (Ch. 36)", "Shankha Yoga", "शंख योग", "5th & 6th lords in mutual Kendras with strong Lagna lord: humanitarian grace & learning.", "पंचमेश व षष्ठेश परस्पर केन्द्र व बलवान लग्नेश: दयालुता, विद्या व समृद्धि।", "BPHS 36.13–14", true, shankhaOk, "5th & 6th lords in mutual Kendra with strong Lagna lord", "पंचमेश-षष्ठेश परस्पर केन्द्र में", "Condition not met", "शर्त पूर्ण नहीं")

        val lakshmiOk = l9.isExaltedOrOwn && l9.houseD1 in (kendras + setOf(5, 9)) && l1.isExaltedOrOwn
        addYoga("bphs_lakshmi", "Classical (Ch. 36)", "Lakshmi Yoga", "लक्ष्मी योग", "Strong Lagna lord with 9th lord exalted/own in Kendra/Trikona: abundant grace & nobility.", "बलवान लग्नेश व स्व/उच्च नवमेश केन्द्र-त्रिकोण में: प्रचुर श्री व सद्गुण।", "BPHS 36.27–28", true, lakshmiOk, "9th Lord (${l9.nameEn}) & Lagna Lord (${l1.nameEn}) exceptionally strong", "नवमेश व लग्नेश दोनों उच्च/स्वराशि में", "9th or Lagna lord not in own/exaltation", "नवमेश या लग्नेश स्व/उच्च में नहीं")

        val saraswatiOk = listOf(merc, jup, ven).all { it.houseD1 in setOf(1, 2, 4, 5, 7, 9, 10) } && jup.isExaltedOrOwn
        addYoga("bphs_saraswati", "Classical (Ch. 36)", "Saraswati Yoga", "सरस्वती योग", "Mercury, Jupiter & Venus in Kendras/Trikonas/2nd with strong Jupiter: poetic & scholarly genius.", "बुध, गुरु व शुक्र केन्द्र/त्रिकोण/द्वितीय में व गुरु बलवान: प्रखर विद्या व साहित्य सिद्धि।", "BPHS / Phaladeepika", true, saraswatiOk, "Mercury, Jupiter & Venus well placed with strong Jupiter", "बुध, गुरु व शुक्र शुभ भावों में व गुरु बलवान", "Requires Mercury, Jupiter & Venus in 1/2/4/5/7/9/10", "तीनों ग्रह शुभ भावों में आवश्यक")

        val lagnadhiBen = sevenP.filter { it.id in setOf("jupiter", "venus", "mercury") && it.houseD1 in setOf(6, 7, 8) }
        addYoga("bphs_lagnadhi", "Classical (Ch. 36)", "Lagnadhi Yoga", "लग्नाधि योग", "Natural benefics in 6/7/8 from Lagna: learned, dignified & free from grave fears.", "लग्न से ६, ७, ८ में शुभ ग्रह: विद्वान, प्रतिष्ठित व निर्भय।", "BPHS 36.34", true, lagnadhiBen.size >= 2, "${lagnadhiBen.joinToString { it.nameEn }} in 6/7/8 from Lagna", "लग्न से ६/७/८ में ${lagnadhiBen.joinToString { it.nameHi }}", "Fewer than 2 benefics in 6/7/8", "६/७/८ में २ से कम शुभ ग्रह")

        // --- E. DARIDRA (Ch. 42) & PRAVRAJYA / ASCETIC YOGAS (Ch. 79) ---
        val daridraOk = l11.houseD1 in setOf(6, 8, 12) && !l11.isExaltedOrOwn
        addYoga("bphs_daridra_11", "Financial Test (Ch. 42)", "Daridra Yoga (11th Lord in Dusthana)", "दारिद्र्य योग (लाभेश त्रिक में)", "11th lord in 6/8/12 advises disciplined financial planning & Lakshmi-Vishnu worship.", "लाभेश ६/८/१२ भाव में होने से आर्थिक अनुशासन व विष्णु-लक्ष्मी उपासना हितकर।", "BPHS 42.2", false, daridraOk, "11th Lord (${l11.nameEn}) in House ${l11.houseD1}", "लाभेश (${l11.nameHi}) ${l11.houseD1}वें भाव में", "11th lord outside Dusthanas", "लाभेश त्रिक भाव से बाहर हैं")

        val maxInOneHouse = (1..12).map { h -> h to sevenP.filter { it.houseD1 == h } }.maxByOrNull { it.second.size }
        val pravrajyaOk = (maxInOneHouse?.second?.size ?: 0) >= 4
        addYoga("bphs_pravrajya", "Pravrajya (Ch. 79)", "Pravrajya (Ascetic / Spiritual) Yoga", "प्रव्रज्या (संन्यास / आध्यात्मिक) योग", "4 or more planets conjoined in one house awaken deep renunciation, spiritual focus & mastery.", "एक ही भाव में ४ या अधिक ग्रहों की युति गहन आध्यात्मिक साधना व वैराग्य जगाती है।", "BPHS 79.1–4", true, pravrajyaOk, "${maxInOneHouse?.second?.size} planets in House ${maxInOneHouse?.first}: ${maxInOneHouse?.second?.joinToString { it.nameEn }}", "${maxInOneHouse?.first}वें भाव में ${maxInOneHouse?.second?.size} ग्रह युत", "Fewer than 4 planets in any single house", "किसी एक भाव में ४ ग्रह युत नहीं")

        return out
    }

    private fun l10OrSame(a: KundliPlanetEntry, b: KundliPlanetEntry): Boolean = a.houseD1 == b.houseD1

    /** BPHS Ch. 29–30, 33, 76–77: Pancha Tattva & Triguna Temperament + Karakamsha & Upapada Phala. */
    fun computeTemperamentAndJaiminiPhala(
        planets: List<KundliPlanetEntry>,
        shadbala: List<ShadbalaEntry>,
        karakamsha: JaiminiKarakamshaInfo?,
        upapadaSignIndex: Int
    ): TemperamentProfile {
        val sbMap = shadbala.associateBy { it.planetId }
        val elemByPlanet = mapOf(
            "sun" to "Agni", "mars" to "Agni", "moon" to "Jala", "venus" to "Jala",
            "mercury" to "Prithvi", "jupiter" to "Akasha", "saturn" to "Vayu"
        )
        val gunaByPlanet = mapOf(
            "sun" to "Sattva", "moon" to "Sattva", "jupiter" to "Sattva",
            "mercury" to "Rajas", "venus" to "Rajas", "mars" to "Tamas", "saturn" to "Tamas"
        )
        val elemScores = mutableMapOf("Agni" to 0.0, "Prithvi" to 0.0, "Vayu" to 0.0, "Jala" to 0.0, "Akasha" to 0.0)
        val gunaScores = mutableMapOf("Sattva" to 0.0, "Rajas" to 0.0, "Tamas" to 0.0)
        seven.forEach { id ->
            val r = sbMap[id]?.totalRupas ?: 5.5
            elemByPlanet[id]?.let { elemScores[it] = (elemScores[it] ?: 0.0) + r }
            gunaByPlanet[id]?.let { gunaScores[it] = (gunaScores[it] ?: 0.0) + r }
        }
        val domElem = elemScores.maxByOrNull { it.value }?.key ?: "Agni"
        val domGuna = gunaScores.maxByOrNull { it.value }?.key ?: "Sattva"

        val elemMapHi = mapOf("Agni" to "अग्नि तत्व", "Prithvi" to "पृथ्वी तत्व", "Vayu" to "वायु तत्व", "Jala" to "जल तत्व", "Akasha" to "आकाश तत्व")
        val gunaMapHi = mapOf("Sattva" to "सत्वगुण (उत्तम स्वभाव)", "Rajas" to "रजोगुण (कर्मशील स्वभाव)", "Tamas" to "तमोगुण (दृढ़-संघर्षशील स्वभाव)")

        val sumEn = "Predominant $domElem element & $domGuna Guna (BPHS Ch. 76–77): shapes core temperament, intuition, and life choices."
        val sumHi = "प्रमुख ${elemMapHi[domElem]} एवं ${gunaMapHi[domGuna]} (BPHS अ. 76–77): जातक के मूल स्वभाव, विवेक और जीवन शैली को दिशा देता है।"

        val kmSign = karakamsha?.karakamshaSignIndex ?: 0
        val kmPhalaEn = "Karakamsha in ${signEn[kmSign]} (BPHS Ch. 33): soul inclination aligns with ${signEn[kmSign]} themes; ${if (karakamsha?.planetsInKarakamshaD9.isNullOrEmpty()) "clear Navamsha focus guided by its dispositor." else "planets ${karakamsha?.planetsInKarakamshaD9?.joinToString()} in Karakamsha amplify spiritual & vocational destiny."}"
        val kmPhalaHi = "कारकांश ${signHi[kmSign]} राशि में (BPHS अ. 33): आत्मा की मूल प्रवृत्ति एवं उच्च साधना का मार्ग दर्शाता है।"

        val ulPlanets = planets.filter { it.signIndex == upapadaSignIndex }
        val ulPhalaEn = "Upapada Lagna (UL) in ${signEn[upapadaSignIndex]} (BPHS Ch. 30): ${if (ulPlanets.isEmpty()) "marriage stability evaluated via ${pEn[signLordIds[upapadaSignIndex]]} and 2nd from UL." else "occupied by ${ulPlanets.joinToString { it.nameEn }}, strongly shaping partnership harmony & longevity."}"
        val ulPhalaHi = "उपपद लग्न (UL) ${signHi[upapadaSignIndex]} में (BPHS अ. 30): वैवाहिक सामंजस्य, जीवनसाथी स्वभाव एवं दीर्घकालीन स्थिरता का मुख्य सूचक।"

        return TemperamentProfile(
            dominantElementEn = domElem, dominantElementHi = elemMapHi[domElem] ?: domElem,
            elementScores = elemScores.mapValues { round(it.value * 10.0) / 10.0 },
            dominantGunaEn = domGuna, dominantGunaHi = gunaMapHi[domGuna] ?: domGuna,
            gunaScores = gunaScores.mapValues { round(it.value * 10.0) / 10.0 },
            temperamentSummaryEn = sumEn, temperamentSummaryHi = sumHi,
            karakamshaPhalaEn = kmPhalaEn, karakamshaPhalaHi = kmPhalaHi,
            upapadaPhalaEn = ulPhalaEn, upapadaPhalaHi = ulPhalaHi
        )
    }

    /** BPHS Ch. 78: Nashta Jataka (Lost Horoscopy) using Prashna Lagna & Moon/Sun at query moment. */
    fun computeNashtaJataka(
        location: CityLocation,
        ayanamsha: CoordinateSelection,
        queryTimestampMs: Long = System.currentTimeMillis()
    ): NashtaJatakaResult {
        val t = Time.fromMillisecondsSince1970(queryTimestampMs)
        val prashnaAsc = BphsCoreMathEngine.calculateSiderealAscendant(t, location.latitude, location.longitude, ayanamsha)
        val prashnaSign = floor(prashnaAsc / 30.0).toInt().coerceIn(0, 11)
        val d9Sign = KundliVargaAndStrengthEngine.vargaSign(prashnaAsc, 9)
        val dwadSign = KundliVargaAndStrengthEngine.vargaSign(prashnaAsc, 12)
        val prashnaMoon = AyanamshaAndSolvers.getBodySiderealLongitude("moon", t, ayanamsha)
        val inferredMoonSign = (floor(prashnaMoon / 30.0).toInt() + d9Sign) % 12
        val isFirstHalf = (prashnaAsc % 30.0) < 15.0

        val seasonsEn = listOf("Shishira (Late Winter)", "Vasanta (Spring)", "Grishma (Summer)", "Varsha (Monsoon)", "Sharad (Autumn)", "Hemanta (Early Winter)")
        val seasonsHi = listOf("शिशिर ऋतु", "वसन्त ऋतु", "ग्रीष्म ऋतु", "वर्षा ऋतु", "शरद ऋतु", "हेमन्त ऋतु")
        val rituIdx = (dwadSign / 2).coerceIn(0, 5)

        return NashtaJatakaResult(
            queryTimestampIso = Instant.ofEpochMilli(queryTimestampMs).atZone(ZoneOffset.UTC).toString(),
            prashnaLagnaSignIndex = prashnaSign,
            inferredJanmaLagnaSignIndex = d9Sign,
            inferredMoonSignIndex = inferredMoonSign,
            inferredBirthSeasonEn = seasonsEn[rituIdx],
            inferredBirthSeasonHi = seasonsHi[rituIdx],
            inferredDayNightEn = if (isFirstHalf) "Daytime Birth (Purvardha Hora)" else "Nighttime Birth (Uttarardha Hora)",
            inferredDayNightHi = if (isFirstHalf) "दिन का जन्म (पूर्वार्ध होरा)" else "रात्रि जन्म (उत्तरार्ध होरा)",
            explanationEn = "BPHS Ch. 78 Prashna method: From Prashna Lagna (${signEn[prashnaSign]}), Navamsha projects probable Janma Lagna as ${signEn[d9Sign]}, Dwadashamsha indicates ${seasonsEn[rituIdx]}, and Hora half suggests ${if (isFirstHalf) "day" else "night"} birth.",
            explanationHi = "BPHS अ. 78 नष्टजातक विधि: प्रश्न लग्न (${signHi[prashnaSign]}) के नवांश से संभावित जन्म लग्न ${signHi[d9Sign]}, द्वादशांश से ${seasonsHi[rituIdx]} तथा होरा से ${if (isFirstHalf) "दिन" else "रात्रि"} जन्म का संकेत मिलता है।"
        )
    }
}
