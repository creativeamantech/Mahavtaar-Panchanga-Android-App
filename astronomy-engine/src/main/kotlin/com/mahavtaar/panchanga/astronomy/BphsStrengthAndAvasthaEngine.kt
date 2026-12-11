package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.AshtakavargaExtendedReport
import com.mahavtaar.panchanga.domain.model.AshtakavargaPindaEntry
import com.mahavtaar.panchanga.domain.model.AshtakavargaTable
import com.mahavtaar.panchanga.domain.model.BhavaBalaEntry
import com.mahavtaar.panchanga.domain.model.CompoundFriendship
import com.mahavtaar.panchanga.domain.model.DetailedShadbalaBreakdown
import com.mahavtaar.panchanga.domain.model.HouseArgalaSummary
import com.mahavtaar.panchanga.domain.model.KundliHouseEntry
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.PanchadhaMaitriEntry
import com.mahavtaar.panchanga.domain.model.PlanetAvasthaEntry
import com.mahavtaar.panchanga.domain.model.ShadbalaEntry
import com.mahavtaar.panchanga.domain.model.SphutaDrishtiEntry
import com.mahavtaar.panchanga.domain.model.SripatiHouseCusp
import com.mahavtaar.panchanga.domain.model.VimshopakaBalaEntry
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Phase 1B BPHS Strength, Varga Dignity, Drishti, Argala, Avastha & Ashtakavarga Pinda Engine:
 * - BPHS Ch. 6-7: 4-Scheme Vimshopaka Bala (Shad/Sapta/Dasha/Shodasha), Varga Visheshamsa & 60 D60 Deities
 * - BPHS Ch. 26: Exact continuous Sphuta Graha Drishti (0-60 Virupas)
 * - BPHS Ch. 27-28: Complete 6-Part Shadbala (5-part Sthana, Dig, 6-part Kala, Cheshta, Naisargika, Drik) & Sripati Bhava Bala
 * - BPHS Ch. 31: Argala & Virodhargala matrix
 * - BPHS Ch. 45: All 5 Planetary Avastha systems (Baladi, Jagradadi, Deeptadi, Lajjitadi, 12 Sayanadi)
 * - BPHS Ch. 66-72: Lagna BAV, per-planet Trikona/Ekadhipatya Shodhana, Rashi/Graha/Shodhya Pinda & Life-Phase SAV
 */
object BphsStrengthAndAvasthaEngine {

    private val sevenPlanets = BphsCoreMathEngine.sevenPlanets
    private val signLordIds = BphsCoreMathEngine.signLordIds
    private val exaltDeg = mapOf(
        "sun" to 10.0, "moon" to 33.0, "mars" to 298.0,
        "mercury" to 165.0, "jupiter" to 95.0, "venus" to 357.0, "saturn" to 200.0
    )
    private val ownSigns = mapOf(
        "sun" to setOf(4), "moon" to setOf(3), "mars" to setOf(0, 7),
        "mercury" to setOf(2, 5), "jupiter" to setOf(8, 11),
        "venus" to setOf(1, 6), "saturn" to setOf(9, 10)
    )
    private val moolatrikona = mapOf(
        "sun" to Triple(4, 0.0, 20.0), "moon" to Triple(1, 3.0, 30.0),
        "mars" to Triple(0, 0.0, 12.0), "mercury" to Triple(5, 15.0, 20.0),
        "jupiter" to Triple(8, 0.0, 10.0), "venus" to Triple(6, 0.0, 15.0),
        "saturn" to Triple(10, 0.0, 20.0)
    )
    private val naisargikaBala = mapOf(
        "sun" to 60.0, "moon" to 51.43, "venus" to 42.86,
        "jupiter" to 34.29, "mercury" to 25.71, "mars" to 17.14, "saturn" to 8.57
    )
    private val requiredRupas = mapOf(
        "sun" to 6.5, "moon" to 6.0, "mars" to 5.0,
        "mercury" to 7.0, "jupiter" to 6.5, "venus" to 5.5, "saturn" to 5.0
    )
    // Classical Hora sequence for Kala Bala
    private val horaOrder = listOf("sun", "venus", "mercury", "moon", "saturn", "jupiter", "mars")
    private val weekdayLords = listOf("sun", "moon", "mars", "mercury", "jupiter", "venus", "saturn")

    // BPHS Ch. 6: 60 Shashtyamsha Deities (1..60 for odd signs; reversed for even signs)
    // Pair(Name, IsBenefic)
    private val shashtyamshaTable: List<Pair<String, Boolean>> = listOf(
        "Ghora" to false, "Rakshasa" to false, "Deva" to true, "Kubera" to true, "Yaksha" to true,
        "Kinnara" to true, "Bhrashta" to false, "Kulaghna" to false, "Garala" to false, "Vahni" to false,
        "Maya" to false, "Purishaka" to false, "Apampati" to true, "Marutwan" to true, "Kala" to false,
        "Sarpa" to false, "Amrita" to true, "Indu" to true, "Mridu" to true, "Komala" to true,
        "Heramba" to true, "Brahma" to true, "Vishnu" to true, "Maheshwara" to true, "Deva" to true,
        "Ardra" to true, "Kalinasha" to true, "Kshiteesha" to true, "Kamalakara" to true, "Gulika" to false,
        "Mrityu" to false, "Kala" to false, "Davagni" to false, "Ghora" to false, "Yama" to false,
        "Kantaka" to false, "Sudha" to true, "Amrita" to true, "Purnachandra" to true, "Vishadagdha" to false,
        "Kulanasha" to false, "Vamshakshaya" to false, "Utpata" to false, "Kala" to false, "Saumya" to true,
        "Komala" to true, "Shitala" to true, "Karaladamshtra" to false, "Chandramukhi" to true, "Praveena" to true,
        "Kalapavaka" to false, "Dandayudha" to false, "Nirmala" to true, "Saumya" to true, "Kroora" to false,
        "Atishitala" to true, "Amrita" to true, "Payodhi" to true, "Bhramana" to false, "Chandrarekha" to true
    )

