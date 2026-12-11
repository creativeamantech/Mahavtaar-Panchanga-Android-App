package com.mahavtaar.panchanga.domain.model

import kotlinx.serialization.Serializable
import java.util.concurrent.ConcurrentHashMap

@Serializable
enum class AgnihotraSession {
    SUNRISE,
    SUNSET
}

@Serializable
enum class AgnihotraPhase {
    UPCOMING,
    OFFERING_ACTIVE,
    ROLLED_TO_TOMORROW
}

/**
 * Verified Agnihotra mantras, offering status banners, and pre-Agnihotra reminder templates.
 *
 * Strictly preserves the authentic Devanagari mantra sequences and never introduces
 * additional preparatory mantras.
 */
object AgnihotraMantraCatalog {
    /** Supported independently selectable pre-Agnihotra reminder intervals (minutes before sunrise/sunset). */
    val ALLOWED_REMINDER_MINUTES: List<Int> = listOf(20, 15, 10, 5)

    /** Brief active offering display window after 00:00:00 before rolling the card to tomorrow. */
    const val OFFERING_ACTIVE_WINDOW_MS: Long = 3L * 60_000L

    /** Delimiter used internally to signal sequential multi-utterance TTS playback with pauses. */
    const val SEQUENCE_DELIMITER: String = "\n"

    /** Marker indicating a longer inter-offering pause between first ahuti and second ahuti. */
    const val OFFERING_BREAK_MARKER: String = "---"

    /** Strict 2-second silence between consecutive Agnihotra mantra lines during recitation. */
    const val MANTRA_LINE_PAUSE_MS: Long = 2_000L

    /** Calm, solemn devotional speech rate & pitch profile for pure Sanskrit chanting. */
    const val DEVOTIONAL_SPEECH_RATE: Float = 0.78f
    const val DEVOTIONAL_SPEECH_PITCH: Float = 0.90f

    const val SUNRISE_OFFERING_BANNER_HI: String = "सुबह अग्निहोत्र का समय – आहुति दें"
    const val SUNSET_OFFERING_BANNER_HI: String = "सायंकाल अग्निहोत्र का समय – आहुति दें"

    val SUNRISE_FIRST_OFFERING: List<String> = listOf(
        "सूर्याय स्वाहा।",
        "सूर्याय इदं न मम॥"
    )

    val SUNRISE_SECOND_OFFERING: List<String> = listOf(
        "प्रजापतये स्वाहा।",
        "प्रजापतये इदं न मम॥"
    )

    val SUNSET_FIRST_OFFERING: List<String> = listOf(
        "अग्नये स्वाहा।",
        "अग्नये इदं न मम॥"
    )

    val SUNSET_SECOND_OFFERING: List<String> = listOf(
        "प्रजापतये स्वाहा।",
        "प्रजापतये इदं न मम॥"
    )

    fun offeringBannerHi(session: AgnihotraSession): String = when (session) {
        AgnihotraSession.SUNRISE -> SUNRISE_OFFERING_BANNER_HI
        AgnihotraSession.SUNSET -> SUNSET_OFFERING_BANNER_HI
    }

    fun firstOffering(session: AgnihotraSession): List<String> = when (session) {
        AgnihotraSession.SUNRISE -> SUNRISE_FIRST_OFFERING
        AgnihotraSession.SUNSET -> SUNSET_FIRST_OFFERING
    }

    fun secondOffering(session: AgnihotraSession): List<String> = when (session) {
        AgnihotraSession.SUNRISE -> SUNRISE_SECOND_OFFERING
        AgnihotraSession.SUNSET -> SUNSET_SECOND_OFFERING
    }

    /** Exact ordered list of the 4 mantra utterances for the specified Agnihotra session. */
    fun orderedMantras(session: AgnihotraSession): List<String> =
        firstOffering(session) + secondOffering(session)

    /**
     * Encodes the exact two-offering mantra sequence for sequential TTS playback with an explicit
     * offering divider between the first ahuti and second ahuti.
     */
    fun encodedMantraSpeech(session: AgnihotraSession): String {
        val first = firstOffering(session)
        val second = secondOffering(session)
        return (first + OFFERING_BREAK_MARKER + second).joinToString(SEQUENCE_DELIMITER)
    }

