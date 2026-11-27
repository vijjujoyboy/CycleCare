package com.example.domain

import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.SymptomLogEntity
import java.util.Locale
import kotlin.math.sqrt

data class TrendMonthSegment(
    val year: Int,
    val month: Int,
    val shortLabel: String,
    val startIndex: Int,
    val dayCount: Int,
    val symptomDaysCount: Int,
)

data class SymptomTrendPoint(
    val index: Int,
    val isoDate: String,
    val monthIndex: Int,
    val dayOfMonth: Int,
    val cycleDay: Int?,
    val isPeriodDay: Boolean,
    val isPrePeriodWindow: Boolean,
    val averageIntensity: Float?,
    val symptomCount: Int,
    val categories: List<SymptomCategory>,
    val compareIntensity: Float? = null,
    val compareSymptomCount: Int = 0,
)

data class SymptomCorrelationInsight(
    val primaryCategory: SymptomCategory,
    val compareCategory: SymptomCategory,
    val primaryLoggedDays: Int,
    val compareLoggedDays: Int,
    val sameDayOverlapCount: Int,
    val nearbyOverlapCount: Int,
    val pearsonCorrelation: Float?,
    val primaryAverage: Float?,
    val compareAverage: Float?,
    val summaryText: String,
)

data class ThreeMonthSymptomTrendsModel(
    val startIso: String,
    val endIso: String,
    val selectedCategory: SymptomCategory?,
    val compareCategory: SymptomCategory? = null,
    val months: List<TrendMonthSegment>,
    val points: List<SymptomTrendPoint>,
    val availableCategories: List<SymptomCategory>,
    val totalSymptomLogs: Int,
    val loggedSymptomDays: Int,
    val periodWindowSymptomDays: Int,
    val prePeriodSymptomDays: Int,
    val topRecurringCategories: List<Pair<SymptomCategory, Int>>,
    val defaultInspectedIndex: Int?,
    val correlationInsight: SymptomCorrelationInsight? = null,
)

object SymptomTrendCalculator {

    private fun shortMonthName(month: Int): String = when (month) {
        1 -> "Jan"
        2 -> "Feb"
        3 -> "Mar"
        4 -> "Apr"
        5 -> "May"
        6 -> "Jun"
        7 -> "Jul"
        8 -> "Aug"
        9 -> "Sep"
        10 -> "Oct"
        11 -> "Nov"
        12 -> "Dec"
        else -> "Mo"
    }

