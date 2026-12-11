package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.BirthCircumstanceFlags
import com.mahavtaar.panchanga.domain.model.BirthGender
import com.mahavtaar.panchanga.domain.model.BphsCalculationConfig
import com.mahavtaar.panchanga.domain.model.BphsCharaKarakaScheme
import com.mahavtaar.panchanga.domain.model.BphsGulikaMode
import com.mahavtaar.panchanga.domain.model.BphsHouseSystem
import com.mahavtaar.panchanga.domain.model.CityLocation
import com.mahavtaar.panchanga.domain.model.CoordinateSelection
import com.mahavtaar.panchanga.domain.model.KundliBirthInput
import com.mahavtaar.panchanga.domain.model.SavedKundliChart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BphsCompleteEngineTest {

    private val delhi = CityLocation(
        name = "New Delhi",
        country = "India",
        latitude = 28.6139,
        longitude = 77.2090,
        timezone = "Asia/Kolkata"
    )

    private val sampleBirth = KundliBirthInput(
        name = "Parashara Native",
        gender = BirthGender.FEMALE,
        year = 1995,
        month = 8,
        day = 15,
        hour = 10,
        minute = 30,
        second = 0,
        location = delhi,
        ayanamsha = CoordinateSelection.CITRA
    )

    @Test
    fun phase1_coreMathStrengthVargasAvasthasAndConfigTogglesWorkAccurately() {
        val targetDate = LocalDate.of(2026, 6, 15)
        val defaultReport = KundliAstrologyEngine.compute(
            input = sampleBirth,
            bphsConfig = BphsCalculationConfig(),
            targetDate = targetDate
        )
        val bphs = defaultReport.bphs
        assertNotNull("BPHS full report must be attached", bphs)
        bphs!!

        // Sripati cusps: 12 houses, exact Madhyas
        assertEquals(12, bphs.sripatiCusps.size)
        assertEquals(9, bphs.chalitHouseByPlanet.size)
        // 7x7 Panchadha Maitri (42 ordered pairs excluding self)
        assertEquals(42, bphs.panchadhaMaitri.size)
        // 9 Classical Planetary Profiles
        assertEquals(9, bphs.planetaryProfiles.size)
        // 11 Upagrahas & Aprakasha Grahas
        assertEquals(11, bphs.upagrahas.size)
        assertTrue(bphs.upagrahas.any { it.id == "gulika" })
        assertTrue(bphs.upagrahas.any { it.id == "dhooma" })
        // 7 Special Lagnas + Nisheka
        assertEquals(7, bphs.specialLagnas.size)
        assertNotNull(bphs.nishekaLagna)
        assertTrue(bphs.nishekaLagna!!.gestationMonths in 8.0..12.0)

        // 4-Scheme Vimshopaka Bala (0..20) & D60 Shashtyamsha
        assertEquals(7, bphs.vimshopakaBala.size)
        bphs.vimshopakaBala.forEach { v ->
            assertTrue("Shadvarga in 0..20", v.shadvarga in 0.0..20.0)
            assertTrue("Saptavarga in 0..20", v.saptavarga in 0.0..20.0)
            assertTrue("Dashavarga in 0..20", v.dashavarga in 0.0..20.0)
            assertTrue("Shodashavarga in 0..20", v.shodashavarga in 0.0..20.0)
            assertTrue("D60 # in 1..60", v.shashtyamshaNumber in 1..60)
        }

        // Detailed 6-part Shadbala & Ishta/Kashta
        assertEquals(7, bphs.detailedShadbala.size)
        bphs.detailedShadbala.forEach { sb ->
            assertTrue("Total virupas > 0", sb.totalVirupas > 0.0)
            assertTrue("Ishta in 0..60", sb.ishtaPhala in 0.0..60.1)
            assertTrue("Kashta in 0..60", sb.kashtaPhala in 0.0..60.1)
        }

        // Argala & 5-system Avasthas
        assertEquals(12, bphs.argalas.size)
        assertEquals(9, bphs.planetaryAvasthas.size)
        bphs.planetaryAvasthas.forEach { av ->
            assertTrue("Sayanadi in 1..12", av.sayanadiIndex in 1..12)
        }

        // Ashtakavarga Extended (Lagna BAV + 7 Planet Pindas)
        val avExt = bphs.ashtakavargaExtended
        assertNotNull(avExt)
        assertEquals(12, avExt!!.lagnaBhinnashtakavarga.size)
        assertEquals(7, avExt.planetPindas.size)

        // Verify Config Toggles (Whole Sign, Gulika End, 8 Chara Karakas)
        val altConfig = BphsCalculationConfig(
            houseSystem = BphsHouseSystem.WHOLE_SIGN,
            gulikaMode = BphsGulikaMode.SATURN_SEGMENT_END,
            charaKarakaScheme = BphsCharaKarakaScheme.EIGHT_PLANETS_WITH_RAHU
        )
        val altReport = KundliAstrologyEngine.compute(sampleBirth, bphsConfig = altConfig, targetDate = targetDate)
        assertEquals(7, defaultReport.jaiminiKarakas.size)
        assertEquals(8, altReport.jaiminiKarakas.size)
        assertTrue(altReport.jaiminiKarakas.any { it.code == "PiK" })
        assertNotEquals(defaultReport.audit?.chartHash, altReport.audit?.chartHash)
        val gStart = bphs.upagrahas.first { it.id == "gulika" }.longitude
        val gEnd = altReport.bphs!!.upagrahas.first { it.id == "gulika" }.longitude
        assertNotEquals(gStart, gEnd, 0.001)
    }

    @Test
    fun phase2_multiDashaSudarshanaRashmiAndDateSyncWork() {
        val date1 = LocalDate.of(2026, 6, 15)
        val date2 = LocalDate.of(2028, 9, 20)
        val report1 = KundliAstrologyEngine.compute(sampleBirth, targetDate = date1)
        val bphs1 = report1.bphs!!

        // 5-level Vimshottari
        val chain1 = bphs1.activeFiveLevelDasha
        assertNotNull(chain1)
        assertEquals("2026-06-15", chain1!!.targetDateIso)
        assertEquals(9, chain1.sookshmaSiblings.size)
        assertEquals(9, chain1.pranaSiblings.size)

        // Multi-Dashas
        assertEquals(24, bphs1.yoginiDashas.size)
        assertEquals(8, bphs1.ashtottariDashas.size)
        assertNotNull(bphs1.kalachakraDasha)
        assertEquals(9, bphs1.kalachakraDasha!!.periods.size)
        assertEquals(12, bphs1.sthiraDashas.size)
        assertEquals(12, bphs1.shoolaDashas.size)
        assertNotNull(bphs1.activeDashaPhala)

        // Sudarshana, Graha Rashmi, Kakshya Gochar
        assertNotNull(bphs1.sudarshanaChakra)
        assertEquals(7, bphs1.grahaRashmi.size)
        assertTrue(bphs1.totalGrahaRashmi > 0.0)
        assertEquals(7, bphs1.kakshyaGochar.size)

        // Lightweight Date-Dependent Recompute updates Sudarshana & 5-Level Dasha
        val report2 = KundliAstrologyEngine.computeDateDependentBphs(report1, date2)
        val bphs2 = report2.bphs!!
        assertEquals("2028-09-20", bphs2.activeFiveLevelDasha!!.targetDateIso)
        assertTrue(bphs2.sudarshanaChakra!!.runningYear > bphs1.sudarshanaChakra!!.runningYear)
    }

    @Test
    fun phase3And4_yogasBhavaPhalaDoshasAyurdayaStriJatakaRemediesAndNashtaJataka() {
        val report = KundliAstrologyEngine.compute(sampleBirth, targetDate = LocalDate.of(2026, 6, 15))
        val bphs = report.bphs!!

        // Phase 3: Functional Nature, 12 Bhava Phalas, 50+ Yogas, Temperament
        assertEquals(7, bphs.functionalNature.size)
        assertEquals(12, bphs.bhavaPhalas.size)
        assertTrue("Merged canonical + BPHS yogas should be rich (>= 35)", report.yogas.size >= 35)
        assertNotNull(bphs.temperament)

        // Verify Taurus Lagna Yogakaraka is Saturn (BPHS Ch. 34)
        val taurusFunc = BphsYogaAndPhalaEngine.computeFunctionalNature(1)
        assertTrue(taurusFunc.first { it.planetId == "saturn" }.isYogakaraka)

        // Phase 4: Birth Doshas, Ayurdaya, Shapas, Stri Jataka, Shanti Remedies
        assertEquals(8, bphs.birthDoshas.size)
        val ay = bphs.ayurdaya
        assertNotNull(ay)
        assertTrue(ay!!.pindayuYears in 18.0..120.0)
        assertTrue(ay.nisargayuYears in 18.0..120.0)
        assertTrue(ay.amsayuYears in 18.0..120.0)
        assertTrue(ay.educationalDisclaimerEn.contains("Educational", ignoreCase = true))

        assertEquals(6, bphs.shapas.size)
        assertNotNull(bphs.striJataka)
        assertTrue(bphs.striJataka!!.isFemaleChart)
        assertTrue(bphs.shantiRemedies.isNotEmpty())
        assertTrue(bphs.shantiRemedies.all { it.mantraDevanagari.isNotBlank() && it.japaCount > 0 })

        // Nashta Jataka Prashna
        val nj = BphsYogaAndPhalaEngine.computeNashtaJataka(delhi, CoordinateSelection.CITRA)
        assertTrue(nj.inferredJanmaLagnaSignIndex in 0..11)
        assertTrue(nj.inferredMoonSignIndex in 0..11)
    }

    @Test
    fun phase5To8_extendedDashasYogasPrastaraHaranaVidhiBtrAndNatalOverlay() {
        val targetDate = LocalDate.of(2026, 6, 15)
        val report = KundliAstrologyEngine.compute(sampleBirth, targetDate = targetDate)
        val ext = report.bphs?.extended
        assertNotNull("BphsExtendedReport must be populated", ext)
        ext!!

        // Phase 5: All 8 Conditional Dashas + 11 Rashi/Special Dashas + Kalachakra + 81-Pair + 5-Level Lazy Expansion
        assertEquals(8, ext.conditionalDashas.size)
        assertEquals(11, ext.rashiSpecialDashas.size)
        assertTrue(ext.kalachakraAmsaPhalas.isNotEmpty())
        assertNotNull(ext.activeDetailedAntardashaPhala)
        assertEquals(7, ext.houseLordDashaPhalas.size)
        assertEquals(9, ext.rootMahadashaNodes.size)

        // Lazy 5-level drill-down: MD -> AD -> PD -> SD -> Prana
        val rootMd = ext.rootMahadashaNodes.first()
        val targetMs = System.currentTimeMillis()
        val ads = BphsExtendedDashaEngine.expandVimshottariSubLevel(rootMd, targetMs)
        assertEquals(9, ads.size)
        assertEquals(2, ads.first().level)
        val pds = BphsExtendedDashaEngine.expandVimshottariSubLevel(ads.first(), targetMs)
        assertEquals(9, pds.size)
        assertEquals(3, pds.first().level)
        val sds = BphsExtendedDashaEngine.expandVimshottariSubLevel(pds.first(), targetMs)
        assertEquals(9, sds.size)
        assertEquals(4, sds.first().level)
        val pranas = BphsExtendedDashaEngine.expandVimshottariSubLevel(sds.first(), targetMs)
        assertEquals(9, pranas.size)
        assertEquals(5, pranas.first().level)

        // 81-pair Dasha Phala evaluation
        val pairPhala = BphsDashaPhalaLibrary.evaluateDetailedPair(
            mahaId = "jupiter",
            antarId = "venus",
            planets = report.planets,
            shadbala = report.shadbala,
            maitri = report.bphs!!.panchadhaMaitri,
            lagnaSignIndex = report.lagnaSignIndex
        )
        assertTrue(pairPhala.beneficEffectEn.isNotBlank() && pairPhala.remedyHi.isNotBlank())

        // Phase 6: 16 Varga Domain Readings, 12 Rashi Drishti, 11 Upagraha Phalas, 12 Karakamsha, Arudha, 75+ Merged Yogas
        assertEquals(16, ext.vargaDomainReadings.size)
        assertEquals(12, ext.rashiDrishtiMatrix.size)
        assertEquals(11, ext.upagrahaHousePhalas.size)
        assertEquals(12, ext.karakamshaHousePhalas.size)
        assertNotNull(ext.arudhaUpapadaPhala)
        assertTrue("Merged yoga matrix should contain >= 75 yogas (found ${report.yogas.size})", report.yogas.size >= 75)

        // Phase 7: 7 Prastara 8x12 Grids summing to exact 337 bindus, 7 Pinda Phalas, AV Longevity, 12 Sudarshana Verdicts, 9 Sayanadi
        assertEquals(7, ext.prastaraGrids.size)
        assertEquals(337, ext.prastaraGrids.sumOf { it.totalBindus })
        ext.prastaraGrids.forEach { grid ->
            assertEquals(8, grid.rows.size)
            grid.rows.forEach { row -> assertEquals(12, row.bindusBySign.size) }
        }
        assertEquals(7, ext.planetAshtakavargaPhalas.size)
        assertNotNull(ext.ashtakavargaLongevity)
        assertEquals(12, ext.sudarshanaHouseVerdicts.size)
        assertEquals(9, ext.sayanadiDetailedReadings.size)

        // Phase 8: Harana Ayurdaya, Samudrika, Shanti Vidhi Protocols with Circumstances, Interactive Nashta Jataka, BTR, NatalDailyOverlay
        assertNotNull(ext.haranaAyurdaya)
        assertTrue(ext.samudrikaTraits.size >= 10)
        assertTrue(ext.shantiVidhiProtocols.isNotEmpty())

        val flags = BirthCircumstanceFlags(daughterAfterThreeSons = true, twinOrUnusualDelivery = true)
        val triggeredVidhi = BphsRitualsSamudrikaAndBtrEngine.computeShantiVidhiProtocols(
            birthDoshas = report.bphs!!.birthDoshas,
            flags = flags
        )
        assertTrue(triggeredVidhi.any { it.isTriggered && it.id == "vidhi_family_special" })

        val interactiveNj = BphsRitualsSamudrikaAndBtrEngine.computeInteractiveNashtaJataka(
            location = delhi,
            ayanamsha = CoordinateSelection.CITRA,
            queryTimestampMs = targetMs,
            directionIndex = 2,
            aksharaIndex = 4,
            limbIndex = 1
        )
        assertTrue(interactiveNj.inferredJanmaLagnaSignIndex in 0..11)

        val btr = BphsRitualsSamudrikaAndBtrEngine.computeBtrSnapshot(sampleBirth, offsetSeconds = 180, lifeEventYear = 2020)
        assertEquals(180, btr.offsetSeconds)
        assertTrue(btr.lifeEventDashaEn.isNotBlank())

        val savedChart = SavedKundliChart(
            id = 42L,
            input = sampleBirth,
            lagnaSignIndex = report.lagnaSignIndex,
            moonSignIndex = report.moonSignIndex,
            moonNakshatraNumber = report.moonNakshatraNumber,
            createdAtMs = 1000L,
            updatedAtMs = 1000L
        )
        val overlay = BphsRitualsSamudrikaAndBtrEngine.computeNatalDailyOverlay(savedChart, targetDate, CoordinateSelection.CITRA)
        assertEquals(42L, overlay.chartId)
        assertTrue(overlay.personalSavBindus in 10..60)
        assertTrue(overlay.chandrabalaHouse in 1..12)
    }

    @Test
    fun phase9To12_shlokaLibrariesMicroDignityVisualsShodhanaAndKundliMilan() {
        val targetDate = LocalDate.of(2026, 6, 15)
        val groomBirth = sampleBirth.copy(name = "Groom", gender = BirthGender.MALE, year = 1993, month = 4, day = 12, hour = 8, minute = 15)
        val brideBirth = sampleBirth.copy(name = "Bride", gender = BirthGender.FEMALE, year = 1995, month = 8, day = 15, hour = 10, minute = 30)

        val report = KundliAstrologyEngine.compute(brideBirth, targetDate = targetDate)
        val enc = report.bphs?.extended?.encyclopedic
        assertNotNull("BphsEncyclopedicReport must be populated", enc)
        enc!!

        // Phase 9: 144 Bhavesha distinct texts, 108 Planet-in-House, Lagna & 108 Pada, 81 Vimshottari pairs, Yogini/Chara, Swarupa, Glossary
        val uniqueBhavesha = (1..12).flatMap { l -> (1..12).map { p -> BphsShlokaLibraryAndGlossaryEngine.authenticBhaveshaVerse(l, p).first } }.toSet()
        assertEquals("All 144 Ch. 24 Bhavesha verses must be distinct", 144, uniqueBhavesha.size)
        assertEquals(9, enc.planetInHousePhalas.size)
        assertNotNull(enc.lagnaAndPadaProfile)
        assertNotNull(enc.yoginiAndCharaPhala)
        assertNotNull(enc.chartSwarupa)
        assertTrue("Glossary must have >= 20 entries", BphsShlokaLibraryAndGlossaryEngine.getBphsGlossary().size >= 20)
        val mdAdPair = BphsShlokaLibraryAndGlossaryEngine.authenticVimshottari81Pair("sun", "moon")
        assertTrue(mdAdPair.first.isNotBlank() && mdAdPair.second.isNotBlank())

        // Phase 10: Vaisheshikamsa, 64D9/22D3, Devatas, Balarishta/Arishta Bhanga, D30 Stri Jataka, Ch. 78 full steps
        assertEquals(7, enc.vaisheshikamsas.size)
        assertNotNull(enc.sensitiveVargaPoints)
        assertTrue(enc.sensitiveVargaPoints!!.kharaDrekkana22SignFromLagna in 0..11)
        assertTrue(enc.sensitiveVargaPoints!!.navamsha64SignFromLagna in 0..11)
        assertEquals(4, enc.devataGuidance.size)
        assertNotNull(enc.balarishtaAudit)
        assertTrue(enc.balarishtaAudit!!.items.isNotEmpty())
        assertNotNull(enc.striJatakaD30)
        assertNotNull(enc.nashtaJatakaFullSteps)
        assertTrue(enc.nashtaJatakaFullSteps!!.tithiNumber in 1..30)

        // Phase 11: Chalit shifts, Dual Wheel transit links, Kalachakra Gati, 8 Shodhana tables (7 planets + 49-bindu Lagna BAV), Monthly Kakshya Calendar
        assertEquals(9, enc.chalitShifts.size)
        assertEquals(9, enc.dualWheelTransits.size)
        assertNotNull(enc.kalachakraGati)
        assertTrue(enc.kalachakraGati!!.steps.size == 9)
        assertEquals("Shodhana tables must cover 7 planets + 8th Lagna BAV", 8, enc.shodhanaTables.size)
        val lagnaTable = enc.shodhanaTables.first { it.entityId == "lagna" }
        assertEquals("Lagna 8th BAV must sum to exact 49 bindus", 49, lagnaTable.rawBindus.sum())

        val monthlyCal = BphsVisualDataAndShodhanaEngine.computeMonthlyKakshyaCalendar(report, 2026, 6)
        assertEquals(30, monthlyCal.size)
        assertTrue(monthlyCal.all { it.savBindus in 10..60 })

        // Phase 12: Full 2-Chart BPHS Kundli Milan (36-Guna + 3-Axis Manglik + D9/Upapada + 10Y Dasha Sandhi)
        val groomReport = KundliAstrologyEngine.compute(groomBirth, targetDate = targetDate)
        val milan = BphsKundliMilanEngine.computeFullMatch(groomReport, report)
        assertEquals("Groom", milan.groomName)
        assertEquals("Bride", milan.brideName)
        assertEquals(8, milan.gunaMilan.kootas.size)
        assertTrue(milan.gunaMilan.totalScore in 0.0..36.0)
        assertTrue(milan.compositeScore in 0..100)
        assertEquals(10, milan.dashaSandhiWindows.size)
        assertTrue(milan.remediesEn.isNotEmpty() && milan.remediesHi.isNotEmpty())
    }
}
