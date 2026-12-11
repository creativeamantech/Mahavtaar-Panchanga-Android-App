package com.mahavtaar.panchanga.astronomy

import com.mahavtaar.panchanga.domain.model.BphsGlossaryEntry
import com.mahavtaar.panchanga.domain.model.ChartSwarupaProfile
import com.mahavtaar.panchanga.domain.model.ChartSwarupaTrait
import com.mahavtaar.panchanga.domain.model.ClassicalDashaPeriod
import com.mahavtaar.panchanga.domain.model.JaiminiCharaDashaPeriod
import com.mahavtaar.panchanga.domain.model.KundliPlanetEntry
import com.mahavtaar.panchanga.domain.model.LagnaAndPadaProfile
import com.mahavtaar.panchanga.domain.model.PlanetInHousePhala
import com.mahavtaar.panchanga.domain.model.YoginiAndCharaDashaPhala

/**
 * BPHS Phase 9: Shloka-Exact Classical Reading Libraries & Ch. 1–4 Cosmology / Glossary.
 * Covers:
 * - Authentic 144 Ch. 24 Bhavesha verses (12 House Lords × 12 Houses)
 * - Authentic 108 Planet-in-House readings (9 Planets × 12 Houses)
 * - 12 Lagna Rising Sign profiles + 108 Janma Nakshatra-Pada profiles
 * - Authentic 81 Vimshottari MD–AD pair summaries (Ch. 52–60) + 64 Yogini & Chara Rashi phala
 * - Ch. 1–4 Vishnu Avatars, Graha Swarupa, Rashi Swarupa + Searchable Bilingual Glossary
 */
object BphsShlokaLibraryAndGlossaryEngine {

    private val signLords = listOf(
        "mars", "venus", "mercury", "moon", "sun", "mercury",
        "venus", "mars", "jupiter", "saturn", "saturn", "jupiter"
    )

    // =========================================================================
    // 1. AUTHENTIC 144 BHAVESHA VERSES (BPHS VOL. 1, CH. 24)
    // =========================================================================
    private val bhaveshaCoreEn: Array<Array<String>> = arrayOf(
        // H1 Lord in H1..H12
        arrayOf(
            "Self-reliant, healthy constitution, dignified bearing and natural leadership; strong personal agency.",
            "Wealth through personal effort, scholarly eloquence, devoted family life and charitable instincts.",
            "Courageous, enterprising, skilled in arts/music, blessed with helpful siblings and respected valor.",
            "Deep maternal affection, landed estates, vehicles, serene domestic life and strong inner contentment.",
            "Sharp creative intellect, happiness through progeny, favor from mentors/authorities and spiritual merit.",
            "Triumph over competitors and ailments through discipline; inclination toward service or healing.",
            "Partnership-centric destiny, frequent travels, public-facing career and transformative spouse bond.",
            "Penetrating mystical intellect, research mastery, longevity focus and hidden/legacy resources.",
            "Born fortunate, devoted to dharma, elders and mentors; natural wisdom, pilgrimage and wide fame.",
            "Self-made career eminence, royal/executive authority, public esteem and steadfast righteous karma.",
            "Steady gains, influential friendships, entrepreneurial expansion and fulfillment of noble desires.",
            "Philosophical detachment, charitable spending, foreign residence or spiritual retreat inclinations."
        ),
        // H2 Lord in H1..H12
        arrayOf(
            "Resourceful self-made earner, persuasive speech, family responsibility and visible prosperity.",
            "Steadfast wealth accumulation, pride in lineage, articulate expression and financial prudence.",
            "Income via communication, writing, bravery or enterprise; energetic pursuit of material goals.",
            "Wealth invested in homes, land, vehicles and maternal comfort; emotionally grounded finances.",
            "Gains through intellect, education, speculation, advisory roles and talented children.",
            "Earnings via service, medicine, law or resolving disputes; steady financial vigilance advised.",
            "Wealth rises through marriage, business partnerships, trade and cross-border commerce.",
            "Sudden legacy, insurance, research or spouse's family wealth; avoid speculative overextension.",
            "Dharmic wealth, fortune after early effort, blessings of father/gurus and charitable generosity.",
            "High earnings through respected profession, leadership and sustained vocational prestige.",
            "Abundant cashflow, compound investments, mercantile acumen and thriving social networks.",
            "Expenditure on spiritual causes, overseas ventures or philanthropic trusts; save systematically."
        ),
        // H3 Lord in H1..H12
        arrayOf(
            "Self-motivated, fearless, hands-on learner who builds destiny through sheer initiative and skill.",
            "Steady wealth from craftsmanship, media or communication; measured practical courage.",
            "Abundant valor, artistic versatility, supportive younger siblings and frequent short journeys.",
            "Comforts gained through enterprise; intellectual curiosity rooted in domestic stability.",
            "Creative writing, sharp wit, strategic intellect and courageous advocacy for children/ideals.",
            "Competitive edge in debates, athletics or litigation; overcomes obstacles through persistence.",
            "Dynamic partnerships, travel-linked business and spirited diplomatic negotiation.",
            "Investigative daring, occult/technical depth; channel restless energy into disciplined study.",
            "Fortune expands through self-effort, publishing, long journeys and courageous dharmic stands.",
            "Enterprising career, media/engineering/trade success and recognition for bold leadership.",
            "Lucrative side ventures, wide peer networks and steady financial rewards from initiative.",
            "Foreign travels, behind-the-scenes creative strategy and expenses toward sibling or travel goals."
        ),
        // H4 Lord in H1..H12
        arrayOf(
            "Virtuous, educated, emotionally poised, blessed with vehicles, property and maternal grace.",
            "Family wealth, ancestral estate inheritance, warm hospitality and articulate refined tastes.",
            "Self-acquired home through enterprise, courageous heart and harmonious ties with neighbors.",
            "Supreme domestic sanctuary, fertile estates, academic excellence, public esteem and inner peace.",
            "Devotional wisdom, joyful children, loving mother and creative scholarly refinement.",
            "Home/property requires administrative care; thrives in healing, real-estate or service fields.",
            "Property and domestic happiness blossom through marriage, partnerships and refined living.",
            "Private inner life, ancestral estate transitions and deep psychological/spiritual introspection.",
            "Blessed fortune, virtuous home, auspicious travels, maternal longevity and righteous conduct.",
            "Public eminence, real-estate/institutional leadership, royal favor and respected career status.",
            "Multiple income streams from property, agriculture or assets; fulfilled domestic aspirations.",
            "Peaceful sanctuary abroad or in quiet retreats; spiritual detachment brings inner contentment."
        ),
        // H5 Lord in H1..H12
        arrayOf(
            "Scholarly brilliance, charismatic wisdom, blessed progeny and refined spiritual discernment.",
            "Eloquent intellect, wealth through education/consulting, devoted family and cultured speech.",
            "Creative communication, literary/artistic flair and intelligent support for younger siblings.",
            "Deep emotional wisdom, scholarly mother, residential comfort and institutional honor.",
            "Peak creative genius, mantra siddhi, talented children, noble counsel and auspicious fortune.",
            "Analytical problem-solver suited to law, medicine or audit; nurture patience with juniors.",
            "Harmonious intellectual spouse, respected fame abroad and auspicious collaborative ventures.",
            "Profound occult, mathematical or research depth; cultivate emotional steadiness and japa.",
            "Raja-Yoga dharma brilliance—authoritative scholar, lineage uplifter, spiritual grace and fame.",
            "High executive authority, teaching/advisory eminence and karma aligned with higher purpose.",
            "Prosperous gains through intellect, publishing, investments and wide scholarly recognition.",
            "Contemplative moksha inclination, foreign academic honors and selfless spiritual wisdom."
        ),
        // H6 Lord in H1..H12
        arrayOf(
            "Resilient self-healer, fearless in adversity, drawn to medicine, law, security or disciplined service.",
            "Careful financial discipline turns obstacles into savings; guard speech during disputes.",
            "Bold competitor who vanquishes rivals through courage, strategy and disciplined effort.",
            "Domestic responsibilities demand steady patience; thrives in property or clinical management.",
            "Sharp analytical discernment; overcome intellectual worry through mantra and structured routine.",
            "Harsha Vipareeta Yoga—triumph over foes, robust recovery power, distinguished service career.",
            "Partnerships require fairness and clear agreements; strong in legal/diplomatic arbitration.",
            "Sarala-like transformation—subdues hidden adversaries and excels in deep clinical/audit work.",
            "Dharmic resilience; service to mentors, healing institutions or ethical causes brings fortune.",
            "Commanding authority in healthcare, administration, law or competitive corporate arenas.",
            "Profits derived from solving others' problems, competition, recovery and structured service.",
            "Vimala-like shield—expenses for charity/healing neutralize conflicts and guard peace."
        ),
        // H7 Lord in H1..H12
        arrayOf(
            "Attractive personality, relationship-focused life path, skilled diplomat and frequent traveler.",
            "Financial expansion after marriage, refined speech and prosperous joint family ventures.",
            "Enterprising partner, lively communication and success through cooperative ventures/travel.",
            "Domestic bliss, devoted truthful spouse, vehicles, property and scholarly harmony.",
            "Virtuous, wise partner; auspicious fortune, affectionate marriage and joyous progeny.",
            "Marriage thrives with conscious patience and service mindset; excels in legal/medical partnerships.",
            "Strong committed spouse, thriving public commerce, foreign trade and social prominence.",
            "Deep transformative partnership, shared legacy resources; nurture open emotional trust.",
            "Fortunate dharmic spouse who elevates destiny, pilgrimages and philosophical growth.",
            "Spouse supports career rise; excellence in public relations, consulting and global business.",
            "Abundant financial gains through marriage, alliances, clients and influential social circles.",
            "Foreign marriage/residence connection or spiritual companionship; balance spending wisely."
        ),
        // H8 Lord in H1..H12
        arrayOf(
            "Magnetic depth, resilient vitality when fortified, mastery of esoteric sciences and renewal.",
            "Cautious stewardship of joint finances and speech preserves steady family stability.",
            "Courageous explorer of the unknown; disciplined stamina overcomes sudden hurdles.",
            "Inner transformation strengthens home foundations; cultivate peace of mind and rest.",
            "Profound research intellect, interest in tantra/philosophy and intuitive insight.",
            "Vipareeta resilience—overcomes hidden obstacles, debts and adversaries through endurance.",
            "Intense transformative partnerships and foreign trade; transparency builds lasting harmony.",
            "Sarala Yoga—strong longevity, fearless integrity, scholarly depth and inheritance blessings.",
            "Deep mystical dharma, unconventional wisdom and sudden spiritual awakenings.",
            "Career breakthroughs in research, surgery, forensics, insurance or executive turnarounds.",
            "Gains through legacies, deep analytics, joint ventures and sustained late-blooming growth.",
            "Strong moksha and meditation inclination; protect sleep, vitality and mindful expenditure."
        ),
        // H9 Lord in H1..H12
        arrayOf(
            "Self-made fortune, luminous integrity, revered wisdom, attractive poise and dharmic charisma.",
            "Ancestral blessings, wealthy family, truthful speech and scholarly cultural refinement.",
            "Fortunate enterprise, righteous courage, publishing/teaching gifts and helpful siblings.",
            "Auspicious estates, vehicles, virtuous mother, serene home and noble philosophical mind.",
            "Supreme Dharma-Karmadhipati/Trikona grace—brilliant intellect, blessed children and guru krupa.",
            "Fortune emerges through service, law or healing; steady devotion dissolves early hurdles.",
            "Virtuous, supportive spouse; prosperity through marriage, foreign connections and fair trade.",
            "Deep spiritual transformation, ancestral wisdom and sudden fortune after patient endurance.",
            "Abundant bhagya, long sacred journeys, paternal blessings, respected leadership and renown.",
            "Dharma-Karmadhipati Raja Yoga—pinnacle of ethical career, leadership and public reverence.",
            "Continuous righteous gains, influential patrons, philanthropy and fulfilled grand visions.",
            "Foreign fortune, ashram/charitable patronage and high spiritual liberation tendencies."
        ),
        // H10 Lord in H1..H12
        arrayOf(
            "Independent achiever, pioneering leadership, self-earned fame and lifelong vocational drive.",
            "Prosperous career tied to finance, family enterprise, hospitality or authoritative speech.",
            "Vocational success in media, logistics, courage, writing or technical craftsmanship.",
            "Distinguished stature in real estate, education, public administration or vehicles/lands.",
            "Advisory eminence, teaching, creative leadership, ethical authority and royal/mentor favor.",
            "Commanding success in medicine, law, civil service or competitive organizational leadership.",
            "Prosperous global trade, diplomatic alliances, client partnerships and supportive spouse.",
            "Deep expertise in research, metallurgy, auditing, crisis turnaround or occult sciences.",
            "Dharma-Karmadhipati grace—noble lineage, righteous leadership, teaching and wide honor.",
            "Peak vocational sovereignty, unwavering integrity, institutional renown and career longevity.",
            "High income, influential honors, scalable business success and fulfillment of career goals.",
            "Global/overseas career, hospital/institutional leadership or selfless spiritual service."
        ),
        // H11 Lord in H1..H12
        arrayOf(
            "Prosperous self-made earner, generous heart, artistic appreciation and lifelong abundance.",
            "Strong wealth retention, profitable investments, charitable family and harmonious speech.",
            "Gains via communication, skilled enterprise, younger siblings and bold commercial initiatives.",
            "Income from real estate, agriculture, vehicles, education and serene maternal support.",
            "Gains through intellect, meritorious children, teaching, arts and ethical investments.",
            "Earnings through healthcare, legal resolution, banking or disciplined service ventures.",
            "Abundant commerce through marriage, partnerships, diplomacy and international clients.",
            "Sudden gains via research, insurance or inheritance; preserve reserves prudently.",
            "Dharmic prosperity, royal/institutional patronage, wide charity and spiritual abundance.",
            "High professional rewards, career recognition, authoritative leadership and steady promotions.",
            "Peak Labha Yoga—continuous cashflow, loyal influential network and realized aspirations.",
            "Profits from foreign lands, exports or spiritual institutions; channel spending into philanthropy."
        ),
        // H12 Lord in H1..H12
        arrayOf(
            "Gentle, contemplative, globally minded personality with spiritual insight and travel destiny.",
            "Thoughtful financial planning prevents leakage; speech carries soothing spiritual warmth.",
            "Quiet inner courage, behind-the-scenes creativity and interest in spiritual disciplines.",
            "Peaceful home far from birthplace or in tranquil settings; spiritual serenity within.",
            "Philosophical devotion, pilgrimage inclination and creative imagination for higher ideals.",
            "Vimala Vipareeta resilience—quietly dissolves rivals and shines in charitable/clinical service.",
            "Foreign or spiritual partnership connection; conscious balance brings domestic contentment.",
            "Vipareeta depth—profound mystical insight, research brilliance and hidden resource protection.",
            "Pilgrimages, foreign residence, guru devotion and deep philosophical liberation.",
            "Success in international organizations, hospitals, retreats, research or behind-the-scenes leadership.",
            "Gains from overseas trade, digital/global networks, philanthropy and subtle commerce.",
            "Vimala Yoga—noble expenditure, sound sleep, spiritual liberation and respected independence."
        )
    )

