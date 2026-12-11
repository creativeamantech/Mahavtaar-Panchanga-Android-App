package com.mahavtaar.panchanga.domain.model

import kotlinx.serialization.Serializable

// =========================================================================
// PHASE 5: CONDITIONAL & RASHI DASHAS + 81-PAIR & 5-LEVEL PHALA (Ch. 46-65)
// =========================================================================

@Serializable
data class ConditionalDashaSystem(
    val id: String,
    val nameEn: String,
    val nameHi: String,
    val totalYears: Int,
    val isEligible: Boolean,
    val eligibilityRuleEn: String,
    val eligibilityRuleHi: String,
    val chapterCitation: String,
    val periods: List<ClassicalDashaPeriod> = emptyList()
)

@Serializable
data class RashiSpecialDashaSystem(
    val id: String,
    val nameEn: String,
    val nameHi: String,
    val categoryEn: String,
    val categoryHi: String,
    val chapterCitation: String,
    val periods: List<ClassicalDashaPeriod> = emptyList()
)

@Serializable
data class KalachakraAntardashaEntry(
    val signIndex: Int,
    val signEn: String,
    val signHi: String,
    val years: Double,
    val startIso: String,
    val endIso: String,
    val isActive: Boolean
)

@Serializable
data class KalachakraAmsaPhalaEntry(
    val amsaSignIndex: Int,
    val amsaNameEn: String,
    val amsaNameHi: String,
    val rashiSignIndex: Int,
    val rashiNameEn: String,
    val rashiNameHi: String,
    val phalaEn: String,
    val phalaHi: String,
    val antardashas: List<KalachakraAntardashaEntry> = emptyList()
)

@Serializable
data class DetailedAntardashaPhala(
    val mahaId: String,
    val antarId: String,
    val mahaEn: String,
    val mahaHi: String,
    val antarEn: String,
    val antarHi: String,
    val beneficEffectEn: String,
    val beneficEffectHi: String,
    val adverseEffectEn: String,
    val adverseEffectHi: String,
    val contextualVerdictEn: String,
    val contextualVerdictHi: String,
    val remedyEn: String,
    val remedyHi: String,
    val chapterCitation: String
)

@Serializable
data class HouseLordDashaPhala(
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val ownedHouses: List<Int>,
    val effectEn: String,
    val effectHi: String,
    val specialRuleNoteEn: String,
    val specialRuleNoteHi: String,
    val chapterCitation: String = "BPHS Ch. 48"
)

@Serializable
data class DashaSubLevelNode(
    val level: Int, // 1=MD, 2=AD, 3=PD, 4=SD, 5=Prana
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val startMs: Long,
    val endMs: Long,
    val startIso: String,
    val endIso: String,
    val durationLabel: String,
    val isActive: Boolean,
    val phalaEn: String,
    val phalaHi: String
)

// =========================================================================
// PHASE 6: 16-VARGA READINGS, RASHI DRISHTI, 144 BHAVESHA & KARAKAMSHA
// =========================================================================

@Serializable
data class VargaDomainReading(
    val code: String,
    val division: Int,
    val titleEn: String,
    val titleHi: String,
    val domainEn: String,
    val domainHi: String,
    val lagnaSignIndex: Int,
    val lagnaLordId: String,
    val keySignificatorId: String,
    val verdictEn: String,
    val verdictHi: String,
    val highlightsEn: List<String>,
    val highlightsHi: List<String>,
    val pushkaraPlanetsEn: List<String> = emptyList(),
    val chapterCitation: String
)

@Serializable
data class RashiDrishtiEntry(
    val signIndex: Int,
    val signEn: String,
    val signHi: String,
    val aspectedSignIndices: List<Int>,
    val aspectedSignsLabelEn: String,
    val aspectedSignsLabelHi: String,
    val occupants: List<String>,
    val chapterCitation: String = "BPHS Ch. 8"
)

@Serializable
data class UpagrahaHousePhala(
    val upagrahaId: String,
    val nameEn: String,
    val nameHi: String,
    val houseNumber: Int,
    val effectEn: String,
    val effectHi: String,
    val chapterCitation: String = "BPHS Ch. 25"
)

@Serializable
data class KarakamshaHousePhala(
    val offsetFromKarakamsha: Int, // 1..12
    val signIndex: Int,
    val occupants: List<String>,
    val effectEn: String,
    val effectHi: String,
    val chapterCitation: String = "BPHS Ch. 33"
)

