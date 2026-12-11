package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.core.TimeFormatters
import com.mahavtaar.panchanga.domain.model.BphsCalculationConfig
import com.mahavtaar.panchanga.domain.model.BphsCharaKarakaScheme
import com.mahavtaar.panchanga.domain.model.BphsEncyclopedicReport
import com.mahavtaar.panchanga.domain.model.BphsExtendedReport
import com.mahavtaar.panchanga.domain.model.BphsFullReport
import com.mahavtaar.panchanga.domain.model.KundliBirthInput
import com.mahavtaar.panchanga.domain.model.KundliCalculationAudit
import com.mahavtaar.panchanga.domain.model.KundliHouseEntry
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.KundliReport
import io.github.cosinekitty.astronomy.Time
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.tan

/**
 * Pure Kotlin sidereal Janam Kundli Engine enhanced with Maharshi Parashara's
 * complete Brihat Parashara Hora Shastra (BPHS Vols 1 & 2, Chapters 1–97).
 */
object KundliAstrologyEngine {

    private data class PlanetSpec(
        val id: String,
        val symbol: String,
        val nameEn: String,
        val nameHi: String,
        val shortEn: String,
        val shortHi: String,
        val exaltSign: Int,
        val debilSign: Int,
        val ownSigns: Set<Int>,
        val combustDeg: Double?
    )

    private val specs = listOf(
        PlanetSpec("sun", "☉", "Sun", "सूर्य", "Su", "सू", 0, 6, setOf(4), null),
        PlanetSpec("moon", "☽", "Moon", "चन्द्र", "Mo", "चं", 1, 7, setOf(3), 12.0),
        PlanetSpec("mars", "♂", "Mars", "मङ्गल", "Ma", "मं", 9, 3, setOf(0, 7), 17.0),
        PlanetSpec("mercury", "☿", "Mercury", "बुध", "Me", "बु", 5, 11, setOf(2, 5), 14.0),
        PlanetSpec("jupiter", "♃", "Jupiter", "बृहस्पति", "Ju", "गु", 3, 9, setOf(8, 11), 11.0),
        PlanetSpec("venus", "♀", "Venus", "शुक्र", "Ve", "शु", 11, 5, setOf(1, 6), 10.0),
        PlanetSpec("saturn", "♄", "Saturn", "शनि", "Sa", "श", 6, 0, setOf(9, 10), 15.0),
        PlanetSpec("rahu", "☊", "Rahu", "राहु", "Ra", "रा", 1, 7, setOf(10), null),
        PlanetSpec("ketu", "☋", "Ketu", "केतु", "Ke", "के", 7, 1, setOf(7), null)
    )

    private val signLordsEn = listOf(
        "Mars", "Venus", "Mercury", "Moon", "Sun", "Mercury",
        "Venus", "Mars", "Jupiter", "Saturn", "Saturn", "Jupiter"
    )
    private val signLordsHi = listOf(
        "मङ्गल", "शुक्र", "बुध", "चन्द्र", "सूर्य", "बुध",
        "शुक्र", "मङ्गल", "बृहस्पति", "शनि", "शनि", "बृहस्पति"
    )
    private val houseSigEn = listOf(
        "Self, Vitality & Personality",
        "Wealth, Family & Speech",
        "Courage, Siblings & Effort",
        "Home, Mother & Comforts",
        "Intellect, Children & Purva Punya",
        "Health, Service & Obstacles",
        "Marriage, Partnerships & Trade",
        "Longevity, Transformation & Mystery",
        "Fortune, Dharma & Higher Wisdom",
        "Career, Karma & Public Honor",
        "Gains, Income & Fulfilled Desires",
        "Liberation, Foreign Lands & Expenses"
    )
    private val houseSigHi = listOf(
        "तनु भाव · शरीर, व्यक्तित्व एवं स्वास्थ्य",
        "धन भाव · कुटुम्ब, वाणी एवं संचित धन",
        "सहज भाव · पराक्रम, साहस एवं भाई-बहन",
        "सुख भाव · माता, भूमि, भवन एवं वाहन",
        "पुत्र भाव · विद्या, बुद्धि एवं संतान",
        "रिपु भाव · रोग, ऋण, सेवा एवं शत्रु",
        "कलत्र भाव · विवाह, जीवनसाथी एवं व्यापार",
        "आयु भाव · आयु, गूढ़ ज्ञान एवं परिवर्तन",
        "धर्म भाव · भाग्य, धर्म एवं गुरु कृपा",
        "कर्म भाव · करियर, पद-प्रतिष्ठा एवं कर्म",
        "लाभ भाव · आय, लाभ एवं मनोरथ सिद्धि",
        "व्यय भाव · मोक्ष, विदेश यात्रा एवं व्यय"
    )

    private val nakLords = listOf(
        "Ketu", "Venus", "Sun", "Moon", "Mars", "Rahu", "Jupiter", "Saturn", "Mercury"
    )

