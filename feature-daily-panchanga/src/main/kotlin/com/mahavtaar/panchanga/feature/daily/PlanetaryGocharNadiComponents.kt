package com.mahavtaar.panchanga.feature.daily

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.PlanetPosition
import com.mahavtaar.panchanga.domain.model.PlanetTransitionEvent
import com.mahavtaar.panchanga.domain.model.SwaraNadi
import com.mahavtaar.panchanga.ui.components.EventStartEndDateTimeView
import com.mahavtaar.panchanga.ui.components.StatusPill
import com.mahavtaar.panchanga.ui.components.SwaraNadiBadge
import com.mahavtaar.panchanga.ui.localization.LocalAppLanguage
import com.mahavtaar.panchanga.ui.localization.VedicGlossaryCatalog
import com.mahavtaar.panchanga.ui.localization.VedicLocalizer
import com.mahavtaar.panchanga.ui.theme.LocalVedicColors

/**
 * Duration (1 hour) during which the entering Gochar's Nadi governs Swara Yoga
 * starting from the exact ingress instant (`[ingressMs, ingressMs + 1 hr]`).
 */
internal const val GOCHAR_NADI_WINDOW_MS: Long = 3_600_000L

internal fun resolveGocharWindow(transit: PlanetTransitionEvent): Pair<Long, Long> {
    val startMs = transit.gocharSwaraWindow?.startTimeMs ?: transit.timestampMs
    val endMs = transit.gocharSwaraWindow?.endTimeMs ?: (startMs + GOCHAR_NADI_WINDOW_MS)
    return startMs to endMs
}

internal fun isGocharWindowActive(transit: PlanetTransitionEvent, nowMs: Long): Boolean {
    val (startMs, endMs) = resolveGocharWindow(transit)
    return nowMs in startMs..endMs
}

internal fun resolveTransitGocharNadi(transit: PlanetTransitionEvent, lang: AppLanguage): SwaraNadi? {
    return transit.gocharNadi ?: transit.toRasiNumber?.let { VedicGlossaryCatalog.rasiNadiBadge(it, lang).second }
}

@Composable
internal fun nadiAccentColor(nadi: SwaraNadi): Color {
    val vedic = LocalVedicColors.current
    return when (nadi) {
        SwaraNadi.IDA -> vedic.idaNadi
        SwaraNadi.PINGALA -> vedic.pingalaNadi
        SwaraNadi.SUSHUMNA -> vedic.sushumnaNadi
    }
}

@Composable
internal fun GocharNadiRuleBanner(
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val title = if (lang == AppLanguage.HINDI) {
        "गोचर नाड़ी नियम · प्रारंभ से 1 घंटा"
    } else {
        "Gochar Nadi Rule · 1 Hour from Ingress"
    }
    val body = if (lang == AppLanguage.HINDI) {
        "जब नया गोचर प्रारंभ होता है, तब प्रारंभ से 1 घंटे तक नए गोचर की नाड़ी चलती है — समाप्त होने वाली राशि की नहीं।"
    } else {
        "When a new Gochar begins, the entering Gochar's Nadi runs for 1 hour from exact ingress — never the ending sign's Nadi."
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("gochar_nadi_rule_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun ActiveGocharNadiSpotlightCard(
    activeTransits: List<PlanetTransitionEvent>,
    nowMs: Long,
    timezone: String,
    modifier: Modifier = Modifier
) {
    if (activeTransits.isEmpty()) return
    val lang = LocalAppLanguage.current
    val vedic = LocalVedicColors.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = vedic.auspiciousContainer.copy(alpha = 0.48f),
        border = BorderStroke(1.2.dp, vedic.auspicious.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("active_gochar_nadi_spotlight")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (lang == AppLanguage.HINDI) {
                        "● सक्रिय गोचर नाड़ी (प्रारंभ से 1 घंटा)"
                    } else {
                        "● LIVE Gochar Nadi (1 Hr from Start)"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = vedic.auspicious
                )
            }
            activeTransits.forEach { tr ->
                val (startMs, endMs) = resolveGocharWindow(tr)
                val remaining = VedicGlossaryCatalog.formatLiveCountdown((endMs - nowMs).coerceAtLeast(0L), lang)
                val planetName = VedicLocalizer.planetName(tr.planetId, tr.planetName, lang)
                val toDisplay = VedicLocalizer.transitValue(tr.type, tr.toValue, tr.toSanskrit, lang)
                val gocharNadi = resolveTransitGocharNadi(tr, lang)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${tr.symbol} $planetName → $toDisplay",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            StatusPill(
                                label = if (lang == AppLanguage.HINDI) "शेष $remaining" else "$remaining left",
                                textColor = vedic.auspicious,
                                containerColor = vedic.auspiciousContainer
                            )
                        }
                        gocharNadi?.let { nadi ->
                            SwaraNadiBadge(nadi = nadi)
                        }
                        EventStartEndDateTimeView(
                            startText = VedicLocalizer.formatDateTimeWithSeconds(startMs, timezone, lang),
                            endText = VedicLocalizer.formatDateTimeWithSeconds(endMs, timezone, lang),
                            accentColor = gocharNadi?.let { nadiAccentColor(it) } ?: vedic.auspicious,
                            compact = true
                        )
                    }
                }
            }
        }
    }
}

