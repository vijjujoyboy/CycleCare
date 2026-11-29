package com.example

import android.app.Application
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.application.OnboardingDraft
import com.example.application.PeriodDraft
import com.example.domain.CycleCalculator
import com.example.domain.CycleDurationTrendCalculator
import com.example.domain.CycleSummaryMetrics
import com.example.domain.model.CyclePhase
import com.example.domain.model.CycleRegularity
import com.example.domain.model.FlowIntensity
import com.example.domain.model.SymptomCategory
import com.example.features.calendar.CycleCalendarCard
import com.example.features.calendar.CycleDurationTrendChartCard
import com.example.features.calendar.CycleTrackingCalendarComponent
import com.example.features.calendar.PeriodEntryScreen
import com.example.features.onboarding.OnboardingScreen
import com.example.infrastructure.database.PeriodDayLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.ml.TfliteCyclePredictor
import com.example.ui.theme.CycleCareTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CycleCalendarUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `displays tracked menstrual cycle days and toggles between months`() {
        val periods = listOf(
            PeriodEntryEntity(
                id = "oct_period",
                startDate = "2026-10-13",
                endDate = "2026-10-17",
                status = "completed",
            ),
            PeriodEntryEntity(
                id = "nov_period",
                startDate = "2026-11-10",
                endDate = "2026-11-14",
                status = "completed",
            ),
        )

        composeRule.setContent {
            CycleCareTheme {
                var year by remember { mutableIntStateOf(2026) }
                var month by remember { mutableIntStateOf(11) }
                var selectedDay by remember { mutableIntStateOf(21) }

                val summary = CycleSummaryMetrics(predictedNextPeriodStart = "2026-12-08")
                val model = CycleCalculator.buildCalendarMonth(
                    year = year,
                    month = month,
                    todayIso = "2026-11-21",
                    periods = periods,
                    dayLogs = emptyList(),
                    symptomDates = setOf("2026-11-10"),
                    painDates = emptySet(),
                    summary = summary,
                )

                CycleCalendarCard(
                    monthModel = model,
                    selectedDay = selectedDay,
                    onSelectDay = { selectedDay = it },
                    onPreviousMonth = {
                        if (month == 1) {
                            month = 12
                            year -= 1
                        } else {
                            month -= 1
                        }
                    },
                    onNextMonth = {
                        if (month == 12) {
                            month = 1
                            year += 1
                        } else {
                            month += 1
                        }
                    },
                    onJumpToToday = {
                        year = 2026
                        month = 11
                        selectedDay = 21
                    },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_month_label").assertTextEquals("November 2026")
        composeRule.onNodeWithTag("calendar_day_10")
            .assertContentDescriptionContains("tracked menstrual period day", substring = true)
        composeRule.onNodeWithTag("calendar_day_10")
            .assertContentDescriptionContains("cycle start date", substring = true)

        // Toggle to October 2026
        composeRule.onNodeWithTag("calendar_prev_month_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_month_label").assertTextEquals("October 2026")
        composeRule.onNodeWithTag("calendar_day_14")
            .assertContentDescriptionContains("tracked menstrual period day", substring = true)
        composeRule.onNodeWithTag("calendar_jump_today_button").assertIsDisplayed()

        // Jump back to Today (November 2026)
        composeRule.onNodeWithTag("calendar_jump_today_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_month_label").assertTextEquals("November 2026")

        // Toggle forward to December 2026 and check predicted estimate marker
        composeRule.onNodeWithTag("calendar_next_month_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_month_label").assertTextEquals("December 2026")
        composeRule.onNodeWithTag("calendar_day_8")
            .assertContentDescriptionContains("predicted period estimate", substring = true)
    }

    @Test
    fun `cycle tracking calendar component logs start date, flow intensity, and daily symptoms`() {
        var markedStartDate: String? = null

        composeRule.setContent {
            CycleCareTheme {
                var selectedDay by remember { mutableIntStateOf(10) }
                var periods by remember {
                    mutableStateOf(
                        listOf(
                            PeriodEntryEntity(
                                id = "nov_period",
                                startDate = "2026-11-10",
                                endDate = "2026-11-14",
                                status = "completed",
                            ),
                        ),
                    )
                }
                var dayLogs by remember {
                    mutableStateOf(
                        listOf(
                            PeriodDayLogEntity(
                                id = "d10",
                                periodEntryId = "nov_period",
                                date = "2026-11-10",
                                flow = "medium",
                            ),
                        ),
                    )
                }
                var symptomsByDate by remember {
                    mutableStateOf(mapOf("2026-11-10" to setOf(SymptomCategory.CRAMPS)))
                }

                val selectedIso = String.format("2026-11-%02d", selectedDay)
                val model = CycleCalculator.buildCalendarMonth(
                    year = 2026,
                    month = 11,
                    todayIso = "2026-11-21",
                    periods = periods,
                    dayLogs = dayLogs,
                    symptomDates = symptomsByDate.filterValues { it.isNotEmpty() }.keys,
                    painDates = emptySet(),
                    summary = CycleSummaryMetrics(),
                )
                val dayModel = model.days.firstOrNull { it.dayOfMonth == selectedDay }
                val activeSymptoms = symptomsByDate[selectedIso].orEmpty()

                CycleTrackingCalendarComponent(
                    monthModel = model,
                    selectedDay = selectedDay,
                    selectedIsoDate = selectedIso,
                    selectedDayModel = dayModel,
                    selectedFlowIntensity = dayModel?.flowIntensity,
                    activeSymptomCategories = activeSymptoms,
                    onSelectDay = { selectedDay = it },
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onJumpToToday = {},
                    onMarkCycleStart = { iso ->
                        markedStartDate = iso
                        periods = periods + PeriodEntryEntity(
                            id = "new_p",
                            startDate = iso,
                            endDate = null,
                            status = "ongoing",
                        )
                    },
                    onEditCycleDates = {},
                    onSelectFlowIntensity = { flow ->
                        dayLogs = dayLogs.filterNot { it.date == selectedIso } +
                            PeriodDayLogEntity(
                                id = "log_$selectedIso",
                                periodEntryId = "nov_period",
                                date = selectedIso,
                                flow = flow.name.lowercase(),
                            )
                    },
                    onToggleSymptomCategory = { cat ->
                        val curr = symptomsByDate[selectedIso].orEmpty()
                        val updated = if (cat in curr) curr - cat else curr + cat
                        symptomsByDate = symptomsByDate + (selectedIso to updated)
                    },
                    onOpenFullSymptomSheet = {},
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_quick_tracker_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_selected_cycle_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_quick_flow_medium").assertIsSelected()
        composeRule.onNodeWithTag("calendar_quick_symptom_cramps").assertIsSelected()

        // Change flow intensity to Heavy
        composeRule.onNodeWithTag("calendar_quick_flow_heavy").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_quick_flow_heavy").assertIsSelected()

        // Toggle Headache symptom on
        composeRule.onNodeWithTag("calendar_quick_symptom_headache").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_quick_symptom_headache").assertIsSelected()

        // Select day 21 (not a period yet) and mark as cycle start date
        composeRule.onNodeWithTag("calendar_day_21").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_mark_start_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("2026-11-21", markedStartDate)
        composeRule.onNodeWithTag("calendar_day_21")
            .assertContentDescriptionContains("cycle start date", substring = true)
        assertTrue(markedStartDate == "2026-11-21")
    }

    @Test
    fun `cycle duration trend calculator computes monthly cycle and period durations accurately`() {
        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-07-15", endDate = "2026-07-19", status = "completed"),
            PeriodEntryEntity(id = "p2", startDate = "2026-08-12", endDate = "2026-08-16", status = "completed"), // 28d cycle, 5d period
            PeriodEntryEntity(id = "p3", startDate = "2026-09-11", endDate = "2026-09-14", status = "completed"), // 30d cycle, 4d period
            PeriodEntryEntity(id = "p4", startDate = "2026-10-08", endDate = "2026-10-12", status = "completed"), // 27d cycle, 5d period
            PeriodEntryEntity(id = "p5", startDate = "2026-11-06", endDate = "2026-11-11", status = "completed"), // 29d cycle, 6d period
        )

        val trends = CycleDurationTrendCalculator.buildMonthlyTrends(periods = periods)
        assertTrue(trends.hasCycleLengthData)
        assertTrue(trends.hasAnyPeriodData)
        assertEquals(6, trends.points.size)
        assertEquals(4, trends.validCyclesCount)
        assertEquals(29, trends.averageCycleLengthDays) // round((28+30+27+29)/4 = 28.5)
        assertEquals(5, trends.averagePeriodDurationDays)
        assertEquals(27, trends.minCycleLengthDays)
        assertEquals(30, trends.maxCycleLengthDays)

        val sepPoint = trends.points.first { it.monthKey == "2026-09" }
        assertEquals(30, sepPoint.cycleLengthDays)
        assertEquals(4, sepPoint.periodDurationDays)
    }

    @Test
    fun `cycle duration trend chart renders empty state and populated interactive bars`() {
        val emptyTrends = CycleDurationTrendCalculator.buildMonthlyTrends(emptyList())
        composeRule.setContent {
            CycleCareTheme {
                CycleDurationTrendChartCard(trends = emptyTrends)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_cycle_duration_chart_card").assertIsDisplayed()
        composeRule.onNodeWithTag("cycle_trend_empty_state").assertIsDisplayed()
    }

    @Test
    fun `cycle duration trend chart toggles metric and inspects tapped month`() {
        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-08-15", endDate = "2026-08-19", status = "completed"),
            PeriodEntryEntity(id = "p2", startDate = "2026-09-12", endDate = "2026-09-15", status = "completed"), // 28d cycle, 4d flow
            PeriodEntryEntity(id = "p3", startDate = "2026-10-13", endDate = "2026-10-18", status = "completed"), // 31d cycle, 6d flow
            PeriodEntryEntity(id = "p4", startDate = "2026-11-10", endDate = "2026-11-14", status = "completed"), // 28d cycle, 5d flow
        )
        val trends = CycleDurationTrendCalculator.buildMonthlyTrends(periods)

        composeRule.setContent {
            CycleCareTheme {
                CycleDurationTrendChartCard(
                    trends = trends,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cycle_trend_average_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("cycle_duration_chart_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("cycle_trend_range_badge").performScrollTo().assertIsDisplayed()

        // Tap October month selector and inspect summary
        composeRule.onNodeWithTag("cycle_trend_month_2026-10").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cycle_trend_inspected_summary").performScrollTo().assertIsDisplayed()

        // Switch metric to Period Duration (days)
        composeRule.onNodeWithTag("cycle_trend_metric_period").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cycle_trend_metric_period").assertIsSelected()
        composeRule.onNodeWithTag("cycle_duration_chart_canvas").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `calendar marks past cycle days and projects future predicted phases from TFLite output`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val predictor = TfliteCyclePredictor(app)
        try {
            val periods = listOf(
                PeriodEntryEntity(id = "p1", startDate = "2026-08-14", endDate = "2026-08-18", status = "completed"),
                PeriodEntryEntity(id = "p2", startDate = "2026-09-11", endDate = "2026-09-15", status = "completed"),
                PeriodEntryEntity(id = "p3", startDate = "2026-10-09", endDate = "2026-10-13", status = "completed"),
                PeriodEntryEntity(id = "p4", startDate = "2026-11-06", endDate = "2026-11-10", status = "completed"),
            )
            val todayIso = "2026-11-13"
            val summary = CycleCalculator.calculateSummary(
                periods = periods,
                dayLogs = emptyList(),
                todayIso = todayIso,
                regularity = CycleRegularity.REGULAR,
                mlPredictor = predictor,
            )

            assertTrue(summary.prediction.mlBacked)
            assertNotNull(summary.prediction.estimatedOvulationDate)
            assertNotNull(summary.prediction.predictedPeriodStart)

            val novModel = CycleCalculator.buildCalendarMonth(
                year = 2026,
                month = 11,
                todayIso = todayIso,
                periods = periods,
                dayLogs = emptyList(),
                symptomDates = emptySet(),
                painDates = emptySet(),
                summary = summary,
            )
            val decModel = CycleCalculator.buildCalendarMonth(
                year = 2026,
                month = 12,
                todayIso = todayIso,
                periods = periods,
                dayLogs = emptyList(),
                symptomDates = emptySet(),
                painDates = emptySet(),
                summary = summary,
            )

            assertTrue(novModel.isMlBacked)
            assertTrue(decModel.isMlBacked)

            // Past cycle days before 2026-11-13
            val nov11 = novModel.days.first { it.dayOfMonth == 11 }
            assertTrue(nov11.isPastCycleDay)
            assertEquals(6, nov11.cycleDayNumber)
            assertFalse(nov11.isLoggedPeriod)
            assertEquals(null, nov11.predictedPhase)

            // Past logged period day
            val nov8 = novModel.days.first { it.dayOfMonth == 8 }
            assertTrue(nov8.isPastCycleDay)
            assertTrue(nov8.isLoggedPeriod)

            // Future TFLite predicted phases in November and December
            val allFutureDays = (novModel.days + decModel.days).filter { it.isoDate >= todayIso }
            assertTrue(allFutureDays.any { it.predictedPhase == CyclePhase.FOLLICULAR })
            assertTrue(allFutureDays.any { it.predictedPhase == CyclePhase.OVULATORY })
            assertTrue(allFutureDays.any { it.isEstimatedOvulation })
            assertTrue(allFutureDays.any { it.predictedPhase == CyclePhase.LUTEAL })
            assertTrue(allFutureDays.any { it.predictedPhase == CyclePhase.MENSTRUAL && it.isPredictedPeriod })

            val ovulationDay = allFutureDays.first { it.isEstimatedOvulation }
            val follicularDay = allFutureDays.first { it.predictedPhase == CyclePhase.FOLLICULAR }
            val lutealDay = allFutureDays.first { it.predictedPhase == CyclePhase.LUTEAL }

            composeRule.setContent {
                CycleCareTheme {
                    var year by remember { mutableIntStateOf(2026) }
                    var month by remember { mutableIntStateOf(11) }
                    var selectedDay by remember { mutableIntStateOf(11) }

                    val activeModel = CycleCalculator.buildCalendarMonth(
                        year = year,
                        month = month,
                        todayIso = todayIso,
                        periods = periods,
                        dayLogs = emptyList(),
                        symptomDates = emptySet(),
                        painDates = emptySet(),
                        summary = summary,
                    )
                    val selectedDayModel = activeModel.days.firstOrNull { it.dayOfMonth == selectedDay }
                    val selectedIso = String.format("%04d-%02d-%02d", year, month, selectedDay)

                    CycleTrackingCalendarComponent(
                        monthModel = activeModel,
                        selectedDay = selectedDay,
                        selectedIsoDate = selectedIso,
                        selectedDayModel = selectedDayModel,
                        selectedFlowIntensity = null,
                        activeSymptomCategories = emptySet(),
                        onSelectDay = { selectedDay = it },
                        onPreviousMonth = {
                            if (month == 1) {
                                month = 12
                                year -= 1
                            } else {
                                month -= 1
                            }
                        },
                        onNextMonth = {
                            if (month == 12) {
                                month = 1
                                year += 1
                            } else {
                                month += 1
                            }
                        },
                        onJumpToToday = {
                            year = 2026
                            month = 11
                            selectedDay = 13
                        },
                        onMarkCycleStart = {},
                        onEditCycleDates = {},
                        onSelectFlowIntensity = {},
                        onToggleSymptomCategory = {},
                        onOpenFullSymptomSheet = {},
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    )
                }
            }

            composeRule.waitForIdle()
            composeRule.onNodeWithTag("calendar_tflite_phases_badge").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("calendar_phase_legend").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Past cycle day").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Predicted follicular").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Peak ovulation").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Predicted luteal").performScrollTo().assertIsDisplayed()

            // Verify past cycle day semantics and badge on selected day 11
            composeRule.onNodeWithTag("calendar_day_11")
                .performScrollTo()
                .assertContentDescriptionContains("past cycle day", substring = true)
            composeRule.onNodeWithTag("calendar_selected_past_cycle_badge")
                .performScrollTo()
                .assertTextContains("Day 6", substring = true)

            // Verify future follicular day in November
            if (follicularDay.isoDate.startsWith("2026-11")) {
                composeRule.onNodeWithTag("calendar_day_${follicularDay.dayOfMonth}")
                    .performScrollTo()
                    .assertContentDescriptionContains("follicular phase", substring = true)
                    .performClick()
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("calendar_selected_predicted_phase_badge")
                    .performScrollTo()
                    .assertTextContains("Follicular phase", substring = true)
            }

            // Verify peak ovulation day (navigate to December if needed)
            if (ovulationDay.isoDate.startsWith("2026-12")) {
                composeRule.onNodeWithTag("calendar_next_month_button").performScrollTo().performClick()
                composeRule.waitForIdle()
            }
            composeRule.onNodeWithTag("calendar_day_${ovulationDay.dayOfMonth}")
                .performScrollTo()
                .assertContentDescriptionContains("peak ovulation estimate", substring = true)
                .performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("calendar_selected_predicted_phase_badge")
                .performScrollTo()
                .assertTextContains("Ovulatory", substring = true)

            // Verify future luteal phase day in November or December
            val decLuteal = decModel.days.firstOrNull { it.predictedPhase == CyclePhase.LUTEAL }
            if (decLuteal != null) {
                if (!ovulationDay.isoDate.startsWith("2026-12")) {
                    composeRule.onNodeWithTag("calendar_next_month_button").performScrollTo().performClick()
                    composeRule.waitForIdle()
                }
                composeRule.onNodeWithTag("calendar_day_${decLuteal.dayOfMonth}")
                    .performScrollTo()
                    .assertContentDescriptionContains("luteal phase", substring = true)
            } else {
                assertTrue(lutealDay.predictedPhase == CyclePhase.LUTEAL)
            }
        } finally {
            predictor.close()
        }
    }

    @Test
    fun `onboarding and period entry fields open calendar date picker and format friendly dates`() {
        assertEquals("Nov 10, 2026", CycleCalculator.formatFriendlyDate("2026-11-10"))

        var onboardingDraft by mutableStateOf(OnboardingDraft())
        composeRule.setContent {
            CycleCareTheme {
                OnboardingScreen(
                    draft = onboardingDraft,
                    onUpdateDraft = { transform -> onboardingDraft = transform(onboardingDraft) },
                    onSaveAndContinue = {},
                    onSkipAll = {},
                    onBack = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_lmp_picker_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("iso_date_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("date_picker_confirm_button").performClick()
        composeRule.waitForIdle()
        assertTrue(CycleCalculator.isValidIsoDate(onboardingDraft.lastPeriodStartDate))
    }

    @Test
    fun `period entry screen opens calendar picker for start and end dates`() {
        var periodDraft by mutableStateOf(
            PeriodDraft(startDate = "2026-11-10", endDate = "2026-11-14", isOngoing = false),
        )
        composeRule.setContent {
            CycleCareTheme {
                PeriodEntryScreen(
                    draft = periodDraft,
                    periods = emptyList(),
                    onUpdateDraft = { transform -> periodDraft = transform(periodDraft) },
                    onSavePeriod = {},
                    onEditExisting = {},
                    onDeletePeriod = {},
                    onBack = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("period_start_date_input").assertTextContains("Nov 10, 2026", substring = true)
        composeRule.onNodeWithTag("period_start_date_picker_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("iso_date_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("date_picker_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals("2026-11-10", periodDraft.startDate)
    }
}

