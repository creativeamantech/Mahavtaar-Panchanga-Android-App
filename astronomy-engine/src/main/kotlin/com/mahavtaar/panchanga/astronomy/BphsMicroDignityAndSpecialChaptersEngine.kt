package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.BalarishtaAuditReport
import com.mahavtaar.panchanga.domain.model.BalarishtaCheckItem
import com.mahavtaar.panchanga.domain.model.DevataGuidanceItem
import com.mahavtaar.panchanga.domain.model.GocharReport
import com.mahavtaar.panchanga.domain.model.GrahaYuddhaEvent
import com.mahavtaar.panchanga.domain.model.JaiminiKarakaEntry
import com.mahavtaar.panchanga.domain.model.JaiminiKarakamshaInfo
import com.mahavtaar.panchanga.domain.model.KundliHouseEntry
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.NashtaJatakaFullSteps
import com.mahavtaar.panchanga.domain.model.SensitiveVargaPoints
import com.mahavtaar.panchanga.domain.model.StriJatakaD30Reading
import com.mahavtaar.panchanga.domain.model.VaisheshikamsaEntry
import com.mahavtaar.panchanga.domain.model.VargaChartSummary
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * BPHS Phase 10: Precision Parashara Micro-Calculations & Special Chapters.
 * - Ch. 6–7 Vaisheshikamsa Ladder (Dashavarga 10 & Shodashavarga 16 dignity counts)
 * - 64th Navamsha (Khara) & 22nd Drekkana (Kharesh) + Drekkana Body Limb Mapping
 * - Ch. 3 Exact <1° Planetary War (Graha Yuddha) victor & vanquished detection
 * - Ch. 32 Ishta Devata, Palana Devata, Guru Devata & Dharma Devata from Karakamsha
 * - Ch. 9–10 Complete Balarishta & Arishta Bhanga Matrix
 * - Ch. 80–83 Trimsamsha (D30) & Stri Jataka Respectful Synthesis
 * - Ch. 78 Full Nashta Jataka Step-by-Step Reconstruction (Ayana/Ritu/Masa/Paksha/Tithi/Nakshatra)
 */
object BphsMicroDignityAndSpecialChaptersEngine {

    private val signLordIds = listOf(
        "mars", "venus", "mercury", "moon", "sun", "mercury",
        "venus", "mars", "jupiter", "saturn", "saturn", "jupiter"
    )
    private val planetNamesEn = mapOf(
        "sun" to "Sun", "moon" to "Moon", "mars" to "Mars", "mercury" to "Mercury",
        "jupiter" to "Jupiter", "venus" to "Venus", "saturn" to "Saturn", "rahu" to "Rahu", "ketu" to "Ketu"
    )
    private val planetNamesHi = mapOf(
        "sun" to "सूर्य", "moon" to "चन्द्र", "mars" to "मङ्गल", "mercury" to "बुध",
        "jupiter" to "गुरु", "venus" to "शुक्र", "saturn" to "शनि", "rahu" to "राहु", "ketu" to "केतु"
    )
    private val ownSigns = mapOf(
        "sun" to setOf(4), "moon" to setOf(3), "mars" to setOf(0, 7),
        "mercury" to setOf(2, 5), "jupiter" to setOf(8, 11), "venus" to setOf(1, 6), "saturn" to setOf(9, 10)
    )
    private val exaltSign = mapOf(
        "sun" to 0, "moon" to 1, "mars" to 9, "mercury" to 5,
        "jupiter" to 3, "venus" to 11, "saturn" to 6
    )
    private val dashavargaCodes = setOf("D1", "D2", "D3", "D7", "D9", "D10", "D12", "D16", "D30", "D60")

