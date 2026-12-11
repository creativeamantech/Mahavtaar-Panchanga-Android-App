package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.BphsCalculationConfig
import com.mahavtaar.panchanga.domain.model.BphsGulikaMode
import com.mahavtaar.panchanga.domain.model.BphsHouseSystem
import com.mahavtaar.panchanga.domain.model.CompoundFriendship
import com.mahavtaar.panchanga.domain.model.CoordinateSelection
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.NishekaLagnaInfo
import com.mahavtaar.panchanga.domain.model.PanchadhaMaitriEntry
import com.mahavtaar.panchanga.domain.model.PlanetClassicalProfile
import com.mahavtaar.panchanga.domain.model.SpecialLagnaEntry
import com.mahavtaar.panchanga.domain.model.SripatiHouseCusp
import com.mahavtaar.panchanga.domain.model.UpagrahaEntry
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.Direction
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.searchRiseSet
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.tan

/**
 * Phase 1A BPHS Mathematical Bedrock (Ch. 3–5):
 * - Exact Tropical/Sidereal Ascendant & Midheaven (MC)
 * - Sripati Bhava Chalit cusps (12 Bhava Madhyas & Sandhis)
 * - Panchadha Maitri (5-fold Natural + Temporary compound friendship) & Classical Planet Profiles
 * - All 11 Upagrahas & Aprakasha Grahas (Dhooma..Upaketu + Gulika, Mandi, Kala, Mrityu, Ardhaprahara, Yamaghantaka)
 * - 7 Special Ascendants (Bhava, Hora, Ghatika, Varnada, Pranapada, Sri, Indu)
 * - Nisheka Lagna (BPHS Ch. 4 Slokas 25-30)
 */
object BphsCoreMathEngine {

    val sevenPlanets = listOf("sun", "moon", "mars", "mercury", "jupiter", "venus", "saturn")
    val signLordIds = listOf(
        "mars", "venus", "mercury", "moon", "sun", "mercury",
        "venus", "mars", "jupiter", "saturn", "saturn", "jupiter"
    )

    // BPHS Ch. 3 Natural Relationships (Naisargika Maitri)
    private val naturalFriends = mapOf(
        "sun" to setOf("moon", "mars", "jupiter"),
        "moon" to setOf("sun", "mercury"),
        "mars" to setOf("sun", "moon", "jupiter"),
        "mercury" to setOf("sun", "venus"),
        "jupiter" to setOf("sun", "moon", "mars"),
        "venus" to setOf("mercury", "saturn"),
        "saturn" to setOf("mercury", "venus")
    )
    private val naturalEnemies = mapOf(
        "sun" to setOf("venus", "saturn"),
        "moon" to emptySet(),
        "mars" to setOf("mercury"),
        "mercury" to setOf("moon"),
        "jupiter" to setOf("mercury", "venus"),
        "venus" to setOf("sun", "moon"),
        "saturn" to setOf("sun", "moon", "mars")
    )

    data class SolarBirthWindow(
        val sunriseMs: Long,
        val sunsetMs: Long,
        val nextSunriseMs: Long,
        val isDayBirth: Boolean,
        val vedicWeekday: Int, // 0=Sun .. 6=Sat (sunrise-to-sunrise)
        val sunriseSunSiderealLon: Double,
        val ishtakalaGhatis: Double
    )

