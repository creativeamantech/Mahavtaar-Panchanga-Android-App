package com.mahavtaar.panchanga.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mahavtaar.panchanga.domain.model.HealthActionType
import com.mahavtaar.panchanga.domain.model.HealthCheckLevel
import com.mahavtaar.panchanga.domain.model.NotificationHealthCheckItem
import com.mahavtaar.panchanga.domain.model.NotificationHealthReport
import com.mahavtaar.panchanga.ui.components.PanchangaCard
import com.mahavtaar.panchanga.ui.localization.PanchangaStrings
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors

@Composable
fun NotificationHealthCheckCard(
    report: NotificationHealthReport?,
    isRunning: Boolean,
    isHindi: Boolean,
    strings: PanchangaStrings,
    onRunCheck: () -> Unit,
    onAction: (HealthActionType) -> Unit
) {
    val vedic = LocalVedicColors.current
    var expanded by remember(report?.overallLevel) {
        mutableStateOf(report != null && report.overallLevel != HealthCheckLevel.PASS)
    }

    val statusColor: Color
    val statusContainer: Color
    val statusLabel: String
    when (report?.overallLevel) {
        HealthCheckLevel.CRITICAL -> {
            statusColor = vedic.inauspicious
            statusContainer = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
            statusLabel = strings.notifHealthStatusBlocked
        }
        HealthCheckLevel.WARNING -> {
            statusColor = vedic.caution
            statusContainer = vedic.cautionContainer.copy(alpha = 0.7f)
            statusLabel = strings.notifHealthStatusWarning
        }
        else -> {
            statusColor = vedic.auspicious
            statusContainer = vedic.auspiciousContainer.copy(alpha = 0.7f)
            statusLabel = strings.notifHealthStatusReady
        }
    }

    PanchangaCard(
        modifier = Modifier.testTag("notif_health_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(statusContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.notifHealthCheckTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                val summaryLine = if (report == null) {
                    if (isHindi) "अनुमति, चैनल, शांत समय व TTS की जाँच करें"
                    else "Verify permissions, channels, Quiet Hours & voice readiness"
                } else {
                    val passCount = report.checks.count { it.level == HealthCheckLevel.PASS }
                    val total = report.checks.size
                    if (isHindi) {
                        "$passCount/$total जाँच सही · ${report.scheduledCount} अलर्ट (${report.distinctScheduledTypesCount} प्रकार)"
                    } else {
                        "$passCount/$total checks passed · ${report.scheduledCount} queued (${report.distinctScheduledTypesCount} types)"
                    }
                }
                Text(
                    text = summaryLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (report != null) {
                Surface(
                    color = statusContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onRunCheck,
                enabled = !isRunning,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("notif_health_run_btn")
            ) {
                if (isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = strings.notifHealthCheckRunButton,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (report != null && report.checks.isNotEmpty()) {
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("notif_health_toggle_expand")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (isHindi) "विस्तार बदलें" else "Toggle diagnostics details"
                    )
                }
            }
        }

        AnimatedVisibility(visible = expanded && report != null && report.checks.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                report?.checks.orEmpty().forEach { item ->
                    HealthCheckRow(
                        item = item,
                        isHindi = isHindi,
                        onAction = onAction
                    )
                }
            }
        }
    }
}

@Composable
private fun HealthCheckRow(
    item: NotificationHealthCheckItem,
    isHindi: Boolean,
    onAction: (HealthActionType) -> Unit
) {
    val vedic = LocalVedicColors.current
    val icon = when (item.level) {
        HealthCheckLevel.PASS -> Icons.Rounded.CheckCircle
        HealthCheckLevel.WARNING -> Icons.Rounded.WarningAmber
        HealthCheckLevel.CRITICAL -> Icons.Rounded.Info
    }
    val tint = when (item.level) {
        HealthCheckLevel.PASS -> vedic.auspicious
        HealthCheckLevel.WARNING -> vedic.caution
        HealthCheckLevel.CRITICAL -> vedic.inauspicious
    }
    val actionLabel = if (isHindi) item.actionLabelHi else item.actionLabelEn

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("notif_health_row_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (isHindi) item.titleHi else item.titleEn,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isHindi) item.detailHi else item.detailEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (item.actionType != HealthActionType.NONE && !actionLabel.isNullOrBlank()) {
                Button(
                    onClick = { onAction(item.actionType) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("notif_health_action_${item.id}")
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
