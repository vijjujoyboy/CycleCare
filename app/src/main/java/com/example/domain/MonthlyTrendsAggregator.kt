package com.example.domain

import com.example.domain.model.DailyFlowLevel
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.DailySymptomCheckInEntity
import com.example.infrastructure.database.PainLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.SymptomLogEntity
import java.util.Locale

data class RecurringSymptomStat(
    val category: SymptomCategory,
    val loggedDays: Int,
    val averageIntensity: Float?,
    val shareOfMax: Float,
)

data class MonthlyMoodSummary(
    val mood: DailyMoodOption,
    val loggedDays: Int,
)

data class MonthlyTrendsDashboardSummary(
    val monthPrefix: String = "",
    val monthLabel: String = "",
    val scopeLabel: String = "",
    val isCurrentMonthScope: Boolean = true,
    val averageCycleLengthDays: Int? = null,
    val typicalCycleLengthFallback: Int? = null,
    val validCyclesCount: Int = 0,
    val minCycleLengthDays: Int? = null,
    val maxCycleLengthDays: Int? = null,
    val averagePeriodDurationDays: Int? = null,
    val loggedSymptomDaysThisMonth: Int = 0,
    val previousMonthSymptomDays: Int = 0,
    val averageDiscomfortThisMonth: Float? = null,
    val totalSymptomEntriesThisMonth: Int = 0,
    val topRecurringSymptoms: List<RecurringSymptomStat> = emptyList(),
    val topMoodThisMonth: MonthlyMoodSummary? = null,
    val hasAnyData: Boolean = false,
)

object MonthlyTrendsAggregator {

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

    private data class DailyCategoryOccurrence(
        val date: String,
        val category: SymptomCategory,
        val intensity: Int?,
    )