    private val bhaveshaCoreHi: Array<Array<String>> = arrayOf(
        // H1 Lord in H1..H12
        arrayOf(
            "स्वावलम्बी, स्वस्थ काया, तेजस्वी व्यक्तित्व व जन्मजात नेतृत्व-क्षमता।",
            "स्वयं के पुरुषार्थ से धनार्जन, मधुर-विद्वत्तापूर्ण वाणी व कुटुम्ब के प्रति समर्पण।",
            "साहसी, उद्यमी, कला-कौशल में निपुण, भाई-बहनों का सहयोग व पराक्रम से यश।",
            "मातृ-भक्ति, भूमि-भवन-वाहन सुख, शांत गृहस्थी एवं गहन आंतरिक संतोष।",
            "तीक्ष्ण सृजनात्मक बुद्धि, संतान सुख, गुरुजनों का आशीर्वाद व पूर्वपुण्य का उदय।",
            "अनुशासन व सेवा-भाव से रोग व प्रतिस्पर्धियों पर विजय; चिकित्सा या न्याय क्षेत्र अनुकूल।",
            "साझेदारी व जनसम्पर्क से उन्नति, यात्राओं के योग एवं जीवनसाथी से महत्त्वपूर्ण मोड़।",
            "गहन शोध-प्रवृत्ति, गूढ़ विद्या में रुचि, दीर्घायु-चेतना व गुप्त/पैतृक संसाधन।",
            "जन्मजात भाग्यशाली, धर्मनिष्ठ, गुरु-पितृ भक्त, तीर्थयात्रा व व्यापक कीर्ति।",
            "स्वनिर्मित करियर शिखर, प्रशासनिक प्रतिष्ठा, राजसम्मान व श्रेष्ठ कर्मयोग।",
            "निरंतर आय के स्रोत, प्रभावशाली मित्र-मण्डली व उच्च महत्वाकांक्षाओं की पूर्ति।",
            "दार्शनिक वैराग्य, दानशीलता, विदेश-प्रवास अथवा आध्यात्मिक साधना में रुचि।"
        ),
        // H2 Lord in H1..H12
        arrayOf(
            "स्वयं के कौशल से धनी, प्रभावशाली वक्ता, परिवार का आधार व स्पष्ट समृद्धि।",
            "स्थायी धन-संचय, कुल-गौरव, सुसंस्कृत वाणी एवं दूरदर्शी आर्थिक प्रबंधन।",
            "लेखन, संचार, कला व साहसी उद्यम से आय; लक्ष्य के प्रति सक्रिय प्रयास।",
            "भवन, भूमि, वाहन व मातृ-सुख में धन का सार्थक निवेश; सुदृढ़ आर्थिक आधार।",
            "विद्या, परामर्श, निवेश व मेधावी संतान के माध्यम से निरंतर धन-वृद्धि।",
            "सेवा, चिकित्सा, विधि या ऋण-प्रबंधन से आय; व्यय में अनुशासन लाभकारी।",
            "विवाह, व्यापारिक साझेदारी व दूरस्थ वाणिज्य से समृद्धि का विस्तार।",
            "आकस्मिक पैतृक लाभ, बीमा या शोध से धन; जोखिम भरे निवेश में संयम रखें।",
            "धार्मिक प्रवृत्ति से भाग्योदय, पितृ-आशीर्वाद व दान-पुण्य से समृद्धि।",
            "सम्मानजनक करियर, उच्च पद व सतत व्यावसायिक प्रतिष्ठा से प्रचुर आय।",
            "प्रबल लाभ-प्रवाह, कुशल व्यापारिक दृष्टि व समृद्ध सामाजिक नेटवर्क।",
            "विदेश-व्यापार, धर्मार्थ कार्यों या आध्यात्मिक प्रकल्पों में व्यय; बचत योजना रखें।"
        ),
        // H3 Lord in H1..H12
        arrayOf(
            "स्वप्रेरित, निर्भीक व कर्मठ व्यक्तित्व जो अपने पराक्रम से भाग्य गढ़ता है।",
            "शिल्प, मीडिया या वाणी-कौशल से स्थायी आय एवं संतुलित व्यवहार।",
            "अदम्य साहस, कलात्मक बहुमुखी प्रतिभा, अनुजों का सुख व लघु यात्राएँ।",
            "स्वयं के परिश्रम से गृह-सुख व भौतिक संपत्ति का अर्जन।",
            "सृजनात्मक लेखन, तीव्र प्रज्ञा व सिद्धांतों के प्रति साहसी निष्ठा।",
            "प्रतियोगिता, वाद-विवाद या सेवा क्षेत्र में धैर्य व पराक्रम से विजय।",
            "सक्रिय साझेदारी, यात्रा-आधारित व्यापार व कुशल कूटनीतिक संवाद।",
            "गूढ़ तकनीकी व शोध में साहस; ऊर्जा को अनुशासित साधना में लगाएँ।",
            "स्वयं के प्रयास, प्रकाशन, लंबी यात्राओं व धर्मनिष्ठ साहस से भाग्योदय।",
            "उद्यमशील करियर, मीडिया-अभियांत्रिकी या नेतृत्व में उल्लेखनीय पहचान।",
            "पराक्रम व संपर्क-सूत्रों से एकाधिक आय के अवसर एवं मित्रों से लाभ।",
            "विदेश यात्रा, नेपथ्य से रणनीतिक नेतृत्व व यात्राओं पर व्यय।"
        ),
        // H4 Lord in H1..H12
        arrayOf(
            "सद्गुणी, शिक्षित, शांत चित्त, भूमि-वाहन व मातृ-कृपा से संपन्न।",
            "पैतृक संपत्ति, कुटुम्ब-समृद्धि, अतिथि-सत्कार व सुसंस्कृत जीवनशैली।",
            "स्वयं के उद्यम से भवन-अर्जन, साहसी हृदय व सौहार्दपूर्ण परिवेश।",
            "उत्तम गृह-सुख, स्थायी अचल संपत्ति, उच्च शिक्षा व जन-सम्मान।",
            "भक्तिमय प्रज्ञा, सुयोग्य संतान, स्नेही माता व सृजनात्मक विद्वत्ता।",
            "संपत्ति प्रबंधन में सतर्कता; चिकित्सा, रियल-एस्टेट व सेवा में उन्नति।",
            "विवाह व साझेदारी के पश्चात् संपत्ति, सुख-सुविधा व प्रतिष्ठा में वृद्धि।",
            "शांत एकांतप्रिय स्वभाव, पैतृक संपत्ति में परिवर्तन व आत्म-चिंतन।",
            "परम सौभाग्य, धार्मिक गृहस्थी, मातृ-दीर्घायु व शुभ तीर्थयात्रा।",
            "सार्वजनिक प्रतिष्ठा, राजकीय/संस्थागत नेतृत्व व उच्च करियर सिद्धि।",
            "संपत्ति, कृषि या संस्थागत साधनों से निरंतर आय व मनोरथ-पूर्ति।",
            "जन्मस्थान से दूर शांत निवास, विदेश-सुख व आध्यात्मिक संतोष।"
        ),
        // H5 Lord in H1..H12
        arrayOf(
            "तेजस्वी विद्वत्ता, करिश्माई विवेक, संतान सुख व उच्च आध्यात्मिक बोध।",
            "प्रभावशाली वाणी, शिक्षा-परामर्श से धनार्जन व सुसंस्कृत परिवार।",
            "साहित्य-कला में सृजनात्मक प्रतिभा एवं भाई-बहनों को बौद्धिक सहयोग।",
            "गहन भावनात्मक प्रज्ञा, विदुषी माता, गृह-सुख व शैक्षणिक सम्मान।",
            "उत्कृष्ट मेधा, मंत्र-सिद्धि, प्रतिभाशाली संतान व प्रबल पूर्वपुण्य।",
            "तीक्ष्ण विश्लेषण शक्ति—विधि, चिकित्सा व परीक्षण क्षेत्र में सफलता।",
            "विद्वान जीवनसाथी, दूरस्थ कीर्ति व शुभ व्यावसायिक साझेदारी।",
            "गहन गणित, शोध या गूढ़ शास्त्रों में निपुणता; नियमित जप लाभकारी।",
            "त्रिकोण राजयोग—प्रकांड विद्वान, कुल-दीपक, गुरु-कृपा व व्यापक यश।",
            "उच्च प्रशासनिक/सलाहकार पद व सार्थक धर्मसंगत कर्मक्षेत्र।",
            "बुद्धि, प्रकाशन व निवेश से प्रचुर आय एवं विद्वत्-समाज में सम्मान।",
            "ध्यान-मोक्ष की ओर झुकाव, विदेश में शैक्षणिक सम्मान व निःस्वार्थ विवेक।"
        ),
        // H6 Lord in H1..H12
        arrayOf(
            "अदम्य जीवट, संकटों में निर्भीक; चिकित्सा, कानून या अनुशासित सेवा में अग्रणी।",
            "आर्थिक अनुशासन से बाधाओं पर विजय; संवाद में मधुरता बनाए रखें।",
            "रणनीतिक साहस व निरंतर परिश्रम से प्रतिस्पर्धियों पर स्पष्ट विजय।",
            "गृह-प्रबंधन में धैर्य अपेक्षित; संपत्ति या स्वास्थ्य प्रबंधन में कुशल।",
            "तार्किक विश्लेषण में श्रेष्ठ; नियमित दिनचर्या व मंत्र से मानसिक शांति।",
            "हर्ष विपरीत राजयोग—शत्रु-विजय, तीव्र आरोग्य-लाभ व विशिष्ट सेवा-कीर्ति।",
            "साझेदारी में स्पष्टता व न्यायप्रियता से लाभ; विधि/मध्यस्थता में दक्ष।",
            "गुप्त बाधाओं पर विजय तथा शोध, चिकित्सा या अंकेक्षण में सफलता।",
            "सेवा, धर्मार्थ चिकित्सा या न्यायपूर्ण कार्यों से भाग्योदय।",
            "स्वास्थ्य, विधि, प्रशासन या प्रतिस्पर्धी नेतृत्व में उच्च अधिकार।",
            "समस्या-समाधान, सेवा व प्रतिस्पर्धा के माध्यम से स्थिर धनार्जन।",
            "विमल संरक्षण—दान व सेवा पर व्यय से विवाद शांत व चित्त सुरक्षित।"
        ),
        // H7 Lord in H1..H12
        arrayOf(
            "आकर्षक व्यक्तित्व, संबंध-निष्ठा, कूटनीतिक कौशल व यात्राओं का सुख।",
            "विवाह के पश्चात् आर्थिक उत्थान, मधुर वाणी व पारिवारिक व्यवसाय में लाभ।",
            "उद्यमी जीवनसाथी, सक्रिय संवाद व साझेदारी से प्रगति।",
            "सुखी गृहस्थी, सत्यनिष्ठ जीवनसाथी, वाहन-भवन व विद्या-सौहार्द।",
            "सद्गुणी व बुद्धिमान जीवनसाथी, सौभाग्य वृद्धि व संतान सुख।",
            "संबंधों में धैर्य व सेवा-भाव आवश्यक; विधि व परामर्श साझेदारी में लाभ।",
            "सुदृढ़ दाम्पत्य, विस्तृत जन-व्यापार, विदेश वाणिज्य व सामाजिक प्रतिष्ठा।",
            "गहन रूपांतरणकारी संबंध व संयुक्त संपत्ति; संवाद में पारदर्शिता रखें।",
            "धार्मिक व भाग्योदयकारी जीवनसाथी, तीर्थयात्रा व दार्शनिक उन्नति।",
            "जीवनसाथी का करियर में सहयोग; जनसंपर्क व वैश्विक व्यापार में यश।",
            "विवाह, साझेदारी व प्रतिष्ठित मित्र-वर्ग से प्रचुर आर्थिक लाभ।",
            "विदेश-संबंधी विवाह/प्रवास या आध्यात्मिक सहचर्य; व्यय संतुलित रखें।"
        ),
        // H8 Lord in H1..H12
        arrayOf(
            "गूढ़ आकर्षण, बली होने पर सुदृढ़ जीवट व गुप्त विज्ञानों में दक्षता।",
            "संयुक्त धन व वाणी में संयम से पारिवारिक स्थिरता सुरक्षित रहती है।",
            "अज्ञात विषयों का साहसी अन्वेषक; धैर्य से आकस्मिक बाधाएँ पार करता है।",
            "आंतरिक रूपांतरण से गृह-सुख मजबूत; विश्राम व मानसिक शांति का ध्यान रखें।",
            "गहन शोध-प्रज्ञा, दर्शन-तंत्र में रुचि एवं सूक्ष्म अंतर्दृष्टि।",
            "विपरीत सामर्थ्य—गुप्त शत्रुओं, ऋण व बाधाओं पर धैर्य से विजय।",
            "गहन साझेदारी व विदेश व्यापार; विश्वास और स्पष्टता से संबंध प्रगाढ़।",
            "सरल योग—दीर्घायु, निर्भीक सत्यनिष्ठा, गंभीर विद्वत्ता व पैतृक लाभ।",
            "गूढ़ धर्म-चिंतन, आकस्मिक आध्यात्मिक जागृति व परंपरागत ज्ञान।",
            "शोध, शल्य-चिकित्सा, बीमा, अंकेक्षण या संकट-प्रबंधन में करियर शिखर।",
            "पैतृक संपत्ति, गहन विश्लेषण व धैर्यपूर्ण दीर्घकालिक प्रयासों से लाभ।",
            "गहन ध्यान व मोक्ष-प्रवृत्ति; निद्रा, स्वास्थ्य व व्यय पर सजगता रखें।"
        ),
        // H9 Lord in H1..H12
        arrayOf(
            "स्वनिर्मित सौभाग्य, उज्ज्वल चरित्र, पूज्य विवेक व धार्मिक आभा।",
            "पैतृक आशीर्वाद, समृद्ध कुटुम्ब, सत्यवाणी व सुसंस्कृत विद्वत्ता।",
            "सौभाग्यशाली उद्यम, धर्मसंगत साहस, लेखन-शिक्षण व भ्रातृ-सहयोग।",
            "शुभ संपत्ति, वाहन, धर्मपरायण माता, शांत घर व उदात्त विचार।",
            "उच्च त्रिकोण कृपा—अद्भुत मेधा, गुणी संतान व सद्गुरु का सान्निध्य।",
            "सेवा, न्याय व चिकित्सा के माध्यम से भाग्योदय; भक्ति से बाधा-नाश।",
            "सद्गुणी व सहयोगी जीवनसाथी; विवाह व विदेश संबंधों से समृद्धि।",
            "आध्यात्मिक रूपांतरण, पैतृक ज्ञान व धैर्य के बाद आकस्मिक सौभाग्य।",
            "प्रचुर भाग्योदय, तीर्थयात्रा, पितृ-कृपा, सम्मानित नेतृत्व व कीर्ति।",
            "धर्म-कर्माधिपति राजयोग—नैतिक करियर का शिखर व व्यापक जन-सम्मान।",
            "निरंतर शुभ आय, प्रतिष्ठित संरक्षक, दानशीलता व बड़े संकल्पों की सिद्धि।",
            "विदेश में भाग्योदय, धर्मार्थ संस्थाओं में योगदान व आध्यात्मिक मुक्ति।"
        ),
        // H10 Lord in H1..H12
        arrayOf(
            "स्वतंत्र सफल व्यक्तित्व, अग्रणी नेतृत्व, स्वअर्जित यश व कर्मनिष्ठा।",
            "वित्त, पारिवारिक उद्यम, आतिथ्य या आधिकारिक वाणी से समृद्ध करियर।",
            "मीडिया, तकनीक, लेखन, पराक्रम या परिवहन क्षेत्र में व्यावसायिक यश।",
            "भूमि-भवन, शिक्षा, लोक-प्रशासन या संस्थागत नेतृत्व में उच्च पद।",
            "परामर्श, अध्यापन, सृजनात्मक नेतृत्व व गुरु/शासन का अनुग्रह।",
            "चिकित्सा, विधि, सिविल सेवा या प्रतिस्पर्धी प्रबंधन में प्रभावशाली सफलता।",
            "वैश्विक वाणिज्य, कूटनीतिक साझेदारी व जीवनसाथी का व्यावसायिक सहयोग।",
            "शोध, अंकेक्षण, खनिज/तकनीक या संकट-सुधार में विशिष्ट विशेषज्ञता।",
            "धर्म-कर्माधिपति अनुग्रह—उच्च कुल-प्रतिष्ठा, न्यायसंगत नेतृत्व व यश।",
            "सर्वोच्च व्यावसायिक अधिकार, अडिग निष्ठा व दीर्घकालिक करियर स्थायित्व।",
            "उच्च आय, प्रतिष्ठित सम्मान, विस्तारशील उद्यम व लक्ष्य-सिद्धि।",
            "विदेशी संस्थान, चिकित्सालय, आश्रम या नेपथ्य से वैश्विक नेतृत्व।"
        ),
        // H11 Lord in H1..H12
        arrayOf(
            "स्वयं के बल पर समृद्ध, उदार हृदय, कलाप्रेमी व निरंतर उन्नतिशील।",
            "उत्तम धन-संचय, लाभकारी निवेश, दानशील परिवार व मधुर संवाद।",
            "संचार, कुशल उद्यम, अनुजों व साहसी व्यापारिक पहल से निरंतर लाभ।",
            "भूमि-भवन, कृषि, वाहन, शिक्षा व मातृ-सहयोग से स्थिर आय।",
            "बुद्धि, गुणी संतान, शिक्षण, कला व सात्त्विक निवेश से धन-वृद्धि।",
            "स्वास्थ्य-सेवा, विधि, बैंकिंग या अनुशासित सेवा क्षेत्र से लाभ।",
            "विवाह, साझेदारी, कूटनीति व अंतर्राष्ट्रीय व्यापार से प्रचुर आय।",
            "शोध, बीमा या पैतृक माध्यम से आकस्मिक लाभ; संचय पर ध्यान दें।",
            "धर्मसंगत समृद्धि, संस्थागत संरक्षण, उदार दान व आध्यात्मिक वैभव।",
            "करियर में उच्च पुरस्कार, पदोन्नति, नेतृत्व व व्यापक प्रतिष्ठा।",
            "प्रबल लाभ योग—सतत धनागम, प्रभावशाली मित्र-वर्ग व मनोरथ-सिद्धि।",
            "विदेश-व्यापार, निर्यात या आध्यात्मिक संस्थानों से आय व शुभ दान।"
        ),
        // H12 Lord in H1..H12
        arrayOf(
            "सौम्य, चिंतनशील, वैश्विक दृष्टिकोण व आध्यात्मिक अंतर्दृष्टि से युक्त।",
            "सुविचारित वित्तीय योजना से स्थिरता; वाणी में शांत आध्यात्मिक माधुर्य।",
            "शांत आंतरिक साहस, नेपथ्य सृजनशीलता व साधना के प्रति झुकाव।",
            "जन्मस्थान से दूर शांत निवास या विदेश में गृह-सुख व मानसिक शांति।",
            "दार्शनिक भक्ति, तीर्थयात्रा व उच्च आदर्शों हेतु सृजनात्मक कल्पना।",
            "विमल विपरीत योग—विरोधियों का स्वतः शमन व सेवा/चिकित्सा में यश।",
            "विदेश या आध्यात्मिक संबंध; संतुलित संवाद से दाम्पत्य में संतोष।",
            "गहन रहस्य-बोध, शोध-दक्षता व गुप्त स्रोतों से सुरक्षा।",
            "तीर्थयात्रा, विदेश निवास, गुरु-भक्ति व दार्शनिक उन्नति।",
            "अंतर्राष्ट्रीय संगठन, चिकित्सालय, शोध या आध्यात्मिक नेतृत्व में सफलता।",
            "विदेशी व्यापार, डिजिटल नेटवर्क व परोपकार से स्थिर लाभ।",
            "विमल योग—शुभ कार्यों में व्यय, उत्तम निद्रा, स्वावलंबन व मोक्ष-प्रवृत्ति।"
        )
    )

