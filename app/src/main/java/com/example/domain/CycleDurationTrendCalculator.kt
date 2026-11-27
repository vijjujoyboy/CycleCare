package com.example.domain

import com.example.domain.model.CycleRegularity
import com.example.infrastructure.database.PeriodEntryEntity
import java.util.Locale
import kotlin.math.roundToInt

data class MonthlyCycleDurationPoint(
    val index: Int,
    val monthKey: String,
    val shortMonthLabel: String,
    val fullMonthLabel: String,
    val cycleLengthDays: Int?,
    val periodDurationDays: Int?,
    val cycleStartDate: String?,
    val isOutlier: Boolean = false,
)

data class MonthlyCycleDurationTrendsModel(
    val points: List<MonthlyCycleDurationPoint> = emptyList(),
    val averageCycleLengthDays: Int? = null,
    val averagePeriodDurationDays: Int? = null,
    val minCycleLengthDays: Int? = null,
    val maxCycleLengthDays: Int? = null,
    val validCyclesCount: Int = 0,
    val latestDeltaFromAverageDays: Int? = null,
    val defaultInspectedIndex: Int? = null,
    val hasCycleLengthData: Boolean = false,
    val hasAnyPeriodData: Boolean = false,
)

object CycleDurationTrendCalculator {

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

    fun buildMonthlyTrends(
        periods: List<PeriodEntryEntity>,
        regularity: CycleRegularity = CycleRegularity.NOT_SURE,
        maxMonths: Int = 6,
    ): MonthlyCycleDurationTrendsModel {
        val validPeriods = periods
            .filter { CycleCalculator.isValidIsoDate(it.startDate) }
            .sortedBy { it.startDate }

        if (validPeriods.isEmpty()) {
            return MonthlyCycleDurationTrendsModel()
        }

        val isVariableProfile = regularity == CycleRegularity.IRREGULAR ||
            regularity == CycleRegularity.PCOS_PCOD
        val maxValidCycleSpan = if (isVariableProfile) 120 else 90

        // Map each monthKey ("YYYY-MM") to its recorded cycle length(s) and period duration(s).
        // Cycle length for transition (prev -> curr) is attributed to curr's start month.
        val cycleLengthsByMonth = linkedMapOf<String, MutableList<Pair<Int, String>>>()
        val periodDurationsByMonth = linkedMapOf<String, MutableList<Pair<Int, String>>>()

        validPeriods.forEachIndexed { idx, entry ->
            val monthKey = entry.startDate.take(7)

            if (!entry.endDate.isNullOrBlank() && CycleCalculator.isValidIsoDate(entry.endDate)) {
                val dur = CycleCalculator.daysBetween(entry.startDate, entry.endDate)?.plus(1)
                if (dur != null && dur in 1..15) {
                    periodDurationsByMonth.getOrPut(monthKey) { mutableListOf() }
                        .add(dur to entry.startDate)
                }
            }

            if (idx > 0) {
                val prev = validPeriods[idx - 1]
                val cycleLen = CycleCalculator.daysBetween(prev.startDate, entry.startDate)
                if (cycleLen != null && cycleLen in 15..maxValidCycleSpan) {
                    cycleLengthsByMonth.getOrPut(monthKey) { mutableListOf() }
                        .add(cycleLen to entry.startDate)
                }
            }
        }

        // Anchor the sliding N-month window at the latest logged period month so historical
        // or completed cycles always remain visible on the chart.
        val latestStart = validPeriods.last().startDate
        val anchorYear = latestStart.substring(0, 4).toIntOrNull() ?: 2026
        val anchorMonth = latestStart.substring(5, 7).toIntOrNull() ?: 11

        val windowMonths = mutableListOf<Pair<Int, Int>>()
        var y = anchorYear
        var m = anchorMonth
        repeat(maxMonths.coerceIn(3, 12)) {
            windowMonths.add(0, y to m)
            if (m == 1) {
                y -= 1
                m = 12
            } else {
                m -= 1
            }
        }

        val allValidCycleLengths = cycleLengthsByMonth.values.flatten().map { it.first }
        val allValidPeriodDurations = periodDurationsByMonth.values.flatten().map { it.first }

        val avgCycle = if (allValidCycleLengths.isNotEmpty()) {
            allValidCycleLengths.average().roundToInt()
        } else {
            null
        }
        val avgPeriod = if (allValidPeriodDurations.isNotEmpty()) {
            allValidPeriodDurations.average().roundToInt()
        } else {
            null
        }

        val points = windowMonths.mapIndexed { index, (yr, mo) ->
            val key = String.format(Locale.US, "%04d-%02d", yr, mo)
            val shortLabel = shortMonthName(mo)
            val fullLabel = "$shortLabel $yr"

            val cycleEntries = cycleLengthsByMonth[key].orEmpty()
            val periodEntries = periodDurationsByMonth[key].orEmpty()

            val cycleLength = if (cycleEntries.isNotEmpty()) {
                cycleEntries.map { it.first }.average().roundToInt()
            } else {
                null
            }
            val periodDuration = if (periodEntries.isNotEmpty()) {
                periodEntries.map { it.first }.average().roundToInt()
            } else {
                null
            }
            val startIso = cycleEntries.lastOrNull()?.second
                ?: periodEntries.lastOrNull()?.second
                ?: validPeriods.lastOrNull { it.startDate.startsWith(key) }?.startDate

            val isOutlier = cycleLength != null && (cycleLength < 21 || cycleLength > 38)

            MonthlyCycleDurationPoint(
                index = index,
                monthKey = key,
                shortMonthLabel = shortLabel,
                fullMonthLabel = fullLabel,
                cycleLengthDays = cycleLength,
                periodDurationDays = periodDuration,
                cycleStartDate = startIso,
                isOutlier = isOutlier,
            )
        }

        val latestCyclePoint = points.lastOrNull { it.cycleLengthDays != null }
        val defaultIdx = latestCyclePoint?.index
            ?: points.lastOrNull { it.periodDurationDays != null }?.index

        val deltaFromAvg = if (latestCyclePoint?.cycleLengthDays != null && avgCycle != null) {
            latestCyclePoint.cycleLengthDays - avgCycle
        } else {
            null
        }

        return MonthlyCycleDurationTrendsModel(
            points = points,
            averageCycleLengthDays = avgCycle,
            averagePeriodDurationDays = avgPeriod,
            minCycleLengthDays = allValidCycleLengths.minOrNull(),
            maxCycleLengthDays = allValidCycleLengths.maxOrNull(),
            validCyclesCount = allValidCycleLengths.size,
            latestDeltaFromAverageDays = deltaFromAvg,
            defaultInspectedIndex = defaultIdx,
            hasCycleLengthData = allValidCycleLengths.isNotEmpty(),
            hasAnyPeriodData = validPeriods.isNotEmpty(),
        )
    }
}
