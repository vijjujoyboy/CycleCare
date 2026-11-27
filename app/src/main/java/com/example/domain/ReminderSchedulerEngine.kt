package com.example.domain

import com.example.domain.model.ReminderType
import com.example.infrastructure.database.MedicationReminderEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.ReminderSettingEntity
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class ScheduledReminderSpec(
    val type: ReminderType,
    val requestCode: Int,
    val triggerAtMillis: Long,
    val triggerIsoDate: String,
    val triggerTimeLabel: String,
    val title: String,
    val body: String,
    val discreetTitle: String,
    val discreetBody: String,
    val discreetEnabled: Boolean,
    val phaseLabel: String?,
    val targetRoute: String,
)

data class MedicationReminderSpec(
    val medicationId: String,
    val name: String,
    val dosageOrNote: String,
    val requestCode: Int,
    val triggerAtMillis: Long,
    val triggerIsoDate: String,
    val triggerTimeLabel: String,
    val title: String,
    val body: String,
    val discreetTitle: String,
    val discreetBody: String,
    val discreetEnabled: Boolean,
    val targetRoute: String,
)

object ReminderSchedulerEngine {

    const val ROUTE_SYMPTOM_SHEET = "open_symptom_sheet"
    const val ROUTE_CALENDAR = "calendar"
    const val ROUTE_MEDICATION_REMINDERS = "medication_reminders"
    const val ROUTE_INSIGHTS = "insights"

    private const val DISCREET_TITLE = "CycleCare"
    private const val DISCREET_BODY = "You have a reminder"
    private const val DISCREET_MED_BODY = "You have a health routine reminder"

    fun requestCodeFor(type: ReminderType): Int = when (type) {
        ReminderType.EXPECTED_PERIOD -> 1001
        ReminderType.CYCLE_CHECKIN -> 1002
        ReminderType.SYMPTOM_CHECKIN -> 1003
        ReminderType.FERTILE_WINDOW -> 1004
    }

    fun medicationRequestCodeFor(medicationId: String): Int {
        return 20_000 + (medicationId.hashCode() and 0x7FFF)
    }

    fun patternAlertRequestCodeFor(ruleId: String): Int {
        return 30_000 + (ruleId.hashCode() and 0x7FFF)
    }

    fun computeMedicationSchedulePlan(
        medications: List<MedicationReminderEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): List<MedicationReminderSpec> {
        val todayIso = todayIsoInZone(nowMillis, timeZone)
        val todayEpoch = CycleCalculator.toEpochDay(todayIso) ?: return emptyList()

        return medications
            .filter { it.enabled && it.name.isNotBlank() }
            .map { med ->
                val (hour, minute) = parseLocalTime(med.localTime)
                val timeLabel = formatLocalTime(hour, minute)
                val todayTrigger = triggerMillisForEpochDay(todayEpoch, hour, minute, timeZone)
                val targetEpoch = if (todayTrigger > nowMillis) todayEpoch else todayEpoch + 1
                val triggerMillis = triggerMillisForEpochDay(targetEpoch, hour, minute, timeZone)
                val note = med.dosageOrNote.trim()
                val title = "Routine reminder: ${med.name}"
                val body = if (note.isNotEmpty()) {
                    "Scheduled for $timeLabel · $note. Tap to review your health routine."
                } else {
                    "Scheduled daily alert at $timeLabel. Tap to review your health routine."
                }
                MedicationReminderSpec(
                    medicationId = med.id,
                    name = med.name,
                    dosageOrNote = note,
                    requestCode = medicationRequestCodeFor(med.id),
                    triggerAtMillis = triggerMillis,
                    triggerIsoDate = CycleCalculator.fromEpochDay(targetEpoch),
                    triggerTimeLabel = timeLabel,
                    title = title,
                    body = body,
                    discreetTitle = DISCREET_TITLE,
                    discreetBody = DISCREET_MED_BODY,
                    discreetEnabled = med.discreetNotification,
                    targetRoute = ROUTE_MEDICATION_REMINDERS,
                )
            }
            .sortedBy { it.triggerAtMillis }
    }

    fun parseLocalTime(localTime: String): Pair<Int, Int> {
        val parts = localTime.trim().split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return hour to minute
    }