    fun resolveSolarBirthWindow(
        birthMs: Long,
        lat: Double,
        lon: Double,
        ayanamsha: CoordinateSelection,
        fallbackWeekday: Int
    ): SolarBirthWindow {
        val observer = Observer(lat, lon, 0.0)
        val tBirth = Time.fromMillisecondsSince1970(birthMs)
        val tMinus24 = Time.fromMillisecondsSince1970(birthMs - 24L * 3_600_000L)

        // Find sunrise immediately preceding or at birth
        val rise1 = runCatching { searchRiseSet(Body.Sun, observer, Direction.Rise, tMinus24, 2.0) }.getOrNull()
        val rise2 = rise1?.let {
            runCatching { searchRiseSet(Body.Sun, observer, Direction.Rise, Time.fromMillisecondsSince1970(it.toMillisecondsSince1970() + 12L * 3_600_000L), 2.0) }.getOrNull()
        }
        val sunriseMs = when {
            rise2 != null && rise2.toMillisecondsSince1970() <= birthMs -> rise2.toMillisecondsSince1970()
            rise1 != null && rise1.toMillisecondsSince1970() <= birthMs -> rise1.toMillisecondsSince1970()
            else -> birthMs - 6L * 3_600_000L
        }
        val sunsetMs = runCatching {
            searchRiseSet(Body.Sun, observer, Direction.Set, Time.fromMillisecondsSince1970(sunriseMs + 60_000L), 1.5)
        }.getOrNull()?.toMillisecondsSince1970() ?: (sunriseMs + 12L * 3_600_000L)
        val nextSunriseMs = runCatching {
            searchRiseSet(Body.Sun, observer, Direction.Rise, Time.fromMillisecondsSince1970(sunsetMs + 60_000L), 1.5)
        }.getOrNull()?.toMillisecondsSince1970() ?: (sunriseMs + 24L * 3_600_000L)

        val isDay = birthMs in sunriseMs until sunsetMs
        val elapsedHours = ((birthMs - sunriseMs).coerceAtLeast(0L)) / 3_600_000.0
        val ishtakalaGhatis = elapsedHours * 2.5
        val sunriseSunLon = AyanamshaAndSolvers.getBodySiderealLongitude("sun", Time.fromMillisecondsSince1970(sunriseMs), ayanamsha)

        // Vedic weekday runs sunrise to sunrise (if birth before today's civil sunrise, previous day's weekday)
        val sunriseDiffHours = (birthMs - sunriseMs) / 3_600_000.0
        val vedicWeekday = if (sunriseDiffHours > 18.0 && !isDay) {
            (fallbackWeekday + 6) % 7
        } else {
            fallbackWeekday
        }

        return SolarBirthWindow(
            sunriseMs = sunriseMs,
            sunsetMs = sunsetMs,
            nextSunriseMs = nextSunriseMs,
            isDayBirth = isDay,
            vedicWeekday = vedicWeekday,
            sunriseSunSiderealLon = sunriseSunLon,
            ishtakalaGhatis = ishtakalaGhatis
        )
    }

    /** Exact Tropical Ascendant, Tropical Midheaven (MC), and LST in degrees. */
    fun calculateAscMcLst(t: Time, lat: Double, lon: Double): Triple<Double, Double, Double> {
        val d = t.ut
        val centuries = d / 36525.0
        val gmstDeg = AyanamshaAndSolvers.normalizeDegrees(
            280.46061837 + 360.98564736629 * d + 0.000387933 * centuries * centuries -
                (centuries * centuries * centuries) / 38710000.0
        )
        val lstDeg = AyanamshaAndSolvers.normalizeDegrees(gmstDeg + lon)
        val lstRad = lstDeg * PI / 180.0
        val epsDeg = 23.43929111 - ((46.815 + (0.00059 - 0.001813 * centuries) * centuries) * centuries) / 3600.0
        val epsRad = epsDeg * PI / 180.0
        val latRad = lat * PI / 180.0

        val ascRad = atan2(cos(lstRad), -(sin(lstRad) * cos(epsRad) + tan(latRad) * sin(epsRad)))
        val tropAsc = AyanamshaAndSolvers.normalizeDegrees(ascRad * 180.0 / PI)

        // Midheaven (10th cusp / Dashama Madhya): tan(MC) = tan(RAMC) / cos(eps)
        var mcRad = atan2(sin(lstRad), cos(lstRad) * cos(epsRad))
        if (mcRad < 0.0) mcRad += 2.0 * PI
        val tropMc = AyanamshaAndSolvers.normalizeDegrees(mcRad * 180.0 / PI)

        return Triple(tropAsc, tropMc, lstDeg)
    }

    fun calculateSiderealAscendant(t: Time, lat: Double, lon: Double, ayanamsha: CoordinateSelection): Double {
        val (tropAsc, _, _) = calculateAscMcLst(t, lat, lon)
        val ayan = AyanamshaAndSolvers.calculateAyanamsha(t, ayanamsha)
        return AyanamshaAndSolvers.normalizeDegrees(tropAsc - ayan)
    }