    // =========================================================================
    // 1. CH. 6–7 SHODASHAVARGA VAISHESHIKAMSA LADDER
    // =========================================================================
    fun computeVaisheshikamsas(
        planets: List<KundliPlanetEntry>,
        vargas: List<VargaChartSummary>
    ): List<VaisheshikamsaEntry> {
        val physical = planets.filter { it.id in ownSigns.keys }
        return physical.map { pl ->
            var d10Count = 0
            var d16Count = 0
            vargas.forEach { vg ->
                val sign = vg.planetSigns[pl.id] ?: return@forEach
                val strong = sign in (ownSigns[pl.id].orEmpty()) || sign == exaltSign[pl.id]
                if (strong) {
                    d16Count++
                    if (vg.code.uppercase() in dashavargaCodes) d10Count++
                }
            }
            val isVargottama = pl.signIndex == pl.signD9
            val (tEn, tHi, eEn, eHi) = when {
                d16Count >= 10 -> Quad(
                    "Sridhamamsa ($d16Count/16)", "श्रीधामान्श ($d16Count/16)",
                    "Supreme royal grace, immense enduring stature and extraordinary karmic mastery.",
                    "सर्वोच्च राजयोग-तुल्य श्रीधामान्श बल—स्थायी यश व असाधारण सिद्धि।"
                )
                d16Count == 9 -> Quad(
                    "Iravatamsa (9/16)", "ऐरावतांश (9/16)",
                    "Elevated prestige, generous prosperity and leadership respected across generations.",
                    "उच्च प्रतिष्ठा, उदार वैभव व समाज में पूजनीय नेतृत्व।"
                )
                d16Count == 8 -> Quad(
                    "Brahmalokamsa (8/16)", "ब्रह्मलोकांश (8/16)",
                    "Luminous spiritual wisdom, noble character and high institutional renown.",
                    "तेजस्वी आध्यात्मिक प्रज्ञा, उदात्त चरित्र व उच्च सम्मान।"
                )
                d16Count == 7 -> Quad(
                    "Devalokamsa (7/16)", "देवलोकांश (7/16)",
                    "Blessed comforts, vehicles, scholarly grace and auspicious life trajectory.",
                    "दिव्य-तुल्य सुख-साधन, वाहन, विद्वत्ता व शुभ जीवन-प्रवाह।"
                )
                d16Count == 6 -> Quad(
                    "Paravatamsa (6/16)", "पारावतांश (6/16)",
                    "Strong prosperity, eloquence and reliable delivery of auspicious yogas.",
                    "सुदृढ़ समृद्धि, वाक्-सिद्धि व शुभ योगों की सशक्त फलप्रदता।"
                )
                d16Count == 5 -> Quad(
                    "Simhasanamsa (5/16)", "सिंहासनांश (5/16)",
                    "Executive authority, stable command and dignified career elevation.",
                    "प्रशासनिक अधिकार, स्थिर पद-प्रतिष्ठा व सम्मानित उत्थान।"
                )
                d16Count == 4 -> Quad(
                    "Gopuramsa (4/16)", "गोपुरांश (4/16)",
                    "Protected household prosperity, landed assets and steady reputation.",
                    "सुरक्षित पारिवारिक समृद्धि, अचल संपत्ति व सुदृढ़ प्रतिष्ठा।"
                )
                d16Count == 3 -> Quad(
                    "Uttamamsa (3/16)", "उत्तमांश (3/16)",
                    "Refined character, steady learning and trustworthy planetary support.",
                    "उत्तम चरित्र, स्थिर विद्या व विश्वसनीय ग्रह-सहयोग।"
                )
                d16Count == 2 -> Quad(
                    "Parijatamsa (2/16)", "पारिजातांश (2/16)",
                    "Foundational divisional resilience—grows stronger with effort and maturity.",
                    "आधारभूत वर्गीय बल—परिश्रम व परिपक्वता के साथ उत्तरोत्तर उन्नति।"
                )
                else -> Quad(
                    if (isVargottama) "Vargottama ($d16Count/16)" else "Normal ($d16Count/16)",
                    if (isVargottama) "वर्गोत्तम ($d16Count/16)" else "सामान्य ($d16Count/16)",
                    if (isVargottama) "Same sign in D1 & D9 gives clear, unshakable planetary focus." else "Standard divisional placement; rely on Shadbala & house dignity.",
                    if (isVargottama) "लग्न व नवांश में समान राशि होने से ग्रह का फल स्पष्ट व स्थिर रहता है।" else "सामान्य वर्गीय स्थिति; षड्बल व भाव-स्थिति के अनुसार फल।"
                )
            }
            VaisheshikamsaEntry(
                planetId = pl.id, nameEn = pl.nameEn, nameHi = pl.nameHi,
                dashavargaCount = d10Count, shodashavargaCount = d16Count,
                isVargottama = isVargottama, titleEn = tEn, titleHi = tHi,
                effectEn = eEn, effectHi = eHi
            )
        }
    }

