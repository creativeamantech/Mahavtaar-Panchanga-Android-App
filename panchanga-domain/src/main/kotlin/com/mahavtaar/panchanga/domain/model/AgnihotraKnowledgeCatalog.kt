package com.mahavtaar.panchanga.domain.model

enum class AgnihotraKnowledgeCategory(
    val key: String,
    val titleEn: String,
    val titleHi: String
) {
    ALL("all", "All", "सभी"),
    BASICS("basics", "Basics & Benefits", "परिचय व लाभ"),
    AIR_WATER("air_water", "Air, Ozone & Water", "वायु, ओज़ोन व जल"),
    SOIL_BIO("soil_bio", "Soil, Farming & Bio", "मिट्टी, कृषि व जैव"),
    HUMAN_COPPER("human_copper", "Human & Copper", "मानव व तांबा"),
    CASE_STUDIES("case_studies", "Radioactivity & Cases", "रेडियोएक्टिविटी व शोध")
}

data class AgnihotraSamagriItem(
    val id: String,
    val titleHi: String,
    val titleEn: String,
    val detailHi: String,
    val detailEn: String
)

data class AgnihotraDimensionItem(
    val number: Int,
    val titleHi: String,
    val titleEn: String,
    val subtitleHi: String,
    val subtitleEn: String
)

data class AgnihotraBenefitGroup(
    val id: String,
    val titleHi: String,
    val titleEn: String,
    val pointsHi: List<String>,
    val pointsEn: List<String>
)

data class AgnihotraMetricBadge(
    val value: String,
    val labelHi: String,
    val labelEn: String
)

data class AgnihotraSoilPhRow(
    val treatmentHi: String,
    val treatmentEn: String,
    val phValue: Float,
    val noteHi: String,
    val noteEn: String,
    val isOptimal: Boolean = false
)

data class AgnihotraKnowledgeSection(
    val id: String,
    val category: AgnihotraKnowledgeCategory,
    val titleHi: String,
    val titleEn: String,
    val subtitleHi: String,
    val subtitleEn: String,
    val summaryHi: String,
    val summaryEn: String,
    val bulletsHi: List<String>,
    val bulletsEn: List<String>,
    val metrics: List<AgnihotraMetricBadge> = emptyList(),
    val quoteText: String? = null,
    val quoteAttributionHi: String? = null,
    val quoteAttributionEn: String? = null,
    val sourceUrl: String? = null,
    val sourceLabel: String? = null,
    val searchKeywords: String
) {
    fun localizedTitle(lang: AppLanguage): String = if (lang == AppLanguage.HINDI) titleHi else titleEn
    fun localizedSubtitle(lang: AppLanguage): String = if (lang == AppLanguage.HINDI) subtitleHi else subtitleEn
    fun localizedSummary(lang: AppLanguage): String = if (lang == AppLanguage.HINDI) summaryHi else summaryEn
    fun localizedBullets(lang: AppLanguage): List<String> = if (lang == AppLanguage.HINDI) bulletsHi else bulletsEn

    fun buildSpeechText(lang: AppLanguage): String {
        return buildString {
            append(localizedTitle(lang))
            append(". ")
            append(localizedSummary(lang))
            localizedBullets(lang).forEach { bullet ->
                append(" ")
                append(bullet)
                if (!bullet.endsWith("।") && !bullet.endsWith(".")) {
                    append(if (lang == AppLanguage.HINDI) "।" else ".")
                }
            }
        }
    }
}

data class AgnihotraReferenceLink(
    val id: String,
    val label: String,
    val subtitleHi: String,
    val subtitleEn: String,
    val uri: String,
    val isEmail: Boolean = false
)

/**
 * Curated bilingual (Hindi + English) catalog of Agnihotra Vedic Knowledge,
 * Samagri, Dimensions, Benefits, Scientific Studies, Case Studies, Precautions,
 * and Official Reference Resources.
 */
object AgnihotraKnowledgeCatalog {

    val disciplinesHi: List<String> = listOf(
        "जैव ऊर्जा (Bio-Energy)",
        "मनोचिकित्सा (Psychotherapy)",
        "औषधि (Medicine)",
        "कृषि (Agriculture)",
        "जैव आनुवंशिकी (Bio-Genetics)",
        "ऋतु अभियांत्रिकी (Climate Engineering)",
        "अंतर्ग्रहीय संचार (Intra-Planetary Communication)"
    )

    val disciplinesEn: List<String> = listOf(
        "Bio-Energy",
        "Psychotherapy",
        "Medicine",
        "Agriculture",
        "Bio-Genetics",
        "Climate Engineering",
        "Intra-Planetary Communication"
    )

    val overviewHi: String =
        "अग्निहोत्र जैव ऊर्जा (Bio-Energy), मनोचिकित्सा, औषधि, कृषि, जैव आनुवंशिकी, ऋतु अभियांत्रिकी तथा अंतर्ग्रहीय संचार का प्राचीन वैदिक विज्ञान है। यह तांबे अथवा स्वर्ण के पिरामिडनुमा पात्र में सूर्योदय एवं सूर्यास्त के सटीक समय पर अग्नि द्वारा वायुमंडल के शुद्धिकरण की विधि है।"

    val overviewEn: String =
        "Agnihotra is an ancient Vedic science spanning Bio-Energy, Psychotherapy, Medicine, Agriculture, Bio-Genetics, Climate Engineering, and Intra-Planetary Communication. It purifies the atmosphere through a calibrated fire offered in a copper or gold pyramid vessel at exact sunrise and sunset."