    /**
     * BPHS Ch. 4 & R. Santhanam Sripati Bhava Chalit System:
     * Divides each quadrant between Asc (H1), IC (H4), Desc (H7), and MC (H10) into 3 equal arcs
     * for Bhava Madhyas, then places Bhava Sandhis midway between consecutive Madhyas.
     */
    fun computeSripatiCusps(
        siderealAsc: Double,
        siderealMc: Double,
        planets: List<KundliPlanetEntry>,
        houseSystem: BphsHouseSystem
    ): Pair<List<SripatiHouseCusp>, Map<String, Int>> {
        val lagnaSign = floor(siderealAsc / 30.0).toInt().coerceIn(0, 11)
        val madhyas = DoubleArray(12)
        if (houseSystem == BphsHouseSystem.WHOLE_SIGN) {
            for (i in 0 until 12) {
                madhyas[i] = AyanamshaAndSolvers.normalizeDegrees(lagnaSign * 30.0 + i * 30.0 + 15.0)
            }
        } else {
            val h1 = AyanamshaAndSolvers.normalizeDegrees(siderealAsc)
            val h10 = AyanamshaAndSolvers.normalizeDegrees(siderealMc)
            val h7 = AyanamshaAndSolvers.normalizeDegrees(h1 + 180.0)
            val h4 = AyanamshaAndSolvers.normalizeDegrees(h10 + 180.0)

            val q1 = AyanamshaAndSolvers.normalizeDegrees(h4 - h1) / 3.0
            val q2 = AyanamshaAndSolvers.normalizeDegrees(h7 - h4) / 3.0
            val q3 = AyanamshaAndSolvers.normalizeDegrees(h10 - h7) / 3.0
            val q4 = AyanamshaAndSolvers.normalizeDegrees(h1 - h10) / 3.0

            madhyas[0] = h1
            madhyas[1] = AyanamshaAndSolvers.normalizeDegrees(h1 + q1)
            madhyas[2] = AyanamshaAndSolvers.normalizeDegrees(h1 + 2.0 * q1)
            madhyas[3] = h4
            madhyas[4] = AyanamshaAndSolvers.normalizeDegrees(h4 + q2)
            madhyas[5] = AyanamshaAndSolvers.normalizeDegrees(h4 + 2.0 * q2)
            madhyas[6] = h7
            madhyas[7] = AyanamshaAndSolvers.normalizeDegrees(h7 + q3)
            madhyas[8] = AyanamshaAndSolvers.normalizeDegrees(h7 + 2.0 * q3)
            madhyas[9] = h10
            madhyas[10] = AyanamshaAndSolvers.normalizeDegrees(h10 + q4)
            madhyas[11] = AyanamshaAndSolvers.normalizeDegrees(h10 + 2.0 * q4)
        }

        // Sandhis (starts/ends) midway between adjacent Madhyas
        val starts = DoubleArray(12)
        val ends = DoubleArray(12)
        if (houseSystem == BphsHouseSystem.WHOLE_SIGN) {
            for (i in 0 until 12) {
                starts[i] = AyanamshaAndSolvers.normalizeDegrees(lagnaSign * 30.0 + i * 30.0)
                ends[i] = AyanamshaAndSolvers.normalizeDegrees(starts[i] + 30.0)
            }
        } else {
            for (i in 0 until 12) {
                val prev = madhyas[(i + 11) % 12]
                val cur = madhyas[i]
                val arcPrev = AyanamshaAndSolvers.normalizeDegrees(cur - prev)
                starts[i] = AyanamshaAndSolvers.normalizeDegrees(prev + arcPrev / 2.0)
            }
            for (i in 0 until 12) {
                ends[i] = starts[(i + 1) % 12]
            }
        }

        fun houseForLon(lon: Double): Int {
            val norm = AyanamshaAndSolvers.normalizeDegrees(lon)
            for (i in 0 until 12) {
                val s = starts[i]
                val e = ends[i]
                val inside = if (s <= e) (norm >= s && norm < e) else (norm >= s || norm < e)
                if (inside) return i + 1
            }
            return 1
        }

        val chalitMap = planets.associate { it.id to houseForLon(it.longitude) }
        val cusps = (0 until 12).map { i ->
            val m = madhyas[i]
            val signIdx = floor(m / 30.0).toInt().coerceIn(0, 11)
            SripatiHouseCusp(
                houseNumber = i + 1,
                bhavaMadhyaLon = round(m * 1000.0) / 1000.0,
                bhavaStartLon = round(starts[i] * 1000.0) / 1000.0,
                bhavaEndLon = round(ends[i] * 1000.0) / 1000.0,
                signIndex = signIdx,
                dmsLabel = formatDms(m % 30.0),
                chalitPlanetIds = planets.filter { chalitMap[it.id] == i + 1 }.map { it.id }
            )
        }
        return cusps to chalitMap
    }

    fun resolveChalitHouse(lon: Double, cusps: List<SripatiHouseCusp>): Int {
        val norm = AyanamshaAndSolvers.normalizeDegrees(lon)
        for (c in cusps) {
            val s = c.bhavaStartLon
            val e = c.bhavaEndLon
            val inside = if (s <= e) (norm >= s && norm < e) else (norm >= s || norm < e)
            if (inside) return c.houseNumber
        }
        return 1
    }

