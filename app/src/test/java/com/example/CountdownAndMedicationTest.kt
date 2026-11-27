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
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareViewModel
import com.example.domain.BackupExporter
import com.example.domain.CycleCalculator
import com.example.domain.CyclePredictionEngine
import com.example.domain.ExportFormat
import com.example.domain.ReminderSchedulerEngine
import com.example.domain.model.CycleRegularity
import com.example.features.home.HomeScreen
import com.example.features.settings.ReminderSettingsScreen
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.MedicationReminderEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.notifications.CycleCareAlarmScheduler
import com.example.infrastructure.notifications.CycleCareNotificationHelper
import com.example.infrastructure.notifications.ReminderAlarmReceiver
import com.example.infrastructure.notifications.ReminderIntentExtras
import androidx.lifecycle.viewModelScope
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.ui.theme.CycleCareTheme
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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
import java.io.File
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CountdownAndMedicationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository
    private lateinit var scheduler: CycleCareAlarmScheduler
    private lateinit var viewModel: CycleCareViewModel
    private val tempDbFiles = mutableListOf<File>()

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
        viewModel.viewModelScope.cancel()
        ShadowLooper.idleMainLooper()
        scheduler.cancelAll()
        database.close()
        tempDbFiles.forEach { file ->
            file.delete()
            File("${file.path}-wal").delete()
            File("${file.path}-shm").delete()
        }
    }

    private fun waitForCondition(timeoutMillis: Long = 5_000, condition: () -> Boolean) {
        composeRule.waitUntil(timeoutMillis = timeoutMillis) {
            ShadowLooper.idleMainLooper()
            condition()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `main screen displays Room-backed cycle countdown and empty prompt`() {
        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    HomeScreen(
                        uiState = uiState,
                        onLogPeriod = {},
                        onLogSymptoms = {},
                        onOpenPainRelief = {},
                        onOpenCalendar = {},
                    )
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading }
        composeRule.onNodeWithTag("home_countdown_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_countdown_empty_state").assertIsDisplayed()

        // Seed 2 regular 28-day completed cycles into Room ending 10 days ago
        val todayIso = CycleCalculator.todayIsoLocal()
        val p2Start = CycleCalculator.addDays(todayIso, -10)!!
        val p2End = CycleCalculator.addDays(p2Start, 4)!!
        val p1Start = CycleCalculator.addDays(p2Start, -28)!!
        val p1End = CycleCalculator.addDays(p1Start, 4)!!

        runBlocking {
            database.periodDao().upsertPeriod(
                PeriodEntryEntity(id = "c1", startDate = p1Start, endDate = p1End, status = "completed"),
            )
            database.periodDao().upsertPeriod(
                PeriodEntryEntity(id = "c2", startDate = p2Start, endDate = p2End, status = "completed"),
            )
        }

        waitForCondition {
            viewModel.uiState.value.cycleSummary.predictedNextPeriodStart != null
        }

        val summary = viewModel.uiState.value.cycleSummary
        val expectedDays = summary.daysUntilNextPeriod!!
        val expectedDate = summary.predictedNextPeriodStart!!

        composeRule.onNodeWithTag("home_countdown_value")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("$expectedDays", substring = true)
        composeRule.onNodeWithTag("home_countdown_date")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains(expectedDate, substring = true)
        composeRule.onNodeWithTag("home_countdown_progress")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `medication scheduler computes today or tomorrow trigger and posts discreet notification`() {
        val tz = TimeZone.getTimeZone("UTC")
        val morningNow = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 21, 7, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val meds = listOf(
            MedicationReminderEntity(
                id = "med_iron",
                name = "Iron",
                dosageOrNote = "With orange juice",
                localTime = "08:30",
                enabled = true,
                discreetNotification = true,
            ),
            MedicationReminderEntity(
                id = "med_paused",
                name = "Magnesium",
                dosageOrNote = "Evening",
                localTime = "21:00",
                enabled = false,
                discreetNotification = true,
            ),
        )

        val plan = ReminderSchedulerEngine.computeMedicationSchedulePlan(
            medications = meds,
            nowMillis = morningNow,
            timeZone = tz,
        )
        assertEquals(1, plan.size)
        assertEquals("med_iron", plan.first().medicationId)
        assertEquals("2026-11-21", plan.first().triggerIsoDate)
        assertEquals("08:30", plan.first().triggerTimeLabel)
        assertEquals(ReminderSchedulerEngine.ROUTE_MEDICATION_REMINDERS, plan.first().targetRoute)

        // Verify broadcast receiver posts discreet notification on CHANNEL_MEDICATION
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = Shadows.shadowOf(notificationManager)

        val intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
            putExtra(ReminderIntentExtras.EXTRA_REMINDER_KIND, ReminderIntentExtras.KIND_MEDICATION)
            putExtra(ReminderIntentExtras.EXTRA_MEDICATION_ID, "med_iron")
            putExtra(ReminderIntentExtras.EXTRA_TITLE, "Reminder: Iron")
            putExtra(ReminderIntentExtras.EXTRA_BODY, "Iron (With orange juice) — scheduled for 08:30.")
            putExtra(ReminderIntentExtras.EXTRA_DISCREET_TITLE, "CycleCare")
            putExtra(ReminderIntentExtras.EXTRA_DISCREET_BODY, "You have a health routine reminder")
            putExtra(ReminderIntentExtras.EXTRA_DISCREET_ENABLED, true)
            putExtra(ReminderIntentExtras.EXTRA_REMINDER_ROUTE, ReminderSchedulerEngine.ROUTE_MEDICATION_REMINDERS)
        }

        ReminderAlarmReceiver().onReceive(app, intent)
        ShadowLooper.idleMainLooper()

        val posted = shadowNotificationManager.allNotifications
        assertEquals(1, posted.size)
        val notif = posted.first()
        assertEquals(CycleCareNotificationHelper.CHANNEL_MEDICATION, notif.channelId)
        assertEquals(Notification.VISIBILITY_PRIVATE, notif.visibility)
        assertEquals("You have a health routine reminder", notif.publicVersion.extras.getString(Notification.EXTRA_TEXT))
    }

    @Test
    fun `ReminderSettingsScreen schedules toggles tests and deletes medication reminders in Room and AlarmManager`() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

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
                        onAddMedicationReminder = { name, note, time ->
                            viewModel.addMedicationReminder(name = name, dosageOrNote = note, localTime = time)
                        },
                        onToggleMedicationReminder = viewModel::toggleMedicationReminder,
                        onDeleteMedicationReminder = viewModel::deleteMedicationReminder,
                        onBack = {},
                    )
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading }

        composeRule.onNodeWithTag("medication_reminders_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("med_preset_iron").performScrollTo().performClick()
        composeRule.onNodeWithTag("medication_note_input").performScrollTo().performTextReplacement("After breakfast")
        composeRule.onNodeWithTag("medication_time_20_00").performScrollTo().performClick()
        composeRule.onNodeWithTag("medication_add_button").performScrollTo().performClick()

        waitForCondition {
            viewModel.uiState.value.medicationReminders.size == 1 &&
                viewModel.uiState.value.reminders.scheduledMedicationReminders.size == 1
        }

        val added = viewModel.uiState.value.medicationReminders.first()
        assertEquals("Iron", added.name)
        assertEquals("After breakfast", added.dosageOrNote)
        assertEquals("20:00", added.localTime)

        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)
        assertEquals(1, shadowAlarmManager.scheduledAlarms.size)

        // Export backup contains medicationReminders
        val jsonPayload = BackupExporter.buildPayload(
            format = ExportFormat.JSON,
            periods = emptyList(),
            dayLogs = emptyList(),
            symptoms = emptyList(),
            painLogs = emptyList(),
            remedySessions = emptyList(),
            preferredLanguageCode = "en",
            typicalCycleLengthDays = 28,
            typicalPeriodDurationDays = 5,
            regularity = CycleRegularity.REGULAR,
            exportedDateIso = "2026-11-22",
            medicationReminders = viewModel.uiState.value.medicationReminders,
        )
        val parsed = JSONObject(jsonPayload)
        assertEquals(1, parsed.getJSONArray("medicationReminders").length())

        // Test notification button works
        composeRule.onNodeWithTag("medication_test_${added.id}").performScrollTo().performClick()
        composeRule.waitForIdle()
        val notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(Shadows.shadowOf(notificationManager).allNotifications.isNotEmpty())

        // Toggling off cancels its AlarmManager schedule
        composeRule.onNodeWithTag("medication_toggle_${added.id}").performScrollTo().performClick()
        waitForCondition {
            viewModel.uiState.value.medicationReminders.firstOrNull()?.enabled == false &&
                shadowAlarmManager.scheduledAlarms.isEmpty()
        }

        // Deleting removes from Room
        composeRule.onNodeWithTag("medication_delete_${added.id}").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.medicationReminders.isEmpty() }
        assertTrue(runBlocking { repository.getAllMedicationRemindersOnce() }.isEmpty())
    }

    @Test
    fun `database migration 2 to 3 adds medication_reminders table cleanly`() {
        val dbFile = File(app.cacheDir, "cyclecare_migration_v2_v3_test.db").also {
            it.delete()
            tempDbFiles += it
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(app)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(2) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `app_profiles` (`id` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `preferredLanguage` TEXT NOT NULL, `timezone` TEXT NOT NULL, `onboardingCompleted` INTEGER NOT NULL, `welcomeCompleted` INTEGER NOT NULL, `typicalCycleLengthDays` INTEGER, `typicalPeriodDurationDays` INTEGER, `regularity` TEXT NOT NULL, `themeAppearance` TEXT NOT NULL, `ageBand` TEXT, PRIMARY KEY(`id`))",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `period_entries` (`id` TEXT NOT NULL, `startDate` TEXT NOT NULL, `endDate` TEXT, `status` TEXT NOT NULL, `notes` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_period_entries_startDate` ON `period_entries` (`startDate`)")
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `period_day_logs` (`id` TEXT NOT NULL, `periodEntryId` TEXT NOT NULL, `date` TEXT NOT NULL, `flow` TEXT NOT NULL, `notes` TEXT, PRIMARY KEY(`id`), FOREIGN KEY(`periodEntryId`) REFERENCES `period_entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_period_day_logs_periodEntryId` ON `period_day_logs` (`periodEntryId`)")
                            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_period_day_logs_date` ON `period_day_logs` (`date`)")
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `symptom_logs` (`id` TEXT NOT NULL, `date` TEXT NOT NULL, `recordedAt` INTEGER NOT NULL, `symptomCode` TEXT NOT NULL, `severity` INTEGER, `notes` TEXT, `tags` TEXT, PRIMARY KEY(`id`))",
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_symptom_logs_date` ON `symptom_logs` (`date`)")
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `pain_logs` (`id` TEXT NOT NULL, `date` TEXT NOT NULL, `recordedAt` INTEGER NOT NULL, `intensity` INTEGER NOT NULL, `location` TEXT NOT NULL, `painType` TEXT NOT NULL, `durationMinutes` INTEGER, `associatedSymptoms` TEXT, `notes` TEXT, PRIMARY KEY(`id`))",
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_pain_logs_date` ON `pain_logs` (`date`)")
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `remedy_sessions` (`id` TEXT NOT NULL, `date` TEXT NOT NULL, `remedyCode` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL, `painBefore` INTEGER NOT NULL, `painAfter` INTEGER NOT NULL, `feedback` TEXT NOT NULL, PRIMARY KEY(`id`))",
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_remedy_sessions_date` ON `remedy_sessions` (`date`)")
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `reminder_settings` (`id` TEXT NOT NULL, `reminderType` TEXT NOT NULL, `enabled` INTEGER NOT NULL, `localTime` TEXT NOT NULL, `leadDays` INTEGER NOT NULL, `discreetNotification` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `daily_habit_logs` (`date` TEXT NOT NULL, `waterMl` INTEGER NOT NULL, `waterGoalMl` INTEGER NOT NULL, `walkingSteps` INTEGER NOT NULL, `runningMinutes` INTEGER NOT NULL, `stretchingMinutes` INTEGER NOT NULL, `herbalTeaCount` INTEGER NOT NULL, `balancedMealsCount` INTEGER NOT NULL, `junkFoodCount` INTEGER NOT NULL, `highSugarCount` INTEGER NOT NULL, `caffeineCount` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`date`))",
                            )
                            db.execSQL(
                                "INSERT INTO `app_profiles` VALUES ('default_profile', 1000, 'en', 'UTC', 1, 1, 28, 5, 'REGULAR', 'SYSTEM', NULL)",
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    },
                )
                .build(),
        )
        helper.writableDatabase.close()
        helper.close()

        val migratedDb = Room.databaseBuilder(
            app,
            CycleCareDatabase::class.java,
            dbFile.absolutePath,
        )
            .addMigrations(*CycleCareDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val profile = migratedDb.appProfileDao().getProfileOnce()
            assertNotNull(profile)
            migratedDb.medicationReminderDao().upsertMedicationReminder(
                MedicationReminderEntity(
                    id = "med_1",
                    name = "Vitamin D",
                    dosageOrNote = "Morning",
                    localTime = "09:00",
                    enabled = true,
                    discreetNotification = true,
                ),
            )
            val saved = migratedDb.medicationReminderDao().getMedicationReminderById("med_1")
            assertNotNull(saved)
            assertEquals("Vitamin D", saved!!.name)
        }
        migratedDb.close()
    }
}
