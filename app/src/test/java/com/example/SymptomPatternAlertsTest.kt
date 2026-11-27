package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareViewModel
import com.example.domain.AlertUrgency
import com.example.domain.CycleCalculator
import com.example.domain.DetectedSymptomAlert
import com.example.domain.ReminderSchedulerEngine
import com.example.domain.SymptomPatternAlertEngine
import com.example.domain.SymptomPatternRule
import com.example.domain.model.SymptomCategory
import com.example.features.home.HomeScreen
import com.example.features.insights.InsightsScreen
import com.example.features.settings.ReminderSettingsScreen
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.PainLogEntity
import com.example.infrastructure.database.PeriodDayLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.SymptomLogEntity
import com.example.infrastructure.notifications.AndroidPatternAlertNotifier
import com.example.infrastructure.notifications.CycleCareNotificationHelper
import com.example.infrastructure.notifications.PatternAlertNotifier
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.ui.theme.CycleCareTheme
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SymptomPatternAlertsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository
    private val tempDbFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        database = CycleCareDatabase.buildInMemory(app)
        repository = CycleCareRepository(database)
    }

    @After
    fun tearDown() {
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
    fun `pattern engine stays quiet for normal regular cycles and mild symptoms`() {
        val today = "2026-11-22"
        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-09-20", endDate = "2026-09-24"),
            PeriodEntryEntity(id = "p2", startDate = "2026-10-18", endDate = "2026-10-22"),
            PeriodEntryEntity(id = "p3", startDate = "2026-11-15", endDate = "2026-11-19"),
        )
        val dayLogs = listOf(
            PeriodDayLogEntity(id = "d1", periodEntryId = "p2", date = "2026-10-18", flow = "medium"),
            PeriodDayLogEntity(id = "d2", periodEntryId = "p3", date = "2026-11-15", flow = "medium"),
        )
        val symptoms = listOf(
            SymptomLogEntity(id = "s1", date = "2026-10-18", symptomCode = SymptomCategory.CRAMPS.name, severity = 3),
            SymptomLogEntity(id = "s2", date = "2026-11-15", symptomCode = SymptomCategory.CRAMPS.name, severity = 4),
            SymptomLogEntity(id = "s3", date = "2026-11-16", symptomCode = SymptomCategory.FATIGUE.name, severity = 4),
        )

        val alerts = SymptomPatternAlertEngine.detectAlerts(
            periods = periods,
            dayLogs = dayLogs,
            symptoms = symptoms,
            painLogs = emptyList(),
            todayIso = today,
        )
        assertTrue("Expected no alerts for regular mild history, got $alerts", alerts.isEmpty())
    }

    @Test
    fun `pattern engine detects recurring severe pain heavy bleeding systemic cluster irregular cycles and escalating severity`() {
        val today = "2026-11-22"
        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-07-01", endDate = "2026-07-09"), // 9 days (prolonged)
            PeriodEntryEntity(id = "p2", startDate = "2026-08-25", endDate = "2026-09-02"), // 55d cycle, 9 days (prolonged)
            PeriodEntryEntity(id = "p3", startDate = "2026-09-12", endDate = "2026-09-16"), // 18d short cycle
            PeriodEntryEntity(id = "p4", startDate = "2026-11-10", endDate = "2026-11-15"), // 59d cycle
        )
        val dayLogs = listOf(
            PeriodDayLogEntity(id = "h1", periodEntryId = "p3", date = "2026-09-12", flow = "heavy"),
            PeriodDayLogEntity(id = "h2", periodEntryId = "p3", date = "2026-09-13", flow = "heavy"),
            PeriodDayLogEntity(id = "h3", periodEntryId = "p4", date = "2026-11-10", flow = "heavy"),
            PeriodDayLogEntity(id = "h4", periodEntryId = "p4", date = "2026-11-11", flow = "heavy"),
            PeriodDayLogEntity(id = "sp1", periodEntryId = "p3", date = "2026-09-25", flow = "spotting"),
            PeriodDayLogEntity(id = "sp2", periodEntryId = "p4", date = "2026-10-08", flow = "spotting"),
            PeriodDayLogEntity(id = "sp3", periodEntryId = "p4", date = "2026-10-24", flow = "spotting"),
        )
        val symptoms = listOf(
            // Baseline mild in Sep
            SymptomLogEntity(id = "b1", date = "2026-09-12", symptomCode = SymptomCategory.CRAMPS.name, severity = 3),
            SymptomLogEntity(id = "b2", date = "2026-09-13", symptomCode = SymptomCategory.FATIGUE.name, severity = 3),
            SymptomLogEntity(id = "b3", date = "2026-09-14", symptomCode = SymptomCategory.MOOD.name, severity = 3),
            // Persistent fatigue >= 6/10 across Sep, Oct, Nov (6 distinct days)
            SymptomLogEntity(id = "f1", date = "2026-09-18", symptomCode = SymptomCategory.FATIGUE.name, severity = 6),
            SymptomLogEntity(id = "f2", date = "2026-09-19", symptomCode = SymptomCategory.FATIGUE.name, severity = 6),
            SymptomLogEntity(id = "f3", date = "2026-10-12", symptomCode = SymptomCategory.FATIGUE.name, severity = 6),
            SymptomLogEntity(id = "f4", date = "2026-11-09", symptomCode = SymptomCategory.FATIGUE.name, severity = 7),
            SymptomLogEntity(id = "f5", date = "2026-11-10", symptomCode = SymptomCategory.FATIGUE.name, severity = 8),
            SymptomLogEntity(id = "f6", date = "2026-11-11", symptomCode = SymptomCategory.FATIGUE.name, severity = 8),
            // Recurring severe cramps across Oct + Nov
            SymptomLogEntity(id = "c1", date = "2026-10-10", symptomCode = SymptomCategory.CRAMPS.name, severity = 8),
            SymptomLogEntity(id = "c2", date = "2026-11-10", symptomCode = SymptomCategory.CRAMPS.name, severity = 9),
        )
        val painLogs = listOf(
            PainLogEntity(
                id = "pl1",
                date = "2026-11-11",
                intensity = 9,
                location = "LOWER_ABDOMEN",
                painType = "CRAMPING",
            ),
        )

        val alerts = SymptomPatternAlertEngine.detectAlerts(
            periods = periods,
            dayLogs = dayLogs,
            symptoms = symptoms,
            painLogs = painLogs,
            todayIso = today,
        )

        val rules = alerts.map { it.rule }.toSet()
        assertTrue(SymptomPatternRule.RECURRING_SEVERE_PAIN in rules)
        assertTrue(SymptomPatternRule.PROLONGED_OR_HEAVY_BLEEDING in rules)
        assertTrue(SymptomPatternRule.RECURRING_SYSTEMIC_SYMPTOMS in rules)
        assertTrue(SymptomPatternRule.IRREGULAR_CYCLE_OR_SPOTTING in rules)
        assertTrue(SymptomPatternRule.ESCALATING_SYMPTOM_SEVERITY in rules)
        assertTrue(alerts.all { it.consultationAdvice.contains("healthcare", ignoreCase = true) || it.consultationAdvice.contains("doctor", ignoreCase = true) })
    }

    @Test
    fun `pattern alert notification posts discreetly on CHANNEL_PATTERN_ALERTS and deduplicates per fingerprint`() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = Shadows.shadowOf(notificationManager)

        val deliveredAlerts = mutableListOf<DetectedSymptomAlert>()
        val realNotifier = AndroidPatternAlertNotifier(app)
        val trackingNotifier = object : PatternAlertNotifier {
            override fun notifyPatternAlert(alert: DetectedSymptomAlert, discreetEnabled: Boolean): Boolean {
                val posted = realNotifier.notifyPatternAlert(alert, discreetEnabled)
                if (posted) deliveredAlerts += alert
                return posted
            }
        }

        val viewModel = CycleCareViewModel(
            repository = repository,
            patternAlertNotifier = trackingNotifier,
        )

        val today = CycleCalculator.todayIsoLocal()
        val d1 = CycleCalculator.addDays(today, -35)!!
        val d2 = CycleCalculator.addDays(today, -7)!!

        runBlocking {
            database.symptomDao().upsertSymptoms(
                listOf(
                    SymptomLogEntity(id = "s1", date = d1, symptomCode = SymptomCategory.CRAMPS.name, severity = 8),
                    SymptomLogEntity(id = "s2", date = d2, symptomCode = SymptomCategory.CRAMPS.name, severity = 9),
                    SymptomLogEntity(id = "s3", date = today, symptomCode = SymptomCategory.CRAMPS.name, severity = 8),
                ),
            )
        }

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
                        onAcknowledgePatternAlert = viewModel::acknowledgePatternAlert,
                    )
                }
            }
        }

        waitForCondition {
            !viewModel.uiState.value.isLoading &&
                viewModel.uiState.value.activePatternAlerts.any { it.rule == SymptomPatternRule.RECURRING_SEVERE_PAIN } &&
                deliveredAlerts.isNotEmpty()
        }

        // System notification was posted on CHANNEL_PATTERN_ALERTS with discreet lock screen text
        assertEquals(1, deliveredAlerts.size)
        val postedNotifs = shadowNotificationManager.allNotifications
        assertEquals(1, postedNotifs.size)
        val notif = postedNotifs.first()
        assertEquals(CycleCareNotificationHelper.CHANNEL_PATTERN_ALERTS, notif.channelId)
        assertEquals(Notification.VISIBILITY_PRIVATE, notif.visibility)
        assertEquals("You have a symptom pattern update to review", notif.publicVersion.extras.getString(Notification.EXTRA_TEXT))

        // Home banner is displayed
        composeRule.onNodeWithTag("home_pattern_alert_banner").assertIsDisplayed()

        // Logging an unrelated mild symptom does NOT re-trigger duplicate notification for unchanged pain fingerprint
        runBlocking {
            database.symptomDao().upsertSymptom(
                SymptomLogEntity(id = "s4", date = today, symptomCode = SymptomCategory.ENERGY.name, severity = 3),
            )
        }
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        assertEquals(1, deliveredAlerts.size)

        // Marking reviewed on Home dismisses the banner and persists in Room
        composeRule.onNodeWithTag("home_pattern_alert_dismiss_button").performClick()
        waitForCondition { viewModel.uiState.value.activePatternAlerts.isEmpty() }
        assertEquals(1, viewModel.uiState.value.dismissedPatternAlerts.size)
    }

    @Test
    fun `InsightsScreen displays active pattern alert guidance supports review and restore and ReminderSettingsScreen toggles notifications`() {
        val viewModel = CycleCareViewModel(repository = repository)
        val today = CycleCalculator.todayIsoLocal()
        val d1 = CycleCalculator.addDays(today, -36)!!
        val d2 = CycleCalculator.addDays(today, -6)!!

        runBlocking {
            database.symptomDao().upsertSymptoms(
                listOf(
                    SymptomLogEntity(id = "s1", date = d1, symptomCode = SymptomCategory.CRAMPS.name, severity = 8),
                    SymptomLogEntity(id = "s2", date = d2, symptomCode = SymptomCategory.CRAMPS.name, severity = 8),
                    SymptomLogEntity(id = "s3", date = today, symptomCode = SymptomCategory.CRAMPS.name, severity = 9),
                ),
            )
        }

        var exportTapped = false
        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    InsightsScreen(
                        uiState = uiState,
                        onAcknowledgePatternAlert = viewModel::acknowledgePatternAlert,
                        onRestorePatternAlerts = viewModel::restoreDismissedPatternAlerts,
                        onOpenExport = { exportTapped = true },
                    )
                }
            }
        }

        waitForCondition {
            !viewModel.uiState.value.isLoading &&
                viewModel.uiState.value.activePatternAlerts.isNotEmpty()
        }

        composeRule.onNodeWithTag("pattern_alerts_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("pattern_alert_card_recurring_severe_pain")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("pattern_alert_consult_recurring_severe_pain")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("healthcare professional", substring = true)

        composeRule.onNodeWithTag("pattern_alert_export_recurring_severe_pain")
            .performScrollTo()
            .performClick()
        assertTrue(exportTapped)

        composeRule.onNodeWithTag("pattern_alert_dismiss_recurring_severe_pain")
            .performScrollTo()
            .performClick()

        waitForCondition { viewModel.uiState.value.activePatternAlerts.isEmpty() }
        composeRule.onNodeWithTag("pattern_alerts_empty_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("pattern_alerts_restore_button").performScrollTo().performClick()

        waitForCondition { viewModel.uiState.value.activePatternAlerts.isNotEmpty() }
        composeRule.onNodeWithTag("pattern_alert_card_recurring_severe_pain")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `ReminderSettingsScreen toggles automated pattern alerts setting in Room`() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val viewModel = CycleCareViewModel(repository = repository)

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    ReminderSettingsScreen(
                        reminders = uiState.reminders,
                        onToggleReminder = viewModel::updateReminderToggle,
                        onTogglePatternAlerts = viewModel::updatePatternAlertsEnabled,
                        onBack = {},
                    )
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading }
        assertTrue(viewModel.uiState.value.patternAlertsEnabled)

        composeRule.onNodeWithTag("reminder_pattern_alerts_switch")
            .performScrollTo()
            .performClick()

        waitForCondition { !viewModel.uiState.value.patternAlertsEnabled }
        assertFalse(runBlocking { repository.getProfileOnce()?.patternAlertsEnabled ?: true })
    }

    @Test
    fun `database migration 3 to 4 adds patternAlertsEnabled and symptom_pattern_alerts cleanly`() {
        val dbFile = File(app.cacheDir, "cyclecare_migration_v3_v4_test.db").also {
            it.delete()
            tempDbFiles += it
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(app)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(3) {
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
                                "CREATE TABLE IF NOT EXISTS `medication_reminders` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `dosageOrNote` TEXT NOT NULL, `localTime` TEXT NOT NULL, `enabled` INTEGER NOT NULL, `discreetNotification` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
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
            assertTrue(profile!!.patternAlertsEnabled)

            val repo = CycleCareRepository(migratedDb)
            val alert = DetectedSymptomAlert(
                rule = SymptomPatternRule.RECURRING_SEVERE_PAIN,
                fingerprint = "fp1",
                urgency = AlertUrgency.CONSULT_PROFESSIONAL,
                title = "Recurring pain",
                summary = "Summary",
                consultationAdvice = "Consult a doctor",
                evidenceDates = listOf("2026-11-01", "2026-11-20"),
                latestDateIso = "2026-11-20",
            )
            val newlyNotified = repo.syncDetectedPatternAlerts(listOf(alert))
            assertEquals(1, newlyNotified.size)
            val saved = migratedDb.symptomPatternAlertDao().getAlertByRuleId(SymptomPatternRule.RECURRING_SEVERE_PAIN.name)
            assertNotNull(saved)
            assertEquals("fp1", saved!!.lastFingerprint)
        }
        migratedDb.close()
    }
}
