package com.mahavtaar.panchanga.domain.model

import java.time.Instant
import java.time.ZoneId

/**
 * Represents a Nakshatra cycle that has just ended (or is within the final 15 minutes)
 * and has not yet received a user feedback entry in the Navtara journal.
 */
data class PendingNavtaraFeedbackPrompt(
    val windowKey: String,
    val dateIso: String,
    val nakshatraNumber: Int,
    val nakshatraName: String,
    val taraResult: NavtaraResult,
    val endedAtMs: Long,
    val isEndingSoon: Boolean
)

/**
 * Pure domain resolver that determines whether the user should be prompted for
 * end-of-Nakshatra Navtara feedback ("How was your day? Please share feedback").
 */
object NavtaraFeedbackPromptResolver {

    const val ENDED_GRACE_WINDOW_MS: Long = 18L * 3_600_000L
    const val ENDING_SOON_WINDOW_MS: Long = 15L * 60_000L

    fun windowKey(dateIso: String, nakshatraNumber: Int, endTimeMs: Long): String =
        "${dateIso}_nak_${nakshatraNumber}_${endTimeMs / 60_000L}"

    fun resolvePendingPrompt(
        snapshots: List<PanchangaSnapshot>,
        birthNakshatra: Int,
        feedbacksByDate: Map<String, NavtaraDailyFeedback>,
        lastDismissedKey: String,
        nowMs: Long,
        computeTara: (birthNak: Int, transitNak: Int) -> NavtaraResult
    ): PendingNavtaraFeedbackPrompt? {
        if (snapshots.isEmpty()) return null

        val seenSegments = HashSet<String>()
        val candidates = mutableListOf<PendingNavtaraFeedbackPrompt>()

        snapshots.forEach { snap ->
            val zone = runCatching { ZoneId.of(snap.timezone) }.getOrElse { ZoneId.systemDefault() }
            snap.nakshatra.forEach { seg ->
                val endMs = seg.endTimeMs ?: return@forEach
                val dedupKey = "${seg.number}_${endMs / 60_000L}"
                if (!seenSegments.add(dedupKey)) return@forEach

                val isRecentlyEnded = endMs <= nowMs && (nowMs - endMs) <= ENDED_GRACE_WINDOW_MS
                val isEndingSoon = endMs > nowMs && (endMs - nowMs) <= ENDING_SOON_WINDOW_MS
                if (!isRecentlyEnded && !isEndingSoon) return@forEach

                val endDateIso = Instant.ofEpochMilli(endMs).atZone(zone).toLocalDate().toString()
                // If user already submitted feedback for that date or the snapshot date, do not nag again
                if (feedbacksByDate.containsKey(endDateIso) || feedbacksByDate.containsKey(snap.dateIso)) {
                    return@forEach
                }

                val key = windowKey(endDateIso, seg.number, endMs)
                if (key == lastDismissedKey) return@forEach

                val tara = computeTara(birthNakshatra.coerceIn(1, 27), seg.number.coerceIn(1, 27))
                candidates += PendingNavtaraFeedbackPrompt(
                    windowKey = key,
                    dateIso = endDateIso,
                    nakshatraNumber = seg.number.coerceIn(1, 27),
                    nakshatraName = seg.name,
                    taraResult = tara,
                    endedAtMs = endMs,
                    isEndingSoon = isEndingSoon
                )
            }
        }

        // Prefer the most recently ended Nakshatra first; otherwise an ending-soon Nakshatra.
        return candidates
            .sortedWith(
                compareBy<PendingNavtaraFeedbackPrompt> { it.isEndingSoon }
                    .thenByDescending { it.endedAtMs }
            )
            .firstOrNull()
    }
}