    /** BPHS Ch. 3 Panchadha Maitri (Natural + Tatkalika Temporary = 5-fold compound relationship). */
    fun computePanchadhaMaitri(planets: List<KundliPlanetEntry>): List<PanchadhaMaitriEntry> {
        val signMap = planets.associate { it.id to it.signIndex }
        val out = mutableListOf<PanchadhaMaitriEntry>()
        for (p1 in sevenPlanets) {
            val s1 = signMap[p1] ?: 0
            for (p2 in sevenPlanets) {
                if (p1 == p2) continue
                val s2 = signMap[p2] ?: 0
                val natScore = when {
                    p2 in (naturalFriends[p1] ?: emptySet()) -> 1
                    p2 in (naturalEnemies[p1] ?: emptySet()) -> -1
                    else -> 0
                }
                val natLabel = when (natScore) { 1 -> "Friend"; -1 -> "Enemy"; else -> "Neutral" }
                val houseDist = ((s2 - s1 + 12) % 12) + 1
                // Tatkalika Maitri: 2, 3, 4, 10, 11, 12 from planet = Temporary Friend; 1, 5, 6, 7, 8, 9 = Enemy
                val tempScore = if (houseDist in setOf(2, 3, 4, 10, 11, 12)) 1 else -1
                val tempLabel = if (tempScore == 1) "Friend" else "Enemy"
                val compound = when (natScore + tempScore) {
                    2 -> CompoundFriendship.ADHI_MITRA
                    1 -> CompoundFriendship.MITRA
                    0 -> CompoundFriendship.SAMA
                    -1 -> CompoundFriendship.SHATRU
                    else -> CompoundFriendship.ADHI_SHATRU
                }
                out += PanchadhaMaitriEntry(p1, p2, natLabel, tempLabel, compound)
            }
        }
        return out
    }

    fun compoundRelation(
        maitriList: List<PanchadhaMaitriEntry>,
        planetId: String,
        targetId: String
    ): CompoundFriendship {
        if (planetId == targetId) return CompoundFriendship.ADHI_MITRA
        return maitriList.firstOrNull { it.planetId == planetId && it.targetPlanetId == targetId }?.compound
            ?: CompoundFriendship.SAMA
    }

    /** BPHS Ch. 3 Planetary Cabinet, Deities, Tatvas, Gunas, Castes & Dhatu/Moola/Jeeva. */
    fun getClassicalPlanetaryProfiles(): List<PlanetClassicalProfile> = listOf(
        PlanetClassicalProfile("sun", "King (Royal Authority)", "राजा (शासन व आत्मा)", "Agni / Shiva", "अग्नि / शिव", "Agni (Fire)", "अग्नि तत्व", "Sattva", "सत्वगुण", "Kshatriya", "क्षत्रिय", "Moola (Root)", "मूल", "Pungent (Katu)", "कटु"),
        PlanetClassicalProfile("moon", "Queen (Mind & Nurture)", "रानी (मन व पोषण)", "Varuna / Parvati", "वरुण / पार्वती", "Jala (Water)", "जल तत्व", "Sattva", "सत्वगुण", "Vaishya", "वैश्य", "Jeeva (Living)", "जीव", "Saline (Lavana)", "लवण"),
        PlanetClassicalProfile("mars", "Commander-in-Chief", "सेनापति (पराक्रम)", "Subrahmanya (Kartikeya)", "कार्तिकेय / हनुमान", "Agni (Fire)", "अग्नि तत्व", "Tamas", "तमोगुण", "Kshatriya", "क्षत्रिय", "Dhatu (Mineral)", "धातु", "Bitter (Tikta)", "तिक्त"),
        PlanetClassicalProfile("mercury", "Crown Prince (Intellect)", "युवराज (बुद्धि व वाणी)", "Maha Vishnu", "महाविष्णु", "Prithvi (Earth)", "पृथ्वी तत्व", "Rajas", "रजोगुण", "Vaishya", "वैश्य", "Moola (Root)", "मूल", "Mixed (Mishra)", "मिश्रित"),
        PlanetClassicalProfile("jupiter", "Minister (Wisdom & Dharma)", "मंत्री (ज्ञान व धर्म)", "Indra / Dakshinamurti", "इन्द्र / गुरु देव", "Akasha (Ether)", "आकाश तत्व", "Sattva", "सत्वगुण", "Brahmin", "ब्राह्मण", "Jeeva (Living)", "जीव", "Sweet (Madhura)", "मधुर"),
        PlanetClassicalProfile("venus", "Minister (Arts & Harmony)", "मंत्री (कला व वैभव)", "Shachi / Mahalakshmi", "शची / महालक्ष्मी", "Jala (Water)", "जल तत्व", "Rajas", "रजोगुण", "Brahmin", "ब्राह्मण", "Jeeva (Living)", "जीव", "Sour (Amla)", "अम्ल"),
        PlanetClassicalProfile("saturn", "Servant (Karma & Endurance)", "सेवक (कर्म व तपस्या)", "Brahma / Yama", "ब्रह्मा / यम", "Vayu (Air)", "वायु तत्व", "Tamas", "तमोगुण", "Shudra", "शूद्र", "Dhatu (Mineral)", "धातु", "Astringent (Kashaya)", "कषाय"),
        PlanetClassicalProfile("rahu", "Shadow Army (Expansion)", "छाया ग्रह (विस्तार)", "Durga / Sarpa", "दुर्गा / नागदेव", "Vayu (Air)", "वायु तत्व", "Tamas", "तमोगुण", "Antyaja", "म्लेच्छ", "Dhatu (Mineral)", "धातु", "Pungent / Bitter", "तीक्ष्ण"),
        PlanetClassicalProfile("ketu", "Shadow Mystic (Liberation)", "छाया ग्रह (मोक्ष)", "Ganesha / Chitragupta", "गणेश / चित्रगुप्त", "Agni (Fire)", "अग्नि तत्व", "Tamas", "तमोगुण", "Antyaja", "संन्यासी", "Moola (Root)", "मूल", "Astringent", "कषाय")
    )