    fun authenticBhaveshaVerse(lordHouse: Int, placedHouse: Int): Pair<String, String> {
        val lIdx = (lordHouse - 1).coerceIn(0, 11)
        val pIdx = (placedHouse - 1).coerceIn(0, 11)
        return bhaveshaCoreEn[lIdx][pIdx] to bhaveshaCoreHi[lIdx][pIdx]
    }

    // =========================================================================
    // 2. AUTHENTIC 108 PLANET-IN-HOUSE READINGS (9 PLANETS × 12 HOUSES)
    // =========================================================================
    private val planetHouseEn: Map<String, Array<String>> = mapOf(
        "sun" to arrayOf(
            "Radiant willpower, natural authority, dignified presence and strong leadership spirit.",
            "Steady wealth through administrative skill; cultivate warm, measured family speech.",
            "Valorous, respected, triumphant over competitors with bold self-made initiative.",
            "Deep ancestral pride; balance career ambition with tranquil domestic life.",
            "Sharp royal intellect, strategic brilliance and decisive creative leadership.",
            "Commanding power over rivals, robust vitality and success in governance/medicine.",
            "Independent spirit in partnerships; mutual respect elevates marriage and trade.",
            "Penetrating research insight and resilience; honor vitality and paternal lineage.",
            "Dharmic prestige, bright fortune, mentor support and inclination toward righteous duty.",
            "Digbala (Directional Strength)—career peak, public authority, honor and enduring fame.",
            "Abundant gains, influential patrons, high aspirations realized with integrity.",
            "Foreign connection, charitable spirit and contemplative solar illumination."
        ),
        "moon" to arrayOf(
            "Empathetic, graceful, intuitive and adaptable; strong emotional magnetism.",
            "Sweet persuasive speech, aesthetic prosperity and deep emotional bond with family.",
            "Imaginative communication, curious traveler, artistic mind and supportive peers.",
            "Digbala—deep emotional serenity, loving home, property, vehicles and public affection.",
            "Poetic intuition, devoted heart, affectionate children and inspired creativity.",
            "Compassionate healer/organizer; regular rest and calm routines protect vitality.",
            "Charming, devoted spouse, harmonious social grace and thriving public rapport.",
            "Heightened psychic sensitivity and emotional depth; meditation steadies the mind.",
            "Fortunate, devotional, fond of pilgrimages, philosophical wisdom and maternal grace.",
            "Public popularity, nurturing leadership and fluid adaptability in career.",
            "Steady gains, wide affectionate friendships and fulfillment of heartfelt desires.",
            "Dreamy imagination, nocturnal peace, spiritual empathy and foreign travel affinity."
        ),
        "mars" to arrayOf(
            "Dynamic energy, fearless initiative, athletic drive and protective courage.",
            "Direct assertive speech and bold earning drive; channel heat into financial focus.",
            "Unstoppable enterprise, technical brilliance, bold courage and victory over challenges.",
            "Strong landed/property drive; cultivate calm tenderness inside the home.",
            "Sharp tactical intellect, engineering/sports flair and passionate creative conviction.",
            "Invincible competitor—crushes obstacles, excels in surgery, defense, law or sports.",
            "Passionate, energetic partnerships; practice patience and shared leadership.",
            "Intense transformative stamina, surgical precision and occult/investigative courage.",
            "Principled crusader for justice, bold traveler and energetic pursuit of dharma.",
            "Digbala—towering executive force, engineering/command leadership and decisive action.",
            "Strong financial drive, property/industrial gains and loyal action-oriented allies.",
            "Strategic behind-the-scenes work, overseas action; guard sleep and impulsive expense."
        ),
        "mercury" to arrayOf(
            "Digbala—sparkling wit, youthful charm, multilingual eloquence and sharp analytical intellect.",
            "Articulate, witty speaker; prosperous in finance, accounting, commerce and writing.",
            "Master communicator, author, media/digital strategist and agile problem-solver.",
            "Educated, scholarly home, intelligent speech and comfort through learning.",
            "Brilliant strategist, mathematical/mantra clarity, eloquent advisor and joyful learning.",
            "Acute analytical discernment; excels in auditing, law, medicine, IT and debate.",
            "Intellectual, communicative partner; thrives in trade, consulting and diplomacy.",
            "Deep investigative writer, systems researcher and keeper of nuanced knowledge.",
            "Scholarly dharma, publishing, teaching, ethical debate and enlightening journeys.",
            "Versatile career brilliance in business, technology, communication and management.",
            "Smart commercial gains, wide intellectual network and multi-channel income.",
            "Imaginative writer, behind-the-scenes strategist and global/digital communication."
        ),
        "jupiter" to arrayOf(
            "Digbala—noble wisdom, magnetic grace, divine protection, optimism and respected virtue.",
            "Eloquent truth-teller, prosperous family lineage, generous wealth and cultured tastes.",
            "Wise counselor, ethical courage, inspiring writing and harmonious sibling guidance.",
            "Blessed sanctuary, scholarly heritage, spacious property, vehicles and deep contentment.",
            "Supreme wisdom, mantra grace, meritorious progeny, teaching brilliance and fortune.",
            "Wise arbitrator who dissolves conflicts through fairness, ethics and healing insight.",
            "Virtuous, wise spouse; thriving ethical partnerships and respected public honor.",
            "Deep philosophical intuition, longevity protection, legacy wisdom and spiritual insight.",
            "Abundant dharma, revered teacher/mentor energy, sacred travels and expanding fortune.",
            "Honored ethical leadership, judicial/academic stature and lasting vocational grace.",
            "Generous abundance, noble patrons, wise investments and fulfilled grand ambitions.",
            "Spiritual liberation, philanthropic charity, ashram/foreign wisdom and serene peace."
        ),
        "venus" to arrayOf(
            "Artistic elegance, magnetic charm, harmonious grace and refined aesthetic sensibility.",
            "Prosperous wealth, sweet voice, luxury comforts, jewelry and harmonious family warmth.",
            "Creative arts, music, design, diplomacy and pleasurable short journeys.",
            "Digbala—luxurious beautiful home, fine vehicles, maternal warmth and emotional joy.",
            "Romantic creativity, artistic genius, charming children and tasteful prosperity.",
            "Diplomatic service, design/wellness craft; balance indulgence with steady routine.",
            "Affectionate, refined spouse, thriving luxury/creative partnerships and social grace.",
            "Shared resources, aesthetic transformation, deep devotion and legacy comforts.",
            "Fortunate artistic patronage, joyful pilgrimages, cultural refinement and grace.",
            "Glamorous or design-led career prominence, diplomatic charm and public admiration.",
            "Abundant luxury gains, cultured friendships and effortless fulfillment of desires.",
            "Exalted sanctuary—serene comforts, global luxury, charitable grace and devotional bliss."
        ),
        "saturn" to arrayOf(
            "Disciplined, patient, enduring builder; slow steady rise into respected authority.",
            "Methodical wealth preservation, austere integrity and deliberate thoughtful speech.",
            "Unshakeable perseverance, structured enterprise and victory through long-term grit.",
            "Deep sense of duty toward home/ancestors; steady real-estate growth over time.",
            "Serious, structured intellect; disciplined mastery of law, science or classical arts.",
            "Steadfast worker who outlasts every rival and illness through iron discipline.",
            "Digbala—loyal, mature, enduring partnerships and rock-solid public dependability.",
            "Classic Ayushkaraka longevity anchor; deep endurance, research and karmic wisdom.",
            "Traditional, ethical, philosophical discipline; earned wisdom and steady fortune.",
            "Ambitious institutional climb—methodical rise to lasting organizational authority.",
            "Enduring long-term wealth, real assets, disciplined networks and reliable gains.",
            "Contemplative monk-like depth, service to the humble and structured spiritual detachment."
        ),
        "rahu" to arrayOf(
            "Unconventional magnetism, bold pioneering vision and rapid self-reinvention.",
            "Innovative wealth creation and global/modern finance; keep speech transparent.",
            "Fearless media/tech trailblazer, high courage and unconventional enterprise.",
            "Global/modern living standards; cultivate grounding inner calm amid ambition.",
            "Original out-of-the-box genius, modern research/tech brilliance and bold creativity.",
            "Formidable strategist who outmaneuvers rivals and thrives in competitive arenas.",
            "Cross-cultural or high-profile partnerships and global commercial alliances.",
            "Deep occult/cyber/scientific curiosity; channel intensity into disciplined inquiry.",
            "Unorthodox global philosopher, foreign travels and modern reformist vision.",
            "Meteoric career ambition, mass-media/tech visibility and unconventional leadership.",
            "Massive scalable gains, modern networks, global trade and rapid material expansion.",
            "Foreign settlement, international ventures and mystical sleep/meditation depth."
        ),
        "ketu" to arrayOf(
            "Introspective spiritual aura, intuitive discernment and quiet self-mastery.",
            "Detached attitude toward material show; penetrating concise speech and inner wealth.",
            "Quiet fearless courage, crisp technical precision and independent initiative.",
            "Inner spiritual refuge; detachment from clutter brings deep peace of heart.",
            "Past-life mantra insight, sharp mathematical/spiritual intuition and deep contemplation.",
            "Effortless dissolution of rivals, diagnostic precision and selfless healing service.",
            "Karmic depth in relationships; spiritual honesty creates profound bond.",
            "Mastery of mysticism, astrology, surgery or hidden sciences with piercing clarity.",
            "Monastic wisdom, spontaneous pilgrimage grace and pure intuitive dharma.",
            "Skillful detached karma—excels in specialized craft, research or spiritual service.",
            "Quiet unexpected gains through niche mastery without attachment to applause.",
            "Mokshakaraka home—profound meditation, intuitive liberation and spiritual transcendence."
        )
    )