    private fun vargaDignityPoints(
        planetId: String,
        signInVarga: Int,
        maitri: List<PanchadhaMaitriEntry>
    ): Double {
        if (signInVarga in (ownSigns[planetId] ?: emptySet())) return 20.0
        val lord = signLordIds[signInVarga]
        return BphsCoreMathEngine.compoundRelation(maitri, planetId, lord).vargaPoints
    }

    /** BPHS Ch. 6–7: 4-Scheme Vimshopaka Bala + Varga Dignity Count + D60 Shashtyamsha Deity. */
    fun computeVimshopakaBala(
        planets: List<KundliPlanetEntry>,
        maitri: List<PanchadhaMaitriEntry>
    ): List<VimshopakaBalaEntry> {
        val wShad = mapOf(1 to 6.0, 2 to 2.0, 3 to 4.0, 9 to 5.0, 12 to 2.0, 30 to 1.0)
        val wSapta = mapOf(1 to 5.0, 2 to 2.0, 3 to 3.0, 7 to 2.5, 9 to 4.5, 12 to 2.0, 30 to 1.0)
        val wDasha = mapOf(1 to 3.0, 2 to 1.5, 3 to 1.5, 7 to 1.5, 9 to 1.5, 10 to 1.5, 12 to 1.5, 16 to 1.5, 30 to 1.5, 60 to 5.0)
        val wShodasha = mapOf(
            1 to 3.5, 2 to 1.0, 3 to 1.0, 4 to 0.5, 7 to 0.5, 9 to 3.0, 10 to 0.5, 12 to 0.5,
            16 to 2.0, 20 to 0.5, 24 to 0.5, 27 to 0.5, 30 to 1.0, 40 to 0.5, 45 to 0.5, 60 to 4.0
        )
        val all16Divs = listOf(1, 2, 3, 4, 7, 9, 10, 12, 16, 20, 24, 27, 30, 40, 45, 60)

        return planets.filter { it.id in sevenPlanets }.map { p ->
            val vSigns = all16Divs.associateWith { div -> KundliVargaAndStrengthEngine.vargaSign(p.longitude, div) }
            fun weighted(weights: Map<Int, Double>): Double {
                val sum = weights.entries.sumOf { (div, w) -> (vargaDignityPoints(p.id, vSigns.getValue(div), maitri) / 20.0) * w }
                return round(sum * 100.0) / 100.0
            }
            val strongCount = all16Divs.count { div ->
                val s = vSigns.getValue(div)
                val pts = vargaDignityPoints(p.id, s, maitri)
                pts >= 15.0 // Own, Adhi Mitra, or Mitra
            }
            val (titleEn, titleHi) = when {
                strongCount >= 16 -> "Shridhama ($strongCount/16)" to "श्रीधाम ($strongCount/16)"
                strongCount >= 14 -> "Shrivallabha ($strongCount/16)" to "श्रीवल्लभ ($strongCount/16)"
                strongCount >= 12 -> "Brahmaloka ($strongCount/16)" to "ब्रह्मलोक ($strongCount/16)"
                strongCount >= 10 -> "Devaloka ($strongCount/16)" to "देवलोक ($strongCount/16)"
                strongCount >= 8 -> "Paravata ($strongCount/16)" to "पारावत ($strongCount/16)"
                strongCount >= 6 -> "Simhasana ($strongCount/16)" to "सिंहासन ($strongCount/16)"
                strongCount >= 4 -> "Gopura ($strongCount/16)" to "गोपुर ($strongCount/16)"
                strongCount >= 3 -> "Uttama ($strongCount/16)" to "उत्तम ($strongCount/16)"
                strongCount >= 2 -> "Parijata ($strongCount/16)" to "पारिजात ($strongCount/16)"
                else -> "Samanya ($strongCount/16)" to "सामान्य ($strongCount/16)"
            }
            val isOdd = p.signIndex % 2 == 0
            val rawIdx = floor((p.degreeInSign / 30.0) * 60.0).toInt().coerceIn(0, 59)
            val d60Idx = if (isOdd) rawIdx else 59 - rawIdx
            val (deityName, isBen) = shashtyamshaTable[d60Idx]
            VimshopakaBalaEntry(
                planetId = p.id,
                nameEn = p.nameEn,
                nameHi = p.nameHi,
                shadvarga = weighted(wShad),
                saptavarga = weighted(wSapta),
                dashavarga = weighted(wDasha),
                shodashavarga = weighted(wShodasha),
                strongVargasCountD16 = strongCount,
                vargaDignityTitleEn = titleEn,
                vargaDignityTitleHi = titleHi,
                shashtyamshaNumber = d60Idx + 1,
                shashtyamshaDeityEn = deityName,
                shashtyamshaDeityHi = deityName,
                shashtyamshaIsBenefic = isBen
            )
        }
    }

    /** BPHS Ch. 26: Exact continuous Sphuta Graha Drishti (0..60 Virupas). */
    fun sphutaAspectVirupas(aspectingPlanetId: String, angleDeg: Double): Double {
        val a = AyanamshaAndSolvers.normalizeDegrees(angleDeg)
        val base = when {
            a < 30.0 -> 0.0
            a < 60.0 -> (a - 30.0) * 0.5
            a < 90.0 -> (a - 60.0) + 15.0
            a < 120.0 -> 45.0 - (a - 90.0) * 0.5
            a < 150.0 -> 30.0 - (a - 120.0)
            a < 180.0 -> (a - 150.0) * 2.0
            a < 300.0 -> (300.0 - a) * 0.5
            else -> 0.0
        }
        val special = when (aspectingPlanetId) {
            "mars" -> when {
                a in 90.0..120.0 -> 15.0 // completes 4th aspect to 60
                a in 210.0..240.0 -> 15.0 // boosts 8th aspect to 60
                else -> 0.0
            }
            "jupiter" -> when {
                a in 120.0..150.0 -> 30.0 // boosts 5th aspect to 60
                a in 240.0..270.0 -> 30.0 // boosts 9th aspect to 60
                else -> 0.0
            }
            "saturn" -> when {
                a in 60.0..90.0 -> 45.0 // boosts 3rd aspect to 60
                a in 270.0..300.0 -> 45.0 // boosts 10th aspect to 60
                else -> 0.0
            }
            else -> 0.0
        }
        return (base + special).coerceIn(0.0, 60.0)
    }