    // =========================================================================
    // 2. 64TH NAVAMSHA (KHARA) & 22ND DREKKANA (KHARESH) + DREKKANA LIMBS
    // =========================================================================
    fun computeSensitiveVargaPoints(
        siderealLagnaLon: Double,
        planets: List<KundliPlanetEntry>,
        gochar: GocharReport?
    ): SensitiveVargaPoints {
        val moon = planets.first { it.id == "moon" }
        // 22nd Drekkana = 7th sign + 1st/2nd/3rd Drekkana = +210° (exact 7 full signs = 21 Drekkana) -> 22nd is at +210°
        val d3Lagna22Sign = KundliVargaAndStrengthEngine.vargaSign(AyanamshaAndSolvers.normalizeDegrees(siderealLagnaLon + 210.0), 3)
        val d3Moon22Sign = KundliVargaAndStrengthEngine.vargaSign(AyanamshaAndSolvers.normalizeDegrees(moon.longitude + 210.0), 3)
        val d3LordId = signLordIds[d3Lagna22Sign]

        // 64th Navamsha = 63 Navamshas ahead = 63 * (30/9) = 210° -> sign in D9 of (lon + 210°)
        val d9Lagna64Sign = KundliVargaAndStrengthEngine.vargaSign(AyanamshaAndSolvers.normalizeDegrees(siderealLagnaLon + 210.0), 9)
        val d9Moon64Sign = KundliVargaAndStrengthEngine.vargaSign(AyanamshaAndSolvers.normalizeDegrees(moon.longitude + 210.0), 9)
        val d9LordId = signLordIds[d9Lagna64Sign]

        val lagnaDegInSign = siderealLagnaLon % 30.0
        val drekkanaPart = when {
            lagnaDegInSign < 10.0 -> 1
            lagnaDegInSign < 20.0 -> 2
            else -> 3
        }
        val (limbEn, limbHi) = when (drekkanaPart) {
            1 -> "1st Drekkana Rising: H1=Head, H2/H12=Eyes, H3/H11=Ears, H4/H10=Nostrils, H5/H9=Cheeks, H6/H8=Jaws, H7=Mouth." to
                "प्रथम द्रेष्काण उदय: भाव 1=शिर, 2/12=नेत्र, 3/11=कर्ण, 4/10=नासिका, 5/9=कपोल, 6/8=हनु, 7=मुख।"
            2 -> "2nd Drekkana Rising: H1=Neck, H2/H12=Shoulders, H3/H11=Arms, H4/H10=Sides, H5/H9=Heart/Chest, H6/H8=Stomach, H7=Navel." to
                "द्वितीय द्रेष्काण उदय: भाव 1=ग्रीवा, 2/12=स्कन्ध, 3/11=भुजा, 4/10=पार्श्व, 5/9=हृदय, 6/8=उदर, 7=नाभि।"
            else -> "3rd Drekkana Rising: H1=Pelvis, H2/H12=Hips, H3/H11=Thighs, H4/H10=Knees, H5/H9=Calves, H6/H8=Ankles, H7=Feet." to
                "तृतीय द्रेष्काण उदय: भाव 1=कटि, 2/12=नितम्ब, 3/11=जंघा, 4/10=जानु, 5/9=पिण्डली, 6/8=गुल्फ, 7=पाद।"
        }

        val transitHits = gochar?.transits.orEmpty().filter { tr ->
            tr.planetId in setOf("saturn", "mars", "rahu", "ketu") &&
                (tr.transitSignIndex == d3Lagna22Sign || tr.transitSignIndex == d9Lagna64Sign)
        }
        val hasHit = transitHits.isNotEmpty()
        val alertEn = if (hasHit) {
            "Mindful Transit Checkpoint: ${transitHits.joinToString(", ") { it.nameEn }} currently transits your 22nd Drekkana / 64th Navamsha sign — favor rest, steady health care & Mahamrityunjaya Japa."
        } else {
            "No heavy malefic (Saturn/Mars/Rahu/Ketu) currently transits your 22nd Drekkana or 64th Navamsha sign."
        }
        val alertHi = if (hasHit) {
            "संवेदनशील गोचर संकेत: ${transitHits.joinToString(", ") { it.nameHi }} वर्तमान में आपके 22वें द्रेष्काण / 64वें नवांश राशि में गोचररत है — स्वास्थ्य, विश्राम व महामृत्युंजय जप पर ध्यान दें।"
        } else {
            "वर्तमान में कोई प्रमुख क्रूर ग्रह (शनि/मंगल/राहु/केतु) आपके 22वें द्रेष्काण या 64वें नवांश राशि में नहीं है।"
        }

        return SensitiveVargaPoints(
            kharaDrekkana22SignFromLagna = d3Lagna22Sign,
            kharaDrekkana22LordEn = planetNamesEn[d3LordId] ?: d3LordId,
            kharaDrekkana22LordHi = planetNamesHi[d3LordId] ?: d3LordId,
            kharaDrekkana22SignFromMoon = d3Moon22Sign,
            navamsha64SignFromLagna = d9Lagna64Sign,
            navamsha64LordEn = planetNamesEn[d9LordId] ?: d9LordId,
            navamsha64LordHi = planetNamesHi[d9LordId] ?: d9LordId,
            navamsha64SignFromMoon = d9Moon64Sign,
            lagnaDrekkanaPart = drekkanaPart,
            drekkanaLimbMapEn = limbEn,
            drekkanaLimbMapHi = limbHi,
            liveTransitAlertEn = alertEn,
            liveTransitAlertHi = alertHi,
            hasActiveTransitHit = hasHit
        )
    }