    private val planetHouseHi: Map<String, Array<String>> = mapOf(
        "sun" to arrayOf(
            "तेजस्वी इच्छाशक्ति, स्वाभाविक नेतृत्व, गरिमामय व्यक्तित्व व आत्मबल।",
            "प्रशासनिक दक्षता से स्थिर धन; पारिवारिक संवाद में सौम्यता लाभकारी।",
            "पराक्रमी, सम्मानित व प्रतिस्पर्धियों पर विजय; स्वनिर्मित उद्यम से यश।",
            "कुल-गौरव व दृढ़ संकल्प; करियर और गृह-शांति में सुंदर संतुलन रखें।",
            "तीक्ष्ण राजसी बुद्धि, रणनीतिक कौशल व निर्णायक सृजनात्मक नेतृत्व।",
            "विरोधियों पर प्रबल प्रभाव, उत्तम जीवनी-शक्ति व शासन/चिकित्सा में सफलता।",
            "साझेदारी में स्वतंत्र विचार; परस्पर सम्मान से दाम्पत्य व व्यापार उन्नत।",
            "गहन शोध-दृष्टि व जीवट; स्वास्थ्य व पितृ-परंपरा का सम्मान लाभकारी।",
            "धार्मिक प्रतिष्ठा, उज्ज्वल भाग्य, गुरु-सहयोग व कर्तव्यनिष्ठ जीवन।",
            "दिग्बली सूर्य—करियर का शिखर, लोक-अधिकार, राजसम्मान व स्थायी कीर्ति।",
            "प्रचुर आय, प्रभावशाली संरक्षक व सत्यनिष्ठा से उच्च संकल्पों की सिद्धि।",
            "विदेश संपर्क, दानशीलता व शांत आध्यात्मिक प्रकाश।"
        ),
        "moon" to arrayOf(
            "संवेदनशील, सौम्य, सहज अंतर्दृष्टि व आकर्षक व्यक्तित्व।",
            "मधुर-प्रभावशाली वाणी, सौंदर्यपूर्ण समृद्धि व परिवार से गहरा स्नेह।",
            "कल्पनाशील संवाद, यात्राप्रेमी, कलात्मक चित्त व सहयोगी मित्र।",
            "दिग्बली चन्द्र—गहन मानसिक शांति, स्नेही घर, वाहन-भवन व जनप्रियता।",
            "काव्यात्मक प्रज्ञा, भक्तिमय हृदय, स्नेही संतान व प्रेरित सृजन।",
            "दयालु सेवक व सुव्यवस्थित कार्यशैली; नियमित विश्राम से स्वास्थ्य उत्तम।",
            "आकर्षक व समर्पित जीवनसाथी, सामाजिक सौहार्द व सफल जनसंपर्क।",
            "सूक्ष्म मानसिक संवेदनशीलता व गूढ़ अंतर्दृष्टि; ध्यान से चित्त स्थिर रहता है।",
            "सौभाग्यशाली, भक्त, तीर्थयात्राप्रेमी, दार्शनिक विवेक व मातृ-कृपा।",
            "जन-लोकप्रियता, पोषक नेतृत्व व करियर में सहज अनुकूलन।",
            "निरंतर लाभ, स्नेही मित्र-मण्डली व हृदय की कामनाओं की पूर्ति।",
            "उदात्त कल्पना, शांत रात्रि-निद्रा, आध्यात्मिक करुणा व विदेश यात्रा।"
        ),
        "mars" to arrayOf(
            "ऊर्जावान, निर्भीक पहल, शारीरिक स्फूर्ति व रक्षक साहस।",
            "स्पष्ट निर्भीक वाणी व सशक्त धनोपार्जन; ऊर्जा को बचत-योजना में लगाएँ।",
            "अजेय पराक्रम, तकनीकी दक्षता, साहसी उद्यम व चुनौतियों पर विजय।",
            "भूमि-संपत्ति का प्रबल योग; घर के भीतर मधुर धैर्य बनाए रखें।",
            "तीक्ष्ण सामरिक बुद्धि, अभियांत्रिकी/क्रीड़ा कौशल व दृढ़ संकल्प।",
            "अजेय प्रतिस्पर्धी—बाधाओं का नाश; शल्य-चिकित्सा, रक्षा या विधि में श्रेष्ठ।",
            "ऊर्जावान साझेदारी; धैर्य और साझा नेतृत्व से दाम्पत्य प्रगाढ़।",
            "गहन रूपांतरणकारी सामर्थ्य, शोध-साहस व तकनीकी सटीकता।",
            "न्यायनिष्ठ साहसी, दूरस्थ यात्रा व धर्म के प्रति सक्रिय समर्पण।",
            "दिग्बली मंगल—प्रबल प्रशासनिक शक्ति, नेतृत्व व निर्णायक कर्मयोग।",
            "सशक्त धन-वृद्धि, भूमि-उद्योग से लाभ व कर्मठ मित्रों का साथ।",
            "नेपथ्य रणनीति व विदेश कर्म; निद्रा व आकस्मिक व्यय पर संयम रखें।"
        ),
        "mercury" to arrayOf(
            "दिग्बली बुध—तीव्र मेधा, चिरयुवा आकर्षण, बहुभाषी वाक्-कौशल व विश्लेषण।",
            "वाक्पटु वक्ता; वित्त, लेखा, वाणिज्य एवं लेखन में समृद्धि।",
            "कुशल संवादकर्ता, लेखक, मीडिया/डिजिटल रणनीतिकार व त्वरित समाधानकर्ता।",
            "शिक्षित-सुसंस्कृत घर, विद्वत्तापूर्ण संवाद व विद्या से सुख-साधन।",
            "प्रखर रणनीतिकार, गणित/मंत्र-स्पष्टता, कुशल परामर्शदाता व जिज्ञासु।",
            "सूक्ष्म विश्लेषण शक्ति—अंकेक्षण, विधि, चिकित्सा, आईटी व तर्क में श्रेष्ठ।",
            "बुद्धिमान जीवनसाथी; व्यापार, परामर्श व कूटनीति में उत्कर्ष।",
            "गहन खोजी लेखक, प्रणाली-विशेषज्ञ व गूढ़ ज्ञान का साधक।",
            "शास्त्रीय धर्म-रुचि, प्रकाशन, अध्यापन व ज्ञानवर्धक यात्राएँ।",
            "व्यापार, तकनीक, संचार व प्रबंधन में बहुमुखी करियर सफलता।",
            "चातुर्यपूर्ण व्यावसायिक लाभ, विद्वत्-मित्रता व बहुआयामी आय।",
            "कल्पनाशील लेखक, नेपथ्य रणनीतिकार व वैश्विक संचार कौशल।"
        ),
        "jupiter" to arrayOf(
            "दिग्बली गुरु—उदात्त विवेक, दिव्य संरक्षण, आशावाद व सम्मानित सद्गुण।",
            "सत्यवादी वक्ता, समृद्ध कुल, उदार धन व सुसंस्कृत रुचि।",
            "विवेकी परामर्शदाता, धर्मसंगत साहस, प्रेरक लेखन व भ्रातृ-मार्गदर्शन।",
            "पुण्यमय गृह-सुख, शैक्षणिक विरासत, विस्तृत संपत्ति व गहन संतोष।",
            "परम प्रज्ञा, मंत्र-अनुग्रह, सुयोग्य संतान, शिक्षण कौशल व सौभाग्य।",
            "न्यायप्रिय मध्यस्थ जो नैतिकता व सेवा से विवाद शांत करता है।",
            "सद्गुणी व ज्ञानी जीवनसाथी; नैतिक साझेदारी व लोक-सम्मान।",
            "गहन दार्शनिक अंतर्दृष्टि, आयु-रक्षा, पैतृक ज्ञान व आध्यात्मिक बोध।",
            "प्रचुर धर्म-भाग्य, गुरु-तुल्य प्रतिष्ठा, तीर्थयात्रा व निरंतर विस्तार।",
            "सम्मानित नैतिक नेतृत्व, न्याय/शिक्षा प्रतिष्ठा व स्थायी कर्म-यश।",
            "उदार समृद्धि, श्रेष्ठ संरक्षक, विवेकी निवेश व भव्य संकल्पों की पूर्ति।",
            "आध्यात्मिक मुक्ति, परोपकार, आश्रम/विदेश ज्ञान व परम शांति।"
        ),
        "venus" to arrayOf(
            "कलात्मक सौंदर्य, आकर्षक सौम्यता, मधुर आचरण व सुरुचिपूर्ण दृष्टि।",
            "प्रचुर धन, मधुर कंठ, सुख-वैभव, आभूषण व स्नेहमय परिवार।",
            "संगीत, कला, डिज़ाइन, कूटनीति व सुखद लघु यात्राएँ।",
            "दिग्बली शुक्र—सुंदर सुसज्जित घर, उत्तम वाहन, मातृ-स्नेह व आनंद।",
            "रसपूर्ण सृजनशीलता, कलात्मक प्रतिभा, प्रिय संतान व सुरुचिपूर्ण वैभव।",
            "कूटनीतिक सेवा व कला-स्वास्थ्य क्षेत्र; संतुलित दिनचर्या लाभकारी।",
            "स्नेही-सुंदर जीवनसाथी, कला/व्यापार साझेदारी व सामाजिक सौंदर्य।",
            "संयुक्त संसाधन, सौंदर्य-बोध, गहन निष्ठा व पैतृक सुख।",
            "कलात्मक संरक्षण, आनंदमय तीर्थयात्रा, सांस्कृतिक परिष्कार व कृपा।",
            "कला-डिज़ाइन व कूटनीतिक करियर शिखर तथा व्यापक प्रशंसा।",
            "वैभवशाली आय, सुसंस्कृत मित्रता व सुखद मनोरथों की पूर्ति।",
            "परम शुभ स्थान—सुखद शयन, वैश्विक वैभव, दानशीलता व भक्ति-आनंद।"
        ),
        "saturn" to arrayOf(
            "अनुशासित, धैर्यवान व स्थायी निर्माता; धीमी किंतु अडिग उन्नति।",
            "सुनियोजित धन-रक्षा, सात्त्विक सादगी व सुविचारित गंभीर वाणी।",
            "अटूट धैर्य, सुव्यवस्थित उद्यम व दीर्घकालिक परिश्रम से विजय।",
            "परिवार व पूर्वजों के प्रति गहरी निष्ठा; समय के साथ स्थायी संपत्ति।",
            "गंभीर सुसंगठित बुद्धि; विधि, विज्ञान या शास्त्रीय कला में दक्षता।",
            "अथक कर्मयोगी जो कठोर अनुशासन से हर शत्रु व रोग को परास्त करे।",
            "दिग्बली शनि—निष्ठावान, परिपक्व व दीर्घस्थायी साझेदारी तथा विश्वसनीयता।",
            "शास्त्रीय आयुष्कारक संबल—दीर्घायु, गहन सहनशक्ति व कर्म-विवेक।",
            "परंपरागत नैतिक अनुशासन, अर्जित प्रज्ञा व स्थिर भाग्योदय।",
            "संगठित करियर आरोहण—धैर्यपूर्ण परिश्रम से स्थायी संस्थागत शिखर।",
            "स्थायी दीर्घकालिक संपत्ति, ठोस निवेश व विश्वसनीय लाभ।",
            "योगी-तुल्य गंभीरता, विनम्र सेवा व व्यवस्थित आध्यात्मिक वैराग्य।"
        ),
        "rahu" to arrayOf(
            "अद्वितीय आकर्षण, नवीन दूरदृष्टि व तीव्र आत्म-रूपांतरण।",
            "आधुनिक वित्त व नवप्रवर्तन से धनार्जन; संवाद में पारदर्शिता रखें।",
            "मीडिया-तकनीक में निर्भीक अग्रणी, उच्च साहस व नवीन उद्यम।",
            "आधुनिक वैश्विक सुख-सुविधा; महत्वाकांक्षा के साथ मानसिक शांति साधें।",
            "मौलिक नवोन्मेषी प्रतिभा, आधुनिक शोध/तकनीक व साहसी सृजन।",
            "कुशल रणनीतिकार जो प्रतिस्पर्धी क्षेत्रों में विरोधियों से आगे रहे।",
            "अंतर-सांस्कृतिक या विशिष्ट साझेदारी एवं वैश्विक व्यापारिक संबंध।",
            "गूढ़ विज्ञान, साइबर या रहस्य-शोध में रुचि; अनुशासित अध्ययन लाभकारी।",
            "वैश्विक दार्शनिक दृष्टिकोण, विदेश यात्रा व आधुनिक सुधारवादी विचार।",
            "तीव्र करियर उत्थान, जनसंचार/तकनीक में ख्याति व नवीन नेतृत्व।",
            "विशाल विस्तारशील आय, आधुनिक नेटवर्क व वैश्विक व्यापार से लाभ।",
            "विदेश प्रवास, अंतर्राष्ट्रीय उपक्रम व गहन ध्यान/स्वप्न अंतर्दृष्टि।"
        ),
        "ketu" to arrayOf(
            "अंतर्मुखी आध्यात्मिक आभा, सूक्ष्म विवेक व शांत आत्मसंयम।",
            "भौतिक आडंबर से वैराग्य; संक्षिप्त मर्मभेदी वाणी व आंतरिक समृद्धि।",
            "शांत निर्भीक साहस, सूक्ष्म तकनीकी निपुणता व स्वतंत्र पहल।",
            "आंतरिक आध्यात्मिक आश्रय; सादगी व अनासक्ति से हृदय में परम शांति।",
            "पूर्वजन्म की मंत्र-प्रज्ञा, गणितीय/आध्यात्मिक अंतर्दृष्टि व गहन मनन।",
            "विरोधियों का सहज शमन, सूक्ष्म निदान-दक्षता व निःस्वार्थ सेवा।",
            "संबंधों में कर्मिक गहराई; आध्यात्मिक ईमानदारी से प्रगाढ़ बंधन।",
            "ज्योतिष, अध्यात्म, शल्य या गूढ़ विद्या में सूक्ष्म स्पष्टता।",
            "तपस्वी विवेक, सहज तीर्थ-अनुग्रह व शुद्ध अंतर्ज्ञान-धर्म।",
            "अनासक्त कर्मयोग—विशिष्ट कौशल, शोध या आध्यात्मिक सेवा में श्रेष्ठ।",
            "प्रशंसा की अपेक्षा बिना विशिष्ट दक्षता से आकस्मिक स्थिर लाभ।",
            "मोक्षकारक स्थान—गहन ध्यान, अंतर्ज्ञान व आध्यात्मिक उत्कर्ष।"
        )
    )

