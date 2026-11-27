package com.example

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import com.example.domain.FertileWindowAlertStatus
import com.example.domain.ReminderSchedulerEngine
import com.example.domain.model.CycleRegularity
import com.example.domain.model.FlowIntensity
import com.example.domain.model.ReminderType
import com.example.features.calendar.CalendarScreen
import com.example.features.home.HomeScreen
import com.example.features.settings.ReminderSettingsScreen
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.PeriodDayLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.ReminderSettingEntity
import com.example.infrastructure.ml.CycleTfliteFeatures
import com.example.infrastructure.ml.TfliteCyclePredictor
import com.example.infrastructure.notifications.CycleCareAlarmScheduler
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.ui.theme.CycleCareTheme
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TfliteCycleMlAndFertileAlertsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository
    private lateinit var predictor: TfliteCyclePredictor
    private lateinit var alarmScheduler: CycleCareAlarmScheduler
    private lateinit var viewModel: CycleCareViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        database = CycleCareDatabase.buildInMemory(app)
        repository = CycleCareRepository(database)
        predictor = TfliteCyclePredictor(app)
        alarmScheduler = CycleCareAlarmScheduler(app)
        viewModel = CycleCareViewModel(
            repository = repository,
            alarmScheduler = alarmScheduler,
            appContext = app,
            mlPredictor = predictor,
        )
    }

    @After
    fun tearDown() {
        predictor.close()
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
    fun `TfliteCyclePredictor loads FedCycle trained model and distinguishes short vs long cycle histories`() {
        val metadata = predictor.metadata()
        assertNotNull(metadata)
        assertEquals("tflite-fedcycle-mlp-v1", metadata!!.modelVersion)
        assertEquals(1665, metadata.totalCyclesInDataset)
        assertEquals(882, metadata.trainingSamples)
        assertTrue(metadata.cycleLengthMaeDays in 1.0f..4.0f)

        val shortCyclePred = predictor.predict(
            CycleTfliteFeatures(
                prev1CycleLen = 25f,
                prev2CycleLen = 25f,
                prev3CycleLen = 26f,
                rollingMeanCycleLen = 25.3f,
                rollingStdCycleLen = 0.5f,
                recentDelta = 0f,
                prevMensesLen = 4f,
                meanBleedingScore = 1.6f,
                historyCountNorm = 0.5f,
                priorLutealLen = 13.0f,
            ),
        )
        val longCyclePred = predictor.predict(
            CycleTfliteFeatures(
                prev1CycleLen = 34f,
                prev2CycleLen = 33f,
                prev3CycleLen = 35f,
                rollingMeanCycleLen = 34.0f,
                rollingStdCycleLen = 1.0f,
                recentDelta = 1f,
                prevMensesLen = 5f,
                meanBleedingScore = 2.0f,
                historyCountNorm = 0.5f,
                priorLutealLen = 13.0f,
            ),
        )

        assertNotNull(shortCyclePred)
        assertNotNull(longCyclePred)
        assertTrue(
            "Expected longer history (${longCyclePred!!.predictedCycleLengthDays}) > shorter history (${shortCyclePred!!.predictedCycleLengthDays})",
            longCyclePred.predictedCycleLengthDays > shortCyclePred.predictedCycleLengthDays + 3f,
        )
        assertTrue(longCyclePred.predictedOvulationDay > shortCyclePred.predictedOvulationDay + 2f)
        assertTrue(longCyclePred.predictedFertileDurationDays in 4.0f..14.0f)
    }

    @Test
    fun `CyclePredictionEngine with TFLite predictor computes personalized fertile window alerts`() {
        // 3 historical 29-day cycles -> current cycle started 2026-11-11
        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-08-16", endDate = "2026-08-20", status = "completed"),
            PeriodEntryEntity(id = "p2", startDate = "2026-09-14", endDate = "2026-09-18", status = "completed"),
            PeriodEntryEntity(id = "p3", startDate = "2026-10-13", endDate = "2026-10-17", status = "completed"),
            PeriodEntryEntity(id = "p4", startDate = "2026-11-11", endDate = "2026-11-15", status = "completed"),
        )
        val dayLogs = listOf(
            PeriodDayLogEntity(id = "d1", periodEntryId = "p4", date = "2026-11-11", flow = FlowIntensity.MEDIUM.name),
            PeriodDayLogEntity(id = "d2", periodEntryId = "p4", date = "2026-11-12", flow = FlowIntensity.HEAVY.name),
        )

        val baseline = CyclePredictionEngine.predict(
            periods = periods,
            dayLogs = dayLogs,
            todayIso = "2026-11-17",
            regularity = CycleRegularity.REGULAR,
            mlPredictor = predictor,
        )
        assertTrue(baseline.mlBacked)
        assertEquals("tflite-fedcycle-mlp-v1", baseline.algorithmVersion)
        assertNotNull(baseline.estimatedOvulationDate)
        assertNotNull(baseline.fertileWindowStart)
        assertNotNull(baseline.fertileWindowEnd)

        val fertileStart = baseline.fertileWindowStart!!
        val ovulationIso = baseline.estimatedOvulationDate!!

        // Approaching alert (2 days before fertile window)
        val approachingDate = CycleCalculator.addDays(fertileStart, -2)!!
        val approachingPred = CyclePredictionEngine.predict(
            periods = periods,
            dayLogs = dayLogs,
            todayIso = approachingDate,
            regularity = CycleRegularity.REGULAR,
            mlPredictor = predictor,
        )
        assertEquals(FertileWindowAlertStatus.APPROACHING, approachingPred.fertileWindowAlert.status)
        assertTrue(approachingPred.fertileWindowAlert.isActionableAlert)

        // Active alert on first day of fertile window
        val activePred = CyclePredictionEngine.predict(
            periods = periods,
            dayLogs = dayLogs,
            todayIso = fertileStart,
            regularity = CycleRegularity.REGULAR,
            mlPredictor = predictor,
        )
        assertTrue(
            activePred.fertileWindowAlert.status == FertileWindowAlertStatus.ACTIVE ||
                activePred.fertileWindowAlert.status == FertileWindowAlertStatus.PEAK_OVULATION,
        )
        assertTrue(activePred.fertileWindowAlert.isActionableAlert)

        // Peak ovulation alert on estimated ovulation day
        val peakPred = CyclePredictionEngine.predict(
            periods = periods,
            dayLogs = dayLogs,
            todayIso = ovulationIso,
            regularity = CycleRegularity.REGULAR,
            mlPredictor = predictor,
        )
        assertEquals(FertileWindowAlertStatus.PEAK_OVULATION, peakPred.fertileWindowAlert.status)
        assertTrue(peakPred.fertileWindowAlert.isActionableAlert)
    }

    @Test
    fun `ReminderSchedulerEngine and AlarmScheduler schedule fertile window alerts locally`() {
        val todayIso = CycleCalculator.todayIsoLocal()
        val p1Start = CycleCalculator.addDays(todayIso, -66)!!
        val p2Start = CycleCalculator.addDays(todayIso, -37)!!
        val p3Start = CycleCalculator.addDays(todayIso, -8)!!
        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = p1Start, endDate = CycleCalculator.addDays(p1Start, 4), status = "completed"),
            PeriodEntryEntity(id = "p2", startDate = p2Start, endDate = CycleCalculator.addDays(p2Start, 4), status = "completed"),
            PeriodEntryEntity(id = "p3", startDate = p3Start, endDate = CycleCalculator.addDays(p3Start, 4), status = "completed"),
        )
        val prediction = CyclePredictionEngine.predict(
            periods = periods,
            todayIso = todayIso,
            regularity = CycleRegularity.REGULAR,
            mlPredictor = predictor,
        )

        val tz = TimeZone.getTimeZone("UTC")
        val todayEpoch = CycleCalculator.toEpochDay(todayIso)!!
        val nowMillis = ReminderSchedulerEngine.triggerMillisForEpochDay(todayEpoch, 8, 0, tz)

        val plan = ReminderSchedulerEngine.computeSchedulePlan(
            settings = listOf(
                ReminderSettingEntity(
                    id = ReminderType.FERTILE_WINDOW.name,
                    reminderType = ReminderType.FERTILE_WINDOW.name,
                    enabled = true,
                    localTime = "09:00",
                    leadDays = 1,
                    discreetNotification = false,
                ),
            ),
            prediction = prediction,
            periods = periods,
            nowMillis = nowMillis,
            timeZone = tz,
        )

        assertEquals(1, plan.size)
        val fertileSpec = plan.single()
        assertEquals(ReminderType.FERTILE_WINDOW, fertileSpec.type)
        assertEquals(1004, fertileSpec.requestCode)
        assertEquals(ReminderSchedulerEngine.ROUTE_CALENDAR, fertileSpec.targetRoute)
        assertTrue(fertileSpec.body.contains("TensorFlow Lite"))
        assertTrue(fertileSpec.body.contains("not for contraception"))

        alarmScheduler.syncReminders(
            settings = listOf(
                ReminderSettingEntity(
                    id = ReminderType.FERTILE_WINDOW.name,
                    reminderType = ReminderType.FERTILE_WINDOW.name,
                    enabled = true,
                    localTime = "23:59",
                    leadDays = 1,
                    discreetNotification = true,
                ),
            ),
            prediction = prediction,
            periods = periods,
        )
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        assertEquals(1, Shadows.shadowOf(alarmManager).scheduledAlarms.size)
    }

    @Test
    fun `HomeScreen and CalendarScreen render TFLite badges and ReminderSettingsScreen toggles fertile alerts`() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val todayIso = CycleCalculator.todayIsoLocal()
        val p1Start = CycleCalculator.addDays(todayIso, -68)!!
        val p2Start = CycleCalculator.addDays(todayIso, -38)!!
        val p3Start = CycleCalculator.addDays(todayIso, -9)!!

        runBlocking {
            database.periodDao().upsertPeriod(
                PeriodEntryEntity(id = "p1", startDate = p1Start, endDate = CycleCalculator.addDays(p1Start, 4), status = "completed"),
            )
            database.periodDao().upsertPeriod(
                PeriodEntryEntity(id = "p2", startDate = p2Start, endDate = CycleCalculator.addDays(p2Start, 4), status = "completed"),
            )
            database.periodDao().upsertPeriod(
                PeriodEntryEntity(id = "p3", startDate = p3Start, endDate = CycleCalculator.addDays(p3Start, 4), status = "completed"),
            )
        }

        var showCalendar by mutableStateOf(false)
        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    if (!showCalendar) {
                        HomeScreen(
                            uiState = uiState,
                            onLogPeriod = {},
                            onLogSymptoms = {},
                            onOpenPainRelief = {},
                            onOpenCalendar = {},
                            onEnableFertileWindowAlerts = {
                                viewModel.updateReminderToggle(ReminderType.FERTILE_WINDOW, true)
                            },
                        )
                    } else {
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
        }

        waitForCondition {
            !viewModel.uiState.value.isLoading && viewModel.uiState.value.cycleSummary.prediction.mlBacked
        }

        composeRule.onNodeWithTag("home_tflite_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("home_fertile_alert_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_fertile_ovulation_text").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_fertile_alert_banner").performScrollTo().assertIsDisplayed()

        // Tap CTA to opt into fertile window alerts
        composeRule.onNodeWithTag("home_fertile_alert_cta").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.reminders.fertileWindowEnabled }
        composeRule.onNodeWithTag("home_fertile_alert_cta").assertTextContains("Manage alert")

        // Switch to CalendarScreen and verify TFLite UI elements
        showCalendar = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_tflite_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_prediction_ovulation_text").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_fertile_alert_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_tflite_dataset_note").performScrollTo().assertTextContains("1665", substring = true)
    }

    @Test
    fun `ReminderSettingsScreen toggles fertile window alerts into Room`() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val todayIso = CycleCalculator.todayIsoLocal()
        val pStart = CycleCalculator.addDays(todayIso, -5)!!
        runBlocking {
            database.periodDao().upsertPeriod(
                PeriodEntryEntity(id = "p1", startDate = pStart, endDate = CycleCalculator.addDays(pStart, 4), status = "completed"),
            )
        }

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    ReminderSettingsScreen(
                        reminders = uiState.reminders,
                        onToggleReminder = viewModel::updateReminderToggle,
                        onBack = {},
                    )
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading }

        composeRule.onNodeWithTag("reminder_fertile_window_switch").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.reminders.fertileWindowEnabled }

        val saved = runBlocking { repository.getReminderSettingsOnce() }
        assertTrue(saved.any { it.reminderType == ReminderType.FERTILE_WINDOW.name && it.enabled })
    }
}