    /**
     * BPHS Ch. 3 & Ch. 25: All 11 Upagrahas & Aprakasha Grahas.
     * - 5 Sun-based Aprakasha Grahas: Dhooma, Vyatipata, Parivesha, Indrachapa, Upaketu
     * - 6 Time-segment Muhurta Upagrahas: Gulika, Mandi, Kala, Mrityu, Ardhaprahara, Yamaghantaka
     */
    fun computeUpagrahas(
        sunLon: Double,
        lagnaSignIndex: Int,
        solar: SolarBirthWindow,
        lat: Double,
        lon: Double,
        ayanamsha: CoordinateSelection,
        cusps: List<SripatiHouseCusp>,
        config: BphsCalculationConfig
    ): List<UpagrahaEntry> {
        val dhooma = AyanamshaAndSolvers.normalizeDegrees(sunLon + 133.0 + 20.0 / 60.0)
        val vyatipata = AyanamshaAndSolvers.normalizeDegrees(360.0 - dhooma)
        val parivesha = AyanamshaAndSolvers.normalizeDegrees(vyatipata + 180.0)
        val indrachapa = AyanamshaAndSolvers.normalizeDegrees(360.0 - parivesha)
        val upaketu = AyanamshaAndSolvers.normalizeDegrees(indrachapa + 16.0 + 40.0 / 60.0)

        // 8-part planetary sequence starting from Day Lord (day) or 5th from Day Lord (night) per BPHS Ch. 3
        val dayLordOrder = listOf("sun", "moon", "mars", "mercury", "jupiter", "venus", "saturn")
        val segStartIdx = if (solar.isDayBirth) solar.vedicWeekday else (solar.vedicWeekday + 4) % 7
        val spanStartMs = if (solar.isDayBirth) solar.sunriseMs else solar.sunsetMs
        val spanEndMs = if (solar.isDayBirth) solar.sunsetMs else solar.nextSunriseMs
        val partMs = ((spanEndMs - spanStartMs).coerceAtLeast(8L * 60_000L)) / 8.0

        fun segmentAscendant(planetId: String, useEnd: Boolean): Double {
            val pIdx = dayLordOrder.indexOf(planetId)
            val segNumber = (pIdx - segStartIdx + 7) % 7 // 0..6 (8th part is lordless)
            val momentMs = spanStartMs + ((segNumber + if (useEnd) 1.0 else 0.0) * partMs).toLong()
            return calculateSiderealAscendant(Time.fromMillisecondsSince1970(momentMs), lat, lon, ayanamsha)
        }

        val gulikaUseEnd = config.gulikaMode == BphsGulikaMode.SATURN_SEGMENT_END
        val gulikaLon = segmentAscendant("saturn", useEnd = gulikaUseEnd)
        val mandiLon = segmentAscendant("saturn", useEnd = !gulikaUseEnd)
        val kalaLon = segmentAscendant("sun", useEnd = false)
        val mrityuLon = segmentAscendant("mars", useEnd = false)
        val ardhapraharaLon = segmentAscendant("mercury", useEnd = false)
        val yamaghantakaLon = segmentAscendant("jupiter", useEnd = false)

        fun build(id: String, en: String, hi: String, sEn: String, sHi: String, gEn: String, gHi: String, l: Double): UpagrahaEntry {
            val s = floor(l / 30.0).toInt().coerceIn(0, 11)
            val d = l - s * 30.0
            val hD1 = ((s - lagnaSignIndex + 12) % 12) + 1
            val hCh = resolveChalitHouse(l, cusps)
            val (effEn, effHi) = upagrahaHouseEffect(id, hD1)
            return UpagrahaEntry(id, en, hi, sEn, sHi, gEn, gHi, round(l * 1000.0) / 1000.0, s, round(d * 100.0) / 100.0, formatDms(d), hD1, hCh, effEn, effHi)
        }

        return listOf(
            build("dhooma", "Dhooma", "धूम", "Dh", "धू", "Aprakasha (Solar)", "अप्रकाश (सूर्यज)", dhooma),
            build("vyatipata", "Vyatipata", "व्यतीपात", "Vy", "व्य", "Aprakasha (Solar)", "अप्रकाश (सूर्यज)", vyatipata),
            build("parivesha", "Parivesha", "परिवेश", "Pa", "परि", "Aprakasha (Solar)", "अप्रकाश (सूर्यज)", parivesha),
            build("indrachapa", "Indrachapa (Kodanda)", "इन्द्रचाप", "In", "इं", "Aprakasha (Solar)", "अप्रकाश (सूर्यज)", indrachapa),
            build("upaketu", "Upaketu", "उपकेतु", "Uk", "उप", "Aprakasha (Solar)", "अप्रकाश (सूर्यज)", upaketu),
            build("gulika", "Gulika", "गुलिक", "Gk", "गु", "Muhurta Upagraha", "मुहूर्त उपग्रह", gulikaLon),
            build("mandi", "Mandi", "मान्दि", "Md", "मां", "Muhurta Upagraha", "मुहूर्त उपग्रह", mandiLon),
            build("kala", "Kala", "काल", "Kl", "का", "Muhurta Upagraha", "मुहूर्त उपग्रह", kalaLon),
            build("mrityu", "Mrityu", "मृत्यु", "Mr", "मृ", "Muhurta Upagraha", "मुहूर्त उपग्रह", mrityuLon),
            build("ardhaprahara", "Ardhaprahara", "अर्धप्रहर", "Ap", "अर्ध", "Muhurta Upagraha", "मुहूर्त उपग्रह", ardhapraharaLon),
            build("yamaghantaka", "Yamaghantaka", "यमघण्टक", "Yg", "यम", "Muhurta Upagraha", "मुहूर्त उपग्रह", yamaghantakaLon)
        )
    }

