package com.mahavtaar.panchanga.domain.model

import java.util.Locale

enum class AppToolCategory(
    val titleEn: String,
    val titleHi: String,
    val shortEn: String,
    val shortHi: String
) {
    DAILY_RITUALS(
        titleEn = "Daily Rituals & Calendar",
        titleHi = "दैनिक साधना व कैलेंडर",
        shortEn = "Daily",
        shortHi = "दैनिक"
    ),
    LIVE_TIMINGS(
        titleEn = "Live Swara, Hora & Tattva",
        titleHi = "लाइव स्वर, होरा व तत्व",
        shortEn = "Live Timings",
        shortHi = "लाइव समय"
    ),
    JYOTISH_CHARTS(
        titleEn = "Jyotish & Charts",
        titleHi = "ज्योतिष व कुंडली",
        shortEn = "Jyotish",
        shortHi = "ज्योतिष"
    ),
    ALERTS_REFERENCE(
        titleEn = "Alerts, Voice & Reference",
        titleHi = "अलर्ट, ध्वनि व शब्दकोश",
        shortEn = "Alerts",
        shortHi = "अलर्ट"
    ),
    ACCOUNT_SETTINGS(
        titleEn = "Location, Account & App",
        titleHi = "स्थान, खाता व ऐप",
        shortEn = "Account",
        shortHi = "खाता"
    )
}

enum class AppToolAccent {
    SAFFRON,
    AZURE,
    EMERALD,
    PLUM
}

data class AppToolDefinition(
    val id: String,
    val category: AppToolCategory,
    val requiredPage: AppPageKey? = null,
    val requiredFeature: AppFeatureKey? = null,
    val adminOnly: Boolean = false,
    val titleEn: String,
    val titleHi: String,
    val subtitleEn: String,
    val subtitleHi: String,
    val keywords: String,
    val accent: AppToolAccent = AppToolAccent.SAFFRON,
    val isPinnable: Boolean = true
) {
    fun isAccessible(policy: AccessPolicy): Boolean {
        if (adminOnly && !policy.isAdmin) return false
        if (requiredPage != null && !policy.canAccessPage(requiredPage)) return false
        if (requiredFeature != null && !policy.hasFeature(requiredFeature)) return false
        return true
    }

    fun title(lang: AppLanguage): String = if (lang == AppLanguage.HINDI) titleHi else titleEn
    fun subtitle(lang: AppLanguage): String = if (lang == AppLanguage.HINDI) subtitleHi else subtitleEn
}

enum class GlobalSearchDomain(val labelEn: String, val labelHi: String) {
    ALL("All", "सभी"),
    TOOLS("Tools", "टूल्स"),
    TIMINGS("Today's Timings", "आज के समय"),
    ALERTS("Alerts", "अलर्ट"),
    SETTINGS("Settings", "सेटिंग्स")
}

sealed interface GlobalSearchResult {
    val stableKey: String
    val domain: GlobalSearchDomain
    val score: Int

    data class ToolResult(
        val tool: AppToolDefinition,
        val isPinned: Boolean,
        override val score: Int
    ) : GlobalSearchResult {
        override val stableKey: String = "tool_${tool.id}"
        override val domain: GlobalSearchDomain = GlobalSearchDomain.TOOLS
    }

    data class LiveTimingResult(
        val id: String,
        val titleEn: String,
        val titleHi: String,
        val timeRangeEn: String,
        val timeRangeHi: String,
        val detailEn: String,
        val detailHi: String,
        val isActiveNow: Boolean,
        val targetToolId: String,
        val keywords: String,
        override val score: Int
    ) : GlobalSearchResult {
        override val stableKey: String = "timing_$id"
        override val domain: GlobalSearchDomain = GlobalSearchDomain.TIMINGS
    }

    data class AlertRuleResult(
        val rule: NotificationRule,
        override val score: Int
    ) : GlobalSearchResult {
        override val stableKey: String = "alert_${rule.eventType.name}"
        override val domain: GlobalSearchDomain = GlobalSearchDomain.ALERTS
    }

    data class SettingActionResult(
        val id: String,
        val titleEn: String,
        val titleHi: String,
        val currentValueEn: String,
        val currentValueHi: String,
        val targetToolId: String,
        val keywords: String,
        override val score: Int
    ) : GlobalSearchResult {
        override val stableKey: String = "setting_$id"
        override val domain: GlobalSearchDomain = GlobalSearchDomain.SETTINGS
    }
}

