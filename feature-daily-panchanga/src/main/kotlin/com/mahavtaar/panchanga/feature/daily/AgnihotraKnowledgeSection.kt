package com.mahavtaar.panchanga.feature.daily

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mahavtaar.panchanga.domain.model.AgnihotraKnowledgeCatalog
import com.mahavtaar.panchanga.domain.model.AgnihotraKnowledgeCategory
import com.mahavtaar.panchanga.domain.model.AgnihotraKnowledgeSection
import com.mahavtaar.panchanga.domain.model.AgnihotraReferenceLink
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.ui.components.PanchangaCard
import com.mahavtaar.panchanga.ui.components.StatusPill
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors

/**
 * Interactive 4-item Samagri Preparation Checklist.
 * Reusable on both the Live Ritual tab (compact/collapsible) and the Knowledge tab.
 */
@Composable
internal fun AgnihotraSamagriChecklistCard(
    checkedIds: Set<String>,
    isHi: Boolean,
    initiallyExpanded: Boolean,
    onToggleItem: (String) -> Unit,
    onResetChecklist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vedic = LocalVedicColors.current
    var expanded by remember(initiallyExpanded) { mutableStateOf(initiallyExpanded) }
    val total = AgnihotraKnowledgeCatalog.samagriItems.size
    val readyCount = checkedIds.size
    val allReady = readyCount == total

    PanchangaCard(
        modifier = modifier.testTag("agnihotra_samagri_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background((if (allReady) vedic.auspicious else vedic.petalSaffron).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (allReady) Icons.Rounded.CheckCircle else Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = if (allReady) vedic.auspicious else vedic.petalSaffron,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHi) "अग्निहोत्र आवश्यक सामग्री" else "Required Agnihotra Samagri",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isHi) {
                        "सूर्योदय / सूर्यास्त से पूर्व 4 मूल वस्तुएँ तैयार रखें"
                    } else {
                        "Prepare these 4 essential items before exact sunrise / sunset"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                label = if (isHi) "$readyCount/$total तैयार" else "$readyCount/$total Ready",
                textColor = if (allReady) vedic.auspicious else MaterialTheme.colorScheme.primary,
                containerColor = if (allReady) vedic.auspiciousContainer else MaterialTheme.colorScheme.primaryContainer
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AgnihotraKnowledgeCatalog.samagriItems.forEach { item ->
                    val checked = item.id in checkedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleItem(item.id) }
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                            .testTag("agnihotra_samagri_item_${item.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleItem(item.id) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHi) item.titleHi else item.titleEn,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (checked) vedic.auspicious else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isHi) item.detailHi else item.detailEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (readyCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onResetChecklist) {
                            Text(if (isHi) "चेकलिस्ट रीसेट करें" else "Reset Checklist")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Highlighted Caution Card: When NOT to perform Agnihotra.
 */
@Composable
internal fun AgnihotraPrecautionCard(
    isHi: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val vedic = LocalVedicColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = vedic.cautionContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.2.dp, vedic.caution.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("agnihotra_precaution_card")
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = vedic.caution,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (isHi) AgnihotraKnowledgeCatalog.precautionTitleHi else AgnihotraKnowledgeCatalog.precautionTitleEn,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = vedic.caution
                )
            }
            Text(
                text = if (isHi) AgnihotraKnowledgeCatalog.precautionIntroHi else AgnihotraKnowledgeCatalog.precautionIntroEn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            val bullets = if (isHi) AgnihotraKnowledgeCatalog.precautionBulletsHi else AgnihotraKnowledgeCatalog.precautionBulletsEn
            bullets.forEach { bullet ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = vedic.caution
                    )
                    Text(
                        text = bullet,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * Full Knowledge & Science Tab emitted directly into the Agnihotra LazyColumn.
 */
internal fun LazyListScope.agnihotraKnowledgeTabContent(
    selectedCategory: AgnihotraKnowledgeCategory,
    searchQuery: String,
    checkedSamagriIds: Set<String>,
    speakingKnowledgeId: String?,
    lang: AppLanguage,
    onSelectCategory: (AgnihotraKnowledgeCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSamagri: (String) -> Unit,
    onResetSamagri: () -> Unit,
    onToggleSpeak: (id: String, text: String, lang: AppLanguage) -> Unit
) {
    val isHi = lang == AppLanguage.HINDI
    val trimmedQuery = searchQuery.trim()
    val filteredSections = AgnihotraKnowledgeCatalog.filterSections(selectedCategory, searchQuery)
    val showBasicsCards = (selectedCategory == AgnihotraKnowledgeCategory.ALL ||
        selectedCategory == AgnihotraKnowledgeCategory.BASICS) && (
        trimmedQuery.isEmpty() ||
            matchesBasicsQuery(trimmedQuery)
        )

    // In-tab Search & Category Filter Bar
    item(key = "knowledge_search_and_filters") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (isHi) "हटाएँ" else "Clear"
                            )
                        }
                    }
                },
                placeholder = {
                    Text(
                        text = if (isHi) {
                            "खोजें: तांबा, मिट्टी pH, ओज़ोन, भोपाल, सामग्री, लाभ..."
                        } else {
                            "Search: copper, soil pH, ozone, Bhopal, samagri, benefits..."
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agnihotra_knowledge_search_field")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AgnihotraKnowledgeCategory.entries.forEach { cat ->
                    val selected = cat == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(cat) },
                        label = {
                            Text(
                                text = if (isHi) cat.titleHi else cat.titleEn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("agnihotra_cat_${cat.key}")
                    )
                }
            }
        }
    }

    if (showBasicsCards) {
        item(key = "knowledge_overview_card") {
            AgnihotraOverviewAndDimensionsCard(
                lang = lang,
                isSpeaking = speakingKnowledgeId == "overview",
                onToggleSpeak = {
                    val speech = if (isHi) {
                        "अग्निहोत्र क्या है। ${AgnihotraKnowledgeCatalog.overviewHi} ${AgnihotraKnowledgeCatalog.dimensionsIntroHi}"
                    } else {
                        "What is Agnihotra. ${AgnihotraKnowledgeCatalog.overviewEn} ${AgnihotraKnowledgeCatalog.dimensionsIntroEn}"
                    }
                    onToggleSpeak("overview", speech, lang)
                }
            )
        }

        item(key = "knowledge_samagri_card") {
            AgnihotraSamagriChecklistCard(
                checkedIds = checkedSamagriIds,
                isHi = isHi,
                initiallyExpanded = true,
                onToggleItem = onToggleSamagri,
                onResetChecklist = onResetSamagri
            )
        }

        item(key = "knowledge_benefits_card") {
            AgnihotraBenefitsCard(
                lang = lang,
                isSpeaking = speakingKnowledgeId == "benefits",
                onToggleSpeak = {
                    val points = if (isHi) AgnihotraKnowledgeCatalog.allTwelveBenefitsHi else AgnihotraKnowledgeCatalog.allTwelveBenefitsEn
                    val prefix = if (isHi) "अग्निहोत्र से प्रमुख लाभ। " else "Key benefits of Agnihotra. "
                    onToggleSpeak("benefits", prefix + points.joinToString(if (isHi) "। " else ". "), lang)
                }
            )
        }

        item(key = "knowledge_precaution_card") {
            AgnihotraPrecautionCard(isHi = isHi)
        }
    }

    items(items = filteredSections, key = { "knowledge_sec_${it.id}" }) { section ->
        AgnihotraScienceStudyCard(
            section = section,
            lang = lang,
            initiallyExpanded = trimmedQuery.isNotEmpty() || selectedCategory != AgnihotraKnowledgeCategory.ALL || section.id == "air_pollution" || section.id == "soil_agriculture",
            isSpeaking = speakingKnowledgeId == section.id,
            onToggleSpeak = {
                onToggleSpeak(section.id, section.buildSpeechText(lang), lang)
            }
        )
    }

    if (!showBasicsCards && filteredSections.isEmpty()) {
        item(key = "knowledge_empty_state") {
            PanchangaCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = if (isHi) "इस खोज से जुड़ा कोई विषय नहीं मिला" else "No matching Agnihotra topics found",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = {
                        onSearchQueryChange("")
                        onSelectCategory(AgnihotraKnowledgeCategory.ALL)
                    }) {
                        Text(if (isHi) "सभी विषय दिखाएँ" else "Show All Topics")
                    }
                }
            }
        }
    }

    // Official References & Further Reading (shown whenever All/Basics or no search filter)
    if (trimmedQuery.isEmpty() || trimmedQuery.contains("http") || trimmedQuery.contains("org") || trimmedQuery.contains("homa") || trimmedQuery.contains("link") || trimmedQuery.contains("संदर्भ")) {
        item(key = "knowledge_references_card") {
            AgnihotraReferenceLinksCard(isHi = isHi)
        }
    }
}