    // =========================================================================
    // 3. CH. 3 EXACT <1° PLANETARY WAR (GRAHA YUDDHA)
    // =========================================================================
    fun computeGrahaYuddhaEvents(planets: List<KundliPlanetEntry>): List<GrahaYuddhaEvent> {
        // Classical Graha Yuddha occurs only among the 5 star-planets (Tara Grahas): Mars, Mercury, Jupiter, Venus, Saturn
        val tara = planets.filter { it.id in setOf("mars", "mercury", "jupiter", "venus", "saturn") }
        // Brightness hierarchy fallback when declinations are equal (Venus > Jupiter > Mars > Mercury > Saturn)
        val brightnessRank = mapOf("venus" to 5, "jupiter" to 4, "mars" to 3, "mercury" to 2, "saturn" to 1)
        val events = mutableListOf<GrahaYuddhaEvent>()
        for (i in tara.indices) {
            for (j in i + 1 until tara.size) {
                val a = tara[i]
                val b = tara[j]
                val diffRaw = abs(a.longitude - b.longitude)
                val sep = if (diffRaw > 180.0) 360.0 - diffRaw else diffRaw
                if (sep <= 1.0) {
                    // Classical BPHS rule: Venus generally wins (or lower longitude / brighter northern planet wins)
                    val aWins = when {
                        a.id == "venus" -> true
                        b.id == "venus" -> false
                        abs(a.longitude - b.longitude) > 0.01 -> a.longitude < b.longitude
                        else -> (brightnessRank[a.id] ?: 0) >= (brightnessRank[b.id] ?: 0)
                    }
                    val victor = if (aWins) a else b
                    val loser = if (aWins) b else a
                    events += GrahaYuddhaEvent(
                        planetAId = a.id, planetBId = b.id,
                        planetAEn = a.nameEn, planetBEn = b.nameEn,
                        planetAHi = a.nameHi, planetBHi = b.nameHi,
                        angularSeparationDeg = (sep * 100.0).roundToInt() / 100.0,
                        victorId = victor.id,
                        victorEn = victor.nameEn, victorHi = victor.nameHi,
                        vanquishedEn = loser.nameEn, vanquishedHi = loser.nameHi,
                        effectEn = "${victor.nameEn} wins the planetary war (${"%.2f".format(sep)}° orb), gaining Shadbala potency; strengthen ${loser.nameEn}'s house matters via charity & mantra.",
                        effectHi = "${victor.nameHi} ग्रह-युद्ध (${"%.2f".format(sep)}° अंतर) में विजयी होकर बली हुआ; ${loser.nameHi} के भाव-फल हेतु दान व जप शुभकारी।"
                    )
                }
            }
        }
        return events
    }

    // =========================================================================
    // 4. CH. 32 ISHTA, PALANA, GURU & DHARMA DEVATA GUIDANCE
    // =========================================================================
    private data class DevataSpec(val en: String, val hi: String, val mantra: String)
    private val planetDeityMap = mapOf(
        "sun" to DevataSpec("Lord Shiva / Sri Rama (Surya)", "भगवान शिव / श्री राम (सूर्य)", "ॐ नमः शिवाय / ॐ श्री रामाय नमः"),
        "moon" to DevataSpec("Mata Parvati / Sri Krishna (Gauri)", "माता पार्वती / श्री कृष्ण", "ॐ नमो भगवते वासुदेवाय"),
        "mars" to DevataSpec("Sri Hanuman / Kartikeya (Narasimha)", "श्री हनुमान / कार्तिकेय (नृसिंह)", "ॐ हं हनुमते नमः"),
        "mercury" to ("Sri Maha Vishnu (Narayana)" to "श्री महाविष्णु (नारायण)").let { DevataSpec(it.first, it.second, "ॐ नमो नारायणाय") },
        "jupiter" to DevataSpec("Sri Dakshinamurthy / Dattatreya / Vishnu", "श्री दक्षिणामूर्ति / दत्तात्रेय / विष्णु", "ॐ बृं बृहस्पतये नमः"),
        "venus" to DevataSpec("Mata Mahalakshmi / Devi Tripura Sundari", "माता महालक्ष्मी / श्री देवी", "ॐ श्रीं महालक्ष्म्यै नमः"),
        "saturn" to DevataSpec("Sri Shiva / Bhairava / Kurma Narayana", "श्री शिव / कालभैरव / नारायण", "ॐ शं शनैश्चराय नमः"),
        "rahu" to DevataSpec("Mata Durga / Chhinnamasta (Varaha)", "माता दुर्गा (वराह रूप)", "ॐ दुं दुर्गायै नमः"),
        "ketu" to DevataSpec("Sri Maha Ganapati (Matsya)", "श्री महागणपति", "ॐ गं गणपतये नमः")
    )