    /** BPHS Ch. 25 concise house effect summary for Upagrahas. */
    private fun upagrahaHouseEffect(id: String, house: Int): Pair<String, String> = when (id) {
        "gulika", "mandi" -> when (house) {
            3, 6, 11 -> "In Upachaya House $house: overcomes rivals, builds persistence and material gains (BPHS Ch. 25)." to
                "उपचय भाव ($house) में स्थित: शत्रुओं पर विजय, परिश्रम से धन व पराक्रम वृद्धि (BPHS अ. 25)।"
            1, 4, 7, 10 -> "In Kendra House $house: calls for calm temperament, health discipline, and spiritual remedies." to
                "केन्द्र भाव ($house) में स्थित: स्वास्थ्य अनुशासन, वाणी संयम व शनि-शिव उपासना लाभकारी।"
            else -> "In House $house: heightens karmic sensitivity around House $house themes; Saturn charity balances it." to
                "${house}वें भाव में स्थित: इस भाव के विषयों में सावधानी एवं नियमित दान-जप शुभफलदायी।"
        }
        "indrachapa", "yamaghantaka" -> when (house) {
            1, 4, 5, 9, 10, 11 -> "Auspicious Upagraha influence in House $house supporting learning, status, and protection." to
                "${house}वें भाव में शुभ प्रभाव: विद्या, सम्मान एवं कार्य-सिद्धि में सहायक।"
            else -> "Moderate stabilizing influence in House $house encouraging patient effort." to
                "${house}वें भाव में मध्यम स्थिरकारी प्रभाव; धैर्यपूर्वक प्रयास से सफलता।"
        }
        else -> when (house) {
            3, 6, 10, 11 -> "Active in House $house: channels sharp energy into work, strategy, and resilience." to
                "${house}वें भाव में सक्रिय: कर्मठता, रणनीति व प्रतिस्पर्धा में सफलता देने वाला।"
            else -> "Sensitive Aprakasha point in House $house: practice mindfulness and Surya/Shiva mantra." to
                "${house}वें भाव में संवेदनशील अप्रकाश बिन्दु: संयम व सूर्य/शिव मंत्र जप हितकर।"
        }
    }