private fun matchesBasicsQuery(queryLower: String): Boolean {
    val q = queryLower.lowercase()
    val keywords = listOf(
        "अग्निहोत्र", "क्या है", "सामग्री", "घी", "कंडे", "चावल", "कुंड", "आयाम", "लाभ", "कब न", "बुखार", "रक्तस्राव",
        "what is", "samagri", "ghee", "rice", "dung", "dimension", "benefit", "precaution", "fever", "bleeding", "bio-energy", "psychotherapy", "climate"
    )
    return keywords.any { it.contains(q) || q.contains(it) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgnihotraOverviewAndDimensionsCard(
    lang: AppLanguage,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit
) {
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    val disciplines = if (isHi) AgnihotraKnowledgeCatalog.disciplinesHi else AgnihotraKnowledgeCatalog.disciplinesEn

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, vedic.petalSaffron.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("agnihotra_overview_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            vedic.petalSaffron.copy(alpha = 0.11f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = vedic.petalSaffron,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = if (isHi) "अग्निहोत्र क्या है?" else "What is Agnihotra?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                KnowledgeListenButton(
                    isHi = isHi,
                    isSpeaking = isSpeaking,
                    onClick = onToggleSpeak,
                    testTag = "agnihotra_listen_overview"
                )
            }

            Text(
                text = if (isHi) AgnihotraKnowledgeCatalog.overviewHi else AgnihotraKnowledgeCatalog.overviewEn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // 7 Ancient Vedic Science Disciplines
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                disciplines.forEach { d ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = vedic.petalSaffron.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, vedic.petalSaffron.copy(alpha = 0.3f))
                    ) {
                        Text(
                            text = d,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 6 Dimensions / कार्यक्षेत्र
            Text(
                text = if (isHi) "अग्निहोत्र के 6 आयाम / कार्यक्षेत्र" else "6 Dimensions of Agnihotra",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = if (isHi) AgnihotraKnowledgeCatalog.dimensionsIntroHi else AgnihotraKnowledgeCatalog.dimensionsIntroEn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AgnihotraKnowledgeCatalog.dimensions.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { dim ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = dim.number.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        Text(
                                            text = if (isHi) dim.titleHi else dim.titleEn,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = if (isHi) dim.subtitleHi else dim.subtitleEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgnihotraBenefitsCard(
    lang: AppLanguage,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit
) {
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    val groupAccents = listOf(MaterialTheme.colorScheme.primary, vedic.auspicious, vedic.petalSaffron)

    PanchangaCard(
        modifier = Modifier.testTag("agnihotra_benefits_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHi) "अग्निहोत्र से 12 प्रमुख लाभ" else "12 Key Benefits of Agnihotra",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isHi) "शारीरिक, मानसिक, आध्यात्मिक एवं पर्यावरणीय लाभ" else "Physical, mental, spiritual & atmospheric benefits",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            KnowledgeListenButton(
                isHi = isHi,
                isSpeaking = isSpeaking,
                onClick = onToggleSpeak,
                testTag = "agnihotra_listen_benefits"
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AgnihotraKnowledgeCatalog.benefitGroups.forEachIndexed { idx, group ->
                val accent = groupAccents[idx % groupAccents.size]
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = if (isHi) group.titleHi else group.titleEn,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                        val pts = if (isHi) group.pointsHi else group.pointsEn
                        pts.forEach { pt ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(14.dp)
                                )
                                Text(
                                    text = pt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgnihotraScienceStudyCard(
    section: AgnihotraKnowledgeSection,
    lang: AppLanguage,
    initiallyExpanded: Boolean,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit
) {
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    val context = LocalContext.current
    var expanded by remember(section.id, initiallyExpanded) { mutableStateOf(initiallyExpanded) }

    val accent = when (section.category) {
        AgnihotraKnowledgeCategory.AIR_WATER -> MaterialTheme.colorScheme.primary
        AgnihotraKnowledgeCategory.SOIL_BIO -> vedic.auspicious
        AgnihotraKnowledgeCategory.HUMAN_COPPER -> vedic.petalSaffron
        AgnihotraKnowledgeCategory.CASE_STUDIES -> vedic.petalPlum
        else -> MaterialTheme.colorScheme.secondary
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (expanded) accent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("agnihotra_study_card_${section.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = section.localizedTitle(lang),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = section.localizedSubtitle(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = accent,
                        fontWeight = FontWeight.Medium
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Key Metric Highlights Row
            if (section.metrics.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    section.metrics.forEach { metric ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accent.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = metric.value,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accent
                                )
                                Text(
                                    text = if (isHi) metric.labelHi else metric.labelEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = section.localizedSummary(lang),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    section.localizedBullets(lang).forEach { bullet ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = bullet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Embedded Ratnagiri Soil pH Data Table for soil_agriculture section
                    if (section.id == "soil_agriculture") {
                        RatnagiriSoilPhTable(isHi = isHi)
                    }

                    // Featured Bhopal 1984 Poetic Quote Card
                    section.quoteText?.let { quote ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = vedic.petalSaffron.copy(alpha = 0.10f),
                            border = BorderStroke(1.2.dp, vedic.petalSaffron.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("agnihotra_bhopal_poem_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "“$quote”",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val attr = if (isHi) section.quoteAttributionHi else section.quoteAttributionEn
                                if (!attr.isNullOrBlank()) {
                                    Text(
                                        text = "— $attr",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = vedic.petalSaffron
                                    )
                                }
                            }
                        }
                    }

                    // Action Row: Read Aloud + Source Link (if any)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KnowledgeListenButton(
                            isHi = isHi,
                            isSpeaking = isSpeaking,
                            onClick = onToggleSpeak,
                            testTag = "agnihotra_listen_${section.id}"
                        )
                        val url = section.sourceUrl
                        if (!url.isNullOrBlank()) {
                            TextButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(section.sourceLabel ?: if (isHi) "शोध स्रोत" else "Source")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RatnagiriSoilPhTable(isHi: Boolean) {
    val vedic = LocalVedicColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("agnihotra_soil_ph_table")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isHi) {
                    "मिट्टी pH तुलनात्मक तालिका (रत्नागिरि कॉलेज · IJSE शोध)"
                } else {
                    "Soil pH Comparison Table (Ratnagiri College · IJSE)"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isHi) "उपचार (Type)" else "Treatment Type",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "pH",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            AgnihotraKnowledgeCatalog.soilPhTableRows.forEach { row ->
                val barColor = if (row.isOptimal) vedic.auspicious else vedic.caution
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHi) row.treatmentHi else row.treatmentEn,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (row.isOptimal) FontWeight.Bold else FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isHi) row.noteHi else row.noteEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (row.isOptimal) vedic.auspicious else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = "%.2f".format(row.phValue),
                            textColor = barColor,
                            containerColor = barColor.copy(alpha = 0.16f)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (row.phValue / 14f).coerceIn(0f, 1f) },
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun AgnihotraReferenceLinksCard(isHi: Boolean) {
    val context = LocalContext.current
    PanchangaCard(
        modifier = Modifier.testTag("agnihotra_references_card")
    ) {
        Text(
            text = if (isHi) "अधिक जानकारी व आधिकारिक संदर्भ" else "Official References & Further Reading",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (isHi) "विस्तृत शोध पत्र व होमा थेरेपी संसाधन खोलने के लिए टैप करें" else "Tap any verified resource to open in browser or mail",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AgnihotraKnowledgeCatalog.referenceLinks.forEach { link: AgnihotraReferenceLink ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.uri)))
                            }
                        }
                        .testTag("agnihotra_ref_${link.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (link.isEmail) Icons.Rounded.Email else Icons.Rounded.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = link.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isHi) link.subtitleHi else link.subtitleEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KnowledgeListenButton(
    isHi: Boolean,
    isSpeaking: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier
            .heightIn(min = 40.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isSpeaking) {
                if (isHi) "रोकें" else "Stop"
            } else {
                if (isHi) "सुनें" else "Listen"
            },
            style = MaterialTheme.typography.labelMedium
        )
    }
}
