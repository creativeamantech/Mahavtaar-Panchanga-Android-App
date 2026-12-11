package com.mahavtaar.panchanga.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.AppToolAccent
import com.mahavtaar.panchanga.domain.model.AppToolCatalog
import com.mahavtaar.panchanga.domain.model.AppToolDefinition
import com.mahavtaar.panchanga.domain.model.GlobalSearchDomain
import com.mahavtaar.panchanga.domain.model.GlobalSearchResult
import com.mahavtaar.panchanga.domain.model.VedicAlertEventType
import com.mahavtaar.panchanga.ui.access.LocalAccessPolicy
import com.mahavtaar.panchanga.ui.localization.LocalAppLanguage
import com.mahavtaar.panchanga.ui.theme.AstronomyMonoFont
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GlobalSearchSheet(
    onDismiss: () -> Unit,
    onNavigateToTool: (String) -> Unit,
    onOpenAlertRule: (VedicAlertEventType) -> Unit,
    viewModel: GlobalSearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val policy = LocalAccessPolicy.current
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        viewModel.onOpened()
        runCatching { focusRequester.requestFocus() }
    }

    val results = remember(
        state.query,
        state.selectedDomain,
        policy,
        state.preferences,
        state.rules,
        state.audioSettings,
        state.snapshot,
        state.dailyHoras,
        state.liveSwara,
        state.nowMs
    ) {
        GlobalSearchIndexBuilder.buildResults(
            query = state.query,
            domain = state.selectedDomain,
            policy = policy,
            preferences = state.preferences,
            rules = state.rules,
            audioSettings = state.audioSettings,
            snapshot = state.snapshot,
            dailyHoras = state.dailyHoras,
            liveSwara = state.liveSwara,
            nowMs = state.nowMs
        )
    }

    val visibleTools = remember(policy) { AppToolCatalog.visibleTools(policy) }
    val pinnedTools = remember(visibleTools, state.preferences.pinnedHomeModules) {
        state.preferences.pinnedHomeModules.mapNotNull { id -> visibleTools.firstOrNull { it.id == id } }
    }
    val recentTools = remember(visibleTools, state.recentToolIds) {
        state.recentToolIds.mapNotNull { id -> visibleTools.firstOrNull { it.id == id } }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .padding(top = 14.dp)
                .testTag("global_search_sheet")
        ) {
            // Search input header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::setQuery,
                    placeholder = {
                        Text(
                            if (isHi) "टूल्स, समय, अलर्ट या सेटिंग खोजें..."
                            else "Search tools, timings, alerts, settings..."
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = if (state.query.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { viewModel.setQuery("") },
                                modifier = Modifier.testTag("global_search_clear")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = if (isHi) "साफ़ करें" else "Clear")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .testTag("global_search_input")
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("global_search_close")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = if (isHi) "बंद करें" else "Close search")
                }
            }

            Spacer(Modifier.height(10.dp))

            // Domain filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(GlobalSearchDomain.entries, key = { it.name }) { domain ->
                    FilterChip(
                        selected = state.selectedDomain == domain,
                        onClick = { viewModel.selectDomain(domain) },
                        label = { Text(if (isHi) domain.labelHi else domain.labelEn) },
                        modifier = Modifier.testTag("global_search_domain_${domain.name.lowercase()}")
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("global_search_results_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.query.isBlank()) {
                    // Quick suggestions
                    item(key = "suggestions") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (isHi) "त्वरित खोज" else "Quick Suggestions",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            val suggestions = if (isHi) {
                                listOf("राहु काल", "अग्निहोत्र", "स्वर CSV", "एकादशी", "क्वाइट आवर्स", "कुंडली")
                            } else {
                                listOf("Rahu Kala", "Agnihotra", "Swara CSV", "Ekadashi", "Quiet Hours", "Kundli")
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                suggestions.forEach { term ->
                                    AssistChip(
                                        onClick = { viewModel.setQuery(term) },
                                        label = { Text(term) },
                                        modifier = Modifier.testTag("global_search_suggestion_${term.lowercase().replace(' ', '_')}")
                                    )
                                }
                            }
                        }
                    }

                    // Pinned Favorites
                    if (pinnedTools.isNotEmpty()) {
                        item(key = "pinned_header") {
                            Text(
                                text = if (isHi) "पिन किए गए टूल्स" else "Pinned Favorites",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(pinnedTools, key = { "pin_${it.id}" }) { tool ->
                            ToolSearchRow(
                                tool = tool,
                                isPinned = true,
                                lang = lang,
                                onTogglePin = { viewModel.togglePinTool(tool.id) },
                                onClick = {
                                    viewModel.recordRecent(tool.id)
                                    onDismiss()
                                    onNavigateToTool(tool.id)
                                }
                            )
                        }
                    }

                    // Recent Jumps
                    if (recentTools.isNotEmpty()) {
                        item(key = "recent_header") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isHi) "हाल ही में खोले गए" else "Recent",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        items(recentTools, key = { "recent_${it.id}" }) { tool ->
                            ToolSearchRow(
                                tool = tool,
                                isPinned = tool.id in state.preferences.pinnedHomeModules,
                                lang = lang,
                                onTogglePin = { viewModel.togglePinTool(tool.id) },
                                onClick = {
                                    viewModel.recordRecent(tool.id)
                                    onDismiss()
                                    onNavigateToTool(tool.id)
                                }
                            )
                        }
                    }
                } else if (results.isEmpty()) {
                    item(key = "empty") {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = if (isHi) {
                                        "\"${state.query}\" के लिए कोई परिणाम नहीं मिला।"
                                    } else {
                                        "No tools, timings, alerts, or settings match \"${state.query}\"."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(results, key = { it.stableKey }) { result ->
                        when (result) {
                            is GlobalSearchResult.ToolResult -> ToolSearchRow(
                                tool = result.tool,
                                isPinned = result.isPinned,
                                lang = lang,
                                onTogglePin = { viewModel.togglePinTool(result.tool.id) },
                                onClick = {
                                    viewModel.recordRecent(result.tool.id)
                                    onDismiss()
                                    onNavigateToTool(result.tool.id)
                                }
                            )
                            is GlobalSearchResult.LiveTimingResult -> TimingSearchRow(
                                item = result,
                                isHi = isHi,
                                onClick = {
                                    onDismiss()
                                    onNavigateToTool(result.targetToolId)
                                }
                            )
                            is GlobalSearchResult.AlertRuleResult -> AlertSearchRow(
                                item = result,
                                isHi = isHi,
                                onToggle = { enabled ->
                                    viewModel.toggleAlertRule(result.rule.eventType, enabled)
                                },
                                onOpenEditor = {
                                    onDismiss()
                                    onOpenAlertRule(result.rule.eventType)
                                }
                            )
                            is GlobalSearchResult.SettingActionResult -> SettingSearchRow(
                                item = result,
                                isHi = isHi,
                                onClick = {
                                    onDismiss()
                                    onNavigateToTool(result.targetToolId)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolSearchRow(
    tool: AppToolDefinition,
    isPinned: Boolean,
    lang: AppLanguage,
    onTogglePin: () -> Unit,
    onClick: () -> Unit
) {
    val accent = accentColorFor(tool.accent)
    val isHi = lang == AppLanguage.HINDI
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("search_result_tool_${tool.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = toolIconFor(tool.id),
                    contentDescription = tool.title(lang),
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tool.title(lang),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${if (isHi) tool.category.shortHi else tool.category.shortEn} · ${tool.subtitle(lang)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (tool.isPinnable) {
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("search_pin_${tool.id}")
                ) {
                    Icon(
                        imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (isPinned) {
                            if (isHi) "पिन हटाएँ" else "Unpin"
                        } else {
                            if (isHi) "पिन करें" else "Pin"
                        },
                        tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TimingSearchRow(
    item: GlobalSearchResult.LiveTimingResult,
    isHi: Boolean,
    onClick: () -> Unit
) {
    val vedic = LocalVedicColors.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (item.isActiveNow) vedic.auspicious.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("search_result_timing_${item.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (item.isActiveNow) vedic.auspiciousContainer else MaterialTheme.colorScheme.secondaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = if (item.isActiveNow) vedic.auspicious else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isHi) item.titleHi else item.titleEn,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.isActiveNow) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = vedic.auspiciousContainer
                        ) {
                            Text(
                                text = if (isHi) "अभी" else "NOW",
                                style = MaterialTheme.typography.labelSmall,
                                color = vedic.auspicious,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = if (isHi) item.timeRangeHi else item.timeRangeEn,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = AstronomyMonoFont,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isHi) item.detailHi else item.detailEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AlertSearchRow(
    item: GlobalSearchResult.AlertRuleResult,
    isHi: Boolean,
    onToggle: (Boolean) -> Unit,
    onOpenEditor: () -> Unit
) {
    val type = item.rule.eventType
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpenEditor)
            .testTag("search_result_alert_${type.name}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHi) type.titleHi else type.titleEn,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isHi) type.descriptionHi else type.descriptionEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = item.rule.isEnabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("search_alert_toggle_${type.name}")
            )
        }
    }
}

@Composable
private fun SettingSearchRow(
    item: GlobalSearchResult.SettingActionResult,
    isHi: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("search_result_setting_${item.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHi) item.titleHi else item.titleEn,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isHi) item.currentValueHi else item.currentValueEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun accentColorFor(accent: AppToolAccent): Color {
    val vedic = LocalVedicColors.current
    return when (accent) {
        AppToolAccent.SAFFRON -> vedic.petalSaffron
        AppToolAccent.AZURE -> vedic.petalAzure
        AppToolAccent.EMERALD -> vedic.petalEmerald
        AppToolAccent.PLUM -> vedic.petalPlum
    }
}

private fun toolIconFor(id: String): ImageVector = when (id) {
    "agnihotra" -> Icons.Rounded.LocalFireDepartment
    "agnihotra_knowledge" -> Icons.Rounded.MenuBook
    "schedule" -> Icons.Rounded.Timeline
    "calendar" -> Icons.Rounded.CalendarMonth
    "festivals" -> Icons.Rounded.Celebration
    "hora" -> Icons.Rounded.Schedule
    "swara" -> Icons.Rounded.Air
    "swara_csv" -> Icons.Rounded.TableChart
    "swara_calendar_sync" -> Icons.Rounded.EventAvailable
    "tattva" -> Icons.Rounded.Spa
    "navtara" -> Icons.Rounded.Stars
    "kundli" -> Icons.Rounded.GridView
    "guna_milan" -> Icons.Rounded.Favorite
    "planets" -> Icons.Rounded.Public
    "mantras" -> Icons.Rounded.SelfImprovement
    "notif_studio" -> Icons.Rounded.NotificationsActive
    "glossary" -> Icons.Rounded.MenuBook
    "locations" -> Icons.Rounded.LocationOn
    "profile" -> Icons.Rounded.Person
    "settings" -> Icons.Rounded.Tune
    "about" -> Icons.Rounded.Info
    "admin_panel" -> Icons.Rounded.AdminPanelSettings
    else -> Icons.Rounded.AutoAwesome
}
