package com.mahavtaar.panchanga.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.mahavtaar.panchanga.domain.model.AppToolCategory
import com.mahavtaar.panchanga.domain.model.AppToolDefinition
import com.mahavtaar.panchanga.domain.model.CloudUser
import com.mahavtaar.panchanga.ui.access.LocalAccessPolicy
import com.mahavtaar.panchanga.ui.components.CompactDateSwitcherBar
import com.mahavtaar.panchanga.ui.components.ConfirmActionDialog
import com.mahavtaar.panchanga.ui.components.SacredSearchBarPill
import com.mahavtaar.panchanga.ui.components.VedicGlossaryBottomSheet
import com.mahavtaar.panchanga.ui.localization.LocalAppLanguage
import com.mahavtaar.panchanga.ui.localization.LocalExtendedStrings
import com.mahavtaar.panchanga.ui.localization.LocalStrings
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors
import java.time.LocalDate

@Composable
fun MoreHubScreen(
    onOpenGlobalSearch: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenDailyPanchanga: () -> Unit = {},
    onOpenHora: () -> Unit = {},
    onOpenTodaySchedule: () -> Unit,
    onOpenAgnihotra: () -> Unit = {},
    onOpenAgnihotraKnowledge: () -> Unit = onOpenAgnihotra,
    onOpenKundli: () -> Unit,
    onOpenGunaMilan: () -> Unit,
    onOpenNavagrahaMantras: () -> Unit,
    onOpenNavtara: () -> Unit,
    onOpenTattva: () -> Unit,
    onOpenAnnualFestivals: () -> Unit,
    onOpenSwaraYoga: () -> Unit,
    onOpenSwaraCsvTable: () -> Unit = {},
    onOpenPlanetaryPositions: () -> Unit,
    onOpenLocations: () -> Unit,
    onOpenNotificationStudio: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenAdminPanel: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onSignOut: (() -> Unit)? = null,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val policy = LocalAccessPolicy.current
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI

    var showGlossary by remember { mutableStateOf(false) }
    var showConfirmSignOut by remember { mutableStateOf(false) }

    val visibleTools = remember(policy) { AppToolCatalog.visibleTools(policy) }

    val openTool: (String) -> Unit = { toolId ->
        when (toolId) {
            "panchanga" -> onOpenDailyPanchanga()
            "calendar" -> onOpenCalendar()
            "hora" -> onOpenHora()
            "schedule" -> onOpenTodaySchedule()
            "agnihotra" -> onOpenAgnihotra()
            "agnihotra_knowledge" -> onOpenAgnihotraKnowledge()
            "swara" -> onOpenSwaraYoga()
            "swara_csv" -> onOpenSwaraCsvTable()
            "tattva" -> onOpenTattva()
            "kundli" -> onOpenKundli()
            "guna_milan" -> onOpenGunaMilan()
            "planets" -> onOpenPlanetaryPositions()
            "navtara" -> onOpenNavtara()
            "mantras" -> onOpenNavagrahaMantras()
            "festivals" -> onOpenAnnualFestivals()
            "notif_studio" -> onOpenNotificationStudio()
            "glossary" -> showGlossary = true
            "locations" -> onOpenLocations()
            "settings" -> onOpenSettings()
            "profile" -> onOpenProfile()
            "about" -> onOpenAbout()
            "admin_panel" -> onOpenAdminPanel()
        }
    }

    ExploreHubContent(
        visibleTools = visibleTools,
        pinnedToolIds = state.preferences.pinnedHomeModules,
        currentCityName = state.preferences.selectedLocation.name,
        timezoneId = state.preferences.selectedLocation.timezone,
        selectedDate = state.selectedDate,
        activeAlertCount = state.activeAlertCount,
        cloudUser = state.cloudUser,
        isAdmin = policy.isAdmin,
        onPreviousDay = viewModel::onPreviousDay,
        onNextDay = viewModel::onNextDay,
        onSelectToday = viewModel::onSelectToday,
        onSelectDate = viewModel::onSelectDate,
        onOpenGlobalSearch = onOpenGlobalSearch,
        onToggleLanguage = viewModel::toggleLanguage,
        onOpenTool = openTool,
        onTogglePin = viewModel::togglePinTool,
        onOpenProfile = onOpenProfile,
        onRequestSignOut = if (onSignOut != null) { { showConfirmSignOut = true } } else null
    )

    if (showGlossary) {
        VedicGlossaryBottomSheet(
            initialQuery = "",
            onDismiss = { showGlossary = false }
        )
    }

    if (showConfirmSignOut && onSignOut != null) {
        ConfirmActionDialog(
            title = if (isHi) "साइन आउट करें?" else "Sign out?",
            message = if (isHi) {
                "क्या आप वाकई इस खाते से साइन आउट करना चाहते हैं? आपका डेटा सुरक्षित रहेगा।"
            } else {
                "Sign out of your account on this device? Your saved data stays backed up."
            },
            confirmLabel = if (isHi) "साइन आउट" else "Sign out",
            cancelLabel = if (isHi) "रद्द करें" else "Cancel",
            isDestructive = true,
            onConfirm = {
                showConfirmSignOut = false
                onSignOut()
            },
            onDismiss = { showConfirmSignOut = false }
        )
    }
}

