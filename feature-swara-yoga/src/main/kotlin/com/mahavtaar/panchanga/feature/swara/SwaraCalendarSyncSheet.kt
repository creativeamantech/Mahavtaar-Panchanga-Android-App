package com.mahavtaar.panchanga.feature.swara

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.CalendarOption
import com.mahavtaar.panchanga.domain.model.SwaraCalendarEventType
import com.mahavtaar.panchanga.domain.model.SwaraCalendarSyncMode
import com.mahavtaar.panchanga.domain.model.SwaraCalendarVerificationReport
import com.mahavtaar.panchanga.domain.model.SwaraCsvRangePreset
import com.mahavtaar.panchanga.ui.localization.LocalAppLanguage
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Interactive Modal Bottom Sheet for syncing Swara Yoga events
 * (Sunrise, Midday, Sunset, Moonrise, Moonset) to a user-chosen Google Calendar
 * (Cloud OAuth API v3 or Android Device Calendar Provider).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SwaraCalendarSyncSheet(
    onDismiss: () -> Unit,
    onSyncedBanner: (String) -> Unit = {},
    viewModel: SwaraCalendarSyncViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }
    var showCreateCalendarDialog by remember { mutableStateOf(false) }
    var newCalendarName by remember { mutableStateOf("Swara Yoga — Mahavtaar") }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    // Play Services OAuth consent resolution launcher
    val googleAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onGoogleAuthResolutionResult(result.data, result.resultCode)
    }

    // Android Device Calendar runtime permissions launcher
    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val readGranted = grants[Manifest.permission.READ_CALENDAR] == true
        val writeGranted = grants[Manifest.permission.WRITE_CALENDAR] == true
        viewModel.onDeviceCalendarPermissionResult(readGranted && writeGranted)
    }

    // Launch Google OAuth resolution automatically whenever ViewModel requests user consent
    LaunchedEffect(state.pendingResolution) {
        val pending = state.pendingResolution ?: return@LaunchedEffect
        viewModel.consumePendingResolution()
        runCatching {
            googleAuthLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
        }
    }

    // Refresh device permission state on open and auto-load device calendars if already permitted
    LaunchedEffect(Unit) {
        viewModel.refreshDevicePermissionState()
    }

    // Forward successful sync messages to parent snackbar as well
    LaunchedEffect(state.lastSummary?.syncedAtMs) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank() && state.lastSummary != null) {
            onSyncedBanner(msg)
        }
    }

    if (pickingStartDate || pickingEndDate) {
        val initialDate = if (pickingStartDate) state.startDate else state.endDate
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = {
                pickingStartDate = false
                pickingEndDate = false
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ms = pickerState.selectedDateMillis
                        if (ms != null) {
                            val picked = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                            if (pickingStartDate) {
                                viewModel.setCustomDates(picked, state.endDate)
                            } else {
                                viewModel.setCustomDates(state.startDate, picked)
                            }
                        }
                        pickingStartDate = false
                        pickingEndDate = false
                    }
                ) {
                    Text(if (isHi) "चुनें" else "Select")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pickingStartDate = false
                        pickingEndDate = false
                    }
                ) {
                    Text(if (isHi) "रद्द करें" else "Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showCreateCalendarDialog) {
        AlertDialog(
            onDismissRequest = { showCreateCalendarDialog = false },
            title = {
                Text(if (isHi) "नया Google Calendar बनाएँ" else "Create Dedicated Google Calendar")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isHi) {
                            "स्वर योग इवेंट्स को अलग रखने के लिए अपने Google खाते में एक नया कैलेंडर बनाएँ।"
                        } else {
                            "Create a dedicated calendar in your Google account to keep Swara Yoga timings organized separately."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newCalendarName,
                        onValueChange = { newCalendarName = it },
                        singleLine = true,
                        label = { Text(if (isHi) "कैलेंडर का नाम" else "Calendar Name") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("swara_cal_new_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCreateCalendarDialog = false
                        viewModel.createDedicatedSwaraCalendar(activity, newCalendarName)
                    },
                    enabled = newCalendarName.isNotBlank(),
                    modifier = Modifier.testTag("swara_cal_create_confirm_btn")
                ) {
                    Text(if (isHi) "बनाएँ" else "Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCalendarDialog = false }) {
                    Text(if (isHi) "रद्द करें" else "Cancel")
                }
            }
        )
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = {
                Text(if (isHi) "सिंक किए गए स्वर इवेंट हटाएँ?" else "Remove Synced Swara Events?")
            },
            text = {
                Text(
                    text = if (isHi) {
                        "'${state.selectedCalendarName.orEmpty()}' से केवल ${state.startDate} से ${state.endDate} के बीच महावतार पंचांग द्वारा सिंक किए गए स्वर इवेंट हटाए जाएँगे। आपके निजी इवेंट सुरक्षित रहेंगे।"
                    } else {
                        "Only Mahavtaar Panchanga Swara events between ${state.startDate} and ${state.endDate} will be removed from '${state.selectedCalendarName.orEmpty()}'. Your personal events will never be touched."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirmDialog = false
                        viewModel.clearSyncedEventsInRange(activity)
                    },
                    modifier = Modifier.testTag("swara_cal_clear_confirm_btn")
                ) {
                    Text(if (isHi) "हटाएँ" else "Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text(if (isHi) "रद्द करें" else "Cancel")
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .testTag("swara_calendar_sync_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventAvailable,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = if (isHi) "Google Calendar सिंक" else "Google Calendar Sync",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isHi) {
                                "${state.locationName} · स्वर योग इवेंट्स"
                            } else {
                                "${state.locationName} · Swara Yoga Events"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("swara_cal_close_btn")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = if (isHi) "बंद करें" else "Close")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Sync Mode Switcher (Google Cloud OAuth vs Device Calendar Provider)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isHi) "सिंक माध्यम" else "Sync Method",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.syncMode == SwaraCalendarSyncMode.GOOGLE_CLOUD,
                        onClick = { viewModel.setSyncMode(SwaraCalendarSyncMode.GOOGLE_CLOUD) },
                        label = {
                            Text(
                                text = if (isHi) "Google Calendar (Cloud)" else "Google Calendar (Cloud)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("swara_cal_mode_google")
                    )
                    FilterChip(
                        selected = state.syncMode == SwaraCalendarSyncMode.DEVICE_CALENDAR,
                        onClick = { viewModel.setSyncMode(SwaraCalendarSyncMode.DEVICE_CALENDAR) },
                        label = {
                            Text(
                                text = if (isHi) "डिवाइस कैलेंडर" else "Device Calendar",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Devices, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("swara_cal_mode_device")
                    )
                }
            }

            // Step 1: Choose Calendar Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isHi) "1. कैलेंडर चुनें" else "1. Choose Calendar",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val accountLabel = state.accountEmail
                            if (!accountLabel.isNullOrBlank()) {
                                Text(
                                    text = accountLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (state.syncMode == SwaraCalendarSyncMode.GOOGLE_CLOUD && state.availableCalendars.isNotEmpty()) {
                                TextButton(
                                    onClick = { showCreateCalendarDialog = true },
                                    enabled = !state.isBusy,
                                    modifier = Modifier.testTag("swara_cal_create_btn")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isHi) "नया" else "New")
                                }
                            }
                            if (state.availableCalendars.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        if (state.syncMode == SwaraCalendarSyncMode.DEVICE_CALENDAR && !state.hasDevicePermission) {
                                            calendarPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.READ_CALENDAR,
                                                    Manifest.permission.WRITE_CALENDAR
                                                )
                                            )
                                        } else {
                                            viewModel.connectAndLoadCalendars(activity)
                                        }
                                    },
                                    enabled = !state.isBusy,
                                    modifier = Modifier.testTag("swara_cal_refresh_btn")
                                ) {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = if (isHi) "कैलेंडर रीफ़्रेश करें" else "Refresh calendars"
                                    )
                                }
                            }
                        }
                    }

                    when {
                        state.isLoadingCalendars || state.isCreatingCalendar -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (state.isCreatingCalendar) {
                                        if (isHi) "नया कैलेंडर बनाया जा रहा है..." else "Creating calendar..."
                                    } else {
                                        if (isHi) "आपके कैलेंडर लोड हो रहे हैं..." else "Loading your calendars..."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        state.availableCalendars.isEmpty() -> {
                            val needsDevicePerm = state.syncMode == SwaraCalendarSyncMode.DEVICE_CALENDAR && !state.hasDevicePermission
                            Text(
                                text = when {
                                    needsDevicePerm -> if (isHi) {
                                        "अपने फ़ोन के Google और स्थानीय कैलेंडर देखने के लिए कैलेंडर अनुमति दें।"
                                    } else {
                                        "Allow Calendar permission to list all Google and local calendars on this device."
                                    }
                                    state.syncMode == SwaraCalendarSyncMode.GOOGLE_CLOUD -> if (isHi) {
                                        "अपने Google Calendar खाते से जुड़ें ताकि आप अपना पसंदीदा कैलेंडर चुन सकें या नया 'Swara Yoga' कैलेंडर बना सकें।"
                                    } else {
                                        "Connect your Google Calendar account to pick any of your calendars or create a dedicated Swara Yoga calendar."
                                    }
                                    else -> if (isHi) {
                                        "डिवाइस पर उपलब्ध कैलेंडर लोड करने के लिए नीचे टैप करें।"
                                    } else {
                                        "Tap below to load writable calendars configured on your device."
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    if (needsDevicePerm) {
                                        calendarPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.READ_CALENDAR,
                                                Manifest.permission.WRITE_CALENDAR
                                            )
                                        )
                                    } else {
                                        viewModel.connectAndLoadCalendars(activity)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(if (needsDevicePerm) "swara_cal_permission_btn" else "swara_cal_connect_btn")
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        needsDevicePerm -> if (isHi) "कैलेंडर अनुमति दें" else "Allow Calendar Access"
                                        state.syncMode == SwaraCalendarSyncMode.GOOGLE_CLOUD -> if (isHi) "Google Calendar जोड़ें व चुनें" else "Connect & Choose Google Calendar"
                                        else -> if (isHi) "कैलेंडर लोड करें" else "Load Device Calendars"
                                    }
                                )
                            }
                        }
                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.availableCalendars.forEach { cal ->
                                    CalendarOptionRow(
                                        option = cal,
                                        selected = cal.id == state.selectedCalendarId,
                                        isHi = isHi,
                                        onSelect = { viewModel.selectCalendar(cal) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Step 2: Select Swara Events (Sunrise, Midday, Sunset, Moonrise, Moonset)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isHi) "2. स्वर योग इवेंट चुनें (5 में से ${state.enabledEvents.size})" else "2. Swara Events to Sync (${state.enabledEvents.size}/5)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SwaraCalendarEventType.entries.forEach { eventType ->
                        val selected = eventType in state.enabledEvents
                        val label = if (isHi) {
                            "${eventType.emoji} ${eventType.titleHi.removeSuffix(" स्वर")}"
                        } else {
                            "${eventType.emoji} ${eventType.titleEn.removeSuffix(" Swara")}"
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.toggleEventType(eventType) },
                            label = { Text(label) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("swara_cal_event_${eventType.key}")
                        )
                    }
                }
            }

            // Step 3: Date Range
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isHi) {
                        "3. दिनांक अवधि (${state.totalSelectedDays} दिन · ${state.startDate} → ${state.endDate})"
                    } else {
                        "3. Date Range (${state.totalSelectedDays} days · ${state.startDate} → ${state.endDate})"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        SwaraCsvRangePreset.TODAY to (if (isHi) "आज" else "Today"),
                        SwaraCsvRangePreset.WEEK_7 to (if (isHi) "7 दिन" else "7 Days"),
                        SwaraCsvRangePreset.PAKSHA_15 to (if (isHi) "15 दिन" else "15 Days"),
                        SwaraCsvRangePreset.MONTH_30 to (if (isHi) "30 दिन" else "30 Days"),
                        SwaraCsvRangePreset.CUSTOM to (if (isHi) "कस्टम" else "Custom")
                    ).forEach { (preset, label) ->
                        FilterChip(
                            selected = state.preset == preset,
                            onClick = { viewModel.selectPreset(preset) },
                            label = { Text(label) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("swara_cal_preset_${preset.name.lowercase()}")
                        )
                    }
                }
                if (state.preset == SwaraCsvRangePreset.CUSTOM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pickingStartDate = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("swara_cal_pick_start")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(state.startDate.toString(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { pickingEndDate = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("swara_cal_pick_end")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(state.endDate.toString(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // Step 4: Reminder
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isHi) "4. कैलेंडर रिमाइंडर" else "4. Calendar Reminder",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        -1 to (if (isHi) "बंद" else "Off"),
                        0 to (if (isHi) "समय पर" else "At time"),
                        5 to (if (isHi) "5 मि." else "5 min"),
                        10 to (if (isHi) "10 मि." else "10 min"),
                        15 to (if (isHi) "15 मि." else "15 min"),
                        30 to (if (isHi) "30 मि." else "30 min")
                    ).forEach { (mins, label) ->
                        FilterChip(
                            selected = state.reminderMinutes == mins,
                            onClick = { viewModel.setReminderMinutes(mins) },
                            label = { Text(label) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("swara_cal_reminder_$mins")
                        )
                    }
                }
            }

            // Feedback Banner (Success or Error)
            if (!state.statusMessage.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("swara_cal_status_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = state.statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("swara_cal_error_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = state.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        if (state.suggestDeviceFallback) {
                            OutlinedButton(
                                onClick = { viewModel.setSyncMode(SwaraCalendarSyncMode.DEVICE_CALENDAR) },
                                modifier = Modifier.testTag("swara_cal_fallback_device_btn")
                            ) {
                                Icon(Icons.Rounded.Devices, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isHi) "डिवाइस कैलेंडर मोड पर जाएँ" else "Switch to Device Calendar")
                            }
                        }
                    }
                }
            }

            // Live Read-Back Verification Confirmation Card (Auto-shown after sync or Check Events tap)
            val verification = state.verificationReport
            if (verification != null) {
                SwaraCalendarVerificationCard(
                    report = verification,
                    enabledEvents = state.enabledEvents,
                    timezone = state.timezone,
                    isHi = isHi,
                    onOpenCalendarApp = {
                        val jumpMs = verification.sampleConfirmedEvents.firstOrNull()?.startTimeMs
                            ?: run {
                                val zone = runCatching { ZoneId.of(state.timezone) }.getOrElse { ZoneId.systemDefault() }
                                state.startDate.atStartOfDay(zone).toInstant().toEpochMilli()
                            }
                        openCalendarAppAtTime(context, jumpMs)
                    }
                )
            }

            // Primary Sync CTA + Check Events in Calendar + Clear Synced Events
            val selectedCalName = state.selectedCalendar?.name ?: state.selectedCalendarName
            val canSync = !state.isBusy && !state.selectedCalendarId.isNullOrBlank() && state.enabledEvents.isNotEmpty()

            Button(
                onClick = { viewModel.syncNow(activity, lang) },
                enabled = canSync,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("swara_cal_sync_now_btn")
            ) {
                if (state.isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(if (isHi) "सिंक व सत्यापन हो रहा है..." else "Syncing & Verifying Events...")
                } else {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (!selectedCalName.isNullOrBlank()) {
                            if (isHi) "'$selectedCalName' में सिंक करें" else "Sync to '$selectedCalName'"
                        } else {
                            if (isHi) "पहले ऊपर कैलेंडर चुनें" else "Choose a Calendar Above to Sync"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!state.selectedCalendarId.isNullOrBlank()) {
                OutlinedButton(
                    onClick = { viewModel.verifySyncedEvents(activity, lang) },
                    enabled = !state.isBusy && state.enabledEvents.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("swara_cal_verify_btn")
                ) {
                    if (state.isVerifying) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isHi) "कैलेंडर में जाँच हो रही है..." else "Checking Calendar Events...")
                    } else {
                        Icon(Icons.Rounded.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isHi) "कैलेंडर में इवेंट की पुष्टि करें" else "Check Events in Calendar",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showClearConfirmDialog = true },
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("swara_cal_clear_btn")
                ) {
                    if (state.isClearing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = if (isHi) "इस अवधि के सिंक किए गए स्वर इवेंट हटाएँ" else "Remove Synced Swara Events in Range",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwaraCalendarVerificationCard(
    report: SwaraCalendarVerificationReport,
    enabledEvents: Set<SwaraCalendarEventType>,
    timezone: String,
    isHi: Boolean,
    onOpenCalendarApp: () -> Unit
) {
    val vedic = LocalVedicColors.current
    val accentColor = when {
        report.isFullyConfirmed -> vedic.auspicious
        report.isPartiallyConfirmed -> vedic.caution
        else -> MaterialTheme.colorScheme.error
    }
    val containerColor = when {
        report.isFullyConfirmed -> vedic.auspiciousContainer.copy(alpha = 0.65f)
        report.isPartiallyConfirmed -> vedic.cautionContainer.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
    }
    val headlineText = when {
        report.isFullyConfirmed -> if (isHi) {
            "पुष्टिकृत: ${report.confirmedCount}/${report.expectedCount} इवेंट '${report.calendarName}' में जुड़े हैं"
        } else {
            "Confirmed: ${report.confirmedCount}/${report.expectedCount} events added in '${report.calendarName}'"
        }
        report.isPartiallyConfirmed -> if (isHi) {
            "आंशिक पुष्टि: ${report.confirmedCount}/${report.expectedCount} इवेंट मिले · ${report.missingCount} बाकी"
        } else {
            "Partially Synced: ${report.confirmedCount}/${report.expectedCount} found · ${report.missingCount} missing"
        }
        else -> if (isHi) {
            "अभी तक नहीं जुड़ा: '${report.calendarName}' में 0/${report.expectedCount} इवेंट मिले"
        } else {
            "Not Added Yet: 0/${report.expectedCount} Swara events found in '${report.calendarName}'"
        }
    }

    val zone = remember(timezone) {
        runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.of("Asia/Kolkata") }
    }
    val eventTimeFormatter = remember(isHi) {
        DateTimeFormatter.ofPattern("dd MMM · hh:mm a", if (isHi) Locale.forLanguageTag("hi-IN") else Locale.ENGLISH)
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("swara_cal_verification_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (report.isFullyConfirmed) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headlineText,
                        style = MaterialTheme.typography.titleSmall,
                        color = accentColor,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (isHi) {
                            "सीधे आपके कैलेंडर से पढ़कर सत्यापित किया गया"
                        } else {
                            "Verified directly by reading back from your calendar"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Per-event-type confirmed counts
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SwaraCalendarEventType.entries
                    .filter { it in enabledEvents || (report.confirmedByType[it] ?: 0) > 0 }
                    .forEach { type ->
                        val count = report.confirmedByType[type] ?: 0
                        val typeLabel = if (isHi) type.titleHi.removeSuffix(" स्वर") else type.titleEn.removeSuffix(" Swara")
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(
                                1.dp,
                                if (count > 0) accentColor.copy(alpha = 0.40f) else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Text(
                                text = "${type.emoji} $typeLabel: $count",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (count > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
            }

            // Sample of real events confirmed in the calendar
            if (report.sampleConfirmedEvents.isNotEmpty()) {
                HorizontalDivider(color = accentColor.copy(alpha = 0.22f))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isHi) "कैलेंडर में मिले इवेंट (नमूना):" else "Confirmed Events in Calendar:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    report.sampleConfirmedEvents.take(5).forEach { ev ->
                        val timeText = remember(ev.startTimeMs, zone, eventTimeFormatter) {
                            Instant.ofEpochMilli(ev.startTimeMs).atZone(zone).format(eventTimeFormatter)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ev.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    if (report.confirmedCount > 5) {
                        Text(
                            text = if (isHi) {
                                "+ ${report.confirmedCount - 5} और पुष्टिकृत इवेंट"
                            } else {
                                "+ ${report.confirmedCount - 5} more confirmed events"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenCalendarApp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("swara_cal_open_app_btn")
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isHi) "कैलेंडर ऐप में देखें" else "Open Calendar App")
            }
        }
    }
}

private fun openCalendarAppAtTime(context: Context, timeMs: Long) {
    val calendarUri = CalendarContract.CONTENT_URI.buildUpon()
        .appendPath("time")
        .appendPath(timeMs.toString())
        .build()
    val nativeIntent = Intent(Intent.ACTION_VIEW, calendarUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val openedNative = runCatching {
        context.startActivity(nativeIntent)
        true
    }.getOrDefault(false)
    if (!openedNative) {
        runCatching {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://calendar.google.com")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        }
    }
}

@Composable
private fun CalendarOptionRow(
    option: CalendarOption,
    selected: Boolean,
    isHi: Boolean,
    onSelect: () -> Unit
) {
    val dotColor = remember(option.colorHex) {
        parseHexColorOrNull(option.colorHex)
    } ?: MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onSelect)
            .minimumInteractiveComponentSize()
            .testTag("swara_cal_option_${option.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = option.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (option.isPrimary) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (isHi) "मुख्य" else "Primary",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                if (option.accountName.isNotBlank()) {
                    Text(
                        text = option.accountName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            RadioButton(
                selected = selected,
                onClick = onSelect
            )
        }
    }
}

private fun parseHexColorOrNull(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return runCatching {
        Color(android.graphics.Color.parseColor(hex.trim()))
    }.getOrNull()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
