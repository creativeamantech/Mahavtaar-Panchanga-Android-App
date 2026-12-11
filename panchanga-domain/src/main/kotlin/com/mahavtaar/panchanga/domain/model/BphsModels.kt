package com.mahavtaar.panchanga.domain.model

import kotlinx.serialization.Serializable

/**
 * Configurable Brihat Parashara Hora Shastra (R. Santhanam / Ranjan edition) calculation settings.
 */
@Serializable
enum class BphsHouseSystem {
    SRIPATI,
    WHOLE_SIGN
}

@Serializable
enum class BphsGulikaMode {
    SATURN_SEGMENT_START,
    SATURN_SEGMENT_END
}

@Serializable
enum class BphsCharaKarakaScheme {
    SEVEN_PLANETS,
    EIGHT_PLANETS_WITH_RAHU
}

@Serializable
data class BphsCalculationConfig(
    val houseSystem: BphsHouseSystem = BphsHouseSystem.SRIPATI,
    val gulikaMode: BphsGulikaMode = BphsGulikaMode.SATURN_SEGMENT_START,
    val charaKarakaScheme: BphsCharaKarakaScheme = BphsCharaKarakaScheme.SEVEN_PLANETS
)

// =========================================================================
// PHASE 1: CORE BPHS MATHEMATICAL MODELS (Ch. 3–8, 26–28, 31, 45, 66–69)
// =========================================================================

@Serializable
enum class CompoundFriendship(val labelEn: String, val labelHi: String, val vargaPoints: Double) {
    ADHI_MITRA("Great Friend", "अधिमित्र", 18.0),
    MITRA("Friend", "मित्र", 15.0),
    SAMA("Neutral", "सम", 10.0),
    SHATRU("Enemy", "शत्रु", 7.0),
    ADHI_SHATRU("Great Enemy", "अधिशत्रु", 5.0)
}

@Serializable
data class PanchadhaMaitriEntry(
    val planetId: String,
    val targetPlanetId: String,
    val naturalRelation: String,
    val temporaryRelation: String,
    val compound: CompoundFriendship
)

@Serializable
data class PlanetClassicalProfile(
    val planetId: String,
    val cabinetRoleEn: String,
    val cabinetRoleHi: String,
    val deityEn: String,
    val deityHi: String,
    val tattvaEn: String,
    val tattvaHi: String,
    val gunaEn: String,
    val gunaHi: String,
    val casteEn: String,
    val casteHi: String,
    val dhatuMoolaJeevaEn: String,
    val dhatuMoolaJeevaHi: String,
    val tasteEn: String,
    val tasteHi: String
)

@Serializable
data class SripatiHouseCusp(
    val houseNumber: Int,
    val bhavaMadhyaLon: Double,
    val bhavaStartLon: Double,
    val bhavaEndLon: Double,
    val signIndex: Int,
    val dmsLabel: String,
    val chalitPlanetIds: List<String> = emptyList()
)

@Serializable
data class UpagrahaEntry(
    val id: String,
    val nameEn: String,
    val nameHi: String,
    val shortEn: String,
    val shortHi: String,
    val groupEn: String,
    val groupHi: String,
    val longitude: Double,
    val signIndex: Int,
    val degreeInSign: Double,
    val dmsLabel: String,
    val houseD1: Int,
    val houseChalit: Int,
    val effectEn: String = "",
    val effectHi: String = ""
)

@Serializable
data class SpecialLagnaEntry(
    val id: String,
    val nameEn: String,
    val nameHi: String,
    val shortEn: String,
    val shortHi: String,
    val longitude: Double,
    val signIndex: Int,
    val degreeInSign: Double,
    val dmsLabel: String,
    val houseFromLagna: Int,
    val purposeEn: String,
    val purposeHi: String
)

@Serializable
data class NishekaLagnaInfo(
    val nishekaSignIndex: Int,
    val nishekaLongitude: Double,
    val nishekaDms: String,
    val gestationMonths: Double,
    val noteEn: String,
    val noteHi: String
)

@Serializable
data class VimshopakaBalaEntry(
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val shadvarga: Double,
    val saptavarga: Double,
    val dashavarga: Double,
    val shodashavarga: Double,
    val strongVargasCountD16: Int,
    val vargaDignityTitleEn: String,
    val vargaDignityTitleHi: String,
    val shashtyamshaNumber: Int,
    val shashtyamshaDeityEn: String,
    val shashtyamshaDeityHi: String,
    val shashtyamshaIsBenefic: Boolean
)