/**
 * Single canonical registry of all Mahavtaar Panchanga tools, categories, bilingual keywords,
 * and fast offline search matching across Tools, Today's Timings, 29 Vedic Alerts, and Settings.
 */
object AppToolCatalog {

    const val MAX_PINNED_TOOLS: Int = 8

    val allTools: List<AppToolDefinition> = listOf(
        // 1. Daily Rituals & Calendar
        AppToolDefinition(
            id = "agnihotra",
            category = AppToolCategory.DAILY_RITUALS,
            requiredPage = AppPageKey.AGNIHOTRA,
            titleEn = "Agnihotra",
            titleHi = "अग्निहोत्र",
            subtitleEn = "Sunrise & sunset offering countdowns, mantras & TTS reminders",
            subtitleHi = "सूर्योदय व सूर्यास्त काउंटडाउन, मंत्र और पूर्व रिमाइंडर",
            keywords = "agnihotra sunrise sunset ahuti mantra havan fire offering samagri अग्निहोत्र सूर्योदय सूर्यास्त आहुति मंत्र हवन सामग्री",
            accent = AppToolAccent.SAFFRON
        ),
        AppToolDefinition(
            id = "agnihotra_knowledge",
            category = AppToolCategory.DAILY_RITUALS,
            requiredPage = AppPageKey.AGNIHOTRA,
            titleEn = "Agnihotra Science & Guide",
            titleHi = "अग्निहोत्र ज्ञान व विज्ञान",
            subtitleEn = "Samagri, 6 dimensions, 12 benefits, soil pH table, copper & case studies",
            subtitleHi = "सामग्री, 6 आयाम, 12 लाभ, मिट्टी pH तालिका, तांबा व वैश्विक शोध",
            keywords = "agnihotra knowledge science copper gold kund samagri ghee brown rice cow dung benefits dimensions air pollution biological chemical ozone water river borewell soil ph ratnagiri poland peru amazon 1200 biodiversity chicago cortisol tridosha radioactivity bhopal 1984 hiroshima chernobyl 1986 precaution fever homa therapy अग्निहोत्र ज्ञान विज्ञान तांबा सामग्री लाभ आयाम वायु जल मिट्टी कृषि ओजोन भोपाल चेर्नोबिल कब न करें",
            accent = AppToolAccent.EMERALD
        ),
        AppToolDefinition(
            id = "schedule",
            category = AppToolCategory.DAILY_RITUALS,
            requiredPage = AppPageKey.TODAY_SCHEDULE,
            titleEn = "Today's Schedule",
            titleHi = "आज का समय चक्र",
            subtitleEn = "Chronological Choghadiya, Muhurta & Rahu Kala timeline",
            subtitleHi = "चौघड़िया, शुभ मुहूर्त व राहु काल की समय-सारिणी",
            keywords = "schedule timeline choghadiya rahu kala kalam abhijit muhurta gulika yamaganda चौघड़िया राहु काल मुहूर्त समय",
            accent = AppToolAccent.SAFFRON
        ),
        AppToolDefinition(
            id = "calendar",
            category = AppToolCategory.DAILY_RITUALS,
            requiredPage = AppPageKey.CALENDAR,
            titleEn = "Hindu Calendar",
            titleHi = "हिन्दू कैलेंडर",
            subtitleEn = "Monthly Masa, Paksha, Tithi & festival date grid",
            subtitleHi = "मासिक मास, पक्ष, तिथि व पर्व कैलेंडर",
            keywords = "calendar month masa paksha tithi date grid hindu कैलेंडर महीना मास तिथि तारीख",
            accent = AppToolAccent.AZURE
        ),
        AppToolDefinition(
            id = "festivals",
            category = AppToolCategory.DAILY_RITUALS,
            requiredPage = AppPageKey.ANNUAL_FESTIVALS,
            titleEn = "Festivals & Vrats",
            titleHi = "वार्षिक पर्व एवं व्रत",
            subtitleEn = "Ekadashi, Pradosh, Sankashti, Purnima & major festivals",
            subtitleHi = "एकादशी, प्रदोष, संकष्टी, पूर्णिमा व प्रमुख त्योहार",
            keywords = "festivals vrat vrats ekadashi pradosh sankashti purnima amavasya shivaratri diwali holi पर्व व्रत एकादशी प्रदोष त्योहार",
            accent = AppToolAccent.SAFFRON
        ),

        // 2. Live Swara, Hora & Tattva
        AppToolDefinition(
            id = "hora",
            category = AppToolCategory.LIVE_TIMINGS,
            requiredPage = AppPageKey.HORA,
            titleEn = "Planetary Hora",
            titleHi = "ग्रह होरा",
            subtitleEn = "24 live planetary horas with active ruler & sub-tattvas",
            subtitleHi = "24 जीवंत ग्रह होरा और उप-तत्व समय",
            keywords = "hora planetary surya chandra mangal budha guru shukra shani ruler होरा ग्रह समय",
            accent = AppToolAccent.SAFFRON
        ),
        AppToolDefinition(
            id = "swara",
            category = AppToolCategory.LIVE_TIMINGS,
            requiredPage = AppPageKey.SWARA_YOGA,
            titleEn = "Swara Yoga",
            titleHi = "स्वर योग",
            subtitleEn = "Live Ida/Pingala Nadi, celestial windows & Shiva Svarodaya",
            subtitleHi = "जीवंत इड़ा/पिंगला नाड़ी, आकाशीय काल व शिव स्वरोदय",
            keywords = "swara yoga shiva swarodaya nadi ida pingala sushumna breath nostril स्वर योग नाड़ी इड़ा पिंगला सुषुम्णा",
            accent = AppToolAccent.AZURE
        ),
        AppToolDefinition(
            id = "swara_csv",
            category = AppToolCategory.LIVE_TIMINGS,
            requiredPage = AppPageKey.SWARA_YOGA,
            titleEn = "Swara Yoga CSV Table",
            titleHi = "स्वर योग CSV तालिका",
            subtitleEn = "Export multi-day Sunrise, Midday, Sunset, Moonrise & Moonset Nadis",
            subtitleHi = "सूर्योदय, मध्याह्न, सूर्यास्त, चन्द्रोदय व चन्द्रास्त नाड़ी CSV निर्यात",
            keywords = "swara csv table export excel sheet spreadsheet sunrise midday sunset moonrise moonset nadi date स्वर सीएसवी तालिका निर्यात टेबल",
            accent = AppToolAccent.EMERALD
        ),
        AppToolDefinition(
            id = "swara_calendar_sync",
            category = AppToolCategory.LIVE_TIMINGS,
            requiredPage = AppPageKey.SWARA_YOGA,
            titleEn = "Swara Google Calendar Sync",
            titleHi = "स्वर Google Calendar सिंक",
            subtitleEn = "Sync Sunrise, Midday, Sunset, Moonrise & Moonset to your chosen calendar",
            subtitleHi = "सूर्योदय, मध्याह्न, सूर्यास्त, चन्द्रोदय व चन्द्रास्त अपने चुने कैलेंडर में सिंक करें",
            keywords = "google calendar sync swara yoga sunrise sunset midday moonrise moonset choose calendar chalander गूगल कैलेंडर सिंक स्वर योग सूर्योदय सूर्यास्त मध्याह्न चन्द्रोदय चन्द्रास्त",
            accent = AppToolAccent.AZURE
        ),
        AppToolDefinition(
            id = "tattva",
            category = AppToolCategory.LIVE_TIMINGS,
            requiredPage = AppPageKey.TATTVA,
            titleEn = "Pancha Tattva",
            titleHi = "पंच तत्व",
            subtitleEn = "Live Prithvi, Jala, Agni, Vayu & Akasha elemental cycles",
            subtitleHi = "पृथ्वी, जल, अग्नि, वायु व आकाश तत्व चक्र",
            keywords = "tattva pancha prithvi jala agni tejas vayu akasha element sub-tattva तत्व पंचतत्व पृथ्वी जल अग्नि वायु आकाश",
            accent = AppToolAccent.EMERALD
        ),
        AppToolDefinition(
            id = "navtara",
            category = AppToolCategory.LIVE_TIMINGS,
            requiredPage = AppPageKey.NAVTATA,
            titleEn = "Navtara (Tara Bala)",
            titleHi = "नवतारा (तारा बल)",
            subtitleEn = "Personal Nakshatra Tara Bala cycle & daily alignment",
            subtitleHi = "जन्म नक्षत्र आधारित तारा बल व दैनिक अनुकूलता",
            keywords = "navtara tara bala janma nakshatra sampat vipat kshema sadhaka mitra नवतारा तारा बल नक्षत्र",
            accent = AppToolAccent.AZURE
        ),

        // 3. Jyotish & Charts
        AppToolDefinition(
            id = "kundli",
            category = AppToolCategory.JYOTISH_CHARTS,
            requiredPage = AppPageKey.KUNDLI,
            titleEn = "Janma Kundli",
            titleHi = "जन्म कुंडली",
            subtitleEn = "Lagna chart, Navamsha, Vimshottari Dasha & saved charts",
            subtitleHi = "लग्न कुंडली, नवांश, विंशोत्तरी दशा व सहेजी कुंडलियाँ",
            keywords = "kundli janma lagna chart navamsha dasha horoscope birth कुंडली जन्म लग्न दशा",
            accent = AppToolAccent.PLUM
        ),
        AppToolDefinition(
            id = "guna_milan",
            category = AppToolCategory.JYOTISH_CHARTS,
            requiredPage = AppPageKey.GUNA_MILAN,
            titleEn = "Guna Milan",
            titleHi = "गुण मिलान",
            subtitleEn = "Ashtakoota 36-point marriage compatibility & Manglik check",
            subtitleHi = "अष्टकूट 36 गुण विवाह मिलान एवं मांगलिक विचार",
            keywords = "guna milan ashtakoota marriage compatibility matchmaking manglik कुंडली मिलान गुण मिलान विवाह",
            accent = AppToolAccent.PLUM
        ),
        AppToolDefinition(
            id = "planets",
            category = AppToolCategory.JYOTISH_CHARTS,
            requiredPage = AppPageKey.PLANETARY_POSITIONS,
            titleEn = "Planetary Positions",
            titleHi = "ग्रह स्थिति (गोचर)",
            subtitleEn = "Live sidereal degrees, Rashi, Nakshatra & upcoming transits",
            subtitleHi = "निरयण ग्रह अंश, राशि, नक्षत्र व आगामी गोचर",
            keywords = "planets graha gochar transit ephemeris rashi degrees sun moon mars jupiter saturn ग्रह गोचर राशि",
            accent = AppToolAccent.EMERALD
        ),
        AppToolDefinition(
            id = "mantras",
            category = AppToolCategory.JYOTISH_CHARTS,
            requiredPage = AppPageKey.NAVAGRAHA_MANTRAS,
            titleEn = "Navagraha Mantras",
            titleHi = "नवग्रह मंत्र",
            subtitleEn = "Beeja mantras, Gayatri japa & planetary remedies",
            subtitleHi = "नवग्रह बीज मंत्र, गायत्री जप व वैदिक उपाय",
            keywords = "navagraha mantra japa remedies stotra beeja gayatri नवग्रह मंत्र जप उपाय स्तोत्र",
            accent = AppToolAccent.SAFFRON
        ),

        // 4. Alerts, Voice & Reference
        AppToolDefinition(
            id = "notif_studio",
            category = AppToolCategory.ALERTS_REFERENCE,
            requiredFeature = AppFeatureKey.NOTIFICATIONS_STUDIO,
            titleEn = "Notification Studio",
            titleHi = "अलर्ट व ध्वनि स्टूडियो",
            subtitleEn = "29 Vedic alerts, TTS voices, Quiet Hours, DND & Health Check",
            subtitleHi = "29 वैदिक अलर्ट, वॉयस घोषणा, क्वाइट आवर्स व हेल्थ चेक",
            keywords = "notifications alerts studio alarm voice tts tune quiet hours dnd health check running now अलर्ट सूचना ध्वनि क्वाइट",
            accent = AppToolAccent.PLUM
        ),
        AppToolDefinition(
            id = "glossary",
            category = AppToolCategory.ALERTS_REFERENCE,
            requiredFeature = AppFeatureKey.GLOSSARY_DICTIONARY,
            titleEn = "Vedic Glossary",
            titleHi = "वैदिक शब्दकोश",
            subtitleEn = "Meanings of Panchanga, Swara, Tattva & Jyotish terms",
            subtitleHi = "पंचांग, स्वर, तत्व व ज्योतिष शब्दों के सरल अर्थ",
            keywords = "glossary dictionary meaning terms help definition शब्दकोश अर्थ जानकारी",
            accent = AppToolAccent.AZURE,
            isPinnable = false
        ),

        // 5. Location, Account & App
        AppToolDefinition(
            id = "locations",
            category = AppToolCategory.ACCOUNT_SETTINGS,
            requiredPage = AppPageKey.LOCATIONS,
            titleEn = "Locations & GPS",
            titleHi = "स्थान एवं GPS",
            subtitleEn = "Switch city, coordinates, timezone & saved places",
            subtitleHi = "शहर, अक्षांश-देशांतर, समय-क्षेत्र व सहेजे स्थान बदलें",
            keywords = "location city gps timezone coordinates place स्थान शहर जीपीएस समय क्षेत्र",
            accent = AppToolAccent.EMERALD
        ),
        AppToolDefinition(
            id = "profile",
            category = AppToolCategory.ACCOUNT_SETTINGS,
            titleEn = "Profile & Google Drive Sync",
            titleHi = "प्रोफ़ाइल व गूगल ड्राइव सिंक",
            subtitleEn = "Cloud auto-backup, Drive restore & account status",
            subtitleHi = "गूगल ड्राइव ऑटो-बैकअप, रीस्टोर व खाता स्थिति",
            keywords = "profile account google drive sync backup restore cloud sign out प्रोफ़ाइल खाता गूगल ड्राइव बैकअप सिंक",
            accent = AppToolAccent.AZURE
        ),
        AppToolDefinition(
            id = "settings",
            category = AppToolCategory.ACCOUNT_SETTINGS,
            requiredPage = AppPageKey.SETTINGS,
            titleEn = "App Settings",
            titleHi = "ऐप सेटिंग्स",
            subtitleEn = "Language, Theme, Ayanamsha, Month System & Widget Glass",
            subtitleHi = "भाषा, थीम, अयनांश, मास पद्धति व होम विजेट सेटिंग्स",
            keywords = "settings theme language hindi english ayanamsha amanta purnimanta widget glass opacity 24h सेटिंग्स भाषा थीम अयनांश विजेट",
            accent = AppToolAccent.AZURE
        ),
        AppToolDefinition(
            id = "about",
            category = AppToolCategory.ACCOUNT_SETTINGS,
            requiredPage = AppPageKey.ABOUT,
            titleEn = "About Mahavtaar",
            titleHi = "महावतार के बारे में",
            subtitleEn = "Drik Ganita calculation details & app version",
            subtitleHi = "दृक् गणित गणना विवरण व ऐप संस्करण",
            keywords = "about version info app credits drik ganita बारे में जानकारी",
            accent = AppToolAccent.SAFFRON,
            isPinnable = false
        ),
        AppToolDefinition(
            id = "admin_panel",
            category = AppToolCategory.ACCOUNT_SETTINGS,
            adminOnly = true,
            titleEn = "Admin Control Panel",
            titleHi = "एडमिन नियंत्रण पैनल",
            subtitleEn = "Manage user approvals, roles & page permissions",
            subtitleHi = "उपयोगकर्ता स्वीकृति, भूमिका व पेज अनुमतियाँ",
            keywords = "admin access control users rbac approvals permissions एडमिन पैनल",
            accent = AppToolAccent.PLUM
        )
    )