    val samagriItems: List<AgnihotraSamagriItem> = listOf(
        AgnihotraSamagriItem(
            id = "kund",
            titleHi = "तांबे अथवा स्वर्ण का हवन कुंड",
            titleEn = "Copper or Gold Pyramid Vessel",
            detailHi = "समान ऊष्मा वितरण एवं Cu²⁺ व ऋणात्मक आयनों के उत्सर्जन हेतु",
            detailEn = "Ensures uniform heat distribution and emits Cu²⁺ & negative ions"
        ),
        AgnihotraSamagriItem(
            id = "ghee",
            titleHi = "देशी गाय का शुद्ध घी",
            titleEn = "Pure Desi Cow Ghee",
            detailHi = "केवल देशी गाय का शुद्ध घी (वनस्पति या मिश्रित नहीं)",
            detailEn = "Unadulterated indigenous (Desi) cow ghee only"
        ),
        AgnihotraSamagriItem(
            id = "cow_dung",
            titleHi = "देशी गाय के सूखे कंडे",
            titleEn = "Dried Desi Cow Dung Cakes",
            detailHi = "बिना रसायन वाले प्राकृतिक व पूर्णतः सूखे गोबर के कंडे",
            detailEn = "Natural, chemical-free, fully sun-dried cow dung cakes"
        ),
        AgnihotraSamagriItem(
            id = "brown_rice",
            titleHi = "चावल के दाने (अखंडित ब्राउन राइस)",
            titleEn = "Unprocessed Whole Brown Rice",
            detailHi = "टूटे हुए या पॉलिश किए हुए नहीं — केवल साबुत अक्षत दाने",
            detailEn = "Whole, unbroken, unpolished brown rice grains"
        )
    )

    val dimensionsIntroHi: String =
        "अग्निहोत्र की ऊर्जा का प्रभाव ब्रह्मांड की हर एक कोशिका, हर एक अणु और हर एक परमाणु पर होता है, क्योंकि यह ब्रह्मांड के नियमों द्वारा संचालित होता है।"

    val dimensionsIntroEn: String =
        "Agnihotra's healing energy resonates through every cell, molecule, and atom because it operates in direct harmony with universal natural law."

    val dimensions: List<AgnihotraDimensionItem> = listOf(
        AgnihotraDimensionItem(1, "मानव शरीर, मन एवं आत्मा", "Human Body, Mind & Soul", "मानसिक शांति व चेतना विकास", "Mental clarity & spiritual growth"),
        AgnihotraDimensionItem(2, "पेड़ एवं पौधे", "Trees & Plants", "तीव्र अंकुरण व रोग प्रतिरोधकता", "Faster germination & vitality"),
        AgnihotraDimensionItem(3, "गोधन (गाय) एवं जीव-जंतु", "Cows & All Living Creatures", "सकारात्मक आभामंडल व पोषण", "Protective aura & wellbeing"),
        AgnihotraDimensionItem(4, "वायु (वायुमंडल)", "Air & Atmosphere", "जैव व रासायनिक प्रदूषण में कमी", "Reduces biological & chemical pollution"),
        AgnihotraDimensionItem(5, "जल", "Water", "विद्युत-चुंबकीय गुण व शुद्धिकरण", "Molecular & river/borewell purification"),
        AgnihotraDimensionItem(6, "धरती (मिट्टी / Soil)", "Earth (Soil)", "गुणवत्ता व उत्पादकता में वृद्धि", "Increases soil quality & productivity")
    )

    val benefitGroups: List<AgnihotraBenefitGroup> = listOf(
        AgnihotraBenefitGroup(
            id = "mind_spirit",
            titleHi = "मन, चेतना व आध्यात्मिक लाभ",
            titleEn = "Mind, Consciousness & Spiritual",
            pointsHi = listOf(
                "चेतना के स्तर में वृद्धि",
                "एकाग्रता एवं मानसिक शांति में सहायक",
                "सृजनात्मक विचारों में वृद्धि",
                "आध्यात्मिक चेतना का विस्तार करता है"
            ),
            pointsEn = listOf(
                "Elevates level of consciousness",
                "Enhances concentration and inner peace",
                "Stimulates creative thinking",
                "Expands spiritual awareness"
            )
        ),
        AgnihotraBenefitGroup(
            id = "health_prana",
            titleHi = "स्वास्थ्य, प्राण व सकारात्मक ऊर्जा",
            titleEn = "Health, Prana & Positive Energy",
            pointsHi = listOf(
                "स्वास्थ्य लाभ एवं मानव कल्याण में सहायक",
                "प्राण ऊर्जा में वृद्धि",
                "शारीरिक, मानसिक एवं भावनात्मक स्वास्थ्य को बढ़ाता है",
                "नकारात्मक ऊर्जा को दूर कर नई सकारात्मक ऊर्जा का संचार करता है"
            ),
            pointsEn = listOf(
                "Supports overall health and human welfare",
                "Increases vital Prana energy",
                "Strengthens physical, mental & emotional health",
                "Dispels negative energy and infuses fresh positive energy"
            )
        ),
        AgnihotraBenefitGroup(
            id = "environment_shield",
            titleHi = "वातावरण, ओज़ोन व रेडिएशन सुरक्षा",
            titleEn = "Atmosphere, Ozone & Radiation Shield",
            pointsHi = listOf(
                "वातावरण का समग्र शुद्धिकरण",
                "नकारात्मक वातावरणीय ऊर्जा को दूर करता है",
                "ओज़ोन लेयर की क्षति की मरम्मत में सहायक",
                "वायु से हानिकारक रेडिएशन को दूर करता है"
            ),
            pointsEn = listOf(
                "Comprehensive atmospheric purification",
                "Neutralizes stagnant environmental negativity",
                "Helps repair Ozone layer depletion",
                "Reduces harmful airborne radiation"
            )
        )
    )

