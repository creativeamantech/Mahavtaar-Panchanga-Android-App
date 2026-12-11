package com.mahavtaar.panchanga.data.notifications

import com.mahavtaar.panchanga.astronomy.NavtaraEngine
import com.mahavtaar.panchanga.core.TimeFormatters
import com.mahavtaar.panchanga.core.VedicHindiNames
import com.mahavtaar.panchanga.domain.model.AgnihotraMantraCatalog
import com.mahavtaar.panchanga.domain.model.AgnihotraSession
import com.mahavtaar.panchanga.domain.model.AlertAudioSettings
import com.mahavtaar.panchanga.domain.model.AlertDeliveryMode
import com.mahavtaar.panchanga.domain.model.BuiltinVedicTone
import com.mahavtaar.panchanga.domain.model.DailyHoras
import com.mahavtaar.panchanga.domain.model.NotificationRule
import com.mahavtaar.panchanga.domain.model.PanchangaSnapshot
import com.mahavtaar.panchanga.domain.model.ScheduledAlertItem
import com.mahavtaar.panchanga.domain.model.ScheduledAlertStatus
import com.mahavtaar.panchanga.domain.model.SwaraNadi
import com.mahavtaar.panchanga.domain.model.TattvaElement
import com.mahavtaar.panchanga.domain.model.TimingInterval
import com.mahavtaar.panchanga.domain.model.TuneSourceType
import com.mahavtaar.panchanga.domain.model.VedicAlertCategory
import com.mahavtaar.panchanga.domain.model.VedicAlertEventType
import com.mahavtaar.panchanga.domain.model.VoiceSourceType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * Computes exact upcoming alert trigger instances across the next 36 hours from
 * authentic Drik Ganita snapshots, 24-Hora Sub-Tattvas, and Shiva Svarodaya Nadi windows.
 *
 * Notifications strictly separate `Start` and `End` timestamps (with Date + Seconds),
 * use one consistent simple Nadi name without conflicting Surya/Chandra Swara aliases,
 * and keep spoken voice announcements concise without clock times or unsolicited advice.
 */
object VedicAlertHorizonPlanner {

    private const val MAX_ALARM_SLOTS = 96
    private const val MIN_RESERVED_HORA_SLOTS = 8
    private const val MIN_RESERVED_SUB_TATTVA_SLOTS = 16

    private val majorFestivalObservanceIds = setOf(
        "purnima-12",   // Holi / Phalguna Purnima
        "purnima-4",    // Guru Purnima
        "purnima-5",    // Raksha Bandhan / Shravana Purnima
        "purnima-8",    // Kartika Purnima / Dev Deepavali
        "amavasya-7",   // Dipavali / Lakshmi Puja
        "chaturthi-6-4" // Ganesha Chaturthi
    )

    private data class CandidateEvent(
        val keySuffix: String,
        val crossDayEntityKey: String,
        val eventType: VedicAlertEventType,
        val eventStartTimeMs: Long,
        val eventEndTimeMs: Long? = null,
        val titleEn: String,
        val titleHi: String,
        val liveBodyEn: String,
        val liveBodyHi: String,
        val advanceBodyEn: (Int) -> String,
        val advanceBodyHi: (Int) -> String,
        val liveSpeechEn: String,
        val liveSpeechHi: String,
        val advanceSpeechEn: (Int) -> String,
        val advanceSpeechHi: (Int) -> String
    )

    fun planHorizon(
        snapshotsWithHoras: List<Pair<PanchangaSnapshot, DailyHoras>>,
        rules: List<NotificationRule>,
        audioSettings: AlertAudioSettings,
        nowMs: Long,
        horizonHours: Int = 36,
        agnihotraAlertsEnabled: Boolean = false,
        agnihotraReminderMinutes: Set<Int> = emptySet(),
        navtaraFeedbackEnabled: Boolean = false,
        birthNakshatra: Int = 1
    ): List<ScheduledAlertItem> {
        if (!audioSettings.masterEnabled) return emptyList()

        val agnihotraSunriseRule = rules.firstOrNull { it.eventType == VedicAlertEventType.AGNIHOTRA_SUNRISE }
        val agnihotraSunsetRule = rules.firstOrNull { it.eventType == VedicAlertEventType.AGNIHOTRA_SUNSET }
        val navtaraFeedbackRule = rules.firstOrNull { it.eventType == VedicAlertEventType.NAVTATA_NAKSHATRA_FEEDBACK }
        val enableSunriseAgnihotra = agnihotraAlertsEnabled || (agnihotraSunriseRule?.isEnabled == true)
        val enableSunsetAgnihotra = agnihotraAlertsEnabled || (agnihotraSunsetRule?.isEnabled == true)
        val enableNavtaraFeedback = navtaraFeedbackEnabled || (navtaraFeedbackRule?.isEnabled == true)

        val enabledByType = rules
            .filter {
                it.isEnabled &&
                    it.eventType != VedicAlertEventType.AGNIHOTRA_SUNRISE &&
                    it.eventType != VedicAlertEventType.AGNIHOTRA_SUNSET &&
                    it.eventType != VedicAlertEventType.NAVTATA_NAKSHATRA_FEEDBACK
            }
            .associateBy { it.eventType }
        if (enabledByType.isEmpty() && !enableSunriseAgnihotra && !enableSunsetAgnihotra && !enableNavtaraFeedback) {
            return emptyList()
        }

        val horizonEndMs = nowMs + horizonHours * 3_600_000L
        val candidatesOut = mutableListOf<ScheduledAlertItem>()
        val seenIds = HashSet<String>()
        val seenTriggerSignatures = HashSet<String>()

        snapshotsWithHoras.forEach { (snap, dailyHoras) ->
            val zone = TimeFormatters.safeZoneId(snap.timezone)
            val candidates = collectCandidatesForDay(snap, dailyHoras, enabledByType.keys)

            candidates.forEach { c ->
                val rule = enabledByType[c.eventType] ?: return@forEach

                // 1) Advance warning (leadTimeMinutes > 0)
                if (rule.leadTimeMinutes > 0) {
                    val triggerMs = c.eventStartTimeMs - rule.leadTimeMinutes * 60_000L
                    if (triggerMs in (nowMs + 2_000L)..horizonEndMs) {
                        val triggerZoned = Instant.ofEpochMilli(triggerMs).atZone(zone)
                        val minOfDay = triggerZoned.hour * 60 + triggerZoned.minute
                        if (!audioSettings.isWithinQuietHours(minOfDay) && !audioSettings.isManualDndActive(triggerMs)) {
                            val id = "${c.eventType.name}_${c.keySuffix}_pre_${rule.leadTimeMinutes}"
                            val triggerBucket = triggerMs / 30_000L
                            val entityKey = c.crossDayEntityKey.ifBlank { c.keySuffix }
                            val sig = "${c.eventType.name}_pre_${entityKey}_$triggerBucket"
                            if (seenIds.add(id) && seenTriggerSignatures.add(sig)) {
                                val speechEn = rule.customEnglishTemplate.trim().takeIf { it.isNotEmpty() }
                                    ?.replace("{minutes}", rule.leadTimeMinutes.toString())
                                    ?: c.advanceSpeechEn(rule.leadTimeMinutes)
                                val speechHi = rule.customHindiTemplate.trim().takeIf { it.isNotEmpty() }
                                    ?.replace("{minutes}", rule.leadTimeMinutes.toString())
                                    ?: c.advanceSpeechHi(rule.leadTimeMinutes)
                                candidatesOut += ScheduledAlertItem(
                                    id = id,
                                    requestCode = stableRequestCode(id),
                                    eventType = c.eventType,
                                    triggerTimeMs = triggerMs,
                                    eventStartTimeMs = c.eventStartTimeMs,
                                    eventEndTimeMs = c.eventEndTimeMs,
                                    isAdvanceWarning = true,
                                    leadTimeMinutes = rule.leadTimeMinutes,
                                    titleEn = "Starts in ${rule.leadTimeMinutes}m · ${c.titleEn}",
                                    titleHi = "${rule.leadTimeMinutes} मिनट बाकी · ${c.titleHi}",
                                    bodyEn = c.advanceBodyEn(rule.leadTimeMinutes),
                                    bodyHi = c.advanceBodyHi(rule.leadTimeMinutes),
                                    speechEn = speechEn,
                                    speechHi = speechHi,
                                    deliveryMode = rule.deliveryMode,
                                    tuneSource = rule.tuneSource,
                                    tuneUriOrId = rule.tuneUriOrId,
                                    voiceSource = rule.voiceSource,
                                    voiceRecordingId = rule.voiceRecordingId,
                                    status = ScheduledAlertStatus.SCHEDULED,
                                    updatedAtMs = nowMs
                                )
                            }
                        }
                    }
                }

                // 2) Exact transition start alert
                if (rule.notifyAtStart) {
                    val triggerMs = c.eventStartTimeMs
                    if (triggerMs in (nowMs + 2_000L)..horizonEndMs) {
                        val triggerZoned = Instant.ofEpochMilli(triggerMs).atZone(zone)
                        val minOfDay = triggerZoned.hour * 60 + triggerZoned.minute
                        if (!audioSettings.isWithinQuietHours(minOfDay) && !audioSettings.isManualDndActive(triggerMs)) {
                            val id = "${c.eventType.name}_${c.keySuffix}_start"
                            val triggerBucket = triggerMs / 30_000L
                            val entityKey = c.crossDayEntityKey.ifBlank { c.keySuffix }
                            val sig = "${c.eventType.name}_start_${entityKey}_$triggerBucket"
                            if (seenIds.add(id) && seenTriggerSignatures.add(sig)) {
                                val speechEn = rule.customEnglishTemplate.trim().takeIf { it.isNotEmpty() }
                                    ?: c.liveSpeechEn
                                val speechHi = rule.customHindiTemplate.trim().takeIf { it.isNotEmpty() }
                                    ?: c.liveSpeechHi
                                candidatesOut += ScheduledAlertItem(
                                    id = id,
                                    requestCode = stableRequestCode(id),
                                    eventType = c.eventType,
                                    triggerTimeMs = triggerMs,
                                    eventStartTimeMs = c.eventStartTimeMs,
                                    eventEndTimeMs = c.eventEndTimeMs,
                                    isAdvanceWarning = false,
                                    leadTimeMinutes = 0,
                                    titleEn = c.titleEn,
                                    titleHi = c.titleHi,
                                    bodyEn = c.liveBodyEn,
                                    bodyHi = c.liveBodyHi,
                                    speechEn = speechEn,
                                    speechHi = speechHi,
                                    deliveryMode = rule.deliveryMode,
                                    tuneSource = rule.tuneSource,
                                    tuneUriOrId = rule.tuneUriOrId,
                                    voiceSource = rule.voiceSource,
                                    voiceRecordingId = rule.voiceRecordingId,
                                    status = ScheduledAlertStatus.SCHEDULED,
                                    updatedAtMs = nowMs
                                )
                            }
                        }
                    }
                }
            }
            if (enableSunriseAgnihotra || enableSunsetAgnihotra) {
                val effectiveReminders = AgnihotraMantraCatalog.sanitizeReminderMinutes(
                    if (agnihotraAlertsEnabled) {
                        agnihotraReminderMinutes
                    } else {
                        agnihotraReminderMinutes.ifEmpty {
                            setOfNotNull(
                                agnihotraSunriseRule?.leadTimeMinutes?.takeIf { it > 0 },
                                agnihotraSunsetRule?.leadTimeMinutes?.takeIf { it > 0 }
                            ).filter { it in AgnihotraMantraCatalog.ALLOWED_REMINDER_MINUTES }.toSet()
                        }
                    }
                )
                planAgnihotraForSnapshot(
                    snap = snap,
                    audioSettings = audioSettings,
                    reminderMinutes = effectiveReminders,
                    includeSunrise = enableSunriseAgnihotra,
                    includeSunset = enableSunsetAgnihotra,
                    nowMs = nowMs,
                    horizonEndMs = horizonEndMs,
                    seenIds = seenIds,
                    seenTriggerSignatures = seenTriggerSignatures,
                    results = candidatesOut
                )
            }
            if (enableNavtaraFeedback) {
                planNavtaraEndFeedbackForSnapshot(
                    snap = snap,
                    birthNakshatra = birthNakshatra,
                    rule = navtaraFeedbackRule,
                    audioSettings = audioSettings,
                    nowMs = nowMs,
                    horizonEndMs = horizonEndMs,
                    seenIds = seenIds,
                    seenTriggerSignatures = seenTriggerSignatures,
                    results = candidatesOut
                )
            }
        }

        // Collect ALL enabled exact Agnihotra sunrise/sunset timestamps directly from snapshots
        // (even if nowMs is within 2 seconds of sunrise/sunset and the exact alarm was just skipped
        // by the +2s future filter), so colliding Swara/Nadi/Hora alerts NEVER slip through un-deferred.
        val snapshotExactAgnihotraTimes = mutableListOf<Long>()
        if (enableSunriseAgnihotra || enableSunsetAgnihotra) {
            snapshotsWithHoras.forEach { (snap, _) ->
                val zone = TimeFormatters.safeZoneId(snap.timezone)
                fun addIfAllowed(eventTimeMs: Long) {
                    if (eventTimeMs <= 0L) return
                    val zdt = Instant.ofEpochMilli(eventTimeMs).atZone(zone)
                    val minOfDay = zdt.hour * 60 + zdt.minute
                    if (!audioSettings.isWithinQuietHours(minOfDay) && !audioSettings.isManualDndActive(eventTimeMs)) {
                        snapshotExactAgnihotraTimes += eventTimeMs
                    }
                }
                if (enableSunriseAgnihotra) addIfAllowed(snap.sunriseMs)
                if (enableSunsetAgnihotra) addIfAllowed(snap.sunsetMs)
            }
        }

        // 1) Guarantee exact Agnihotra offering mantras (00:00:00) have exclusive audio/alarm priority:
        //    any colliding non-Agnihotra alert (Swara, Nadi, Hora, Sub-Tattva, Sunrise/Sunset, etc.) within
        //    [-120s, +75s] of exact Sunrise/Sunset Agnihotra is automatically deferred to +90s after offering
        //    so Nadi/Swara always speaks cleanly AFTER the Agnihotra mantras finish.
        val prioritized = applyAgnihotraPriorityDeconfliction(
            items = candidatesOut,
            extraExactAgnihotraTimes = snapshotExactAgnihotraTimes
        )

        // 2) Fair tiered allocation inside 96 AlarmManager slots so high-frequency Sub-Tattva transitions
        //    never starve Agnihotra or daily milestones (Sunrise, Sunset, Muhurtas, Angas, Vrats, Tomorrow).
        return deduplicateRequestCodes(allocateFairHorizonQuota(prioritized))
    }

    const val AGNIHOTRA_PROTECTED_BEFORE_MS = 120_000L
    const val AGNIHOTRA_PROTECTED_AFTER_MS = 75_000L
    const val AGNIHOTRA_COLLISION_DEFER_MS = 90_000L
    const val AGNIHOTRA_PRE_REMINDER_BEFORE_MS = 30_000L
    const val AGNIHOTRA_PRE_REMINDER_AFTER_MS = 20_000L
    const val AGNIHOTRA_PRE_REMINDER_DEFER_MS = 30_000L

    private fun isAgnihotraAlert(item: ScheduledAlertItem): Boolean =
        item.eventType == VedicAlertEventType.AGNIHOTRA_SUNRISE ||
            item.eventType == VedicAlertEventType.AGNIHOTRA_SUNSET

