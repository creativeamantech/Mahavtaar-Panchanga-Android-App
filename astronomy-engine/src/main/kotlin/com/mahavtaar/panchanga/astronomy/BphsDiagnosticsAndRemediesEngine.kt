package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.AshtakavargaExtendedReport
import com.mahavtaar.panchanga.domain.model.AyurdayaReport
import com.mahavtaar.panchanga.domain.model.BirthDoshaItem
import com.mahavtaar.panchanga.domain.model.DetailedShadbalaBreakdown
import com.mahavtaar.panchanga.domain.model.FunctionalNatureEntry
import com.mahavtaar.panchanga.domain.model.KundliHouseEntry
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.ShantiRemedyItem
import com.mahavtaar.panchanga.domain.model.ShapaDiagnosticItem
import com.mahavtaar.panchanga.domain.model.SpecialLagnaEntry
import com.mahavtaar.panchanga.domain.model.StriJatakaReport
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/**
 * BPHS Phase 4 Engine (Chapters 9–10, 43–44, 80, 83–96):
 * - Birth Dosha & 3-Gandanta Audit (Balarishta + Antidotes, Amavasya, Krishna Chaturdashi,
 *   Bhadra/Vishti Karana, Inauspicious Nitya Yogas, Sankranti, Eclipse, Tithi/Nakshatra/Lagna Gandanta, Abhukta Moola)
 * - Ayurdaya (Pindayu, Nisargayu, Amsayu, Ashtakavarga reference, 3-Pair Longevity Class) & Marakas
 * - Shapa (Previous-birth karmic patterns) with constructive remedies
 * - Stri Jataka (Female Horoscopy, Trimshamsha analysis)
 * - Personalized Vedic Shanti Vidhi (Mantra, Japa Count, Deity, Dana/Charity)
 */
