package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareViewModel
import com.example.domain.CycleCalculator
import com.example.domain.CyclePredictionEngine
import com.example.domain.PredictionConfidence
import com.example.domain.model.AppLanguage
import com.example.domain.model.CycleRegularity
import com.example.domain.model.PainLocation
import com.example.domain.model.PainType
import com.example.domain.model.SymptomCategory
import com.example.features.calendar.CalendarScreen
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.PainLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.SymptomLogEntity
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.ui.theme.CycleCareTheme
import com.example.ui.theme.ThemeAppearance
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class CyclePredictionEngineTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository
    private lateinit var viewModel: CycleCareViewModel

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = CycleCareDatabase.buildInMemory(context)
        repository = CycleCareRepository(database)
        viewModel = CycleCareViewModel(repository)
    }

    @After
    fun tearDown() {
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
    fun `predicts regular cycles with higher confidence and narrow uncertainty`() {
        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-08-18", endDate = "2026-08-22", status = "completed"),
            PeriodEntryEntity(id = "p2", startDate = "2026-09-15", endDate = "2026-09-19", status = "completed"),
            PeriodEntryEntity(id = "p3", startDate = "2026-10-13", endDate = "2026-10-17", status = "completed"),
            PeriodEntryEntity(id = "p4", startDate = "2026-11-11", endDate = "2026-11-15", status = "completed"),
        )

        val result = CyclePredictionEngine.predict(
            periods = periods,
            todayIso = "2026-11-21",
            regularity = CycleRegularity.REGULAR,
        )

        assertEquals(3, result.cyclesAnalyzed)
        assertEquals(PredictionConfidence.HIGHER, result.confidence)
        assertEquals(2, result.uncertaintyDays)
        assertFalse(result.isDelayedOrOverdue)
        assertEquals(29, result.predictedCycleLengthDays)
        assertEquals("2026-12-10", result.predictedPeriodStart)
        assertEquals("2026-12-08", result.predictedPeriodEarliest)
        assertEquals("2026-12-12", result.predictedPeriodLatest)
        assertEquals("2026-11-26", result.estimatedOvulationDate)
        assertNotNull(result.fertileWindowStart)
        assertNotNull(result.fertileWindowEnd)
        assertTrue(result.fertileWindowDates.isNotEmpty())
        assertTrue(result.predictedPeriodDates.isNotEmpty())
    }

    @Test
    fun `analyzes long PCOD and PCOS cycles up to 120 days with widened uncertainty and fertile window`() {
        // Long oligo-ovulatory intervals: 44d, 52d, 38d
        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-06-20", endDate = "2026-06-25", status = "completed"),
            PeriodEntryEntity(id = "p2", startDate = "2026-08-03", endDate = "2026-08-08", status = "completed"),
            PeriodEntryEntity(id = "p3", startDate = "2026-09-24", endDate = "2026-09-29", status = "completed"),
            PeriodEntryEntity(id = "p4", startDate = "2026-11-01", endDate = "2026-11-06", status = "completed"),
        )

        val result = CyclePredictionEngine.predict(
            periods = periods,
            todayIso = "2026-11-18",
            regularity = CycleRegularity.PCOS_PCOD,
        )

        assertEquals(CycleRegularity.PCOS_PCOD, result.regularityProfile)
        assertEquals(3, result.cyclesAnalyzed)
        assertEquals(PredictionConfidence.LOW, result.confidence)
        assertTrue((result.predictedCycleLengthDays ?: 0) > 36)
        assertTrue(result.uncertaintyDays in 5..11)
        assertTrue(result.fertileWindowDates.size >= 8)
        assertTrue(result.explanationSummary.contains("PCOS / PCOD"))
        assertTrue(result.explanationSummary.contains("variability"))
    }

    @Test
    fun `applies Huber outlier damping for irregular cycles and shifts overdue predictions forward`() {
        // Outlier 88d should be damped relative to 28d, 30d, 29d
        val outlierPeriods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-05-01", endDate = "2026-05-05", status = "completed"),
            PeriodEntryEntity(id = "p2", startDate = "2026-05-29", endDate = "2026-06-02", status = "completed"),
            PeriodEntryEntity(id = "p3", startDate = "2026-06-28", endDate = "2026-07-02", status = "completed"),
            PeriodEntryEntity(id = "p4", startDate = "2026-09-24", endDate = "2026-09-28", status = "completed"),
            PeriodEntryEntity(id = "p5", startDate = "2026-10-23", endDate = "2026-10-27", status = "completed"),
        )

        val dampedResult = CyclePredictionEngine.predict(
            periods = outlierPeriods,
            todayIso = "2026-11-05",
            regularity = CycleRegularity.IRREGULAR,
        )

        assertEquals(4, dampedResult.cyclesAnalyzed)
        assertTrue((dampedResult.predictedCycleLengthDays ?: 99) < 42)
        assertTrue(dampedResult.uncertaintyDays in 4..9)

        // Overdue cycle check: latest period started 45 days before todayIso
        val delayedResult = CyclePredictionEngine.predict(
            periods = listOf(
                PeriodEntryEntity(id = "d1", startDate = "2026-09-01", endDate = "2026-09-05", status = "completed"),
                PeriodEntryEntity(id = "d2", startDate = "2026-10-01", endDate = "2026-10-05", status = "completed"),
            ),
            todayIso = "2026-11-15",
            regularity = CycleRegularity.IRREGULAR,
        )

        assertTrue(delayedResult.isDelayedOrOverdue)
        assertEquals(PredictionConfidence.LOW, delayedResult.confidence)
        assertEquals("2026-11-17", delayedResult.predictedPeriodStart)
        assertEquals(2, delayedResult.daysUntilNextPeriod)
        assertTrue(delayedResult.explanationSummary.contains("shifted forward"))
    }

    @Test
    fun `incorporates learned pre-period symptom and pain signals in late luteal phase`() {
        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-09-14", endDate = "2026-09-18", status = "completed"),
            PeriodEntryEntity(id = "p2", startDate = "2026-10-14", endDate = "2026-10-18", status = "completed"),
            PeriodEntryEntity(id = "p3", startDate = "2026-11-13", endDate = "2026-11-17", status = "completed"),
        )
        // Baseline without symptoms: ~30d cycle => predicted start 2026-12-13.
        // Today = 2026-12-09 (4 days before raw prediction).
        val symptoms = listOf(
            // Prior pre-menstrual signature learned from Room
            SymptomLogEntity(id = "s1", date = "2026-10-12", symptomCode = SymptomCategory.CRAMPS.name, severity = 6),
            SymptomLogEntity(id = "s2", date = "2026-11-11", symptomCode = SymptomCategory.BLOATING.name, severity = 5),
            // Current late-luteal matching signals
            SymptomLogEntity(id = "s3", date = "2026-12-09", symptomCode = SymptomCategory.CRAMPS.name, severity = 7),
            SymptomLogEntity(id = "s4", date = "2026-12-09", symptomCode = SymptomCategory.BLOATING.name, severity = 6),
        )
        val painLogs = listOf(
            PainLogEntity(
                id = "pain1",
                date = "2026-12-09",
                intensity = 6,
                location = PainLocation.LOWER_ABDOMEN.name,
                painType = PainType.CRAMPING.name,
            ),
        )

        val baseline = CyclePredictionEngine.predict(
            periods = periods,
            todayIso = "2026-12-09",
            regularity = CycleRegularity.REGULAR,
        )
        val withSignals = CyclePredictionEngine.predict(
            periods = periods,
            symptoms = symptoms,
            painLogs = painLogs,
            todayIso = "2026-12-09",
            regularity = CycleRegularity.REGULAR,
        )

        assertTrue(withSignals.symptomSignalsUsed >= 2)
        assertTrue(
            (withSignals.predictedCycleLengthDays ?: 99) < (baseline.predictedCycleLengthDays ?: 0),
        )
        assertTrue(withSignals.explanationSummary.contains("pre-period symptom signals"))
    }

    @Test
    fun `CalendarScreen displays Room-backed PCOS prediction card and fertile plus predicted markers`() {
        val todayIso = CycleCalculator.todayIsoLocal()
        // Construct a 38-day / 42-day PCOS history where latest period started 10 days ago
        // so both the fertile window and next predicted period lie in the near future.
        val p3Start = CycleCalculator.addDays(todayIso, -10)!!
        val p3End = CycleCalculator.addDays(p3Start, 4)!!
        val p2Start = CycleCalculator.addDays(p3Start, -42)!!
        val p2End = CycleCalculator.addDays(p2Start, 4)!!
        val p1Start = CycleCalculator.addDays(p2Start, -38)!!
        val p1End = CycleCalculator.addDays(p1Start, 4)!!

        runBlocking {
            repository.saveProfilePreferences(
                welcomeCompleted = true,
                onboardingCompleted = true,
                preferredLanguage = AppLanguage.ENGLISH,
                typicalCycleLengthDays = 40,
                typicalPeriodDurationDays = 5,
                regularity = CycleRegularity.PCOS_PCOD,
                themeAppearance = ThemeAppearance.LIGHT,
            )
            database.periodDao().upsertPeriod(
                PeriodEntryEntity(id = "p1", startDate = p1Start, endDate = p1End, status = "completed"),
            )
            database.periodDao().upsertPeriod(
                PeriodEntryEntity(id = "p2", startDate = p2Start, endDate = p2End, status = "completed"),
            )
            database.periodDao().upsertPeriod(
                PeriodEntryEntity(id = "p3", startDate = p3Start, endDate = p3End, status = "completed"),
            )
        }

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    CalendarScreen(
                        uiState = uiState,
                        onSelectDay = viewModel::selectCalendarDay,
                        onShiftMonth = viewModel::shiftCalendarMonth,
                        onJumpToToday = viewModel::jumpToToday,
                        onLogDayFlow = viewModel::logSelectedDayFlow,
                        onAddPeriodForSelectedDate = {},
                        onEditPeriod = {},
                        onOpenSymptomSheet = {},
                        onOpenDateDetails = {},
                    )
                }
            }
        }

        waitForCondition {
            val state = viewModel.uiState.value
            !state.isLoading &&
                state.cycleSummary.prediction.cyclesAnalyzed == 2 &&
                state.cycleRegularity == CycleRegularity.PCOS_PCOD
        }

        val prediction = viewModel.uiState.value.cycleSummary.prediction
        val predictedStart = prediction.predictedPeriodStart!!
        val fertileStart = prediction.fertileWindowStart!!

        composeRule.onNodeWithTag("calendar_prediction_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_prediction_confidence_badge")
            .assertTextContains("PCOS / PCOD", substring = true)
        composeRule.onNodeWithTag("calendar_prediction_period_text")
            .assertTextContains(predictedStart, substring = true)
        composeRule.onNodeWithTag("calendar_prediction_fertile_text")
            .assertTextContains(fertileStart, substring = true)

        // Navigate calendar grid to fertileWindowStart's month and verify fertile marker
        navigateCalendarToDateMonth(fertileStart)
        val fertileDayOfMonth = fertileStart.substring(8, 10).toInt()
        composeRule.onNodeWithTag("calendar_day_$fertileDayOfMonth")
            .performScrollTo()
            .assertContentDescriptionContains("estimated fertile window", substring = true)

        // Navigate calendar grid to predictedPeriodStart's month and verify predicted period marker
        navigateCalendarToDateMonth(predictedStart)
        val predictedDayOfMonth = predictedStart.substring(8, 10).toInt()
        composeRule.onNodeWithTag("calendar_day_$predictedDayOfMonth")
            .performScrollTo()
            .assertContentDescriptionContains("predicted period estimate", substring = true)
    }

    private fun navigateCalendarToDateMonth(targetIso: String) {
        val targetYear = targetIso.substring(0, 4).toInt()
        val targetMonth = targetIso.substring(5, 7).toInt()
        val targetKey = targetYear * 12 + targetMonth

        var safety = 0
        while (safety < 12) {
            val state = viewModel.uiState.value
            val currentKey = state.calendarYear * 12 + state.calendarMonth
            if (currentKey == targetKey) break
            val buttonTag = if (targetKey > currentKey) {
                "calendar_next_month_button"
            } else {
                "calendar_prev_month_button"
            }
            composeRule.onNodeWithTag(buttonTag).performScrollTo().performClick()
            waitForCondition {
                val updated = viewModel.uiState.value
                updated.calendarYear * 12 + updated.calendarMonth != currentKey
            }
            safety++
        }
        val finalState = viewModel.uiState.value
        assertEquals(targetYear, finalState.calendarYear)
        assertEquals(targetMonth, finalState.calendarMonth)
    }
}