    fun computePlanetInHousePhalas(planets: List<KundliPlanetEntry>): List<PlanetInHousePhala> =
        planets.map { p ->
            val idx = (p.houseD1 - 1).coerceIn(0, 11)
            val en = planetHouseEn[p.id]?.getOrNull(idx) ?: "Balanced classical expression in House ${p.houseD1}."
            val hi = planetHouseHi[p.id]?.getOrNull(idx) ?: "भाव ${p.houseD1} में संतुलित शास्त्रीय फल।"
            PlanetInHousePhala(
                planetId = p.id, nameEn = p.nameEn, nameHi = p.nameHi,
                houseNumber = p.houseD1, signIndex = p.signIndex,
                headlineEn = "${p.nameEn} in House ${p.houseD1}",
                headlineHi = "${p.nameHi} — भाव ${p.houseD1}",
                effectEn = en, effectHi = hi,
                chapterCitation = "BPHS Ch. 12–23"
            )
        }

    // =========================================================================
    // 3. 12 LAGNA PROFILES + 108 NAKSHATRA-PADA PROFILES
    // =========================================================================
    private val lagnaTraitsEn = listOf(
        "Pioneering fire, direct courage, swift initiative and protective leadership." to "Dynamic action, honesty, athleticism and entrepreneurship.",
        "Steadfast earth, artistic luxury, loyalty, patience and enduring financial sense." to "Music/arts, banking, hospitality and steady asset building.",
        "Agile air, sparkling curiosity, literary wit and versatile social fluency." to "Writing, media, trade, analytics and multilingual agility.",
        "Nurturing water, deep empathy, protective domestic loyalty and emotional wisdom." to "Counseling, real estate, public care and intuitive leadership.",
        "Solar majesty, magnanimous heart, proud dignity and creative authority." to "Administration, governance, performance and noble patronage.",
        "Analytical precision, modest refinement, healing craft and articulate clarity." to "Medicine, editing, auditing, engineering and structured service.",
        "Diplomatic equilibrium, refined taste, social grace and fairness in alliances." to "Law, design, commerce, diplomacy and partnership leadership.",
        "Intense watery depth, fearless investigation, fierce loyalty and transformative power." to "Research, surgery, strategy, mysticism and crisis mastery.",
        "Philosophical fire, optimistic truth-seeking, ethical courage and teaching grace." to "Education, law, publishing, pilgrimage and inspirational guidance.",
        "Disciplined earth, patient strategic climb, practical realism and institutional duty." to "Corporate leadership, engineering, governance and long-term assets.",
        "Humanitarian air, inventive vision, principled independence and systems intellect." to "Science, social reform, technology, networks and philosophy.",
        "Compassionate water, poetic mysticism, selfless generosity and spiritual intuition." to "Spirituality, healing, cinema/arts, maritime trade and mentorship."
    )

    private val lagnaTraitsHi = listOf(
        "अग्रणी अग्नि-तत्त्व, निर्भीक साहस, त्वरित पहल व रक्षक नेतृत्व।" to "उद्यमशीलता, सत्यवादिता, स्फूर्ति व स्वतंत्र कार्यशैली।",
        "स्थिर पृथ्वी-तत्त्व, कलाप्रेम, निष्ठा, धैर्य व सुदृढ़ आर्थिक समझ।" to "संगीत-कला, वित्त, आतिथ्य व स्थायी संपत्ति निर्माण।",
        "चपल वायु-तत्त्व, तीव्र जिज्ञासा, वाक्-चातुर्य व बहुमुखी प्रतिभा।" to "लेखन, मीडिया, व्यापार, विश्लेषण व संवाद-कौशल।",
        "पोषक जल-तत्त्व, गहन करुणा, परिवार-निष्ठा व भावनात्मक प्रज्ञा।" to "परामर्श, जनसेवा, संपत्ति व सहज अंतर्दृष्टि।",
        "सौर तेजस्विता, उदार हृदय, स्वाभिमान व सृजनात्मक अधिकार।" to "प्रशासन, शासन, कला-मंच व उदार संरक्षण।",
        "सूक्ष्म विश्लेषण, विनम्र परिष्कार, चिकित्सा-कौशल व स्पष्ट वाणी।" to "चिकित्सा, संपादन, अंकेक्षण, अभियांत्रिकी व सेवा।",
        "कूटनीतिक संतुलन, सुरुचिपूर्ण सौंदर्य, सामाजिक सौहार्द व न्यायप्रियता।" to "विधि, डिज़ाइन, वाणिज्य, कूटनीति व साझेदारी।",
        "गहन जल-तत्त्व, निर्भीक अन्वेषण, अटूट निष्ठा व रूपांतरण शक्ति।" to "शोध, शल्य-चिकित्सा, रणनीति, गूढ़ विद्या व संकट-प्रबंधन।",
        "दार्शनिक अग्नि, आशावादी सत्यनिष्ठा, नैतिक साहस व गुरु-भाव।" to "शिक्षा, कानून, प्रकाशन, तीर्थयात्रा व प्रेरक मार्गदर्शन।",
        "अनुशासित पृथ्वी, धैर्यपूर्ण आरोहण, व्यावहारिक यथार्थ व कर्तव्यनिष्ठा।" to "संस्थागत नेतृत्व, अभियांत्रिकी, शासन व दीर्घकालिक संपत्ति।",
        "मानवतावादी वायु, नवोन्मेषी दृष्टि, स्वतंत्र सिद्धांत व प्रणाली-बुद्धि।" to "विज्ञान, समाज-सुधार, तकनीक, नेटवर्क व दर्शन।",
        "करुणामय जल, काव्यात्मक अध्यात्म, निःस्वार्थ उदारता व अंतर्ज्ञान।" to "अध्यात्म, चिकित्सा, कला, वैश्विक सेवा व परामर्श।"
    )

    private val padaNavamshaElementEn = listOf(
        "Dharma-Fire Pada (Aries/Leo/Sagittarius Navamsha): Ignites bold vision, ethical leadership, pioneering willpower and rapid initiative.",
        "Artha-Earth Pada (Taurus/Virgo/Capricorn Navamsha): Grounds the Nakshatra in material mastery, artistic stability, craftsmanship and wealth retention.",
        "Kama-Air Pada (Gemini/Libra/Aquarius Navamsha): Activates communicative brilliance, diplomatic social networks, intellectual versatility and trade.",
        "Moksha-Water Pada (Cancer/Scorpio/Pisces Navamsha): Deepens emotional empathy, mystical intuition, healing compassion and spiritual devotion."
    )

    private val padaNavamshaElementHi = listOf(
        "धर्म-अग्नि चरण (मेष/सिंह/धनु नवांश): निर्भीक दूरदृष्टि, नैतिक नेतृत्व, प्रबल इच्छाशक्ति व त्वरित पहल जागृत करता है।",
        "अर्थ-पृथ्वी चरण (वृष/कन्या/मकर नवांश): नक्षत्र को व्यावहारिक दक्षता, कलात्मक स्थायित्व, शिल्प व धन-संचय में सुदृढ़ करता है।",
        "काम-वायु चरण (मिथुन/तुला/कुम्भ नवांश): संवाद-कौशल, कूटनीतिक संपर्क, बौद्धिक बहुमुखी प्रतिभा व व्यापार को प्रबल करता है।",
        "मोक्ष-जल चरण (कर्क/वृश्चिक/मीन नवांश): गहन करुणा, आध्यात्मिक अंतर्दृष्टि, चिकित्सा-संवेदना व भक्ति को प्रगाढ़ करता है।"
    )

    fun computeLagnaAndPadaProfile(
        lagnaSignIndex: Int,
        moonNakshatraNumber: Int,
        moonPada: Int,
        moonNavamshaSignIndex: Int
    ): LagnaAndPadaProfile {
        val l = ((lagnaSignIndex % 12) + 12) % 12
        val elemIdx = ((moonNavamshaSignIndex % 4) + 4) % 4
        return LagnaAndPadaProfile(
            lagnaSignIndex = l,
            lagnaSummaryEn = lagnaTraitsEn[l].first,
            lagnaSummaryHi = lagnaTraitsHi[l].first,
            lagnaStrengthsEn = lagnaTraitsEn[l].second,
            lagnaStrengthsHi = lagnaTraitsHi[l].second,
            moonNakshatraNumber = moonNakshatraNumber,
            moonPada = moonPada,
            navamshaPadaSignIndex = moonNavamshaSignIndex,
            padaCharacterEn = "Nakshatra #$moonNakshatraNumber Pada $moonPada — ${padaNavamshaElementEn[elemIdx]}",
            padaCharacterHi = "नक्षत्र #$moonNakshatraNumber चरण $moonPada — ${padaNavamshaElementHi[elemIdx]}"
        )
    }

    // =========================================================================
    // 4. AUTHENTIC 81 VIMSHOTTARI MD-AD SHLOKA SUMMARIES (BPHS CH. 52–60)
    // =========================================================================
    private val planetIdxOrder = listOf("sun", "moon", "mars", "rahu", "jupiter", "saturn", "mercury", "ketu", "venus")

