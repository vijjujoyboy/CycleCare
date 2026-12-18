package com.example.domain

import com.example.domain.model.CyclePhase
import com.example.domain.model.CycleRegularity
import com.example.infrastructure.database.PainLogEntity
import com.example.infrastructure.database.PeriodDayLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.SymptomLogEntity
import com.example.infrastructure.ml.CycleMlPredictor
import java.util.Calendar
import java.util.Locale

data class CycleSummaryMetrics(
    val currentCycleDay: Int? = null,
    val estimatedPhaseLabel: String? = null,
    val currentPhase: CyclePhase = CyclePhase.GENERAL,
    val averageCycleLengthDays: Int? = null,
    val averagePeriodDurationDays: Int? = null,
    val minCycleLengthDays: Int? = null,
    val maxCycleLengthDays: Int? = null,
    val validCyclesCount: Int = 0,
    val recentCycleBars: List<Pair<String, Int>> = emptyList(),
    val predictedNextPeriodStart: String? = null,
    val daysUntilNextPeriod: Int? = null,
    val estimatedFertileRangeLabel: String? = null,
    val lastRecordedPeriodStart: String? = null,
    val isLowConfidence: Boolean = true,
    val prediction: CyclePredictionResult = CyclePredictionResult(),
)

object CycleCalculator {

    private val isoRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")

    fun isValidIsoDate(dateStr: String): Boolean {
        if (!isoRegex.matches(dateStr)) return false
        val parts = dateStr.split("-")
        val year = parts[0].toIntOrNull() ?: return false
        val month = parts[1].toIntOrNull() ?: return false
        val day = parts[2].toIntOrNull() ?: return false
        if (year < 1900 || year > 2100 || month !in 1..12) return false
        return day in 1..daysInMonth(year, month)
    }