    fun computeSphutaDrishtiMatrix(
        planets: List<KundliPlanetEntry>,
        isMoonWaxing: Boolean
    ): List<SphutaDrishtiEntry> {
        val seven = planets.filter { it.id in sevenPlanets }
        val out = mutableListOf<SphutaDrishtiEntry>()
        for (src in seven) {
            val isBen = src.id in setOf("jupiter", "venus", "mercury") || (src.id == "moon" && isMoonWaxing)
            for (dst in seven) {
                if (src.id == dst.id) continue
                val angle = AyanamshaAndSolvers.normalizeDegrees(dst.longitude - src.longitude)
                val v = round(sphutaAspectVirupas(src.id, angle) * 10.0) / 10.0
                if (v >= 5.0) {
                    out += SphutaDrishtiEntry(src.id, dst.id, round(angle * 10.0) / 10.0, v, isBen)
                }
            }
        }
        return out
    }

    /**
     * BPHS Ch. 27: Complete 6-Part Shadbala (Sthana 5-part, exact Dig, Kala 6-part, Cheshta, Naisargika, Drik)
     * plus Ishta/Kashta Phala. Returns both backward-compatible `ShadbalaEntry` list and detailed breakdowns.
     */
    fun computeExactShadbala(
        planets: List<KundliPlanetEntry>,
        cusps: List<SripatiHouseCusp>,
        maitri: List<PanchadhaMaitriEntry>,
        solar: BphsCoreMathEngine.SolarBirthWindow,
        birthMs: Long,
        isMoonWaxing: Boolean,
        birthYear: Int,
        birthMonth: Int
    ): Pair<List<ShadbalaEntry>, List<DetailedShadbalaBreakdown>> {
        val sun = planets.first { it.id == "sun" }
        val moon = planets.first { it.id == "moon" }
        val seven = planets.filter { it.id in sevenPlanets }

        val ascLon = cusps[0].bhavaMadhyaLon
        val icLon = cusps[3].bhavaMadhyaLon
        val descLon = cusps[6].bhavaMadhyaLon
        val mcLon = cusps[9].bhavaMadhyaLon

        // Saptavarga divs for Saptavargaja Bala (BPHS Ch. 27)
        val saptaDivs = listOf(1, 2, 3, 7, 9, 12, 30)

        // Exact Natonnata fraction (0 at midnight, 1 at local midday)
        val dayDurMs = (solar.sunsetMs - solar.sunriseMs).coerceAtLeast(3_600_000L)
        val nightDurMs = (solar.nextSunriseMs - solar.sunsetMs).coerceAtLeast(3_600_000L)
        val solarNoonMs = solar.sunriseMs + dayDurMs / 2L
        val distFromNoonHours = abs(birthMs - solarNoonMs) / 3_600_000.0
        val natonnataDay = ((12.0 - distFromNoonHours.coerceIn(0.0, 12.0)) / 12.0) * 60.0
        val natonnataNight = 60.0 - natonnataDay

        // Paksha Bala: Moon-Sun angular separation / 3
        val moonSunArc = AyanamshaAndSolvers.normalizeDegrees(moon.longitude - sun.longitude)
        val pakshaShukla = (if (moonSunArc <= 180.0) moonSunArc else 360.0 - moonSunArc) / 3.0

        // Tribhaga Bala (1/3 of day or night)
        val tribhagaLord = if (solar.isDayBirth) {
            val part = (((birthMs - solar.sunriseMs).toDouble() / dayDurMs) * 3.0).toInt().coerceIn(0, 2)
            listOf("mercury", "sun", "saturn")[part]
        } else {
            val part = (((birthMs - solar.sunsetMs).toDouble() / nightDurMs) * 3.0).toInt().coerceIn(0, 2)
            listOf("moon", "venus", "mars")[part]
        }

        // Varsha (Abda), Masa, Vara, Hora Bala (15, 30, 45, 60 Virupas)
        val varaLord = weekdayLords[solar.vedicWeekday % 7]
        val hoursSinceSunrise = ((birthMs - solar.sunriseMs).coerceAtLeast(0L) / 3_600_000.0).toInt()
        val varaHoraStart = horaOrder.indexOf(varaLord).coerceAtLeast(0)
        val horaLord = horaOrder[(varaHoraStart + hoursSinceSunrise) % 7]
        val abdaLord = weekdayLords[((birthYear * 365 + birthYear / 4) % 7 + 7) % 7]
        val masaLord = weekdayLords[((birthYear * 12 + birthMonth) % 7 + 7) % 7]

        // Preliminary strength before planetary war (Yuddha) adjustment
        val breakdowns = mutableMapOf<String, DetailedShadbalaBreakdown>()

        seven.forEach { p ->
            // 1. Sthana Bala (5 sub-parts)
            val debilLon = (exaltDeg.getValue(p.id) + 180.0) % 360.0
            var distDeb = abs(p.longitude - debilLon)
            if (distDeb > 180.0) distDeb = 360.0 - distDeb
            val uchcha = (distDeb / 3.0).coerceIn(0.0, 60.0)

            var saptaBala = 0.0
            saptaDivs.forEach { div ->
                val vSign = KundliVargaAndStrengthEngine.vargaSign(p.longitude, div)
                val mt = moolatrikona[p.id]
                val pts = when {
                    div == 1 && mt != null && p.signIndex == mt.first && p.degreeInSign in mt.second..mt.third -> 45.0
                    vSign in (ownSigns[p.id] ?: emptySet()) -> 30.0
                    else -> when (BphsCoreMathEngine.compoundRelation(maitri, p.id, signLordIds[vSign])) {
                        CompoundFriendship.ADHI_MITRA -> 22.5
                        CompoundFriendship.MITRA -> 15.0
                        CompoundFriendship.SAMA -> 7.5
                        CompoundFriendship.SHATRU -> 3.75
                        CompoundFriendship.ADHI_SHATRU -> 1.875
                    }
                }
                saptaBala += pts
            }

            val isFemale = p.id in setOf("moon", "venus")
            val rashiEven = p.signIndex % 2 == 1
            val navEven = p.signD9 % 2 == 1
            val ojayugma = (if (isFemale == rashiEven) 15.0 else 0.0) + (if (isFemale == navEven) 15.0 else 0.0)

            val kendradi = when (p.houseD1) {
                1, 4, 7, 10 -> 60.0
                2, 5, 8, 11 -> 30.0
                else -> 15.0
            }

            val decan = floor(p.degreeInSign / 10.0).toInt().coerceIn(0, 2)
            val drekkana = when {
                p.id in setOf("sun", "mars", "jupiter") && decan == 0 -> 15.0
                p.id in setOf("saturn", "mercury") && decan == 1 -> 15.0
                p.id in setOf("moon", "venus") && decan == 2 -> 15.0
                else -> 0.0
            }
            val sthanaTotal = uchcha + saptaBala + ojayugma + kendradi + drekkana

            // 2. Dig Bala (exact arc from Directional Zero point / 3)
            val digZeroLon = when (p.id) {
                "sun", "mars" -> icLon
                "moon", "venus" -> mcLon
                "mercury", "jupiter" -> descLon
                else -> ascLon // Saturn zero at Ascendant, peak at Descendant
            }
            var digArc = abs(p.longitude - digZeroLon)
            if (digArc > 180.0) digArc = 360.0 - digArc
            val digBala = (digArc / 3.0).coerceIn(0.0, 60.0)

            // 3. Kala Bala (6 sub-parts)
            val natonnata = when (p.id) {
                "mercury" -> 60.0
                "sun", "jupiter", "venus" -> natonnataDay
                else -> natonnataNight
            }
            val isBenefic = p.id in setOf("jupiter", "venus", "mercury") || (p.id == "moon" && isMoonWaxing)
            val paksha = if (p.id == "moon") pakshaShukla * 2.0 else if (isBenefic) pakshaShukla else (60.0 - pakshaShukla)
            val tribhaga = if (p.id == "jupiter" || p.id == tribhagaLord) 60.0 else 0.0
            val vmdh = (if (p.id == abdaLord) 15.0 else 0.0) +
                (if (p.id == masaLord) 30.0 else 0.0) +
                (if (p.id == varaLord) 45.0 else 0.0) +
                (if (p.id == horaLord) 60.0 else 0.0)

            // Ayana Bala from tropical declination: decl ≈ 23.44° * sin(tropicalLon)
            val tropApproxRad = ((p.longitude + 24.0) % 360.0) * PI / 180.0
            val declDeg = 23.44 * sin(tropApproxRad)
            val ayana = when (p.id) {
                "sun", "mars", "jupiter", "venus" -> ((24.0 + declDeg) / 48.0 * 60.0).coerceIn(0.0, 60.0)
                "moon", "saturn" -> ((24.0 - declDeg) / 48.0 * 60.0).coerceIn(0.0, 60.0)
                else -> ((24.0 + abs(declDeg)) / 48.0 * 60.0).coerceIn(0.0, 60.0) // Mercury
            }
            val kalaTotal = natonnata + paksha + tribhaga + vmdh + ayana

            // 4. Cheshta Bala (BPHS Ch. 27: Sun = Ayana, Moon = Paksha, Tara Grahas = elongation/retrograde motional strength)
            val cheshta = when (p.id) {
                "sun" -> ayana
                "moon" -> pakshaShukla
                else -> {
                    var elong = abs(p.longitude - sun.longitude)
                    if (elong > 180.0) elong = 360.0 - elong
                    when {
                        p.isRetrograde -> (45.0 + (elong / 180.0) * 15.0).coerceIn(45.0, 60.0)
                        p.id in setOf("mercury", "venus") -> (25.0 + (elong / 48.0).coerceAtMost(1.0) * 25.0)
                        else -> (15.0 + (elong / 180.0) * 35.0).coerceIn(15.0, 50.0)
                    }
                }
            }

            // 5. Naisargika Bala
            val nais = naisargikaBala.getValue(p.id)

            // 6. Drik Bala: (Benefic Sphuta Drishti - Malefic Sphuta Drishti) / 4
            var drikSum = 0.0
            seven.forEach { other ->
                if (other.id != p.id) {
                    val angle = AyanamshaAndSolvers.normalizeDegrees(p.longitude - other.longitude)
                    val asp = sphutaAspectVirupas(other.id, angle)
                    val otherBen = other.id in setOf("jupiter", "venus", "mercury") || (other.id == "moon" && isMoonWaxing)
                    drikSum += if (otherBen) asp * 0.25 else -asp * 0.25
                }
            }
            val drik = drikSum.coerceIn(-45.0, 60.0)

            val ishta = sqrt((uchcha * cheshta).coerceAtLeast(0.0))
            val kashta = sqrt(((60.0 - uchcha) * (60.0 - cheshta)).coerceAtLeast(0.0))
            val totalV = sthanaTotal + digBala + kalaTotal + cheshta + nais + drik
            val totalR = totalV / 60.0
            val req = requiredRupas.getValue(p.id)

            breakdowns[p.id] = DetailedShadbalaBreakdown(
                planetId = p.id,
                uchchaBala = r1(uchcha),
                saptavargajaBala = r1(saptaBala),
                ojayugmaBala = r1(ojayugma),
                kendradiBala = r1(kendradi),
                drekkanaBala = r1(drekkana),
                sthanaTotal = r1(sthanaTotal),
                digBala = r1(digBala),
                natonnataBala = r1(natonnata),
                pakshaBala = r1(paksha),
                tribhagaBala = r1(tribhaga),
                varshaMasaDinaHoraBala = r1(vmdh),
                ayanaBala = r1(ayana),
                yuddhaBala = 0.0,
                kalaTotal = r1(kalaTotal),
                cheshtaBala = r1(cheshta),
                naisargikaBala = r1(nais),
                drikBala = r1(drik),
                totalVirupas = r1(totalV),
                totalRupas = r2(totalR),
                requiredRupas = req,
                ratioToRequired = r2(totalR / req),
                ishtaPhala = r1(ishta),
                kashtaPhala = r1(kashta)
            )
        }

        // Planetary War (Graha Yuddha) adjustment for Mars..Saturn within 1°
        val taraIds = listOf("mars", "mercury", "jupiter", "venus", "saturn")
        val taraPlanets = seven.filter { it.id in taraIds }
        for (i in taraPlanets.indices) {
            for (j in i + 1 until taraPlanets.size) {
                val a = taraPlanets[i]; val b = taraPlanets[j]
                var diff = abs(a.longitude - b.longitude)
                if (diff > 180.0) diff = 360.0 - diff
                if (diff <= 1.0) {
                    val ba = breakdowns.getValue(a.id); val bb = breakdowns.getValue(b.id)
                    val delta = abs(ba.sthanaTotal + ba.digBala + ba.kalaTotal - (bb.sthanaTotal + bb.digBala + bb.kalaTotal)) / 2.0
                    val winnerId = if (a.longitude < b.longitude) a.id else b.id
                    val loserId = if (winnerId == a.id) b.id else a.id
                    val win = breakdowns.getValue(winnerId); val lose = breakdowns.getValue(loserId)
                    val wNewV = win.totalVirupas + delta
                    val lNewV = (lose.totalVirupas - delta).coerceAtLeast(60.0)
                    breakdowns[winnerId] = win.copy(yuddhaBala = r1(delta), kalaTotal = r1(win.kalaTotal + delta), totalVirupas = r1(wNewV), totalRupas = r2(wNewV / 60.0), ratioToRequired = r2((wNewV / 60.0) / win.requiredRupas))
                    breakdowns[loserId] = lose.copy(yuddhaBala = r1(-delta), kalaTotal = r1(lose.kalaTotal - delta), totalVirupas = r1(lNewV), totalRupas = r2(lNewV / 60.0), ratioToRequired = r2((lNewV / 60.0) / lose.requiredRupas))
                }
            }
        }

        val orderedBreakdowns = seven.map { breakdowns.getValue(it.id) }
        val rankMap = orderedBreakdowns.sortedByDescending { it.totalVirupas }.mapIndexed { idx, b -> b.planetId to (idx + 1) }.toMap()
        val summaries = seven.map { p ->
            val b = breakdowns.getValue(p.id)
            ShadbalaEntry(
                planetId = p.id, nameEn = p.nameEn, nameHi = p.nameHi,
                sthanaBala = b.sthanaTotal, digBala = b.digBala, kalaBala = b.kalaTotal,
                cheshtaBala = b.cheshtaBala, naisargikaBala = b.naisargikaBala, drikBala = b.drikBala,
                totalVirupas = b.totalVirupas, totalRupas = b.totalRupas, requiredRupas = b.requiredRupas,
                isStrong = b.totalRupas >= b.requiredRupas, uchchaBala = b.uchchaBala,
                ishtaPhala = b.ishtaPhala, kashtaPhala = b.kashtaPhala,
                rank = rankMap[p.id] ?: 1
            )
        }
        return summaries to orderedBreakdowns
    }