    val allTwelveBenefitsHi: List<String> = benefitGroups.flatMap { it.pointsHi }
    val allTwelveBenefitsEn: List<String> = benefitGroups.flatMap { it.pointsEn }

    val soilPhTableRows: List<AgnihotraSoilPhRow> = listOf(
        AgnihotraSoilPhRow(
            treatmentHi = "एग्रो केमिकल्स (Agro Chemicals)",
            treatmentEn = "Agro Chemicals",
            phValue = 9.86f,
            noteHi = "अत्यधिक क्षारीय (हानिकारक)",
            noteEn = "Strongly alkaline (degraded)",
            isOptimal = false
        ),
        AgnihotraSoilPhRow(
            treatmentHi = "वर्मी कम्पोस्ट (Vermi Compost)",
            treatmentEn = "Vermi Compost",
            phValue = 9.06f,
            noteHi = "क्षारीय स्तर (सुधार आरंभ)",
            noteEn = "Alkaline (moderate improvement)",
            isOptimal = false
        ),
        AgnihotraSoilPhRow(
            treatmentHi = "वर्मी कम्पोस्ट + अग्निहोत्र राख",
            treatmentEn = "Vermi Compost + Agnihotra Ash",
            phValue = 7.67f,
            noteHi = "संतुलित / कृषि हेतु सर्वोत्तम",
            noteEn = "Near-neutral / optimal for crops",
            isOptimal = true
        )
    )

    val precautionTitleHi: String = "अग्निहोत्र कब नहीं करना चाहिए"
    val precautionTitleEn: String = "When Not to Perform Agnihotra"
    val precautionIntroHi: String = "जब कभी हमारा व्यक्तिगत ऊर्जा क्षेत्र असंतुलित या बिगड़ा हुआ हो, तब अग्निहोत्र न करें:"
    val precautionIntroEn: String = "Avoid performing Agnihotra whenever the personal energy field is disturbed:"
    val precautionBulletsHi: List<String> = listOf(
        "जब शरीर में बहुत तेज़ बुखार हो।",
        "जब शरीर से किसी भी प्रकार का रक्तस्राव हो रहा हो (मासिक धर्म / M.C. या कोई घाव आदि)।"
    )
    val precautionBulletsEn: List<String> = listOf(
        "During high fever.",
        "During any form of active bleeding, including menstruation (M.C.)."
    )

