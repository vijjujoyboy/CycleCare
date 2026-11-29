package com.example.features.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.domain.CalendarDayModel
import com.example.domain.CalendarMonthModel
import com.example.domain.CycleCalculator
import com.example.domain.CycleSummaryMetrics
import com.example.domain.model.FlowIntensity
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.ui.theme.CycleCareTheme

/**
 * Adaptive Material 3 calendar-based cycle tracking component combining the monthly grid
 * with a selected-date tracker for cycle start dates, flow intensity, and daily symptoms.
 */
@Composable
fun CycleTrackingCalendarComponent(
    monthModel: CalendarMonthModel,
    selectedDay: Int,
    selectedIsoDate: String,
    selectedDayModel: CalendarDayModel?,
    selectedFlowIntensity: FlowIntensity?,
    activeSymptomCategories: Set<SymptomCategory>,
    onSelectDay: (Int) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onMarkCycleStart: (String) -> Unit,
    onEditCycleDates: (String) -> Unit,
    onSelectFlowIntensity: (FlowIntensity) -> Unit,
    onToggleSymptomCategory: (SymptomCategory) -> Unit,
    onOpenFullSymptomSheet: (String) -> Unit,
    errorMessage: String? = null,
    selectedDaySummaryContent: (@Composable () -> Unit)? = null,
    onOpenDateDetails: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isExpanded = maxWidth >= 840.dp
        if (isExpanded) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                CycleCalendarCard(
                    monthModel = monthModel,
                    selectedDay = selectedDay,
                    onSelectDay = onSelectDay,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToToday = onJumpToToday,
                    modifier = Modifier.weight(1.1f),
                )
                SelectedDayQuickTrackerCard(
                    selectedIsoDate = selectedIsoDate,
                    selectedDayModel = selectedDayModel,
                    selectedFlowIntensity = selectedFlowIntensity,
                    activeSymptomCategories = activeSymptomCategories,
                    onMarkCycleStart = onMarkCycleStart,
                    onEditCycleDates = onEditCycleDates,
                    onSelectFlowIntensity = onSelectFlowIntensity,
                    onToggleSymptomCategory = onToggleSymptomCategory,
                    onOpenFullSymptomSheet = onOpenFullSymptomSheet,
                    errorMessage = errorMessage,
                    selectedDaySummaryContent = selectedDaySummaryContent,
                    onOpenDateDetails = onOpenDateDetails,
                    modifier = Modifier.weight(0.9f),
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CycleCalendarCard(
                    monthModel = monthModel,
                    selectedDay = selectedDay,
                    onSelectDay = onSelectDay,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToToday = onJumpToToday,
                )
                SelectedDayQuickTrackerCard(
                    selectedIsoDate = selectedIsoDate,
                    selectedDayModel = selectedDayModel,
                    selectedFlowIntensity = selectedFlowIntensity,
                    activeSymptomCategories = activeSymptomCategories,
                    onMarkCycleStart = onMarkCycleStart,
                    onEditCycleDates = onEditCycleDates,
                    onSelectFlowIntensity = onSelectFlowIntensity,
                    onToggleSymptomCategory = onToggleSymptomCategory,
                    onOpenFullSymptomSheet = onOpenFullSymptomSheet,
                    errorMessage = errorMessage,
                    selectedDaySummaryContent = selectedDaySummaryContent,
                    onOpenDateDetails = onOpenDateDetails,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CycleCalendarCardPreview() {
    CycleCareTheme {
        val samplePeriods = listOf(
            PeriodEntryEntity(
                id = "p1",
                startDate = "2026-11-10",
                endDate = "2026-11-14",
                status = "completed",
            ),
        )
        val model = CycleCalculator.buildCalendarMonth(
            year = 2026,
            month = 11,
            todayIso = "2026-11-21",
            periods = samplePeriods,
            dayLogs = emptyList(),
            symptomDates = setOf("2026-11-10", "2026-11-18"),
            painDates = emptySet(),
            summary = CycleSummaryMetrics(predictedNextPeriodStart = "2026-12-08"),
        )
        CycleCalendarCard(
            monthModel = model,
            selectedDay = 12,
            onSelectDay = {},
            onPreviousMonth = {},
            onNextMonth = {},
            onJumpToToday = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