    /** BPHS Ch. 27-28: Exact Sripati Bhava Bala (Bhavadhipati + Bhava Dig + Sphuta Bhava Drishti). */
    fun computeExactBhavaBala(
        cusps: List<SripatiHouseCusp>,
        housesD1: List<KundliHouseEntry>,
        shadbala: List<ShadbalaEntry>,
        planets: List<KundliPlanetEntry>,
        isMoonWaxing: Boolean
    ): List<BhavaBalaEntry> {
        val sbMap = shadbala.associateBy { it.planetId }
        val seven = planets.filter { it.id in sevenPlanets }

        fun peakHouse(signIdx: Int, degInSign: Double): Int = when (signIdx) {
            2, 5, 6, 10 -> 1 // Nara (Human) signs -> 1st house
            3, 11 -> 4       // Jala (Watery) -> 4th house
            7 -> 7           // Keeta (Insect) -> 7th house
            0, 1, 4 -> 10    // Chatushpada -> 10th house
            8 -> if (degInSign < 15.0) 1 else 10
            9 -> if (degInSign < 15.0) 10 else 4
            else -> 1
        }

        val raw = housesD1.mapIndexed { idx, h ->
            val cusp = cusps.getOrNull(idx)
            val cuspLon = cusp?.bhavaMadhyaLon ?: (h.signIndex * 30.0 + 15.0)
            val signIdx = cusp?.signIndex ?: h.signIndex
            val degInSign = cuspLon % 30.0
            val lordId = signLordIds[signIdx]
            val adhipati = sbMap[lordId]?.totalVirupas ?: 300.0
            val peak = peakHouse(signIdx, degInSign)
            val sep = minOf(abs(h.houseNumber - peak), 12 - abs(h.houseNumber - peak))
            val dig = (1.0 - sep / 6.0) * 60.0

            var drishti = 0.0
            seven.forEach { p ->
                val angle = AyanamshaAndSolvers.normalizeDegrees(cuspLon - p.longitude)
                val asp = sphutaAspectVirupas(p.id, angle)
                val isBen = p.id in setOf("jupiter", "venus", "mercury") || (p.id == "moon" && isMoonWaxing)
                val factor = if (p.id == "jupiter" || p.id == "mercury") 1.0 else 0.25
                drishti += if (isBen) asp * factor else -asp * 0.25
            }
            val totalV = adhipati + dig + drishti
            BhavaBalaEntry(
                houseNumber = h.houseNumber,
                signIndex = signIdx,
                signLord = h.lordEn,
                bhavadhipatiBala = r1(adhipati),
                bhavaDigBala = r1(dig),
                bhavaDrishtiBala = r1(drishti),
                totalVirupas = r1(totalV),
                totalRupas = r2(totalV / 60.0),
                rank = 1
            )
        }
        val ranks = raw.sortedByDescending { it.totalVirupas }.mapIndexed { i, b -> b.houseNumber to (i + 1) }.toMap()
        return raw.map { it.copy(rank = ranks[it.houseNumber] ?: 1) }
    }