    /**
     * Builds a 3-calendar-month symptom trend dataset ending on [todayIso]
     * (covering [month - 2] day 1 through [todayIso]), overlaid with logged
     * period spans and 1..5 day pre-period windows so users can observe
     * recurring patterns across cycles, plus an optional [compareCategory]
     * overlay curve for correlation inspection.
     */
    fun buildThreeMonthTrends(
        periods: List<PeriodEntryEntity>,
        symptoms: List<SymptomLogEntity>,
        todayIso: String,
        selectedCategory: SymptomCategory? = null,
        compareCategory: SymptomCategory? = null,
    ): ThreeMonthSymptomTrendsModel {
        val safeToday = if (CycleCalculator.isValidIsoDate(todayIso)) todayIso else CycleCalculator.todayIsoLocal()
        val endYear = safeToday.substring(0, 4).toInt()
        val endMonth = safeToday.substring(5, 7).toInt()
        val endDay = safeToday.substring(8, 10).toInt()
        val endEpoch = CycleCalculator.toEpochDay(safeToday) ?: 0L

        // Compute the 3 calendar months: (M-2), (M-1), (M)
        val monthTuples = (2 downTo 0).map { offset ->
            var m = endMonth - offset
            var y = endYear
            while (m < 1) {
                m += 12
                y -= 1
            }
            val daysInMo = if (offset == 0) endDay else CycleCalculator.daysInMonth(y, m)
            Triple(y, m, daysInMo)
        }

        val firstTuple = monthTuples.first()
        val startIso = String.format(Locale.US, "%04d-%02d-01", firstTuple.first, firstTuple.second)
        val startEpoch = CycleCalculator.toEpochDay(startIso) ?: endEpoch

        val sortedPeriods = periods
            .filter { CycleCalculator.isValidIsoDate(it.startDate) }
            .sortedBy { it.startDate }

        // Precompute logged period epochs and 1..5 day pre-period windows
        val periodEpochs = HashSet<Long>()
        val periodStartEpochs = mutableListOf<Long>()
        sortedPeriods.forEach { p ->
            val s = CycleCalculator.toEpochDay(p.startDate) ?: return@forEach
            periodStartEpochs += s
            val e = p.endDate?.let { CycleCalculator.toEpochDay(it) } ?: s
            val clampedEnd = maxOf(s, minOf(e, endEpoch))
            for (ep in s..clampedEnd) {
                periodEpochs += ep
            }
        }

        val prePeriodEpochs = HashSet<Long>()
        periodStartEpochs.forEach { startEp ->
            for (d in 1L..5L) {
                val cand = startEp - d
                if (cand !in periodEpochs) {
                    prePeriodEpochs += cand
                }
            }
        }

        // Filter all symptom logs within the 3-month civil date range
        val windowLogs = symptoms.filter { log ->
            val ep = CycleCalculator.toEpochDay(log.date) ?: return@filter false
            ep in startEpoch..endEpoch
        }

        // Available categories & recurring category counts across the full 3-month window
        val categoryDaySets = LinkedHashMap<SymptomCategory, MutableSet<String>>()
        windowLogs.forEach { log ->
            val cat = runCatching { SymptomCategory.valueOf(log.symptomCode) }.getOrNull() ?: return@forEach
            categoryDaySets.getOrPut(cat) { LinkedHashSet() }.add(log.date)
        }
        val topRecurring = categoryDaySets.entries
            .map { it.key to it.value.size }
            .sortedWith(compareByDescending<Pair<SymptomCategory, Int>> { it.second }.thenBy { it.first.label })

        val availableCategories = topRecurring.map { it.first }

        // Ensure compareCategory is only active alongside a distinct primary selectedCategory
        val effectiveCompare = if (selectedCategory != null && compareCategory != null && compareCategory != selectedCategory) {
            compareCategory
        } else {
            null
        }

        // Apply optional category filter for the primary trend curve
        val filteredLogs = if (selectedCategory == null) {
            windowLogs
        } else {
            windowLogs.filter { it.symptomCode == selectedCategory.name }
        }
        val logsByDate = filteredLogs.groupBy { it.date }

        val compareLogsByDate = if (effectiveCompare != null) {
            windowLogs.filter { it.symptomCode == effectiveCompare.name }.groupBy { it.date }
        } else {
            emptyMap()
        }

        val points = mutableListOf<SymptomTrendPoint>()
        val monthSegments = mutableListOf<TrendMonthSegment>()

        var runningIndex = 0
        monthTuples.forEachIndexed { monthIdx, (year, month, dayCount) ->
            val segStartIndex = runningIndex
            var segSymptomDays = 0

            for (day in 1..dayCount) {
                val iso = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
                val epoch = CycleCalculator.toEpochDay(iso) ?: startEpoch
                val isPeriodDay = epoch in periodEpochs
                val isPrePeriod = epoch in prePeriodEpochs

                val activeCycleStart = sortedPeriods.lastOrNull { p ->
                    val s = CycleCalculator.toEpochDay(p.startDate)
                    s != null && s <= epoch
                }
                val cycleDay = activeCycleStart?.let { p ->
                    val s = CycleCalculator.toEpochDay(p.startDate)
                    val diff = if (s != null) (epoch - s).toInt() + 1 else null
                    if (diff != null && diff in 1..90) diff else null
                }

                val dayLogs = logsByDate[iso].orEmpty()
                val dayCategories = dayLogs
                    .mapNotNull { runCatching { SymptomCategory.valueOf(it.symptomCode) }.getOrNull() }
                    .distinct()
                val avgIntensity = if (dayLogs.isNotEmpty()) {
                    val severities = dayLogs.map { (it.severity ?: 5).coerceIn(1, 10) }
                    severities.average().toFloat()
                } else {
                    null
                }

                val cmpLogs = compareLogsByDate[iso].orEmpty()
                val cmpAvg = if (cmpLogs.isNotEmpty()) {
                    val severities = cmpLogs.map { (it.severity ?: 5).coerceIn(1, 10) }
                    severities.average().toFloat()
                } else {
                    null
                }

                if (dayLogs.isNotEmpty()) {
                    segSymptomDays += 1
                }

                points += SymptomTrendPoint(
                    index = runningIndex,
                    isoDate = iso,
                    monthIndex = monthIdx,
                    dayOfMonth = day,
                    cycleDay = cycleDay,
                    isPeriodDay = isPeriodDay,
                    isPrePeriodWindow = isPrePeriod,
                    averageIntensity = avgIntensity,
                    symptomCount = dayLogs.size,
                    categories = dayCategories,
                    compareIntensity = cmpAvg,
                    compareSymptomCount = cmpLogs.size,
                )
                runningIndex += 1
            }

            monthSegments += TrendMonthSegment(
                year = year,
                month = month,
                shortLabel = shortMonthName(month),
                startIndex = segStartIndex,
                dayCount = dayCount,
                symptomDaysCount = segSymptomDays,
            )
        }

        val loggedPoints = points.filter { it.symptomCount > 0 }
        val periodSymptomDays = loggedPoints.count { it.isPeriodDay }
        val prePeriodSymptomDays = loggedPoints.count { it.isPrePeriodWindow }
        val defaultInspected = points.lastOrNull { it.symptomCount > 0 && it.compareSymptomCount > 0 }?.index
            ?: points.lastOrNull { it.symptomCount > 0 || it.compareSymptomCount > 0 }?.index

        val correlation = if (selectedCategory != null && effectiveCompare != null) {
            computeCorrelationInsight(
                primary = selectedCategory,
                compare = effectiveCompare,
                points = points,
            )
        } else {
            null
        }

        return ThreeMonthSymptomTrendsModel(
            startIso = startIso,
            endIso = safeToday,
            selectedCategory = selectedCategory,
            compareCategory = effectiveCompare,
            months = monthSegments,
            points = points,
            availableCategories = availableCategories,
            totalSymptomLogs = filteredLogs.size,
            loggedSymptomDays = loggedPoints.size,
            periodWindowSymptomDays = periodSymptomDays,
            prePeriodSymptomDays = prePeriodSymptomDays,
            topRecurringCategories = topRecurring.take(3),
            defaultInspectedIndex = defaultInspected,
            correlationInsight = correlation,
        )
    }

