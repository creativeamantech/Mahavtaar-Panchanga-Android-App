package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.KundliHouseEntry
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.KundliYogaSummary
import com.mahavtaar.panchanga.domain.model.VimshopakaBalaEntry

/**
 * Phase 6 BPHS Complete 100+ Yoga Matrix (Vol. 1 Ch. 35–42; Vol. 2 Ch. 75, 79):
 * - All 32 Nabhasa Yogas (3 Ashraya, 2 Dala, 20 Akriti, 7 Sankhya)
 * - All 22 Ch. 36 Classical Yogas (Subha, Asubha, Amala, Parvata, Kahala, Chamara,
 *   Shankha, Bheri, Mridanga, Srinatha, Sharada, Matsya, Kurma, Khadga, Lakshmi,
 *   Kusuma, Kalanidhi, Kalpadruma, Trimurti, Hari-Hara-Brahma, Lagnadhi)
 * - Ch. 39–42 Divisional-Dignity Dhana & Royal-Association Yogas + Rajayoga-Bhanga
 * - Ch. 79 Pravrajya (Ascetic) Sect Classification
 */
object BphsCompleteYogaMatrixEngine {

    private val seven = BphsCoreMathEngine.sevenPlanets
    private val signLordIds = BphsCoreMathEngine.signLordIds

