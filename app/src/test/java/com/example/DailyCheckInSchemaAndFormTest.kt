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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareViewModel
import com.example.domain.model.DailyEnergyLevel
import com.example.domain.model.DailyFlowLevel
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.FlowIntensity
import com.example.domain.model.SymptomCategory
import com.example.features.wellness.DailySymptomBottomSheet
import com.example.features.wellness.SymptomLogScreen
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.DailySymptomCheckInEntity
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.infrastructure.repositories.PersistenceResult
import com.example.ui.theme.CycleCareTheme
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class DailyCheckInSchemaAndFormTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository
    private var viewModel: CycleCareViewModel? = null
    private val tempDbFiles = mutableListOf<File>()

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
    fun `repository saves updates deletes daily check-in and syncs matching period day flow`() {
        runBlocking {
            val periodId = (repository.createOrUpdatePeriodEntry(
                startDate = "2026-11-20",
                endDate = "2026-11-24",
                isOngoing = false,
                initialFlow = FlowIntensity.LIGHT,
                notes = null,
            ) as PersistenceResult.Success).data

            val saveRes = repository.saveDailyCheckIn(
                date = "2026-11-21",
                mood = DailyMoodOption.SENSITIVE,
                flowLevel = DailyFlowLevel.HEAVY,
                categories = setOf(SymptomCategory.CRAMPS, SymptomCategory.BLOATING),
                discomfortLevel = 7,
                notes = "Strong cramps after lunch",
            )
            assertTrue(saveRes is PersistenceResult.Success)

            val savedCheckIn = repository.getDailyCheckInOnce("2026-11-21")
            assertNotNull(savedCheckIn)
            assertEquals(DailyMoodOption.SENSITIVE.name, savedCheckIn!!.mood)
            assertEquals(DailyFlowLevel.HEAVY.name, savedCheckIn.flowIntensity)
            assertEquals(7, savedCheckIn.discomfortLevel)
            assertTrue(savedCheckIn.discomfortTagsCsv.contains(SymptomCategory.CRAMPS.name))
            assertTrue(savedCheckIn.discomfortTagsCsv.contains(SymptomCategory.BLOATING.name))
            assertEquals("Strong cramps after lunch", savedCheckIn.notes)

            val syncedDayLog = database.periodDao().getDayLogByDate("2026-11-21")
            assertNotNull(syncedDayLog)
            assertEquals(periodId, syncedDayLog!!.periodEntryId)
            assertEquals("heavy", syncedDayLog.flow)

            val symptomLogs = repository.getAllSymptomsOnce().filter { it.date == "2026-11-21" }
            assertEquals(2, symptomLogs.size)

            repository.deleteDailyCheckIn("2026-11-21")
            assertNull(repository.getDailyCheckInOnce("2026-11-21"))
        }
    }

    @Test
    fun `symptom log screen logs mood flow physical discomfort edits and deletes check-in in Room`() {
        val vm = CycleCareViewModel(repository).also { viewModel = it }
        composeRule.setContent {
            val uiState by vm.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    SymptomLogScreen(
                        draft = uiState.symptomDraft,
                        savedSymptoms = uiState.symptoms,
                        onUpdateDate = vm::updateSymptomDate,
                        onToggleCategory = vm::toggleSymptomCategory,
                        onUpdateSeverity = vm::updateSymptomSeverity,
                        onUpdateNotes = vm::updateSymptomNotes,
                        onSave = vm::saveSymptomLog,
                        onDeleteSymptom = vm::deleteSymptomLog,
                        onBack = {},
                        savedCheckIns = uiState.dailyCheckIns,
                        onSelectMood = vm::selectSymptomMood,
                        onSelectEnergy = vm::selectSymptomEnergy,
                        onSelectFlow = vm::selectSymptomFlow,
                        onEditCheckIn = vm::loadCheckInIntoDraft,
                        onDeleteCheckIn = vm::deleteDailyCheckIn,
                    )
                }
            }
        }

        waitForCondition { !vm.uiState.value.isLoading }

        composeRule.onNodeWithTag("symptom_date_input")
            .performScrollTo()
            .performTextReplacement("2026-11-22")

        // Empty save displays validation error
        composeRule.onNodeWithTag("symptom_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("symptom_form_error").performScrollTo().assertIsDisplayed()

        // Pick Mood, Energy, Flow Intensity, Physical Sensations, and Notes
        composeRule.onNodeWithTag("symptom_mood_chip_anxious").performScrollTo().performClick()
        composeRule.onNodeWithTag("symptom_energy_chip_energized").performScrollTo().performClick()
        composeRule.onNodeWithTag("symptom_flow_chip_medium").performScrollTo().performClick()
        composeRule.onNodeWithTag("symptom_chip_cramps").performScrollTo().performClick()
        composeRule.onNodeWithTag("symptom_chip_back_pain").performScrollTo().performClick()
        composeRule.onNodeWithTag("symptom_notes_input")
            .performScrollTo()
            .performTextInput("Lower back ache and medium flow")

        composeRule.onNodeWithTag("symptom_save_button").performScrollTo().performClick()

        waitForCondition {
            runBlocking { repository.dailyCheckInsFlow.first().isNotEmpty() }
        }

        val checkIn = runBlocking { repository.getDailyCheckInOnce("2026-11-22") }
        assertNotNull(checkIn)
        assertEquals(DailyMoodOption.ANXIOUS.name, checkIn!!.mood)
        assertEquals(DailyEnergyLevel.ENERGIZED.name, checkIn.energyLevel)
        assertEquals(DailyFlowLevel.MEDIUM.name, checkIn.flowIntensity)
        assertEquals("Lower back ache and medium flow", checkIn.notes)
        assertTrue(checkIn.discomfortTagsCsv.contains(SymptomCategory.CRAMPS.name))
        assertTrue(checkIn.discomfortTagsCsv.contains(SymptomCategory.BACK_PAIN.name))

        composeRule.onNodeWithTag("symptom_saved_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("symptom_history_2026-11-22_checkin_summary_card")
            .performScrollTo()
            .assertIsDisplayed()

        // Load saved check-in back into form via Edit button and update mood & energy
        composeRule.onNodeWithTag("symptom_history_2026-11-22_edit_checkin_button")
            .performScrollTo()
            .performClick()
        waitForCondition {
            vm.uiState.value.symptomDraft.selectedMood == DailyMoodOption.ANXIOUS &&
                vm.uiState.value.symptomDraft.selectedEnergy == DailyEnergyLevel.ENERGIZED
        }

        composeRule.onNodeWithTag("symptom_mood_chip_calm").performScrollTo().performClick()
        composeRule.onNodeWithTag("symptom_energy_chip_steady").performScrollTo().performClick()
        composeRule.onNodeWithTag("symptom_save_button").performScrollTo().performClick()

        waitForCondition {
            val updated = runBlocking { repository.getDailyCheckInOnce("2026-11-22") }
            updated?.mood == DailyMoodOption.CALM.name &&
                updated.energyLevel == DailyEnergyLevel.STEADY.name
        }

        // Delete check-in from history card
        composeRule.onNodeWithTag("symptom_history_2026-11-22_delete_checkin_button")
            .performScrollTo()
            .performClick()
        waitForCondition {
            runBlocking { repository.dailyCheckInsFlow.first().isEmpty() }
        }
    }

    @Test
    fun `bottom sheet logs mood and flow intensity directly into Room daily check-ins`() {
        val vm = CycleCareViewModel(repository).also { viewModel = it }
        vm.selectCalendarDay(18)
        val expectedIso = vm.selectedIsoDate()
        vm.openSymptomSheetForDate(expectedIso)

        composeRule.setContent {
            val uiState by vm.uiState.collectAsState()
            CycleCareTheme {
                if (uiState.isSymptomSheetOpen) {
                    DailySymptomBottomSheet(
                        selectedDateIso = uiState.symptomDraft.date,
                        draft = uiState.symptomDraft,
                        existingSymptomsForDate = uiState.symptoms.filter { it.date == uiState.symptomDraft.date },
                        onToggleCategory = vm::toggleSymptomCategory,
                        onUpdateSeverity = vm::updateSymptomSeverity,
                        onUpdateNotes = vm::updateSymptomNotes,
                        onSave = vm::saveSymptomLog,
                        onDeleteSymptom = vm::deleteSymptomLog,
                        onDismiss = vm::closeSymptomSheet,
                        onSelectMood = vm::selectSymptomMood,
                        onSelectFlow = vm::selectSymptomFlow,
                        existingCheckInForDate = uiState.dailyCheckIns.firstOrNull { it.date == uiState.symptomDraft.date },
                        onEditCheckIn = vm::loadCheckInIntoDraft,
                        onDeleteCheckIn = vm::deleteDailyCheckIn,
                    )
                }
            }
        }

        waitForCondition { !vm.uiState.value.isLoading }

        composeRule.onNodeWithTag("symptom_sheet_mood_chip_happy").performScrollTo().performClick()
        composeRule.onNodeWithTag("symptom_sheet_flow_chip_spotting").performScrollTo().performClick()
        composeRule.onNodeWithTag("symptom_sheet_chip_bloating").performScrollTo().performClick()
        composeRule.onNodeWithTag("symptom_sheet_save_button").performScrollTo().performClick()

        waitForCondition {
            runBlocking { repository.getDailyCheckInOnce(expectedIso) != null }
        }

        composeRule.onNodeWithTag("symptom_sheet_checkin_summary_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("symptom_sheet_checkin_summary_title")
            .assertTextContains(expectedIso, substring = true)
    }

    @Test
    fun `room migration 5 to 6 creates daily_symptom_check_ins and preserves existing v5 profile`() {
        val dbFile = File.createTempFile("cyclecare_v5_test", ".db", app.cacheDir).also {
            tempDbFiles += it
        }
        dbFile.delete()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(app)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(5) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `app_profiles` (
                                    `id` TEXT NOT NULL PRIMARY KEY,
                                    `createdAt` INTEGER NOT NULL,
                                    `preferredLanguage` TEXT NOT NULL,
                                    `timezone` TEXT NOT NULL,
                                    `onboardingCompleted` INTEGER NOT NULL,
                                    `welcomeCompleted` INTEGER NOT NULL,
                                    `typicalCycleLengthDays` INTEGER,
                                    `typicalPeriodDurationDays` INTEGER,
                                    `regularity` TEXT NOT NULL,
                                    `themeAppearance` TEXT NOT NULL,
                                    `ageBand` TEXT,
                                    `patternAlertsEnabled` INTEGER NOT NULL DEFAULT 1,
                                    `themePalette` TEXT NOT NULL DEFAULT 'PLUM_IVORY',
                                    `profileIconId` TEXT NOT NULL DEFAULT 'BLOOM',
                                    `profilePhotoUri` TEXT
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `period_entries` (`id` TEXT NOT NULL PRIMARY KEY, `startDate` TEXT NOT NULL, `endDate` TEXT, `status` TEXT NOT NULL, `notes` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_period_entries_startDate` ON `period_entries` (`startDate`)")
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `period_day_logs` (`id` TEXT NOT NULL PRIMARY KEY, `periodEntryId` TEXT NOT NULL, `date` TEXT NOT NULL, `flow` TEXT NOT NULL, `notes` TEXT, FOREIGN KEY(`periodEntryId`) REFERENCES `period_entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_period_day_logs_periodEntryId` ON `period_day_logs` (`periodEntryId`)")
                            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_period_day_logs_date` ON `period_day_logs` (`date`)")
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `symptom_logs` (`id` TEXT NOT NULL PRIMARY KEY, `date` TEXT NOT NULL, `recordedAt` INTEGER NOT NULL, `symptomCode` TEXT NOT NULL, `severity` INTEGER, `notes` TEXT, `tags` TEXT)",
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_symptom_logs_date` ON `symptom_logs` (`date`)")
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `pain_logs` (`id` TEXT NOT NULL PRIMARY KEY, `date` TEXT NOT NULL, `recordedAt` INTEGER NOT NULL, `intensity` INTEGER NOT NULL, `location` TEXT NOT NULL, `painType` TEXT NOT NULL, `durationMinutes` INTEGER, `associatedSymptoms` TEXT, `notes` TEXT)",
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_pain_logs_date` ON `pain_logs` (`date`)")
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `remedy_sessions` (`id` TEXT NOT NULL PRIMARY KEY, `date` TEXT NOT NULL, `remedyCode` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL, `painBefore` INTEGER NOT NULL, `painAfter` INTEGER NOT NULL, `feedback` TEXT NOT NULL)",
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_remedy_sessions_date` ON `remedy_sessions` (`date`)")
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `reminder_settings` (`id` TEXT NOT NULL PRIMARY KEY, `reminderType` TEXT NOT NULL, `enabled` INTEGER NOT NULL, `localTime` TEXT NOT NULL, `leadDays` INTEGER NOT NULL, `discreetNotification` INTEGER NOT NULL)",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `daily_habit_logs` (`date` TEXT NOT NULL PRIMARY KEY, `waterMl` INTEGER NOT NULL, `waterGoalMl` INTEGER NOT NULL, `walkingSteps` INTEGER NOT NULL, `runningMinutes` INTEGER NOT NULL, `stretchingMinutes` INTEGER NOT NULL, `herbalTeaCount` INTEGER NOT NULL, `balancedMealsCount` INTEGER NOT NULL, `junkFoodCount` INTEGER NOT NULL, `highSugarCount` INTEGER NOT NULL, `caffeineCount` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `medication_reminders` (`id` TEXT NOT NULL PRIMARY KEY, `name` TEXT NOT NULL, `dosageOrNote` TEXT NOT NULL, `localTime` TEXT NOT NULL, `enabled` INTEGER NOT NULL, `discreetNotification` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `symptom_pattern_alerts` (`ruleId` TEXT NOT NULL PRIMARY KEY, `lastFingerprint` TEXT NOT NULL, `title` TEXT NOT NULL, `summary` TEXT NOT NULL, `consultationAdvice` TEXT NOT NULL, `urgency` TEXT NOT NULL, `latestDateIso` TEXT NOT NULL, `evidenceDatesCsv` TEXT NOT NULL, `detectedAt` INTEGER NOT NULL, `lastNotifiedFingerprint` TEXT, `lastNotifiedAt` INTEGER, `acknowledgedFingerprint` TEXT, `acknowledgedAt` INTEGER)",
                            )
                            db.execSQL(
                                "INSERT INTO `app_profiles` VALUES ('default_profile', 1000, 'en', 'UTC', 1, 1, 28, 5, 'REGULAR', 'DARK', NULL, 1, 'BLUSH_PINK', 'MOON', NULL)",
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
            assertEquals("BLUSH_PINK", profile!!.themePalette)

            migratedDb.dailyCheckInDao().upsertCheckIn(
                DailySymptomCheckInEntity(
                    date = "2026-11-23",
                    mood = DailyMoodOption.IRRITABLE.name,
                    flowIntensity = DailyFlowLevel.LIGHT.name,
                    discomfortLevel = 5,
                    discomfortTagsCsv = SymptomCategory.CRAMPS.name,
                    notes = "Migrated test check-in",
                ),
            )
            val saved = migratedDb.dailyCheckInDao().getCheckInByDate("2026-11-23")
            assertNotNull(saved)
            assertEquals(DailyMoodOption.IRRITABLE.name, saved!!.mood)
            assertEquals(DailyFlowLevel.LIGHT.name, saved.flowIntensity)
            assertEquals(5, saved.discomfortLevel)
        }
        migratedDb.close()
    }
}