object BphsDiagnosticsAndRemediesEngine {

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
        "jupiter" to "बृहस्पति", "venus" to "शुक्र", "saturn" to "शनि", "rahu" to "राहु", "ketu" to "केतु"
    )

    private fun angularDist(a: Double, b: Double): Double {
        var d = abs(AyanamshaAndSolvers.normalizeDegrees(a) - AyanamshaAndSolvers.normalizeDegrees(b))
        if (d > 180.0) d = 360.0 - d
        return d
    }

    private fun houseDist(fromHouse: Int, toHouse: Int): Int = ((toHouse - fromHouse + 12) % 12) + 1

    private fun planetAspectsHouse(p: KundliPlanetEntry, targetHouse: Int): Boolean {
        val d = houseDist(p.houseD1, targetHouse)
        return when (p.id) {
            "mars" -> d in setOf(4, 7, 8)
            "jupiter", "rahu", "ketu" -> d in setOf(5, 7, 9)
            "saturn" -> d in setOf(3, 7, 10)
            else -> d == 7
        }
    }

    // =========================================================================
    // 1. BIRTH DOSHA & THREE GANDANTA AUDIT (BPHS Ch. 9–10, 85–96)
    // =========================================================================

    fun computeBirthDoshas(
        lagnaLongitude: Double,
        planets: List<KundliPlanetEntry>,
        housesD1: List<KundliHouseEntry>,
        isMoonWaxing: Boolean
    ): List<BirthDoshaItem> {
        val pMap = planets.associateBy { it.id }
        val sun = pMap.getValue("sun")
        val moon = pMap.getValue("moon")
        val jup = pMap.getValue("jupiter")
        val ven = pMap.getValue("venus")
        val rahu = pMap.getValue("rahu")
        val ketu = pMap.getValue("ketu")
        val maleficIds = setOf("sun", "mars", "saturn", "rahu", "ketu")
        val malefics = planets.filter { it.id in maleficIds }

        val diffMoonSun = AyanamshaAndSolvers.normalizeDegrees(moon.longitude - sun.longitude)
        val tithiExact = diffMoonSun / 12.0 // 0.0 .. 30.0
        val tithiNum = floor(tithiExact).toInt().coerceIn(0, 29) + 1 // 1..30
        val halfTithi = floor(diffMoonSun / 6.0).toInt().coerceIn(0, 59) // 0..59
        val nityaYoga = floor(AyanamshaAndSolvers.normalizeDegrees(sun.longitude + moon.longitude) / (360.0 / 27.0)).toInt().coerceIn(0, 26) + 1

        val jupStrongKendra = jup.houseD1 in setOf(1, 4, 7, 10) && jup.dignityEn != "Debilitated"
        val jupAspectsMoon = jup.houseD1 == moon.houseD1 || planetAspectsHouse(jup, moon.houseD1)
        val jupAspectsLagna = jup.houseD1 == 1 || planetAspectsHouse(jup, 1)

        val items = mutableListOf<BirthDoshaItem>()

        // 1) Balarishta & Arishta Bhanga (BPHS Ch. 9–10)
        val moonInDusthana = moon.houseD1 in setOf(6, 8, 12)
        val moonAfflictedByMalefics = malefics.any { it.houseD1 == moon.houseD1 || planetAspectsHouse(it, moon.houseD1) }
        val lagnaLord = pMap.getValue(signLordIds[housesD1[0].signIndex])
        val lagnaPapaKartari = malefics.any { it.houseD1 == 2 } && malefics.any { it.houseD1 == 12 }
        val balarishtaPresent = (moonInDusthana && !isMoonWaxing && moonAfflictedByMalefics) ||
            (lagnaPapaKartari && lagnaLord.houseD1 in setOf(6, 8, 12))
        val arishtaBhanga = jupStrongKendra || jupAspectsMoon || jupAspectsLagna ||
            (lagnaLord.houseD1 in setOf(1, 4, 7, 10, 5, 9) && lagnaLord.isExaltedOrOwn) ||
            ven.houseD1 == 1
        items += BirthDoshaItem(
            id = "balarishta",
            titleEn = "Balarishta & Arishta Bhanga",
            titleHi = "बालारिष्ट एवं अरिष्ट भंग योग",
            isPresent = balarishtaPresent,
            isMitigated = balarishtaPresent && arishtaBhanga,
            detailEn = when {
                !balarishtaPresent -> "No primary Balarishta vulnerability; Moon and Lagna show healthy protective vitality."
                arishtaBhanga -> "Classical early-vitality sensitivity exists (Moon/Lagna affliction), strongly cancelled by Arishta Bhanga (benefic Kendra/Jupiter protection)."
                else -> "Classical Moon/Lagna sensitivity noted; attentive health care and protective Vedic recitation are advised."
            },
            detailHi = when {
                !balarishtaPresent -> "प्रमुख बालारिष्ट योग नहीं है; चन्द्र एवं लग्न में उत्तम रक्षात्मक बल है।"
                arishtaBhanga -> "बाल्यावस्था की संवेदनशीलता के संकेत हैं, परंतु शुभ अरिष्ट-भंग योग (गुरु/लग्नेश संरक्षण) से पूर्ण रक्षा प्राप्त है।"
                else -> "चन्द्र या लग्न पर पाप प्रभाव के कारण स्वास्थ्य के प्रति सजगता एवं रक्षात्मक शांति पाठ उपयोगी है।"
            },
            remedyEn = "Recite Mahamrityunjaya Mantra and Vishnu Sahasranama; perform Ayushya Homa.",
            remedyHi = "महामृत्युञ्जय मंत्र एवं विष्णु सहस्रनाम का पाठ तथा आयुष्य हवन कराएँ।",
            chapterCitation = "BPHS Ch. 9–10"
        )

        // 2) Amavasya Birth (BPHS Ch. 86)
        val isAmavasya = tithiNum == 30
        val amavasyaSubEn = when {
            diffMoonSun < 354.0 -> "Sinivali / Early Amavasya"
            diffMoonSun < 358.0 -> "Kuhu / Mid Amavasya"
            else -> "Darsha / Deep Amavasya"
        }
        items += BirthDoshaItem(
            id = "amavasya",
            titleEn = "Amavasya (New Moon) Birth",
            titleHi = "अमावस्या जन्म दोष",
            isPresent = isAmavasya,
            isMitigated = isAmavasya && (jupAspectsMoon || jupStrongKendra),
            detailEn = if (isAmavasya) {
                "Born in $amavasyaSubEn (Tithi 30). BPHS recommends Rudra & Pitri Shanti to uplift Moon's vitality."
            } else {
                "Not born on Amavasya (Birth Tithi #$tithiNum)."
            },
            detailHi = if (isAmavasya) {
                "अमावस्या तिथि (तिथि 30) में जन्म हुआ है। बृहत् पाराशर अनुसार रुद्र एवं पितृ शांति से चन्द्र बल पुष्ट होता है।"
            } else {
                "अमावस्या जन्म दोष नहीं है (जन्म तिथि #$tithiNum)।"
            },
            remedyEn = "Perform Rudrabhisheka, Pitri Tarpan, and donate white rice, ghee, and silver.",
            remedyHi = "रुद्राभिषेक, पितृ तर्पण तथा चावल, घी और चाँदी का दान करें।",
            chapterCitation = "BPHS Ch. 86"
        )

        // 3) Krishna Chaturdashi Birth (BPHS Ch. 87)
        val isKrishnaChaturdashi = tithiNum == 29
        val chaturdashiPart = if (isKrishnaChaturdashi) ((diffMoonSun - 336.0) / 2.0).toInt().coerceIn(0, 5) + 1 else 0
        items += BirthDoshaItem(
            id = "krishna_chaturdashi",
            titleEn = "Krishna Chaturdashi Birth",
            titleHi = "कृष्ण चतुर्दशी जन्म दोष",
            isPresent = isKrishnaChaturdashi,
            isMitigated = isKrishnaChaturdashi && (chaturdashiPart == 1 || jupAspectsMoon),
            detailEn = if (isKrishnaChaturdashi) {
                "Born in Part $chaturdashiPart of 6 of Krishna Chaturdashi. Part 1 is auspicious; parts 2–6 benefit from Shiva Shanti."
            } else {
                "Not born on Krishna Chaturdashi."
            },
            detailHi = if (isKrishnaChaturdashi) {
                "कृष्ण चतुर्दशी के 6 में से भाग $chaturdashiPart में जन्म। प्रथम भाग शुभ है; शेष भागों हेतु शिव शांति श्रेष्ठ है।"
            } else {
                "कृष्ण चतुर्दशी जन्म दोष नहीं है।"
            },
            remedyEn = "Offer Bilva leaves and water to Lord Shiva; chant 'Om Namah Shivaya' and donate sesame.",
            remedyHi = "भगवान शिव को बिल्वपत्र व जल अर्पित करें; 'ॐ नमः शिवाय' जप एवं तिल दान करें।",
            chapterCitation = "BPHS Ch. 87"
        )

        // 4) Bhadra (Vishti Karana) Birth (BPHS Ch. 88)
        val isVishti = halfTithi in 7..56 && halfTithi % 7 == 0
        items += BirthDoshaItem(
            id = "bhadra_vishti",
            titleEn = "Bhadra (Vishti Karana) Birth",
            titleHi = "भद्रा (विष्टि करण) जन्म",
            isPresent = isVishti,
            isMitigated = isVishti && jupStrongKendra,
            detailEn = if (isVishti) {
                "Born during Vishti (Bhadra) Karana. Classical texts recommend Ganesha & Bhadra Shanti for smooth undertakings."
            } else {
                "Not born during Vishti (Bhadra) Karana."
            },
            detailHi = if (isVishti) {
                "विष्टि (भद्रा) करण में जन्म हुआ है। कार्यों में निर्विघ्न सिद्धि हेतु गणेश एवं भद्रा शांति उत्तम है।"
            } else {
                "भद्रा (विष्टि करण) जन्म दोष नहीं है।"
            },
            remedyEn = "Worship Lord Ganesha with Durva grass and perform Navagraha / Bhadra Shanti.",
            remedyHi = "भगवान गणेश को दूर्वा अर्पित करें एवं नवग्रह / भद्रा शांति करें।",
            chapterCitation = "BPHS Ch. 88"
        )

        // 5) Inauspicious Nitya Yoga (BPHS Ch. 92–93)
        val yogaNameEn = when (nityaYoga) {
            17 -> "Vyatipata"
            27 -> "Vaidhriti"
            19 -> "Parigha"
            15 -> "Vajra"
            else -> null
        }
        val yogaNameHi = when (nityaYoga) {
            17 -> "व्यतीपात"
            27 -> "वैधृति"
            19 -> "परिघ"
            15 -> "वज्र"
            else -> null
        }
        items += BirthDoshaItem(
            id = "nitya_yoga_dosha",
            titleEn = "Vyatipata / Vaidhriti Nitya Yoga",
            titleHi = "व्यतीपात / वैधृति नित्य योग",
            isPresent = yogaNameEn != null,
            isMitigated = yogaNameEn != null && jupAspectsLagna,
            detailEn = if (yogaNameEn != null) {
                "Born in $yogaNameEn Nitya Yoga (#$nityaYoga). Rudra & Surya Shanti harmonizes sudden fluctuations."
            } else {
                "Birth Nitya Yoga (#$nityaYoga) is free of Vyatipata/Vaidhriti affliction."
            },
            detailHi = if (yogaNameHi != null) {
                "$yogaNameHi नित्य योग (#$nityaYoga) में जन्म हुआ है। रुद्र एवं सूर्य शांति से अस्थिरता शांत होती है।"
            } else {
                "जन्म नित्य योग (#$nityaYoga) व्यतीपात/वैधृति दोष से मुक्त है।"
            },
            remedyEn = "Recite Aditya Hridayam and Rudram; donate copper or jaggery on Sundays.",
            remedyHi = "आदित्य हृदय स्तोत्र व रुद्राष्टक का पाठ करें तथा रविवार को ताम्र या गुड़ दान करें।",
            chapterCitation = "BPHS Ch. 92–93"
        )

        // 6) Sankranti Birth (BPHS Ch. 91)
        val isSankranti = sun.degreeInSign < 1.0 || sun.degreeInSign > 29.0
        items += BirthDoshaItem(
            id = "sankranti",
            titleEn = "Sankranti (Solar Ingress) Birth",
            titleHi = "संक्रान्ति जन्म",
            isPresent = isSankranti,
            isMitigated = isSankranti && sun.isExaltedOrOwn,
            detailEn = if (isSankranti) {
                "Sun is within 1° of a Rashi junction (${sun.dmsLabel}). BPHS recommends Surya Shanti & charity for vitality."
            } else {
                "Sun is well inside the sign (${sun.dmsLabel}); no Sankranti junction dosha."
            },
            detailHi = if (isSankranti) {
                "सूर्य राशि संधि के 1° के भीतर हैं (${sun.dmsLabel})। बृहत् पाराशर अनुसार सूर्य शांति एवं दान शुभफलदायी है।"
            } else {
                "संक्रान्ति जन्म दोष नहीं है (सूर्य अंश: ${sun.dmsLabel})।"
            },
            remedyEn = "Offer Surya Arghya at sunrise and donate wheat, red cloth, or ghee.",
            remedyHi = "सूर्योदय पर सूर्य को अर्घ्य दें तथा गेहूँ, लाल वस्त्र या घी दान करें।",
            chapterCitation = "BPHS Ch. 91"
        )

        // 7) Eclipse Birth (BPHS Ch. 90)
        val nearSyzygy = diffMoonSun <= 12.0 || diffMoonSun >= 348.0 || abs(diffMoonSun - 180.0) <= 12.0
        val sunNearNode = angularDist(sun.longitude, rahu.longitude) <= 15.0 || angularDist(sun.longitude, ketu.longitude) <= 15.0
        val moonNearNode = angularDist(moon.longitude, rahu.longitude) <= 15.0 || angularDist(moon.longitude, ketu.longitude) <= 15.0
        val isEclipse = nearSyzygy && (sunNearNode || moonNearNode)
        items += BirthDoshaItem(
            id = "eclipse",
            titleEn = "Grahana (Eclipse) Birth",
            titleHi = "ग्रहण जन्म दोष",
            isPresent = isEclipse,
            isMitigated = isEclipse && jupStrongKendra,
            detailEn = if (isEclipse) {
                "Birth occurred close to a Solar/Lunar Eclipse axis with Rahu-Ketu. Perform Grahana Shanti for clarity and health."
            } else {
                "No Solar or Lunar Eclipse dosha at birth."
            },
            detailHi = if (isEclipse) {
                "जन्म सूर्य या चन्द्र ग्रहण अक्ष के समीप हुआ है। मानसिक शांति व स्वास्थ्य हेतु ग्रहण शांति श्रेष्ठ है।"
            } else {
                "ग्रहण जन्म दोष नहीं है।"
            },
            remedyEn = "Donate silver/gold symbolic Sun-Moon-Rahu, chant Gayatri & Mahamrityunjaya Mantra.",
            remedyHi = "सूर्य-चन्द्र-राहु प्रतीकात्मक दान, गायत्री एवं महामृत्युञ्जय मंत्र जप करें।",
            chapterCitation = "BPHS Ch. 90"
        )

        // 8) Three Gandanta Junctions + Abhukta Moola (BPHS Ch. 94–95)
        val junctions = listOf(0.0, 120.0, 240.0)
        val lagnaGandanta = junctions.any { angularDist(lagnaLongitude, it) <= 1.0 }
        val nakGandanta = junctions.any { angularDist(moon.longitude, it) <= 3.3334 }
        val tithiMod5 = tithiExact % 5.0
        val tithiGandanta = tithiMod5 >= 4.92 || tithiMod5 <= 0.08
        val abhuktaMoola = angularDist(moon.longitude, 240.0) <= 2.0
        val anyGandanta = lagnaGandanta || nakGandanta || tithiGandanta
        val gTypesEn = buildList {
            if (lagnaGandanta) add("Lagna Gandanta")
            if (nakGandanta) add("Nakshatra Gandanta")
            if (tithiGandanta) add("Tithi Gandanta")
            if (abhuktaMoola) add("Abhukta Moola")
        }
        val gTypesHi = buildList {
            if (lagnaGandanta) add("लग्न गण्डान्त")
            if (nakGandanta) add("नक्षत्र गण्डान्त")
            if (tithiGandanta) add("तिथि गण्डान्त")
            if (abhuktaMoola) add("अभुक्त मूल")
        }
        items += BirthDoshaItem(
            id = "gandanta",
            titleEn = "Gandanta & Abhukta Moola Audit",
            titleHi = "त्रिविध गण्डान्त एवं अभुक्त मूल विचार",
            isPresent = anyGandanta,
            isMitigated = anyGandanta && (jupStrongKendra || jupAspectsMoon),
            detailEn = if (anyGandanta) {
                "Detected: ${gTypesEn.joinToString(", ")}. Water-Fire zodiac junction indicates intense karmic transition; Moola/Gandanta Shanti brings stability."
            } else {
                "Clear of Lagna, Nakshatra, Tithi Gandanta, and Abhukta Moola junctions."
            },
            detailHi = if (anyGandanta) {
                "उपस्थित: ${gTypesHi.joinToString(", ")}। जल-अग्नि संधि पर जन्म के कारण गण्डान्त / मूल शांति से जीवन में स्थिरता प्राप्त होती है।"
            } else {
                "लग्न, नक्षत्र, तिथि गण्डान्त एवं अभुक्त मूल से पूर्णतः मुक्त।"
            },
            remedyEn = "Perform classical 27-well water Gandanta / Moola Shanti Homa and feed cows/Brahmins.",
            remedyHi = "शास्त्रीय 27 कूप जल से गण्डान्त / मूल शांति हवन एवं गौ-सेवा करें।",
            chapterCitation = "BPHS Ch. 94–95"
        )

        return items
    }

    // =========================================================================
    // 2. AYURDAYA & MARAKA ANALYSIS (BPHS Ch. 43–44)
    // =========================================================================

    fun computeAyurdayaAndMaraka(
        lagnaLongitude: Double,
        planets: List<KundliPlanetEntry>,
        housesD1: List<KundliHouseEntry>,
        detailedShadbala: List<DetailedShadbalaBreakdown>,
        functionalNature: List<FunctionalNatureEntry>,
        specialLagnas: List<SpecialLagnaEntry>,
        ashtakavargaExtended: AshtakavargaExtendedReport,
        isMoonWaxing: Boolean
    ): AyurdayaReport {
        val shadbalaMap = detailedShadbala.associateBy { it.planetId }
        val pMap = planets.associateBy { it.id }
        val seven = planets.filter { it.id in setOf("sun", "moon", "mars", "mercury", "jupiter", "venus", "saturn") }

        fun isNaturalBenefic(id: String): Boolean =
            id in setOf("jupiter", "venus", "mercury") || (id == "moon" && isMoonWaxing)

        fun chakrapataFactor(p: KundliPlanetEntry): Double {
            val malLoss = when (p.houseD1) {
                12 -> 1.0
                11 -> 0.5
                10 -> 1.0 / 3.0
                9 -> 0.25
                8 -> 0.20
                7 -> 1.0 / 6.0
                else -> 0.0
            }
            val actualLoss = if (isNaturalBenefic(p.id)) malLoss * 0.5 else malLoss
            return (1.0 - actualLoss).coerceIn(0.0, 1.0)
        }

        fun applyHaranas(years: Double, p: KundliPlanetEntry): Double {
            var y = years * chakrapataFactor(p)
            // Astangata (Combustion) reduction: 50% except Venus & Saturn per BPHS Ch. 43
            if (p.isCombust && p.id !in setOf("venus", "saturn")) {
                y *= 0.5
            }
            // Shatrukshetra (Debilitation / enemy sign simplified check) reduction: 1/3 except Mars
            if (p.dignityEn == "Debilitated" && p.id != "mars") {
                y *= (2.0 / 3.0)
            }
            return y
        }

        // A. Pindayu (BPHS Ch. 43)
        val pindaMax = mapOf(
            "sun" to 19.0, "moon" to 25.0, "mars" to 15.0,
            "mercury" to 12.0, "jupiter" to 15.0, "venus" to 21.0, "saturn" to 20.0
        )
        var pindayu = seven.sumOf { p ->
            val uchcha = shadbalaMap[p.id]?.uchchaBala ?: 30.0
            val raw = pindaMax.getValue(p.id) * (0.5 + 0.5 * (uchcha / 60.0))
            applyHaranas(raw, p)
        }
        pindayu += (lagnaLongitude % 30.0) / 3.0 // Classical Lagna contribution (up to 10y)

        // B. Nisargayu (BPHS Ch. 43)
        val nisargaMax = mapOf(
            "sun" to 20.0, "moon" to 1.0, "mars" to 2.0,
            "mercury" to 9.0, "jupiter" to 18.0, "venus" to 20.0, "saturn" to 50.0
        )
        var nisargayu = seven.sumOf { p ->
            val uchcha = shadbalaMap[p.id]?.uchchaBala ?: 30.0
            val raw = nisargaMax.getValue(p.id) * (0.5 + 0.5 * (uchcha / 60.0))
            applyHaranas(raw, p)
        }
        nisargayu += (lagnaLongitude % 30.0) / 5.0

        // C. Amsayu (BPHS Ch. 43)
        var amsayu = seven.sumOf { p ->
            val totalNavamshas = p.longitude / (30.0 / 9.0)
            var raw = totalNavamshas % 12.0
            if (raw < 0.5) raw += 12.0
            if (p.isExaltedOrOwn) raw *= 2.0
            applyHaranas(raw, p)
        }
        val lagnaNavamshas = (lagnaLongitude / (30.0 / 9.0)) % 12.0
        amsayu += lagnaNavamshas

        // D. Ashtakavarga Reference Years
        val avRaw = ashtakavargaExtended.planetPindas.sumOf { it.ayurdayaYearsRef }
        val ashtakavargaYears = (avRaw * 0.45).coerceIn(24.0, 108.0)

        // E. Three-Pair Longevity Class (BPHS Ch. 43)
        fun signModality(signIdx: Int): Int = signIdx % 3 // 0 = Chara, 1 = Sthira, 2 = Dual
        fun pairClass(s1: Int, s2: Int): Int {
            // Returns 3 = Purnayu, 2 = Madhyayu, 1 = Alpayu
            val m1 = signModality(s1)
            val m2 = signModality(s2)
            return when {
                (m1 == 0 && m2 == 0) || (m1 == 1 && m2 == 2) || (m1 == 2 && m2 == 1) -> 3
                (m1 == 1 && m2 == 1) || (m1 == 0 && m2 == 2) || (m1 == 2 && m2 == 0) -> 1
                else -> 2
            }
        }
        val lagnaLord = pMap.getValue(signLordIds[housesD1[0].signIndex])
        val eighthLord = pMap.getValue(signLordIds[housesD1[7].signIndex])
        val moon = pMap.getValue("moon")
        val saturn = pMap.getValue("saturn")
        val horaLagnaSign = specialLagnas.firstOrNull { it.id == "hora_lagna" }?.signIndex ?: housesD1[0].signIndex

        val c1 = pairClass(lagnaLord.signIndex, eighthLord.signIndex)
        val c2 = pairClass(moon.signIndex, saturn.signIndex)
        val c3 = pairClass(housesD1[0].signIndex, horaLagnaSign)
        val resolvedClass = when {
            c1 == c2 || c1 == c3 -> c1
            c2 == c3 -> c2
            else -> c2 // Tie-breaker: Moon-Saturn pair per BPHS
        }

        val (classEn, classHi) = when (resolvedClass) {
            3 -> "Purnayu Span (Long Vitality · 72–108 yrs)" to "पूर्णायु योग (दीर्घ जीवन शक्ति · 72–108 वर्ष)"
            2 -> "Madhyayu Span (Balanced Vitality · 36–72 yrs)" to "मध्यायु योग (संतुलित जीवन शक्ति · 36–72 वर्ष)"
            else -> "Alpayu Classical Indicator (Preventive Care · 0–36 yrs)" to "अल्पायु शास्त्रीय संकेत (रक्षात्मक स्वास्थ्य एवं शांति योग्य)"
        }

        // F. Marakas (BPHS Ch. 44)
        val primaryMarakas = functionalNature.filter { it.isMaraka }.map { it.planetId }
        val marakaHouseOccupants = planets.filter { it.houseD1 in setOf(2, 7) && it.id !in primaryMarakas }.map { it.id }
        val secondaryMarakas = (marakaHouseOccupants + signLordIds[housesD1[11].signIndex]).distinct().take(3)

        val primEn = primaryMarakas.mapNotNull { planetNamesEn[it] }.joinToString(", ")
        val primHi = primaryMarakas.mapNotNull { planetNamesHi[it] }.joinToString(", ")
        val secEn = secondaryMarakas.mapNotNull { planetNamesEn[it] }.joinToString(", ")
        val secHi = secondaryMarakas.mapNotNull { planetNamesHi[it] }.joinToString(", ")

        return AyurdayaReport(
            pindayuYears = round(pindayu.coerceIn(18.0, 120.0) * 10.0) / 10.0,
            nisargayuYears = round(nisargayu.coerceIn(18.0, 120.0) * 10.0) / 10.0,
            amsayuYears = round(amsayu.coerceIn(18.0, 120.0) * 10.0) / 10.0,
            ashtakavargaYears = round(ashtakavargaYears * 10.0) / 10.0,
            longevityClassEn = classEn,
            longevityClassHi = classHi,
            primaryMarakaIds = primaryMarakas,
            secondaryMarakaIds = secondaryMarakas,
            marakaNoteEn = "Primary Maraka lords (2nd & 7th): $primEn. Secondary/associates: ${secEn.ifBlank { "None" }}. During their combined Dashas, focus on preventive wellness, moderation, and Mahamrityunjaya recitation.",
            marakaNoteHi = "प्रमुख मारकेश (द्वितीय व सप्तमेश): $primHi। सहायक ग्रह: ${secHi.ifBlank { "कोई नहीं" }}। इनकी संयुक्त दशा में स्वास्थ्य के प्रति सजगता, संतुलित जीवनशैली एवं महामृत्युञ्जय जप श्रेष्ठ है।",
            educationalDisclaimerEn = "Classical Educational Reference (BPHS Ch. 43–44): Maharshi Parashara teaches that Ayurdaya mathematics is a contemplative study for vitality awareness and spiritual wellness—not a medical diagnosis or fixed prediction.",
            educationalDisclaimerHi = "शास्त्रीय शैक्षिक संदर्भ (बृहत् पाराशर अ. 43–44): महर्षि पाराशर के अनुसार आयुर्दाय गणना स्वास्थ्य जागरूकता व आध्यात्मिक कल्याण हेतु है, इसे चिकित्सीय या निश्चित भविष्यवाणी न मानें।"
        )
    }

    // =========================================================================
    // 3. SHAPA (PREVIOUS-BIRTH KARMIC PATTERNS) (BPHS Ch. 83)
    // =========================================================================

    fun computeShapas(
        planets: List<KundliPlanetEntry>,
        housesD1: List<KundliHouseEntry>
    ): List<ShapaDiagnosticItem> {
        val pMap = planets.associateBy { it.id }
        val sun = pMap.getValue("sun")
        val moon = pMap.getValue("moon")
        val mars = pMap.getValue("mars")
        val mer = pMap.getValue("mercury")
        val jup = pMap.getValue("jupiter")
        val ven = pMap.getValue("venus")
        val sat = pMap.getValue("saturn")
        val rahu = pMap.getValue("rahu")
        val malefics = listOf(sun, mars, sat, rahu, pMap.getValue("ketu"))

        val lord3 = pMap.getValue(signLordIds[housesD1[2].signIndex])
        val lord4 = pMap.getValue(signLordIds[housesD1[3].signIndex])
        val lord5 = pMap.getValue(signLordIds[housesD1[4].signIndex])
        val lord7 = pMap.getValue(signLordIds[housesD1[6].signIndex])
        val lord9 = pMap.getValue(signLordIds[housesD1[8].signIndex])

        val items = mutableListOf<ShapaDiagnosticItem>()

        // 1. Sarpa Shapa
        val sarpaPresent = (rahu.houseD1 == 5 && (planetAspectsHouse(mars, 5) || mars.houseD1 == 5)) ||
            (lord5.houseD1 == rahu.houseD1 && lord5.houseD1 in setOf(6, 8, 12))
        items += ShapaDiagnosticItem(
            id = "sarpa_shapa",
            nameEn = "Sarpa Shapa (Serpent Karmic Pattern)",
            nameHi = "सर्प शाप विचार",
            isPresent = sarpaPresent,
            reasonEn = if (sarpaPresent) "Rahu strongly influences the 5th house/5th lord alongside Mars energy." else "No classical Sarpa Shapa formation on the 5th axis.",
            reasonHi = if (sarpaPresent) "पंचम भाव या पंचमेश पर राहु व मंगल का तीव्र प्रभाव है।" else "पंचम भाव पर शास्त्रीय सर्प शाप योग नहीं है।",
            remedyEn = "Offer milk/water on Nag Panchami, recite Vishnu Sahasranama, and practice kindness to nature.",
            remedyHi = "नाग पंचमी पर पूजा, विष्णु सहस्रनाम पाठ एवं जीव-दया का पालन करें।"
        )

        // 2. Pitri Shapa
        val pitriPresent = (sun.dignityEn == "Debilitated" && sun.houseD1 in setOf(5, 6, 8, 12)) ||
            (lord9.houseD1 in setOf(6, 8, 12) && malefics.any { it.id != lord9.id && it.houseD1 == lord9.houseD1 })
        items += ShapaDiagnosticItem(
            id = "pitri_shapa",
            nameEn = "Pitri Shapa (Ancestral Paternal Pattern)",
            nameHi = "पितृ शाप विचार",
            isPresent = pitriPresent,
            reasonEn = if (pitriPresent) "Sun or 9th lord faces heavy affliction in Dusthana houses." else "Sun and 9th lord show balanced ancestral grace.",
            reasonHi = if (pitriPresent) "सूर्य या नवमेश त्रिक भावों में पीड़ित हैं।" else "सूर्य एवं नवमेश संतुलित हैं; पितृ अनुग्रह प्राप्त है।",
            remedyEn = "Perform Shraddha/Tarpan during Pitru Paksha, serve elders, and offer daily Surya Arghya.",
            remedyHi = "पितृ पक्ष में तर्पण-श्राद्ध, बड़ों की सेवा एवं नित्य सूर्य अर्घ्य दें।"
        )

        // 3. Matri Shapa
        val matriPresent = (moon.dignityEn == "Debilitated" && moon.houseD1 in setOf(5, 6, 8, 12)) ||
            (lord4.houseD1 in setOf(6, 8, 12) && (lord4.houseD1 == sat.houseD1 || lord4.houseD1 == rahu.houseD1))
        items += ShapaDiagnosticItem(
            id = "matri_shapa",
            nameEn = "Matri Shapa (Maternal Karmic Pattern)",
            nameHi = "मातृ शाप विचार",
            isPresent = matriPresent,
            reasonEn = if (matriPresent) "Moon or 4th lord is under heavy Saturn/Rahu stress in Dusthana." else "Moon and 4th lord indicate harmonious maternal blessings.",
            reasonHi = if (matriPresent) "चन्द्र या चतुर्थेश त्रिक भाव में शनि/राहु से पीड़ित हैं।" else "चन्द्र व चतुर्थेश सुस्थिर हैं; मातृ आशीर्वाद प्राप्त है।",
            remedyEn = "Recite Gayatri Mantra or Devi Kavach, serve motherly figures, and donate milk/white grains.",
            remedyHi = "गायत्री मंत्र या देवी कवच का पाठ, मातृ सेवा एवं दूध-चावल का दान करें।"
        )

        // 4. Bhratri Shapa
        val bhratriPresent = mars.houseD1 in setOf(6, 8, 12) && lord3.houseD1 in setOf(6, 8, 12) &&
            (mars.houseD1 == sat.houseD1 || mars.houseD1 == rahu.houseD1)
        items += ShapaDiagnosticItem(
            id = "bhratri_shapa",
            nameEn = "Bhratri Shapa (Sibling Karmic Pattern)",
            nameHi = "भ्रातृ शाप विचार",
            isPresent = bhratriPresent,
            reasonEn = if (bhratriPresent) "Mars and 3rd lord both occupy Dusthanas with Saturn/Rahu." else "No classical Bhratri Shapa pattern detected.",
            reasonHi = if (bhratriPresent) "मंगल व तृतीयेश दोनों त्रिक भाव में शनि/राहु से युक्त हैं।" else "भ्रातृ शाप का शास्त्रीय योग नहीं है।",
            remedyEn = "Recite Hanuman Chalisa / Kartikeya Stotra and cultivate harmony with siblings.",
            remedyHi = "हनुमान चालीसा / कार्तिकेय स्तोत्र का पाठ एवं भाइयों से सद्भाव रखें।"
        )

        // 5. Matula Shapa
        val matulaPresent = mer.houseD1 in setOf(5, 6, 8) && (mer.houseD1 == rahu.houseD1 || mer.houseD1 == sat.houseD1) && mer.dignityEn == "Debilitated"
        items += ShapaDiagnosticItem(
            id = "matula_shapa",
            nameEn = "Matula Shapa (Maternal Uncle Pattern)",
            nameHi = "मातुल शाप विचार",
            isPresent = matulaPresent,
            reasonEn = if (matulaPresent) "Debilitated Mercury is closely afflicted by Rahu/Saturn." else "Mercury is free from classical Matula Shapa.",
            reasonHi = if (matulaPresent) "नीचस्थ बुध राहु या शनि से पीड़ित है।" else "मातुल शाप योग अनुपस्थित है।",
            remedyEn = "Recite Vishnu Sahasranama and plant/nurture Tulsi or green trees.",
            remedyHi = "विष्णु सहस्रनाम पाठ तथा तुलसी व हरित वृक्षों का रोपण करें।"
        )

        // 6. Kalatra Shapa
        val kalatraPresent = (ven.dignityEn == "Debilitated" && ven.houseD1 in setOf(6, 8, 12)) &&
            (lord7.houseD1 in setOf(6, 8, 12) || lord7.houseD1 == sat.houseD1 || lord7.houseD1 == rahu.houseD1)
        items += ShapaDiagnosticItem(
            id = "kalatra_shapa",
            nameEn = "Kalatra Shapa (Partnership Karmic Pattern)",
            nameHi = "कलत्र शाप विचार",
            isPresent = kalatraPresent,
            reasonEn = if (kalatraPresent) "Venus and 7th lord experience combined Dusthana affliction." else "No classical Kalatra Shapa; partnership karma is constructive.",
            reasonHi = if (kalatraPresent) "शुक्र एवं सप्तमेश दोनों त्रिक भाव में पीड़ित हैं।" else "कलत्र शाप योग नहीं है; दांपत्य कर्म शुभ है।",
            remedyEn = "Worship Lakshmi-Narayana, practice mutual respect, and donate white sweets on Fridays.",
            remedyHi = "लक्ष्मी-नारायण आराधना, परस्पर सम्मान एवं शुक्रवार को श्वेत मिष्ठान्न दान करें।"
        )

        return items
    }

    // =========================================================================
    // 4. STRI JATAKA (FEMALE HOROSCOPY — BPHS Ch. 80)
    // =========================================================================

    fun computeStriJataka(
        gender: String,
        lagnaLongitude: Double,
        planets: List<KundliPlanetEntry>,
        housesD1: List<KundliHouseEntry>
    ): StriJatakaReport {
        val isFemale = gender.equals("Female", ignoreCase = true)
        val pMap = planets.associateBy { it.id }
        val moon = pMap.getValue("moon")
        val jup = pMap.getValue("jupiter")
        val ven = pMap.getValue("venus")

        fun trimsamshaLord(lon: Double): Triple<String, String, Pair<String, String>> {
            val sign = floor(AyanamshaAndSolvers.normalizeDegrees(lon) / 30.0).toInt().coerceIn(0, 11)
            val deg = AyanamshaAndSolvers.normalizeDegrees(lon) % 30.0
            val isOdd = sign % 2 == 0
            val lordId = if (isOdd) {
                when { deg < 5.0 -> "mars"; deg < 10.0 -> "saturn"; deg < 18.0 -> "jupiter"; deg < 25.0 -> "mercury"; else -> "venus" }
            } else {
                when { deg < 5.0 -> "venus"; deg < 12.0 -> "mercury"; deg < 20.0 -> "jupiter"; deg < 25.0 -> "saturn"; else -> "mars" }
            }
            val desc = when (lordId) {
                "jupiter" -> "Wise, dignified, dharmic, and deeply respected in family and society." to
                    "विदुषी, धर्मपरायण, सौम्य एवं परिवार व समाज में अत्यंत सम्मानित।"
                "venus" -> "Graceful, artistic, harmonious, and endowed with comforts and affection." to
                    "सौंदर्यप्रिय, कलात्मक, मधुर स्वभाव एवं सुख-समृद्धि से परिपूर्ण।"
                "mercury" -> "Intelligent, articulate, skilled in learning, arts, and practical leadership." to
                    "बुद्धिमती, वाक्पटु, विद्या-कला में निपुण एवं कुशल नेतृत्व क्षमता युक्त।"
                "mars" -> "Courageous, independent, energetic, and decisive; thrives when channeling fire constructively." to
                    "साहसी, स्वावलम्बी, ऊर्जावान एवं दृढ़ निश्चयी; सकारात्मक दिशा में अद्भुत सफलता।"
                else -> "Resilient, hardworking, disciplined, and steady through life's responsibilities." to
                    "धैर्यशील, परिश्रमी, अनुशासित एवं उत्तरदायित्वों के निर्वाह में सुदृढ़।"
            }
            return Triple(planetNamesEn.getValue(lordId), planetNamesHi.getValue(lordId), desc)
        }

        val (lEn, lHi, lDesc) = trimsamshaLord(lagnaLongitude)
        val (mEn, mHi, mDesc) = trimsamshaLord(moon.longitude)

        val lord7 = pMap.getValue(signLordIds[housesD1[6].signIndex])
        val lord8 = pMap.getValue(signLordIds[housesD1[7].signIndex])
        val h7Benefic = planets.any { it.houseD1 == 7 && it.id in setOf("jupiter", "venus", "mercury", "moon") }
        val h8Protected = jup.houseD1 == 8 || planetAspectsHouse(jup, 8) || lord8.isExaltedOrOwn

        val harmonyEn = when {
            (lord7.houseD1 in setOf(1, 4, 5, 7, 9, 10, 11) || h7Benefic) && h8Protected ->
                "Strong Saubhagya & Partnership Harmony: 7th house/lord is well supported and 8th house receives benefic protection."
            lord7.houseD1 in setOf(1, 4, 5, 7, 9, 10, 11) || h7Benefic ->
                "Constructive 7th-house partnership vitality; cultivating mutual patience strengthens long-term harmony."
            else ->
                "7th/8th axis calls for mindful communication and spiritual alignment; Jupiter/Gauri-Shankara devotion uplifts marital peace."
        }
        val harmonyHi = when {
            (lord7.houseD1 in setOf(1, 4, 5, 7, 9, 10, 11) || h7Benefic) && h8Protected ->
                "उत्तम सौभाग्य एवं दांपत्य सामंजस्य: सप्तम भाव सुदृढ़ है तथा अष्टम भाव को शुभ संरक्षण प्राप्त है।"
            lord7.houseD1 in setOf(1, 4, 5, 7, 9, 10, 11) || h7Benefic ->
                "सप्तम भाव में सकारात्मक ऊर्जा है; परस्पर धैर्य व संवाद से दीर्घकालिक सुख बढ़ेगा।"
            else ->
                "सप्तम-अष्टम अक्ष हेतु मधुर संवाद एवं गौरी-शंकर आराधना से दांपत्य सामंजस्य प्रबल होता है।"
        }

        val combosEn = mutableListOf<String>()
        val combosHi = mutableListOf<String>()
        if (housesD1[0].signIndex % 2 == 1 && moon.signIndex % 2 == 1) {
            combosEn += "Both Lagna & Moon in Even (Feminine) signs: classical BPHS indicator of grace, poise, and inner poise."
            combosHi += "लग्न व चन्द्र दोनों सम राशियों में: बृहत् पाराशर अनुसार सौम्यता, शालीनता एवं आंतरिक संतुलन का सूचक।"
        }
        if (jup.houseD1 in setOf(1, 5, 7, 9)) {
            combosEn += "Jupiter in Lagna/Trikona/7th: auspicious wisdom, family prosperity, and protective fortune."
            combosHi += "गुरु लग्न/त्रिकोण/सप्तम में: शुभ विवेक, पारिवारिक समृद्धि एवं भाग्य-संरक्षण का योग।"
        }
        if (ven.houseD1 in setOf(1, 4, 5, 9, 10, 11)) {
            combosEn += "Well-placed Venus: artistic refinement, financial comfort, and harmonious relationships."
            combosHi += "सुस्थित शुक्र: कलात्मक रुचि, आर्थिक सुख एवं मधुर संबंधों का सूचक।"
        }
        if (combosEn.isEmpty()) {
            combosEn += "Balanced chart with self-directed strength; Trimshamsha guidance helps channel talents smoothly."
            combosHi += "संतुलित कुण्डली एवं आत्मबल; त्रिशांश मार्गदर्शन से प्रतिभाओं का उत्तम विकास होता है।"
        }

        return StriJatakaReport(
            isFemaleChart = isFemale,
            lagnaTrimsamshaLordEn = lEn,
            lagnaTrimsamshaLordHi = lHi,
            moonTrimsamshaLordEn = mEn,
            moonTrimsamshaLordHi = mHi,
            trimsamshaSummaryEn = "Lagna D30 ($lEn): ${lDesc.first} Moon D30 ($mEn): ${mDesc.first}",
            trimsamshaSummaryHi = "लग्न त्रिशांश ($lHi): ${lDesc.second} चन्द्र त्रिशांश ($mHi): ${mDesc.second}",
            seventhEighthHarmonyEn = harmonyEn,
            seventhEighthHarmonyHi = harmonyHi,
            notableCombinationsEn = combosEn,
            notableCombinationsHi = combosHi
        )
    }

    // =========================================================================
    // 5. PERSONALIZED BPHS SHANTI VIDHI REMEDIES (Ch. 84–96)
    // =========================================================================

    private data class GrahaShantiSpec(
        val deityEn: String,
        val deityHi: String,
        val mantraDeva: String,
        val mantraTrans: String,
        val japaCount: Int,
        val charityEn: String,
        val charityHi: String
    )

    private val grahaShantiMap = mapOf(
        "sun" to GrahaShantiSpec(
            "Lord Surya / Agni", "भगवान सूर्य / अग्नि देव",
            "ॐ ह्रां ह्रीं ह्रौं सः सूर्याय नमः", "Om Hram Hreem Hraum Sah Suryaya Namah",
            7000, "Donate wheat, jaggery, copper, or red cloth on Sunday.", "रविवार को गेहूँ, गुड़, ताम्र या लाल वस्त्र दान करें।"
        ),
        "moon" to GrahaShantiSpec(
            "Lord Shiva / Gauri", "भगवान शिव / माता गौरी",
            "ॐ श्रां श्रीं श्रौं सः चन्द्रमसे नमः", "Om Shram Shreem Shraum Sah Chandramase Namah",
            11000, "Donate white rice, milk, curd, or silver on Monday.", "सोमवार को सफेद चावल, दूध, दही या चाँदी दान करें।"
        ),
        "mars" to GrahaShantiSpec(
            "Lord Kartikeya / Hanuman", "भगवान कार्तिकेय / श्री हनुमान",
            "ॐ क्रां क्रीं क्रौं सः भौमाय नमः", "Om Kram Kreem Kraum Sah Bhaumaya Namah",
            10000, "Donate red lentils (masoor), jaggery, or copper on Tuesday.", "मंगलवार को मसूर दाल, गुड़ या ताम्र दान करें।"
        ),
        "mercury" to GrahaShantiSpec(
            "Lord Maha Vishnu", "भगवान महाविष्णु",
            "ॐ ब्रां ब्रीं ब्रौं सः बुधाय नमः", "Om Bram Breem Braum Sah Budhaya Namah",
            9000, "Donate green moong dal, books, or green cloth on Wednesday.", "बुधवार को हरी मूंग दाल, पुस्तकें या हरा वस्त्र दान करें।"
        ),
        "jupiter" to GrahaShantiSpec(
            "Lord Dakshinamurti / Brihaspati", "भगवान दक्षिणामूर्ति / गुरु देव",
            "ॐ ग्रां ग्रीं ग्रौं सः गुरवे नमः", "Om Gram Greem Graum Sah Gurave Namah",
            19000, "Donate yellow gram (chana dal), turmeric, or sacred texts on Thursday.", "गुरुवार को चना दाल, हल्दी, पीला वस्त्र या शास्त्र दान करें।"
        ),
        "venus" to GrahaShantiSpec(
            "Goddess Maha Lakshmi", "माता महालक्ष्मी",
            "ॐ द्रां द्रीं द्रौं सः शुक्राय नमः", "Om Dram Dreem Draum Sah Shukraya Namah",
            16000, "Donate white sweets, ghee, rice, or white silk on Friday.", "शुक्रवार को श्वेत मिष्ठान्न, घी, चावल या श्वेत वस्त्र दान करें।"
        ),
        "saturn" to GrahaShantiSpec(
            "Lord Shiva / Hanuman / Shani", "भगवान शिव / हनुमान / शनि देव",
            "ॐ प्रां प्रीं प्रौं सः शनैश्चराय नमः", "Om Pram Preem Praum Sah Shanaishcharaya Namah",
            23000, "Donate black sesame, mustard oil, iron, or blankets to the needy on Saturday.", "शनिवार को काले तिल, सरसों तेल, लोहा या जरूरतमंदों को कम्बल दान करें।"
        ),
        "rahu" to GrahaShantiSpec(
            "Goddess Durga / Bhairava", "माता दुर्गा / काल भैरव",
            "ॐ भ्रां भ्रीं भ्रौं सः राहवे नमः", "Om Bhram Bhreem Bhraum Sah Rahave Namah",
            18000, "Donate black urad dal, coconut, or warm blankets on Saturday.", "शनिवार को काली उड़द, नारियल या कम्बल दान करें।"
        ),
        "ketu" to GrahaShantiSpec(
            "Lord Ganesha / Matsya Avatara", "भगवान गणेश / मत्स्य अवतार",
            "ॐ स्रां स्रीं स्रौं सः केतवे नमः", "Om Sram Sreem Sraum Sah Ketave Namah",
            17000, "Donate sesame, multi-colored blanket, and feed dogs/needy on Tuesday or Saturday.", "मंगलवार/शनिवार को तिल, चितकबरा कम्बल दान व जीव-सेवा करें।"
        )
    )

    fun computeShantiRemedies(
        planets: List<KundliPlanetEntry>,
        detailedShadbala: List<DetailedShadbalaBreakdown>,
        birthDoshas: List<BirthDoshaItem>,
        activeAntardashaId: String?
    ): List<ShantiRemedyItem> {
        val remedies = mutableListOf<ShantiRemedyItem>()
        val addedPlanets = mutableSetOf<String>()

        fun addPlanetRemedy(planetId: String, reasonEn: String, reasonHi: String, chapter: String) {
            if (!addedPlanets.add(planetId)) return
            val spec = grahaShantiMap[planetId] ?: return
            val pEn = planetNamesEn[planetId] ?: planetId
            val pHi = planetNamesHi[planetId] ?: planetId
            remedies += ShantiRemedyItem(
                targetEn = "$pEn Graha Shanti",
                targetHi = "$pHi ग्रह शांति विधान",
                reasonEn = reasonEn,
                reasonHi = reasonHi,
                deityEn = spec.deityEn,
                deityHi = spec.deityHi,
                mantraDevanagari = spec.mantraDeva,
                mantraTranslit = spec.mantraTrans,
                japaCount = spec.japaCount,
                charityEn = spec.charityEn,
                charityHi = spec.charityHi,
                chapterCitation = chapter
            )
        }

        // 1. Active Antardasha lord harmony
        if (!activeAntardashaId.isNullOrBlank()) {
            addPlanetRemedy(
                planetId = activeAntardashaId,
                reasonEn = "Current running Antardasha lord — regular mantra aligns daily timing and peace.",
                reasonHi = "वर्तमान गतिमान अन्तर्दशा स्वामी — नियमित जप से दशा फल शुभ एवं संतुलित होता है।",
                chapter = "BPHS Ch. 52–63 & 84"
            )
        }

        // 2. Debilitated or Combust planets
        planets.filter { it.dignityEn == "Debilitated" || it.isCombust }.take(2).forEach { p ->
            val stateEn = if (p.dignityEn == "Debilitated") "debilitated" else "combust"
            val stateHi = if (p.dignityEn == "Debilitated") "नीच राशि में" else "अस्त अवस्था में"
            addPlanetRemedy(
                planetId = p.id,
                reasonEn = "${p.nameEn} is $stateEn in house ${p.houseD1}; classical Shanti strengthens its benefic expression.",
                reasonHi = "${p.nameHi} भाव ${p.houseD1} में $stateHi हैं; शास्त्रीय शांति से शुभ प्रभाव बढ़ता है।",
                chapter = "BPHS Ch. 84"
            )
        }

        // 3. Weakest Shadbala planet (below required threshold)
        val weakest = detailedShadbala.minByOrNull { it.ratioToRequired }
        if (weakest != null && weakest.ratioToRequired < 1.0) {
            addPlanetRemedy(
                planetId = weakest.planetId,
                reasonEn = "Lowest Shadbala ratio (${weakest.totalRupas}/${weakest.requiredRupas} Rupas); Graha Shanti uplifts planetary strength.",
                reasonHi = "न्यूनतम षड्बल अनुपात (${weakest.totalRupas}/${weakest.requiredRupas} रूप); ग्रह शांति से बल संवर्धन होता है।",
                chapter = "BPHS Ch. 27 & 84"
            )
        }

        // 4. Present Birth Dosha specific Shanti
        birthDoshas.filter { it.isPresent && !it.isMitigated }.take(2).forEach { d ->
            remedies += ShantiRemedyItem(
                targetEn = "${d.titleEn} Shanti",
                targetHi = "${d.titleHi} शांति",
                reasonEn = d.detailEn,
                reasonHi = d.detailHi,
                deityEn = "Lord Shiva (Mrityunjaya) & Navagraha",
                deityHi = "भगवान महामृत्युञ्जय एवं नवग्रह देव",
                mantraDevanagari = "ॐ त्र्यम्बकं यजामहे सुगन्धिं पुष्टिवर्धनम्। उर्वारुकमिव बन्धनान्मृत्योर्मुक्षीय माऽमृतात्॥",
                mantraTranslit = "Om Tryambakam Yajamahe Sugandhim Pushtivardhanam | Urvarukamiva Bandhanan Mrityor Mukshiya Maamritat ||",
                japaCount = 11000,
                charityEn = d.remedyEn,
                charityHi = d.remedyHi,
                chapterCitation = d.chapterCitation
            )
        }

        // Ensure at least 1 general auspicious remedy if chart is very strong
        if (remedies.isEmpty()) {
            addPlanetRemedy(
                planetId = "jupiter",
                reasonEn = "Chart planets are well balanced; Guru/Vishnu devotion sustains wisdom and fortune.",
                reasonHi = "कुण्डली के ग्रह सुसंतुलित हैं; गुरु व विष्णु आराधना से ज्ञान एवं सौभाग्य अक्षुण्ण रहता है।",
                chapter = "BPHS Ch. 84"
            )
        }

        return remedies
    }
}
