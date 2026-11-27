package com.example.domain

import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.PainLogEntity
import com.example.infrastructure.database.PeriodDayLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.SymptomLogEntity
import java.util.Locale

enum class SymptomPatternRule(val displayLabel: String) {
    RECURRING_SEVERE_PAIN("Recurring high-intensity pain or cramps"),
    PROLONGED_OR_HEAVY_BLEEDING("Repeated heavy or prolonged bleeding"),
    RECURRING_SYSTEMIC_SYMPTOMS("Persistent recurring symptom cluster"),
    IRREGULAR_CYCLE_OR_SPOTTING("Irregular cycle intervals or intermenstrual spotting"),
    ESCALATING_SYMPTOM_SEVERITY("Rising symptom intensity over recent weeks"),
}

enum class AlertUrgency(val label: String) {
    REVIEW_PATTERN("Pattern to review"),
    CONSULT_PROFESSIONAL("Consider medical check-in"),
}

data class DetectedSymptomAlert(
    val rule: SymptomPatternRule,
    val fingerprint: String,
    val urgency: AlertUrgency,
    val title: String,
    val summary: String,
    val consultationAdvice: String,
    val evidenceDates: List<String>,
    val latestDateIso: String,
    val discreetTitle: String = "CycleCare",
    val discreetBody: String = "You have a symptom pattern update to review",
)

object SymptomPatternAlertEngine {

    private val painSymptomCodes = setOf(
        SymptomCategory.CRAMPS.name,
        SymptomCategory.BACK_PAIN.name,
        SymptomCategory.HEADACHE.name,
    )

    private val systemicSymptomCodes = setOf(
        SymptomCategory.FATIGUE.name,
        SymptomCategory.NAUSEA.name,
        SymptomCategory.MOOD.name,
        SymptomCategory.IRRITABILITY.name,
        SymptomCategory.DIGESTIVE.name,
        SymptomCategory.SLEEP_QUALITY.name,
    )

    fun detectAlerts(
        periods: List<PeriodEntryEntity>,
        dayLogs: List<PeriodDayLogEntity>,
        symptoms: List<SymptomLogEntity>,
        painLogs: List<PainLogEntity>,
        todayIso: String = CycleCalculator.todayIsoLocal(),
    ): List<DetectedSymptomAlert> {
        val todayEpoch = CycleCalculator.toEpochDay(todayIso) ?: return emptyList()
        val alerts = mutableListOf<DetectedSymptomAlert>()

        detectRecurringSeverePain(symptoms, painLogs, todayEpoch)?.let { alerts += it }
        detectHeavyOrProlongedBleeding(periods, dayLogs, todayEpoch)?.let { alerts += it }
        detectRecurringSystemicCluster(symptoms, todayEpoch)?.let { alerts += it }
        detectIrregularCyclesOrSpotting(periods, dayLogs, symptoms, todayEpoch)?.let { alerts += it }
        detectEscalatingSeverity(symptoms, painLogs, todayEpoch)?.let { alerts += it }

        return alerts.sortedWith(
            compareByDescending<DetectedSymptomAlert> { it.urgency == AlertUrgency.CONSULT_PROFESSIONAL }
                .thenByDescending { it.latestDateIso },
        )
    }

