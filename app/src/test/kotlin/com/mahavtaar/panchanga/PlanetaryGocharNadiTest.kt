package com.mahavtaar.panchanga

import com.mahavtaar.panchanga.astronomy.DrikPanchangaEngine
import com.mahavtaar.panchanga.astronomy.PlanetaryTransitScanner
import com.mahavtaar.panchanga.astronomy.SwaraYogaEngine
import com.mahavtaar.panchanga.domain.model.CityLocation
import com.mahavtaar.panchanga.domain.model.CoordinateSelection
import com.mahavtaar.panchanga.domain.model.MonthSystem
import com.mahavtaar.panchanga.domain.model.SwaraNadi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlanetaryGocharNadiTest {

    private val engine = DrikPanchangaEngine()
    private val delhi = CityLocation("New Delhi, IN", "IN", 28.6139, 77.2090, "Asia/Kolkata")

    @Test
    fun rasiNadiMapsOddToPingalaAndEvenToIda() {
        for (rasi in 1..12) {
            val expected = if (rasi % 2 == 1) SwaraNadi.PINGALA else SwaraNadi.IDA
            assertEquals("Rasi #$rasi should map to $expected", expected, SwaraYogaEngine.getRasiNadi(rasi))
        }
    }

    @Test
    fun rahuAndKetuRetrogradeProgressAndNextGocharNadiAreAccurateOnDec7_2026() {
        val snap = engine.computePanchanga(
            location = delhi,
            date = LocalDate.of(2026, 12, 7),
            monthSystem = MonthSystem.PURNIMANTA,
            coordinateSelection = CoordinateSelection.CITRA,
            includeExtendedTransits = true
        )

        val rahu = snap.planets.first { it.id == "rahu" }
        val ketu = snap.planets.first { it.id == "ketu" }
        val saturn = snap.planets.first { it.id == "saturn" }

        // On 2026-12-07 Rahu is ~29°55' in Makar (#10) moving retrograde toward Dhanu (#9)
        assertEquals(10, rahu.rasiNumber)
        assertTrue(
            "Rahu just entered Makar at ~29.9° retrograde; progress should be <= 5%, was ${rahu.progressPercent}%",
            rahu.progressPercent <= 5
        )
        assertEquals(9, rahu.resolvedNextRasiNumber)
        assertEquals(SwaraNadi.PINGALA, SwaraYogaEngine.getRasiNadi(rahu.resolvedNextRasiNumber))

        // Ketu is ~29°55' in Karka (#4) moving retrograde toward Mithuna (#3)
        assertEquals(4, ketu.rasiNumber)
        assertTrue(
            "Ketu just entered Karka at ~29.9° retrograde; progress should be <= 5%, was ${ketu.progressPercent}%",
            ketu.progressPercent <= 5
        )
        assertEquals(3, ketu.resolvedNextRasiNumber)
        assertEquals(SwaraNadi.PINGALA, SwaraYogaEngine.getRasiNadi(ketu.resolvedNextRasiNumber))

        // Direct/normal planets advance forward in nextRasiNumber
        val expectedSaturnNext = (saturn.rasiNumber % 12) + 1
        assertEquals(expectedSaturnNext, saturn.resolvedNextRasiNumber)
    }

    @Test
    fun upcomingTransitsUseEnteringGocharNadiAndExactOneHourPostIngressWindow() {
        val snap = engine.computePanchanga(
            location = delhi,
            date = LocalDate.of(2026, 12, 7),
            monthSystem = MonthSystem.PURNIMANTA,
            coordinateSelection = CoordinateSelection.CITRA,
            includeExtendedTransits = true
        )

        val rasiTransits = snap.upcomingTransits.filter { it.type == "rasi" }
        assertTrue("Expected upcoming Rasi transits within 30 days", rasiTransits.isNotEmpty())

        rasiTransits.forEach { tr ->
            val fromRasi = tr.fromRasiNumber
            val toRasi = tr.toRasiNumber
            assertNotNull("fromRasiNumber should be populated for ${tr.id}", fromRasi)
            assertNotNull("toRasiNumber should be populated for ${tr.id}", toRasi)
            assertNotEquals("Entering Rasi must differ from exiting Rasi", fromRasi, toRasi)

            val expectedEnteringNadi = SwaraYogaEngine.getRasiNadi(toRasi!!)
            assertEquals(
                "Gochar Nadi must strictly match ENTERING Rasi #$toRasi, not exiting Rasi #$fromRasi",
                expectedEnteringNadi,
                tr.gocharNadi
            )

            // When crossing adjacent signs, parity flips — assert we never used the exiting sign's Nadi
            val exitingNadi = SwaraYogaEngine.getRasiNadi(fromRasi!!)
            if ((fromRasi % 2) != (toRasi % 2)) {
                assertNotEquals(
                    "Gochar Nadi must NOT be the ending/exiting sign's Nadi",
                    exitingNadi,
                    tr.gocharNadi
                )
            }

            val window = tr.gocharSwaraWindow
            assertNotNull("gocharSwaraWindow must be populated for ${tr.id}", window)
            assertEquals("Window must start at exact Gochar ingress", tr.timestampMs, window!!.startTimeMs)
            assertEquals(
                "Window must run for exactly 1 hour AFTER Gochar ingress",
                tr.timestampMs + PlanetaryTransitScanner.GOCHAR_SWARA_DURATION_MS,
                window.endTimeMs
            )
        }

        val nakTransits = snap.upcomingTransits.filter { it.type == "nakshatra" }
        assertTrue("Expected upcoming Nakshatra transits", nakTransits.isNotEmpty())
        nakTransits.forEach { tr ->
            assertNotNull("Nakshatra gocharNadi must be populated for ${tr.id}", tr.gocharNadi)
            val window = tr.gocharSwaraWindow
            assertNotNull("Nakshatra gocharSwaraWindow must be populated for ${tr.id}", window)
            assertEquals(tr.timestampMs, window!!.startTimeMs)
            assertEquals(tr.timestampMs + PlanetaryTransitScanner.GOCHAR_SWARA_DURATION_MS, window.endTimeMs)
        }
    }
}
