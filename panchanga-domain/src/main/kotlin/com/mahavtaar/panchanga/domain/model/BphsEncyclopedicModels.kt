package com.mahavtaar.panchanga.domain.model

import kotlinx.serialization.Serializable

// =========================================================================
// PHASE 9: SHLOKA-EXACT MATRICES (144 BHAVESHA, 108 PL×HSE, 81 MD-AD,
//          64 YOGINI, CHARA PHALA, CH. 1-4 SWARUPA & SEARCHABLE GLOSSARY)
// =========================================================================

@Serializable
data class PlanetInHousePhala(
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val houseNumber: Int,
    val signIndex: Int,
    val headlineEn: String,
    val headlineHi: String,
    val effectEn: String,
    val effectHi: String,
    val chapterCitation: String
)

@Serializable
data class LagnaAndPadaProfile(
    val lagnaSignIndex: Int,
    val lagnaSummaryEn: String,
    val lagnaSummaryHi: String,
    val lagnaStrengthsEn: String,
    val lagnaStrengthsHi: String,
    val moonNakshatraNumber: Int,
    val moonPada: Int,
    val navamshaPadaSignIndex: Int,
    val padaCharacterEn: String,
    val padaCharacterHi: String,
    val chapterCitation: String = "BPHS Ch. 4 & Nakshatra-Pada"
)

@Serializable
data class ChartSwarupaTrait(
    val labelEn: String,
    val labelHi: String,
    val valueEn: String,
    val valueHi: String,
    val chapterCitation: String
)

@Serializable
data class ChartSwarupaProfile(
    val lagnaAvatarEn: String,
    val lagnaAvatarHi: String,
    val atmakarakaAvatarEn: String,
    val atmakarakaAvatarHi: String,
    val lagnaRashiNatureEn: String,
    val lagnaRashiNatureHi: String,
    val moonRashiNatureEn: String,
    val moonRashiNatureHi: String,
    val traits: List<ChartSwarupaTrait> = emptyList()
)

@Serializable
data class BphsGlossaryEntry(
    val id: String,
    val category: String, // AVATARS_GRAHAS, RASHI_SWARUPA, VARGAS_SHADBALA, DASHAS_YOGAS
    val termEn: String,
    val termHi: String,
    val sanskritDevanagari: String,
    val summaryEn: String,
    val summaryHi: String,
    val chapterCitation: String
)

@Serializable
data class YoginiAndCharaDashaPhala(
    val activeYoginiEn: String,
    val activeYoginiHi: String,
    val yoginiAntarEn: String,
    val yoginiAntarHi: String,
    val yoginiEffectEn: String,
    val yoginiEffectHi: String,
    val activeCharaSignIndex: Int,
    val charaEffectEn: String,
    val charaEffectHi: String,
    val chapterCitation: String = "BPHS Ch. 46 & 50"
)

// =========================================================================
// PHASE 10: VAISHESHIKAMSA, 64D9/22D3, GRAHA YUDDHA, DEVATAS,
//           CH. 9-10 BALARISHTA, CH. 80-83 D30 STRI JATAKA & FULL CH. 78
// =========================================================================

@Serializable
data class VaisheshikamsaEntry(
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val dashavargaCount: Int, // 0..10 own/exalted/MT
    val shodashavargaCount: Int, // 0..16 own/exalted/MT
    val isVargottama: Boolean,
    val titleEn: String,
    val titleHi: String,
    val effectEn: String,
    val effectHi: String
)

@Serializable
data class SensitiveVargaPoints(
    val kharaDrekkana22SignFromLagna: Int,
    val kharaDrekkana22LordEn: String,
    val kharaDrekkana22LordHi: String,
    val kharaDrekkana22SignFromMoon: Int,
    val navamsha64SignFromLagna: Int,
    val navamsha64LordEn: String,
    val navamsha64LordHi: String,
    val navamsha64SignFromMoon: Int,
    val lagnaDrekkanaPart: Int, // 1=Head, 2=Torso, 3=Lower
    val drekkanaLimbMapEn: String,
    val drekkanaLimbMapHi: String,
    val liveTransitAlertEn: String,
    val liveTransitAlertHi: String,
    val hasActiveTransitHit: Boolean = false
)