    val sections: List<AgnihotraKnowledgeSection> = listOf(
        AgnihotraKnowledgeSection(
            id = "air_pollution",
            category = AgnihotraKnowledgeCategory.AIR_WATER,
            titleHi = "वायु प्रदूषण एवं ओज़ोन परत पर प्रभाव",
            titleEn = "Air Pollution & Ozone Layer Impact",
            subtitleHi = "जैविक (Cu²⁺), रासायनिक (O⁻ / OH⁻), धुएँ के यौगिक व ओज़ोन सुरक्षा",
            subtitleEn = "Biological (Cu²⁺), Chemical (O⁻ / OH⁻), Organic Fumes & Ozone Repair",
            summaryHi = "अग्निहोत्र वायु के दोनों प्रमुख प्रदूषणों — जैविक (Biological) तथा रासायनिक (Chemical) — को कम व निष्क्रिय करता है और मुक्त मूलकों (Free Radicals) के माध्यम से ओज़ोन परत की क्षति की मरम्मत में सहायक होता है।",
            summaryEn = "Agnihotra counters both Biological and Chemical air pollution while releasing free radicals that support atmospheric and Ozone layer repair.",
            bulletsHi = listOf(
                "जैविक प्रदूषण (Biological Pollution): तांबा एक जैव-नाशी (Antimicrobial) धातु है। तांबे के हवन कुंड में अग्निहोत्र करने पर Cu²⁺ आयन मुक्त होते हैं, जो घातक बैक्टीरिया, वायरस और फंगस की कोशिका भित्ति (Cell Wall) को भेदकर नष्ट कर देते हैं।",
                "रासायनिक प्रदूषण (Chemical Pollution): अग्निहोत्र के समय O⁻ एवं OH⁻ जैसे ऋणात्मक (Negative) आयन निकलते हैं, जो वायु की विषैली गैसों — नाइट्रोजन ऑक्साइड (NO₂) और सल्फर ऑक्साइड (SO₂) — से अभिक्रिया कर उन्हें न्यूट्रलाइज (निष्क्रिय) कर देते हैं।",
                "अग्निहोत्र धुएँ (Fumes) के कार्बनिक यौगिक: देशी गाय के घी, गोबर के कंडे और चावल की आहुति से फॉर्मिक एल्डिहाइड (Formic Aldehyde), कार्बोनिल कंपाउंड, मीथेन, ईथेन व नाइट्रोजन ऑक्साइड मुक्त होते हैं, जिनमें एंटी-फंगल व एंटी-बैक्टीरियल गुण होते हैं।",
                "1981 का वैज्ञानिक प्रयोग: एक पात्र में बैक्टीरिया रखकर अग्निहोत्र करने पर बैक्टीरिया कॉलोनी में 70–90% तक की कमी दर्ज की गई।",
                "ओज़ोन परत पर प्रभाव: अग्निहोत्र से उत्पन्न Free Radicals ओज़ोन परत की क्षति की मरम्मत करते हैं — एक सामान्य व्यक्ति द्वारा ओज़ोन संरक्षण का यह सरल माध्यम माना जाता है।"
            ),
            bulletsEn = listOf(
                "Biological Pollution: Copper possesses documented antimicrobial properties. Heating the copper pyramid releases Cu²⁺ ions that penetrate the cell walls of harmful bacteria, viruses, and fungi to neutralize them.",
                "Chemical Pollution: Negative ions (O⁻ and OH⁻) released during Agnihotra react with toxic atmospheric gases such as Nitrogen Oxide (NO₂) and Sulphur Oxide (SO₂), neutralizing their harmful effects.",
                "Organic Fumes: Offering Desi cow ghee, cow dung cakes, and brown rice releases organic compounds — Formic Aldehyde, Carbonyl Compounds, Methane, Ethane, and Nitrogen Oxide — exhibiting antifungal and antibacterial air-purifying activity.",
                "1981 Microbiological Trial: Scientists exposed cultured bacterial colonies to Agnihotra and observed a 70–90% reduction in bacterial count.",
                "Ozone Layer Effect: Free radicals generated during Agnihotra aid in repairing Ozone layer depletion, providing an accessible everyday environmental practice."
            ),
            metrics = listOf(
                AgnihotraMetricBadge("70–90%", "बैक्टीरिया में कमी (1981)", "Bacteria Drop (1981)"),
                AgnihotraMetricBadge("Cu²⁺", "जैव-नाशी आयन", "Antimicrobial Ions"),
                AgnihotraMetricBadge("O⁻ / OH⁻", "NO₂ व SO₂ निष्क्रिय", "Neutralizes NO₂ & SO₂")
            ),
            searchKeywords = "air pollution biological chemical cu2 oh no2 so2 ozone formaldehyde carbonyl methane ethane bacteria 1981 वायु प्रदूषण ओजोन जीवाणु"
        ),
        AgnihotraKnowledgeSection(
            id = "water_purification",
            category = AgnihotraKnowledgeCategory.AIR_WATER,
            titleHi = "जल, नदी एवं बोरवेल के पानी पर प्रभाव",
            titleEn = "Water, River & Borewell Purification",
            subtitleHi = "विद्युत-चुंबकीय पारगम्यता, नदी शुद्धिकरण व बोरवेल pH संतुलन",
            subtitleEn = "Electric-Magnetic Permeability, River Ash Study & Borewell Salinity",
            summaryHi = "अग्निहोत्र के ऊर्जा आभामंडल से जल की विद्युत (Electric) एवं चुंबकीय (Magnetic) पारगम्यता (Permeability) में सकारात्मक परिवर्तन आता है, जिससे जल के अणुओं की गुणवत्ता बढ़ती है।",
            summaryEn = "Agnihotra's energetic field modifies the electric and magnetic permeability of water, enhancing its molecular properties — vital since human and living bodies are 70–75% water.",
            bulletsHi = listOf(
                "आभामंडल प्रभाव: अग्निहोत्र करते समय कुंड के पास रखी पानी की बोतल के अणुओं के गुणों में उल्लेखनीय सुधार देखा गया है। चूंकि मानव शरीर में 70–75% जल होता है, यह सभी जीवों को सकारात्मक रूप से प्रभावित करता है।",
                "नदी के जल पर प्रयोग: नदी के एक चयनित हिस्से में प्रतिदिन दोनों समय अग्निहोत्र की राख मिलाने पर राख के आयनों ने विषैले रसायनों को न्यूट्रलाइज किया और बड़े हानिकारक अणुओं को सुरक्षित अणुओं में परिवर्तित किया।",
                "नदी परिणाम: उस हिस्से का जल नदी के शेष भाग की तुलना में अधिक स्वच्छ एवं पीने योग्य पाया गया, तथा वहाँ जलचर जीवों की संख्या भी अधिक मिली।",
                "बोरवेल व कुएं का जल: बोरवेल या कुएं के पानी में अग्निहोत्र की राख मिलाने से जल का pH संतुलित होकर कम होता है और लगभग छह माह में पानी का खारापन (Salinity) काफी घट जाता है।"
            ),
            bulletsEn = listOf(
                "Aura & Molecular Shift: Water placed near an Agnihotra pyramid exhibits measurable shifts in electric and magnetic permeability. Because living bodies are 70–75% water, this supports biological harmony.",
                "River Water Experiment: Adding Agnihotra ash twice daily to a designated river segment allowed ash ions to neutralize chemical pollutants and break complex toxic molecules into benign forms.",
                "Observed River Outcome: The treated stretch tested noticeably cleaner and more potable than untreated sections, with visibly richer aquatic life.",
                "Borewell & Well Water: Adding Agnihotra ash to borewell or well water gradually lowers excess pH and significantly reduces salinity within roughly six months."
            ),
            metrics = listOf(
                AgnihotraMetricBadge("70–75%", "मानव शरीर में जल", "Water in Human Body"),
                AgnihotraMetricBadge("6 माह", "बोरवेल खारापन में कमी", "Salinity Reduction"),
                AgnihotraMetricBadge("pH ↓", "क्षारीय जल संतुलन", "Balanced Water pH")
            ),
            searchKeywords = "water river borewell well salinity ph magnetic electric permeability जल नदी बोरवेल कुआं खारापन"
        ),
        AgnihotraKnowledgeSection(
            id = "soil_agriculture",
            category = AgnihotraKnowledgeCategory.SOIL_BIO,
            titleHi = "मिट्टी, जैविक कृषि एवं वैश्विक प्रयोग",
            titleEn = "Soil Health, Homa Farming & Global Trials",
            subtitleHi = "रत्नागिरि pH तालिका, पोलैंड अम्लीय भूमि व पेरू 1200 हेक्टेयर अमेज़न प्रयोग",
            subtitleEn = "Ratnagiri pH Table, Poland pH 4.4 Recovery & Peru 1200-Ha Amazon Trial",
            summaryHi = "रासायनिक उर्वरकों से नष्ट हो रही मिट्टी के लाभकारी सूक्ष्मजीवों को अग्निहोत्र की राख पुनः जीवित करती है — नाइट्रोजन फिक्सिंग बैक्टीरिया को 100 गुना और फॉस्फोरस घुलनशील बैक्टीरिया को 1000 गुना तक बढ़ाती है।",
            summaryEn = "Agnihotra ash restores soil depleted by chemical fertilizers, boosting Nitrogen-fixing bacteria by 100× and Phosphorus-solubilizing bacteria by 1000× while stabilizing extreme soil pH.",
            bulletsHi = listOf(
                "लाभकारी जीवाणु वृद्धि: खेत की मिट्टी में अग्निहोत्र राख मिलाने से हानिकारक जीवाणु घटते हैं, Nitrogen Fixing Bacteria 100 गुना तथा Phosphorus Solubilizing Bacteria 1000 गुना बढ़ जाते हैं।",
                "रत्नागिरि कॉलेज प्रयोग (IJSE में प्रकाशित): विभिन्न उपचारों में मिट्टी का pH — एग्रो केमिकल्स (9.86), वर्मी कम्पोस्ट (9.06), तथा वर्मी कम्पोस्ट + अग्निहोत्र राख (7.67 — कृषि हेतु सर्वाधिक संतुलित) दर्ज किया गया।",
                "पोलैंड प्रयोग: पोलैंड के एक अत्यंत अम्लीय (pH 4.4) बंजर क्षेत्र में अग्निहोत्र राख मिलाने से मिट्टी का pH न्यूट्रल हो गया, बीजों का अंकुरण (Germination) तीव्र हुआ और पौधों की रोग प्रतिरोधक क्षमता व गुणवत्ता बढ़ी।",
                "पेरू गणराज्य (Amazon) 1200 हेक्टेयर प्रयोग: पेरू के राष्ट्रपति कार्यालय द्वारा नियुक्त कृषि अभियंताओं ने 6 माह तक सभी फसलों पर परीक्षण किया — परिणामस्वरूप प्रति हेक्टेयर अधिक उत्पादन, बेहतर स्वाद-रंग-गुणवत्ता, अधिक रोग प्रतिरोधकता, लंबी Shelf Life, कम समय में पकना और प्रति हेक्टेयर कम लागत प्राप्त हुई।"
            ),
            bulletsEn = listOf(
                "Beneficial Soil Microbiome: Mixing Agnihotra ash into farmland suppresses harmful pathogens while multiplying Nitrogen-Fixing Bacteria 100× and Phosphorus-Solubilizing Bacteria 1000×.",
                "Ratnagiri College Study (published in International Journal of Science & Engineering): Soil pH improved from 9.86 (Agro Chemicals) and 9.06 (Vermi Compost) to an optimal 7.67 (Vermi Compost + Agnihotra Ash).",
                "Poland Acidic Soil Trial: Previously uncultivable acidic land at pH 4.4 was neutralized with Agnihotra ash, accelerating seed germination and increasing plant immunity and quality.",
                "Republic of Peru Amazon Trial (1200 Hectares, 6 Months): Agronomical engineers appointed by the President's Office observed higher yield per hectare, superior taste/color/disease resistance, longer shelf life, faster crop maturity, and lower per-hectare farming cost."
            ),
            metrics = listOf(
                AgnihotraMetricBadge("100×", "नाइट्रोजन फिक्सिंग जीवाणु", "N-Fixing Bacteria"),
                AgnihotraMetricBadge("1000×", "फॉस्फोरस घुलनशील जीवाणु", "P-Solubilizing Bacteria"),
                AgnihotraMetricBadge("1200 ha", "पेरू अमेज़न प्रयोग (6 माह)", "Peru Amazon Trial"),
                AgnihotraMetricBadge("4.4 → 7", "पोलैंड मिट्टी pH सुधार", "Poland pH Neutralized")
            ),
            searchKeywords = "soil agriculture farming ph ratnagiri poland peru amazon 1200 nitrogen phosphorus bacteria vermi compost germination shelf life मिट्टी कृषि खेती रत्नागिरि पोलैंड पेरू"
        ),
        AgnihotraKnowledgeSection(
            id = "biodiversity",
            category = AgnihotraKnowledgeCategory.SOIL_BIO,
            titleHi = "जैव विविधता (Bio-Diversity) पर प्रभाव",
            titleEn = "Impact on Bio-Diversity & Pollinators",
            subtitleHi = "औषधीय वनस्पतियाँ, पक्षियों का आगमन व परागण वृद्धि (IJPE शोध)",
            subtitleEn = "Medicinal Flora, Bird Life & Pollinator Abundance (IJPE Study)",
            summaryHi = "नियमित अग्निहोत्र पेड़-पौधों की जैविक ऊर्जा और स्थानीय पारिस्थितिकी तंत्र (जैव विविधता) में प्राकृतिक संतुलन स्थापित करता है।",
            summaryEn = "Daily Agnihotra harmonizes botanical bio-energy and naturally restores local ecological biodiversity.",
            bulletsHi = listOf(
                "दुर्लभ औषधीय पौधे: भारत के कई विश्वविद्यालयों के दीर्घकालिक प्रयोगों में पाया गया कि जहाँ प्रतिदिन अग्निहोत्र होता है, वहाँ ऐसे औषधीय पौधे स्वतः उगने लगते हैं जो पहले उस क्षेत्र में नहीं थे।",
                "पक्षियों का आगमन: नियमित अग्निहोत्र स्थल के आसपास विभिन्न प्रजातियों के पक्षियों की उपस्थिति स्पष्ट रूप से बढ़ती है।",
                "परागण एवं फसल उपज: नियमित अग्निहोत्र वाले क्षेत्रों में लाभकारी कीटों व परागणकों (Pollinators / Bees) की संख्या में वृद्धि पाई गई, जिससे पौधों का उत्पादन और फलों की प्राप्ति बढ़ती है।"
            ),
            bulletsEn = listOf(
                "Medicinal Flora Re-emergence: Multi-year observations across Indian universities noted spontaneous appearance of medicinal plant species previously absent from the test area.",
                "Avian Diversity: Diverse bird species consistently return to and nest near locations where Agnihotra is performed daily.",
                "Pollinators & Fruit Yield: Regular Agnihotra sites recorded higher beneficial insect and pollinator populations, directly enhancing plant production and fruit yield."
            ),
            sourceUrl = "https://www.ijplantenviro.com/index.php/IJPE/article/view/1122/614",
            sourceLabel = "IJPE Research Paper (Article #1122)",
            searchKeywords = "biodiversity plants medicinal birds pollinators ijpe जैव विविधता पौधे पक्षी औषधीय"
        ),
        AgnihotraKnowledgeSection(
            id = "human_health",
            category = AgnihotraKnowledgeCategory.HUMAN_COPPER,
            titleHi = "मानव स्वास्थ्य एवं मानसिक तनाव पर प्रभाव",
            titleEn = "Human Health, Stress & Tridosha Balance",
            subtitleHi = "शिकागो मेडिकल यूनिवर्सिटी कॉर्टिसोल अध्ययन, त्रिदोष व कॉपर आयन",
            subtitleEn = "Chicago Medical University Cortisol Study, Tridosha & Copper Ions",
            summaryHi = "अग्निहोत्र तनाव व अवसाद को कम करता है, आयुर्वेदिक त्रिदोष (वात, पित्त, कफ) को संतुलित करता है और प्राण ऊर्जा में वृद्धि करता है।",
            summaryEn = "Agnihotra lowers stress and depression, balances the three Ayurvedic Doshas (Vata, Pitta, Kapha), and elevates vital Prana energy.",
            bulletsHi = listOf(
                "तनाव व अवसाद से मुक्ति: नियमित अग्निहोत्र मानसिक शांति प्रदान करता है और नकारात्मक भावनात्मक भार को शांत करता है।",
                "त्रिदोष संतुलन एवं प्राण वृद्धि: वात, पित्त और कफ के संतुलन के साथ शरीर की जीवनी शक्ति (प्राण) सुदृढ़ होती है।",
                "Medical University of Chicago प्रयोग: परीक्षा के तनाव से गुजर रहे मेडिकल छात्रों की लार (Saliva) में कॉर्टिसोल (Cortisol) की मात्रा अग्निहोत्र से पहले और बाद में जांची गई — Single-Blind और Double-Blind दोनों परीक्षणों में तनाव में सकारात्मक कमी पाई गई।",
                "सूक्ष्म कॉपर (Cu) आयन की भूमिका: मानव शरीर को अत्यंत सूक्ष्म मात्रा में कॉपर आयनों की आवश्यकता होती है, जो लाल रक्त कणिकाओं (RBC) के निर्माण और अस्थि व प्रतिरक्षा तंत्र के रखरखाव में महत्वपूर्ण भूमिका निभाते हैं।"
            ),
            bulletsEn = listOf(
                "Stress & Depression Relief: Calms the nervous system and reduces mental fatigue and depressive states.",
                "Tridosha & Prana Balance: Harmonizes Vata, Pitta, and Kapha while strengthening vital Prana energy.",
                "Medical University of Chicago Study: Researchers measured salivary cortisol in medical students under exam stress before and after Agnihotra; both single-blind and double-blind trials confirmed meaningful stress reduction.",
                "Trace Copper (Cu) Role: Minute trace copper ions support red blood cell (RBC) formation and help maintain healthy skeletal and immune systems."
            ),
            metrics = listOf(
                AgnihotraMetricBadge("Cortisol ↓", "शिकागो डबल-ब्लाइंड शोध", "Chicago Double-Blind"),
                AgnihotraMetricBadge("त्रिदोष", "वात · पित्त · कफ संतुलन", "Vata · Pitta · Kapha"),
                AgnihotraMetricBadge("RBC + Cu", "रक्त व प्रतिरक्षा सहयोग", "Blood & Bone Support")
            ),
            searchKeywords = "human stress cortisol chicago medical university tridosha vata pitta kapha rbc copper मानव तनाव कॉर्टिसोल त्रिदोष"
        ),
        AgnihotraKnowledgeSection(
            id = "why_copper",
            category = AgnihotraKnowledgeCategory.HUMAN_COPPER,
            titleHi = "अग्निहोत्र के लिए तांबा ही क्यों?",
            titleEn = "Why Copper Pyramid for Agnihotra?",
            subtitleHi = "उच्च ऊष्मा संवाहकता (स्वर्ण > तांबा), इन्फ्रारेड-चुंबकीय सामंजस्य व आयन उत्सर्जन",
            subtitleEn = "Thermal Conductivity (Gold > Copper), IR/EM Field Resonance & Ion Release",
            summaryHi = "सभी धातुओं में स्वर्ण के बाद तांबा ऊष्मा का सर्वश्रेष्ठ संवाहक (Good Conductor) है, जो अग्निहोत्र की ऊर्जा को समान रूप से वितरित, संवर्धित और स्थिर करता है।",
            summaryEn = "Second only to gold in thermal conductivity, copper uniformly distributes heat, stabilizes electromagnetic resonance, and emits purifying ions during Agnihotra.",
            bulletsHi = listOf(
                "उत्कृष्ट ऊष्मा संवाहकता: स्वर्ण के बाद तांबा सर्वाधिक ऊष्मा संवाहक है, जिससे अग्नि संस्कार के दौरान ऊष्मा और ऊर्जा का एक समान वितरण होता है।",
                "सुरक्षित तापीय गुण: तांबा शीघ्र गर्म और शीघ्र ठंडा हो जाता है, जिससे पात्र अत्यधिक गर्म होकर फटने से बचता है।",
                "Infrared व Electromagnetic सामंजस्य: अग्निहोत्र में अग्नि अपनी ऊर्जा Infrared Radiation और Electromagnetic Field के रूप में मुक्त करती है; तांबा इस ऊर्जा को कई गुना बढ़ाकर स्थिर करता है और साधक व प्रकृति के बीच सामंजस्य बनाता है।",
                "Cu²⁺ एवं O⁻ / OH⁻ आयन: गर्म होने पर तांबा Cu²⁺ धनात्मक आयन छोड़ता है जो घातक सूक्ष्मजीवों की Cell Wall को भेदकर उनके DNA/RNA को नष्ट कर देते हैं, जबकि ऋणात्मक आयन (O⁻, OH⁻) वायु प्रदूषकों व एलर्जेन (Allergens) को बेअसर करते हैं।"
            ),
            bulletsEn = listOf(
                "Superior Thermal Conductivity: Among metals, thermal conductivity ranks Gold first and Copper second, ensuring uniform heat and energetic distribution.",
                "Safe Thermal Response: Copper heats quickly and cools evenly, preventing thermal cracking or dangerous overheating during fire offerings.",
                "Infrared & Electromagnetic Resonance: Agnihotra fire releases Infrared Radiation and an Electromagnetic Field; conductive copper amplifies and stabilizes this field, harmonizing practitioner and environment.",
                "Dual Ion Action: Heated copper releases Cu²⁺ cations that penetrate microbial cell walls to disrupt harmful DNA/RNA, alongside O⁻ and OH⁻ negative ions that neutralize airborne pollutants and allergens."
            ),
            metrics = listOf(
                AgnihotraMetricBadge("Au > Cu", "सर्वश्रेष्ठ ऊष्मा संवाहक", "Top Heat Conductors"),
                AgnihotraMetricBadge("IR + EM", "ऊर्जा संवर्धन व स्थिरता", "Field Amplification"),
                AgnihotraMetricBadge("Cu²⁺ + OH⁻", "जीवाणु व एलर्जेन नाशक", "Microbe & Allergen Shield")
            ),
            searchKeywords = "why copper gold conductor infrared electromagnetic field dna rna allergens kund तांबा स्वर्ण कुंड ऊष्मा संवाहक"
        ),
        AgnihotraKnowledgeSection(
            id = "radioactivity_cases",
            category = AgnihotraKnowledgeCategory.CASE_STUDIES,
            titleHi = "रेडियोएक्टिविटी एवं ऐतिहासिक केस स्टडीज़",
            titleEn = "Radioactivity & Historical Case Studies",
            subtitleHi = "भोपाल गैस त्रासदी (1984), हिरोशिमा-नागासाकी चावल प्रयोग व चेर्नोबिल (1986)",
            subtitleEn = "Bhopal Gas Tragedy (1984), Hiroshima-Nagasaki Rice Trial & Chernobyl (1986)",
            summaryHi = "विषैली गैसों और परमाणु विकिरण (Radioactivity) से प्रभावित क्षेत्रों में अग्निहोत्र तथा अग्निहोत्र राख के असाधारण सुरक्षात्मक उदाहरण देखे गए हैं।",
            summaryEn = "Documented accounts and trials from toxic industrial and nuclear-affected regions report striking protective effects of Agnihotra fire and ash.",
            bulletsHi = listOf(
                "भोपाल गैस त्रासदी (2 दिसंबर 1984): मध्य प्रदेश के भोपाल में घातक कीटनाशक गैस मिथाइल आइसोसाइनेट (Methyl Isocyanate) के रिसाव से हजारों लोगों की मृत्यु हुई व लाखों प्रभावित हुए। उसी प्रभावित क्षेत्र में रहने वाला कुशवाहा परिवार, जो नियमित अग्निहोत्र करता था, इस विषैली गैस के दुष्प्रभाव से पूरी तरह सुरक्षित एवं स्वस्थ रहा।",
                "हिरोशिमा–नागासाकी चावल प्रयोग: परमाणु विकिरण से प्रभावित क्षेत्र से लाए गए रेडियोएक्टिव चावलों को जब 24 घंटे तक अग्निहोत्र की राख युक्त पानी में रखा गया, तो परीक्षण में उनमें रेडियोएक्टिविटी समाप्त पाई गई।",
                "चेर्नोबिल (1986) गौशाला प्रयोग: 1986 के परमाणु हादसे के बाद एक गौशाला में सूर्योदय व सूर्यास्त पर अग्निहोत्र किया गया और राख को चारे के खेतों में डाला गया। बाद में वहाँ की गायों के दूध के सैंपल में रेडियोएक्टिव कण नहीं पाए गए, जबकि आसपास के अन्य क्षेत्रों के दूध में वे मौजूद थे।"
            ),
            bulletsEn = listOf(
                "Bhopal Gas Tragedy (Dec 2, 1984): During the catastrophic Methyl Isocyanate (MIC) gas leak in Bhopal, the Kushwaha family residing inside the affected zone — regular Agnihotra practitioners — remained completely unharmed and healthy.",
                "Hiroshima & Nagasaki Rice Experiment: Radioactive rice samples from nuclear-affected areas were soaked in Agnihotra ash-infused water for 24 hours, after which testing showed no detectable radioactivity.",
                "Chernobyl (1986) Dairy Experiment: Daily sunrise and sunset Agnihotra was performed at a dairy farm with ash spread on fodder fields; subsequent milk samples tested free of radioactive particles unlike neighboring control farms."
            ),
            metrics = listOf(
                AgnihotraMetricBadge("1984", "भोपाल कुशवाहा परिवार", "Bhopal Case Study"),
                AgnihotraMetricBadge("24 घं", "हिरोशिमा चावल परीक्षण", "Hiroshima 24h Test"),
                AgnihotraMetricBadge("1986", "चेर्नोबिल गौशाला शोध", "Chernobyl Dairy Trial")
            ),
            quoteText = "Amidst the night of toxic breath,\nA sacred flame defied the death.\nWhere Agnihotra’s fire did burn,\nLife was spared — a silent turn.",
            quoteAttributionHi = "भोपाल गैस प्रकरण — 1984 में अग्निहोत्र का प्रभाव",
            quoteAttributionEn = "Bhopal Gas Tragedy — 1984 Agnihotra Tribute",
            searchKeywords = "radioactivity radiation bhopal 1984 gas kushwaha hiroshima nagasaki rice 24 hours chernobyl 1986 milk रेडियोएक्टिविटी भोपाल हिरोशिमा चेर्नोबिल"
        )
    )

