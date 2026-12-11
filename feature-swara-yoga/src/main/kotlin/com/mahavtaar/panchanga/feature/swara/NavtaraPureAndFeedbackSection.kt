package com.mahavtaar.panchanga.feature.swara

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.NavtaraFeedbackRating
import com.mahavtaar.panchanga.domain.model.NavtaraResult
import com.mahavtaar.panchanga.domain.model.PanchangaSnapshot
import com.mahavtaar.panchanga.domain.model.PendingNavtaraFeedbackPrompt
import com.mahavtaar.panchanga.ui.components.AtmosphericHeroCard
import com.mahavtaar.panchanga.ui.components.EventStartEndDateTimeView
import com.mahavtaar.panchanga.ui.components.PanchangaCard
import com.mahavtaar.panchanga.ui.components.StatusPill
import com.mahavtaar.panchanga.ui.localization.LocalAppLanguage
import com.mahavtaar.panchanga.ui.localization.LocalStrings
import com.mahavtaar.panchanga.ui.localization.VedicLocalizer
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors

@Composable
internal fun NavtaraPureStatusCard(
    birthNakshatra: Int,
    todayRes: NavtaraResult,
    snapshot: PanchangaSnapshot?
) {
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val vedic = LocalVedicColors.current
    val accent = when {
        todayRes.isAuspicious -> vedic.auspicious
        todayRes.isNeutral -> vedic.caution
        else -> vedic.inauspicious
    }
    val container = when {
        todayRes.isAuspicious -> vedic.auspiciousContainer
        todayRes.isNeutral -> vedic.cautionContainer
        else -> vedic.inauspiciousContainer
    }
    val activeSeg = snapshot?.nakshatra?.firstOrNull { it.number == todayRes.targetNakshatraIndex }
        ?: snapshot?.nakshatra?.firstOrNull()

    AtmosphericHeroCard(
        accentBorder = accent.copy(alpha = 0.55f),
        modifier = Modifier.testTag("navtara_pure_status_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isHi) {
                        "जन्म नक्षत्र: $birthNakshatra. ${VedicLocalizer.nakshatraNameByNumber(birthNakshatra, lang)}"
                    } else {
                        "Janma Nakshatra: $birthNakshatra. ${VedicLocalizer.nakshatraNameByNumber(birthNakshatra, lang)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isHi) todayRes.taraNameHi else todayRes.taraNameEn,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            StatusPill(
                label = if (isHi) todayRes.natureHi else todayRes.natureEn,
                textColor = accent,
                containerColor = container
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = if (isHi) {
                "वर्तमान गोचर नक्षत्र: ${VedicLocalizer.nakshatraNameByNumber(todayRes.targetNakshatraIndex, lang)}"
            } else {
                "Active Transit Nakshatra: ${VedicLocalizer.nakshatraNameByNumber(todayRes.targetNakshatraIndex, lang)}"
            },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        val startMs = activeSeg?.startTimeMs
        val endMs = activeSeg?.endTimeMs
        val tz = snapshot?.timezone
        if (startMs != null && endMs != null && !tz.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            EventStartEndDateTimeView(
                startText = VedicLocalizer.formatDateTimeWithSeconds(startMs, tz, lang),
                endText = VedicLocalizer.formatDateTimeWithSeconds(endMs, tz, lang),
                accentColor = accent,
                compact = true
            )
        }
    }
}

@Composable
internal fun NavtaraEndOfNakshatraFeedbackBanner(
    prompt: PendingNavtaraFeedbackPrompt,
    timezone: String,
    onGiveFeedback: () -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val nakName = VedicLocalizer.nakshatraName(prompt.nakshatraNumber, prompt.nakshatraName, lang)
    val taraName = if (isHi) prompt.taraResult.taraNameHi else prompt.taraResult.taraNameEn
    val endStr = VedicLocalizer.formatDateTimeWithSeconds(prompt.endedAtMs, timezone, lang)

    PanchangaCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.testTag("navtara_end_feedback_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.RateReview,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (prompt.isEndingSoon) {
                        if (isHi) "नक्षत्र समाप्त होने वाला है · फीडबैक दें" else "Nakshatra Ending Soon · Share Feedback"
                    } else {
                        if (isHi) "नक्षत्र समाप्त हुआ · आपका दिन कैसा रहा?" else "Nakshatra Ended · How Was Your Day?"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "$nakName · $taraName ($endStr)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onGiveFeedback,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 46.dp)
                    .testTag("navtara_banner_give_feedback_btn")
            ) {
                Text(if (isHi) "फीडबैक दें" else "Give Feedback")
            }
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 46.dp)
                    .testTag("navtara_banner_later_btn")
            ) {
                Text(if (isHi) "बाद में" else "Later")
            }
        }
    }
}