    /**
     * Returns true when [text] represents an encoded Sunrise or Sunset Agnihotra mantra sequence
     * so TTS applies pure Sanskrit voice tuning, clear "स्वा-हा" diction, and strict 2s line pauses.
     */
    fun isAgnihotraMantraSequence(text: String): Boolean {
        val trimmed = text.trim()
        return trimmed == encodedMantraSpeech(AgnihotraSession.SUNRISE) ||
            trimmed == encodedMantraSpeech(AgnihotraSession.SUNSET)
    }

    /**
     * Shapes a single traditional Agnihotra mantra line strictly for clear Sanskrit TTS enunciation
     * (articulating "स्वाहा" clearly as "स्वा-हा" while keeping "इदं न मम" and all words intact).
     * Never used to alter displayed Devanagari text.
     */
    fun formatForSanskritTts(mantraLine: String): String =
        mantraLine.trim().replace("स्वाहा", "स्वा-हा")

    /**
     * Dynamic pre-Agnihotra TTS announcement for the selected interval (20, 15, 10, or 5 minutes).
     * Never includes additional preparatory mantras.
     */
    fun preReminderSpeechHi(minutesBefore: Int): String =
        "अग्निहोत्र में $minutesBefore मिनट शेष हैं। अग्निहोत्र का समय होने वाला है। कृपया आहुति की तैयारी करें।"

    fun sanitizeReminderMinutes(raw: Collection<Int>): Set<Int> =
        raw.filter { it in ALLOWED_REMINDER_MINUTES }.toSet()

    fun canonicalEventKey(
        session: AgnihotraSession,
        eventDateIso: String,
        offsetMinutes: Int
    ): String = "agnihotra_${session.name}_${eventDateIso}_offset_${offsetMinutes}"
}

data class AgnihotraCardState(
    val session: AgnihotraSession,
    val todayEventTimeMs: Long,
    val activeTargetTimeMs: Long,
    val remainingMs: Long,
    val countdownHms: String,
    val phase: AgnihotraPhase,
    val isNextUp: Boolean,
    val targetDateIso: String,
    val todayDateIso: String,
    val offeringBannerHi: String,
    val firstOffering: List<String>,
    val secondOffering: List<String>
)

/**
 * Pure timestamp-delta Agnihotra countdown and phase engine.
 * Always computes `targetTimestamp - currentTimestamp` and never relies on a decrementing counter.
 */
object AgnihotraCountdownCalculator {

    fun computeRemainingMs(targetTimestampMs: Long, currentTimestampMs: Long): Long =
        (targetTimestampMs - currentTimestampMs).coerceAtLeast(0L)

    /** Formats a non-negative duration strictly as `HH:MM:SS`. */
    fun formatCountdownHms(remainingMs: Long): String {
        val safeMs = remainingMs.coerceAtLeast(0L)
        // Ceil to the second boundary only when > 0 and < 1000ms? No: exact floor seconds gives
        // clean 00:00:01 -> 00:00:00 transition right at targetTimestamp <= currentTimestamp.
        val totalSeconds = safeMs / 1_000L
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return "${hours.toString().padStart(2, '0')}:" +
            "${minutes.toString().padStart(2, '0')}:" +
            seconds.toString().padStart(2, '0')
    }