    private fun detectRecurringSeverePain(
        symptoms: List<SymptomLogEntity>,
        painLogs: List<PainLogEntity>,
        todayEpoch: Long,
    ): DetectedSymptomAlert? {
        val cutoffEpoch = todayEpoch - 120L

        data class SeverePoint(val date: String, val epoch: Long, val score: Int, val label: String)

        val symptomPoints = symptoms.mapNotNull { log ->
            val epoch = CycleCalculator.toEpochDay(log.date) ?: return@mapNotNull null
            val sev = log.severity ?: return@mapNotNull null
            if (epoch < cutoffEpoch || epoch > todayEpoch) return@mapNotNull null
            if (log.symptomCode !in painSymptomCodes || sev < 7) return@mapNotNull null
            val label = runCatching { SymptomCategory.valueOf(log.symptomCode).label }
                .getOrDefault(log.symptomCode)
            SeverePoint(log.date, epoch, sev, label)
        }

        val painAssessmentPoints = painLogs.mapNotNull { log ->
            val epoch = CycleCalculator.toEpochDay(log.date) ?: return@mapNotNull null
            if (epoch < cutoffEpoch || epoch > todayEpoch || log.intensity < 7) return@mapNotNull null
            SeverePoint(log.date, epoch, log.intensity, "Pain assessment")
        }

        val combined = symptomPoints + painAssessmentPoints
        if (combined.isEmpty()) return null

        val distinctDates = combined.map { it.date to it.epoch }
            .distinctBy { it.first }
            .sortedBy { it.second }
        val distinctMonths = distinctDates.map { it.first.substring(0, 7) }.distinct()
        val spanDays = if (distinctDates.size >= 2) {
            distinctDates.last().second - distinctDates.first().second
        } else {
            0L
        }

        val triggersAcrossCycles = distinctDates.size >= 3 && (distinctMonths.size >= 2 || spanDays >= 14L)
        val triggersDenseCluster = distinctDates.count { it.second >= todayEpoch - 30L } >= 4

        if (!triggersAcrossCycles && !triggersDenseCluster) return null

        val avgSeverity = combined.map { it.score }.average()
        val evidenceDates = distinctDates.map { it.first }
        val latest = evidenceDates.last()
        val urgency = if (avgSeverity >= 8.0 || distinctDates.size >= 5) {
            AlertUrgency.CONSULT_PROFESSIONAL
        } else {
            AlertUrgency.REVIEW_PATTERN
        }

        return DetectedSymptomAlert(
            rule = SymptomPatternRule.RECURRING_SEVERE_PAIN,
            fingerprint = "${SymptomPatternRule.RECURRING_SEVERE_PAIN.name}:${evidenceDates.size}:$latest:${urgency.name}",
            urgency = urgency,
            title = "Recurring high-intensity pain detected",
            summary = String.format(
                Locale.US,
                "Severe pain or cramping (≥7/10, avg %.1f/10) was logged on %d days across %d month(s), most recently on %s.",
                avgSeverity,
                evidenceDates.size,
                distinctMonths.size.coerceAtLeast(1),
                latest,
            ),
            consultationAdvice = "Repeated high-intensity pain that interferes with daily comfort is worth discussing with a healthcare professional or gynecologist. Bring your pain timeline or export a local backup summary.",
            evidenceDates = evidenceDates,
            latestDateIso = latest,
        )
    }

    private fun detectHeavyOrProlongedBleeding(
        periods: List<PeriodEntryEntity>,
        dayLogs: List<PeriodDayLogEntity>,
        todayEpoch: Long,
    ): DetectedSymptomAlert? {
        val cutoff120 = todayEpoch - 120L
        val cutoff90 = todayEpoch - 90L

        val prolongedPeriods = periods.filter { entry ->
            val startEpoch = CycleCalculator.toEpochDay(entry.startDate) ?: return@filter false
            val endEpoch = entry.endDate?.let { CycleCalculator.toEpochDay(it) } ?: return@filter false
            if (startEpoch < cutoff120 || startEpoch > todayEpoch) return@filter false
            val durationDays = (endEpoch - startEpoch).toInt() + 1
            durationDays >= 8
        }.sortedBy { it.startDate }

        val heavyLogs = dayLogs.filter { log ->
            val epoch = CycleCalculator.toEpochDay(log.date) ?: return@filter false
            epoch in cutoff90..todayEpoch && log.flow.equals("heavy", ignoreCase = true)
        }.sortedBy { it.date }

        val heavyPeriodIds = heavyLogs.map { it.periodEntryId }.distinct()
        val hasRepeatedProlonged = prolongedPeriods.size >= 2
        val hasRepeatedHeavy = (heavyLogs.size >= 4 && heavyPeriodIds.size >= 2) || heavyLogs.size >= 6

        if (!hasRepeatedProlonged && !hasRepeatedHeavy) return null

        val evidenceDates = (prolongedPeriods.map { it.startDate } + heavyLogs.map { it.date })
            .distinct()
            .sorted()
        val latest = evidenceDates.last()
        val details = buildList {
            if (hasRepeatedProlonged) {
                add("${prolongedPeriods.size} periods lasting 8+ days")
            }
            if (hasRepeatedHeavy) {
                add("${heavyLogs.size} heavy flow day(s) in the last 90 days")
            }
        }.joinToString(" and ")

        return DetectedSymptomAlert(
            rule = SymptomPatternRule.PROLONGED_OR_HEAVY_BLEEDING,
            fingerprint = "${SymptomPatternRule.PROLONGED_OR_HEAVY_BLEEDING.name}:${evidenceDates.size}:$latest",
            urgency = AlertUrgency.CONSULT_PROFESSIONAL,
            title = "Repeated heavy or prolonged bleeding",
            summary = "Your recent logs show $details (latest: $latest).",
            consultationAdvice = "Consistently heavy or prolonged bleeding can affect energy and iron levels. Consider consulting a healthcare professional to review your flow history.",
            evidenceDates = evidenceDates,
            latestDateIso = latest,
        )
    }