    fun visibleTools(policy: AccessPolicy): List<AppToolDefinition> =
        allTools.filter { it.isAccessible(policy) }

    fun findById(id: String): AppToolDefinition? =
        allTools.firstOrNull { it.id == id }
}

/**
 * Deterministic, pure-Kotlin bilingual scoring matcher for Global Search.
 */
object GlobalSearchMatcher {

    fun scoreMatch(
        query: String,
        primaryEn: String,
        primaryHi: String,
        secondaryEn: String = "",
        secondaryHi: String = "",
        keywords: String = ""
    ): Int {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return 1

        val tokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return 1

        val pEn = primaryEn.lowercase(Locale.ROOT)
        val pHi = primaryHi.lowercase(Locale.ROOT)
        val sEn = secondaryEn.lowercase(Locale.ROOT)
        val sHi = secondaryHi.lowercase(Locale.ROOT)
        val kw = keywords.lowercase(Locale.ROOT)
        val combined = "$pEn $pHi $sEn $sHi $kw"

        if (!tokens.all { token -> combined.contains(token) }) return 0

        var score = 10
        if (pEn == q || pHi == q) score += 100
        else if (pEn.startsWith(q) || pHi.startsWith(q)) score += 70
        else if (pEn.contains(q) || pHi.contains(q)) score += 45

        tokens.forEach { token ->
            when {
                pEn.startsWith(token) || pHi.startsWith(token) -> score += 25
                pEn.contains(token) || pHi.contains(token) -> score += 18
                kw.contains(token) -> score += 10
                else -> score += 5
            }
        }
        return score
    }
}