    private fun isExactAgnihotraOffering(item: ScheduledAlertItem): Boolean =
        isAgnihotraAlert(item) && !item.isAdvanceWarning

    /**
     * Defers any non-Agnihotra alert (Swara, Nadi, Hora, Sub-Tattva, Panchanga, etc.) whose trigger time
     * collides with an exact Agnihotra sunrise/sunset mantra window [-120s, +75s] to +90s after Agnihotra,
     * and defers non-Agnihotra alerts colliding with Agnihotra pre-reminders [-30s, +20s] to +30s after,
     * so Agnihotra always speaks first without interruption and Nadi/Swara announces cleanly afterwards.
     * Original [ScheduledAlertItem.eventStartTimeMs] and [ScheduledAlertItem.eventEndTimeMs] remain untouched.
     */
    internal fun applyAgnihotraPriorityDeconfliction(
        items: List<ScheduledAlertItem>,
        extraExactAgnihotraTimes: List<Long> = emptyList()
    ): List<ScheduledAlertItem> {
        val exactAgnihotraTimes = (
            items.filter { isExactAgnihotraOffering(it) }.map { it.triggerTimeMs } +
                extraExactAgnihotraTimes
            ).distinct().sorted()
        val preReminderAgnihotraTimes = items
            .filter { isAgnihotraAlert(it) && it.isAdvanceWarning }
            .map { it.triggerTimeMs }
            .distinct()
            .sorted()
        if (exactAgnihotraTimes.isEmpty() && preReminderAgnihotraTimes.isEmpty()) return items

        return items.map { item ->
            if (isAgnihotraAlert(item)) {
                item
            } else {
                val collidingExactMs = exactAgnihotraTimes.firstOrNull { agniMs ->
                    item.triggerTimeMs in (agniMs - AGNIHOTRA_PROTECTED_BEFORE_MS)..(agniMs + AGNIHOTRA_PROTECTED_AFTER_MS)
                }
                if (collidingExactMs != null) {
                    item.copy(triggerTimeMs = collidingExactMs + AGNIHOTRA_COLLISION_DEFER_MS)
                } else {
                    val collidingPreMs = preReminderAgnihotraTimes.firstOrNull { preMs ->
                        item.triggerTimeMs in (preMs - AGNIHOTRA_PRE_REMINDER_BEFORE_MS)..(preMs + AGNIHOTRA_PRE_REMINDER_AFTER_MS)
                    }
                    if (collidingPreMs != null) {
                        val deferred = collidingPreMs + AGNIHOTRA_PRE_REMINDER_DEFER_MS
                        // Ensure the deferred pre-reminder alert doesn't land inside an exact Agnihotra corridor
                        val secondaryExact = exactAgnihotraTimes.firstOrNull { agniMs ->
                            deferred in (agniMs - AGNIHOTRA_PROTECTED_BEFORE_MS)..(agniMs + AGNIHOTRA_PROTECTED_AFTER_MS)
                        }
                        item.copy(triggerTimeMs = secondaryExact?.plus(AGNIHOTRA_COLLISION_DEFER_MS) ?: deferred)
                    } else {
                        item
                    }
                }
            }
        }
    }

    private fun allocateFairHorizonQuota(items: List<ScheduledAlertItem>): List<ScheduledAlertItem> {
        val priorityComparator = compareBy<ScheduledAlertItem>(
            { it.triggerTimeMs },
            { if (isExactAgnihotraOffering(it)) 0 else if (isAgnihotraAlert(it)) 1 else 2 }
        )
        if (items.size <= MAX_ALARM_SLOTS) return items.sortedWith(priorityComparator)

        val tierAgnihotra = items
            .filter { isAgnihotraAlert(it) }
            .sortedWith(priorityComparator)
        val tier0Milestones = items
            .filter {
                !isAgnihotraAlert(it) &&
                    it.eventType != VedicAlertEventType.HORA_SUB_TATTVA &&
                    it.eventType != VedicAlertEventType.PLANETARY_HORA
            }
            .sortedBy { it.triggerTimeMs }
        val tier1Horas = items
            .filter { it.eventType == VedicAlertEventType.PLANETARY_HORA }
            .sortedBy { it.triggerTimeMs }
        val tier2SubTattvas = items
            .filter { it.eventType == VedicAlertEventType.HORA_SUB_TATTVA }
            .sortedBy { it.triggerTimeMs }

        val selected = mutableListOf<ScheduledAlertItem>()
        selected += tierAgnihotra.take(MAX_ALARM_SLOTS)

        val budgetAfterAgnihotra = (MAX_ALARM_SLOTS - selected.size).coerceAtLeast(0)
        val reservedForSubTattvas = if (tier2SubTattvas.isNotEmpty()) {
            minOf(MIN_RESERVED_SUB_TATTVA_SLOTS, tier2SubTattvas.size, budgetAfterAgnihotra)
        } else {
            0
        }
        val reservedForHoras = if (tier1Horas.isNotEmpty()) {
            minOf(MIN_RESERVED_HORA_SLOTS, tier1Horas.size, (budgetAfterAgnihotra - reservedForSubTattvas).coerceAtLeast(0))
        } else {
            0
        }
        val tier0Cap = (budgetAfterAgnihotra - reservedForHoras - reservedForSubTattvas).coerceAtLeast(0)

        selected += tier0Milestones.take(tier0Cap)

        val remainingAfterMilestones = (MAX_ALARM_SLOTS - selected.size).coerceAtLeast(0)
        if (remainingAfterMilestones > 0 && tier1Horas.isNotEmpty()) {
            val horaCap = (remainingAfterMilestones - reservedForSubTattvas).coerceAtLeast(0)
            selected += tier1Horas.take(horaCap)
        }

        val remainingForSubTattvas = (MAX_ALARM_SLOTS - selected.size).coerceAtLeast(0)
        if (remainingForSubTattvas > 0 && tier2SubTattvas.isNotEmpty()) {
            selected += tier2SubTattvas.take(remainingForSubTattvas)
        }

        return selected.sortedWith(priorityComparator)
    }

    private fun deduplicateRequestCodes(sortedItems: List<ScheduledAlertItem>): List<ScheduledAlertItem> {
        val used = HashSet<Int>(sortedItems.size * 2)
        return sortedItems.map { item ->
            var code = item.requestCode
            while (!used.add(code)) {
                code = 10_000 + ((code - 10_000 + 1) % 80_000)
            }
            if (code == item.requestCode) item else item.copy(requestCode = code)
        }
    }

    /**
     * Identifies enabled event rules that have valid astrological occurrences within the horizon
     * whose triggers were ALL dropped strictly because they fell inside configured Quiet Hours.
     */
    fun findRulesSuppressedByQuietHours(
        snapshotsWithHoras: List<Pair<PanchangaSnapshot, DailyHoras>>,
        rules: List<NotificationRule>,
        audioSettings: AlertAudioSettings,
        nowMs: Long,
        horizonHours: Int = 36,
        agnihotraAlertsEnabled: Boolean = false,
        agnihotraReminderMinutes: Set<Int> = emptySet(),
        navtaraFeedbackEnabled: Boolean = false,
        birthNakshatra: Int = 1
    ): List<VedicAlertEventType> {
        if (!audioSettings.masterEnabled || !audioSettings.quietHoursEnabled) return emptyList()
        val withQuiet = planHorizon(
            snapshotsWithHoras = snapshotsWithHoras,
            rules = rules,
            audioSettings = audioSettings,
            nowMs = nowMs,
            horizonHours = horizonHours,
            agnihotraAlertsEnabled = agnihotraAlertsEnabled,
            agnihotraReminderMinutes = agnihotraReminderMinutes,
            navtaraFeedbackEnabled = navtaraFeedbackEnabled,
            birthNakshatra = birthNakshatra
        ).mapTo(HashSet()) { it.eventType }

        val withoutQuiet = planHorizon(
            snapshotsWithHoras = snapshotsWithHoras,
            rules = rules,
            audioSettings = audioSettings.copy(quietHoursEnabled = false),
            nowMs = nowMs,
            horizonHours = horizonHours,
            agnihotraAlertsEnabled = agnihotraAlertsEnabled,
            agnihotraReminderMinutes = agnihotraReminderMinutes,
            navtaraFeedbackEnabled = navtaraFeedbackEnabled,
            birthNakshatra = birthNakshatra
        ).mapTo(HashSet()) { it.eventType }

        return VedicAlertEventType.entries.filter { it in withoutQuiet && it !in withQuiet }
    }

    private fun planAgnihotraForSnapshot(
        snap: PanchangaSnapshot,
        audioSettings: AlertAudioSettings,
        reminderMinutes: Set<Int>,
        includeSunrise: Boolean = true,
        includeSunset: Boolean = true,
        nowMs: Long,
        horizonEndMs: Long,
        seenIds: HashSet<String>,
        seenTriggerSignatures: HashSet<String>,
        results: MutableList<ScheduledAlertItem>
    ) {
        val zone = TimeFormatters.safeZoneId(snap.timezone)
        val tz = snap.timezone
        val sessions = buildList {
            if (includeSunrise) add(Triple(AgnihotraSession.SUNRISE, VedicAlertEventType.AGNIHOTRA_SUNRISE, snap.sunriseMs))
            if (includeSunset) add(Triple(AgnihotraSession.SUNSET, VedicAlertEventType.AGNIHOTRA_SUNSET, snap.sunsetMs))
        }
        val sortedOffsets = reminderMinutes.sortedDescending()

        sessions.forEach { (session, eventType, eventTimeMs) ->
            val sessionTitleHi = if (session == AgnihotraSession.SUNRISE) {
                "प्रातः अग्निहोत्र (सूर्योदय)"
            } else {
                "सायंकाल अग्निहोत्र (सूर्यास्त)"
            }
            val sessionTitleEn = if (session == AgnihotraSession.SUNRISE) {
                "Morning Agnihotra (Sunrise)"
            } else {
                "Evening Agnihotra (Sunset)"
            }
            val toneId = if (session == AgnihotraSession.SUNRISE) {
                BuiltinVedicTone.SHANKH_RESONANCE.id
            } else {
                BuiltinVedicTone.TEMPLE_GHANTI.id
            }

            // 1) Configurable pre-Agnihotra reminders (20, 15, 10, 5 minutes before)
            sortedOffsets.forEach { offsetMin ->
                val triggerMs = eventTimeMs - offsetMin * 60_000L
                if (triggerMs in (nowMs + 2_000L)..horizonEndMs) {
                    val triggerZoned = Instant.ofEpochMilli(triggerMs).atZone(zone)
                    val minOfDay = triggerZoned.hour * 60 + triggerZoned.minute
                    if (!audioSettings.isWithinQuietHours(minOfDay) && !audioSettings.isManualDndActive(triggerMs)) {
                        val id = AgnihotraMantraCatalog.canonicalEventKey(session, snap.dateIso, offsetMin)
                        val sig = "${eventType.name}_pre_${offsetMin}_${triggerMs / 30_000L}"
                        if (seenIds.add(id) && seenTriggerSignatures.add(sig)) {
                            val speechHi = AgnihotraMantraCatalog.preReminderSpeechHi(offsetMin)
                            val speechEn = "$offsetMin minutes left for $sessionTitleEn. Please prepare the offering."
                            val timeStrHi = TimeFormatters.formatLocalizedDateTimeWithSeconds(eventTimeMs, tz, true)
                            val timeStrEn = TimeFormatters.formatLocalizedDateTimeWithSeconds(eventTimeMs, tz, false)
                            results += ScheduledAlertItem(
                                id = id,
                                requestCode = stableRequestCode(id),
                                eventType = eventType,
                                triggerTimeMs = triggerMs,
                                eventStartTimeMs = eventTimeMs,
                                eventEndTimeMs = null,
                                isAdvanceWarning = true,
                                leadTimeMinutes = offsetMin,
                                titleEn = "$offsetMin min left · $sessionTitleEn",
                                titleHi = "$offsetMin मिनट शेष · $sessionTitleHi",
                                bodyEn = "$speechEn\nTime: $timeStrEn",
                                bodyHi = "$speechHi\nसमय: $timeStrHi",
                                speechEn = speechEn,
                                speechHi = speechHi,
                                deliveryMode = AlertDeliveryMode.VOICE_ONLY,
                                tuneSource = TuneSourceType.BUILTIN_VEDIC,
                                tuneUriOrId = toneId,
                                voiceSource = VoiceSourceType.BUILTIN_TTS,
                                voiceRecordingId = null,
                                status = ScheduledAlertStatus.SCHEDULED,
                                updatedAtMs = nowMs
                            )
                        }
                    }
                }
            }

            // 2) Exact sunrise/sunset Agnihotra offering alarm (00:00:00)
            if (eventTimeMs in (nowMs + 2_000L)..horizonEndMs) {
                val triggerZoned = Instant.ofEpochMilli(eventTimeMs).atZone(zone)
                val minOfDay = triggerZoned.hour * 60 + triggerZoned.minute
                if (!audioSettings.isWithinQuietHours(minOfDay) && !audioSettings.isManualDndActive(eventTimeMs)) {
                    val id = AgnihotraMantraCatalog.canonicalEventKey(session, snap.dateIso, 0)
                    val sig = "${eventType.name}_start_${eventTimeMs / 30_000L}"
                    if (seenIds.add(id) && seenTriggerSignatures.add(sig)) {
                        val bannerHi = AgnihotraMantraCatalog.offeringBannerHi(session)
                        val mantraSpeech = AgnihotraMantraCatalog.encodedMantraSpeech(session)
                        val timeStrHi = TimeFormatters.formatLocalizedDateTimeWithSeconds(eventTimeMs, tz, true)
                        val timeStrEn = TimeFormatters.formatLocalizedDateTimeWithSeconds(eventTimeMs, tz, false)
                        results += ScheduledAlertItem(
                            id = id,
                            requestCode = stableRequestCode(id),
                            eventType = eventType,
                            triggerTimeMs = eventTimeMs,
                            eventStartTimeMs = eventTimeMs,
                            eventEndTimeMs = null,
                            isAdvanceWarning = false,
                            leadTimeMinutes = 0,
                            titleEn = sessionTitleEn,
                            titleHi = sessionTitleHi,
                            bodyEn = "$bannerHi\nTime: $timeStrEn",
                            bodyHi = "$bannerHi\nसमय: $timeStrHi",
                            speechEn = mantraSpeech,
                            speechHi = mantraSpeech,
                            deliveryMode = AlertDeliveryMode.VOICE_ONLY,
                            tuneSource = TuneSourceType.BUILTIN_VEDIC,
                            tuneUriOrId = toneId,
                            voiceSource = VoiceSourceType.BUILTIN_TTS,
                            voiceRecordingId = null,
                            status = ScheduledAlertStatus.SCHEDULED,
                            updatedAtMs = nowMs
                        )
                    }
                }
            }
        }
    }