    fun compute(
        input: KundliBirthInput,
        nowMs: Long = System.currentTimeMillis(),
        bphsConfig: BphsCalculationConfig = BphsCalculationConfig(),
        targetDate: LocalDate = LocalDate.now()
    ): KundliReport {
        val zone = TimeFormatters.safeZoneId(input.location.timezone)
        val ldt = LocalDateTime.of(
            input.year.coerceIn(1900, 2100),
            input.month.coerceIn(1, 12),
            input.day.coerceIn(1, 28),
            input.hour.coerceIn(0, 23),
            input.minute.coerceIn(0, 59)
        )
        val safeDay = input.day.coerceIn(1, ldt.toLocalDate().lengthOfMonth())
        val birthZdt = ZonedDateTime.of(input.year, input.month, safeDay, input.hour, input.minute, input.second.coerceIn(0, 59), 0, zone)
        val birthDate = birthZdt.toLocalDate()
        val birthMs = birthZdt.toInstant().toEpochMilli()
        val targetMs = if (targetDate == LocalDate.now()) nowMs else targetDate.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val t = Time.fromMillisecondsSince1970(birthMs)
        val tPrev = Time.fromMillisecondsSince1970(birthMs - 3_600_000L)

        val ayanDeg = AyanamshaAndSolvers.calculateAyanamsha(t, input.ayanamsha)
        val (tropAsc, tropMc, lstDeg) = BphsCoreMathEngine.calculateAscMcLst(t, input.location.latitude, input.location.longitude)
        val sidAsc = AyanamshaAndSolvers.normalizeDegrees(tropAsc - ayanDeg)
        val sidMc = AyanamshaAndSolvers.normalizeDegrees(tropMc - ayanDeg)
        val lagnaSign = floor(sidAsc / 30.0).toInt().coerceIn(0, 11)
        val lagnaDegInSign = sidAsc - lagnaSign * 30.0
        val (lagnaNak, lagnaPada) = nakshatraAndPada(sidAsc)
        val d9LagnaSign = KundliVargaAndStrengthEngine.vargaSign(sidAsc, 9)

        val sunLon = AyanamshaAndSolvers.getBodySiderealLongitude("sun", t, input.ayanamsha)

        val planets = specs.map { spec ->
            val lon = AyanamshaAndSolvers.getBodySiderealLongitude(spec.id, t, input.ayanamsha)
            val sign = floor(lon / 30.0).toInt().coerceIn(0, 11)
            val degInSign = lon - sign * 30.0
            val (nakNum, pada) = nakshatraAndPada(lon)
            val houseD1 = ((sign - lagnaSign + 12) % 12) + 1
            val signD9 = KundliVargaAndStrengthEngine.vargaSign(lon, 9)
            val houseD9 = ((signD9 - d9LagnaSign + 12) % 12) + 1

            val isRetro = when (spec.id) {
                "rahu", "ketu" -> true
                "sun", "moon" -> false
                else -> {
                    val lonPrev = AyanamshaAndSolvers.getBodySiderealLongitude(spec.id, tPrev, input.ayanamsha)
                    var diff = lon - lonPrev
                    if (diff > 180.0) diff -= 360.0
                    if (diff < -180.0) diff += 360.0
                    diff < 0.0
                }
            }

            val isCombust = spec.combustDeg?.let { limit ->
                var d = abs(lon - sunLon)
                if (d > 180.0) d = 360.0 - d
                d <= limit
            } ?: false

            val (digEn, digHi, isStrongDignity) = when {
                sign == spec.exaltSign -> Triple("Exalted", "उच्च", true)
                sign == spec.debilSign -> Triple("Debilitated", "नीच", false)
                sign in spec.ownSigns -> Triple("Own Sign", "स्वराशि", true)
                else -> Triple("Normal", "सामान्य", false)
            }

            KundliPlanetEntry(
                id = spec.id,
                symbol = spec.symbol,
                nameEn = spec.nameEn,
                nameHi = spec.nameHi,
                shortEn = spec.shortEn,
                shortHi = spec.shortHi,
                longitude = lon,
                signIndex = sign,
                degreeInSign = degInSign,
                dmsLabel = formatDms(degInSign),
                houseD1 = houseD1,
                signD9 = signD9,
                houseD9 = houseD9,
                nakshatraNumber = nakNum,
                nakshatraLord = nakLords[(nakNum - 1) % 9],
                pada = pada,
                isRetrograde = isRetro,
                isCombust = isCombust,
                dignityEn = digEn,
                dignityHi = digHi,
                isExaltedOrOwn = isStrongDignity
            )
        }

        val housesD1 = (0 until 12).map { idx ->
            val sign = (lagnaSign + idx) % 12
            val houseNum = idx + 1
            KundliHouseEntry(
                houseNumber = houseNum,
                signIndex = sign,
                lordEn = signLordsEn[sign],
                lordHi = signLordsHi[sign],
                planetIds = planets.filter { it.houseD1 == houseNum }.map { it.id },
                significanceEn = houseSigEn[idx],
                significanceHi = houseSigHi[idx]
            )
        }

        val housesD9 = (0 until 12).map { idx ->
            val sign = (d9LagnaSign + idx) % 12
            val houseNum = idx + 1
            KundliHouseEntry(
                houseNumber = houseNum,
                signIndex = sign,
                lordEn = signLordsEn[sign],
                lordHi = signLordsHi[sign],
                planetIds = planets.filter { it.houseD9 == houseNum }.map { it.id },
                significanceEn = houseSigEn[idx],
                significanceHi = houseSigHi[idx]
            )
        }

        val moon = planets.first { it.id == "moon" }
        val sun = planets.first { it.id == "sun" }
        val isMoonWaxing = AyanamshaAndSolvers.normalizeDegrees(moon.longitude - sun.longitude) < 180.0
        val vargas = KundliVargaAndStrengthEngine.computeShodashavarga(sidAsc, planets)
        val dashas = KundliVargaAndStrengthEngine.computeVimshottariDasha(moon.longitude, birthMs, targetMs)
        val (balanceEn, balanceHi) = KundliVargaAndStrengthEngine.computeBirthDashaBalance(moon.longitude)
        val curMaha = dashas.firstOrNull { it.isCurrent } ?: dashas.first()
        val curAntar = curMaha.antardashas.firstOrNull { it.isCurrent }
        val curPrat = curAntar?.pratyantardashas?.firstOrNull { it.isCurrent }
        val currentMahaEn = when {
            curAntar != null && curPrat != null -> "${curMaha.planetNameEn} / ${curAntar.planetNameEn} / ${curPrat.planetNameEn} (until ${curPrat.endDate})"
            curAntar != null -> "${curMaha.planetNameEn} / ${curAntar.planetNameEn} (until ${curAntar.endDate})"
            else -> "${curMaha.planetNameEn} (until ${curMaha.endDate})"
        }
        val currentMahaHi = when {
            curAntar != null && curPrat != null -> "${curMaha.planetNameHi} / ${curAntar.planetNameHi} / ${curPrat.planetNameHi} (${curPrat.endDate} तक)"
            curAntar != null -> "${curMaha.planetNameHi} महादशा / ${curAntar.planetNameHi} अन्तर (${curAntar.endDate} तक)"
            else -> "${curMaha.planetNameHi} महादशा (${curMaha.endDate} तक)"
        }

        // =====================================================================
        // BPHS PHASE 1: CORE MATH, SRIPATI, UPAGRAHAS, SPECIAL LAGNAS, STRENGTH
        // =====================================================================
        val fallbackWeekday = birthDate.dayOfWeek.value % 7 // 0=Sun..6=Sat
        val solar = BphsCoreMathEngine.resolveSolarBirthWindow(
            birthMs = birthMs,
            lat = input.location.latitude,
            lon = input.location.longitude,
            ayanamsha = input.ayanamsha,
            fallbackWeekday = fallbackWeekday
        )
        val (sripatiCusps, chalitMap) = BphsCoreMathEngine.computeSripatiCusps(
            siderealAsc = sidAsc,
            siderealMc = sidMc,
            planets = planets,
            houseSystem = bphsConfig.houseSystem
        )
        val maitri = BphsCoreMathEngine.computePanchadhaMaitri(planets)
        val profiles = BphsCoreMathEngine.getClassicalPlanetaryProfiles()
        val upagrahas = BphsCoreMathEngine.computeUpagrahas(
            sunLon = sun.longitude,
            lagnaSignIndex = lagnaSign,
            solar = solar,
            lat = input.location.latitude,
            lon = input.location.longitude,
            ayanamsha = input.ayanamsha,
            cusps = sripatiCusps,
            config = bphsConfig
        )
        val specialLagnas = BphsCoreMathEngine.computeSpecialLagnas(
            siderealAsc = sidAsc,
            lagnaSignIndex = lagnaSign,
            planets = planets,
            solar = solar
        )
        val gulikaLon = upagrahas.firstOrNull { it.id == "gulika" }?.longitude ?: sidAsc
        val ninthCuspLon = sripatiCusps.getOrNull(8)?.bhavaMadhyaLon ?: AyanamshaAndSolvers.normalizeDegrees(sidAsc + 240.0)
        val nishekaLagna = BphsCoreMathEngine.computeNishekaLagna(sidAsc, ninthCuspLon, gulikaLon, moon.longitude)

        val vimshopaka = BphsStrengthAndAvasthaEngine.computeVimshopakaBala(planets, maitri)
        val sphutaDrishti = BphsStrengthAndAvasthaEngine.computeSphutaDrishtiMatrix(planets, isMoonWaxing)
        val (shadbala, detailedShadbala) = BphsStrengthAndAvasthaEngine.computeExactShadbala(
            planets = planets,
            cusps = sripatiCusps,
            maitri = maitri,
            solar = solar,
            birthMs = birthMs,
            isMoonWaxing = isMoonWaxing,
            birthYear = input.year,
            birthMonth = input.month
        )
        val bhavaBala = BphsStrengthAndAvasthaEngine.computeExactBhavaBala(
            cusps = sripatiCusps,
            housesD1 = housesD1,
            shadbala = shadbala,
            planets = planets,
            isMoonWaxing = isMoonWaxing
        )
        val argalas = BphsStrengthAndAvasthaEngine.computeArgalaMatrix(planets, isMoonWaxing)
        val avasthas = BphsStrengthAndAvasthaEngine.computePlanetaryAvasthas(
            planets = planets,
            maitri = maitri,
            lagnaSignIndex = lagnaSign,
            moonNakshatra = moon.nakshatraNumber,
            ishtakalaGhatis = solar.ishtakalaGhatis
        )

        val ashtakavarga = KundliVargaAndStrengthEngine.computeAshtakavarga(planets, lagnaSign)
        val ashtakavargaExtended = BphsStrengthAndAvasthaEngine.computeAshtakavargaExtended(planets, lagnaSign, ashtakavarga)

        val kpFull = KundliKpJaiminiEngine.computeKpFull(sidAsc, planets)
        val useEightKarakas = bphsConfig.charaKarakaScheme == BphsCharaKarakaScheme.EIGHT_PLANETS_WITH_RAHU
        val (jaiminiKarakas, arudhaLagna) = KundliVargaAndStrengthEngine.computeJaimini(planets, lagnaSign, useEightKarakas)
        val akId = jaiminiKarakas.firstOrNull()?.planetId ?: "sun"
        val jaiminiFull = KundliKpJaiminiEngine.computeJaiminiFull(lagnaSign, d9LagnaSign, planets, akId, birthMs, targetMs)
        val gocharReport = KundliRulesAndGocharEngine.computeGocharForDate(moon.signIndex, lagnaSign, targetDate, input.ayanamsha)
        val doshas = KundliRulesAndGocharEngine.computeDoshas(planets, gocharReport)

        // =====================================================================
        // BPHS PHASE 2: MULTI-DASHA, SUDARSHANA, RASHMI & KAKSHYA GOCHAR
        // =====================================================================
        val fiveLevelDasha = BphsMultiDashaAndSudarshanaEngine.computeActiveFiveLevelVimshottari(
            moonLongitude = moon.longitude,
            birthTimestampMs = birthMs,
            targetDate = targetDate
        )
        val yoginiDashas = BphsMultiDashaAndSudarshanaEngine.computeYoginiDasha(moon.longitude, birthMs, targetMs)
        val (ashtottariEligible, ashtottariReason, ashtottariDashas) = BphsMultiDashaAndSudarshanaEngine.computeAshtottariDasha(
            moonLongitude = moon.longitude,
            sunLongitude = sun.longitude,
            planets = planets,
            lagnaSignIndex = lagnaSign,
            isDayBirth = solar.isDayBirth,
            birthTimestampMs = birthMs,
            targetMs = targetMs
        )
        val kalachakraDasha = BphsMultiDashaAndSudarshanaEngine.computeKalachakraDasha(moon.longitude, birthMs, targetMs)
        val (sthiraDashas, shoolaDashas) = BphsMultiDashaAndSudarshanaEngine.computeSthiraAndShoolaDashas(
            lagnaSignIndex = lagnaSign,
            planets = planets,
            birthTimestampMs = birthMs,
            targetMs = targetMs
        )
        val activeDashaPhala = BphsMultiDashaAndSudarshanaEngine.evaluateDashaPhala(
            mahaId = fiveLevelDasha.mahadashaId,
            antarId = fiveLevelDasha.antardashaId,
            planets = planets,
            shadbala = shadbala,
            vimshopaka = vimshopaka,
            avasthas = avasthas,
            maitri = maitri,
            lagnaSignIndex = lagnaSign
        )
        val sudarshanaChakra = BphsMultiDashaAndSudarshanaEngine.computeSudarshanaChakra(
            birthDate = birthDate,
            targetDate = targetDate,
            lagnaSignIndex = lagnaSign,
            moonSignIndex = moon.signIndex,
            sunSignIndex = sun.signIndex
        )
        val (grahaRashmi, totalGrahaRashmi) = BphsMultiDashaAndSudarshanaEngine.computeGrahaRashmi(planets)
        val kakshyaGochar = BphsMultiDashaAndSudarshanaEngine.computeKakshyaGochar(
            natalPlanets = planets,
            lagnaSignIndex = lagnaSign,
            ashtakavarga = ashtakavarga,
            targetDate = targetDate,
            ayanamsha = input.ayanamsha
        )

        // =====================================================================
        // BPHS PHASE 3: FUNCTIONAL NATURE, BHAVA PHALA, 70+ YOGAS, TEMPERAMENT
        // =====================================================================
        val functionalNature = BphsYogaAndPhalaEngine.computeFunctionalNature(lagnaSign)
        val bhavaPhalas = BphsYogaAndPhalaEngine.computeBhavaPhalas(
            housesD1 = housesD1,
            planets = planets,
            upagrahas = upagrahas,
            bhavaBala = bhavaBala,
            ashtakavarga = ashtakavarga,
            arudhas = jaiminiFull.arudhaPadas,
            argalas = argalas
        )
        val canonicalYogas = KundliRulesAndGocharEngine.evaluateAllCanonicalYogas(planets, housesD1, moon)
        val extraBphsYogas = BphsYogaAndPhalaEngine.evaluateAdditionalBphsYogas(
            planets = planets,
            housesD1 = housesD1,
            vimshopaka = vimshopaka,
            shadbala = shadbala,
            isMoonWaxing = isMoonWaxing
        )
        val completeBphsYogas = BphsCompleteYogaMatrixEngine.evaluateExtendedBphsYogas(
            planets = planets,
            housesD1 = housesD1,
            vimshopaka = vimshopaka,
            isMoonWaxing = isMoonWaxing
        )
        val mergedYogas = (canonicalYogas + extraBphsYogas + completeBphsYogas).distinctBy { it.id }
        val temperament = BphsYogaAndPhalaEngine.computeTemperamentAndJaiminiPhala(
            planets = planets,
            shadbala = shadbala,
            karakamsha = jaiminiFull.karakamsha,
            upapadaSignIndex = jaiminiFull.upapadaLagnaSignIndex
        )

        // =====================================================================
        // BPHS PHASE 4: BIRTH DOSHAS, AYURDAYA, SHAPA, STRI JATAKA, REMEDIES
        // =====================================================================
        val birthDoshas = BphsDiagnosticsAndRemediesEngine.computeBirthDoshas(
            lagnaLongitude = sidAsc,
            planets = planets,
            housesD1 = housesD1,
            isMoonWaxing = isMoonWaxing
        )
        val ayurdaya = BphsDiagnosticsAndRemediesEngine.computeAyurdayaAndMaraka(
            lagnaLongitude = sidAsc,
            planets = planets,
            housesD1 = housesD1,
            detailedShadbala = detailedShadbala,
            functionalNature = functionalNature,
            specialLagnas = specialLagnas,
            ashtakavargaExtended = ashtakavargaExtended,
            isMoonWaxing = isMoonWaxing
        )
        val shapas = BphsDiagnosticsAndRemediesEngine.computeShapas(planets, housesD1)
        val striJataka = BphsDiagnosticsAndRemediesEngine.computeStriJataka(
            gender = input.gender.name,
            lagnaLongitude = sidAsc,
            planets = planets,
            housesD1 = housesD1
        )
        val shantiRemedies = BphsDiagnosticsAndRemediesEngine.computeShantiRemedies(
            planets = planets,
            detailedShadbala = detailedShadbala,
            birthDoshas = birthDoshas,
            activeAntardashaId = fiveLevelDasha.antardashaId
        )

        // =====================================================================
        // BPHS PHASES 5-8: COMPLETE DASHAS, 81 AD PHALA, 16-VARGA, PRASTARA,
        // PINDA TRIGGERS, SUDARSHANA VERDICTS, SAYANADI, HARANA & SHANTI VIDHI
        // =====================================================================
        val d12LagnaSign = vargas.firstOrNull { it.code.equals("D12", ignoreCase = true) }?.lagnaSignIndex ?: lagnaSign
        val conditionalDashas = BphsExtendedDashaEngine.computeConditionalDashas(
            siderealLagnaLon = sidAsc, lagnaSignIndex = lagnaSign,
            d9LagnaSignIndex = d9LagnaSign, d12LagnaSignIndex = d12LagnaSign,
            moonLongitude = moon.longitude, sunLongitude = sun.longitude,
            isDayBirth = solar.isDayBirth, planets = planets, housesD1 = housesD1,
            birthTimestampMs = birthMs, targetMs = targetMs
        )
        val rashiSpecialDashas = BphsExtendedDashaEngine.computeRashiAndSpecialDashas(
            lagnaSignIndex = lagnaSign, planets = planets, specialLagnas = specialLagnas,
            ayurdaya = ayurdaya, birthTimestampMs = birthMs, targetMs = targetMs
        )
        val kalachakraAmsaPhalas = BphsExtendedDashaEngine.computeKalachakraAntardashaAndPhala(kalachakraDasha, targetMs)
        val activeDetailedAdPhala = BphsDashaPhalaLibrary.evaluateDetailedPair(
            mahaId = fiveLevelDasha.mahadashaId, antarId = fiveLevelDasha.antardashaId,
            planets = planets, shadbala = shadbala, maitri = maitri, lagnaSignIndex = lagnaSign
        )
        val houseLordDashaPhalas = BphsDashaPhalaLibrary.computeHouseLordDashaPhalas(functionalNature)
        val rootMahadashaNodes = BphsExtendedDashaEngine.buildRootMahadashaNodes(moon.longitude, birthMs, targetMs)

        val vargaDomainReadings = BphsVargaAndBhavaDepthEngine.computeVargaDomainReadings(vargas, planets)
        val rashiDrishtiMatrix = BphsVargaAndBhavaDepthEngine.computeRashiDrishtiMatrix(planets)
        val upagrahaHousePhalas = BphsVargaAndBhavaDepthEngine.computeUpagrahaHousePhalas(upagrahas)
        val (arudhaUpapadaPhala, karakamshaHousePhalas) = BphsVargaAndBhavaDepthEngine.computeArudhaUpapadaAndKarakamsha(
            arudhaLagnaSignIndex = arudhaLagna, upapadaSignIndex = jaiminiFull.upapadaLagnaSignIndex,
            karakamsha = jaiminiFull.karakamsha, planets = planets, isMoonWaxing = isMoonWaxing
        )
        val specialHouseCombinations = BphsVargaAndBhavaDepthEngine.computeSpecialHouseCombinations(planets, housesD1)

        val prastaraGrids = BphsPrastaraAndSudarshanaEngine.computePrastaraGrids(planets, lagnaSign)
        val planetAvPhalas = BphsPrastaraAndSudarshanaEngine.computePlanetAshtakavargaPhalas(
            planets = planets, ashtakavarga = ashtakavarga, extendedAv = ashtakavargaExtended,
            targetDate = targetDate, ayanamsha = input.ayanamsha
        )
        val avLongevity = BphsPrastaraAndSudarshanaEngine.computeAshtakavargaLongevityAndDirections(
            ashtakavarga = ashtakavarga, extendedAv = ashtakavargaExtended, lagnaSignIndex = lagnaSign
        )
        val sudarshanaVerdicts = BphsPrastaraAndSudarshanaEngine.computeSudarshanaHouseVerdicts(
            planets = planets, lagnaSignIndex = lagnaSign, moonSignIndex = moon.signIndex,
            sunSignIndex = sun.signIndex, isMoonWaxing = isMoonWaxing
        )
        val sayanadiReadings = BphsPrastaraAndSudarshanaEngine.computeSayanadiDetailedReadings(
            planets = planets, avasthas = avasthas, moonNakshatra = moon.nakshatraNumber
        )

        val haranaAyurdaya = BphsRitualsSamudrikaAndBtrEngine.computeHaranaAyurdayaAndVishaKanya(
            input = input, siderealLagnaLon = sidAsc, planets = planets,
            housesD1 = housesD1, isMoonWaxing = isMoonWaxing
        )
        val samudrikaTraits = BphsRitualsSamudrikaAndBtrEngine.getSamudrikaCatalog()
        val shantiVidhiProtocols = BphsRitualsSamudrikaAndBtrEngine.computeShantiVidhiProtocols(birthDoshas)

        // =====================================================================
        // BPHS PHASES 9–12: SHLOKA LIBRARIES, MICRO-DIGNITIES, DEVATAS,
        // BALARISHTA, D30 STRI JATAKA, CHALIT/DUAL WHEEL/GATI/SHODHANA
        // =====================================================================
        val planetInHousePhalas = BphsShlokaLibraryAndGlossaryEngine.computePlanetInHousePhalas(planets)
        val lagnaAndPadaProfile = BphsShlokaLibraryAndGlossaryEngine.computeLagnaAndPadaProfile(
            lagnaSignIndex = lagnaSign,
            moonNakshatraNumber = moon.nakshatraNumber,
            moonPada = moon.pada,
            moonNavamshaSignIndex = moon.signD9
        )
        val chartSwarupa = BphsShlokaLibraryAndGlossaryEngine.computeChartSwarupaProfile(
            lagnaSignIndex = lagnaSign,
            moonSignIndex = moon.signIndex,
            atmakarakaPlanetId = jaiminiFull.karakamsha.atmakarakaPlanetId
        )
        val yoginiAndCharaPhala = BphsShlokaLibraryAndGlossaryEngine.computeYoginiAndCharaPhala(
            yoginiDashas = yoginiDashas,
            charaDashas = jaiminiFull.charaDashas,
            lagnaSignIndex = lagnaSign
        )
        val vaisheshikamsas = BphsMicroDignityAndSpecialChaptersEngine.computeVaisheshikamsas(planets, vargas)
        val sensitivePoints = BphsMicroDignityAndSpecialChaptersEngine.computeSensitiveVargaPoints(
            siderealLagnaLon = sidAsc,
            planets = planets,
            gochar = gocharReport
        )
        val grahaYuddha = BphsMicroDignityAndSpecialChaptersEngine.computeGrahaYuddhaEvents(planets)
        val devataGuidance = BphsMicroDignityAndSpecialChaptersEngine.computeDevataGuidance(
            planets = planets,
            karakamsha = jaiminiFull.karakamsha,
            charaKarakas = jaiminiKarakas,
            lagnaSignIndex = lagnaSign
        )
        val balarishtaAudit = BphsMicroDignityAndSpecialChaptersEngine.computeBalarishtaAudit(
            planets = planets,
            housesD1 = housesD1,
            isMoonWaxing = isMoonWaxing
        )
        val striJatakaD30 = BphsMicroDignityAndSpecialChaptersEngine.computeStriJatakaD30Reading(
            siderealLagnaLon = sidAsc,
            planets = planets,
            housesD1 = housesD1
        )
        val nashtaFullSteps = BphsMicroDignityAndSpecialChaptersEngine.computeNashtaJatakaFullSteps(
            siderealLagnaLon = sidAsc,
            sunLon = sun.longitude,
            moonLon = moon.longitude
        )
        val chalitShifts = BphsVisualDataAndShodhanaEngine.computeChalitShifts(planets, chalitMap)
        val dualWheelTransits = BphsVisualDataAndShodhanaEngine.computeDualWheelTransits(
            natalPlanets = planets,
            lagnaSignIndex = lagnaSign,
            moonSignIndex = moon.signIndex,
            gochar = gocharReport,
            prastaraGrids = prastaraGrids,
            sensitivePoints = sensitivePoints
        )
        val kalachakraGati = BphsVisualDataAndShodhanaEngine.computeKalachakraGati(kalachakraDasha)
        val shodhanaTables = BphsVisualDataAndShodhanaEngine.computeAllShodhanaTables(
            planets = planets,
            lagnaSignIndex = lagnaSign,
            prastaraGrids = prastaraGrids
        )

        val encyclopedic = BphsEncyclopedicReport(
            planetInHousePhalas = planetInHousePhalas,
            lagnaAndPadaProfile = lagnaAndPadaProfile,
            chartSwarupa = chartSwarupa,
            yoginiAndCharaPhala = yoginiAndCharaPhala,
            vaisheshikamsas = vaisheshikamsas,
            sensitiveVargaPoints = sensitivePoints,
            grahaYuddhaEvents = grahaYuddha,
            devataGuidance = devataGuidance,
            balarishtaAudit = balarishtaAudit,
            striJatakaD30 = striJatakaD30,
            nashtaJatakaFullSteps = nashtaFullSteps,
            chalitShifts = chalitShifts,
            dualWheelTransits = dualWheelTransits,
            kalachakraGati = kalachakraGati,
            shodhanaTables = shodhanaTables
        )

        val extendedReport = BphsExtendedReport(
            conditionalDashas = conditionalDashas,
            rashiSpecialDashas = rashiSpecialDashas,
            kalachakraAmsaPhalas = kalachakraAmsaPhalas,
            activeDetailedAntardashaPhala = activeDetailedAdPhala,
            houseLordDashaPhalas = houseLordDashaPhalas,
            rootMahadashaNodes = rootMahadashaNodes,
            vargaDomainReadings = vargaDomainReadings,
            rashiDrishtiMatrix = rashiDrishtiMatrix,
            upagrahaHousePhalas = upagrahaHousePhalas,
            karakamshaHousePhalas = karakamshaHousePhalas,
            arudhaUpapadaPhala = arudhaUpapadaPhala,
            specialHouseCombinations = specialHouseCombinations,
            prastaraGrids = prastaraGrids,
            planetAshtakavargaPhalas = planetAvPhalas,
            ashtakavargaLongevity = avLongevity,
            sudarshanaHouseVerdicts = sudarshanaVerdicts,
            sayanadiDetailedReadings = sayanadiReadings,
            haranaAyurdaya = haranaAyurdaya,
            samudrikaTraits = samudrikaTraits,
            shantiVidhiProtocols = shantiVidhiProtocols,
            encyclopedic = encyclopedic
        )

        val bphsReport = BphsFullReport(
            config = bphsConfig,
            sripatiCusps = sripatiCusps,
            chalitHouseByPlanet = chalitMap,
            panchadhaMaitri = maitri,
            planetaryProfiles = profiles,
            upagrahas = upagrahas,
            specialLagnas = specialLagnas,
            nishekaLagna = nishekaLagna,
            vimshopakaBala = vimshopaka,
            detailedShadbala = detailedShadbala,
            sphutaDrishti = sphutaDrishti,
            argalas = argalas,
            planetaryAvasthas = avasthas,
            ashtakavargaExtended = ashtakavargaExtended,
            activeFiveLevelDasha = fiveLevelDasha,
            yoginiDashas = yoginiDashas,
            ashtottariEligible = ashtottariEligible,
            ashtottariReasonEn = ashtottariReason.first,
            ashtottariReasonHi = ashtottariReason.second,
            ashtottariDashas = ashtottariDashas,
            kalachakraDasha = kalachakraDasha,
            sthiraDashas = sthiraDashas,
            shoolaDashas = shoolaDashas,
            activeDashaPhala = activeDashaPhala,
            sudarshanaChakra = sudarshanaChakra,
            grahaRashmi = grahaRashmi,
            totalGrahaRashmi = totalGrahaRashmi,
            kakshyaGochar = kakshyaGochar,
            functionalNature = functionalNature,
            bhavaPhalas = bhavaPhalas,
            temperament = temperament,
            birthDoshas = birthDoshas,
            ayurdaya = ayurdaya,
            shapas = shapas,
            striJataka = striJataka,
            shantiRemedies = shantiRemedies,
            extended = extendedReport
        )

        val jd = t.ut + 2451545.0
        val hashSrc = "${birthMs}|${input.location.latitude}|${input.location.longitude}|${input.ayanamsha.apiKey}|$lagnaSign|${bphsConfig.houseSystem}|${bphsConfig.gulikaMode}|${bphsConfig.charaKarakaScheme}"
        val digest = MessageDigest.getInstance("SHA-256").digest(hashSrc.toByteArray()).joinToString("") { "%02x".format(it) }.take(12).uppercase()
        val audit = KundliCalculationAudit(
            julianDay = round(jd * 100000.0) / 100000.0,
            lstDeg = round(lstDeg * 1000.0) / 1000.0,
            ayanamshaModel = input.ayanamsha.displayLabel,
            ayanamshaDeg = round(ayanDeg * 10000.0) / 10000.0,
            latitude = input.location.latitude,
            longitude = input.location.longitude,
            timezone = input.location.timezone,
            chartHash = digest
        )

        return KundliReport(
            input = input,
            ayanamshaDeg = ayanDeg,
            lagnaLongitude = sidAsc,
            lagnaSignIndex = lagnaSign,
            lagnaDegreeInSign = lagnaDegInSign,
            lagnaDms = formatDms(lagnaDegInSign),
            lagnaNakshatraNumber = lagnaNak,
            lagnaPada = lagnaPada,
            navamshaLagnaSignIndex = d9LagnaSign,
            moonSignIndex = moon.signIndex,
            moonNakshatraNumber = moon.nakshatraNumber,
            moonPada = moon.pada,
            sunSignIndex = sun.signIndex,
            planets = planets,
            housesD1 = housesD1,
            housesD9 = housesD9,
            vargas = vargas,
            vimshottariDashas = dashas,
            currentMahadashaLabelEn = currentMahaEn,
            currentMahadashaLabelHi = currentMahaHi,
            shadbala = shadbala,
            ashtakavarga = ashtakavarga,
            kpTable = kpFull.planetEntries,
            jaiminiKarakas = jaiminiKarakas,
            arudhaLagnaSignIndex = arudhaLagna,
            gocharEffects = gocharReport.transits,
            doshas = doshas,
            yogas = mergedYogas,
            bhavaBala = bhavaBala,
            kpCusps = kpFull.cusps,
            kpRulingPlanets = kpFull.rulingPlanets,
            arudhaPadas = jaiminiFull.arudhaPadas,
            upapadaLagnaSignIndex = jaiminiFull.upapadaLagnaSignIndex,
            karakamsha = jaiminiFull.karakamsha,
            jaiminiRashiDrishti = jaiminiFull.rashiDrishti,
            charaDashas = jaiminiFull.charaDashas,
            sadeSatiPhaseEn = gocharReport.sadeSatiPhaseEn,
            sadeSatiPhaseHi = gocharReport.sadeSatiPhaseHi,
            sadeSatiDescEn = gocharReport.sadeSatiDescEn,
            sadeSatiDescHi = gocharReport.sadeSatiDescHi,
            audit = audit,
            birthBalanceEn = balanceEn,
            birthBalanceHi = balanceHi,
            bphs = bphsReport
        )
    }