    /** BPHS Ch. 31: Argala (2nd, 4th, 11th + 5th) and Virodhargala (12th, 10th, 3rd + 9th) for all 12 houses. */
    fun computeArgalaMatrix(
        planets: List<KundliPlanetEntry>,
        isMoonWaxing: Boolean
    ): List<HouseArgalaSummary> {
        val byHouse = (1..12).associateWith { h -> planets.filter { it.houseD1 == h } }
        fun isBen(id: String) = id in setOf("jupiter", "venus", "mercury") || (id == "moon" && isMoonWaxing)

        return (1..12).map { h ->
            fun hOff(offset: Int) = ((h - 1 + offset) % 12) + 1
            val primaryHouses = listOf(hOff(1), hOff(3), hOff(10)) // 2nd, 4th, 11th
            val virodhaHouses = listOf(hOff(11), hOff(9), hOff(2)) // 12th, 10th, 3rd
            val secHouse = hOff(4) // 5th
            val secVirHouse = hOff(8) // 9th

            val primPlanets = primaryHouses.flatMap { byHouse[it].orEmpty() }
            val virPlanets = virodhaHouses.flatMap { byHouse[it].orEmpty() }
            val secPlanets = byHouse[secHouse].orEmpty()
            val secVirPlanets = byHouse[secVirHouse].orEmpty()

            val activePrim = primPlanets.size > virPlanets.size
            val benCount = primPlanets.count { isBen(it.id) }
            val malCount = primPlanets.size - benCount

            val (statusEn, statusHi, isUnobBen) = when {
                primPlanets.isEmpty() -> Triple("No Primary Argala", "प्रमुख अर्गला अनुपस्थित", false)
                !activePrim -> Triple("Obstructed by Virodhargala (${virPlanets.size} vs ${primPlanets.size})", "विरोधार्गला से अवरुद्ध (${virPlanets.size} विरुद्ध ${primPlanets.size})", false)
                benCount >= malCount -> Triple("Unobstructed Shubha Argala (Benefic Support)", "अबाधित शुभ अर्गला (सकारात्मक सहयोग)", true)
                else -> Triple("Unobstructed Papa Argala (Intense Karmic Drive)", "अबाधित पाप अर्गला (संघर्ष व तीव्र प्रयास)", false)
            }
            HouseArgalaSummary(
                houseNumber = h,
                primaryArgalaHouses = primaryHouses,
                primaryArgalaPlanets = primPlanets.map { it.id },
                virodhaArgalaPlanets = virPlanets.map { it.id },
                secondaryArgalaPlanets = secPlanets.map { it.id },
                secondaryVirodhaPlanets = secVirPlanets.map { it.id },
                netStatusEn = statusEn,
                netStatusHi = statusHi,
                isUnobstructedBenefic = isUnobBen
            )
        }
    }

