package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.ArudhaUpapadaDetailedPhala
import com.mahavtaar.panchanga.domain.model.JaiminiKarakamshaInfo
import com.mahavtaar.panchanga.domain.model.KarakamshaHousePhala
import com.mahavtaar.panchanga.domain.model.KundliHouseEntry
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.RashiDrishtiEntry
import com.mahavtaar.panchanga.domain.model.SpecialHouseCombination
import com.mahavtaar.panchanga.domain.model.UpagrahaEntry
import com.mahavtaar.panchanga.domain.model.UpagrahaHousePhala
import com.mahavtaar.panchanga.domain.model.VargaChartSummary
import com.mahavtaar.panchanga.domain.model.VargaDomainReading

/**
 * Phase 6 BPHS Shloka-Deep Interpretations (Vol. 1 Ch. 6–8, 11–25, 29–30, 33):
 * - Ch. 6–7: Dedicated 16-Varga (D1–D60) domain readings + Pushkara Navamsha detection
 * - Ch. 8: Rashi Drishti (Sign Aspect Matrix)
 * - Ch. 12–24: Authentic 144 Bhavesha shloka summaries & special house combinations
 * - Ch. 25: All 11 Upagrahas × 12 Houses effects
 * - Ch. 29–30 & 33: Arudha Lagna, Upapada & Karakamsha 1st–12th house phala
 */
object BphsVargaAndBhavaDepthEngine {