    fun aggregate(
        periods: List<PeriodEntryEntity>,
        symptoms: List<SymptomLogEntity>,
        checkIns: List<DailySymptomCheckInEntity>,
        painLogs: List<PainLogEntity>,
        cycleSummary: CycleSummaryMetrics,
        typicalCycleLengthFallback: Int? = null,
        todayIso: String = CycleCalculator.todayIsoLocal(),
    ): MonthlyTrendsDashboardSummary {
        val safeToday = if (CycleCalculator.isValidIsoDate(todayIso)) todayIso else CycleCalculator.todayIsoLocal()
        val year = safeToday.substring(0, 4).toIntOrNull() ?: 2026
        val month = safeToday.substring(5, 7).toIntOrNull() ?: 11
        val currentPrefix = String.format(Locale.US, "%04d-%02d", year, month)
        val monthLabel = "${shortMonthName(month)} $year"

        val (prevYear, prevMonth) = if (month == 1) (year - 1) to 12 else year to (month - 1)
        val prevPrefix = String.format(Locale.US, "%04d-%02d", prevYear, prevMonth)

        val todayEpoch = CycleCalculator.toEpochDay(safeToday) ?: 0L
        val ninetyDaysAgoEpoch = todayEpoch - 89L

        // Merge symptom_logs and daily_symptom_check_ins without double-counting the same
        // (date, SymptomCategory) pair on the same civil day.
        val mergedByDateCategory = LinkedHashMap<Pair<String, SymptomCategory>, Int?>()
        symptoms.forEach { log ->
            if (!CycleCalculator.isValidIsoDate(log.date)) return@forEach
            val category = runCatching { SymptomCategory.valueOf(log.symptomCode) }.getOrNull() ?: return@forEach
            val key = log.date to category
            val existing = mergedByDateCategory[key]
            val candidate = log.severity?.coerceIn(1, 10)
            if (!mergedByDateCategory.containsKey(key) || (existing == null && candidate != null)) {
                mergedByDateCategory[key] = candidate
            }
        }
        checkIns.forEach { checkIn ->
            if (!CycleCalculator.isValidIsoDate(checkIn.date)) return@forEach
            val discomfort = checkIn.discomfortLevel.takeIf { it in 1..10 }
            checkIn.discomfortTagsCsv
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { token ->
                    val category = runCatching { SymptomCategory.valueOf(token) }.getOrNull() ?: return@forEach
                    val key = checkIn.date to category
                    if (!mergedByDateCategory.containsKey(key)) {
                        mergedByDateCategory[key] = discomfort
                    }
                }
        }

        val allOccurrences = mergedByDateCategory.entries.map { (key, intensity) ->
            DailyCategoryOccurrence(date = key.first, category = key.second, intensity = intensity)
        }

        // Distinct symptom-active dates across symptom_logs, check-ins, and pain_logs
        val activeDates = HashSet<String>()
        symptoms.forEach { if (CycleCalculator.isValidIsoDate(it.date)) activeDates += it.date }
        painLogs.forEach { if (CycleCalculator.isValidIsoDate(it.date)) activeDates += it.date }
        checkIns.forEach { checkIn ->
            if (!CycleCalculator.isValidIsoDate(checkIn.date)) return@forEach
            val hasMeaningfulEntry = checkIn.mood != null ||
                checkIn.flowIntensity != DailyFlowLevel.NONE.name ||
                checkIn.discomfortLevel > 0 ||
                checkIn.discomfortTagsCsv.isNotBlank() ||
                !checkIn.notes.isNullOrBlank()
            if (hasMeaningfulEntry) {
                activeDates += checkIn.date
            }
        }

        val thisMonthSymptomDays = activeDates.count { it.startsWith(currentPrefix) }
        val prevMonthSymptomDays = activeDates.count { it.startsWith(prevPrefix) }

        val thisMonthOccurrences = allOccurrences.filter { it.date.startsWith(currentPrefix) }
        val totalEntriesThisMonth = symptoms.count { it.date.startsWith(currentPrefix) } +
            checkIns.count { checkIn ->
                checkIn.date.startsWith(currentPrefix) &&
                    symptoms.none { it.date == checkIn.date }
            }

        // Monthly average discomfort / symptom intensity across this month's logs
        val thisMonthIntensities = mutableListOf<Int>()
        thisMonthOccurrences.mapNotNullTo(thisMonthIntensities) { it.intensity }
        checkIns
            .filter { it.date.startsWith(currentPrefix) && it.discomfortLevel in 1..10 }
            .forEach { checkIn ->
                // Only add checkIn discomfort directly if no symptom occurrence already captured it for that date
                if (thisMonthOccurrences.none { it.date == checkIn.date && it.intensity != null }) {
                    thisMonthIntensities += checkIn.discomfortLevel
                }
            }
        painLogs
            .filter { it.date.startsWith(currentPrefix) && it.intensity in 1..10 }
            .forEach { thisMonthIntensities += it.intensity }

        val averageDiscomfortThisMonth = thisMonthIntensities
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.toFloat()

        // Top recurring symptoms: use current calendar month first; if empty, surface recent 90-day patterns
        val (scopedOccurrences, isCurrentMonthScope, scopeLabel) = if (thisMonthOccurrences.isNotEmpty()) {
            Triple(thisMonthOccurrences, true, monthLabel)
        } else {
            val recent90 = allOccurrences.filter { occ ->
                val ep = CycleCalculator.toEpochDay(occ.date) ?: return@filter false
                ep in ninetyDaysAgoEpoch..todayEpoch
            }
            if (recent90.isNotEmpty()) {
                Triple(recent90, false, "Last 90 days")
            } else {
                Triple(emptyList(), true, monthLabel)
            }
        }

        val grouped = scopedOccurrences.groupBy { it.category }
        val rankedRaw = grouped.entries
            .map { (category, list) ->
                val dayCount = list.map { it.date }.distinct().size
                val avg = list.mapNotNull { it.intensity }.takeIf { it.isNotEmpty() }?.average()?.toFloat()
                Triple(category, dayCount, avg)
            }
            .sortedWith(
                compareByDescending<Triple<SymptomCategory, Int, Float?>> { it.second }
                    .thenByDescending { it.third ?: 0f }
                    .thenBy { it.first.label },
            )
            .take(4)

        val maxDays = rankedRaw.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
        val topRecurring = rankedRaw.map { (cat, days, avg) ->
            RecurringSymptomStat(
                category = cat,
                loggedDays = days,
                averageIntensity = avg,
                shareOfMax = (days.toFloat() / maxDays.toFloat()).coerceIn(0.15f, 1f),
            )
        }

        // Top mood logged in daily check-ins for the current month
        val moodCounts = LinkedHashMap<DailyMoodOption, Int>()
        checkIns
            .filter { it.date.startsWith(currentPrefix) && !it.mood.isNullOrBlank() }
            .forEach { checkIn ->
                val mood = runCatching { DailyMoodOption.valueOf(checkIn.mood!!) }.getOrNull() ?: return@forEach
                moodCounts[mood] = (moodCounts[mood] ?: 0) + 1
            }
        val topMood = moodCounts.entries
            .sortedWith(compareByDescending<Map.Entry<DailyMoodOption, Int>> { it.value }.thenBy { it.key.label })
            .firstOrNull()
            ?.let { MonthlyMoodSummary(mood = it.key, loggedDays = it.value) }

        val hasAnyData = periods.isNotEmpty() ||
            activeDates.isNotEmpty() ||
            topRecurring.isNotEmpty() ||
            cycleSummary.averageCycleLengthDays != null

        return MonthlyTrendsDashboardSummary(
            monthPrefix = currentPrefix,
            monthLabel = monthLabel,
            scopeLabel = scopeLabel,
            isCurrentMonthScope = isCurrentMonthScope,
            averageCycleLengthDays = cycleSummary.averageCycleLengthDays,
            typicalCycleLengthFallback = typicalCycleLengthFallback,
            validCyclesCount = cycleSummary.validCyclesCount,
            minCycleLengthDays = cycleSummary.minCycleLengthDays,
            maxCycleLengthDays = cycleSummary.maxCycleLengthDays,
            averagePeriodDurationDays = cycleSummary.averagePeriodDurationDays,
            loggedSymptomDaysThisMonth = thisMonthSymptomDays,
            previousMonthSymptomDays = prevMonthSymptomDays,
            averageDiscomfortThisMonth = averageDiscomfortThisMonth,
            totalSymptomEntriesThisMonth = totalEntriesThisMonth,
            topRecurringSymptoms = topRecurring,
            topMoodThisMonth = topMood,
            hasAnyData = hasAnyData,
        )
    }
}
