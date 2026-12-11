package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.BirthCircumstanceFlags
import com.mahavtaar.panchanga.domain.model.BirthDoshaItem
import com.mahavtaar.panchanga.domain.model.BphsCalculationConfig
import com.mahavtaar.panchanga.domain.model.BtrRectificationSnapshot
import com.mahavtaar.panchanga.domain.model.CityLocation
import com.mahavtaar.panchanga.domain.model.CoordinateSelection
import com.mahavtaar.panchanga.domain.model.HaranaAyurdayaBreakdown
import com.mahavtaar.panchanga.domain.model.KundliBirthInput
import com.mahavtaar.panchanga.domain.model.KundliHouseEntry
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.KundliReport
import com.mahavtaar.panchanga.domain.model.NashtaJatakaResult
import com.mahavtaar.panchanga.domain.model.NatalDailyOverlay
import com.mahavtaar.panchanga.domain.model.SamudrikaTraitItem
import com.mahavtaar.panchanga.domain.model.SavedKundliChart
import com.mahavtaar.panchanga.domain.model.ShantiVidhiProtocol
import io.github.cosinekitty.astronomy.Time
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.tan

/**
 * Phase 8 BPHS Deep Diagnostics, Samudrika, Ch. 84–96 Shanti Vidhi Rituals,
 * Interactive Ch. 78 Nashta Jataka, BTR Studio & Daily Panchanga Natal Overlay.
 */
object BphsRitualsSamudrikaAndBtrEngine {

    private val seven = BphsCoreMathEngine.sevenPlanets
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

    /** BPHS Ch. 43–44 & Ch. 80: Full Harana Ayurdaya Deductions, Sarpa Drekkana & Visha Kanya + Cancellations. */
    fun computeHaranaAyurdayaAndVishaKanya(
        input: KundliBirthInput,
        siderealLagnaLon: Double,
        planets: List<KundliPlanetEntry>,
        housesD1: List<KundliHouseEntry>,
        isMoonWaxing: Boolean
    ): HaranaAyurdayaBreakdown {
        val benefics = setOf("jupiter", "venus", "mercury") + if (isMoonWaxing) setOf("moon") else emptySet()
        val pindaMax = mapOf("sun" to 19.0, "moon" to 25.0, "mars" to 15.0, "mercury" to 12.0, "jupiter" to 15.0, "venus" to 21.0, "saturn" to 20.0)
        var chakraDed = 0.0; var astangDed = 0.0; var enemyDed = 0.0; var krooraDed = 0.0

        planets.filter { it.id in seven }.forEach { p ->
            val base = (pindaMax[p.id] ?: 15.0) * 0.65
            val isBen = p.id in benefics
            // Chakrapata Harana (visible half houses 7..12)
            val frac = when (p.houseD1) {
                12 -> if (isBen) 0.5 else 1.0
                11 -> if (isBen) 0.25 else 0.5
                10 -> if (isBen) 1.0 / 6.0 else 1.0 / 3.0
                9 -> if (isBen) 0.125 else 0.25
                8 -> if (isBen) 0.1 else 0.2
                7 -> if (isBen) 1.0 / 12.0 else 1.0 / 6.0
                else -> 0.0
            }
            chakraDed += base * frac
            // Astangata (Combustion half reduction except Venus & Saturn)
            if (p.isCombust && p.id !in setOf("venus", "saturn")) astangDed += base * 0.5
            // Shatrukshetra (Enemy sign 1/3 reduction except retrograde)
            if (p.dignityEn.contains("Enemy", ignoreCase = true) && !p.isRetrograde) enemyDed += base / 3.0
            // Kroorodaya (Malefic in Lagna)
            if (!isBen && p.houseD1 == 1) krooraDed += base * 0.25
        }
        val lagnaDeg = AyanamshaAndSolvers.normalizeDegrees(siderealLagnaLon) % 30.0
        val lagnaContrib = round((lagnaDeg / 30.0 * 12.0) * 10.0) / 10.0

        // Ch. 44 Sarpa Drekkana planets: Cancer 2/3, Scorpio 1/2, Pisces 3
        val sarpaPlanets = planets.filter { p ->
            val dec = floor(p.degreeInSign / 10.0).toInt() + 1 // 1..3
            (p.signIndex == 3 && (dec == 2 || dec == 3)) ||
                (p.signIndex == 7 && (dec == 1 || dec == 2)) ||
                (p.signIndex == 11 && dec == 3)
        }.map { "${it.nameEn} (${signEn[it.signIndex]} D${floor(it.degreeInSign / 10.0).toInt() + 1})" }

        val moonNak = planets.firstOrNull { it.id == "moon" }?.nakshatraNumber ?: 1
        val vipat = ((moonNak + 1) % 27) + 1
        val pratyak = ((moonNak + 3) % 27) + 1
        val naidhana = ((moonNak + 5) % 27) + 1

        // Ch. 44 Prenatal Abode & Post-Life Ascent (philosophical Vedic symbolism)
        val sun = planets.first { it.id == "sun" }; val moon = planets.first { it.id == "moon" }
        val strongestLum = if (sun.isExaltedOrOwn) sun else moon
        val (preEn, preHi) = when (strongestLum.signIndex % 4) {
            0 -> "Devaloka / Luminous Heritage (Fire/Sattvic symbolism)" to "देवलोक / सात्त्विक संस्कार (अग्नि तत्व प्रतीक)"
            1 -> "Bhu-Loka / Earthly Dharmic Lineage" to "भूलोक / धर्मनिष्ठ गृहस्थ संस्कार"
            2 -> "Pitri-Loka / Ancestral Scholarly Lineage" to "पितृलोक / पैतृक विद्वत् संस्कार"
            else -> "Rishi / Contemplative Spiritual Lineage" to "ऋषि / आध्यात्मिक तपस्वी संस्कार"
        }
        val l12Sign = housesD1.getOrNull(11)?.signIndex ?: 11
        val h12Occ = planets.filter { it.houseD1 == 12 }
        val (postEn, postHi) = when {
            h12Occ.any { it.id == "ketu" || it.id == "jupiter" } ->
                "High Spiritual Ascent / Moksha-oriented path (Jupiter/Ketu influence in 12th, Ch. 44)." to
                    "उच्च आध्यात्मिक गति / मोक्षोन्मुख पथ (द्वादश भाव में गुरु/केतु प्रभाव, अ. 44)।"
            else ->
                "Balanced Dharmic Progression guided by 12th sign ${signEn[l12Sign]} (Ch. 44 classical note)." to
                    "द्वादश भाव (${signHi[l12Sign]}) के अनुसार संतुलित धर्ममय ऊर्ध्वगति (अ. 44)।"
        }

        // Ch. 80 Visha Kanya Yoga + exact BPHS Cancellations
        val birthDate = runCatching { LocalDate.of(input.year, input.month, input.day) }.getOrDefault(LocalDate.now())
        val dow = birthDate.dayOfWeek.value // 1=Mon..6=Sat, 7=Sun
        val tithiNum = (floor(AyanamshaAndSolvers.normalizeDegrees(moon.longitude - sun.longitude) / 12.0).toInt() + 1)
        val tithi15 = ((tithiNum - 1) % 15) + 1
        val vkRaw = (dow == 7 && tithi15 == 2 && moonNak == 9) || // Sun + Dwitiya + Ashlesha
            (dow == 6 && tithi15 == 7 && moonNak == 24) || // Sat + Saptami + Shatabhisha
            (dow == 2 && tithi15 == 12 && moonNak == 3) // Tue + Dwadashi + Krittika
        val h7Ben = planets.any { it.id in benefics && it.houseD1 == 7 }
        val l7Id = BphsCoreMathEngine.signLordIds[housesD1.getOrNull(6)?.signIndex ?: 6]
        val l7In7 = planets.firstOrNull { it.id == l7Id }?.houseD1 == 7
        val vkMitigated = vkRaw && (h7Ben || l7In7)
        val (vkEn, vkHi) = when {
            !vkRaw -> "Not present in this chart (BPHS Ch. 80)." to "इस कुण्डली में विषकन्या योग नहीं है (अ. 80)।"
            vkMitigated -> "Classical Visha Kanya combination detected AND FULLY CANCELLED per BPHS Ch. 80 (benefic in 7th or 7th lord in 7th)." to
                "शास्त्रीय विषकन्या योग बन रहा है किन्तु अध्याय 80 के अनुसार पूर्णतः भंग है (सप्तम में शुभ ग्रह या स्वगृही सप्तमेश)।"
            else -> "Classical Visha Kanya combination detected (educational classical note) — BPHS advises Vishnu/Lakshmi puja & Kumbha Vivaha Shanti." to
                "शास्त्रीय विषकन्या योग (शैक्षणिक उल्लेख) — अध्याय 80 के अनुसार विष्णु-लक्ष्मी पूजन व शान्ति विधान श्रेयस्कर है।"
        }

        return HaranaAyurdayaBreakdown(
            chakrapataDeductionYears = round(chakraDed * 10.0) / 10.0,
            astangataDeductionYears = round(astangDed * 10.0) / 10.0,
            shatrukshetraDeductionYears = round(enemyDed * 10.0) / 10.0,
            kroorodayaDeductionYears = round(krooraDed * 10.0) / 10.0,
            lagnaContributionYears = lagnaContrib,
            marakaNakshatraGroupEn = "3rd (Vipat #$vipat), 5th (Pratyak #$pratyak) & 7th (Naidhana #$naidhana) stars from Janma Nakshatra #$moonNak.",
            marakaNakshatraGroupHi = "जन्म नक्षत्र #$moonNak से 3रा (विपत् #$vipat), 5वाँ (प्रत्यक् #$pratyak) व 7वाँ (नैधन #$naidhana) तारा समूह।",
            sarpaDrekkanaPlanets = sarpaPlanets,
            prenatalAbodeEn = preEn, prenatalAbodeHi = preHi,
            postLifeAscentEn = postEn, postLifeAscentHi = postHi,
            vishaKanyaPresent = vkRaw, vishaKanyaMitigated = vkMitigated,
            vishaKanyaNoteEn = vkEn, vishaKanyaNoteHi = vkHi
        )
    }