@Serializable
data class DetailedShadbalaBreakdown(
    val planetId: String,
    val uchchaBala: Double,
    val saptavargajaBala: Double,
    val ojayugmaBala: Double,
    val kendradiBala: Double,
    val drekkanaBala: Double,
    val sthanaTotal: Double,
    val digBala: Double,
    val natonnataBala: Double,
    val pakshaBala: Double,
    val tribhagaBala: Double,
    val varshaMasaDinaHoraBala: Double,
    val ayanaBala: Double,
    val yuddhaBala: Double,
    val kalaTotal: Double,
    val cheshtaBala: Double,
    val naisargikaBala: Double,
    val drikBala: Double,
    val totalVirupas: Double,
    val totalRupas: Double,
    val requiredRupas: Double,
    val ratioToRequired: Double,
    val ishtaPhala: Double,
    val kashtaPhala: Double
)

@Serializable
data class SphutaDrishtiEntry(
    val fromPlanetId: String,
    val toPlanetId: String,
    val angleDeg: Double,
    val virupas: Double,
    val isBeneficAspect: Boolean
)

@Serializable
data class HouseArgalaSummary(
    val houseNumber: Int,
    val primaryArgalaHouses: List<Int>,
    val primaryArgalaPlanets: List<String>,
    val virodhaArgalaPlanets: List<String>,
    val secondaryArgalaPlanets: List<String>,
    val secondaryVirodhaPlanets: List<String>,
    val netStatusEn: String,
    val netStatusHi: String,
    val isUnobstructedBenefic: Boolean
)

@Serializable
data class PlanetAvasthaEntry(
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val baladiEn: String,
    val baladiHi: String,
    val baladiStrengthPct: Int,
    val jagradadiEn: String,
    val jagradadiHi: String,
    val deeptadiEn: String,
    val deeptadiHi: String,
    val lajjitadiEn: String,
    val lajjitadiHi: String,
    val sayanadiIndex: Int,
    val sayanadiEn: String,
    val sayanadiHi: String,
    val sayanadiActivityEn: String,
    val sayanadiActivityHi: String,
    val sayanadiEffectEn: String,
    val sayanadiEffectHi: String
)

@Serializable
data class AshtakavargaPindaEntry(
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val totalBindus: Int,
    val trikonaShodhita: List<Int>,
    val ekadhipatyaShodhita: List<Int>,
    val rashiPinda: Int,
    val grahaPinda: Int,
    val shodhyaPinda: Int,
    val ayurdayaYearsRef: Double
)

@Serializable
data class AshtakavargaExtendedReport(
    val lagnaBhinnashtakavarga: List<Int>,
    val planetPindas: List<AshtakavargaPindaEntry>,
    val firstLifePartSav: Int,
    val secondLifePartSav: Int,
    val thirdLifePartSav: Int,
    val strongestLifePhaseEn: String,
    val strongestLifePhaseHi: String
)

// =========================================================================
// PHASE 2: MULTI-DASHA, SUDARSHANA CHAKRA, RASHMI & KAKSHYA GOCHAR
// =========================================================================

@Serializable
data class SubDashaNode(
    val level: Int, // 4 = Sookshma, 5 = Prana
    val planetId: String,
    val planetNameEn: String,
    val planetNameHi: String,
    val startMs: Long,
    val endMs: Long,
    val startLabel: String,
    val endLabel: String,
    val durationLabel: String,
    val isCurrent: Boolean
)

@Serializable
data class ActiveFiveLevelDashaChain(
    val targetDateIso: String,
    val mahadashaId: String,
    val mahadashaEn: String,
    val mahadashaHi: String,
    val mahadashaRange: String,
    val antardashaId: String,
    val antardashaEn: String,
    val antardashaHi: String,
    val antardashaRange: String,
    val pratyantardashaId: String,
    val pratyantardashaEn: String,
    val pratyantardashaHi: String,
    val pratyantardashaRange: String,
    val sookshmaId: String,
    val sookshmaEn: String,
    val sookshmaHi: String,
    val sookshmaRange: String,
    val pranaId: String,
    val pranaEn: String,
    val pranaHi: String,
    val pranaRange: String,
    val sookshmaSiblings: List<SubDashaNode> = emptyList(),
    val pranaSiblings: List<SubDashaNode> = emptyList()
)

@Serializable
data class ClassicalDashaSubPeriod(
    val id: String,
    val labelEn: String,
    val labelHi: String,
    val startDate: String,
    val endDate: String,
    val durationLabel: String,
    val isCurrent: Boolean
)

@Serializable
data class ClassicalDashaPeriod(
    val id: String,
    val labelEn: String,
    val labelHi: String,
    val lordPlanetId: String = "",
    val startDate: String,
    val endDate: String,
    val durationYears: Double,
    val isCurrent: Boolean,
    val noteEn: String = "",
    val noteHi: String = "",
    val subPeriods: List<ClassicalDashaSubPeriod> = emptyList()
)

