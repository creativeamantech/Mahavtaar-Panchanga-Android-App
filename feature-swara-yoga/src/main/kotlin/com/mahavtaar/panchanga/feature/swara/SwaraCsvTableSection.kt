package com.mahavtaar.panchanga.feature.swara

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.SwaraCsvRangePreset
import com.mahavtaar.panchanga.domain.model.SwaraCsvRow
import com.mahavtaar.panchanga.domain.model.SwaraNadi
import com.mahavtaar.panchanga.ui.components.PanchangaCard
import com.mahavtaar.panchanga.ui.localization.LocalAppLanguage
import com.mahavtaar.panchanga.ui.theme.AstronomyMonoFont
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Interactive Swara Yoga multi-day table (Date, Sunrise, Midday, Sunset, Moonrise, Moonset
 * with exact times and Nadi polarity) plus one-tap Save CSV, Share CSV, and Copy CSV actions.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SwaraCsvTableSection(
    csvState: SwaraCsvTableState,
    locationName: String,
    onEnsureLoaded: () -> Unit,
    onSelectPreset: (SwaraCsvRangePreset) -> Unit,
    onSelectCustomDates: (LocalDate, LocalDate) -> Unit,
    onBuildCsv: (AppLanguage) -> String,
    suggestedFileName: () -> String,
    onStatusMessage: (String) -> Unit,
    onOpenCalendarSync: () -> Unit = {}
) {
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val context = LocalContext.current

    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onEnsureLoaded()
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val csvText = onBuildCsv(lang)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csvText.toByteArray(Charsets.UTF_8))
                } ?: error("Output stream unavailable")
            }.onSuccess {
                onStatusMessage(
                    if (isHi) "स्वर योग CSV फ़ाइल सहेजी गई (${csvState.rows.size} दिन)।"
                    else "Swara Yoga CSV saved (${csvState.rows.size} days)."
                )
            }.onFailure { err ->
                onStatusMessage(
                    if (isHi) "CSV सहेजने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}"
                    else "Failed to save CSV: ${err.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    if (pickingStartDate || pickingEndDate) {
        val initialDate = if (pickingStartDate) csvState.startDate else csvState.endDate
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
                        val selectedMs = pickerState.selectedDateMillis
                        if (selectedMs != null) {
                            val picked = Instant.ofEpochMilli(selectedMs).atZone(ZoneOffset.UTC).toLocalDate()
                            if (pickingStartDate) {
                                onSelectCustomDates(picked, csvState.endDate)
                            } else {
                                onSelectCustomDates(csvState.startDate, picked)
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("swara_csv_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Range selector & Export toolbar card
        PanchangaCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TableChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHi) "स्वर योग तालिका एवं CSV निर्यात" else "Swara Yoga Table & CSV Export",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isHi) {
                            "$locationName · सूर्योदय, मध्याह्न, सूर्यास्त, चन्द्रोदय व चन्द्रास्त नाड़ी समय"
                        } else {
                            "$locationName · Sunrise, Midday, Sunset, Moonrise & Moonset Nadi times"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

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
                        selected = csvState.preset == preset,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(label) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("swara_csv_preset_${preset.name.lowercase()}")
                    )
                }
            }

            if (csvState.preset == SwaraCsvRangePreset.CUSTOM) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { pickingStartDate = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("swara_csv_pick_start")
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(csvState.startDate.toString(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { pickingEndDate = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("swara_csv_pick_end")
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(csvState.endDate.toString(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))

            val exportEnabled = !csvState.isGenerating && csvState.rows.isNotEmpty()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { saveCsvLauncher.launch(suggestedFileName()) },
                    enabled = exportEnabled,
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("swara_csv_save_btn")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isHi) "CSV सहेजें" else "Save CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        shareCsvFile(
                            context = context,
                            fileName = suggestedFileName(),
                            csvContent = onBuildCsv(lang),
                            chooserTitle = if (isHi) "स्वर योग CSV साझा करें" else "Share Swara Yoga CSV",
                            onFeedback = onStatusMessage,
                            isHi = isHi
                        )
                    },
                    enabled = exportEnabled,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("swara_csv_share_btn")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (isHi) "शेयर" else "Share", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Swara Yoga CSV", onBuildCsv(lang)))
                        onStatusMessage(
                            if (isHi) "CSV क्लिपबोर्ड पर कॉपी हो गया (${csvState.rows.size} पंक्तियाँ)।"
                            else "CSV copied to clipboard (${csvState.rows.size} rows)."
                        )
                    },
                    enabled = exportEnabled,
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("swara_csv_copy_btn")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isHi) "कॉपी" else "Copy", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenCalendarSync,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("swara_csv_calendar_sync_btn")
            ) {
                Icon(Icons.Rounded.EventAvailable, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isHi) {
                        "Google Calendar में सिंक करें (कैलेंडर चुनें)"
                    } else {
                        "Sync to Google Calendar (Choose Calendar)"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Preview Table Card
        when {
            csvState.isGenerating -> {
                PanchangaCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (isHi) "दृक् गणित से स्वर तालिका तैयार हो रही है..." else "Computing Swara Nadi schedule...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            !csvState.errorMessage.isNullOrBlank() -> {
                PanchangaCard {
                    Text(
                        text = csvState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            csvState.rows.isNotEmpty() -> {
                SwaraEditorialTableCard(rows = csvState.rows, isHi = isHi)
            }
        }
    }
}

@Composable
private fun SwaraEditorialTableCard(
    rows: List<SwaraCsvRow>,
    isHi: Boolean
) {
    val hScroll = rememberScrollState()
    val dateColW = 114.dp
    val eventColW = 132.dp

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("swara_csv_table_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isHi) "दिनांकवार स्वर तालिका (${rows.size} दिन)" else "Date-wise Swara Schedule (${rows.size} days)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isHi) "← स्वाइप करें →" else "← Swipe →",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(hScroll)
            ) {
                // Header Row
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .padding(vertical = 10.dp, horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeaderCell(if (isHi) "दिनांक" else "Date", dateColW)
                    HeaderCell(if (isHi) "सूर्योदय" else "Sunrise", eventColW)
                    HeaderCell(if (isHi) "मध्याह्न" else "Midday", eventColW)
                    HeaderCell(if (isHi) "सूर्यास्त" else "Sunset", eventColW)
                    HeaderCell(if (isHi) "चन्द्रोदय" else "Moonrise", eventColW)
                    HeaderCell(if (isHi) "चन्द्रास्त" else "Moonset", eventColW)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                rows.forEachIndexed { idx, row ->
                    val rowBg = if (idx % 2 == 1) {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                    Row(
                        modifier = Modifier
                            .background(rowBg)
                            .padding(vertical = 9.dp, horizontal = 10.dp)
                            .testTag("swara_csv_row_${row.dateIso}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.width(dateColW)) {
                            Text(
                                text = row.dateIso,
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = AstronomyMonoFont,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = row.weekday.take(3) + " · " + row.tithiName.take(12),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        EventNadiCell(row.sunriseTime, row.sunriseNadi, eventColW, isHi)
                        EventNadiCell(row.middayTime, row.middayNadi, eventColW, isHi)
                        EventNadiCell(row.sunsetTime, row.sunsetNadi, eventColW, isHi)
                        EventNadiCell(row.moonriseTime, row.moonriseNadi, eventColW, isHi)
                        EventNadiCell(row.moonsetTime, row.moonsetNadi, eventColW, isHi)
                    }
                    if (idx < rows.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(label: String, width: Dp) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .width(width)
            .padding(end = 6.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun EventNadiCell(
    time: String?,
    nadi: SwaraNadi?,
    width: Dp,
    isHi: Boolean
) {
    val vedic = LocalVedicColors.current
    Column(
        modifier = Modifier
            .width(width)
            .padding(end = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (time.isNullOrBlank() || nadi == null) {
            Text(
                text = "—",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val accent = when (nadi) {
                SwaraNadi.IDA -> vedic.idaNadi
                SwaraNadi.PINGALA -> vedic.pingalaNadi
                SwaraNadi.SUSHUMNA -> vedic.sushumnaNadi
            }
            val nadiLabel = when (nadi) {
                SwaraNadi.IDA -> if (isHi) "इड़ा" else "Ida"
                SwaraNadi.PINGALA -> if (isHi) "पिंगला" else "Pingala"
                SwaraNadi.SUSHUMNA -> if (isHi) "सुषुम्णा" else "Sushumna"
            }
            Text(
                text = time,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = AstronomyMonoFont,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = accent.copy(alpha = 0.14f)
            ) {
                Text(
                    text = nadiLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    maxLines = 1
                )
            }
        }
    }
}

private fun shareCsvFile(
    context: Context,
    fileName: String,
    csvContent: String,
    chooserTitle: String,
    onFeedback: (String) -> Unit,
    isHi: Boolean
) {
    val sharedViaFile = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(csvContent, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }.isSuccess

    if (!sharedViaFile) {
        runCatching {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                putExtra(Intent.EXTRA_TEXT, csvContent)
            }
            context.startActivity(Intent.createChooser(fallback, chooserTitle))
        }.onFailure { err ->
            onFeedback(
                if (isHi) "CSV साझा करने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}"
                else "Unable to share CSV: ${err.localizedMessage ?: "Unknown error"}"
            )
        }
    }
}