    private fun planNavtaraEndFeedbackForSnapshot(
        snap: PanchangaSnapshot,
        birthNakshatra: Int,
        rule: NotificationRule?,
        audioSettings: AlertAudioSettings,
        nowMs: Long,
        horizonEndMs: Long,
        seenIds: HashSet<String>,
        seenTriggerSignatures: HashSet<String>,
        results: MutableList<ScheduledAlertItem>
    ) {
        val zone = TimeFormatters.safeZoneId(snap.timezone)
        val tz = snap.timezone
        val safeBirth = birthNakshatra.coerceIn(1, 27)
        val deliveryMode = rule?.deliveryMode ?: AlertDeliveryMode.TUNE_AND_VOICE
        val tuneSource = rule?.tuneSource ?: TuneSourceType.BUILTIN_VEDIC
        val tuneUriOrId = rule?.tuneUriOrId ?: BuiltinVedicTone.SOFT_CHIME.id
        val voiceSource = rule?.voiceSource ?: VoiceSourceType.BUILTIN_TTS
        val voiceRecordingId = rule?.voiceRecordingId

        snap.nakshatra.forEach { seg ->
            val endMs = seg.endTimeMs ?: return@forEach
            if (endMs !in (nowMs + 2_000L)..horizonEndMs) return@forEach

            val triggerZoned = Instant.ofEpochMilli(endMs).atZone(zone)
            val minOfDay = triggerZoned.hour * 60 + triggerZoned.minute
            if (audioSettings.isWithinQuietHours(minOfDay) || audioSettings.isManualDndActive(endMs)) {
                return@forEach
            }

            val nakNum = seg.number.coerceIn(1, 27)
            val minuteBucket = endMs / 60_000L
            val id = "NAVTATA_END_FEEDBACK_${nakNum}_$minuteBucket"
            val sig = "${VedicAlertEventType.NAVTATA_NAKSHATRA_FEEDBACK.name}_end_${nakNum}_$minuteBucket"
            if (!seenIds.add(id) || !seenTriggerSignatures.add(sig)) return@forEach

            val tara = NavtaraEngine.calculate(safeBirth, nakNum)
            val nakEn = seg.name.ifBlank { "Nakshatra #$nakNum" }
            val nakHi = VedicHindiNames.nakshatraHi(nakNum, nakEn)
            val timeStrHi = TimeFormatters.formatLocalizedDateTimeWithSeconds(endMs, tz, true)
            val timeStrEn = TimeFormatters.formatLocalizedDateTimeWithSeconds(endMs, tz, false)

            val speechHi = rule?.customHindiTemplate?.trim()?.takeIf { it.isNotEmpty() }
                ?: "$nakHi नक्षत्र और ${tara.taraNameHi} समाप्त हुआ। आपका यह दिन कैसा रहा, कृपया नवतारा में फीडबैक दें।"
            val speechEn = rule?.customEnglishTemplate?.trim()?.takeIf { it.isNotEmpty() }
                ?: "$nakEn Nakshatra and ${tara.taraNameEn} has ended. How was your day? Please share your feedback in Navtara."

            results += ScheduledAlertItem(
                id = id,
                requestCode = stableRequestCode(id),
                eventType = VedicAlertEventType.NAVTATA_NAKSHATRA_FEEDBACK,
                triggerTimeMs = endMs,
                eventStartTimeMs = endMs,
                eventEndTimeMs = null,
                isAdvanceWarning = false,
                leadTimeMinutes = 0,
                titleEn = "Nakshatra Ended · Share Feedback",
                titleHi = "नक्षत्र समाप्त · फीडबैक दें",
                bodyEn = "$nakEn (${tara.taraNameEn}) ended. How was your day? Tap to submit feedback.\nTime: $timeStrEn",
                bodyHi = "$nakHi (${tara.taraNameHi}) समाप्त हुआ। आपका यह दिन कैसा रहा? फीडबैक देने के लिए टैप करें।\nसमय: $timeStrHi",
                speechEn = speechEn,
                speechHi = speechHi,
                deliveryMode = deliveryMode,
                tuneSource = tuneSource,
                tuneUriOrId = tuneUriOrId,
                voiceSource = voiceSource,
                voiceRecordingId = voiceRecordingId,
                status = ScheduledAlertStatus.SCHEDULED,
                updatedAtMs = nowMs
            )
        }
    }