@Composable
internal fun ExploreHubContent(
    visibleTools: List<AppToolDefinition>,
    pinnedToolIds: List<String>,
    currentCityName: String,
    timezoneId: String = "Asia/Kolkata",
    selectedDate: LocalDate = LocalDate.now(),
    activeAlertCount: Int,
    cloudUser: CloudUser?,
    isAdmin: Boolean,
    onPreviousDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    onSelectToday: () -> Unit = {},
    onSelectDate: (LocalDate) -> Unit = {},
    onOpenGlobalSearch: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenTool: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onRequestSignOut: (() -> Unit)?
) {
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val strings = LocalStrings.current
    val ext = LocalExtendedStrings.current
    val vedic = LocalVedicColors.current

    var selectedCategory by remember { mutableStateOf<AppToolCategory?>(null) }

    val availableCategories = remember(visibleTools) {
        AppToolCategory.entries.filter { cat -> visibleTools.any { it.category == cat } }
    }

    val pinnedTools = remember(visibleTools, pinnedToolIds) {
        val byId = visibleTools.associateBy { it.id }
        pinnedToolIds.mapNotNull { byId[it] }
    }

    val groupedCategories = remember(visibleTools, selectedCategory) {
        val categoriesToDisplay = if (selectedCategory != null) {
            listOfNotNull(selectedCategory.takeIf { cat -> visibleTools.any { it.category == cat } })
        } else {
            AppToolCategory.entries.filter { cat -> visibleTools.any { it.category == cat } }
        }
        categoriesToDisplay.map { cat ->
            cat to visibleTools.filter { it.category == cat }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("more_hub_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "explore_date_switcher") {
                CompactDateSwitcherBar(
                    selectedDate = selectedDate,
                    onPreviousDay = onPreviousDay,
                    onNextDay = onNextDay,
                    onSelectToday = onSelectToday,
                    onSelectDate = onSelectDate,
                    timezoneId = timezoneId,
                    tagPrefix = "explore_date"
                )
            }

            item(key = "explore_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isHi) "खोजें" else "Explore",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (isHi) {
                                "$currentCityName • सभी वैदिक उपकरण और सेटिंग्स"
                            } else {
                                "$currentCityName • All Vedic tools, timings & settings"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onToggleLanguage,
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("explore_lang_toggle")
                        ) {
                            Text(
                                text = if (isHi) "EN" else "हिं",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                        Surface(
                            onClick = onOpenProfile,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("explore_profile_avatar")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                val initials = (cloudUser?.displayName ?: cloudUser?.email ?: "U")
                                    .trim()
                                    .take(1)
                                    .uppercase()
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            item(key = "explore_global_search") {
                SacredSearchBarPill(
                    placeholder = if (isHi) {
                        "टूल, मुहूर्त, स्वर CSV, अलर्ट या सेटिंग खोजें…"
                    } else {
                        "Search tools, Rahu Kala, Swara CSV, alerts…"
                    },
                    onClick = onOpenGlobalSearch,
                    testTag = "explore_global_search_pill"
                )
            }

            item(key = "explore_category_chips") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item(key = "cat_all") {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = {
                                Text(
                                    text = if (isHi) "सभी (${visibleTools.size})" else "All (${visibleTools.size})",
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.testTag("explore_cat_all")
                        )
                    }
                    items(availableCategories, key = { it.name }) { cat ->
                        val count = visibleTools.count { it.category == cat }
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = if (selectedCategory == cat) null else cat
                            },
                            label = {
                                Text(
                                    text = "${if (isHi) cat.titleHi else cat.titleEn} ($count)",
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.testTag("explore_cat_${cat.name.lowercase()}")
                        )
                    }
                }
            }

            if (selectedCategory == null && pinnedTools.isNotEmpty()) {
                item(key = "explore_pinned_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isHi) "पिन किए गए पसंदीदा" else "Pinned Favorites",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Text(
                                text = if (isHi) "आज टैब से सिंक" else "Synced with Today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(pinnedTools, key = { "pinned_${it.id}" }) { tool ->
                                val accentColor = resolveExploreAccent(tool.accent, vedic)
                                Surface(
                                    onClick = { onOpenTool(tool.id) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f)),
                                    modifier = Modifier
                                        .width(126.dp)
                                        .testTag("explore_pinned_${tool.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(accentColor.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = exploreIconForTool(tool.id),
                                                contentDescription = null,
                                                tint = accentColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = if (isHi) tool.titleHi else tool.titleEn,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            groupedCategories.forEach { (category, toolsInCategory) ->
                item(key = "cat_header_${category.name}") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = (if (isHi) category.titleHi else category.titleEn).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${toolsInCategory.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        )
                    }
                }

                item(key = "cat_group_${category.name}") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            toolsInCategory.forEachIndexed { idx, tool ->
                                val isPinned = tool.id in pinnedToolIds
                                val subtitle = when (tool.id) {
                                    "locations" -> "${strings.currentLocationPrefix}: $currentCityName"
                                    "notif_studio" -> if (isHi) {
                                        "$activeAlertCount सक्रिय अलर्ट • आवाज़ और शेड्यूल"
                                    } else {
                                        "$activeAlertCount active alerts • Voice & schedules"
                                    }
                                    "admin_panel" -> ext.adminPanelSubtitle
                                    else -> if (isHi) tool.subtitleHi else tool.subtitleEn
                                }
                                val badgeText = when (tool.id) {
                                    "swara_csv" -> "CSV"
                                    "swara_calendar_sync" -> "SYNC"
                                    "notif_studio" -> if (activeAlertCount > 0) "$activeAlertCount" else null
                                    "admin_panel" -> if (isAdmin) "ADMIN" else null
                                    else -> null
                                }
                                ExploreToolRow(
                                    tool = tool,
                                    title = if (isHi) tool.titleHi else tool.titleEn,
                                    subtitle = subtitle,
                                    badgeText = badgeText,
                                    accentColor = resolveExploreAccent(tool.accent, vedic),
                                    isPinned = isPinned,
                                    canPin = tool.isPinnable,
                                    onClick = { onOpenTool(tool.id) },
                                    onTogglePin = { onTogglePin(tool.id) },
                                    isHi = isHi
                                )
                                if (idx < toolsInCategory.lastIndex) {
                                    HorizontalDivider(
                                        thickness = 0.6.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (onRequestSignOut != null) {
                item(key = "explore_account_footer") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cloudUser?.displayName?.takeIf { it.isNotBlank() }
                                        ?: (if (isHi) "खाता" else "Account"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = cloudUser?.email.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onRequestSignOut,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                modifier = Modifier.testTag("more_sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isHi) "साइन आउट" else "Sign out")
                            }
                        }
                    }
                }
            }

            item(key = "explore_bottom_spacer") {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ExploreToolRow(
    tool: AppToolDefinition,
    title: String,
    subtitle: String,
    badgeText: String?,
    accentColor: Color,
    isPinned: Boolean,
    canPin: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    isHi: Boolean
) {
    val rowTag = when (tool.id) {
        "notif_studio" -> "more_open_notification_studio"
        else -> "more_open_${tool.id}"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 6.dp, top = 11.dp, bottom = 11.dp)
            .testTag(rowTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accentColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = exploreIconForTool(tool.id),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (badgeText != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accentColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (canPin) {
            IconButton(
                onClick = onTogglePin,
                modifier = Modifier.testTag("explore_pin_${tool.id}")
            ) {
                Icon(
                    imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (isPinned) {
                        if (isHi) "पिन हटाएं" else "Unpin"
                    } else {
                        if (isHi) "पसंदीदा में पिन करें" else "Pin to favorites"
                    },
                    tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.padding(end = 6.dp)
        )
    }
}

private fun resolveExploreAccent(
    accent: AppToolAccent,
    vedic: com.mahavtaar.panchanga.ui.theme.ExtendedVedicColors
): Color = when (accent) {
    AppToolAccent.SAFFRON -> vedic.petalSaffron
    AppToolAccent.AZURE -> vedic.petalAzure
    AppToolAccent.EMERALD -> vedic.petalEmerald
    AppToolAccent.PLUM -> vedic.petalPlum
}

private fun exploreIconForTool(toolId: String): ImageVector = when (toolId) {
    "panchanga" -> Icons.Rounded.AutoAwesome
    "calendar" -> Icons.Rounded.CalendarMonth
    "hora" -> Icons.Rounded.Schedule
    "schedule" -> Icons.Rounded.Timeline
    "agnihotra" -> Icons.Rounded.LocalFireDepartment
    "agnihotra_knowledge" -> Icons.Rounded.MenuBook
    "swara" -> Icons.Rounded.Air
    "swara_csv" -> Icons.Rounded.TableChart
    "swara_calendar_sync" -> Icons.Rounded.EventAvailable
    "tattva" -> Icons.Rounded.Spa
    "kundli" -> Icons.Rounded.GridView
    "guna_milan" -> Icons.Rounded.Favorite
    "planets" -> Icons.Rounded.Public
    "navtara" -> Icons.Rounded.Stars
    "mantras" -> Icons.Rounded.SelfImprovement
    "festivals" -> Icons.Rounded.Celebration
    "notif_studio" -> Icons.Rounded.NotificationsActive
    "glossary" -> Icons.Rounded.MenuBook
    "locations" -> Icons.Rounded.LocationOn
    "settings" -> Icons.Rounded.Tune
    "profile" -> Icons.Rounded.Person
    "about" -> Icons.Rounded.Info
    "admin_panel" -> Icons.Rounded.AdminPanelSettings
    else -> Icons.Rounded.AutoAwesome
}