    /** BPHS Vol. 2 Ch. 81–82: Classical Anga-Lakshanam & Moleology (Samudrika) Reference Guide. */
    fun getSamudrikaCatalog(): List<SamudrikaTraitItem> = listOf(
        SamudrikaTraitItem(
            "sam_forehead", "Anga-Lakshanam", "अङ्ग-लक्षणम्",
            "Broad Half-Moon Forehead", "विस्तृत अर्धचन्द्र ललाट",
            "Indicates royal/leadership dignity, sharp intellect, long life and respected prosperity.",
            "नेतृत्व गुण, तीव्र प्रज्ञा, दीर्घायु व सम्मानित समृद्धि का सूचक।", "ALL", "BPHS Ch. 81"
        ),
        SamudrikaTraitItem(
            "sam_palm", "Anga-Lakshanam", "अङ्ग-लक्षणम्",
            "Soft Rosy Palms with Fish/Lotus/Conch Signs", "कोमल अरुण हथेली (मत्स्य/पद्म/शङ्ख चिह्न)",
            "Bestows abundant wealth, spiritual merit, charitable nature and family joy.",
            "प्रचुर धन, पुण्य-प्रताप, दानशीलता व पारिवारिक सुख प्रदान करता है।", "ALL", "BPHS Ch. 81"
        ),
        SamudrikaTraitItem(
            "sam_feet", "Female Features", "स्त्री अङ्ग-लक्षण",
            "Smooth, Even Feet with Soft Pink Soles", "सम, कोमल व अरुण चरण-तल",
            "BPHS Ch. 81: Signifies fortune, harmonious household, comfortable travels and enduring grace.",
            "अध्याय 81: सौभाग्य, सुखी गृहस्थी, सुखद यात्रा व चिरस्थायी श्री का प्रतीक।", "FEMALE", "BPHS Ch. 81"
        ),
        SamudrikaTraitItem(
            "sam_voice", "Anga-Lakshanam", "अङ्ग-लक्षणम्",
            "Clear, Resonant Swan/Cuckoo-Like Voice", "हंस/कोकिल-तुल्य मधुर एवं स्पष्ट वाणी",
            "Confers eloquence, persuasive leadership, musical/artistic refinement and social affection.",
            "वाक्-सिद्धि, प्रभावशाली नेतृत्व, कलात्मक सौन्दर्य व जनप्रियता।", "ALL", "BPHS Ch. 81"
        ),
        SamudrikaTraitItem(
            "mole_forehead_center", "Moleology (Til)", "तिल-लक्षण (सामुद्रिक)",
            "Mole at Center of Forehead / Between Eyebrows", "भ्रूमध्य / ललाट के मध्य तिल",
            "BPHS Ch. 82: Auspicious sign of fortune, wise counsel, spiritual clarity and honor.",
            "अध्याय 82: भाग्योदय, विवेकशील परामर्श, आध्यात्मिक स्पष्टता व सम्मान का सूचक।", "ALL", "BPHS Ch. 82"
        ),
        SamudrikaTraitItem(
            "mole_right_chest_cheek", "Moleology (Til)", "तिल-लक्षण (सामुद्रिक)",
            "Mole on Right Side (Men) / Left Side (Women)", "पुरुष के दाहिने / स्त्री के बाएँ भाग में तिल",
            "BPHS Ch. 82: Reddish or clear mole on the auspicious side brings wealth, progeny joy and comforts.",
            "अध्याय 82: शुभ पक्ष में स्पष्ट या रक्तवर्ण तिल धन, संतान सुख व समृद्धि लाता है।", "ALL", "BPHS Ch. 82"
        ),
        SamudrikaTraitItem(
            "mole_palm", "Moleology (Til)", "तिल-लक्षण (सामुद्रिक)",
            "Mole Inside the Palm", "हथेली के भीतर तिल",
            "BPHS Ch. 82: Indicates strong financial magnetism, resourceful earning and self-made prosperity.",
            "अध्याय 82: प्रबल धनाकर्षण, परिश्रम से संपत्ति व स्वावलंबी वैभव।", "ALL", "BPHS Ch. 82"
        ),
        SamudrikaTraitItem(
            "mole_chin_neck", "Moleology (Til)", "तिल-लक्षण (सामुद्रिक)",
            "Mole on Chin or Throat", "ठोड़ी या कण्ठ पर तिल",
            "BPHS Ch. 82: Bestows pleasant comforts, fine food, artistic sensibility and cordial speech.",
            "अध्याय 82: सुख-साधन, सुरुचिपूर्ण जीवन, कलाप्रेम व मधुर वाणी का संकेत।", "ALL", "BPHS Ch. 82"
        ),
        SamudrikaTraitItem(
            "sam_eyes", "Anga-Lakshanam", "अङ्ग-लक्षणम्",
            "Clear, Wide Lotus-Like Eyes with Bright Gaze", "कमलदल-समान निर्मल व विस्तृत नेत्र",
            "BPHS Ch. 81: Denotes compassion, high moral discernment, auspicious marriage and lasting popularity.",
            "अध्याय 81: करुणा, उच्च विवेक, शुभ दाम्पत्य व स्थायी लोकप्रियता का प्रतीक।", "ALL", "BPHS Ch. 81"
        ),
        SamudrikaTraitItem(
            "sam_gait", "Anga-Lakshanam", "अङ्ग-लक्षणम्",
            "Steady, Graceful Gait (Elephant/Swan Pace)", "गज/हंस-तुल्य धीर व सौम्य चाल",
            "BPHS Ch. 81: Reflects emotional poise, leadership authority, wealth stability and revered status.",
            "अध्याय 81: मानसिक स्थिरता, नेतृत्व-क्षमता, धन-स्थिरता व सम्मानजनक पद का सूचक।", "ALL", "BPHS Ch. 81"
        ),
        SamudrikaTraitItem(
            "mole_shoulder_arm", "Moleology (Til)", "तिल-लक्षण (सामुद्रिक)",
            "Mole on Right Shoulder / Upper Arm", "दाहिने कन्धे या भुजा पर तिल",
            "BPHS Ch. 82: Indicates valor, perseverance, administrative courage and triumph over rivals.",
            "अध्याय 82: साहस, धैर्य, प्रशासनिक सामर्थ्य व प्रतिस्पर्धा में विजय का संकेत।", "ALL", "BPHS Ch. 82"
        ),
        SamudrikaTraitItem(
            "mole_foot_sole", "Moleology (Til)", "तिल-लक्षण (सामुद्रिक)",
            "Mole on Arch or Sole of Foot", "चरण-तल या पाद-चाप पर तिल",
            "BPHS Ch. 82: Classic marker of pilgrimages, distant travels and international opportunities.",
            "अध्याय 82: तीर्थयात्रा, सुदूर भ्रमण व विदेश-प्रवास के प्रबल अवसरों का सूचक।", "ALL", "BPHS Ch. 82"
        )
    )

