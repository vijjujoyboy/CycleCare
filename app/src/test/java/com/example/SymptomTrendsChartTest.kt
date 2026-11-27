package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.domain.SymptomTrendCalculator
import com.example.domain.model.SymptomCategory
import com.example.features.insights.SymptomTrendsChartCard
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.SymptomLogEntity
import com.example.ui.theme.CycleCareTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SymptomTrendsChartTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `builds 3 month symptom trends across year rollover with cycle alignment`() {
        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2025-12-10", endDate = "2025-12-14", status = "completed"),
            PeriodEntryEntity(id = "p2", startDate = "2026-01-08", endDate = "2026-01-12", status = "completed"),
        )
        val symptoms = listOf(
            SymptomLogEntity(id = "s1", date = "2025-11-20", symptomCode = SymptomCategory.FATIGUE.name, severity = 4),
            SymptomLogEntity(id = "s2", date = "2025-12-10", symptomCode = SymptomCategory.CRAMPS.name, severity = 8),
            SymptomLogEntity(id = "s3", date = "2026-01-06", symptomCode = SymptomCategory.MOOD.name, severity = 6),
        )

        val allModel = SymptomTrendCalculator.buildThreeMonthTrends(
            periods = periods,
            symptoms = symptoms,
            todayIso = "2026-01-18",
            selectedCategory = null,
        )

        assertEquals(listOf("Nov", "Dec", "Jan"), allModel.months.map { it.shortLabel })
        assertEquals(30 + 31 + 18, allModel.points.size)
        assertEquals(3, allModel.loggedSymptomDays)
        assertEquals(1, allModel.periodWindowSymptomDays)
        assertEquals(1, allModel.prePeriodSymptomDays)

        val crampsOnly = SymptomTrendCalculator.buildThreeMonthTrends(
            periods = periods,
            symptoms = symptoms,
            todayIso = "2026-01-18",
            selectedCategory = SymptomCategory.CRAMPS,
        )
        assertEquals(1, crampsOnly.loggedSymptomDays)
        assertEquals(1, crampsOnly.periodWindowSymptomDays)
        assertEquals(0, crampsOnly.prePeriodSymptomDays)
        assertEquals(3, crampsOnly.availableCategories.size)
    }

    @Test
    fun `renders 3 month chart canvas and filters by symptom category`() {
        val periods = listOf(
            PeriodEntryEntity(id = "sep", startDate = "2026-09-15", endDate = "2026-09-19", status = "completed"),
            PeriodEntryEntity(id = "oct", startDate = "2026-10-13", endDate = "2026-10-17", status = "completed"),
            PeriodEntryEntity(id = "nov", startDate = "2026-11-10", endDate = "2026-11-14", status = "completed"),
        )
        val symptoms = listOf(
            SymptomLogEntity(id = "1", date = "2026-09-15", symptomCode = SymptomCategory.CRAMPS.name, severity = 7),
            SymptomLogEntity(id = "2", date = "2026-10-11", symptomCode = SymptomCategory.FATIGUE.name, severity = 5),
            SymptomLogEntity(id = "3", date = "2026-10-13", symptomCode = SymptomCategory.CRAMPS.name, severity = 8),
            SymptomLogEntity(id = "4", date = "2026-11-12", symptomCode = SymptomCategory.MOOD.name, severity = 6),
        )

        composeRule.setContent {
            var selectedCategory by remember { mutableStateOf<SymptomCategory?>(null) }
            val trends = SymptomTrendCalculator.buildThreeMonthTrends(
                periods = periods,
                symptoms = symptoms,
                todayIso = "2026-11-21",
                selectedCategory = selectedCategory,
            )
            CycleCareTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    SymptomTrendsChartCard(
                        trends = trends,
                        onSelectCategory = { selectedCategory = it },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("symptom_trends_card").assertIsDisplayed()
        composeRule.onNodeWithTag("symptom_trends_days_badge")
            .assertTextContains("4 symptom days", substring = true)
        composeRule.onNodeWithTag("symptom_trends_chart_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("trend_month_label_sep").performScrollTo().assertTextContains("Sep (1d)", substring = true)
        composeRule.onNodeWithTag("trend_month_label_oct").performScrollTo().assertTextContains("Oct (2d)", substring = true)
        composeRule.onNodeWithTag("trend_month_label_nov").performScrollTo().assertTextContains("Nov (1d)", substring = true)
        composeRule.onNodeWithTag("trend_inspected_callout").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("trend_period_overlap_badge")
            .performScrollTo()
            .assertTextContains("During period: 3 d", substring = true)
        composeRule.onNodeWithTag("trend_pre_period_overlap_badge")
            .performScrollTo()
            .assertTextContains("1–5d pre-period: 1 d", substring = true)

        // Filter to Cramps only (2 days)
        composeRule.onNodeWithTag("symptom_trends_days_badge").performScrollTo()
        composeRule.onNodeWithTag("trend_filter_cramps").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("symptom_trends_days_badge")
            .performScrollTo()
            .assertTextContains("2 symptom days", substring = true)

        // Reset to All
        composeRule.onNodeWithTag("trend_filter_all").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("symptom_trends_days_badge")
            .performScrollTo()
            .assertTextContains("4 symptom days", substring = true)
    }

    @Test
    fun `renders empty state with quick log action when no symptoms exist`() {
        var ctaTapped = false
        val emptyTrends = SymptomTrendCalculator.buildThreeMonthTrends(
            periods = emptyList(),
            symptoms = emptyList(),
            todayIso = "2026-11-21",
        )

        composeRule.setContent {
            CycleCareTheme {
                SymptomTrendsChartCard(
                    trends = emptyTrends,
                    onSelectCategory = {},
                    onLogSymptomsClick = { ctaTapped = true },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("symptom_trends_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("symptom_trends_empty_cta").performClick()
        assertTrue(ctaTapped)
    }

    @Test
    fun `overlay comparison computes correlation between cramps and mood across 3 months`() {
        val periods = listOf(
            PeriodEntryEntity(id = "oct", startDate = "2026-10-14", endDate = "2026-10-18", status = "completed"),
            PeriodEntryEntity(id = "nov", startDate = "2026-11-11", endDate = "2026-11-15", status = "completed"),
        )
        val symptoms = listOf(
            // Shared days where Cramps and Mood rise together
            SymptomLogEntity(id = "c1", date = "2026-10-13", symptomCode = SymptomCategory.CRAMPS.name, severity = 4),
            SymptomLogEntity(id = "m1", date = "2026-10-13", symptomCode = SymptomCategory.MOOD.name, severity = 5),
            SymptomLogEntity(id = "c2", date = "2026-10-14", symptomCode = SymptomCategory.CRAMPS.name, severity = 8),
            SymptomLogEntity(id = "m2", date = "2026-10-14", symptomCode = SymptomCategory.MOOD.name, severity = 8),
            SymptomLogEntity(id = "c3", date = "2026-11-11", symptomCode = SymptomCategory.CRAMPS.name, severity = 9),
            SymptomLogEntity(id = "m3", date = "2026-11-11", symptomCode = SymptomCategory.MOOD.name, severity = 9),
            // Nearby day (within +/- 1 day)
            SymptomLogEntity(id = "c4", date = "2026-11-12", symptomCode = SymptomCategory.CRAMPS.name, severity = 6),
            SymptomLogEntity(id = "m4", date = "2026-11-13", symptomCode = SymptomCategory.MOOD.name, severity = 4),
        )

        val compared = SymptomTrendCalculator.buildThreeMonthTrends(
            periods = periods,
            symptoms = symptoms,
            todayIso = "2026-11-21",
            selectedCategory = SymptomCategory.CRAMPS,
            compareCategory = SymptomCategory.MOOD,
        )

        assertEquals(SymptomCategory.CRAMPS, compared.selectedCategory)
        assertEquals(SymptomCategory.MOOD, compared.compareCategory)
        val insight = compared.correlationInsight
        org.junit.Assert.assertNotNull(insight)
        assertEquals(3, insight!!.sameDayOverlapCount)
        assertEquals(4, insight.nearbyOverlapCount)
        assertTrue((insight.pearsonCorrelation ?: 0f) > 0.8f)
        assertTrue(insight.summaryText.contains("Cramps"))
        assertTrue(insight.summaryText.contains("Mood"))
        assertTrue(insight.summaryText.contains("same day 3 time(s)"))
    }

    @Test
    fun `overlay comparison UI preset toggles dual curve legend callout and correlation card`() {
        val periods = listOf(
            PeriodEntryEntity(id = "oct", startDate = "2026-10-14", endDate = "2026-10-18", status = "completed"),
            PeriodEntryEntity(id = "nov", startDate = "2026-11-11", endDate = "2026-11-15", status = "completed"),
        )
        val symptoms = listOf(
            SymptomLogEntity(id = "c1", date = "2026-10-14", symptomCode = SymptomCategory.CRAMPS.name, severity = 7),
            SymptomLogEntity(id = "m1", date = "2026-10-14", symptomCode = SymptomCategory.MOOD.name, severity = 6),
            SymptomLogEntity(id = "c2", date = "2026-11-11", symptomCode = SymptomCategory.CRAMPS.name, severity = 9),
            SymptomLogEntity(id = "m2", date = "2026-11-11", symptomCode = SymptomCategory.MOOD.name, severity = 8),
        )

        composeRule.setContent {
            var primary by remember { mutableStateOf<SymptomCategory?>(null) }
            var compare by remember { mutableStateOf<SymptomCategory?>(null) }
            val trends = SymptomTrendCalculator.buildThreeMonthTrends(
                periods = periods,
                symptoms = symptoms,
                todayIso = "2026-11-21",
                selectedCategory = primary,
                compareCategory = compare,
            )
            CycleCareTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    SymptomTrendsChartCard(
                        trends = trends,
                        onSelectCategory = { cat ->
                            primary = cat
                            if (cat == null || compare == cat) compare = null
                        },
                        onSelectCompareCategory = { cmp ->
                            if (cmp != null && primary == null) {
                                primary = if (cmp == SymptomCategory.CRAMPS) SymptomCategory.MOOD else SymptomCategory.CRAMPS
                            }
                            compare = cmp
                        },
                        onSelectComparisonPair = { p, c ->
                            primary = p
                            compare = c
                        },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("trend_compare_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("trend_compare_preset_cramps_mood")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("trend_legend_primary").performScrollTo().assertTextContains("Cramps", substring = true)
        composeRule.onNodeWithTag("trend_legend_compare").performScrollTo().assertTextContains("Mood", substring = true)
        composeRule.onNodeWithTag("trend_inspected_callout")
            .performScrollTo()
            .assertTextContains("Cramps: 9.0 / 10", substring = true)
            .assertTextContains("Mood changes: 8.0 / 10", substring = true)
        composeRule.onNodeWithTag("trend_correlation_card")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Cramps", substring = true)
            .assertTextContains("Mood", substring = true)

        // Turning overlay off removes correlation card
        composeRule.onNodeWithTag("trend_compare_section").performScrollTo()
        composeRule.onNodeWithTag("trend_compare_none").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("trend_correlation_card").assertDoesNotExist()
    }
}