/**
 * Organized current-vs-next Gochar Nadi block for a Navagraha card.
 * Emphasizes the active 1-hour Gochar Nadi if ingress just started,
 * or clearly highlights the upcoming Next Gochar Nadi (and dims an ending sign).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlanetGocharNadiSummaryBlock(
    planet: PlanetPosition,
    activeRasiGochar: PlanetTransitionEvent?,
    nextRasi: PlanetTransitionEvent?,
    nowMs: Long,
    timezone: String,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val vedic = LocalVedicColors.current
    val currentRasiText = VedicLocalizer.rasiName(planet.rasiNumber, planet.rasi, lang)
    val (_, currentNadi) = VedicGlossaryCatalog.rasiNadiBadge(planet.rasiNumber, lang)

    val nextRasiNum = nextRasi?.toRasiNumber ?: planet.resolvedNextRasiNumber
    val nextRasiText = VedicLocalizer.rasiNameByZeroIndex((nextRasiNum - 1).coerceIn(0, 11), lang)
    val nextGocharNadi = nextRasi?.let { resolveTransitGocharNadi(it, lang) }
        ?: VedicGlossaryCatalog.rasiNadiBadge(nextRasiNum, lang).second
    val nextAccent = nadiAccentColor(nextGocharNadi)

    val isEndingSoon = activeRasiGochar == null && (
        planet.progressPercent >= 85 ||
            (nextRasi != null && (nextRasi.timestampMs - nowMs) in 0L..(24L * 3_600_000L))
        )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("planet_gochar_nadi_block_${planet.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (activeRasiGochar != null) {
            val (startMs, endMs) = resolveGocharWindow(activeRasiGochar)
            val remaining = VedicGlossaryCatalog.formatLiveCountdown((endMs - nowMs).coerceAtLeast(0L), lang)
            val activeNadi = resolveTransitGocharNadi(activeRasiGochar, lang) ?: currentNadi
            val activeAccent = nadiAccentColor(activeNadi)

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = vedic.auspiciousContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.2.dp, vedic.auspicious.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("planet_active_gochar_window_${planet.id}")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (lang == AppLanguage.HINDI) {
                                "● सक्रिय गोचर नाड़ी (1 घं)"
                            } else {
                                "● Active Gochar Nadi (1 Hr)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = vedic.auspicious
                        )
                        StatusPill(
                            label = if (lang == AppLanguage.HINDI) "शेष $remaining" else "$remaining left",
                            textColor = vedic.auspicious,
                            containerColor = vedic.auspiciousContainer
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SwaraNadiBadge(nadi = activeNadi)
                        Text(
                            text = currentRasiText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                    EventStartEndDateTimeView(
                        startText = VedicLocalizer.formatDateTimeWithSeconds(startMs, timezone, lang),
                        endText = VedicLocalizer.formatDateTimeWithSeconds(endMs, timezone, lang),
                        accentColor = activeAccent,
                        compact = true
                    )
                }
            }
        }

        // Structured 2-column Current Rashi vs Next Gochar Nadi comparison
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Left: Current Sign Nadi (subdued when sign is ending soon)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isEndingSoon) {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isEndingSoon) {
                        vedic.caution.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = when {
                            isEndingSoon && lang == AppLanguage.HINDI -> "समाप्त हो रही राशि"
                            isEndingSoon -> "Ending Sign"
                            lang == AppLanguage.HINDI -> "वर्तमान राशि"
                            else -> "Current Sign"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isEndingSoon) vedic.caution else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = currentRasiText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isEndingSoon) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isEndingSoon) {
                        Text(
                            text = if (lang == AppLanguage.HINDI) {
                                "${VedicLocalizer.nadiBadgeLabel(currentNadi, lang)} · न चलाएँ"
                            } else {
                                "${VedicLocalizer.nadiBadgeLabel(currentNadi, lang)} · Ending"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        SwaraNadiBadge(nadi = currentNadi)
                    }
                }
            }

            // Right: Next Gochar Nadi (highlighted)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = nextAccent.copy(alpha = if (isEndingSoon) 0.14f else 0.08f),
                border = BorderStroke(
                    width = if (isEndingSoon) 1.4.dp else 1.dp,
                    color = nextAccent.copy(alpha = if (isEndingSoon) 0.65f else 0.4f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("planet_next_gochar_nadi_${planet.id}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (lang == AppLanguage.HINDI) {
                            "अगला गोचर नाड़ी (1 घं)"
                        } else {
                            "Next Gochar Nadi (1 Hr)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = nextAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "→ $nextRasiText",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    SwaraNadiBadge(nadi = nextGocharNadi)
                }
            }
        }

        // Exact 1-Hour Upcoming Gochar Nadi Window strip when ingress is within scan horizon
        if (nextRasi != null) {
            val (startMs, endMs) = resolveGocharWindow(nextRasi)
            val countdown = VedicGlossaryCatalog.formatLiveCountdown((startMs - nowMs).coerceAtLeast(0L), lang)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                border = BorderStroke(1.dp, nextAccent.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("planet_next_gochar_window_${planet.id}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (lang == AppLanguage.HINDI) {
                                "अगला गोचर नाड़ी काल (प्रारंभ से +1 घं)"
                            } else {
                                "Next Gochar Nadi Window (+1 Hr)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = nextAccent,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = countdown,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    EventStartEndDateTimeView(
                        startText = VedicLocalizer.formatDateTimeWithSeconds(startMs, timezone, lang),
                        endText = VedicLocalizer.formatDateTimeWithSeconds(endMs, timezone, lang),
                        accentColor = nextAccent,
                        compact = true
                    )
                }
            }
        }
    }
}

/**
 * Reusable 1-hour Gochar Nadi window panel for TransitDetailCard and GrahaInspectorSheet.
 */