    /** BPHS Vol. 2 Ch. 84–96: Complete Step-by-Step Shanti Vidhi Ritual Protocols. */
    fun computeShantiVidhiProtocols(
        birthDoshas: List<BirthDoshaItem>,
        flags: BirthCircumstanceFlags = BirthCircumstanceFlags()
    ): List<ShantiVidhiProtocol> {
        val presentIds = birthDoshas.filter { it.isPresent }.map { it.id }.toSet()
        return listOf(
            ShantiVidhiProtocol(
                id = "vidhi_navagraha", titleEn = "Navagraha Shanti Vidhi", titleHi = "नवग्रह शान्ति विधान",
                isTriggered = true,
                triggerReasonEn = "Recommended foundational harmonization for active Dasha/weak planets.",
                triggerReasonHi = "सक्रिय दशा एवं निर्बल ग्रहों के संतुलन हेतु आधारभूत विधान।",
                idolSpecEn = "Copper (Sun), Silver/Crystal (Moon), Copper/Coral (Mars), Gold (Merc/Jup), Silver (Venus), Iron (Saturn), Lead/Bronze (Rahu/Ketu).",
                idolSpecHi = "तांबा (सूर्य), चाँदी/स्फटिक (चन्द्र), तांबा (मङ्गल), स्वर्ण (बुध/गुरु), चाँदी (शुक्र), लोहा (शनि), सीसा/कांसा (राहु/केतु)।",
                samidhaWoodEn = "Arka, Palasha, Khadira, Apamarga, Peepal, Audumbara, Shami, Durva & Kusha.",
                samidhaWoodHi = "अर्क, पलाश, खदिर, अपामार्ग, पीपल, गूलर, शमी, दूर्वा व कुशा।",
                homaAhutiCount = 108,
                daanaItemsEn = "Corresponding grains, cloth, ghee & dakshina to a worthy scholar/needy.",
                daanaItemsHi = "संबंधित अन्न, वस्त्र, घृत एवं दक्षिणा सुपात्र को दान।",
                muhurtaTimingEn = "Auspicious weekday of the target planet during Shukla Paksha.",
                muhurtaTimingHi = "संबंधित ग्रह के वार व शुक्ल पक्ष के शुभ मुहूर्त में।",
                stepsEn = listOf(
                    "Perform Sankalpa & Ganesha-Kalasha Sthapana in the North-East (Ishanya).",
                    "Invoke Navagrahas on clean mandala with respective flowers & sandalwood.",
                    "Chant prescribed Vaidika/Beeja Japa followed by 108 Homa Ahutis with Samidha.",
                    "Conclude with Purnahuti, Abhishek and charity (Daana) of planet-specific items."
                ),
                stepsHi = listOf(
                    "ईशान कोण में संकल्प पूर्वक गणेश व कलश स्थापना करें।",
                    "स्वच्छ मण्डल पर नवग्रहों का आवाहन कर उचित पुष्प-चन्दन अर्पित करें।",
                    "निर्धारित वैदिक/बीज जप के पश्चात समिधा सहित 108 हवन आहुतियाँ दें।",
                    "पूर्णाहुति, अभिषेक एवं ग्रह-संबंधित वस्तुओं के दान से समापन करें।"
                ),
                chapterCitation = "BPHS Ch. 84"
            ),
            ShantiVidhiProtocol(
                id = "vidhi_amavasya_chaturdashi", titleEn = "Amavasya & Krishna Chaturdashi Shanti", titleHi = "अमावस्या एवं कृष्ण चतुर्दशी शान्ति",
                isTriggered = "amavasya" in presentIds || "krishna_chaturdashi" in presentIds,
                triggerReasonEn = if ("amavasya" in presentIds || "krishna_chaturdashi" in presentIds) "Triggered by Amavasya / Krishna Chaturdashi birth." else "Reference protocol (not triggered in this chart).",
                triggerReasonHi = if ("amavasya" in presentIds || "krishna_chaturdashi" in presentIds) "अमावस्या / कृष्ण चतुर्दशी जन्म के कारण आवश्यक।" else "संदर्भ विधान (इस कुण्डली में दोष नहीं)।",
                idolSpecEn = "Gold Shiva/Rudra idol (seated on bull, crescent moon on forehead, 3 eyes, Vara & Abhaya mudra) + silver Moon & copper Sun.",
                idolSpecHi = "वृषभारूढ़ स्वर्ण शिव/रुद्र प्रतिमा (ललाट पर चन्द्रमा, त्रिनेत्र, वर-अभय मुद्रा) + रजत चन्द्र व ताम्र सूर्य।",
                samidhaWoodEn = "Bilva, Palasha & Shami wood with cow ghee & sesame.",
                samidhaWoodHi = "बिल्व, पलाश व शमी समिधा, गोघृत व तिल सहित।",
                homaAhutiCount = 108,
                daanaItemsEn = "Black sesame, cow/ghee, white cloth, silver & food feeding.",
                daanaItemsHi = "काले तिल, गोघृत, श्वेत वस्त्र, चाँदी व ब्राह्मण/निर्धन भोजन।",
                muhurtaTimingEn = "Perform after Sutaka ends on an auspicious Monday or Purnima.",
                muhurtaTimingHi = "सूतक समाप्ति के बाद शुभ सोमवार या पूर्णिमा को करें।",
                stepsEn = listOf(
                    "Install Kalasha in the North-East with Varuna invocation.",
                    "Worship Lord Rudra/Shiva with Rudrabhisheka & Maha Mrityunjaya Japa.",
                    "Perform Homa with cow ghee and offer Pitri-Tarpanam (for Amavasya).",
                    "Perform sacred Kalasha-water Abhisheka of native & offer prescribed Daana."
                ),
                stepsHi = listOf(
                    "ईशान कोण में वरुण आवाहन के साथ कलश स्थापना करें।",
                    "रुद्राभिषेक एवं महामृत्युंजय जप से भगवान शिव की पूजा करें।",
                    "गोघृत से हवन व (अमावस्या हेतु) पितृ-तर्पण करें।",
                    "कलश जल से जातक का अभिषेक कर निर्धारित दान संपन्न करें।"
                ),
                chapterCitation = "BPHS Ch. 86-87"
            ),
            ShantiVidhiProtocol(
                id = "vidhi_eclipse", titleEn = "Solar / Lunar Eclipse Birth Shanti", titleHi = "सूर्य / चन्द्र ग्रहण जन्म शान्ति",
                isTriggered = "eclipse_birth" in presentIds,
                triggerReasonEn = if ("eclipse_birth" in presentIds) "Triggered by birth near Solar/Lunar eclipse." else "Reference protocol (not triggered in this chart).",
                triggerReasonHi = if ("eclipse_birth" in presentIds) "ग्रहण काल के निकट जन्म के कारण आवश्यक।" else "संदर्भ विधान (इस कुण्डली में दोष नहीं)।",
                idolSpecEn = "3 idols per BPHS Ch. 91: Gold Nakshatra Deity + Gold Sun (solar) or Silver Moon (lunar) + Lead Rahu.",
                idolSpecHi = "अध्याय 91 के अनुसार 3 प्रतिमाएँ: स्वर्ण नक्षत्र देवता + स्वर्ण सूर्य (सूर्य ग्रहण) या रजत चन्द्र (चन्द्र ग्रहण) + सीसे के राहु।",
                samidhaWoodEn = "Arka (solar) or Palasha (lunar) + Durva for Rahu.",
                samidhaWoodHi = "अर्क (सूर्य ग्रहण) या पलाश (चन्द्र ग्रहण) व राहु हेतु दूर्वा।",
                homaAhutiCount = 108,
                daanaItemsEn = "Red sandal/cloth/akshata (Solar) or White sandal/flowers/cloth (Lunar) + black sesame.",
                daanaItemsHi = "लाल चन्दन/वस्त्र/अक्षत (सूर्य) या श्वेत चन्दन/पुष्प/वस्त्र (चन्द्र) व काले तिल।",
                muhurtaTimingEn = "Next auspicious Sunday (Solar) or Monday (Lunar) when Moon is strong.",
                muhurtaTimingHi = "आगामी शुभ रविवार (सूर्य) या सोमवार (चन्द्र) को सबल चन्द्र में।",
                stepsEn = listOf(
                    "Clean & sanctify floor; spread unused cloth and install the 3 prescribed idols.",
                    "Offer red items (Solar) or white items (Lunar) with Navagraha & Rahu mantras.",
                    "Perform Homa and bathe native with sanctified Kalasha water.",
                    "Donate idols and grains to a worthy priest/charitable cause."
                ),
                stepsHi = listOf(
                    "स्वच्छ भूमि पर नवीन वस्त्र बिछाकर तीनों प्रतिमाओं की स्थापना करें।",
                    "सूर्य हेतु लाल व चन्द्र हेतु श्वेत सामग्री से नवग्रह व राहु मंत्र पूजन करें।",
                    "हवन के उपरांत कलश जल से जातक का अभिषेक करें।",
                    "प्रतिमाओं व अन्न का सुपात्र को दान करें।"
                ),
                chapterCitation = "BPHS Ch. 91"
            ),
            ShantiVidhiProtocol(
                id = "vidhi_gandanta_moola", titleEn = "3-Gandanta, Abhukta Moola & Jyeshtha Shanti", titleHi = "त्रि-गण्डान्त, अभुक्त मूल व ज्येष्ठा शान्ति",
                isTriggered = "gandanta" in presentIds || "abhukta_moola" in presentIds,
                triggerReasonEn = if ("gandanta" in presentIds || "abhukta_moola" in presentIds) "Triggered by Tithi/Nakshatra/Lagna Gandanta or Abhukta Moola." else "Reference protocol (not triggered in this chart).",
                triggerReasonHi = if ("gandanta" in presentIds || "abhukta_moola" in presentIds) "गण्डान्त या अभुक्त मूल जन्म के कारण आवश्यक।" else "संदर्भ विधान (इस कुण्डली में दोष नहीं)।",
                idolSpecEn = "Gold idol of Nakshatra/Gandanta presiding deity (Indra for Jyeshtha, Nirriti/Rudra for Moola).",
                idolSpecHi = "नक्षत्र अधिष्ठाता देवता की स्वर्ण प्रतिमा (ज्येष्ठा हेतु इन्द्र, मूल हेतु रुद्र/निरृति)।",
                samidhaWoodEn = "27-herb Sarvaushadhi, Peepal, Banyan, Mango & Audumbara twigs + sacred river water.",
                samidhaWoodHi = "सत्ताईस वनस्पतियाँ, सर्वौषधि, पीपल, वट, आम्र व गूलर पल्लव एवं पवित्र जल।",
                homaAhutiCount = 108,
                daanaItemsEn = "BPHS Ch. 92: Bullock/grain (Tithi Gandanta), Cow with calf / equivalent daana (Nakshatra Gandanta), Gold (Lagna Gandanta).",
                daanaItemsHi = "अध्याय 92: वृषभ/अन्न दान (तिथि गण्डान्त), सवत्सा गौ दान (नक्षत्र गण्डान्त), स्वर्ण दान (लग्न गण्डान्त)।",
                muhurtaTimingEn = "After 12th day or on the 27th day when the same Janma Nakshatra returns.",
                muhurtaTimingHi = "जन्म के 12वें दिन के बाद या 27वें दिन पुनः उसी नक्षत्र की आवृत्ति पर।",
                stepsEn = listOf(
                    "Collect water & leaves from sacred trees/wells in a 27-hole or sacred Kalasha.",
                    "Invoke Rudra, Ganesha & the Janma Nakshatra deity with Rudra-Sukta.",
                    "Perform Abhisheka of child alongside father (1st half Gandanta) or mother (2nd half).",
                    "Complete Homa, offer prescribed Ch. 92–94 charity, and seek elders' blessings."
                ),
                stepsHi = listOf(
                    "पवित्र जल व 27 वृक्षों के पल्लव सहित कलश स्थापना करें।",
                    "रुद्र-सूक्त से भगवान रुद्र, गणेश व जन्म नक्षत्र देवता का पूजन करें।",
                    "प्रथम भाग गण्डान्त में पिता व द्वितीय भाग में माता सहित जातक का अभिषेक करें।",
                    "हवन व अध्याय 92–94 के अनुसार दान-पुण्य कर बड़ों का आशीर्वाद लें।"
                ),
                chapterCitation = "BPHS Ch. 92-94"
            ),
            ShantiVidhiProtocol(
                id = "vidhi_bhadra_sankranti", titleEn = "Bhadra, Inauspicious Yoga & Sankranti Shanti", titleHi = "भद्रा, अशुभ योग एवं संक्रान्ति शान्ति",
                isTriggered = "bhadra_yoga" in presentIds || "sankranti" in presentIds,
                triggerReasonEn = if ("bhadra_yoga" in presentIds || "sankranti" in presentIds) "Triggered by Bhadra/Vaidhriti/Vyatipata or Solar Sankranti birth." else "Reference protocol (not triggered in this chart).",
                triggerReasonHi = if ("bhadra_yoga" in presentIds || "sankranti" in presentIds) "भद्रा/अशुभ योग या सूर्य संक्रान्ति जन्म के कारण आवश्यक।" else "संदर्भ विधान (इस कुण्डली में दोष नहीं)।",
                idolSpecEn = "Copper/Gold Sun idol (Sankranti) or Rudra/Vishnu idol (Bhadra & Vyatipata/Parigha/Vajra).",
                idolSpecHi = "ताम्र/स्वर्ण सूर्य प्रतिमा (संक्रान्ति) या रुद्र-विष्णु प्रतिमा (भद्रा/व्यतीपात/वज्र योग)।",
                samidhaWoodEn = "Arka, Palasha & Khadira twigs with white sesame and ghee.",
                samidhaWoodHi = "अर्क, पलाश व खदिर समिधा, तिल व गोघृत सहित।",
                homaAhutiCount = 108,
                daanaItemsEn = "Sesame, jaggery, wheat, clothes & charity according to Sankranti weekday.",
                daanaItemsHi = "तिल, गुड़, गेहूँ, वस्त्र व संक्रान्ति वार के अनुसार दान।",
                muhurtaTimingEn = "Perform when the same Yoga or next Sankranti/auspicious Sunday recurs.",
                muhurtaTimingHi = "उसी योग की पुनरावृत्ति या आगामी शुभ संक्रान्ति/रविवार को।",
                stepsEn = listOf(
                    "Perform Sankalpa by parents with Kalasha & Navagraha installation.",
                    "Chant Surya/Rudra mantras and offer 108 Ahutis into sacred fire.",
                    "Perform Abhishek with sanctified water and distribute sesame/food charity."
                ),
                stepsHi = listOf(
                    "माता-पिता द्वारा संकल्प पूर्वक कलश व नवग्रह पूजन करें।",
                    "सूर्य/रुद्र मंत्रों से 108 हवन आहुतियाँ अर्पित करें।",
                    "पवित्र जल से अभिषेक व तिल-अन्न का दान करें।"
                ),
                chapterCitation = "BPHS Ch. 88 & 90"
            ),
            ShantiVidhiProtocol(
                id = "vidhi_family_special", titleEn = "Parent-Nakshatra, Tri-Putra/Kanya & Unusual Delivery Shanti", titleHi = "एक-नक्षत्र, त्रिप्रसव एवं असामान्य प्रसव शान्ति",
                isTriggered = flags.daughterAfterThreeSons || flags.sonAfterThreeDaughters || flags.twinOrUnusualDelivery || flags.sameNakshatraAsParentOrSibling,
                triggerReasonEn = if (flags.daughterAfterThreeSons || flags.sonAfterThreeDaughters || flags.twinOrUnusualDelivery || flags.sameNakshatraAsParentOrSibling) "Triggered by selected family birth circumstance (Ch. 89, 95–96)." else "Toggle optional birth circumstances above if applicable (Ch. 89, 95–96).",
                triggerReasonHi = if (flags.daughterAfterThreeSons || flags.sonAfterThreeDaughters || flags.twinOrUnusualDelivery || flags.sameNakshatraAsParentOrSibling) "चयनित पारिवारिक जन्म परिस्थिति के कारण सक्रिय (अ. 89, 95–96)।" else "यदि लागू हो तो ऊपर जन्म परिस्थिति चुनें (अ. 89, 95–96)।",
                idolSpecEn = "Gold/Silver Brahma, Vishnu, Rudra & Indra idols on four-cornered altar.",
                idolSpecHi = "चतुष्कोण वेदी पर ब्रह्मा, विष्णु, रुद्र एवं इन्द्र की प्रतिमाएँ।",
                samidhaWoodEn = "Palasha, Udumbara & Peepal twigs with Payasam (kheer) & cow ghee.",
                samidhaWoodHi = "पलाश, गूलर व पीपल समिधा, खीर व गोघृत सहित।",
                homaAhutiCount = 108,
                daanaItemsEn = "Bronze vessel filled with ghee, grains, white garments & family feast.",
                daanaItemsHi = "घी से भरा कांस्य पात्र, अन्न, श्वेत वस्त्र व सज्जन भोजन।",
                muhurtaTimingEn = "Auspicious Muhurta when Moon & Sun are strong after Sutaka.",
                muhurtaTimingHi = "सूतक के बाद सबल चन्द्र-सूर्य के शुभ मुहूर्त में।",
                stepsEn = listOf(
                    "Invoke Brahma, Vishnu, Rudra & Ganesha around a consecrated Kalasha.",
                    "Chant Shanti Suktam & Maha Mrityunjaya for harmony of parents & siblings.",
                    "Offer 108 Ahutis of ghee/sesame and perform blessed water Abhisheka.",
                    "Conclude with charitable food donation and family blessings."
                ),
                stepsHi = listOf(
                    "पवित्र कलश के चारों ओर ब्रह्मा, विष्णु, रुद्र व गणेश का आवाहन करें।",
                    "माता-पिता व सहोदरों के कल्याण हेतु शान्ति सूक्त व महामृत्युंजय पाठ करें।",
                    "गोघृत-तिल से 108 आहुतियाँ देकर अभिमंत्रित जल से अभिषेक करें।",
                    "अन्नदान व गुरुजनों के आशीर्वाद से विधान पूर्ण करें।"
                ),
                chapterCitation = "BPHS Ch. 89, 95-96"
            )
        )
    }