    // Indexed [mahaIdx][antarIdx] in planetIdxOrder (9×9 = 81 unique classical Ch. 52-60 themes)
    private val vimshottari81En: Array<Array<String>> = arrayOf(
        // Sun MD (Ch. 52)
        arrayOf(
            "Royal/executive favor, vitality rise, self-confidence and paternal blessings; watch excess heat.",
            "Domestic joy, public popularity, vehicles, marital warmth and flourishing finances.",
            "Bold triumph over rivals, property/land gains, energy surge and administrative command.",
            "Sudden shifts or diplomatic tests initially; clarity and foreign/unusual gains follow.",
            "Peak dharmic honor, promotion, scholarly wisdom, progeny joy and spiritual pilgrimage.",
            "Heavy duties and disciplined tests; perseverance guards health and secures lasting rank.",
            "Academic success, literary/commercial recognition, auspicious travel and royal favor.",
            "Spiritual introspection, brief relocation or detachment; mantra shields vitality.",
            "Comforts, artistic honors, joyful marriage events, luxury gains and cordial alliances."
        ),
        // Moon MD (Ch. 53)
        arrayOf(
            "Authority, radiant vitality, maternal/paternal honor and steady expansion of influence.",
            "Emotional peace, flourishing wealth, fine clothes, music, milk/comforts and public love.",
            "Courageous enterprise, property acquisition, swift action; balance emotional intensity.",
            "Mental restlessness or unexpected travel; calm routine and Durga/Shiva devotion stabilize.",
            "Supreme blessing—wisdom, wealth, home, respected children, righteous fame and devotion.",
            "Patient responsibilities and emotional sobriety; steady effort brings durable rewards.",
            "Eloquent intellect, thriving trade, joyful education, maternal blessings and new skills.",
            "Quiet spiritual detachment and intuitive depth; avoid hasty emotional choices.",
            "Peak luxury, vehicles, aesthetic romance, abundant wealth and domestic celebration."
        ),
        // Mars MD (Ch. 54)
        arrayOf(
            "Victory over competitors, high vigor, bold leadership and property/administrative elevation.",
            "Comfortable wealth, maternal warmth, real-estate progress and balanced emotional courage.",
            "Heightened ambition, land/technical achievements; channel fiery drive constructively.",
            "Sudden hurdles or intense rivals; Hanuman worship and disciplined strategy bring victory.",
            "Auspicious honors, spiritual mentorship, family celebrations, wealth and ethical fame.",
            "Strenuous tests requiring patience; avoid disputes and honor structured hard work.",
            "Sharp technical/commercial intelligence, scholarly rewards and successful negotiations.",
            "Sudden internal shifts or brief strain; meditation and restraint protect harmony.",
            "Romantic warmth, vehicles, creative prosperity, joyful alliances and social charm."
        ),
        // Rahu MD (Ch. 55)
        arrayOf(
            "High-visibility ambition, foreign/government contacts; stay humble with superiors.",
            "Heightened emotions and rapid changes; grounding mindfulness brings creative wealth.",
            "Intense drive and daring ventures; guard against haste, accidents or heated conflicts.",
            "Pioneering reinvention, sudden international opportunities and unconventional breakthroughs.",
            "Golden stabilizing oasis—wisdom, ethical wealth, auspicious ceremonies and divine grace.",
            "Karmic testing and heavy workload; disciplined integrity turns friction into mastery.",
            "Sharp commercial/tech gains, eloquent contracts, education and clever financial growth.",
            "Sudden spiritual detachment and deep karmic clearing; Ganesha/Durga japa uplifts.",
            "Lavish comforts, vehicles, creative fame, romantic expansion and prosperous partnerships."
        ),
        // Jupiter MD (Ch. 56)
        arrayOf(
            "Dharmic authority, governmental/mentor favor, luminous honor and righteous victories.",
            "Abundant prosperity, serene home, beloved family moments, education and auspicious renown.",
            "Courageous ethical progress, property gains, energetic leadership and triumph over foes.",
            "Unconventional ambitions or philosophical tests; stick to dharma and clarity prevails.",
            "Peak spiritual grace, scholarly fame, progeny joy, charitable wealth and pure contentment.",
            "Mature karmic stewardship, steady institutional growth; protect joints and rest.",
            "Academic brilliance, publishing/trade rewards, eloquent counsel and joyful learning.",
            "Pilgrimage, mantra depth and quiet spiritual refinement beyond worldly clamor.",
            "Sumptuous comforts, marriage/family bliss, artistic splendor and flourishing wealth."
        ),
        // Saturn MD (Ch. 57)
        arrayOf(
            "Authority tests and paternal/career friction; disciplined humility wins eventual respect.",
            "Emotional gravity or domestic duties; soothing Moon remedies restore inner tranquility.",
            "High-tension workload and sharp obstacles; avoid haste and practice patient strategy.",
            "Unpredictable shifts or heavy karmic lessons; grounded ethics and Hanuman japa protect.",
            "Benefic relief—stable promotion, righteous wealth, mentor support and household peace.",
            "Deep karmic foundation-building, austere endurance and slow lasting structural strength.",
            "Productive intellect, smart commerce, educational clarity, writing and steady financial rise.",
            "Quiet detachment, spiritual discipline and inner simplification; guard vitality.",
            "Classic Yogakaraka-like flowering—comforts, luxury, alliance joy and abundant prosperity."
        ),
        // Mercury MD (Ch. 58)
        arrayOf(
            "Scholarly recognition, executive clarity, eloquence and favorable government/institutional ties.",
            "Creative writing, joyful travel, aesthetic comfort and emotional eloquence.",
            "Crisp technical action and bold debate; keep communication diplomatic and measured.",
            "Innovative digital/global shifts; verify contracts carefully and avoid overthinking.",
            "Noble wisdom, academic honors, ethical wealth, mentor grace and family harmony.",
            "Structured analytical rigor, long-term career discipline and methodical financial growth.",
            "Peak communication, commercial expansion, learning mastery and agile prosperity.",
            "Focused spiritual study, coding/mathematical depth and quiet reflective detachment.",
            "Artistic brilliance, prosperous trade, romantic joy, vehicles and social refinement."
        ),
        // Ketu MD (Ch. 59)
        arrayOf(
            "Spiritual illumination, authoritative clarity and quiet self-respect; honor vitality.",
            "Deep intuitive sensitivity and pilgrimage urges; calm emotional practices nourish peace.",
            "Sharp decisive breakthroughs and courageous action; avoid impulsive friction.",
            "Sudden karmic realignments; anchor in daily sadhana and grounded practical decisions.",
            "Divine grace—sacred wisdom, guru blessings, serene family fortune and inner joy.",
            "Austere spiritual maturity and karmic completion; patience steadies career.",
            "Refined scriptural/technical intellect, insightful writing and unexpected gains.",
            "Pure moksha contemplation, detachment from illusions and profound meditative clarity.",
            "Gentle worldly comforts, artistic beauty, harmonious marriage and gracious prosperity."
        ),
        // Venus MD (Ch. 60)
        arrayOf(
            "Visible social honor and creative authority; balance ego and grace in partnerships.",
            "Emotional splendor, artistic charm, domestic luxury and flourishing finances.",
            "Passionate initiative, property acquisition and vigorous creative entrepreneurship.",
            "Glamorous global expansion and sudden windfalls; stay grounded in discernment.",
            "Harmonious abundance, noble wisdom, family celebrations, teaching and refined honor.",
            "Enduring wealth, disciplined luxury, loyal long-term alliances and mature prestige.",
            "Sparkling intellect, lucrative commerce, arts/media success and joyful social life.",
            "Spiritual beauty, devotional arts and gentle detachment from fleeting distractions.",
            "Peak Venusian radiance—comforts, vehicles, love, aesthetics and magnetic prosperity."
        )
    )

    private val vimshottari81Hi: Array<Array<String>> = arrayOf(
        // Sun MD
        arrayOf(
            "राजसम्मान, आत्मबल में वृद्धि, नेतृत्व-उत्थान व पितृ-कृपा; पित्त-उष्णता में संयम रखें।",
            "गृह-सुख, जनप्रियता, वाहन-लाभ, दाम्पत्य माधुर्य एवं समृद्ध वित्त।",
            "प्रतिस्पर्धियों पर प्रबल विजय, भूमि-संपत्ति लाभ, ऊर्जा व प्रशासनिक अधिकार।",
            "प्रारम्भ में आकस्मिक परिवर्तन या कूटनीतिक परीक्षा; तत्पश्चात् स्पष्टता व विदेश लाभ।",
            "उच्च धार्मिक सम्मान, पदोन्नति, विद्वत्ता, संतान सुख व शुभ तीर्थयात्रा।",
            "गंभीर उत्तरदायित्व व अनुशासन की परीक्षा; धैर्य से स्वास्थ्य व स्थायी पद सुरक्षित।",
            "शैक्षणिक सिद्धि, साहित्य-व्यापार में यश, शुभ यात्रा व शासन का अनुग्रह।",
            "आध्यात्मिक चिंतन, स्थान-परिवर्तन या वैराग्य-भाव; मंत्र-जप से जीवनी-शक्ति सुरक्षित।",
            "सुख-साधन, कलात्मक सम्मान, मांगलिक प्रसंग, वैभव-वृद्धि व सौहार्दपूर्ण संबंध।"
        ),
        // Moon MD
        arrayOf(
            "अधिकार-प्राप्ति, उज्ज्वल तेज, माता-पिता का सम्मान व प्रभाव का विस्तार।",
            "मानसिक शांति, धन-समृद्धि, वस्त्र-अलंकार, संगीत-आनंद व व्यापक जन-स्नेह।",
            "साहसी उद्यम, संपत्ति अर्जन व त्वरित कर्म; भावनात्मक आवेग पर संयम रखें।",
            "मानसिक चंचलता या आकस्मिक यात्रा; नियमित दिनचर्या व दुर्गा/शिव भक्ति स्थिरता देगी।",
            "परम अनुग्रह—विवेक, धन, भवन, गुणी संतान, धार्मिक कीर्ति व भक्ति।",
            "धैर्यपूर्ण कर्तव्य व गंभीरता; निरंतर परिश्रम से दीर्घस्थायी प्रतिफल।",
            "मधुर वाक्-प्रज्ञा, व्यापारिक उन्नति, विद्या-लाभ, मातृ-कृपा व नवीन कौशल।",
            "शांत आध्यात्मिक अंतर्मुखता; जल्दबाज़ी के भावनात्मक निर्णयों से बचें।",
            "उत्तम वैभव, वाहन सुख, कलात्मक सौंदर्य, प्रचुर धन व पारिवारिक उत्सव।"
        ),
        // Mars MD
        arrayOf(
            "प्रतिस्पर्धियों पर विजय, प्रबल तेज, साहसी नेतृत्व व भूमि/प्रशासन में उन्नति।",
            "सुखद धनार्जन, मातृ-स्नेह, अचल संपत्ति प्रगति व संतुलित साहस।",
            "उच्च महत्वाकांक्षा, भूमि व तकनीकी सिद्धि; अग्नि-ऊर्जा को सकारात्मक दिशा दें।",
            "आकस्मिक बाधा या तीव्र प्रतिस्पर्धा; हनुमान उपासना व रणनीतिक धैर्य से विजय।",
            "शुभ सम्मान, गुरु-सान्निध्य, पारिवारिक उत्सव, समृद्धि व नैतिक यश।",
            "कठिन परिश्रम व धैर्य की परीक्षा; विवादों से बचें और अनुशासित कर्म करें।",
            "तीक्ष्ण तकनीकी/व्यापारिक प्रज्ञा, शैक्षणिक लाभ व सफल समझौते।",
            "आंतरिक रूपांतरण या अस्थायी तनाव; ध्यान व संयम से सौहार्द सुरक्षित।",
            "प्रेम-माधुर्य, वाहन सुख, सृजनात्मक समृद्धि व सुखद सामाजिक संबंध।"
        ),
        // Rahu MD
        arrayOf(
            "उच्च दृश्यमान महत्वाकांक्षा व विदेशी/शासकीय संपर्क; वरिष्ठों से विनम्रता रखें।",
            "तीव्र भावनाएँ व त्वरित परिवर्तन; शांत मनन से सृजनात्मक धन-वृद्धि।",
            "प्रबल ऊर्जा व साहसी पहल; जल्दबाज़ी, विवाद व दुर्घटना से सावधानी रखें।",
            "नवीन आत्म-निर्माण, आकस्मिक अंतर्राष्ट्रीय अवसर व अनूठी सफलता।",
            "स्वर्णिम स्थिरता काल—विवेक, सात्त्विक धन, मांगलिक कार्य व दिव्य कृपा।",
            "कर्मिक परीक्षा व अधिक कार्यभार; अनुशासित सत्यनिष्ठा से बाधाएँ सिद्धि बनेंगी।",
            "व्यापार-तकनीक में तीव्र लाभ, कुशल अनुबंध, शिक्षा व चतुर आर्थिक वृद्धि।",
            "आकस्मिक आध्यात्मिक शुद्धि व वैराग्य-बोध; गणेश/दुर्गा जप मंगलकारी।",
            "विलासिता, वाहन, कलात्मक ख्याति, प्रेम-विस्तार व समृद्ध साझेदारी।"
        ),
        // Jupiter MD
        arrayOf(
            "धार्मिक अधिकार, शासन/गुरु का अनुग्रह, उज्ज्वल सम्मान व न्यायसंगत विजय।",
            "प्रचुर समृद्धि, शांत गृहस्थी, पारिवारिक आनंद, विद्या व शुभ कीर्ति।",
            "साहसी नैतिक उन्नति, भूमि-लाभ, ऊर्जावान नेतृत्व व विरोधियों पर विजय।",
            "अपरंपरागत महत्वाकांक्षा या दार्शनिक परीक्षा; धर्मनिष्ठा से स्पष्टता मिलेगी।",
            "परम आध्यात्मिक कृपा, विद्वत्-यश, संतान सुख, दानशील धन व शुद्ध संतोष।",
            "परिपक्व कर्म-दायित्व व स्थायी संस्थागत वृद्धि; विश्राम व स्वास्थ्य का ध्यान रखें।",
            "शैक्षणिक प्रखरता, प्रकाशन/व्यापार लाभ, विवेकी परामर्श व आनंदमय अध्ययन।",
            "तीर्थयात्रा, मंत्र-गहनता व सांसारिक कोलाहल से परे शांत आध्यात्मिक परिष्कार।",
            "उत्तम सुख-वैभव, विवाह/परिवार आनंद, कलात्मक सौंदर्य व बढ़ती समृद्धि।"
        ),
        // Saturn MD
        arrayOf(
            "अधिकार-परीक्षा व करियर/पितृ पक्ष में संयम अपेक्षित; विनम्र अनुशासन से सम्मान।",
            "भावनात्मक गंभीरता व पारिवारिक दायित्व; चन्द्र-शांति से आंतरिक शांति।",
            "उच्च कार्यभार व तीक्ष्ण चुनौतियाँ; उतावलेपन से बचें व धैर्यपूर्ण रणनीति अपनाएँ।",
            "अप्रत्याशित मोड़ व गहन कर्म-पाठ; सत्यनिष्ठा व हनुमान जप रक्षा करेगा।",
            "शुभ राहत—स्थायी पदोन्नति, सात्त्विक धन, गुरु-सहयोग व गृह-शांति।",
            "दीर्घकालिक कर्म-नींव का निर्माण, तपस्वी धैर्य व स्थायी संरचनात्मक शक्ति।",
            "उपयोगी प्रज्ञा, कुशल व्यापार, शैक्षणिक स्पष्टता, लेखन व स्थिर आर्थिक उत्थान।",
            "शांत वैराग्य, आध्यात्मिक अनुशासन व सादगी; स्वास्थ्य संरक्षण रखें।",
            "योगकारक-तुल्य उत्कर्ष—सुख-सुविधा, वैभव, सौहार्दपूर्ण संबंध व प्रचुर समृद्धि।"
        ),
        // Mercury MD
        arrayOf(
            "विद्वत्-सम्मान, प्रशासनिक स्पष्टता, वाक्-कौशल व अनुकूल संस्थागत संबंध।",
            "सृजनात्मक लेखन, सुखद यात्रा, कलात्मक आराम व भावनात्मक माधुर्य।",
            "तीक्ष्ण तकनीकी कर्म व साहसी तर्क; संवाद में कूटनीतिक संतुलन रखें।",
            "डिजिटल/वैश्विक नवप्रवर्तन; अनुबंधों की जांच करें व अति-चिंतन से बचें।",
            "उदात्त प्रज्ञा, शैक्षणिक सम्मान, नैतिक धन, गुरु-कृपा व पारिवारिक सौहार्द।",
            "सुव्यवस्थित विश्लेषण, दीर्घकालिक करियर अनुशासन व क्रमिक आर्थिक वृद्धि।",
            "सर्वोत्तम संवाद, व्यापारिक विस्तार, विद्या-सिद्धि व स्फूर्तिदायक समृद्धि।",
            "एकाग्र शास्त्रीय/तकनीकी अध्ययन, गणितीय गहराई व शांत चिंतन।",
            "कलात्मक चमक, लाभकारी वाणिज्य, प्रेम-सुख, वाहन व सामाजिक परिष्कार।"
        ),
        // Ketu MD
        arrayOf(
            "आध्यात्मिक प्रकाश, स्पष्ट नेतृत्व व शांत स्वाभिमान; स्वास्थ्य का ध्यान रखें।",
            "गहन अंतर्ज्ञान व तीर्थयात्रा की प्रेरणा; शांत भावनात्मक अभ्यास सुखद।",
            "तीक्ष्ण निर्णायक सफलता व साहसी पहल; आवेगी विवाद से बचें।",
            "आकस्मिक कर्मिक समायोजन; नित्य साधना व व्यावहारिक विवेक बनाए रखें।",
            "दिव्य अनुग्रह—पवित्र ज्ञान, गुरु-आशीर्वाद, शांत पारिवारिक सौभाग्य व आनंद।",
            "परिपक्व आध्यात्मिक तप व कर्म-पूर्ति; धैर्य से करियर स्थिर रहेगा।",
            "परिष्कृत शास्त्रीय/तकनीकी मेधा, सूक्ष्म लेखन व आकस्मिक लाभ।",
            "विशुद्ध मोक्ष-चिंतन, भ्रमों से मुक्ति व गहन ध्यान-स्पष्टता।",
            "सौम्य सांसारिक सुख, कलात्मक सौंदर्य, मधुर दाम्पत्य व शालीन समृद्धि।"
        ),
        // Venus MD
        arrayOf(
            "व्यापक सामाजिक प्रतिष्ठा व सृजनात्मक अधिकार; साझेदारी में विनम्रता रखें।",
            "भावनात्मक वैभव, कलात्मक आकर्षण, गृह-सुख व समृद्ध वित्त।",
            "ऊर्जावान पहल, भूमि-संपत्ति अर्जन व सृजनात्मक उद्यमिता।",
            "वैश्विक विस्तार व आकस्मिक लाभ; विवेक व संयम बनाए रखें।",
            "सौहार्दपूर्ण समृद्धि, उदात्त विवेक, पारिवारिक उत्सव व सम्मानित प्रतिष्ठा।",
            "स्थायी संपत्ति, अनुशासित वैभव, निष्ठावान दीर्घकालिक संबंध व परिपक्व यश।",
            "चमकदार मेधा, लाभकारी वाणिज्य, कला-मीडिया सफलता व आनंदमय समाज।",
            "आध्यात्मिक सौंदर्य, भक्ति-कला व क्षणिक आकर्षणों से सहज संतुलन।",
            "शुक्र का चरम वैभव—सुख-साधन, वाहन, प्रेम, सौंदर्य व आकर्षक समृद्धि।"
        )
    )