    private val signLordIds = BphsCoreMathEngine.signLordIds
    private val signEn = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces"
    )
    private val signHi = listOf(
        "मेष", "वृषभ", "मिथुन", "कर्क", "सिंह", "कन्या",
        "तुला", "वृश्चिक", "धनु", "मकर", "कुम्भ", "मीन"
    )
    private val pEn = mapOf(
        "sun" to "Sun", "moon" to "Moon", "mars" to "Mars", "mercury" to "Mercury",
        "jupiter" to "Jupiter", "venus" to "Venus", "saturn" to "Saturn", "rahu" to "Rahu", "ketu" to "Ketu"
    )
    private val pHi = mapOf(
        "sun" to "सूर्य", "moon" to "चन्द्र", "mars" to "मङ्गल", "mercury" to "बुध",
        "jupiter" to "बृहस्पति", "venus" to "शुक्र", "saturn" to "शनि", "rahu" to "राहु", "ketu" to "केतु"
    )

    /** Pushkara Navamsha padas (0-based 1..9 padas inside each sign element). */
    private fun isPushkaraNavamsha(signIndex: Int, degInSign: Double): Boolean {
        val pada = (degInSign / (30.0 / 9.0)).toInt().coerceIn(0, 8) + 1
        return when (signIndex % 4) {
            0 -> pada == 7 || pada == 9 // Fire: Aries, Leo, Sag (Libra, Sag navamshas)
            1 -> pada == 3 || pada == 5 // Earth: Taurus, Virgo, Cap (Pisces, Taurus)
            2 -> pada == 6 || pada == 8 // Air: Gemini, Libra, Aq (Pisces, Taurus)
            else -> pada == 1 || pada == 3 // Water: Cancer, Scorpio, Pisces (Cancer, Virgo)
        }
    }

    /** BPHS Ch. 6–7: Dedicated Classical Domain Readings for all 16 Divisional Charts (D1–D60). */
    fun computeVargaDomainReadings(
        vargas: List<VargaChartSummary>,
        planets: List<KundliPlanetEntry>
    ): List<VargaDomainReading> {
        data class Spec(val code: String, val div: Int, val tEn: String, val tHi: String, val dEn: String, val dHi: String, val karaka: String)
        val specs = listOf(
            Spec("D1", 1, "Rashi (Body & Destiny)", "राशि (तनु एवं समग्र जीवन)", "Physical vitality, life path & overall promise", "शरीर, स्वास्थ्य व समग्र जीवन-फल", "sun"),
            Spec("D2", 2, "Hora (Wealth & Sustenance)", "होरा (धन एवं संपत्ति)", "Accumulated wealth, family prosperity & financial security", "संचित धन, समृद्धि व आर्थिक सुरक्षा", "jupiter"),
            Spec("D3", 3, "Drekkana (Siblings & Valor)", "द्रेक्काण (सहोदर एवं पराक्रम)", "Co-borns, courage, initiative & bodily limbs", "भाई-बहन, साहस, पराक्रम व शरीर के अंग", "mars"),
            Spec("D4", 4, "Chaturthamsha (Assets & Home)", "चतुर्थांश (भूमि, भवन व भाग्य)", "Fixed assets, real estate, mother & residential fortune", "स्थायी संपत्ति, भूमि-भवन, माता व सुख", "moon"),
            Spec("D7", 7, "Saptamsha (Progeny & Legacy)", "सप्तांश (संतान एवं वंश)", "Children, grandchildren, creative lineage & joy", "संतान सुख, वंश-वृद्धि व रचनात्मक विरासत", "jupiter"),
            Spec("D9", 9, "Navamsha (Marriage & Dharma)", "नवांश (विवाह, धर्म एवं बल)", "Spouse, dharmic strength, inner maturity & planetary fruitfulness", "जीवनसाथी, धर्म, ग्रह-बल व भाग्योदय", "venus"),
            Spec("D10", 10, "Dashamsha (Career & Honor)", "दशांश (कर्म एवं पद-प्रतिष्ठा)", "Profession, public authority, achievements & status", "आजीविका, करियर, यश व राजकीय अधिकार", "saturn"),
            Spec("D12", 12, "Dwadashamsha (Parents & Ancestry)", "द्वादशांश (माता-पिता व पितृ)", "Parents' well-being, ancestral heritage & blessings", "माता-पिता का सुख व पैतृक विरासत", "sun"),
            Spec("D16", 16, "Shodashamsha (Vehicles & Comforts)", "षोडशांश (वाहन एवं सुख)", "Conveyances, luxury comforts & mental contentment", "वाहन, भौतिक सुख-सुविधा व आनंद", "venus"),
            Spec("D20", 20, "Vimshamsha (Upasana & Devotion)", "विंशांश (उपासना एवं साधना)", "Spiritual inclinations, Ishta Devata worship & sadhana", "आध्यात्मिक साधना, भक्ति व इष्ट-उपासना", "jupiter"),
            Spec("D24", 24, "Siddhamsha (Learning & Wisdom)", "चतुर्विंशांश (विद्या एवं सिद्धि)", "Higher education, academic degrees, scriptural mastery", "उच्च शिक्षा, शास्त्र-ज्ञान व बौद्धिक सिद्धि", "mercury"),
            Spec("D27", 27, "Bhamsha (Physical Stamina)", "सप्तविंशांश (बल एवं सहनशक्ति)", "Innate physical/mental endurance & core resilience", "शारीरिक-मानसिक बल व सहनशक्ति", "mars"),
            Spec("D30", 30, "Trimshamsha (Vulnerabilities & Shield)", "त्रिशांश (अरिष्ट एवं रक्षा)", "Subtle flaws, health sensitivities & protective character", "सूक्ष्म दोष, स्वास्थ्य संवेदनशीलता व चरित्र रक्षा", "saturn"),
            Spec("D40", 40, "Khavedamsha (Maternal Legacy)", "खवेदांश (मातृकुल शुभाशुभ)", "Auspicious/inauspicious karmas inherited via maternal line", "मातृकुल के शुभाशुभ संस्कार व परिणाम", "moon"),
            Spec("D45", 45, "Akshavedamsha (Paternal & Character)", "अक्षवेदांश (पितृकुल एवं चरित्र)", "Paternal heritage, ethical uprightness & overall conduct", "पितृकुल संस्कार, नैतिक आचरण व समग्र शुभाशुभ", "sun"),
            Spec("D60", 60, "Shashtyamsha (Past-Life Karma)", "षष्ट्यंश (पूर्वजन्म कर्मफल)", "Deepest karmic root verifying all major life yogas", "पूर्वजन्म संचित कर्म व सभी योगों का मूल आधार", "jupiter")
        )
        val vMap = vargas.associateBy { it.code.uppercase() }
        val pushkara = planets.filter { isPushkaraNavamsha(it.signIndex, it.degreeInSign) }.map { pEn[it.id] ?: it.id }

        return specs.map { sp ->
            val v = vMap[sp.code]
            val lSign = v?.lagnaSignIndex ?: 0
            val lLord = signLordIds[lSign]
            val pSigns = v?.planetSigns.orEmpty()
            val lordSign = pSigns[lLord] ?: lSign
            val lordHouse = ((lordSign - lSign + 12) % 12) + 1
            val karakaSign = pSigns[sp.karaka] ?: lSign
            val karakaHouse = ((karakaSign - lSign + 12) % 12) + 1

            val lordStrong = lordHouse in setOf(1, 4, 5, 7, 9, 10, 11)
            val karakaStrong = karakaHouse in setOf(1, 2, 4, 5, 7, 9, 10, 11)
            val (vEn, vHi) = when {
                lordStrong && karakaStrong ->
                    "Strong Promise (${sp.code} Lagna ${signEn[lSign]}, Lord ${pEn[lLord]} in H$lordHouse, Karaka ${pEn[sp.karaka]} in H$karakaHouse)" to
                        "प्रबल शुभ फल (${sp.code} लग्न ${signHi[lSign]}, स्वामी ${pHi[lLord]} भाव $lordHouse में, कारक ${pHi[sp.karaka]} भाव $karakaHouse में)"
                lordStrong || karakaStrong ->
                    "Balanced Growth (${sp.code} Lord in H$lordHouse, Karaka in H$karakaHouse): steady progress with mindful effort." to
                        "संतुलित उन्नति (${sp.code} स्वामी भाव $lordHouse, कारक भाव $karakaHouse): नियमित प्रयास से उत्तम सिद्धि।"
                else ->
                    "Sensitive Domain (${sp.code} Lord in H$lordHouse, Karaka in H$karakaHouse): benefits from discipline & remedies." to
                        "संवेदनशील क्षेत्र (${sp.code} स्वामी भाव $lordHouse, कारक भाव $karakaHouse): संयम व उपाय से सुदृढ़ होगा।"
            }
            val hEn = mutableListOf(
                "${sp.code} Lagna: ${signEn[lSign]} ruled by ${pEn[lLord]} (House $lordHouse).",
                "Primary Significator ${pEn[sp.karaka]} sits in ${signEn[karakaSign]} (House $karakaHouse)."
            )
            val hHi = mutableListOf(
                "${sp.code} लग्न: ${signHi[lSign]} (स्वामी ${pHi[lLord]} भाव $lordHouse में)।",
                "मुख्य कारक ${pHi[sp.karaka]} ${signHi[karakaSign]} राशि (भाव $karakaHouse) में स्थित हैं।"
            )
            if (sp.code == "D9" && pushkara.isNotEmpty()) {
                hEn += "Pushkara Navamsha Blessings: ${pushkara.joinToString(", ")} (extraordinary nourishing dignity)."
                hHi += "पुष्कर नवांश शुभता: ${pushkara.joinToString(", ")} (विशेष पोषक व भाग्यवर्धक बल)।"
            }
            VargaDomainReading(
                code = sp.code, division = sp.div, titleEn = sp.tEn, titleHi = sp.tHi,
                domainEn = sp.dEn, domainHi = sp.dHi, lagnaSignIndex = lSign,
                lagnaLordId = lLord, keySignificatorId = sp.karaka,
                verdictEn = vEn, verdictHi = vHi, highlightsEn = hEn, highlightsHi = hHi,
                pushkaraPlanetsEn = if (sp.code == "D9") pushkara else emptyList(),
                chapterCitation = "BPHS Ch. 6-7"
            )
        }
    }

    /** BPHS Ch. 8: Complete 12-Sign Rashi Drishti (Sign Aspect Matrix). */
    fun computeRashiDrishtiMatrix(planets: List<KundliPlanetEntry>): List<RashiDrishtiEntry> {
        val bySign = planets.groupBy { it.signIndex }
        return (0 until 12).map { s ->
            val aspected = when (s % 3) {
                0 -> listOf(1, 4, 7, 10).filter { it != (s + 1) % 12 } // Movable -> Fixed except adjacent
                1 -> listOf(0, 3, 6, 9).filter { it != (s + 11) % 12 } // Fixed -> Movable except adjacent
                else -> listOf(2, 5, 8, 11).filter { it != s } // Dual -> other 3 Dual signs
            }
            RashiDrishtiEntry(
                signIndex = s, signEn = signEn[s], signHi = signHi[s],
                aspectedSignIndices = aspected,
                aspectedSignsLabelEn = aspected.joinToString(", ") { signEn[it] },
                aspectedSignsLabelHi = aspected.joinToString(", ") { signHi[it] },
                occupants = bySign[s].orEmpty().map { pEn[it.id] ?: it.id }
            )
        }
    }

    /**
     * BPHS Ch. 24: Authentic shloka-faithful 144-entry (12 Lords × 12 Houses) Bhavesha summary.
     */
    fun bhaveshaClassicalVerse(lordHouse: Int, placedHouse: Int): Pair<String, String> =
        BphsShlokaLibraryAndGlossaryEngine.authenticBhaveshaVerse(lordHouse, placedHouse)

    /** BPHS Ch. 12–23: Special Classical House Combinations across H1–H12. */
    fun computeSpecialHouseCombinations(
        planets: List<KundliPlanetEntry>,
        housesD1: List<KundliHouseEntry>
    ): List<SpecialHouseCombination> {
        val pMap = planets.associateBy { it.id }
        fun lord(h: Int) = pMap.getValue(signLordIds[housesD1[(h - 1).coerceIn(0, 11)].signIndex])
        val out = mutableListOf<SpecialHouseCombination>()

        // Ch. 12: Lagna lord in Kendra/Trikona with benefic
        val l1 = lord(1)
        if (l1.houseD1 in setOf(1, 4, 5, 7, 9, 10)) {
            out += SpecialHouseCombination(
                1, "Dehapushti & Vitality (Ch. 12)", "देहपुष्टि व उत्तम आरोग्य (अ. 12)",
                "Lagna lord ${pEn[l1.id]} in Kendra/Trikona (H${l1.houseD1}) grants resilient health and dignified presence.",
                "लग्नेश ${pHi[l1.id]} केन्द्र/त्रिकोण (भाव ${l1.houseD1}) में होने से सुदृढ़ स्वास्थ्य व तेजस्वी व्यक्तित्व मिलता है।",
                true, "BPHS Ch. 12"
            )
        }
        // Ch. 13: 2nd lord in 11th or 11th lord in 2nd (Effortless Wealth)
        val l2 = lord(2); val l11 = lord(11)
        if (l2.houseD1 == 11 || l11.houseD1 == 2 || l2.houseD1 == l11.houseD1) {
            out += SpecialHouseCombination(
                2, "BPHS Ch. 13 Wealth Combination", "अध्याय 13 धन-समृद्धि योग",
                "Mutual link between 2nd lord (${pEn[l2.id]}) and 11th lord (${pEn[l11.id]}) indicates effortless wealth growth.",
                "द्वितीयेश (${pHi[l2.id]}) व एकादशेश (${pHi[l11.id]}) के संबंध से सहज धन संचय का योग बनता है।",
                true, "BPHS Ch. 13"
            )
        }
        // Ch. 15: 4th lord & Moon strength -> Property & Maternal Joy
        val l4 = lord(4); val moon = pMap.getValue("moon")
        if (l4.houseD1 in setOf(1, 4, 5, 9, 10) || moon.isExaltedOrOwn) {
            out += SpecialHouseCombination(
                4, "Griha & Matri-Sukha (Ch. 15)", "गृह-वाहन व मातृ-सुख (अ. 15)",
                "Well-placed 4th lord (${pEn[l4.id]} in H${l4.houseD1}) blesses with comfortable home, vehicles and maternal longevity.",
                "चतुर्थेश (${pHi[l4.id]} भाव ${l4.houseD1}) की शुभ स्थिति से उत्तम गृह, वाहन व मातृ-सुख प्राप्त होता है।",
                true, "BPHS Ch. 15"
            )
        }
        // Ch. 16: 5th lord & Jupiter -> Progeny & Intellect
        val l5 = lord(5); val jup = pMap.getValue("jupiter")
        if (l5.houseD1 in setOf(1, 4, 5, 7, 9, 10, 11) && jup.dignityEn != "Debilitated") {
            out += SpecialHouseCombination(
                5, "Putra & Buddhi Yoga (Ch. 16)", "पुत्र एवं प्रज्ञा योग (अ. 16)",
                "Strong 5th lord (${pEn[l5.id]}) supported by Jupiter indicates virtuous progeny and sharp intellect.",
                "पंचमेश (${pHi[l5.id]}) व बृहस्पति के सहयोग से सुयोग्य संतान व प्रखर बुद्धि प्राप्त होती है।",
                true, "BPHS Ch. 16"
            )
        }
        // Ch. 18: 7th lord & Venus -> Worthy Spouse
        val l7 = lord(7); val ven = pMap.getValue("venus")
        if (l7.houseD1 in setOf(1, 4, 5, 7, 9, 10, 11) && ven.dignityEn != "Debilitated") {
            out += SpecialHouseCombination(
                7, "Kalatra Saubhagya (Ch. 18)", "कलत्र सौभाग्य योग (अ. 18)",
                "Auspicious 7th lord (${pEn[l7.id]} in H${l7.houseD1}) with dignified Venus confers a devoted, harmonious spouse.",
                "शुभ सप्तमेश (${pHi[l7.id]} भाव ${l7.houseD1}) व सबल शुक्र से सुशील जीवनसाथी व मधुर दांपत्य मिलता है।",
                true, "BPHS Ch. 18"
            )
        }
        // Ch. 20: 9th lord & Sun -> Fortunate Father & Dharma
        val l9 = lord(9)
        if (l9.houseD1 in setOf(1, 4, 5, 9, 10, 11)) {
            out += SpecialHouseCombination(
                9, "Bhagya & Pitri-Kripa (Ch. 20)", "भाग्य एवं पितृ-कृपा (अ. 20)",
                "9th lord (${pEn[l9.id]}) in H${l9.houseD1} grants long-lived/respected father, righteous luck and auspicious mentors.",
                "नवमेश (${pHi[l9.id]}) भाव ${l9.houseD1} में होने से पिता का गौरव, गुरु-कृपा व निरंतर भाग्योदय होता है।",
                true, "BPHS Ch. 20"
            )
        }
        // Ch. 21: 10th lord in Kendra/Trikona -> Karma Fame
        val l10 = lord(10)
        if (l10.houseD1 in setOf(1, 4, 5, 7, 9, 10, 11)) {
            out += SpecialHouseCombination(
                10, "Kirti & Rajya-Samman (Ch. 21)", "कीर्ति एवं कर्म-यश (अ. 21)",
                "10th lord (${pEn[l10.id]} in H${l10.houseD1}) bestows public fame, noble deeds and leadership recognition.",
                "दशमेश (${pHi[l10.id]} भाव ${l10.houseD1}) से समाज में यश, श्रेष्ठ कर्म व उच्च पद की प्राप्ति होती है।",
                true, "BPHS Ch. 21"
            )
        }
        return out
    }

    /** BPHS Ch. 25: Upagrahas × 12 Houses Classical Effects. */
    fun computeUpagrahaHousePhalas(upagrahas: List<UpagrahaEntry>): List<UpagrahaHousePhala> {
        val roleEn = mapOf(
            "dhooma" to "fiery temperament & sharp drive",
            "vyatipata" to "intense ambition & sudden shifts",
            "parivesha" to "radiant wisdom, devotion & serene speech",
            "indrachapa" to "wealth, truthfulness, scholarship & courage",
            "upaketu" to "artistic flair, diplomacy & learning",
            "gulika" to "intense karma, deep resilience & material focus",
            "mandi" to "karmic discipline & vigilance in vitality",
            "kala" to "punctual rigor & administrative edge",
            "mrityu" to "transformative endurance & caution",
            "ardhaprahara" to "practical enterprise & swift decisions",
            "yamaghantaka" to "Jupiterian protection, charity & auspiciousness"
        )
        val roleHi = mapOf(
            "dhooma" to "तेजस्वी स्वभाव व तीव्र ऊर्जा",
            "vyatipata" to "प्रबल महत्वाकांक्षा व आकस्मिक मोड़",
            "parivesha" to "सौम्य ज्ञान, भक्ति व मधुर वाणी",
            "indrachapa" to "धन, सत्यनिष्ठा, विद्वत्ता व साहस",
            "upaketu" to "कलात्मक कौशल, कूटनीति व विद्या",
            "gulika" to "गहन कर्म-प्रभाव, धैर्य व भौतिक एकाग्रता",
            "mandi" to "कर्मठ अनुशासन व स्वास्थ्य सजगता",
            "kala" to "समयबद्धता व प्रशासनिक तीक्ष्णता",
            "mrityu" to "रूपांतरणकारी सहनशीलता व सावधानी",
            "ardhaprahara" to "व्यावहारिक उद्यम व त्वरित निर्णय",
            "yamaghantaka" to "गुरु-तुल्य रक्षा, दान व मांगलिक शुभता"
        )
        val beneficUpas = setOf("parivesha", "indrachapa", "upaketu", "yamaghantaka")
        return upagrahas.map { u ->
            val h = u.houseD1
            val isGoodHouse = if (u.id in beneficUpas) h in setOf(1, 2, 4, 5, 7, 9, 10, 11) else h in setOf(3, 6, 10, 11)
            val eEn = if (isGoodHouse) {
                "${u.nameEn} in House $h acts constructively: brings ${roleEn[u.id] ?: "distinct focus"} and strengthens house outcomes."
            } else {
                "${u.nameEn} in House $h brings ${roleEn[u.id] ?: "subtle friction"}; requires mindful balance in H$h affairs."
            }
            val eHi = if (isGoodHouse) {
                "${u.nameHi} भाव $h में अनुकूल है: ${roleHi[u.id] ?: "विशेष प्रभाव"} द्वारा इस भाव को बल देता है।"
            } else {
                "${u.nameHi} भाव $h में ${roleHi[u.id] ?: "संवेदनशीलता"} लाता है; इस भाव के विषयों में संतुलन रखें।"
            }
            UpagrahaHousePhala(
                upagrahaId = u.id, nameEn = u.nameEn, nameHi = u.nameHi,
                houseNumber = h, effectEn = eEn, effectHi = eHi
            )
        }
    }

    /** BPHS Ch. 29–30 & 33: Detailed Arudha Lagna, Upapada & Karakamsha 1st–12th House Phala. */
    fun computeArudhaUpapadaAndKarakamsha(
        arudhaLagnaSignIndex: Int,
        upapadaSignIndex: Int,
        karakamsha: JaiminiKarakamshaInfo?,
        planets: List<KundliPlanetEntry>,
        isMoonWaxing: Boolean
    ): Pair<ArudhaUpapadaDetailedPhala, List<KarakamshaHousePhala>> {
        val benefics = setOf("jupiter", "venus", "mercury") + if (isMoonWaxing) setOf("moon") else emptySet()
        val bySign = planets.groupBy { it.signIndex }

        val al11 = (arudhaLagnaSignIndex + 10) % 12
        val al12 = (arudhaLagnaSignIndex + 11) % 12
        val al11P = bySign[al11].orEmpty()
        val al12P = bySign[al12].orEmpty()
        val ul2 = (upapadaSignIndex + 1) % 12
        val ul2P = bySign[ul2].orEmpty()

        val alFinEn = "Arudha Lagna in ${signEn[arudhaLagnaSignIndex]} shapes public image & material rise."
        val alFinHi = "${signHi[arudhaLagnaSignIndex]} में आरूढ़ लग्न सामाजिक प्रतिष्ठा व भौतिक उत्थान का सूचक है।"
        val al1112En = "11th from AL (${signEn[al11]}: ${al11P.joinToString { pEn[it.id] ?: it.id }.ifBlank { "empty" }}) shows income streams; 12th (${signEn[al12]}: ${al12P.joinToString { pEn[it.id] ?: it.id }.ifBlank { "empty" }}) governs expenditures."
        val al1112Hi = "आरूढ़ से 11वाँ (${signHi[al11]}: ${al11P.joinToString { pHi[it.id] ?: it.id }.ifBlank { "रिक्त" }}) आय के स्रोत व 12वाँ (${signHi[al12]}: ${al12P.joinToString { pHi[it.id] ?: it.id }.ifBlank { "रिक्त" }}) व्यय दिशा दर्शाता है।"
        val ulSpouseEn = "Upapada Lagna in ${signEn[upapadaSignIndex]} reflects spouse's lineage, values and marriage blessing."
        val ulSpouseHi = "${signHi[upapadaSignIndex]} उपपद लग्न जीवनसाथी के कुल, संस्कार व वैवाहिक सुख को दर्शाता है।"
        val ul2Ben = ul2P.any { it.id in benefics }
        val ul2En = if (ul2Ben) {
            "2nd from Upapada (${signEn[ul2]}) hosts benefic influence: strong longevity, harmony and prosperity in marriage."
        } else {
            "2nd from Upapada (${signEn[ul2]}): nurture clear communication and shared dharmic rituals for lasting marital peace."
        }
        val ul2Hi = if (ul2Ben) {
            "उपपद से द्वितीय भाव (${signHi[ul2]}) में शुभ प्रभाव: दीर्घ व सौहार्दपूर्ण दांपत्य का संकेत।"
        } else {
            "उपपद से द्वितीय भाव (${signHi[ul2]}): मधुर संवाद व संयुक्त धर्म-कर्म से वैवाहिक सुख सुदृढ़ रहता है।"
        }

        val arudhaPhala = ArudhaUpapadaDetailedPhala(
            arudhaLagnaSignIndex = arudhaLagnaSignIndex, upapadaSignIndex = upapadaSignIndex,
            arudhaFinanceEn = alFinEn, arudhaFinanceHi = alFinHi,
            eleventhTwelfthFromAlEn = al1112En, eleventhTwelfthFromAlHi = al1112Hi,
            upapadaSpouseEn = ulSpouseEn, upapadaSpouseHi = ulSpouseHi,
            secondFromUpapadaEn = ul2En, secondFromUpapadaHi = ul2Hi
        )

        val kkSign = karakamsha?.karakamshaSignIndex ?: 0
        val kkThemesEn = listOf(
            "1st (Karakamsha): Soul purpose, core inclination and public vocation.",
            "2nd from Karakamsha: Speech, family nourishment and wealth support.",
            "3rd from Karakamsha: Courage, enterprise and valorous skills.",
            "4th from Karakamsha: Mansions, vehicles, happiness and inner peace.",
            "5th from Karakamsha: Mantras, scholarship, authorship and progeny.",
            "6th from Karakamsha: Triumph over adversaries and agrarian/service work.",
            "7th from Karakamsha: Spouse character and devoted partnership.",
            "8th from Karakamsha: Longevity, occult insight and resilience.",
            "9th from Karakamsha: Dharma, preceptors, charity and truthful conduct.",
            "10th from Karakamsha: High career status, royal/public service and renown.",
            "11th from Karakamsha: Effortless gains, noble friendships and fulfillment.",
            "12th from Karakamsha: Spiritual liberation (Moksha); Ketu/benefics here indicate supreme emancipation."
        )
        val kkThemesHi = listOf(
            "प्रथम (कारकांश): आत्मा का उद्देश्य, मुख्य प्रवृत्ति व कर्म-दिशा।",
            "कारकांश से द्वितीय: वाणी, कुटुम्ब पोषण व धन-आधार।",
            "कारकांश से तृतीय: पराक्रम, साहस व कौशल।",
            "कारकांश से चतुर्थ: भवन, वाहन, गृह-सुख व आंतरिक शांति।",
            "कारकांश से पंचम: मंत्र-ज्ञान, शास्त्र-लेखन व संतान सुख।",
            "कारकांश से षष्ठ: शत्रु-विजय व सेवा-कौशल।",
            "कारकांश से सप्तम: जीवनसाथी का स्वभाव व दांपत्य सौहार्द।",
            "कारकांश से अष्टम: आयु, गूढ़ ज्ञान व धैर्य।",
            "कारकांश से नवम: धर्म, गुरु-भक्ति, दान व सत्यनिष्ठा।",
            "कारकांश से दशम: उच्च पद-प्रतिष्ठा, कर्म-सिद्धि व यश।",
            "कारकांश से एकादश: सहज आय, श्रेष्ठ मित्र व सिद्धि।",
            "कारकांश से द्वादश: मोक्ष एवं आध्यात्मिक मुक्ति (केतु/शुभ ग्रह परम शुभ)।"
        )

        val kkList = (1..12).map { off ->
            val s = (kkSign + off - 1) % 12
            val occ = bySign[s].orEmpty()
            val occEn = occ.map { pEn[it.id] ?: it.id }
            val extraEn = if (off == 12 && occ.any { it.id == "ketu" }) " Ketu in 12th from Karakamsha signals deep Moksha potential (BPHS Ch. 33)." else ""
            val extraHi = if (off == 12 && occ.any { it.id == "ketu" }) " कारकांश से द्वादश में केतु परम मोक्ष-प्रदायक योग है (अ. 33)।" else ""
            KarakamshaHousePhala(
                offsetFromKarakamsha = off, signIndex = s, occupants = occEn,
                effectEn = "${kkThemesEn[off - 1]}$extraEn",
                effectHi = "${kkThemesHi[off - 1]}$extraHi"
            )
        }
        return arudhaPhala to kkList
    }
}
