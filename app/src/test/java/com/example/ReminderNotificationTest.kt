package com.example

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.example.domain.ReminderSchedulerEngine
import com.example.domain.model.CycleRegularity
import com.example.domain.model.ReminderType
import com.example.features.settings.ReminderSettingsScreen
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.ReminderSettingEntity
import com.example.infrastructure.notifications.CycleCareAlarmScheduler
import com.example.infrastructure.notifications.CycleCareNotificationHelper
import com.example.infrastructure.notifications.ReminderAlarmReceiver
import com.example.infrastructure.notifications.ReminderIntentExtras
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.ui.theme.CycleCareTheme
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReminderNotificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository
    private lateinit var scheduler: CycleCareAlarmScheduler
    private lateinit var viewModel: CycleCareViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        database = CycleCareDatabase.buildInMemory(app)
        repository = CycleCareRepository(database)
        scheduler = CycleCareAlarmScheduler(app)
        viewModel = CycleCareViewModel(repository, scheduler)
    }

    @After
    fun tearDown() {
        scheduler.cancelAll()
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
    fun `computeSchedulePlan schedules daily symptom check-in for today or tomorrow`() {
        val tz = TimeZone.getTimeZone("UTC")
        val morningNow = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 21, 8, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val afternoonNow = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 21, 14, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val settings = listOf(
            ReminderSettingEntity(
                id = ReminderType.SYMPTOM_CHECKIN.name,
                reminderType = ReminderType.SYMPTOM_CHECKIN.name,
                enabled = true,
                localTime = "09:00",
                leadDays = 0,
                discreetNotification = true,
            ),
        )
        val emptyPrediction = CyclePredictionEngine.predict(
            periods = emptyList(),
            todayIso = "2026-11-21",
        )

        val morningPlan = ReminderSchedulerEngine.computeSchedulePlan(
            settings = settings,
            prediction = emptyPrediction,
            periods = emptyList(),
            nowMillis = morningNow,
            timeZone = tz,
        )
        assertEquals(1, morningPlan.size)
        assertEquals("2026-11-21", morningPlan.first().triggerIsoDate)
        assertEquals("09:00", morningPlan.first().triggerTimeLabel)
        assertEquals(ReminderSchedulerEngine.ROUTE_SYMPTOM_SHEET, morningPlan.first().targetRoute)

        val afternoonPlan = ReminderSchedulerEngine.computeSchedulePlan(
            settings = settings,
            prediction = emptyPrediction,
            periods = emptyList(),
            nowMillis = afternoonNow,
            timeZone = tz,
        )
        assertEquals(1, afternoonPlan.size)
        assertEquals("2026-11-22", afternoonPlan.first().triggerIsoDate)
        assertEquals("09:00", afternoonPlan.first().triggerTimeLabel)
    }

    @Test
    fun `computeSchedulePlan schedules upcoming cycle phase and expected period alarms`() {
        val tz = TimeZone.getTimeZone("UTC")
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 18, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-09-16", endDate = "2026-09-20", status = "completed"),
            PeriodEntryEntity(id = "p2", startDate = "2026-10-14", endDate = "2026-10-18", status = "completed"),
            PeriodEntryEntity(id = "p3", startDate = "2026-11-11", endDate = "2026-11-15", status = "completed"),
        )
        val prediction = CyclePredictionEngine.predict(
            periods = periods,
            todayIso = "2026-11-18",
            regularity = CycleRegularity.REGULAR,
        )

        val settings = listOf(
            ReminderSettingEntity(
                id = ReminderType.CYCLE_CHECKIN.name,
                reminderType = ReminderType.CYCLE_CHECKIN.name,
                enabled = true,
                localTime = "09:00",
                leadDays = 0,
                discreetNotification = true,
            ),
            ReminderSettingEntity(
                id = ReminderType.EXPECTED_PERIOD.name,
                reminderType = ReminderType.EXPECTED_PERIOD.name,
                enabled = true,
                localTime = "09:00",
                leadDays = 2,
                discreetNotification = true,
            ),
        )

        val plan = ReminderSchedulerEngine.computeSchedulePlan(
            settings = settings,
            prediction = prediction,
            periods = periods,
            nowMillis = now,
            timeZone = tz,
        )

        assertEquals(2, plan.size)
        val cyclePhaseSpec = plan.first { it.type == ReminderType.CYCLE_CHECKIN }
        val expectedPeriodSpec = plan.first { it.type == ReminderType.EXPECTED_PERIOD }

        assertEquals("Mid-cycle / fertile window", cyclePhaseSpec.phaseLabel)
        assertEquals(ReminderSchedulerEngine.ROUTE_CALENDAR, cyclePhaseSpec.targetRoute)
        assertTrue(cyclePhaseSpec.triggerAtMillis < expectedPeriodSpec.triggerAtMillis)

        val expectedTriggerDate = CycleCalculator.addDays(prediction.predictedPeriodStart!!, -2)
        assertEquals(expectedTriggerDate, expectedPeriodSpec.triggerIsoDate)
        assertEquals(ReminderSchedulerEngine.ROUTE_CALENDAR, expectedPeriodSpec.targetRoute)
    }

    @Test
    fun `CycleCareAlarmScheduler schedules and cancels alarms in Android AlarmManager`() {
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)

        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-11-01", endDate = "2026-11-05", status = "completed"),
        )
        val todayIso = CycleCalculator.todayIsoLocal()
        val prediction = CyclePredictionEngine.predict(
            periods = periods,
            todayIso = todayIso,
            typicalCycleLengthFallback = 32,
            regularity = CycleRegularity.REGULAR,
        )
        val settings = listOf(
            ReminderSettingEntity(
                id = ReminderType.SYMPTOM_CHECKIN.name,
                reminderType = ReminderType.SYMPTOM_CHECKIN.name,
                enabled = true,
                localTime = "20:00",
                leadDays = 0,
                discreetNotification = true,
            ),
            ReminderSettingEntity(
                id = ReminderType.CYCLE_CHECKIN.name,
                reminderType = ReminderType.CYCLE_CHECKIN.name,
                enabled = true,
                localTime = "20:00",
                leadDays = 0,
                discreetNotification = true,
            ),
        )

        val scheduled = scheduler.syncReminders(settings, prediction, periods)
        assertEquals(2, scheduled.size)
        assertEquals(2, shadowAlarmManager.scheduledAlarms.size)

        // Verify broadcast PendingIntent extras on scheduled alarms
        val intentTypes = shadowAlarmManager.scheduledAlarms.map { alarm ->
            val shadowPi = Shadows.shadowOf(alarm.operation)
            shadowPi.savedIntent.getStringExtra(ReminderIntentExtras.EXTRA_REMINDER_TYPE)
        }.toSet()
        assertEquals(setOf(ReminderType.SYMPTOM_CHECKIN.name, ReminderType.CYCLE_CHECKIN.name), intentTypes)

        // Disabling SYMPTOM_CHECKIN cancels its alarm in AlarmManager
        val updatedSettings = settings.map {
            if (it.id == ReminderType.SYMPTOM_CHECKIN.name) it.copy(enabled = false) else it
        }
        scheduler.syncReminders(updatedSettings, prediction, periods)
        assertEquals(1, shadowAlarmManager.scheduledAlarms.size)
        val remainingType = Shadows.shadowOf(shadowAlarmManager.scheduledAlarms.first().operation)
            .savedIntent
            .getStringExtra(ReminderIntentExtras.EXTRA_REMINDER_TYPE)
        assertEquals(ReminderType.CYCLE_CHECKIN.name, remainingType)
    }

    @Test
    fun `ReminderAlarmReceiver posts discreet lock-screen notification`() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = Shadows.shadowOf(notificationManager)

        val intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
            putExtra(ReminderIntentExtras.EXTRA_REMINDER_TYPE, ReminderType.SYMPTOM_CHECKIN.name)
            putExtra(ReminderIntentExtras.EXTRA_TITLE, "Daily symptom check-in")
            putExtra(ReminderIntentExtras.EXTRA_BODY, "Take a quiet moment to log symptoms.")
            putExtra(ReminderIntentExtras.EXTRA_DISCREET_TITLE, "CycleCare")
            putExtra(ReminderIntentExtras.EXTRA_DISCREET_BODY, "You have a reminder")
            putExtra(ReminderIntentExtras.EXTRA_DISCREET_ENABLED, true)
            putExtra(ReminderIntentExtras.EXTRA_REMINDER_ROUTE, ReminderSchedulerEngine.ROUTE_SYMPTOM_SHEET)
        }

        ReminderAlarmReceiver().onReceive(app, intent)
        ShadowLooper.idleMainLooper()

        val posted = shadowNotificationManager.allNotifications
        assertEquals(1, posted.size)
        val notification = posted.first()
        assertEquals(CycleCareNotificationHelper.CHANNEL_DAILY_SYMPTOMS, notification.channelId)
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        assertNotNull(notification.publicVersion)
        assertEquals(
            "CycleCare",
            notification.publicVersion.extras.getString(Notification.EXTRA_TITLE),
        )
        assertEquals(
            "You have a reminder",
            notification.publicVersion.extras.getString(Notification.EXTRA_TEXT),
        )
    }

    @Test
    fun `ReminderSettingsScreen updates Room preferences schedules AlarmManager and sends test notification`() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val todayIso = CycleCalculator.todayIsoLocal()
        val pStart = CycleCalculator.addDays(todayIso, -5)!!
        val pEnd = CycleCalculator.addDays(pStart, 4)!!

        runBlocking {
            database.periodDao().upsertPeriod(
                PeriodEntryEntity(id = "p1", startDate = pStart, endDate = pEnd, status = "completed"),
            )
        }

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    ReminderSettingsScreen(
                        reminders = uiState.reminders,
                        onToggleReminder = viewModel::updateReminderToggle,
                        onSelectReminderTime = viewModel::updateReminderTime,
                        onSelectLeadDays = viewModel::updateExpectedPeriodLeadDays,
                        onToggleDiscreet = viewModel::updateDiscreetNotifications,
                        onBack = {},
                    )
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading }

        composeRule.onNodeWithTag("reminder_permission_granted_card").assertIsDisplayed()

        // Enable all three reminder categories + customize time, lead days, and discreet mode
        composeRule.onNodeWithTag("reminder_symptom_checkin_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("reminder_cycle_checkin_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("reminder_expected_period_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("reminder_time_20_00").performScrollTo().performClick()
        composeRule.onNodeWithTag("reminder_lead_3").performScrollTo().performClick()

        waitForCondition {
            val saved = runBlocking { repository.getReminderSettingsOnce() }
            val state = viewModel.uiState.value.reminders
            saved.count { it.enabled } == 3 &&
                saved.all { it.localTime == "20:00" } &&
                state.expectedPeriodLeadDays == 3 &&
                state.scheduledReminders.size == 3
        }

        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)
        assertEquals(3, shadowAlarmManager.scheduledAlarms.size)

        composeRule.onNodeWithTag("reminder_schedule_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("reminder_test_notification_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reminder_test_feedback")
            .performScrollTo()
            .assertTextContains("Sample discreet notification sent locally", substring = true)

        val notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(Shadows.shadowOf(notificationManager).allNotifications.isNotEmpty())
    }

    @Test
    fun `ReminderSettingsScreen shows permission card when POST_NOTIFICATIONS is not granted`() {
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    ReminderSettingsScreen(
                        reminders = uiState.reminders,
                        onToggleReminder = viewModel::updateReminderToggle,
                        onSelectReminderTime = viewModel::updateReminderTime,
                        onSelectLeadDays = viewModel::updateExpectedPeriodLeadDays,
                        onToggleDiscreet = viewModel::updateDiscreetNotifications,
                        onBack = {},
                    )
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading }

        composeRule.onNodeWithTag("reminder_permission_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reminder_permission_grant_button").assertIsDisplayed()
    }
}