    /** BPHS Ch. 78: Interactive Nashta Jataka (Lost Horoscopy) Prashna Wizard Solver. */
    fun computeInteractiveNashtaJataka(
        location: CityLocation,
        ayanamsha: CoordinateSelection,
        queryTimestampMs: Long,
        directionIndex: Int, // 0=E,1=SE,2=S,3=SW,4=W,5=NW,6=N,7=NE
        aksharaIndex: Int,   // 0..7 syllable varga
        limbIndex: Int       // 0..11 Prashna cue
    ): NashtaJatakaResult {
        val base = BphsYogaAndPhalaEngine.computeNashtaJataka(location, ayanamsha, queryTimestampMs)
        val dirShift = directionIndex.coerceIn(0, 7)
        val akShift = aksharaIndex.coerceIn(0, 7)
        val limbShift = limbIndex.coerceIn(0, 11)

        val inferredLagna = (base.prashnaLagnaSignIndex + dirShift + limbShift) % 12
        val inferredMoon = (base.inferredMoonSignIndex + akShift) % 12
        val seasonsEn = listOf("Vasanta (Spring)", "Grishma (Summer)", "Varsha (Monsoon)", "Sharad (Autumn)", "Hemanta (Pre-Winter)", "Shishira (Winter)")
        val seasonsHi = listOf("वसंत ऋतु", "ग्रीष्म ऋतु", "वर्षा ऋतु", "शरद ऋतु", "हेमंत ऋतु", "शिशिर ऋतु")
        val sIdx = (inferredLagna / 2) % 6
        val ayanaEn = if (sIdx < 3) "Uttarayana (Northern Sun)" else "Dakshinayana (Southern Sun)"
        val ayanaHi = if (sIdx < 3) "उत्तरायण" else "दक्षिणायन"
        val dayNightEn = if ((dirShift + akShift) % 2 == 0) "Day Birth (Shukla/Bright tendency)" else "Night Birth (Krishna/Lunar tendency)"
        val dayNightHi = if ((dirShift + akShift) % 2 == 0) "दिन का जन्म (शुक्ल पक्ष प्रवृत्ति)" else "रात्रि का जन्म (कृष्ण पक्ष प्रवृत्ति)"

        return base.copy(
            inferredJanmaLagnaSignIndex = inferredLagna,
            inferredMoonSignIndex = inferredMoon,
            inferredBirthSeasonEn = "${seasonsEn[sIdx]} · $ayanaEn",
            inferredBirthSeasonHi = "${seasonsHi[sIdx]} · $ayanaHi",
            inferredDayNightEn = dayNightEn,
            inferredDayNightHi = dayNightHi,
            explanationEn = "BPHS Ch. 78 Interactive Prashna (Query Lagna ${signEn[base.prashnaLagnaSignIndex]}, Direction #${dirShift + 1}, Akshara #${akShift + 1}, Cue #${limbShift + 1}): Probable Janma Lagna is ${signEn[inferredLagna]} and Janma Rashi (Moon) is ${signEn[inferredMoon]} during ${seasonsEn[sIdx]}.",
            explanationHi = "अध्याय 78 संवादात्मक प्रश्न (प्रश्न लग्न ${signHi[base.prashnaLagnaSignIndex]}, दिशा #${dirShift + 1}, अक्षर वर्ग #${akShift + 1}, संकेत #${limbShift + 1}): संभावित जन्म लग्न ${signHi[inferredLagna]} तथा जन्म राशि ${signHi[inferredMoon]} (${seasonsHi[sIdx]}) है।"
        )
    }