    private fun detectRecurringSystemicCluster(
        symptoms: List<SymptomLogEntity>,
        todayEpoch: Long,
    ): DetectedSymptomAlert? {
        val cutoff90 = todayEpoch - 90L
        val candidateLogs = symptoms.filter { log ->
            val epoch = CycleCalculator.toEpochDay(log.date) ?: return@filter false
            val sev = log.severity ?: return@filter false
            epoch in cutoff90..todayEpoch && log.symptomCode in systemicSymptomCodes && sev >= 6
        }
        if (candidateLogs.isEmpty()) return null

        val groupedByCategory = candidateLogs.groupBy { it.symptomCode }
        val recurringMatches = groupedByCategory.mapNotNull { (code, logs) ->
            val distinctDates = logs.map { it.date }.distinct().sorted()
            val distinctMonths = distinctDates.map { it.substring(0, 7) }.distinct()
            if (distinctDates.size >= 5 && distinctMonths.size >= 2) {
                val label = runCatching { SymptomCategory.valueOf(code).label }.getOrDefault(code)
                val avg = logs.mapNotNull { it.severity }.average()
                Triple(label, distinctDates, avg)
            } else {
                null
            }
        }.sortedByDescending { it.second.size }

        val top = recurringMatches.firstOrNull() ?: return null
        val (symptomLabel, dates, avgSev) = top
        val latest = dates.last()
        val extraSummary = if (recurringMatches.size > 1) {
            " alongside ${recurringMatches.drop(1).joinToString(", ") { it.first }}"
        } else {
            ""
        }

        return DetectedSymptomAlert(
            rule = SymptomPatternRule.RECURRING_SYSTEMIC_SYMPTOMS,
            fingerprint = "${SymptomPatternRule.RECURRING_SYSTEMIC_SYMPTOMS.name}:${top.first}:${dates.size}:$latest",
            urgency = AlertUrgency.REVIEW_PATTERN,
            title = "Persistent recurring $symptomLabel pattern",
            summary = String.format(
                Locale.US,
                "Moderate-to-high %s (avg %.1f/10) appeared on %d days across the last 3 months%s (latest: %s).",
                symptomLabel.lowercase(Locale.US),
                avgSev,
                dates.size,
                extraSummary,
                latest,
            ),
            consultationAdvice = "Because this symptom keeps recurring across multiple months, consider sharing your 3-month symptom trend chart with a doctor or qualified clinician for personalized guidance.",
            evidenceDates = dates,
            latestDateIso = latest,
        )
    }

    private fun detectIrregularCyclesOrSpotting(
        periods: List<PeriodEntryEntity>,
        dayLogs: List<PeriodDayLogEntity>,
        symptoms: List<SymptomLogEntity>,
        todayEpoch: Long,
    ): DetectedSymptomAlert? {
        val cutoff180 = todayEpoch - 180L
        val sortedPeriods = periods
            .mapNotNull { entry ->
                val startEpoch = CycleCalculator.toEpochDay(entry.startDate) ?: return@mapNotNull null
                val endEpoch = entry.endDate?.let { CycleCalculator.toEpochDay(it) } ?: startEpoch
                Triple(entry, startEpoch, endEpoch)
            }
            .sortedBy { it.second }

        val recentPeriods = sortedPeriods.filter { it.second in cutoff180..todayEpoch }
        val cycleLengths = mutableListOf<Int>()
        for (i in 0 until recentPeriods.size - 1) {
            val len = (recentPeriods[i + 1].second - recentPeriods[i].second).toInt()
            if (len in 10..120) {
                cycleLengths += len
            }
        }

        val outOfTypicalRangeCount = cycleLengths.count { it < 21 || it > 45 }
        val spread = if (cycleLengths.size >= 3) {
            (cycleLengths.max() - cycleLengths.min())
        } else {
            0
        }
        val irregularCyclesFlagged = outOfTypicalRangeCount >= 2 || (cycleLengths.size >= 3 && spread >= 12)

        // Check intermenstrual spotting outside active period ranges over last 90 days
        val cutoff90 = todayEpoch - 90L
        val spottingDatesFromDayLogs = dayLogs.mapNotNull { log ->
            val epoch = CycleCalculator.toEpochDay(log.date) ?: return@mapNotNull null
            if (epoch !in cutoff90..todayEpoch || !log.flow.equals("spotting", ignoreCase = true)) {
                return@mapNotNull null
            }
            log.date
        }
        val spottingDatesFromSymptoms = symptoms.mapNotNull { sym ->
            val epoch = CycleCalculator.toEpochDay(sym.date) ?: return@mapNotNull null
            if (epoch !in cutoff90..todayEpoch) return@mapNotNull null
            if (sym.symptomCode != SymptomCategory.VAGINAL_OBSERVATION.name) return@mapNotNull null
            val sev = sym.severity ?: 0
            val outsidePeriod = sortedPeriods.none { (_, s, e) -> epoch in s..e }
            if (sev >= 5 && outsidePeriod) sym.date else null
        }

        val spottingDates = (spottingDatesFromDayLogs + spottingDatesFromSymptoms).distinct().sorted()
        val repeatedSpottingFlagged = spottingDates.size >= 3

        if (!irregularCyclesFlagged && !repeatedSpottingFlagged) return null

        val evidenceDates = buildList {
            if (irregularCyclesFlagged) {
                addAll(recentPeriods.map { it.first.startDate })
            }
            addAll(spottingDates)
        }.distinct().sorted()
        val latest = evidenceDates.lastOrNull() ?: CycleCalculator.fromEpochDay(todayEpoch)

        val reasonParts = buildList {
            if (irregularCyclesFlagged) {
                val minLen = cycleLengths.min()
                val maxLen = cycleLengths.max()
                add("cycle intervals ranging from $minLen to $maxLen days across ${cycleLengths.size} recent cycles")
            }
            if (repeatedSpottingFlagged) {
                add("${spottingDates.size} mid-cycle spotting or vaginal observation logs in the past 90 days")
            }
        }.joinToString(" and ")

        return DetectedSymptomAlert(
            rule = SymptomPatternRule.IRREGULAR_CYCLE_OR_SPOTTING,
            fingerprint = "${SymptomPatternRule.IRREGULAR_CYCLE_OR_SPOTTING.name}:${evidenceDates.size}:$latest:$outOfTypicalRangeCount:$spread",
            urgency = AlertUrgency.CONSULT_PROFESSIONAL,
            title = "Unusual cycle variability or spotting",
            summary = "CycleCare noticed $reasonParts (latest: $latest).",
            consultationAdvice = "Markedly short (<21d), long (>45d), shifting cycle intervals, or repeated between-period spotting can have many benign or treatable causes. Consider checking in with a healthcare provider to review your cycle calendar.",
            evidenceDates = evidenceDates,
            latestDateIso = latest,
        )
    }