    fun computeDevataGuidance(
        planets: List<KundliPlanetEntry>,
        karakamsha: JaiminiKarakamshaInfo,
        charaKarakas: List<JaiminiKarakaEntry>,
        lagnaSignIndex: Int
    ): List<DevataGuidanceItem> {
        val kkSign = karakamsha.karakamshaSignIndex
        val twelfthFromKk = (kkSign + 11) % 12
        val ninthFromKk = (kkSign + 8) % 12

        // Strongest planet occupying 12th from Karakamsha in D9, else lord of 12th from Karakamsha
        val ishtaOccupants = planets.filter { it.signD9 == twelfthFromKk }
        val ishtaPlanetId = ishtaOccupants.firstOrNull()?.id ?: signLordIds[twelfthFromKk]
        val ishtaSpec = planetDeityMap[ishtaPlanetId] ?: planetDeityMap.getValue("jupiter")

        // Palana Devata: 6th from Amatyakaraka in D9
        val amkId = charaKarakas.getOrNull(1)?.planetId ?: "moon"
        val amkD9 = planets.firstOrNull { it.id == amkId }?.signD9 ?: kkSign
        val sixthFromAmk = (amkD9 + 5) % 12
        val palanaId = planets.firstOrNull { it.signD9 == sixthFromAmk }?.id ?: signLordIds[sixthFromAmk]
        val palanaSpec = planetDeityMap[palanaId] ?: planetDeityMap.getValue("venus")

        // Guru Devata: 9th from Karakamsha in D9
        val guruId = planets.firstOrNull { it.signD9 == ninthFromKk }?.id ?: signLordIds[ninthFromKk]
        val guruSpec = planetDeityMap[guruId] ?: planetDeityMap.getValue("jupiter")

        // Dharma Devata: 9th house from D1 Lagna
        val dharmaSign = (lagnaSignIndex + 8) % 12
        val dharmaId = signLordIds[dharmaSign]
        val dharmaSpec = planetDeityMap[dharmaId] ?: planetDeityMap.getValue("sun")

        return listOf(
            DevataGuidanceItem(
                roleEn = "Ishta Devata (Soul Liberation)", roleHi = "इष्ट देवता (आत्म-कल्याण)",
                basisEn = "12th from Karakamsha (D9) -> ${planetNamesEn[ishtaPlanetId] ?: ishtaPlanetId}",
                basisHi = "कारकांश (नवांश) से द्वादश भाव -> ${planetNamesHi[ishtaPlanetId] ?: ishtaPlanetId}",
                deityEn = ishtaSpec.en, deityHi = ishtaSpec.hi, mantraDevanagari = ishtaSpec.mantra,
                benefitEn = "Guides inner clarity, spiritual peace and highest soul alignment (BPHS Ch. 32–33).",
                benefitHi = "आंतरिक स्पष्टता, आध्यात्मिक शांति व मोक्ष-मार्ग का सर्वोच्च मार्गदर्शन (अध्याय 32–33)।"
            ),
            DevataGuidanceItem(
                roleEn = "Palana Devata (Sustenance & Career)", roleHi = "पालन देवता (जीविका व पोषण)",
                basisEn = "6th from Amatyakaraka (D9) -> ${planetNamesEn[palanaId] ?: palanaId}",
                basisHi = "अमात्यकारक (नवांश) से षष्ठ भाव -> ${planetNamesHi[palanaId] ?: palanaId}",
                deityEn = palanaSpec.en, deityHi = palanaSpec.hi, mantraDevanagari = palanaSpec.mantra,
                benefitEn = "Protects livelihood, steady prosperity and household sustenance.",
                benefitHi = "आजीविका, स्थिर समृद्धि एवं परिवार के भरण-पोषण की रक्षा।"
            ),
            DevataGuidanceItem(
                roleEn = "Guru Devata (Wisdom & Guidance)", roleHi = "गुरु देवता (ज्ञान व मार्गदर्शन)",
                basisEn = "9th from Karakamsha (D9) -> ${planetNamesEn[guruId] ?: guruId}",
                basisHi = "कारकांश (नवांश) से नवम भाव -> ${planetNamesHi[guruId] ?: guruId}",
                deityEn = guruSpec.en, deityHi = guruSpec.hi, mantraDevanagari = guruSpec.mantra,
                benefitEn = "Attracts true mentors, right counsel and scriptural discernment.",
                benefitHi = "सद्गुरु-प्राप्ति, उचित परामर्श व शास्त्रीय विवेक प्रदान करते हैं।"
            ),
            DevataGuidanceItem(
                roleEn = "Dharma Devata (Fortune & Duty)", roleHi = "धर्म देवता (भाग्य व धर्म)",
                basisEn = "9th House Lord from Lagna -> ${planetNamesEn[dharmaId] ?: dharmaId}",
                basisHi = "लग्न से नवमेश -> ${planetNamesHi[dharmaId] ?: dharmaId}",
                deityEn = dharmaSpec.en, deityHi = dharmaSpec.hi, mantraDevanagari = dharmaSpec.mantra,
                benefitEn = "Strengthens bhagya, righteous action and ancestral blessings.",
                benefitHi = "भाग्योदय, धर्मनिष्ठ कर्म व पितृ-आशीर्वाद को सुदृढ़ करते हैं।"
            )
        )
    }