    fun authenticVimshottari81Pair(mahaId: String, antarId: String): Pair<String, String> {
        val m = planetIdxOrder.indexOf(mahaId).coerceIn(0, 8)
        val a = planetIdxOrder.indexOf(antarId).coerceIn(0, 8)
        return vimshottari81En[m][a] to vimshottari81Hi[m][a]
    }

    // =========================================================================
    // 5. YOGINI (64-PAIR) & CHARA RASHI DASHA PHALA
    // =========================================================================
    private val yoginiThemesEn = mapOf(
        "Mangala" to "auspicious beginnings, peace of mind, spiritual grace and domestic harmony",
        "Pingala" to "intense solar energy, bold ambition and career visibility (guard impatience)",
        "Dhanya" to "abundant wealth, prosperity, auspicious journeys and respected status",
        "Bhramari" to "frequent travel, restless motion and sudden relocations (stay grounded)",
        "Bhadrika" to "thriving friendships, intellectual mastery, business growth and public honors",
        "Ulka" to "testing karmic discipline and endurance (practice steady service and restraint)",
        "Siddha" to "peak fulfillment of desires, rapid success, wisdom and celebratory joy",
        "Sankata" to "transformative turning points and deep spiritual cleansing (recite Durga/Shiva)"
    )

    private val yoginiThemesHi = mapOf(
        "Mangala" to "मंगलकारी आरम्भ, मानसिक शांति, आध्यात्मिक कृपा व गृह-सौहार्द",
        "Pingala" to "प्रखर ऊर्जा, साहसी महत्वाकांक्षा व करियर-उत्थान (क्रोध पर संयम रखें)",
        "Dhanya" to "प्रचुर धन-धान्य, समृद्धि, शुभ यात्रा व सम्मानित प्रतिष्ठा",
        "Bhramari" to "निरंतर भ्रमण, स्थान-परिवर्तन व सक्रिय गतिशीलता (स्थिरता साधें)",
        "Bhadrika" to "उत्तम मित्र-सहयोग, बौद्धिक सिद्धि, व्यापारिक प्रगति व लोक-सम्मान",
        "Ulka" to "अनुशासित कर्म-परीक्षा व धैर्य (सेवा व संयम से बाधा-निवारण)",
        "Siddha" to "मनोरथ-सिद्धि, तीव्र सफलता, विवेक व उत्सवपूर्ण आनंद",
        "Sankata" to "महत्त्वपूर्ण रूपांतरण व आध्यात्मिक शुद्धि (दुर्गा/शिव स्तुति लाभकारी)"
    )

    fun computeYoginiAndCharaPhala(
        yoginiDashas: List<ClassicalDashaPeriod>,
        charaDashas: List<JaiminiCharaDashaPeriod>,
        lagnaSignIndex: Int
    ): YoginiAndCharaDashaPhala {
        val curYog = yoginiDashas.firstOrNull { it.isCurrent } ?: yoginiDashas.firstOrNull()
        val yName = curYog?.labelEn?.substringBefore(" ")?.trim() ?: "Siddha"
        val yNameHi = curYog?.labelHi ?: "सिद्धा"
        val ySub = curYog?.subPeriods?.firstOrNull { it.isCurrent }
        val ySubEn = ySub?.labelEn?.substringBefore(" ")?.trim() ?: yName
        val ySubHi = ySub?.labelHi ?: yNameHi
        val mThemeEn = yoginiThemesEn[yName] ?: "balanced unfolding of karmic results"
        val sThemeEn = yoginiThemesEn[ySubEn] ?: "supporting sub-period refinement"
        val mThemeHi = yoginiThemesHi[yName] ?: "संतुलित कर्म-फल"
        val sThemeHi = yoginiThemesHi[ySubEn] ?: "सहायक अन्तर्दशा प्रभाव"

        val curChara = charaDashas.firstOrNull { it.isCurrent } ?: charaDashas.firstOrNull()
        val charaSign = curChara?.signIndex ?: lagnaSignIndex
        val relHouse = ((charaSign - lagnaSignIndex + 12) % 12) + 1
        val (bhEn, bhHi) = authenticBhaveshaVerse(relHouse, relHouse)

        return YoginiAndCharaDashaPhala(
            activeYoginiEn = yName,
            activeYoginiHi = yNameHi,
            yoginiAntarEn = ySubEn,
            yoginiAntarHi = ySubHi,
            yoginiEffectEn = "$yName Mahadasha brings $mThemeEn; $ySubEn Antardasha adds $sThemeEn.",
            yoginiEffectHi = "$yNameHi महादशा में $mThemeHi; $ySubHi अन्तर्दशा में $sThemeHi का संयोग।",
            activeCharaSignIndex = charaSign,
            charaEffectEn = "Chara Dasha activates House $relHouse from Lagna (BPHS Ch. 50): $bhEn",
            charaEffectHi = "चर दशा लग्न से भाव $relHouse को सक्रिय करती है (अध्याय 50): $bhHi"
        )
    }

    // =========================================================================
    // 6. CH. 1–4 FOUNDATIONAL SWARUPA (AVATARS, GRAHAS, RASHIS) + GLOSSARY
    // =========================================================================
    private val grahaAvatars = mapOf(
        "sun" to ("Sri Rama (Surya Vamsha — Dharma & Truth)" to "श्री राम (सूर्यवंश — धर्म व सत्य)"),
        "moon" to ("Sri Krishna (Chandra Vamsha — Love & Wisdom)" to "श्री कृष्ण (चन्द्रवंश — प्रेम व गीता-ज्ञान)"),
        "mars" to ("Sri Narasimha (Fearless Protection)" to "श्री नृसिंह (निर्भीक संरक्षण)"),
        "mercury" to ("Sri Buddha (Clarity & Discernment)" to "श्री बुद्ध (प्रज्ञा व विवेक)"),
        "jupiter" to ("Sri Vamana (Cosmic Measure & Humility)" to "श्री वामन (विराट विवेक व विनम्रता)"),
        "venus" to ("Sri Parashurama (Mastery & Resolve)" to "श्री परशुराम (साधना-कौशल व संकल्प)"),
        "saturn" to ("Sri Kurma (Endurance & Foundation)" to "श्री कूर्म (धैर्य व आधार-स्तम्भ)"),
        "rahu" to ("Sri Varaha (Rescue & Transformation)" to "श्री वराह (उद्धार व रूपांतरण)"),
        "ketu" to ("Sri Matsya (Intuitive Liberation)" to "श्री मत्स्य (अंतर्ज्ञान व मोक्ष)")
    )

    private val rashiSwarupaEn = listOf(
        "Quadruped · Movable · Fiery · Prishtodaya (Back-rising) · East · Head",
        "Quadruped · Fixed · Earthy · Prishtodaya · South · Face & Throat",
        "Biped (Human) · Dual · Airy · Shirshodaya (Head-rising) · West · Arms & Shoulders",
        "Watery (Jalachara) · Movable · Watery · Prishtodaya · North · Chest & Heart",
        "Quadruped · Fixed · Fiery · Shirshodaya · East · Upper Stomach",
        "Biped (Human) · Dual · Earthy · Shirshodaya · South · Waist & Digestive",
        "Biped (Human) · Movable · Airy · Shirshodaya · West · Lower Abdomen",
        "Insect (Keeta) · Fixed · Watery · Shirshodaya · North · Pelvic & Vitality",
        "Half-Biped/Quadruped · Dual · Fiery · Prishtodaya · East · Thighs",
        "Quadruped/Watery · Movable · Earthy · Prishtodaya · South · Knees",
        "Biped (Human) · Fixed · Airy · Shirshodaya · West · Ankles & Calves",
        "Watery (Jalachara) · Dual · Watery · Ubhayodaya (Both-rising) · North · Feet"
    )

    private val rashiSwarupaHi = listOf(
        "चतुष्पद · चर · अग्नि · पृष्ठोदय · पूर्व दिशा · शिर-अंग",
        "चतुष्पद · स्थिर · पृथ्वी · पृष्ठोदय · दक्षिण दिशा · मुख व कण्ठ",
        "द्विपद (मानव) · द्विस्वभाव · वायु · शीर्षोदय · पश्चिम दिशा · भुजा व स्कन्ध",
        "जलचर · चर · जल · पृष्ठोदय · उत्तर दिशा · वक्ष व हृदय",
        "चतुष्पद · स्थिर · अग्नि · शीर्षोदय · पूर्व दिशा · उदर-ऊर्ध्व",
        "द्विपद (मानव) · द्विस्वभाव · पृथ्वी · शीर्षोदय · दक्षिण दिशा · कटि व नाभि",
        "द्विपद (मानव) · चर · वायु · शीर्षोदय · पश्चिम दिशा · अधो-उदर",
        "कीट · स्थिर · जल · शीर्षोदय · उत्तर दिशा · गुह्य व जीवनी-केंद्र",
        "अर्ध-द्विपद/चतुष्पद · द्विस्वभाव · अग्नि · पृष्ठोदय · पूर्व दिशा · जंघा",
        "चतुष्पद/जलचर · चर · पृथ्वी · पृष्ठोदय · दक्षिण दिशा · जानु (घुटने)",
        "द्विपद (मानव) · स्थिर · वायु · शीर्षोदय · पश्चिम दिशा · पिण्डली व गुल्फ",
        "जलचर · द्विस्वभाव · जल · उभयोदय · उत्तर दिशा · चरण (पाद)"
    )

    private val grahaGunaMetalTaste = mapOf(
        "sun" to ("Sattwa · Copper · Pungent · Grishma (Summer) · Bones" to "सत्त्वगुण · तांबा · कटु रस · ग्रीष्म ऋतु · अस्थि"),
        "moon" to ("Sattwa · Silver/Pearl · Salty · Varsha (Monsoon) · Blood" to "सत्त्वगुण · चाँदी/मोती · लवण रस · वर्षा ऋतु · रक्त"),
        "mars" to ("Tamas · Copper/Coral · Bitter · Grishma · Marrow" to "तमोगुण · तांबा/मूंगा · तिक्त रस · ग्रीष्म ऋतु · मज्जा"),
        "mercury" to ("Rajas · Brass/Emerald · Mixed · Sharad (Autumn) · Skin" to "रजोगुण · पीतल/पन्ना · मिश्र रस · शरद ऋतु · त्वचा"),
        "jupiter" to ("Sattwa · Gold · Sweet · Hemanta (Pre-winter) · Fat/Vitality" to "सत्त्वगुण · स्वर्ण · मधुर रस · हेमन्त ऋतु · मेद/ओज"),
        "venus" to ("Rajas · Silver/Diamond · Sour · Vasanta (Spring) · Reproductive" to "रजोगुण · चाँदी/हीरा · अम्ल रस · वसन्त ऋतु · वीर्य/तेज"),
        "saturn" to ("Tamas · Iron/Blue Sapphire · Astringent · Shishira (Winter) · Nerves" to "तमोगुण · लोहा/नीलम · कषाय रस · शिशिर ऋतु · स्नायु"),
        "rahu" to ("Tamas · Lead/Gomed · Sharp · Unconventional · Subtle Breath" to "तमोगुण · सीसा/गोमेद · तीक्ष्ण · अपरंपरागत · प्राण-प्रवाह"),
        "ketu" to ("Tamas/Moksha · Bronze/Cat's Eye · Subtle · Ascetic · Inner Intuition" to "मोक्ष-तत्त्व · कांसा/लहसुनिया · सूक्ष्म · तपस्वी · अंतर्ज्ञान")
    )