@Serializable
data class ArudhaUpapadaDetailedPhala(
    val arudhaLagnaSignIndex: Int,
    val upapadaSignIndex: Int,
    val arudhaFinanceEn: String,
    val arudhaFinanceHi: String,
    val eleventhTwelfthFromAlEn: String,
    val eleventhTwelfthFromAlHi: String,
    val upapadaSpouseEn: String,
    val upapadaSpouseHi: String,
    val secondFromUpapadaEn: String,
    val secondFromUpapadaHi: String,
    val chapterCitation: String = "BPHS Ch. 29-30"
)

@Serializable
data class SpecialHouseCombination(
    val houseNumber: Int,
    val titleEn: String,
    val titleHi: String,
    val detailEn: String,
    val detailHi: String,
    val isAuspicious: Boolean,
    val chapterCitation: String
)

// =========================================================================
// PHASE 7: PRASTARA ASHTAKAVARGA, PINDA TRIGGERS, SUDARSHANA & SAYANADI
// =========================================================================

@Serializable
data class PrastaraContributorRow(
    val contributorId: String,
    val contributorEn: String,
    val contributorHi: String,
    val kakshyaNumber: Int,
    val bindusBySign: List<Int> // 12 entries (0 or 1)
)

@Serializable
data class PrastaraPlanetGrid(
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val totalBindus: Int,
    val rows: List<PrastaraContributorRow> // 8 rows: saturn, jupiter, mars, sun, venus, mercury, moon, lagna
)

@Serializable
data class PlanetAshtakavargaPhala(
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val domainEn: String,
    val domainHi: String,
    val natalSignBindus: Int,
    val shodhyaPinda: Int,
    val triggerNakshatraIndex: Int, // 1..27
    val triggerNakshatraEn: String,
    val triggerNakshatraHi: String,
    val triggerRashiIndex: Int, // 0..11
    val triggerRashiEn: String,
    val triggerRashiHi: String,
    val upcomingTriggerDatesEn: List<String>,
    val verdictEn: String,
    val verdictHi: String,
    val chapterCitation: String
)

@Serializable
data class AshtakavargaLongevityBreakdown(
    val rawTotalYears: Double,
    val rectifiedYears: Double,
    val planetYears: Map<String, Double>,
    val savDirectionGuidanceEn: String,
    val savDirectionGuidanceHi: String,
    val lowBinduHouseRemedyEn: String,
    val lowBinduHouseRemedyHi: String,
    val chapterCitation: String = "BPHS Ch. 71-72"
)

@Serializable
data class SudarshanaHouseTripleVerdict(
    val houseOffset: Int, // 1..12
    val lagnaSignIndex: Int,
    val moonSignIndex: Int,
    val sunSignIndex: Int,
    val lagnaOccupants: List<String>,
    val moonOccupants: List<String>,
    val sunOccupants: List<String>,
    val alignmentScore: Int, // 0..100
    val verdictEn: String,
    val verdictHi: String,
    val chapterCitation: String = "BPHS Ch. 74"
)

@Serializable
data class SayanadiDetailedReading(
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val sayanadiIndex: Int,
    val sayanadiNameEn: String,
    val sayanadiNameHi: String,
    val subStateEn: String, // Cheshta / Drishti / Vicheshta
    val subStateHi: String,
    val intensityEn: String,
    val intensityHi: String,
    val effectEn: String,
    val effectHi: String,
    val chapterCitation: String = "BPHS Ch. 45"
)

// =========================================================================
// PHASE 8: HARANA AYURDAYA, SAMUDRIKA, SHANTI VIDHI, BTR & PANCHANGA SYNC
// =========================================================================

@Serializable
data class HaranaAyurdayaBreakdown(
    val chakrapataDeductionYears: Double,
    val astangataDeductionYears: Double,
    val shatrukshetraDeductionYears: Double,
    val kroorodayaDeductionYears: Double,
    val lagnaContributionYears: Double,
    val marakaNakshatraGroupEn: String,
    val marakaNakshatraGroupHi: String,
    val sarpaDrekkanaPlanets: List<String>,
    val prenatalAbodeEn: String,
    val prenatalAbodeHi: String,
    val postLifeAscentEn: String,
    val postLifeAscentHi: String,
    val vishaKanyaPresent: Boolean,
    val vishaKanyaMitigated: Boolean,
    val vishaKanyaNoteEn: String,
    val vishaKanyaNoteHi: String,
    val chapterCitation: String = "BPHS Ch. 43-44 & 80"
)

@Serializable
data class SamudrikaTraitItem(
    val id: String,
    val categoryEn: String,
    val categoryHi: String,
    val bodyPartEn: String,
    val bodyPartHi: String,
    val indicationEn: String,
    val indicationHi: String,
    val genderScope: String, // ALL, FEMALE, MALE
    val chapterCitation: String
)