    /**
     * Phase 8: Interactive Birth Time Rectification (BTR) Studio Snapshot:
     * Evaluates Pranapada Lagna alignment (BPHS Ch. 3), D9/D10/D60 Lagna shifts,
     * minutes to nearest D9/D60 cusp boundary, and optional past Life-Event Dasha verification.
     */
    fun computeBtrSnapshot(
        input: KundliBirthInput,
        offsetSeconds: Int,
        lifeEventYear: Int? = null
    ): BtrRectificationSnapshot {
        val zone = runCatching { ZoneId.of(input.location.timezone) }.getOrDefault(ZoneOffset.UTC)
        val safeDay = input.day.coerceIn(1, LocalDate.of(input.year.coerceIn(1900, 2100), input.month.coerceIn(1, 12), 1).lengthOfMonth())
        val baseDt = LocalDateTime.of(input.year, input.month, safeDay, input.hour.coerceIn(0, 23), input.minute.coerceIn(0, 59), input.second.coerceIn(0, 59))
        val adjDt = baseDt.plusSeconds(offsetSeconds.toLong())
        val adjMs = adjDt.atZone(zone).toInstant().toEpochMilli()
        val t = Time.fromMillisecondsSince1970(adjMs)

        // Sidereal Ascendant
        val d = t.ut
        val c = d / 36525.0
        val gmst = AyanamshaAndSolvers.normalizeDegrees(280.46061837 + 360.98564736629 * d + 0.000387933 * c * c)
        val lstRad = AyanamshaAndSolvers.normalizeDegrees(gmst + input.location.longitude) * PI / 180.0
        val epsRad = (23.43929111 - 0.0130042 * c) * PI / 180.0
        val latRad = input.location.latitude * PI / 180.0
        var ascRad = atan2(cos(lstRad), -(sin(lstRad) * cos(epsRad) + tan(latRad) * sin(epsRad)))
        if (ascRad < 0) ascRad += 2.0 * PI
        val ayanDeg = AyanamshaAndSolvers.calculateAyanamsha(t, input.ayanamsha)
        val sidAsc = AyanamshaAndSolvers.getSiderealLon(ascRad * 180.0 / PI, ayanDeg)
        val lagnaSign = floor(sidAsc / 30.0).toInt().coerceIn(0, 11)
        val degInSign = sidAsc % 30.0

        // Solar & Pranapada Lagna (BPHS Ch. 3)
        val sunLon = AyanamshaAndSolvers.getBodySiderealLongitude("sun", t, input.ayanamsha)
        val moonLon = AyanamshaAndSolvers.getBodySiderealLongitude("moon", t, input.ayanamsha)
        val solar = BphsCoreMathEngine.resolveSolarBirthWindow(adjMs, input.location.latitude, input.location.longitude, input.ayanamsha, adjDt.dayOfWeek.value % 7)
        val sunSign = floor(sunLon / 30.0).toInt().coerceIn(0, 11)
        val ppBase = when (sunSign % 3) {
            0 -> sunLon // Movable -> from Sun
            1 -> AyanamshaAndSolvers.normalizeDegrees(sunLon + 240.0) // Fixed -> 9th from Sun
            else -> AyanamshaAndSolvers.normalizeDegrees(sunLon + 120.0) // Dual -> 5th from Sun
        }
        val ppLon = AyanamshaAndSolvers.normalizeDegrees(ppBase + (solar.ishtakalaGhatis * 4.0 * 30.0 / 15.0))
        val ppSign = floor(ppLon / 30.0).toInt().coerceIn(0, 11)
        val ppDist = ((ppSign - lagnaSign + 12) % 12) + 1
        val ppAligned = ppDist in setOf(1, 5, 7, 9) // BPHS Ch. 3 Trine/7th validity test

        // Divisional Lagnas (D9, D10, D60) & minutes to nearest boundary (Asc moves ~1° per 4 mins)
        val d9Sign = KundliVargaAndStrengthEngine.vargaSign(sidAsc, 9)
        val d10Sign = KundliVargaAndSolversD10(sidAsc)
        val d60Sign = KundliVargaAndStrengthEngine.vargaSign(sidAsc, 60)
        val d9Span = 30.0 / 9.0
        val d60Span = 30.0 / 60.0
        val degToNextD9 = d9Span - (degInSign % d9Span)
        val degToNextD60 = d60Span - (degInSign % d60Span)

        // Optional Life-Event Year Dasha verification
        var evEn = ""; var evHi = ""
        if (lifeEventYear != null && lifeEventYear >= adjDt.year) {
            val evDate = LocalDate.of(lifeEventYear.coerceIn(1900, 2150), 6, 15)
            val chain = BphsMultiDashaAndSudarshanaEngine.computeActiveFiveLevelVimshottari(moonLon, adjMs, evDate)
            evEn = "$lifeEventYear Dasha: ${chain.mahadashaEn} MD / ${chain.antardashaEn} AD / ${chain.pratyantardashaEn} PD"
            evHi = "$lifeEventYear दशा: ${chain.mahadashaHi} महादशा / ${chain.antardashaHi} अन्तर्दशा / ${chain.pratyantardashaHi} प्रत्यन्तर"
        }

        val dInt = floor(degInSign).toInt()
        val mInt = floor((degInSign - dInt) * 60.0).toInt()
        val sInt = floor(((degInSign - dInt) * 60.0 - mInt) * 60.0).toInt()
        return BtrRectificationSnapshot(
            offsetSeconds = offsetSeconds,
            adjustedTimeLabel = adjDt.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
            lagnaSignIndex = lagnaSign,
            lagnaDms = "%02d°%02d'%02d\"".format(dInt, mInt, sInt),
            pranapadaSignIndex = ppSign,
            pranapadaTrineAligned = ppAligned,
            d9LagnaSignIndex = d9Sign,
            d10LagnaSignIndex = d10Sign,
            d60LagnaSignIndex = d60Sign,
            minsToNextD9Cusp = round((degToNextD9 * 4.0) * 10.0) / 10.0,
            minsToNextD60Cusp = round((degToNextD60 * 4.0) * 10.0) / 10.0,
            lifeEventYear = lifeEventYear,
            lifeEventDashaEn = evEn,
            lifeEventDashaHi = evHi
        )
    }