    /** BPHS Ch. 3 & Ch. 5: 7 Special Ascendants (Bhava, Hora, Ghatika, Varnada, Pranapada, Sri, Indu). */
    fun computeSpecialLagnas(
        siderealAsc: Double,
        lagnaSignIndex: Int,
        planets: List<KundliPlanetEntry>,
        solar: SolarBirthWindow
    ): List<SpecialLagnaEntry> {
        val ghatis = solar.ishtakalaGhatis
        val bhavaLon = AyanamshaAndSolvers.normalizeDegrees(solar.sunriseSunSiderealLon + ghatis * 6.0)
        val horaLon = AyanamshaAndSolvers.normalizeDegrees(solar.sunriseSunSiderealLon + ghatis * 12.0)
        val ghatikaLon = AyanamshaAndSolvers.normalizeDegrees(solar.sunriseSunSiderealLon + ghatis * 30.0)

        // Varnada Lagna (BPHS Ch. 5): Odd signs counted clockwise from Aries; Even anticlockwise from Pisces
        val horaSign = floor(horaLon / 30.0).toInt().coerceIn(0, 11)
        val lagnaOdd = lagnaSignIndex % 2 == 0
        val horaOdd = horaSign % 2 == 0
        val lCount = if (lagnaOdd) lagnaSignIndex + 1 else 12 - lagnaSignIndex
        val hCount = if (horaOdd) horaSign + 1 else 12 - horaSign
        val varnadaCount = if (lagnaOdd == horaOdd) {
            ((lCount + hCount - 1) % 12) + 1
        } else {
            val diff = kotlin.math.abs(lCount - hCount)
            if (diff == 0) 12 else diff
        }
        val varnadaSign = if (lagnaOdd) (varnadaCount - 1) % 12 else (12 - varnadaCount) % 12
        val varnadaLon = AyanamshaAndSolvers.normalizeDegrees(varnadaSign * 30.0 + (siderealAsc % 30.0))

        // Pranapada Lagna (BPHS Ch. 3): Vighatis / 15 added to Sun (Movable), Sun+240 (Fixed), Sun+120 (Dual)
        val sunLon = planets.first { it.id == "sun" }.longitude
        val sunSign = floor(sunLon / 30.0).toInt().coerceIn(0, 11)
        val vighatis = ghatis * 60.0
        val basePrana = when (sunSign % 3) {
            0 -> sunLon
            1 -> sunLon + 240.0
            else -> sunLon + 120.0
        }
        val pranapadaLon = AyanamshaAndSolvers.normalizeDegrees(basePrana + (vighatis / 15.0) * 30.0)

        // Sri Lagna: fraction of Moon's Nakshatra traversed * 360 + Lagna
        val moon = planets.first { it.id == "moon" }
        val nakSpan = 360.0 / 27.0
        val moonNakFrac = (moon.longitude % nakSpan) / nakSpan
        val sriLon = AyanamshaAndSolvers.normalizeDegrees(siderealAsc + moonNakFrac * 360.0)

        // Indu Lagna: Kalas of 9th lord from Lagna + 9th lord from Moon, mod 12 from Moon
        val kalas = mapOf("sun" to 30, "moon" to 16, "mars" to 6, "mercury" to 8, "jupiter" to 10, "venus" to 12, "saturn" to 1)
        val ninthFromLagnaLord = signLordIds[(lagnaSignIndex + 8) % 12]
        val ninthFromMoonLord = signLordIds[(moon.signIndex + 8) % 12]
        val totalKala = (kalas[ninthFromLagnaLord] ?: 10) + (kalas[ninthFromMoonLord] ?: 10)
        val rem = totalKala % 12
        val induSign = (moon.signIndex + (if (rem == 0) 11 else rem - 1)) % 12
        val induLon = AyanamshaAndSolvers.normalizeDegrees(induSign * 30.0 + (moon.degreeInSign))

        fun entry(id: String, en: String, hi: String, sEn: String, sHi: String, l: Double, pEn: String, pHi: String): SpecialLagnaEntry {
            val s = floor(l / 30.0).toInt().coerceIn(0, 11)
            val d = l - s * 30.0
            val h = ((s - lagnaSignIndex + 12) % 12) + 1
            return SpecialLagnaEntry(id, en, hi, sEn, sHi, round(l * 1000.0) / 1000.0, s, round(d * 100.0) / 100.0, formatDms(d), h, pEn, pHi)
        }

        return listOf(
            entry("bhava_lagna", "Bhava Lagna", "भाव लग्न", "BL", "भा.ल.", bhavaLon,
                "Physical vitality, temperament & natural destiny flow (BPHS Ch. 5)",
                "शारीरिक ऊर्जा, स्वभाव एवं स्वाभाविक जीवन प्रवाह (BPHS अ. 5)"),
            entry("hora_lagna", "Hora Lagna", "होरा लग्न", "HL", "हो.ल.", horaLon,
                "Wealth accumulation, resources & financial elevation (BPHS Ch. 5)",
                "धन संचय, संसाधन एवं आर्थिक उन्नति (BPHS अ. 5)"),
            entry("ghatika_lagna", "Ghatika Lagna", "घटिका लग्न", "GL", "घ.ल.", ghatikaLon,
                "Power, authority, status & public leadership (BPHS Ch. 5)",
                "सत्ता, अधिकार, पद-प्रतिष्ठा एवं नेतृत्व (BPHS अ. 5)"),
            entry("varnada_lagna", "Varnada Lagna", "वर्णद लग्न", "VL", "व.ल.", varnadaLon,
                "Social dignity, vocation & longevity refinement (BPHS Ch. 5)",
                "सामाजिक प्रतिष्ठा, वृत्ति एवं आयु-विचार (BPHS अ. 5)"),
            entry("pranapada", "Pranapada Lagna", "प्राणपद लग्न", "PP", "प्रा.ल.", pranapadaLon,
                "Birth-time verification & life-force alignment (BPHS Ch. 3)",
                "जन्म-समय शुद्धि एवं प्राण-शक्ति संरेखण (BPHS अ. 3)"),
            entry("sri_lagna", "Sri Lagna", "श्री लग्न", "SL", "श्री.ल.", sriLon,
                "Lakshmi grace, overall prosperity & fortune cycles",
                "लक्ष्मी कृपा, समग्र समृद्धि एवं सौभाग्य चक्र"),
            entry("indu_lagna", "Indu Lagna", "इन्दु लग्न", "IL", "इं.ल.", induLon,
                "Classical financial yoga & multi-source wealth indicator",
                "शास्त्रीय धन-योग एवं आर्थिक समृद्धि सूचक")
        )
    }