@Serializable
data class ShantiVidhiProtocol(
    val id: String,
    val titleEn: String,
    val titleHi: String,
    val isTriggered: Boolean,
    val triggerReasonEn: String,
    val triggerReasonHi: String,
    val idolSpecEn: String,
    val idolSpecHi: String,
    val samidhaWoodEn: String,
    val samidhaWoodHi: String,
    val homaAhutiCount: Int,
    val daanaItemsEn: String,
    val daanaItemsHi: String,
    val muhurtaTimingEn: String,
    val muhurtaTimingHi: String,
    val stepsEn: List<String>,
    val stepsHi: List<String>,
    val chapterCitation: String
)

@Serializable
data class BirthCircumstanceFlags(
    val daughterAfterThreeSons: Boolean = false,
    val sonAfterThreeDaughters: Boolean = false,
    val twinOrUnusualDelivery: Boolean = false,
    val sameNakshatraAsParentOrSibling: Boolean = false
)

@Serializable
data class BtrRectificationSnapshot(
    val offsetSeconds: Int,
    val adjustedTimeLabel: String,
    val lagnaSignIndex: Int,
    val lagnaDms: String,
    val pranapadaSignIndex: Int,
    val pranapadaTrineAligned: Boolean,
    val d9LagnaSignIndex: Int,
    val d10LagnaSignIndex: Int,
    val d60LagnaSignIndex: Int,
    val minsToNextD9Cusp: Double,
    val minsToNextD60Cusp: Double,
    val lifeEventYear: Int? = null,
    val lifeEventDashaEn: String = "",
    val lifeEventDashaHi: String = ""
)

@Serializable
data class NatalDailyOverlay(
    val chartId: Long,
    val chartName: String,
    val targetDateIso: String,
    val transitMoonSignIndex: Int,
    val personalSavBindus: Int,
    val personalSavVerdictEn: String,
    val personalSavVerdictHi: String,
    val moonKakshyaLordEn: String,
    val moonKakshyaLordHi: String,
    val moonKakshyaAuspicious: Boolean,
    val activeDashaCompactEn: String,
    val activeDashaCompactHi: String,
    val tarabalaNameEn: String,
    val tarabalaNameHi: String,
    val tarabalaFavorable: Boolean,
    val chandrabalaHouse: Int,
    val chandrabalaFavorable: Boolean
)

// =========================================================================
// UNIFIED PHASE 5-8 EXTENDED CONTAINER ON BphsFullReport
// =========================================================================

@Serializable
data class BphsExtendedReport(
    // Phase 5
    val conditionalDashas: List<ConditionalDashaSystem> = emptyList(),
    val rashiSpecialDashas: List<RashiSpecialDashaSystem> = emptyList(),
    val kalachakraAmsaPhalas: List<KalachakraAmsaPhalaEntry> = emptyList(),
    val activeDetailedAntardashaPhala: DetailedAntardashaPhala? = null,
    val houseLordDashaPhalas: List<HouseLordDashaPhala> = emptyList(),
    val rootMahadashaNodes: List<DashaSubLevelNode> = emptyList(),
    // Phase 6
    val vargaDomainReadings: List<VargaDomainReading> = emptyList(),
    val rashiDrishtiMatrix: List<RashiDrishtiEntry> = emptyList(),
    val upagrahaHousePhalas: List<UpagrahaHousePhala> = emptyList(),
    val karakamshaHousePhalas: List<KarakamshaHousePhala> = emptyList(),
    val arudhaUpapadaPhala: ArudhaUpapadaDetailedPhala? = null,
    val specialHouseCombinations: List<SpecialHouseCombination> = emptyList(),
    // Phase 7
    val prastaraGrids: List<PrastaraPlanetGrid> = emptyList(),
    val planetAshtakavargaPhalas: List<PlanetAshtakavargaPhala> = emptyList(),
    val ashtakavargaLongevity: AshtakavargaLongevityBreakdown? = null,
    val sudarshanaHouseVerdicts: List<SudarshanaHouseTripleVerdict> = emptyList(),
    val sayanadiDetailedReadings: List<SayanadiDetailedReading> = emptyList(),
    // Phase 8
    val haranaAyurdaya: HaranaAyurdayaBreakdown? = null,
    val samudrikaTraits: List<SamudrikaTraitItem> = emptyList(),
    val shantiVidhiProtocols: List<ShantiVidhiProtocol> = emptyList(),
    // Phases 9-12 Encyclopedic Completion
    val encyclopedic: BphsEncyclopedicReport? = null
)