@Serializable
data class KalachakraDashaReport(
    val groupNameEn: String,
    val groupNameHi: String,
    val dehaSignIndex: Int,
    val jeevaSignIndex: Int,
    val paramayushYears: Int,
    val periods: List<ClassicalDashaPeriod>
)

@Serializable
data class DashaPhalaSummary(
    val mahadashaPlanetId: String,
    val antardashaPlanetId: String,
    val overallToneEn: String,
    val overallToneHi: String,
    val isFavorable: Boolean,
    val mahaEffectEn: String,
    val mahaEffectHi: String,
    val antarEffectEn: String,
    val antarEffectHi: String,
    val remedyEn: String,
    val remedyHi: String,
    val chapterCitation: String
)

@Serializable
data class SudarshanaChakraState(
    val targetDateIso: String,
    val runningYear: Int,
    val runningMonth: Int,
    val runningDay: Int,
    val lagnaSignIndex: Int,
    val moonSignIndex: Int,
    val sunSignIndex: Int,
    val activeYearSignFromLagna: Int,
    val activeYearSignFromMoon: Int,
    val activeYearSignFromSun: Int,
    val activeMonthHouse: Int,
    val activeDayHouse: Int,
    val verdictEn: String,
    val verdictHi: String
)

@Serializable
data class GrahaRashmiEntry(
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val maxRays: Int,
    val earnedRays: Double
)

@Serializable
data class KakshyaGocharEntry(
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val transitSignIndex: Int,
    val degreeInSign: Double,
    val bavBindusInSign: Int,
    val savBindusInSign: Int,
    val kakshyaIndex: Int, // 1..8
    val kakshyaLordId: String,
    val kakshyaLordEn: String,
    val kakshyaLordHi: String,
    val kakshyaHasBindu: Boolean,
    val verdictEn: String,
    val verdictHi: String
)

// =========================================================================
// PHASE 3: FUNCTIONAL NATURE, BHAVA PHALA, TEMPERAMENT & NASHTA JATAKA
// =========================================================================

@Serializable
data class FunctionalNatureEntry(
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val ownedHouses: List<Int>,
    val roleEn: String,
    val roleHi: String,
    val isYogakaraka: Boolean,
    val isFunctionalBenefic: Boolean,
    val isMaraka: Boolean,
    val isBadhaka: Boolean
)

@Serializable
data class BhavaPhalaReport(
    val houseNumber: Int,
    val signIndex: Int,
    val lordPlanetId: String,
    val lordNameEn: String,
    val lordNameHi: String,
    val lordPlacedHouse: Int,
    val occupants: List<String>,
    val upagrahaOccupants: List<String>,
    val bhavaBalaRupas: Double,
    val savBindus: Int,
    val arudhaSignIndex: Int,
    val argalaStatusEn: String,
    val argalaStatusHi: String,
    val bhaveshaPhalaEn: String,
    val bhaveshaPhalaHi: String,
    val overallStrengthEn: String,
    val overallStrengthHi: String,
    val chapterCitation: String
)

@Serializable
data class TemperamentProfile(
    val dominantElementEn: String,
    val dominantElementHi: String,
    val elementScores: Map<String, Double>,
    val dominantGunaEn: String,
    val dominantGunaHi: String,
    val gunaScores: Map<String, Double>,
    val temperamentSummaryEn: String,
    val temperamentSummaryHi: String,
    val karakamshaPhalaEn: String,
    val karakamshaPhalaHi: String,
    val upapadaPhalaEn: String,
    val upapadaPhalaHi: String
)

@Serializable
data class NashtaJatakaResult(
    val queryTimestampIso: String,
    val prashnaLagnaSignIndex: Int,
    val inferredJanmaLagnaSignIndex: Int,
    val inferredMoonSignIndex: Int,
    val inferredBirthSeasonEn: String,
    val inferredBirthSeasonHi: String,
    val inferredDayNightEn: String,
    val inferredDayNightHi: String,
    val explanationEn: String,
    val explanationHi: String
)

// =========================================================================
// PHASE 4: DIAGNOSTICS, AYURDAYA, STRI JATAKA, SHAPA & SHANTI REMEDIES
// =========================================================================

@Serializable
data class BirthDoshaItem(
    val id: String,
    val titleEn: String,
    val titleHi: String,
    val isPresent: Boolean,
    val isMitigated: Boolean,
    val detailEn: String,
    val detailHi: String,
    val remedyEn: String,
    val remedyHi: String,
    val chapterCitation: String
)