    private fun detectEscalatingSeverity(
        symptoms: List<SymptomLogEntity>,
        painLogs: List<PainLogEntity>,
        todayEpoch: Long,
    ): DetectedSymptomAlert? {
        val recentStart = todayEpoch - 29L
        val baselineStart = todayEpoch - 90L
        val baselineEnd = todayEpoch - 30L

        data class ScoredDate(val date: String, val epoch: Long, val score: Int)

        val allScored = buildList {
            symptoms.forEach { sym ->
                val epoch = CycleCalculator.toEpochDay(sym.date) ?: return@forEach
                val sev = sym.severity ?: return@forEach
                if (epoch in baselineStart..todayEpoch) {
                    add(ScoredDate(sym.date, epoch, sev))
                }
            }
            painLogs.forEach { pain ->
                val epoch = CycleCalculator.toEpochDay(pain.date) ?: return@forEach
                if (epoch in baselineStart..todayEpoch) {
                    add(ScoredDate(pain.date, epoch, pain.intensity))
                }
            }
        }

        val recent = allScored.filter { it.epoch in recentStart..todayEpoch }
        val baseline = allScored.filter { it.epoch in baselineStart..baselineEnd }

        if (recent.size < 3 || baseline.size < 3) return null

        val recentAvg = recent.map { it.score }.average()
        val baselineAvg = baseline.map { it.score }.average()
        val increase = recentAvg - baselineAvg

        if (recentAvg < 6.5 || increase < 2.0) return null

        val evidenceDates = recent.map { it.date }.distinct().sorted()
        val latest = evidenceDates.last()

        return DetectedSymptomAlert(
            rule = SymptomPatternRule.ESCALATING_SYMPTOM_SEVERITY,
            fingerprint = "${SymptomPatternRule.ESCALATING_SYMPTOM_SEVERITY.name}:${evidenceDates.size}:$latest",
            urgency = AlertUrgency.REVIEW_PATTERN,
            title = "Symptom intensity has increased recently",
            summary = String.format(
                Locale.US,
                "Average symptom/pain intensity rose from %.1f/10 to %.1f/10 over the past 30 days across %d logged days (latest: %s).",
                baselineAvg,
                recentAvg,
                evidenceDates.size,
                latest,
            ),
            consultationAdvice = "If symptoms feel noticeably harder to manage than in previous months, consider scheduling a routine check-in with a healthcare professional and sharing your 3-month trends.",
            evidenceDates = evidenceDates,
            latestDateIso = latest,
        )
    }
}