    fun evaluateCards(
        todaySnapshot: PanchangaSnapshot,
        tomorrowSnapshot: PanchangaSnapshot?,
        nowMs: Long,
        offeringWindowMs: Long = AgnihotraMantraCatalog.OFFERING_ACTIVE_WINDOW_MS
    ): Pair<AgnihotraCardState, AgnihotraCardState> {
        val tomorrowDateIso = tomorrowSnapshot?.dateIso ?: ""

        val sunriseCardRaw = buildCard(
            session = AgnihotraSession.SUNRISE,
            todayDateIso = todaySnapshot.dateIso,
            todayEventTimeMs = todaySnapshot.sunriseMs,
            tomorrowEventTimeMs = tomorrowSnapshot?.sunriseMs ?: todaySnapshot.nextSunriseMs,
            tomorrowDateIso = tomorrowDateIso,
            nowMs = nowMs,
            offeringWindowMs = offeringWindowMs
        )

        val sunsetFallbackTomorrowMs = todaySnapshot.sunsetMs + 86_400_000L
        val sunsetCardRaw = buildCard(
            session = AgnihotraSession.SUNSET,
            todayDateIso = todaySnapshot.dateIso,
            todayEventTimeMs = todaySnapshot.sunsetMs,
            tomorrowEventTimeMs = tomorrowSnapshot?.sunsetMs ?: sunsetFallbackTomorrowMs,
            tomorrowDateIso = tomorrowDateIso,
            nowMs = nowMs,
            offeringWindowMs = offeringWindowMs
        )

        val sunriseNext = when {
            sunriseCardRaw.phase == AgnihotraPhase.OFFERING_ACTIVE -> true
            sunsetCardRaw.phase == AgnihotraPhase.OFFERING_ACTIVE -> false
            else -> sunriseCardRaw.activeTargetTimeMs <= sunsetCardRaw.activeTargetTimeMs
        }

        return sunriseCardRaw.copy(isNextUp = sunriseNext) to
            sunsetCardRaw.copy(isNextUp = !sunriseNext)
    }

    private fun buildCard(
        session: AgnihotraSession,
        todayDateIso: String,
        todayEventTimeMs: Long,
        tomorrowEventTimeMs: Long,
        tomorrowDateIso: String,
        nowMs: Long,
        offeringWindowMs: Long
    ): AgnihotraCardState {
        val phase: AgnihotraPhase
        val targetMs: Long
        val targetDate: String
        val remainingMs: Long

        when {
            nowMs < todayEventTimeMs -> {
                phase = AgnihotraPhase.UPCOMING
                targetMs = todayEventTimeMs
                targetDate = todayDateIso
                remainingMs = computeRemainingMs(todayEventTimeMs, nowMs)
            }
            nowMs < todayEventTimeMs + offeringWindowMs -> {
                phase = AgnihotraPhase.OFFERING_ACTIVE
                targetMs = todayEventTimeMs
                targetDate = todayDateIso
                remainingMs = 0L
            }
            else -> {
                phase = AgnihotraPhase.ROLLED_TO_TOMORROW
                targetMs = tomorrowEventTimeMs
                targetDate = tomorrowDateIso
                remainingMs = computeRemainingMs(tomorrowEventTimeMs, nowMs)
            }
        }

        return AgnihotraCardState(
            session = session,
            todayEventTimeMs = todayEventTimeMs,
            activeTargetTimeMs = targetMs,
            remainingMs = remainingMs,
            countdownHms = formatCountdownHms(remainingMs),
            phase = phase,
            isNextUp = false,
            targetDateIso = targetDate,
            todayDateIso = todayDateIso,
            offeringBannerHi = AgnihotraMantraCatalog.offeringBannerHi(session),
            firstOffering = AgnihotraMantraCatalog.firstOffering(session),
            secondOffering = AgnihotraMantraCatalog.secondOffering(session)
        )
    }
}

/**
 * Process-wide deduplication registry shared between the background alarm receiver and the
 * foreground Agnihotra screen so each exact offering or pre-reminder fires strictly once per event.
 */
object AgnihotraEventDeduplicator {
    private const val DEDUP_TTL_MS: Long = 12L * 3_600_000L
    private val claimedEvents = ConcurrentHashMap<String, Long>()

    /**
     * Atomically claims [canonicalKey]. Returns `true` if this caller is the first to claim it
     * within the deduplication window, or `false` if already claimed.
     */
    fun tryClaim(canonicalKey: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        pruneExpired(nowMs)
        var claimed = false
        claimedEvents.compute(canonicalKey) { _, existingMs ->
            if (existingMs == null || (nowMs - existingMs) >= DEDUP_TTL_MS) {
                claimed = true
                nowMs
            } else {
                existingMs
            }
        }
        return claimed
    }

    fun isClaimed(canonicalKey: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val ts = claimedEvents[canonicalKey] ?: return false
        return (nowMs - ts) < DEDUP_TTL_MS
    }

    fun clear() {
        claimedEvents.clear()
    }

    private fun pruneExpired(nowMs: Long) {
        if (claimedEvents.size > 64) {
            claimedEvents.entries.removeIf { (nowMs - it.value) >= DEDUP_TTL_MS }
        }
    }
}