@Serializable
data class AyurdayaReport(
    val pindayuYears: Double,
    val nisargayuYears: Double,
    val amsayuYears: Double,
    val ashtakavargaYears: Double,
    val longevityClassEn: String,
    val longevityClassHi: String,
    val primaryMarakaIds: List<String>,
    val secondaryMarakaIds: List<String>,
    val marakaNoteEn: String,
    val marakaNoteHi: String,
    val educationalDisclaimerEn: String,
    val educationalDisclaimerHi: String
)

@Serializable
data class ShapaDiagnosticItem(
    val id: String,
    val nameEn: String,
    val nameHi: String,
    val isPresent: Boolean,
    val reasonEn: String,
    val reasonHi: String,
    val remedyEn: String,
    val remedyHi: String
)

@Serializable
data class StriJatakaReport(
    val isFemaleChart: Boolean,
    val lagnaTrimsamshaLordEn: String,
    val lagnaTrimsamshaLordHi: String,
    val moonTrimsamshaLordEn: String,
    val moonTrimsamshaLordHi: String,
    val trimsamshaSummaryEn: String,
    val trimsamshaSummaryHi: String,
    val seventhEighthHarmonyEn: String,
    val seventhEighthHarmonyHi: String,
    val notableCombinationsEn: List<String>,
    val notableCombinationsHi: List<String>
)

@Serializable
data class ShantiRemedyItem(
    val targetEn: String,
    val targetHi: String,
    val reasonEn: String,
    val reasonHi: String,
    val deityEn: String,
    val deityHi: String,
    val mantraDevanagari: String,
    val mantraTranslit: String,
    val japaCount: Int,
    val charityEn: String,
    val charityHi: String,
    val chapterCitation: String
)

// =========================================================================
// UNIFIED BPHS FULL REPORT ATTACHED TO KundliReport
// =========================================================================

@Serializable
data class BphsFullReport(
    val config: BphsCalculationConfig = BphsCalculationConfig(),
    // Phase 1
    val sripatiCusps: List<SripatiHouseCusp> = emptyList(),
    val chalitHouseByPlanet: Map<String, Int> = emptyMap(),
    val panchadhaMaitri: List<PanchadhaMaitriEntry> = emptyList(),
    val planetaryProfiles: List<PlanetClassicalProfile> = emptyList(),
    val upagrahas: List<UpagrahaEntry> = emptyList(),
    val specialLagnas: List<SpecialLagnaEntry> = emptyList(),
    val nishekaLagna: NishekaLagnaInfo? = null,
    val vimshopakaBala: List<VimshopakaBalaEntry> = emptyList(),
    val detailedShadbala: List<DetailedShadbalaBreakdown> = emptyList(),
    val sphutaDrishti: List<SphutaDrishtiEntry> = emptyList(),
    val argalas: List<HouseArgalaSummary> = emptyList(),
    val planetaryAvasthas: List<PlanetAvasthaEntry> = emptyList(),
    val ashtakavargaExtended: AshtakavargaExtendedReport? = null,
    // Phase 2
    val activeFiveLevelDasha: ActiveFiveLevelDashaChain? = null,
    val yoginiDashas: List<ClassicalDashaPeriod> = emptyList(),
    val ashtottariEligible: Boolean = false,
    val ashtottariReasonEn: String = "",
    val ashtottariReasonHi: String = "",
    val ashtottariDashas: List<ClassicalDashaPeriod> = emptyList(),
    val kalachakraDasha: KalachakraDashaReport? = null,
    val sthiraDashas: List<ClassicalDashaPeriod> = emptyList(),
    val shoolaDashas: List<ClassicalDashaPeriod> = emptyList(),
    val activeDashaPhala: DashaPhalaSummary? = null,
    val sudarshanaChakra: SudarshanaChakraState? = null,
    val grahaRashmi: List<GrahaRashmiEntry> = emptyList(),
    val totalGrahaRashmi: Double = 0.0,
    val kakshyaGochar: List<KakshyaGocharEntry> = emptyList(),
    // Phase 3
    val functionalNature: List<FunctionalNatureEntry> = emptyList(),
    val bhavaPhalas: List<BhavaPhalaReport> = emptyList(),
    val temperament: TemperamentProfile? = null,
    // Phase 4
    val birthDoshas: List<BirthDoshaItem> = emptyList(),
    val ayurdaya: AyurdayaReport? = null,
    val shapas: List<ShapaDiagnosticItem> = emptyList(),
    val striJataka: StriJatakaReport? = null,
    val shantiRemedies: List<ShantiRemedyItem> = emptyList(),
    // Phases 5-8 Extended Classical Synthesis
    val extended: BphsExtendedReport? = null
)
