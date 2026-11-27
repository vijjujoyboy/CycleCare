package com.example

import android.content.Context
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
import com.example.domain.ExportFormat
import com.example.domain.model.CycleRegularity
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.DailyHabitLogEntity
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.features.home.HomeScreen
import androidx.lifecycle.viewModelScope
import com.example.ui.theme.CycleCareTheme
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HydrationAndHabitsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository
    private lateinit var viewModel: CycleCareViewModel
    private val tempDbFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = CycleCareDatabase.buildInMemory(context)
        repository = CycleCareRepository(database)
        viewModel = CycleCareViewModel(repository)
    }

    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
        ShadowLooper.idleMainLooper()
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

    private fun renderHomeScreen() {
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
                        onAdjustHydrationMl = viewModel::adjustTodayHydration,
                        onSetHydrationMl = viewModel::setTodayHydrationMl,
                        onSetWaterGoalMl = viewModel::setTodayWaterGoal,
                        onAdjustSteps = viewModel::adjustTodayWalkingSteps,
                        onSetSteps = viewModel::setTodayWalkingSteps,
                        onAdjustRunningMinutes = viewModel::adjustTodayRunningMinutes,
                        onAdjustStretchingMinutes = viewModel::adjustTodayStretchingMinutes,
                        onAdjustHabitCounter = viewModel::adjustTodayHabitCounter,
                    )
                }
            }
        }
        waitForCondition { !viewModel.uiState.value.isLoading }
    }

    @Test
    fun `hydration widget logs water with one tap updates goal and persists to Room`() {
        renderHomeScreen()
        val todayIso = CycleCalculator.todayIsoLocal()

        composeRule.onNodeWithTag("home_hydration_widget_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("hydration_progress_text")
            .performScrollTo()
            .assertTextContains("0 / 8 glasses", substring = true)

        // Tap +1 glass (250 ml)
        composeRule.onNodeWithTag("hydration_add_glass_button").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.waterMl == 250 }

        // Tap +500 ml bottle -> 750 ml (3 glasses)
        composeRule.onNodeWithTag("hydration_add_bottle_button").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.waterMl == 750 }
        composeRule.onNodeWithTag("hydration_progress_text")
            .performScrollTo()
            .assertTextContains("750 / 2000 ml", substring = true)

        // Tap 6th glass droplet -> 1500 ml (6 glasses)
        composeRule.onNodeWithTag("hydration_glass_6").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.waterMl == 1500 }

        // Tap undo (-250 ml) -> 1250 ml
        composeRule.onNodeWithTag("hydration_undo_button").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.waterMl == 1250 }

        // Cycle goal chip from 2000 ml -> 2500 ml
        composeRule.onNodeWithTag("hydration_goal_chip").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.waterGoalMl == 2500 }

        val stored = runBlocking { database.dailyHabitDao().getHabitLogByDate(todayIso) }
        assertNotNull(stored)
        assertEquals(1250, stored!!.waterMl)
        assertEquals(2500, stored.waterGoalMl)
    }

    @Test
    fun `hydration widget includes step input running toggle and junk food toggle persisted to Room`() {
        renderHomeScreen()
        val todayIso = CycleCalculator.todayIsoLocal()

        composeRule.onNodeWithTag("hydration_daily_habits_section").performScrollTo().assertIsDisplayed()

        // Step count direct input + Set button + quick +1k button
        composeRule.onNodeWithTag("hydration_habit_steps_input")
            .performScrollTo()
            .performTextReplacement("4500")
        composeRule.onNodeWithTag("hydration_habit_steps_set_button").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.walkingSteps == 4500 }

        composeRule.onNodeWithTag("hydration_habit_steps_add_1k").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.walkingSteps == 5500 }
        composeRule.onNodeWithTag("hydration_habit_steps_value")
            .performScrollTo()
            .assertTextContains("5500 steps", substring = true)

        // Running toggle ON (sets 20 min) -> +15 min -> toggle OFF -> +15 min
        composeRule.onNodeWithTag("hydration_habit_running_toggle").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.runningMinutes == 20 }
        composeRule.onNodeWithTag("hydration_habit_run_add_15").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.runningMinutes == 35 }
        composeRule.onNodeWithTag("hydration_habit_running_toggle").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.runningMinutes == 0 }
        composeRule.onNodeWithTag("hydration_habit_run_add_15").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.runningMinutes == 15 }
        composeRule.onNodeWithTag("hydration_habit_running_value")
            .performScrollTo()
            .assertTextContains("15 min", substring = true)

        // Junk food toggle ON -> +1 serving -> -1 -> persists 1
        composeRule.onNodeWithTag("hydration_habit_junk_toggle").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.junkFoodCount == 1 }
        composeRule.onNodeWithTag("hydration_habit_junk_add").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.junkFoodCount == 2 }
        composeRule.onNodeWithTag("hydration_habit_junk_remove").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.junkFoodCount == 1 }
        composeRule.onNodeWithTag("hydration_habit_junk_value")
            .performScrollTo()
            .assertTextContains("1 logged", substring = true)

        val stored = runBlocking { database.dailyHabitDao().getHabitLogByDate(todayIso) }
        assertNotNull(stored)
        assertEquals(5500, stored!!.walkingSteps)
        assertEquals(15, stored.runningMinutes)
        assertEquals(1, stored.junkFoodCount)
    }

    @Test
    fun `period friendly habits card logs steps running stretch tea meals and trigger foods`() {
        renderHomeScreen()
        val todayIso = CycleCalculator.todayIsoLocal()

        composeRule.onNodeWithTag("home_daily_habits_card").performScrollTo().assertIsDisplayed()

        // Quick-add walking steps: +1000 then +2500 -> 3500 steps
        composeRule.onNodeWithTag("habit_steps_add_1k").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.walkingSteps == 1000 }

        composeRule.onNodeWithTag("habit_steps_add_2500").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.walkingSteps == 3500 }
        composeRule.onNodeWithTag("habit_steps_value")
            .performScrollTo()
            .assertTextContains("3500 steps", substring = true)

        // Open custom steps dialog and save 6200 steps
        composeRule.onNodeWithTag("habit_steps_custom_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("habit_steps_dialog_input").performTextReplacement("6200")
        composeRule.onNodeWithTag("habit_steps_dialog_confirm").performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.walkingSteps == 6200 }

        // Log running, stretch, herbal tea, iron-rich meal
        composeRule.onNodeWithTag("habit_run_add_15").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.runningMinutes == 15 }

        composeRule.onNodeWithTag("habit_stretch_add").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.stretchingMinutes == 10 }

        composeRule.onNodeWithTag("habit_tea_add").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.herbalTeaCount == 1 }

        composeRule.onNodeWithTag("habit_meal_add").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.balancedMealsCount == 1 }

        // Log junk food twice then undo once -> 1
        composeRule.onNodeWithTag("habit_junk_add").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.junkFoodCount == 1 }
        composeRule.onNodeWithTag("habit_junk_add").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.junkFoodCount == 2 }
        composeRule.onNodeWithTag("habit_junk_undo").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.junkFoodCount == 1 }

        // Log sugary snack + caffeine
        composeRule.onNodeWithTag("habit_sugar_add").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.highSugarCount == 1 }
        composeRule.onNodeWithTag("habit_caffeine_add").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.todayHabitLog.caffeineCount == 1 }

        composeRule.onNodeWithTag("home_habits_summary_note")
            .performScrollTo()
            .assertTextContains("6200 steps", substring = true)
            .assertTextContains("1 junk food", substring = true)

        val stored = runBlocking { database.dailyHabitDao().getHabitLogByDate(todayIso) }
        assertNotNull(stored)
        assertEquals(6200, stored!!.walkingSteps)
        assertEquals(15, stored.runningMinutes)
        assertEquals(10, stored.stretchingMinutes)
        assertEquals(1, stored.herbalTeaCount)
        assertEquals(1, stored.balancedMealsCount)
        assertEquals(1, stored.junkFoodCount)
        assertEquals(1, stored.highSugarCount)
        assertEquals(1, stored.caffeineCount)
    }

    @Test
    fun `backup exporter includes daily habits and deleteAllLocalData clears habit logs`() {
        val todayIso = CycleCalculator.todayIsoLocal()
        runBlocking {
            database.dailyHabitDao().upsertHabitLog(
                DailyHabitLogEntity(
                    date = todayIso,
                    waterMl = 1750,
                    waterGoalMl = 2000,
                    walkingSteps = 7400,
                    runningMinutes = 25,
                    stretchingMinutes = 10,
                    herbalTeaCount = 2,
                    balancedMealsCount = 2,
                    junkFoodCount = 1,
                    highSugarCount = 0,
                    caffeineCount = 1,
                ),
            )
        }

        val logs = runBlocking { repository.getAllHabitLogsOnce() }
        assertEquals(1, logs.size)

        val summary = BackupExporter.summarize(
            periods = emptyList(),
            dayLogs = emptyList(),
            symptoms = emptyList(),
            painLogs = emptyList(),
            remedySessions = emptyList(),
            dailyHabitLogs = logs,
        )
        assertEquals(1, summary.habitLogCount)
        assertEquals(1, summary.totalRecordCount)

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
            exportedDateIso = todayIso,
            dailyHabitLogs = logs,
        )
        val parsed = JSONObject(jsonPayload)
        val habitArray = parsed.getJSONArray("dailyHabitLogs")
        assertEquals(1, habitArray.length())
        assertEquals(1750, habitArray.getJSONObject(0).getInt("waterMl"))
        assertEquals(7400, habitArray.getJSONObject(0).getInt("walkingSteps"))
        assertEquals(1, habitArray.getJSONObject(0).getInt("junkFoodCount"))

        val csvPayload = BackupExporter.buildPayload(
            format = ExportFormat.CSV,
            periods = emptyList(),
            dayLogs = emptyList(),
            symptoms = emptyList(),
            painLogs = emptyList(),
            remedySessions = emptyList(),
            preferredLanguageCode = "en",
            typicalCycleLengthDays = 28,
            typicalPeriodDurationDays = 5,
            regularity = CycleRegularity.REGULAR,
            exportedDateIso = todayIso,
            dailyHabitLogs = logs,
        )
        assertTrue(csvPayload.contains("daily_habit,$todayIso"))
        assertTrue(csvPayload.contains("water=1750ml/2000ml"))
        assertTrue(csvPayload.contains("steps=7400"))

        viewModel.deleteAllLocalData()
        waitForCondition {
            runBlocking { database.dailyHabitDao().getHabitLogByDate(todayIso) == null }
        }
        assertNull(runBlocking { database.dailyHabitDao().getHabitLogByDate(todayIso) })
    }

    @Test
    fun `database migration 1 to 2 creates daily_habit_logs table cleanly`() {
        val dbFile = File(context.cacheDir, "cyclecare_migration_test.db").also {
            it.delete()
            tempDbFiles += it
        }

        // Create a version-1 SQLite schema without daily_habit_logs
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(1) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `app_profiles` (`id` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `preferredLanguage` TEXT NOT NULL, `timezone` TEXT NOT NULL, `onboardingCompleted` INTEGER NOT NULL, `welcomeCompleted` INTEGER NOT NULL, `typicalCycleLengthDays` INTEGER, `typicalPeriodDurationDays` INTEGER, `regularity` TEXT NOT NULL, `themeAppearance` TEXT NOT NULL, `ageBand` TEXT, PRIMARY KEY(`id`))",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `period_entries` (`id` TEXT NOT NULL, `startDate` TEXT NOT NULL, `endDate` TEXT, `status` TEXT NOT NULL, `notes` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                            )
                            db.execSQL(
                                "CREATE INDEX IF NOT EXISTS `index_period_entries_startDate` ON `period_entries` (`startDate`)",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `period_day_logs` (`id` TEXT NOT NULL, `periodEntryId` TEXT NOT NULL, `date` TEXT NOT NULL, `flow` TEXT NOT NULL, `notes` TEXT, PRIMARY KEY(`id`), FOREIGN KEY(`periodEntryId`) REFERENCES `period_entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                            )
                            db.execSQL(
                                "CREATE INDEX IF NOT EXISTS `index_period_day_logs_periodEntryId` ON `period_day_logs` (`periodEntryId`)",
                            )
                            db.execSQL(
                                "CREATE UNIQUE INDEX IF NOT EXISTS `index_period_day_logs_date` ON `period_day_logs` (`date`)",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `symptom_logs` (`id` TEXT NOT NULL, `date` TEXT NOT NULL, `recordedAt` INTEGER NOT NULL, `symptomCode` TEXT NOT NULL, `severity` INTEGER, `notes` TEXT, `tags` TEXT, PRIMARY KEY(`id`))",
                            )
                            db.execSQL(
                                "CREATE INDEX IF NOT EXISTS `index_symptom_logs_date` ON `symptom_logs` (`date`)",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `pain_logs` (`id` TEXT NOT NULL, `date` TEXT NOT NULL, `recordedAt` INTEGER NOT NULL, `intensity` INTEGER NOT NULL, `location` TEXT NOT NULL, `painType` TEXT NOT NULL, `durationMinutes` INTEGER, `associatedSymptoms` TEXT, `notes` TEXT, PRIMARY KEY(`id`))",
                            )
                            db.execSQL(
                                "CREATE INDEX IF NOT EXISTS `index_pain_logs_date` ON `pain_logs` (`date`)",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `remedy_sessions` (`id` TEXT NOT NULL, `date` TEXT NOT NULL, `remedyCode` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL, `painBefore` INTEGER NOT NULL, `painAfter` INTEGER NOT NULL, `feedback` TEXT NOT NULL, PRIMARY KEY(`id`))",
                            )
                            db.execSQL(
                                "CREATE INDEX IF NOT EXISTS `index_remedy_sessions_date` ON `remedy_sessions` (`date`)",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `reminder_settings` (`id` TEXT NOT NULL, `reminderType` TEXT NOT NULL, `enabled` INTEGER NOT NULL, `localTime` TEXT NOT NULL, `leadDays` INTEGER NOT NULL, `discreetNotification` INTEGER NOT NULL, PRIMARY KEY(`id`))",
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
            context,
            CycleCareDatabase::class.java,
            dbFile.absolutePath,
        )
            .addMigrations(*CycleCareDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val profile = migratedDb.appProfileDao().getProfileOnce()
            assertNotNull(profile)
            migratedDb.dailyHabitDao().upsertHabitLog(
                DailyHabitLogEntity(
                    date = "2026-11-21",
                    waterMl = 500,
                    walkingSteps = 4200,
                ),
            )
            val saved = migratedDb.dailyHabitDao().getHabitLogByDate("2026-11-21")
            assertNotNull(saved)
            assertEquals(500, saved!!.waterMl)
            assertEquals(4200, saved.walkingSteps)
        }
        migratedDb.close()
    }
}