    fun buildSampleTestItem(
        rule: NotificationRule,
        nowMs: Long,
        timezone: String = TimeZone.getDefault().id
    ): ScheduledAlertItem {
        val sampleEndMs = nowMs + 48L * 60_000L
        val titleEn: String
        val titleHi: String
        val metaEn: String?
        val metaHi: String?
        val speechEnDefault: String
        val speechHiDefault: String
        val hasDuration: Boolean

        when (rule.eventType) {
            VedicAlertEventType.HORA_SUB_TATTVA -> {
                titleEn = "${tattvaEn(TattvaElement.TEJAS)} · Sun Hora"
                titleHi = "${tattvaHi(TattvaElement.TEJAS)} · सूर्य होरा"
                metaEn = "Nadi: ${nadiLabelEn(SwaraNadi.PINGALA)} · Tattva: ${tattvaEn(TattvaElement.TEJAS)}"
                metaHi = "नाड़ी: ${nadiLabelHi(SwaraNadi.PINGALA)} · तत्व: ${tattvaHi(TattvaElement.TEJAS)}"
                speechEnDefault = "${tattvaEn(TattvaElement.TEJAS)} in Sun Hora with ${nadiSpeechEn(SwaraNadi.PINGALA)} has started."
                speechHiDefault = "सूर्य होरा में ${tattvaHi(TattvaElement.TEJAS)} और ${nadiSpeechHi(SwaraNadi.PINGALA)} शुरू हो गई है।"
                hasDuration = true
            }
            VedicAlertEventType.VARA_TATTVA -> {
                val (vEn, vHi) = weekdayTattva(0)
                titleEn = "Sunday Vara Tattva: $vEn"
                titleHi = "रविवार वार तत्व: $vHi"
                metaEn = "Nadi: ${nadiLabelEn(SwaraNadi.PINGALA)} · Tattva: $vEn"
                metaHi = "नाड़ी: ${nadiLabelHi(SwaraNadi.PINGALA)} · तत्व: $vHi"
                speechEnDefault = "Sunday $vEn with ${nadiSpeechEn(SwaraNadi.PINGALA)} has started."
                speechHiDefault = "रविवार का $vHi और ${nadiSpeechHi(SwaraNadi.PINGALA)} शुरू हो गया है।"
                hasDuration = true
            }
            VedicAlertEventType.TITHI_TATTVA -> {
                val (ttEn, ttHi) = tithiTattva(3)
                titleEn = "Tithi Tattva: $ttEn (Śukla tṛtīyā)"
                titleHi = "तिथि तत्व: $ttHi (शुक्ल तृतीया)"
                metaEn = "Nadi: ${nadiLabelEn(SwaraNadi.IDA)} · Tattva: $ttEn"
                metaHi = "नाड़ी: ${nadiLabelHi(SwaraNadi.IDA)} · तत्व: $ttHi"
                speechEnDefault = "Śukla tṛtīyā Tithi $ttEn with ${nadiSpeechEn(SwaraNadi.IDA)} has started."
                speechHiDefault = "शुक्ल तृतीया तिथि का $ttHi और ${nadiSpeechHi(SwaraNadi.IDA)} शुरू हो गया है।"
                hasDuration = true
            }
            VedicAlertEventType.SWARA_SUNRISE_NADI -> {
                titleEn = "Sunrise · ${nadiLabelEn(SwaraNadi.IDA)}"
                titleHi = "सूर्योदय · ${nadiLabelHi(SwaraNadi.IDA)}"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.PRITHVI))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.PRITHVI))
                speechEnDefault = "Sunrise ${nadiSpeechEn(SwaraNadi.IDA)} with ${tattvaEn(TattvaElement.PRITHVI)} has started."
                speechHiDefault = "सूर्योदय की ${nadiSpeechHi(SwaraNadi.IDA)} और ${tattvaHi(TattvaElement.PRITHVI)} शुरू हो गई है।"
                hasDuration = true
            }
            VedicAlertEventType.SWARA_MIDDAY_NADI -> {
                titleEn = "Midday · ${nadiLabelEn(SwaraNadi.PINGALA)}"
                titleHi = "मध्याह्न · ${nadiLabelHi(SwaraNadi.PINGALA)}"
                metaEn = buildMetaLineEn(SwaraNadi.PINGALA, tattvaEn(TattvaElement.TEJAS))
                metaHi = buildMetaLineHi(SwaraNadi.PINGALA, tattvaHi(TattvaElement.TEJAS))
                speechEnDefault = "Midday ${nadiSpeechEn(SwaraNadi.PINGALA)} with ${tattvaEn(TattvaElement.TEJAS)} has started."
                speechHiDefault = "मध्याह्न की ${nadiSpeechHi(SwaraNadi.PINGALA)} और ${tattvaHi(TattvaElement.TEJAS)} शुरू हो गई है।"
                hasDuration = true
            }
            VedicAlertEventType.SWARA_SUNSET_NADI -> {
                titleEn = "Sunset · ${nadiLabelEn(SwaraNadi.PINGALA)}"
                titleHi = "सूर्यास्त · ${nadiLabelHi(SwaraNadi.PINGALA)}"
                metaEn = buildMetaLineEn(SwaraNadi.PINGALA, tattvaEn(TattvaElement.VAYU))
                metaHi = buildMetaLineHi(SwaraNadi.PINGALA, tattvaHi(TattvaElement.VAYU))
                speechEnDefault = "Sunset ${nadiSpeechEn(SwaraNadi.PINGALA)} with ${tattvaEn(TattvaElement.VAYU)} has started."
                speechHiDefault = "सूर्यास्त की ${nadiSpeechHi(SwaraNadi.PINGALA)} और ${tattvaHi(TattvaElement.VAYU)} शुरू हो गई है।"
                hasDuration = true
            }
            VedicAlertEventType.SWARA_MOONRISE_NADI -> {
                titleEn = "Moonrise · ${nadiLabelEn(SwaraNadi.IDA)}"
                titleHi = "चन्द्रोदय · ${nadiLabelHi(SwaraNadi.IDA)}"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.JALA))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.JALA))
                speechEnDefault = "Moonrise ${nadiSpeechEn(SwaraNadi.IDA)} with ${tattvaEn(TattvaElement.JALA)} has started."
                speechHiDefault = "चन्द्रोदय की ${nadiSpeechHi(SwaraNadi.IDA)} और ${tattvaHi(TattvaElement.JALA)} शुरू हो गई है।"
                hasDuration = true
            }
            VedicAlertEventType.SWARA_MOONSET_NADI -> {
                titleEn = "Moonset · ${nadiLabelEn(SwaraNadi.IDA)}"
                titleHi = "चन्द्रास्त · ${nadiLabelHi(SwaraNadi.IDA)}"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.JALA))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.JALA))
                speechEnDefault = "Moonset ${nadiSpeechEn(SwaraNadi.IDA)} with ${tattvaEn(TattvaElement.JALA)} has started."
                speechHiDefault = "चन्द्रास्त की ${nadiSpeechHi(SwaraNadi.IDA)} और ${tattvaHi(TattvaElement.JALA)} शुरू हो गई है।"
                hasDuration = true
            }
            VedicAlertEventType.SWARA_TITHI_BOUNDARY -> {
                val (ttEn, ttHi) = tithiTattva(3)
                titleEn = "Śukla tṛtīyā Start · ${nadiLabelEn(SwaraNadi.IDA)}"
                titleHi = "शुक्ल तृतीया आरम्भ · ${nadiLabelHi(SwaraNadi.IDA)}"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, ttEn)
                metaHi = buildMetaLineHi(SwaraNadi.IDA, ttHi)
                speechEnDefault = "Śukla tṛtīyā ${nadiSpeechEn(SwaraNadi.IDA)} with $ttEn has started."
                speechHiDefault = "शुक्ल तृतीया की ${nadiSpeechHi(SwaraNadi.IDA)} और $ttHi शुरू हो गई है।"
                hasDuration = true
            }
            VedicAlertEventType.SWARA_NAKSHATRA_BOUNDARY -> {
                titleEn = "Puṣya Start · ${nadiLabelEn(SwaraNadi.IDA)}"
                titleHi = "पुष्य आरम्भ · ${nadiLabelHi(SwaraNadi.IDA)}"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.PRITHVI))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.PRITHVI))
                speechEnDefault = "Puṣya Nakshatra ${nadiSpeechEn(SwaraNadi.IDA)} with ${tattvaEn(TattvaElement.PRITHVI)} has started."
                speechHiDefault = "पुष्य नक्षत्र की ${nadiSpeechHi(SwaraNadi.IDA)} और ${tattvaHi(TattvaElement.PRITHVI)} शुरू हो गई है।"
                hasDuration = true
            }
            VedicAlertEventType.PLANETARY_HORA -> {
                titleEn = "Jupiter Hora"
                titleHi = "गुरु होरा"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.PRITHVI))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.PRITHVI))
                speechEnDefault = "Jupiter Hora with ${nadiSpeechEn(SwaraNadi.IDA)} and ${tattvaEn(TattvaElement.PRITHVI)} has started."
                speechHiDefault = "गुरु होरा में ${nadiSpeechHi(SwaraNadi.IDA)} और ${tattvaHi(TattvaElement.PRITHVI)} शुरू हो गया है।"
                hasDuration = true
            }
            VedicAlertEventType.BRAHMA_MUHURTA -> {
                titleEn = "Brahma Muhūrta"
                titleHi = "ब्रह्म मुहूर्त"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.AKASH))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.AKASH))
                speechEnDefault = "Brahma Muhurta with ${nadiSpeechEn(SwaraNadi.IDA)} and ${tattvaEn(TattvaElement.AKASH)} has started."
                speechHiDefault = "ब्रह्म मुहूर्त (${nadiSpeechHi(SwaraNadi.IDA)}, ${tattvaHi(TattvaElement.AKASH)}) शुरू हो गया है।"
                hasDuration = true
            }
            VedicAlertEventType.ABHIJIT_MUHURTA -> {
                titleEn = "Abhijit Muhūrta"
                titleHi = "अभिजित मुहूर्त"
                metaEn = buildMetaLineEn(SwaraNadi.PINGALA, tattvaEn(TattvaElement.TEJAS))
                metaHi = buildMetaLineHi(SwaraNadi.PINGALA, tattvaHi(TattvaElement.TEJAS))
                speechEnDefault = "Abhijit Muhurta with ${nadiSpeechEn(SwaraNadi.PINGALA)} and ${tattvaEn(TattvaElement.TEJAS)} has started."
                speechHiDefault = "अभिजित मुहूर्त (${nadiSpeechHi(SwaraNadi.PINGALA)}, ${tattvaHi(TattvaElement.TEJAS)}) शुरू हो गया है।"
                hasDuration = true
            }
            VedicAlertEventType.RAHU_KALA -> {
                titleEn = "Rāhu Kāla"
                titleHi = "राहु काल"
                metaEn = buildMetaLineEn(SwaraNadi.PINGALA, tattvaEn(TattvaElement.VAYU))
                metaHi = buildMetaLineHi(SwaraNadi.PINGALA, tattvaHi(TattvaElement.VAYU))
                speechEnDefault = "Rahu Kala caution window with ${nadiSpeechEn(SwaraNadi.PINGALA)} and ${tattvaEn(TattvaElement.VAYU)} has started."
                speechHiDefault = "राहु काल सावधानी (${nadiSpeechHi(SwaraNadi.PINGALA)}, ${tattvaHi(TattvaElement.VAYU)}) शुरू हो गया है।"
                hasDuration = true
            }
            VedicAlertEventType.YAMAGANDA -> {
                titleEn = "Yamagaṇḍa Kāla"
                titleHi = "यमगण्ड काल"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.VAYU))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.VAYU))
                speechEnDefault = "Yamaganda Kala with ${nadiSpeechEn(SwaraNadi.IDA)} and ${tattvaEn(TattvaElement.VAYU)} has started."
                speechHiDefault = "यमगण्ड काल (${nadiSpeechHi(SwaraNadi.IDA)}, ${tattvaHi(TattvaElement.VAYU)}) शुरू हो गया है।"
                hasDuration = true
            }
            VedicAlertEventType.GULIKA_KALA -> {
                titleEn = "Gulika Kāla"
                titleHi = "गुलिक काल"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.PRITHVI))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.PRITHVI))
                speechEnDefault = "Gulika Kala with ${nadiSpeechEn(SwaraNadi.IDA)} and ${tattvaEn(TattvaElement.PRITHVI)} has started."
                speechHiDefault = "गुलिक काल (${nadiSpeechHi(SwaraNadi.IDA)}, ${tattvaHi(TattvaElement.PRITHVI)}) शुरू हो गया है।"
                hasDuration = true
            }
            VedicAlertEventType.AUSPICIOUS_CHOGHADIYA -> {
                titleEn = "Amrita Choghadiya"
                titleHi = "अमृत चौघड़िया"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.JALA))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.JALA))
                speechEnDefault = "Amrita Choghadiya with ${nadiSpeechEn(SwaraNadi.IDA)} and ${tattvaEn(TattvaElement.JALA)} has started."
                speechHiDefault = "अमृत चौघड़िया में ${nadiSpeechHi(SwaraNadi.IDA)} और ${tattvaHi(TattvaElement.JALA)} शुरू हो गया है।"
                hasDuration = true
            }
            VedicAlertEventType.AGNIHOTRA_SUNRISE -> {
                titleEn = rule.eventType.titleEn
                titleHi = rule.eventType.titleHi
                metaEn = AgnihotraMantraCatalog.SUNRISE_OFFERING_BANNER_HI
                metaHi = AgnihotraMantraCatalog.SUNRISE_OFFERING_BANNER_HI
                speechEnDefault = AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNRISE)
                speechHiDefault = AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNRISE)
                hasDuration = false
            }
            VedicAlertEventType.AGNIHOTRA_SUNSET -> {
                titleEn = rule.eventType.titleEn
                titleHi = rule.eventType.titleHi
                metaEn = AgnihotraMantraCatalog.SUNSET_OFFERING_BANNER_HI
                metaHi = AgnihotraMantraCatalog.SUNSET_OFFERING_BANNER_HI
                speechEnDefault = AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNSET)
                speechHiDefault = AgnihotraMantraCatalog.encodedMantraSpeech(AgnihotraSession.SUNSET)
                hasDuration = false
            }
            VedicAlertEventType.SUNRISE -> {
                titleEn = "Local Sunrise · Sample"
                titleHi = "स्थानीय सूर्योदय"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.PRITHVI))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.PRITHVI))
                speechEnDefault = "Sunrise has arrived with ${nadiSpeechEn(SwaraNadi.IDA)} and ${tattvaEn(TattvaElement.PRITHVI)}."
                speechHiDefault = "सूर्योदय हो गया है। इस समय ${nadiSpeechHi(SwaraNadi.IDA)} और ${tattvaHi(TattvaElement.PRITHVI)} सक्रिय हैं।"
                hasDuration = false
            }
            VedicAlertEventType.SUNSET -> {
                titleEn = "Local Sunset · Sample"
                titleHi = "स्थानीय सूर्यास्त"
                metaEn = buildMetaLineEn(SwaraNadi.PINGALA, tattvaEn(TattvaElement.TEJAS))
                metaHi = buildMetaLineHi(SwaraNadi.PINGALA, tattvaHi(TattvaElement.TEJAS))
                speechEnDefault = "Sunset has arrived with ${nadiSpeechEn(SwaraNadi.PINGALA)} and ${tattvaEn(TattvaElement.TEJAS)}."
                speechHiDefault = "सूर्यास्त हो गया है। इस समय ${nadiSpeechHi(SwaraNadi.PINGALA)} और ${tattvaHi(TattvaElement.TEJAS)} सक्रिय हैं।"
                hasDuration = false
            }
            VedicAlertEventType.MOONRISE -> {
                titleEn = "Local Moonrise · Sample"
                titleHi = "स्थानीय चन्द्रोदय"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.JALA))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.JALA))
                speechEnDefault = "Moonrise has occurred with ${nadiSpeechEn(SwaraNadi.IDA)} and ${tattvaEn(TattvaElement.JALA)}."
                speechHiDefault = "चन्द्रोदय हो गया है। इस समय ${nadiSpeechHi(SwaraNadi.IDA)} और ${tattvaHi(TattvaElement.JALA)} सक्रिय हैं।"
                hasDuration = false
            }
            VedicAlertEventType.MOONSET -> {
                titleEn = "Local Moonset · Sample"
                titleHi = "स्थानीय चन्द्रास्त"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.JALA))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.JALA))
                speechEnDefault = "Moonset has occurred with ${nadiSpeechEn(SwaraNadi.IDA)} and ${tattvaEn(TattvaElement.JALA)}."
                speechHiDefault = "चन्द्रास्त हो गया है। इस समय ${nadiSpeechHi(SwaraNadi.IDA)} और ${tattvaHi(TattvaElement.JALA)} सक्रिय हैं।"
                hasDuration = false
            }
            VedicAlertEventType.TITHI_CHANGE -> {
                val (ttEn, ttHi) = tithiTattva(3)
                titleEn = "Tithi: Śukla pakṣa tṛtīyā"
                titleHi = "तिथि: शुक्ल तृतीया"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, ttEn)
                metaHi = buildMetaLineHi(SwaraNadi.IDA, ttHi)
                speechEnDefault = "Śukla pakṣa tṛtīyā Tithi with ${nadiSpeechEn(SwaraNadi.IDA)} has started."
                speechHiDefault = "शुक्ल तृतीया तिथि और ${nadiSpeechHi(SwaraNadi.IDA)} शुरू हो गई है।"
                hasDuration = true
            }
            VedicAlertEventType.NAKSHATRA_CHANGE -> {
                titleEn = "Nakshatra: Puṣya"
                titleHi = "नक्षत्र: पुष्य"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.PRITHVI))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.PRITHVI))
                speechEnDefault = "Puṣya Nakshatra with ${nadiSpeechEn(SwaraNadi.IDA)} has started."
                speechHiDefault = "पुष्य नक्षत्र और ${nadiSpeechHi(SwaraNadi.IDA)} शुरू हो गया है।"
                hasDuration = true
            }
            VedicAlertEventType.NAVTATA_NAKSHATRA_FEEDBACK -> {
                titleEn = "Nakshatra Ended · Share Feedback"
                titleHi = "नक्षत्र समाप्त · फीडबैक दें"
                metaEn = "Uttara Bhadrapada · How was your day? Tap to share Navtara feedback."
                metaHi = "उत्तर भाद्रपद · आपका यह दिन कैसा रहा? कृपया नवतारा में फीडबैक दें।"
                speechEnDefault = "Nakshatra has ended. How was your day? Please share your feedback in Navtara."
                speechHiDefault = "नक्षत्र समाप्त हो गया है। आपका यह दिन कैसा रहा, कृपया नवतारा में फीडबैक दें।"
                hasDuration = false
            }
            VedicAlertEventType.YOGA_CHANGE -> {
                titleEn = "Yoga: Siddha"
                titleHi = "योग: सिद्ध"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.PRITHVI))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.PRITHVI))
                speechEnDefault = "Siddha Yoga has started."
                speechHiDefault = "सिद्ध योग शुरू हो गया है।"
                hasDuration = true
            }
            VedicAlertEventType.KARANA_CHANGE -> {
                titleEn = "Karana: Bava"
                titleHi = "करण: बव"
                metaEn = buildMetaLineEn(SwaraNadi.IDA, tattvaEn(TattvaElement.PRITHVI))
                metaHi = buildMetaLineHi(SwaraNadi.IDA, tattvaHi(TattvaElement.PRITHVI))
                speechEnDefault = "Bava Karana has started."
                speechHiDefault = "बव करण शुरू हो गया है।"
                hasDuration = true
            }
            VedicAlertEventType.VRAT_OBSERVANCE -> {
                titleEn = "Śrī Hari Nirjalā Ekādaśī"
                titleHi = "निर्जला एकादशी"
                metaEn = null
                metaHi = null
                speechEnDefault = "Today is Śrī Hari Nirjalā Ekādaśī."
                speechHiDefault = "आज निर्जला एकादशी है।"
                hasDuration = true
            }
            VedicAlertEventType.MAJOR_FESTIVAL -> {
                titleEn = "Śrī Rāma Navamī"
                titleHi = "श्री राम नवमी"
                metaEn = null
                metaHi = null
                speechEnDefault = "Today is Śrī Rāma Navamī."
                speechHiDefault = "आज श्री राम नवमी है।"
                hasDuration = true
            }
        }

        val bodyEn = if (hasDuration) {
            formatRangeBody(
                timezone = timezone,
                isHindi = false,
                startMs = nowMs,
                endMs = sampleEndMs,
                prefixLine = null,
                metaLine = metaEn
            )
        } else {
            formatPointBody(
                timezone = timezone,
                isHindi = false,
                eventMs = nowMs,
                prefixLine = null,
                metaLine = metaEn
            )
        }

        val bodyHi = if (hasDuration) {
            formatRangeBody(
                timezone = timezone,
                isHindi = true,
                startMs = nowMs,
                endMs = sampleEndMs,
                prefixLine = null,
                metaLine = metaHi
            )
        } else {
            formatPointBody(
                timezone = timezone,
                isHindi = true,
                eventMs = nowMs,
                prefixLine = null,
                metaLine = metaHi
            )
        }

        return ScheduledAlertItem(
            id = "test_${rule.eventType.name}_$nowMs",
            requestCode = stableRequestCode("test_${rule.eventType.name}"),
            eventType = rule.eventType,
            triggerTimeMs = nowMs,
            eventStartTimeMs = nowMs,
            eventEndTimeMs = if (hasDuration) sampleEndMs else null,
            isAdvanceWarning = false,
            leadTimeMinutes = rule.leadTimeMinutes,
            titleEn = titleEn,
            titleHi = titleHi,
            bodyEn = bodyEn,
            bodyHi = bodyHi,
            speechEn = rule.customEnglishTemplate.trim().ifEmpty { speechEnDefault },
            speechHi = rule.customHindiTemplate.trim().ifEmpty { speechHiDefault },
            deliveryMode = rule.deliveryMode,
            tuneSource = rule.tuneSource,
            tuneUriOrId = rule.tuneUriOrId,
            voiceSource = rule.voiceSource,
            voiceRecordingId = rule.voiceRecordingId,
            status = ScheduledAlertStatus.DELIVERED,
            updatedAtMs = nowMs
        )
    }

    private fun collectCandidatesForDay(
        snap: PanchangaSnapshot,
        dailyHoras: DailyHoras,
        enabledTypes: Set<VedicAlertEventType>
    ): List<CandidateEvent> {
        val list = mutableListOf<CandidateEvent>()
        val dateKey = snap.dateIso
        val tz = snap.timezone

        fun activeNadiAt(epochMs: Long): SwaraNadi? =
            dailyHoras.horas.firstOrNull { epochMs in it.startTimeMs until it.endTimeMs }?.nadi

        fun activeTattvaAt(epochMs: Long): TattvaElement? =
            dailyHoras.horas
                .asSequence()
                .flatMap { it.tattvas.asSequence() }
                .firstOrNull { epochMs in it.startTimeMs until it.endTimeMs }
                ?.element

        // 1. Hora Sub-Tattva Transitions (every 5 sub-tattvas in all 24 horas)
        if (VedicAlertEventType.HORA_SUB_TATTVA in enabledTypes) {
            dailyHoras.horas.forEach { hora ->
                val rulerEn = hora.ruler
                val rulerHi = horaRulerHi(hora.ruler)
                val nEn = nadiLabelEn(hora.nadi)
                val nHi = nadiLabelHi(hora.nadi)
                val nSpeechEn = nadiSpeechEn(hora.nadi)
                val nSpeechHi = nadiSpeechHi(hora.nadi)
                hora.tattvas.forEachIndexed { idx, tp ->
                    val tEn = tattvaEn(tp.element)
                    val tHi = tattvaHi(tp.element)
                    val metaEn = "Nadi: $nEn · Tattva: $tEn"
                    val metaHi = "नाड़ी: $nHi · तत्व: $tHi"
                    list += CandidateEvent(
                        keySuffix = "${dateKey}_h${hora.index}_t$idx",
                        crossDayEntityKey = "h${hora.index}_t$idx",
                        eventType = VedicAlertEventType.HORA_SUB_TATTVA,
                        eventStartTimeMs = tp.startTimeMs,
                        eventEndTimeMs = tp.endTimeMs,
                        titleEn = "$tEn · $rulerEn Hora",
                        titleHi = "$tHi · $rulerHi होरा",
                        liveBodyEn = formatRangeBody(tz, false, tp.startTimeMs, tp.endTimeMs, null, metaEn),
                        liveBodyHi = formatRangeBody(tz, true, tp.startTimeMs, tp.endTimeMs, null, metaHi),
                        advanceBodyEn = { m -> formatRangeBody(tz, false, tp.startTimeMs, tp.endTimeMs, "Starts in $m minutes", metaEn) },
                        advanceBodyHi = { m -> formatRangeBody(tz, true, tp.startTimeMs, tp.endTimeMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                        liveSpeechEn = "$tEn in $rulerEn Hora with $nSpeechEn has started.",
                        liveSpeechHi = "$rulerHi होरा में $tHi और $nSpeechHi शुरू हो गई है।",
                        advanceSpeechEn = { m -> "$m minutes left for $tEn in $rulerEn Hora with $nSpeechEn." },
                        advanceSpeechHi = { m -> "$rulerHi होरा में $tHi और $nSpeechHi शुरू होने में $m मिनट बाकी हैं।" }
                    )
                }
            }
        }

        // 2. Daily Vara Tattva (at Sunrise until next Sunrise)
        if (VedicAlertEventType.VARA_TATTVA in enabledTypes) {
            val (vEn, vHi) = weekdayTattva(snap.weekday)
            val vaaraHi = VedicHindiNames.vaaraHi(snap.weekday, snap.vaara)
            val srNadi = snap.swaraYoga.sunriseSwara
            val nEn = nadiLabelEn(srNadi)
            val nHi = nadiLabelHi(srNadi)
            val nSpeechEn = nadiSpeechEn(srNadi)
            val nSpeechHi = nadiSpeechHi(srNadi)
            val metaEn = "Nadi: $nEn · Tattva: $vEn"
            val metaHi = "नाड़ी: $nHi · तत्व: $vHi"
            list += CandidateEvent(
                keySuffix = "${dateKey}_vara_tattva",
                crossDayEntityKey = "vara_tattva",
                eventType = VedicAlertEventType.VARA_TATTVA,
                eventStartTimeMs = snap.sunriseMs,
                eventEndTimeMs = snap.nextSunriseMs,
                titleEn = "${snap.vaara} Vara Tattva: $vEn",
                titleHi = "$vaaraHi वार तत्व: $vHi",
                liveBodyEn = formatRangeBody(tz, false, snap.sunriseMs, snap.nextSunriseMs, null, metaEn),
                liveBodyHi = formatRangeBody(tz, true, snap.sunriseMs, snap.nextSunriseMs, null, metaHi),
                advanceBodyEn = { m -> formatRangeBody(tz, false, snap.sunriseMs, snap.nextSunriseMs, "Starts in $m minutes", metaEn) },
                advanceBodyHi = { m -> formatRangeBody(tz, true, snap.sunriseMs, snap.nextSunriseMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                liveSpeechEn = "${snap.vaara} $vEn with $nSpeechEn has started.",
                liveSpeechHi = "$vaaraHi का $vHi और $nSpeechHi शुरू हो गया है।",
                advanceSpeechEn = { m -> "$m minutes left for ${snap.vaara} $vEn with $nSpeechEn." },
                advanceSpeechHi = { m -> "$vaaraHi का $vHi शुरू होने में $m मिनट बाकी हैं।" }
            )
        }

        // 3. Tithi Tattva Shift (at each Tithi transition)
        if (VedicAlertEventType.TITHI_TATTVA in enabledTypes) {
            snap.tithi.forEach { seg ->
                val startMs = seg.startTimeMs ?: return@forEach
                val (ttEn, ttHi) = tithiTattva(seg.number)
                val tithiHi = VedicHindiNames.tithiHi(seg.number, seg.name)
                val nadi = seg.swaraInfo?.startNadi ?: activeNadiAt(startMs)
                val metaEn = buildMetaLineEn(nadi, ttEn)
                val metaHi = buildMetaLineHi(nadi, ttHi)
                val nSuffixEn = nadi?.let { " with ${nadiSpeechEn(it)}" }.orEmpty()
                val nSuffixHi = nadi?.let { " और ${nadiSpeechHi(it)}" }.orEmpty()
                val afterEndEn = "After ${TimeFormatters.formatLocalizedDateTimeWithSeconds(snap.nextSunriseMs, tz, false)}"
                val afterEndHi = "${TimeFormatters.formatLocalizedDateTimeWithSeconds(snap.nextSunriseMs, tz, true)} के बाद"
                list += CandidateEvent(
                    keySuffix = "${dateKey}_tithi_tattva_${seg.number}",
                    crossDayEntityKey = "tithi_tattva_${seg.number}",
                    eventType = VedicAlertEventType.TITHI_TATTVA,
                    eventStartTimeMs = startMs,
                    eventEndTimeMs = seg.endTimeMs,
                    titleEn = "Tithi Tattva: $ttEn (${seg.name})",
                    titleHi = "तिथि तत्व: $ttHi ($tithiHi)",
                    liveBodyEn = formatRangeBody(tz, false, startMs, seg.endTimeMs, null, metaEn, afterEndEn),
                    liveBodyHi = formatRangeBody(tz, true, startMs, seg.endTimeMs, null, metaHi, afterEndHi),
                    advanceBodyEn = { m -> formatRangeBody(tz, false, startMs, seg.endTimeMs, "Starts in $m minutes", metaEn, afterEndEn) },
                    advanceBodyHi = { m -> formatRangeBody(tz, true, startMs, seg.endTimeMs, "शुरू होने में $m मिनट बाकी", metaHi, afterEndHi) },
                    liveSpeechEn = "${seg.name} Tithi $ttEn$nSuffixEn has started.",
                    liveSpeechHi = "$tithiHi तिथि का $ttHi$nSuffixHi शुरू हो गया है।",
                    advanceSpeechEn = { m -> "$m minutes left for ${seg.name} Tithi $ttEn$nSuffixEn." },
                    advanceSpeechHi = { m -> "$tithiHi तिथि का $ttHi$nSuffixHi शुरू होने में $m मिनट बाकी हैं।" }
                )
            }
        }

        // 4. Swara Nadi Celestial Windows (Sunrise = 1st Hora, Midday = 7th Hora, Sunset = 12th Hora)
        val swara = snap.swaraYoga
        val dayHoras = dailyHoras.horas.filter { it.isDay }

        if (VedicAlertEventType.SWARA_SUNRISE_NADI in enabledTypes) {
            val firstHora = dayHoras.getOrNull(0)
            val startMs = swara.sunriseWindow.startTimeMs ?: firstHora?.startTimeMs ?: snap.sunriseMs
            val endMs = swara.sunriseWindow.endTimeMs ?: firstHora?.endTimeMs
            val tattva = firstHora?.tattvas?.firstOrNull()?.element
            val nadi = swara.sunriseSwara
            val metaEn = buildMetaLineEn(nadi, tattva?.let(::tattvaEn))
            val metaHi = buildMetaLineHi(nadi, tattva?.let(::tattvaHi))
            val tSpeechEn = tattva?.let { " with ${tattvaEn(it)}" }.orEmpty()
            val tSpeechHi = tattva?.let { " और ${tattvaHi(it)}" }.orEmpty()
            list += CandidateEvent(
                keySuffix = "${dateKey}_swara_sunrise",
                crossDayEntityKey = "swara_sunrise",
                eventType = VedicAlertEventType.SWARA_SUNRISE_NADI,
                eventStartTimeMs = startMs,
                eventEndTimeMs = endMs,
                titleEn = "Sunrise · ${nadiLabelEn(nadi)}",
                titleHi = "सूर्योदय · ${nadiLabelHi(nadi)}",
                liveBodyEn = formatRangeBody(tz, false, startMs, endMs, null, metaEn),
                liveBodyHi = formatRangeBody(tz, true, startMs, endMs, null, metaHi),
                advanceBodyEn = { m -> formatRangeBody(tz, false, startMs, endMs, "Starts in $m minutes", metaEn) },
                advanceBodyHi = { m -> formatRangeBody(tz, true, startMs, endMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                liveSpeechEn = "Sunrise ${nadiSpeechEn(nadi)}$tSpeechEn has started.",
                liveSpeechHi = "सूर्योदय की ${nadiSpeechHi(nadi)}$tSpeechHi शुरू हो गई है।",
                advanceSpeechEn = { m -> "$m minutes left for Sunrise ${nadiSpeechEn(nadi)}$tSpeechEn." },
                advanceSpeechHi = { m -> "सूर्योदय की ${nadiSpeechHi(nadi)}$tSpeechHi शुरू होने में $m मिनट बाकी हैं।" }
            )
        }

        if (VedicAlertEventType.SWARA_MIDDAY_NADI in enabledTypes) {
            val seventhHora = dayHoras.getOrNull(6)
            val startMs = swara.middayWindow.startTimeMs ?: seventhHora?.startTimeMs
                ?: (snap.sunriseMs + (snap.sunsetMs - snap.sunriseMs) / 2L)
            val endMs = swara.middayWindow.endTimeMs ?: seventhHora?.endTimeMs
            val tattva = seventhHora?.tattvas?.firstOrNull()?.element
            val nadi = swara.middayWindow.nadi
            val metaEn = buildMetaLineEn(nadi, tattva?.let(::tattvaEn))
            val metaHi = buildMetaLineHi(nadi, tattva?.let(::tattvaHi))
            val tSpeechEn = tattva?.let { " with ${tattvaEn(it)}" }.orEmpty()
            val tSpeechHi = tattva?.let { " और ${tattvaHi(it)}" }.orEmpty()
            list += CandidateEvent(
                keySuffix = "${dateKey}_swara_midday",
                crossDayEntityKey = "swara_midday",
                eventType = VedicAlertEventType.SWARA_MIDDAY_NADI,
                eventStartTimeMs = startMs,
                eventEndTimeMs = endMs,
                titleEn = "Midday · ${nadiLabelEn(nadi)}",
                titleHi = "मध्याह्न · ${nadiLabelHi(nadi)}",
                liveBodyEn = formatRangeBody(tz, false, startMs, endMs, null, metaEn),
                liveBodyHi = formatRangeBody(tz, true, startMs, endMs, null, metaHi),
                advanceBodyEn = { m -> formatRangeBody(tz, false, startMs, endMs, "Starts in $m minutes", metaEn) },
                advanceBodyHi = { m -> formatRangeBody(tz, true, startMs, endMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                liveSpeechEn = "Midday ${nadiSpeechEn(nadi)}$tSpeechEn has started.",
                liveSpeechHi = "मध्याह्न की ${nadiSpeechHi(nadi)}$tSpeechHi शुरू हो गई है।",
                advanceSpeechEn = { m -> "$m minutes left for Midday ${nadiSpeechEn(nadi)}$tSpeechEn." },
                advanceSpeechHi = { m -> "मध्याह्न की ${nadiSpeechHi(nadi)}$tSpeechHi शुरू होने में $m मिनट बाकी हैं।" }
            )
        }

        // Sunset Swara: single alert at 12th Day Hora window start (matching 1st & 7th Hora behavior)
        if (VedicAlertEventType.SWARA_SUNSET_NADI in enabledTypes) {
            val twelfthHora = dayHoras.getOrNull(11)
            val startMs = swara.sunsetWindow.startTimeMs ?: twelfthHora?.startTimeMs
                ?: (snap.sunsetMs - ((snap.sunsetMs - snap.sunriseMs) / 12L))
            val endMs = swara.sunsetWindow.endTimeMs ?: twelfthHora?.endTimeMs ?: snap.sunsetMs
            val tattva = twelfthHora?.tattvas?.firstOrNull()?.element
            val nadi = swara.sunsetSwara
            val metaEn = buildMetaLineEn(nadi, tattva?.let(::tattvaEn))
            val metaHi = buildMetaLineHi(nadi, tattva?.let(::tattvaHi))
            val tSpeechEn = tattva?.let { " with ${tattvaEn(it)}" }.orEmpty()
            val tSpeechHi = tattva?.let { " और ${tattvaHi(it)}" }.orEmpty()
            list += CandidateEvent(
                keySuffix = "${dateKey}_swara_sunset_window",
                crossDayEntityKey = "swara_sunset_window",
                eventType = VedicAlertEventType.SWARA_SUNSET_NADI,
                eventStartTimeMs = startMs,
                eventEndTimeMs = endMs,
                titleEn = "Sunset · ${nadiLabelEn(nadi)}",
                titleHi = "सूर्यास्त · ${nadiLabelHi(nadi)}",
                liveBodyEn = formatRangeBody(tz, false, startMs, endMs, null, metaEn),
                liveBodyHi = formatRangeBody(tz, true, startMs, endMs, null, metaHi),
                advanceBodyEn = { m -> formatRangeBody(tz, false, startMs, endMs, "Starts in $m minutes", metaEn) },
                advanceBodyHi = { m -> formatRangeBody(tz, true, startMs, endMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                liveSpeechEn = "Sunset ${nadiSpeechEn(nadi)}$tSpeechEn has started.",
                liveSpeechHi = "सूर्यास्त की ${nadiSpeechHi(nadi)}$tSpeechHi शुरू हो गई है।",
                advanceSpeechEn = { m -> "$m minutes left for Sunset ${nadiSpeechEn(nadi)}$tSpeechEn." },
                advanceSpeechHi = { m -> "सूर्यास्त की ${nadiSpeechHi(nadi)}$tSpeechHi शुरू होने में $m मिनट बाकी हैं।" }
            )
        }

        val moonriseForSwara = snap.moonrise
        if (VedicAlertEventType.SWARA_MOONRISE_NADI in enabledTypes && (swara.moonriseWindow?.startTimeMs != null || snap.moonriseMs != null || moonriseForSwara != null)) {
            val startMs = swara.moonriseWindow?.startTimeMs
                ?: snap.moonriseMs
                ?: moonriseForSwara?.let { parseLocalTimeOnDate(snap.dateIso, it, tz) }
            if (startMs != null) {
                val endMs = swara.moonriseWindow?.endTimeMs ?: (startMs + 3_600_000L)
                val tattva = activeTattvaAt(startMs)
                val nadi = swara.moonriseSwara
                val metaEn = buildMetaLineEn(nadi, tattva?.let(::tattvaEn))
                val metaHi = buildMetaLineHi(nadi, tattva?.let(::tattvaHi))
                val tSpeechEn = tattva?.let { " with ${tattvaEn(it)}" }.orEmpty()
                val tSpeechHi = tattva?.let { " और ${tattvaHi(it)}" }.orEmpty()
                list += CandidateEvent(
                    keySuffix = "${dateKey}_swara_moonrise",
                    crossDayEntityKey = "swara_moonrise",
                    eventType = VedicAlertEventType.SWARA_MOONRISE_NADI,
                    eventStartTimeMs = startMs,
                    eventEndTimeMs = endMs,
                    titleEn = "Moonrise · ${nadiLabelEn(nadi)}",
                    titleHi = "चन्द्रोदय · ${nadiLabelHi(nadi)}",
                    liveBodyEn = formatRangeBody(tz, false, startMs, endMs, null, metaEn),
                    liveBodyHi = formatRangeBody(tz, true, startMs, endMs, null, metaHi),
                    advanceBodyEn = { m -> formatRangeBody(tz, false, startMs, endMs, "Starts in $m minutes", metaEn) },
                    advanceBodyHi = { m -> formatRangeBody(tz, true, startMs, endMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                    liveSpeechEn = "Moonrise ${nadiSpeechEn(nadi)}$tSpeechEn has started.",
                    liveSpeechHi = "चन्द्रोदय की ${nadiSpeechHi(nadi)}$tSpeechHi शुरू हो गई है।",
                    advanceSpeechEn = { m -> "$m minutes left for Moonrise ${nadiSpeechEn(nadi)}$tSpeechEn." },
                    advanceSpeechHi = { m -> "चन्द्रोदय की ${nadiSpeechHi(nadi)}$tSpeechHi शुरू होने में $m मिनट बाकी हैं।" }
                )
            }
        }

        // Moonset Swara: single alert 1 hour before Moonset (matching Swara window start)
        val moonsetForSwara = snap.moonset
        if (VedicAlertEventType.SWARA_MOONSET_NADI in enabledTypes && (swara.moonsetWindow?.startTimeMs != null || snap.moonsetMs != null || moonsetForSwara != null)) {
            val moonsetEndMs = swara.moonsetWindow?.endTimeMs
                ?: snap.moonsetMs
                ?: moonsetForSwara?.let { parseLocalTimeOnDate(snap.dateIso, it, tz) }
            val startMs = swara.moonsetWindow?.startTimeMs ?: moonsetEndMs?.minus(3_600_000L)
            if (startMs != null) {
                val endMs = moonsetEndMs ?: (startMs + 3_600_000L)
                val tattva = activeTattvaAt(startMs)
                val nadi = swara.moonsetSwara
                val metaEn = buildMetaLineEn(nadi, tattva?.let(::tattvaEn))
                val metaHi = buildMetaLineHi(nadi, tattva?.let(::tattvaHi))
                val tSpeechEn = tattva?.let { " with ${tattvaEn(it)}" }.orEmpty()
                val tSpeechHi = tattva?.let { " और ${tattvaHi(it)}" }.orEmpty()
                list += CandidateEvent(
                    keySuffix = "${dateKey}_swara_moonset_window",
                    crossDayEntityKey = "swara_moonset_window",
                    eventType = VedicAlertEventType.SWARA_MOONSET_NADI,
                    eventStartTimeMs = startMs,
                    eventEndTimeMs = endMs,
                    titleEn = "Moonset · ${nadiLabelEn(nadi)}",
                    titleHi = "चन्द्रास्त · ${nadiLabelHi(nadi)}",
                    liveBodyEn = formatRangeBody(tz, false, startMs, endMs, null, metaEn),
                    liveBodyHi = formatRangeBody(tz, true, startMs, endMs, null, metaHi),
                    advanceBodyEn = { m -> formatRangeBody(tz, false, startMs, endMs, "Starts in $m minutes", metaEn) },
                    advanceBodyHi = { m -> formatRangeBody(tz, true, startMs, endMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                    liveSpeechEn = "Moonset ${nadiSpeechEn(nadi)}$tSpeechEn has started.",
                    liveSpeechHi = "चन्द्रास्त की ${nadiSpeechHi(nadi)}$tSpeechHi शुरू हो गई है।",
                    advanceSpeechEn = { m -> "$m minutes left for Moonset ${nadiSpeechEn(nadi)}$tSpeechEn." },
                    advanceSpeechHi = { m -> "चन्द्रास्त की ${nadiSpeechHi(nadi)}$tSpeechHi शुरू होने में $m मिनट बाकी हैं।" }
                )
            }
        }

        if (VedicAlertEventType.SWARA_TITHI_BOUNDARY in enabledTypes) {
            snap.tithi.forEach { seg ->
                val tithiHi = VedicHindiNames.tithiHi(seg.number, seg.name)
                val (ttEn, ttHi) = tithiTattva(seg.number)
                val startEvt = seg.swaraInfo?.startEvent
                if (startEvt != null) {
                    val metaEn = buildMetaLineEn(startEvt.nadi, ttEn)
                    val metaHi = buildMetaLineHi(startEvt.nadi, ttHi)
                    list += CandidateEvent(
                        keySuffix = "${dateKey}_swara_tithi_start_${seg.number}",
                        crossDayEntityKey = "swara_tithi_start_${seg.number}",
                        eventType = VedicAlertEventType.SWARA_TITHI_BOUNDARY,
                        eventStartTimeMs = startEvt.startTimeMs,
                        eventEndTimeMs = startEvt.endTimeMs,
                        titleEn = "${seg.name} Start · ${nadiLabelEn(startEvt.nadi)}",
                        titleHi = "$tithiHi आरम्भ · ${nadiLabelHi(startEvt.nadi)}",
                        liveBodyEn = formatRangeBody(tz, false, startEvt.startTimeMs, startEvt.endTimeMs, null, metaEn),
                        liveBodyHi = formatRangeBody(tz, true, startEvt.startTimeMs, startEvt.endTimeMs, null, metaHi),
                        advanceBodyEn = { m -> formatRangeBody(tz, false, startEvt.startTimeMs, startEvt.endTimeMs, "Starts in $m minutes", metaEn) },
                        advanceBodyHi = { m -> formatRangeBody(tz, true, startEvt.startTimeMs, startEvt.endTimeMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                        liveSpeechEn = "${seg.name} ${nadiSpeechEn(startEvt.nadi)} with $ttEn has started.",
                        liveSpeechHi = "$tithiHi की ${nadiSpeechHi(startEvt.nadi)} और $ttHi शुरू हो गई है।",
                        advanceSpeechEn = { m -> "$m minutes left for ${seg.name} ${nadiSpeechEn(startEvt.nadi)} with $ttEn." },
                        advanceSpeechHi = { m -> "$tithiHi की ${nadiSpeechHi(startEvt.nadi)} शुरू होने में $m मिनट बाकी हैं।" }
                    )
                }
                val endEvt = seg.swaraInfo?.endEvent
                if (endEvt != null) {
                    val metaEn = buildMetaLineEn(endEvt.nadi, ttEn)
                    val metaHi = buildMetaLineHi(endEvt.nadi, ttHi)
                    list += CandidateEvent(
                        keySuffix = "${dateKey}_swara_tithi_end_${seg.number}",
                        crossDayEntityKey = "swara_tithi_end_${seg.number}",
                        eventType = VedicAlertEventType.SWARA_TITHI_BOUNDARY,
                        eventStartTimeMs = endEvt.startTimeMs,
                        eventEndTimeMs = endEvt.endTimeMs,
                        titleEn = "${seg.name} Closing · ${nadiLabelEn(endEvt.nadi)}",
                        titleHi = "$tithiHi समाप्ति · ${nadiLabelHi(endEvt.nadi)}",
                        liveBodyEn = formatRangeBody(tz, false, endEvt.startTimeMs, endEvt.endTimeMs, null, metaEn),
                        liveBodyHi = formatRangeBody(tz, true, endEvt.startTimeMs, endEvt.endTimeMs, null, metaHi),
                        advanceBodyEn = { m -> formatRangeBody(tz, false, endEvt.startTimeMs, endEvt.endTimeMs, "Starts in $m minutes", metaEn) },
                        advanceBodyHi = { m -> formatRangeBody(tz, true, endEvt.startTimeMs, endEvt.endTimeMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                        liveSpeechEn = "${seg.name} closing ${nadiSpeechEn(endEvt.nadi)} with $ttEn has started.",
                        liveSpeechHi = "$tithiHi समाप्ति की ${nadiSpeechHi(endEvt.nadi)} और $ttHi शुरू हो गई है।",
                        advanceSpeechEn = { m -> "$m minutes left for ${seg.name} closing ${nadiSpeechEn(endEvt.nadi)}." },
                        advanceSpeechHi = { m -> "$tithiHi समाप्ति की ${nadiSpeechHi(endEvt.nadi)} शुरू होने में $m मिनट बाकी हैं।" }
                    )
                }
            }
        }

        if (VedicAlertEventType.SWARA_NAKSHATRA_BOUNDARY in enabledTypes) {
            snap.nakshatra.forEach { seg ->
                val nakHi = VedicHindiNames.nakshatraHi(seg.number, seg.name)
                val startEvt = seg.swaraInfo?.startEvent
                if (startEvt != null) {
                    val tattva = activeTattvaAt(startEvt.startTimeMs)
                    val metaEn = buildMetaLineEn(startEvt.nadi, tattva?.let(::tattvaEn))
                    val metaHi = buildMetaLineHi(startEvt.nadi, tattva?.let(::tattvaHi))
                    val tSpeechEn = tattva?.let { " with ${tattvaEn(it)}" }.orEmpty()
                    val tSpeechHi = tattva?.let { " और ${tattvaHi(it)}" }.orEmpty()
                    list += CandidateEvent(
                        keySuffix = "${dateKey}_swara_nak_start_${seg.number}",
                        crossDayEntityKey = "swara_nak_start_${seg.number}",
                        eventType = VedicAlertEventType.SWARA_NAKSHATRA_BOUNDARY,
                        eventStartTimeMs = startEvt.startTimeMs,
                        eventEndTimeMs = startEvt.endTimeMs,
                        titleEn = "${seg.name} Start · ${nadiLabelEn(startEvt.nadi)}",
                        titleHi = "$nakHi आरम्भ · ${nadiLabelHi(startEvt.nadi)}",
                        liveBodyEn = formatRangeBody(tz, false, startEvt.startTimeMs, startEvt.endTimeMs, null, metaEn),
                        liveBodyHi = formatRangeBody(tz, true, startEvt.startTimeMs, startEvt.endTimeMs, null, metaHi),
                        advanceBodyEn = { m -> formatRangeBody(tz, false, startEvt.startTimeMs, startEvt.endTimeMs, "Starts in $m minutes", metaEn) },
                        advanceBodyHi = { m -> formatRangeBody(tz, true, startEvt.startTimeMs, startEvt.endTimeMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                        liveSpeechEn = "${seg.name} Nakshatra ${nadiSpeechEn(startEvt.nadi)}$tSpeechEn has started.",
                        liveSpeechHi = "$nakHi नक्षत्र की ${nadiSpeechHi(startEvt.nadi)}$tSpeechHi शुरू हो गई है।",
                        advanceSpeechEn = { m -> "$m minutes left for ${seg.name} Nakshatra ${nadiSpeechEn(startEvt.nadi)}$tSpeechEn." },
                        advanceSpeechHi = { m -> "$nakHi नक्षत्र की ${nadiSpeechHi(startEvt.nadi)}$tSpeechHi शुरू होने में $m मिनट बाकी हैं।" }
                    )
                }
                val endEvt = seg.swaraInfo?.endEvent
                if (endEvt != null) {
                    val tattva = activeTattvaAt(endEvt.startTimeMs)
                    val metaEn = buildMetaLineEn(endEvt.nadi, tattva?.let(::tattvaEn))
                    val metaHi = buildMetaLineHi(endEvt.nadi, tattva?.let(::tattvaHi))
                    val tSpeechEn = tattva?.let { " with ${tattvaEn(it)}" }.orEmpty()
                    val tSpeechHi = tattva?.let { " और ${tattvaHi(it)}" }.orEmpty()
                    list += CandidateEvent(
                        keySuffix = "${dateKey}_swara_nak_end_${seg.number}",
                        crossDayEntityKey = "swara_nak_end_${seg.number}",
                        eventType = VedicAlertEventType.SWARA_NAKSHATRA_BOUNDARY,
                        eventStartTimeMs = endEvt.startTimeMs,
                        eventEndTimeMs = endEvt.endTimeMs,
                        titleEn = "${seg.name} Closing · ${nadiLabelEn(endEvt.nadi)}",
                        titleHi = "$nakHi समाप्ति · ${nadiLabelHi(endEvt.nadi)}",
                        liveBodyEn = formatRangeBody(tz, false, endEvt.startTimeMs, endEvt.endTimeMs, null, metaEn),
                        liveBodyHi = formatRangeBody(tz, true, endEvt.startTimeMs, endEvt.endTimeMs, null, metaHi),
                        advanceBodyEn = { m -> formatRangeBody(tz, false, endEvt.startTimeMs, endEvt.endTimeMs, "Starts in $m minutes", metaEn) },
                        advanceBodyHi = { m -> formatRangeBody(tz, true, endEvt.startTimeMs, endEvt.endTimeMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                        liveSpeechEn = "${seg.name} Nakshatra closing ${nadiSpeechEn(endEvt.nadi)}$tSpeechEn has started.",
                        liveSpeechHi = "$nakHi नक्षत्र समाप्ति की ${nadiSpeechHi(endEvt.nadi)}$tSpeechHi शुरू हो गई है।",
                        advanceSpeechEn = { m -> "$m minutes left for ${seg.name} Nakshatra closing ${nadiSpeechEn(endEvt.nadi)}$tSpeechEn." },
                        advanceSpeechHi = { m -> "$nakHi नक्षत्र समाप्ति की ${nadiSpeechHi(endEvt.nadi)}$tSpeechHi शुरू होने में $m मिनट बाकी हैं।" }
                    )
                }
            }
        }

        // 5. Planetary Horas
        if (VedicAlertEventType.PLANETARY_HORA in enabledTypes) {
            dailyHoras.horas.forEach { hora ->
                val rulerEn = hora.ruler
                val rulerHi = horaRulerHi(hora.ruler)
                val firstTattva = hora.tattvas.firstOrNull()?.element
                val metaEn = buildMetaLineEn(hora.nadi, firstTattva?.let(::tattvaEn))
                val metaHi = buildMetaLineHi(hora.nadi, firstTattva?.let(::tattvaHi))
                val tSpeechEn = firstTattva?.let { " and ${tattvaEn(it)}" }.orEmpty()
                val tSpeechHi = firstTattva?.let { " और ${tattvaHi(it)}" }.orEmpty()
                list += CandidateEvent(
                    keySuffix = "${dateKey}_hora_${hora.index}",
                    crossDayEntityKey = "hora_${hora.index}",
                    eventType = VedicAlertEventType.PLANETARY_HORA,
                    eventStartTimeMs = hora.startTimeMs,
                    eventEndTimeMs = hora.endTimeMs,
                    titleEn = "$rulerEn Hora",
                    titleHi = "$rulerHi होरा",
                    liveBodyEn = formatRangeBody(tz, false, hora.startTimeMs, hora.endTimeMs, null, metaEn),
                    liveBodyHi = formatRangeBody(tz, true, hora.startTimeMs, hora.endTimeMs, null, metaHi),
                    advanceBodyEn = { m -> formatRangeBody(tz, false, hora.startTimeMs, hora.endTimeMs, "Starts in $m minutes", metaEn) },
                    advanceBodyHi = { m -> formatRangeBody(tz, true, hora.startTimeMs, hora.endTimeMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                    liveSpeechEn = "$rulerEn Hora with ${nadiSpeechEn(hora.nadi)}$tSpeechEn has started.",
                    liveSpeechHi = "$rulerHi होरा में ${nadiSpeechHi(hora.nadi)}$tSpeechHi शुरू हो गया है।",
                    advanceSpeechEn = { m -> "$m minutes left for $rulerEn Hora with ${nadiSpeechEn(hora.nadi)}$tSpeechEn." },
                    advanceSpeechHi = { m -> "$rulerHi होरा में ${nadiSpeechHi(hora.nadi)}$tSpeechHi शुरू होने में $m मिनट बाकी हैं।" }
                )
            }
        }

        // 6. Muhurtas & Choghadiya
        fun addTimingAlert(
            type: VedicAlertEventType,
            interval: TimingInterval,
            titleEn: String,
            titleHi: String,
            speechNameEn: String,
            speechNameHi: String
        ) {
            if (type !in enabledTypes) return
            val startMs = interval.startTimeMs ?: return
            val endMs = interval.endTimeMs
            val nadi = activeNadiAt(startMs)
            val tattva = activeTattvaAt(startMs)
            val metaEn = buildMetaLineEn(nadi, tattva?.let(::tattvaEn))
            val metaHi = buildMetaLineHi(nadi, tattva?.let(::tattvaHi))
            val nSpeechEn = nadi?.let { " with ${nadiSpeechEn(it)}" }.orEmpty()
            val tSpeechEn = tattva?.let { " and ${tattvaEn(it)}" }.orEmpty()
            val nSpeechHi = nadi?.let { " (${nadiSpeechHi(it)}" + (tattva?.let { t -> ", ${tattvaHi(t)}" } ?: "") + ")" }.orEmpty()
            list += CandidateEvent(
                keySuffix = "${dateKey}_${type.name.lowercase()}",
                crossDayEntityKey = type.name.lowercase(),
                eventType = type,
                eventStartTimeMs = startMs,
                eventEndTimeMs = endMs,
                titleEn = titleEn,
                titleHi = titleHi,
                liveBodyEn = formatRangeBody(tz, false, startMs, endMs, null, metaEn),
                liveBodyHi = formatRangeBody(tz, true, startMs, endMs, null, metaHi),
                advanceBodyEn = { m -> formatRangeBody(tz, false, startMs, endMs, "Starts in $m minutes", metaEn) },
                advanceBodyHi = { m -> formatRangeBody(tz, true, startMs, endMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                liveSpeechEn = "$speechNameEn$nSpeechEn$tSpeechEn has started.",
                liveSpeechHi = "$speechNameHi$nSpeechHi शुरू हो गया है।",
                advanceSpeechEn = { m -> "$m minutes left for $speechNameEn$nSpeechEn$tSpeechEn." },
                advanceSpeechHi = { m -> "$speechNameHi शुरू होने में $m मिनट बाकी हैं।" }
            )
        }

        addTimingAlert(VedicAlertEventType.BRAHMA_MUHURTA, snap.brahmaMuhurta, "Brahma Muhūrta", "ब्रह्म मुहूर्त", "Brahma Muhurta", "ब्रह्म मुहूर्त")
        addTimingAlert(VedicAlertEventType.ABHIJIT_MUHURTA, snap.abhijitMuhurta, "Abhijit Muhūrta", "अभिजित मुहूर्त", "Abhijit Muhurta", "अभिजित मुहूर्त")
        addTimingAlert(VedicAlertEventType.RAHU_KALA, snap.rahuKala, "Rāhu Kāla", "राहु काल", "Rahu Kala", "राहु काल")
        addTimingAlert(VedicAlertEventType.YAMAGANDA, snap.yamaganda, "Yamagaṇḍa Kāla", "यमगण्ड काल", "Yamaganda Kala", "यमगण्ड काल")
        addTimingAlert(VedicAlertEventType.GULIKA_KALA, snap.gulikaKala, "Gulika Kāla", "गुलिक काल", "Gulika Kala", "गुलिक काल")

        if (VedicAlertEventType.AUSPICIOUS_CHOGHADIYA in enabledTypes) {
            (snap.gauriChoghadiyaDay + snap.gauriChoghadiyaNight)
                .filter { it.isAuspicious && it.startTimeMs != null }
                .forEachIndexed { idx, chog ->
                    val startMs = chog.startTimeMs!!
                    val endMs = chog.endTimeMs
                    val nameEn = chog.name ?: "Auspicious Choghadiya"
                    val nameHi = choghadiyaHi(nameEn)
                    val nadi = activeNadiAt(startMs)
                    val tattva = activeTattvaAt(startMs)
                    val metaEn = buildMetaLineEn(nadi, tattva?.let(::tattvaEn))
                    val metaHi = buildMetaLineHi(nadi, tattva?.let(::tattvaHi))
                    val nSpeechEn = nadi?.let { " with ${nadiSpeechEn(it)}" }.orEmpty()
                    val tSpeechEn = tattva?.let { " and ${tattvaEn(it)}" }.orEmpty()
                    val ntSpeechHi = when {
                        nadi != null && tattva != null -> " में ${nadiSpeechHi(nadi)} और ${tattvaHi(tattva)}"
                        nadi != null -> " में ${nadiSpeechHi(nadi)}"
                        tattva != null -> " में ${tattvaHi(tattva)}"
                        else -> ""
                    }
                    list += CandidateEvent(
                        keySuffix = "${dateKey}_chog_$idx",
                        crossDayEntityKey = "chog_${idx}_${nameEn.lowercase(Locale.US)}",
                        eventType = VedicAlertEventType.AUSPICIOUS_CHOGHADIYA,
                        eventStartTimeMs = startMs,
                        eventEndTimeMs = endMs,
                        titleEn = "$nameEn Choghadiya",
                        titleHi = "$nameHi चौघड़िया",
                        liveBodyEn = formatRangeBody(tz, false, startMs, endMs, null, metaEn),
                        liveBodyHi = formatRangeBody(tz, true, startMs, endMs, null, metaHi),
                        advanceBodyEn = { m -> formatRangeBody(tz, false, startMs, endMs, "Starts in $m minutes", metaEn) },
                        advanceBodyHi = { m -> formatRangeBody(tz, true, startMs, endMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                        liveSpeechEn = "$nameEn Choghadiya$nSpeechEn$tSpeechEn has started.",
                        liveSpeechHi = "$nameHi चौघड़िया$ntSpeechHi शुरू हो गया है।",
                        advanceSpeechEn = { m -> "$m minutes left for $nameEn Choghadiya$nSpeechEn$tSpeechEn." },
                        advanceSpeechHi = { m -> "$nameHi चौघड़िया शुरू होने में $m मिनट बाकी हैं।" }
                    )
                }
        }

        // 7. Sun, Moon & Five Angas
        if (VedicAlertEventType.SUNRISE in enabledTypes) {
            val srNadi = swara.sunriseSwara
            val tattva = dayHoras.getOrNull(0)?.tattvas?.firstOrNull()?.element ?: activeTattvaAt(snap.sunriseMs)
            val metaEn = buildMetaLineEn(srNadi, tattva?.let(::tattvaEn))
            val metaHi = buildMetaLineHi(srNadi, tattva?.let(::tattvaHi))
            val tSpeechEn = tattva?.let { " and ${tattvaEn(it)}" }.orEmpty()
            val tSpeechHi = tattva?.let { " और ${tattvaHi(it)}" }.orEmpty()
            list += CandidateEvent(
                keySuffix = "${dateKey}_sunrise",
                crossDayEntityKey = "sunrise",
                eventType = VedicAlertEventType.SUNRISE,
                eventStartTimeMs = snap.sunriseMs,
                titleEn = "Local Sunrise · ${snap.city}",
                titleHi = "स्थानीय सूर्योदय · ${snap.city}",
                liveBodyEn = formatPointBody(tz, false, snap.sunriseMs, null, metaEn),
                liveBodyHi = formatPointBody(tz, true, snap.sunriseMs, null, metaHi),
                advanceBodyEn = { m -> formatPointBody(tz, false, snap.sunriseMs, "Starts in $m minutes", metaEn) },
                advanceBodyHi = { m -> formatPointBody(tz, true, snap.sunriseMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                liveSpeechEn = "Sunrise has arrived with ${nadiSpeechEn(srNadi)}$tSpeechEn.",
                liveSpeechHi = "सूर्योदय हो गया है। इस समय ${nadiSpeechHi(srNadi)}$tSpeechHi सक्रिय हैं।",
                advanceSpeechEn = { m -> "$m minutes left for Sunrise with ${nadiSpeechEn(srNadi)}$tSpeechEn." },
                advanceSpeechHi = { m -> "सूर्योदय होने में $m मिनट बाकी हैं।" }
            )
        }

        if (VedicAlertEventType.SUNSET in enabledTypes) {
            val ssNadi = swara.sunsetSwara
            val tattva = activeTattvaAt(snap.sunsetMs)
            val metaEn = buildMetaLineEn(ssNadi, tattva?.let(::tattvaEn))
            val metaHi = buildMetaLineHi(ssNadi, tattva?.let(::tattvaHi))
            val tSpeechEn = tattva?.let { " and ${tattvaEn(it)}" }.orEmpty()
            val tSpeechHi = tattva?.let { " और ${tattvaHi(it)}" }.orEmpty()
            list += CandidateEvent(
                keySuffix = "${dateKey}_sunset",
                crossDayEntityKey = "sunset",
                eventType = VedicAlertEventType.SUNSET,
                eventStartTimeMs = snap.sunsetMs,
                titleEn = "Local Sunset · ${snap.city}",
                titleHi = "स्थानीय सूर्यास्त · ${snap.city}",
                liveBodyEn = formatPointBody(tz, false, snap.sunsetMs, null, metaEn),
                liveBodyHi = formatPointBody(tz, true, snap.sunsetMs, null, metaHi),
                advanceBodyEn = { m -> formatPointBody(tz, false, snap.sunsetMs, "Starts in $m minutes", metaEn) },
                advanceBodyHi = { m -> formatPointBody(tz, true, snap.sunsetMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                liveSpeechEn = "Sunset has arrived with ${nadiSpeechEn(ssNadi)}$tSpeechEn.",
                liveSpeechHi = "सूर्यास्त हो गया है। इस समय ${nadiSpeechHi(ssNadi)}$tSpeechHi सक्रिय हैं।",
                advanceSpeechEn = { m -> "$m minutes left for Sunset." },
                advanceSpeechHi = { m -> "सूर्यास्त होने में $m मिनट बाकी हैं।" }
            )
        }

        val moonriseTime = snap.moonrise
        if (VedicAlertEventType.MOONRISE in enabledTypes && (snap.moonriseMs != null || moonriseTime != null)) {
            val moonriseMs = snap.moonriseMs ?: moonriseTime?.let { parseLocalTimeOnDate(snap.dateIso, it, tz) }
            if (moonriseMs != null) {
                val mrNadi = swara.moonriseSwara
                val tattva = activeTattvaAt(moonriseMs)
                val metaEn = buildMetaLineEn(mrNadi, tattva?.let(::tattvaEn))
                val metaHi = buildMetaLineHi(mrNadi, tattva?.let(::tattvaHi))
                val tSpeechEn = tattva?.let { " and ${tattvaEn(it)}" }.orEmpty()
                val tSpeechHi = tattva?.let { " और ${tattvaHi(it)}" }.orEmpty()
                list += CandidateEvent(
                    keySuffix = "${dateKey}_moonrise",
                    crossDayEntityKey = "moonrise",
                    eventType = VedicAlertEventType.MOONRISE,
                    eventStartTimeMs = moonriseMs,
                    titleEn = "Local Moonrise · ${snap.city}",
                    titleHi = "स्थानीय चन्द्रोदय · ${snap.city}",
                    liveBodyEn = formatPointBody(tz, false, moonriseMs, null, metaEn),
                    liveBodyHi = formatPointBody(tz, true, moonriseMs, null, metaHi),
                    advanceBodyEn = { m -> formatPointBody(tz, false, moonriseMs, "Starts in $m minutes", metaEn) },
                    advanceBodyHi = { m -> formatPointBody(tz, true, moonriseMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                    liveSpeechEn = "Moonrise has occurred with ${nadiSpeechEn(mrNadi)}$tSpeechEn.",
                    liveSpeechHi = "चन्द्रोदय हो गया है। इस समय ${nadiSpeechHi(mrNadi)}$tSpeechHi सक्रिय हैं।",
                    advanceSpeechEn = { m -> "$m minutes left for Moonrise." },
                    advanceSpeechHi = { m -> "चन्द्रोदय होने में $m मिनट बाकी हैं।" }
                )
            }
        }

        val moonsetTime = snap.moonset
        if (VedicAlertEventType.MOONSET in enabledTypes && (snap.moonsetMs != null || moonsetTime != null)) {
            val moonsetMs = snap.moonsetMs ?: moonsetTime?.let { parseLocalTimeOnDate(snap.dateIso, it, tz) }
            if (moonsetMs != null) {
                val msNadi = swara.moonsetSwara
                val tattva = activeTattvaAt(moonsetMs)
                val metaEn = buildMetaLineEn(msNadi, tattva?.let(::tattvaEn))
                val metaHi = buildMetaLineHi(msNadi, tattva?.let(::tattvaHi))
                val tSpeechEn = tattva?.let { " and ${tattvaEn(it)}" }.orEmpty()
                val tSpeechHi = tattva?.let { " और ${tattvaHi(it)}" }.orEmpty()
                list += CandidateEvent(
                    keySuffix = "${dateKey}_moonset",
                    crossDayEntityKey = "moonset",
                    eventType = VedicAlertEventType.MOONSET,
                    eventStartTimeMs = moonsetMs,
                    titleEn = "Local Moonset · ${snap.city}",
                    titleHi = "स्थानीय चन्द्रास्त · ${snap.city}",
                    liveBodyEn = formatPointBody(tz, false, moonsetMs, null, metaEn),
                    liveBodyHi = formatPointBody(tz, true, moonsetMs, null, metaHi),
                    advanceBodyEn = { m -> formatPointBody(tz, false, moonsetMs, "Starts in $m minutes", metaEn) },
                    advanceBodyHi = { m -> formatPointBody(tz, true, moonsetMs, "शुरू होने में $m मिनट बाकी", metaHi) },
                    liveSpeechEn = "Moonset has occurred with ${nadiSpeechEn(msNadi)}$tSpeechEn.",
                    liveSpeechHi = "चन्द्रास्त हो गया है। इस समय ${nadiSpeechHi(msNadi)}$tSpeechHi सक्रिय हैं।",
                    advanceSpeechEn = { m -> "$m minutes left for Moonset." },
                    advanceSpeechHi = { m -> "चन्द्रास्त होने में $m मिनट बाकी हैं।" }
                )
            }
        }

        val afterEndEn = "After ${TimeFormatters.formatLocalizedDateTimeWithSeconds(snap.nextSunriseMs, tz, false)}"
        val afterEndHi = "${TimeFormatters.formatLocalizedDateTimeWithSeconds(snap.nextSunriseMs, tz, true)} के बाद"

        if (VedicAlertEventType.TITHI_CHANGE in enabledTypes) {
            snap.tithi.forEach { seg ->
                val ms = seg.startTimeMs ?: return@forEach
                val tithiHi = VedicHindiNames.tithiHi(seg.number, seg.name)
                val (ttEn, ttHi) = tithiTattva(seg.number)
                val nadi = seg.swaraInfo?.startNadi ?: activeNadiAt(ms)
                val metaEn = buildMetaLineEn(nadi, ttEn)
                val metaHi = buildMetaLineHi(nadi, ttHi)
                val nSpeechEn = nadi?.let { " with ${nadiSpeechEn(it)}" }.orEmpty()
                val nSpeechHi = nadi?.let { " और ${nadiSpeechHi(it)}" }.orEmpty()
                list += CandidateEvent(
                    keySuffix = "${dateKey}_tithi_${seg.number}",
                    crossDayEntityKey = "tithi_${seg.number}",
                    eventType = VedicAlertEventType.TITHI_CHANGE,
                    eventStartTimeMs = ms,
                    eventEndTimeMs = seg.endTimeMs,
                    titleEn = "Tithi: ${seg.name}",
                    titleHi = "तिथि: $tithiHi",
                    liveBodyEn = formatRangeBody(tz, false, ms, seg.endTimeMs, null, metaEn, afterEndEn),
                    liveBodyHi = formatRangeBody(tz, true, ms, seg.endTimeMs, null, metaHi, afterEndHi),
                    advanceBodyEn = { m -> formatRangeBody(tz, false, ms, seg.endTimeMs, "Starts in $m minutes", metaEn, afterEndEn) },
                    advanceBodyHi = { m -> formatRangeBody(tz, true, ms, seg.endTimeMs, "शुरू होने में $m मिनट बाकी", metaHi, afterEndHi) },
                    liveSpeechEn = "${seg.name} Tithi$nSpeechEn has started.",
                    liveSpeechHi = "$tithiHi तिथि$nSpeechHi शुरू हो गई है।",
                    advanceSpeechEn = { m -> "$m minutes left for ${seg.name} Tithi$nSpeechEn." },
                    advanceSpeechHi = { m -> "$tithiHi तिथि शुरू होने में $m मिनट बाकी हैं।" }
                )
            }
        }

        if (VedicAlertEventType.NAKSHATRA_CHANGE in enabledTypes) {
            snap.nakshatra.forEach { seg ->
                val ms = seg.startTimeMs ?: return@forEach
                val nakHi = VedicHindiNames.nakshatraHi(seg.number, seg.name)
                val nadi = seg.swaraInfo?.startNadi ?: activeNadiAt(ms)
                val tattva = activeTattvaAt(ms)
                val metaEn = buildMetaLineEn(nadi, tattva?.let(::tattvaEn))
                val metaHi = buildMetaLineHi(nadi, tattva?.let(::tattvaHi))
                val nSpeechEn = nadi?.let { " with ${nadiSpeechEn(it)}" }.orEmpty()
                val nSpeechHi = nadi?.let { " और ${nadiSpeechHi(it)}" }.orEmpty()
                list += CandidateEvent(
                    keySuffix = "${dateKey}_nak_${seg.number}",
                    crossDayEntityKey = "nak_${seg.number}",
                    eventType = VedicAlertEventType.NAKSHATRA_CHANGE,
                    eventStartTimeMs = ms,
                    eventEndTimeMs = seg.endTimeMs,
                    titleEn = "Nakshatra: ${seg.name}",
                    titleHi = "नक्षत्र: $nakHi",
                    liveBodyEn = formatRangeBody(tz, false, ms, seg.endTimeMs, null, metaEn, afterEndEn),
                    liveBodyHi = formatRangeBody(tz, true, ms, seg.endTimeMs, null, metaHi, afterEndHi),
                    advanceBodyEn = { m -> formatRangeBody(tz, false, ms, seg.endTimeMs, "Starts in $m minutes", metaEn, afterEndEn) },
                    advanceBodyHi = { m -> formatRangeBody(tz, true, ms, seg.endTimeMs, "शुरू होने में $m मिनट बाकी", metaHi, afterEndHi) },
                    liveSpeechEn = "${seg.name} Nakshatra$nSpeechEn has started.",
                    liveSpeechHi = "$nakHi नक्षत्र$nSpeechHi शुरू हो गया है।",
                    advanceSpeechEn = { m -> "$m minutes left for ${seg.name} Nakshatra$nSpeechEn." },
                    advanceSpeechHi = { m -> "$nakHi नक्षत्र शुरू होने में $m मिनट बाकी हैं।" }
                )
            }
        }

        if (VedicAlertEventType.YOGA_CHANGE in enabledTypes) {
            snap.yoga.forEach { seg ->
                val ms = seg.startTimeMs ?: return@forEach
                val yogaHi = VedicHindiNames.yogaHi(seg.number, seg.name)
                val nadi = activeNadiAt(ms)
                val tattva = activeTattvaAt(ms)
                val metaEn = buildMetaLineEn(nadi, tattva?.let(::tattvaEn))
                val metaHi = buildMetaLineHi(nadi, tattva?.let(::tattvaHi))
                list += CandidateEvent(
                    keySuffix = "${dateKey}_yoga_${seg.number}",
                    crossDayEntityKey = "yoga_${seg.number}",
                    eventType = VedicAlertEventType.YOGA_CHANGE,
                    eventStartTimeMs = ms,
                    eventEndTimeMs = seg.endTimeMs,
                    titleEn = "Yoga: ${seg.name}",
                    titleHi = "योग: $yogaHi",
                    liveBodyEn = formatRangeBody(tz, false, ms, seg.endTimeMs, null, metaEn, afterEndEn),
                    liveBodyHi = formatRangeBody(tz, true, ms, seg.endTimeMs, null, metaHi, afterEndHi),
                    advanceBodyEn = { m -> formatRangeBody(tz, false, ms, seg.endTimeMs, "Starts in $m minutes", metaEn, afterEndEn) },
                    advanceBodyHi = { m -> formatRangeBody(tz, true, ms, seg.endTimeMs, "शुरू होने में $m मिनट बाकी", metaHi, afterEndHi) },
                    liveSpeechEn = "${seg.name} Yoga has started.",
                    liveSpeechHi = "$yogaHi योग शुरू हो गया है।",
                    advanceSpeechEn = { m -> "$m minutes left for ${seg.name} Yoga." },
                    advanceSpeechHi = { m -> "$yogaHi योग शुरू होने में $m मिनट बाकी हैं।" }
                )
            }
        }

        if (VedicAlertEventType.KARANA_CHANGE in enabledTypes) {
            snap.karana.forEachIndexed { idx, seg ->
                val ms = seg.startTimeMs ?: return@forEachIndexed
                val karanaHi = VedicHindiNames.karanaHi(seg.name)
                val nadi = activeNadiAt(ms)
                val tattva = activeTattvaAt(ms)
                val metaEn = buildMetaLineEn(nadi, tattva?.let(::tattvaEn))
                val metaHi = buildMetaLineHi(nadi, tattva?.let(::tattvaHi))
                list += CandidateEvent(
                    keySuffix = "${dateKey}_karana_${seg.number}_$idx",
                    crossDayEntityKey = "karana_${seg.number}",
                    eventType = VedicAlertEventType.KARANA_CHANGE,
                    eventStartTimeMs = ms,
                    eventEndTimeMs = seg.endTimeMs,
                    titleEn = "Karana: ${seg.name}",
                    titleHi = "करण: $karanaHi",
                    liveBodyEn = formatRangeBody(tz, false, ms, seg.endTimeMs, null, metaEn, afterEndEn),
                    liveBodyHi = formatRangeBody(tz, true, ms, seg.endTimeMs, null, metaHi, afterEndHi),
                    advanceBodyEn = { m -> formatRangeBody(tz, false, ms, seg.endTimeMs, "Starts in $m minutes", metaEn, afterEndEn) },
                    advanceBodyHi = { m -> formatRangeBody(tz, true, ms, seg.endTimeMs, "शुरू होने में $m मिनट बाकी", metaHi, afterEndHi) },
                    liveSpeechEn = "${seg.name} Karana has started.",
                    liveSpeechHi = "$karanaHi करण शुरू हो गया है।",
                    advanceSpeechEn = { m -> "$m minutes left for ${seg.name} Karana." },
                    advanceSpeechHi = { m -> "$karanaHi करण शुरू होने में $m मिनट बाकी हैं।" }
                )
            }
        }

        // 8. Vratas & Major Festivals (scheduled at local Sunrise + 30 min; day runs Sunrise to Next Sunrise)
        val morningVratTimeMs = snap.sunriseMs + 30L * 60_000L
        snap.observances.forEach { obs ->
            val isFestival = obs.category.equals("festival", ignoreCase = true) ||
                obs.id in majorFestivalObservanceIds ||
                (obs.id.startsWith("shivaratri", ignoreCase = true) && obs.title.contains("Mahā", ignoreCase = true))
            val targetType = if (isFestival) VedicAlertEventType.MAJOR_FESTIVAL else VedicAlertEventType.VRAT_OBSERVANCE
            if (targetType in enabledTypes) {
                val obsHi = VedicHindiNames.observanceHi(obs.id, obs.title)
                list += CandidateEvent(
                    keySuffix = "${dateKey}_obs_${obs.id}",
                    crossDayEntityKey = "obs_${obs.id}",
                    eventType = targetType,
                    eventStartTimeMs = morningVratTimeMs,
                    eventEndTimeMs = snap.nextSunriseMs,
                    titleEn = obs.title,
                    titleHi = obsHi,
                    liveBodyEn = formatRangeBody(tz, false, snap.sunriseMs, snap.nextSunriseMs, null, null),
                    liveBodyHi = formatRangeBody(tz, true, snap.sunriseMs, snap.nextSunriseMs, null, null),
                    advanceBodyEn = { m -> formatRangeBody(tz, false, snap.sunriseMs, snap.nextSunriseMs, "Reminder in $m minutes", null) },
                    advanceBodyHi = { m -> formatRangeBody(tz, true, snap.sunriseMs, snap.nextSunriseMs, "सूचना में $m मिनट बाकी", null) },
                    liveSpeechEn = "Today is ${obs.title}.",
                    liveSpeechHi = "आज $obsHi है।",
                    advanceSpeechEn = { m -> "$m minutes left for ${obs.title} reminder." },
                    advanceSpeechHi = { m -> "$obsHi की सूचना में $m मिनट बाकी हैं।" }
                )
            }
        }

        return list
    }

    private fun formatRangeBody(
        timezone: String,
        isHindi: Boolean,
        startMs: Long,
        endMs: Long?,
        prefixLine: String?,
        metaLine: String?,
        fallbackEndText: String? = null
    ): String {
        val startStr = TimeFormatters.formatLocalizedDateTimeWithSeconds(startMs, timezone, isHindi)
        val endStr = endMs?.let { TimeFormatters.formatLocalizedDateTimeWithSeconds(it, timezone, isHindi) }
            ?: fallbackEndText
        val lines = mutableListOf<String>()
        if (!prefixLine.isNullOrBlank()) lines += prefixLine
        if (!metaLine.isNullOrBlank()) lines += metaLine
        if (isHindi) {
            lines += "आरम्भ: $startStr"
            if (!endStr.isNullOrBlank()) lines += "समाप्ति: $endStr"
        } else {
            lines += "Start: $startStr"
            if (!endStr.isNullOrBlank()) lines += "End: $endStr"
        }
        return lines.joinToString("\n")
    }

    private fun formatPointBody(
        timezone: String,
        isHindi: Boolean,
        eventMs: Long,
        prefixLine: String?,
        metaLine: String?
    ): String {
        val timeStr = TimeFormatters.formatLocalizedDateTimeWithSeconds(eventMs, timezone, isHindi)
        val lines = mutableListOf<String>()
        if (!prefixLine.isNullOrBlank()) lines += prefixLine
        if (!metaLine.isNullOrBlank()) lines += metaLine
        lines += if (isHindi) "समय: $timeStr" else "Time: $timeStr"
        return lines.joinToString("\n")
    }

    private fun buildMetaLineEn(nadi: SwaraNadi?, tattvaLabel: String?): String? {
        val parts = mutableListOf<String>()
        if (nadi != null) parts += "Nadi: ${nadiLabelEn(nadi)}"
        if (!tattvaLabel.isNullOrBlank()) parts += "Tattva: $tattvaLabel"
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    private fun buildMetaLineHi(nadi: SwaraNadi?, tattvaLabel: String?): String? {
        val parts = mutableListOf<String>()
        if (nadi != null) parts += "नाड़ी: ${nadiLabelHi(nadi)}"
        if (!tattvaLabel.isNullOrBlank()) parts += "तत्व: $tattvaLabel"
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    private fun parseLocalTimeOnDate(dateIso: String, timeStr: String, timezone: String): Long? = runCatching {
        val cleaned = timeStr.trim().uppercase(Locale.US)
        if (cleaned.isEmpty() || cleaned == "—" || cleaned == "-") return@runCatching null
        val date = LocalDate.parse(dateIso)
        val zone = TimeFormatters.safeZoneId(timezone)
        val startOfDay = date.atStartOfDay(zone)

        // Handle 24-hour HH:mm:ss or HH:mm (including Vedic 24+ hour notation like 25:15:30)
        if (!cleaned.contains("AM") && !cleaned.contains("PM")) {
            val parts = cleaned.split(":")
            if (parts.size >= 2) {
                val hours = parts[0].trim().toLongOrNull() ?: return@runCatching null
                val minutes = parts[1].trim().toLongOrNull() ?: return@runCatching null
                val seconds = parts.getOrNull(2)?.trim()?.takeWhile { it.isDigit() }?.toLongOrNull() ?: 0L
                return@runCatching startOfDay
                    .plusHours(hours)
                    .plusMinutes(minutes)
                    .plusSeconds(seconds)
                    .toInstant()
                    .toEpochMilli()
            }
        }

        val patterns = listOf("hh:mm:ss a", "h:mm:ss a", "hh:mm a", "h:mm a", "HH:mm:ss", "HH:mm")
        var parsedTime: LocalTime? = null
        for (pattern in patterns) {
            parsedTime = runCatching {
                LocalTime.parse(cleaned, DateTimeFormatter.ofPattern(pattern, Locale.US))
            }.getOrNull()
            if (parsedTime != null) break
        }
        val finalTime = parsedTime ?: return@runCatching null
        ZonedDateTime.of(date, finalTime, zone).toInstant().toEpochMilli()
    }.getOrNull()

    private fun stableRequestCode(id: String): Int = 10_000 + (abs(id.hashCode()) % 80_000)

    private fun tattvaEn(element: TattvaElement): String = when (element) {
        TattvaElement.PRITHVI -> "Prithvi (Earth)"
        TattvaElement.JALA -> "Jala (Water)"
        TattvaElement.TEJAS -> "Agni (Fire)"
        TattvaElement.VAYU -> "Vayu (Air)"
        TattvaElement.AKASH -> "Akasha (Space)"
    }

    private fun tattvaHi(element: TattvaElement): String = when (element) {
        TattvaElement.PRITHVI -> "पृथ्वी तत्व"
        TattvaElement.JALA -> "जल तत्व"
        TattvaElement.TEJAS -> "अग्नि तत्व"
        TattvaElement.VAYU -> "वायु तत्व"
        TattvaElement.AKASH -> "आकाश तत्व"
    }

    private fun nadiLabelEn(nadi: SwaraNadi): String = when (nadi) {
        SwaraNadi.IDA -> "Ida Nadi (Left)"
        SwaraNadi.PINGALA -> "Pingala Nadi (Right)"
        SwaraNadi.SUSHUMNA -> "Sushumna Nadi (Both)"
    }

    private fun nadiLabelHi(nadi: SwaraNadi): String = when (nadi) {
        SwaraNadi.IDA -> "इड़ा नाड़ी (बायाँ)"
        SwaraNadi.PINGALA -> "पिंगला नाड़ी (दायाँ)"
        SwaraNadi.SUSHUMNA -> "सुषुम्णा नाड़ी (मध्य)"
    }

    private fun nadiSpeechEn(nadi: SwaraNadi): String = when (nadi) {
        SwaraNadi.IDA -> "Ida Nadi"
        SwaraNadi.PINGALA -> "Pingala Nadi"
        SwaraNadi.SUSHUMNA -> "Sushumna Nadi"
    }

    private fun nadiSpeechHi(nadi: SwaraNadi): String = when (nadi) {
        SwaraNadi.IDA -> "इड़ा नाड़ी"
        SwaraNadi.PINGALA -> "पिंगला नाड़ी"
        SwaraNadi.SUSHUMNA -> "सुषुम्णा नाड़ी"
    }

    private fun horaRulerHi(ruler: String): String = when (ruler.lowercase(Locale.US)) {
        "sun", "surya" -> "सूर्य"
        "moon", "chandra" -> "चन्द्र"
        "mars", "mangal" -> "मंगल"
        "mercury", "budha" -> "बुध"
        "jupiter", "guru" -> "गुरु"
        "venus", "shukra" -> "शुक्र"
        "saturn", "shani" -> "शनि"
        else -> ruler
    }

    private fun choghadiyaHi(name: String): String = VedicHindiNames.choghadiyaHi(name)

    private fun weekdayTattva(weekday: Int): Pair<String, String> = when (weekday) {
        0 -> "Agni (Fire) Tattva" to "अग्नि तत्व"
        1 -> "Jala (Water) Tattva" to "जल तत्व"
        2 -> "Agni (Fire) Tattva" to "अग्नि तत्व"
        3 -> "Prithvi (Earth) Tattva" to "पृथ्वी तत्व"
        4 -> "Akasha (Space) Tattva" to "आकाश तत्व"
        5 -> "Jala (Water) Tattva" to "जल तत्व"
        6 -> "Vayu (Air) Tattva" to "वायु तत्व"
        else -> "Prithvi (Earth) Tattva" to "पृथ्वी तत्व"
    }

    private fun tithiTattva(tithiNumber: Int): Pair<String, String> {
        val idx = ((tithiNumber - 1) % 15) + 1
        return when (idx) {
            1, 6, 11 -> "Agni (Fire) Tattva" to "अग्नि तत्व"
            2, 7, 12 -> "Prithvi (Earth) Tattva" to "पृथ्वी तत्व"
            3, 8, 13 -> "Akasha (Space) Tattva" to "आकाश तत्व"
            4, 9, 14 -> "Jala (Water) Tattva" to "जल तत्व"
            else -> "Vayu (Air) Tattva" to "वायु तत्व"
        }
    }
}