    // =========================================================================
    // 5. CH. 9–10 BALARISHTA & ARISHTA BHANGA MATRIX
    // =========================================================================
    fun computeBalarishtaAudit(
        planets: List<KundliPlanetEntry>,
        housesD1: List<KundliHouseEntry>,
        isMoonWaxing: Boolean
    ): BalarishtaAuditReport {
        val pMap = planets.associateBy { it.id }
        val moon = pMap.getValue("moon")
        val jup = pMap.getValue("jupiter")
        val ven = pMap.getValue("venus")
        val merc = pMap.getValue("mercury")
        val lagnaLordId = signLordIds[housesD1.first().signIndex]
        val lagnaLord = pMap.getValue(lagnaLordId)
        val malefics = setOf("saturn", "mars", "rahu", "ketu")
        val kendras = setOf(1, 4, 7, 10)

        val moonInTrik = moon.houseD1 in setOf(6, 8, 12)
        val moonWithMalefic = planets.any { it.id in malefics && it.houseD1 == moon.houseD1 }
        val maleficsInKendra = planets.count { it.id in malefics && it.houseD1 in kendras } >= 3
        val lagnaHemmed = planets.any { it.id in malefics && it.houseD1 == 2 } &&
            planets.any { it.id in malefics && it.houseD1 == 12 }

        val jupInKendra = jup.houseD1 in kendras
        val strongBeneficInLagna = listOf(jup, ven, merc).any { it.houseD1 == 1 }
        val strongLagnaLord = lagnaLord.houseD1 in (kendras + setOf(5, 9)) && !lagnaLord.isCombust
        val waxingMoonProtected = isMoonWaxing && (moon.houseD1 in (kendras + setOf(5, 9, 11)) ||
            listOf(jup, ven).any { it.houseD1 == moon.houseD1 || ((moon.houseD1 - it.houseD1 + 12) % 12) == 6 })

        val items = listOf(
            BalarishtaCheckItem(
                "bal_moon_trik", false, moonInTrik && moonWithMalefic,
                "Moon in Trik (6/8/12) with Malefic", "त्रिक भाव (6/8/12) में क्रूर युत चन्द्र",
                "Classical Ch. 9 sensitivity indicator; balanced when benefics aspect Moon or Lagna.",
                "अध्याय 9 का संवेदनशील संकेत; शुभ दृष्टि होने पर स्वतः शांत हो जाता है।", "BPHS Ch. 9"
            ),
            BalarishtaCheckItem(
                "bal_kendra_malefics", false, maleficsInKendra,
                "Multiple Malefics in Kendras", "केंद्रों में एकाधिक क्रूर ग्रह",
                "Indicates heightened early-life vigor/stress cycles requiring steady nurturing.",
                "प्रारम्भिक जीवन में अतिरिक्त देखभाल व शांत दिनचर्या का संकेत।", "BPHS Ch. 9"
            ),
            BalarishtaCheckItem(
                "bal_papa_kartari", false, lagnaHemmed,
                "Papa-Kartari Flanking Lagna (H2 & H12)", "लग्न पर पापकर्तरी (भाव 2 व 12)",
                "Lagna flanked by malefics; countered by strong Lagna lord or benefic aspect.",
                "लग्न के दोनों ओर क्रूर ग्रह; बली लग्नेश या शुभ दृष्टि से पूर्ण रक्षा।", "BPHS Ch. 9"
            ),
            BalarishtaCheckItem(
                "bhanga_jup_kendra", true, jupInKendra,
                "Arishta Bhanga: Jupiter in Kendra", "अरिष्ट-भंग: केंद्रस्थ बृहस्पति",
                "Parashara's supreme shield—Jupiter in H1/H4/H7/H10 cancels thousands of early-life flaws.",
                "पाराशर का परम रक्षा-कवच—केंद्र में गुरु सहस्रों अरिष्टों का शमन करता है।", "BPHS Ch. 10"
            ),
            BalarishtaCheckItem(
                "bhanga_lagna_benefic", true, strongBeneficInLagna,
                "Arishta Bhanga: Natural Benefic in Lagna", "अरिष्ट-भंग: लग्नस्थ शुभ ग्रह",
                "Jupiter, Venus or Mercury in Lagna confers strong protective grace and vitality.",
                "लग्न में गुरु, शुक्र या बुध की उपस्थिति उत्तम आरोग्य व संरक्षण देती है।", "BPHS Ch. 10"
            ),
            BalarishtaCheckItem(
                "bhanga_lagna_lord", true, strongLagnaLord,
                "Arishta Bhanga: Fortified Lagna Lord", "अरिष्ट-भंग: बली लग्नेश",
                "Uncombust Lagna lord in Kendra/Trikona anchors robust lifelong resilience.",
                "केंद्र/त्रिकोण में अस्त-रहित लग्नेश सुदृढ़ जीवन-शक्ति प्रदान करता है।", "BPHS Ch. 10"
            ),
            BalarishtaCheckItem(
                "bhanga_waxing_moon", true, waxingMoonProtected,
                "Arishta Bhanga: Bright / Benefic-Supported Moon", "अरिष्ट-भंग: शुक्ल पक्ष / शुभ-समर्थित चन्द्र",
                "Shukla Paksha Moon in auspicious house or benefic aspect ensures emotional & physical safety.",
                "शुक्ल पक्ष का शुभ चन्द्र भावनात्मक व शारीरिक सुरक्षा सुनिश्चित करता है।", "BPHS Ch. 10"
            )
        )

        val vCount = items.count { !it.isBhanga && it.isTriggered }
        val pCount = items.count { it.isBhanga && it.isTriggered }
        val protected = pCount >= vCount
        return BalarishtaAuditReport(
            vulnerabilityCount = vCount,
            protectionCount = pCount,
            netProtected = protected,
            summaryEn = if (protected) {
                "Strong Arishta Bhanga Protection ($pCount protective shields vs. $vCount sensitivity markers): chart shows robust classical vitality resilience."
            } else {
                "$vCount classical Ch. 9 sensitivity markers noted alongside $pCount shields — gentle wellness routines and Shiva/Mahamrityunjaya devotion are classically recommended."
            },
            summaryHi = if (protected) {
                "सुदृढ़ अरिष्ट-भंग सुरक्षा ($pCount रक्षा-कवच बनाम $vCount संवेदनशील संकेत): कुंडली में उत्तम शास्त्रीय आरोग्य-संबल है।"
            } else {
                "$vCount शास्त्रीय संवेदनशील संकेत व $pCount रक्षा-योग — नियमित स्वास्थ्य देखभाल व महामृत्युंजय स्मरण अनुशंसित है।"
            },
            items = items,
            educationalNoteEn = "Classical BPHS Ch. 9–10 reference for educational study only; never a substitute for modern medical care.",
            educationalNoteHi = "यह अध्याय 9–10 का शास्त्रीय शैक्षणिक संदर्भ है; इसे आधुनिक चिकित्सकीय परामर्श का विकल्प न मानें।"
        )
    }