    /**
     * Lightweight recomputation of date-dependent BPHS layers (5-level Vimshottari, Multi-Dashas,
     * Active Dasha Phala, Sudarshana Chakra, Kakshya Gochar, and active Shanti remedies)
     * whenever the user changes the global date switcher.
     */
    fun computeDateDependentBphs(report: KundliReport, targetDate: LocalDate): KundliReport {
        val existingBphs = report.bphs ?: return compute(report.input, targetDate = targetDate)
        val input = report.input
        val zone = TimeFormatters.safeZoneId(input.location.timezone)
        val ldt = LocalDateTime.of(
            input.year.coerceIn(1900, 2100),
            input.month.coerceIn(1, 12),
            input.day.coerceIn(1, 28),
            input.hour.coerceIn(0, 23),
            input.minute.coerceIn(0, 59)
        )
        val safeDay = input.day.coerceIn(1, ldt.toLocalDate().lengthOfMonth())
        val birthZdt = ZonedDateTime.of(input.year, input.month, safeDay, input.hour, input.minute, input.second.coerceIn(0, 59), 0, zone)
        val birthDate = birthZdt.toLocalDate()
        val birthMs = birthZdt.toInstant().toEpochMilli()
        val targetMs = targetDate.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

        val moon = report.planets.first { it.id == "moon" }
        val sun = report.planets.first { it.id == "sun" }
        val isDayBirth = input.hour in 6..17

        val fiveLevel = BphsMultiDashaAndSudarshanaEngine.computeActiveFiveLevelVimshottari(
            moonLongitude = moon.longitude,
            birthTimestampMs = birthMs,
            targetDate = targetDate
        )
        val yogini = BphsMultiDashaAndSudarshanaEngine.computeYoginiDasha(moon.longitude, birthMs, targetMs)
        val (_, _, ashtottari) = BphsMultiDashaAndSudarshanaEngine.computeAshtottariDasha(
            moonLongitude = moon.longitude,
            sunLongitude = sun.longitude,
            planets = report.planets,
            lagnaSignIndex = report.lagnaSignIndex,
            isDayBirth = isDayBirth,
            birthTimestampMs = birthMs,
            targetMs = targetMs
        )
        val kalachakra = BphsMultiDashaAndSudarshanaEngine.computeKalachakraDasha(moon.longitude, birthMs, targetMs)
        val (sthira, shoola) = BphsMultiDashaAndSudarshanaEngine.computeSthiraAndShoolaDashas(
            lagnaSignIndex = report.lagnaSignIndex,
            planets = report.planets,
            birthTimestampMs = birthMs,
            targetMs = targetMs
        )
        val dashaPhala = BphsMultiDashaAndSudarshanaEngine.evaluateDashaPhala(
            mahaId = fiveLevel.mahadashaId,
            antarId = fiveLevel.antardashaId,
            planets = report.planets,
            shadbala = report.shadbala,
            vimshopaka = existingBphs.vimshopakaBala,
            avasthas = existingBphs.planetaryAvasthas,
            maitri = existingBphs.panchadhaMaitri,
            lagnaSignIndex = report.lagnaSignIndex
        )
        val sudarshana = BphsMultiDashaAndSudarshanaEngine.computeSudarshanaChakra(
            birthDate = birthDate,
            targetDate = targetDate,
            lagnaSignIndex = report.lagnaSignIndex,
            moonSignIndex = moon.signIndex,
            sunSignIndex = sun.signIndex
        )
        val kakshya = BphsMultiDashaAndSudarshanaEngine.computeKakshyaGochar(
            natalPlanets = report.planets,
            lagnaSignIndex = report.lagnaSignIndex,
            ashtakavarga = report.ashtakavarga,
            targetDate = targetDate,
            ayanamsha = input.ayanamsha
        )
        val remedies = BphsDiagnosticsAndRemediesEngine.computeShantiRemedies(
            planets = report.planets,
            detailedShadbala = existingBphs.detailedShadbala,
            birthDoshas = existingBphs.birthDoshas,
            activeAntardashaId = fiveLevel.antardashaId
        )
        val refreshedGochar = KundliRulesAndGocharEngine.computeGocharForDate(
            natalMoonSignIndex = report.moonSignIndex,
            natalLagnaSignIndex = report.lagnaSignIndex,
            transitDate = targetDate,
            ayanamsha = input.ayanamsha
        )
        val refreshedExtended = existingBphs.extended?.let { ext ->
            val d12Lagna = report.vargas.firstOrNull { it.code.equals("D12", ignoreCase = true) }?.lagnaSignIndex ?: report.lagnaSignIndex
            val refreshedSensitive = BphsMicroDignityAndSpecialChaptersEngine.computeSensitiveVargaPoints(
                siderealLagnaLon = report.lagnaLongitude,
                planets = report.planets,
                gochar = refreshedGochar
            )
            val refreshedDual = BphsVisualDataAndShodhanaEngine.computeDualWheelTransits(
                natalPlanets = report.planets,
                lagnaSignIndex = report.lagnaSignIndex,
                moonSignIndex = report.moonSignIndex,
                gochar = refreshedGochar,
                prastaraGrids = ext.prastaraGrids,
                sensitivePoints = refreshedSensitive
            )
            val refreshedEnc = ext.encyclopedic?.copy(
                yoginiAndCharaPhala = BphsShlokaLibraryAndGlossaryEngine.computeYoginiAndCharaPhala(
                    yoginiDashas = yogini,
                    charaDashas = report.charaDashas,
                    lagnaSignIndex = report.lagnaSignIndex
                ),
                sensitiveVargaPoints = refreshedSensitive,
                dualWheelTransits = refreshedDual,
                kalachakraGati = BphsVisualDataAndShodhanaEngine.computeKalachakraGati(kalachakra)
            )
            ext.copy(
                conditionalDashas = BphsExtendedDashaEngine.computeConditionalDashas(
                    siderealLagnaLon = report.lagnaLongitude, lagnaSignIndex = report.lagnaSignIndex,
                    d9LagnaSignIndex = report.navamshaLagnaSignIndex, d12LagnaSignIndex = d12Lagna,
                    moonLongitude = moon.longitude, sunLongitude = sun.longitude,
                    isDayBirth = isDayBirth, planets = report.planets, housesD1 = report.housesD1,
                    birthTimestampMs = birthMs, targetMs = targetMs
                ),
                rashiSpecialDashas = BphsExtendedDashaEngine.computeRashiAndSpecialDashas(
                    lagnaSignIndex = report.lagnaSignIndex, planets = report.planets,
                    specialLagnas = existingBphs.specialLagnas, ayurdaya = existingBphs.ayurdaya,
                    birthTimestampMs = birthMs, targetMs = targetMs
                ),
                kalachakraAmsaPhalas = BphsExtendedDashaEngine.computeKalachakraAntardashaAndPhala(kalachakra, targetMs),
                activeDetailedAntardashaPhala = BphsDashaPhalaLibrary.evaluateDetailedPair(
                    mahaId = fiveLevel.mahadashaId, antarId = fiveLevel.antardashaId,
                    planets = report.planets, shadbala = report.shadbala,
                    maitri = existingBphs.panchadhaMaitri, lagnaSignIndex = report.lagnaSignIndex
                ),
                rootMahadashaNodes = BphsExtendedDashaEngine.buildRootMahadashaNodes(moon.longitude, birthMs, targetMs),
                encyclopedic = refreshedEnc
            )
        }

        return report.copy(
            currentMahadashaLabelEn = "${fiveLevel.mahadashaEn} / ${fiveLevel.antardashaEn} / ${fiveLevel.pratyantardashaEn} (${fiveLevel.targetDateIso})",
            currentMahadashaLabelHi = "${fiveLevel.mahadashaHi} / ${fiveLevel.antardashaHi} / ${fiveLevel.pratyantardashaHi} (${fiveLevel.targetDateIso})",
            bphs = existingBphs.copy(
                activeFiveLevelDasha = fiveLevel,
                yoginiDashas = yogini,
                ashtottariDashas = ashtottari,
                kalachakraDasha = kalachakra,
                sthiraDashas = sthira,
                shoolaDashas = shoola,
                activeDashaPhala = dashaPhala,
                sudarshanaChakra = sudarshana,
                kakshyaGochar = kakshya,
                shantiRemedies = remedies,
                extended = refreshedExtended
            )
        )
    }

    private fun calculateTropicalAscendantAndLst(t: Time, lat: Double, lon: Double): Pair<Double, Double> {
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

        val num = cos(lstRad)
        val den = -(sin(lstRad) * cos(epsRad) + tan(latRad) * sin(epsRad))
        var ascRad = atan2(num, den)
        if (ascRad < 0) ascRad += 2.0 * PI
        return (ascRad * 180.0 / PI) to lstDeg
    }

    private fun nakshatraAndPada(lon: Double): Pair<Int, Int> {
        val exact = AyanamshaAndSolvers.normalizeDegrees(lon) / (360.0 / 27.0)
        val idx = floor(exact).toInt().coerceIn(0, 26)
        val pada = floor((exact - idx) * 4.0).toInt().coerceIn(0, 3) + 1
        return (idx + 1) to pada
    }

    private fun formatDms(deg: Double): String {
        val d = floor(deg).toInt()
        val mExact = (deg - d) * 60.0
        val m = floor(mExact).toInt()
        val s = floor((mExact - m) * 60.0).toInt()
        return "%02d°%02d'%02d\"".format(d, m, s)
    }
}
