package com.mahavtaar.panchanga.feature.daily

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mahavtaar.panchanga.core.TimeFormatters
import com.mahavtaar.panchanga.domain.model.AgnihotraCardState
import com.mahavtaar.panchanga.domain.model.AgnihotraKnowledgeCategory
import com.mahavtaar.panchanga.domain.model.AgnihotraMantraCatalog
import com.mahavtaar.panchanga.domain.model.AgnihotraPhase
import com.mahavtaar.panchanga.domain.model.AgnihotraSession
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.ui.components.CompactDateSwitcherBar
import com.mahavtaar.panchanga.ui.components.ErrorStateCard
import com.mahavtaar.panchanga.ui.components.LoadingStateBox
import com.mahavtaar.panchanga.ui.components.PanchangaCard
import com.mahavtaar.panchanga.ui.components.SectionHeader
import com.mahavtaar.panchanga.ui.components.StatusPill
import com.mahavtaar.panchanga.ui.localization.LocalAppLanguage
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AgnihotraScreen(
    onNavigateBack: () -> Unit,
    onOpenLocations: () -> Unit,
    onOpenNotificationStudio: () -> Unit = {},
    initialOpenKnowledgeTab: Boolean = false,
    initialKnowledgeCategoryKey: String? = null,
    viewModel: AgnihotraViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedTab by remember(initialOpenKnowledgeTab) {
        mutableIntStateOf(if (initialOpenKnowledgeTab) 1 else 0)
    }
    var selectedKnowledgeCategory by remember(initialKnowledgeCategoryKey) {
        mutableStateOf(
            AgnihotraKnowledgeCategory.entries.firstOrNull { it.key == initialKnowledgeCategoryKey }
                ?: AgnihotraKnowledgeCategory.ALL
        )
    }
    var knowledgeSearchQuery by remember { mutableStateOf("") }
    var checkedSamagriIds by remember { mutableStateOf(emptySet<String>()) }

    // Keep screen awake ONLY while AgnihotraScreen is active and the toggle is ON;
    // unconditionally restore original window flag on exit or toggle-off.
    AgnihotraKeepScreenOnEffect(keepScreenOn = state.keepScreenOn)

    // Recalculate immediately on foreground resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onForegroundResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Recalculate immediately when device timezone, time, or date changes while screen is active
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                viewModel.onSystemTimeOrTimezoneChanged()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        runCatching { context.registerReceiver(receiver, filter) }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissionStatus()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isHi) "अग्निहोत्र" else "अग्निहोत्र · Agnihotra",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.formattedDate.isNotBlank()) {
                            Text(
                                text = state.formattedDate,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("agnihotra_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (isHi) "वापस जाएँ" else "Navigate back"
                        )
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenLocations)
                            .testTag("agnihotra_location_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = if (isHi) "स्थान बदलें" else "Change location",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = state.location.name.substringBefore(","),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                state.isLoading -> LoadingStateBox(
                    message = if (isHi) "सूर्योदय और सूर्यास्त समय की गणना हो रही है..." else "Calculating local sunrise & sunset..."
                )
                state.error != null -> ErrorStateCard(
                    message = state.error ?: "",
                    onRetry = viewModel::onSystemTimeOrTimezoneChanged,
                    modifier = Modifier.padding(16.dp)
                )
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                            .testTag("agnihotra_content_list"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "agnihotra_date_switcher") {
                            CompactDateSwitcherBar(
                                selectedDate = state.selectedDate,
                                onPreviousDay = viewModel::onPreviousDay,
                                onNextDay = viewModel::onNextDay,
                                onSelectToday = viewModel::onSelectToday,
                                onSelectDate = viewModel::onSelectDate,
                                timezoneId = state.location.timezone,
                                tagPrefix = "agnihotra_date"
                            )
                        }

                        // Top 2-Tab Switcher: Live Ritual vs Knowledge & Science
                        item(key = "agnihotra_tab_switcher") {
                            SingleChoiceSegmentedButtonRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("agnihotra_tab_row")
                            ) {
                                SegmentedButton(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                                    modifier = Modifier.testTag("agnihotra_tab_ritual")
                                ) {
                                    Text(
                                        text = if (isHi) "साधना व समय" else "Live Ritual",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                SegmentedButton(
                                    selected = selectedTab == 1,
                                    onClick = { selectedTab = 1 },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                                    modifier = Modifier.testTag("agnihotra_tab_knowledge")
                                ) {
                                    Text(
                                        text = if (isHi) "ज्ञान व विज्ञान" else "Knowledge & Science",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (selectedTab == 1) {
                            agnihotraKnowledgeTabContent(
                                selectedCategory = selectedKnowledgeCategory,
                                searchQuery = knowledgeSearchQuery,
                                checkedSamagriIds = checkedSamagriIds,
                                speakingKnowledgeId = state.speakingKnowledgeId,
                                lang = lang,
                                onSelectCategory = { selectedKnowledgeCategory = it },
                                onSearchQueryChange = { knowledgeSearchQuery = it },
                                onToggleSamagri = { id ->
                                    checkedSamagriIds = if (id in checkedSamagriIds) checkedSamagriIds - id else checkedSamagriIds + id
                                },
                                onResetSamagri = { checkedSamagriIds = emptySet() },
                                onToggleSpeak = viewModel::toggleKnowledgeSpeech
                            )
                        } else {
                        // Location & Astronomical Metadata Strip
                        item(key = "location_strip") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(vedic.petalSaffron.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = vedic.petalSaffron,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = state.location.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.testTag("agnihotra_location_name")
                                        )
                                        Text(
                                            text = "${state.location.timezone} · ${state.formattedDate}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("agnihotra_date_timezone")
                                        )
                                    }
                                }
                            }
                        }

                        // Contextual Permission / Quiet Hours Warning Strip
                        if (!state.hasNotificationPermission || !state.canScheduleExactAlarms || state.isQuietHoursOrDndActive || !state.audioMasterEnabled) {
                            item(key = "permissions_and_audio_banner") {
                                AgnihotraStatusAdvisoryCard(
                                    hasNotificationPermission = state.hasNotificationPermission,
                                    canScheduleExactAlarms = state.canScheduleExactAlarms,
                                    audioMasterEnabled = state.audioMasterEnabled,
                                    isQuietHoursOrDndActive = state.isQuietHoursOrDndActive,
                                    isHi = isHi,
                                    onRequestNotificationPermission = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    },
                                    onOpenExactAlarmSettings = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            runCatching {
                                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                                    data = Uri.parse("package:${context.packageName}")
                                                }
                                                context.startActivity(intent)
                                            }
                                        }
                                    },
                                    onOpenNotificationStudio = onOpenNotificationStudio
                                )
                            }
                        }

                        // Sunrise & Sunset Agnihotra Countdown Cards (Responsive: side-by-side on wide screens)
                        val sunriseCard = state.sunriseCard
                        val sunsetCard = state.sunsetCard
                        if (sunriseCard != null && sunsetCard != null) {
                            item(key = "countdown_cards") {
                                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                    if (maxWidth >= 620.dp) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            AgnihotraCountdownCard(
                                                card = sunriseCard,
                                                timezone = state.location.timezone,
                                                use24HourFormat = state.use24HourFormat,
                                                isViewingToday = state.isViewingToday,
                                                isHi = isHi,
                                                isPreviewPlaying = state.previewingSession == AgnihotraSession.SUNRISE,
                                                onTogglePreview = { viewModel.toggleMantraPreview(AgnihotraSession.SUNRISE) },
                                                modifier = Modifier.weight(1f)
                                            )
                                            AgnihotraCountdownCard(
                                                card = sunsetCard,
                                                timezone = state.location.timezone,
                                                use24HourFormat = state.use24HourFormat,
                                                isViewingToday = state.isViewingToday,
                                                isHi = isHi,
                                                isPreviewPlaying = state.previewingSession == AgnihotraSession.SUNSET,
                                                onTogglePreview = { viewModel.toggleMantraPreview(AgnihotraSession.SUNSET) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            AgnihotraCountdownCard(
                                                card = sunriseCard,
                                                timezone = state.location.timezone,
                                                use24HourFormat = state.use24HourFormat,
                                                isViewingToday = state.isViewingToday,
                                                isHi = isHi,
                                                isPreviewPlaying = state.previewingSession == AgnihotraSession.SUNRISE,
                                                onTogglePreview = { viewModel.toggleMantraPreview(AgnihotraSession.SUNRISE) },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            AgnihotraCountdownCard(
                                                card = sunsetCard,
                                                timezone = state.location.timezone,
                                                use24HourFormat = state.use24HourFormat,
                                                isViewingToday = state.isViewingToday,
                                                isHi = isHi,
                                                isPreviewPlaying = state.previewingSession == AgnihotraSession.SUNSET,
                                                onTogglePreview = { viewModel.toggleMantraPreview(AgnihotraSession.SUNSET) },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Configurable Pre-Agnihotra TTS Reminders
                        item(key = "reminders_config") {
                            AgnihotraRemindersCard(
                                alertsEnabled = state.alertsEnabled,
                                selectedMinutes = state.selectedReminderMinutes,
                                isHi = isHi,
                                onAlertsEnabledChange = viewModel::setAgnihotraAlertsEnabled,
                                onToggleMinute = viewModel::toggleReminderMinutes
                            )
                        }

                        // Foreground Screen-Awake Toggle
                        item(key = "screen_awake_card") {
                            AgnihotraScreenAwakeCard(
                                keepScreenOn = state.keepScreenOn,
                                isHi = isHi,
                                onToggleKeepScreenOn = viewModel::setKeepScreenOn
                            )
                        }

                        // Pre-Ritual 4-Item Samagri Checklist (Collapsible)
                        item(key = "ritual_samagri_checklist") {
                            AgnihotraSamagriChecklistCard(
                                checkedIds = checkedSamagriIds,
                                isHi = isHi,
                                initiallyExpanded = false,
                                onToggleItem = { id ->
                                    checkedSamagriIds = if (id in checkedSamagriIds) checkedSamagriIds - id else checkedSamagriIds + id
                                },
                                onResetChecklist = { checkedSamagriIds = emptySet() }
                            )
                        }

                        // Compact Precaution Strip (When Not to Perform)
                        item(key = "ritual_precaution_strip") {
                            AgnihotraPrecautionCard(isHi = isHi, compact = true)
                        }

                        // Bridge Card to Full Knowledge & Science Tab
                        item(key = "ritual_knowledge_bridge") {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.large)
                                    .clickable { selectedTab = 1 }
                                    .testTag("agnihotra_open_knowledge_bridge")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isHi) "अग्निहोत्र का ज्ञान, लाभ व वैज्ञानिक शोध पढ़ें" else "Explore Agnihotra Science, Studies & Benefits",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isHi) "वायु, जल, मिट्टी pH तालिका, तांबा ही क्यों, भोपाल/चेर्नोबिल शोध" else "Air, Water, Soil pH table, Why Copper, Bhopal & Chernobyl trials",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                        }

                        item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgnihotraCountdownCard(
    card: AgnihotraCardState,
    timezone: String,
    use24HourFormat: Boolean,
    isViewingToday: Boolean = true,
    isHi: Boolean,
    isPreviewPlaying: Boolean,
    onTogglePreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vedic = LocalVedicColors.current
    val isSunrise = card.session == AgnihotraSession.SUNRISE
    val accent = if (isSunrise) vedic.petalSaffron else vedic.petalPlum
    val isOfferingActive = isViewingToday && card.phase == AgnihotraPhase.OFFERING_ACTIVE
    val isTomorrow = isViewingToday && card.phase == AgnihotraPhase.ROLLED_TO_TOMORROW

    var showMantras by remember(card.session, isOfferingActive) { mutableStateOf(isOfferingActive) }

    val formattedTodayTime = remember(card.todayEventTimeMs, timezone, use24HourFormat) {
        if (use24HourFormat) {
            TimeFormatters.format24HourHMS(card.todayEventTimeMs, timezone)
        } else {
            TimeFormatters.format12HourHMS(card.todayEventTimeMs, timezone)
        }
    }
    val formattedTargetTime = remember(card.activeTargetTimeMs, timezone, use24HourFormat) {
        if (use24HourFormat) {
            TimeFormatters.format24HourHMS(card.activeTargetTimeMs, timezone)
        } else {
            TimeFormatters.format12HourHMS(card.activeTargetTimeMs, timezone)
        }
    }

    val cardTag = if (isSunrise) "agnihotra_sunrise_card" else "agnihotra_sunset_card"
    val countdownTag = if (isSunrise) "agnihotra_sunrise_countdown" else "agnihotra_sunset_countdown"

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isOfferingActive || card.isNextUp) 1.6.dp else 1.dp,
            color = if (isOfferingActive) accent else if (card.isNextUp) accent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.testTag(cardTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSunrise) Icons.Rounded.WbSunny else Icons.Rounded.WbTwilight,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSunrise) {
                            if (isHi) "प्रातः अग्निहोत्र · सूर्योदय" else "Morning Agnihotra · Sunrise"
                        } else {
                            if (isHi) "सायंकाल अग्निहोत्र · सूर्यास्त" else "Evening Agnihotra · Sunset"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            !isViewingToday -> if (isHi) "${card.todayDateIso} का समय: $formattedTodayTime" else "${card.todayDateIso}: $formattedTodayTime"
                            isTomorrow -> if (isHi) "आज: $formattedTodayTime · कल: $formattedTargetTime" else "Today: $formattedTodayTime · Tomorrow: $formattedTargetTime"
                            else -> if (isHi) "आज का समय: $formattedTodayTime" else "Today: $formattedTodayTime"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val pillText = if (!isViewingToday) {
                    if (isHi) "चयनित तिथि" else "Selected Date"
                } else {
                    when (card.phase) {
                        AgnihotraPhase.OFFERING_ACTIVE -> if (isHi) "आहुति समय" else "Offer Now"
                        AgnihotraPhase.ROLLED_TO_TOMORROW -> if (isHi) "कल" else "Tomorrow"
                        AgnihotraPhase.UPCOMING -> if (card.isNextUp) {
                            if (isHi) "अगला" else "Next"
                        } else {
                            if (isHi) "आगामी" else "Upcoming"
                        }
                    }
                }
                StatusPill(
                    label = pillText,
                    containerColor = accent.copy(alpha = if (isOfferingActive) 0.22f else 0.14f),
                    textColor = accent
                )
            }

            // Large Tabular Digital Countdown (HH:MM:SS) or Selected Date Exact Time
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = accent.copy(alpha = if (isOfferingActive) 0.14f else 0.07f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isViewingToday) card.countdownHms else formattedTodayTime,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = if (isViewingToday) 40.sp else 32.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = 1.5.sp
                        ),
                        color = if (isOfferingActive) accent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag(countdownTag)
                    )
                    Text(
                        text = if (!isViewingToday) {
                            if (isHi) {
                                "चयनित तिथि का सटीक ${if (isSunrise) "सूर्योदय" else "सूर्यास्त"} अग्निहोत्र समय"
                            } else {
                                "Exact ${if (isSunrise) "sunrise" else "sunset"} Agnihotra time for selected date"
                            }
                        } else {
                            when (card.phase) {
                                AgnihotraPhase.OFFERING_ACTIVE -> card.offeringBannerHi
                                AgnihotraPhase.ROLLED_TO_TOMORROW -> if (isHi) {
                                    "कल के ${if (isSunrise) "सूर्योदय" else "सूर्यास्त"} तक शेष समय"
                                } else {
                                    "Remaining until tomorrow's ${if (isSunrise) "sunrise" else "sunset"}"
                                }
                                AgnihotraPhase.UPCOMING -> if (isHi) {
                                    "आज के ${if (isSunrise) "सूर्योदय" else "सूर्यास्त"} तक शेष समय"
                                } else {
                                    "Remaining until today's ${if (isSunrise) "sunrise" else "sunset"}"
                                }
                            }
                        },
                        style = if (isOfferingActive) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium,
                        fontWeight = if (isOfferingActive) FontWeight.Bold else FontWeight.Medium,
                        color = if (isOfferingActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag(
                            if (isSunrise) "agnihotra_sunrise_status" else "agnihotra_sunset_status"
                        )
                    )
                }
            }

            // Offering Mantras Header & Listen Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showMantras = !showMantras }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .testTag(if (isSunrise) "agnihotra_sunrise_mantras_toggle" else "agnihotra_sunset_mantras_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isHi) "अग्निहोत्र आहुति मंत्र" else "Agnihotra Offering Mantras",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = if (showMantras) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                FilledTonalButton(
                    onClick = onTogglePreview,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag(if (isSunrise) "agnihotra_sunrise_listen_btn" else "agnihotra_sunset_listen_btn")
                ) {
                    Icon(
                        imageVector = if (isPreviewPlaying) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPreviewPlaying) {
                            if (isHi) "रोकें" else "Stop"
                        } else {
                            if (isHi) "मंत्र सुनें" else "Listen"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            AnimatedVisibility(visible = showMantras || isOfferingActive) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OfferingMantraBlock(
                        label = if (isHi) "प्रथम आहुति ('स्वाहा' पर अर्पित करें)" else "First Offering (Offer on 'Svāhā')",
                        lines = card.firstOffering,
                        transliteration = if (isSunrise) {
                            "Sūryāya Svāhā।\nSūryāya Idam Na Mama॥"
                        } else {
                            "Agnaye Svāhā।\nAgnaye Idam Na Mama॥"
                        },
                        accent = accent
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    OfferingMantraBlock(
                        label = if (isHi) "द्वितीय आहुति ('स्वाहा' पर अर्पित करें)" else "Second Offering (Offer on 'Svāhā')",
                        lines = card.secondOffering,
                        transliteration = "Prajāpataye Svāhā।\nPrajāpataye Idam Na Mama॥",
                        accent = accent
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = if (isHi) {
                            "प्रामाणिक वैदिक अग्निहोत्र मंत्र · ठीक 00:00:00 पर सर्वोच्च प्राथमिकता से उच्चारित होते हैं"
                        } else {
                            "Authentic Vedic Agnihotra mantras · spoken with top priority at exact 00:00:00"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun OfferingMantraBlock(
    label: String,
    lines: List<String>,
    transliteration: String,
    accent: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.SemiBold
        )
        lines.forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = transliteration,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgnihotraRemindersCard(
    alertsEnabled: Boolean,
    selectedMinutes: Set<Int>,
    isHi: Boolean,
    onAlertsEnabledChange: (Boolean) -> Unit,
    onToggleMinute: (Int) -> Unit
) {
    PanchangaCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHi) "अग्निहोत्र अलर्ट व पूर्व रिमाइंडर" else "Agnihotra Alerts & Pre-Reminders",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isHi) {
                        "सटीक सूर्योदय-सूर्यास्त पर मंत्र घोषणा और चयनित पूर्व सूचना (दोनों समय पर लागू)"
                    } else {
                        "Exact sunrise/sunset mantra announcements plus selected pre-reminders (applied to both)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = alertsEnabled,
                onCheckedChange = onAlertsEnabledChange,
                modifier = Modifier.testTag("agnihotra_alerts_master_switch")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = if (isHi) "पूर्व TTS रिमाइंडर चुनें (एक से अधिक चुन सकते हैं)" else "Pre-Agnihotra TTS Reminders (Multi-select)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AgnihotraMantraCatalog.ALLOWED_REMINDER_MINUTES.forEach { minutes ->
                val selected = minutes in selectedMinutes
                FilterChip(
                    selected = selected,
                    enabled = alertsEnabled,
                    onClick = { onToggleMinute(minutes) },
                    label = {
                        Text(
                            text = if (isHi) "$minutes मिनट पहले" else "$minutes min before",
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("agnihotra_reminder_chip_$minutes")
                )
            }
        }

        if (alertsEnabled && selectedMinutes.isNotEmpty()) {
            val sampleMin = selectedMinutes.sortedDescending().first()
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = AgnihotraMantraCatalog.preReminderSpeechHi(sampleMin),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun AgnihotraScreenAwakeCard(
    keepScreenOn: Boolean,
    isHi: Boolean,
    onToggleKeepScreenOn: (Boolean) -> Unit
) {
    PanchangaCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Visibility,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHi) "अग्निहोत्र पेज पर स्क्रीन चालू रखें" else "Keep Screen Awake on This Page",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isHi) {
                        "पेज खुले रहने तक स्क्रीन बंद नहीं होगी। बाहर निकलने पर सामान्य स्क्रीन टाइमआउट स्वतः बहाल हो जाएगा।"
                    } else {
                        "Prevents screen timeout while viewing Agnihotra. Restores normal timeout on exit; background alarms stay independent."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = keepScreenOn,
                onCheckedChange = onToggleKeepScreenOn,
                modifier = Modifier.testTag("agnihotra_keep_screen_on_switch")
            )
        }
    }
}

@Composable
private fun AgnihotraStatusAdvisoryCard(
    hasNotificationPermission: Boolean,
    canScheduleExactAlarms: Boolean,
    audioMasterEnabled: Boolean,
    isQuietHoursOrDndActive: Boolean,
    isHi: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenNotificationStudio: () -> Unit
) {
    val vedic = LocalVedicColors.current
    val needsPermission = !hasNotificationPermission || !canScheduleExactAlarms
    val accent = if (needsPermission) vedic.petalSaffron else MaterialTheme.colorScheme.secondary

    Surface(
        shape = MaterialTheme.shapes.large,
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("agnihotra_advisory_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (needsPermission) Icons.Rounded.WarningAmber else Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = when {
                        !hasNotificationPermission -> if (isHi) "नोटिफिकेशन अनुमति आवश्यक है" else "Notification Permission Needed"
                        !canScheduleExactAlarms -> if (isHi) "सटीक अलार्म अनुमति सीमित है" else "Exact Alarm Permission Restricted"
                        !audioMasterEnabled -> if (isHi) "ऐप अलर्ट बंद हैं" else "App Alerts Are Paused"
                        else -> if (isHi) "शांत समय / DND सक्रिय है" else "Quiet Hours / DND Active"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Text(
                text = when {
                    !hasNotificationPermission -> if (isHi) {
                        "सूर्योदय और सूर्यास्त पर अग्निहोत्र सूचना पाने के लिए नोटिफिकेशन अनुमति दें।"
                    } else {
                        "Grant notification permission to receive Agnihotra sunrise and sunset alerts."
                    }
                    !canScheduleExactAlarms -> if (isHi) {
                        "बैकग्राउंड में सटीक 00:00:00 मंत्र घोषणा के लिए Exact Alarm अनुमति चालू करें।"
                    } else {
                        "Enable Exact Alarms so background Agnihotra mantras fire at exact 00:00:00."
                    }
                    else -> if (isHi) {
                        "अग्निहोत्र मंत्र और रिमाइंडर आपके ऐप के शांत समय (Quiet Hours) और DND नियम का पालन करते हैं।"
                    } else {
                        "Agnihotra mantras and pre-reminders respect your app Quiet Hours and DND settings."
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!hasNotificationPermission) {
                    FilledTonalButton(
                        onClick = onRequestNotificationPermission,
                        modifier = Modifier.testTag("agnihotra_grant_notification_btn")
                    ) {
                        Text(if (isHi) "अनुमति दें" else "Allow")
                    }
                }
                if (!canScheduleExactAlarms) {
                    OutlinedButton(
                        onClick = onOpenExactAlarmSettings,
                        modifier = Modifier.testTag("agnihotra_exact_alarm_btn")
                    ) {
                        Text(if (isHi) "अलार्म सेटिंग खोलें" else "Exact Alarms")
                    }
                }
                if (isQuietHoursOrDndActive || !audioMasterEnabled) {
                    TextButton(
                        onClick = onOpenNotificationStudio,
                        modifier = Modifier.testTag("agnihotra_open_studio_btn")
                    ) {
                        Text(if (isHi) "अलर्ट स्टूडियो" else "Alert Studio")
                    }
                }
            }
        }
    }
}

/**
 * Applies Android's [WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON] while the Agnihotra screen is
 * active and [keepScreenOn] is true, and restores the prior window flag state upon exit or toggle-off.
 */
@Composable
fun AgnihotraKeepScreenOnEffect(keepScreenOn: Boolean) {
    val context = LocalContext.current
    DisposableEffect(context, keepScreenOn) {
        val window = context.findHostActivity()?.window
        val hadFlagBefore = if (window != null) {
            (window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
        } else {
            false
        }
        if (window != null) {
            if (keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            if (window != null && !hadFlagBefore) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