    // =========================================================================
    // 6. CH. 80–83 STRI JATAKA & TRIMSAMSHA (D30) SYNTHESIS
    // =========================================================================
    private fun trimsamshaLord(signIndex: Int, degInSign: Double): String {
        val isOdd = signIndex % 2 == 0
        return if (isOdd) {
            when {
                degInSign < 5.0 -> "mars"
                degInSign < 10.0 -> "saturn"
                degInSign < 18.0 -> "jupiter"
                degInSign < 25.0 -> "mercury"
                else -> "venus"
            }
        } else {
            when {
                degInSign < 5.0 -> "venus"
                degInSign < 12.0 -> "mercury"
                degInSign < 20.0 -> "jupiter"
                degInSign < 25.0 -> "saturn"
                else -> "mars"
            }
        }
    }

    fun computeStriJatakaD30Reading(
        siderealLagnaLon: Double,
        planets: List<KundliPlanetEntry>,
        housesD1: List<KundliHouseEntry>
    ): StriJatakaD30Reading {
        val moon = planets.first { it.id == "moon" }
        val lSign = floor(siderealLagnaLon / 30.0).toInt() % 12
        val lDeg = siderealLagnaLon % 30.0
        val mDeg = moon.longitude % 30.0
        val lD30 = trimsamshaLord(lSign, lDeg)
        val mD30 = trimsamshaLord(moon.signIndex, mDeg)

        val (themeEn, themeHi) = when (lD30) {
            "jupiter" -> "Jupiter Trimsamsha (BPHS Ch. 80): Confers noble grace, wisdom, ethical leadership, prosperity and deep family respect." to
                "गुरु त्रिंशांश (अध्याय 80): उदात्त शालीनता, विवेक, नैतिक नेतृत्व, समृद्धि व पारिवारिक सम्मान।"
            "venus" -> "Venus Trimsamsha (BPHS Ch. 80): Bestows artistic elegance, charm, affectionate harmony, refined lifestyle and social warmth." to
                "शुक्र त्रिंशांश (अध्याय 80): कलात्मक सौंदर्य, आकर्षण, स्नेहमय सौहार्द व सुरुचिपूर्ण जीवन।"
            "mercury" -> "Mercury Trimsamsha (BPHS Ch. 80): Grants sharp intellect, versatile craftsmanship, eloquent communication and resourcefulness." to
                "बुध त्रिंशांश (अध्याय 80): प्रखर मेधा, बहुमुखी कौशल, मधुर वाणी व स्वावलंबी चातुर्य।"
            "mars" -> "Mars Trimsamsha (BPHS Ch. 80): Gives fearless independence, fiery willpower and protective strength; channel energy mindfully." to
                "मंगल त्रिंशांश (अध्याय 80): निर्भीक स्वावलंबन, प्रबल इच्छाशक्ति व रक्षक साहस; ऊर्जा को रचनात्मक दिशा दें।"
            else -> "Saturn Trimsamsha (BPHS Ch. 80): Builds quiet endurance, practical realism, self-reliance and lasting maturity through perseverance." to
                "शनि त्रिंशांश (अध्याय 80): शांत सहनशक्ति, व्यावहारिक यथार्थ, स्वावलंबन व धैर्य से स्थायी परिपक्वता।"
        }

        val h7Benefic = housesD1[6].planetIds.any { it in setOf("jupiter", "venus", "mercury", "moon") }
        val h8Benefic = housesD1[7].planetIds.any { it in setOf("jupiter", "venus", "mercury", "moon") }
        val noteEn = when {
            h7Benefic && h8Benefic -> "Benefics grace both 7th & 8th houses — harmonious partnership longevity and mutual prosperity."
            h7Benefic -> "Benefic presence in 7th house supports cordial partnership, mutual respect and domestic warmth."
            h8Benefic -> "Benefic influence in 8th house strengthens mangalya/longevity and shared family resilience."
            else -> "7th & 8th houses are evaluated through their lords' Navamsha dignity and Shadbala balance."
        }
        val noteHi = when {
            h7Benefic && h8Benefic -> "सप्तम व अष्टम दोनों भावों में शुभ प्रभाव—सुखद दाम्पत्य स्थायित्व व पारस्परिक समृद्धि।"
            h7Benefic -> "सप्तम भाव में शुभ ग्रह सौहार्दपूर्ण साझेदारी, सम्मान व पारिवारिक स्नेह बढ़ाता है।"
            h8Benefic -> "अष्टम भाव में शुभ प्रभाव मांगल्य-दीर्घायु व संयुक्त पारिवारिक संबल देता है।"
            else -> "सप्तम व अष्टम भाव का फल उनके स्वामियों के नवांश बल व षड्बल के अनुसार संतुलित रहता है।"
        }

        return StriJatakaD30Reading(
            lagnaD30LordEn = planetNamesEn[lD30] ?: lD30,
            lagnaD30LordHi = planetNamesHi[lD30] ?: lD30,
            moonD30LordEn = planetNamesEn[mD30] ?: mD30,
            moonD30LordHi = planetNamesHi[mD30] ?: mD30,
            trimsamshaThemeEn = themeEn,
            trimsamshaThemeHi = themeHi,
            seventhAndEighthNoteEn = noteEn,
            seventhAndEighthNoteHi = noteHi,
            empoweringGuidanceEn = "Presented in respectful modern educational framing: D30 highlights inner character resilience and self-mastery for all natives.",
            empoweringGuidanceHi = "आधुनिक व सम्मानजनक शैक्षणिक दृष्टि से: त्रिंशांश (D30) आंतरिक चरित्र-बल व आत्मसंयम को दर्शाता है।"
        )
    }