    fun formatLocalTime(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun todayIsoInZone(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun triggerMillisForEpochDay(
        epochDay: Long,
        hour: Int,
        minute: Int,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val iso = CycleCalculator.fromEpochDay(epochDay)
        val parts = iso.split("-")
        val cal = Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, parts[0].toInt())
            set(Calendar.MONTH, parts[1].toInt() - 1)
            set(Calendar.DAY_OF_MONTH, parts[2].toInt())
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun computeSchedulePlan(
        settings: List<ReminderSettingEntity>,
        prediction: CyclePredictionResult,
        periods: List<PeriodEntryEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): List<ScheduledReminderSpec> {
        val todayIso = todayIsoInZone(nowMillis, timeZone)
        val todayEpoch = CycleCalculator.toEpochDay(todayIso) ?: return emptyList()
        val enabledByType = settings
            .filter { it.enabled }
            .associateByNotNull { runCatching { ReminderType.valueOf(it.reminderType) }.getOrNull() }

        val plan = mutableListOf<ScheduledReminderSpec>()

        enabledByType[ReminderType.SYMPTOM_CHECKIN]?.let { setting ->
            val (hour, minute) = parseLocalTime(setting.localTime)
            val timeLabel = formatLocalTime(hour, minute)
            val todayTrigger = triggerMillisForEpochDay(todayEpoch, hour, minute, timeZone)
            val targetEpoch = if (todayTrigger > nowMillis) todayEpoch else todayEpoch + 1
            val triggerMillis = triggerMillisForEpochDay(targetEpoch, hour, minute, timeZone)

            plan += ScheduledReminderSpec(
                type = ReminderType.SYMPTOM_CHECKIN,
                requestCode = requestCodeFor(ReminderType.SYMPTOM_CHECKIN),
                triggerAtMillis = triggerMillis,
                triggerIsoDate = CycleCalculator.fromEpochDay(targetEpoch),
                triggerTimeLabel = timeLabel,
                title = "Daily symptom check-in",
                body = "Take a quiet moment to log cramps, fatigue, mood, or flow locally in CycleCare.",
                discreetTitle = DISCREET_TITLE,
                discreetBody = DISCREET_BODY,
                discreetEnabled = setting.discreetNotification,
                phaseLabel = "Daily habit",
                targetRoute = ROUTE_SYMPTOM_SHEET,
            )
        }

        enabledByType[ReminderType.EXPECTED_PERIOD]?.let { setting ->
            val predStartIso = prediction.predictedPeriodStart
            val predStartEpoch = predStartIso?.let { CycleCalculator.toEpochDay(it) }
            if (predStartIso != null && predStartEpoch != null) {
                val (hour, minute) = parseLocalTime(setting.localTime)
                val timeLabel = formatLocalTime(hour, minute)
                val lead = setting.leadDays.coerceIn(0, 14)
                var candidateEpoch = (predStartEpoch - lead).coerceAtLeast(todayEpoch)
                var triggerMillis = triggerMillisForEpochDay(candidateEpoch, hour, minute, timeZone)
                if (triggerMillis <= nowMillis && candidateEpoch < predStartEpoch) {
                    candidateEpoch += 1
                    triggerMillis = triggerMillisForEpochDay(candidateEpoch, hour, minute, timeZone)
                }
                if (triggerMillis > nowMillis) {
                    val rangeNote = if (prediction.predictedPeriodEarliest != null && prediction.predictedPeriodLatest != null) {
                        " (window ${prediction.predictedPeriodEarliest} – ${prediction.predictedPeriodLatest})"
                    } else {
                        ""
                    }
                    plan += ScheduledReminderSpec(
                        type = ReminderType.EXPECTED_PERIOD,
                        requestCode = requestCodeFor(ReminderType.EXPECTED_PERIOD),
                        triggerAtMillis = triggerMillis,
                        triggerIsoDate = CycleCalculator.fromEpochDay(candidateEpoch),
                        triggerTimeLabel = timeLabel,
                        title = "Upcoming period estimate",
                        body = "Next predicted period window is around $predStartIso$rangeNote. Estimate only, not a guarantee.",
                        discreetTitle = DISCREET_TITLE,
                        discreetBody = DISCREET_BODY,
                        discreetEnabled = setting.discreetNotification,
                        phaseLabel = "Menstrual phase ahead",
                        targetRoute = ROUTE_CALENDAR,
                    )
                }
            }
        }

        enabledByType[ReminderType.CYCLE_CHECKIN]?.let { setting ->
            val (hour, minute) = parseLocalTime(setting.localTime)
            val timeLabel = formatLocalTime(hour, minute)
            val phaseCandidates = buildUpcomingPhaseCandidates(
                prediction = prediction,
                periods = periods,
                todayEpoch = todayEpoch,
                hour = hour,
                minute = minute,
                nowMillis = nowMillis,
                timeZone = timeZone,
            )
            val chosen = phaseCandidates.minByOrNull { it.triggerAtMillis }
            if (chosen != null) {
                plan += ScheduledReminderSpec(
                    type = ReminderType.CYCLE_CHECKIN,
                    requestCode = requestCodeFor(ReminderType.CYCLE_CHECKIN),
                    triggerAtMillis = chosen.triggerAtMillis,
                    triggerIsoDate = chosen.triggerIsoDate,
                    triggerTimeLabel = timeLabel,
                    title = chosen.title,
                    body = chosen.body,
                    discreetTitle = DISCREET_TITLE,
                    discreetBody = DISCREET_BODY,
                    discreetEnabled = setting.discreetNotification,
                    phaseLabel = chosen.phaseLabel,
                    targetRoute = ROUTE_CALENDAR,
                )
            }
        }

        enabledByType[ReminderType.FERTILE_WINDOW]?.let { setting ->
            val fertileStartIso = prediction.fertileWindowStart
            val fertileEndIso = prediction.fertileWindowEnd
            val fertileStartEpoch = fertileStartIso?.let { CycleCalculator.toEpochDay(it) }
            val fertileEndEpoch = fertileEndIso?.let { CycleCalculator.toEpochDay(it) }
            if (fertileStartIso != null && fertileEndIso != null && fertileStartEpoch != null && fertileEndEpoch != null) {
                val (hour, minute) = parseLocalTime(setting.localTime)
                val timeLabel = formatLocalTime(hour, minute)
                val lead = setting.leadDays.coerceIn(0, 5)
                var candidateEpoch = (fertileStartEpoch - lead).coerceAtLeast(todayEpoch)
                var triggerMillis = triggerMillisForEpochDay(candidateEpoch, hour, minute, timeZone)
                if (triggerMillis <= nowMillis && candidateEpoch < fertileEndEpoch) {
                    candidateEpoch += 1
                    triggerMillis = triggerMillisForEpochDay(candidateEpoch, hour, minute, timeZone)
                }
                if (triggerMillis > nowMillis && candidateEpoch <= fertileEndEpoch) {
                    val mlSuffix = if (prediction.mlBacked) " (TensorFlow Lite personalized estimate)" else ""
                    val ovNote = prediction.estimatedOvulationDate?.let { " Estimated ovulation near $it." } ?: ""
                    plan += ScheduledReminderSpec(
                        type = ReminderType.FERTILE_WINDOW,
                        requestCode = requestCodeFor(ReminderType.FERTILE_WINDOW),
                        triggerAtMillis = triggerMillis,
                        triggerIsoDate = CycleCalculator.fromEpochDay(candidateEpoch),
                        triggerTimeLabel = timeLabel,
                        title = "Fertile window alert",
                        body = "Estimated fertile window: $fertileStartIso – $fertileEndIso.$ovNote$mlSuffix Educational estimate only — not for contraception.",
                        discreetTitle = DISCREET_TITLE,
                        discreetBody = "You have a cycle window update",
                        discreetEnabled = setting.discreetNotification,
                        phaseLabel = "Fertile window ($fertileStartIso – $fertileEndIso)",
                        targetRoute = ROUTE_CALENDAR,
                    )
                }
            }
        }

        return plan.sortedBy { it.triggerAtMillis }
    }

    private data class PhaseCandidate(
        val triggerAtMillis: Long,
        val triggerIsoDate: String,
        val phaseLabel: String,
        val title: String,
        val body: String,
    )

    private fun buildUpcomingPhaseCandidates(
        prediction: CyclePredictionResult,
        periods: List<PeriodEntryEntity>,
        todayEpoch: Long,
        hour: Int,
        minute: Int,
        nowMillis: Long,
        timeZone: TimeZone,
    ): List<PhaseCandidate> {
        val candidates = mutableListOf<PhaseCandidate>()

        val fertileStartStr = prediction.fertileWindowStart
        val fertileStartEpoch = fertileStartStr?.let { CycleCalculator.toEpochDay(it) }
        val ovulationStr = prediction.estimatedOvulationDate
        val ovulationEpoch = ovulationStr?.let { CycleCalculator.toEpochDay(it) }
        val predStartStr = prediction.predictedPeriodStart
        val predStartEpoch = predStartStr?.let { CycleCalculator.toEpochDay(it) }

        if (fertileStartStr != null && fertileStartEpoch != null) {
            // Notify 1 day before fertile window start if still ahead, otherwise on start day
            val notifyEpoch = if (fertileStartEpoch - 1 >= todayEpoch) fertileStartEpoch - 1 else fertileStartEpoch
            val trigger = triggerMillisForEpochDay(notifyEpoch, hour, minute, timeZone)
            if (trigger > nowMillis && notifyEpoch >= todayEpoch) {
                candidates += PhaseCandidate(
                    triggerAtMillis = trigger,
                    triggerIsoDate = CycleCalculator.fromEpochDay(notifyEpoch),
                    phaseLabel = "Mid-cycle / fertile window",
                    title = "Upcoming cycle phase: Mid-cycle window",
                    body = "Estimated fertile window starts around $fertileStartStr. Educational estimate only—never use as safe days.",
                )
            }
        }

        if (ovulationStr != null && ovulationEpoch != null) {
            val trigger = triggerMillisForEpochDay(ovulationEpoch, hour, minute, timeZone)
            if (trigger > nowMillis && ovulationEpoch >= todayEpoch) {
                candidates += PhaseCandidate(
                    triggerAtMillis = trigger,
                    triggerIsoDate = CycleCalculator.fromEpochDay(ovulationEpoch),
                    phaseLabel = "Estimated ovulation window",
                    title = "Cycle phase update: Estimated mid-cycle",
                    body = "You are near your estimated ovulation window ($ovulationStr). Log energy, mood, or observations anytime.",
                )
            }
        }

        if (predStartStr != null && predStartEpoch != null) {
            val lutealNotifyEpoch = predStartEpoch - 4
            val afterOvulation = ovulationEpoch == null || lutealNotifyEpoch > ovulationEpoch
            if (afterOvulation && lutealNotifyEpoch >= todayEpoch) {
                val trigger = triggerMillisForEpochDay(lutealNotifyEpoch, hour, minute, timeZone)
                if (trigger > nowMillis) {
                    candidates += PhaseCandidate(
                        triggerAtMillis = trigger,
                        triggerIsoDate = CycleCalculator.fromEpochDay(lutealNotifyEpoch),
                        phaseLabel = "Late luteal phase",
                        title = "Upcoming cycle phase: Late luteal check-in",
                        body = "Pre-period days are approaching ahead of $predStartStr. Tracking cramps or mood helps refine local predictions.",
                    )
                }
            }
        }

        if (candidates.isEmpty()) {
            // Fallback check-in (e.g., before any periods are logged or between cycles)
            val fallbackEpoch = if (periods.isEmpty()) todayEpoch + 7 else todayEpoch + 3
            val trigger = triggerMillisForEpochDay(fallbackEpoch, hour, minute, timeZone)
            candidates += PhaseCandidate(
                triggerAtMillis = trigger,
                triggerIsoDate = CycleCalculator.fromEpochDay(fallbackEpoch),
                phaseLabel = "Cycle check-in",
                title = "CycleCare check-in",
                body = if (periods.isEmpty()) {
                    "Record a period start date anytime so CycleCare can estimate upcoming cycle phases locally."
                } else {
                    "Check your cycle calendar and log any new symptoms or phase updates."
                },
            )
        }

        return candidates
    }

    private inline fun <T, K : Any> Iterable<T>.associateByNotNull(keySelector: (T) -> K?): Map<K, T> {
        val map = LinkedHashMap<K, T>()
        for (element in this) {
            val key = keySelector(element) ?: continue
            map[key] = element
        }
        return map
    }
}