@Composable
internal fun NavtaraFeedbackReminderToggleCard(
    reminderEnabled: Boolean,
    onToggleReminder: (Boolean) -> Unit,
    onLogFeedbackNow: () -> Unit,
    canLogFeedback: Boolean
) {
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI

    PanchangaCard(modifier = Modifier.testTag("navtara_feedback_reminder_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = if (isHi) "नक्षत्र समाप्ति फीडबैक रिमाइंडर" else "End-of-Nakshatra Feedback Reminder",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isHi) {
                            "जब नक्षत्र समाप्त होगा, ऐप पूछेगा कि आपका दिन कैसा रहा"
                        } else {
                            "Asks how your day went when the active Nakshatra finishes"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = reminderEnabled,
                onCheckedChange = onToggleReminder,
                modifier = Modifier.testTag("navtara_feedback_reminder_switch")
            )
        }

        if (canLogFeedback) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onLogFeedbackNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .testTag("navtara_log_today_feedback_btn")
            ) {
                Icon(Icons.Rounded.RateReview, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isHi) "आज का दिन फीडबैक दर्ज करें" else "Submit Today's Day Feedback")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NavtaraEndOfNakshatraFeedbackDialog(
    prompt: PendingNavtaraFeedbackPrompt,
    timezone: String,
    onDismissLater: () -> Unit,
    onSave: (NavtaraFeedbackRating, String) -> Unit
) {
    val lang = LocalAppLanguage.current
    val isHi = lang == AppLanguage.HINDI
    val strings = LocalStrings.current
    val vedic = LocalVedicColors.current
    var selectedRating by remember(prompt.windowKey) { mutableStateOf(NavtaraFeedbackRating.AUSPICIOUS) }
    var note by remember(prompt.windowKey) { mutableStateOf("") }

    val nakName = VedicLocalizer.nakshatraName(prompt.nakshatraNumber, prompt.nakshatraName, lang)
    val taraName = if (isHi) prompt.taraResult.taraNameHi else prompt.taraResult.taraNameEn
    val endTimeStr = VedicLocalizer.formatDateTimeWithSeconds(prompt.endedAtMs, timezone, lang)

    AlertDialog(
        onDismissRequest = onDismissLater,
        modifier = Modifier.testTag("navtara_end_feedback_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Stars,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (isHi) "आपका यह दिन कैसा रहा?" else "How Was Your Day?",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "$nakName · $taraName",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isHi) "समाप्ति: $endTimeStr" else "Ended: $endTimeStr",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = if (isHi) {
                        "यह नक्षत्र समाप्त हो गया है। कृपया अपना अनुभव चुनें:"
                    } else {
                        "This Nakshatra cycle has concluded. Please rate how your day went:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NavtaraFeedbackRating.entries.forEach { rating ->
                        FilterChip(
                            selected = selectedRating == rating,
                            onClick = { selectedRating = rating },
                            label = {
                                Text(
                                    text = "${rating.emoji} ${if (isHi) rating.labelHi else rating.labelEn}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("navtara_end_feedback_rating_${rating.name}")
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = {
                        Text(if (isHi) "दिन का अनुभव (वैकल्पिक)" else "Day Notes (optional)")
                    },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("navtara_end_feedback_note_input")
                )

                val accent = when (selectedRating) {
                    NavtaraFeedbackRating.AUSPICIOUS -> vedic.auspicious
                    NavtaraFeedbackRating.NEUTRAL -> vedic.caution
                    NavtaraFeedbackRating.CAUTION -> vedic.inauspicious
                }
                Text(
                    text = "${selectedRating.emoji} ${if (isHi) selectedRating.labelHi else selectedRating.labelEn}",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedRating, note.trim()) },
                modifier = Modifier.testTag("navtara_end_feedback_save_btn")
            ) {
                Text(if (isHi) "फीडबैक सेव करें" else "Save Feedback")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismissLater,
                modifier = Modifier.testTag("navtara_end_feedback_later_btn")
            ) {
                Text(if (isHi) "बाद में" else "Later")
            }
        }
    )
}