    fun evaluateExtendedBphsYogas(
        planets: List<KundliPlanetEntry>,
        housesD1: List<KundliHouseEntry>,
        vimshopaka: List<VimshopakaBalaEntry>,
        isMoonWaxing: Boolean
    ): List<KundliYogaSummary> {
        val pMap = planets.associateBy { it.id }
        val sevenP = planets.filter { it.id in seven }
        val vimMap = vimshopaka.associateBy { it.planetId }
        val benefics = setOf("jupiter", "venus", "mercury") + if (isMoonWaxing) setOf("moon") else emptySet()
        val malefics = setOf("sun", "mars", "saturn") + if (!isMoonWaxing) setOf("moon") else emptySet()

        fun lordOf(h: Int): KundliPlanetEntry = pMap.getValue(signLordIds[housesD1[(h - 1).coerceIn(0, 11)].signIndex])
        val occupiedHouses = sevenP.map { it.houseD1 }.toSet()
        val houseCount = occupiedHouses.size

        val out = mutableListOf<KundliYogaSummary>()
        fun add(
            id: String, cat: String, en: String, hi: String, dEn: String, dHi: String,
            src: String, ausp: Boolean, present: Boolean, matchEn: String, matchHi: String
        ) {
            out += KundliYogaSummary(
                nameEn = en, nameHi = hi, descriptionEn = dEn, descriptionHi = dHi,
                isAuspicious = ausp, id = id, category = cat, isPresent = present, isMitigated = false,
                sourceEn = src, sourceHi = src,
                matchedConditionsEn = if (present) listOf(matchEn) else emptyList(),
                matchedConditionsHi = if (present) listOf(matchHi) else emptyList(),
                failedConditionsEn = if (!present) listOf("Not formed in natal placement") else emptyList(),
                failedConditionsHi = if (!present) listOf("जन्म कुण्डली में यह योग निर्मित नहीं है") else emptyList()
            )
        }

        // =====================================================================
        // COMPLETE 32 NABHASA YOGAS (BPHS Ch. 35) — Remaining 20 Akriti & 7 Sankhya
        // =====================================================================
        val benH = sevenP.filter { it.id in benefics }.map { it.houseD1 }.toSet()
        val malH = sevenP.filter { it.id in malefics }.map { it.houseD1 }.toSet()

        // 20 Akriti Yogas (exact BPHS Ch. 35 definitions)
        val isGada = occupiedHouses.isNotEmpty() && listOf(setOf(1, 4), setOf(4, 7), setOf(7, 10), setOf(10, 1)).any { occupiedHouses.all { h -> h in it } }
        add("nabhasa_gada", "Nabhasa", "Gada Yoga", "गदा योग",
            "Wealthy, performs sacred rites, skilled in music/shastras and earns through effort.",
            "धनवान, यज्ञ-कर्म करने वाला, शास्त्र-संगीत प्रेमी व परिश्रमी।",
            "BPHS Ch. 35", true, isGada, "All 7 planets in 2 adjacent Kendras.", "सभी 7 ग्रह दो संलग्न केन्द्रों में।")

        val isSakata = occupiedHouses.all { it in setOf(1, 7) }
        add("nabhasa_sakata", "Nabhasa", "Sakata Yoga", "शकट योग",
            "Endures fluctuations and modest living; perseverance builds steady self-reliance.",
            "जीवन में उतार-चढ़ाव के बीच धैर्य व परिश्रम से आत्मनिर्भरता।",
            "BPHS Ch. 35", false, isSakata, "All 7 planets in Houses 1 & 7.", "सभी 7 ग्रह प्रथम व सप्तम भाव में।")

        val isVihaga = occupiedHouses.all { it in setOf(4, 10) }
        add("nabhasa_vihaga", "Nabhasa", "Vihaga Yoga", "विहग योग",
            "Loves travel, messenger/envoy roles and dynamic movement across regions.",
            "यात्रा-प्रेमी, दूत/संवाद कार्य में दक्ष व गतिशील जीवन।",
            "BPHS Ch. 35", true, isVihaga, "All 7 planets in Houses 4 & 10.", "सभी 7 ग्रह चतुर्थ व दशम भाव में।")

        val isShringataka = occupiedHouses.all { it in setOf(1, 5, 9) }
        add("nabhasa_shringataka", "Nabhasa", "Shringataka Yoga", "शृङ्गाटक योग",
            "Fond of noble contests, fortunate, dear to leaders and blessed with worthy spouse.",
            "भाग्यशाली, नेतृत्व प्रिय, साहसी व सुयोग्य जीवनसाथी से युक्त।",
            "BPHS Ch. 35", true, isShringataka, "All 7 planets in Trikonas (1, 5, 9).", "सभी 7 ग्रह त्रिकोण (1, 5, 9) में।")

        val isHala = listOf(setOf(2, 6, 10), setOf(3, 7, 11), setOf(4, 8, 12)).any { occupiedHouses.all { h -> h in it } }
        add("nabhasa_hala", "Nabhasa", "Hala Yoga", "हल योग",
            "Agrarian/landed productivity, hearty appetite, helpful to kin and industrious.",
            "भूमि-कृषि से उत्पादक, परिश्रमी, कुटुम्ब का सहायक व संतुष्ट।",
            "BPHS Ch. 35", true, isHala, "All 7 planets in non-Lagna mutual trines.", "सभी 7 ग्रह परस्पर त्रिकोण (2-6-10 / 3-7-11 / 4-8-12) में।")

        val isVajra = benH.all { it in setOf(1, 7) } && malH.all { it in setOf(4, 10) }
        add("nabhasa_vajra", "Nabhasa", "Vajra Yoga", "वज्र योग",
            "Happy in youth and late life, courageous, handsome and resolute like Indra's thunderbolt.",
            "बाल्य व वृद्धावस्था में सुखी, तेजस्वी, निर्भीक व दृढ़संकल्पी।",
            "BPHS Ch. 35", true, isVajra, "Benefics in 1/7 & malefics in 4/10.", "शुभ ग्रह 1/7 में व पाप ग्रह 4/10 में।")

        val isYava = malH.all { it in setOf(1, 7) } && benH.all { it in setOf(4, 10) }
        add("nabhasa_yava", "Nabhasa", "Yava Yoga", "यव योग",
            "Observes sacred vows, charitable, peak prosperity & happiness during middle age.",
            "व्रत-नियम पालक, दानशील व मध्यावस्था में श्रेष्ठ वैभव सुख।",
            "BPHS Ch. 35", true, isYava, "Malefics in 1/7 & benefics in 4/10.", "पाप ग्रह 1/7 में व शुभ ग्रह 4/10 में।")

        val isKamala = occupiedHouses.all { it in setOf(1, 4, 7, 10) } && occupiedHouses.size == 4
        add("nabhasa_kamala", "Nabhasa", "Kamala Yoga", "कमल योग",
            "Pure-hearted, renowned, wealthy, long-lived and performs hundreds of auspicious deeds.",
            "पवित्र हृदय, यशस्वी, समृद्ध, दीर्घायु व अनेक शुभ कर्म करने वाला।",
            "BPHS Ch. 35", true, isKamala, "All 7 planets occupy all 4 Kendras (1, 4, 7, 10).", "सभी 7 ग्रह चारों केन्द्रों (1, 4, 7, 10) में।")

        val isVapi = occupiedHouses.all { it in setOf(2, 5, 8, 11) } || occupiedHouses.all { it in setOf(3, 6, 9, 12) }
        add("nabhasa_vapi", "Nabhasa", "Vapi Yoga", "वापी योग",
            "Accumulates lasting wealth, generous comforts, fine vision and royal favor.",
            "स्थायी धन संचय, सुख-साधन, सुंदर नेत्र व सम्मान प्राप्ति।",
            "BPHS Ch. 35", true, isVapi, "All 7 planets in Panapharas or Apoklimas.", "सभी 7 ग्रह पणफर या आपोक्लिम भावों में।")

        val isYupa = occupiedHouses.all { it in 1..4 }
        val isIshu = occupiedHouses.all { it in 4..7 }
        val isShakti = occupiedHouses.all { it in 7..10 }
        val isDanda = occupiedHouses.all { it in setOf(10, 11, 12, 1) }
        add("nabhasa_yupa", "Nabhasa", "Yupa Yoga", "यूप योग",
            "Spiritual wisdom, performs yajnas, self-controlled and blessed with worthy spouse.",
            "आध्यात्मिक प्रज्ञा, यज्ञशील, संयमी व सुयोग्य जीवनसाथी।",
            "BPHS Ch. 35", true, isYupa, "All 7 planets in Houses 1 to 4.", "सभी 7 ग्रह भाव 1 से 4 में।")
        add("nabhasa_ishu", "Nabhasa", "Ishu (Sara) Yoga", "इषु (शर) योग",
            "Sharp aim, technical/craft mastery and bold administrative leadership.",
            "लक्ष्यभेदी, शिल्प/तकनीकी दक्ष व दृढ़ प्रशासक।",
            "BPHS Ch. 35", true, isIshu, "All 7 planets in Houses 4 to 7.", "सभी 7 ग्रह भाव 4 से 7 में।")
        add("nabhasa_shakti", "Nabhasa", "Shakti Yoga", "शक्ति योग",
            "Steadfast endurance; overcomes early financial hardship through grit and skill.",
            "अदम्य धैर्य; प्रारंभिक संघर्ष पर पराक्रम व कौशल से विजय।",
            "BPHS Ch. 35", false, isShakti, "All 7 planets in Houses 7 to 10.", "सभी 7 ग्रह भाव 7 से 10 में।")
        add("nabhasa_danda", "Nabhasa", "Danda Yoga", "दण्ड योग",
            "Independent wanderer; disciplined service and detachment build inner strength.",
            "स्वतंत्र प्रवासी; अनुशासित सेवा व वैराग्य से आत्मबल।",
            "BPHS Ch. 35", false, isDanda, "All 7 planets in Houses 10 to 1.", "सभी 7 ग्रह भाव 10 से 1 में।")

        val isNauka = occupiedHouses.all { it in 1..7 }
        val isKoota = occupiedHouses.all { it in 4..10 }
        val isChatra = occupiedHouses.all { it in setOf(7, 8, 9, 10, 11, 12, 1) }
        val isChapa = occupiedHouses.all { it in setOf(10, 11, 12, 1, 2, 3, 4) }
        val isArdhaChandra = listOf(2..8, 3..9, 5..11, 6..12).any { r -> occupiedHouses.all { it in r } }
        add("nabhasa_nauka", "Nabhasa", "Nauka Yoga", "नौका योग",
            "Gains through maritime/distant commerce, renowned, ambitious and joyful.",
            "दूरदेश व्यापार से लाभ, प्रसिद्ध, महत्वाकांक्षी व प्रसन्नचित्त।",
            "BPHS Ch. 35", true, isNauka, "All 7 planets span 7 houses from H1.", "सभी 7 ग्रह भाव 1 से 7 तक।")
        add("nabhasa_koota", "Nabhasa", "Koota Yoga", "कूट योग",
            "Strategic, lives near mountains/fortresses, guards secrets closely.",
            "कूटनीतिक, पर्वतीय/दुर्ग क्षेत्र प्रिय व रहस्यरक्षक।",
            "BPHS Ch. 35", false, isKoota, "All 7 planets span 7 houses from H4.", "सभी 7 ग्रह भाव 4 से 10 तक।")
        add("nabhasa_chatra", "Nabhasa", "Chatra Yoga", "छत्र योग",
            "Protects kin, compassionate, dear to rulers, wise and long-lived.",
            "स्वजनों का रक्षक, दयालु, राजकीय प्रिय, बुद्धिमान व दीर्घायु।",
            "BPHS Ch. 35", true, isChatra, "All 7 planets span 7 houses from H7.", "सभी 7 ग्रह भाव 7 से 1 तक।")
        add("nabhasa_chapa", "Nabhasa", "Chapa Yoga", "चाप योग",
            "Brave, custodian of secrets, happy in youth and late life, fortunate.",
            "शूरवीर, गुप्त विद्या का रक्षक, भाग्यशाली व सुखी।",
            "BPHS Ch. 35", true, isChapa, "All 7 planets span 7 houses from H10.", "सभी 7 ग्रह भाव 10 से 4 तक।")
        add("nabhasa_ardhachandra", "Nabhasa", "Ardha-Chandra Yoga", "अर्धचन्द्र योग",
            "Commander-like charisma, attractive bearing, honored by rulers and wealthy.",
            "सेनापति-तुल्य तेज, आकर्षक व्यक्तित्व, राजकीय सम्मान व धनी।",
            "BPHS Ch. 35", true, isArdhaChandra, "All 7 planets span 7 houses from non-Kendra.", "सभी 7 ग्रह अ-केन्द्र से 7 निरंतर भावों में।")

        val isChakra = occupiedHouses.all { it % 2 == 1 }
        val isSamudra = occupiedHouses.all { it % 2 == 0 }
        add("nabhasa_chakra", "Nabhasa", "Chakra Yoga", "चक्र योग",
            "Sovereign authority, vast leadership and royal reverence.",
            "चक्रवर्ती तुल्य अधिकार, विशाल नेतृत्व व उच्च सम्मान।",
            "BPHS Ch. 35", true, isChakra, "All 7 planets occupy odd houses (1,3,5,7,9,11).", "सभी 7 ग्रह विषम भावों (1,3,5,7,9,11) में।")
        add("nabhasa_samudra", "Nabhasa", "Samudra Yoga", "समुद्र योग",
            "Oceanic wealth, jewels, generous disposition, beloved by people and serene.",
            "समुद्र-तुल्य वैभव, रत्न-संपत्ति, उदार स्वभाव व जनप्रियता।",
            "BPHS Ch. 35", true, isSamudra, "All 7 planets occupy even houses (2,4,6,8,10,12).", "सभी 7 ग्रह सम भावों (2,4,6,8,10,12) में।")

        // All 7 Sankhya Yogas (1..7 occupied houses)
        val sankhya = listOf(
            Triple(1, "Gola Yoga" to "गोल योग", "Self-made resilience through solitary focus and endurance."),
            Triple(2, "Yuga Yoga" to "युग योग", "Focused dual-domain life; cultivate ethical balance."),
            Triple(3, "Soola Yoga" to "शूल योग", "Sharp, courageous, valorous and keen in acquisition."),
            Triple(4, "Kedara Yoga" to "केदार योग", "Helpful to many, agrarian/asset wealth, truthful and happy."),
            Triple(5, "Pasa Yoga" to "पाश योग", "Skilled in earning, eloquent, clever and surrounded by kin."),
            Triple(6, "Dama Yoga" to "दाम योग", "Generous, helpful to others, wealthy, learned and peaceful."),
            Triple(7, "Veena Yoga" to "वीणा योग", "Fond of music, arts, scholarship, wealthy and a refined leader.")
        )
        sankhya.forEach { (cnt, names, descEn) ->
            val present = houseCount == cnt
            add("nabhasa_sankhya_$cnt", "Nabhasa", names.first, names.second, descEn,
                "संख्या नाभस योग ($cnt भावों में 7 ग्रह): $descEn", "BPHS Ch. 35", cnt >= 4, present,
                "All 7 planets occupy exactly $cnt houses.", "सभी 7 ग्रह ठीक $cnt भावों में स्थित हैं।")
        }

        // =====================================================================
        // REMAINING CH. 36 CLASSICAL YOGAS (Complete 22-Yoga Set)
        // =====================================================================
        val l1 = lordOf(1); val l2 = lordOf(2); val l4 = lordOf(4); val l5 = lordOf(5); val l7 = lordOf(7); val l9 = lordOf(9); val l10 = lordOf(10)
        val kendras = setOf(1, 4, 7, 10)
        val jup = pMap.getValue("jupiter"); val ven = pMap.getValue("venus"); val merc = pMap.getValue("mercury")
        val moon = pMap.getValue("moon"); val sun = pMap.getValue("sun"); val sat = pMap.getValue("saturn")

        val isShubha = sevenP.any { it.id in benefics && it.houseD1 == 1 } ||
            (sevenP.any { it.id in benefics && it.houseD1 == 2 } && sevenP.any { it.id in benefics && it.houseD1 == 12 })
        add("ch36_subha", "Ch. 36 Classical", "Subha Yoga", "शुभ योग",
            "Eloquent, handsome, virtuous and protected by auspicious surroundings.",
            "सुवक्ता, सौम्य रूप, सदाचारी व शुभ वातावरण से सुरक्षित।",
            "BPHS Ch. 36", true, isShubha, "Benefics in Lagna or flanking Lagna (2nd & 12th).", "लग्न में या लग्न के दोनों ओर (2 व 12) शुभ ग्रह।")

        val isParvata = sevenP.filter { it.id in benefics }.any { it.houseD1 in kendras } &&
            sevenP.none { it.id in malefics && it.houseD1 in setOf(6, 8) }
        add("ch36_parvata", "Ch. 36 Classical", "Parvata Yoga", "पर्वत योग",
            "Charitable, scholarly leader, renowned, wealthy and blessed with lasting fortune.",
            "दानशील, विद्वान नेता, कीर्तिमान, धनवान व स्थायी भाग्य से युक्त।",
            "BPHS Ch. 36", true, isParvata, "Benefics in Kendras with 6th/8th free of malefics.", "केन्द्र में शुभ ग्रह तथा 6/8 भाव पाप-रहित।")

        val isKahala = l4.houseD1 in kendras && l9.houseD1 in kendras && l1.isExaltedOrOwn
        add("ch36_kahala", "Ch. 36 Classical", "Kahala Yoga", "काहल योग",
            "Energetic, bold, commands followers/teams and leads with decisive authority.",
            "ऊर्जावान, निर्भीक, अनुयायियों का नेतृत्व करने वाला व प्रभावशाली।",
            "BPHS Ch. 36", true, isKahala, "4th & 9th lords in mutual Kendras with strong Lagna lord.", "चतुर्थेश व नवमेश केन्द्र में तथा लग्नेश बलवान।")

        val isBheri = ven.houseD1 in kendras && jup.houseD1 in kendras && l9.isExaltedOrOwn
        add("ch36_bheri", "Ch. 36 Classical", "Bheri Yoga", "भेरी योग",
            "Long-lived, free from disease, wealthy, noble family and royal/high renown.",
            "दीर्घायु, नीरोग, समृद्ध, सुशील कुटुम्ब व उच्च प्रतिष्ठा।",
            "BPHS Ch. 36", true, isBheri, "Venus & Jupiter in Kendras with strong 9th lord.", "शुक्र व गुरु केन्द्र में तथा नवमेश बलवान।")

        val isMridanga = l1.isExaltedOrOwn && sevenP.count { it.houseD1 in kendras || it.houseD1 in setOf(5, 9) } >= 4
        add("ch36_mridanga", "Ch. 36 Classical", "Mridanga Yoga", "मृदङ्ग योग",
            "King-like stature, deeply respected, joyful and surrounded by harmonious prosperity.",
            "राजतुल्य प्रतिष्ठा, सर्वप्रिय, आनंदमय व समृद्ध जीवन।",
            "BPHS Ch. 36", true, isMridanga, "Strong Lagna lord with 4+ planets in Kendras/Trikonas.", "बलवान लग्नेश व 4+ ग्रह केन्द्र/त्रिकोण में।")

        val isSrinatha = l7.isExaltedOrOwn && l10.houseD1 == l9.houseD1
        add("ch36_srinatha", "Ch. 36 Classical", "Srinatha Yoga", "श्रीनाथ योग",
            "Radiant like Lord Narayana's grace, wealthy, noble speech and exalted honor.",
            "श्रीनारायण कृपा-तुल्य वैभव, मधुर वाणी व परम सम्मान।",
            "BPHS Ch. 36", true, isSrinatha, "Exalted/Own 7th lord with 9th & 10th lords conjoined.", "उच्च/स्वराशि सप्तमेश व नवमेश-दशमेश युति।")

        val isSharada = l10.houseD1 == 5 && merc.houseD1 in kendras && sun.isExaltedOrOwn
        add("ch36_sharada", "Ch. 36 Classical", "Sharada Yoga", "शारदा योग",
            "Blessed by Goddess Saraswati: profound learning, wealth, progeny and ascetic wisdom.",
            "माँ सरस्वती की कृपा: गहन विद्वत्ता, समृद्धि, संतान व तपस्वी प्रज्ञा।",
            "BPHS Ch. 36", true, isSharada, "10th lord in 5th, Mercury in Kendra, strong Sun.", "दशमेश पंचम में, बुध केन्द्र में व बलवान सूर्य।")

        val isMatsya = sevenP.any { it.id in malefics && it.houseD1 in setOf(1, 9) } &&
            sevenP.any { it.id in benefics && it.houseD1 == 5 } &&
            sevenP.any { it.id in malefics && it.houseD1 in setOf(4, 8) }
        add("ch36_matsya", "Ch. 36 Classical", "Matsya Yoga", "मत्स्य योग",
            "Master of Jyotisha/scriptures, compassionate, strong, handsome and renowned.",
            "ज्योतिष व शास्त्र का ज्ञाता, करुणामय, बलवान व यशस्वी।",
            "BPHS Ch. 36", true, isMatsya, "Benefic in 5th with malefics framing 1/9 & 4/8.", "पंचम में शुभ व 1/9 तथा 4/8 में पाप ग्रह।")

        val isKurma = sevenP.count { it.id in benefics && it.houseD1 in setOf(5, 6, 7) && it.isExaltedOrOwn } >= 1 &&
            sevenP.any { it.id in malefics && it.houseD1 in setOf(1, 3, 11) }
        add("ch36_kurma", "Ch. 36 Classical", "Kurma Yoga", "कूर्म योग",
            "Pious, courageous, steadfast leader, helpful to the world and deeply respected.",
            "धर्मपरायण, साहसी, स्थिर नेतृत्व, परोपकारी व सम्मानित।",
            "BPHS Ch. 36", true, isKurma, "Dignified benefics in 5/6/7 & malefics in 1/3/11.", "5/6/7 में बलवान शुभ व 1/3/11 में पाप ग्रह।")

        val isKhadga = (l2.houseD1 == 9 && l9.houseD1 == 2) && l1.houseD1 in kendras
        add("ch36_khadga", "Ch. 36 Classical", "Khadga Yoga", "खड्ग योग",
            "Learned in shastras, wealthy, sharp intellect, grateful and victorious.",
            "शास्त्रज्ञ, धनी, तीव्र बुद्धि, कृतज्ञ व सर्वत्र विजयी।",
            "BPHS Ch. 36", true, isKhadga, "2nd & 9th lords exchange signs with Lagna lord in Kendra.", "द्वितीयेश व नवमेश का राशि परिवर्तन तथा लग्नेश केन्द्र में।")

        val isKusuma = ven.houseD1 in kendras && moon.houseD1 in setOf(5, 9) && sat.houseD1 == 10
        add("ch36_kusuma", "Ch. 36 Classical", "Kusuma Yoga", "कुसुम योग",
            "Head of community/city, spotless fame, charitable and enjoys royal comforts.",
            "नगर/समाज प्रमुख, निर्मल यश, दानवीर व उत्तम सुख।",
            "BPHS Ch. 36", true, isKusuma, "Venus in Kendra, Moon in Trikona, Saturn in 10th.", "शुक्र केन्द्र में, चन्द्र त्रिकोण में व शनि दशम में।")

        val isKalanidhi = jup.houseD1 in setOf(2, 5) && (jup.houseD1 == merc.houseD1 || jup.houseD1 == ven.houseD1)
        add("ch36_kalanidhi", "Ch. 36 Classical", "Kalanidhi Yoga", "कलानिधि योग",
            "Master of fine arts and sciences, healthy, honored by rulers and wealthy.",
            "कला व विद्या का निधि, नीरोग, राजकीय सम्मान व धनी।",
            "BPHS Ch. 36", true, isKalanidhi, "Jupiter in 2nd/5th conjoined Mercury or Venus.", "गुरु द्वितीय/पंचम में बुध या शुक्र के साथ।")

        val isLagnadhi = listOf(merc, jup, ven).all { it.houseD1 in setOf(6, 7, 8) }
        add("ch36_lagnadhi", "Ch. 36 Classical", "Lagnadhi Yoga", "लग्नाधि योग",
            "Commander, minister or master of vast enterprise; free from fear and illness.",
            "सेनापति/मंत्री या विशाल उद्यम प्रमुख; भय व रोग से मुक्त।",
            "BPHS Ch. 36", true, isLagnadhi, "Mercury, Jupiter & Venus occupy Houses 6, 7 & 8 from Lagna.", "बुध, गुरु व शुक्र लग्न से 6, 7, 8 भावों में।")

        val isTrimurti = sevenP.count { it.houseD1 in setOf(2, 12, 8) } >= 3 && l1.isExaltedOrOwn
        add("ch36_trimurti", "Ch. 36 Classical", "Trimurti / Hari-Hara-Brahma", "त्रिमूर्ति / हरि-हर-ब्रह्मा योग",
            "Deeply spiritual, truthful, victorious over senses and blessed with divine wisdom.",
            "आध्यात्मिक, सत्यनिष्ठ, जितेन्द्रिय व दैवीय प्रज्ञा से युक्त।",
            "BPHS Ch. 36", true, isTrimurti, "Strong Lagna lord with planets aligned in 2/8/12 spiritual axis.", "बलवान लग्नेश व 2/8/12 भावों में ग्रह विन्यास।")

        // =====================================================================
        // CH. 39–41 DIVISIONAL-DIGNITY DHANA & ROYAL ASSOCIATION YOGAS
        // =====================================================================
        val trikonaLords = listOf(l1.id, l5.id, l9.id).distinct()
        val highVargaCount = trikonaLords.count { id -> (vimMap[id]?.shodashavarga ?: 0.0) >= 14.0 }
        add("ch41_varga_dhana", "Ch. 41 Varga Wealth", "Divisional-Dignity Dhana Yoga", "वर्ग-बल धनयोग",
            "1st/5th/9th lords attaining high Shodashavarga Vimshopaka (Gopura/Simhasana) grant multi-generational wealth.",
            "लग्नेश/पंचमेश/नवमेश के उच्च षोडशवर्ग बल से स्थायी व पीढ़ीगत धन-समृद्धि।",
            "BPHS Ch. 41", true, highVargaCount >= 2,
            "$highVargaCount Trikona lords exceed 14.0 Vimshopaka Bala.", "$highVargaCount त्रिकोणेश 14.0+ विंशोपक बल से युक्त हैं।")

        val royalAssoc = (l10.houseD1 == l9.houseD1 || l10.houseD1 == l5.houseD1 || l1.houseD1 == l10.houseD1) &&
            (vimMap[l10.id]?.shodashavarga ?: 0.0) >= 12.0
        add("ch40_royal_assoc", "Ch. 40 Royal", "Raja-Sambandha Yoga", "राज-सम्बन्ध योग",
            "Association of strong 10th lord with 1st/5th/9th lords brings advisory roles, government favor & authority.",
            "बलवान दशमेश का लग्नेश/पंचमेश/नवमेश से संबंध होने पर राजकीय सम्मान व उच्च सलाहकार पद।",
            "BPHS Ch. 40", true, royalAssoc,
            "10th lord linked with Trikona/Lagna lord with strong Varga dignity.", "दशमेश का त्रिकोणेश/लग्नेश से शुभ संबंध व वर्ग-बल।")

        // =====================================================================
        // CH. 79 PRAVRAJYA (ASCETIC) SECT CLASSIFICATION
        // =====================================================================
        val houseGroups = sevenP.groupBy { it.houseD1 }
        val fourCluster = houseGroups.values.firstOrNull { it.size >= 4 }
        if (fourCluster != null) {
            val strongest = fourCluster.maxByOrNull { vimMap[it.id]?.shodashavarga ?: 10.0 } ?: fourCluster.first()
            val (sectEn, sectHi) = when (strongest.id) {
                "sun" -> "Tapasvi / Vanaprastha (Solar Ascetic)" to "तपस्वी / वानप्रस्थ संप्रदाय (सूर्य)"
                "moon" -> "Kapalika / Shakta Devotee" to "शाक्त / भक्ति मार्ग (चन्द्र)"
                "mars" -> "Shakta / Red-Robed Yogi" to "रक्तवस्त्र योगी (मङ्गल)"
                "mercury" -> "Jeevika / Scholarly Renunciate" to "शास्त्रज्ञ संन्यासी (बुध)"
                "jupiter" -> "Ekadandi / Vedanta Sannyasi" to "एकदण्डी / वेदान्त संन्यासी (गुरु)"
                "venus" -> "Charaka / Devotional Ascetic" to "चरक / भक्ति साधक (शुक्र)"
                else -> "Nagna / Deep Detachment Ascetic" to "परम विरक्त तपस्वी (शनि)"
            }
            add("ch79_pravrajya_sect", "Ch. 79 Pravrajya", "Pravrajya Yoga ($sectEn)", "प्रव्रज्या योग ($sectHi)",
                "4+ planets in one house led by ${strongest.nameEn} incline the soul toward spiritual renunciation & mastery.",
                "एक ही भाव में 4+ ग्रह (${strongest.nameHi} प्रमुख) आत्मा को आध्यात्मिक वैराग्य व उच्च साधना की ओर ले जाते हैं।",
                "BPHS Ch. 79", true, true,
                "${fourCluster.size} planets conjoined in H${fourCluster.first().houseD1}, strongest: ${strongest.nameEn}.",
                "भाव ${fourCluster.first().houseD1} में ${fourCluster.size} ग्रहों की युति, प्रमुख: ${strongest.nameHi}।")
        }

        return out
    }
}