    /** BPHS Ch. 4 Slokas 25-30: Nisheka (Adhana / Conception) Lagna & gestation estimation. */
    fun computeNishekaLagna(
        siderealAsc: Double,
        ninthCuspLon: Double,
        gulikaLon: Double,
        moonLon: Double
    ): NishekaLagnaInfo {
        val a = AyanamshaAndSolvers.normalizeDegrees(siderealAsc - ninthCuspLon)
        val b = AyanamshaAndSolvers.normalizeDegrees(gulikaLon - siderealAsc)
        val c = moonLon % 30.0
        val totalDeg = AyanamshaAndSolvers.normalizeDegrees(a + b + c)
        // Each 30° = 1 lunar month (~29.53 days); standard human gestation anchored around 9 lunar months
        val extraMonths = (totalDeg / 30.0) * 0.25
        val gestationMonths = round((8.75 + extraMonths) * 100.0) / 100.0
        val nishekaLon = AyanamshaAndSolvers.normalizeDegrees(siderealAsc - totalDeg)
        val nishekaSign = floor(nishekaLon / 30.0).toInt().coerceIn(0, 11)
        return NishekaLagnaInfo(
            nishekaSignIndex = nishekaSign,
            nishekaLongitude = round(nishekaLon * 1000.0) / 1000.0,
            nishekaDms = formatDms(nishekaLon % 30.0),
            gestationMonths = gestationMonths,
            noteEn = "Derived via BPHS Ch. 4 (Asc–9th cusp, Mandi/Gulika–Asc & Moon degree): ~${gestationMonths} lunar months pre-birth.",
            noteHi = "BPHS अ. 4 (लग्न-नवम, गुलिक-लग्न व चन्द्र अंश) से गणना: जन्म से लगभग $gestationMonths चन्द्र मास पूर्व आधान।"
        )
    }

    fun formatDms(deg: Double): String {
        val norm = ((deg % 30.0) + 30.0) % 30.0
        val d = floor(norm).toInt()
        val mExact = (norm - d) * 60.0
        val m = floor(mExact).toInt()
        val s = floor((mExact - m) * 60.0).toInt()
        return "%02d°%02d'%02d\"".format(d, m, s)
    }
}