    private fun computeCorrelationInsight(
        primary: SymptomCategory,
        compare: SymptomCategory,
        points: List<SymptomTrendPoint>,
    ): SymptomCorrelationInsight {
        val primaryPoints = points.filter { it.averageIntensity != null }
        val comparePoints = points.filter { it.compareIntensity != null }
        val sameDayPairs = points.filter { it.averageIntensity != null && it.compareIntensity != null }
        val nearbyOverlap = primaryPoints.count { pPt ->
            (pPt.index - 1..pPt.index + 1).any { idx ->
                points.getOrNull(idx)?.compareIntensity != null
            }
        }

        val primaryAvg = primaryPoints.takeIf { it.isNotEmpty() }
            ?.mapNotNull { it.averageIntensity?.toDouble() }
            ?.average()
            ?.toFloat()
        val compareAvg = comparePoints.takeIf { it.isNotEmpty() }
            ?.mapNotNull { it.compareIntensity?.toDouble() }
            ?.average()
            ?.toFloat()

        val pearson = if (sameDayPairs.size >= 3) {
            val xs = sameDayPairs.map { it.averageIntensity!!.toDouble() }
            val ys = sameDayPairs.map { it.compareIntensity!!.toDouble() }
            val meanX = xs.average()
            val meanY = ys.average()
            val num = xs.zip(ys).sumOf { (x, y) -> (x - meanX) * (y - meanY) }
            val denX = sqrt(xs.sumOf { (it - meanX) * (it - meanX) })
            val denY = sqrt(ys.sumOf { (it - meanY) * (it - meanY) })
            if (denX > 1e-6 && denY > 1e-6) {
                (num / (denX * denY)).toFloat().coerceIn(-1f, 1f)
            } else {
                null
            }
        } else {
            null
        }

        val summary = buildString {
            append("Over the last 3 months, ${primary.label} (${primaryPoints.size}d) and ${compare.label} (${comparePoints.size}d) ")
            append("appeared on the same day ${sameDayPairs.size} time(s)")
            if (nearbyOverlap > sameDayPairs.size) {
                append(" and within ±1 day $nearbyOverlap time(s)")
            }
            append(".")
            if (primaryAvg != null && compareAvg != null) {
                append(
                    String.format(
                        Locale.US,
                        " Average intensity: %.1f vs %.1f / 10.",
                        primaryAvg,
                        compareAvg,
                    ),
                )
            }
            if (pearson != null) {
                val relation = when {
                    pearson >= 0.4f -> "Both tended to rise together on shared days (r = ${String.format(Locale.US, "%.2f", pearson)})."
                    pearson <= -0.4f -> "One tended to ease when the other rose on shared days (r = ${String.format(Locale.US, "%.2f", pearson)})."
                    else -> "Shared-day intensities varied independently (r = ${String.format(Locale.US, "%.2f", pearson)})."
                }
                append(" ")
                append(relation)
            }
        }

        return SymptomCorrelationInsight(
            primaryCategory = primary,
            compareCategory = compare,
            primaryLoggedDays = primaryPoints.size,
            compareLoggedDays = comparePoints.size,
            sameDayOverlapCount = sameDayPairs.size,
            nearbyOverlapCount = nearbyOverlap,
            pearsonCorrelation = pearson,
            primaryAverage = primaryAvg,
            compareAverage = compareAvg,
            summaryText = summary,
        )
    }
}