    /**
     * BPHS Ch. 45: All 5 Planetary Avastha Systems:
     * 1. Baladi (5 age states)  2. Jagradadi (3 consciousness states)  3. Deeptadi (9 dignity states)
     * 4. Lajjitadi (6 relational states)  5. Sayanadi (12 states via exact Parashari formula + Cheshta/Drishti/Vicheshta).
     */
    fun computePlanetaryAvasthas(
        planets: List<KundliPlanetEntry>,
        maitri: List<PanchadhaMaitriEntry>,
        lagnaSignIndex: Int,
        moonNakshatra: Int,
        ishtakalaGhatis: Double
    ): List<PlanetAvasthaEntry> {
        val sayanadiNames = listOf(
            Triple("Sayana (Resting)", "शयन अवस्था", "Quiet, slow or inward results; needs conscious effort" to "मंद व अंतर्मुखी फल; सचेत प्रयास आवश्यक"),
            Triple("Upavesana (Sitting)", "उपवेशन अवस्था", "Steady endurance, grounded focus, patient progress" to "स्थिरता, धैर्य एवं क्रमिक प्रगति"),
            Triple("Netrapani (Eyes/Hands)", "नेत्रपाणि अवस्था", "Alertness, practical care; guard eyes & diplomacy" to "सतर्कता व व्यवहारकुशलता; नेत्र व स्वास्थ्य का ध्यान"),
            Triple("Prakasha (Shining)", "प्रकाशन अवस्था", "Radiant fame, virtue, charity & elevated wisdom" to "यश, तेज, दानशीलता एवं उच्च ज्ञान"),
            Triple("Gamana (Moving)", "गमन अवस्था", "Travel, initiative, enterprise & dynamic growth" to "यात्रा, उद्यम एवं गतिशील उन्नति"),
            Triple("Agamana (Returning)", "आगमन अवस्था", "Honors, attainment of status & fruitful returns" to "सम्मान, पद-प्राप्ति एवं शुभ परिणाम"),
            Triple("Sabha (In Assembly)", "सभा अवस्था", "Eloquence, leadership, respect in assemblies & wealth" to "वाक्पटुता, नेतृत्व, सभा में सम्मान व समृद्धि"),
            Triple("Agama (Arriving)", "आगम अवस्था", "Resource gains, learning & support from elders" to "धन-लाभ, विद्या एवं बड़ों का आशीर्वाद"),
            Triple("Bhojana (Dining)", "भोजन अवस्था", "Comforts & enjoyment; avoid excess or distraction" to "सुख-भोग; अति-आसक्ति से संयम रखें"),
            Triple("Nrityalipsa (Dancing)", "नृत्यलिप्सा अवस्था", "Artistic talent, joy, honors & creative mastery" to "कला-कौशल, आनंद, सम्मान व रचनात्मक सिद्धि"),
            Triple("Kautuka (Eager)", "कौतुक अवस्था", "Curiosity, royal favor, learning & prosperity" to "जिज्ञासा, राजकीय सम्मान, विद्या व समृद्धि"),
            Triple("Nidra (Sleeping)", "निद्रा अवस्था", "Hidden potential; benefits from spiritual discipline" to "सुप्त क्षमता; साधना व अनुशासन से जागृति")
        )
        val planetOrderIdx = mapOf("sun" to 1, "moon" to 2, "mars" to 3, "mercury" to 4, "jupiter" to 5, "venus" to 6, "saturn" to 7, "rahu" to 8, "ketu" to 9)
        val ghatiInt = floor(ishtakalaGhatis).toInt().coerceAtLeast(1)
        val sun = planets.first { it.id == "sun" }
        val malefics = setOf("sun", "mars", "saturn", "rahu", "ketu")
        val benefics = setOf("jupiter", "venus", "mercury")

        return planets.map { p ->
            // 1. Baladi (5 states of 6° each, reversed in even signs)
            val isOdd = p.signIndex % 2 == 0
            val rawSeg = floor(p.degreeInSign / 6.0).toInt().coerceIn(0, 4)
            val baladiIdx = if (isOdd) rawSeg else 4 - rawSeg
            val (balEn, balHi, balPct) = when (baladiIdx) {
                0 -> Triple("Bala (Infant)", "बाल अवस्था", 25)
                1 -> Triple("Kumara (Youth)", "कुमार अवस्था", 50)
                2 -> Triple("Yuva (Prime)", "युवा अवस्था", 100)
                3 -> Triple("Vriddha (Aged)", "वृद्ध अवस्था", 15)
                else -> Triple("Mrita (Dormant)", "मृत अवस्था", 5)
            }

            // 2. Jagradadi (3 states)
            val lord = signLordIds[p.signIndex]
            val rel = if (p.id in sevenPlanets) BphsCoreMathEngine.compoundRelation(maitri, p.id, lord) else CompoundFriendship.SAMA
            val (jagEn, jagHi) = when {
                p.isExaltedOrOwn -> "Jagrata (Awake · Full)" to "जाग्रत (पूर्ण फल)"
                rel == CompoundFriendship.ADHI_MITRA || rel == CompoundFriendship.MITRA || rel == CompoundFriendship.SAMA ->
                    "Swapna (Dreaming · Medium)" to "स्वप्न (मध्यम फल)"
                else -> "Sushupta (Asleep · Minimal)" to "सुषुप्त (न्यून फल)"
            }

            // 3. Deeptadi (9 states)
            val coMalefics = planets.any { it.id != p.id && it.houseD1 == p.houseD1 && it.id in malefics }
            val (deepEn, deepHi) = when {
                p.dignityEn == "Exalted" -> "Deepta (Blazing)" to "दीप्त (उच्च)"
                p.dignityEn == "Own Sign" -> "Swastha (Content)" to "स्वस्थ (स्वराशि)"
                p.isCombust -> "Kopita / Vikala (Combust)" to "कोपित / विकल (अस्त)"
                p.dignityEn == "Debilitated" -> "Khala / Duhkhita (Debilitated)" to "खल / दुःखित (नीच)"
                rel == CompoundFriendship.ADHI_MITRA -> "Pramudita (Delighted)" to "प्रमुदित (अधिमित्र)"
                rel == CompoundFriendship.MITRA -> "Shanta (Peaceful)" to "शान्त (मित्र)"
                rel == CompoundFriendship.SAMA -> "Deena (Humble)" to "दीन (सम)"
                coMalefics -> "Vikala (Afflicted)" to "विकल (पापयुत)"
                else -> "Duhkhita (Strained)" to "दुःखित (शत्रुराशि)"
            }

            // 4. Lajjitadi (6 relational states - BPHS Ch. 45)
            val coBenefics = planets.any { it.id != p.id && it.houseD1 == p.houseD1 && it.id in benefics }
            val (lajEn, lajHi) = when {
                p.houseD1 == 5 && coMalefics -> "Lajjita (Ashamed)" to "लज्जित"
                p.isExaltedOrOwn -> "Garvita (Proud / Strong)" to "गर्वित (बलवान)"
                p.id != "sun" && p.houseD1 == sun.houseD1 && coMalefics -> "Kshobhita (Agitated)" to "क्षोभित"
                rel == CompoundFriendship.SHATRU || rel == CompoundFriendship.ADHI_SHATRU -> "Kshudhita (Hungry)" to "क्षुधित"
                p.signIndex in setOf(3, 7, 11) && coMalefics && !coBenefics -> "Trishita (Thirsty)" to "तृषित"
                coBenefics || rel == CompoundFriendship.ADHI_MITRA || rel == CompoundFriendship.MITRA -> "Mudita (Delighted)" to "मुदित"
                else -> "Sama (Balanced)" to "संतुलित"
            }

            // 5. Sayanadi (12 states — BPHS Ch. 45 mathematical formula)
            val cNak = p.nakshatraNumber
            val pIdx = planetOrderIdx[p.id] ?: 1
            val navCount = floor((p.degreeInSign / 30.0) * 9.0).toInt() + 1
            val rawVal = (cNak * pIdx * navCount) + moonNakshatra + ghatiInt + (lagnaSignIndex + 1)
            val sayIdx = ((rawVal - 1) % 12 + 12) % 12 // 0..11
            val saySpec = sayanadiNames[sayIdx]

            // Sub-activity (Drishti / Cheshta / Vicheshta)
            val subRem = ((sayIdx + 1) * (sayIdx + 1) + pIdx) % 3
            val (actEn, actHi) = when (subRem) {
                1 -> "Drishti (Medium)" to "दृष्टि (मध्यम)"
                2 -> "Cheshta (Full Active)" to "चेष्टा (पूर्ण सक्रिय)"
                else -> "Vicheshta (Subtle)" to "विचेष्टा (सूक्ष्म)"
            }

            PlanetAvasthaEntry(
                planetId = p.id, nameEn = p.nameEn, nameHi = p.nameHi,
                baladiEn = balEn, baladiHi = balHi, baladiStrengthPct = balPct,
                jagradadiEn = jagEn, jagradadiHi = jagHi,
                deeptadiEn = deepEn, deeptadiHi = deepHi,
                lajjitadiEn = lajEn, lajjitadiHi = lajHi,
                sayanadiIndex = sayIdx + 1,
                sayanadiEn = saySpec.first, sayanadiHi = saySpec.second,
                sayanadiActivityEn = actEn, sayanadiActivityHi = actHi,
                sayanadiEffectEn = saySpec.third.first, sayanadiEffectHi = saySpec.third.second
            )
        }
    }