    // =========================================================================
    // 7. CH. 78 FULL NASHTA JATAKA STEP-BY-STEP RECONSTRUCTION
    // =========================================================================
    fun computeNashtaJatakaFullSteps(
        siderealLagnaLon: Double,
        sunLon: Double,
        moonLon: Double
    ): NashtaJatakaFullSteps {
        val lagnaSign = floor(siderealLagnaLon / 30.0).toInt() % 12
        val lagnaDeg = siderealLagnaLon % 30.0
        val uttarayana = lagnaDeg < 15.0
        val ayanaEn = if (uttarayana) "Uttarayana (Northern Sun — First Hora)" else "Dakshinayana (Southern Sun — Second Hora)"
        val ayanaHi = if (uttarayana) "उत्तरायण (प्रथम होरा)" else "दक्षिणायन (द्वितीय होरा)"

        val rituNamesEn = listOf("Vasanta (Spring)", "Grishma (Summer)", "Varsha (Monsoon)", "Sharad (Autumn)", "Hemanta (Pre-Winter)", "Shishira (Winter)")
        val rituNamesHi = listOf("वसन्त ऋतु", "ग्रीष्म ऋतु", "वर्षा ऋतु", "शरद ऋतु", "हेमन्त ऋतु", "शिशिर ऋतु")
        val rituIdx = (lagnaSign / 2).coerceIn(0, 5)
        val masaNamesEn = listOf("Chaitra", "Vaishakha", "Jyeshtha", "Ashadha", "Shravana", "Bhadrapada", "Ashwin", "Kartika", "Margashirsha", "Pausha", "Magha", "Phalguna")
        val masaNamesHi = listOf("चैत्र", "वैशाख", "ज्येष्ठ", "आषाढ़", "श्रावण", "भाद्रपद", "आश्विन", "कार्तिक", "मार्गशीर्ष", "पौष", "माघ", "फाल्गुन")
        val masaIdx = (rituIdx * 2 + if (lagnaDeg >= 15.0) 1 else 0) % 12

        val diff = AyanamshaAndSolvers.normalizeDegrees(moonLon - sunLon)
        val tithiNum = (floor(diff / 12.0).toInt() % 30) + 1
        val isShukla = tithiNum <= 15
        val nakNum = (floor(moonLon / (360.0 / 27.0)).toInt() % 27) + 1

        return NashtaJatakaFullSteps(
            ayanaEn = ayanaEn, ayanaHi = ayanaHi,
            rituEn = rituNamesEn[rituIdx], rituHi = rituNamesHi[rituIdx],
            masaEn = masaNamesEn[masaIdx], masaHi = masaNamesHi[masaIdx],
            pakshaEn = if (isShukla) "Shukla Paksha (Waxing)" else "Krishna Paksha (Waning)",
            pakshaHi = if (isShukla) "शुक्ल पक्ष" else "कृष्ण पक्ष",
            tithiNumber = tithiNum,
            nakshatraNumber = nakNum,
            methodNoteEn = "Derived via BPHS Ch. 78 Prashna Hora (Ayana), Drekkana/Sign (Ritu & Masa), and Moon-Sun elongation (Paksha, Tithi & Janma Nakshatra).",
            methodNoteHi = "अध्याय 78 की प्रश्न होरा (अयन), द्रेष्काण/राशि (ऋतु-मास) व चन्द्र-सूर्य अंतर (पक्ष, तिथि व नक्षत्र) विधि द्वारा व्युत्पन्न।"
        )
    }

    private data class Quad(val a: String, val b: String, val c: String, val d: String)
}