    fun daysInMonth(year: Int, month: Int): Int {
        return when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> 30
        }
    }

    fun isLeapYear(year: Int): Boolean {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    }

    /**
     * Converts YYYY-MM-DD into a timezone-independent civil epoch day count
     * using Howard Hinnant's civil-from-days / days-from-civil algorithm.
     * Never passes menstrual dates through UTC timestamps.
     */
    fun toEpochDay(isoDate: String): Long? {
        if (!isValidIsoDate(isoDate)) return null
        val (yRaw, mRaw, d) = isoDate.split("-").map { it.toInt() }
        val y = yRaw - if (mRaw <= 2) 1 else 0
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val doy = (153 * (mRaw + if (mRaw > 2) -3 else 9) + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097L + doe - 719468L
    }

    fun fromEpochDay(epochDay: Long): String {
        val z = epochDay + 719468L
        val era = (if (z >= 0) z else z - 146096L) / 146097L
        val doe = z - era * 146097L
        val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
        val y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = (doy - (153L * mp + 2L) / 5L + 1L).toInt()
        val m = (mp + if (mp < 10L) 3L else -9L).toInt()
        val year = (y + if (m <= 2) 1L else 0L).toInt()
        return String.format(Locale.US, "%04d-%02d-%02d", year, m, d)
    }

    fun addDays(isoDate: String, days: Int): String? {
        val epoch = toEpochDay(isoDate) ?: return null
        return fromEpochDay(epoch + days)
    }

    fun daysBetween(startIso: String, endIso: String): Int? {
        val start = toEpochDay(startIso) ?: return null
        val end = toEpochDay(endIso) ?: return null
        return (end - start).toInt()
    }

    fun todayIsoLocal(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun formatFriendlyDate(isoDate: String): String {
        if (!isValidIsoDate(isoDate)) return isoDate
        val parts = isoDate.split("-")
        val year = parts[0].toIntOrNull() ?: return isoDate
        val month = parts[1].toIntOrNull() ?: return isoDate
        val day = parts[2].toIntOrNull() ?: return isoDate
        val shortMonth = monthDisplayName(month).take(3)
        return "$shortMonth $day, $year"
    }

    fun dayWithOrdinal(day: Int): String {
        val mod100 = day % 100
        val suffix = if (mod100 in 11..13) {
            "th"
        } else {
            when (day % 10) {
                1 -> "st"
                2 -> "nd"
                3 -> "rd"
                else -> "th"
            }
        }
        return "$day$suffix"
    }

    fun formatFriendlyShortDate(isoDate: String): String {
        if (!isValidIsoDate(isoDate)) return isoDate
        val parts = isoDate.split("-")
        val month = parts[1].toIntOrNull() ?: return isoDate
        val day = parts[2].toIntOrNull() ?: return isoDate
        val shortMonth = monthDisplayName(month).take(3)
        return "${dayWithOrdinal(day)} $shortMonth"
    }

    /**
     * Formats an ISO date range strictly in chronological ascending order (earliest -> latest),
     * e.g. "12th to 15th Nov", "3rd to 6th Dec", or "29th Nov to 6th Dec".
     */
    fun formatFriendlyDateRange(
        startIso: String,
        endIso: String,
        includeYear: Boolean = false,
    ): String {
        val startEpoch = toEpochDay(startIso)
        val endEpoch = toEpochDay(endIso)
        if (startEpoch == null || endEpoch == null) {
            return "$startIso to $endIso"
        }
        val (earlyIso, lateIso) = if (startEpoch <= endEpoch) {
            startIso to endIso
        } else {
            endIso to startIso
        }
        val p1 = earlyIso.split("-")
        val p2 = lateIso.split("-")
        val y1 = p1[0].toInt()
        val m1 = p1[1].toInt()
        val d1 = p1[2].toInt()
        val y2 = p2[0].toInt()
        val m2 = p2[1].toInt()
        val d2 = p2[2].toInt()

        val mon1 = monthDisplayName(m1).take(3)
        val mon2 = monthDisplayName(m2).take(3)

        return when {
            y1 == y2 && m1 == m2 && d1 == d2 -> {
                if (includeYear) "${dayWithOrdinal(d1)} $mon1 $y1" else "${dayWithOrdinal(d1)} $mon1"
            }
            y1 == y2 && m1 == m2 -> {
                val base = "${dayWithOrdinal(d1)} to ${dayWithOrdinal(d2)} $mon1"
                if (includeYear) "$base $y1" else base
            }
            y1 == y2 -> {
                val base = "${dayWithOrdinal(d1)} $mon1 to ${dayWithOrdinal(d2)} $mon2"
                if (includeYear) "$base $y1" else base
            }
            else -> {
                "${dayWithOrdinal(d1)} $mon1 $y1 to ${dayWithOrdinal(d2)} $mon2 $y2"
            }
        }
    }

    /**
     * Checks if a candidate period [startDate..endDate] overlaps any existing period.
     * Ongoing periods are treated as spanning at least their startDate (or up to today if ongoing).
     */
    fun hasPeriodOverlap(
        startDate: String,
        endDate: String?,
        existing: List<PeriodEntryEntity>,
        excludeId: String? = null,
    ): Boolean {
        val candStart = toEpochDay(startDate) ?: return false
        val candEnd = (endDate?.let { toEpochDay(it) }) ?: candStart
        return existing.any { item ->
            if (item.id == excludeId) return@any false
            val itemStart = toEpochDay(item.startDate) ?: return@any false
            val itemEnd = (item.endDate?.let { toEpochDay(it) }) ?: itemStart
            candStart <= itemEnd && itemStart <= candEnd
        }
    }

    fun calculateSummary(
        periods: List<PeriodEntryEntity>,
        todayIso: String,
        typicalCycleLengthFallback: Int? = null,
        isIrregularSelfReported: Boolean = false,
        symptoms: List<SymptomLogEntity> = emptyList(),
        painLogs: List<PainLogEntity> = emptyList(),
        dayLogs: List<PeriodDayLogEntity> = emptyList(),
        typicalPeriodDurationFallback: Int? = null,
        regularity: CycleRegularity = if (isIrregularSelfReported) CycleRegularity.IRREGULAR else CycleRegularity.NOT_SURE,
        mlPredictor: CycleMlPredictor? = null,
    ): CycleSummaryMetrics {
        val effectiveRegularity = if (isIrregularSelfReported && regularity == CycleRegularity.NOT_SURE) {
            CycleRegularity.IRREGULAR
        } else {
            regularity
        }

        val prediction = CyclePredictionEngine.predict(
            periods = periods,
            symptoms = symptoms,
            painLogs = painLogs,
            dayLogs = dayLogs,
            todayIso = todayIso,
            typicalCycleLengthFallback = typicalCycleLengthFallback,
            typicalPeriodDurationFallback = typicalPeriodDurationFallback,
            regularity = effectiveRegularity,
            mlPredictor = mlPredictor,
        )

        if (periods.isEmpty()) {
            return CycleSummaryMetrics(
                isLowConfidence = true,
                prediction = prediction,
            )
        }

        val sortedAsc = periods
            .filter { isValidIsoDate(it.startDate) }
            .sortedBy { it.startDate }
        if (sortedAsc.isEmpty()) {
            return CycleSummaryMetrics(
                isLowConfidence = true,
                prediction = prediction,
            )
        }

        val latest = sortedAsc.last()
        val latestStartEpoch = toEpochDay(latest.startDate)
        val todayEpoch = toEpochDay(todayIso)
        val currentCycleDay = if (latestStartEpoch != null && todayEpoch != null && todayEpoch >= latestStartEpoch) {
            (todayEpoch - latestStartEpoch).toInt() + 1
        } else {
            null
        }

        val isVariableProfile = effectiveRegularity == CycleRegularity.IRREGULAR ||
            effectiveRegularity == CycleRegularity.PCOS_PCOD
        val maxSpan = if (isVariableProfile) 120 else 90

        val cycleLengths = mutableListOf<Pair<String, Int>>()
        for (i in 0 until sortedAsc.lastIndex) {
            val diff = daysBetween(sortedAsc[i].startDate, sortedAsc[i + 1].startDate)
            if (diff != null && diff in 15..maxSpan) {
                val label = "${sortedAsc[i].startDate.take(7)} → ${sortedAsc[i + 1].startDate.take(7)}"
                cycleLengths += label to diff
            }
        }

        val completedDurations = sortedAsc.mapNotNull { entry ->
            if (entry.status != "completed" || entry.endDate.isNullOrBlank()) return@mapNotNull null
            val dur = daysBetween(entry.startDate, entry.endDate)?.plus(1)
            if (dur != null && dur in 1..15) dur else null
        }

        val avgCycle = if (cycleLengths.isNotEmpty()) {
            kotlin.math.round(cycleLengths.map { it.second }.average()).toInt()
        } else {
            null
        }
        val avgDuration = if (completedDurations.isNotEmpty()) {
            kotlin.math.round(completedDurations.average()).toInt()
        } else {
            null
        }

        val minCycle = cycleLengths.minOfOrNull { it.second }
        val maxCycle = cycleLengths.maxOfOrNull { it.second }

        val isActiveOngoingBleed = latest.status == "ongoing" && (currentCycleDay == null || currentCycleDay <= 15)
        val estimationCycleDays = prediction.predictedCycleLengthDays ?: avgCycle ?: typicalCycleLengthFallback
        val resolvedPhase: CyclePhase = when {
            isActiveOngoingBleed -> CyclePhase.MENSTRUAL
            currentCycleDay != null && currentCycleDay <= (avgDuration ?: typicalPeriodDurationFallback ?: 5) -> CyclePhase.MENSTRUAL
            currentCycleDay != null && estimationCycleDays != null -> {
                val estOvulationDay = (estimationCycleDays - 14).coerceAtLeast(8)
                when {
                    currentCycleDay < estOvulationDay - 2 -> CyclePhase.FOLLICULAR
                    currentCycleDay in (estOvulationDay - 2)..(estOvulationDay + 2) -> CyclePhase.OVULATORY
                    else -> CyclePhase.LUTEAL
                }
            }
            else -> CyclePhase.GENERAL
        }
        val estimatedPhase = when {
            isActiveOngoingBleed -> "Menstrual phase (logged ongoing)"
            currentCycleDay != null && currentCycleDay <= (avgDuration ?: typicalPeriodDurationFallback ?: 5) -> "Menstrual window (estimate)"
            currentCycleDay != null && estimationCycleDays != null -> {
                val estOvulationDay = (estimationCycleDays - 14).coerceAtLeast(8)
                when {
                    currentCycleDay < estOvulationDay - 2 -> "Follicular phase (estimate)"
                    currentCycleDay in (estOvulationDay - 2)..(estOvulationDay + 2) -> "Mid-cycle window (estimate)"
                    else -> "Luteal phase (estimate)"
                }
            }
            else -> "Cycle day recorded"
        }

        val fertileLabel = if (prediction.fertileWindowStart != null && prediction.fertileWindowEnd != null) {
            val suffix = if (isVariableProfile) "(wide uncertain window)" else "(uncertain)"
            "${prediction.fertileWindowStart} to ${prediction.fertileWindowEnd} $suffix"
        } else {
            null
        }

        return CycleSummaryMetrics(
            currentCycleDay = currentCycleDay,
            estimatedPhaseLabel = estimatedPhase,
            currentPhase = resolvedPhase,
            averageCycleLengthDays = avgCycle,
            averagePeriodDurationDays = avgDuration,
            minCycleLengthDays = minCycle,
            maxCycleLengthDays = maxCycle,
            validCyclesCount = cycleLengths.size,
            recentCycleBars = cycleLengths.takeLast(5),
            predictedNextPeriodStart = prediction.predictedPeriodStart,
            daysUntilNextPeriod = prediction.daysUntilNextPeriod,
            estimatedFertileRangeLabel = fertileLabel,
            lastRecordedPeriodStart = latest.startDate,
            isLowConfidence = prediction.confidence == PredictionConfidence.LOW,
            prediction = prediction,
        )
    }

    fun monthDisplayName(month: Int): String = when (month) {
        1 -> "January"
        2 -> "February"
        3 -> "March"
        4 -> "April"
        5 -> "May"
        6 -> "June"
        7 -> "July"
        8 -> "August"
        9 -> "September"
        10 -> "October"
        11 -> "November"
        12 -> "December"
        else -> "Month"
    }

    /**
     * Tomohiko Sakamoto day-of-week: returns 0 = Monday .. 6 = Sunday.
     */
    fun mondayFirstWeekdayIndex(year: Int, month: Int, day: Int): Int {
        val t = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)
        val y = if (month < 3) year - 1 else year
        val sunZero = (y + y / 4 - y / 100 + y / 400 + t[month - 1] + day) % 7
        return (sunZero + 6) % 7
    }

    fun buildCalendarMonth(
        year: Int,
        month: Int,
        todayIso: String,
        periods: List<PeriodEntryEntity>,
        dayLogs: List<com.example.infrastructure.database.PeriodDayLogEntity>,
        symptomDates: Set<String>,
        painDates: Set<String>,
        summary: CycleSummaryMetrics,
        isIrregularSelfReported: Boolean = false,
    ): CalendarMonthModel {
        val totalDays = daysInMonth(year, month)
        val leadingBlanks = mondayFirstWeekdayIndex(year, month, 1)
        val todayYear = todayIso.substring(0, 4).toIntOrNull()
        val todayMonth = todayIso.substring(5, 7).toIntOrNull()

        val dayLogsByDate = dayLogs.associateBy { it.date }
        val sortedPeriods = periods.filter { isValidIsoDate(it.startDate) }.sortedBy { it.startDate }

        val todayEpoch = toEpochDay(todayIso)
        val latestPeriodStartEpoch = sortedPeriods.lastOrNull()?.let { toEpochDay(it.startDate) }
        val prediction = summary.prediction
        val predCycleLen = prediction.predictedCycleLengthDays?.coerceIn(18, 120)
        val expectedPeriodDur = prediction.expectedPeriodDurationDays.coerceIn(2, 10)
        val predPeriodStartEpoch = prediction.predictedPeriodStart?.let { toEpochDay(it) }
        val ovulationEpoch = prediction.estimatedOvulationDate?.let { toEpochDay(it) }
        val fertileStartEpoch = prediction.fertileWindowStart?.let { toEpochDay(it) }
        val fertileEndEpoch = prediction.fertileWindowEnd?.let { toEpochDay(it) }

        // Predicted period window epochs (from ML prediction engine, with fallback for test fixtures)
        val predictedWindowEpochs = if (prediction.predictedPeriodDates.isNotEmpty()) {
            prediction.predictedPeriodDates
        } else {
            summary.predictedNextPeriodStart?.let { predStart ->
                val pEpoch = toEpochDay(predStart)
                val dur = (summary.averagePeriodDurationDays ?: 5).coerceIn(2, 7)
                if (pEpoch != null) (pEpoch until (pEpoch + dur)).toSet() else emptySet()
            } ?: emptySet()
        }

        // Estimated fertile window epochs (from ML prediction engine, with fallback for test fixtures)
        val fertileEpochs = if (prediction.fertileWindowDates.isNotEmpty()) {
            prediction.fertileWindowDates
        } else if (!isIrregularSelfReported && summary.validCyclesCount > 0 && summary.averageCycleLengthDays != null && sortedPeriods.isNotEmpty()) {
            val latestStart = toEpochDay(sortedPeriods.last().startDate)
            val ovOffset = (summary.averageCycleLengthDays - 14).coerceAtLeast(8)
            if (latestStart != null) {
                ((latestStart + ovOffset - 4)..(latestStart + ovOffset + 1)).toSet()
            } else emptySet()
        } else emptySet()

        val days = (1..totalDays).map { day ->
            val iso = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
            val epoch = toEpochDay(iso)
            val dayLog = dayLogsByDate[iso]

            val matchingPeriod = sortedPeriods.firstOrNull { p ->
                val s = toEpochDay(p.startDate) ?: return@firstOrNull false
                val e = p.endDate?.let { toEpochDay(it) } ?: s
                epoch != null && epoch in s..e
            }

            val isLoggedPeriod = matchingPeriod != null || dayLog != null
            val isPeriodStart = matchingPeriod?.startDate == iso
            val isPeriodEnd = matchingPeriod?.endDate == iso || (matchingPeriod != null && matchingPeriod.endDate == null && matchingPeriod.startDate == iso)
            val isOngoing = matchingPeriod?.status == "ongoing"

            // Compute cycle day number relative to most recent period start <= iso
            val activeCycleStart = if (epoch != null) {
                sortedPeriods.lastOrNull { p ->
                    val s = toEpochDay(p.startDate)
                    s != null && s <= epoch
                }
            } else null
            val cycleDayNum = if (activeCycleStart != null && epoch != null) {
                val startEpoch = toEpochDay(activeCycleStart.startDate)
                val diff = if (startEpoch != null) (epoch - startEpoch).toInt() + 1 else null
                if (diff != null && diff in 1..120) diff else null
            } else null

            val flow = dayLog?.flow?.let { raw ->
                runCatching { com.example.domain.model.FlowIntensity.valueOf(raw.uppercase()) }.getOrNull()
            }

            val isPastCycleDay = todayEpoch != null && epoch != null && epoch < todayEpoch &&
                (isLoggedPeriod || cycleDayNum != null)

            var isPredicted = epoch != null && epoch in predictedWindowEpochs && !isLoggedPeriod
            var isFertile = epoch != null && epoch in fertileEpochs && !isLoggedPeriod
            var isOvulationDay = ovulationEpoch != null && epoch == ovulationEpoch && !isLoggedPeriod

            var predictedPhase: CyclePhase? = if (todayEpoch != null && epoch != null && epoch >= todayEpoch && !isLoggedPeriod) {
                when {
                    isPredicted -> CyclePhase.MENSTRUAL
                    isFertile || isOvulationDay -> CyclePhase.OVULATORY
                    fertileStartEpoch != null && latestPeriodStartEpoch != null &&
                        epoch >= latestPeriodStartEpoch && epoch < fertileStartEpoch -> CyclePhase.FOLLICULAR
                    fertileEndEpoch != null && predPeriodStartEpoch != null &&
                        epoch in (fertileEndEpoch + 1) until predPeriodStartEpoch -> CyclePhase.LUTEAL
                    predPeriodStartEpoch != null && predCycleLen != null && epoch >= predPeriodStartEpoch -> {
                        val delta = (epoch - predPeriodStartEpoch).toInt()
                        val futureCycleIdx = delta / predCycleLen
                        if (futureCycleIdx in 0..3) {
                            val dayInCycle = (delta % predCycleLen) + 1
                            val futOvDay = (prediction.mlPredictedOvulationDay?.toInt() ?: (predCycleLen - 14))
                                .coerceIn(7, (predCycleLen - 7).coerceAtLeast(8))
                            val futFertileDur = (prediction.mlPredictedFertileDurationDays?.toInt() ?: 6)
                                .coerceIn(5, 10)
                            val futFertileStart = (prediction.mlPredictedFertileStartDay?.toInt() ?: (futOvDay - 4))
                                .coerceIn(expectedPeriodDur + 1, (futOvDay - 2).coerceAtLeast(expectedPeriodDur + 1))
                            val futFertileEnd = (futFertileStart + futFertileDur - 1)
                                .coerceIn(futOvDay + 1, (predCycleLen - 3).coerceAtLeast(futOvDay + 1))
                            when {
                                dayInCycle <= expectedPeriodDur -> {
                                    isPredicted = true
                                    CyclePhase.MENSTRUAL
                                }
                                dayInCycle < futFertileStart -> CyclePhase.FOLLICULAR
                                dayInCycle <= futFertileEnd -> {
                                    isFertile = true
                                    if (dayInCycle == futOvDay) isOvulationDay = true
                                    CyclePhase.OVULATORY
                                }
                                else -> CyclePhase.LUTEAL
                            }
                        } else {
                            null
                        }
                    }
                    else -> null
                }
            } else {
                null
            }

            // Preserve direct predicted period fixture highlight even if todayEpoch falls after it
            if (predictedPhase == null && isPredicted) {
                predictedPhase = CyclePhase.MENSTRUAL
            }

            CalendarDayModel(
                dayOfMonth = day,
                isoDate = iso,
                isToday = iso == todayIso,
                isLoggedPeriod = isLoggedPeriod,
                isPeriodStart = isPeriodStart,
                isPeriodEnd = isPeriodEnd,
                isOngoingPeriod = isOngoing,
                flowIntensity = flow,
                cycleDayNumber = cycleDayNum,
                isPredictedPeriod = isPredicted,
                hasSymptom = iso in symptomDates,
                hasPainLog = iso in painDates,
                isEstimatedFertile = isFertile,
                isPastCycleDay = isPastCycleDay,
                predictedPhase = predictedPhase,
                isEstimatedOvulation = isOvulationDay,
            )
        }

        return CalendarMonthModel(
            year = year,
            month = month,
            monthLabel = "${monthDisplayName(month)} $year",
            leadingEmptyCells = leadingBlanks,
            days = days,
            isCurrentMonth = year == todayYear && month == todayMonth,
            trackedPeriodDaysInMonth = days.count { it.isLoggedPeriod },
            predictedPeriodDaysInMonth = days.count { it.isPredictedPeriod },
            symptomDaysInMonth = days.count { it.hasSymptom || it.hasPainLog },
            isMlBacked = prediction.mlBacked,
        )
    }
}

data class CalendarDayModel(
    val dayOfMonth: Int,
    val isoDate: String,
    val isToday: Boolean,
    val isLoggedPeriod: Boolean,
    val isPeriodStart: Boolean,
    val isPeriodEnd: Boolean,
    val isOngoingPeriod: Boolean,
    val flowIntensity: com.example.domain.model.FlowIntensity?,
    val cycleDayNumber: Int?,
    val isPredictedPeriod: Boolean,
    val hasSymptom: Boolean,
    val hasPainLog: Boolean,
    val isEstimatedFertile: Boolean,
    val isPastCycleDay: Boolean = false,
    val predictedPhase: CyclePhase? = null,
    val isEstimatedOvulation: Boolean = false,
)

data class CalendarMonthModel(
    val year: Int,
    val month: Int,
    val monthLabel: String,
    val leadingEmptyCells: Int,
    val days: List<CalendarDayModel>,
    val isCurrentMonth: Boolean,
    val trackedPeriodDaysInMonth: Int,
    val predictedPeriodDaysInMonth: Int,
    val symptomDaysInMonth: Int,
    val isMlBacked: Boolean = false,
)