    /**
     * BPHS Ch. 66–72: Lagna Bhinnashtakavarga + Per-Planet Trikona/Ekadhipatya Shodhana
     * + Rashi Gunaka Pinda + Graha Gunaka Pinda + Shodhya Pinda + Ch. 72 Life-Phase SAV.
     */
    fun computeAshtakavargaExtended(
        planets: List<KundliPlanetEntry>,
        lagnaSignIndex: Int,
        baseTable: AshtakavargaTable
    ): AshtakavargaExtendedReport {
        // BPHS Ch. 66: Lagna Ashtakavarga contributors
        val pos = mutableMapOf("lagna" to lagnaSignIndex)
        planets.forEach { pos[it.id] = it.signIndex }
        val lagnaRules = mapOf(
            "sun" to intArrayOf(3, 4, 6, 10, 11, 12),
            "moon" to intArrayOf(3, 6, 10, 11, 12),
            "mars" to intArrayOf(1, 3, 6, 10, 11),
            "mercury" to intArrayOf(1, 2, 4, 6, 8, 10, 11),
            "jupiter" to intArrayOf(1, 2, 4, 5, 6, 7, 9, 10, 11),
            "venus" to intArrayOf(1, 2, 3, 4, 5, 8, 9),
            "saturn" to intArrayOf(1, 3, 4, 6, 10, 11),
            "lagna" to intArrayOf(3, 6, 10, 11)
        )
        val lagnaBav = IntArray(12)
        lagnaRules.forEach { (src, houses) ->
            val base = pos[src] ?: 0
            houses.forEach { h -> lagnaBav[(base + h - 1) % 12]++ }
        }

        // BPHS Ch. 69: Rashi Gunakas (Aries..Pisces) & Graha Gunakas
        val rashiGunaka = intArrayOf(7, 10, 8, 4, 10, 5, 7, 8, 9, 5, 11, 12)
        val grahaGunaka = mapOf(
            "sun" to 5, "moon" to 5, "mars" to 8,
            "mercury" to 5, "jupiter" to 10, "venus" to 7, "saturn" to 5
        )
        val dualPairs = listOf(0 to 7, 1 to 6, 2 to 5, 8 to 11, 9 to 10)
        val occupiedSigns = planets.filter { it.id in sevenPlanets }.map { it.signIndex }.toSet()

        val pindas = planets.filter { it.id in sevenPlanets }.map { p ->
            val bav = baseTable.bhinnashtakavarga[p.id] ?: List(12) { 0 }
            val tri = bav.toIntArray()
            for (t in 0 until 4) {
                val m = minOf(tri[t], tri[t + 4], tri[t + 8])
                tri[t] -= m; tri[t + 4] -= m; tri[t + 8] -= m
            }
            val eka = tri.clone()
            dualPairs.forEach { (a, b) ->
                val aOcc = a in occupiedSigns
                val bOcc = b in occupiedSigns
                when {
                    eka[a] == 0 || eka[b] == 0 -> Unit
                    aOcc && bOcc -> Unit // Both occupied: no reduction (BPHS Ch. 68)
                    !aOcc && !bOcc -> {
                        val m = minOf(eka[a], eka[b])
                        if (eka[a] == eka[b]) { eka[a] = 0; eka[b] = 0 } else { eka[a] = m; eka[b] = m }
                    }
                    aOcc && !bOcc -> {
                        if (eka[b] > eka[a]) eka[b] = eka[a] else eka[b] = 0
                    }
                    !aOcc && bOcc -> {
                        if (eka[a] > eka[b]) eka[a] = eka[b] else eka[a] = 0
                    }
                }
            }
            var rPinda = 0
            for (s in 0 until 12) rPinda += eka[s] * rashiGunaka[s]
            var gPinda = 0
            planets.filter { it.id in sevenPlanets }.forEach { occ ->
                gPinda += eka[occ.signIndex] * (grahaGunaka[occ.id] ?: 5)
            }
            val shodhya = rPinda + gPinda
            val ayurRef = r1((shodhya * 7.0) / 27.0 / 3.0)
            AshtakavargaPindaEntry(
                planetId = p.id, nameEn = p.nameEn, nameHi = p.nameHi,
                totalBindus = bav.sum(),
                trikonaShodhita = tri.toList(),
                ekadhipatyaShodhita = eka.toList(),
                rashiPinda = rPinda,
                grahaPinda = gPinda,
                shodhyaPinda = shodhya,
                ayurdayaYearsRef = ayurRef
            )
        }

        // BPHS Ch. 72: 3 Life-Phase SAV totals (Pisces-Aries-Taurus-Gemini, Cancer-Leo-Virgo-Libra, Scorpio-Sag-Cap-Aq)
        val sav = baseTable.sarvashtakavarga
        val part1 = sav[11] + sav[0] + sav[1] + sav[2]
        val part2 = sav[3] + sav[4] + sav[5] + sav[6]
        val part3 = sav[7] + sav[8] + sav[9] + sav[10]
        val (strongEn, strongHi) = when {
            part1 >= part2 && part1 >= part3 -> "Youth & Early Life ($part1 bindus)" to "बाल्य एवं युवावस्था ($part1 बिन्दु)"
            part2 >= part1 && part2 >= part3 -> "Mid-Life & Prime Career ($part2 bindus)" to "मध्य आयु एवं कर्मकाल ($part2 बिन्दु)"
            else -> "Later Life & Maturity ($part3 bindus)" to "उत्तरार्ध एवं परिपक्व आयु ($part3 बिन्दु)"
        }

        return AshtakavargaExtendedReport(
            lagnaBhinnashtakavarga = lagnaBav.toList(),
            planetPindas = pindas,
            firstLifePartSav = part1,
            secondLifePartSav = part2,
            thirdLifePartSav = part3,
            strongestLifePhaseEn = strongEn,
            strongestLifePhaseHi = strongHi
        )
    }

    private fun r1(v: Double): Double = round(v * 10.0) / 10.0
    private fun r2(v: Double): Double = round(v * 100.0) / 100.0
}