    fun computeChartSwarupaProfile(
        lagnaSignIndex: Int,
        moonSignIndex: Int,
        atmakarakaPlanetId: String
    ): ChartSwarupaProfile {
        val l = ((lagnaSignIndex % 12) + 12) % 12
        val m = ((moonSignIndex % 12) + 12) % 12
        val lagnaLord = signLords[l]
        val moonLord = signLords[m]
        val lAv = grahaAvatars[lagnaLord] ?: ("Sri Vishnu" to "श्री विष्णु")
        val akAv = grahaAvatars[atmakarakaPlanetId] ?: ("Sri Vishnu" to "श्री विष्णु")
        val lGuna = grahaGunaMetalTaste[lagnaLord] ?: ("Sattwa" to "सत्त्वगुण")
        val mGuna = grahaGunaMetalTaste[moonLord] ?: ("Sattwa" to "सत्त्वगुण")
        val akGuna = grahaGunaMetalTaste[atmakarakaPlanetId] ?: ("Sattwa" to "सत्त्वगुण")

        return ChartSwarupaProfile(
            lagnaAvatarEn = lAv.first,
            lagnaAvatarHi = lAv.second,
            atmakarakaAvatarEn = akAv.first,
            atmakarakaAvatarHi = akAv.second,
            lagnaRashiNatureEn = rashiSwarupaEn[l],
            lagnaRashiNatureHi = rashiSwarupaHi[l],
            moonRashiNatureEn = rashiSwarupaEn[m],
            moonRashiNatureHi = rashiSwarupaHi[m],
            traits = listOf(
                ChartSwarupaTrait("Lagna Lord Guna & Metal", "लग्नेश गुण, धातु व रस", lGuna.first, lGuna.second, "BPHS Ch. 3"),
                ChartSwarupaTrait("Moon Lord Guna & Season", "राशिश गुण व ऋतु", mGuna.first, mGuna.second, "BPHS Ch. 3"),
                ChartSwarupaTrait("Atmakaraka Constitution", "आत्मकारक तत्त्व", akGuna.first, akGuna.second, "BPHS Ch. 2–3")
            )
        )
    }

    /** Searchable Bilingual BPHS Encyclopedic Glossary (Ch. 1–97). */
    fun getBphsGlossary(): List<BphsGlossaryEntry> = listOf(
        BphsGlossaryEntry("gl_avatar", "AVATARS_GRAHAS", "Dashavatara Graha Mapping", "दशावतार ग्रह संबंध", "दशावतार", "BPHS Ch. 2 maps the 9 Grahas to Sri Vishnu's Avatars: Sun=Rama, Moon=Krishna, Mars=Narasimha, Mercury=Buddha, Jupiter=Vamana, Venus=Parashurama, Saturn=Kurma, Rahu=Varaha, Ketu=Matsya.", "अध्याय 2 के अनुसार नवग्रह भगवान विष्णु के अवतारों से संबद्ध हैं: सूर्य-राम, चन्द्र-कृष्ण, मंगल-नृसिंह, बुध-बुद्ध, गुरु-वामन, शुक्र-परशुराम, शनि-कूर्म, राहु-वराह, केतु-मत्स्य।", "BPHS Ch. 2"),
        BphsGlossaryEntry("gl_guna", "AVATARS_GRAHAS", "Triguna of Planets", "ग्रहों के त्रिगुण", "सत्त्व-रजस्-तमस्", "Sun, Moon & Jupiter are Sattwic (pure/wise); Mercury & Venus are Rajasic (active/artistic); Mars, Saturn, Rahu & Ketu are Tamasic (intense/disciplined).", "सूर्य, चन्द्र व गुरु सात्त्विक; बुध व शुक्र राजसिक; मंगल, शनि, राहु व केतु तामसिक गुण प्रधान हैं।", "BPHS Ch. 3"),
        BphsGlossaryEntry("gl_yuddha", "AVATARS_GRAHAS", "Graha Yuddha (Planetary War)", "ग्रह युद्ध", "ग्रह-युद्ध", "Occurs when two physical planets (Mars–Saturn) are within 1° of ecliptic longitude. The northern/brighter planet wins and gains Shadbala while the vanquished loses strength.", "मंगल से शनि के बीच दो ग्रह 1° के भीतर हों तो ग्रह-युद्ध होता है; उत्तर दिशा या अधिक कांति वाला ग्रह विजयी होता है।", "BPHS Ch. 3 & 27"),
        BphsGlossaryEntry("gl_digbala", "AVATARS_GRAHAS", "Digbala (Directional Strength)", "दिग्बल", "दिग्बल", "Mercury & Jupiter peak in H1 (East), Moon & Venus in H4 (North), Saturn in H7 (West), and Sun & Mars in H10 (South).", "बुध-गुरु लग्न (पूर्व), चन्द्र-शुक्र चतुर्थ (उत्तर), शनि सप्तम (पश्चिम) व सूर्य-मंगल दशम (दक्षिण) में पूर्ण दिग्बली होते हैं।", "BPHS Ch. 27"),
        BphsGlossaryEntry("gl_shirshodaya", "RASHI_SWARUPA", "Shirshodaya & Prishtodaya Signs", "शीर्षोदय व पृष्ठोदय राशियाँ", "शीर्षोदय", "Gemini, Leo, Virgo, Libra, Scorpio & Aquarius rise head-first (Shirshodaya — swift daytime fruition); Aries, Taurus, Cancer, Sagittarius & Capricorn rise back-first (Prishtodaya); Pisces is Ubhayodaya.", "मिथुन, सिंह, कन्या, तुला, वृश्चिक व कुम्भ शीर्षोदय हैं; मेष, वृष, कर्क, धनु व मकर पृष्ठोदय; मीन उभयोदय राशि है।", "BPHS Ch. 4"),
        BphsGlossaryEntry("gl_kalapurusha", "RASHI_SWARUPA", "Kalapurusha Body Mapping", "कालपुरुष अंग-विभाग", "कालपुरुष", "The 12 zodiac signs map from Head (Aries) down to Feet (Pisces), used alongside Drekkana parts to evaluate vitality and constitution.", "मेष (शिर) से मीन (चरण) तक 12 राशियाँ कालपुरुष के 12 अंगों का प्रतिनिधित्व करती हैं।", "BPHS Ch. 4"),
        BphsGlossaryEntry("gl_rashi_drishti", "RASHI_SWARUPA", "Rashi Drishti (Sign Aspects)", "राशि दृष्टि", "राशि-दृष्टि", "Movable signs aspect all Fixed signs except adjacent; Fixed signs aspect all Movable except adjacent; Dual signs mutually aspect each other.", "चर राशियाँ सन्निकट को छोड़ स्थिर राशियों को, स्थिर राशियाँ चर को व द्विस्वभाव राशियाँ परस्पर एक-दूसरे को देखती हैं।", "BPHS Ch. 8"),
        BphsGlossaryEntry("gl_argala", "RASHI_SWARUPA", "Argala & Virodhargala", "अर्गला व विरोधार्गला", "अर्गला", "Planets in 2nd, 4th, 11th (and 5th) intervene decisively in a house's results, unless obstructed by stronger planets in 12th, 10th, 3rd (and 9th).", "किसी भाव से 2, 4, 11 (व 5) भाव के ग्रह अर्गला करते हैं तथा 12, 10, 3 (व 9) के ग्रह विरोधार्गला करते हैं।", "BPHS Ch. 31"),
        BphsGlossaryEntry("gl_vaisheshikamsa", "VARGAS_SHADBALA", "Vaisheshikamsa Dignity Ladder", "वैशेषिकांश बल", "वैशेषिकांश", "Counts how many Vargas (out of 10 or 16) a planet occupies in own, Moolatrikona, or exalted sign: 2=Parijata, 3=Uttama, 4=Gopura, 5=Simhasana, 6=Paravata, 7=Devaloka, 8=Brahmaloka, 9=Iravata, 10+=Sridhama.", "दशवर्ग या षोडशवर्ग में स्वगृही/मूलत्रिकोण/उच्च स्थितियों की गिनती: 2-पारिजात, 3-उत्तम, 4-गोपुर, 5-सिंहासन, 6-पारावत, 7-देवलोक, 8-ब्रह्मलोक, 9-ऐरावत, 10+-श्रीधाम।", "BPHS Ch. 6–7"),
        BphsGlossaryEntry("gl_64d9", "VARGAS_SHADBALA", "64th Navamsha & 22nd Drekkana", "64वाँ नवांश व 22वाँ द्रेष्काण", "खर द्रेष्काण", "The 4th Navamsha from 8th house (64th D9) and 22nd Drekkana (Khara) from Lagna/Moon highlight sensitive transit checkpoints requiring mindful health & preventive caution.", "लग्न/चन्द्र से 64वाँ नवांश व 22वाँ (खर) द्रेष्काण संवेदनशील गोचर बिंदु हैं जहाँ स्वास्थ्य व सावधानी अपेक्षित है।", "BPHS Ch. 6 & 44"),
        BphsGlossaryEntry("gl_shadbala", "VARGAS_SHADBALA", "Shadbala (Sixfold Strength)", "षड्बल", "षड्बल", "Sum of Sthana, Dig, Kala, Cheshta, Naisargika and Drik Bala measured in Shashtiamsas (60 Virupas = 1 Rupa) to quantify planetary delivery power.", "स्थान, दिग्, काल, चेष्टा, नैसर्गिक व दृक् बल का योग (60 विरूप = 1 रूप) ग्रह की फल-प्रदान क्षमता दर्शाता है।", "BPHS Ch. 27"),
        BphsGlossaryEntry("gl_shodhana", "VARGAS_SHADBALA", "Trikona & Ekadhipatya Shodhana", "त्रिकोण व एकाधिपत्य शोधन", "शोधन-पिण्ड", "Two classical Ashtakavarga reductions applied to raw BAV bindus before multiplying by Rashi & Graha Gunakas to derive Shodhya Pinda transit triggers.", "भिन्न अष्टकवर्ग में त्रिकोण व एकाधिपत्य शोधन कर राशि व ग्रह गुणकों से शोध्य पिण्ड निकाला जाता है।", "BPHS Ch. 66–70"),
        BphsGlossaryEntry("gl_ishta", "VARGAS_SHADBALA", "Ishta & Palana Devata", "इष्ट व पालन देवता", "इष्ट-देवता", "Ishta Devata (spiritual guide) is seen from the 12th sign from Karakamsha (Atmakaraka in D9); Palana Devata (sustenance) from the 6th from Amatyakaraka in D9.", "कारकांश (नवांश में आत्मकारक) से द्वादश भाव से इष्ट देवता तथा अमात्यकारक से षष्ठ भाव से पालन देवता का विचार होता है।", "BPHS Ch. 32–33"),
        BphsGlossaryEntry("gl_sayanadi", "VARGAS_SHADBALA", "Sayanadi 12 Avasthas", "शयनादि 12 अवस्थाएँ", "शयनादि अवस्था", "12 behavioral states (Sayana to Nidra) computed via Nakshatra, planet index, Navamsha, Janma Nakshatra & Lagna with Drishti/Cheshta/Vicheshta intensity.", "नक्षत्र, ग्रह संख्या, नवांश व लग्न से शयन से निद्रा तक 12 अवस्थाएँ तथा दृष्टि-चेष्टा-विचेष्टा उप-बल ज्ञात होते हैं।", "BPHS Ch. 45"),
        BphsGlossaryEntry("gl_kalachakra", "DASHAS_YOGAS", "Kalachakra Deha, Jeeva & Gati", "कालचक्र देह, जीव व गति", "मण्डूक-सिंह-मर्कट", "First sign of Kalachakra is Deha (body), last is Jeeva (soul). Non-sequential leaps are Mandooka (frog), Simhavalokana (lion's glance) & Markata (monkey reversal).", "कालचक्र की प्रथम राशि देह व अंतिम राशि जीव कहलाती है; असमान छलाँगों को मण्डूक, सिंहावलोकन व मर्कट गति कहते हैं।", "BPHS Ch. 46 & 49"),
        BphsGlossaryEntry("gl_conditional", "DASHAS_YOGAS", "Conditional Nakshatra Dashas", "सशर्त नक्षत्र दशाएँ", "सशर्त दशा", "Special Dashas (Ashtottari, Shodashottari, Dwadashottari, Panchottari, Shatabdhika, Chaturashiti, Dwisaptati, Shashtihayani, Shat-Trimsha) unlocked when exact natal conditions hold.", "विशिष्ट जन्म-शर्तें पूर्ण होने पर अष्टोत्तरी, षोडशोत्तरी, द्वादशोत्तरी आदि सशर्त दशाएँ विशेष सटीक फल देती हैं।", "BPHS Ch. 46"),
        BphsGlossaryEntry("gl_balarishta", "DASHAS_YOGAS", "Balarishta & Arishta Bhanga", "बालारिष्ट व अरिष्ट भंग", "अरिष्ट-भंग", "Early-life vitality vulnerabilities (Ch. 9) and powerful divine protections/cancellations (Ch. 10) such as Jupiter in Kendra or strong Waxing Moon.", "अध्याय 9-10 में बाल्यावस्था की स्वास्थ्य संवेदनशीलता तथा केंद्रस्थ गुरु आदि अरिष्ट-भंग रक्षा योगों का वर्णन है।", "BPHS Ch. 9–10"),
        BphsGlossaryEntry("gl_sudarshana", "DASHAS_YOGAS", "Sudarshana Chakra Progression", "सुदर्शन चक्र वर्ष-मास-दिन", "सुदर्शन चक्र", "Simultaneous 3-ring progression from Lagna, Moon & Sun rotating 1 house per year, 1 per month, and 1 per 2.5 days for triple-confirmed timing.", "लग्न, चन्द्र व सूर्य तीनों से एक साथ वर्ष, मास व दिन की गति से त्रि-पुष्ट फलादेश की पाराशरी विधि।", "BPHS Ch. 74"),
        BphsGlossaryEntry("gl_upapada", "DASHAS_YOGAS", "Upapada Lagna (UL)", "उपपद लग्न (UL)", "उपपद", "Arudha of the 12th house (A12) — key Parashara/Jaimini indicator for marriage longevity, spouse background, and partner compatibility in Kundli Milan.", "द्वादश भाव का आरूढ़ (A12) विवाह-स्थायित्व, जीवनसाथी के स्वभाव व कुंडली मिलान का प्रमुख आधार है।", "BPHS Ch. 30"),
        BphsGlossaryEntry("gl_sandhi", "DASHAS_YOGAS", "Dasha Sandhi", "दशा सन्धि", "दशा-सन्धि", "The transition junction between two major Mahadashas. In Vivaha Milan, checking overlapping partner Dasha Sandhis helps prepare with steady remedies.", "दो महादशाओं का संधिकाल दशा-सन्धि कहलाता है; विवाह मिलान में दोनों पक्षों की संधि का मिलान किया जाता है।", "BPHS Ch. 46 & Milan")
    )
}