    val referenceLinks: List<AgnihotraReferenceLink> = listOf(
        AgnihotraReferenceLink(
            id = "agnihotra_org",
            label = "www.agnihotra.org",
            subtitleHi = "अग्निहोत्र आधिकारिक परिचय व मार्गदर्शन",
            subtitleEn = "Official Agnihotra introduction & guides",
            uri = "https://www.agnihotra.org"
        ),
        AgnihotraReferenceLink(
            id = "homatherapy_org",
            label = "www.homatherapy.org",
            subtitleHi = "होमा थेरेपी एवं वैश्विक अनुसंधान",
            subtitleEn = "Homa Therapy & global research",
            uri = "https://www.homatherapy.org"
        ),
        AgnihotraReferenceLink(
            id = "homahealth_com",
            label = "www.homahealth.com",
            subtitleHi = "स्वास्थ्य एवं अग्निहोत्र भस्म उपयोग",
            subtitleEn = "Health & Agnihotra ash applications",
            uri = "https://www.homahealth.com"
        ),
        AgnihotraReferenceLink(
            id = "homafarming_com",
            label = "www.homafarming.com",
            subtitleHi = "होमा जैविक कृषि व पेरू/पोलैंड शोध",
            subtitleEn = "Homa organic farming & soil trials",
            uri = "https://www.homafarming.com"
        ),
        AgnihotraReferenceLink(
            id = "homatherapie_de",
            label = "www.homatherapie.de",
            subtitleHi = "जर्मन होमा थेरेपी संस्थान (DGHT)",
            subtitleEn = "German Homa Therapy Association (DGHT)",
            uri = "https://www.homatherapie.de"
        ),
        AgnihotraReferenceLink(
            id = "dght_email",
            label = "dght@homatherapie.de",
            subtitleHi = "ईमेल संपर्क (DGHT Web Contact)",
            subtitleEn = "Email contact (DGHT)",
            uri = "mailto:dght@homatherapie.de",
            isEmail = true
        ),
        AgnihotraReferenceLink(
            id = "ijpe_article",
            label = "IJPE Bio-Diversity Article",
            subtitleHi = "जैव विविधता शोध पत्र (IJPE #1122)",
            subtitleEn = "Bio-Diversity Research Paper (IJPE #1122)",
            uri = "https://www.ijplantenviro.com/index.php/IJPE/article/view/1122/614"
        )
    )

    fun filterSections(
        category: AgnihotraKnowledgeCategory,
        query: String
    ): List<AgnihotraKnowledgeSection> {
        val byCat = if (category == AgnihotraKnowledgeCategory.ALL) {
            sections
        } else {
            sections.filter { it.category == category }
        }
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return byCat
        return byCat.filter { sec ->
            sec.titleHi.lowercase().contains(trimmed) ||
                sec.titleEn.lowercase().contains(trimmed) ||
                sec.subtitleHi.lowercase().contains(trimmed) ||
                sec.subtitleEn.lowercase().contains(trimmed) ||
                sec.summaryHi.lowercase().contains(trimmed) ||
                sec.summaryEn.lowercase().contains(trimmed) ||
                sec.searchKeywords.lowercase().contains(trimmed) ||
                sec.bulletsHi.any { it.lowercase().contains(trimmed) } ||
                sec.bulletsEn.any { it.lowercase().contains(trimmed) }
        }
    }
}
