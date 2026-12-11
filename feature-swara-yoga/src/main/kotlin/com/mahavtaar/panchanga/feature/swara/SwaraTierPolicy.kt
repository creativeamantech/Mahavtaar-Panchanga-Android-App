package com.mahavtaar.panchanga.feature.swara

import androidx.compose.runtime.Immutable
import com.mahavtaar.panchanga.domain.model.AccessPolicy
import com.mahavtaar.panchanga.domain.model.AppFeatureKey
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.SwaraTier

enum class SwaraTabType {
    LIVE,
    CSV_TABLE,
    GUIDANCE,
    TATTVAS,
    ALIGNMENT
}

@Immutable
data class SwaraVisibilityConfig(
    val tier: SwaraTier,
    val isPureNadiOnlyMode: Boolean = false,
    val includeLunarWindows: Boolean,
    val showSolarMidday: Boolean = true,
    val showHeroTattvaAndDetails: Boolean,
    val showSlokaCard: Boolean,
    val showBoundarySwaras: Boolean,
    val showCalendarSync: Boolean = true,
    val showGuidanceWorks: Boolean,
    val showTithiRulesTable: Boolean,
    val showTattvaExplorer: Boolean,
    val showNakshatraAlignment: Boolean,
    val showMasterTables: Boolean,
    val visibleTabs: List<SwaraTabType>
)

fun resolveSwaraVisibility(policy: AccessPolicy): SwaraVisibilityConfig {
    val isPureNadiOnlyMode = !policy.hasFeature(AppFeatureKey.SWARA_KNOWLEDGE_DETAILS) &&
        !policy.hasFeature(AppFeatureKey.SWARA_TIER_SADHAK) &&
        !policy.hasFeature(AppFeatureKey.SWARA_TIER_YOGI) &&
        !policy.hasFeature(AppFeatureKey.SWARA_TIER_TAPASVI) &&
        !policy.hasFeature(AppFeatureKey.SWARA_GUIDANCE_WORKS) &&
        !policy.hasFeature(AppFeatureKey.SWARA_TITHI_RULES_TABLE) &&
        !policy.hasFeature(AppFeatureKey.SWARA_TATTVA_EXPLORER) &&
        !policy.hasFeature(AppFeatureKey.SWARA_NAKSHATRA_ALIGNMENT) &&
        !policy.hasFeature(AppFeatureKey.SWARA_MASTER_TABLES)

    if (isPureNadiOnlyMode) {
        return SwaraVisibilityConfig(
            tier = SwaraTier.SADHAKA,
            isPureNadiOnlyMode = true,
            includeLunarWindows = false,
            showSolarMidday = false,
            showHeroTattvaAndDetails = false,
            showSlokaCard = false,
            showBoundarySwaras = true,
            showCalendarSync = false,
            showGuidanceWorks = false,
            showTithiRulesTable = false,
            showTattvaExplorer = false,
            showNakshatraAlignment = false,
            showMasterTables = false,
            visibleTabs = listOf(SwaraTabType.LIVE)
        )
    }

    val tier = when {
        policy.hasFeature(AppFeatureKey.SWARA_TIER_TAPASVI) -> SwaraTier.TAPASVI
        policy.hasFeature(AppFeatureKey.SWARA_TIER_YOGI) -> SwaraTier.YOGI
        else -> SwaraTier.SADHAKA
    }

    val includeLunarWindows = tier == SwaraTier.YOGI || tier == SwaraTier.TAPASVI
    val isTapasvi = tier == SwaraTier.TAPASVI

    val showGuidanceWorks = policy.hasFeature(AppFeatureKey.SWARA_GUIDANCE_WORKS)
    val showTithiRulesTable = policy.hasFeature(AppFeatureKey.SWARA_TITHI_RULES_TABLE)
    val showTattvaExplorer = policy.hasFeature(AppFeatureKey.SWARA_TATTVA_EXPLORER)
    val showNakshatraAlignment = policy.hasFeature(AppFeatureKey.SWARA_NAKSHATRA_ALIGNMENT)
    val showMasterTables = policy.hasFeature(AppFeatureKey.SWARA_MASTER_TABLES)

    val visibleTabs = buildList {
        add(SwaraTabType.LIVE)
        add(SwaraTabType.CSV_TABLE)
        if (showGuidanceWorks || showTithiRulesTable) add(SwaraTabType.GUIDANCE)
        if (showTattvaExplorer) add(SwaraTabType.TATTVAS)
        if (showNakshatraAlignment || showMasterTables) add(SwaraTabType.ALIGNMENT)
    }

    return SwaraVisibilityConfig(
        tier = tier,
        isPureNadiOnlyMode = false,
        includeLunarWindows = includeLunarWindows,
        showSolarMidday = true,
        showHeroTattvaAndDetails = isTapasvi,
        showSlokaCard = isTapasvi,
        showBoundarySwaras = isTapasvi,
        showCalendarSync = true,
        showGuidanceWorks = showGuidanceWorks,
        showTithiRulesTable = showTithiRulesTable,
        showTattvaExplorer = showTattvaExplorer,
        showNakshatraAlignment = showNakshatraAlignment,
        showMasterTables = showMasterTables,
        visibleTabs = visibleTabs
    )
}

internal fun SwaraTier.localizedLabel(lang: AppLanguage): String = when (this) {
    SwaraTier.SADHAKA -> if (lang == AppLanguage.HINDI) "साधक" else "Sādhaka"
    SwaraTier.YOGI -> if (lang == AppLanguage.HINDI) "योगी" else "Yogī"
    SwaraTier.TAPASVI -> if (lang == AppLanguage.HINDI) "तपस्वी" else "Tapasvī"
}