    private fun KundliVargaAndSolversD10(lon: Double): Int = KundliVargaAndStrengthEngine.vargaSign(lon, 10)

    /**
     * Phase 8 Cross-App Sync: Computes personalized "My Natal Today" overlay for Daily Panchanga / Home
     * from the user's Default Saved Kundli chart and the active date.
     */
    fun computeNatalDailyOverlay(
        savedChart: SavedKundliChart,
        targetDate: LocalDate,
        ayanamsha: CoordinateSelection
    ): NatalDailyOverlay {
        val report = KundliAstrologyEngine.compute(
            input = savedChart.input,
            bphsConfig = BphsCalculationConfig(),
            targetDate = targetDate
        )
        val noonMs = targetDate.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val t = Time.fromMillisecondsSince1970(noonMs)
        val transitMoonLon = AyanamshaAndSolvers.getBodySiderealLongitude("moon", t, ayanamsha)
        val transitMoonSign = floor(transitMoonLon / 30.0).toInt().coerceIn(0, 11)
        val transitMoonNak = (floor(transitMoonLon / (360.0 / 27.0)).toInt().coerceIn(0, 26)) + 1

        val savBindus = report.ashtakavarga.sarvashtakavarga.getOrNull(transitMoonSign) ?: 28
        val (savEn, savHi) = when {
            savBindus >= 30 -> "High Flow ($savBindus SAV)" to "उच्च शुभता ($savBindus SAV)"
            savBindus >= 25 -> "Balanced ($savBindus SAV)" to "संतुलित ($savBindus SAV)"
            else -> "Mindful Day ($savBindus SAV)" to "संयम दिवस ($savBindus SAV)"
        }

        val moonKakshya = report.bphs?.kakshyaGochar?.firstOrNull { it.planetId == "moon" }
        val active5 = report.bphs?.activeFiveLevelDasha
        val dashaEn = if (active5 != null) "${active5.mahadashaEn} · ${active5.antardashaEn}" else report.currentMahadashaLabelEn
        val dashaHi = if (active5 != null) "${active5.mahadashaHi} · ${active5.antardashaHi}" else report.currentMahadashaLabelHi

        // Tarabala (1..9 from natal Moon nakshatra)
        val taraIdx = ((transitMoonNak - report.moonNakshatraNumber + 27) % 9) + 1
        val taraNamesEn = listOf("Janma", "Sampat", "Vipat", "Kshema", "Pratyak", "Sadhana", "Naidhana", "Mitra", "Ati-Mitra")
        val taraNamesHi = listOf("जन्म", "सम्पत्", "विपत्", "क्षेम", "प्रत्यक्", "साधना", "नैधन", "मित्र", "अति-मित्र")
        val taraGood = taraIdx in setOf(2, 4, 6, 8, 9)

        // Chandrabala (1..12 from natal Moon sign; good in 1,3,6,7,10,11)
        val chandraHouse = ((transitMoonSign - report.moonSignIndex + 12) % 12) + 1
        val chandraGood = chandraHouse in setOf(1, 3, 6, 7, 10, 11)

        return NatalDailyOverlay(
            chartId = savedChart.id,
            chartName = savedChart.input.name.ifBlank { "My Kundli" },
            targetDateIso = targetDate.toString(),
            transitMoonSignIndex = transitMoonSign,
            personalSavBindus = savBindus,
            personalSavVerdictEn = savEn,
            personalSavVerdictHi = savHi,
            moonKakshyaLordEn = moonKakshya?.kakshyaLordEn ?: "Moon",
            moonKakshyaLordHi = moonKakshya?.kakshyaLordHi ?: "चन्द्र",
            moonKakshyaAuspicious = moonKakshya?.kakshyaHasBindu ?: true,
            activeDashaCompactEn = dashaEn,
            activeDashaCompactHi = dashaHi,
            tarabalaNameEn = taraNamesEn[taraIdx - 1],
            tarabalaNameHi = taraNamesHi[taraIdx - 1],
            tarabalaFavorable = taraGood,
            chandrabalaHouse = chandraHouse,
            chandrabalaFavorable = chandraGood
        )
    }
}
