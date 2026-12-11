package com.mahavtaar.panchanga

import com.mahavtaar.panchanga.domain.model.AccessPolicy
import com.mahavtaar.panchanga.domain.model.AccessStatus
import com.mahavtaar.panchanga.domain.model.AgnihotraKnowledgeCatalog
import com.mahavtaar.panchanga.domain.model.AgnihotraKnowledgeCategory
import com.mahavtaar.panchanga.domain.model.AlertAudioSettings
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.AppPageKey
import com.mahavtaar.panchanga.domain.model.AppToolCatalog
import com.mahavtaar.panchanga.domain.model.GlobalSearchDomain
import com.mahavtaar.panchanga.domain.model.GlobalSearchResult
import com.mahavtaar.panchanga.domain.model.UserPreferences
import com.mahavtaar.panchanga.domain.model.UserRole
import com.mahavtaar.panchanga.navigation.GlobalSearchIndexBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgnihotraKnowledgeAndScienceTest {

    @Test
    fun agnihotraKnowledgeCatalogPreservesAllCoreFactsAndMetricsAccurately() {
        // 7 ancient Vedic disciplines
        assertEquals(7, AgnihotraKnowledgeCatalog.disciplinesHi.size)
        assertEquals(7, AgnihotraKnowledgeCatalog.disciplinesEn.size)

        // 4 required Samagri items
        assertEquals(4, AgnihotraKnowledgeCatalog.samagriItems.size)
        assertEquals(listOf("kund", "ghee", "cow_dung", "brown_rice"), AgnihotraKnowledgeCatalog.samagriItems.map { it.id })

        // 6 dimensions
        assertEquals(6, AgnihotraKnowledgeCatalog.dimensions.size)
        assertEquals(listOf(1, 2, 3, 4, 5, 6), AgnihotraKnowledgeCatalog.dimensions.map { it.number })

        // 12 key benefits
        assertEquals(12, AgnihotraKnowledgeCatalog.allTwelveBenefitsHi.size)
        assertEquals(12, AgnihotraKnowledgeCatalog.allTwelveBenefitsEn.size)

        // Ratnagiri College Soil pH table accuracy (9.86 -> 9.06 -> 7.67)
        val phRows = AgnihotraKnowledgeCatalog.soilPhTableRows
        assertEquals(3, phRows.size)
        assertEquals(9.86f, phRows[0].phValue, 0.001f)
        assertEquals(9.06f, phRows[1].phValue, 0.001f)
        assertEquals(7.67f, phRows[2].phValue, 0.001f)
        assertTrue(phRows[2].isOptimal)

        // Air, Water, Soil, Bio-Diversity, Human, Copper & Radioactivity studies
        val byId = AgnihotraKnowledgeCatalog.sections.associateBy { it.id }
        assertEquals(7, byId.size)

        val air = byId.getValue("air_pollution")
        assertTrue(air.bulletsHi.any { it.contains("70–90%") && it.contains("1981") })
        assertTrue(air.bulletsEn.any { it.contains("NO₂") && it.contains("SO₂") })
        assertTrue(air.bulletsHi.any { it.contains("Free Radicals") })

        val water = byId.getValue("water_purification")
        assertTrue(water.bulletsHi.any { it.contains("70–75%") })
        assertTrue(water.bulletsEn.any { it.contains("borewell", ignoreCase = true) })

        val soil = byId.getValue("soil_agriculture")
        assertTrue(soil.bulletsHi.any { it.contains("100 गुना") && it.contains("1000 गुना") })
        assertTrue(soil.bulletsHi.any { it.contains("4.4") })
        assertTrue(soil.bulletsHi.any { it.contains("1200") })

        val bio = byId.getValue("biodiversity")
        assertEquals("https://www.ijplantenviro.com/index.php/IJPE/article/view/1122/614", bio.sourceUrl)

        val human = byId.getValue("human_health")
        assertTrue(human.bulletsEn.any { it.contains("Medical University of Chicago") && it.contains("cortisol", ignoreCase = true) })
        assertTrue(human.bulletsHi.any { it.contains("RBC") })

        val copper = byId.getValue("why_copper")
        assertTrue(copper.bulletsEn.any { it.contains("Gold") && it.contains("Copper") })
        assertTrue(copper.bulletsEn.any { it.contains("Infrared") && it.contains("Electromagnetic") })

        val cases = byId.getValue("radioactivity_cases")
        assertTrue(cases.bulletsHi.any { it.contains("1984") && it.contains("कुशवाहा") })
        assertTrue(cases.bulletsHi.any { it.contains("24 घंटे") })
        assertTrue(cases.bulletsHi.any { it.contains("1986") })
        assertNotNull(cases.quoteText)
        assertTrue(cases.quoteText!!.contains("Amidst the night of toxic breath"))
        assertTrue(cases.quoteText!!.contains("Life was spared — a silent turn."))

        // Precautions (high fever & active bleeding / M.C.)
        assertTrue(AgnihotraKnowledgeCatalog.precautionBulletsHi.any { it.contains("बुखार") })
        assertTrue(AgnihotraKnowledgeCatalog.precautionBulletsHi.any { it.contains("M.C.") })
        assertTrue(AgnihotraKnowledgeCatalog.precautionBulletsEn.any { it.contains("fever", ignoreCase = true) })

        // All 7 official reference links
        val linkUris = AgnihotraKnowledgeCatalog.referenceLinks.map { it.uri }
        assertTrue(linkUris.contains("https://www.agnihotra.org"))
        assertTrue(linkUris.contains("https://www.homatherapy.org"))
        assertTrue(linkUris.contains("https://www.homahealth.com"))
        assertTrue(linkUris.contains("https://www.homafarming.com"))
        assertTrue(linkUris.contains("https://www.homatherapie.de"))
        assertTrue(linkUris.contains("mailto:dght@homatherapie.de"))
        assertTrue(linkUris.contains("https://www.ijplantenviro.com/index.php/IJPE/article/view/1122/614"))
    }

    @Test
    fun inTabSearchAndCategoryFilteringWorkAcrossHindiAndEnglish() {
        val copperHits = AgnihotraKnowledgeCatalog.filterSections(AgnihotraKnowledgeCategory.ALL, "तांबा")
        assertTrue(copperHits.any { it.id == "why_copper" })

        val bhopalHits = AgnihotraKnowledgeCatalog.filterSections(AgnihotraKnowledgeCategory.CASE_STUDIES, "Bhopal")
        assertEquals(listOf("radioactivity_cases"), bhopalHits.map { it.id })

        val soilHits = AgnihotraKnowledgeCatalog.filterSections(AgnihotraKnowledgeCategory.SOIL_BIO, "Peru")
        assertEquals(listOf("soil_agriculture"), soilHits.map { it.id })

        // Speech builder produces clean Hindi and English strings
        val hiSpeech = copperHits.first { it.id == "why_copper" }.buildSpeechText(AppLanguage.HINDI)
        val enSpeech = copperHits.first { it.id == "why_copper" }.buildSpeechText(AppLanguage.ENGLISH)
        assertTrue(hiSpeech.contains("तांबा"))
        assertTrue(enSpeech.contains("Copper"))
    }

    @Test
    fun globalSearchCatalogExposesAgnihotraKnowledgeUnderAgnihotraPermission() {
        val fullAccess = AccessPolicy.ADMIN_FULL
        val knowledgeTool = AppToolCatalog.visibleTools(fullAccess).firstOrNull { it.id == "agnihotra_knowledge" }
        assertNotNull("Expected agnihotra_knowledge in AppToolCatalog", knowledgeTool)

        // RBAC enforcement: hidden when AGNIHOTRA page is disallowed
        val limitedPolicy = AccessPolicy(
            userId = "u_limited",
            email = "limited@example.com",
            role = UserRole.USER,
            status = AccessStatus.ACTIVE,
            allowedPages = setOf(AppPageKey.EVENTS_TIMELINE, AppPageKey.SETTINGS),
            allowedFeatures = emptySet()
        )
        assertFalse(AppToolCatalog.visibleTools(limitedPolicy).any { it.id == "agnihotra_knowledge" })

        // End-to-end GlobalSearchIndexBuilder queries in Hindi and English hit agnihotra_knowledge
        val prefs = UserPreferences()
        val audio = AlertAudioSettings()
        listOf("तांबा", "मिट्टी", "भोपाल", "soil ph", "copper", "chernobyl", "ozone").forEach { query ->
            val results = GlobalSearchIndexBuilder.buildResults(
                query = query,
                domain = GlobalSearchDomain.TOOLS,
                policy = fullAccess,
                preferences = prefs,
                rules = emptyList(),
                audioSettings = audio,
                snapshot = null,
                dailyHoras = null,
                liveSwara = null,
                nowMs = 0L
            )
            assertTrue(
                "Expected GlobalSearch hit for '$query' returning agnihotra_knowledge",
                results.any { it is GlobalSearchResult.ToolResult && it.tool.id == "agnihotra_knowledge" }
            )
        }
    }
}