@Serializable
data class GrahaYuddhaEvent(
    val planetAId: String,
    val planetBId: String,
    val planetAEn: String,
    val planetBEn: String,
    val planetAHi: String,
    val planetBHi: String,
    val angularSeparationDeg: Double,
    val victorId: String,
    val victorEn: String,
    val victorHi: String,
    val vanquishedEn: String,
    val vanquishedHi: String,
    val effectEn: String,
    val effectHi: String
)

@Serializable
data class DevataGuidanceItem(
    val roleEn: String,
    val roleHi: String,
    val basisEn: String,
    val basisHi: String,
    val deityEn: String,
    val deityHi: String,
    val mantraDevanagari: String,
    val benefitEn: String,
    val benefitHi: String
)

@Serializable
data class BalarishtaCheckItem(
    val id: String,
    val isBhanga: Boolean, // true = protection/cancellation, false = vulnerability rule
    val isTriggered: Boolean,
    val titleEn: String,
    val titleHi: String,
    val detailEn: String,
    val detailHi: String,
    val chapterCitation: String
)

@Serializable
data class BalarishtaAuditReport(
    val vulnerabilityCount: Int,
    val protectionCount: Int,
    val netProtected: Boolean,
    val summaryEn: String,
    val summaryHi: String,
    val items: List<BalarishtaCheckItem>,
    val educationalNoteEn: String,
    val educationalNoteHi: String
)

@Serializable
data class StriJatakaD30Reading(
    val lagnaD30LordEn: String,
    val lagnaD30LordHi: String,
    val moonD30LordEn: String,
    val moonD30LordHi: String,
    val trimsamshaThemeEn: String,
    val trimsamshaThemeHi: String,
    val seventhAndEighthNoteEn: String,
    val seventhAndEighthNoteHi: String,
    val empoweringGuidanceEn: String,
    val empoweringGuidanceHi: String,
    val chapterCitation: String = "BPHS Ch. 80–83"
)

@Serializable
data class NashtaJatakaFullSteps(
    val ayanaEn: String,
    val ayanaHi: String,
    val rituEn: String,
    val rituHi: String,
    val masaEn: String,
    val masaHi: String,
    val pakshaEn: String,
    val pakshaHi: String,
    val tithiNumber: Int,
    val nakshatraNumber: Int,
    val methodNoteEn: String,
    val methodNoteHi: String
)

// =========================================================================
// PHASE 11: BHAVA CHALIT SHIFTS, DUAL WHEEL, KALACHAKRA GATI & SHODHANA
// =========================================================================

@Serializable
data class BhavaChalitShiftEntry(
    val planetId: String,
    val nameEn: String,
    val nameHi: String,
    val houseD1: Int,
    val houseChalit: Int,
    val shifted: Boolean,
    val shiftNoteEn: String,
    val shiftNoteHi: String
)

@Serializable
data class DualWheelTransitLink(
    val transitPlanetId: String,
    val transitNameEn: String,
    val transitNameHi: String,
    val transitSignIndex: Int,
    val transitDegInSign: Double,
    val houseFromLagna: Int,
    val houseFromMoon: Int,
    val kakshyaLordEn: String,
    val kakshyaLordHi: String,
    val kakshyaHasBindu: Boolean,
    val hits64Navamsha: Boolean,
    val hits22Drekkana: Boolean,
    val aspectedNatalPlanetsEn: List<String>
)

@Serializable
data class KalachakraGatiNode(
    val stepIndex: Int,
    val signIndex: Int,
    val years: Int,
    val gatiType: String, // NORMAL, MANDOOKA, SIMHAVALOKANA, MARKATA
    val gatiLabelEn: String,
    val gatiLabelHi: String,
    val gatiEffectEn: String,
    val gatiEffectHi: String,
    val isCurrent: Boolean
)

@Serializable
data class KalachakraGatiReport(
    val dehaSignIndex: Int,
    val jeevaSignIndex: Int,
    val directionLabelEn: String,
    val directionLabelHi: String,
    val dehaGuidanceEn: String,
    val dehaGuidanceHi: String,
    val jeevaGuidanceEn: String,
    val jeevaGuidanceHi: String,
    val steps: List<KalachakraGatiNode>
)