@Composable
internal fun TransitGocharWindowBox(
    transit: PlanetTransitionEvent,
    nowMs: Long,
    timezone: String,
    titleOverride: String? = null,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val vedic = LocalVedicColors.current
    val gocharNadi = resolveTransitGocharNadi(transit, lang) ?: return
    val (startMs, endMs) = resolveGocharWindow(transit)
    val isActive = nowMs in startMs..endMs
    val accent = if (isActive) vedic.auspicious else nadiAccentColor(gocharNadi)
    val toDisplay = VedicLocalizer.transitValue(transit.type, transit.toValue, transit.toSanskrit, lang)

    val heading = titleOverride ?: if (isActive) {
        if (lang == AppLanguage.HINDI) {
            "● सक्रिय गोचर नाड़ी (प्रारंभ से 1 घंटा · $toDisplay)"
        } else {
            "● Active Gochar Nadi (1 Hr from Start · $toDisplay)"
        }
    } else {
        if (lang == AppLanguage.HINDI) {
            "गोचर नाड़ी (प्रारंभ से 1 घंटा · $toDisplay)"
        } else {
            "Gochar Nadi (1 Hr from Start · $toDisplay)"
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isActive) vedic.auspiciousContainer.copy(alpha = 0.45f) else accent.copy(alpha = 0.08f),
        border = BorderStroke(if (isActive) 1.3.dp else 1.dp, accent.copy(alpha = if (isActive) 0.65f else 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = heading,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(0.dp))
                SwaraNadiBadge(nadi = gocharNadi)
            }
            EventStartEndDateTimeView(
                startText = VedicLocalizer.formatDateTimeWithSeconds(startMs, timezone, lang),
                endText = VedicLocalizer.formatDateTimeWithSeconds(endMs, timezone, lang),
                accentColor = accent,
                compact = true
            )
        }
    }
}
