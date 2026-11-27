package com.example

import android.app.Application
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareViewModel
import com.example.domain.CycleCalculator
import com.example.domain.MonthlyTrendsAggregator
import com.example.domain.model.DailyFlowLevel
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.FlowIntensity
import com.example.domain.model.SymptomCategory
import com.example.features.home.HomeScreen
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.DailySymptomCheckInEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.SymptomLogEntity
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.ui.theme.CycleCareTheme
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MonthlyTrendsDashboardCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository
    private var viewModel: CycleCareViewModel? = null

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        database = CycleCareDatabase.buildInMemory(app)
        repository = CycleCareRepository(database)
    }

    @After
    fun tearDown() {
        viewModel?.viewModelScope?.cancel()
        ShadowLooper.idleMainLooper()
        database.close()
    }

    private fun waitForCondition(timeoutMillis: Long = 5_000, condition: () -> Boolean) {
        composeRule.waitUntil(timeoutMillis = timeoutMillis) {
            ShadowLooper.idleMainLooper()
            condition()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `room dao sql queries aggregate monthly symptom frequencies and mood counts`() {
        runBlocking {
            val today = CycleCalculator.todayIsoLocal()
            val monthPrefix = today.substring(0, 7)
            val d1 = "$monthPrefix-02"
            val d2 = "$monthPrefix-04"
            val d3 = "$monthPrefix-06"

            database.symptomDao().upsertSymptoms(
                listOf(
                    SymptomLogEntity(id = "s1", date = d1, recordedAt = 1L, symptomCode = SymptomCategory.CRAMPS.name, severity = 6),
                    SymptomLogEntity(id = "s2", date = d1, recordedAt = 2L, symptomCode = SymptomCategory.CRAMPS.name, severity = 8),
                    SymptomLogEntity(id = "s3", date = d2, recordedAt = 3L, symptomCode = SymptomCategory.CRAMPS.name, severity = 7),
                    SymptomLogEntity(id = "s4", date = d3, recordedAt = 4L, symptomCode = SymptomCategory.CRAMPS.name, severity = 7),
                    SymptomLogEntity(id = "s5", date = d1, recordedAt = 5L, symptomCode = SymptomCategory.FATIGUE.name, severity = 4),
                    SymptomLogEntity(id = "s6", date = d2, recordedAt = 6L, symptomCode = SymptomCategory.FATIGUE.name, severity = 6),
                ),
            )
            database.dailyCheckInDao().upsertCheckIn(
                DailySymptomCheckInEntity(
                    date = d1,
                    mood = DailyMoodOption.SENSITIVE.name,
                    flowIntensity = DailyFlowLevel.MEDIUM.name,
                    discomfortLevel = 7,
                    discomfortTagsCsv = SymptomCategory.CRAMPS.name,
                ),
            )
            database.dailyCheckInDao().upsertCheckIn(
                DailySymptomCheckInEntity(
                    date = d2,
                    mood = DailyMoodOption.SENSITIVE.name,
                    flowIntensity = DailyFlowLevel.LIGHT.name,
                    discomfortLevel = 5,
                    discomfortTagsCsv = SymptomCategory.FATIGUE.name,
                ),
            )

            val symptomStats = repository.observeMonthlySymptomStats(
                startDate = "$monthPrefix-01",
                endDate = "$monthPrefix-31",
            ).first()
            assertEquals(2, symptomStats.size)
            assertEquals(SymptomCategory.CRAMPS.name, symptomStats[0].symptomCode)
            assertEquals(3, symptomStats[0].loggedDays)
            assertEquals(4, symptomStats[0].entryCount)
            assertEquals(7.0f, symptomStats[0].averageSeverity!!, 0.01f)

            val moodStats = repository.observeMonthlyMoodStats(
                startDate = "$monthPrefix-01",
                endDate = "$monthPrefix-31",
            ).first()
            assertEquals(1, moodStats.size)
            assertEquals(DailyMoodOption.SENSITIVE.name, moodStats[0].mood)
            assertEquals(2, moodStats[0].loggedDays)
        }
    }

    @Test
    fun `aggregator calculates average cycle length and deduplicates symptoms across tables`() {
        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-09-01", endDate = "2026-09-05", status = "completed"),
            PeriodEntryEntity(id = "p2", startDate = "2026-09-29", endDate = "2026-10-03", status = "completed"),
            PeriodEntryEntity(id = "p3", startDate = "2026-10-29", endDate = "2026-11-02", status = "completed"),
        )
        val summary = CycleCalculator.calculateSummary(
            periods = periods,
            todayIso = "2026-11-20",
        )
        val symptoms = listOf(
            SymptomLogEntity(id = "a1", date = "2026-11-02", recordedAt = 1L, symptomCode = SymptomCategory.CRAMPS.name, severity = 8),
            SymptomLogEntity(id = "a2", date = "2026-11-03", recordedAt = 2L, symptomCode = SymptomCategory.CRAMPS.name, severity = 6),
            SymptomLogEntity(id = "a3", date = "2026-11-04", recordedAt = 3L, symptomCode = SymptomCategory.BLOATING.name, severity = 5),
            SymptomLogEntity(id = "prev", date = "2026-10-28", recordedAt = 4L, symptomCode = SymptomCategory.FATIGUE.name, severity = 4),
        )
        val checkIns = listOf(
            // Same date + CRAMPS should not double-count CRAMPS for 2026-11-02, while HEADACHE should be added
            DailySymptomCheckInEntity(
                date = "2026-11-02",
                mood = DailyMoodOption.IRRITABLE.name,
                flowIntensity = DailyFlowLevel.MEDIUM.name,
                discomfortLevel = 8,
                discomfortTagsCsv = "${SymptomCategory.CRAMPS.name},${SymptomCategory.HEADACHE.name}",
            ),
            DailySymptomCheckInEntity(
                date = "2026-11-05",
                mood = DailyMoodOption.IRRITABLE.name,
                flowIntensity = DailyFlowLevel.NONE.name,
                discomfortLevel = 4,
                discomfortTagsCsv = SymptomCategory.BLOATING.name,
            ),
        )

        val result = MonthlyTrendsAggregator.aggregate(
            periods = periods,
            symptoms = symptoms,
            checkIns = checkIns,
            painLogs = emptyList(),
            cycleSummary = summary,
            todayIso = "2026-11-20",
        )

        // Intervals: 28 and 30 days -> exact avg 29
        assertEquals(29, result.averageCycleLengthDays)
        assertEquals(28, result.minCycleLengthDays)
        assertEquals(30, result.maxCycleLengthDays)
        assertEquals(4, result.loggedSymptomDaysThisMonth) // Nov 2, 3, 4, 5
        assertEquals(1, result.previousMonthSymptomDays) // Oct 28
        assertEquals("Nov 2026", result.monthLabel)
        assertTrue(result.isCurrentMonthScope)

        val cramps = result.topRecurringSymptoms.first { it.category == SymptomCategory.CRAMPS }
        assertEquals(2, cramps.loggedDays)
        val bloating = result.topRecurringSymptoms.first { it.category == SymptomCategory.BLOATING }
        assertEquals(2, bloating.loggedDays)
        val headache = result.topRecurringSymptoms.first { it.category == SymptomCategory.HEADACHE }
        assertEquals(1, headache.loggedDays)

        val topMood = result.topMoodThisMonth
        assertNotNull(topMood)
        assertEquals(DailyMoodOption.IRRITABLE, topMood!!.mood)
        assertEquals(2, topMood.loggedDays)
    }

    @Test
    fun `home screen renders monthly trends card from Room data and navigates to full trends`() {
        val vm = CycleCareViewModel(repository).also { viewModel = it }
        var insightsClicks = 0
        var logSymptomClicks = 0

        composeRule.setContent {
            val uiState by vm.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    HomeScreen(
                        uiState = uiState,
                        onLogPeriod = {},
                        onLogSymptoms = { logSymptomClicks += 1 },
                        onOpenPainRelief = {},
                        onOpenCalendar = {},
                        onOpenInsights = { insightsClicks += 1 },
                    )
                }
            }
        }

        waitForCondition { !vm.uiState.value.isLoading }

        // Empty Room database displays friendly empty state and log CTA
        composeRule.onNodeWithTag("home_monthly_trends_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_monthly_trends_empty_state").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_monthly_trends_log_cta").performScrollTo().performClick()
        assertEquals(1, logSymptomClicks)

        // Populate Room with 3 cycles + monthly check-ins & symptoms
        val today = CycleCalculator.todayIsoLocal()
        val p1Start = CycleCalculator.addDays(today, -60)!!
        val p1End = CycleCalculator.addDays(p1Start, 4)!!
        val p2Start = CycleCalculator.addDays(today, -32)!!
        val p2End = CycleCalculator.addDays(p2Start, 4)!!
        val p3Start = CycleCalculator.addDays(today, -4)!!
        val monthPrefix = today.substring(0, 7)

        runBlocking {
            repository.createOrUpdatePeriodEntry(
                startDate = p1Start,
                endDate = p1End,
                isOngoing = false,
                initialFlow = FlowIntensity.MEDIUM,
                notes = null,
            )
            repository.createOrUpdatePeriodEntry(
                startDate = p2Start,
                endDate = p2End,
                isOngoing = false,
                initialFlow = FlowIntensity.MEDIUM,
                notes = null,
            )
            repository.createOrUpdatePeriodEntry(
                startDate = p3Start,
                endDate = null,
                isOngoing = true,
                initialFlow = FlowIntensity.HEAVY,
                notes = null,
            )

            repository.saveDailyCheckIn(
                date = "$monthPrefix-01",
                mood = DailyMoodOption.CALM,
                flowLevel = DailyFlowLevel.LIGHT,
                categories = setOf(SymptomCategory.CRAMPS, SymptomCategory.FATIGUE),
                discomfortLevel = 6,
                notes = "Day 1 check-in",
            )
            repository.saveDailyCheckIn(
                date = "$monthPrefix-02",
                mood = DailyMoodOption.CALM,
                flowLevel = DailyFlowLevel.MEDIUM,
                categories = setOf(SymptomCategory.CRAMPS),
                discomfortLevel = 8,
                notes = "Day 2 check-in",
            )
        }

        waitForCondition {
            vm.uiState.value.monthlyTrends.averageCycleLengthDays == 28 &&
                vm.uiState.value.monthlyTrends.topRecurringSymptoms.isNotEmpty()
        }

        composeRule.onNodeWithTag("home_monthly_trends_avg_cycle")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("home_monthly_trends_avg_cycle")
            .assertTextContains("28d", substring = true)

        composeRule.onNodeWithTag("home_monthly_trends_symptom_days")
            .performScrollTo()
            .assertTextContains("2d", substring = true)

        composeRule.onNodeWithTag("home_monthly_trends_avg_intensity")
            .performScrollTo()
            .assertTextContains("6.7/10", substring = true)

        composeRule.onNodeWithTag("home_monthly_trend_symptom_cramps")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Cramps", substring = true)
            .assertTextContains("2d", substring = true)

        composeRule.onNodeWithTag("home_monthly_trends_top_mood")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Calm", substring = true)

        composeRule.onNodeWithTag("home_monthly_trends_open_insights")
            .performScrollTo()
            .performClick()
        assertEquals(1, insightsClicks)
    }
}