@Serializable
data class ShodhanaDerivationTable(
    val entityId: String, // sun..saturn or lagna
    val nameEn: String,
    val nameHi: String,
    val rawBindus: List<Int>,
    val afterTrikona: List<Int>,
    val afterEkadhipatya: List<Int>,
    val rashiPinda: Int,
    val grahaPinda: Int,
    val shodhyaPinda: Int
)

@Serializable
data class MonthlyKakshyaDay(
    val dateIso: String,
    val dayOfMonth: Int,
    val moonSignIndex: Int,
    val savBindus: Int,
    val kakshyaLordEn: String,
    val kakshyaLordHi: String,
    val hasKakshyaBindu: Boolean,
    val tier: String // AUSPICIOUS, MODERATE, CAUTION
)

// =========================================================================
// PHASE 12: FULL 2-CHART VIVAHA KUNDLI MILAN (BPHS ENHANCED)
// =========================================================================

@Serializable
data class ManglikThreeAxisAudit(
    val groomFromLagna: Boolean,
    val groomFromMoon: Boolean,
    val groomFromVenus: Boolean,
    val groomCancelled: Boolean,
    val brideFromLagna: Boolean,
    val brideFromMoon: Boolean,
    val brideFromVenus: Boolean,
    val brideCancelled: Boolean,
    val overallCompatible: Boolean,
    val summaryEn: String,
    val summaryHi: String
)

@Serializable
data class NavamshaUpapadaSynastry(
    val groomUpapadaSign: Int,
    val brideUpapadaSign: Int,
    val upapadaAxisDistance: Int,
    val d9SeventhHarmonyScore: Int, // 0..100
    val partnerSavOnLagnaMoonScore: Int, // 0..100
    val summaryEn: String,
    val summaryHi: String
)

@Serializable
data class DashaSandhiWindow(
    val year: Int,
    val groomDashaEn: String,
    val brideDashaEn: String,
    val isSandhiOverlap: Boolean,
    val noteEn: String,
    val noteHi: String
)

@Serializable
data class BphsKundliMilanReport(
    val groomName: String,
    val brideName: String,
    val gunaMilan: GunaMilanReport,
    val manglikAudit: ManglikThreeAxisAudit,
    val d9UpapadaSynastry: NavamshaUpapadaSynastry,
    val dashaSandhiWindows: List<DashaSandhiWindow>,
    val compositeScore: Int, // 0..100
    val verdictEn: String,
    val verdictHi: String,
    val remediesEn: List<String>,
    val remediesHi: List<String>
)

// =========================================================================
// UNIFIED PHASE 9-12 CONTAINER ON BphsExtendedReport
// =========================================================================

@Serializable
data class BphsEncyclopedicReport(
    // Phase 9
    val planetInHousePhalas: List<PlanetInHousePhala> = emptyList(),
    val lagnaAndPadaProfile: LagnaAndPadaProfile? = null,
    val chartSwarupa: ChartSwarupaProfile? = null,
    val yoginiAndCharaPhala: YoginiAndCharaDashaPhala? = null,
    // Phase 10
    val vaisheshikamsas: List<VaisheshikamsaEntry> = emptyList(),
    val sensitiveVargaPoints: SensitiveVargaPoints? = null,
    val grahaYuddhaEvents: List<GrahaYuddhaEvent> = emptyList(),
    val devataGuidance: List<DevataGuidanceItem> = emptyList(),
    val balarishtaAudit: BalarishtaAuditReport? = null,
    val striJatakaD30: StriJatakaD30Reading? = null,
    val nashtaJatakaFullSteps: NashtaJatakaFullSteps? = null,
    // Phase 11
    val chalitShifts: List<BhavaChalitShiftEntry> = emptyList(),
    val dualWheelTransits: List<DualWheelTransitLink> = emptyList(),
    val kalachakraGati: KalachakraGatiReport? = null,
    val shodhanaTables: List<ShodhanaDerivationTable> = emptyList(),
    val monthlyKakshyaCalendar: List<MonthlyKakshyaDay> = emptyList()
)
